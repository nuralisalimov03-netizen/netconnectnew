package com.example.vpn

import java.net.InetSocketAddress
import java.net.Socket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object TcpPingTester {
  suspend fun measureTcpPingMs(host: String, port: Int, timeoutMs: Int = 3500): Int =
    withContext(Dispatchers.IO) {
      if (host.isBlank() || port !in 1..65535) return@withContext -1
      val startNs = System.nanoTime()
      runCatching {
        Socket().use { socket ->
          socket.connect(InetSocketAddress(host.trim(), port), timeoutMs)
        }
        val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).toInt()
        elapsedMs.coerceIn(1, 9999)
      }.getOrDefault(-1)
    }
}
