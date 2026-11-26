package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ThemeAiGenerator
import com.example.data.NetConnectRepository
import com.example.data.ThemeAssetStore
import com.example.data.UserPreferencesStore
import com.example.data.UserPrefsState
import com.example.model.ActiveSession
import com.example.model.AdminRecord
import com.example.model.AppConfig
import com.example.model.AppIconStyle
import com.example.model.AuditLog
import com.example.model.BroadcastMessage
import com.example.model.BroadcastPriority
import com.example.model.ButtonStylePreset
import com.example.model.ClientSource
import com.example.model.CustomTheme
import com.example.model.DiagnosticStepResult
import com.example.model.GlowEffectStyle
import com.example.model.ProtocolFilter
import com.example.model.PublicIpInfo
import com.example.model.RoutingMode
import com.example.model.SavedThemePack
import com.example.model.ThemeMusicMode
import com.example.model.ThemePreset
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.VpnConnectionState
import com.example.model.VpnProtocol
import com.example.model.VpnServer
import com.example.vpn.DiscoveredProxyKey
import com.example.vpn.NetworkDiagnostics
import com.example.vpn.OnlineKeyScanProgress
import com.example.vpn.OnlineKeyScanner
import com.example.vpn.ServerSpeedTester
import com.example.vpn.SingBoxConfigBuilder
import com.example.vpn.TcpPingTester
import com.example.vpn.VpnRuntimeBus
import com.example.vpn.VpnRuntimeStatus
import com.example.vpn.VpnUriParser
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OnlineScanUiState(
  val isScanning: Boolean = false,
  val progress: OnlineKeyScanProgress? = null,
  val results: List<DiscoveredProxyKey> = emptyList(),
  val error: String? = null,
)

sealed interface ThemeWallpaperGenState {
  data object Idle : ThemeWallpaperGenState
  data class Loading(val query: String) : ThemeWallpaperGenState
  data class Ready(val bitmap: Bitmap, val query: String, val isCustomUpload: Boolean = false) : ThemeWallpaperGenState
  data class Error(val message: String) : ThemeWallpaperGenState
}

@OptIn(ExperimentalCoroutinesApi::class)
class NetConnectViewModel(
  private val repository: NetConnectRepository,
  private val currentUserId: String,
  private val currentUserEmail: String?,
  private val prefsStore: UserPreferencesStore? = null,
) : ViewModel() {

  private val _events = MutableSharedFlow<String>(extraBufferCapacity = 24)
  val events = _events.asSharedFlow()

  private val _fallbackPrefs = MutableStateFlow(UserPrefsState())
  val userPrefs: StateFlow<UserPrefsState> = prefsStore?.state ?: _fallbackPrefs.asStateFlow()

  private val _onlyFavoritesFilter = MutableStateFlow(false)
  val onlyFavoritesFilter: StateFlow<Boolean> = _onlyFavoritesFilter.asStateFlow()

  private val _publicIpState = MutableStateFlow<UiState<PublicIpInfo>?>(null)
  val publicIpState: StateFlow<UiState<PublicIpInfo>?> = _publicIpState.asStateFlow()

  private val _diagnosticsState = MutableStateFlow<UiState<List<DiagnosticStepResult>>?>(null)
  val diagnosticsState: StateFlow<UiState<List<DiagnosticStepResult>>?> = _diagnosticsState.asStateFlow()

  private val _selectedProtocolFilter = MutableStateFlow(ProtocolFilter.ALL)
  val selectedProtocolFilter: StateFlow<ProtocolFilter> = _selectedProtocolFilter.asStateFlow()

  private val _selectedServerId = MutableStateFlow<String?>(null)
  val selectedServerId: StateFlow<String?> = _selectedServerId.asStateFlow()

  private val _localPingsMs = MutableStateFlow<Map<String, Int>>(emptyMap())
  val localPingsMs: StateFlow<Map<String, Int>> = _localPingsMs.asStateFlow()

  private val _localSpeedsBps = MutableStateFlow<Map<String, Long>>(emptyMap())
  val localSpeedsBps: StateFlow<Map<String, Long>> = _localSpeedsBps.asStateFlow()

  private val _pingingServerIds = MutableStateFlow<Set<String>>(emptySet())
  val pingingServerIds: StateFlow<Set<String>> = _pingingServerIds.asStateFlow()

  private val _isFindingFastestServer = MutableStateFlow(false)
  val isFindingFastestServer: StateFlow<Boolean> = _isFindingFastestServer.asStateFlow()

  private val _speedTestStatusText = MutableStateFlow<String?>(null)
  val speedTestStatusText: StateFlow<String?> = _speedTestStatusText.asStateFlow()

  private val _isAdminUnlocked = MutableStateFlow(false)
  val isAdminUnlocked: StateFlow<Boolean> = _isAdminUnlocked.asStateFlow()

  private val _isBusy = MutableStateFlow(false)
  val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

  private val _onlineScanState = MutableStateFlow(OnlineScanUiState())
  val onlineScanState: StateFlow<OnlineScanUiState> = _onlineScanState.asStateFlow()

  private val _themeWallpaperGenState = MutableStateFlow<ThemeWallpaperGenState>(ThemeWallpaperGenState.Idle)
  val themeWallpaperGenState: StateFlow<ThemeWallpaperGenState> = _themeWallpaperGenState.asStateFlow()

  private var activeSessionDocId: String? = null
  private var lastSyncedBytesRx: Long = 0L
  private var lastSyncedBytesTx: Long = 0L
  private var lastTelemetrySyncEpochMs: Long = 0L
  private var lastConnectedServerName: String = ""

  val runtimeStatus: StateFlow<VpnRuntimeStatus> = VpnRuntimeBus.status

  val isAdmin: StateFlow<Boolean> =
    repository
      .observeIsAdmin(currentUserId, currentUserEmail)
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

  val appConfig: StateFlow<AppConfig> =
    repository
      .observeAppConfig()
      .catch { error ->
        unwrapFirestoreOrRethrow(error, "observeAppConfig")
        emit(AppConfig())
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppConfig())

  val myProfile: StateFlow<UserProfile?> =
    repository
      .observeMyUserProfile(currentUserId)
      .catch { error ->
        unwrapFirestoreOrRethrow(error, "observeMyProfile")
        emit(null)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

  val activeServersState: StateFlow<UiState<List<VpnServer>>> =
    repository
      .observeActiveServers()
      .toUiState("observeActiveServers", "Не удалось загрузить серверы")
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val activeBroadcasts: StateFlow<List<BroadcastMessage>> =
    repository
      .observeActiveBroadcasts()
      .catch { error ->
        unwrapFirestoreOrRethrow(error, "observeActiveBroadcasts")
        emit(emptyList())
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val adminServersState: StateFlow<UiState<List<VpnServer>>> =
    isAdmin
      .flatMapLatest { admin ->
        if (!admin) flowOf(UiState.Success(emptyList()))
        else repository.observeAllServersAdmin().toUiState("observeAllServersAdmin", "Ошибка загрузки серверов")
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val adminSessionsState: StateFlow<UiState<List<ActiveSession>>> =
    isAdmin
      .flatMapLatest { admin ->
        if (!admin) flowOf(UiState.Success(emptyList()))
        else repository.observeAllSessionsAdmin().toUiState("observeAllSessionsAdmin", "Ошибка загрузки сессий")
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val adminUsersState: StateFlow<UiState<List<UserProfile>>> =
    isAdmin
      .flatMapLatest { admin ->
        if (!admin) flowOf(UiState.Success(emptyList()))
        else repository.observeAllUsersAdmin().toUiState("observeAllUsersAdmin", "Ошибка загрузки пользователей")
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val adminBroadcastsState: StateFlow<UiState<List<BroadcastMessage>>> =
    isAdmin
      .flatMapLatest { admin ->
        if (!admin) flowOf(UiState.Success(emptyList()))
        else repository.observeAllBroadcastsAdmin().toUiState("observeAllBroadcastsAdmin", "Ошибка загрузки рассылок")
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val adminAuditLogsState: StateFlow<UiState<List<AuditLog>>> =
    isAdmin
      .flatMapLatest { admin ->
        if (!admin) flowOf(UiState.Success(emptyList()))
        else repository.observeAuditLogsAdmin().toUiState("observeAuditLogsAdmin", "Ошибка загрузки журнала аудита")
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val adminsList: StateFlow<List<AdminRecord>> =
    isAdmin
      .flatMapLatest { admin ->
        if (!admin) flowOf(emptyList())
        else
          repository.observeAdminsList().catch { error ->
            unwrapFirestoreOrRethrow(error, "observeAdminsList")
            emit(emptyList())
          }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val adminCustomThemesState: StateFlow<UiState<List<CustomTheme>>> =
    isAdmin
      .flatMapLatest { admin ->
        if (!admin) flowOf(UiState.Success(emptyList()))
        else repository.observeCustomThemesAdmin().toUiState("observeCustomThemesAdmin", "Ошибка загрузки сохранённых тем")
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val themePacksState: StateFlow<UiState<List<SavedThemePack>>> =
    repository
      .observeThemePacks()
      .toUiState("observeThemePacks", "Ошибка загрузки галереи тем")
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val activeThemePack: StateFlow<SavedThemePack?> =
    combine(appConfig, themePacksState) { cfg, packsState ->
      val activeId = cfg.activeThemePackId
      if (activeId.isBlank()) null
      else (packsState as? UiState.Success)?.data?.firstOrNull { it.id == activeId }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

  val filteredActiveServers: StateFlow<List<VpnServer>> =
    combine(
      activeServersState,
      _selectedProtocolFilter,
      _localPingsMs,
      _localSpeedsBps,
      combine(userPrefs, _onlyFavoritesFilter) { prefs, onlyFavs -> prefs.favoriteServerIds to onlyFavs },
    ) { state, filter, pings, speeds, (favoriteIds, onlyFavs) ->
      val list = (state as? UiState.Success)?.data.orEmpty()
      val byProtocol =
        if (filter == ProtocolFilter.ALL) list
        else list.filter { it.protocolEnum.name == filter.name }
      val byFav = if (onlyFavs) byProtocol.filter { favoriteIds.contains(it.id) } else byProtocol
      byFav
        .map { srv ->
          val localPing = pings[srv.id]
          val localSpeed = speeds[srv.id]
          srv.copy(
            pingMs = localPing ?: srv.pingMs,
            speedBps = localSpeed ?: srv.speedBps,
          )
        }
        .sortedWith(compareByDescending<VpnServer> { favoriteIds.contains(it.id) }.thenBy { it.name })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  init {
    viewModelScope.launch {
      Firebase.auth.currentUser?.let { repository.ensureUserProfile(it) }
    }
    viewModelScope.launch {
      isAdmin.collect { admin ->
        if (admin) {
          repository.ensureGlobalConfigExistsForAdmin()
        } else {
          _isAdminUnlocked.value = false
        }
      }
    }
    viewModelScope.launch {
      appConfig.collect { cfg ->
        if (_selectedProtocolFilter.value == ProtocolFilter.ALL && cfg.defaultProtocolEnum != ProtocolFilter.ALL) {
          _selectedProtocolFilter.value = cfg.defaultProtocolEnum
        }
      }
    }
    viewModelScope.launch {
      activeServersState.collect { state ->
        val servers = (state as? UiState.Success)?.data.orEmpty()
        if (_selectedServerId.value == null && servers.isNotEmpty()) {
          _selectedServerId.value = servers.first().id
        } else if (_selectedServerId.value != null && servers.none { it.id == _selectedServerId.value }) {
          _selectedServerId.value = servers.firstOrNull()?.id
        }
      }
    }
    viewModelScope.launch {
      VpnRuntimeBus.status.collect { status ->
        syncTelemetryToFirestore(status)
      }
    }
  }

  fun selectProtocolFilter(filter: ProtocolFilter) {
    _selectedProtocolFilter.value = filter
  }

  fun selectServer(serverId: String) {
    _selectedServerId.value = serverId
  }

  fun toggleOnlyFavoritesFilter() {
    _onlyFavoritesFilter.value = !_onlyFavoritesFilter.value
  }

  fun toggleFavoriteServer(serverId: String) {
    val nowFav =
      if (prefsStore != null) {
        prefsStore.toggleFavoriteServer(serverId)
      } else {
        val cur = _fallbackPrefs.value.favoriteServerIds
        val nextFav = !cur.contains(serverId)
        _fallbackPrefs.update {
          it.copy(favoriteServerIds = if (nextFav) cur + serverId else cur - serverId)
        }
        nextFav
      }
    _events.tryEmit(if (nowFav) "Сервер добавлен в избранное ⭐" else "Сервер убран из избранного")
  }

  fun setSoundsEnabled(enabled: Boolean) {
    if (prefsStore != null) {
      prefsStore.setSoundsEnabled(enabled)
    } else {
      com.example.audio.Ps5SoundEngine.enabled = enabled
      _fallbackPrefs.update { it.copy(soundsEnabled = enabled) }
    }
  }

  fun setHapticsEnabled(enabled: Boolean) {
    if (prefsStore != null) prefsStore.setHapticsEnabled(enabled)
    else _fallbackPrefs.update { it.copy(hapticsEnabled = enabled) }
  }

  fun setAutoConnectEnabled(enabled: Boolean) {
    if (prefsStore != null) prefsStore.setAutoConnectOnStart(enabled)
    else _fallbackPrefs.update { it.copy(autoConnectOnStart = enabled) }
  }

  fun setRoutingMode(mode: RoutingMode) {
    if (prefsStore != null) prefsStore.setRoutingMode(mode)
    else _fallbackPrefs.update { it.copy(routingMode = mode) }
    _events.tryEmit("Режим маршрутизации: ${mode.label}")
  }

  fun toggleExcludedPackage(pkg: String) {
    if (prefsStore != null) {
      prefsStore.toggleExcludedPackage(pkg)
    } else {
      val cur = _fallbackPrefs.value.excludedPackages
      val updated = if (cur.contains(pkg)) cur - pkg else cur + pkg
      _fallbackPrefs.update { it.copy(excludedPackages = updated) }
    }
  }

  fun clearExcludedPackages() {
    if (prefsStore != null) prefsStore.clearExcludedPackages()
    else _fallbackPrefs.update { it.copy(excludedPackages = emptySet()) }
  }

  fun addExcludedPackages(pkgs: Collection<String>) {
    if (pkgs.isEmpty()) return
    if (prefsStore != null) {
      prefsStore.addExcludedPackages(pkgs)
    } else {
      val clean = pkgs.map { it.trim() }.filter { it.isNotBlank() }
      _fallbackPrefs.update { it.copy(excludedPackages = it.excludedPackages + clean) }
    }
    _events.tryEmit("Добавлено в обход VPN: ${pkgs.size} прил.")
  }

  fun toggleWhitelistMode() {
    val next =
      if (userPrefs.value.routingMode == RoutingMode.WHITELIST) RoutingMode.GLOBAL
      else RoutingMode.WHITELIST
    setRoutingMode(next)
  }

  fun addWhitelistDomain(rawDomain: String): Boolean {
    val clean =
      rawDomain.trim()
        .lowercase()
        .removePrefix("https://")
        .removePrefix("http://")
        .substringBefore('/')
        .substringBefore(':')
    if (clean.isBlank() || !clean.contains('.')) {
      _events.tryEmit("Введите корректный домен, например gosuslugi.ru")
      return false
    }
    val added =
      if (prefsStore != null) {
        prefsStore.addWhitelistDomain(clean)
      } else {
        _fallbackPrefs.update { it.copy(customWhitelistDomains = it.customWhitelistDomains + clean) }
        true
      }
    if (added) {
      _events.tryEmit("Домен «$clean» добавлен в белый список")
    }
    return added
  }

  fun removeWhitelistDomain(domain: String) {
    if (prefsStore != null) {
      prefsStore.removeWhitelistDomain(domain)
    } else {
      _fallbackPrefs.update { it.copy(customWhitelistDomains = it.customWhitelistDomains - domain) }
    }
  }

  fun checkPublicIp() {
    val vpnActive = runtimeStatus.value.connectionState == VpnConnectionState.CONNECTED
    viewModelScope.launch {
      _publicIpState.value = UiState.Loading
      NetworkDiagnostics.fetchPublicIp(vpnActive)
        .onSuccess { info -> _publicIpState.value = UiState.Success(info) }
        .onFailure { err ->
          _publicIpState.value = UiState.Error(err.localizedMessage ?: "Не удалось определить внешний IP")
        }
    }
  }

  fun runConnectionDiagnostics(selectedServer: VpnServer?) {
    val vpnActive = runtimeStatus.value.connectionState == VpnConnectionState.CONNECTED
    val dns = appConfig.value.dnsServer
    viewModelScope.launch {
      _diagnosticsState.value = UiState.Loading
      runCatching {
        NetworkDiagnostics.runConnectionDoctor(
          selectedServer = selectedServer,
          dnsServer = dns,
          isVpnConnected = vpnActive,
        )
      }
        .onSuccess { steps -> _diagnosticsState.value = UiState.Success(steps) }
        .onFailure { err ->
          _diagnosticsState.value = UiState.Error(err.localizedMessage ?: "Ошибка диагностики сети")
        }
    }
  }

  fun pingAllActiveServers() {
    val servers = (activeServersState.value as? UiState.Success)?.data.orEmpty()
    if (servers.isEmpty()) return
    viewModelScope.launch {
      _pingingServerIds.update { it + servers.map { s -> s.id } }
      try {
        coroutineScope {
          servers
            .map { server ->
              async {
                val ping = TcpPingTester.measureTcpPingMs(server.host, server.port)
                _localPingsMs.update { it + (server.id to ping) }
                _pingingServerIds.update { it - server.id }
              }
            }
            .awaitAll()
        }
      } finally {
        _pingingServerIds.update { it - servers.map { s -> s.id }.toSet() }
      }
    }
  }

  fun pingSingleServer(server: VpnServer, persistAsAdmin: Boolean) {
    viewModelScope.launch {
      _pingingServerIds.update { it + server.id }
      val ping = TcpPingTester.measureTcpPingMs(server.host, server.port)
      _localPingsMs.update { it + (server.id to ping) }
      if (persistAsAdmin && isAdmin.value) {
        repository.updateServerPingAdmin(server.id, ping)
        repository.recordAuditLog(
          action = "SERVER_PING",
          target = server.name,
          details = if (ping >= 0) "TCP-пинг: ${ping} мс (${server.host}:${server.port})" else "Таймаут TCP (${server.host}:${server.port})",
        )
      }
      _pingingServerIds.update { it - server.id }
      _events.tryEmit(
        if (ping >= 0) "${server.name}: ${ping} мс" else "${server.name}: узел недоступен"
      )
    }
  }

  /**
   * Measures real proxy download throughput through every candidate server (not just TCP ping!)
   * and automatically connects to the server with the highest real speed.
   */
  fun findFastestServerAndConnect(
    context: Context,
    onStopVpnIfActive: () -> Unit,
    onConnectServer: (VpnServer) -> Unit,
  ) {
    if (_isFindingFastestServer.value) return
    val candidates =
      filteredActiveServers.value.ifEmpty {
        (activeServersState.value as? UiState.Success)?.data.orEmpty()
      }
    if (candidates.isEmpty()) {
      _events.tryEmit("Нет доступных серверов для проверки скорости")
      return
    }

    viewModelScope.launch {
      _isFindingFastestServer.value = true
      _pingingServerIds.update { it + candidates.map { s -> s.id } }
      try {
        if (runtimeStatus.value.connectionState != VpnConnectionState.DISCONNECTED) {
          _speedTestStatusText.value = "Остановка текущего туннеля для точного замера…"
          onStopVpnIfActive()
          delay(650L)
        }

        _speedTestStatusText.value = "Замер реальной скорости (${candidates.size} серв.)…"
        var completed = 0
        val results =
          ServerSpeedTester.measureServersSpeed(
            context = context,
            servers = candidates,
            dnsServer = appConfig.value.dnsServer,
          ) { res ->
            completed++
            if (res.pingMs >= 0) {
              _localPingsMs.update { it + (res.serverId to res.pingMs) }
            }
            if (res.speedBps > 0L) {
              _localSpeedsBps.update { it + (res.serverId to res.speedBps) }
            }
            val srvName = candidates.firstOrNull { it.id == res.serverId }?.name ?: "Сервер"
            val speedLabel =
              if (res.speedBps > 0L) VpnUriParser.formatSpeedMbps(res.speedBps) else "ошибка"
            _speedTestStatusText.value = "Проверено $completed/${candidates.size}: $srvName ($speedLabel)"
          }

        val bestResult =
          results
            .filter { it.speedBps > 0L }
            .maxWithOrNull(compareBy<com.example.model.ServerSpeedResult> { it.speedBps }.thenByDescending { -it.pingMs })
            ?: results.filter { it.pingMs >= 0 }.minByOrNull { it.pingMs }

        val bestServer = bestResult?.let { r -> candidates.firstOrNull { it.id == r.serverId } }
        if (bestServer != null && bestResult.speedBps > 0L) {
          _selectedServerId.value = bestServer.id
          val speedLabel = VpnUriParser.formatSpeedMbps(bestResult.speedBps)
          _events.tryEmit("Самый быстрый: ${bestServer.name} ($speedLabel, ${bestResult.pingMs} мс)")
          onConnectServer(bestServer)
        } else {
          _events.tryEmit("Ни один из серверов не передал трафик при тесте скорости")
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _events.tryEmit(e.localizedMessage ?: "Ошибка замера скорости серверов")
      } finally {
        _pingingServerIds.update { it - candidates.map { s -> s.id }.toSet() }
        _isFindingFastestServer.value = false
        _speedTestStatusText.value = null
      }
    }
  }

  fun measureAllServersSpeedAdmin(
    context: Context,
    onStopVpnIfActive: () -> Unit,
  ) {
    if (_isFindingFastestServer.value || !isAdmin.value) return
    val servers = (adminServersState.value as? UiState.Success)?.data.orEmpty()
    if (servers.isEmpty()) {
      _events.tryEmit("Список серверов пуст")
      return
    }
    viewModelScope.launch {
      _isFindingFastestServer.value = true
      _pingingServerIds.update { it + servers.map { s -> s.id } }
      try {
        if (runtimeStatus.value.connectionState != VpnConnectionState.DISCONNECTED) {
          _speedTestStatusText.value = "Остановка VPN перед проверкой всех узлов…"
          onStopVpnIfActive()
          delay(650L)
        }
        _speedTestStatusText.value = "Проверка скорости всех узлов (${servers.size})…"
        val results =
          ServerSpeedTester.measureServersSpeed(
            context = context,
            servers = servers,
            dnsServer = appConfig.value.dnsServer,
          ) { res ->
            if (res.pingMs >= 0) _localPingsMs.update { it + (res.serverId to res.pingMs) }
            if (res.speedBps >= 0L) _localSpeedsBps.update { it + (res.serverId to res.speedBps) }
          }

        var workingCount = 0
        for (res in results) {
          if (res.speedBps > 0L) workingCount++
          repository.updateServerPingAdmin(
            serverId = res.serverId,
            pingMs = res.pingMs,
            speedBps = res.speedBps,
          )
        }
        repository.recordAuditLog(
          action = "SERVER_SPEED_CHECK",
          target = "servers",
          details = "Проверено серверов: ${results.size}, рабочих со скоростью: $workingCount",
        )
        _events.tryEmit("Проверка завершена: $workingCount/${results.size} серверов передают трафик")
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _events.tryEmit(e.localizedMessage ?: "Ошибка массовой проверки")
      } finally {
        _pingingServerIds.update { it - servers.map { s -> s.id }.toSet() }
        _isFindingFastestServer.value = false
        _speedTestStatusText.value = null
      }
    }
  }

  fun onVpnConnectingStarted(server: VpnServer) {
    val sessionId = "sess_${currentUserId}_${System.currentTimeMillis()}"
    activeSessionDocId = sessionId
    lastSyncedBytesRx = 0L
    lastSyncedBytesTx = 0L
    lastTelemetrySyncEpochMs = 0L
    lastConnectedServerName = server.name
    viewModelScope.launch {
      repository.createActiveSession(sessionId, server, "CONNECTING")
    }
  }

  private suspend fun syncTelemetryToFirestore(status: VpnRuntimeStatus) {
    val sessionId = activeSessionDocId ?: return
    val nowMs = System.currentTimeMillis()
    when (status.connectionState) {
      VpnConnectionState.CONNECTING -> Unit
      VpnConnectionState.CONNECTED -> {
        if (lastTelemetrySyncEpochMs == 0L || nowMs - lastTelemetrySyncEpochMs >= 4000L) {
          lastTelemetrySyncEpochMs = nowMs
          repository.updateActiveSessionTelemetry(
            sessionId = sessionId,
            status = "CONNECTED",
            rxBytesPerSec = status.rxBytesPerSec,
            txBytesPerSec = status.txBytesPerSec,
            sessionBytesRx = status.sessionBytesRx,
            sessionBytesTx = status.sessionBytesTx,
          )
          val deltaRx = (status.sessionBytesRx - lastSyncedBytesRx).coerceAtLeast(0L)
          val deltaTx = (status.sessionBytesTx - lastSyncedBytesTx).coerceAtLeast(0L)
          if (deltaRx > 0L || deltaTx > 0L) {
            lastSyncedBytesRx = status.sessionBytesRx
            lastSyncedBytesTx = status.sessionBytesTx
            repository.incrementUserTrafficTotals(deltaRx, deltaTx, lastConnectedServerName)
          }
        }
      }
      VpnConnectionState.DISCONNECTED -> {
        activeSessionDocId = null
        repository.updateActiveSessionTelemetry(
          sessionId = sessionId,
          status = "DISCONNECTED",
          rxBytesPerSec = 0L,
          txBytesPerSec = 0L,
          sessionBytesRx = lastSyncedBytesRx,
          sessionBytesTx = lastSyncedBytesTx,
        )
      }
    }
  }

  fun tryUnlockAdmin(passcode: String): Boolean {
    if (passcode.trim() != ADMIN_PASSCODE) {
      _events.tryEmit("Неверный секретный код администратора")
      return false
    }
    if (!isAdmin.value) {
      _events.tryEmit("Код верен, но у аккаунта ${currentUserEmail ?: currentUserId} нет роли администратора в Firestore")
      return false
    }
    _isAdminUnlocked.value = true
    viewModelScope.launch {
      repository.recordAuditLog(
        action = "ADMIN_LOGIN",
        target = "admin_console",
        details = "Успешный вход в консоль администратора",
      )
    }
    return true
  }

  fun lockAdminMode() {
    _isAdminUnlocked.value = false
  }

  fun saveServerAdmin(
    existingId: String?,
    name: String,
    region: String,
    protocol: VpnProtocol,
    clientSource: ClientSource,
    host: String,
    port: Int,
    rawUri: String,
    active: Boolean,
    notes: String,
    existingSpeedBps: Long = -1L,
    onDone: () -> Unit,
  ) {
    viewModelScope.launch {
      _isBusy.value = true
      val coreCheck = runCatching { SingBoxConfigBuilder.buildProxyOutbound(rawUri, "validate") }
      if (coreCheck.isFailure) {
        _events.tryEmit("Ошибка конфигурации: ${coreCheck.exceptionOrNull()?.localizedMessage ?: "невалидный ключ"}")
        _isBusy.value = false
        return@launch
      }
      val measuredPing = TcpPingTester.measureTcpPingMs(host, port)
      val res =
        repository.upsertServerAdmin(
          existingId = existingId,
          name = name,
          region = region,
          protocol = protocol,
          clientSource = clientSource,
          host = host,
          port = port,
          rawUri = rawUri,
          pingMs = measuredPing,
          speedBps = existingSpeedBps,
          active = active,
          notes = notes,
        )
      res
        .onSuccess { id ->
          val action = if (existingId.isNullOrBlank()) "SERVER_CREATE" else "SERVER_UPDATE"
          repository.recordAuditLog(
            action = action,
            target = id,
            details = "$name (${protocol.displayName}/${clientSource.label}) $host:$port",
          )
          _events.tryEmit("Сервер «$name» сохранен")
          onDone()
        }
        .onFailure { err ->
          _events.tryEmit(err.localizedMessage ?: "Ошибка сохранения сервера")
        }
      _isBusy.value = false
    }
  }

  fun bulkImportServersAdmin(rawUrisText: String, onDone: (Int, Int) -> Unit) {
    val lines =
      rawUrisText
        .lines()
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .take(40)
    if (lines.isEmpty()) {
      _events.tryEmit("Вставьте хотя бы один ключ (vless://, trojan://, vmess://, hy2://, hysteria://, tuic://, ss://, wireguard://, anytls://, shadowtls://, socks://, http://, ssh://)")
      return
    }
    viewModelScope.launch {
      _isBusy.value = true
      var imported = 0
      var failed = 0
      for (line in lines) {
        val parsedRes = VpnUriParser.parse(line)
        val buildRes = runCatching { SingBoxConfigBuilder.buildProxyOutbound(line, "chk") }
        if (parsedRes.isSuccess && buildRes.isSuccess) {
          val parsed = parsedRes.getOrThrow()
          val ping = TcpPingTester.measureTcpPingMs(parsed.host, parsed.port, timeoutMs = 2500)
          val upsertRes =
            repository.upsertServerAdmin(
              existingId = null,
              name = parsed.suggestedName.take(78),
              region = "Авто",
              protocol = parsed.protocol,
              clientSource = parsed.suggestedSource,
              host = parsed.host,
              port = parsed.port,
              rawUri = line,
              pingMs = ping,
              speedBps = -1L,
              active = true,
              notes = "${parsed.transport}/${parsed.security}",
            )
          if (upsertRes.isSuccess) imported++ else failed++
        } else {
          failed++
        }
      }
      if (imported > 0) {
        repository.recordAuditLog(
          action = "SERVER_BULK_IMPORT",
          target = "servers",
          details = "Импортировано ключей: $imported, пропущено с ошибкой: $failed",
        )
      }
      _isBusy.value = false
      _events.tryEmit("Импорт: добавлено $imported, ошибок: $failed")
      onDone(imported, failed)
    }
  }

  fun scanInternetKeysAdmin(
    customUrlsText: String,
    useDefaultFeeds: Boolean,
    protocolFilter: ProtocolFilter,
    probePing: Boolean = true,
  ) {
    if (_onlineScanState.value.isScanning || !isAdmin.value) return
    val existingUris =
      (adminServersState.value as? UiState.Success)?.data
        ?.map { it.rawUri.trim() }
        ?.toSet()
        ?: emptySet()
    viewModelScope.launch {
      _onlineScanState.value =
        OnlineScanUiState(
          isScanning = true,
          progress =
            OnlineKeyScanProgress(
              stage = "Инициализация поиска ключей в сети…",
              fetchedSources = 0,
              totalSources = 0,
              candidatesFound = 0,
              pingedCount = 0,
            ),
          results = emptyList(),
          error = null,
        )
      runCatching {
        OnlineKeyScanner.scanInternetFeeds(
          customUrlsText = customUrlsText,
          useDefaultFeeds = useDefaultFeeds,
          protocolFilter = protocolFilter,
          existingRawUris = existingUris,
          maxResults = 40,
          probePing = probePing,
          onProgress = { progress ->
            _onlineScanState.update { it.copy(progress = progress) }
          },
        )
      }.onSuccess { found ->
        _onlineScanState.value =
          OnlineScanUiState(
            isScanning = false,
            progress = null,
            results = found,
            error =
              if (found.isEmpty()) "Новые ключи не найдены или источники временно недоступны."
              else null,
          )
        if (found.isNotEmpty()) {
          val reachable = found.count { it.pingMs >= 0 }
          _events.tryEmit("Найдено ключей: ${found.size} (доступных по TCP: $reachable)")
        }
      }.onFailure { err ->
        if (err is CancellationException) throw err
        _onlineScanState.value =
          OnlineScanUiState(
            isScanning = false,
            progress = null,
            results = emptyList(),
            error = err.localizedMessage ?: "Ошибка поиска ключей в сети",
          )
      }
    }
  }

  fun importDiscoveredKeysAdmin(
    selectedKeys: List<DiscoveredProxyKey>,
    onDone: () -> Unit,
  ) {
    if (selectedKeys.isEmpty() || !isAdmin.value) return
    viewModelScope.launch {
      _isBusy.value = true
      var imported = 0
      var failed = 0
      for (key in selectedKeys.take(40)) {
        val upsertRes =
          repository.upsertServerAdmin(
            existingId = null,
            name = key.name.take(78),
            region = "Авто • Сеть",
            protocol = key.protocol,
            clientSource = key.clientSource,
            host = key.host,
            port = key.port,
            rawUri = key.rawUri,
            pingMs = key.pingMs,
            speedBps = -1L,
            active = true,
            notes = "${key.transport}/${key.security} (${key.sourceLabel})",
          )
        if (upsertRes.isSuccess) imported++ else failed++
      }
      if (imported > 0) {
        repository.recordAuditLog(
          action = "SERVER_AUTO_DISCOVERY_IMPORT",
          target = "servers",
          details = "Автопоиск в сети: добавлено $imported серверов (ошибок $failed)",
        )
      }
      _isBusy.value = false
      _events.tryEmit("Добавлено из автопоиска: $imported")
      if (imported > 0) {
        val importedSet = selectedKeys.map { it.rawUri }.toSet()
        _onlineScanState.update { state ->
          state.copy(results = state.results.filterNot { importedSet.contains(it.rawUri) })
        }
        onDone()
      }
    }
  }

  fun clearOnlineScanResults() {
    _onlineScanState.value = OnlineScanUiState()
  }

  fun cloneServerAdmin(server: VpnServer) {
    viewModelScope.launch {
      _isBusy.value = true
      repository
        .upsertServerAdmin(
          existingId = null,
          name = "${server.name.take(70)} (Копия)",
          region = server.region,
          protocol = server.protocolEnum,
          clientSource = server.clientSourceEnum,
          host = server.host,
          port = server.port,
          rawUri = server.rawUri,
          pingMs = server.pingMs,
          speedBps = server.speedBps,
          active = false,
          notes = server.notes,
        )
        .onSuccess { newId ->
          repository.recordAuditLog(
            action = "SERVER_CLONE",
            target = newId,
            details = "Клонирован сервер ${server.name}",
          )
          _events.tryEmit("Создана копия «${server.name}»")
        }
        .onFailure { err -> _events.tryEmit(err.localizedMessage ?: "Ошибка клонирования") }
      _isBusy.value = false
    }
  }

  fun toggleServerActiveAdmin(server: VpnServer) {
    viewModelScope.launch {
      val newActive = !server.active
      repository
        .upsertServerAdmin(
          existingId = server.id,
          name = server.name,
          region = server.region,
          protocol = server.protocolEnum,
          clientSource = server.clientSourceEnum,
          host = server.host,
          port = server.port,
          rawUri = server.rawUri,
          pingMs = server.pingMs,
          speedBps = server.speedBps,
          active = newActive,
          notes = server.notes,
        )
        .onSuccess {
          repository.recordAuditLog(
            action = "SERVER_TOGGLE",
            target = server.id,
            details = "${server.name}: active=$newActive",
          )
        }
        .onFailure { err -> _events.tryEmit(err.localizedMessage ?: "Ошибка обновления") }
    }
  }

  fun deleteServerAdmin(server: VpnServer) {
    viewModelScope.launch {
      repository
        .deleteServerAdmin(server.id)
        .onSuccess {
          repository.recordAuditLog(
            action = "SERVER_DELETE",
            target = server.id,
            details = "Удален сервер ${server.name} (${server.host}:${server.port})",
          )
          _events.tryEmit("Сервер «${server.name}» удален")
        }
        .onFailure { err -> _events.tryEmit(err.localizedMessage ?: "Ошибка удаления") }
    }
  }

  fun updateAppConfigAdmin(
    themePreset: ThemePreset,
    accentHex: String,
    secondaryHex: String = appConfig.value.secondaryHex,
    buttonStyle: ButtonStylePreset = appConfig.value.buttonStyleEnum,
    cardCornerDp: Int = appConfig.value.cardCornerDp,
    customBgHex: String = appConfig.value.customBgHex,
    customSurfaceHex: String = appConfig.value.customSurfaceHex,
    customButtonHex: String = appConfig.value.customButtonHex,
    glowEnabled: Boolean = appConfig.value.glowEnabled,
    glowStyle: GlowEffectStyle = appConfig.value.glowStyleEnum,
    glowIntensity: Double = appConfig.value.glowIntensity,
    glowColorHex: String = appConfig.value.glowColorHex,
    enableAmbientParticles: Boolean = appConfig.value.enableAmbientParticles,
    activeCustomThemeId: String = appConfig.value.activeCustomThemeId,
    activeThemePackId: String = appConfig.value.activeThemePackId,
    appIconStyle: AppIconStyle = appConfig.value.appIconStyleEnum,
    defaultProtocol: ProtocolFilter,
    maintenanceMode: Boolean,
    maintenanceMessage: String,
    dnsServer: String,
    tunMtu: Int,
    bypassLan: Boolean,
    blockIpv6: Boolean,
    allowUserPing: Boolean,
  ) {
    viewModelScope.launch {
      _isBusy.value = true
      repository
        .updateAppConfigAdmin(
          themePreset = themePreset,
          accentHex = accentHex,
          secondaryHex = secondaryHex,
          buttonStyle = buttonStyle,
          cardCornerDp = cardCornerDp,
          customBgHex = customBgHex,
          customSurfaceHex = customSurfaceHex,
          customButtonHex = customButtonHex,
          glowEnabled = glowEnabled,
          glowStyle = glowStyle,
          glowIntensity = glowIntensity,
          glowColorHex = glowColorHex,
          enableAmbientParticles = enableAmbientParticles,
          activeCustomThemeId = activeCustomThemeId,
          activeThemePackId = activeThemePackId,
          appIconStyle = appIconStyle,
          defaultProtocol = defaultProtocol,
          maintenanceMode = maintenanceMode,
          maintenanceMessage = maintenanceMessage,
          dnsServer = dnsServer,
          tunMtu = tunMtu,
          bypassLan = bypassLan,
          blockIpv6 = blockIpv6,
          allowUserPing = allowUserPing,
        )
        .onSuccess {
          repository.recordAuditLog(
            action = if (maintenanceMode) "MAINTENANCE_ON" else "CONFIG_UPDATE",
            target = "app_config/global",
            details = "Тема=${themePreset.name}, кнопки=${buttonStyle.name}, иконка=${appIconStyle.name}, пак=${activeThemePackId.ifBlank { "none" }}, DNS=$dnsServer",
          )
          _events.tryEmit("Глобальные настройки, тема и иконка применены")
        }
        .onFailure { err -> _events.tryEmit(err.localizedMessage ?: "Ошибка обновления настроек") }
      _isBusy.value = false
    }
  }

  fun saveCustomThemeAdmin(
    theme: CustomTheme,
    applyGlobally: Boolean,
    onSaved: (String) -> Unit = {},
  ) {
    viewModelScope.launch {
      _isBusy.value = true
      repository
        .upsertCustomThemeAdmin(theme)
        .onSuccess { savedId ->
          val action = if (theme.id.isBlank()) "THEME_CREATE" else "THEME_UPDATE"
          repository.recordAuditLog(
            action = action,
            target = "custom_themes/$savedId",
            details = "${theme.name} • кнопки=${theme.buttonStyleEnum.name} • свечение=${theme.glowStyleEnum.name}",
          )
          if (applyGlobally) {
            val cfg = appConfig.value
            repository.updateAppConfigAdmin(
              themePreset = theme.basePresetEnum,
              accentHex = theme.primaryHex,
              secondaryHex = theme.secondaryHex,
              buttonStyle = theme.buttonStyleEnum,
              cardCornerDp = theme.cardCornerDp,
              customBgHex = theme.backgroundHex,
              customSurfaceHex = theme.surfaceHex,
              customButtonHex = theme.buttonHex,
              glowEnabled = theme.glowEnabled,
              glowStyle = theme.glowStyleEnum,
              glowIntensity = theme.glowIntensity,
              glowColorHex = theme.glowColorHex,
              enableAmbientParticles = theme.enableAmbientParticles,
              activeCustomThemeId = savedId,
              defaultProtocol = cfg.defaultProtocolEnum,
              maintenanceMode = cfg.maintenanceMode,
              maintenanceMessage = cfg.maintenanceMessage,
              dnsServer = cfg.dnsServer,
              tunMtu = cfg.tunMtu,
              bypassLan = cfg.bypassLan,
              blockIpv6 = cfg.blockIpv6,
              allowUserPing = cfg.allowUserPing,
            )
            _events.tryEmit("Тема «${theme.name}» сохранена и применена ко всем")
          } else {
            _events.tryEmit("Тема «${theme.name}» сохранена в Firestore")
          }
          onSaved(savedId)
        }
        .onFailure { err -> _events.tryEmit(err.localizedMessage ?: "Ошибка сохранения темы") }
      _isBusy.value = false
    }
  }

  fun applyCustomThemeAdmin(theme: CustomTheme) {
    val cfg = appConfig.value
    updateAppConfigAdmin(
      themePreset = theme.basePresetEnum,
      accentHex = theme.primaryHex,
      secondaryHex = theme.secondaryHex,
      buttonStyle = theme.buttonStyleEnum,
      cardCornerDp = theme.cardCornerDp,
      customBgHex = theme.backgroundHex,
      customSurfaceHex = theme.surfaceHex,
      customButtonHex = theme.buttonHex,
      glowEnabled = theme.glowEnabled,
      glowStyle = theme.glowStyleEnum,
      glowIntensity = theme.glowIntensity,
      glowColorHex = theme.glowColorHex,
      enableAmbientParticles = theme.enableAmbientParticles,
      activeCustomThemeId = theme.id,
      defaultProtocol = cfg.defaultProtocolEnum,
      maintenanceMode = cfg.maintenanceMode,
      maintenanceMessage = cfg.maintenanceMessage,
      dnsServer = cfg.dnsServer,
      tunMtu = cfg.tunMtu,
      bypassLan = cfg.bypassLan,
      blockIpv6 = cfg.blockIpv6,
      allowUserPing = cfg.allowUserPing,
    )
  }

  fun deleteCustomThemeAdmin(theme: CustomTheme) {
    if (theme.id.isBlank()) return
    viewModelScope.launch {
      _isBusy.value = true
      repository
        .deleteCustomThemeAdmin(theme.id)
        .onSuccess {
          repository.recordAuditLog(
            action = "THEME_DELETE",
            target = "custom_themes/${theme.id}",
            details = "Удалена тема «${theme.name}»",
          )
          _events.tryEmit("Тема «${theme.name}» удалена")
        }
        .onFailure { err -> _events.tryEmit(err.localizedMessage ?: "Ошибка удаления темы") }
      _isBusy.value = false
    }
  }

  fun setMaintenanceModeQuickAdmin(enabled: Boolean) {
    val cfg = appConfig.value
    updateAppConfigAdmin(
      themePreset = cfg.themePresetEnum,
      accentHex = cfg.accentHex,
      secondaryHex = cfg.secondaryHex,
      buttonStyle = cfg.buttonStyleEnum,
      cardCornerDp = cfg.cardCornerDp,
      customBgHex = cfg.customBgHex,
      customSurfaceHex = cfg.customSurfaceHex,
      customButtonHex = cfg.customButtonHex,
      glowEnabled = cfg.glowEnabled,
      glowStyle = cfg.glowStyleEnum,
      glowIntensity = cfg.glowIntensity,
      glowColorHex = cfg.glowColorHex,
      enableAmbientParticles = cfg.enableAmbientParticles,
      activeCustomThemeId = cfg.activeCustomThemeId,
      defaultProtocol = cfg.defaultProtocolEnum,
      maintenanceMode = enabled,
      maintenanceMessage = cfg.maintenanceMessage,
      dnsServer = cfg.dnsServer,
      tunMtu = cfg.tunMtu,
      bypassLan = cfg.bypassLan,
      blockIpv6 = cfg.blockIpv6,
      allowUserPing = cfg.allowUserPing,
    )
  }

  fun generateThemeWallpaperAi(query: String) {
    if (!isAdmin.value) return
    val cleanQuery = query.trim()
    if (cleanQuery.isEmpty()) {
      _themeWallpaperGenState.value =
        ThemeWallpaperGenState.Error("Введите тему (например: Пасха, Новый год, GTA 6, Киберпанк)")
      return
    }
    viewModelScope.launch {
      _themeWallpaperGenState.value = ThemeWallpaperGenState.Loading(cleanQuery)
      ThemeAiGenerator.generateThemeWallpaper(cleanQuery)
        .onSuccess { bitmap ->
          _themeWallpaperGenState.value = ThemeWallpaperGenState.Ready(bitmap, cleanQuery, isCustomUpload = false)
        }
        .onFailure { err ->
          _themeWallpaperGenState.value =
            ThemeWallpaperGenState.Error(err.localizedMessage ?: "Не удалось сгенерировать картинку по запросу")
        }
    }
  }

  fun loadPickedWallpaperImage(context: Context, uri: Uri, titleHint: String) {
    if (!isAdmin.value) return
    viewModelScope.launch {
      _themeWallpaperGenState.value = ThemeWallpaperGenState.Loading(titleHint.ifBlank { "Загрузка фото…" })
      ThemeAssetStore.decodeImageFromUri(context, uri)
        .onSuccess { bitmap ->
          _themeWallpaperGenState.value =
            ThemeWallpaperGenState.Ready(
              bitmap = bitmap,
              query = titleHint.ifBlank { "Свой фон" },
              isCustomUpload = true,
            )
        }
        .onFailure { err ->
          _themeWallpaperGenState.value =
            ThemeWallpaperGenState.Error(err.localizedMessage ?: "Не удалось открыть изображение")
        }
    }
  }

  fun clearThemeWallpaperDraft() {
    _themeWallpaperGenState.value = ThemeWallpaperGenState.Idle
  }

  fun saveDraftAsThemePackAdmin(
    context: Context,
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
    onDone: (String) -> Unit = {},
  ) {
    if (!isAdmin.value) return
    val readyState = _themeWallpaperGenState.value as? ThemeWallpaperGenState.Ready
    val cleanTitle = title.trim().ifBlank { readyState?.query ?: basePreset.label }
    viewModelScope.launch {
      _isBusy.value = true
      val base64 =
        if (readyState != null) {
          ThemeAssetStore.encodeWallpaperToBase64(readyState.bitmap)
        } else {
          ""
        }

      val draftPack =
        SavedThemePack(
          title = cleanTitle,
          queryPrompt = readyState?.query.orEmpty(),
          bgImageBase64 = base64,
          accentHex = accentHex,
          secondaryHex = secondaryHex,
          basePreset = basePreset.name,
          buttonStyle = buttonStyle.name,
          iconStyle = iconStyle.name,
          musicMode = if (pendingAudioUri != null) ThemeMusicMode.CUSTOM_FILE.name else musicMode.name,
          musicTitle =
            when {
              pendingAudioUri != null -> pendingAudioTitle.ifBlank { "Свой трек" }
              musicMode == ThemeMusicMode.GTA6_DEFAULT -> "Blood In Your Eyes — Tove Lo"
              else -> ""
            },
        )

      repository.upsertThemePackAdmin(draftPack)
        .onSuccess { savedId ->
          if (pendingAudioUri != null) {
            val copyRes = ThemeAssetStore.copyCustomAudioUri(context, savedId, pendingAudioUri)
            copyRes.onSuccess { (_, resolvedTitle) ->
              repository.upsertThemePackAdmin(
                draftPack.copy(
                  id = savedId,
                  musicMode = ThemeMusicMode.CUSTOM_FILE.name,
                  musicTitle = resolvedTitle,
                )
              )
            }
          }
          repository.recordAuditLog(
            action = "THEME_PACK_CREATE",
            target = "theme_packs/$savedId",
            details = "Сохранена тема «$cleanTitle» (иконка=${iconStyle.name}, музыка=${draftPack.musicMode})",
          )
          _themeWallpaperGenState.value = ThemeWallpaperGenState.Idle
          if (applyImmediately) {
            val cfg = appConfig.value
            repository.updateAppConfigAdmin(
              themePreset = basePreset,
              accentHex = accentHex,
              secondaryHex = secondaryHex,
              buttonStyle = buttonStyle,
              cardCornerDp = cfg.cardCornerDp,
              customBgHex = "",
              customSurfaceHex = "",
              customButtonHex = "",
              glowEnabled = cfg.glowEnabled,
              glowStyle = cfg.glowStyleEnum,
              glowIntensity = cfg.glowIntensity,
              glowColorHex = cfg.glowColorHex,
              enableAmbientParticles = cfg.enableAmbientParticles,
              activeCustomThemeId = cfg.activeCustomThemeId,
              activeThemePackId = savedId,
              appIconStyle = iconStyle,
              defaultProtocol = cfg.defaultProtocolEnum,
              maintenanceMode = cfg.maintenanceMode,
              maintenanceMessage = cfg.maintenanceMessage,
              dnsServer = cfg.dnsServer,
              tunMtu = cfg.tunMtu,
              bypassLan = cfg.bypassLan,
              blockIpv6 = cfg.blockIpv6,
              allowUserPing = cfg.allowUserPing,
            )
            _events.tryEmit("Тема «$cleanTitle» сохранена и применена!")
          } else {
            _events.tryEmit("Тема «$cleanTitle» сохранена в системе")
          }
          onDone(savedId)
        }
        .onFailure { err -> _events.tryEmit(err.localizedMessage ?: "Ошибка сохранения темы") }
      _isBusy.value = false
    }
  }

  fun attachCustomMusicToPackAdmin(context: Context, pack: SavedThemePack, audioUri: Uri) {
    if (!isAdmin.value || pack.id.isBlank()) return
    viewModelScope.launch {
      _isBusy.value = true
      ThemeAssetStore.copyCustomAudioUri(context, pack.id, audioUri)
        .onSuccess { (_, trackName) ->
          val updated =
            pack.copy(
              musicMode = ThemeMusicMode.CUSTOM_FILE.name,
              musicTitle = trackName,
            )
          repository.upsertThemePackAdmin(updated)
            .onSuccess {
              repository.recordAuditLog(
                action = "THEME_MUSIC_EDIT",
                target = "theme_packs/${pack.id}",
                details = "Музыка «$trackName» привязана к теме «${pack.title}»",
              )
              _events.tryEmit("Трек «$trackName» добавлен к теме «${pack.title}»")
            }
            .onFailure { err -> _events.tryEmit(err.localizedMessage ?: "Ошибка обновления музыки") }
        }
        .onFailure { err -> _events.tryEmit(err.localizedMessage ?: "Ошибка чтения аудиофайла") }
      _isBusy.value = false
    }
  }

  fun updateThemePackMusicModeAdmin(pack: SavedThemePack, mode: ThemeMusicMode) {
    if (!isAdmin.value || pack.id.isBlank()) return
    viewModelScope.launch {
      _isBusy.value = true
      val updated =
        pack.copy(
          musicMode = mode.name,
          musicTitle =
            when (mode) {
              ThemeMusicMode.GTA6_DEFAULT -> "Blood In Your Eyes — Tove Lo"
              ThemeMusicMode.CUSTOM_FILE -> pack.musicTitle.ifBlank { "Свой трек" }
              ThemeMusicMode.NONE -> ""
            },
        )
      repository.upsertThemePackAdmin(updated)
        .onSuccess {
          _events.tryEmit("Музыка темы «${pack.title}»: ${mode.label}")
        }
        .onFailure { err -> _events.tryEmit(err.localizedMessage ?: "Ошибка изменения музыки") }
      _isBusy.value = false
    }
  }

  fun applyThemePackGloballyAdmin(pack: SavedThemePack) {
    val cfg = appConfig.value
    updateAppConfigAdmin(
      themePreset = pack.basePresetEnum,
      accentHex = pack.accentHex,
      secondaryHex = pack.secondaryHex,
      buttonStyle = pack.buttonStyleEnum,
      cardCornerDp = cfg.cardCornerDp,
      customBgHex = "",
      customSurfaceHex = "",
      customButtonHex = "",
      glowEnabled = cfg.glowEnabled,
      glowStyle = cfg.glowStyleEnum,
      glowIntensity = cfg.glowIntensity,
      glowColorHex = "",
      enableAmbientParticles = cfg.enableAmbientParticles,
      activeCustomThemeId = "",
      activeThemePackId = pack.id,
      appIconStyle = pack.iconStyleEnum,
      defaultProtocol = cfg.defaultProtocolEnum,
      maintenanceMode = cfg.maintenanceMode,
      maintenanceMessage = cfg.maintenanceMessage,
      dnsServer = cfg.dnsServer,
      tunMtu = cfg.tunMtu,
      bypassLan = cfg.bypassLan,
      blockIpv6 = cfg.blockIpv6,
      allowUserPing = cfg.allowUserPing,
    )
  }

  fun deleteThemePackAdmin(context: Context, pack: SavedThemePack) {
    if (!isAdmin.value || pack.id.isBlank()) return
    viewModelScope.launch {
      _isBusy.value = true
      repository.deleteThemePackAdmin(pack.id)
        .onSuccess {
          ThemeAssetStore.deletePackAssets(context, pack.id)
          if (appConfig.value.activeThemePackId == pack.id) {
            val cfg = appConfig.value
            repository.updateAppConfigAdmin(
              themePreset = cfg.themePresetEnum,
              accentHex = cfg.accentHex,
              secondaryHex = cfg.secondaryHex,
              buttonStyle = cfg.buttonStyleEnum,
              cardCornerDp = cfg.cardCornerDp,
              customBgHex = cfg.customBgHex,
              customSurfaceHex = cfg.customSurfaceHex,
              customButtonHex = cfg.customButtonHex,
              glowEnabled = cfg.glowEnabled,
              glowStyle = cfg.glowStyleEnum,
              glowIntensity = cfg.glowIntensity,
              glowColorHex = cfg.glowColorHex,
              enableAmbientParticles = cfg.enableAmbientParticles,
              activeCustomThemeId = cfg.activeCustomThemeId,
              activeThemePackId = "",
              appIconStyle = cfg.appIconStyleEnum,
              defaultProtocol = cfg.defaultProtocolEnum,
              maintenanceMode = cfg.maintenanceMode,
              maintenanceMessage = cfg.maintenanceMessage,
              dnsServer = cfg.dnsServer,
              tunMtu = cfg.tunMtu,
              bypassLan = cfg.bypassLan,
              blockIpv6 = cfg.blockIpv6,
              allowUserPing = cfg.allowUserPing,
            )
          }
          _events.tryEmit("Тема «${pack.title}» удалена из системы")
        }
        .onFailure { err -> _events.tryEmit(err.localizedMessage ?: "Ошибка удаления темы") }
      _isBusy.value = false
    }
  }

  fun publishOtaReleaseAdmin(
    versionName: String,
    notes: String,
    mandatory: Boolean,
    forceRestart: Boolean,
    downloadUrl: String,
    minVersion: Int = 0,
    onDone: () -> Unit,
  ) {
    viewModelScope.launch {
      _isBusy.value = true
      val nextVersion = if (appConfig.value.otaVersion < 1) 1 else appConfig.value.otaVersion + 1
      repository
        .publishOtaReleaseAdmin(
          otaVersion = nextVersion,
          otaMinVersion = minVersion.coerceIn(0, nextVersion),
          otaVersionName = versionName,
          otaNotes = notes,
          otaMandatory = mandatory,
          otaForceRestart = forceRestart,
          otaDownloadUrl = downloadUrl,
        )
        .onSuccess {
          repository.recordAuditLog(
            action = "OTA_PUBLISH",
            target = "app_config/global",
            details = "Выпущено OTA v$nextVersion ($versionName) для версий >= v$minVersion, обязательное=$mandatory",
          )
          _events.tryEmit("OTA-обновление v$nextVersion ($versionName) отправлено всем ранним версиям!")
          onDone()
        }
        .onFailure { err -> _events.tryEmit(err.localizedMessage ?: "Ошибка публикации OTA") }
      _isBusy.value = false
    }
  }

  fun broadcastOtaToAllEarlierVersionsAdmin(customNotes: String, onDone: () -> Unit = {}) {
    val nextVersion = if (appConfig.value.otaVersion < 1) 1 else appConfig.value.otaVersion + 1
    val finalNotes =
      customNotes.trim().ifBlank {
        "Критическое OTA-обновление для всех ранних версий: новые темы, иконки, музыка и ускоренные маршруты VPN."
      }
    publishOtaReleaseAdmin(
      versionName = "1.0.$nextVersion (Global)",
      notes = finalNotes,
      mandatory = true,
      forceRestart = true,
      downloadUrl = appConfig.value.otaDownloadUrl,
      minVersion = 0,
      onDone = onDone,
    )
  }

  fun setUserBlockedAdmin(user: UserProfile, blocked: Boolean, reason: String) {
    viewModelScope.launch {
      _isBusy.value = true
      repository
        .setUserBlockedAdmin(user.userId.ifBlank { user.id }, blocked, reason)
        .onSuccess {
          repository.recordAuditLog(
            action = if (blocked) "USER_BLOCK" else "USER_UNBLOCK",
            target = user.email.ifBlank { user.id },
            details = if (blocked) "Заблокирован: $reason" else "Пользователь разблокирован",
          )
          _events.tryEmit(if (blocked) "Пользователь заблокирован" else "Пользователь разблокирован")
        }
        .onFailure { err -> _events.tryEmit(err.localizedMessage ?: "Ошибка блокировки") }
      _isBusy.value = false
    }
  }

  fun setUserTrafficLimitAdmin(user: UserProfile, limitMb: Long) {
    viewModelScope.launch {
      _isBusy.value = true
      repository
        .setUserTrafficLimitAdmin(user.userId.ifBlank { user.id }, limitMb)
        .onSuccess {
          repository.recordAuditLog(
            action = "USER_QUOTA",
            target = user.email.ifBlank { user.id },
            details = if (limitMb > 0L) "Установлен лимит трафика: $limitMb МБ" else "Установлен безлимит трафика",
          )
          _events.tryEmit("Квота трафика обновлена")
        }
        .onFailure { err -> _events.tryEmit(err.localizedMessage ?: "Ошибка изменения квоты") }
      _isBusy.value = false
    }
  }

  fun resetUserTrafficAdmin(user: UserProfile) {
    viewModelScope.launch {
      _isBusy.value = true
      repository
        .resetUserTrafficAdmin(user.userId.ifBlank { user.id })
        .onSuccess {
          repository.recordAuditLog(
            action = "USER_TRAFFIC_RESET",
            target = user.email.ifBlank { user.id },
            details = "Сброшен счетчик трафика пользователя",
          )
          _events.tryEmit("Счетчик трафика сброшен")
        }
        .onFailure { err -> _events.tryEmit(err.localizedMessage ?: "Ошибка сброса трафика") }
      _isBusy.value = false
    }
  }

  fun terminateSessionAdmin(session: ActiveSession) {
    viewModelScope.launch {
      repository
        .terminateSessionAdmin(session.id)
        .onSuccess {
          repository.recordAuditLog(
            action = "SESSION_TERMINATE",
            target = session.id,
            details = "Принудительно завершена сессия ${session.userEmail} (${session.serverName})",
          )
          _events.tryEmit("Сессия завершена")
        }
        .onFailure { err -> _events.tryEmit(err.localizedMessage ?: "Ошибка завершения сессии") }
    }
  }

  fun terminateAllActiveSessionsAdmin(sessions: List<ActiveSession>) {
    val active = sessions.filter { it.status == "CONNECTED" || it.status == "CONNECTING" }
    if (active.isEmpty()) {
      _events.tryEmit("Нет активных сессий")
      return
    }
    viewModelScope.launch {
      _isBusy.value = true
      var count = 0
      for (s in active) {
        if (repository.terminateSessionAdmin(s.id).isSuccess) count++
      }
      repository.recordAuditLog(
        action = "SESSIONS_TERMINATE_ALL",
        target = "active_sessions",
        details = "Массово остановлено активных сессий: $count",
      )
      _isBusy.value = false
      _events.tryEmit("Остановлено сессий: $count")
    }
  }

  fun clearDisconnectedSessionsAdmin(sessions: List<ActiveSession>) {
    val old = sessions.filter { it.status == "DISCONNECTED" }
    if (old.isEmpty()) {
      _events.tryEmit("Нет завершенных сессий для очистки")
      return
    }
    viewModelScope.launch {
      _isBusy.value = true
      var deleted = 0
      for (s in old) {
        if (repository.deleteSessionAdmin(s.id).isSuccess) deleted++
      }
      repository.recordAuditLog(
        action = "SESSIONS_CLEANUP",
        target = "active_sessions",
        details = "Очищено завершенных сессий: $deleted",
      )
      _isBusy.value = false
      _events.tryEmit("Очищено записей: $deleted")
    }
  }

  fun sendBroadcastAdmin(
    title: String,
    message: String,
    priority: BroadcastPriority,
    onDone: () -> Unit,
  ) {
    viewModelScope.launch {
      _isBusy.value = true
      repository
        .sendBroadcastAdmin(title, message, priority)
        .onSuccess { id ->
          repository.recordAuditLog(
            action = "BROADCAST_SEND",
            target = id,
            details = "[$priority] $title: ${message.take(120)}",
          )
          _events.tryEmit("Уведомление отправлено всем пользователям")
          onDone()
        }
        .onFailure { err -> _events.tryEmit(err.localizedMessage ?: "Ошибка отправки рассылки") }
      _isBusy.value = false
    }
  }

  fun toggleBroadcastActiveAdmin(item: BroadcastMessage) {
    viewModelScope.launch {
      val next = !item.active
      repository
        .toggleBroadcastActiveAdmin(item.id, next)
        .onSuccess {
          repository.recordAuditLog(
            action = "BROADCAST_TOGGLE",
            target = item.id,
            details = "${item.title}: active=$next",
          )
        }
        .onFailure { err -> _events.tryEmit(err.localizedMessage ?: "Ошибка") }
    }
  }

  fun deleteBroadcastAdmin(item: BroadcastMessage) {
    viewModelScope.launch {
      repository
        .deleteBroadcastAdmin(item.id)
        .onSuccess {
          repository.recordAuditLog(
            action = "BROADCAST_DELETE",
            target = item.id,
            details = "Удалена рассылка ${item.title}",
          )
        }
        .onFailure { err -> _events.tryEmit(err.localizedMessage ?: "Ошибка удаления") }
    }
  }

  fun addAdminByUid(uid: String, email: String, onDone: () -> Unit) {
    viewModelScope.launch {
      _isBusy.value = true
      repository
        .addAdminByUid(uid, email)
        .onSuccess {
          repository.recordAuditLog(
            action = "ADMIN_GRANT",
            target = uid,
            details = "Назначен администратор $email",
          )
          _events.tryEmit("Администратор добавлен")
          onDone()
        }
        .onFailure { err -> _events.tryEmit(err.localizedMessage ?: "Ошибка добавления") }
      _isBusy.value = false
    }
  }

  fun revokeAdminByUid(record: AdminRecord) {
    if (record.uid == currentUserId) {
      _events.tryEmit("Нельзя снять права администратора с самого себя")
      return
    }
    viewModelScope.launch {
      _isBusy.value = true
      repository
        .revokeAdminByUid(record.uid)
        .onSuccess {
          repository.recordAuditLog(
            action = "ADMIN_REVOKE",
            target = record.uid,
            details = "Сняты права администратора с ${record.email}",
          )
          _events.tryEmit("Права администратора сняты")
        }
        .onFailure { err -> _events.tryEmit(err.localizedMessage ?: "Ошибка снятия прав") }
      _isBusy.value = false
    }
  }

  private fun <T> Flow<T>.toUiState(tag: String, fallbackError: String): Flow<UiState<T>> =
    this.map<T, UiState<T>> { UiState.Success(it) }.catch { error ->
      val rootError = unwrapFirestoreOrRethrow(error, tag)
      emit(UiState.Error(rootError.message ?: fallbackError))
    }

  private fun unwrapFirestoreOrRethrow(error: Throwable, tag: String): Throwable {
    val firestoreError =
      generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    if (firestoreError == null && error is CancellationException) throw error
    val root = firestoreError ?: error
    Log.w(TAG, "Stream error in $tag", root)
    return root
  }

  companion object {
    private const val TAG = "NetConnectVM"
    const val ADMIN_PASSCODE = "01082014"
  }
}
