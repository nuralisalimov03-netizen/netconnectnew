package com.example.vpn

import com.example.model.ClientSource
import com.example.model.ProtocolFilter
import com.example.model.VpnProtocol
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

data class OnlineKeyFeedSource(
  val id: String,
  val title: String,
  val url: String,
)

data class DiscoveredProxyKey(
  val rawUri: String,
  val name: String,
  val host: String,
  val port: Int,
  val protocol: VpnProtocol,
  val clientSource: ClientSource,
  val transport: String,
  val security: String,
  val pingMs: Int,
  val sourceLabel: String,
)

data class OnlineKeyScanProgress(
  val stage: String,
  val fetchedSources: Int,
  val totalSources: Int,
  val candidatesFound: Int,
  val pingedCount: Int,
)

object OnlineKeyScanner {

  val defaultFeedSources: List<OnlineKeyFeedSource> =
    listOf(
      OnlineKeyFeedSource(
        id = "barry_vless",
        title = "Public VLESS Mix (GitHub)",
        url = "https://raw.githubusercontent.com/barry-far/V2ray-Config/main/Splitted-By-Protocol/vless.txt",
      ),
      OnlineKeyFeedSource(
        id = "epodonios_vless",
        title = "Epodonios VLESS Feed",
        url = "https://raw.githubusercontent.com/Epodonios/v2ray-configs/main/Splitted-By-Protocol/vless.txt",
      ),
      OnlineKeyFeedSource(
        id = "barry_trojan",
        title = "Public Trojan Feed",
        url = "https://raw.githubusercontent.com/barry-far/V2ray-Config/main/Splitted-By-Protocol/trojan.txt",
      ),
      OnlineKeyFeedSource(
        id = "barry_hy2",
        title = "Public Hysteria2 Feed",
        url = "https://raw.githubusercontent.com/barry-far/V2ray-Config/main/Splitted-By-Protocol/hy2.txt",
      ),
      OnlineKeyFeedSource(
        id = "barry_ss",
        title = "Public Shadowsocks Feed",
        url = "https://raw.githubusercontent.com/barry-far/V2ray-Config/main/Splitted-By-Protocol/ss.txt",
      ),
      OnlineKeyFeedSource(
        id = "yebekhe_mix",
        title = "Yebekhe All-Protocols Lite",
        url = "https://raw.githubusercontent.com/yebekhe/TVC/main/lite/subscriptions/xray/normal/mix",
      ),
    )

  private val httpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .connectTimeout(8, TimeUnit.SECONDS)
      .readTimeout(12, TimeUnit.SECONDS)
      .followRedirects(true)
      .build()
  }

  private val proxySchemeRegex =
    Regex(
      """(?i)\b(vless|trojan|vmess|hysteria2|hy2|hysteria|tuic|ss|wireguard|wg|anytls|shadowtls|socks5|socks4a|socks4|socks|ssh)://[^\s<>"'`]+"""
    )

  private val authHttpProxyRegex =
    Regex(
      """(?i)\bhttps?://[^\s<>"'`/@]+:[^\s<>"'`/@]+@[^\s<>"'`]+"""
    )

  suspend fun scanInternetFeeds(
    customUrlsText: String,
    useDefaultFeeds: Boolean,
    protocolFilter: ProtocolFilter,
    existingRawUris: Set<String>,
    maxResults: Int = 35,
    probePing: Boolean = true,
    onProgress: (OnlineKeyScanProgress) -> Unit = {},
  ): List<DiscoveredProxyKey> = withContext(Dispatchers.IO) {
    val sources = buildSourceList(customUrlsText, useDefaultFeeds)
    if (sources.isEmpty()) return@withContext emptyList()

    onProgress(
      OnlineKeyScanProgress(
        stage = "Загрузка источников из интернета…",
        fetchedSources = 0,
        totalSources = sources.size,
        candidatesFound = 0,
        pingedCount = 0,
      )
    )

    val fetchedPayloads = mutableListOf<Pair<String, String>>()
    var fetchedCount = 0
    for (src in sources) {
      val body = fetchUrlText(src.url)
      fetchedCount++
      if (!body.isNullOrBlank()) {
        fetchedPayloads.add(src.title to body)
      }
      onProgress(
        OnlineKeyScanProgress(
          stage = "Загружен источник: ${src.title}",
          fetchedSources = fetchedCount,
          totalSources = sources.size,
          candidatesFound = 0,
          pingedCount = 0,
        )
      )
    }

    if (fetchedPayloads.isEmpty()) {
      return@withContext emptyList()
    }

    val normalizedExisting = existingRawUris.map { it.trim() }.toSet()
    val seenEndpointKeys = HashSet<String>()
    val validated = mutableListOf<DiscoveredProxyKey>()

    for ((srcTitle, payload) in fetchedPayloads) {
      val extractedUris = extractUrisFromPayload(payload, includePlainHttpLines = protocolFilter == ProtocolFilter.HTTP_PROXY || protocolFilter == ProtocolFilter.ALL)
      for (uri in extractedUris) {
        if (normalizedExisting.contains(uri)) continue
        val parsed = VpnUriParser.parse(uri).getOrNull() ?: continue
        if (protocolFilter != ProtocolFilter.ALL && parsed.protocol.name != protocolFilter.name) {
          continue
        }
        val buildOk = runCatching { SingBoxConfigBuilder.buildProxyOutbound(uri, "scan") }.isSuccess
        if (!buildOk) continue

        val dedupKey = "${parsed.protocol.name}|${parsed.host.lowercase()}|${parsed.port}|${uri.hashCode()}"
        val hostPortProto = "${parsed.protocol.name}|${parsed.host.lowercase()}|${parsed.port}"
        if (!seenEndpointKeys.add(dedupKey) || !seenEndpointKeys.add(hostPortProto)) continue

        validated.add(
          DiscoveredProxyKey(
            rawUri = uri,
            name = parsed.suggestedName.ifBlank { "${parsed.protocol.displayName} • ${parsed.host}" }.take(76),
            host = parsed.host,
            port = parsed.port,
            protocol = parsed.protocol,
            clientSource = parsed.suggestedSource,
            transport = parsed.transport,
            security = parsed.security,
            pingMs = -1,
            sourceLabel = srcTitle,
          )
        )
        if (validated.size >= maxResults * 3) break
      }
      if (validated.size >= maxResults * 3) break
    }

    if (validated.isEmpty()) {
      return@withContext emptyList()
    }

    val poolToProbe = validated.take((maxResults * 2).coerceAtMost(80))
    if (!probePing) {
      return@withContext poolToProbe.take(maxResults)
    }

    onProgress(
      OnlineKeyScanProgress(
        stage = "Проверка доступности (TCP пинг ${poolToProbe.size} ключей)…",
        fetchedSources = fetchedCount,
        totalSources = sources.size,
        candidatesFound = poolToProbe.size,
        pingedCount = 0,
      )
    )

    val semaphore = Semaphore(16)
    var pingedCounter = 0
    val probed =
      coroutineScope {
        poolToProbe
          .map { item ->
            async {
              semaphore.withPermit {
                val ping = TcpPingTester.measureTcpPingMs(item.host, item.port, timeoutMs = 2000)
                pingedCounter++
                if (pingedCounter % 5 == 0 || pingedCounter == poolToProbe.size) {
                  onProgress(
                    OnlineKeyScanProgress(
                      stage = "Пинг найденных узлов: $pingedCounter/${poolToProbe.size}",
                      fetchedSources = fetchedCount,
                      totalSources = sources.size,
                      candidatesFound = poolToProbe.size,
                      pingedCount = pingedCounter,
                    )
                  )
                }
                item.copy(pingMs = ping)
              }
            }
          }
          .awaitAll()
      }

    probed
      .sortedWith(
        compareByDescending<DiscoveredProxyKey> { it.pingMs >= 0 }
          .thenBy { if (it.pingMs < 0) Int.MAX_VALUE else it.pingMs }
          .thenBy { it.name }
      )
      .take(maxResults)
  }

  fun extractUrisFromPayload(
    rawPayload: String,
    includePlainHttpLines: Boolean = false,
  ): List<String> {
    if (rawPayload.isBlank()) return emptyList()
    val result = LinkedHashSet<String>()

    fun collectFromText(text: String) {
      proxySchemeRegex.findAll(text).forEach { match ->
        val cleaned = cleanExtractedUri(match.value)
        if (cleaned.length >= 10) result.add(cleaned)
      }
      authHttpProxyRegex.findAll(text).forEach { match ->
        val cleaned = cleanExtractedUri(match.value)
        if (cleaned.length >= 12) result.add(cleaned)
      }
      if (includePlainHttpLines) {
        text.lineSequence().forEach { line ->
          val t = line.trim()
          if ((t.startsWith("http://", ignoreCase = true) || t.startsWith("https://", ignoreCase = true)) &&
            !t.contains(' ') &&
            !t.contains('<') &&
            t.substringAfter("://").substringBefore('/').contains(':')
          ) {
            result.add(cleanExtractedUri(t))
          }
        }
      }
    }

    collectFromText(rawPayload)

    // Also try Base64 decoding if this looks like an encoded subscription blob
    val compact = rawPayload.trim()
    if (!compact.contains("://") || compact.lines().none { it.contains("://") }) {
      decodeBase64Subscription(compact)?.let { decoded ->
        collectFromText(decoded)
      }
    } else {
      // Some feeds mix raw lines and base64 chunks
      rawPayload.lineSequence().forEach { line ->
        val trimmed = line.trim()
        if (trimmed.length > 24 && !trimmed.contains("://") && !trimmed.contains(' ')) {
          decodeBase64Subscription(trimmed)?.let { decoded ->
            if (decoded.contains("://")) collectFromText(decoded)
          }
        }
      }
    }

    return result.toList()
  }

  private fun cleanExtractedUri(raw: String): String {
    return raw.trim()
      .trimEnd(',', ';', '"', '\'', ')', ']')
      .replace("\u200B", "")
  }

  private fun decodeBase64Subscription(input: String): String? {
    val clean = input.trim().replace('-', '+').replace('_', '/').filterNot { it.isWhitespace() }
    if (clean.length < 16) return null
    return runCatching {
      val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
      val out = ByteArrayOutputStream()
      var buffer = 0
      var bits = 0
      for (ch in clean) {
        if (ch == '=') break
        val idx = alphabet.indexOf(ch)
        if (idx < 0) return@runCatching null
        buffer = (buffer shl 6) or idx
        bits += 6
        if (bits >= 8) {
          bits -= 8
          out.write((buffer shr bits) and 0xFF)
        }
      }
      String(out.toByteArray(), StandardCharsets.UTF_8)
    }.getOrNull()
  }

  private fun buildSourceList(
    customUrlsText: String,
    useDefaultFeeds: Boolean,
  ): List<OnlineKeyFeedSource> {
    val list = mutableListOf<OnlineKeyFeedSource>()
    val customUrls =
      customUrlsText
        .lines()
        .map { it.trim() }
        .filter { it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true) }
        .distinct()
    customUrls.forEachIndexed { idx, url ->
      list.add(OnlineKeyFeedSource(id = "custom_$idx", title = "Свой источник #${idx + 1}", url = url))
    }
    if (useDefaultFeeds) {
      list.addAll(defaultFeedSources)
    }
    return list
  }

  private fun fetchUrlText(url: String): String? {
    return runCatching {
      val req =
        Request.Builder()
          .url(url)
          .header("User-Agent", "NetConnect-AdminScanner/1.0")
          .build()
      httpClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return@use null
        val body = resp.body?.string() ?: return@use null
        if (body.length > 2_500_000) body.take(2_500_000) else body
      }
    }.getOrNull()
  }
}
