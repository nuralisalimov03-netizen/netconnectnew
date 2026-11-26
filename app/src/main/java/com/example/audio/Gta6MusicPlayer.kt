package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

/**
 * Dedicated looping soundtrack controller for VPN connection music.
 * Supports built-in GTA VI track ("Blood In Your Eyes - Tove Lo") or any custom
 * admin/user audio file attached to a Theme Pack, completely independent from PS5 UI SFX.
 */
object Gta6MusicPlayer {
  private const val TAG = "Gta6MusicPlayer"
  private const val TARGET_VOLUME = 0.85f

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private var mediaPlayer: MediaPlayer? = null
  private var fadeJob: Job? = null
  private var isPlayingRequested = false
  private var activeSourceKey: String? = null

  @Synchronized
  fun syncPlayback(
    context: Context,
    shouldPlay: Boolean,
    customAudioPath: String? = null,
    useDefaultGta6Track: Boolean = true,
  ) {
    val resolvedCustomPath =
      customAudioPath?.takeIf { path ->
        path.isNotBlank() && File(path).let { it.exists() && it.length() > 128L }
      }
    val nextSourceKey =
      when {
        !shouldPlay -> null
        resolvedCustomPath != null -> "file:$resolvedCustomPath"
        useDefaultGta6Track -> "raw:${R.raw.gta6_connect_theme}"
        else -> null
      }

    if (nextSourceKey != null) {
      if (isPlayingRequested && activeSourceKey == nextSourceKey && mediaPlayer != null) return
      if (activeSourceKey != nextSourceKey && mediaPlayer != null) {
        releasePlayerLocked()
      }
      activeSourceKey = nextSourceKey
      startIfNeeded(context.applicationContext, resolvedCustomPath)
    } else {
      activeSourceKey = null
      stopWithFade()
    }
  }

  @Synchronized
  private fun startIfNeeded(appContext: Context, customAudioPath: String?) {
    if (isPlayingRequested && mediaPlayer != null) return
    isPlayingRequested = true
    fadeJob?.cancel()
    fadeJob = null

    val existing = mediaPlayer
    if (existing != null) {
      runCatching {
        if (!existing.isPlaying) {
          existing.start()
        }
        fadeIn(existing)
      }.onFailure {
        releasePlayerLocked()
        createAndStart(appContext, customAudioPath)
      }
      return
    }

    createAndStart(appContext, customAudioPath)
  }

  private fun createAndStart(appContext: Context, customAudioPath: String?) {
    runCatching {
      val mp = MediaPlayer()
      val attrs =
        AudioAttributes.Builder()
          .setUsage(AudioAttributes.USAGE_MEDIA)
          .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
          .build()
      mp.setAudioAttributes(attrs)
      if (customAudioPath != null) {
        mp.setDataSource(customAudioPath)
      } else {
        val afd = appContext.resources.openRawResourceFd(R.raw.gta6_connect_theme)
        mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
        afd.close()
      }
      mp.isLooping = true
      mp.setVolume(0f, 0f)
      mp.setOnErrorListener { _, what, extra ->
        Log.w(TAG, "MediaPlayer error what=$what extra=$extra")
        stopImmediate()
        true
      }
      mp.prepareAsync()
      mp.setOnPreparedListener { prepared ->
        synchronized(this@Gta6MusicPlayer) {
          if (!isPlayingRequested || mediaPlayer !== prepared) {
            runCatching { prepared.release() }
            return@setOnPreparedListener
          }
          prepared.start()
          fadeIn(prepared)
        }
      }
      mediaPlayer = mp
    }.onFailure { e ->
      Log.w(TAG, "Failed to start theme track: ${e.message}")
      isPlayingRequested = false
      releasePlayerLocked()
    }
  }

  private fun fadeIn(player: MediaPlayer) {
    fadeJob?.cancel()
    fadeJob =
      scope.launch {
        val steps = 12
        for (step in 1..steps) {
          if (!isActive || !isPlayingRequested || mediaPlayer !== player) return@launch
          val v = TARGET_VOLUME * (step.toFloat() / steps)
          runCatching { player.setVolume(v, v) }
          delay(45L)
        }
      }
  }

  @Synchronized
  fun stopWithFade() {
    if (!isPlayingRequested && mediaPlayer == null) return
    isPlayingRequested = false
    fadeJob?.cancel()
    val player = mediaPlayer ?: return
    fadeJob =
      scope.launch {
        val steps = 8
        for (step in steps - 1 downTo 0) {
          if (!isActive || isPlayingRequested || mediaPlayer !== player) return@launch
          val v = TARGET_VOLUME * (step.toFloat() / steps)
          runCatching { player.setVolume(v, v) }
          delay(35L)
        }
        synchronized(this@Gta6MusicPlayer) {
          if (!isPlayingRequested && mediaPlayer === player) {
            releasePlayerLocked()
          }
        }
      }
  }

  @Synchronized
  fun stopImmediate() {
    isPlayingRequested = false
    activeSourceKey = null
    fadeJob?.cancel()
    fadeJob = null
    releasePlayerLocked()
  }

  private fun releasePlayerLocked() {
    val player = mediaPlayer
    mediaPlayer = null
    if (player != null) {
      runCatching {
        if (player.isPlaying) {
          player.stop()
        }
      }
      runCatching { player.release() }
    }
  }
}
