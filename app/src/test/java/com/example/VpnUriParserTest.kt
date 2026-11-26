package com.example

import com.example.model.ClientSource
import com.example.model.VpnProtocol
import com.example.vpn.VpnUriParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets
import java.util.Base64

class VpnUriParserTest {

  @Test
  fun `parses Hiddify VLESS URI accurately`() {
    val uri =
      "vless://11111111-2222-3333-4444-555555555555@de1.netconnect.io:443?type=ws&security=tls&sni=cdn.netconnect.io&fp=chrome#Hiddify-DE"
    val result = VpnUriParser.parse(uri)
    assertTrue(result.isSuccess)
    val cfg = result.getOrThrow()
    assertEquals(VpnProtocol.VLESS, cfg.protocol)
    assertEquals(ClientSource.HIDDIFY, cfg.suggestedSource)
    assertEquals("de1.netconnect.io", cfg.host)
    assertEquals(443, cfg.port)
    assertEquals("Hiddify-DE", cfg.suggestedName)
  }

  @Test
  fun `parses Outline Shadowsocks SIP002 URI accurately`() {
    val uri =
      "ss://Y2hhY2hhMjAtaWV0Zi1wb2x5MTMwNTpzZWNyZXRwYXNz@nl1.outline.example:8388/#Outline-NL"
    val result = VpnUriParser.parse(uri)
    assertTrue(result.isSuccess)
    val cfg = result.getOrThrow()
    assertEquals(VpnProtocol.SHADOWSOCKS, cfg.protocol)
    assertEquals(ClientSource.OUTLINE, cfg.suggestedSource)
    assertEquals("nl1.outline.example", cfg.host)
    assertEquals(8388, cfg.port)
    assertEquals("Outline-NL", cfg.suggestedName)
  }

  @Test
  fun `parses Trojan URI accurately`() {
    val uri =
      "trojan://superSecretPass@tr.netconnect.io:8443?type=ws&security=tls&sni=tr.netconnect.io#Trojan-FI"
    val result = VpnUriParser.parse(uri)
    assertTrue(result.isSuccess)
    val cfg = result.getOrThrow()
    assertEquals(VpnProtocol.TROJAN, cfg.protocol)
    assertEquals("tr.netconnect.io", cfg.host)
    assertEquals(8443, cfg.port)
    assertEquals("Trojan-FI", cfg.suggestedName)
    assertEquals("ws", cfg.transport)
  }

  @Test
  fun `parses VMess Base64 JSON URI accurately`() {
    val json =
      """{"v":"2","ps":"VMess-Tokyo","add":"jp.netconnect.io","port":"443","id":"11111111-2222-3333-4444-555555555555","aid":"0","net":"ws","host":"cdn.jp.net","path":"/ws","tls":"tls"}"""
    val b64 = Base64.getEncoder().encodeToString(json.toByteArray(StandardCharsets.UTF_8))
    val result = VpnUriParser.parse("vmess://$b64")
    assertTrue(result.isSuccess)
    val cfg = result.getOrThrow()
    assertEquals(VpnProtocol.VMESS, cfg.protocol)
    assertEquals(ClientSource.V2RAY, cfg.suggestedSource)
    assertEquals("jp.netconnect.io", cfg.host)
    assertEquals(443, cfg.port)
    assertEquals("VMess-Tokyo", cfg.suggestedName)
  }

  @Test
  fun `parses Hysteria2 and TUIC URIs accurately`() {
    val hy2 = VpnUriParser.parse("hy2://hy2pass@hy.netconnect.io:443?obfs=salamander&obfs-password=abc&sni=hy.netconnect.io#Hy2-NL")
    assertTrue(hy2.isSuccess)
    assertEquals(VpnProtocol.HYSTERIA2, hy2.getOrThrow().protocol)
    assertEquals("Hy2-NL", hy2.getOrThrow().suggestedName)

    val tuic = VpnUriParser.parse("tuic://11111111-2222-3333-4444-555555555555:tuicpass@tu.netconnect.io:8443?congestion_control=bbr#TUIC-DE")
    assertTrue(tuic.isSuccess)
    assertEquals(VpnProtocol.TUIC, tuic.getOrThrow().protocol)
    assertEquals("tu.netconnect.io", tuic.getOrThrow().host)
    assertEquals(8443, tuic.getOrThrow().port)
  }

  @Test
  fun `parses VLESS xhttp with unescaped extra JSON and headerType http`() {
    val xhttpUri =
      "vless://11111111-2222-3333-4444-555555555555@xhttp.example.com:443" +
        "?type=xhttp&mode=auto&path=/api/v1&host=cdn.xhttp.example.com&security=reality" +
        "&pbk=AbCdEfGhIjKlMnOpQrStUvWxYz0123456789ABCDEFG&sni=www.microsoft.com" +
        "&extra={\"xPaddingBytes\":\"100-1000\"}#VLESS-XHTTP"
    val res1 = VpnUriParser.parse(xhttpUri)
    assertTrue(res1.isSuccess)
    assertEquals(VpnProtocol.VLESS, res1.getOrThrow().protocol)
    assertEquals("xhttp.example.com", res1.getOrThrow().host)
    assertEquals("http (xhttp)", res1.getOrThrow().transport)

    val httpHeaderUri =
      "vless://11111111-2222-3333-4444-555555555555@tcphttp.example.com:80" +
        "?type=tcp&headerType=http&host=cdn.example.com&path=/get#TCP-HTTP"
    val res2 = VpnUriParser.parse(httpHeaderUri)
    assertTrue(res2.isSuccess)
    assertEquals("http", res2.getOrThrow().transport)
  }

  @Test
  fun `parses Hysteria1, WireGuard, AnyTLS, ShadowTLS, SOCKS, HTTP, and SSH URIs`() {
    val hy1 = VpnUriParser.parse("hysteria://hy1.example.com:443?auth=sec123&upmbps=20&downmbps=100#Hy1")
    assertTrue(hy1.isSuccess)
    assertEquals(VpnProtocol.HYSTERIA, hy1.getOrThrow().protocol)

    val wg = VpnUriParser.parse("wg://cHJpdmF0ZWtleQ==@wg.example.com:51820?publickey=cHVibGlja2V5&address=10.66.66.2/32&mtu=1420#WG-FI")
    assertTrue(wg.isSuccess)
    assertEquals(VpnProtocol.WIREGUARD, wg.getOrThrow().protocol)
    assertEquals(51820, wg.getOrThrow().port)

    val anytls = VpnUriParser.parse("anytls://pass123@any.example.com:443?sni=any.example.com#AnyTLS")
    assertTrue(anytls.isSuccess)
    assertEquals(VpnProtocol.ANYTLS, anytls.getOrThrow().protocol)

    val stls = VpnUriParser.parse("shadowtls://stpass@st.example.com:443?sni=cdn.example.com&version=3#ShadowTLS")
    assertTrue(stls.isSuccess)
    assertEquals(VpnProtocol.SHADOWTLS, stls.getOrThrow().protocol)

    val socks = VpnUriParser.parse("socks://u1:p1@socks.example.com:1080#Socks5")
    assertTrue(socks.isSuccess)
    assertEquals(VpnProtocol.SOCKS, socks.getOrThrow().protocol)

    val httpProxy = VpnUriParser.parse("http://u2:p2@http.example.com:8080#HttpProxy")
    assertTrue(httpProxy.isSuccess)
    assertEquals(VpnProtocol.HTTP_PROXY, httpProxy.getOrThrow().protocol)
    assertEquals(8080, httpProxy.getOrThrow().port)

    val ssh = VpnUriParser.parse("ssh://root:toor@ssh.example.com:22#SSH-Tunnel")
    assertTrue(ssh.isSuccess)
    assertEquals(VpnProtocol.SSH, ssh.getOrThrow().protocol)
  }

  @Test
  fun `formats Mbps speeds cleanly`() {
    assertEquals("—", VpnUriParser.formatSpeedMbps(-1L))
    assertTrue(VpnUriParser.formatSpeedMbps(1_250_000L).contains("Мбит/с"))
    assertTrue(VpnUriParser.formatSpeedMbps(64_000L).contains("Кбит/с"))
  }

  @Test
  fun `rejects unsupported URI schemes`() {
    val result = VpnUriParser.parse("ftp://example.com:21")
    assertTrue(result.isFailure)
  }
}
