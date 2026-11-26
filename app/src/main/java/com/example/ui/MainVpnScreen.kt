package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.audio.Ps5SoundEngine
import com.example.data.ThemeAssetStore
import com.example.model.ButtonStylePreset
import com.example.model.GlowEffectStyle
import com.example.model.RoutingMode
import com.example.model.ThemeMusicMode
import com.example.model.ThemePreset
import com.example.model.UiState
import com.example.model.VpnConnectionState
import com.example.model.VpnServer
import com.example.ui.theme.LocalNetConnectPalette
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCoral
import com.example.ui.theme.StatusGreen
import com.example.vpn.VpnRuntimeBus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun MainVpnScreen(
  viewModel: NetConnectViewModel,
  userEmail: String?,
  appliedOtaVersion: Int,
  onConnectServer: (VpnServer) -> Unit,
  onFindFastestServer: () -> Unit,
  onDisconnect: () -> Unit,
  onCheckOtaUpdate: () -> Unit = {},
  onOpenAdminConsole: () -> Unit,
  onSignOut: () -> Unit,
) {
  val appConfig by viewModel.appConfig.collectAsStateWithLifecycle()
  val activeThemePack by viewModel.activeThemePack.collectAsStateWithLifecycle()
  val userPrefs by viewModel.userPrefs.collectAsStateWithLifecycle()
  val publicIpState by viewModel.publicIpState.collectAsStateWithLifecycle()
  val diagnosticsState by viewModel.diagnosticsState.collectAsStateWithLifecycle()
  val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
  val isAdminUnlocked by viewModel.isAdminUnlocked.collectAsStateWithLifecycle()
  val activeServersState by viewModel.activeServersState.collectAsStateWithLifecycle()
  val filteredServers by viewModel.filteredActiveServers.collectAsStateWithLifecycle()
  val selectedServerId by viewModel.selectedServerId.collectAsStateWithLifecycle()
  val pingingIds by viewModel.pingingServerIds.collectAsStateWithLifecycle()
  val isFindingFastest by viewModel.isFindingFastestServer.collectAsStateWithLifecycle()
  val speedTestStatus by viewModel.speedTestStatusText.collectAsStateWithLifecycle()
  val runtimeStatus by viewModel.runtimeStatus.collectAsStateWithLifecycle()
  val broadcasts by viewModel.activeBroadcasts.collectAsStateWithLifecycle()
  val myProfile by viewModel.myProfile.collectAsStateWithLifecycle()

  val customWallpaperBitmap by
    produceState<ImageBitmap?>(
      initialValue = null,
      key1 = activeThemePack?.id,
      key2 = activeThemePack?.bgImageBase64,
    ) {
      val b64 = activeThemePack?.bgImageBase64.orEmpty()
      value =
        if (b64.isBlank()) null
        else withContext(Dispatchers.Default) { ThemeAssetStore.decodeBase64Bitmap(b64)?.asImageBitmap() }
    }

  val feedback = rememberUiFeedback(userPrefs.soundsEnabled, userPrefs.hapticsEnabled)

  var showAdminPasscodeDialog by remember { mutableStateOf(false) }
  var showBroadcastSheet by remember { mutableStateOf(false) }
  var showAccountSheet by remember { mutableStateOf(false) }
  var showCoreLogsDialog by remember { mutableStateOf(false) }
  var showDoctorDialog by remember { mutableStateOf(false) }
  var showSplitAppsSheet by remember { mutableStateOf(false) }
  var prevConnState by remember { mutableStateOf(runtimeStatus.connectionState) }
  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(Unit) {
    viewModel.events.collect { msg -> snackbarHostState.showSnackbar(msg) }
  }

  LaunchedEffect(runtimeStatus.connectionState, appConfig.themePreset, activeThemePack?.musicMode) {
    val hasThemeSoundtrack =
      appConfig.themePresetEnum == ThemePreset.GTA_6 ||
        (activeThemePack != null && activeThemePack?.musicModeEnum != ThemeMusicMode.NONE)
    if (prevConnState != VpnConnectionState.CONNECTED &&
      runtimeStatus.connectionState == VpnConnectionState.CONNECTED
    ) {
      if (!hasThemeSoundtrack) {
        feedback.onConnectSuccess()
      }
    } else if (prevConnState == VpnConnectionState.CONNECTED &&
      runtimeStatus.connectionState == VpnConnectionState.DISCONNECTED
    ) {
      feedback.onDisconnect()
    }
    prevConnState = runtimeStatus.connectionState
  }

  LaunchedEffect(runtimeStatus.errorMessage) {
    val err = runtimeStatus.errorMessage
    if (!err.isNullOrBlank()) {
      feedback.onError()
      snackbarHostState.showSnackbar(err)
      VpnRuntimeBus.clearError()
    }
  }

  if (myProfile?.blocked == true && !isAdmin) {
    BlockedAccountOverlayScreen(
      reason = myProfile?.blockReason.orEmpty(),
      userEmail = userEmail,
      onSignOut = {
        feedback.onBack()
        onSignOut()
      },
    )
    return
  }

  if (appConfig.maintenanceMode && !isAdmin) {
    MaintenanceOverlayScreen(
      message = appConfig.maintenanceMessage,
      userEmail = userEmail,
      isAdmin = false,
      onEnterAdminCode = {},
      onSignOut = {
        feedback.onBack()
        onSignOut()
      },
    )
    return
  }

  val quotaBytes = (myProfile?.trafficLimitMb ?: 0L) * 1024L * 1024L
  val usedBytes = (myProfile?.totalBytesRx ?: 0L) + (myProfile?.totalBytesTx ?: 0L)
  val isQuotaReached = !isAdmin && quotaBytes > 0L && usedBytes >= quotaBytes

  val allServers = (activeServersState as? UiState.Success)?.data.orEmpty()
  val servers = filteredServers.ifEmpty { allServers }
  val selectedServer =
    servers.firstOrNull { it.id == selectedServerId } ?: servers.firstOrNull()

  val palette = LocalNetConnectPalette.current
  val isSimpleTheme = palette.preset == ThemePreset.SIMPLE_BUTTON_SERVER
  val isDynamicIslandTheme = palette.isDynamicIsland
  val isGta6Theme = palette.isGta6Theme
  val isPs5Theme = palette.isPs5Theme && !isSimpleTheme && !isGta6Theme
  val ps5SweepProgress =
    if (isPs5Theme) {
      val infinite = rememberInfiniteTransition(label = "ps5_bg_sweep")
      val p by
        infinite.animateFloat(
          initialValue = 0.15f,
          targetValue = 0.85f,
          animationSpec =
            infiniteRepeatable(
              animation = tween(5500, easing = FastOutSlowInEasing),
              repeatMode = RepeatMode.Reverse,
            ),
          label = "ps5_glow_pos",
        )
      p
    } else {
      0.5f
    }

  val toggleVpnAction = {
    if (runtimeStatus.connectionState == VpnConnectionState.DISCONNECTED) {
      if (!isQuotaReached) {
        feedback.onTap()
        selectedServer?.let { onConnectServer(it) }
      } else {
        feedback.onError()
      }
      Unit
    } else {
      feedback.onDisconnect()
      onDisconnect()
    }
  }

  val openAdminAction = {
    feedback.onTap()
    if (isAdminUnlocked) onOpenAdminConsole() else showAdminPasscodeDialog = true
  }

  val navBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
  val glowWeight = if (palette.glowEnabled && !isSimpleTheme) palette.glowIntensity.coerceIn(0f, 1f) else 0f

  val showAmbientGlow =
    glowWeight > 0f &&
      palette.glowStyle != GlowEffectStyle.NONE &&
      (!isGta6Theme || runtimeStatus.connectionState != VpnConnectionState.DISCONNECTED)

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(if (isGta6Theme) Color.Black else palette.background)
        .then(
          if (showAmbientGlow) {
            Modifier.drawBehind {
              drawCircle(
                brush =
                  Brush.radialGradient(
                    colors =
                      listOf(
                        palette.glowColor.copy(alpha = (0.28f * glowWeight).coerceIn(0.04f, 0.36f)),
                        Color.Transparent,
                      ),
                    center = Offset(size.width * if (isPs5Theme) ps5SweepProgress else 0.22f, size.height * 0.15f),
                    radius = size.maxDimension * 0.62f,
                  )
              )
            }
          } else {
            Modifier
          }
        )
  ) {
    val activePackBitmap = customWallpaperBitmap
    if (activePackBitmap != null && !isSimpleTheme) {
      Image(
        bitmap = activePackBitmap,
        contentDescription = activeThemePack?.title ?: "Фон темы",
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(
              Brush.verticalGradient(
                colors =
                  listOf(
                    Color.Black.copy(alpha = 0.42f),
                    Color.Black.copy(alpha = 0.60f),
                    Color.Black.copy(alpha = 0.80f),
                  )
              )
            )
      )
    } else if (isGta6Theme) {
      Gta6AnimatedBackground(connectionState = runtimeStatus.connectionState)
    } else if (!isSimpleTheme &&
      palette.enableAmbientParticles &&
      (isPs5Theme || isDynamicIslandTheme || palette.buttonStyle == ButtonStylePreset.PS5_DIODE || palette.buttonStyle == ButtonStylePreset.NEON_OUTLINE)
    ) {
      Ps5AmbientBackground(
        isConnected = runtimeStatus.connectionState == VpnConnectionState.CONNECTED,
        accentColor = palette.glowColor,
      )
    }

    Scaffold(
      containerColor = Color.Transparent,
      snackbarHost = {
        SnackbarHost(
          hostState = snackbarHostState,
          modifier = Modifier.padding(bottom = navBarBottomPadding),
        )
      },
      contentWindowInsets = WindowInsets(0, 0, 0, 0),
      topBar = {
        MainVpnTopBar(
          isDynamicIslandTheme = isDynamicIslandTheme,
          isPs5Theme = isPs5Theme,
          isGta6Theme = isGta6Theme,
          hasCustomWallpaper = activePackBitmap != null && !isSimpleTheme,
          isAdmin = isAdmin,
          broadcastsCount = broadcasts.size,
          connectionState = runtimeStatus.connectionState,
          elapsedSeconds = runtimeStatus.elapsedSeconds,
          activeServerName =
            if (runtimeStatus.connectionState != VpnConnectionState.DISCONNECTED) runtimeStatus.activeServerName
            else selectedServer?.name,
          rxBytesPerSec = runtimeStatus.rxBytesPerSec,
          txBytesPerSec = runtimeStatus.txBytesPerSec,
          onToggleConnect = toggleVpnAction,
          onOpenAdmin = openAdminAction,
          onOpenSettings = {
            feedback.onTap()
            showAccountSheet = true
          },
        )
      },
    ) { innerPadding ->
      Box(
        modifier = Modifier.fillMaxSize().padding(innerPadding).clipToBounds(),
        contentAlignment = Alignment.TopCenter,
      ) {
        LazyColumn(
          modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
          contentPadding =
            PaddingValues(
              start = 20.dp,
              end = 20.dp,
              top = 12.dp,
              bottom = navBarBottomPadding + 28.dp,
            ),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          if (appConfig.maintenanceMode && isAdmin) {
            item {
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = StatusAmber.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, StatusAmber.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Text(
                    text = "Техперерыв активен (доступ только админу)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = StatusAmber,
                    modifier = Modifier.weight(1f),
                  )
                  TextButton(onClick = openAdminAction) { Text("Админ") }
                }
              }
            }
          }

          if (isQuotaReached) {
            item {
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = StatusCoral.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, StatusCoral.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth().testTag("quota_exceeded_banner"),
              ) {
                Row(
                  modifier = Modifier.padding(14.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Icon(Icons.Rounded.Warning, contentDescription = null, tint = StatusCoral)
                  Text(
                    text = "Лимит трафика исчерпан (${myProfile?.trafficLimitMb ?: 0} МБ).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = StatusCoral,
                  )
                }
              }
            }
          }

          item {
            QuickConnectOrb(
              connectionState = runtimeStatus.connectionState,
              elapsedSeconds = runtimeStatus.elapsedSeconds,
              selectedServerName =
                if (runtimeStatus.connectionState != VpnConnectionState.DISCONNECTED) {
                  runtimeStatus.activeServerName
                } else {
                  selectedServer?.name
                },
              enabled =
                !isFindingFastest &&
                  (runtimeStatus.connectionState != VpnConnectionState.DISCONNECTED ||
                    (selectedServer != null && !isQuotaReached)),
              onClick = toggleVpnAction,
            )
          }

          if (!speedTestStatus.isNullOrBlank()) {
            item {
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                border = liquidGlassBorder(MaterialTheme.colorScheme.primary, highlighted = true),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Text(
                    text = speedTestStatus.orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                  )
                  LinearProgressIndicator(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)))
                }
              }
            }
          }

          // Dedicated Russia Whitelist Bypass Card ("Режим обхода белых списков в РФ")
          item {
            WhitelistBypassModeCard(
              isWhitelistActive = userPrefs.routingMode == RoutingMode.WHITELIST,
              isRuBypassActive = userPrefs.routingMode == RoutingMode.RU_BYPASS,
              customItemsCount = userPrefs.excludedPackages.size + userPrefs.customWhitelistDomains.size,
              onToggleWhitelist = {
                feedback.onFocusSelect()
                viewModel.toggleWhitelistMode()
              },
              onOpenWhitelistSettings = {
                feedback.onTap()
                showSplitAppsSheet = true
              },
            )
          }

          item {
            Text(
              text = "Серверы",
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onBackground,
            )
          }

          when (val state = activeServersState) {
            is UiState.Loading -> {
              item {
                Box(
                  modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  CircularProgressIndicator()
                }
              }
            }
            is UiState.Error -> {
              item {
                Surface(
                  shape = RoundedCornerShape(16.dp),
                  color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Text(
                    text = state.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(16.dp),
                  )
                }
              }
            }
            is UiState.Success -> {
              if (servers.isEmpty()) {
                item {
                  Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().testTag("empty_servers_card"),
                  ) {
                    Column(
                      modifier = Modifier.padding(24.dp),
                      horizontalAlignment = Alignment.CenterHorizontally,
                      verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.Dns,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(32.dp),
                      )
                      Text("Нет доступных серверов", style = MaterialTheme.typography.titleMedium)
                      if (isAdmin) {
                        TextButton(onClick = openAdminAction) {
                          Text("Добавить серверы в админ-панели")
                        }
                      }
                    }
                  }
                }
              } else {
                itemsIndexed(servers, key = { _, srv -> srv.id }) { idx, server ->
                  Ps5StaggeredItem(
                    index = idx,
                    enabled = isPs5Theme,
                    iosFluid = isDynamicIslandTheme || palette.isLiquidGlass || isGta6Theme,
                  ) {
                    ServerCard(
                      server = server,
                      selected = selectedServer?.id == server.id,
                      isPinging = pingingIds.contains(server.id),
                      isFavorite = userPrefs.favoriteServerIds.contains(server.id),
                      onSelect = {
                        feedback.onFocusSelect()
                        viewModel.selectServer(server.id)
                      },
                      onPing = {
                        feedback.onTap()
                        if (appConfig.allowUserPing || isAdmin) {
                          viewModel.pingSingleServer(server, persistAsAdmin = false)
                        }
                      },
                      onToggleFavorite = {
                        feedback.onFocusSelect()
                        viewModel.toggleFavoriteServer(server.id)
                      },
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showAdminPasscodeDialog) {
    AdminPasscodeDialog(
      onDismiss = {
        feedback.onBack()
        showAdminPasscodeDialog = false
      },
      onSubmit = { code ->
        val ok = viewModel.tryUnlockAdmin(code)
        if (ok) {
          feedback.onConnectSuccess()
          onOpenAdminConsole()
        } else {
          feedback.onError()
        }
        ok
      },
    )
  }

  if (showBroadcastSheet) {
    BroadcastSheet(
      broadcasts = broadcasts,
      onDismiss = {
        feedback.onBack()
        showBroadcastSheet = false
      },
    )
  }

  if (showAccountSheet) {
    AccountSettingsSheet(
      userEmail = userEmail,
      profile = myProfile,
      appliedOtaVersion = appliedOtaVersion,
      appConfig = appConfig,
      userPrefs = userPrefs,
      broadcastsCount = broadcasts.size,
      hasCoreLogs = runtimeStatus.coreLogs.isNotEmpty(),
      isFindingFastest = isFindingFastest,
      onToggleSounds = { enabled ->
        viewModel.setSoundsEnabled(enabled)
        if (enabled) Ps5SoundEngine.playConfirm()
      },
      onToggleHaptics = { viewModel.setHapticsEnabled(it) },
      onToggleAutoConnect = {
        feedback.onFocusSelect()
        viewModel.setAutoConnectEnabled(it)
      },
      onSelectRoutingMode = {
        feedback.onFocusSelect()
        viewModel.setRoutingMode(it)
      },
      onOpenSplitTunneling = {
        feedback.onTap()
        showSplitAppsSheet = true
      },
      onOpenNotifications = {
        feedback.onTap()
        showBroadcastSheet = true
      },
      onOpenDoctor = {
        feedback.onTap()
        viewModel.checkPublicIp()
        viewModel.runConnectionDiagnostics(selectedServer)
        showDoctorDialog = true
      },
      onFindFastestServer = {
        feedback.onTap()
        onFindFastestServer()
      },
      onOpenCoreLogs = {
        feedback.onTap()
        showCoreLogsDialog = true
      },
      onCheckOtaUpdate = {
        feedback.onTap()
        onCheckOtaUpdate()
      },
      onOpenAdminDialog = openAdminAction,
      onSignOut = {
        feedback.onBack()
        onSignOut()
      },
      onDismiss = {
        feedback.onBack()
        showAccountSheet = false
      },
    )
  }

  if (showDoctorDialog) {
    PublicIpAndDoctorDialog(
      publicIpState = publicIpState,
      diagnosticsState = diagnosticsState,
      isVpnConnected = runtimeStatus.connectionState == VpnConnectionState.CONNECTED,
      onRefreshIp = {
        feedback.onTap()
        viewModel.checkPublicIp()
      },
      onRunDiagnostics = {
        feedback.onTap()
        viewModel.runConnectionDiagnostics(selectedServer)
      },
      onDismiss = {
        feedback.onBack()
        showDoctorDialog = false
      },
    )
  }

  if (showSplitAppsSheet) {
    SplitTunnelingAppsSheet(
      excludedPackages = userPrefs.excludedPackages,
      customWhitelistDomains = userPrefs.customWhitelistDomains,
      onTogglePackage = { pkg ->
        feedback.onFocusSelect()
        viewModel.toggleExcludedPackage(pkg)
      },
      onAddPackages = { pkgs -> viewModel.addExcludedPackages(pkgs) },
      onAddDomain = { domain -> viewModel.addWhitelistDomain(domain) },
      onRemoveDomain = { domain -> viewModel.removeWhitelistDomain(domain) },
      onClearAll = {
        feedback.onBack()
        viewModel.clearExcludedPackages()
      },
      onDismiss = {
        feedback.onBack()
        showSplitAppsSheet = false
      },
    )
  }

  if (showCoreLogsDialog) {
    val clipboard = LocalClipboardManager.current
    val logText = runtimeStatus.coreLogs.joinToString("\n").ifBlank { "Логи пока пусты" }
    AlertDialog(
      onDismissRequest = {
        feedback.onBack()
        showCoreLogsDialog = false
      },
      title = { Text("Журнал ядра VPN") },
      text = {
        Box(modifier = Modifier.height(280.dp).verticalScroll(rememberScrollState())) {
          Text(
            text = logText,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
          )
        }
      },
      confirmButton = {
        TextButton(
          onClick = {
            feedback.onBack()
            showCoreLogsDialog = false
          }
        ) {
          Text("Закрыть")
        }
      },
      dismissButton = {
        TextButton(
          onClick = {
            feedback.onTap()
            clipboard.setText(AnnotatedString(logText))
          }
        ) {
          Text("Копировать")
        }
      },
    )
  }
}

@Composable
private fun MainVpnTopBar(
  isDynamicIslandTheme: Boolean,
  isPs5Theme: Boolean,
  isGta6Theme: Boolean,
  hasCustomWallpaper: Boolean,
  isAdmin: Boolean,
  broadcastsCount: Int,
  connectionState: VpnConnectionState,
  elapsedSeconds: Long,
  activeServerName: String?,
  rxBytesPerSec: Long,
  txBytesPerSec: Long,
  onToggleConnect: () -> Unit,
  onOpenAdmin: () -> Unit,
  onOpenSettings: () -> Unit,
) {
  val palette = LocalNetConnectPalette.current
  val topBarBgColor =
    when {
      hasCustomWallpaper -> Color.Black.copy(alpha = 0.48f)
      isGta6Theme -> Color.Black.copy(alpha = if (connectionState != VpnConnectionState.DISCONNECTED) 0.44f else 0.96f)
      isDynamicIslandTheme || isPs5Theme || palette.isLiquidGlass -> palette.background.copy(alpha = 0.84f)
      else -> palette.background.copy(alpha = 0.98f)
    }
  Surface(
    color = topBarBgColor,
    tonalElevation = 0.dp,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().statusBarsPadding().displayCutoutPadding(),
    ) {
      if (isDynamicIslandTheme) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          DynamicIslandHeader(
            connectionState = connectionState,
            elapsedSeconds = elapsedSeconds,
            activeServerName = activeServerName,
            rxBytesPerSec = rxBytesPerSec,
            txBytesPerSec = txBytesPerSec,
            onToggleConnect = onToggleConnect,
          )
          Row(
            modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              if (isAdmin) {
                LiquidGlassPillButton(
                  onClick = onOpenAdmin,
                  selected = true,
                  contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                  modifier = Modifier.height(48.dp).testTag("admin_console_shortcut_button"),
                ) {
                  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                      imageVector = Icons.Rounded.AdminPanelSettings,
                      contentDescription = stringResource(R.string.admin_mode_title),
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(18.dp),
                    )
                    Text("Админ", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                  }
                }
              }
              LiquidGlassPillButton(
                onClick = onOpenSettings,
                contentPadding = PaddingValues(12.dp),
                modifier = Modifier.size(48.dp).testTag("settings_button"),
              ) {
                BadgedBox(badge = { if (broadcastsCount > 0) Badge() }) {
                  Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = "Настройки и инструменты",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(20.dp),
                  )
                }
              }
            }
          }
        }
      } else {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Image(
              painter = painterResource(id = R.drawable.brand_logo),
              contentDescription = stringResource(R.string.app_name),
              contentScale = ContentScale.Crop,
              modifier =
                Modifier.size(36.dp)
                  .clip(CircleShape)
                  .border(
                    width = if (isPs5Theme) 1.5.dp else 1.dp,
                    brush =
                      if (isPs5Theme) ps5DiodeBrush(highlighted = true)
                      else Brush.linearGradient(listOf(palette.border, palette.border)),
                    shape = CircleShape,
                  ),
            )
            Text(
              text = stringResource(R.string.app_name),
              style = MaterialTheme.typography.headlineSmall,
              color = MaterialTheme.colorScheme.onBackground,
            )
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            if (isAdmin) {
              LiquidGlassPillButton(
                onClick = onOpenAdmin,
                selected = true,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.height(48.dp).testTag("admin_console_shortcut_button"),
              ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  Icon(
                    imageVector = Icons.Rounded.AdminPanelSettings,
                    contentDescription = stringResource(R.string.admin_mode_title),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                  )
                  Text("Админ", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
              }
            }

            IconButton(
              onClick = onOpenSettings,
              modifier = Modifier.size(48.dp).testTag("settings_button"),
            ) {
              BadgedBox(badge = { if (broadcastsCount > 0) Badge() }) {
                Icon(
                  imageVector = Icons.Rounded.Tune,
                  contentDescription = "Настройки и инструменты",
                  tint = MaterialTheme.colorScheme.onBackground,
                )
              }
            }
          }
        }
      }
      HorizontalDivider(thickness = 0.5.dp, color = palette.border.copy(alpha = 0.45f))
    }
  }
}

@Composable
private fun WhitelistBypassModeCard(
  isWhitelistActive: Boolean,
  isRuBypassActive: Boolean,
  customItemsCount: Int,
  onToggleWhitelist: () -> Unit,
  onOpenWhitelistSettings: () -> Unit,
) {
  val palette = LocalNetConnectPalette.current
  val accent = if (isWhitelistActive) StatusGreen else palette.buttonAccent
  val cardShape = RoundedCornerShape(palette.cardCornerDp.dp)

  val useGlassSurface = palette.isLiquidGlass || palette.isPs5Theme || palette.isGta6Theme

  Surface(
    shape = cardShape,
    color =
      when {
        useGlassSurface -> Color.Transparent
        isWhitelistActive -> StatusGreen.copy(alpha = 0.12f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.62f)
      },
    border = liquidGlassBorder(accent = accent, highlighted = isWhitelistActive),
    modifier =
      Modifier.fillMaxWidth()
        .creatorGlowAura(glowColor = accent, highlighted = isWhitelistActive)
        .testTag("whitelist_mode_card"),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .then(
            if (useGlassSurface) {
              Modifier.background(liquidGlassBrush(accent = accent, tintAlpha = if (isWhitelistActive) 0.18f else 0.08f))
            } else {
              Modifier
            }
          )
          .padding(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Shield,
            contentDescription = null,
            tint = if (isWhitelistActive) StatusGreen else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
          )
          Column(Modifier.weight(1f)) {
            Text(
              text = "Режим обхода белых списков (РФ)",
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text =
                when {
                  isWhitelistActive -> "Активен: .ru, банки, Госуслуги и исключения идут напрямую"
                  isRuBypassActive -> "Базовый обход .ru; включите для полного белого списка РФ"
                  else -> "Выкл.: весь трафик идёт через VPN"
                },
              style = MaterialTheme.typography.labelSmall,
              color = if (isWhitelistActive) StatusGreen else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Spacer(Modifier.width(8.dp))
        Switch(
          checked = isWhitelistActive,
          onCheckedChange = { onToggleWhitelist() },
          modifier = Modifier.testTag("whitelist_mode_switch"),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
      ) {
        Text(
          text = "Настроить приложения и домены ($customItemsCount)",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
          modifier =
            Modifier.clip(RoundedCornerShape(8.dp))
              .clickable(onClick = onOpenWhitelistSettings)
              .padding(horizontal = 8.dp, vertical = 6.dp)
              .testTag("whitelist_customize_button"),
        )
      }
    }
  }
}
