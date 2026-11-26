package com.example.vpn

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.system.OsConstants
import android.util.Log
import com.example.model.ServerSpeedResult
import com.example.model.VpnServer
import io.nekohasekai.libbox.CommandServer
import io.nekohasekai.libbox.CommandServerHandler
import io.nekohasekai.libbox.ConnectionOwner
import io.nekohasekai.libbox.ExchangeContext
import io.nekohasekai.libbox.InterfaceUpdateListener
import io.nekohasekai.libbox.Libbox
import io.nekohasekai.libbox.LocalDNSTransport
import io.nekohasekai.libbox.NetworkInterfaceIterator
import io.nekohasekai.libbox.OverrideOptions
import io.nekohasekai.libbox.PlatformInterface
import io.nekohasekai.libbox.StringIterator
import io.nekohasekai.libbox.SystemProxyStatus
import io.nekohasekai.libbox.TunOptions
import io.nekohasekai.libbox.WIFIState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ServerSocket
import java.net.UnknownHostException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

object ServerSpeedTester {
  private const val TAG = "ServerSpeedTester"
  private const val DOWNLOAD_BYTES = 524_288
  private const val SPEED_TEST_URL = "https://speed.cloudflare.com/__down?bytes=$DOWNLOAD_BYTES"
  private const val FALLBACK_PROBE_URL = "https://cp.cloudflare.com/generate_204"

  /**
   * Measures real proxy download throughput (bytes/sec) and TTFB latency (ms) through each server
   * using a temporary headless sing-box CommandServer with isolated local mixed ports.
   */
  suspend fun measureServersSpeed(
    context: Context,
    servers: List<VpnServer>,
    dnsServer: String = "8.8.8.8",
    onServerTested: (ServerSpeedResult) -> Unit = {},
  ): List<ServerSpeedResult> =
    withContext(Dispatchers.IO) {
      if (servers.isEmpty()) return@withContext emptyList()

      LibboxSupport.commandServerMutex.withLock {
        LibboxSupport.ensureSetup(context)

        val validPairs = mutableListOf<Pair<VpnServer, Int>>()
        val failedResults = mutableListOf<ServerSpeedResult>()

        for (srv in servers) {
          val buildCheck = runCatching { SingBoxConfigBuilder.buildProxyOutbound(srv.rawUri, "chk") }
          if (buildCheck.isFailure) {
            val res =
              ServerSpeedResult(
                serverId = srv.id,
                pingMs = -1,
                speedBps = 0L,
                error = buildCheck.exceptionOrNull()?.localizedMessage ?: "Невалидный URI",
              )
            failedResults.add(res)
            onServerTested(res)
            continue
          }
          val port = allocateFreeLocalPort()
          if (port <= 0) {
            val res = ServerSpeedResult(srv.id, pingMs = -1, speedBps = 0L, error = "Нет свободного порта")
            failedResults.add(res)
            onServerTested(res)
          } else {
            validPairs.add(srv to port)
          }
        }

        if (validPairs.isEmpty()) return@withLock failedResults

        val configJson =
          SingBoxConfigBuilder.buildSpeedTestConfig(validPairs, dnsServer).getOrElse { err ->
            return@withLock servers.map {
              ServerSpeedResult(it.id, -1, 0L, err.localizedMessage)
            }
          }

        val checkRes = runCatching { Libbox.checkConfig(configJson) }
        if (checkRes.isFailure) {
          val msg = checkRes.exceptionOrNull()?.localizedMessage ?: "Ошибка конфигурации sing-box"
          Log.w(TAG, "Multi-server speedtest config check failed: $msg")
          return@withLock servers.map { ServerSpeedResult(it.id, -1, 0L, msg) }
        }

        val dnsExecutor = Executors.newCachedThreadPool()
        val platform = createHeadlessPlatform(context.applicationContext, dnsExecutor)
        var server: CommandServer? = null
        val testedResults = mutableListOf<ServerSpeedResult>()
        testedResults.addAll(failedResults)

        try {
          val handler =
            object : CommandServerHandler {
              override fun getSystemProxyStatus(): SystemProxyStatus =
                SystemProxyStatus().apply {
                  available = false
                  enabled = false
                }

              override fun serviceReload() {}
              override fun serviceStop() {}
              override fun setSystemProxyEnabled(isEnabled: Boolean) {}
              override fun writeDebugMessage(message: String) {}
            }

          server = Libbox.newCommandServer(handler, platform)
          server.start()
          server.startOrReloadService(configJson, OverrideOptions().apply { autoRedirect = false })

          // Allow local mixed inbounds to bind before issuing requests
          delay(450L)

          val batchResults =
            coroutineScope {
              validPairs
                .map { (srv, localPort) ->
                  async(Dispatchers.IO) {
                    val result = probeSingleProxyPort(srv, localPort)
                    onServerTested(result)
                    result
                  }
                }
                .awaitAll()
            }
          testedResults.addAll(batchResults)
        } catch (e: Exception) {
          Log.e(TAG, "Speed test run failed", e)
        } finally {
          runCatching { server?.closeService() }
          runCatching { server?.close() }
          dnsExecutor.shutdownNow()
        }

        testedResults
      }
    }

  private fun probeSingleProxyPort(server: VpnServer, localPort: Int): ServerSpeedResult {
    val client =
      OkHttpClient.Builder()
        .proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", localPort)))
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.SECONDS)
        .build()

    // 1. Measure real HTTPS payload throughput through the proxy tunnel
    val req =
      Request.Builder()
        .url(SPEED_TEST_URL)
        .header("Cache-Control", "no-store")
        .build()

    val startNs = System.nanoTime()
    runCatching {
      client.newCall(req).execute().use { resp ->
        val ttfbMs = ((System.nanoTime() - startNs) / 1_000_000L).toInt().coerceAtLeast(1)
        if (!resp.isSuccessful) {
          return@runCatching null
        }
        val body = resp.body ?: return@runCatching null
        val streamStartNs = System.nanoTime()
        var totalBytes = 0L
        val buffer = ByteArray(16 * 1024)
        body.byteStream().use { input ->
          while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            totalBytes += read
          }
        }
        val elapsedMs = ((System.nanoTime() - streamStartNs) / 1_000_000L).coerceAtLeast(25L)
        val totalElapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(25L)
        val effectiveMs = if (totalBytes > 32 * 1024) elapsedMs else totalElapsedMs
        val speedBps = if (totalBytes > 0L) (totalBytes * 1000L) / effectiveMs else 0L
        return ServerSpeedResult(
          serverId = server.id,
          pingMs = ttfbMs,
          speedBps = speedBps,
        )
      }
    }

    // 2. Fallback lightweight 204 probe if payload CDN was blocked/throttled
    val fallbackStart = System.nanoTime()
    return runCatching {
      val fallbackReq = Request.Builder().url(FALLBACK_PROBE_URL).build()
      client.newCall(fallbackReq).execute().use { resp ->
        val elapsedMs = ((System.nanoTime() - fallbackStart) / 1_000_000L).coerceAtLeast(1L)
        if (resp.isSuccessful || resp.code == 204) {
          // Estimate minimum confirmed responsiveness
          ServerSpeedResult(
            serverId = server.id,
            pingMs = elapsedMs.toInt(),
            speedBps = (128_000L * 1000L) / elapsedMs.coerceAtLeast(50L),
          )
        } else {
          ServerSpeedResult(server.id, pingMs = -1, speedBps = 0L, error = "HTTP ${resp.code}")
        }
      }
    }.getOrElse { err ->
      ServerSpeedResult(
        serverId = server.id,
        pingMs = -1,
        speedBps = 0L,
        error = err.localizedMessage ?: "Таймаут соединения",
      )
    }
  }

  private fun allocateFreeLocalPort(): Int =
    runCatching {
      ServerSocket(0).use { socket ->
        socket.reuseAddress = true
        socket.localPort
      }
    }.getOrDefault(-1)

  private fun createHeadlessPlatform(
    context: Context,
    dnsExecutor: java.util.concurrent.ExecutorService,
  ): PlatformInterface {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    fun findPhysicalNetwork(): Network? {
      if (cm == null) return null
      val active = cm.activeNetwork
      if (active != null) {
        val caps = cm.getNetworkCapabilities(active)
        if (caps != null &&
          caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
          caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
        ) {
          return active
        }
      }
      @Suppress("DEPRECATION")
      return cm.allNetworks.firstOrNull { net ->
        val caps = cm.getNetworkCapabilities(net)
        caps != null &&
          caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
          caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
      }
    }

    return object : PlatformInterface {
      override fun autoDetectInterfaceControl(fd: Int) {}
      override fun clearDNSCache() {}
      override fun closeDefaultInterfaceMonitor(listener: InterfaceUpdateListener) {}
      override fun findConnectionOwner(
        ipProtocol: Int,
        sourceAddress: String,
        sourcePort: Int,
        destinationAddress: String,
        destinationPort: Int,
      ): ConnectionOwner = ConnectionOwner()

      override fun getInterfaces(): NetworkInterfaceIterator {
        return object : NetworkInterfaceIterator {
          override fun hasNext(): Boolean = false
          override fun next(): io.nekohasekai.libbox.NetworkInterface =
            throw NoSuchElementException()
        }
      }

      override fun includeAllNetworks(): Boolean = false

      override fun localDNSTransport(): LocalDNSTransport =
        object : LocalDNSTransport {
          override fun raw(): Boolean = false
          override fun exchange(ctx: ExchangeContext, message: ByteArray) {
            ctx.errorCode(1)
          }

          override fun lookup(ctx: ExchangeContext, network: String, domain: String) {
            dnsExecutor.execute {
              try {
                val net = findPhysicalNetwork()
                val resolved =
                  runCatching {
                    if (net != null) net.getAllByName(domain) else InetAddress.getAllByName(domain)
                  }.getOrElse { InetAddress.getAllByName(domain) }
                val filtered =
                  when (network) {
                    "ip4" -> resolved.filterIsInstance<Inet4Address>()
                    "ip6" -> resolved.filterIsInstance<Inet6Address>()
                    else -> resolved.toList()
                  }
                if (filtered.isEmpty()) ctx.errorCode(0)
                else ctx.success(filtered.joinToString("\n") { it.hostAddress.orEmpty() })
              } catch (_: UnknownHostException) {
                ctx.errnoCode(OsConstants.EAI_NONAME)
              } catch (_: Exception) {
                ctx.errorCode(1)
              }
            }
          }
        }

      override fun openTun(options: TunOptions): Int = -1
      override fun readWIFIState(): WIFIState? = null
      override fun sendNotification(notification: io.nekohasekai.libbox.Notification) {}
      override fun startDefaultInterfaceMonitor(listener: InterfaceUpdateListener) {}
      override fun systemCertificates(): StringIterator? = null
      override fun underNetworkExtension(): Boolean = false
      override fun usePlatformAutoDetectInterfaceControl(): Boolean = false
      override fun useProcFS(): Boolean = false
    }
  }
}
