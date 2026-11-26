package com.example

import android.Manifest
import android.app.Activity
import android.app.DownloadManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.webkit.URLUtil
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ai.configureAppCheck
import com.example.audio.Gta6MusicPlayer
import com.example.audio.Ps5SoundEngine
import com.example.data.AuthRepository
import com.example.data.NetConnectRepository
import com.example.data.ThemeAssetStore
import com.example.data.UserPreferencesStore
import com.example.data.UserPrefsState
import com.example.model.AppConfig
import com.example.model.ThemeMusicMode
import com.example.model.ThemePreset
import com.example.model.UiState
import com.example.model.VpnConnectionState
import com.example.model.VpnServer
import com.example.ui.AdminConsoleScreen
import com.example.ui.AppIconManager
import com.example.ui.AuthScreen
import com.example.ui.MainVpnScreen
import com.example.ui.NetConnectViewModel
import com.example.ui.OtaUpdateDialog
import com.example.ui.theme.NetConnectTheme
import com.example.vpn.NetConnectVpnService
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_MAIN = "main"
const val ROUTE_ADMIN = "admin"
private const val OTA_PREFS_NAME = "netconnect_ota_prefs"
private const val KEY_APPLIED_OTA_VERSION = "applied_ota_version"

class MainActivity : ComponentActivity() {
  private var incomingAuthLink by mutableStateOf<String?>(null)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    configureAppCheck(this, intent)
    incomingAuthLink = intent?.dataString
    Ps5SoundEngine.warmUp(applicationContext)
    enableEdgeToEdge()
    setContent {
      NetConnectTheme {
        AppContent(
          incomingAuthLink = incomingAuthLink,
          onConsumeIncomingLink = { incomingAuthLink = null },
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    incomingAuthLink = intent.dataString
  }

  override fun onDestroy() {
    Gta6MusicPlayer.stopImmediate()
    super.onDestroy()
  }
}

@Composable
fun AppContent(
  incomingAuthLink: String? = null,
  onConsumeIncomingLink: () -> Unit = {},
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }
  var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

  DisposableEffect(Unit) {
    val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
    Firebase.auth.addAuthStateListener(listener)
    onDispose { Firebase.auth.removeAuthStateListener(listener) }
  }

  LaunchedEffect(Unit) {
    AuthRepository.attemptAutoSignIn(
      context = context,
      credentialManager = credentialManager,
      onAuthSuccess = { currentUser = Firebase.auth.currentUser },
      onUnauthenticated = {},
      scope = scope,
    )
  }

  val user = currentUser
  if (user == null) {
    AuthScreen(
      onAuthSuccess = { currentUser = Firebase.auth.currentUser },
      incomingAuthLink = incomingAuthLink,
      onConsumeIncomingLink = onConsumeIncomingLink,
    )
  } else {
    val uid = user.uid
    key(uid) {
      AuthenticatedNetConnect(
        currentUserId = uid,
        currentUserEmail = user.email,
        onSignOut = {
          val stopIntent =
            Intent(context, NetConnectVpnService::class.java).apply {
              action = NetConnectVpnService.ACTION_DISCONNECT
            }
          runCatching { context.startService(stopIntent) }
          AuthRepository.signOut(credentialManager, scope) {
            currentUser = null
          }
        },
      )
    }
  }
}

@Composable
private fun AuthenticatedNetConnect(
  currentUserId: String,
  currentUserEmail: String?,
  onSignOut: () -> Unit,
) {
  val context = LocalContext.current
  val viewModel: NetConnectViewModel =
    viewModel(
      key = currentUserId,
      factory =
        viewModelFactory {
          initializer {
            val app =
              checkNotNull(this[APPLICATION_KEY]) {
                "APPLICATION_KEY missing from CreationExtras"
              }
            val databaseId = app.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(databaseId)
            val prefsStore = UserPreferencesStore(app)
            NetConnectViewModel(
              repository = NetConnectRepository(db),
              currentUserId = currentUserId,
              currentUserEmail = currentUserEmail,
              prefsStore = prefsStore,
            )
          }
        },
    )

  val appConfig by viewModel.appConfig.collectAsStateWithLifecycle()
  val activeThemePack by viewModel.activeThemePack.collectAsStateWithLifecycle()
  val userPrefs by viewModel.userPrefs.collectAsStateWithLifecycle()
  val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
  val isAdminUnlocked by viewModel.isAdminUnlocked.collectAsStateWithLifecycle()
  val myProfile by viewModel.myProfile.collectAsStateWithLifecycle()
  val broadcasts by viewModel.activeBroadcasts.collectAsStateWithLifecycle()
  val activeServersState by viewModel.activeServersState.collectAsStateWithLifecycle()
  val runtimeStatus by viewModel.runtimeStatus.collectAsStateWithLifecycle()
  val navController = rememberNavController()
  var autoConnectAttempted by remember(currentUserId) { mutableStateOf(false) }

  val otaPrefs = remember(context) { context.getSharedPreferences(OTA_PREFS_NAME, Context.MODE_PRIVATE) }
  var appliedOtaVersion by remember {
    mutableIntStateOf(otaPrefs.getInt(KEY_APPLIED_OTA_VERSION, 0))
  }
  var otaDismissedForVersion by remember { mutableIntStateOf(-1) }
  var forceShowOtaDialog by remember { mutableStateOf(false) }

  var pendingServerToConnect by remember { mutableStateOf<VpnServer?>(null) }
  var lastNotifiedBroadcastId by remember { mutableStateOf<String?>(null) }

  val notificationPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ -> }

  LaunchedEffect(userPrefs.soundsEnabled) {
    Ps5SoundEngine.enabled = userPrefs.soundsEnabled
  }

  val lifecycleOwner = LocalLifecycleOwner.current
  var isAppForeground by remember { mutableStateOf(true) }
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_START -> isAppForeground = true
        Lifecycle.Event.ON_STOP -> isAppForeground = false
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      Gta6MusicPlayer.stopImmediate()
    }
  }

  LaunchedEffect(appConfig.appIconStyleEnum) {
    AppIconManager.applyIconStyle(context, appConfig.appIconStyleEnum)
  }

  val activeMusicMode =
    activeThemePack?.musicModeEnum
      ?: if (appConfig.themePresetEnum == ThemePreset.GTA_6) {
        ThemeMusicMode.GTA6_DEFAULT
      } else {
        ThemeMusicMode.NONE
      }
  val customAudioPath =
    remember(activeThemePack?.id, activeMusicMode) {
      val pack = activeThemePack
      if (activeMusicMode == ThemeMusicMode.CUSTOM_FILE &&
        pack != null &&
        ThemeAssetStore.hasCustomAudio(context, pack.id)
      ) {
        ThemeAssetStore.customAudioFile(context, pack.id).absolutePath
      } else {
        null
      }
    }
  val useDefaultGta6Track =
    activeMusicMode == ThemeMusicMode.GTA6_DEFAULT ||
      (appConfig.themePresetEnum == ThemePreset.GTA_6 &&
        activeMusicMode != ThemeMusicMode.NONE &&
        customAudioPath == null)
  val shouldPlayThemeMusic =
    isAppForeground &&
      runtimeStatus.connectionState != VpnConnectionState.DISCONNECTED &&
      (customAudioPath != null || useDefaultGta6Track)
  LaunchedEffect(shouldPlayThemeMusic, customAudioPath, useDefaultGta6Track) {
    Gta6MusicPlayer.syncPlayback(
      context = context,
      shouldPlay = shouldPlayThemeMusic,
      customAudioPath = customAudioPath,
      useDefaultGta6Track = useDefaultGta6Track,
    )
  }

  LaunchedEffect(Unit) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val granted =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED
      if (!granted) {
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
      }
    }
  }

  LaunchedEffect(myProfile?.blocked, isAdmin) {
    if (myProfile?.blocked == true && !isAdmin) {
      val stopIntent =
        Intent(context, NetConnectVpnService::class.java).apply {
          action = NetConnectVpnService.ACTION_DISCONNECT
        }
      runCatching { context.startService(stopIntent) }
    }
  }

  LaunchedEffect(broadcasts.firstOrNull()?.id) {
    val latest = broadcasts.firstOrNull() ?: return@LaunchedEffect
    if (lastNotifiedBroadcastId != null && lastNotifiedBroadcastId != latest.id) {
      showBroadcastLocalNotification(context, latest.title, latest.message)
    }
    lastNotifiedBroadcastId = latest.id
  }

  val vpnConsentLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
      val server = pendingServerToConnect
      pendingServerToConnect = null
      if (result.resultCode == Activity.RESULT_OK && server != null) {
        startVpnService(context, server, appConfig, userPrefs)
        viewModel.onVpnConnectingStarted(server)
      }
    }

  fun initiateVpnConnection(server: VpnServer) {
    val prepareIntent = VpnService.prepare(context)
    if (prepareIntent != null) {
      pendingServerToConnect = server
      vpnConsentLauncher.launch(prepareIntent)
    } else {
      startVpnService(context, server, appConfig, userPrefs)
      viewModel.onVpnConnectingStarted(server)
    }
  }

  LaunchedEffect(
    userPrefs.autoConnectOnStart,
    activeServersState,
    myProfile?.blocked,
    appConfig.maintenanceMode,
  ) {
    if (!autoConnectAttempted &&
      userPrefs.autoConnectOnStart &&
      runtimeStatus.connectionState == VpnConnectionState.DISCONNECTED &&
      VpnService.prepare(context) == null &&
      myProfile?.blocked != true &&
      (!appConfig.maintenanceMode || isAdmin)
    ) {
      val servers = (activeServersState as? UiState.Success)?.data.orEmpty()
      val target =
        servers.firstOrNull { userPrefs.favoriteServerIds.contains(it.id) }
          ?: servers.firstOrNull()
      if (target != null) {
        autoConnectAttempted = true
        viewModel.selectServer(target.id)
        startVpnService(context, target, appConfig, userPrefs)
        viewModel.onVpnConnectingStarted(target)
      }
    }
  }

  fun stopVpnConnection() {
    val intent =
      Intent(context, NetConnectVpnService::class.java).apply {
        action = NetConnectVpnService.ACTION_DISCONNECT
      }
    runCatching { context.startService(intent) }
  }

  fun restartAppCleanly() {
    stopVpnConnection()
    val activity = context as? Activity
    val component = activity?.componentName ?: Intent(context, MainActivity::class.java).component
    if (component != null) {
      val restartIntent = Intent.makeRestartActivityTask(component)
      restartIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
      context.startActivity(restartIntent)
      activity?.finishAffinity()
    }
  }

  NetConnectTheme(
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
    glowIntensity = appConfig.glowIntensity.toFloat(),
    glowColorHex = appConfig.glowColorHex,
    enableAmbientParticles = appConfig.enableAmbientParticles,
  ) {
    val iosFluidEasing = remember { CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f) }
    NavHost(
      navController = navController,
      startDestination = ROUTE_MAIN,
      enterTransition = {
        slideInHorizontally(
          initialOffsetX = { (it * 0.32f).toInt() },
          animationSpec = tween(360, easing = iosFluidEasing),
        ) + fadeIn(animationSpec = tween(280, easing = iosFluidEasing))
      },
      exitTransition = {
        slideOutHorizontally(
          targetOffsetX = { -(it * 0.16f).toInt() },
          animationSpec = tween(340, easing = iosFluidEasing),
        ) +
          scaleOut(targetScale = 0.96f, animationSpec = tween(340, easing = iosFluidEasing)) +
          fadeOut(animationSpec = tween(240))
      },
      popEnterTransition = {
        slideInHorizontally(
          initialOffsetX = { -(it * 0.16f).toInt() },
          animationSpec = tween(360, easing = iosFluidEasing),
        ) +
          scaleIn(initialScale = 0.96f, animationSpec = tween(360, easing = iosFluidEasing)) +
          fadeIn(animationSpec = tween(280, easing = iosFluidEasing))
      },
      popExitTransition = {
        slideOutHorizontally(
          targetOffsetX = { (it * 0.32f).toInt() },
          animationSpec = tween(340, easing = iosFluidEasing),
        ) + fadeOut(animationSpec = tween(240))
      },
    ) {
      composable(ROUTE_MAIN) {
        MainVpnScreen(
          viewModel = viewModel,
          userEmail = currentUserEmail,
          appliedOtaVersion = appliedOtaVersion,
          onConnectServer = { initiateVpnConnection(it) },
          onFindFastestServer = {
            viewModel.findFastestServerAndConnect(
              context = context,
              onStopVpnIfActive = { stopVpnConnection() },
              onConnectServer = { initiateVpnConnection(it) },
            )
          },
          onDisconnect = { stopVpnConnection() },
          onCheckOtaUpdate = {
            if (appConfig.otaVersion > appliedOtaVersion && appConfig.otaVersion >= 1) {
              otaDismissedForVersion = -1
              forceShowOtaDialog = true
            } else {
              val label = if (appliedOtaVersion <= 0) "базовая v0" else "v$appliedOtaVersion"
              android.widget.Toast.makeText(
                context,
                "У вас актуальная конфигурация ($label)",
                android.widget.Toast.LENGTH_SHORT,
              ).show()
            }
          },
          onOpenAdminConsole = {
            if (isAdminUnlocked) {
              navController.navigate(ROUTE_ADMIN) { launchSingleTop = true }
            }
          },
          onSignOut = onSignOut,
        )
      }
      composable(ROUTE_ADMIN) {
        if (isAdminUnlocked) {
          AdminConsoleScreen(
            viewModel = viewModel,
            onExitAdmin = { navController.popBackStack() },
          )
        }
      }
    }

    val shouldShowOta =
      (appConfig.otaVersion > appliedOtaVersion &&
        appliedOtaVersion >= appConfig.otaMinVersion &&
        otaDismissedForVersion != appConfig.otaVersion) ||
        (forceShowOtaDialog && appConfig.otaVersion >= 1)
    if (shouldShowOta) {
      OtaUpdateDialog(
        appConfig = appConfig,
        onStartApply = { restartAfter ->
          otaPrefs.edit().putInt(KEY_APPLIED_OTA_VERSION, appConfig.otaVersion).apply()
          appliedOtaVersion = appConfig.otaVersion
          forceShowOtaDialog = false
          viewModel.pingAllActiveServers()
          if (restartAfter) {
            restartAppCleanly()
          }
        },
        onOpenExternalDownload = { rawUrl ->
          downloadOrOpenBuildUrl(context, rawUrl, appConfig.otaVersionName)
        },
        onDismissLater = {
          forceShowOtaDialog = false
          otaDismissedForVersion = appConfig.otaVersion
        },
      )
    }
  }
}

private fun startVpnService(
  context: Context,
  server: VpnServer,
  appConfig: AppConfig,
  userPrefs: UserPrefsState,
) {
  val intent =
    Intent(context, NetConnectVpnService::class.java).apply {
      action = NetConnectVpnService.ACTION_CONNECT
      putExtra(NetConnectVpnService.EXTRA_SERVER_ID, server.id)
      putExtra(NetConnectVpnService.EXTRA_SERVER_NAME, server.name)
      putExtra(NetConnectVpnService.EXTRA_HOST, server.host)
      putExtra(NetConnectVpnService.EXTRA_PORT, server.port)
      putExtra(NetConnectVpnService.EXTRA_PROTOCOL, server.protocolEnum.name)
      putExtra(NetConnectVpnService.EXTRA_RAW_URI, server.rawUri)
      putExtra(NetConnectVpnService.EXTRA_DNS_SERVER, appConfig.dnsServer)
      putExtra(NetConnectVpnService.EXTRA_MTU, appConfig.tunMtu)
      putExtra(NetConnectVpnService.EXTRA_BYPASS_LAN, appConfig.bypassLan)
      putExtra(NetConnectVpnService.EXTRA_BLOCK_IPV6, appConfig.blockIpv6)
      putExtra(NetConnectVpnService.EXTRA_ROUTING_MODE, userPrefs.routingMode.name)
      putStringArrayListExtra(
        NetConnectVpnService.EXTRA_EXCLUDED_PACKAGES,
        ArrayList(userPrefs.excludedPackages),
      )
      putStringArrayListExtra(
        NetConnectVpnService.EXTRA_WHITELIST_DOMAINS,
        ArrayList(userPrefs.customWhitelistDomains),
      )
    }
  ContextCompat.startForegroundService(context, intent)
}

private fun showBroadcastLocalNotification(context: Context, title: String, message: String) {
  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
      PackageManager.PERMISSION_GRANTED
  ) {
    return
  }
  val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
  val channelId = "netconnect_broadcasts"
  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
    val channel =
      NotificationChannel(
        channelId,
        context.getString(R.string.broadcast_notification_channel_name),
        NotificationManager.IMPORTANCE_HIGH,
      )
    manager.createNotificationChannel(channel)
  }
  val notification =
    NotificationCompat.Builder(context, channelId)
      .setSmallIcon(R.drawable.brand_logo)
      .setContentTitle(title)
      .setContentText(message)
      .setAutoCancel(true)
      .build()
  manager.notify(title.hashCode(), notification)
}

private fun downloadOrOpenBuildUrl(context: Context, rawUrl: String, versionName: String) {
  val trimmed = rawUrl.trim()
  if (trimmed.isEmpty()) {
    Toast.makeText(context, "Ссылка на сборку не указана", Toast.LENGTH_SHORT).show()
    return
  }
  val normalized =
    if (trimmed.startsWith("https://", ignoreCase = true) ||
      trimmed.startsWith("http://", ignoreCase = true)
    ) {
      trimmed
    } else {
      "https://$trimmed"
    }
  val uri = runCatching { Uri.parse(normalized) }.getOrNull()
  if (uri == null || uri.host.isNullOrBlank()) {
    Toast.makeText(context, "Некорректная ссылка для скачивания", Toast.LENGTH_SHORT).show()
    return
  }

  val lowerPath = (uri.lastPathSegment ?: normalized).lowercase()
  val isDirectFile =
    lowerPath.endsWith(".apk") ||
      lowerPath.endsWith(".aab") ||
      lowerPath.endsWith(".zip") ||
      lowerPath.endsWith(".bin")

  if (isDirectFile) {
    val queued =
      runCatching {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
        if (dm != null) {
          val fileName = URLUtil.guessFileName(normalized, null, null).ifBlank {
            "NetConnect-${versionName.replace(Regex("[^a-zA-Z0-9._-]"), "_")}.apk"
          }
          val req =
            DownloadManager.Request(uri)
              .setTitle("NetConnect $versionName")
              .setDescription("Загрузка обновления сборки")
              .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
              .setAllowedOverMetered(true)
              .setAllowedOverRoaming(true)
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
          } else {
            req.setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, fileName)
          }
          dm.enqueue(req)
          true
        } else {
          false
        }
      }.getOrDefault(false)
    if (queued) {
      Toast.makeText(context, "Скачивание начато — проверьте «Загрузки»", Toast.LENGTH_LONG).show()
      return
    }
  }

  runCatching {
    val viewIntent =
      Intent(Intent.ACTION_VIEW, uri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    context.startActivity(Intent.createChooser(viewIntent, "Открыть ссылку для скачивания"))
  }.onFailure {
    Toast.makeText(context, "Не найдено приложение для скачивания ссылки", Toast.LENGTH_SHORT).show()
  }
}
