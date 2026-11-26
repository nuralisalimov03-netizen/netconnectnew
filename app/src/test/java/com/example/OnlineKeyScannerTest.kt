package com.example

import com.example.vpn.OnlineKeyScanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets
import java.util.Base64

class OnlineKeyScannerTest {

  @Test
  fun `extracts multiple proxy protocols from raw mixed feed and ignores non-proxy links`() {
    val raw =
      """
      # Comment line
      https://github.com/some/repo
      vless://11111111-2222-3333-4444-555555555555@vless.example.com:443?type=tcp&security=tls#VLESS-1
      trojan://pass@tr.example.com:443?sni=tr.example.com#TR-1
      hy2://pass2@hy.example.com:8443?sni=hy.example.com#HY-2
      ss://Y2hhY2hhMjAtaWV0Zi1wb2x5MTMwNTpwYXNz@ss.example.com:8388#SS-1
      """.trimIndent()

    val extracted = OnlineKeyScanner.extractUrisFromPayload(raw, includePlainHttpLines = false)
    assertEquals(4, extracted.size)
    assertTrue(extracted.any { it.startsWith("vless://") })
    assertTrue(extracted.any { it.startsWith("trojan://") })
    assertTrue(extracted.any { it.startsWith("hy2://") })
    assertTrue(extracted.any { it.startsWith("ss://") })
    assertFalse(extracted.any { it.contains("github.com") })
  }

  @Test
  fun `decodes base64 subscription payload cleanly`() {
    val plain =
      listOf(
        "vless://aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee@b64.example.com:443?security=tls#B64-VLESS",
        "trojan://secret@b64tr.example.com:443#B64-TR",
      ).joinToString("\n")
    val encoded = Base64.getEncoder().encodeToString(plain.toByteArray(StandardCharsets.UTF_8))

    val extracted = OnlineKeyScanner.extractUrisFromPayload(encoded)
    assertEquals(2, extracted.size)
    assertTrue(extracted[0].startsWith("vless://"))
    assertTrue(extracted[1].startsWith("trojan://"))
  }
}
