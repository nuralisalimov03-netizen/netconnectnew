package com.example.vpn

import android.content.Context
import android.util.Log
import io.nekohasekai.libbox.Libbox
import io.nekohasekai.libbox.SetupOptions
import kotlinx.coroutines.sync.Mutex
import java.io.File

object LibboxSupport {
  private const val TAG = "LibboxSupport"

  val commandServerMutex = Mutex()

  @Volatile
  private var initialized = false

  fun ensureSetup(context: Context) {
    if (initialized) return
    synchronized(this) {
      if (initialized) return
      val appCtx = context.applicationContext
      val baseDir = File(appCtx.filesDir, "singbox").apply { mkdirs() }
      val workDir = File(appCtx.filesDir, "singbox_work").apply { mkdirs() }
      val tmpDir = File(appCtx.cacheDir, "singbox_tmp").apply { mkdirs() }
      val options =
        SetupOptions().apply {
          basePath = baseDir.absolutePath
          workingPath = workDir.absolutePath
          tempPath = tmpDir.absolutePath
          fixAndroidStack = true
          debug = false
          logMaxLines = 200L
        }
      Libbox.setup(options)
      initialized = true
      val version = runCatching { Libbox.version() }.getOrDefault("unknown")
      Log.i(TAG, "libbox initialized: sing-box $version")
      VpnRuntimeBus.appendCoreLog("libbox ready: $version")
    }
  }
}
