package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.ActiveSession
import com.example.model.AppConfig
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.VpnServer
import com.example.ui.liquidGlassBorder
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCoral
import com.example.ui.theme.StatusGreen
import com.example.vpn.VpnUriParser

@Composable
fun AdminDashboardTab(
  serversState: UiState<List<VpnServer>>,
  sessionsState: UiState<List<ActiveSession>>,
  usersState: UiState<List<UserProfile>>,
  appConfig: AppConfig,
  isBusy: Boolean,
  isSpeedTesting: Boolean,
  speedTestStatus: String?,
  onMeasureAllSpeeds: () -> Unit,
  onToggleMaintenanceQuick: (Boolean) -> Unit,
  onTerminateAllSessions: (List<ActiveSession>) -> Unit,
  onClearDisconnectedSessions: (List<ActiveSession>) -> Unit,
) {
  val servers = (serversState as? UiState.Success)?.data.orEmpty()
  val sessions = (sessionsState as? UiState.Success)?.data.orEmpty()
  val users = (usersState as? UiState.Success)?.data.orEmpty()

  val activeServers = servers.filter { it.active }
  val activeSessions = sessions.filter { it.status == "CONNECTED" || it.status == "CONNECTING" }
  val blockedUsersCount = users.count { it.blocked }
  val totalTraffic = users.sumOf { it.totalBytesRx + it.totalBytesTx }
  val testedPings = servers.mapNotNull { srv -> srv.pingMs.takeIf { it >= 0 } }
  val avgPing = if (testedPings.isNotEmpty()) testedPings.average().toInt() else -1

  val topServers =
    servers
      .sortedWith(compareByDescending<VpnServer> { it.speedBps }.thenBy { if (it.pingMs < 0) Int.MAX_VALUE else it.pingMs })
      .take(5)
  val topUsers = users.sortedByDescending { it.totalBytesRx + it.totalBytesTx }.take(5)

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        DashboardKpiBox(
          label = "Онлайн сессий",
          value = activeSessions.size.toString(),
          modifier = Modifier.weight(1f),
        )
        DashboardKpiBox(
          label = "Серверы",
          value = "${activeServers.size}/${servers.size}",
          modifier = Modifier.weight(1f),
        )
        DashboardKpiBox(
          label = "Ср. пинг",
          value = if (avgPing >= 0) "$avgPing мс" else "—",
          modifier = Modifier.weight(1f),
        )
      }
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        DashboardKpiBox(
          label = "Пользователи",
          value = users.size.toString(),
          modifier = Modifier.weight(1f),
        )
        DashboardKpiBox(
          label = "Заблокировано",
          value = blockedUsersCount.toString(),
          modifier = Modifier.weight(1f),
        )
        DashboardKpiBox(
          label = "Общий трафик",
          value = VpnUriParser.formatBytes(totalTraffic),
          modifier = Modifier.weight(1f),
        )
      }
    }

    item {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        border = liquidGlassBorder(MaterialTheme.colorScheme.primary),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text("Быстрые действия", style = MaterialTheme.typography.titleMedium)

          Button(
            onClick = onMeasureAllSpeeds,
            enabled = !isSpeedTesting && servers.isNotEmpty(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_measure_all_speeds_button"),
          ) {
            if (isSpeedTesting) {
              CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
              )
            } else {
              Icon(Icons.Rounded.Speed, contentDescription = null)
            }
            Spacer(Modifier.width(8.dp))
            Text(if (isSpeedTesting) "Замер скорости…" else "Проверить скорость и пинг всех серверов")
          }

          if (!speedTestStatus.isNullOrBlank()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = speedTestStatus,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
              )
              LinearProgressIndicator(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)))
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.weight(1f),
            ) {
              Icon(
                imageVector = Icons.Rounded.Build,
                contentDescription = null,
                tint = if (appConfig.maintenanceMode) StatusAmber else MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Column {
                Text("Технический перерыв", style = MaterialTheme.typography.bodyLarge)
                Text(
                  text = if (appConfig.maintenanceMode) "Включен (доступ закрыт)" else "Выключен (штатная работа)",
                  style = MaterialTheme.typography.labelSmall,
                  color = if (appConfig.maintenanceMode) StatusAmber else StatusGreen,
                )
              }
            }
            Switch(
              checked = appConfig.maintenanceMode,
              enabled = !isBusy,
              onCheckedChange = onToggleMaintenanceQuick,
              modifier = Modifier.testTag("dashboard_maintenance_switch"),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedButton(
              onClick = { onTerminateAllSessions(sessions) },
              enabled = !isBusy && activeSessions.isNotEmpty(),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusCoral),
              border = BorderStroke(1.dp, StatusCoral.copy(alpha = 0.5f)),
              modifier = Modifier.weight(1f).height(48.dp),
            ) {
              Icon(Icons.Rounded.StopCircle, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("Стоп все (${activeSessions.size})", maxLines = 1)
            }
            OutlinedButton(
              onClick = { onClearDisconnectedSessions(sessions) },
              enabled = !isBusy && sessions.any { it.status == "DISCONNECTED" },
              modifier = Modifier.weight(1f).height(48.dp),
            ) {
              Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("Очистить архив", maxLines = 1)
            }
          }
        }
      }
    }

    if (topServers.isNotEmpty()) {
      item { Text("Топ серверов по скорости", style = MaterialTheme.typography.titleMedium) }
      items(topServers, key = { "top_srv_${it.id}" }) { srv ->
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(Modifier.weight(1f)) {
              Text(srv.name, style = MaterialTheme.typography.titleSmall)
              Text(
                text = "${srv.protocolEnum.displayName} • ${srv.region}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              if (srv.speedBps > 0L) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                  Icon(Icons.Rounded.Bolt, contentDescription = null, tint = StatusGreen, modifier = Modifier.size(14.dp))
                  Text(
                    text = VpnUriParser.formatSpeedMbps(srv.speedBps),
                    style = MaterialTheme.typography.labelMedium,
                    color = StatusGreen,
                  )
                }
              }
              Text(
                text = if (srv.pingMs >= 0) "${srv.pingMs} мс" else "—",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }
      }
    }

    if (topUsers.isNotEmpty()) {
      item {
        Spacer(Modifier.height(4.dp))
        Text("Топ пользователей по трафику", style = MaterialTheme.typography.titleMedium)
      }
      items(topUsers, key = { "top_usr_${it.id}" }) { user ->
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(Modifier.weight(1f)) {
              Text(user.displayName, style = MaterialTheme.typography.titleSmall)
              Text(
                text = user.email.ifBlank { user.userId },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Text(
              text = VpnUriParser.formatBytes(user.totalBytesRx + user.totalBytesTx),
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }
    }

    item { Spacer(Modifier.height(24.dp)) }
  }
}

@Composable
private fun DashboardKpiBox(label: String, value: String, modifier: Modifier = Modifier) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceVariant,
    modifier = modifier,
  ) {
    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
      Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}
