package com.example.ui.admin

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.audio.Ps5SoundEngine
import com.example.model.AdminRecord
import com.example.model.AppConfig
import com.example.model.AppIconStyle
import com.example.model.ButtonStylePreset
import com.example.model.GlowEffectStyle
import com.example.model.ProtocolFilter
import com.example.model.SavedThemePack
import com.example.model.ThemeMusicMode
import com.example.model.ThemePreset
import com.example.model.UiState
import com.example.ui.ThemeWallpaperGenState
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCoral

private val dnsOptions = listOf("8.8.8.8" to "Google", "1.1.1.1" to "Cloudflare", "9.9.9.9" to "Quad9", "94.140.14.14" to "AdGuard")
private val mtuOptions = listOf(1280, 1400, 1450, 1500)

private val otaPresets =
  listOf(
    "Новые серверы" to "Добавлены быстрые серверы и обновлены маршруты подключения.",
    "Новая тема" to "Обновлено оформление, стиль кнопок «Жидкое стекло» и уникальные темы.",
    "Ускорение и фикс" to "Улучшена стабильность туннеля и скорость работы приложения.",
  )

@Composable
fun AdminThemeNetworkOtaTab(
  appConfig: AppConfig,
  adminsList: List<AdminRecord>,
  themePacksState: UiState<List<SavedThemePack>>,
  wallpaperGenState: ThemeWallpaperGenState,
  isBusy: Boolean,
  onSaveConfig: (
    ThemePreset,
    String,
    String,
    ButtonStylePreset,
    Int,
    String,
    String,
    String,
    Boolean,
    GlowEffectStyle,
    Double,
    String,
    Boolean,
    String,
    String,
    AppIconStyle,
    ProtocolFilter,
    Boolean,
    String,
    String,
    Int,
    Boolean,
    Boolean,
    Boolean,
  ) -> Unit,
  onApplyIconStyleNow: (AppIconStyle) -> Unit,
  onGenerateAiWallpaper: (String) -> Unit,
  onPickCustomWallpaper: (Uri, String) -> Unit,
  onClearWallpaperDraft: () -> Unit,
  onSaveDraftPack: (
    title: String,
    basePreset: ThemePreset,
    buttonStyle: ButtonStylePreset,
    accentHex: String,
    secondaryHex: String,
    iconStyle: AppIconStyle,
    musicMode: ThemeMusicMode,
    pendingAudioUri: Uri?,
    pendingAudioTitle: String,
    applyImmediately: Boolean,
  ) -> Unit,
  onApplyThemePack: (SavedThemePack) -> Unit,
  onAttachCustomMusicToPack: (SavedThemePack, Uri) -> Unit,
  onChangePackMusicMode: (SavedThemePack, ThemeMusicMode) -> Unit,
  onDeleteThemePack: (SavedThemePack) -> Unit,
  onPublishOta: (String, String, Boolean, Boolean, String, () -> Unit) -> Unit,
  onBroadcastOtaAllEarlierVersions: (String, () -> Unit) -> Unit,
  onAddAdmin: (String, String, () -> Unit) -> Unit,
  onRevokeAdmin: (AdminRecord) -> Unit,
) {
  var selectedPreset by remember(appConfig.themePreset) { mutableStateOf(appConfig.themePresetEnum) }
  var accentHex by remember(appConfig.accentHex) { mutableStateOf(appConfig.accentHex) }
  var secondaryHex by remember(appConfig.secondaryHex) { mutableStateOf(appConfig.secondaryHex) }
  var buttonStyle by remember(appConfig.buttonStyle) { mutableStateOf(appConfig.buttonStyleEnum) }
  var cardCornerDp by remember(appConfig.cardCornerDp) { mutableIntStateOf(appConfig.cardCornerDp) }
  var glowEnabled by remember(appConfig.glowEnabled) { mutableStateOf(appConfig.glowEnabled) }
  var glowStyle by remember(appConfig.glowStyle) { mutableStateOf(appConfig.glowStyleEnum) }
  var glowIntensity by remember(appConfig.glowIntensity) { mutableFloatStateOf(appConfig.glowIntensity.toFloat().coerceIn(0f, 1f)) }
  var enableAmbientParticles by remember(appConfig.enableAmbientParticles) { mutableStateOf(appConfig.enableAmbientParticles) }
  var activeThemePackId by remember(appConfig.activeThemePackId) { mutableStateOf(appConfig.activeThemePackId) }
  var appIconStyle by remember(appConfig.appIconStyle) { mutableStateOf(appConfig.appIconStyleEnum) }

  var defaultProto by remember(appConfig.defaultProtocol) { mutableStateOf(appConfig.defaultProtocolEnum) }
  var maintenanceMode by remember(appConfig.maintenanceMode) { mutableStateOf(appConfig.maintenanceMode) }
  var maintenanceMsg by remember(appConfig.maintenanceMessage) { mutableStateOf(appConfig.maintenanceMessage) }

  var dnsServer by remember(appConfig.dnsServer) { mutableStateOf(appConfig.dnsServer) }
  var tunMtu by remember(appConfig.tunMtu) { mutableIntStateOf(appConfig.tunMtu) }
  var bypassLan by remember(appConfig.bypassLan) { mutableStateOf(appConfig.bypassLan) }
  var blockIpv6 by remember(appConfig.blockIpv6) { mutableStateOf(appConfig.blockIpv6) }
  var allowUserPing by remember(appConfig.allowUserPing) { mutableStateOf(appConfig.allowUserPing) }

  val nextOtaVersion = if (appConfig.otaVersion < 1) 1 else appConfig.otaVersion + 1
  var otaVersionName by remember(appConfig.otaVersion) {
    mutableStateOf("1.0.$nextOtaVersion")
  }
  var otaNotes by remember(appConfig.otaVersion) {
    mutableStateOf(
      appConfig.otaNotes.ifBlank { "Обновлены серверы, маршруты и оформление NetConnect." }
    )
  }
  var otaMandatory by remember(appConfig.otaMandatory) { mutableStateOf(appConfig.otaMandatory) }
  var otaForceRestart by remember(appConfig.otaForceRestart) { mutableStateOf(appConfig.otaForceRestart) }
  var otaDownloadUrl by remember(appConfig.otaDownloadUrl) { mutableStateOf(appConfig.otaDownloadUrl) }
  var showOtaAdvanced by remember { mutableStateOf(false) }
  var showOtaGuide by remember { mutableStateOf(false) }

  var newAdminUid by remember { mutableStateOf("") }
  var newAdminEmail by remember { mutableStateOf("") }

  Column(
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    AdminThemeCreatorSection(
      selectedPreset = selectedPreset,
      buttonStyle = buttonStyle,
      cardCornerDp = cardCornerDp,
      accentHex = accentHex,
      secondaryHex = secondaryHex,
      glowEnabled = glowEnabled,
      glowStyle = glowStyle,
      glowIntensity = glowIntensity,
      enableAmbientParticles = enableAmbientParticles,
      onSelectUniqueTheme = { themeItem ->
        selectedPreset = themeItem.preset
        buttonStyle = themeItem.buttonStyle
        accentHex = themeItem.accentHex
        secondaryHex = themeItem.secondaryHex
        cardCornerDp = themeItem.cardCornerDp
        glowEnabled = themeItem.glowEnabled
        glowStyle = themeItem.glowStyle
        glowIntensity = themeItem.glowIntensity
        enableAmbientParticles = themeItem.enableAmbientParticles
        activeThemePackId = ""
      },
      onButtonStyleChange = { buttonStyle = it },
      onCardCornerChange = { cardCornerDp = it },
      onGlowEnabledChange = { glowEnabled = it },
      onGlowStyleChange = { glowStyle = it },
      onGlowIntensityChange = { glowIntensity = it },
      onAmbientParticlesChange = { enableAmbientParticles = it },
    )

    AdminThemeStudioSection(
      selectedIconStyle = appIconStyle,
      activeThemePackId = activeThemePackId,
      selectedBasePreset = selectedPreset,
      selectedButtonStyle = buttonStyle,
      accentHex = accentHex,
      secondaryHex = secondaryHex,
      themePacksState = themePacksState,
      wallpaperGenState = wallpaperGenState,
      isBusy = isBusy,
      onSelectIconStyle = { appIconStyle = it },
      onApplyIconStyleNow = { chosenIcon ->
        appIconStyle = chosenIcon
        onApplyIconStyleNow(chosenIcon)
      },
      onGenerateAiWallpaper = onGenerateAiWallpaper,
      onPickCustomWallpaper = onPickCustomWallpaper,
      onClearWallpaperDraft = onClearWallpaperDraft,
      onSaveDraftPack = { title, iconStyle, musicMode, pendingUri, pendingTitle, applyNow ->
        onSaveDraftPack(
          title,
          selectedPreset,
          buttonStyle,
          accentHex,
          secondaryHex,
          iconStyle,
          musicMode,
          pendingUri,
          pendingTitle,
          applyNow,
        )
      },
      onApplyThemePack = onApplyThemePack,
      onClearActiveThemePack = {
        activeThemePackId = ""
        onSaveConfig(
          selectedPreset,
          accentHex,
          secondaryHex,
          buttonStyle,
          cardCornerDp,
          "",
          "",
          "",
          glowEnabled,
          glowStyle,
          glowIntensity.toDouble().coerceIn(0.0, 1.0),
          "",
          enableAmbientParticles,
          "",
          "",
          appIconStyle,
          defaultProto,
          maintenanceMode,
          maintenanceMsg,
          dnsServer,
          tunMtu,
          bypassLan,
          blockIpv6,
          allowUserPing,
        )
      },
      onAttachCustomMusicToPack = onAttachCustomMusicToPack,
      onChangePackMusicMode = onChangePackMusicMode,
      onDeleteThemePack = onDeleteThemePack,
    )

    Text("Протокол по умолчанию", style = MaterialTheme.typography.titleMedium)
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      ProtocolFilter.entries.forEach { proto ->
        FilterChip(
          selected = defaultProto == proto,
          onClick = {
            Ps5SoundEngine.playFocusTick()
            defaultProto = proto
          },
          label = { Text(proto.label) },
        )
      }
    }

    Surface(
      shape = RoundedCornerShape(18.dp),
      color = MaterialTheme.colorScheme.surfaceVariant,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Rounded.Dns, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Text("Сетевые параметры VPN-ядра", style = MaterialTheme.typography.titleMedium)
        }
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          dnsOptions.forEach { (ip, label) ->
            FilterChip(
              selected = dnsServer == ip,
              onClick = {
                Ps5SoundEngine.playFocusTick()
                dnsServer = ip
              },
              label = { Text("$label ($ip)") },
            )
          }
        }
        OutlinedTextField(
          value = dnsServer,
          onValueChange = { dnsServer = it },
          label = { Text("Удаленный DNS-сервер") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Text("TUN MTU: $tunMtu", style = MaterialTheme.typography.labelMedium)
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          mtuOptions.forEach { mtuVal ->
            FilterChip(
              selected = tunMtu == mtuVal,
              onClick = {
                Ps5SoundEngine.playFocusTick()
                tunMtu = mtuVal
              },
              label = { Text(mtuVal.toString()) },
            )
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("Блокировать IPv6 (фикс зависаний Telegram)", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
          Switch(checked = blockIpv6, onCheckedChange = { blockIpv6 = it })
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("Обход локальной сети (Bypass LAN)", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
          Switch(checked = bypassLan, onCheckedChange = { bypassLan = it })
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("Разрешить пинг серверов пользователям", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
          Switch(checked = allowUserPing, onCheckedChange = { allowUserPing = it })
        }
      }
    }

    Surface(
      shape = RoundedCornerShape(18.dp),
      color =
        if (maintenanceMode) StatusAmber.copy(alpha = 0.14f)
        else MaterialTheme.colorScheme.surfaceVariant,
      border =
        BorderStroke(
          1.dp,
          if (maintenanceMode) StatusAmber else MaterialTheme.colorScheme.outlineVariant,
        ),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(Modifier.weight(1f)) {
            Text("Технический перерыв", style = MaterialTheme.typography.titleMedium)
            Text(
              text = "Блокирует доступ всем пользователям, кроме администраторов",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = maintenanceMode,
            onCheckedChange = { maintenanceMode = it },
            modifier = Modifier.testTag("maintenance_switch"),
          )
        }
        OutlinedTextField(
          value = maintenanceMsg,
          onValueChange = { maintenanceMsg = it },
          label = { Text("Сообщение для пользователей") },
          maxLines = 3,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }

    Button(
      enabled = !isBusy,
      onClick = {
        Ps5SoundEngine.playConfirm()
        onSaveConfig(
          selectedPreset,
          accentHex,
          secondaryHex,
          buttonStyle,
          cardCornerDp,
          "",
          "",
          "",
          glowEnabled,
          glowStyle,
          glowIntensity.toDouble().coerceIn(0.0, 1.0),
          "",
          enableAmbientParticles,
          "",
          activeThemePackId,
          appIconStyle,
          defaultProto,
          maintenanceMode,
          maintenanceMsg,
          dnsServer,
          tunMtu,
          bypassLan,
          blockIpv6,
          allowUserPing,
        )
      },
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_global_config_button"),
    ) {
      Text(if (isBusy) "Сохранение…" else "Применить тему, иконку и сеть")
    }

    Surface(
      shape = RoundedCornerShape(18.dp),
      color = MaterialTheme.colorScheme.surfaceVariant,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column {
              Text("Обновление по воздуху (OTA)", style = MaterialTheme.typography.titleMedium)
              Text(
                text =
                  if (appConfig.otaVersion < 1) "Текущая сборка: базовая (v0 — готова к v1)"
                  else "Активная OTA: v${appConfig.otaVersion} (${appConfig.otaVersionName})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }
          IconButton(onClick = { showOtaGuide = !showOtaGuide }, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Rounded.HelpOutline, contentDescription = "Как отправить OTA", tint = MaterialTheme.colorScheme.primary)
          }
        }

        AnimatedVisibility(visible = showOtaGuide) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text =
                "Как отправить OTA за 3 шага:\n" +
                  "1) Настройте серверы, тему или DNS и нажмите «Применить».\n" +
                  "2) Выберите готовый шаблон текста ниже или напишите свой.\n" +
                  "3) Нажмите «Отправить OTA v$nextOtaVersion» — все пользователи (включая базовую v0/v1) увидят окно обновления сразу при входе и перезапустят приложение.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.padding(12.dp),
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          otaPresets.forEach { (chipLabel, presetNote) ->
            FilterChip(
              selected = otaNotes == presetNote,
              onClick = {
                otaVersionName = "1.0.$nextOtaVersion"
                otaNotes = presetNote
              },
              label = { Text(chipLabel) },
            )
          }
        }

        OutlinedTextField(
          value = otaVersionName,
          onValueChange = { otaVersionName = it },
          label = { Text("Номер релиза (напр. 1.0.$nextOtaVersion)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("ota_version_name_input"),
        )
        OutlinedTextField(
          value = otaNotes,
          onValueChange = { otaNotes = it },
          label = { Text("Что нового для пользователей") },
          maxLines = 3,
          modifier = Modifier.fillMaxWidth().testTag("ota_notes_input"),
        )

        TextButton(
          onClick = { showOtaAdvanced = !showOtaAdvanced },
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(if (showOtaAdvanced) "Скрыть доп. опции" else "Доп. опции (APK ссылка и режим)")
          Icon(
            imageVector = Icons.Rounded.ExpandMore,
            contentDescription = null,
            modifier = Modifier.size(18.dp).rotate(if (showOtaAdvanced) 180f else 0f),
          )
        }

        AnimatedVisibility(visible = showOtaAdvanced) {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = otaDownloadUrl,
              onValueChange = { otaDownloadUrl = it },
              label = { Text("Ссылка на файл сборки APK (необязательно, HTTPS)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Обязательное обновление", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
              Switch(checked = otaMandatory, onCheckedChange = { otaMandatory = it })
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Выход и автоперезапуск после обновления", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
              Switch(checked = otaForceRestart, onCheckedChange = { otaForceRestart = it })
            }
          }
        }

        Button(
          enabled = !isBusy && otaVersionName.isNotBlank(),
          onClick = {
            Ps5SoundEngine.playConfirm()
            onPublishOta(otaVersionName, otaNotes, otaMandatory, otaForceRestart, otaDownloadUrl) {}
          },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("publish_ota_button"),
        ) {
          Text("Отправить OTA v$nextOtaVersion всем пользователям")
        }

        OutlinedButton(
          enabled = !isBusy,
          onClick = {
            Ps5SoundEngine.playConfirm()
            onBroadcastOtaAllEarlierVersions(otaNotes) {}
          },
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("broadcast_ota_all_earlier_button"),
        ) {
          Icon(Icons.Rounded.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text("Принудительно для всех ранних (v0..v${appConfig.otaVersion})")
        }
      }
    }

    Surface(
      shape = RoundedCornerShape(18.dp),
      color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Реестр администраторов (${adminsList.size})", style = MaterialTheme.typography.titleMedium)
        adminsList.forEach { rec ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(Modifier.weight(1f)) {
              Text(rec.email, style = MaterialTheme.typography.bodyMedium)
              Text(rec.uid, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { onRevokeAdmin(rec) }, modifier = Modifier.size(48.dp)) {
              Icon(Icons.Rounded.Delete, contentDescription = "Снять права", tint = StatusCoral)
            }
          }
        }
        OutlinedTextField(
          value = newAdminUid,
          onValueChange = { newAdminUid = it },
          label = { Text("Firebase UID") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = newAdminEmail,
          onValueChange = { newAdminEmail = it },
          label = { Text("Email") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedButton(
          enabled = !isBusy && newAdminUid.isNotBlank() && newAdminEmail.isNotBlank(),
          onClick = {
            onAddAdmin(newAdminUid, newAdminEmail) {
              newAdminUid = ""
              newAdminEmail = ""
            }
          },
          modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
          Text("Выдать права администратора")
        }
      }
    }

    Spacer(Modifier.height(24.dp))
  }
}
