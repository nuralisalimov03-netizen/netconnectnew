package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class VpnProtocol(val displayName: String) {
  VLESS("VLESS"),
  TROJAN("Trojan"),
  VMESS("VMess"),
  HYSTERIA2("Hysteria2"),
  HYSTERIA("Hysteria"),
  TUIC("TUIC"),
  SHADOWSOCKS("Shadowsocks"),
  WIREGUARD("WireGuard"),
  ANYTLS("AnyTLS"),
  SHADOWTLS("ShadowTLS"),
  SOCKS("SOCKS5"),
  HTTP_PROXY("HTTP"),
  SSH("SSH");

  companion object {
    fun safeValueOf(raw: String?): VpnProtocol =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: VLESS
  }
}

enum class ProtocolFilter(val label: String) {
  ALL("Все"),
  VLESS("VLESS"),
  TROJAN("Trojan"),
  VMESS("VMess"),
  HYSTERIA2("Hysteria2"),
  HYSTERIA("Hysteria"),
  TUIC("TUIC"),
  SHADOWSOCKS("Shadowsocks"),
  WIREGUARD("WireGuard"),
  ANYTLS("AnyTLS"),
  SHADOWTLS("ShadowTLS"),
  SOCKS("SOCKS5"),
  HTTP_PROXY("HTTP"),
  SSH("SSH");

  companion object {
    fun safeValueOf(raw: String?): ProtocolFilter =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ALL
  }
}

enum class ClientSource(val label: String) {
  HIDDIFY("Hiddify"),
  OUTLINE("Outline"),
  V2RAY("v2rayNG"),
  CUSTOM("Custom");

  companion object {
    fun safeValueOf(raw: String?): ClientSource =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CUSTOM
  }
}

enum class ThemePreset(val label: String) {
  LOGO_SLATE("Графит (Лого)"),
  IOS_LIQUID_GLASS("iOS Жидкое стекло (Островок)"),
  GTA_6("GTA VI (Vice City)"),
  DYNAMIC_ISLAND("Dynamic Island (Стекло)"),
  PS5_DUALSENSE("PS5 (Диод и анимации)"),
  CYBERPUNK_NEON("Киберпанк Неон"),
  CRIMSON_VELVET("Алый Драйв"),
  ROYAL_GOLD("Золотой Люкс"),
  OBSIDIAN_EMERALD("Обсидиан Изумруд"),
  MIDNIGHT_INDIGO("Полночный Индиго"),
  MINIMAL_LIGHT("Светлый минимализм"),
  SIMPLE_BUTTON_SERVER("Просто кнопка и сервер");

  companion object {
    fun safeValueOf(raw: String?): ThemePreset =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: LOGO_SLATE
  }
}

enum class ButtonStylePreset(val label: String) {
  PILL("Капсула"),
  ROUNDED("Мягкая"),
  SHARP("Строгая"),
  LIQUID_GLASS("Жидкое стекло"),
  PS5_DIODE("PS5 Диод"),
  NEON_OUTLINE("Неон контур");

  companion object {
    fun safeValueOf(raw: String?): ButtonStylePreset =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ROUNDED
  }
}

enum class GlowEffectStyle(val label: String) {
  NONE("Выкл"),
  SOFT_AMBIENT("Мягкое"),
  NEON_EDGE("Неон контур"),
  PULSE_RADIAL("Пульс ореол"),
  DUALSENSE_SWEEP("LED диод");

  companion object {
    fun safeValueOf(raw: String?): GlowEffectStyle =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SOFT_AMBIENT
  }
}

enum class BroadcastPriority(val label: String) {
  INFO("Инфо"),
  WARNING("Важно"),
  CRITICAL("Срочно");

  companion object {
    fun safeValueOf(raw: String?): BroadcastPriority =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: INFO
  }
}

enum class AppIconStyle(val label: String) {
  DEFAULT("Стандартная"),
  GTA_6("GTA VI"),
  NEW_YEAR("Новый год"),
  EASTER("Пасха"),
  GAMING("Игровая");

  companion object {
    fun safeValueOf(raw: String?): AppIconStyle =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DEFAULT
  }
}

enum class ThemeMusicMode(val label: String) {
  NONE("Без музыки"),
  GTA6_DEFAULT("Трек GTA VI"),
  CUSTOM_FILE("Своя музыка");

  companion object {
    fun safeValueOf(raw: String?): ThemeMusicMode =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NONE
  }
}

enum class VpnConnectionState {
  DISCONNECTED,
  CONNECTING,
  CONNECTED,
}

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>

  data class Success<T>(val data: T) : UiState<T>

  data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val email: String = "",
  val displayName: String = "",
  val totalBytesRx: Long = 0L,
  val totalBytesTx: Long = 0L,
  val lastConnectedServer: String = "",
  val blocked: Boolean = false,
  val blockReason: String = "",
  val trafficLimitMb: Long = 0L,
  @ServerTimestamp val lastActiveAt: Timestamp? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class VpnServer(
  @DocumentId val id: String = "",
  val name: String = "",
  val region: String = "",
  val protocol: String = VpnProtocol.VLESS.name,
  val clientSource: String = ClientSource.HIDDIFY.name,
  val host: String = "",
  val port: Int = 443,
  val rawUri: String = "",
  val pingMs: Int = -1,
  val speedBps: Long = -1L,
  val active: Boolean = true,
  val notes: String = "",
  val updatedBy: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val protocolEnum: VpnProtocol
    get() = VpnProtocol.safeValueOf(protocol)

  val clientSourceEnum: ClientSource
    get() = ClientSource.safeValueOf(clientSource)
}

@Keep
@IgnoreExtraProperties
data class AppConfig(
  @DocumentId val id: String = "global",
  val themePreset: String = ThemePreset.LOGO_SLATE.name,
  val accentHex: String = "#38BDF8",
  val secondaryHex: String = "#4CC9FF",
  val buttonStyle: String = ButtonStylePreset.ROUNDED.name,
  val cardCornerDp: Int = 20,
  val customBgHex: String = "",
  val customSurfaceHex: String = "",
  val customButtonHex: String = "",
  val glowEnabled: Boolean = true,
  val glowStyle: String = GlowEffectStyle.SOFT_AMBIENT.name,
  val glowIntensity: Double = 0.65,
  val glowColorHex: String = "",
  val enableAmbientParticles: Boolean = true,
  val activeCustomThemeId: String = "",
  val activeThemePackId: String = "",
  val appIconStyle: String = AppIconStyle.DEFAULT.name,
  val defaultProtocol: String = ProtocolFilter.ALL.name,
  val maintenanceMode: Boolean = false,
  val maintenanceMessage: String = "Ведутся плановые технические работы. Подключение временно недоступно.",
  val dnsServer: String = "8.8.8.8",
  val tunMtu: Int = 1400,
  val bypassLan: Boolean = true,
  val blockIpv6: Boolean = true,
  val allowUserPing: Boolean = true,
  val otaVersion: Int = 0,
  val otaMinVersion: Int = 0,
  val otaVersionName: String = "1.0.0",
  val otaNotes: String = "",
  val otaMandatory: Boolean = false,
  val otaForceRestart: Boolean = true,
  val otaDownloadUrl: String = "",
  val updatedBy: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val themePresetEnum: ThemePreset
    get() = ThemePreset.safeValueOf(themePreset)

  val buttonStyleEnum: ButtonStylePreset
    get() = ButtonStylePreset.safeValueOf(buttonStyle)

  val glowStyleEnum: GlowEffectStyle
    get() = GlowEffectStyle.safeValueOf(glowStyle)

  val defaultProtocolEnum: ProtocolFilter
    get() = ProtocolFilter.safeValueOf(defaultProtocol)

  val appIconStyleEnum: AppIconStyle
    get() = AppIconStyle.safeValueOf(appIconStyle)
}

@Keep
@IgnoreExtraProperties
data class SavedThemePack(
  @DocumentId val id: String = "",
  val title: String = "",
  val queryPrompt: String = "",
  val bgImageBase64: String = "",
  val accentHex: String = "#38BDF8",
  val secondaryHex: String = "#818CF8",
  val basePreset: String = ThemePreset.IOS_LIQUID_GLASS.name,
  val buttonStyle: String = ButtonStylePreset.LIQUID_GLASS.name,
  val iconStyle: String = AppIconStyle.DEFAULT.name,
  val musicMode: String = ThemeMusicMode.NONE.name,
  val musicTitle: String = "",
  val createdBy: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val basePresetEnum: ThemePreset
    get() = ThemePreset.safeValueOf(basePreset)

  val buttonStyleEnum: ButtonStylePreset
    get() = ButtonStylePreset.safeValueOf(buttonStyle)

  val iconStyleEnum: AppIconStyle
    get() = AppIconStyle.safeValueOf(iconStyle)

  val musicModeEnum: ThemeMusicMode
    get() = ThemeMusicMode.safeValueOf(musicMode)
}

@Keep
@IgnoreExtraProperties
data class CustomTheme(
  @DocumentId val id: String = "",
  val name: String = "",
  val basePreset: String = ThemePreset.LOGO_SLATE.name,
  val buttonStyle: String = ButtonStylePreset.ROUNDED.name,
  val cardCornerDp: Int = 20,
  val primaryHex: String = "#38BDF8",
  val secondaryHex: String = "#4CC9FF",
  val buttonHex: String = "",
  val backgroundHex: String = "",
  val surfaceHex: String = "",
  val glowEnabled: Boolean = true,
  val glowStyle: String = GlowEffectStyle.SOFT_AMBIENT.name,
  val glowIntensity: Double = 0.65,
  val glowColorHex: String = "",
  val enableAmbientParticles: Boolean = true,
  val createdBy: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val basePresetEnum: ThemePreset
    get() = ThemePreset.safeValueOf(basePreset)

  val buttonStyleEnum: ButtonStylePreset
    get() = ButtonStylePreset.safeValueOf(buttonStyle)

  val glowStyleEnum: GlowEffectStyle
    get() = GlowEffectStyle.safeValueOf(glowStyle)
}

@Keep
@IgnoreExtraProperties
data class ActiveSession(
  @DocumentId val id: String = "",
  val userId: String = "",
  val userEmail: String = "",
  val serverId: String = "",
  val serverName: String = "",
  val protocol: String = VpnProtocol.VLESS.name,
  val status: String = "CONNECTED",
  val rxBytesPerSec: Long = 0L,
  val txBytesPerSec: Long = 0L,
  val sessionBytesRx: Long = 0L,
  val sessionBytesTx: Long = 0L,
  @ServerTimestamp val startedAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BroadcastMessage(
  @DocumentId val id: String = "",
  val title: String = "",
  val message: String = "",
  val priority: String = BroadcastPriority.INFO.name,
  val active: Boolean = true,
  val senderEmail: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
) {
  val priorityEnum: BroadcastPriority
    get() = BroadcastPriority.safeValueOf(priority)
}

@Keep
@IgnoreExtraProperties
data class AuditLog(
  @DocumentId val id: String = "",
  val actorUid: String = "",
  val actorEmail: String = "",
  val action: String = "",
  val target: String = "",
  val details: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AdminRecord(
  @DocumentId val id: String = "",
  val uid: String = "",
  val email: String = "",
  val addedBy: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

data class ParsedVpnConfig(
  val protocol: VpnProtocol,
  val suggestedSource: ClientSource,
  val suggestedName: String,
  val host: String,
  val port: Int,
  val transport: String,
  val security: String,
  val sniOrMethod: String,
)

data class ServerSpeedResult(
  val serverId: String,
  val pingMs: Int,
  val speedBps: Long,
  val error: String? = null,
)

enum class RoutingMode(val label: String, val subtitle: String) {
  GLOBAL("Весь трафик", "Весь трафик устройства через VPN"),
  RU_BYPASS("Умный обход РФ", ".ru / .рф / локальные сервисы напрямую, Telegram и мир через VPN"),
  WHITELIST("Белые списки РФ", "РФ-банки, Госуслуги, .ru и выбранные приложения идут напрямую без блокировок, остальное — через VPN");

  companion object {
    fun safeValueOf(raw: String?): RoutingMode =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: GLOBAL
  }
}

data class PublicIpInfo(
  val ip: String,
  val country: String,
  val countryCode: String,
  val city: String,
  val isp: String,
  val latencyMs: Long,
  val checkedViaVpn: Boolean,
)

enum class DiagnosticStatus {
  OK,
  WARN,
  FAIL,
}

data class DiagnosticStepResult(
  val title: String,
  val detail: String,
  val latencyMs: Long,
  val status: DiagnosticStatus,
)

