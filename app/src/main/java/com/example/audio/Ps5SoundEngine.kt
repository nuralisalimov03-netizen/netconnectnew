package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Low-latency PlayStation 5 DualSense / XMB inspired crystalline UI sound synthesizer.
 * Synthesizes 24 kHz mono PCM waveforms directly in memory with zero external audio assets.
 * Uses USAGE_GAME + CONTENT_TYPE_SONIFICATION so UI cues play audibly over the media audio path.
 */
object Ps5SoundEngine {
  private const val SAMPLE_RATE = 24_000

  @Volatile var enabled: Boolean = true

  private val executor = Executors.newSingleThreadExecutor { runnable ->
    Thread(runnable, "NetConnect-PS5Audio").apply { isDaemon = true }
  }

  private val tickSamples: ShortArray by lazy { generateFocusTick() }
  private val confirmSamples: ShortArray by lazy { generateConfirmChime() }
  private val backSamples: ShortArray by lazy { generateBackWhoosh() }
  private val connectSamples: ShortArray by lazy { generateConnectTriad() }
  private val disconnectSamples: ShortArray by lazy { generateDisconnectTone() }
  private val errorSamples: ShortArray by lazy { generateErrorPulse() }

  @Volatile private var warmedUp = false
  @Volatile private var lastPlayEpochMs = 0L

  fun warmUp(@Suppress("UNUSED_PARAMETER") context: Context? = null) {
    if (warmedUp) return
    warmedUp = true
    executor.execute {
      runCatching {
        tickSamples.size
        confirmSamples.size
        backSamples.size
        connectSamples.size
        disconnectSamples.size
        errorSamples.size
      }
    }
  }

  fun playFocusTick() {
    if (!enabled) return
    playAsync(tickSamples, gain = 0.62f)
  }

  fun playConfirm() {
    if (!enabled) return
    playAsync(confirmSamples, gain = 0.74f)
  }

  fun playBack() {
    if (!enabled) return
    playAsync(backSamples, gain = 0.66f)
  }

  fun playConnectSuccess() {
    if (!enabled) return
    playAsync(connectSamples, gain = 0.85f)
  }

  fun playDisconnect() {
    if (!enabled) return
    playAsync(disconnectSamples, gain = 0.70f)
  }

  fun playError() {
    if (!enabled) return
    playAsync(errorSamples, gain = 0.72f)
  }

  private fun playAsync(samples: ShortArray, gain: Float) {
    val now = System.currentTimeMillis()
    if (now - lastPlayEpochMs < 24L) return
    lastPlayEpochMs = now
    executor.execute {
      var track: AudioTrack? = null
      runCatching {
        val minBuf =
          AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
          ).coerceAtLeast(1024)
        val byteCount = (samples.size * 2).coerceAtLeast(minBuf)
        val attrs =
          AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val format =
          AudioFormat.Builder()
            .setSampleRate(SAMPLE_RATE)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()

        val created =
          AudioTrack.Builder()
            .setAudioAttributes(attrs)
            .setAudioFormat(format)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(byteCount)
            .build()
        track = created

        created.write(samples, 0, samples.size)
        created.setVolume(gain.coerceIn(0f, 1f))
        created.play()
        val durationMs = ((samples.size.toLong() * 1000L) / SAMPLE_RATE) + 35L
        Thread.sleep(durationMs)
      }.also {
        runCatching {
          track?.stop()
          track?.release()
        }
      }
    }
  }

  private fun generateFocusTick(): ShortArray {
    // Crisp glassy PS5 XMB cursor tick (1320 Hz + 2640 Hz crystalline shimmer, 38 ms)
    val count = (SAMPLE_RATE * 0.038).toInt()
    return ShortArray(count) { i ->
      val t = i.toDouble() / SAMPLE_RATE
      val env = exp(-t * 82.0) * (1.0 - exp(-t * 680.0))
      val wave = 0.70 * sin(2.0 * PI * 1320.0 * t) + 0.30 * sin(2.0 * PI * 2640.0 * t)
      (wave * env * Short.MAX_VALUE * 0.92).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }
  }

  private fun generateConfirmChime(): ShortArray {
    // Signature PS5 DualSense confirm chime: F#5 (740 Hz) -> B5 (987.8 Hz) + octave harmonic
    val count = (SAMPLE_RATE * 0.125).toInt()
    val split = (SAMPLE_RATE * 0.036).toInt()
    return ShortArray(count) { i ->
      val t = i.toDouble() / SAMPLE_RATE
      val freq = if (i < split) 739.99 else 987.77
      val localT = if (i < split) t else (i - split).toDouble() / SAMPLE_RATE
      val env = exp(-localT * 24.0) * (1.0 - exp(-localT * 460.0))
      val wave = 0.74 * sin(2.0 * PI * freq * t) + 0.26 * sin(2.0 * PI * freq * 2.0 * t)
      (wave * env * Short.MAX_VALUE * 0.92).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }
  }

  private fun generateBackWhoosh(): ShortArray {
    // Smooth descending PS5 back cue (860 Hz gliding to 440 Hz)
    val count = (SAMPLE_RATE * 0.082).toInt()
    var phase = 0.0
    return ShortArray(count) { i ->
      val t = i.toDouble() / SAMPLE_RATE
      val progress = i.toDouble() / count
      val freq = 860.0 - 420.0 * progress
      phase += 2.0 * PI * freq / SAMPLE_RATE
      val env = exp(-t * 32.0) * (1.0 - exp(-t * 520.0))
      val wave = sin(phase)
      (wave * env * Short.MAX_VALUE * 0.88).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }
  }

  private fun generateConnectTriad(): ShortArray {
    // Atmospheric rising 3-note PS5 connect triad: C5 (523.25) -> G5 (783.99) -> D6 (1174.66)
    val count = (SAMPLE_RATE * 0.36).toInt()
    val n1End = (SAMPLE_RATE * 0.075).toInt()
    val n2End = (SAMPLE_RATE * 0.155).toInt()
    return ShortArray(count) { i ->
      val t = i.toDouble() / SAMPLE_RATE
      val s1 = exp(-t * 14.0) * (1.0 - exp(-t * 320.0)) * sin(2.0 * PI * 523.25 * t)
      val s2 =
        if (i >= n1End) {
          val dt = (i - n1End).toDouble() / SAMPLE_RATE
          exp(-dt * 13.0) * (1.0 - exp(-dt * 320.0)) * sin(2.0 * PI * 783.99 * dt)
        } else 0.0
      val s3 =
        if (i >= n2End) {
          val dt = (i - n2End).toDouble() / SAMPLE_RATE
          exp(-dt * 11.0) * (1.0 - exp(-dt * 300.0)) * (0.78 * sin(2.0 * PI * 1174.66 * dt) + 0.22 * sin(2.0 * PI * 2349.32 * dt))
        } else 0.0
      val mix = (s1 * 0.44 + s2 * 0.48 + s3 * 0.58).coerceIn(-1.0, 1.0)
      (mix * Short.MAX_VALUE * 0.94).toInt().toShort()
    }
  }

  private fun generateDisconnectTone(): ShortArray {
    // Calm two-step release tone: G5 -> D5
    val count = (SAMPLE_RATE * 0.145).toInt()
    val split = (SAMPLE_RATE * 0.055).toInt()
    return ShortArray(count) { i ->
      val t = i.toDouble() / SAMPLE_RATE
      val freq = if (i < split) 783.99 else 587.33
      val localT = if (i < split) t else (i - split).toDouble() / SAMPLE_RATE
      val env = exp(-localT * 22.0) * (1.0 - exp(-localT * 380.0))
      val wave = sin(2.0 * PI * freq * t)
      (wave * env * Short.MAX_VALUE * 0.88).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }
  }

  private fun generateErrorPulse(): ShortArray {
    // Soft double muted low pulse
    val count = (SAMPLE_RATE * 0.145).toInt()
    val split = (SAMPLE_RATE * 0.065).toInt()
    return ShortArray(count) { i ->
      val localT = if (i < split) i.toDouble() / SAMPLE_RATE else (i - split).toDouble() / SAMPLE_RATE
      val freq = if (i < split) 240.0 else 185.0
      val env = exp(-localT * 30.0) * (1.0 - exp(-localT * 400.0))
      val wave = 0.8 * sin(2.0 * PI * freq * localT) + 0.2 * sin(2.0 * PI * freq * 1.5 * localT)
      (wave * env * Short.MAX_VALUE * 0.88).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }
  }
}
