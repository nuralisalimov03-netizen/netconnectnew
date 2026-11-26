package com.example.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.VpnServer
import com.example.ui.admin.AdminAutoKeySearchDialog
import com.example.ui.admin.AdminBroadcastAndAuditTab
import com.example.ui.admin.AdminDashboardTab
import com.example.ui.admin.AdminServersTab
import com.example.ui.admin.AdminThemeNetworkOtaTab
import com.example.ui.admin.AdminUsersTab
import com.example.ui.admin.BulkImportServersDialog
import com.example.ui.admin.ServerEditorDialog
import com.example.ui.theme.LocalNetConnectPalette
import com.example.vpn.NetConnectVpnService
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminConsoleScreen(
  viewModel: NetConnectViewModel,
  onExitAdmin: () -> Unit,
) {
  BackHandler { onExitAdmin() }

  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val palette = LocalNetConnectPalette.current
  val snackbarHostState = remember { SnackbarHostState() }
  var selectedTab by remember { mutableIntStateOf(0) }
  var editingServer by remember { mutableStateOf<VpnServer?>(null) }
  var showAddServerDialog by remember { mutableStateOf(false) }
  var showBulkImportDialog by remember { mutableStateOf(false) }
  var showAutoSearchDialog by remember { mutableStateOf(false) }

  val userPrefs by viewModel.userPrefs.collectAsStateWithLifecycle()
  val feedback = rememberUiFeedback(userPrefs.soundsEnabled, userPrefs.hapticsEnabled)
  val onlineScanState by viewModel.onlineScanState.collectAsStateWithLifecycle()
  val serversState by viewModel.adminServersState.collectAsStateWithLifecycle()
  val sessionsState by viewModel.adminSessionsState.collectAsStateWithLifecycle()
  val usersState by viewModel.adminUsersState.collectAsStateWithLifecycle()
  val broadcastsState by viewModel.adminBroadcastsState.collectAsStateWithLifecycle()
  val auditLogsState by viewModel.adminAuditLogsState.collectAsStateWithLifecycle()
  val adminsList by viewModel.adminsList.collectAsStateWithLifecycle()
  val appConfig by viewModel.appConfig.collectAsStateWithLifecycle()
  val themePacksState by viewModel.themePacksState.collectAsStateWithLifecycle()
  val wallpaperGenState by viewModel.themeWallpaperGenState.collectAsStateWithLifecycle()
  val pingingIds by viewModel.pingingServerIds.collectAsStateWithLifecycle()
  val isSpeedTesting by viewModel.isFindingFastestServer.collectAsStateWithLifecycle()
  val speedTestStatus by viewModel.speedTestStatusText.collectAsStateWithLifecycle()
  val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

  LaunchedEffect(Unit) {
    viewModel.events.collect { msg -> snackbarHostState.showSnackbar(msg) }
  }

  val stopActiveVpnForTests = {
    val stopIntent =
      Intent(context, NetConnectVpnService::class.java).apply {
        action = NetConnectVpnService.ACTION_DISCONNECT
      }
    runCatching { context.startService(stopIntent) }
    Unit
  }

  val tabs = listOf("Дашборд", "Серверы", "Пользователи", "Тема, сеть и OTA", "Рассылка и аудит")

  Scaffold(
    containerColor = palette.background,
    snackbarHost = { SnackbarHost(snackbarHostState) },
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(containerColor = palette.surface),
        navigationIcon = {
          IconButton(
            onClick = {
              feedback.onBack()
              onExitAdmin()
            },
            modifier = Modifier.size(48.dp).testTag("admin_back_button"),
          ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад")
          }
        },
        title = {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              Icons.Rounded.Shield,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Text("Консоль NetConnect", style = MaterialTheme.typography.titleLarge)
          }
        },
      )
    },
    floatingActionButton = {
      if (selectedTab == 1) {
        FloatingActionButton(
          onClick = {
            feedback.onTap()
            showAddServerDialog = true
          },
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
          modifier = Modifier.testTag("admin_add_server_fab"),
        ) {
          Icon(Icons.Rounded.Add, contentDescription = "Добавить сервер")
        }
      }
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      PrimaryScrollableTabRow(
        selectedTabIndex = selectedTab,
        containerColor = palette.surface,
        edgePadding = 12.dp,
      ) {
        tabs.forEachIndexed { index, title ->
          Tab(
            selected = selectedTab == index,
            onClick = {
              feedback.onFocusSelect()
              selectedTab = index
            },
            text = { Text(title, style = MaterialTheme.typography.labelLarge) },
            modifier = Modifier.testTag("admin_tab_$index"),
          )
        }
      }

      Box(
        modifier = Modifier.widthIn(max = 720.dp).fillMaxSize(),
      ) {
        when (selectedTab) {
          0 ->
            AdminDashboardTab(
              serversState = serversState,
              sessionsState = sessionsState,
              usersState = usersState,
              appConfig = appConfig,
              isBusy = isBusy,
              isSpeedTesting = isSpeedTesting,
              speedTestStatus = speedTestStatus,
              onMeasureAllSpeeds = {
                viewModel.measureAllServersSpeedAdmin(context, stopActiveVpnForTests)
              },
              onToggleMaintenanceQuick = { enabled ->
                viewModel.setMaintenanceModeQuickAdmin(enabled)
              },
              onTerminateAllSessions = { list ->
                viewModel.terminateAllActiveSessionsAdmin(list)
              },
              onClearDisconnectedSessions = { list ->
                viewModel.clearDisconnectedSessionsAdmin(list)
              },
            )
          1 ->
            AdminServersTab(
              serversState = serversState,
              pingingIds = pingingIds,
              isSpeedTesting = isSpeedTesting,
              onEdit = { editingServer = it },
              onClone = { viewModel.cloneServerAdmin(it) },
              onPing = { viewModel.pingSingleServer(it, persistAsAdmin = true) },
              onToggleActive = { viewModel.toggleServerActiveAdmin(it) },
              onDelete = { viewModel.deleteServerAdmin(it) },
              onOpenBulkImport = { showBulkImportDialog = true },
              onOpenAutoKeySearch = { showAutoSearchDialog = true },
              onMeasureAllSpeeds = {
                viewModel.measureAllServersSpeedAdmin(context, stopActiveVpnForTests)
              },
              onNotify = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
            )
          2 ->
            AdminUsersTab(
              sessionsState = sessionsState,
              usersState = usersState,
              adminsList = adminsList,
              isBusy = isBusy,
              onBlockUser = { user, blocked, reason ->
                viewModel.setUserBlockedAdmin(user, blocked, reason)
              },
              onSetUserQuota = { user, limitMb ->
                viewModel.setUserTrafficLimitAdmin(user, limitMb)
              },
              onResetUserTraffic = { user ->
                viewModel.resetUserTrafficAdmin(user)
              },
              onTerminateSession = { session ->
                viewModel.terminateSessionAdmin(session)
              },
              onGrantAdmin = { uid, email, clear ->
                viewModel.addAdminByUid(uid, email, clear)
              },
              onRevokeAdmin = { rec ->
                viewModel.revokeAdminByUid(rec)
              },
              onNotify = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
            )
          3 ->
            AdminThemeNetworkOtaTab(
              appConfig = appConfig,
              adminsList = adminsList,
              themePacksState = themePacksState,
              wallpaperGenState = wallpaperGenState,
              isBusy = isBusy,
              onSaveConfig = { preset, hex, secHex, btnStyle, cornerDp, bgHex, surfaceHex, btnHex, glowEn, gStyle, gIntensity, gColorHex, particles, activeThemeId, themePackId, iconStyle, proto, maint, msg, dns, mtu, bypassLan, blockIpv6, allowPing ->
                AppIconManager.applyIconStyle(context, iconStyle)
                viewModel.updateAppConfigAdmin(
                  themePreset = preset,
                  accentHex = hex,
                  secondaryHex = secHex,
                  buttonStyle = btnStyle,
                  cardCornerDp = cornerDp,
                  customBgHex = bgHex,
                  customSurfaceHex = surfaceHex,
                  customButtonHex = btnHex,
                  glowEnabled = glowEn,
                  glowStyle = gStyle,
                  glowIntensity = gIntensity,
                  glowColorHex = gColorHex,
                  enableAmbientParticles = particles,
                  activeCustomThemeId = activeThemeId,
                  activeThemePackId = themePackId,
                  appIconStyle = iconStyle,
                  defaultProtocol = proto,
                  maintenanceMode = maint,
                  maintenanceMessage = msg,
                  dnsServer = dns,
                  tunMtu = mtu,
                  bypassLan = bypassLan,
                  blockIpv6 = blockIpv6,
                  allowUserPing = allowPing,
                )
              },
              onApplyIconStyleNow = { chosenIcon ->
                AppIconManager.applyIconStyle(context, chosenIcon)
                viewModel.updateAppConfigAdmin(
                  themePreset = appConfig.themePresetEnum,
                  accentHex = appConfig.accentHex,
                  secondaryHex = appConfig.secondaryHex,
                  buttonStyle = appConfig.buttonStyleEnum,
                  cardCornerDp = appConfig.cardCornerDp,
                  customBgHex = appConfig.customBgHex,
                  customSurfaceHex = appConfig.customSurfaceHex,
                  customButtonHex = appConfig.customButtonHex,
                  glowEnabled = appConfig.glowEnabled,
                  glowStyle = appConfig.glowStyleEnum,
                  glowIntensity = appConfig.glowIntensity,
                  glowColorHex = appConfig.glowColorHex,
                  enableAmbientParticles = appConfig.enableAmbientParticles,
                  activeCustomThemeId = appConfig.activeCustomThemeId,
                  activeThemePackId = appConfig.activeThemePackId,
                  appIconStyle = chosenIcon,
                  defaultProtocol = appConfig.defaultProtocolEnum,
                  maintenanceMode = appConfig.maintenanceMode,
                  maintenanceMessage = appConfig.maintenanceMessage,
                  dnsServer = appConfig.dnsServer,
                  tunMtu = appConfig.tunMtu,
                  bypassLan = appConfig.bypassLan,
                  blockIpv6 = appConfig.blockIpv6,
                  allowUserPing = appConfig.allowUserPing,
                )
              },
              onGenerateAiWallpaper = { query -> viewModel.generateThemeWallpaperAi(query) },
              onPickCustomWallpaper = { uri, hint -> viewModel.loadPickedWallpaperImage(context, uri, hint) },
              onClearWallpaperDraft = { viewModel.clearThemeWallpaperDraft() },
              onSaveDraftPack = { title, basePreset, buttonStyle, accentHex, secondaryHex, iconStyle, musicMode, pendingUri, pendingTitle, applyNow ->
                viewModel.saveDraftAsThemePackAdmin(
                  context = context,
                  title = title,
                  basePreset = basePreset,
                  buttonStyle = buttonStyle,
                  accentHex = accentHex,
                  secondaryHex = secondaryHex,
                  iconStyle = iconStyle,
                  musicMode = musicMode,
                  pendingAudioUri = pendingUri,
                  pendingAudioTitle = pendingTitle,
                  applyImmediately = applyNow,
                )
              },
              onApplyThemePack = { pack -> viewModel.applyThemePackGloballyAdmin(pack) },
              onAttachCustomMusicToPack = { pack, uri -> viewModel.attachCustomMusicToPackAdmin(context, pack, uri) },
              onChangePackMusicMode = { pack, mode -> viewModel.updateThemePackMusicModeAdmin(pack, mode) },
              onDeleteThemePack = { pack -> viewModel.deleteThemePackAdmin(context, pack) },
              onPublishOta = { verName, notes, mandatory, forceRestart, url, onDone ->
                viewModel.publishOtaReleaseAdmin(
                  versionName = verName,
                  notes = notes,
                  mandatory = mandatory,
                  forceRestart = forceRestart,
                  downloadUrl = url,
                  onDone = onDone,
                )
              },
              onBroadcastOtaAllEarlierVersions = { notes, onDone ->
                viewModel.broadcastOtaToAllEarlierVersionsAdmin(customNotes = notes, onDone = onDone)
              },
              onAddAdmin = { uid, email, clear -> viewModel.addAdminByUid(uid, email, clear) },
              onRevokeAdmin = { rec -> viewModel.revokeAdminByUid(rec) },
            )
          4 ->
            AdminBroadcastAndAuditTab(
              broadcastsState = broadcastsState,
              auditLogsState = auditLogsState,
              isBusy = isBusy,
              onSendBroadcast = { title, msg, prio, clear ->
                viewModel.sendBroadcastAdmin(title, msg, prio, clear)
              },
              onToggleBroadcast = { viewModel.toggleBroadcastActiveAdmin(it) },
              onDeleteBroadcast = { viewModel.deleteBroadcastAdmin(it) },
              onNotify = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
            )
        }
      }
    }
  }

  if (showAddServerDialog || editingServer != null) {
    ServerEditorDialog(
      initial = editingServer,
      isBusy = isBusy,
      onDismiss = {
        showAddServerDialog = false
        editingServer = null
      },
      onSave = { existingId, name, region, proto, source, host, port, uri, active, notes, existingSpeedBps ->
        viewModel.saveServerAdmin(
          existingId = existingId,
          name = name,
          region = region,
          protocol = proto,
          clientSource = source,
          host = host,
          port = port,
          rawUri = uri,
          active = active,
          notes = notes,
          existingSpeedBps = existingSpeedBps,
        ) {
          showAddServerDialog = false
          editingServer = null
        }
      },
    )
  }

  if (showBulkImportDialog) {
    BulkImportServersDialog(
      isBusy = isBusy,
      onDismiss = { showBulkImportDialog = false },
      onImport = { rawText, closeDialog ->
        viewModel.bulkImportServersAdmin(rawText) { imported, _ ->
          if (imported > 0) closeDialog()
        }
      },
    )
  }

  if (showAutoSearchDialog) {
    AdminAutoKeySearchDialog(
      scanState = onlineScanState,
      isBusy = isBusy,
      onStartScan = { urls, useDefault, filter, probePing ->
        viewModel.scanInternetKeysAdmin(
          customUrlsText = urls,
          useDefaultFeeds = useDefault,
          protocolFilter = filter,
          probePing = probePing,
        )
      },
      onImportSelected = { chosen ->
        viewModel.importDiscoveredKeysAdmin(chosen) {
          showAutoSearchDialog = false
        }
      },
      onDismiss = {
        showAutoSearchDialog = false
      },
    )
  }
}
