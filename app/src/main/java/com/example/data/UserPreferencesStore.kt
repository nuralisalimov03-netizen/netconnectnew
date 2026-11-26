package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.audio.Ps5SoundEngine
import com.example.model.RoutingMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class UserPrefsState(
  val soundsEnabled: Boolean = true,
  val hapticsEnabled: Boolean = true,
  val autoConnectOnStart: Boolean = false,
  val routingMode: RoutingMode = RoutingMode.GLOBAL,
  val favoriteServerIds: Set<String> = emptySet(),
  val excludedPackages: Set<String> = emptySet(),
  val customWhitelistDomains: Set<String> = emptySet(),
)

class UserPreferencesStore(context: Context) {
  private val prefs: SharedPreferences =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private val _state = MutableStateFlow(loadInitial())
  val state: StateFlow<UserPrefsState> = _state.asStateFlow()

  init {
    Ps5SoundEngine.enabled = _state.value.soundsEnabled
  }

  private fun loadInitial(): UserPrefsState {
    return UserPrefsState(
      soundsEnabled = prefs.getBoolean(KEY_SOUNDS_ENABLED, true),
      hapticsEnabled = prefs.getBoolean(KEY_HAPTICS_ENABLED, true),
      autoConnectOnStart = prefs.getBoolean(KEY_AUTO_CONNECT, false),
      routingMode = RoutingMode.safeValueOf(prefs.getString(KEY_ROUTING_MODE, RoutingMode.GLOBAL.name)),
      favoriteServerIds = prefs.getStringSet(KEY_FAVORITES, emptySet())?.toSet() ?: emptySet(),
      excludedPackages = prefs.getStringSet(KEY_EXCLUDED_PKGS, emptySet())?.toSet() ?: emptySet(),
      customWhitelistDomains = prefs.getStringSet(KEY_WHITELIST_DOMAINS, emptySet())?.toSet() ?: emptySet(),
    )
  }

  fun setSoundsEnabled(enabled: Boolean) {
    Ps5SoundEngine.enabled = enabled
    prefs.edit().putBoolean(KEY_SOUNDS_ENABLED, enabled).apply()
    _state.update { it.copy(soundsEnabled = enabled) }
  }

  fun setHapticsEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_HAPTICS_ENABLED, enabled).apply()
    _state.update { it.copy(hapticsEnabled = enabled) }
  }

  fun setAutoConnectOnStart(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_AUTO_CONNECT, enabled).apply()
    _state.update { it.copy(autoConnectOnStart = enabled) }
  }

  fun setRoutingMode(mode: RoutingMode) {
    prefs.edit().putString(KEY_ROUTING_MODE, mode.name).apply()
    _state.update { it.copy(routingMode = mode) }
  }

  fun toggleFavoriteServer(serverId: String): Boolean {
    val current = _state.value.favoriteServerIds
    val nowFavorite = !current.contains(serverId)
    val updated = if (nowFavorite) current + serverId else current - serverId
    prefs.edit().putStringSet(KEY_FAVORITES, updated).apply()
    _state.update { it.copy(favoriteServerIds = updated) }
    return nowFavorite
  }

  fun toggleExcludedPackage(packageName: String) {
    val current = _state.value.excludedPackages
    val updated = if (current.contains(packageName)) current - packageName else current + packageName
    prefs.edit().putStringSet(KEY_EXCLUDED_PKGS, updated).apply()
    _state.update { it.copy(excludedPackages = updated) }
  }

  fun addExcludedPackages(packageNames: Collection<String>) {
    if (packageNames.isEmpty()) return
    val updated = _state.value.excludedPackages + packageNames.map { it.trim() }.filter { it.isNotBlank() }
    prefs.edit().putStringSet(KEY_EXCLUDED_PKGS, updated).apply()
    _state.update { it.copy(excludedPackages = updated) }
  }

  fun clearExcludedPackages() {
    prefs.edit().putStringSet(KEY_EXCLUDED_PKGS, emptySet()).apply()
    _state.update { it.copy(excludedPackages = emptySet()) }
  }

  fun addWhitelistDomain(rawDomain: String): Boolean {
    val clean =
      rawDomain.trim()
        .lowercase()
        .removePrefix("https://")
        .removePrefix("http://")
        .substringBefore('/')
        .substringBefore(':')
    if (clean.isBlank() || !clean.contains('.')) return false
    val updated = _state.value.customWhitelistDomains + clean
    prefs.edit().putStringSet(KEY_WHITELIST_DOMAINS, updated).apply()
    _state.update { it.copy(customWhitelistDomains = updated) }
    return true
  }

  fun removeWhitelistDomain(domain: String) {
    val updated = _state.value.customWhitelistDomains - domain
    prefs.edit().putStringSet(KEY_WHITELIST_DOMAINS, updated).apply()
    _state.update { it.copy(customWhitelistDomains = updated) }
  }

  companion object {
    private const val PREFS_NAME = "netconnect_user_prefs"
    private const val KEY_SOUNDS_ENABLED = "sounds_enabled"
    private const val KEY_HAPTICS_ENABLED = "haptics_enabled"
    private const val KEY_AUTO_CONNECT = "auto_connect_on_start"
    private const val KEY_ROUTING_MODE = "routing_mode"
    private const val KEY_FAVORITES = "favorite_server_ids"
    private const val KEY_EXCLUDED_PKGS = "excluded_packages"
    private const val KEY_WHITELIST_DOMAINS = "custom_whitelist_domains"
  }
}
