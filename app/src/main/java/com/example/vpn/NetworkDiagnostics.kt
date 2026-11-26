package com.example.vpn

import com.example.model.DiagnosticStatus
import com.example.model.DiagnosticStepResult
import com.example.model.PublicIpInfo
import com.example.model.VpnServer
import com.squareup.moshi.Moshi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.TimeUnit

object NetworkDiagnostics {

  private val moshi: Moshi by lazy { Moshi.Builder().build() }
  private val httpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .connectTimeout(7, TimeUnit.SECONDS)
      .readTimeout(7, TimeUnit.SECONDS)
      .callTimeout(9, TimeUnit.SECONDS)
      .build()
  }

  suspend fun fetchPublicIp(isVpnActive: Boolean): Result<PublicIpInfo> =
    withContext(Dispatchers.IO) {
      runCatching {
        val startedNs = System.nanoTime()
        val ipWhoResult = tryFetchIpWhoIs(startedNs, isVpnActive)
        if (ipWhoResult != null) return@runCatching ipWhoResult

        // Fallback to ipify
        val req = Request.Builder().url("https://api.ipify.org?format=json").get().build()
        httpClient.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) {
            throw IllegalStateException("HTTP ${resp.code} при проверке внешнего IP")
          }
          val body = resp.body?.string().orEmpty()
          @Suppress("UNCHECKED_CAST")
          val map = moshi.adapter<Map<String, Any?>>(Map::class.java).fromJson(body) ?: emptyMap()
          val ip = map["ip"]?.toString()?.trim().orEmpty()
          if (ip.isBlank()) throw IllegalStateException("Сервис не вернул IP-адрес")
          val rttMs = ((System.nanoTime() - startedNs) / 1_000_000L).coerceAtLeast(1L)
          PublicIpInfo(
            ip = ip,
            country = "Определяется",
            countryCode = "",
            city = "—",
            isp = "Не определен",
            latencyMs = rttMs,
            checkedViaVpn = isVpnActive,
          )
        }
      }
    }

  @Suppress("UNCHECKED_CAST")
  private fun tryFetchIpWhoIs(startedNs: Long, isVpnActive: Boolean): PublicIpInfo? {
    return runCatching {
      val req = Request.Builder().url("https://ipwho.is/?lang=ru").get().build()
      httpClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return@runCatching null
        val body = resp.body?.string().orEmpty()
        val map = moshi.adapter<Map<String, Any?>>(Map::class.java).fromJson(body) ?: return@runCatching null
        val success = (map["success"] as? Boolean) ?: true
        val ip = map["ip"]?.toString()?.trim().orEmpty()
        if (!success || ip.isBlank()) return@runCatching null
        val country = map["country"]?.toString()?.trim().orEmpty().ifBlank { "—" }
        val countryCode = map["country_code"]?.toString()?.trim().orEmpty()
        val city = map["city"]?.toString()?.trim().orEmpty().ifBlank { "—" }
        val connMap = map["connection"] as? Map<String, Any?>
        val isp =
          connMap?.get("isp")?.toString()?.trim().orEmpty()
            .ifBlank { connMap?.get("org")?.toString()?.trim().orEmpty() }
            .ifBlank { "Неизвестный провайдер" }
        val rttMs = ((System.nanoTime() - startedNs) / 1_000_000L).coerceAtLeast(1L)
        PublicIpInfo(
          ip = ip,
          country = country,
          countryCode = countryCode,
          city = city,
          isp = isp,
          latencyMs = rttMs,
          checkedViaVpn = isVpnActive,
        )
      }
    }.getOrNull()
  }

  suspend fun runConnectionDoctor(
    selectedServer: VpnServer?,
    dnsServer: String,
    isVpnConnected: Boolean,
  ): List<DiagnosticStepResult> =
    withContext(Dispatchers.IO) {
      val steps = mutableListOf<DiagnosticStepResult>()

      // Step 1: VPN Node TCP Reachability
      if (selectedServer != null) {
        val ping = TcpPingTester.measureTcpPingMs(selectedServer.host, selectedServer.port, timeoutMs = 3500)
        steps.add(
          if (ping >= 0) {
            DiagnosticStepResult(
              title = "Узел ${selectedServer.name}",
              detail = "Порт ${selectedServer.port} отвечает (${selectedServer.protocolEnum.displayName})",
              latencyMs = ping.toLong(),
              status = if (ping <= 220) DiagnosticStatus.OK else DiagnosticStatus.WARN,
            )
          } else {
            DiagnosticStepResult(
              title = "Узел ${selectedServer.name}",
              detail = "Сервер ${selectedServer.host}:${selectedServer.port} не отвечает по TCP",
              latencyMs = -1L,
              status = DiagnosticStatus.FAIL,
            )
          }
        )
      } else {
        steps.add(
          DiagnosticStepResult(
            title = "Узел VPN",
            detail = "Сервер не выбран в списке",
            latencyMs = -1L,
            status = DiagnosticStatus.WARN,
          )
        )
      }

      // Step 2: DNS Reachability & Resolution
      val cleanDns = dnsServer.trim().ifBlank { "8.8.8.8" }
      val dnsPing = TcpPingTester.measureTcpPingMs(cleanDns, 53, timeoutMs = 3000)
      val dnsLookupStart = System.nanoTime()
      val resolvedHost = runCatching { InetAddress.getByName("core.telegram.org").hostAddress }.getOrNull()
      val dnsLookupMs = ((System.nanoTime() - dnsLookupStart) / 1_000_000L).coerceAtLeast(1L)
      steps.add(
        when {
          dnsPing >= 0 && !resolvedHost.isNullOrBlank() ->
            DiagnosticStepResult(
              title = "DNS и резолвинг ($cleanDns)",
              detail = "Домены резолвятся без задержек (IPv4 готов)",
              latencyMs = dnsPing.toLong(),
              status = DiagnosticStatus.OK,
            )
          !resolvedHost.isNullOrBlank() ->
            DiagnosticStepResult(
              title = "DNS и резолвинг",
              detail = "Системный DNS работает, но $cleanDns:53 недоступен по TCP",
              latencyMs = dnsLookupMs,
              status = DiagnosticStatus.WARN,
            )
          else ->
            DiagnosticStepResult(
              title = "DNS и резолвинг",
              detail = "Не удалось разрешить доменное имя. Проверьте сеть или DNS",
              latencyMs = -1L,
              status = DiagnosticStatus.FAIL,
            )
        }
      )

      // Step 3: HTTP 204 Internet Access (Cloudflare)
      val httpResult = measureHttp204("https://cp.cloudflare.com/generate_204")
      steps.add(
        if (httpResult >= 0) {
          DiagnosticStepResult(
            title = if (isVpnConnected) "Выход в мир через VPN" else "Прямой доступ в сеть",
            detail = "HTTP/TLS-соединение к Cloudflare 204 стабильно",
            latencyMs = httpResult,
            status = if (httpResult <= 450) DiagnosticStatus.OK else DiagnosticStatus.WARN,
          )
        } else {
          DiagnosticStepResult(
            title = if (isVpnConnected) "Выход в мир через VPN" else "Прямой доступ в сеть",
            detail = "Нет ответа по HTTPS. Проверьте ключ, время устройства или сеть",
            latencyMs = -1L,
            status = DiagnosticStatus.FAIL,
          )
        }
      )

      // Step 4: Telegram IPv4 DC4 Direct TCP Check
      val tgLatency = measureTcpSocket("149.154.167.50", 443, 3500)
      steps.add(
        if (tgLatency >= 0) {
          DiagnosticStepResult(
            title = "Маршрут Telegram (IPv4 DC4)",
            detail = "Прямой обмен с 149.154.167.50:443 доступен — сообщения и медиа работают",
            latencyMs = tgLatency,
            status = if (tgLatency <= 350) DiagnosticStatus.OK else DiagnosticStatus.WARN,
          )
        } else {
          DiagnosticStepResult(
            title = "Маршрут Telegram (IPv4 DC4)",
            detail =
              if (isVpnConnected) "Таймаут до Telegram через VPN — попробуйте другой сервер или Hysteria2/VLESS"
              else "Без VPN Telegram недоступен — включите NetConnect",
            latencyMs = -1L,
            status = if (isVpnConnected) DiagnosticStatus.FAIL else DiagnosticStatus.WARN,
          )
        }
      )

      steps
    }

  private fun measureHttp204(url: String): Long {
    return runCatching {
      val startNs = System.nanoTime()
      val req = Request.Builder().url(url).get().build()
      httpClient.newCall(req).execute().use { resp ->
        if (resp.code in 200..299) {
          ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
        } else {
          -1L
        }
      }
    }.getOrDefault(-1L)
  }

  private fun measureTcpSocket(host: String, port: Int, timeoutMs: Int): Long {
    return runCatching {
      val startNs = System.nanoTime()
      Socket().use { socket ->
        socket.connect(InetSocketAddress(host, port), timeoutMs)
      }
      ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
    }.getOrDefault(-1L)
  }
}
