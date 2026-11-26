package com.example.vpn

import com.example.model.ClientSource
import com.example.model.ParsedVpnConfig
import com.example.model.VpnProtocol
import com.squareup.moshi.Moshi
import java.io.ByteArrayOutputStream
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

object VpnUriParser {

  private val moshi: Moshi by lazy { Moshi.Builder().build() }

  private data class ParsedUriParts(
    val userInfo: String,
    val host: String,
    val port: Int,
    val params: Map<String, String>,
    val fragment: String,
  )

  fun parse(rawUri: String): Result<ParsedVpnConfig> {
    val trimmed = cleanUri(rawUri)
    if (trimmed.isEmpty()) {
      return Result.failure(IllegalArgumentException("URI конфигурации не может быть пустым"))
    }
    return when {
      trimmed.startsWith("vless://", ignoreCase = true) -> parseVless(trimmed)
      trimmed.startsWith("ss://", ignoreCase = true) -> parseShadowsocks(trimmed)
      trimmed.startsWith("trojan://", ignoreCase = true) -> parseTrojan(trimmed)
      trimmed.startsWith("vmess://", ignoreCase = true) -> parseVmess(trimmed)
      trimmed.startsWith("hysteria2://", ignoreCase = true) ||
        trimmed.startsWith("hy2://", ignoreCase = true) -> parseHysteria2(trimmed)
      trimmed.startsWith("hysteria://", ignoreCase = true) -> parseHysteriaV1(trimmed)
      trimmed.startsWith("tuic://", ignoreCase = true) -> parseTuic(trimmed)
      trimmed.startsWith("wireguard://", ignoreCase = true) ||
        trimmed.startsWith("wg://", ignoreCase = true) -> parseWireGuard(trimmed)
      trimmed.startsWith("anytls://", ignoreCase = true) -> parseAnyTls(trimmed)
      trimmed.startsWith("shadowtls://", ignoreCase = true) -> parseShadowTls(trimmed)
      trimmed.startsWith("socks://", ignoreCase = true) ||
        trimmed.startsWith("socks5://", ignoreCase = true) ||
        trimmed.startsWith("socks4://", ignoreCase = true) ||
        trimmed.startsWith("socks4a://", ignoreCase = true) -> parseSocks(trimmed)
      trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true) -> parseHttpProxy(trimmed)
      trimmed.startsWith("ssh://", ignoreCase = true) -> parseSsh(trimmed)
      else ->
        Result.failure(
          IllegalArgumentException(
            "Неподдерживаемая схема ключа. Доступны: vless://, trojan://, vmess://, hysteria2://, hysteria://, tuic://, ss://, wireguard://, anytls://, shadowtls://, socks://, http://, ssh://"
          )
        )
    }
  }

  private fun parseVless(raw: String): Result<ParsedVpnConfig> = runCatching {
    val parts = splitUri(raw, defaultPort = 443, requireUserInfo = true, userInfoError = "В VLESS-ключе отсутствует UUID")
    val uuid = parts.userInfo
    val host = parts.host
    val params = parts.params
    val transportRaw = (params["type"] ?: "tcp").trim().lowercase()
    val transportDisplay =
      when (transportRaw) {
        "xhttp", "splithttp" -> "http (xhttp)"
        "tcp", "raw" -> if ((params["headerType"] ?: "").equals("http", ignoreCase = true)) "http" else "tcp"
        else -> transportRaw
      }
    val security = params["security"] ?: "none"
    val sni = params["sni"] ?: params["host"] ?: host
    val suggestedSource =
      if (raw.contains("hiddify", ignoreCase = true) ||
        params.containsKey("pbk") ||
        params.containsKey("fp")
      ) {
        ClientSource.HIDDIFY
      } else {
        ClientSource.OUTLINE
      }

    ParsedVpnConfig(
      protocol = VpnProtocol.VLESS,
      suggestedSource = suggestedSource,
      suggestedName = parts.fragment.ifBlank { "VLESS • $host" },
      host = host,
      port = parts.port,
      transport = transportDisplay,
      security = security,
      sniOrMethod = if (uuid.length >= 8) "$security • $sni" else security,
    )
  }

  private fun parseTrojan(raw: String): Result<ParsedVpnConfig> = runCatching {
    val parts = splitUri(raw, defaultPort = 443, requireUserInfo = true, userInfoError = "В Trojan-ключе отсутствует пароль")
    val params = parts.params
    val transport = params["type"] ?: "tcp"
    val security = params["security"] ?: "tls"
    val sni = params["sni"] ?: params["peer"] ?: params["host"] ?: parts.host

    ParsedVpnConfig(
      protocol = VpnProtocol.TROJAN,
      suggestedSource = if (raw.contains("hiddify", ignoreCase = true)) ClientSource.HIDDIFY else ClientSource.V2RAY,
      suggestedName = parts.fragment.ifBlank { "Trojan • ${parts.host}" },
      host = parts.host,
      port = parts.port,
      transport = transport,
      security = security,
      sniOrMethod = if (parts.userInfo.isNotBlank()) "$security • $sni" else security,
    )
  }

  private fun parseVmess(raw: String): Result<ParsedVpnConfig> = runCatching {
    val body = raw.substringAfter("://")
    val jsonDecoded = tryDecodeBase64(body.substringBefore("#"))
    if (jsonDecoded != null && jsonDecoded.trimStart().startsWith("{")) {
      @Suppress("UNCHECKED_CAST")
      val obj =
        moshi.adapter<Map<String, Any?>>(Map::class.java).fromJson(jsonDecoded)
          ?: throw IllegalArgumentException("Некорректный JSON в VMess-ключе")
      val host = obj["add"]?.toString()?.trim().orEmpty()
      if (host.isBlank()) throw IllegalArgumentException("В VMess-ключе отсутствует адрес (add)")
      val portRaw = obj["port"]
      val port =
        when (portRaw) {
          is Number -> portRaw.toInt()
          else -> portRaw?.toString()?.toDoubleOrNull()?.toInt()
        }?.takeIf { it in 1..65535 } ?: 443
      val uuid = obj["id"]?.toString()?.trim().orEmpty()
      if (uuid.isBlank()) throw IllegalArgumentException("В VMess-ключе отсутствует UUID (id)")
      val ps = obj["ps"]?.toString()?.trim().orEmpty()
      val net = obj["net"]?.toString()?.trim()?.ifBlank { "tcp" } ?: "tcp"
      val tls = obj["tls"]?.toString()?.trim()?.ifBlank { "none" } ?: "none"
      val scy = obj["scy"]?.toString()?.trim()?.ifBlank { "auto" } ?: "auto"
      val sni = obj["sni"]?.toString()?.trim()?.ifBlank { null }
        ?: obj["host"]?.toString()?.trim()?.ifBlank { null }
        ?: host

      ParsedVpnConfig(
        protocol = VpnProtocol.VMESS,
        suggestedSource = ClientSource.V2RAY,
        suggestedName = ps.ifBlank { "VMess • $host" },
        host = host,
        port = port,
        transport = net,
        security = tls,
        sniOrMethod = "$scy • $sni",
      )
    } else {
      val parts = splitUri(raw, defaultPort = 443, requireUserInfo = true, userInfoError = "В VMess-ключе отсутствует UUID")
      ParsedVpnConfig(
        protocol = VpnProtocol.VMESS,
        suggestedSource = ClientSource.V2RAY,
        suggestedName = parts.fragment.ifBlank { "VMess • ${parts.host}" },
        host = parts.host,
        port = parts.port,
        transport = parts.params["type"] ?: "tcp",
        security = parts.params["security"] ?: "tls",
        sniOrMethod = parts.params["encryption"] ?: "auto",
      )
    }
  }

  private fun parseHysteria2(raw: String): Result<ParsedVpnConfig> = runCatching {
    val parts = splitUri(raw, defaultPort = 443, requireUserInfo = true, userInfoError = "В Hysteria2-ключе отсутствует пароль")
    val params = parts.params
    val sni = params["sni"] ?: parts.host
    val obfs = params["obfs"] ?: "none"

    ParsedVpnConfig(
      protocol = VpnProtocol.HYSTERIA2,
      suggestedSource = ClientSource.HIDDIFY,
      suggestedName = parts.fragment.ifBlank { "Hysteria2 • ${parts.host}" },
      host = parts.host,
      port = parts.port,
      transport = "quic",
      security = "tls",
      sniOrMethod = "obfs:$obfs • $sni",
    )
  }

  private fun parseHysteriaV1(raw: String): Result<ParsedVpnConfig> = runCatching {
    val parts = splitUri(raw, defaultPort = 443, requireUserInfo = false)
    val proto = parts.params["protocol"] ?: "udp"
    val sni = parts.params["peer"] ?: parts.params["sni"] ?: parts.host
    ParsedVpnConfig(
      protocol = VpnProtocol.HYSTERIA,
      suggestedSource = ClientSource.HIDDIFY,
      suggestedName = parts.fragment.ifBlank { "Hysteria • ${parts.host}" },
      host = parts.host,
      port = parts.port,
      transport = proto,
      security = "tls",
      sniOrMethod = sni,
    )
  }

  private fun parseTuic(raw: String): Result<ParsedVpnConfig> = runCatching {
    val parts = splitUri(raw, defaultPort = 443, requireUserInfo = true, userInfoError = "В TUIC-ключе отсутствует uuid:password")
    val cc = parts.params["congestion_control"] ?: "bbr"
    val sni = parts.params["sni"] ?: parts.host

    ParsedVpnConfig(
      protocol = VpnProtocol.TUIC,
      suggestedSource = ClientSource.HIDDIFY,
      suggestedName = parts.fragment.ifBlank { "TUIC • ${parts.host}" },
      host = parts.host,
      port = parts.port,
      transport = "quic",
      security = "tls",
      sniOrMethod = if (parts.userInfo.contains(":")) "$cc • $sni" else cc,
    )
  }

  private fun parseWireGuard(raw: String): Result<ParsedVpnConfig> = runCatching {
    val parts = splitUri(
      raw,
      defaultPort = 51820,
      requireUserInfo = true,
      userInfoError = "В WireGuard-ключе отсутствует privateKey",
    )
    val pubKey = parts.params["publickey"] ?: parts.params["publicKey"] ?: parts.params["pk"] ?: ""
    if (pubKey.isBlank()) {
      throw IllegalArgumentException("В WireGuard-ключе отсутствует publickey пира")
    }
    ParsedVpnConfig(
      protocol = VpnProtocol.WIREGUARD,
      suggestedSource = ClientSource.HIDDIFY,
      suggestedName = parts.fragment.ifBlank { "WireGuard • ${parts.host}" },
      host = parts.host,
      port = parts.port,
      transport = "udp",
      security = "curve25519",
      sniOrMethod = parts.params["address"] ?: "10.0.0.2/32",
    )
  }

  private fun parseAnyTls(raw: String): Result<ParsedVpnConfig> = runCatching {
    val parts = splitUri(raw, defaultPort = 443, requireUserInfo = true, userInfoError = "В AnyTLS-ключе отсутствует пароль")
    val sni = parts.params["sni"] ?: parts.host
    ParsedVpnConfig(
      protocol = VpnProtocol.ANYTLS,
      suggestedSource = ClientSource.HIDDIFY,
      suggestedName = parts.fragment.ifBlank { "AnyTLS • ${parts.host}" },
      host = parts.host,
      port = parts.port,
      transport = "tcp",
      security = "tls",
      sniOrMethod = sni,
    )
  }

  private fun parseShadowTls(raw: String): Result<ParsedVpnConfig> = runCatching {
    val parts = splitUri(raw, defaultPort = 443, requireUserInfo = true, userInfoError = "В ShadowTLS-ключе отсутствует пароль")
    val sni = parts.params["sni"] ?: parts.host
    val ver = parts.params["version"] ?: "3"
    ParsedVpnConfig(
      protocol = VpnProtocol.SHADOWTLS,
      suggestedSource = ClientSource.CUSTOM,
      suggestedName = parts.fragment.ifBlank { "ShadowTLS v$ver • ${parts.host}" },
      host = parts.host,
      port = parts.port,
      transport = "tcp",
      security = "tls",
      sniOrMethod = "v$ver • $sni",
    )
  }

  private fun parseSocks(raw: String): Result<ParsedVpnConfig> = runCatching {
    val scheme = raw.substringBefore("://").lowercase()
    val parts = splitUri(raw, defaultPort = 1080, requireUserInfo = false)
    val ver = if (scheme == "socks4" || scheme == "socks4a") scheme else "socks5"
    ParsedVpnConfig(
      protocol = VpnProtocol.SOCKS,
      suggestedSource = ClientSource.V2RAY,
      suggestedName = parts.fragment.ifBlank { "SOCKS5 • ${parts.host}" },
      host = parts.host,
      port = parts.port,
      transport = ver,
      security = if (parts.userInfo.isNotBlank()) "auth" else "none",
      sniOrMethod = ver,
    )
  }

  private fun parseHttpProxy(raw: String): Result<ParsedVpnConfig> = runCatching {
    val isHttps = raw.startsWith("https://", ignoreCase = true)
    val parts = splitUri(raw, defaultPort = if (isHttps) 443 else 8080, requireUserInfo = false)
    ParsedVpnConfig(
      protocol = VpnProtocol.HTTP_PROXY,
      suggestedSource = ClientSource.CUSTOM,
      suggestedName = parts.fragment.ifBlank { "${if (isHttps) "HTTPS" else "HTTP"} Proxy • ${parts.host}" },
      host = parts.host,
      port = parts.port,
      transport = "http",
      security = if (isHttps) "tls" else "none",
      sniOrMethod = if (isHttps) (parts.params["sni"] ?: parts.host) else "plain",
    )
  }

  private fun parseSsh(raw: String): Result<ParsedVpnConfig> = runCatching {
    val parts = splitUri(raw, defaultPort = 22, requireUserInfo = true, userInfoError = "В SSH-ключе отсутствует user:password")
    ParsedVpnConfig(
      protocol = VpnProtocol.SSH,
      suggestedSource = ClientSource.CUSTOM,
      suggestedName = parts.fragment.ifBlank { "SSH • ${parts.host}" },
      host = parts.host,
      port = parts.port,
      transport = "ssh",
      security = "ed25519/password",
      sniOrMethod = parts.userInfo.substringBefore(':'),
    )
  }

  private fun parseShadowsocks(raw: String): Result<ParsedVpnConfig> = runCatching {
    val withoutScheme = raw.substringAfter("://")
    val fragmentSplit = withoutScheme.split("#", limit = 2)
    val mainPart = fragmentSplit[0].substringBefore("?")
    val fragment = decodeFragment(fragmentSplit.getOrNull(1))

    val (methodInfo, hostPortPart) =
      if (mainPart.contains("@")) {
        val parts = mainPart.split("@", limit = 2)
        val decodedCreds = tryDecodeBase64(parts[0]) ?: parts[0]
        decodedCreds to parts[1]
      } else {
        val decodedFull =
          tryDecodeBase64(mainPart)
            ?: throw IllegalArgumentException("Некорректный Base64 в ключе Shadowsocks")
        val parts = decodedFull.split("@", limit = 2)
        if (parts.size != 2) {
          throw IllegalArgumentException("В ключе ss:// не найден адрес host:port")
        }
        parts[0] to parts[1]
      }

    val hostPortClean = hostPortPart.trim().trimEnd('/')
    val (host, port) = parseHostAndPort(hostPortClean, defaultPort = null)
    val cipher = methodInfo.substringBefore(":").ifBlank { "chacha20-ietf-poly1305" }

    ParsedVpnConfig(
      protocol = VpnProtocol.SHADOWSOCKS,
      suggestedSource = ClientSource.OUTLINE,
      suggestedName = fragment.ifBlank { "Outline SS • $host" },
      host = host,
      port = port,
      transport = "tcp+udp",
      security = "aead",
      sniOrMethod = cipher,
    )
  }

  private fun splitUri(
    raw: String,
    defaultPort: Int?,
    requireUserInfo: Boolean = false,
    userInfoError: String = "Отсутствуют учетные данные",
  ): ParsedUriParts {
    val body = raw.substringAfter("://")
    val hashIdx = body.indexOf('#')
    val beforeHash = if (hashIdx >= 0) body.substring(0, hashIdx) else body
    val fragment = if (hashIdx >= 0) decodeFragment(body.substring(hashIdx + 1)) else ""

    val qIdx = beforeHash.indexOf('?')
    val authorityPart = if (qIdx >= 0) beforeHash.substring(0, qIdx) else beforeHash
    val rawQuery = if (qIdx >= 0) beforeHash.substring(qIdx + 1) else ""

    val atIdx = authorityPart.lastIndexOf('@')
    val userInfo =
      if (atIdx >= 0) decodeUrlComponent(authorityPart.substring(0, atIdx)).trim()
      else ""
    if (requireUserInfo && userInfo.isBlank()) {
      throw IllegalArgumentException(userInfoError)
    }
    val hostPortClean =
      (if (atIdx >= 0) authorityPart.substring(atIdx + 1) else authorityPart)
        .substringBefore('/')
        .trim()
    val (host, port) = parseHostAndPort(hostPortClean, defaultPort)
    val params = parseQueryParams(rawQuery)
    return ParsedUriParts(
      userInfo = userInfo,
      host = host,
      port = port,
      params = params,
      fragment = fragment,
    )
  }

  private fun parseHostAndPort(hostPort: String, defaultPort: Int?): Pair<String, Int> {
    if (hostPort.isBlank()) throw IllegalArgumentException("Не указан хост сервера")
    return if (hostPort.startsWith("[")) {
      val endBracket = hostPort.indexOf(']')
      if (endBracket == -1) throw IllegalArgumentException("Некорректный IPv6 адрес")
      val host = hostPort.substring(1, endBracket)
      val portSuffix = hostPort.substring(endBracket + 1).removePrefix(":")
      val port =
        if (portSuffix.isBlank() && defaultPort != null) {
          defaultPort
        } else {
          portSuffix.toIntOrNull() ?: throw IllegalArgumentException("Некорректный порт")
        }
      if (port !in 1..65535) throw IllegalArgumentException("Порт вне диапазона 1..65535")
      host to port
    } else {
      val idx = hostPort.lastIndexOf(':')
      if (idx <= 0) {
        if (defaultPort != null && hostPort.isNotBlank()) {
          return hostPort to defaultPort
        }
        throw IllegalArgumentException("Ожидается формат host:port")
      }
      val host = hostPort.substring(0, idx)
      val port =
        hostPort.substring(idx + 1).toIntOrNull()
          ?: throw IllegalArgumentException("Некорректный порт")
      if (port !in 1..65535) throw IllegalArgumentException("Порт вне диапазона 1..65535")
      host to port
    }
  }

  private fun parseQueryParams(query: String): Map<String, String> {
    if (query.isBlank()) return emptyMap()
    return query.split("&").mapNotNull { pair ->
      val idx = pair.indexOf('=')
      if (idx <= 0) null
      else {
        val key = decodeUrlComponent(pair.substring(0, idx))
        val value = decodeUrlComponent(pair.substring(idx + 1))
        key to value
      }
    }.toMap()
  }

  private fun decodeUrlComponent(raw: String): String {
    return runCatching { URLDecoder.decode(raw.replace("+", "%2B"), StandardCharsets.UTF_8.name()) }
      .getOrDefault(raw)
  }

  private fun decodeFragment(raw: String?): String {
    if (raw.isNullOrBlank()) return ""
    return runCatching { URLDecoder.decode(raw, StandardCharsets.UTF_8.name()) }
      .getOrDefault(raw)
      .trim()
  }

  private fun tryDecodeBase64(input: String): String? {
    val clean = input.trim().replace('-', '+').replace('_', '/').filterNot { it.isWhitespace() }
    if (clean.isEmpty()) return null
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

  private fun cleanUri(raw: String): String {
    return raw.trim()
      .replace("\u200B", "")
      .replace("\r", "")
      .replace("\n", "")
  }

  fun formatBytes(bytes: Long): String {
    if (bytes < 1024L) return "$bytes Б"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format("%.1f КБ", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format("%.1f МБ", mb)
    val gb = mb / 1024.0
    return String.format("%.2f ГБ", gb)
  }

  fun formatSpeed(bytesPerSec: Long): String {
    if (bytesPerSec < 1024L) return "$bytesPerSec Б/с"
    val kb = bytesPerSec / 1024.0
    if (kb < 1024.0) return String.format("%.1f КБ/с", kb)
    val mb = kb / 1024.0
    return String.format("%.2f МБ/с", mb)
  }

  fun formatSpeedMbps(bytesPerSec: Long): String {
    if (bytesPerSec <= 0L) return "—"
    val mbps = (bytesPerSec * 8.0) / 1_000_000.0
    return if (mbps >= 1.0) {
      String.format("%.1f Мбит/с", mbps)
    } else {
      val kbps = (bytesPerSec * 8.0) / 1_000.0
      String.format("%.0f Кбит/с", kbps)
    }
  }

  fun formatDuration(seconds: Long): String {
    val hrs = seconds / 3600
    val mins = (seconds % 3600) / 60
    val secs = seconds % 60
    return if (hrs > 0) {
      String.format("%02d:%02d:%02d", hrs, mins, secs)
    } else {
      String.format("%02d:%02d", mins, secs)
    }
  }
}
