package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.ActiveSession
import com.example.model.AdminRecord
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCoral
import com.example.ui.theme.StatusGreen
import com.example.vpn.VpnUriParser

private enum class UserFilterMode(val label: String) {
  ALL("Все"),
  ONLINE("Онлайн"),
  BLOCKED("Заблокированы"),
  ADMINS("Админы"),
}

@Composable
fun AdminUsersTab(
  sessionsState: UiState<List<ActiveSession>>,
  usersState: UiState<List<UserProfile>>,
  adminsList: List<AdminRecord>,
  isBusy: Boolean,
  onBlockUser: (UserProfile, Boolean, String) -> Unit,
  onSetUserQuota: (UserProfile, Long) -> Unit,
  onResetUserTraffic: (UserProfile) -> Unit,
  onTerminateSession: (ActiveSession) -> Unit,
  onGrantAdmin: (String, String, () -> Unit) -> Unit,
  onRevokeAdmin: (AdminRecord) -> Unit,
  onNotify: (String) -> Unit,
) {
  val sessions = (sessionsState as? UiState.Success)?.data.orEmpty()
  val users = (usersState as? UiState.Success)?.data.orEmpty()
  val adminUids = remember(adminsList) { adminsList.map { it.uid }.toSet() }
  val onlineUids =
    remember(sessions) {
      sessions.filter { it.status == "CONNECTED" || it.status == "CONNECTING" }.map { it.userId }.toSet()
    }

  var searchQuery by remember { mutableStateOf("") }
  var filterMode by remember { mutableStateOf(UserFilterMode.ALL) }
  var blockingTarget by remember { mutableStateOf<UserProfile?>(null) }
  var quotaTarget by remember { mutableStateOf<UserProfile?>(null) }
  val clipboard = LocalClipboardManager.current

  val filteredUsers =
    remember(users, searchQuery, filterMode, adminUids, onlineUids) {
      val q = searchQuery.trim().lowercase()
      users.filter { u ->
        val uid = u.userId.ifBlank { u.id }
        val matchesQ =
          q.isBlank() ||
            u.email.lowercase().contains(q) ||
            u.displayName.lowercase().contains(q) ||
            uid.lowercase().contains(q)
        val matchesFilter =
          when (filterMode) {
            UserFilterMode.ALL -> true
            UserFilterMode.ONLINE -> onlineUids.contains(uid)
            UserFilterMode.BLOCKED -> u.blocked
            UserFilterMode.ADMINS -> adminUids.contains(uid)
          }
        matchesQ && matchesFilter
      }
    }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Text("Активные подключения (${sessions.size})", style = MaterialTheme.typography.titleMedium)
    }

    if (sessions.isEmpty()) {
      item {
        Text(
          text = "Нет зафиксированных сессий.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    } else {
      items(sessions.take(25), key = { it.id }) { s ->
        val statusColor =
          when (s.status) {
            "CONNECTED" -> StatusGreen
            "CONNECTING" -> StatusAmber
            else -> MaterialTheme.colorScheme.onSurfaceVariant
          }
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(s.userEmail.ifBlank { s.userId }, style = MaterialTheme.typography.titleSmall)
                Text(s.status, style = MaterialTheme.typography.labelSmall, color = statusColor)
              }
              Text(
                text = "${s.serverName} • ${s.protocol}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = "↓ ${VpnUriParser.formatSpeed(s.rxBytesPerSec)} / ↑ ${VpnUriParser.formatSpeed(s.txBytesPerSec)} • Сессия: ${VpnUriParser.formatBytes(s.sessionBytesRx + s.sessionBytesTx)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            if (s.status == "CONNECTED" || s.status == "CONNECTING") {
              IconButton(
                onClick = { onTerminateSession(s) },
                modifier = Modifier.size(48.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.StopCircle,
                  contentDescription = "Завершить сессию",
                  tint = StatusCoral,
                )
              }
            }
          }
        }
      }
    }

    item {
      Spacer(Modifier.height(6.dp))
      Text("Управление пользователями (${users.size})", style = MaterialTheme.typography.titleMedium)
    }

    item {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          label = { Text("Поиск (email, имя или UID)") },
          leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          UserFilterMode.entries.forEach { mode ->
            FilterChip(
              selected = filterMode == mode,
              onClick = { filterMode = mode },
              label = { Text(mode.label) },
            )
          }
        }
      }
    }

    items(filteredUsers, key = { it.id }) { u ->
      val uid = u.userId.ifBlank { u.id }
      val isUserAdmin = adminUids.contains(uid)
      val adminRecord = adminsList.firstOrNull { it.uid == uid }

      Surface(
        shape = RoundedCornerShape(16.dp),
        color =
          if (u.blocked) StatusCoral.copy(alpha = 0.12f)
          else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.62f),
        border =
          if (u.blocked) BorderStroke(1.dp, StatusCoral.copy(alpha = 0.55f))
          else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(Modifier.weight(1f)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(u.displayName, style = MaterialTheme.typography.titleMedium)
                if (isUserAdmin) {
                  Icon(
                    Icons.Rounded.AdminPanelSettings,
                    contentDescription = "Админ",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                  )
                }
                if (u.blocked) {
                  Text("БЛОК", style = MaterialTheme.typography.labelSmall, color = StatusCoral)
                }
              }
              Text(
                text = u.email.ifBlank { uid },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              if (u.lastConnectedServer.isNotBlank()) {
                Text(
                  text = "Последний сервер: ${u.lastConnectedServer}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              if (u.blocked && u.blockReason.isNotBlank()) {
                Text(
                  text = "Причина: ${u.blockReason}",
                  style = MaterialTheme.typography.labelSmall,
                  color = StatusCoral,
                )
              }
            }
            Column(horizontalAlignment = Alignment.End) {
              Text(
                text = "↓ ${VpnUriParser.formatBytes(u.totalBytesRx)}",
                style = MaterialTheme.typography.labelMedium,
                color = StatusGreen,
              )
              Text(
                text = "↑ ${VpnUriParser.formatBytes(u.totalBytesTx)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = if (u.trafficLimitMb > 0L) "Квота: ${u.trafficLimitMb} МБ" else "Безлимит",
                style = MaterialTheme.typography.labelSmall,
                color = if (u.trafficLimitMb > 0L) StatusAmber else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedButton(
              onClick = {
                clipboard.setText(AnnotatedString(uid))
                onNotify("UID скопирован")
              },
              modifier = Modifier.height(40.dp),
            ) {
              Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
              Spacer(Modifier.width(4.dp))
              Text("UID")
            }

            OutlinedButton(
              enabled = !isBusy,
              onClick = {
                if (u.blocked) onBlockUser(u, false, "") else blockingTarget = u
              },
              modifier = Modifier.height(40.dp),
            ) {
              Icon(
                imageVector = if (u.blocked) Icons.Rounded.CheckCircle else Icons.Rounded.Block,
                contentDescription = null,
                tint = if (u.blocked) StatusGreen else StatusCoral,
                modifier = Modifier.size(15.dp),
              )
              Spacer(Modifier.width(4.dp))
              Text(if (u.blocked) "Разблок." else "Блокировать")
            }

            OutlinedButton(
              enabled = !isBusy,
              onClick = { quotaTarget = u },
              modifier = Modifier.height(40.dp),
            ) {
              Icon(Icons.Rounded.DataUsage, contentDescription = null, modifier = Modifier.size(15.dp))
              Spacer(Modifier.width(4.dp))
              Text("Квота")
            }

            OutlinedButton(
              enabled = !isBusy,
              onClick = { onResetUserTraffic(u) },
              modifier = Modifier.height(40.dp),
            ) {
              Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(15.dp))
              Spacer(Modifier.width(4.dp))
              Text("Сброс")
            }

            OutlinedButton(
              enabled = !isBusy,
              onClick = {
                if (adminRecord != null) {
                  onRevokeAdmin(adminRecord)
                } else {
                  onGrantAdmin(uid, u.email.ifBlank { uid }) {}
                }
              },
              modifier = Modifier.height(40.dp),
            ) {
              Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(15.dp))
              Spacer(Modifier.width(4.dp))
              Text(if (isUserAdmin) "Снять админа" else "Сделать админом")
            }
          }
        }
      }
    }
    item { Spacer(Modifier.height(24.dp)) }
  }

  blockingTarget?.let { target ->
    var reason by remember { mutableStateOf("Нарушение правил использования NetConnect") }
    AlertDialog(
      onDismissRequest = { blockingTarget = null },
      title = { Text("Заблокировать пользователя") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(target.email.ifBlank { target.userId }, style = MaterialTheme.typography.bodyMedium)
          OutlinedTextField(
            value = reason,
            onValueChange = { reason = it },
            label = { Text("Причина блокировки") },
            maxLines = 3,
            modifier = Modifier.fillMaxWidth().testTag("block_reason_input"),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onBlockUser(target, true, reason)
            blockingTarget = null
          }
        ) {
          Text("Заблокировать")
        }
      },
      dismissButton = {
        TextButton(onClick = { blockingTarget = null }) { Text("Отмена") }
      },
    )
  }

  quotaTarget?.let { target ->
    var quotaText by remember { mutableStateOf(target.trafficLimitMb.toString()) }
    AlertDialog(
      onDismissRequest = { quotaTarget = null },
      title = { Text("Квота трафика (МБ)") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "Укажите лимит в МБ для ${target.email.ifBlank { target.userId }}. 0 = безлимит.",
            style = MaterialTheme.typography.bodyMedium,
          )
          OutlinedTextField(
            value = quotaText,
            onValueChange = { quotaText = it.filter { ch -> ch.isDigit() } },
            label = { Text("Лимит (МБ)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0L to "Безлимит", 1024L to "1 ГБ", 5120L to "5 ГБ", 10240L to "10 ГБ").forEach { (mb, lbl) ->
              FilterChip(
                selected = quotaText.toLongOrNull() == mb,
                onClick = { quotaText = mb.toString() },
                label = { Text(lbl) },
              )
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val mb = quotaText.toLongOrNull() ?: 0L
            onSetUserQuota(target, mb)
            quotaTarget = null
          }
        ) {
          Text("Сохранить")
        }
      },
      dismissButton = {
        TextButton(onClick = { quotaTarget = null }) { Text("Отмена") }
      },
    )
  }
}
