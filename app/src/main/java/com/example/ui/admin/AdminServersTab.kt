package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileCopy
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.Ps5SoundEngine
import com.example.model.ClientSource
import com.example.model.ProtocolFilter
import com.example.model.UiState
import com.example.model.VpnProtocol
import com.example.model.VpnServer
import com.example.ui.theme.StatusCoral
import com.example.ui.theme.StatusGreen
import com.example.vpn.VpnUriParser

private enum class ServerSortMode(val label: String) {
  NAME("Имя"),
  SPEED("Скорость ↓"),
  PING("Пинг ↑"),
}

private enum class ServerActiveFilter(val label: String) {
  ALL("Все"),
  ACTIVE("Активные"),
  HIDDEN("Скрытые"),
}

@Composable
fun AdminServersTab(
  serversState: UiState<List<VpnServer>>,
  pingingIds: Set<String>,
  isSpeedTesting: Boolean,
  onEdit: (VpnServer) -> Unit,
  onClone: (VpnServer) -> Unit,
  onPing: (VpnServer) -> Unit,
  onToggleActive: (VpnServer) -> Unit,
  onDelete: (VpnServer) -> Unit,
  onOpenBulkImport: () -> Unit,
  onOpenAutoKeySearch: () -> Unit,
  onMeasureAllSpeeds: () -> Unit,
  onNotify: (String) -> Unit,
) {
  var searchQuery by remember { mutableStateOf("") }
  var protoFilter by remember { mutableStateOf(ProtocolFilter.ALL) }
  var activeFilter by remember { mutableStateOf(ServerActiveFilter.ALL) }
  var sortMode by remember { mutableStateOf(ServerSortMode.NAME) }
  var pendingDeleteServer by remember { mutableStateOf<VpnServer?>(null) }
  val clipboard = LocalClipboardManager.current

  when (serversState) {
    is UiState.Loading ->
      Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    is UiState.Error ->
      Text(
        text = serversState.message,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.padding(20.dp),
      )
    is UiState.Success -> {
      val all = serversState.data
      val filtered =
        remember(all, searchQuery, protoFilter, activeFilter, sortMode) {
          val q = searchQuery.trim().lowercase()
          all
            .filter { srv ->
              val matchesQ =
                q.isBlank() ||
                  srv.name.lowercase().contains(q) ||
                  srv.host.lowercase().contains(q) ||
                  srv.region.lowercase().contains(q)
              val matchesProto =
                protoFilter == ProtocolFilter.ALL || srv.protocolEnum.name == protoFilter.name
              val matchesActive =
                when (activeFilter) {
                  ServerActiveFilter.ALL -> true
                  ServerActiveFilter.ACTIVE -> srv.active
                  ServerActiveFilter.HIDDEN -> !srv.active
                }
              matchesQ && matchesProto && matchesActive
            }
            .let { list ->
              when (sortMode) {
                ServerSortMode.NAME -> list.sortedBy { it.name.lowercase() }
                ServerSortMode.SPEED ->
                  list.sortedByDescending { it.speedBps }
                ServerSortMode.PING ->
                  list.sortedBy { if (it.pingMs < 0) Int.MAX_VALUE else it.pingMs }
              }
            }
        }

      LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
              onClick = {
                Ps5SoundEngine.playConfirm()
                onOpenAutoKeySearch()
              },
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_auto_search_button"),
            ) {
              Icon(Icons.Rounded.TravelExplore, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(8.dp))
              Text("Автопоиск ключей в интернете (VLESS, Trojan…)", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedButton(
                onClick = {
                  Ps5SoundEngine.playConfirm()
                  onOpenBulkImport()
                },
                modifier = Modifier.weight(1f).height(48.dp).testTag("admin_bulk_import_button"),
              ) {
                Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Импорт списком", maxLines = 1)
              }
              OutlinedButton(
                onClick = {
                  Ps5SoundEngine.playConfirm()
                  onMeasureAllSpeeds()
                },
                enabled = !isSpeedTesting && all.isNotEmpty(),
                modifier = Modifier.weight(1f).height(48.dp),
              ) {
                Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isSpeedTesting) "Замер…" else "Тест скорости", maxLines = 1)
              }
            }

            OutlinedTextField(
              value = searchQuery,
              onValueChange = { searchQuery = it },
              label = { Text("Поиск серверов (имя, хост, регион)") },
              leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )

            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              ProtocolFilter.entries.forEach { pf ->
                FilterChip(
                  selected = protoFilter == pf,
                  onClick = {
                    Ps5SoundEngine.playFocusTick()
                    protoFilter = pf
                  },
                  label = { Text(pf.label) },
                )
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              ServerActiveFilter.entries.forEach { af ->
                FilterChip(
                  selected = activeFilter == af,
                  onClick = {
                    Ps5SoundEngine.playFocusTick()
                    activeFilter = af
                  },
                  label = { Text(af.label) },
                )
              }
              ServerSortMode.entries.forEach { sm ->
                FilterChip(
                  selected = sortMode == sm,
                  onClick = {
                    Ps5SoundEngine.playFocusTick()
                    sortMode = sm
                  },
                  label = { Text("Сорт: ${sm.label}") },
                )
              }
            }
          }
        }

        if (filtered.isEmpty()) {
          item {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.surfaceVariant,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text =
                  if (all.isEmpty()) "Нажмите + чтобы добавить ключи VLESS, Trojan, VMess, Hysteria2, Hysteria, TUIC, SS, WireGuard, AnyTLS, ShadowTLS, SOCKS, HTTP или SSH."
                  else "По фильтрам ничего не найдено.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(20.dp),
              )
            }
          }
        }

        items(filtered, key = { it.id }) { srv ->
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(srv.name, style = MaterialTheme.typography.titleMedium)
                  Text(
                    text = "${srv.region} • ${srv.protocolEnum.displayName} (${srv.clientSourceEnum.label})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
                Switch(
                  checked = srv.active,
                  onCheckedChange = { onToggleActive(srv) },
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "${srv.host}:${srv.port}  •  Пинг: ${if (srv.pingMs >= 0) "${srv.pingMs} мс" else "—"}",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (srv.speedBps > 0L) {
                  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.Bolt, contentDescription = null, tint = StatusGreen, modifier = Modifier.size(14.dp))
                    Text(
                      text = VpnUriParser.formatSpeedMbps(srv.speedBps),
                      style = MaterialTheme.typography.labelMedium,
                      color = StatusGreen,
                    )
                  }
                }
              }

              Text(
                text = srv.rawUri,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
              ) {
                IconButton(
                  onClick = {
                    Ps5SoundEngine.playConfirm()
                    clipboard.setText(AnnotatedString(srv.rawUri))
                    onNotify("URI ключа скопирован")
                  },
                  modifier = Modifier.size(48.dp),
                ) {
                  Icon(Icons.Rounded.ContentCopy, contentDescription = "Копировать URI")
                }
                IconButton(
                  onClick = {
                    Ps5SoundEngine.playConfirm()
                    onClone(srv)
                  },
                  modifier = Modifier.size(48.dp),
                ) {
                  Icon(Icons.Rounded.FileCopy, contentDescription = "Клонировать сервер")
                }
                IconButton(
                  onClick = {
                    Ps5SoundEngine.playConfirm()
                    onPing(srv)
                  },
                  modifier = Modifier.size(48.dp),
                ) {
                  if (pingingIds.contains(srv.id)) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                  } else {
                    Icon(Icons.Rounded.NetworkCheck, contentDescription = "Пинг")
                  }
                }
                IconButton(
                  onClick = {
                    Ps5SoundEngine.playConfirm()
                    onEdit(srv)
                  },
                  modifier = Modifier.size(48.dp),
                ) {
                  Icon(Icons.Rounded.Edit, contentDescription = "Редактировать")
                }
                IconButton(
                  onClick = {
                    Ps5SoundEngine.playFocusTick()
                    pendingDeleteServer = srv
                  },
                  modifier = Modifier.size(48.dp),
                ) {
                  Icon(
                    Icons.Rounded.Delete,
                    contentDescription = "Удалить",
                    tint = StatusCoral,
                  )
                }
              }
            }
          }
        }
        item { Spacer(Modifier.height(72.dp)) }
      }
    }
  }

  pendingDeleteServer?.let { srv ->
    AlertDialog(
      onDismissRequest = { pendingDeleteServer = null },
      title = { Text("Удалить сервер?") },
      text = { Text("Сервер «${srv.name}» (${srv.host}:${srv.port}) будет удален для всех пользователей.") },
      confirmButton = {
        Button(
          onClick = {
            onDelete(srv)
            pendingDeleteServer = null
          }
        ) {
          Text("Удалить")
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDeleteServer = null }) {
          Text("Отмена")
        }
      },
    )
  }
}

@Composable
fun ServerEditorDialog(
  initial: VpnServer?,
  isBusy: Boolean,
  onDismiss: () -> Unit,
  onSave: (String?, String, String, VpnProtocol, ClientSource, String, Int, String, Boolean, String, Long) -> Unit,
) {
  var rawUri by remember { mutableStateOf(initial?.rawUri.orEmpty()) }
  var name by remember { mutableStateOf(initial?.name.orEmpty()) }
  var region by remember { mutableStateOf(initial?.region ?: "Европа") }
  var protocol by remember { mutableStateOf(initial?.protocolEnum ?: VpnProtocol.VLESS) }
  var source by remember { mutableStateOf(initial?.clientSourceEnum ?: ClientSource.HIDDIFY) }
  var host by remember { mutableStateOf(initial?.host.orEmpty()) }
  var portText by remember { mutableStateOf((initial?.port ?: 443).toString()) }
  var notes by remember { mutableStateOf(initial?.notes.orEmpty()) }
  var active by remember { mutableStateOf(initial?.active ?: true) }
  var parseMessage by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = if (initial == null) "Новый сервер" else "Редактировать сервер",
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = rawUri,
          onValueChange = { rawUri = it },
          label = { Text("Ключ vless://, trojan://, vmess://, hy2://, wg://, anytls://, ss://, socks://, ssh://") },
          maxLines = 3,
          modifier = Modifier.fillMaxWidth().testTag("server_uri_input"),
        )
        OutlinedButton(
          onClick = {
            VpnUriParser.parse(rawUri)
              .onSuccess { parsed ->
                protocol = parsed.protocol
                source = parsed.suggestedSource
                if (name.isBlank()) name = parsed.suggestedName
                host = parsed.host
                portText = parsed.port.toString()
                parseMessage = "Распознано: ${parsed.protocol.displayName} (${parsed.transport}/${parsed.security})"
              }
              .onFailure { err ->
                parseMessage = err.localizedMessage ?: "Не удалось распознать URI"
              }
          },
          modifier = Modifier.fillMaxWidth().testTag("parse_uri_button"),
        ) {
          Icon(Icons.Rounded.AutoFixHigh, contentDescription = null)
          Spacer(Modifier.width(8.dp))
          Text("Распознать URI автоматически")
        }
        if (parseMessage != null) {
          Text(
            text = parseMessage.orEmpty(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Название") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("server_name_input"),
        )
        OutlinedTextField(
          value = region,
          onValueChange = { region = it },
          label = { Text("Регион / Страна") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          VpnProtocol.entries.forEach { p ->
            FilterChip(
              selected = protocol == p,
              onClick = { protocol = p },
              label = { Text(p.displayName) },
            )
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          ClientSource.entries.forEach { s ->
            FilterChip(
              selected = source == s,
              onClick = { source = s },
              label = { Text(s.label) },
            )
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = host,
            onValueChange = { host = it },
            label = { Text("Хост / IP") },
            singleLine = true,
            modifier = Modifier.weight(2f),
          )
          OutlinedTextField(
            value = portText,
            onValueChange = { portText = it },
            label = { Text("Порт") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
          )
        }
        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it },
          label = { Text("Заметка (необязательно)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text("Доступен пользователям", style = MaterialTheme.typography.bodyMedium)
          Switch(checked = active, onCheckedChange = { active = it })
        }
      }
    },
    confirmButton = {
      Button(
        enabled = !isBusy,
        onClick = {
          val port = portText.toIntOrNull() ?: 443
          onSave(
            initial?.id,
            name,
            region,
            protocol,
            source,
            host,
            port,
            rawUri,
            active,
            notes,
            initial?.speedBps ?: -1L,
          )
        },
        modifier = Modifier.testTag("save_server_button"),
      ) {
        Text(if (isBusy) "Проверка…" else "Сохранить")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Отмена") }
    },
  )
}

@Composable
fun BulkImportServersDialog(
  isBusy: Boolean,
  onDismiss: () -> Unit,
  onImport: (String, () -> Unit) -> Unit,
) {
  var rawText by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Массовый импорт ключей") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Вставьте по одному ключу на строку (vless://, trojan://, vmess://, hysteria2://, hy2://, hysteria://, tuic://, ss://, wireguard://, wg://, anytls://, shadowtls://, socks://, http://, ssh://). Максимум 40 за раз.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = rawText,
          onValueChange = { rawText = it },
          label = { Text("Список URI ключей") },
          minLines = 5,
          maxLines = 10,
          modifier = Modifier.fillMaxWidth().testTag("bulk_import_input"),
        )
      }
    },
    confirmButton = {
      Button(
        enabled = !isBusy && rawText.isNotBlank(),
        onClick = { onImport(rawText, onDismiss) },
        modifier = Modifier.testTag("bulk_import_submit"),
      ) {
        Text(if (isBusy) "Импорт…" else "Импортировать")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Отмена") }
    },
  )
}
