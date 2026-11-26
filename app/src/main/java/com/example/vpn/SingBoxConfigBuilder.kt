package com.example.vpn

import com.example.model.RoutingMode
import com.example.model.VpnServer
import com.squareup.moshi.Moshi
import java.io.ByteArrayOutputStream
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

object SingBoxConfigBuilder {

  private val moshi: Moshi by lazy { Moshi.Builder().build() }

  private val ruBaseSuffixes = listOf(".ru", ".su", ".xn--p1ai")

  private val ruWhitelistSuffixes =
    listOf(
      ".ru",
      ".su",
      ".xn--p1ai",
      ".yandex",
      "yandex.com",
      "ya.ru",
      "vk.com",
      "vk.me",
      "userapi.com",
      "ok.ru",
      "mail.ru",
      "gosuslugi.ru",
      "mos.ru",
      "nalog.ru",
      "sberbank.ru",
      "online.sberbank.ru",
      "tbank.ru",
      "tinkoff.ru",
      "vtb.ru",
      "alfabank.ru",
      "gazprombank.ru",
      "ozon.ru",
      "wildberries.ru",
      "wb.ru",
      "avito.ru",
      "2gis.ru",
      "kinopoisk.ru",
      "dzen.ru",
      "rutube.ru",
      "cbr.ru",
      "nspk.ru",
      "mirconnect.ru",
    )

  fun buildConfig(
    rawUri: String,
    includeClashApi: Boolean = true,
    dnsServer: String = "8.8.8.8",
    tunMtu: Int = 1400,
    bypassLan: Boolean = true,
    blockIpv6: Boolean = true,
    routingMode: RoutingMode = RoutingMode.GLOBAL,
    customWhitelistDomains: Set<String> = emptySet(),
  ): Result<String> = runCatching {
    val (proxyTarget, serverHost) = buildProxyOutbound(rawUri, tag = "proxy")
    val resolvedDns = dnsServer.trim().ifBlank { "8.8.8.8" }
    val clampedMtu = tunMtu.coerceIn(1280, 1500)

    val cleanedCustomWhitelist =
      customWhitelistDomains
        .map { it.trim().lowercase().removePrefix("https://").removePrefix("http://").substringBefore('/') }
        .filter { it.isNotBlank() && it.contains('.') }
        .distinct()

    val bypassSuffixes =
      when (routingMode) {
        RoutingMode.GLOBAL -> cleanedCustomWhitelist
        RoutingMode.RU_BYPASS -> (ruBaseSuffixes + cleanedCustomWhitelist).distinct()
        RoutingMode.WHITELIST -> (ruWhitelistSuffixes + cleanedCustomWhitelist).distinct()
      }

    val dnsServers =
      listOf(
        mapOf(
          "tag" to "dns-remote",
          "type" to "tcp",
          "server" to resolvedDns,
          "detour" to "proxy",
        ),
        mapOf(
          "tag" to "dns-local",
          "type" to "local",
        ),
      )

    val dnsRules = mutableListOf<Map<String, Any>>()
    if (!isIpLiteral(serverHost)) {
      dnsRules.add(
        mapOf(
          "domain" to listOf(serverHost),
          "server" to "dns-local",
        )
      )
    }
    if (bypassSuffixes.isNotEmpty()) {
      dnsRules.add(
        mapOf(
          "domain_suffix" to bypassSuffixes,
          "server" to "dns-local",
        )
      )
    }

    val dnsConfig =
      linkedMapOf<String, Any>(
        "servers" to dnsServers,
        "final" to "dns-remote",
        "strategy" to "ipv4_only",
        "independent_cache" to true,
      ).apply {
        if (dnsRules.isNotEmpty()) {
          put("rules", dnsRules)
        }
      }

    val tunAddresses =
      if (blockIpv6) {
        // Capture IPv6 default route in TUN so IPv6 doesn't leak, then fast-reject IPv6 in route rules
        // so apps like Telegram don't stall on dead IPv6 endpoints when VPS only supports IPv4.
        listOf("172.19.0.1/30", "fdfe:dcba:9876::1/126")
      } else {
        listOf("172.19.0.1/30", "fdfe:dcba:9876::1/126")
      }

    val tunInbound =
      linkedMapOf<String, Any>(
        "type" to "tun",
        "tag" to "tun-in",
        "address" to tunAddresses,
        "mtu" to clampedMtu,
        "auto_route" to true,
        "strict_route" to false,
        "stack" to "gvisor",
      )

    val directOutbound =
      mapOf(
        "type" to "direct",
        "tag" to "direct",
      )

    val routeRules =
      mutableListOf<Map<String, Any>>(
        mapOf("action" to "sniff"),
        mapOf("protocol" to "dns", "action" to "hijack-dns"),
      )
    if (blockIpv6) {
      routeRules.add(mapOf("ip_cidr" to listOf("::/0"), "action" to "reject"))
    }
    if (bypassLan) {
      routeRules.add(mapOf("ip_is_private" to true, "outbound" to "direct"))
    }
    if (bypassSuffixes.isNotEmpty()) {
      routeRules.add(
        mapOf(
          "domain_suffix" to bypassSuffixes,
          "outbound" to "direct",
        )
      )
    }

    val routeConfig =
      linkedMapOf<String, Any>(
        "rules" to routeRules,
        "default_domain_resolver" to "dns-local",
        "auto_detect_interface" to true,
        "final" to "proxy",
      )

    val isEndpoint = proxyTarget["type"] == "wireguard"
    val endpoints = if (isEndpoint) listOf(proxyTarget) else emptyList()
    val outbounds = if (isEndpoint) listOf(directOutbound) else listOf(proxyTarget, directOutbound)

    val root =
      linkedMapOf<String, Any>(
        "log" to mapOf("level" to "info", "timestamp" to true),
        "dns" to dnsConfig,
        "inbounds" to listOf(tunInbound),
        "outbounds" to outbounds,
        "route" to routeConfig,
      ).apply {
        if (endpoints.isNotEmpty()) {
          put("endpoints", endpoints)
        }
        if (includeClashApi) {
          put("experimental", mapOf("clash_api" to emptyMap<String, Any>()))
        }
      }

    @Suppress("UNCHECKED_CAST")
    val adapter = moshi.adapter<Map<String, Any>>(Map::class.java)
    adapter.toJson(root)
  }

  /**
   * Builds a multi-inbound headless sing-box configuration for real proxy throughput testing.
   * Each server gets its own local HTTP/SOCKS mixed inbound (127.0.0.1:port) routed to its proxy outbound/endpoint.
   */
  fun buildSpeedTestConfig(
    serversWithPorts: List<Pair<VpnServer, Int>>,
    dnsServer: String = "8.8.8.8",
  ): Result<String> = runCatching {
    require(serversWithPorts.isNotEmpty()) { "Нет серверов для проверки скорости" }

    val inbounds = mutableListOf<Map<String, Any>>()
    val outbounds = mutableListOf<Map<String, Any>>()
    val endpoints = mutableListOf<Map<String, Any>>()
    val rules = mutableListOf<Map<String, Any>>()
    val serverDomains = mutableSetOf<String>()

    serversWithPorts.forEachIndexed { index, (server, localPort) ->
      val (targetMap, host) = buildProxyOutbound(server.rawUri, tag = "proxy-$index")
      val inTag = "in-$index"
      inbounds.add(
        mapOf(
          "type" to "mixed",
          "tag" to inTag,
          "listen" to "127.0.0.1",
          "listen_port" to localPort,
        )
      )
      if (targetMap["type"] == "wireguard") {
        endpoints.add(targetMap)
      } else {
        outbounds.add(targetMap)
      }
      rules.add(
        mapOf(
          "inbound" to listOf(inTag),
          "outbound" to "proxy-$index",
        )
      )
      if (!isIpLiteral(host)) {
        serverDomains.add(host)
      }
    }

    outbounds.add(mapOf("type" to "direct", "tag" to "direct"))

    val dnsServers =
      listOf(
        mapOf(
          "tag" to "dns-remote",
          "type" to "tcp",
          "server" to dnsServer.trim().ifBlank { "8.8.8.8" },
          "detour" to "proxy-0",
        ),
        mapOf(
          "tag" to "dns-local",
          "type" to "local",
        ),
      )

    val dnsConfig =
      linkedMapOf<String, Any>(
        "servers" to dnsServers,
        "final" to "dns-local",
        "strategy" to "ipv4_only",
        "independent_cache" to true,
      )

    val root =
      linkedMapOf<String, Any>(
        "log" to mapOf("level" to "warn"),
        "dns" to dnsConfig,
        "inbounds" to inbounds,
        "outbounds" to outbounds,
        "route" to
          mapOf(
            "rules" to rules,
            "default_domain_resolver" to "dns-local",
            "final" to "direct",
          ),
      ).apply {
        if (endpoints.isNotEmpty()) {
          put("endpoints", endpoints)
        }
      }

    @Suppress("UNCHECKED_CAST")
    val adapter = moshi.adapter<Map<String, Any>>(Map::class.java)
    adapter.toJson(root)
  }

  fun buildProxyOutbound(rawUri: String, tag: String = "proxy"): Pair<Map<String, Any>, String> {
    val trimmed = cleanUri(rawUri)
    if (trimmed.isEmpty()) {
      throw IllegalArgumentException("У выбранного сервера отсутствует ключ подключения")
    }
    return when {
      trimmed.startsWith("vless://", ignoreCase = true) -> buildVlessOutbound(trimmed, tag)
      trimmed.startsWith("ss://", ignoreCase = true) -> buildShadowsocksOutbound(trimmed, tag)
      trimmed.startsWith("trojan://", ignoreCase = true) -> buildTrojanOutbound(trimmed, tag)
      trimmed.startsWith("vmess://", ignoreCase = true) -> buildVmessOutbound(trimmed, tag)
      trimmed.startsWith("hysteria2://", ignoreCase = true) ||
        trimmed.startsWith("hy2://", ignoreCase = true) -> buildHysteria2Outbound(trimmed, tag)
      trimmed.startsWith("hysteria://", ignoreCase = true) -> buildHysteriaV1Outbound(trimmed, tag)
      trimmed.startsWith("tuic://", ignoreCase = true) -> buildTuicOutbound(trimmed, tag)
      trimmed.startsWith("wireguard://", ignoreCase = true) ||
        trimmed.startsWith("wg://", ignoreCase = true) -> buildWireGuardEndpoint(trimmed, tag)
      trimmed.startsWith("anytls://", ignoreCase = true) -> buildAnyTlsOutbound(trimmed, tag)
      trimmed.startsWith("shadowtls://", ignoreCase = true) -> buildShadowTlsOutbound(trimmed, tag)
      trimmed.startsWith("socks://", ignoreCase = true) ||
        trimmed.startsWith("socks5://", ignoreCase = true) ||
        trimmed.startsWith("socks4://", ignoreCase = true) ||
        trimmed.startsWith("socks4a://", ignoreCase = true) -> buildSocksOutbound(trimmed, tag)
      trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true) -> buildHttpProxyOutbound(trimmed, tag)
      trimmed.startsWith("ssh://", ignoreCase = true) -> buildSshOutbound(trimmed, tag)
      else ->
        throw IllegalArgumentException(
          "Неподдерживаемая схема ключа. Поддерживаются: vless://, trojan://, vmess://, hysteria2://, hysteria://, tuic://, ss://, wireguard://, anytls://, shadowtls://, socks://, http://, ssh://"
        )
    }
  }

  private fun buildVlessOutbound(raw: String, tag: String): Pair<Map<String, Any>, String> {
    val (authorityPart, params) = splitAuthorityAndParams(raw)
    val atIdx = authorityPart.lastIndexOf('@')
    if (atIdx <= 0) {
      throw IllegalArgumentException("В VLESS-ключе отсутствует UUID или адрес сервера")
    }
    val uuid = decodeUrlComponent(authorityPart.substring(0, atIdx)).trim()
    if (uuid.isBlank()) {
      throw IllegalArgumentException("В VLESS-ключе отсутствует UUID")
    }
    val hostPortClean = authorityPart.substring(atIdx + 1).substringBefore('/').trim()
    val (host, port) = parseHostAndPort(hostPortClean, defaultPort = 443)

    val typeRaw = (params["type"] ?: "tcp").trim().lowercase()
    val rawSecurity = (params["security"] ?: "none").trim().lowercase()
    val security = if (rawSecurity == "xtls") "tls" else rawSecurity
    val sni = (params["sni"] ?: params["host"] ?: "").trim()
    val flowRaw = (params["flow"] ?: "").trim()
    val flow = flowRaw.removeSuffix("-udp443")

    val outbound =
      linkedMapOf<String, Any>(
        "type" to "vless",
        "tag" to tag,
        "server" to host,
        "server_port" to port,
        "uuid" to uuid,
      )

    if (flow.isNotBlank()) {
      outbound["flow"] = flow
    } else {
      val packetEncoding = params["packetEncoding"]?.trim()?.takeIf { it.isNotBlank() } ?: "xudp"
      outbound["packet_encoding"] = packetEncoding
    }

    if (security == "tls" || security == "reality") {
      outbound["tls"] = buildTlsBlock(security = security, host = host, sni = sni, params = params)
    }

    val transport = buildStreamTransport(typeRaw = typeRaw, security = security, params = params)
    if (transport != null) {
      outbound["transport"] = transport
    }

    return outbound to host
  }

  private fun buildTrojanOutbound(raw: String, tag: String): Pair<Map<String, Any>, String> {
    val (authorityPart, params) = splitAuthorityAndParams(raw)
    val atIdx = authorityPart.lastIndexOf('@')
    if (atIdx <= 0) {
      throw IllegalArgumentException("В Trojan-ключе отсутствует пароль или адрес сервера")
    }
    val password = decodeUrlComponent(authorityPart.substring(0, atIdx)).trim()
    if (password.isBlank()) {
      throw IllegalArgumentException("В Trojan-ключе отсутствует пароль")
    }
    val hostPortClean = authorityPart.substring(atIdx + 1).substringBefore('/').trim()
    val (host, port) = parseHostAndPort(hostPortClean, defaultPort = 443)

    val typeRaw = (params["type"] ?: "tcp").trim().lowercase()
    val security = (params["security"] ?: "tls").trim().lowercase()
    val sni = (params["sni"] ?: params["peer"] ?: params["host"] ?: "").trim()

    val outbound =
      linkedMapOf<String, Any>(
        "type" to "trojan",
        "tag" to tag,
        "server" to host,
        "server_port" to port,
        "password" to password,
      )

    if (security != "none") {
      outbound["tls"] = buildTlsBlock(security = security, host = host, sni = sni, params = params)
    }

    val transport = buildStreamTransport(typeRaw = typeRaw, security = security, params = params)
    if (transport != null) {
      outbound["transport"] = transport
    }

    return outbound to host
  }

  private fun buildVmessOutbound(raw: String, tag: String): Pair<Map<String, Any>, String> {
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
      val aidRaw = obj["aid"]
      val alterId =
        when (aidRaw) {
          is Number -> aidRaw.toInt()
          else -> aidRaw?.toString()?.toDoubleOrNull()?.toInt()
        }?.coerceAtLeast(0) ?: 0
      val security = obj["scy"]?.toString()?.trim()?.ifBlank { "auto" } ?: "auto"
      val net = obj["net"]?.toString()?.trim()?.lowercase()?.ifBlank { "tcp" } ?: "tcp"
      val typeHeader = obj["type"]?.toString()?.trim()?.lowercase().orEmpty()
      val wsHost = obj["host"]?.toString()?.trim().orEmpty()
      val path = obj["path"]?.toString()?.trim()?.ifBlank { "/" } ?: "/"
      val tlsFlag = obj["tls"]?.toString()?.trim()?.lowercase()?.ifBlank { "none" } ?: "none"
      val sni = obj["sni"]?.toString()?.trim()?.ifBlank { wsHost } ?: wsHost
      val fp = obj["fp"]?.toString()?.trim().orEmpty()
      val alpn = obj["alpn"]?.toString()?.trim().orEmpty()
      val insecure = obj["allowInsecure"]?.toString()?.trim().orEmpty()

      val outbound =
        linkedMapOf<String, Any>(
          "type" to "vmess",
          "tag" to tag,
          "server" to host,
          "server_port" to port,
          "uuid" to uuid,
          "security" to security,
          "alter_id" to alterId,
          "packet_encoding" to "xudp",
        )

      if (tlsFlag == "tls" || tlsFlag == "reality") {
        outbound["tls"] =
          buildTlsBlock(
            security = tlsFlag,
            host = host,
            sni = sni,
            params =
              mapOf(
                "fp" to fp,
                "alpn" to alpn,
                "allowInsecure" to insecure,
              ),
          )
      }

      val mappedParams =
        mutableMapOf(
          "host" to wsHost,
          "path" to path,
          "headerType" to typeHeader,
          "serviceName" to path,
          "alpn" to alpn,
        )
      val transport = buildStreamTransport(typeRaw = net, security = tlsFlag, params = mappedParams)
      if (transport != null) {
        outbound["transport"] = transport
      }

      return outbound to host
    }

    val (authorityPart, params) = splitAuthorityAndParams(raw)
    val atIdx = authorityPart.lastIndexOf('@')
    if (atIdx <= 0) {
      throw IllegalArgumentException("В VMess-ключе отсутствует UUID или адрес сервера")
    }
    val uuid = decodeUrlComponent(authorityPart.substring(0, atIdx)).trim()
    val hostPortClean = authorityPart.substring(atIdx + 1).substringBefore('/').trim()
    val (host, port) = parseHostAndPort(hostPortClean, defaultPort = 443)
    val security = (params["security"] ?: "tls").trim().lowercase()
    val typeRaw = (params["type"] ?: "tcp").trim().lowercase()
    val sni = (params["sni"] ?: params["host"] ?: "").trim()

    val outbound =
      linkedMapOf<String, Any>(
        "type" to "vmess",
        "tag" to tag,
        "server" to host,
        "server_port" to port,
        "uuid" to uuid,
        "security" to (params["encryption"] ?: "auto"),
        "alter_id" to (params["alterId"]?.toIntOrNull() ?: 0),
        "packet_encoding" to "xudp",
      )
    if (security == "tls" || security == "reality") {
      outbound["tls"] = buildTlsBlock(security = security, host = host, sni = sni, params = params)
    }
    buildStreamTransport(typeRaw = typeRaw, security = security, params = params)?.let {
      outbound["transport"] = it
    }
    return outbound to host
  }

  private fun buildHysteria2Outbound(raw: String, tag: String): Pair<Map<String, Any>, String> {
    val (authorityPart, params) = splitAuthorityAndParams(raw)
    val atIdx = authorityPart.lastIndexOf('@')
    if (atIdx <= 0) {
      throw IllegalArgumentException("В Hysteria2-ключе отсутствует пароль")
    }
    val password = decodeUrlComponent(authorityPart.substring(0, atIdx)).trim()
    val hostPortClean = authorityPart.substring(atIdx + 1).substringBefore('/').trim()
    val (host, port) = parseHostAndPort(hostPortClean, defaultPort = 443)

    val tls = buildBasicTlsBlock(host = host, params = params)

    val outbound =
      linkedMapOf<String, Any>(
        "type" to "hysteria2",
        "tag" to tag,
        "server" to host,
        "server_port" to port,
        "password" to password,
        "tls" to tls,
      )

    params["upmbps"]?.toIntOrNull()?.takeIf { it > 0 }?.let { outbound["up_mbps"] = it }
    params["downmbps"]?.toIntOrNull()?.takeIf { it > 0 }?.let { outbound["down_mbps"] = it }

    val obfsType = (params["obfs"] ?: "").trim().lowercase()
    val obfsPassword = (params["obfs-password"] ?: params["obfs_password"] ?: "").trim()
    if (obfsType == "salamander" && obfsPassword.isNotBlank()) {
      outbound["obfs"] =
        mapOf(
          "type" to "salamander",
          "password" to obfsPassword,
        )
    }

    return outbound to host
  }

  private fun buildHysteriaV1Outbound(raw: String, tag: String): Pair<Map<String, Any>, String> {
    val (authorityPart, params) = splitAuthorityAndParams(raw)
    val atIdx = authorityPart.lastIndexOf('@')
    val userAuth = if (atIdx > 0) decodeUrlComponent(authorityPart.substring(0, atIdx)).trim() else ""
    val hostPortClean =
      (if (atIdx >= 0) authorityPart.substring(atIdx + 1) else authorityPart)
        .substringBefore('/')
        .trim()
    val (host, port) = parseHostAndPort(hostPortClean, defaultPort = 443)

    val authStr = (params["auth"] ?: userAuth).trim()
    val upMbps = params["upmbps"]?.toIntOrNull()?.takeIf { it > 0 } ?: 100
    val downMbps = params["downmbps"]?.toIntOrNull()?.takeIf { it > 0 } ?: 100
    val tls = buildBasicTlsBlock(host = host, params = params, sniKey = "peer")

    val outbound =
      linkedMapOf<String, Any>(
        "type" to "hysteria",
        "tag" to tag,
        "server" to host,
        "server_port" to port,
        "up_mbps" to upMbps,
        "down_mbps" to downMbps,
        "tls" to tls,
      )
    if (authStr.isNotBlank()) {
      outbound["auth_str"] = authStr
    }
    val obfsParam = (params["obfsParam"] ?: params["obfs_param"] ?: "").trim()
    if (obfsParam.isNotBlank()) {
      outbound["obfs"] = obfsParam
    }
    return outbound to host
  }

  private fun buildTuicOutbound(raw: String, tag: String): Pair<Map<String, Any>, String> {
    val (authorityPart, params) = splitAuthorityAndParams(raw)
    val atIdx = authorityPart.lastIndexOf('@')
    if (atIdx <= 0) {
      throw IllegalArgumentException("В TUIC-ключе отсутствует uuid:password")
    }
    val userPass = authorityPart.substring(0, atIdx)
    val colonIdx = userPass.indexOf(':')
    val uuid =
      decodeUrlComponent(if (colonIdx >= 0) userPass.substring(0, colonIdx) else userPass).trim()
    val password =
      if (colonIdx >= 0) decodeUrlComponent(userPass.substring(colonIdx + 1)) else ""
    if (uuid.isBlank()) throw IllegalArgumentException("В TUIC-ключе отсутствует UUID")

    val hostPortClean = authorityPart.substring(atIdx + 1).substringBefore('/').trim()
    val (host, port) = parseHostAndPort(hostPortClean, defaultPort = 443)
    val tls = buildBasicTlsBlock(host = host, params = params)

    val outbound =
      linkedMapOf<String, Any>(
        "type" to "tuic",
        "tag" to tag,
        "server" to host,
        "server_port" to port,
        "uuid" to uuid,
        "password" to password,
        "congestion_control" to (params["congestion_control"] ?: "bbr").trim().lowercase(),
        "udp_relay_mode" to (params["udp_relay_mode"] ?: "native").trim().lowercase(),
        "tls" to tls,
      )

    return outbound to host
  }

  private fun buildWireGuardEndpoint(raw: String, tag: String): Pair<Map<String, Any>, String> {
    val (authorityPart, params) = splitAuthorityAndParams(raw)
    val atIdx = authorityPart.lastIndexOf('@')
    if (atIdx <= 0) {
      throw IllegalArgumentException("В WireGuard-ключе отсутствует приватный ключ (privateKey)")
    }
    val privateKey = decodeUrlComponent(authorityPart.substring(0, atIdx)).trim()
    if (privateKey.isBlank()) {
      throw IllegalArgumentException("В WireGuard-ключе пустой приватный ключ")
    }
    val hostPortClean = authorityPart.substring(atIdx + 1).substringBefore('/').trim()
    val (host, port) = parseHostAndPort(hostPortClean, defaultPort = 51820)

    val peerPubKey = (params["publickey"] ?: params["publicKey"] ?: params["pk"] ?: "").trim()
    if (peerPubKey.isBlank()) {
      throw IllegalArgumentException("В WireGuard-ключе отсутствует publickey пира")
    }

    val addressesRaw = (params["address"] ?: params["ip"] ?: "10.0.0.2/32")
      .split(',')
      .map { it.trim() }
      .filter { it.isNotEmpty() }
      .map { addr -> if (addr.contains('/')) addr else if (addr.contains(':')) "$addr/128" else "$addr/32" }
      .ifEmpty { listOf("10.0.0.2/32") }

    val peer =
      linkedMapOf<String, Any>(
        "address" to host,
        "port" to port,
        "public_key" to peerPubKey,
        "allowed_ips" to listOf("0.0.0.0/0", "::/0"),
      )

    val psk = (params["presharedkey"] ?: params["psk"] ?: params["pre_shared_key"] ?: "").trim()
    if (psk.isNotBlank()) {
      peer["pre_shared_key"] = psk
    }

    val reservedRaw = (params["reserved"] ?: "").trim()
    if (reservedRaw.isNotBlank()) {
      val reservedBytes =
        reservedRaw.split(',').mapNotNull { it.trim().toIntOrNull()?.coerceIn(0, 255) }
      if (reservedBytes.size == 3) {
        peer["reserved"] = reservedBytes
      }
    }

    val mtu = params["mtu"]?.toIntOrNull()?.coerceIn(1280, 1500) ?: 1420

    val endpoint =
      linkedMapOf<String, Any>(
        "type" to "wireguard",
        "tag" to tag,
        "address" to addressesRaw,
        "private_key" to privateKey,
        "mtu" to mtu,
        "peers" to listOf(peer),
      )

    return endpoint to host
  }

  private fun buildAnyTlsOutbound(raw: String, tag: String): Pair<Map<String, Any>, String> {
    val (authorityPart, params) = splitAuthorityAndParams(raw)
    val atIdx = authorityPart.lastIndexOf('@')
    if (atIdx <= 0) {
      throw IllegalArgumentException("В AnyTLS-ключе отсутствует пароль")
    }
    val password = decodeUrlComponent(authorityPart.substring(0, atIdx)).trim()
    val hostPortClean = authorityPart.substring(atIdx + 1).substringBefore('/').trim()
    val (host, port) = parseHostAndPort(hostPortClean, defaultPort = 443)

    val sni = (params["sni"] ?: params["host"] ?: "").trim()
    val tls = buildTlsBlock(security = "tls", host = host, sni = sni, params = params)

    val outbound =
      linkedMapOf<String, Any>(
        "type" to "anytls",
        "tag" to tag,
        "server" to host,
        "server_port" to port,
        "password" to password,
        "tls" to tls,
      )
    return outbound to host
  }

  private fun buildShadowTlsOutbound(raw: String, tag: String): Pair<Map<String, Any>, String> {
    val (authorityPart, params) = splitAuthorityAndParams(raw)
    val atIdx = authorityPart.lastIndexOf('@')
    if (atIdx <= 0) {
      throw IllegalArgumentException("В ShadowTLS-ключе отсутствует пароль")
    }
    val userRaw = authorityPart.substring(0, atIdx)
    val password = (tryDecodeBase64(userRaw) ?: decodeUrlComponent(userRaw)).trim()
    val hostPortClean = authorityPart.substring(atIdx + 1).substringBefore('/').trim()
    val (host, port) = parseHostAndPort(hostPortClean, defaultPort = 443)
    val version = (params["version"]?.toIntOrNull() ?: 3).coerceIn(1, 3)
    val sni = (params["sni"] ?: params["host"] ?: "").trim()
    val tls = buildTlsBlock(security = "tls", host = host, sni = sni, params = params)

    val outbound =
      linkedMapOf<String, Any>(
        "type" to "shadowtls",
        "tag" to tag,
        "server" to host,
        "server_port" to port,
        "version" to version,
        "password" to password,
        "tls" to tls,
      )
    return outbound to host
  }

  private fun buildSocksOutbound(raw: String, tag: String): Pair<Map<String, Any>, String> {
    val scheme = raw.substringBefore("://").lowercase()
    val (authorityPart, _) = splitAuthorityAndParams(raw)
    val atIdx = authorityPart.lastIndexOf('@')
    val hostPortClean =
      (if (atIdx >= 0) authorityPart.substring(atIdx + 1) else authorityPart)
        .substringBefore('/')
        .trim()
    val (host, port) = parseHostAndPort(hostPortClean, defaultPort = 1080)

    val version =
      when (scheme) {
        "socks4" -> "4"
        "socks4a" -> "4a"
        else -> "5"
      }

    val outbound =
      linkedMapOf<String, Any>(
        "type" to "socks",
        "tag" to tag,
        "server" to host,
        "server_port" to port,
        "version" to version,
      )

    if (atIdx > 0) {
      val credRaw = authorityPart.substring(0, atIdx)
      val decoded = tryDecodeBase64(credRaw)?.takeIf { it.contains(':') } ?: decodeUrlComponent(credRaw)
      val cIdx = decoded.indexOf(':')
      if (cIdx >= 0) {
        val user = decoded.substring(0, cIdx)
        val pass = decoded.substring(cIdx + 1)
        if (user.isNotEmpty()) outbound["username"] = user
        if (pass.isNotEmpty()) outbound["password"] = pass
      } else if (decoded.isNotEmpty()) {
        outbound["username"] = decoded
      }
    }

    return outbound to host
  }

  private fun buildHttpProxyOutbound(raw: String, tag: String): Pair<Map<String, Any>, String> {
    val isHttps = raw.startsWith("https://", ignoreCase = true)
    val (authorityPart, params) = splitAuthorityAndParams(raw)
    val atIdx = authorityPart.lastIndexOf('@')
    val hostPortClean =
      (if (atIdx >= 0) authorityPart.substring(atIdx + 1) else authorityPart)
        .substringBefore('/')
        .trim()
    val (host, port) = parseHostAndPort(hostPortClean, defaultPort = if (isHttps) 443 else 8080)

    val outbound =
      linkedMapOf<String, Any>(
        "type" to "http",
        "tag" to tag,
        "server" to host,
        "server_port" to port,
      )

    if (atIdx > 0) {
      val credRaw = decodeUrlComponent(authorityPart.substring(0, atIdx))
      val cIdx = credRaw.indexOf(':')
      if (cIdx >= 0) {
        val user = credRaw.substring(0, cIdx)
        val pass = credRaw.substring(cIdx + 1)
        if (user.isNotEmpty()) outbound["username"] = user
        if (pass.isNotEmpty()) outbound["password"] = pass
      } else if (credRaw.isNotEmpty()) {
        outbound["username"] = credRaw
      }
    }

    if (isHttps) {
      outbound["tls"] = buildBasicTlsBlock(host = host, params = params)
    }

    return outbound to host
  }

  private fun buildSshOutbound(raw: String, tag: String): Pair<Map<String, Any>, String> {
    val (authorityPart, params) = splitAuthorityAndParams(raw)
    val atIdx = authorityPart.lastIndexOf('@')
    if (atIdx <= 0) {
      throw IllegalArgumentException("В SSH-ключе отсутствует имя пользователя (user@host:port)")
    }
    val credRaw = decodeUrlComponent(authorityPart.substring(0, atIdx))
    val cIdx = credRaw.indexOf(':')
    val user = (if (cIdx >= 0) credRaw.substring(0, cIdx) else credRaw).trim()
    val password = if (cIdx >= 0) credRaw.substring(cIdx + 1) else ""
    if (user.isBlank()) throw IllegalArgumentException("В SSH-ключе пустое имя пользователя")

    val hostPortClean = authorityPart.substring(atIdx + 1).substringBefore('/').trim()
    val (host, port) = parseHostAndPort(hostPortClean, defaultPort = 22)

    val outbound =
      linkedMapOf<String, Any>(
        "type" to "ssh",
        "tag" to tag,
        "server" to host,
        "server_port" to port,
        "user" to user,
      )
    if (password.isNotEmpty()) {
      outbound["password"] = password
    }
    val privateKey = (params["pk"] ?: params["private_key"] ?: "").trim()
    if (privateKey.isNotEmpty()) {
      outbound["private_key"] = privateKey
    }
    return outbound to host
  }

  private fun buildBasicTlsBlock(
    host: String,
    params: Map<String, String>,
    sniKey: String = "sni",
  ): Map<String, Any> {
    val sni = (params[sniKey] ?: params["sni"] ?: "").trim()
    val insecureFlag = (params["allowInsecure"] ?: params["allow_insecure"] ?: params["insecure"] ?: "").trim().lowercase()
    val tls = linkedMapOf<String, Any>("enabled" to true)
    val effectiveSni = sni.ifBlank { if (!isIpLiteral(host)) host else "" }
    if (effectiveSni.isNotBlank()) {
      tls["server_name"] = effectiveSni
    }
    if (insecureFlag == "1" || insecureFlag == "true" || insecureFlag == "yes") {
      tls["insecure"] = true
    }
    val alpnList = params["alpn"].orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }
    if (alpnList.isNotEmpty()) {
      tls["alpn"] = alpnList
    }
    return tls
  }

  private fun buildTlsBlock(
    security: String,
    host: String,
    sni: String,
    params: Map<String, String>,
  ): Map<String, Any> {
    val tls = linkedMapOf<String, Any>("enabled" to true)
    val effectiveSni = sni.ifBlank { if (!isIpLiteral(host)) host else "" }
    if (effectiveSni.isNotBlank()) {
      tls["server_name"] = effectiveSni
    }
    val alpnRaw = params["alpn"].orEmpty()
    val alpnList = alpnRaw.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    if (alpnList.isNotEmpty()) {
      tls["alpn"] = alpnList
    }
    val insecureFlag =
      (params["allowInsecure"] ?: params["allow_insecure"] ?: params["insecure"] ?: "").trim().lowercase()
    if (insecureFlag == "1" || insecureFlag == "true" || insecureFlag == "yes") {
      tls["insecure"] = true
    }

    val fp = (params["fp"] ?: "").trim()
    if (fp.isNotBlank() || security == "reality") {
      tls["utls"] =
        mapOf(
          "enabled" to true,
          "fingerprint" to fp.ifBlank { "chrome" },
        )
    }

    if (security == "reality") {
      val pbk = (params["pbk"] ?: "").trim()
      if (pbk.isBlank()) {
        throw IllegalArgumentException("В Reality-ключе отсутствует публичный ключ (pbk)")
      }
      val sid = (params["sid"] ?: "").trim()
      tls["reality"] =
        linkedMapOf<String, Any>(
          "enabled" to true,
          "public_key" to pbk,
          "short_id" to sid,
        )
    }
    return tls
  }

  private fun buildStreamTransport(
    typeRaw: String,
    security: String,
    params: Map<String, String>,
  ): Map<String, Any>? {
    val extraParams = extractXhttpExtraParams(params["extra"])
    val wsHost = (params["host"] ?: extraParams["host"] ?: "").trim()
    val hostList = wsHost.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    val rawPath = (params["path"] ?: extraParams["path"] ?: "/").trim().ifBlank { "/" }
    val normalizedPath = if (rawPath.startsWith("/")) rawPath else "/$rawPath"

    return when (typeRaw) {
      "", "tcp", "raw" -> {
        val headerType = (params["headerType"] ?: "").trim().lowercase()
        if (headerType == "http") {
          linkedMapOf<String, Any>(
            "type" to "http",
            "method" to (params["method"]?.trim()?.ifBlank { "GET" } ?: "GET"),
            "path" to normalizedPath,
          ).apply {
            if (hostList.isNotEmpty()) {
              put("host", hostList)
            }
          }
        } else {
          null
        }
      }
      "ws", "websocket" -> {
        val (cleanPath, maxEarlyData) = splitEarlyDataFromPath(normalizedPath)
        linkedMapOf<String, Any>(
          "type" to "ws",
          "path" to cleanPath,
        ).apply {
          if (wsHost.isNotBlank()) {
            put("headers", mapOf("Host" to wsHost))
          }
          if (maxEarlyData != null && maxEarlyData > 0) {
            put("max_early_data", maxEarlyData)
            put("early_data_header_name", "Sec-WebSocket-Protocol")
          }
        }
      }
      "httpupgrade" -> {
        linkedMapOf<String, Any>(
          "type" to "httpupgrade",
          "path" to normalizedPath,
        ).apply {
          if (hostList.isNotEmpty()) {
            put("host", hostList.first())
          }
        }
      }
      "http", "h2", "h3" -> {
        linkedMapOf<String, Any>(
          "type" to "http",
          "path" to normalizedPath,
        ).apply {
          if (hostList.isNotEmpty()) {
            put("host", hostList)
          }
          params["method"]?.trim()?.takeIf { it.isNotBlank() }?.let { put("method", it) }
        }
      }
      "xhttp", "splithttp" -> {
        val mode = (params["mode"] ?: "").trim().lowercase()
        val alpn = (params["alpn"] ?: "").trim().lowercase()
        val preferHttpUpgrade =
          (mode == "stream-up" || mode == "packet-up") &&
            security != "reality" &&
            !alpn.contains("h2")
        if (preferHttpUpgrade) {
          linkedMapOf<String, Any>(
            "type" to "httpupgrade",
            "path" to normalizedPath,
          ).apply {
            if (hostList.isNotEmpty()) {
              put("host", hostList.first())
            }
          }
        } else {
          linkedMapOf<String, Any>(
            "type" to "http",
            "path" to normalizedPath,
          ).apply {
            if (hostList.isNotEmpty()) {
              put("host", hostList)
            }
          }
        }
      }
      "grpc" -> {
        val serviceName = (params["serviceName"] ?: params["service_name"] ?: "").trim()
        linkedMapOf<String, Any>(
          "type" to "grpc",
          "service_name" to serviceName,
        )
      }
      "quic" -> mapOf("type" to "quic")
      else ->
        throw IllegalArgumentException("Неподдерживаемый транспорт: $typeRaw")
    }
  }

  private fun extractXhttpExtraParams(rawExtra: String?): Map<String, String> {
    if (rawExtra.isNullOrBlank() || !rawExtra.trimStart().startsWith("{")) return emptyMap()
    return runCatching {
      @Suppress("UNCHECKED_CAST")
      val obj = moshi.adapter<Map<String, Any?>>(Map::class.java).fromJson(rawExtra) ?: return emptyMap()
      val result = mutableMapOf<String, String>()
      obj["path"]?.toString()?.takeIf { it.isNotBlank() }?.let { result["path"] = it }
      obj["host"]?.toString()?.takeIf { it.isNotBlank() }?.let { result["host"] = it }
      result
    }.getOrDefault(emptyMap())
  }

  private fun buildShadowsocksOutbound(raw: String, tag: String): Pair<Map<String, Any>, String> {
    val withoutScheme = raw.substringAfter("://")
    val withoutFragment = withoutScheme.substringBefore("#")
    val queryIdx = withoutFragment.indexOf('?')
    val mainPart =
      if (queryIdx >= 0) withoutFragment.substring(0, queryIdx) else withoutFragment
    val rawQuery =
      if (queryIdx >= 0) withoutFragment.substring(queryIdx + 1) else ""

    val (methodInfo, hostPortPart) =
      if (mainPart.contains("@")) {
        val atIdx = mainPart.lastIndexOf('@')
        val userPart = mainPart.substring(0, atIdx)
        val decodedCreds =
          tryDecodeBase64(userPart)
            ?.takeIf { it.contains(":") }
            ?: decodeUrlComponent(userPart)
        decodedCreds to mainPart.substring(atIdx + 1)
      } else {
        val decodedFull =
          tryDecodeBase64(mainPart)
            ?: throw IllegalArgumentException("Некорректный Base64 в ключе Shadowsocks")
        val atIdx = decodedFull.lastIndexOf('@')
        if (atIdx <= 0) {
          throw IllegalArgumentException("В ключе ss:// не найден адрес host:port")
        }
        decodedFull.substring(0, atIdx) to decodedFull.substring(atIdx + 1)
      }

    val colonIdx = methodInfo.indexOf(':')
    if (colonIdx <= 0) {
      throw IllegalArgumentException("В ключе ss:// отсутствует метод шифрования или пароль")
    }
    val method = methodInfo.substring(0, colonIdx).trim()
    val password = methodInfo.substring(colonIdx + 1)
    if (method.isBlank() || password.isEmpty()) {
      throw IllegalArgumentException("В ключе ss:// пустой метод или пароль")
    }

    val hostPortClean = hostPortPart.trim().trimEnd('/')
    val (host, port) = parseHostAndPort(hostPortClean, defaultPort = null)

    val outbound =
      linkedMapOf<String, Any>(
        "type" to "shadowsocks",
        "tag" to tag,
        "server" to host,
        "server_port" to port,
        "method" to method,
        "password" to password,
      )

    val params = parseQueryParams(rawQuery)
    val pluginRaw = params["plugin"]?.trim().orEmpty()
    if (pluginRaw.isNotBlank()) {
      val semiIdx = pluginRaw.indexOf(';')
      if (semiIdx > 0) {
        outbound["plugin"] = pluginRaw.substring(0, semiIdx).trim()
        outbound["plugin_opts"] = pluginRaw.substring(semiIdx + 1).trim()
      } else {
        outbound["plugin"] = pluginRaw
      }
    }

    return outbound to host
  }

  private fun splitAuthorityAndParams(raw: String): Pair<String, Map<String, String>> {
    val withoutFragment = raw.substringAfter("://").substringBefore("#")
    val queryStart = withoutFragment.indexOf('?')
    val authorityPart =
      if (queryStart >= 0) withoutFragment.substring(0, queryStart) else withoutFragment
    val rawQuery =
      if (queryStart >= 0) withoutFragment.substring(queryStart + 1) else ""
    return authorityPart to parseQueryParams(rawQuery)
  }

  private fun splitEarlyDataFromPath(rawPath: String): Pair<String, Int?> {
    val qIdx = rawPath.indexOf('?')
    if (qIdx < 0) return rawPath to null
    val pathOnly = rawPath.substring(0, qIdx).ifBlank { "/" }
    val query = rawPath.substring(qIdx + 1)
    val edMatch = Regex("""(?:^|&)ed=(\d+)""").find(query)
    val edValue = edMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
    return if (edValue != null) {
      pathOnly to edValue
    } else {
      rawPath to null
    }
  }

  private fun parseHostAndPort(hostPort: String, defaultPort: Int?): Pair<String, Int> {
    if (hostPort.isBlank()) throw IllegalArgumentException("Не указан адрес сервера")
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

  private fun isIpLiteral(host: String): Boolean {
    val clean = host.trim().removePrefix("[").removeSuffix("]")
    val ipv4Regex = Regex("""^\d{1,3}(\.\d{1,3}){3}$""")
    if (ipv4Regex.matches(clean)) return true
    return clean.contains(':')
  }
}
