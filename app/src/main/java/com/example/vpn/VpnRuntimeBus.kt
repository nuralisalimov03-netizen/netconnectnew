package com.example.vpn

import com.example.model.VpnConnectionState
import com.example.model.VpnProtocol
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class VpnRuntimeStatus(
  val connectionState: VpnConnectionState = VpnConnectionState.DISCONNECTED,
  val activeServerId: String = "",
  val activeServerName: String = "",
  val activeProtocol: VpnProtocol = VpnProtocol.VLESS,
  val elapsedSeconds: Long = 0L,
  val rxBytesPerSec: Long = 0L,
  val txBytesPerSec: Long = 0L,
  val peakRxBytesPerSec: Long = 0L,
  val peakTxBytesPerSec: Long = 0L,
  val rxHistory: List<Long> = emptyList(),
  val txHistory: List<Long> = emptyList(),
  val sessionBytesRx: Long = 0L,
  val sessionBytesTx: Long = 0L,
  val errorMessage: String? = null,
  val coreLogs: List<String> = emptyList(),
)

object VpnRuntimeBus {
  private const val MAX_HISTORY_SAMPLES = 24
  private val _status = MutableStateFlow(VpnRuntimeStatus())
  val status: StateFlow<VpnRuntimeStatus> = _status.asStateFlow()

  fun setConnecting(serverId: String, serverName: String, protocol: VpnProtocol) {
    _status.value =
      VpnRuntimeStatus(
        connectionState = VpnConnectionState.CONNECTING,
        activeServerId = serverId,
        activeServerName = serverName,
        activeProtocol = protocol,
        errorMessage = null,
        coreLogs = emptyList(),
      )
  }

  fun setConnected(serverId: String, serverName: String, protocol: VpnProtocol) {
    _status.update {
      it.copy(
        connectionState = VpnConnectionState.CONNECTED,
        activeServerId = serverId,
        activeServerName = serverName,
        activeProtocol = protocol,
        errorMessage = null,
      )
    }
  }

  fun updateTelemetry(
    elapsedSeconds: Long,
    rxBytesPerSec: Long,
    txBytesPerSec: Long,
    sessionBytesRx: Long,
    sessionBytesTx: Long,
  ) {
    _status.update { current ->
      val nextRxHist = (current.rxHistory + rxBytesPerSec).takeLast(MAX_HISTORY_SAMPLES)
      val nextTxHist = (current.txHistory + txBytesPerSec).takeLast(MAX_HISTORY_SAMPLES)
      current.copy(
        elapsedSeconds = elapsedSeconds,
        rxBytesPerSec = rxBytesPerSec,
        txBytesPerSec = txBytesPerSec,
        peakRxBytesPerSec = maxOf(current.peakRxBytesPerSec, rxBytesPerSec),
        peakTxBytesPerSec = maxOf(current.peakTxBytesPerSec, txBytesPerSec),
        rxHistory = nextRxHist,
        txHistory = nextTxHist,
        sessionBytesRx = sessionBytesRx,
        sessionBytesTx = sessionBytesTx,
      )
    }
  }

  fun appendCoreLog(line: String) {
    val clean = line.trim()
    if (clean.isEmpty()) return
    _status.update { current ->
      val updated = (current.coreLogs + clean).takeLast(40)
      current.copy(coreLogs = updated)
    }
  }

  fun setDisconnected(error: String? = null) {
    _status.update { current ->
      VpnRuntimeStatus(
        connectionState = VpnConnectionState.DISCONNECTED,
        errorMessage = error,
        coreLogs = current.coreLogs,
      )
    }
  }

  fun clearError() {
    _status.update { it.copy(errorMessage = null) }
  }
}
