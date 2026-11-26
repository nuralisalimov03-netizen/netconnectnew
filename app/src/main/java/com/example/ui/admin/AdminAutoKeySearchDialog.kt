package com.example.ui.admin

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.Ps5SoundEngine
import com.example.model.ProtocolFilter
import com.example.ui.OnlineScanUiState
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCoral
import com.example.ui.theme.StatusGreen
import com.example.vpn.DiscoveredProxyKey
import com.example.vpn.OnlineKeyScanner

@Composable
fun AdminAutoKeySearchDialog(
  scanState: OnlineScanUiState,
  isBusy: Boolean,
  onStartScan: (customUrlsText: String, useDefaultFeeds: Boolean, protocolFilter: ProtocolFilter, probePing: Boolean) -> Unit,
  onImportSelected: (List<DiscoveredProxyKey>) -> Unit,
  onDismiss: () -> Unit,
) {
  var protocolFilter by remember { mutableStateOf(ProtocolFilter.ALL) }
  var useDefaultFeeds by remember { mutableStateOf(true) }
  var probePing by remember { mutableStateOf(true) }
  var customUrlsText by remember { mutableStateOf("") }
  var selectedUris by remember { mutableStateOf<Set<String>>(emptySet()) }

  LaunchedEffect(scanState.results) {
    val reachable = scanState.results.filter { it.pingMs >= 0 }.map { it.rawUri }.toSet()
    selectedUris =
      if (reachable.isNotEmpty()) reachable
      else scanState.results.take(10).map { it.rawUri }.toSet()
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.TravelExplore,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Text("Автопоиск ключей в сети", style = MaterialTheme.typography.titleLarge)
      }
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "Ищет публичные подписки VLESS, Trojan, Hysteria2, VMess, Shadowsocks и другие, проверяет ядром sing-box и замеряет TCP-пинг.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          ProtocolFilter.entries.forEach { pf ->
            FilterChip(
              selected = protocolFilter == pf,
              onClick = {
                Ps5SoundEngine.playFocusTick()
                protocolFilter = pf
              },
              label = { Text(pf.label) },
              modifier = Modifier.testTag("auto_scan_proto_${pf.name.lowercase()}"),
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Открытые источники (${OnlineKeyScanner.defaultFeedSources.size})",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
          )
          Switch(
            checked = useDefaultFeeds,
            onCheckedChange = {
              Ps5SoundEngine.playFocusTick()
              useDefaultFeeds = it
            },
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Сразу проверять TCP-пинг",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
          )
          Switch(
            checked = probePing,
            onCheckedChange = {
              Ps5SoundEngine.playFocusTick()
              probePing = it
            },
          )
        }

        OutlinedTextField(
          value = customUrlsText,
          onValueChange = { customUrlsText = it },
          label = { Text("Свои ссылки на подписки (необязательно)") },
          placeholder = { Text("https://example.com/sub.txt") },
          minLines = 1,
          maxLines = 3,
          modifier = Modifier.fillMaxWidth().testTag("auto_scan_custom_urls_input"),
        )

        Button(
          enabled = !scanState.isScanning && (useDefaultFeeds || customUrlsText.isNotBlank()),
          onClick = {
            Ps5SoundEngine.playConfirm()
            onStartScan(customUrlsText, useDefaultFeeds, protocolFilter, probePing)
          },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("start_auto_key_search_button"),
        ) {
          Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text(if (scanState.isScanning) "Поиск и проверка…" else "Найти ключи в интернете")
        }

        AnimatedVisibility(visible = scanState.isScanning && scanState.progress != null) {
          val prog = scanState.progress
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = prog?.stage.orEmpty(),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
          }
        }

        if (!scanState.error.isNullOrBlank()) {
          Text(
            text = scanState.error,
            style = MaterialTheme.typography.bodySmall,
            color = StatusCoral,
          )
        }

        if (scanState.results.isNotEmpty()) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Найдено: ${scanState.results.size} • Выбрано: ${selectedUris.size}",
              style = MaterialTheme.typography.labelMedium,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              TextButton(
                onClick = {
                  Ps5SoundEngine.playFocusTick()
                  val reachable = scanState.results.filter { it.pingMs >= 0 }.map { it.rawUri }.toSet()
                  selectedUris = if (reachable.isNotEmpty()) reachable else scanState.results.map { it.rawUri }.toSet()
                }
              ) {
                Text("Рабочие")
              }
              TextButton(
                onClick = {
                  Ps5SoundEngine.playFocusTick()
                  selectedUris = if (selectedUris.size == scanState.results.size) emptySet() else scanState.results.map { it.rawUri }.toSet()
                }
              ) {
                Text(if (selectedUris.size == scanState.results.size) "Снять" else "Все")
              }
            }
          }

          LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            items(scanState.results, key = { it.rawUri }) { item ->
              val checked = selectedUris.contains(item.rawUri)
              val pingColor =
                when {
                  item.pingMs < 0 -> MaterialTheme.colorScheme.onSurfaceVariant
                  item.pingMs <= 120 -> StatusGreen
                  item.pingMs <= 260 -> StatusAmber
                  else -> StatusCoral
                }
              Surface(
                shape = RoundedCornerShape(12.dp),
                color =
                  if (checked) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                  else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, if (checked) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant),
                modifier =
                  Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                      Ps5SoundEngine.playFocusTick()
                      selectedUris = if (checked) selectedUris - item.rawUri else selectedUris + item.rawUri
                    },
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Checkbox(
                    checked = checked,
                    onCheckedChange = {
                      Ps5SoundEngine.playFocusTick()
                      selectedUris = if (checked) selectedUris - item.rawUri else selectedUris + item.rawUri
                    },
                  )
                  Column(Modifier.weight(1f)) {
                    Text(
                      text = item.name,
                      style = MaterialTheme.typography.labelLarge,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = "${item.protocol.displayName} • ${item.host}:${item.port}",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  Text(
                    text = if (item.pingMs >= 0) "${item.pingMs} мс" else "—",
                    style = MaterialTheme.typography.labelMedium,
                    color = pingColor,
                    modifier = Modifier.padding(end = 6.dp),
                  )
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      val chosen = scanState.results.filter { selectedUris.contains(it.rawUri) }
      Button(
        enabled = !isBusy && !scanState.isScanning && chosen.isNotEmpty(),
        onClick = {
          Ps5SoundEngine.playConfirm()
          onImportSelected(chosen)
        },
        modifier = Modifier.testTag("import_discovered_keys_button"),
      ) {
        Text(if (isBusy) "Импорт…" else "Добавить (${chosen.size})")
      }
    },
    dismissButton = {
      OutlinedButton(
        onClick = {
          Ps5SoundEngine.playBack()
          onDismiss()
        }
      ) {
        Text("Закрыть")
      }
    },
  )
}
