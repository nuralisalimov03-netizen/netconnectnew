package com.example.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.IpPrefix
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.TrafficStats
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.Process
import android.system.Os
import android.system.OsConstants
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.model.RoutingMode
import com.example.model.VpnProtocol
import io.nekohasekai.libbox.CommandClient
import io.nekohasekai.libbox.CommandClientHandler
import io.nekohasekai.libbox.CommandClientOptions
import io.nekohasekai.libbox.CommandServer
import io.nekohasekai.libbox.CommandServerHandler
import io.nekohasekai.libbox.ConnectionEvents
import io.nekohasekai.libbox.ConnectionOwner
import io.nekohasekai.libbox.ExchangeContext
import io.nekohasekai.libbox.InterfaceUpdateListener
import io.nekohasekai.libbox.Libbox
import io.nekohasekai.libbox.LocalDNSTransport
import io.nekohasekai.libbox.LogIterator
import io.nekohasekai.libbox.NetworkInterfaceIterator
import io.nekohasekai.libbox.OutboundGroupIterator
import io.nekohasekai.libbox.OverrideOptions
import io.nekohasekai.libbox.PlatformInterface
import io.nekohasekai.libbox.ServiceStatusMessage
import io.nekohasekai.libbox.SetupOptions
import io.nekohasekai.libbox.StatusMessage
import io.nekohasekai.libbox.StringIterator
import io.nekohasekai.libbox.SystemProxyStatus
import io.nekohasekai.libbox.TunOptions
import io.nekohasekai.libbox.WIFIState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.UnknownHostException
import java.util.concurrent.Executors

class NetConnectVpnService : VpnService() {

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val dnsExecutor = Executors.newCachedThreadPool()

  private var tunnelJob: Job? = null
  private var vpnInterface: ParcelFileDescriptor? = null
  private var commandServer: CommandServer? = null
  private var commandClient: CommandClient? = null
  private var currentConfigJson: String? = null
  private var currentServerName: String = "NetConnect Node"

  private var connectivityManager: ConnectivityManager? = null
  private var networkCallback: ConnectivityManager.NetworkCallback? = null
  @Volatile private var activePhysicalNetwork: Network? = null
  @Volatile private var interfaceUpdateListener: InterfaceUpdateListener? = null
  @Volatile private var isTearingDown = false
  @Volatile private var coreTrafficActive = false
  @Volatile private var coreDownlinkRate = 0L
  @Volatile private var coreUplinkRate = 0L
  @Volatile private var coreDownlinkTotal = 0L
  @Volatile private var coreUplinkTotal = 0L
  @Volatile private var coreLastUpdateMs = 0L
  @Volatile private var userExcludedPackages: List<String> = emptyList()

  override fun onCreate() {
    super.onCreate()
    connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (intent?.action == ACTION_DISCONNECT) {
      teardownVpn(null)
      return START_NOT_STICKY
    }

    val serverId = intent?.getStringExtra(EXTRA_SERVER_ID).orEmpty()
    val serverName = intent?.getStringExtra(EXTRA_SERVER_NAME).orEmpty().ifBlank { "NetConnect Node" }
    val host = intent?.getStringExtra(EXTRA_HOST).orEmpty()
    val port = intent?.getIntExtra(EXTRA_PORT, 443) ?: 443
    val protocol = VpnProtocol.safeValueOf(intent?.getStringExtra(EXTRA_PROTOCOL))
    val rawUri = intent?.getStringExtra(EXTRA_RAW_URI).orEmpty()
    val dnsServer = intent?.getStringExtra(EXTRA_DNS_SERVER)?.takeIf { it.isNotBlank() } ?: "8.8.8.8"
    val tunMtu = (intent?.getIntExtra(EXTRA_MTU, 1400) ?: 1400).coerceIn(1280, 1500)
    val bypassLan = intent?.getBooleanExtra(EXTRA_BYPASS_LAN, true) ?: true
    val blockIpv6 = intent?.getBooleanExtra(EXTRA_BLOCK_IPV6, true) ?: true
    val routingMode = RoutingMode.safeValueOf(intent?.getStringExtra(EXTRA_ROUTING_MODE))
    userExcludedPackages = intent?.getStringArrayListExtra(EXTRA_EXCLUDED_PACKAGES)?.toList().orEmpty()
    val customWhitelistDomains = intent?.getStringArrayListExtra(EXTRA_WHITELIST_DOMAINS)?.toSet().orEmpty()

    currentServerName = serverName
    ensureNotificationChannel()
    startForeground(NOTIFICATION_ID, buildNotification(serverName, protocol.displayName, "Подключение…"))
    VpnRuntimeBus.setConnecting(serverId, serverName, protocol)

    tunnelJob?.cancel()
    tunnelJob = serviceScope.launch {
      try {
        stopCoreResources()

        val primaryJson =
          SingBoxConfigBuilder.buildConfig(
            rawUri = rawUri,
            includeClashApi = true,
            dnsServer = dnsServer,
            tunMtu = tunMtu,
            bypassLan = bypassLan,
            blockIpv6 = blockIpv6,
            routingMode = routingMode,
            customWhitelistDomains = customWhitelistDomains,
          ).getOrElse { err ->
            teardownVpn(err.localizedMessage ?: "Некорректный ключ VPN-сервера")
            return@launch
          }

        LibboxSupport.ensureSetup(this@NetConnectVpnService)
        val configJson =
          if (runCatching { Libbox.checkConfig(primaryJson) }.isSuccess) {
            primaryJson
          } else {
            val fallbackJson =
              SingBoxConfigBuilder.buildConfig(
                rawUri = rawUri,
                includeClashApi = false,
                dnsServer = dnsServer,
                tunMtu = tunMtu,
                bypassLan = bypassLan,
                blockIpv6 = blockIpv6,
                routingMode = routingMode,
                customWhitelistDomains = customWhitelistDomains,
              ).getOrElse { err ->
                teardownVpn(err.localizedMessage ?: "Некорректный ключ VPN-сервера")
                return@launch
              }
            val checkFallback = runCatching { Libbox.checkConfig(fallbackJson) }
            if (checkFallback.isFailure) {
              val err = checkFallback.exceptionOrNull()
              Log.e(TAG, "sing-box config validation failed", err)
              VpnRuntimeBus.appendCoreLog("ERROR checkConfig: ${err?.localizedMessage}")
              teardownVpn("Ошибка конфигурации ключа: ${err?.localizedMessage ?: "невалидный ключ"}")
              return@launch
            }
            fallbackJson
          }

        if (host.isNotBlank()) {
          serviceScope.launch {
            val pingMs = TcpPingTester.measureTcpPingMs(host, port, timeoutMs = 2000)
            VpnRuntimeBus.appendCoreLog(
              if (pingMs >= 0) "TCP pre-check $host:$port -> ${pingMs}ms"
              else "WARN TCP pre-check $host:$port timed out"
            )
          }
        }

        currentConfigJson = configJson
        coreTrafficActive = false
        coreDownlinkRate = 0L
        coreUplinkRate = 0L
        coreDownlinkTotal = 0L
        coreUplinkTotal = 0L
        coreLastUpdateMs = 0L

        val server = Libbox.newCommandServer(commandServerHandler, platformInterface)
        commandServer = server
        server.start()
        val overrides = OverrideOptions().apply { autoRedirect = false }
        server.startOrReloadService(configJson, overrides)

        if (!isActive || vpnInterface == null) {
          teardownVpn("Не удалось открыть системный TUN-интерфейс")
          return@launch
        }

        startCommandClientSafe()

        VpnRuntimeBus.setConnected(serverId, serverName, protocol)
        updateNotification(serverName, protocol.displayName, "Защищено")

        val myUid = Process.myUid()
        var prevUidRx = TrafficStats.getUidRxBytes(myUid).takeIf { it >= 0L } ?: -1L
        var prevUidTx = TrafficStats.getUidTxBytes(myUid).takeIf { it >= 0L } ?: -1L
        var uidSessionRx = 0L
        var uidSessionTx = 0L
        var elapsedSec = 0L

        while (isActive && vpnInterface != null && commandServer != null) {
          delay(1000L)
          elapsedSec += 1L

          val curUidRx = TrafficStats.getUidRxBytes(myUid)
          val deltaUidRx =
            if (curUidRx >= 0L) {
              val d = if (prevUidRx >= 0L) (curUidRx - prevUidRx).coerceAtLeast(0L) else 0L
              prevUidRx = curUidRx
              d
            } else {
              0L
            }

          val curUidTx = TrafficStats.getUidTxBytes(myUid)
          val deltaUidTx =
            if (curUidTx >= 0L) {
              val d = if (prevUidTx >= 0L) (curUidTx - prevUidTx).coerceAtLeast(0L) else 0L
              prevUidTx = curUidTx
              d
            } else {
              0L
            }

          uidSessionRx += deltaUidRx
          uidSessionTx += deltaUidTx

          val nowMs = System.currentTimeMillis()
          // Always trust sing-box core StatusMessage when active so we never show phantom OS/device traffic
          val useCoreStats = coreTrafficActive && (nowMs - coreLastUpdateMs <= 4500L)

          if (useCoreStats) {
            VpnRuntimeBus.updateTelemetry(
              elapsedSeconds = elapsedSec,
              rxBytesPerSec = coreDownlinkRate,
              txBytesPerSec = coreUplinkRate,
              sessionBytesRx = coreDownlinkTotal,
              sessionBytesTx = coreUplinkTotal,
            )
          } else {
            VpnRuntimeBus.updateTelemetry(
              elapsedSeconds = elapsedSec,
              rxBytesPerSec = deltaUidRx,
              txBytesPerSec = deltaUidTx,
              sessionBytesRx = uidSessionRx,
              sessionBytesTx = uidSessionTx,
            )
          }
        }
      } catch (e: Exception) {
        Log.e(TAG, "VPN tunnel error", e)
        VpnRuntimeBus.appendCoreLog("ERROR tunnel: ${e.localizedMessage}")
        teardownVpn(e.localizedMessage ?: "Ошибка VPN-туннеля")
      }
    }

    return START_STICKY
  }

  override fun onRevoke() {
    super.onRevoke()
    teardownVpn("VPN-доступ отозван системой")
  }

  override fun onDestroy() {
    teardownVpn(null)
    dnsExecutor.shutdownNow()
    serviceScope.cancel()
    super.onDestroy()
  }

  private fun ensureLibboxSetup() {
    LibboxSupport.ensureSetup(this)
  }

  private fun startCommandClientSafe() {
    runCatching {
      val opts =
        CommandClientOptions().apply {
          addCommand(Libbox.CommandLog)
          addCommand(Libbox.CommandStatus)
          statusInterval = 1_000_000_000L
        }
      val client = Libbox.newCommandClient(commandClientHandler, opts)
      client.connect()
      commandClient = client
    }.onFailure { err ->
      Log.w(TAG, "CommandClient connect optional failure: ${err.localizedMessage}")
    }
  }

  private fun stopCoreResources() {
    unregisterNetworkMonitor()
    runCatching { commandClient?.disconnect() }
    commandClient = null
    coreTrafficActive = false
    runCatching { commandServer?.closeService() }
    runCatching { commandServer?.close() }
    commandServer = null
    runCatching { vpnInterface?.close() }
    vpnInterface = null
  }

  private fun teardownVpn(errorMessage: String?) {
    if (isTearingDown) return
    isTearingDown = true
    try {
      tunnelJob?.cancel()
      tunnelJob = null
      stopCoreResources()
      VpnRuntimeBus.setDisconnected(errorMessage)
      stopForeground(STOP_FOREGROUND_REMOVE)
      stopSelf()
    } finally {
      isTearingDown = false
    }
  }

  private val commandClientHandler =
    object : CommandClientHandler {
      override fun clearLogs() {}

      override fun connected() {
        VpnRuntimeBus.appendCoreLog("CommandClient connected")
      }

      override fun disconnected(message: String?) {
        if (!message.isNullOrBlank()) {
          VpnRuntimeBus.appendCoreLog("CommandClient disconnected: $message")
        }
      }

      override fun initializeClashMode(modeList: StringIterator?, currentMode: String?) {}

      override fun setDefaultLogLevel(level: Int) {}

      override fun updateClashMode(newMode: String?) {}

      override fun writeConnectionEvents(events: ConnectionEvents?) {}

      override fun writeGroups(groups: OutboundGroupIterator?) {}

      override fun writeLogs(messageList: LogIterator?) {
        if (messageList == null) return
        while (messageList.hasNext()) {
          val entry = messageList.next()
          val msg = entry.message.orEmpty()
          if (msg.isNotBlank()) {
            Log.d(TAG, "[core-log] $msg")
            VpnRuntimeBus.appendCoreLog(msg)
          }
        }
      }

      override fun writeServiceStatus(message: ServiceStatusMessage?) {}

      override fun writeStatus(message: StatusMessage?) {
        if (message == null || !message.trafficAvailable) return
        coreTrafficActive = true
        coreDownlinkRate = message.downlink.coerceAtLeast(0L)
        coreUplinkRate = message.uplink.coerceAtLeast(0L)
        coreDownlinkTotal = message.downlinkTotal.coerceAtLeast(0L)
        coreUplinkTotal = message.uplinkTotal.coerceAtLeast(0L)
        coreLastUpdateMs = System.currentTimeMillis()
      }
    }

  private val commandServerHandler =
    object : CommandServerHandler {
      override fun getSystemProxyStatus(): SystemProxyStatus =
        SystemProxyStatus().apply {
          available = false
          enabled = false
        }

      override fun serviceReload() {
        val cfg = currentConfigJson ?: return
        val overrides = OverrideOptions().apply { autoRedirect = false }
        commandServer?.startOrReloadService(cfg, overrides)
      }

      override fun serviceStop() {
        teardownVpn(null)
      }

      override fun setSystemProxyEnabled(isEnabled: Boolean) {}

      override fun writeDebugMessage(message: String) {
        Log.d(TAG, "[sing-box] $message")
        VpnRuntimeBus.appendCoreLog(message)
      }
    }

  private val platformInterface =
    object : PlatformInterface {
      override fun autoDetectInterfaceControl(fd: Int) {
        if (!protect(fd)) {
          Log.w(TAG, "VpnService.protect($fd) returned false")
          VpnRuntimeBus.appendCoreLog("WARN VpnService.protect($fd) failed")
        }
      }

      override fun clearDNSCache() {}

      override fun closeDefaultInterfaceMonitor(listener: InterfaceUpdateListener) {
        interfaceUpdateListener = null
        unregisterNetworkMonitor()
      }

      override fun findConnectionOwner(
        ipProtocol: Int,
        sourceAddress: String,
        sourcePort: Int,
        destinationAddress: String,
        destinationPort: Int,
      ): ConnectionOwner {
        val owner = ConnectionOwner()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          val cm = connectivityManager ?: return owner
          val uid =
            runCatching {
              cm.getConnectionOwnerUid(
                ipProtocol,
                InetSocketAddress(sourceAddress, sourcePort),
                InetSocketAddress(destinationAddress, destinationPort),
              )
            }.getOrDefault(Process.INVALID_UID)
          if (uid != Process.INVALID_UID) {
            owner.userId = uid
            owner.androidPackageName =
              runCatching { packageManager.getPackagesForUid(uid)?.firstOrNull().orEmpty() }
                .getOrDefault("")
          }
        }
        return owner
      }

      override fun getInterfaces(): NetworkInterfaceIterator {
        val list = mutableListOf<io.nekohasekai.libbox.NetworkInterface>()
        val cm = connectivityManager
        if (cm != null) {
          @Suppress("DEPRECATION")
          for (network in cm.allNetworks) {
            val caps = cm.getNetworkCapabilities(network) ?: continue
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) continue
            val lp = cm.getLinkProperties(network) ?: continue
            val ifaceName = lp.interfaceName ?: continue
            val ifaceIndex = resolveInterfaceIndex(ifaceName)
            if (ifaceIndex <= 0) continue

            val ifaceMtu =
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && lp.mtu > 0) {
                lp.mtu
              } else {
                runCatching { NetworkInterface.getByName(ifaceName)?.mtu ?: 1500 }.getOrDefault(1500)
              }

            val boxIface =
              io.nekohasekai.libbox.NetworkInterface().apply {
                index = ifaceIndex
                name = ifaceName
                mtu = ifaceMtu
                flags = OsConstants.IFF_UP or OsConstants.IFF_RUNNING
                metered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
                type =
                  when {
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> Libbox.InterfaceTypeWIFI
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ->
                      Libbox.InterfaceTypeCellular
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ->
                      Libbox.InterfaceTypeEthernet
                    else -> Libbox.InterfaceTypeOther
                  }
                val addrStrings =
                  lp.linkAddresses.mapNotNull { linkAddr ->
                    val hostAddr = linkAddr.address?.hostAddress?.substringBefore('%') ?: return@mapNotNull null
                    "$hostAddr/${linkAddr.prefixLength}"
                  }
                addresses = ListStringIterator(addrStrings)
                val dnsStrings = lp.dnsServers.mapNotNull { it.hostAddress }
                dnsServer = ListStringIterator(dnsStrings)
              }
            list.add(boxIface)
          }
        }
        return object : NetworkInterfaceIterator {
          private var idx = 0
          override fun hasNext(): Boolean = idx < list.size
          override fun next(): io.nekohasekai.libbox.NetworkInterface = list[idx++]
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
                val physicalNet = activePhysicalNetwork ?: findPhysicalNetwork()
                val resolved =
                  runCatching {
                    if (physicalNet != null) physicalNet.getAllByName(domain)
                    else InetAddress.getAllByName(domain)
                  }.getOrElse {
                    InetAddress.getAllByName(domain)
                  }
                val filtered =
                  when (network) {
                    "ip4" -> resolved.filterIsInstance<Inet4Address>()
                    "ip6" -> resolved.filterIsInstance<Inet6Address>()
                    else -> resolved.toList()
                  }
                if (filtered.isEmpty()) {
                  ctx.errorCode(0)
                } else {
                  ctx.success(filtered.joinToString("\n") { it.hostAddress.orEmpty() })
                }
              } catch (_: UnknownHostException) {
                ctx.errnoCode(OsConstants.EAI_NONAME)
              } catch (_: Exception) {
                ctx.errorCode(1)
              }
            }
          }
        }

      override fun openTun(options: TunOptions): Int {
        if (prepare(this@NetConnectVpnService) != null) {
          throw IllegalStateException("Отсутствует системное разрешение на создание VPN")
        }
        val builder = Builder().setSession("NetConnect • $currentServerName")
        val mtu = options.mtu
        if (mtu > 0) {
          builder.setMtu(mtu)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          builder.setMetered(false)
        }

        var hasV4Addr = false
        val inet4AddrIter = options.inet4Address
        while (inet4AddrIter.hasNext()) {
          val addr = inet4AddrIter.next()
          builder.addAddress(addr.address(), addr.prefix())
          hasV4Addr = true
        }

        var hasV6Addr = false
        val inet6AddrIter = options.inet6Address
        while (inet6AddrIter.hasNext()) {
          val addr = inet6AddrIter.next()
          builder.addAddress(addr.address(), addr.prefix())
          hasV6Addr = true
        }

        if (options.autoRoute) {
          val dnsAddress =
            runCatching { options.dnsServerAddress.value }
              .getOrNull()
              ?.takeIf { it.isNotBlank() }
              ?: if (hasV4Addr) "172.19.0.2" else null
          if (!dnsAddress.isNullOrBlank()) {
            builder.addDnsServer(dnsAddress)
          }

          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            var addedV4 = false
            val v4Routes = options.inet4RouteAddress
            while (v4Routes.hasNext()) {
              val route = v4Routes.next()
              builder.addRoute(route.address(), route.prefix())
              addedV4 = true
            }
            if (!addedV4 && hasV4Addr) {
              builder.addRoute("0.0.0.0", 0)
            }
            val v4Excludes = options.inet4RouteExcludeAddress
            while (v4Excludes.hasNext()) {
              val excl = v4Excludes.next()
              // Never exclude the local TUN DNS subnet 172.19.0.0/30
              if (!excl.address().startsWith("172.19.0.")) {
                runCatching {
                  builder.excludeRoute(IpPrefix(InetAddress.getByName(excl.address()), excl.prefix()))
                }
              }
            }

            var addedV6 = false
            val v6Routes = options.inet6RouteAddress
            while (v6Routes.hasNext()) {
              val route = v6Routes.next()
              builder.addRoute(route.address(), route.prefix())
              addedV6 = true
            }
            if (!addedV6 && hasV6Addr) {
              builder.addRoute("::", 0)
            }
            val v6Excludes = options.inet6RouteExcludeAddress
            while (v6Excludes.hasNext()) {
              val excl = v6Excludes.next()
              runCatching {
                builder.excludeRoute(IpPrefix(InetAddress.getByName(excl.address()), excl.prefix()))
              }
            }
          } else {
            var addedRange = false
            val v4Range = options.inet4RouteRange
            while (v4Range.hasNext()) {
              val route = v4Range.next()
              builder.addRoute(route.address(), route.prefix())
              addedRange = true
            }
            if (!addedRange && hasV4Addr) {
              builder.addRoute("0.0.0.0", 0)
            }

            var addedV6Range = false
            val v6Range = options.inet6RouteRange
            while (v6Range.hasNext()) {
              val route = v6Range.next()
              builder.addRoute(route.address(), route.prefix())
              addedV6Range = true
            }
            if (!addedV6Range && hasV6Addr) {
              builder.addRoute("::", 0)
            }
          }
        }

        runCatching { builder.addDisallowedApplication(packageName) }
        for (pkg in userExcludedPackages) {
          val cleanPkg = pkg.trim()
          if (cleanPkg.isNotEmpty() && cleanPkg != packageName) {
            runCatching { builder.addDisallowedApplication(cleanPkg) }
          }
        }

        val exclIter = options.excludePackage
        while (exclIter.hasNext()) {
          val pkg = exclIter.next()
          if (pkg.isNotBlank()) {
            runCatching { builder.addDisallowedApplication(pkg) }
          }
        }

        val inclIter = options.includePackage
        while (inclIter.hasNext()) {
          val pkg = inclIter.next()
          if (pkg.isNotBlank() && pkg != packageName) {
            runCatching { builder.addAllowedApplication(pkg) }
          }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && options.isHTTPProxyEnabled) {
          val proxyHost = options.httpProxyServer
          val proxyPort = options.httpProxyServerPort
          if (proxyHost.isNotBlank() && proxyPort > 0) {
            val bypassList = mutableListOf<String>()
            val bypassIter = options.httpProxyBypassDomain
            while (bypassIter.hasNext()) {
              bypassList.add(bypassIter.next())
            }
            builder.setHttpProxy(
              android.net.ProxyInfo.buildDirectProxy(proxyHost, proxyPort, bypassList)
            )
          }
        }

        vpnInterface?.close()
        val pfd =
          builder.establish()
            ?: throw IllegalStateException("Система отклонила создание VPN-интерфейса")
        vpnInterface = pfd
        VpnRuntimeBus.appendCoreLog("TUN open fd=${pfd.fd} v4=$hasV4Addr v6=$hasV6Addr")
        return pfd.fd
      }

      override fun readWIFIState(): WIFIState? = null

      override fun sendNotification(notification: io.nekohasekai.libbox.Notification) {
        Log.i(TAG, "[sing-box notice] ${notification.title}: ${notification.body}")
        VpnRuntimeBus.appendCoreLog("${notification.title}: ${notification.body}")
      }

      override fun startDefaultInterfaceMonitor(listener: InterfaceUpdateListener) {
        interfaceUpdateListener = listener
        val initialNet = findPhysicalNetwork()
        if (initialNet != null) {
          activePhysicalNetwork = initialNet
          notifyDefaultInterface(initialNet, listener)
        } else {
          VpnRuntimeBus.appendCoreLog("WARN no physical network at monitor start")
        }
        registerNetworkMonitor()
      }

      override fun systemCertificates(): StringIterator? = null

      override fun underNetworkExtension(): Boolean = false

      override fun usePlatformAutoDetectInterfaceControl(): Boolean = true

      override fun useProcFS(): Boolean = false
    }

  private fun resolveInterfaceIndex(ifaceName: String): Int {
    val viaOs =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        runCatching { Os.if_nametoindex(ifaceName) }.getOrDefault(0)
      } else {
        0
      }
    if (viaOs > 0) return viaOs
    return runCatching { NetworkInterface.getByName(ifaceName)?.index ?: 0 }.getOrDefault(0)
  }

  private fun registerNetworkMonitor() {
    val cm = connectivityManager ?: return
    unregisterNetworkMonitor()
    val request =
      NetworkRequest.Builder()
        .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
        .build()
    val cb =
      object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
          activePhysicalNetwork = network
          interfaceUpdateListener?.let { notifyDefaultInterface(network, it) }
        }

        override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
          if (activePhysicalNetwork == null || activePhysicalNetwork == network) {
            activePhysicalNetwork = network
            interfaceUpdateListener?.let {
              notifyDefaultInterfaceFromProps(network, linkProperties, cm.getNetworkCapabilities(network), it)
            }
          }
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
          if (activePhysicalNetwork == network) {
            interfaceUpdateListener?.let {
              notifyDefaultInterfaceFromProps(network, cm.getLinkProperties(network), networkCapabilities, it)
            }
          }
        }

        override fun onLost(network: Network) {
          if (activePhysicalNetwork == network) {
            val replacement = findPhysicalNetwork()
            activePhysicalNetwork = replacement
            if (replacement != null) {
              interfaceUpdateListener?.let { notifyDefaultInterface(replacement, it) }
            } else {
              interfaceUpdateListener?.updateDefaultInterface("", -1, false, false)
            }
          }
        }
      }
    networkCallback = cb
    runCatching { cm.registerNetworkCallback(request, cb) }
      .onFailure { Log.w(TAG, "registerNetworkCallback failed", it) }
  }

  private fun unregisterNetworkMonitor() {
    val cm = connectivityManager ?: return
    val cb = networkCallback ?: return
    networkCallback = null
    runCatching { cm.unregisterNetworkCallback(cb) }
  }

  private fun notifyDefaultInterface(network: Network, listener: InterfaceUpdateListener) {
    val cm = connectivityManager ?: return
    notifyDefaultInterfaceFromProps(
      network = network,
      linkProperties = cm.getLinkProperties(network),
      caps = cm.getNetworkCapabilities(network),
      listener = listener,
    )
  }

  private fun notifyDefaultInterfaceFromProps(
    network: Network,
    linkProperties: LinkProperties?,
    caps: NetworkCapabilities?,
    listener: InterfaceUpdateListener,
  ) {
    val ifaceName = linkProperties?.interfaceName ?: return
    val ifaceIndex = resolveInterfaceIndex(ifaceName)
    val isExpensive =
      caps?.let { !it.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) } ?: false
    VpnRuntimeBus.appendCoreLog("default iface=$ifaceName idx=$ifaceIndex metered=$isExpensive")
    listener.updateDefaultInterface(ifaceName, ifaceIndex, isExpensive, false)
  }

  @Suppress("DEPRECATION")
  private fun findPhysicalNetwork(): Network? {
    val cm = connectivityManager ?: return null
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
    return cm.allNetworks.firstOrNull { net ->
      val caps = cm.getNetworkCapabilities(net)
      caps != null &&
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
    }
  }

  private class ListStringIterator(private val items: List<String>) : StringIterator {
    private var idx = 0
    override fun hasNext(): Boolean = idx < items.size
    override fun len(): Int = items.size
    override fun next(): String = items[idx++]
  }

  private fun ensureNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      val channel =
        NotificationChannel(
          CHANNEL_ID,
          getString(R.string.vpn_notification_channel_name),
          NotificationManager.IMPORTANCE_LOW,
        )
      manager.createNotificationChannel(channel)
    }
  }

  private fun updateNotification(serverName: String, protocol: String, statusText: String) {
    val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    manager.notify(NOTIFICATION_ID, buildNotification(serverName, protocol, statusText))
  }

  private fun buildNotification(serverName: String, protocol: String, statusText: String): Notification {
    val openAppIntent =
      PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
      )
    val disconnectIntent =
      PendingIntent.getService(
        this,
        1,
        Intent(this, NetConnectVpnService::class.java).apply { action = ACTION_DISCONNECT },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
      )

    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.drawable.brand_logo)
      .setContentTitle("NetConnect • $statusText")
      .setContentText("$serverName ($protocol)")
      .setOngoing(true)
      .setContentIntent(openAppIntent)
      .addAction(0, getString(R.string.disconnect), disconnectIntent)
      .build()
  }

  companion object {
    private const val TAG = "NetConnectVpnService"
    private const val CHANNEL_ID = "netconnect_vpn_status"
    private const val NOTIFICATION_ID = 4101
    @Volatile private var libboxInitialized = false

    const val ACTION_CONNECT = "com.example.vpn.ACTION_CONNECT"
    const val ACTION_DISCONNECT = "com.example.vpn.ACTION_DISCONNECT"
    const val EXTRA_SERVER_ID = "extra_server_id"
    const val EXTRA_SERVER_NAME = "extra_server_name"
    const val EXTRA_HOST = "extra_host"
    const val EXTRA_PORT = "extra_port"
    const val EXTRA_PROTOCOL = "extra_protocol"
    const val EXTRA_RAW_URI = "extra_raw_uri"
    const val EXTRA_DNS_SERVER = "extra_dns_server"
    const val EXTRA_MTU = "extra_mtu"
    const val EXTRA_BYPASS_LAN = "extra_bypass_lan"
    const val EXTRA_BLOCK_IPV6 = "extra_block_ipv6"
    const val EXTRA_ROUTING_MODE = "extra_routing_mode"
    const val EXTRA_EXCLUDED_PACKAGES = "extra_excluded_packages"
    const val EXTRA_WHITELIST_DOMAINS = "extra_whitelist_domains"
  }
}
