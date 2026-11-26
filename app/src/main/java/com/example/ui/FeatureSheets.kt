package com.example.ui

import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.Ps5SoundEngine
import com.example.model.DiagnosticStatus
import com.example.model.DiagnosticStepResult
import com.example.model.PublicIpInfo
import com.example.model.UiState
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCoral
import com.example.ui.theme.StatusGreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun PublicIpAndDoctorDialog(
  publicIpState: UiState<PublicIpInfo>?,
  diagnosticsState: UiState<List<DiagnosticStepResult>>?,
  isVpnConnected: Boolean,
  onRefreshIp: () -> Unit,
  onRunDiagnostics: () -> Unit,
  onDismiss: () -> Unit,
) {
  LaunchedEffect(Unit) {
    if (publicIpState == null) onRefreshIp()
    if (diagnosticsState == null) onRunDiagnostics()
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.HealthAndSafety,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Text("Мой IP и Доктор сети", style = MaterialTheme.typography.titleLarge)
      }
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // Real Public IP Block
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
          modifier = Modifier.fillMaxWidth().testTag("public_ip_card"),
        ) {
          Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Text("Внешний IP-адрес", style = MaterialTheme.typography.titleSmall)
              }
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = (if (isVpnConnected) StatusGreen else StatusAmber).copy(alpha = 0.16f),
              ) {
                Text(
                  text = if (isVpnConnected) "Через VPN" else "Прямая сеть",
                  style = MaterialTheme.typography.labelSmall,
                  color = if (isVpnConnected) StatusGreen else StatusAmber,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
              }
            }

            when (publicIpState) {
              null, UiState.Loading -> {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  modifier = Modifier.padding(vertical = 6.dp),
                ) {
                  CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                  Text("Определение текущего IP…", style = MaterialTheme.typography.bodyMedium)
                }
              }
              is UiState.Error -> {
                Text(
                  text = publicIpState.message,
                  style = MaterialTheme.typography.bodyMedium,
                  color = StatusCoral,
                )
              }
              is UiState.Success -> {
                val info = publicIpState.data
                Text(
                  text = info.ip,
                  style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = "${info.country}${if (info.countryCode.isNotBlank()) " (${info.countryCode})" else ""} • ${info.city}",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = "Провайдер: ${info.isp} • ${info.latencyMs} мс",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            OutlinedButton(
              onClick = onRefreshIp,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Обновить IP")
            }
          }
        }

        // Connection Doctor 4-step Diagnostics
        Text("Диагностика каналов (Доктор сети)", style = MaterialTheme.typography.titleSmall)

        when (diagnosticsState) {
          null, UiState.Loading -> {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.padding(vertical = 8.dp),
            ) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
              Text("Проверяем узел, DNS, Cloudflare и Telegram…", style = MaterialTheme.typography.bodyMedium)
            }
          }
          is UiState.Error -> {
            Text(diagnosticsState.message, color = StatusCoral, style = MaterialTheme.typography.bodyMedium)
          }
          is UiState.Success -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              diagnosticsState.data.forEach { step ->
                val stepColor =
                  when (step.status) {
                    DiagnosticStatus.OK -> StatusGreen
                    DiagnosticStatus.WARN -> StatusAmber
                    DiagnosticStatus.FAIL -> StatusCoral
                  }
                val stepIcon =
                  when (step.status) {
                    DiagnosticStatus.OK -> Icons.Rounded.CheckCircle
                    DiagnosticStatus.WARN -> Icons.Rounded.Warning
                    DiagnosticStatus.FAIL -> Icons.Rounded.Error
                  }
                Surface(
                  shape = RoundedCornerShape(14.dp),
                  color = stepColor.copy(alpha = 0.09f),
                  border = BorderStroke(1.dp, stepColor.copy(alpha = 0.35f)),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Icon(stepIcon, contentDescription = null, tint = stepColor, modifier = Modifier.size(20.dp))
                    Column(modifier = Modifier.weight(1f)) {
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                      ) {
                        Text(
                          text = step.title,
                          style = MaterialTheme.typography.labelLarge,
                          color = MaterialTheme.colorScheme.onSurface,
                          modifier = Modifier.weight(1f),
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                        if (step.latencyMs >= 0) {
                          Text(
                            text = "${step.latencyMs} мс",
                            style = MaterialTheme.typography.labelSmall,
                            color = stepColor,
                          )
                        }
                      }
                      Text(
                        text = step.detail,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onRunDiagnostics,
        modifier = Modifier.testTag("doctor_rerun_button"),
      ) {
        Text("Проверить заново")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Закрыть")
      }
    },
  )
}

private data class LaunchableAppEntry(
  val packageName: String,
  val label: String,
)

private val knownRussianServicePrefixes =
  listOf(
    "ru.sberbankmobile",
    "com.idamob.tinkoff",
    "ru.vtb",
    "ru.alfabank",
    "ru.gazprombank",
    "ru.raiffeisen",
    "ru.gosuslugi",
    "ru.rtlabs.gosuslugi",
    "ru.rostel",
    "ru.ozon",
    "com.wildberries",
    "ru.yandex",
    "com.vkontakte",
    "com.vk.",
    "ru.mail",
    "com.avito",
    "ru.nspk",
    "ru.mts",
    "ru.megafon",
    "ru.beeline",
    "ru.tele2",
  )

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SplitTunnelingAppsSheet(
  excludedPackages: Set<String>,
  customWhitelistDomains: Set<String> = emptySet(),
  onTogglePackage: (String) -> Unit,
  onAddPackages: (Collection<String>) -> Unit = {},
  onAddDomain: (String) -> Boolean = { false },
  onRemoveDomain: (String) -> Unit = {},
  onClearAll: () -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  var searchQuery by remember { mutableStateOf("") }
  var domainInput by remember { mutableStateOf("") }
  var apps by remember { mutableStateOf<List<LaunchableAppEntry>>(emptyList()) }
  var isLoading by remember { mutableStateOf(true) }

  LaunchedEffect(Unit) {
    isLoading = true
    apps =
      withContext(Dispatchers.IO) {
        runCatching {
          val pm = context.packageManager
          val mainIntent =
            Intent(Intent.ACTION_MAIN, null).apply {
              addCategory(Intent.CATEGORY_LAUNCHER)
            }
          pm.queryIntentActivities(mainIntent, PackageManager.MATCH_ALL)
            .mapNotNull { info ->
              val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
              if (pkg == context.packageName) return@mapNotNull null
              val title = info.loadLabel(pm).toString().trim().ifBlank { pkg }
              LaunchableAppEntry(packageName = pkg, label = title)
            }
            .distinctBy { it.packageName }
            .sortedWith(
              compareByDescending<LaunchableAppEntry> { excludedPackages.contains(it.packageName) }
                .thenBy { it.label.lowercase() }
            )
        }.getOrDefault(emptyList())
      }
    isLoading = false
  }

  val detectedRuApps =
    remember(apps) {
      apps
        .map { it.packageName }
        .filter { pkg -> knownRussianServicePrefixes.any { prefix -> pkg.startsWith(prefix, ignoreCase = true) } }
    }

  val filteredApps =
    remember(apps, searchQuery) {
      val q = searchQuery.trim().lowercase()
      if (q.isEmpty()) apps
      else apps.filter { it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
    }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(Modifier.weight(1f)) {
          Text("Белый список РФ и обход", style = MaterialTheme.typography.headlineSmall)
          Text(
            text = "Домены и приложения из этого списка идут напрямую без VPN.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (excludedPackages.isNotEmpty()) {
          TextButton(
            onClick = {
              Ps5SoundEngine.playBack()
              onClearAll()
            }
          ) {
            Text("Сбросить (${excludedPackages.size})")
          }
        }
      }

      // Custom Whitelist Domains block
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text("Свои домены в белый список", style = MaterialTheme.typography.titleSmall)
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedTextField(
              value = domainInput,
              onValueChange = { domainInput = it },
              label = { Text("Например gosuslugi.ru") },
              singleLine = true,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.weight(1f).testTag("whitelist_domain_input"),
            )
            IconButton(
              onClick = {
                if (onAddDomain(domainInput)) {
                  Ps5SoundEngine.playConfirm()
                  domainInput = ""
                } else {
                  Ps5SoundEngine.playError()
                }
              },
              modifier = Modifier.size(48.dp).testTag("whitelist_domain_add_button"),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = "Добавить домен")
            }
          }
          if (customWhitelistDomains.isNotEmpty()) {
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              customWhitelistDomains.sorted().forEach { domain ->
                InputChip(
                  selected = true,
                  onClick = {
                    Ps5SoundEngine.playFocusTick()
                    onRemoveDomain(domain)
                  },
                  label = { Text(domain) },
                  trailingIcon = {
                    Icon(Icons.Rounded.Close, contentDescription = "Удалить $domain", modifier = Modifier.size(16.dp))
                  },
                )
              }
            }
          }
        }
      }

      if (detectedRuApps.isNotEmpty()) {
        OutlinedButton(
          onClick = {
            Ps5SoundEngine.playConfirm()
            onAddPackages(detectedRuApps)
          },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("mark_ru_whitelist_apps_button"),
        ) {
          Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text("Отметить банки и сервисы РФ (${detectedRuApps.size})")
        }
      }

      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        label = { Text("Поиск приложения…") },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().testTag("split_apps_search_input"),
      )

      if (isLoading) {
        Box(
          modifier = Modifier.fillMaxWidth().height(180.dp),
          contentAlignment = Alignment.Center,
        ) {
          CircularProgressIndicator()
        }
      } else if (filteredApps.isEmpty()) {
        Box(
          modifier = Modifier.fillMaxWidth().height(120.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text("Приложения не найдены", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          items(filteredApps, key = { it.packageName }) { app ->
            val checked = excludedPackages.contains(app.packageName)
            Surface(
              shape = RoundedCornerShape(14.dp),
              color =
                if (checked) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
              modifier =
                Modifier.fillMaxWidth()
                  .clickable { onTogglePackage(app.packageName) }
                  .testTag("split_app_${app.packageName}"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = app.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Switch(
                  checked = checked,
                  onCheckedChange = { onTogglePackage(app.packageName) },
                )
              }
            }
          }
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
      Text(
        text = "Изменения применятся при следующем подключении VPN.",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(Modifier.height(12.dp))
    }
  }
}
