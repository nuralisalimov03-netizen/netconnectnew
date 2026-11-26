package com.example.ui.admin

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import com.example.model.AuditLog
import com.example.model.BroadcastMessage
import com.example.model.BroadcastPriority
import com.example.model.UiState
import com.example.ui.theme.StatusCoral
import java.text.SimpleDateFormat
import java.util.Locale

private enum class AuditCategory(val label: String) {
  ALL("Все"),
  SERVERS("Серверы"),
  USERS("Пользователи"),
  SESSIONS("Сессии"),
  CONFIG_OTA("Конфиг / OTA"),
  ADMIN("Админы"),
}

@Composable
fun AdminBroadcastAndAuditTab(
  broadcastsState: UiState<List<BroadcastMessage>>,
  auditLogsState: UiState<List<AuditLog>>,
  isBusy: Boolean,
  onSendBroadcast: (String, String, BroadcastPriority, () -> Unit) -> Unit,
  onToggleBroadcast: (BroadcastMessage) -> Unit,
  onDeleteBroadcast: (BroadcastMessage) -> Unit,
  onNotify: (String) -> Unit,
) {
  var title by remember { mutableStateOf("") }
  var message by remember { mutableStateOf("") }
  var priority by remember { mutableStateOf(BroadcastPriority.INFO) }
  var logSearch by remember { mutableStateOf("") }
  var logCategory by remember { mutableStateOf(AuditCategory.ALL) }

  val broadcasts = (broadcastsState as? UiState.Success)?.data.orEmpty()
  val logs = (auditLogsState as? UiState.Success)?.data.orEmpty()
  val dateFormat = remember { SimpleDateFormat("dd.MM HH:mm:ss", Locale.getDefault()) }
  val clipboard = LocalClipboardManager.current

  val filteredLogs =
    remember(logs, logSearch, logCategory) {
      val q = logSearch.trim().lowercase()
      logs.filter { log ->
        val matchesCategory =
          when (logCategory) {
            AuditCategory.ALL -> true
            AuditCategory.SERVERS -> log.action.startsWith("SERVER")
            AuditCategory.USERS -> log.action.startsWith("USER")
            AuditCategory.SESSIONS -> log.action.startsWith("SESSION")
            AuditCategory.CONFIG_OTA ->
              log.action.startsWith("CONFIG") ||
                log.action.startsWith("MAINTENANCE") ||
                log.action.startsWith("OTA")
            AuditCategory.ADMIN -> log.action.startsWith("ADMIN") || log.action.startsWith("BROADCAST")
          }
        val matchesQuery =
          q.isBlank() ||
            log.action.lowercase().contains(q) ||
            log.details.lowercase().contains(q) ||
            log.actorEmail.lowercase().contains(q) ||
            log.target.lowercase().contains(q)
        matchesCategory && matchesQuery
      }
    }

  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Массовая рассылка уведомлений", style = MaterialTheme.typography.titleMedium)

          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilterChip(
              selected = false,
              onClick = {
                title = "Новые быстрые серверы"
                message = "Добавлены высокоскоростные серверы Trojan и VLESS. Нажмите «Самый быстрый сервер»."
                priority = BroadcastPriority.INFO
              },
              label = { Text("Шаблон: Новые узлы") },
            )
            FilterChip(
              selected = false,
              onClick = {
                title = "Обновление сети"
                message = "Применены улучшения маршрутизации для стабильной работы Telegram и видео."
                priority = BroadcastPriority.WARNING
              },
              label = { Text("Шаблон: Оптимизация") },
            )
            FilterChip(
              selected = false,
              onClick = {
                title = "Плановые работы"
                message = "В ближайшие 15 минут возможны кратковременные переключения узлов."
                priority = BroadcastPriority.CRITICAL
              },
              label = { Text("Шаблон: Работы") },
            )
          }

          OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Заголовок") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("broadcast_title_input"),
          )
          OutlinedTextField(
            value = message,
            onValueChange = { message = it },
            label = { Text("Текст уведомления") },
            maxLines = 3,
            modifier = Modifier.fillMaxWidth().testTag("broadcast_message_input"),
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BroadcastPriority.entries.forEach { p ->
              FilterChip(
                selected = priority == p,
                onClick = { priority = p },
                label = { Text(p.label) },
              )
            }
          }
          Button(
            enabled = !isBusy && title.isNotBlank() && message.isNotBlank(),
            onClick = {
              onSendBroadcast(title, message, priority) {
                title = ""
                message = ""
              }
            },
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("send_broadcast_button"),
          ) {
            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Отправить всем пользователям")
          }
        }
      }
    }

    if (broadcasts.isNotEmpty()) {
      item { Text("Опубликованные рассылки", style = MaterialTheme.typography.titleMedium) }
      items(broadcasts, key = { it.id }) { item ->
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(Modifier.weight(1f)) {
              Text(item.title, style = MaterialTheme.typography.titleMedium)
              Text(
                text = item.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(checked = item.active, onCheckedChange = { onToggleBroadcast(item) })
            IconButton(onClick = { onDeleteBroadcast(item) }, modifier = Modifier.size(48.dp)) {
              Icon(Icons.Rounded.Delete, contentDescription = "Удалить", tint = StatusCoral)
            }
          }
        }
      }
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Журнал аудита (${filteredLogs.size})", style = MaterialTheme.typography.titleMedium)
        OutlinedButton(
          onClick = {
            val report =
              filteredLogs.take(100).joinToString("\n") { log ->
                val t = log.createdAt?.toDate()?.let { dateFormat.format(it) } ?: "now"
                "[$t] ${log.action} | ${log.actorEmail} -> ${log.target} | ${log.details}"
              }
            clipboard.setText(AnnotatedString(report.ifBlank { "Журнал пуст" }))
            onNotify("Отчет аудита скопирован")
          },
          modifier = Modifier.height(40.dp),
        ) {
          Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text("Копировать отчет")
        }
      }
    }

    item {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = logSearch,
          onValueChange = { logSearch = it },
          label = { Text("Фильтр журнала (действие, email, объект)") },
          leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          AuditCategory.entries.forEach { cat ->
            FilterChip(
              selected = logCategory == cat,
              onClick = { logCategory = cat },
              label = { Text(cat.label) },
            )
          }
        }
      }
    }

    items(filteredLogs, key = { it.id }) { log ->
      val timeText = log.createdAt?.toDate()?.let { dateFormat.format(it) } ?: "только что"
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(log.action, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Text(timeText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Text(log.details, style = MaterialTheme.typography.bodyMedium)
          Text(
            text = "${log.actorEmail} → ${log.target}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    item { Spacer(Modifier.height(24.dp)) }
  }
}
