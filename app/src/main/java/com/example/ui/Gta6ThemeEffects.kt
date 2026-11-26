package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.VpnConnectionState
import com.example.ui.theme.Gta6Pink
import com.example.ui.theme.Gta6Purple
import com.example.ui.theme.Gta6SunsetGold
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.vpn.VpnUriParser
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private val gta6WallpaperResIds =
  intArrayOf(
    R.drawable.gta6_bg_1,
    R.drawable.gta6_bg_2,
    R.drawable.gta6_bg_3,
    R.drawable.gta6_bg_4,
    R.drawable.gta6_bg_5,
    R.drawable.gta6_bg_6,
  )

/**
 * GTA VI Theme Full-Bleed Background:
 * - Disconnected -> Pure Black (#000000)
 * - Connected -> Smoothly fades in from black starting at photo 2 (gta6_bg_1) and
 *   cycles circularly (2 -> 3 -> 4 -> 5 -> 6 -> 7 -> 2) with a smooth fade-out-to-black
 *   and fade-in transition ("плавно погасая").
 */
@Composable
fun Gta6AnimatedBackground(
  connectionState: VpnConnectionState,
  modifier: Modifier = Modifier,
) {
  val isActiveTunnel = connectionState != VpnConnectionState.DISCONNECTED
  var currentIndex by remember { mutableIntStateOf(0) }
  val wallpaperAlpha = remember { Animatable(0f) }

  LaunchedEffect(isActiveTunnel) {
    if (!isActiveTunnel) {
      wallpaperAlpha.animateTo(
        targetValue = 0f,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
      )
      currentIndex = 0
      return@LaunchedEffect
    }

    currentIndex = 0
    wallpaperAlpha.snapTo(0f)
    wallpaperAlpha.animateTo(
      targetValue = 1f,
      animationSpec = tween(durationMillis = 1050, easing = FastOutSlowInEasing),
    )

    while (isActive) {
      delay(4800L)
      // Smoothly fade out ("плавно погасая") to black before switching to the next wallpaper
      wallpaperAlpha.animateTo(
        targetValue = 0f,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
      )
      currentIndex = (currentIndex + 1) % gta6WallpaperResIds.size
      wallpaperAlpha.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
      )
    }
  }

  Box(
    modifier = modifier.fillMaxSize().background(Color.Black),
  ) {
    if (isActiveTunnel || wallpaperAlpha.value > 0.01f) {
      Image(
        painter = painterResource(id = gta6WallpaperResIds[currentIndex]),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier =
          Modifier.fillMaxSize().graphicsLayer {
            alpha = wallpaperAlpha.value
            val subtleZoom = 1.0f + (1f - wallpaperAlpha.value) * 0.03f
            scaleX = subtleZoom
            scaleY = subtleZoom
          },
      )

      // Dark Vice-City readability scrim so controls & server cards always remain sharp
      Box(
        modifier =
          Modifier.fillMaxSize().background(
            Brush.verticalGradient(
              colors =
                listOf(
                  Color.Black.copy(alpha = 0.42f * wallpaperAlpha.value),
                  Color.Black.copy(alpha = 0.28f * wallpaperAlpha.value),
                  Color.Black.copy(alpha = 0.68f * wallpaperAlpha.value),
                  Color.Black.copy(alpha = 0.88f * wallpaperAlpha.value),
                )
            )
          )
      )
    }
  }
}

/**
 * GTA VI Coin-Toss Shining Connect Medallion Button:
 * - Features GTA VI emblem (photo 1) on the button.
 * - Tosses & flips in 3D like a spinning coin when clicked / connecting.
 * - Sweeping Vice-City golden/pink shimmer beam across the coin ("сияет").
 * - Displays "ПОДКЛЮЧЕНО" clearly underneath when connected.
 */
@Composable
fun Gta6CoinConnectButton(
  connectionState: VpnConnectionState,
  elapsedSeconds: Long,
  selectedServerName: String?,
  enabled: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val density = LocalDensity.current.density
  val scope = rememberCoroutineScope()
  val interaction = remember { MutableInteractionSource() }
  val pressed by interaction.collectIsPressedAsState()

  val coinRotY = remember { Animatable(0f) }
  val coinOffsetY = remember { Animatable(0f) }
  val coinTossScale = remember { Animatable(1f) }

  val pressScale by
    animateFloatAsState(
      targetValue = if (pressed) 0.93f else 1f,
      animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow),
      label = "gta6_press_scale",
    )

  fun triggerCoinToss() {
    scope.launch {
      coinRotY.snapTo(0f)
      launch {
        coinOffsetY.animateTo(-28f, animationSpec = tween(220, easing = FastOutSlowInEasing))
        coinOffsetY.animateTo(0f, animationSpec = spring(dampingRatio = 0.56f, stiffness = Spring.StiffnessMediumLow))
      }
      launch {
        coinTossScale.animateTo(1.16f, animationSpec = tween(210, easing = FastOutSlowInEasing))
        coinTossScale.animateTo(1f, animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow))
      }
      coinRotY.animateTo(
        targetValue = 720f,
        animationSpec = tween(durationMillis = 740, easing = FastOutSlowInEasing),
      )
      coinRotY.snapTo(0f)
    }
  }

  LaunchedEffect(connectionState) {
    if (connectionState == VpnConnectionState.CONNECTING) {
      while (isActive && connectionState == VpnConnectionState.CONNECTING) {
        coinRotY.snapTo(0f)
        coinRotY.animateTo(360f, animationSpec = tween(720, easing = LinearEasing))
      }
    } else if (connectionState == VpnConnectionState.CONNECTED) {
      triggerCoinToss()
    }
  }

  val infinite = rememberInfiniteTransition(label = "gta6_coin_shimmer")
  val shimmerSweep by
    infinite.animateFloat(
      initialValue = -0.6f,
      targetValue = 1.6f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "gta6_shimmer_sweep",
    )
  val haloAngle by
    infinite.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec = infiniteRepeatable(tween(3400, easing = LinearEasing)),
      label = "gta6_halo_angle",
    )

  val ringColor =
    when (connectionState) {
      VpnConnectionState.CONNECTED -> StatusGreen
      VpnConnectionState.CONNECTING -> Gta6SunsetGold
      VpnConnectionState.DISCONNECTED -> Gta6Pink
    }

  Column(
    modifier = modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Box(
      modifier = Modifier.size(204.dp),
      contentAlignment = Alignment.Center,
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val baseRadius = size.minDimension * 0.43f
        drawCircle(
          brush =
            Brush.radialGradient(
              colors =
                listOf(
                  ringColor.copy(alpha = if (connectionState == VpnConnectionState.CONNECTED) 0.45f else 0.30f),
                  Gta6SunsetGold.copy(alpha = 0.16f),
                  Color.Transparent,
                )
            ),
          radius = baseRadius * 1.28f,
        )
        rotate(degrees = haloAngle) {
          drawCircle(
            brush =
              Brush.sweepGradient(
                colors =
                  listOf(
                    Gta6Pink.copy(alpha = 0.18f),
                    Gta6SunsetGold,
                    Color.White.copy(alpha = 0.95f),
                    Gta6Pink,
                    Gta6Purple.copy(alpha = 0.45f),
                    Gta6Pink.copy(alpha = 0.18f),
                  )
              ),
            radius = baseRadius,
            style = Stroke(width = 3.5.dp.toPx()),
          )
        }
      }

      Surface(
        onClick = {
          triggerCoinToss()
          onClick()
        },
        enabled = enabled,
        interactionSource = interaction,
        shape = CircleShape,
        color = Color.Transparent,
        border =
          BorderStroke(
            width = 2.2.dp,
            brush = Brush.linearGradient(listOf(Gta6SunsetGold, Color.White.copy(alpha = 0.9f), Gta6Pink)),
          ),
        modifier =
          Modifier.size(146.dp)
            .graphicsLayer {
              val s = pressScale * coinTossScale.value
              scaleX = s
              scaleY = s
              translationY = coinOffsetY.value * density
              rotationY = coinRotY.value
              cameraDistance = 14f * density
            }
            .testTag("quick_connect_button"),
      ) {
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(
                Brush.radialGradient(
                  colors =
                    listOf(
                      Color(0xFF28123D),
                      Color(0xFF140920),
                      Color.Black,
                    )
                )
              ),
          contentAlignment = Alignment.Center,
        ) {
          Image(
            painter = painterResource(id = R.drawable.gta6_logo),
            contentDescription = "GTA VI Подключение",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().padding(14.dp),
          )

          // Diagonal coin glint shimmer overlay ("сияет")
          Canvas(modifier = Modifier.fillMaxSize().clip(CircleShape)) {
            val w = size.width
            val h = size.height
            val sweepX = w * shimmerSweep
            drawLine(
              brush =
                Brush.linearGradient(
                  colors =
                    listOf(
                      Color.Transparent,
                      Color.White.copy(alpha = 0.48f),
                      Gta6SunsetGold.copy(alpha = 0.36f),
                      Color.Transparent,
                    ),
                  start = Offset(sweepX - 36f, 0f),
                  end = Offset(sweepX + 36f, h),
                ),
              start = Offset(sweepX - 50f, -20f),
              end = Offset(sweepX + 50f, h + 20f),
              strokeWidth = 34.dp.toPx(),
            )
          }
        }
      }
    }

    AnimatedContent(
      targetState = connectionState,
      transitionSpec = { fadeIn(tween(240)).togetherWith(fadeOut(tween(180))) },
      label = "gta6_status_caption",
    ) { state ->
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
          text =
            when (state) {
              VpnConnectionState.CONNECTED -> "ПОДКЛЮЧЕНО"
              VpnConnectionState.CONNECTING -> "ПОДКЛЮЧЕНИЕ…"
              VpnConnectionState.DISCONNECTED -> "ПОДКЛЮЧИТЬ"
            },
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
          color =
            when (state) {
              VpnConnectionState.CONNECTED -> StatusGreen
              VpnConnectionState.CONNECTING -> StatusAmber
              VpnConnectionState.DISCONNECTED -> Gta6SunsetGold
            },
          modifier = Modifier.testTag("gta6_status_label"),
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text =
            if (state == VpnConnectionState.CONNECTED) {
              "${selectedServerName ?: "Vice City"} • ${VpnUriParser.formatDuration(elapsedSeconds)}"
            } else {
              selectedServerName ?: "Выберите сервер"
            },
          style = MaterialTheme.typography.bodyMedium,
          color = Color.White.copy(alpha = 0.85f),
        )
      }
    }
  }
}
