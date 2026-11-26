package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.example.audio.Ps5SoundEngine
import com.example.ui.theme.Ps5DiodeBlue
import com.example.ui.theme.Ps5DiodeCyan
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Stable
class UiFeedbackController(
  private val haptics: HapticFeedback,
  private val soundsEnabled: Boolean,
  private val hapticsEnabled: Boolean,
) {
  fun onTap() {
    if (soundsEnabled) Ps5SoundEngine.playConfirm()
    if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
  }

  fun onFocusSelect() {
    if (soundsEnabled) Ps5SoundEngine.playFocusTick()
    if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
  }

  fun onBack() {
    if (soundsEnabled) Ps5SoundEngine.playBack()
    if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
  }

  fun onConnectSuccess() {
    if (soundsEnabled) Ps5SoundEngine.playConnectSuccess()
    if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
  }

  fun onDisconnect() {
    if (soundsEnabled) Ps5SoundEngine.playDisconnect()
    if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
  }

  fun onError() {
    if (soundsEnabled) Ps5SoundEngine.playError()
    if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
  }
}

@Composable
fun rememberUiFeedback(
  soundsEnabled: Boolean,
  hapticsEnabled: Boolean,
): UiFeedbackController {
  val haptics = LocalHapticFeedback.current
  return remember(haptics, soundsEnabled, hapticsEnabled) {
    UiFeedbackController(
      haptics = haptics,
      soundsEnabled = soundsEnabled,
      hapticsEnabled = hapticsEnabled,
    )
  }
}

private data class Ps5SymbolSpec(
  val xFraction: Float,
  val baseYFraction: Float,
  val speed: Float,
  val sizeDp: Float,
  val shapeType: Int, // 0=Triangle, 1=Circle, 2=Cross, 3=Square
  val phase: Float,
)

private val ps5Particles =
  listOf(
    Ps5SymbolSpec(0.10f, 0.22f, 0.25f, 14f, 0, 0.2f),
    Ps5SymbolSpec(0.86f, 0.16f, 0.30f, 16f, 1, 1.1f),
    Ps5SymbolSpec(0.24f, 0.48f, 0.20f, 12f, 2, 2.3f),
    Ps5SymbolSpec(0.76f, 0.56f, 0.28f, 15f, 3, 3.0f),
    Ps5SymbolSpec(0.14f, 0.78f, 0.22f, 13f, 1, 4.1f),
    Ps5SymbolSpec(0.90f, 0.84f, 0.32f, 14f, 0, 5.0f),
    Ps5SymbolSpec(0.52f, 0.31f, 0.18f, 11f, 3, 2.8f),
    Ps5SymbolSpec(0.42f, 0.88f, 0.24f, 13f, 2, 0.7f),
  )

/**
 * PlayStation 5 cosmic ribbon + drifting △ ○ × □ geometric symbols Canvas overlay.
 */
@Composable
fun Ps5AmbientBackground(
  isConnected: Boolean,
  accentColor: Color = Ps5DiodeBlue,
  modifier: Modifier = Modifier,
) {
  val transition = rememberInfiniteTransition(label = "ps5_ambient_motion")
  val cycle by
    transition.animateFloat(
      initialValue = 0f,
      targetValue = (2.0 * PI).toFloat(),
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 12_000, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "ps5_wave_cycle",
    )
  val pulse by
    transition.animateFloat(
      initialValue = 0.75f,
      targetValue = 1.0f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "ps5_glow_pulse",
    )

  val wavePath1 = remember { Path() }
  val wavePath2 = remember { Path() }
  val trianglePath = remember { Path() }

  Canvas(modifier = modifier.fillMaxSize()) {
    val w = size.width
    val h = size.height

    // Dual cosmic light ribbons inspired by PS5 Home XMB
    wavePath1.reset()
    wavePath2.reset()
    val steps = 28
    for (i in 0..steps) {
      val t = i / steps.toFloat()
      val x = w * t
      val y1 = h * 0.28f + sin(t * 4.2f + cycle) * (h * 0.045f) + cos(t * 2.1f - cycle * 0.5f) * 18f
      val y2 = h * 0.33f + cos(t * 3.8f - cycle * 0.85f) * (h * 0.04f)
      if (i == 0) {
        wavePath1.moveTo(x, y1)
        wavePath2.moveTo(x, y2)
      } else {
        wavePath1.lineTo(x, y1)
        wavePath2.lineTo(x, y2)
      }
    }

    val waveAlpha = if (isConnected) 0.26f else 0.16f
    drawPath(
      path = wavePath1,
      brush =
        Brush.horizontalGradient(
          listOf(
            Color.Transparent,
            accentColor.copy(alpha = waveAlpha * pulse),
            Ps5DiodeCyan.copy(alpha = (waveAlpha + 0.08f) * pulse),
            Color.Transparent,
          )
        ),
      style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round),
    )
    drawPath(
      path = wavePath2,
      brush =
        Brush.horizontalGradient(
          listOf(
            Color.Transparent,
            Ps5DiodeCyan.copy(alpha = waveAlpha * 0.65f),
            accentColor.copy(alpha = waveAlpha * 0.7f),
            Color.Transparent,
          )
        ),
      style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round),
    )

    // Drifting PlayStation symbols (△ ○ × □)
    val strokePx = 1.5.dp.toPx()
    ps5Particles.forEach { spec ->
      val driftY = ((spec.baseYFraction - (cycle / (2.0 * PI).toFloat()) * spec.speed) % 1f + 1f) % 1f
      val driftX = spec.xFraction + sin(cycle + spec.phase) * 0.025f
      val cx = w * driftX
      val cy = h * driftY
      val r = spec.sizeDp.dp.toPx() * 0.5f
      val alpha = (0.09f + 0.07f * sin(cycle * 2f + spec.phase)) * if (isConnected) 1.35f else 1.0f
      val symColor =
        when (spec.shapeType) {
          0 -> Ps5DiodeCyan.copy(alpha = alpha)
          1 -> accentColor.copy(alpha = alpha)
          2 -> Color.White.copy(alpha = alpha * 0.85f)
          else -> Ps5DiodeBlue.copy(alpha = alpha)
        }
      val rotDeg = (cycle * 18f + spec.phase * 40f)
      rotate(degrees = rotDeg, pivot = Offset(cx, cy)) {
        when (spec.shapeType) {
          0 -> {
            // Triangle △ (zero-allocation reuse)
            trianglePath.reset()
            trianglePath.moveTo(cx, cy - r)
            trianglePath.lineTo(cx + r * 0.88f, cy + r * 0.75f)
            trianglePath.lineTo(cx - r * 0.88f, cy + r * 0.75f)
            trianglePath.close()
            drawPath(trianglePath, color = symColor, style = Stroke(width = strokePx, join = StrokeJoin.Round))
          }
          1 -> {
            // Circle ○
            drawCircle(color = symColor, radius = r * 0.82f, center = Offset(cx, cy), style = Stroke(width = strokePx))
          }
          2 -> {
            // Cross ×
            val d = r * 0.72f
            drawLine(symColor, Offset(cx - d, cy - d), Offset(cx + d, cy + d), strokeWidth = strokePx, cap = StrokeCap.Round)
            drawLine(symColor, Offset(cx + d, cy - d), Offset(cx - d, cy + d), strokeWidth = strokePx, cap = StrokeCap.Round)
          }
          else -> {
            // Square □
            val d = r * 0.78f
            drawRect(
              color = symColor,
              topLeft = Offset(cx - d, cy - d),
              size = Size(d * 2f, d * 2f),
              style = Stroke(width = strokePx),
            )
          }
        }
      }
    }
  }
}

/**
 * DualSense glowing bottom light bar underneath selected cards or active controls.
 */
@Composable
fun Ps5FocusLightBar(
  active: Boolean,
  accentColor: Color = Ps5DiodeBlue,
  modifier: Modifier = Modifier,
) {
  val widthFraction by
    animateDpAsState(
      targetValue = if (active) 76.dp else 0.dp,
      animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
      label = "ps5_lightbar_width",
    )
  if (widthFraction > 1.dp) {
    Box(
      modifier = modifier.fillMaxWidth(),
      contentAlignment = Alignment.Center,
    ) {
      Box(
        modifier =
          Modifier.width(widthFraction)
            .height(3.dp)
            .clip(CircleShape)
            .background(
              Brush.horizontalGradient(
                listOf(
                  accentColor.copy(alpha = 0.15f),
                  Ps5DiodeCyan,
                  Color.White.copy(alpha = 0.9f),
                  Ps5DiodeCyan,
                  accentColor.copy(alpha = 0.15f),
                )
              )
            )
      )
    }
  }
}

/**
 * Live 24-sample waveform sparkline curve for RX/TX tunnel speeds.
 */
@Composable
fun LiveTrafficSparkline(
  rxHistory: List<Long>,
  txHistory: List<Long>,
  rxColor: Color,
  txColor: Color,
  modifier: Modifier = Modifier,
) {
  val rxFillPath = remember { Path() }
  val rxLinePath = remember { Path() }
  val txLinePath = remember { Path() }
  Canvas(modifier = modifier.fillMaxWidth().height(54.dp)) {
    val w = size.width
    val h = size.height
    val gridColor = Color.White.copy(alpha = 0.08f)
    drawLine(gridColor, Offset(0f, h * 0.5f), Offset(w, h * 0.5f), strokeWidth = 1.dp.toPx())
    drawLine(gridColor, Offset(0f, h - 1.dp.toPx()), Offset(w, h - 1.dp.toPx()), strokeWidth = 1.dp.toPx())

    val samplesRx = if (rxHistory.size >= 2) rxHistory else listOf(0L, 0L)
    val samplesTx = if (txHistory.size >= 2) txHistory else listOf(0L, 0L)
    val maxVal = maxOf(1024L, samplesRx.maxOrNull() ?: 0L, samplesTx.maxOrNull() ?: 0L).toFloat()

    fun buildCurvePath(target: Path, samples: List<Long>, closedFill: Boolean): Path {
      target.reset()
      val path = target
      val count = samples.size
      val stepX = w / (count - 1).coerceAtLeast(1)
      samples.forEachIndexed { idx, value ->
        val x = idx * stepX
        val norm = (value.toFloat() / maxVal).coerceIn(0f, 1f)
        val y = h - 4.dp.toPx() - norm * (h - 10.dp.toPx())
        if (idx == 0) {
          if (closedFill) {
            path.moveTo(0f, h)
            path.lineTo(0f, y)
          } else {
            path.moveTo(x, y)
          }
        } else {
          val prevX = (idx - 1) * stepX
          val prevNorm = (samples[idx - 1].toFloat() / maxVal).coerceIn(0f, 1f)
          val prevY = h - 4.dp.toPx() - prevNorm * (h - 10.dp.toPx())
          val midX = (prevX + x) * 0.5f
          path.cubicTo(midX, prevY, midX, y, x, y)
        }
      }
      if (closedFill) {
        path.lineTo(w, h)
        path.close()
      }
      return path
    }

    drawPath(
      path = buildCurvePath(rxFillPath, samplesRx, closedFill = true),
      brush =
        Brush.verticalGradient(
          listOf(rxColor.copy(alpha = 0.26f), rxColor.copy(alpha = 0.0f))
        ),
    )
    drawPath(
      path = buildCurvePath(txLinePath, samplesTx, closedFill = false),
      color = txColor.copy(alpha = 0.72f),
      style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    drawPath(
      path = buildCurvePath(rxLinePath, samplesRx, closedFill = false),
      color = rxColor,
      style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
  }
}

/**
 * Smooth iPhone/PS5 fluid spring entrance animation for server cards and tiles.
 */
@Composable
fun Ps5StaggeredItem(
  index: Int,
  enabled: Boolean,
  iosFluid: Boolean = false,
  content: @Composable () -> Unit,
) {
  if (!enabled && !iosFluid) {
    content()
    return
  }
  var visible by remember(index) { mutableStateOf(false) }
  LaunchedEffect(index) {
    delay((index.coerceAtMost(6) * if (iosFluid) 24L else 28L))
    visible = true
  }
  AnimatedVisibility(
    visible = visible,
    enter =
      fadeIn(tween(if (iosFluid) 300 else 240, easing = FastOutSlowInEasing)) +
        slideInVertically(
          initialOffsetY = { if (iosFluid) it / 6 else it / 4 },
          animationSpec =
            spring(
              dampingRatio = if (iosFluid) 0.84f else 0.72f,
              stiffness = if (iosFluid) Spring.StiffnessMediumLow else Spring.StiffnessMediumLow,
            ),
        ),
  ) {
    content()
  }
}
