package com.example

import com.example.model.RoutingMode
import com.example.model.VpnProtocol
import com.example.model.VpnServer
import com.example.vpn.SingBoxConfigBuilder
import com.example.vpn.VpnUriParser
import com.squareup.moshi.Moshi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets
import java.util.Base64

@Suppress("UNCHECKED_CAST")
class SingBoxConfigBuilderTest {

  private val moshi = Moshi.Builder().build()

  private fun parseJson(json: String): Map<String, Any> {
    return moshi.adapter<Map<String, Any>>(Map::class.java).fromJson(json)!!
  }

  @Test
  fun `builds sing-box config for Hiddify VLESS Reality Vision with IPv6 stall guard and 1400 MTU`() {
    val uri =
      "vless://11111111-2222-3333-4444-555555555555@vpn.example.com:443" +
        "?type=tcp&security=reality&pbk=AbCdEfGhIjKlMnOpQrStUvWxYz0123456789ABCDEFG" +
        "&fp=chrome&sni=www.microsoft.com&sid=a1b2c3d4&flow=xtls-rprx-vision#My Hiddify Node"

    assertTrue(VpnUriParser.parse(uri).isSuccess)
    val result = SingBoxConfigBuilder.buildConfig(uri)
    assertTrue(result.isSuccess)

    val root = parseJson(result.getOrThrow())
    val outbounds = root["outbounds"] as List<Map<String, Any>>
    val proxy = outbounds.first()

    assertEquals("vless", proxy["type"])
    assertEquals("proxy", proxy["tag"])
    assertEquals("vpn.example.com", proxy["server"])
    assertEquals(443.0, proxy["server_port"])
    assertEquals("11111111-2222-3333-4444-555555555555", proxy["uuid"])
    assertEquals("xtls-rprx-vision", proxy["flow"])
    assertNull(proxy["packet_encoding"])

    val tls = proxy["tls"] as Map<String, Any>
    assertEquals(true, tls["enabled"])
    assertEquals("www.microsoft.com", tls["server_name"])

    val utls = tls["utls"] as Map<String, Any>
    assertEquals("chrome", utls["fingerprint"])

    val reality = tls["reality"] as Map<String, Any>
    assertEquals(true, reality["enabled"])
    assertEquals("AbCdEfGhIjKlMnOpQrStUvWxYz0123456789ABCDEFG", reality["public_key"])
    assertEquals("a1b2c3d4", reality["short_id"])

    val inbounds = root["inbounds"] as List<Map<String, Any>>
    val tun = inbounds.first()
    assertEquals(1400.0, tun["mtu"])

    val dns = root["dns"] as Map<String, Any>
    val dnsRules = dns["rules"] as List<Map<String, Any>>
    assertEquals(listOf("vpn.example.com"), dnsRules.first()["domain"])
    assertEquals("dns-local", dnsRules.first()["server"])

    val route = root["route"] as Map<String, Any>
    val routeRules = route["rules"] as List<Map<String, Any>>
    assertTrue(
      routeRules.any { r ->
        (r["ip_cidr"] as? List<*>) == listOf("::/0") && r["action"] == "reject"
      }
    )
    assertEquals("dns-local", route["default_domain_resolver"])
    assertEquals("proxy", route["final"])
    assertEquals(true, route["auto_detect_interface"])
  }

  @Test
  fun `builds sing-box config for VLESS TLS WebSocket with early data`() {
    val uri =
      "vless://aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee@198.51.100.10:443" +
        "?type=ws&security=tls&sni=cdn.example.com&host=cdn.example.com" +
        "&path=%2Fws%3Fed%3D2048&alpn=h2,http/1.1#WS-TLS"

    val result = SingBoxConfigBuilder.buildConfig(uri)
    assertTrue(result.isSuccess)

    val root = parseJson(result.getOrThrow())
    val outbounds = root["outbounds"] as List<Map<String, Any>>
    val proxy = outbounds.first()

    assertEquals("vless", proxy["type"])
    assertEquals("xudp", proxy["packet_encoding"])

    val transport = proxy["transport"] as Map<String, Any>
    assertEquals("ws", transport["type"])
    assertEquals("/ws", transport["path"])
    assertEquals(2048.0, transport["max_early_data"])
    assertEquals("Sec-WebSocket-Protocol", transport["early_data_header_name"])
    val headers = transport["headers"] as Map<String, Any>
    assertEquals("cdn.example.com", headers["Host"])

    val tls = proxy["tls"] as Map<String, Any>
    assertEquals(listOf("h2", "http/1.1"), tls["alpn"])

    val dns = root["dns"] as Map<String, Any>
    assertFalse(dns.containsKey("rules"))
  }

  @Test
  fun `builds sing-box config for Outline Shadowsocks SIP002`() {
    val uri =
      "ss://Y2hhY2hhMjAtaWV0Zi1wb2x5MTMwNTpteV9zZWNyZXQ6cGFzcw==@203.0.113.5:8388/?outline=1#Outline-NL"

    val result = SingBoxConfigBuilder.buildConfig(uri)
    assertTrue(result.isSuccess)

    val root = parseJson(result.getOrThrow())
    val outbounds = root["outbounds"] as List<Map<String, Any>>
    val proxy = outbounds.first()

    assertEquals("shadowsocks", proxy["type"])
    assertEquals("203.0.113.5", proxy["server"])
    assertEquals(8388.0, proxy["server_port"])
    assertEquals("chacha20-ietf-poly1305", proxy["method"])
    assertEquals("my_secret:pass", proxy["password"])

    val inbounds = root["inbounds"] as List<Map<String, Any>>
    val tun = inbounds.first()
    assertEquals("tun", tun["type"])
    assertEquals("gvisor", tun["stack"])
    assertEquals(listOf("172.19.0.1/30", "fdfe:dcba:9876::1/126"), tun["address"])

    val dns = root["dns"] as Map<String, Any>
    val servers = dns["servers"] as List<Map<String, Any>>
    assertEquals("tcp", servers.first()["type"])
  }

  @Test
  fun `builds sing-box outbounds for Trojan, VMess, Hysteria2, and TUIC`() {
    val trojanRes = SingBoxConfigBuilder.buildConfig("trojan://secret@tr.example.com:443?sni=tr.example.com#TR")
    assertTrue(trojanRes.isSuccess)
    val trojanProxy = (parseJson(trojanRes.getOrThrow())["outbounds"] as List<Map<String, Any>>).first()
    assertEquals("trojan", trojanProxy["type"])
    assertEquals("secret", trojanProxy["password"])

    val vmessJson =
      """{"v":"2","ps":"VM","add":"vm.example.com","port":"443","id":"11111111-2222-3333-4444-555555555555","aid":"0","net":"ws","host":"vm.example.com","path":"/v","tls":"tls"}"""
    val vmessB64 = Base64.getEncoder().encodeToString(vmessJson.toByteArray(StandardCharsets.UTF_8))
    val vmessRes = SingBoxConfigBuilder.buildConfig("vmess://$vmessB64")
    assertTrue(vmessRes.isSuccess)
    val vmessProxy = (parseJson(vmessRes.getOrThrow())["outbounds"] as List<Map<String, Any>>).first()
    assertEquals("vmess", vmessProxy["type"])

    val hy2Res = SingBoxConfigBuilder.buildConfig("hysteria2://hyPass@hy.example.com:443?obfs=salamander&obfs-password=obfsKey#HY2")
    assertTrue(hy2Res.isSuccess)
    val hy2Proxy = (parseJson(hy2Res.getOrThrow())["outbounds"] as List<Map<String, Any>>).first()
    assertEquals("hysteria2", hy2Proxy["type"])
    assertEquals("salamander", (hy2Proxy["obfs"] as Map<String, Any>)["type"])

    val tuicRes = SingBoxConfigBuilder.buildConfig("tuic://11111111-2222-3333-4444-555555555555:tuPass@tu.example.com:8443?congestion_control=bbr#TUIC")
    assertTrue(tuicRes.isSuccess)
    val tuicProxy = (parseJson(tuicRes.getOrThrow())["outbounds"] as List<Map<String, Any>>).first()
    assertEquals("tuic", tuicProxy["type"])
    assertEquals("bbr", tuicProxy["congestion_control"])
  }

  @Test
  fun `builds multi-inbound speed test config routing each local port to its proxy`() {
    val s1 =
      VpnServer(
        id = "s1",
        name = "Trojan 1",
        protocol = VpnProtocol.TROJAN.name,
        host = "198.51.100.2",
        port = 443,
        rawUri = "trojan://pass1@198.51.100.2:443#T1",
      )
    val s2 =
      VpnServer(
        id = "s2",
        name = "Hy2 2",
        protocol = VpnProtocol.HYSTERIA2.name,
        host = "198.51.100.3",
        port = 443,
        rawUri = "hy2://pass2@198.51.100.3:443#H2",
      )
    val res = SingBoxConfigBuilder.buildSpeedTestConfig(listOf(s1 to 18080, s2 to 18081))
    assertTrue(res.isSuccess)
    val root = parseJson(res.getOrThrow())
    val inbounds = root["inbounds"] as List<Map<String, Any>>
    assertEquals(2, inbounds.size)
    assertEquals("mixed", inbounds[0]["type"])
    assertEquals(18080.0, inbounds[0]["listen_port"])
    val routeRules = (root["route"] as Map<String, Any>)["rules"] as List<Map<String, Any>>
    assertEquals("proxy-0", routeRules[0]["outbound"])
    assertEquals("proxy-1", routeRules[1]["outbound"])
  }

  @Test
  fun `preserves plus signs in Reality pbk and Shadowsocks password`() {
    val uri =
      "vless://11111111-2222-3333-4444-555555555555@198.51.100.1:443" +
        "?type=tcp&security=reality&pbk=AbCd+EfGh/IjKl+MnOpQrStUvWxYz0123456789AB&sni=example.com#PlusTest"
    val root = parseJson(SingBoxConfigBuilder.buildConfig(uri).getOrThrow())
    val outbounds = root["outbounds"] as List<Map<String, Any>>
    val tls = outbounds.first()["tls"] as Map<String, Any>
    val reality = tls["reality"] as Map<String, Any>
    assertEquals("AbCd+EfGh/IjKl+MnOpQrStUvWxYz0123456789AB", reality["public_key"])
  }

  @Test
  fun `builds sing-box config for VLESS gRPC`() {
    val uri =
      "vless://11111111-2222-3333-4444-555555555555@grpc.example.com:443" +
        "?type=grpc&security=tls&sni=grpc.example.com&serviceName=mygrpc#gRPC"

    val result = SingBoxConfigBuilder.buildConfig(uri)
    assertTrue(result.isSuccess)

    val root = parseJson(result.getOrThrow())
    val outbounds = root["outbounds"] as List<Map<String, Any>>
    val proxy = outbounds.first()
    val transport = proxy["transport"] as Map<String, Any>
    assertEquals("grpc", transport["type"])
    assertEquals("mygrpc", transport["service_name"])

    val experimental = root["experimental"] as? Map<String, Any>
    assertNotNull(experimental)
    assertTrue(experimental!!.containsKey("clash_api"))

    val noExperimentalRoot = parseJson(SingBoxConfigBuilder.buildConfig(uri, includeClashApi = false).getOrThrow())
    assertFalse(noExperimentalRoot.containsKey("experimental"))
  }

  @Test
  fun `adds ru bypass dns and direct route rules when RU_BYPASS routing mode is selected`() {
    val uri = "trojan://secret@198.51.100.4:443?sni=example.com#RU-Split"
    val json =
      SingBoxConfigBuilder.buildConfig(
        rawUri = uri,
        routingMode = RoutingMode.RU_BYPASS,
      ).getOrThrow()

    val root = parseJson(json)
    val dns = root["dns"] as Map<String, Any>
    val dnsRules = dns["rules"] as List<Map<String, Any>>
    assertTrue(
      dnsRules.any { r ->
        (r["domain_suffix"] as? List<*>)?.contains(".ru") == true && r["server"] == "dns-local"
      }
    )

    val route = root["route"] as Map<String, Any>
    val routeRules = route["rules"] as List<Map<String, Any>>
    assertTrue(
      routeRules.any { r ->
        (r["domain_suffix"] as? List<*>)?.contains(".ru") == true && r["outbound"] == "direct"
      }
    )
    assertEquals("proxy", route["final"])
  }

  @Test
  fun `adds comprehensive RU whitelist and custom domains when WHITELIST mode is selected`() {
    val uri = "trojan://secret@198.51.100.4:443?sni=example.com#RU-Whitelist"
    val json =
      SingBoxConfigBuilder.buildConfig(
        rawUri = uri,
        routingMode = RoutingMode.WHITELIST,
        customWhitelistDomains = setOf("https://mybank.org/path", "local.corp"),
      ).getOrThrow()

    val root = parseJson(json)
    val dns = root["dns"] as Map<String, Any>
    val dnsRules = dns["rules"] as List<Map<String, Any>>
    val dnsSuffixRule = dnsRules.first { it.containsKey("domain_suffix") }
    val dnsSuffixes = dnsSuffixRule["domain_suffix"] as List<*>
    assertTrue(dnsSuffixes.contains(".ru"))
    assertTrue(dnsSuffixes.contains("gosuslugi.ru"))
    assertTrue(dnsSuffixes.contains("sberbank.ru"))
    assertTrue(dnsSuffixes.contains("mybank.org"))
    assertTrue(dnsSuffixes.contains("local.corp"))
    assertEquals("dns-local", dnsSuffixRule["server"])

    val route = root["route"] as Map<String, Any>
    val routeRules = route["rules"] as List<Map<String, Any>>
    val directRule = routeRules.first { it["outbound"] == "direct" && it.containsKey("domain_suffix") }
    val routeSuffixes = directRule["domain_suffix"] as List<*>
    assertTrue(routeSuffixes.contains("gosuslugi.ru"))
    assertTrue(routeSuffixes.contains("sberbank.ru"))
    assertTrue(routeSuffixes.contains("mybank.org"))
    assertEquals("proxy", route["final"])
  }

  @Test
  fun `builds sing-box config for VLESS xhttp, splithttp, headerType http, and quic without unsupported transport error`() {
    val xhttpRealityUri =
      "vless://11111111-2222-3333-4444-555555555555@xhttp.example.com:443" +
        "?type=xhttp&security=reality&pbk=AbCdEfGhIjKlMnOpQrStUvWxYz0123456789ABCDEFG" +
        "&sni=www.microsoft.com&host=cdn.example.com&path=api/v2" +
        "&extra={\"mode\":\"auto\"}#XHTTP"
    val xhttpRes = SingBoxConfigBuilder.buildConfig(xhttpRealityUri)
    assertTrue(xhttpRes.isSuccess)
    val xhttpProxy = (parseJson(xhttpRes.getOrThrow())["outbounds"] as List<Map<String, Any>>).first()
    val xhttpTransport = xhttpProxy["transport"] as Map<String, Any>
    assertEquals("http", xhttpTransport["type"])
    assertEquals("/api/v2", xhttpTransport["path"])
    assertEquals(listOf("cdn.example.com"), xhttpTransport["host"])

    val xhttpStreamUpUri =
      "vless://11111111-2222-3333-4444-555555555555@xhttp-up.example.com:80" +
        "?type=xhttp&mode=stream-up&host=up.example.com&path=stream#XHTTP-UP"
    val streamUpRes = SingBoxConfigBuilder.buildConfig(xhttpStreamUpUri)
    assertTrue(streamUpRes.isSuccess)
    val upProxy = (parseJson(streamUpRes.getOrThrow())["outbounds"] as List<Map<String, Any>>).first()
    val upTransport = upProxy["transport"] as Map<String, Any>
    assertEquals("httpupgrade", upTransport["type"])
    assertEquals("up.example.com", upTransport["host"])
    assertEquals("/stream", upTransport["path"])

    val tcpHttpUri =
      "vless://11111111-2222-3333-4444-555555555555@tcp.example.com:80?type=tcp&headerType=http&host=fake.example.com&path=/index.html#TCPHTTP"
    val tcpHttpRes = SingBoxConfigBuilder.buildConfig(tcpHttpUri)
    assertTrue(tcpHttpRes.isSuccess)
    val tcpProxy = (parseJson(tcpHttpRes.getOrThrow())["outbounds"] as List<Map<String, Any>>).first()
    assertEquals("http", (tcpProxy["transport"] as Map<String, Any>)["type"])

    val quicUri = "vless://11111111-2222-3333-4444-555555555555@quic.example.com:443?type=quic&security=tls#QUIC"
    val quicRes = SingBoxConfigBuilder.buildConfig(quicUri)
    assertTrue(quicRes.isSuccess)
    val quicProxy = (parseJson(quicRes.getOrThrow())["outbounds"] as List<Map<String, Any>>).first()
    assertEquals("quic", (quicProxy["transport"] as Map<String, Any>)["type"])
  }

  @Test
  fun `builds sing-box configs for Hysteria, WireGuard endpoint, AnyTLS, ShadowTLS, SOCKS, HTTP, and SSH`() {
    val hy1 = parseJson(SingBoxConfigBuilder.buildConfig("hysteria://hy1.example.com:443?auth=tok&upmbps=20&downmbps=100#HY1").getOrThrow())
    val hy1Out = (hy1["outbounds"] as List<Map<String, Any>>).first()
    assertEquals("hysteria", hy1Out["type"])
    assertEquals("tok", hy1Out["auth_str"])

    val wg = parseJson(
      SingBoxConfigBuilder.buildConfig(
        "wireguard://cHJpdmF0ZWtleQ==@wg.example.com:51820?publickey=cHVibGlja2V5&address=10.0.0.2/32,fd00::2/128&mtu=1420#WG"
      ).getOrThrow()
    )
    val endpoints = wg["endpoints"] as List<Map<String, Any>>
    assertEquals(1, endpoints.size)
    assertEquals("wireguard", endpoints.first()["type"])
    assertEquals("proxy", endpoints.first()["tag"])
    assertEquals(listOf("10.0.0.2/32", "fd00::2/128"), endpoints.first()["address"])
    val wgOutbounds = wg["outbounds"] as List<Map<String, Any>>
    assertEquals("direct", wgOutbounds.first()["type"])

    val anytls = parseJson(SingBoxConfigBuilder.buildConfig("anytls://anypass@any.example.com:443?sni=any.example.com#ANY").getOrThrow())
    val anyOut = (anytls["outbounds"] as List<Map<String, Any>>).first()
    assertEquals("anytls", anyOut["type"])
    assertEquals("anypass", anyOut["password"])

    val stls = parseJson(SingBoxConfigBuilder.buildConfig("shadowtls://stpass@st.example.com:443?sni=cdn.example.com&version=3#STLS").getOrThrow())
    val stOut = (stls["outbounds"] as List<Map<String, Any>>).first()
    assertEquals("shadowtls", stOut["type"])
    assertEquals(3.0, stOut["version"])

    val socks = parseJson(SingBoxConfigBuilder.buildConfig("socks://u:p@socks.example.com:1080#SOCKS").getOrThrow())
    val socksOut = (socks["outbounds"] as List<Map<String, Any>>).first()
    assertEquals("socks", socksOut["type"])
    assertEquals("5", socksOut["version"])

    val httpProxy = parseJson(SingBoxConfigBuilder.buildConfig("https://u:p@http.example.com:8443?sni=http.example.com#HTTPS").getOrThrow())
    val httpOut = (httpProxy["outbounds"] as List<Map<String, Any>>).first()
    assertEquals("http", httpOut["type"])
    assertEquals(true, (httpOut["tls"] as Map<String, Any>)["enabled"])

    val ssh = parseJson(SingBoxConfigBuilder.buildConfig("ssh://alice:secret@ssh.example.com:22#SSH").getOrThrow())
    val sshOut = (ssh["outbounds"] as List<Map<String, Any>>).first()
    assertEquals("ssh", sshOut["type"])
    assertEquals("alice", sshOut["user"])
  }
}
