package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.Ps5SoundEngine
import com.example.data.UserPrefsState
import com.example.model.AppConfig
import com.example.model.BroadcastMessage
import com.example.model.BroadcastPriority
import com.example.model.ButtonStylePreset
import com.example.model.GlowEffectStyle
import com.example.model.RoutingMode
import com.example.model.UserProfile
import com.example.model.VpnConnectionState
import com.example.model.VpnServer
import com.example.ui.theme.IslandPillBlack
import com.example.ui.theme.LocalNetConnectPalette
import com.example.ui.theme.NetConnectPalette
import com.example.ui.theme.Ps5DiodeBlue
import com.example.ui.theme.Ps5DiodeCyan
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCoral
import com.example.ui.theme.StatusGreen
import com.example.vpn.VpnUriParser
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun rememberPs5DiodeAngle(durationMs: Int = 3600): Float {
  val transition = rememberInfiniteTransition(label = "ps5_diode_angle")
  val angle by
    transition.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec = infiniteRepeatable(tween(durationMs, easing = LinearEasing)),
      label = "ps5_diode_sweep",
    )
  return angle
}

@Composable
fun ps5DiodeBrush(
  accent: Color = Ps5DiodeBlue,
  secondary: Color = LocalNetConnectPalette.current.secondaryAccent,
  highlighted: Boolean = false,
): Brush {
  val angle = rememberPs5DiodeAngle()
  val rad = Math.toRadians(angle.toDouble())
  val dx = cos(rad).toFloat()
  val dy = sin(rad).toFloat()
  return Brush.linearGradient(
    colors =
      listOf(
        secondary.copy(alpha = if (highlighted) 0.98f else 0.72f),
        accent.copy(alpha = if (highlighted) 0.95f else 0.55f),
        Color.White.copy(alpha = if (highlighted) 0.78f else 0.25f),
        accent.copy(alpha = 0.28f),
        secondary.copy(alpha = if (highlighted) 0.95f else 0.68f),
      ),
    start = Offset(150f - dx * 150f, 80f - dy * 80f),
    end = Offset(150f + dx * 150f, 80f + dy * 80f),
  )
}

@Composable
fun Modifier.creatorGlowAura(
  glowColor: Color = LocalNetConnectPalette.current.glowColor,
  secondaryColor: Color = LocalNetConnectPalette.current.secondaryAccent,
  cornerDp: Dp = LocalNetConnectPalette.current.cardCornerDp.dp,
  highlighted: Boolean = false,
): Modifier {
  val palette = LocalNetConnectPalette.current
  if (!palette.glowEnabled || palette.glowStyle == GlowEffectStyle.NONE || palette.glowIntensity <= 0.02f) {
    return this
  }
  val intensity = palette.glowIntensity.coerceIn(0f, 1f)
  val weight = intensity * (if (highlighted) 1f else 0.62f)
  val pulseFactor =
    if (palette.glowStyle == GlowEffectStyle.PULSE_RADIAL) {
      val transition = rememberInfiniteTransition(label = "creator_glow_pulse")
      val factor by
        transition.animateFloat(
          initialValue = 0.68f,
          targetValue = 1.15f,
          animationSpec =
            infiniteRepeatable(
              animation = tween(1600, easing = FastOutSlowInEasing),
              repeatMode = RepeatMode.Reverse,
            ),
          label = "creator_glow_pulse_val",
        )
      factor
    } else {
      1f
    }

  return this.drawBehind {
    val radiusPx = cornerDp.toPx()
    when (palette.glowStyle) {
      GlowEffectStyle.NONE -> Unit
      GlowEffectStyle.SOFT_AMBIENT -> {
        drawRoundRect(
          brush =
            Brush.radialGradient(
              colors = listOf(glowColor.copy(alpha = 0.24f * weight), Color.Transparent),
              center = center,
              radius = size.maxDimension * 0.85f,
            ),
          cornerRadius = CornerRadius(radiusPx, radiusPx),
        )
      }
      GlowEffectStyle.NEON_EDGE -> {
        drawRoundRect(
          brush = Brush.linearGradient(listOf(glowColor.copy(alpha = 0.34f * weight), secondaryColor.copy(alpha = 0.28f * weight))),
          cornerRadius = CornerRadius(radiusPx, radiusPx),
          style = Stroke(width = (6.dp * intensity + 2.dp).toPx()),
        )
      }
      GlowEffectStyle.PULSE_RADIAL -> {
        drawRoundRect(
          brush =
            Brush.radialGradient(
              colors = listOf(glowColor.copy(alpha = (0.28f * weight * pulseFactor).coerceAtMost(0.6f)), Color.Transparent),
              center = center,
              radius = size.maxDimension * 0.92f * pulseFactor,
            ),
          cornerRadius = CornerRadius(radiusPx, radiusPx),
        )
      }
      GlowEffectStyle.DUALSENSE_SWEEP -> {
        drawRoundRect(
          brush =
            Brush.linearGradient(
              colors = listOf(glowColor.copy(alpha = 0.30f * weight), secondaryColor.copy(alpha = 0.24f * weight))
            ),
          cornerRadius = CornerRadius(radiusPx, radiusPx),
          style = Stroke(width = (5.dp * intensity + 1.5.dp).toPx()),
        )
      }
    }
  }
}

@Composable
fun liquidGlassBrush(
  accent: Color,
  tintAlpha: Float = 0.14f,
): Brush {
  val palette = LocalNetConnectPalette.current
  return when {
    palette.isLiquidGlass ->
      Brush.verticalGradient(
        colors =
          listOf(
            Color.White.copy(alpha = 0.24f),
            palette.surfaceElevated.copy(alpha = 0.48f),
            palette.surface.copy(alpha = 0.56f),
            accent.copy(alpha = tintAlpha + 0.04f),
          )
      )
    palette.isPs5Theme ->
      Brush.verticalGradient(
        colors =
          listOf(
            Ps5DiodeBlue.copy(alpha = tintAlpha + 0.04f),
            palette.surfaceElevated.copy(alpha = 0.85f),
            palette.surface.copy(alpha = 0.92f),
          )
      )
    else ->
      Brush.verticalGradient(
        colors =
          listOf(
            palette.surfaceElevated.copy(alpha = 0.72f),
            palette.surface.copy(alpha = 0.72f),
          )
      )
  }
}

fun creatorButtonShape(
  palette: NetConnectPalette,
  compact: Boolean = false,
): Shape =
  when (palette.buttonStyle) {
    ButtonStylePreset.PILL -> RoundedCornerShape(50)
    ButtonStylePreset.SHARP -> RoundedCornerShape(if (compact) 8.dp else 10.dp)
    ButtonStylePreset.LIQUID_GLASS -> RoundedCornerShape(if (compact) 18.dp else 24.dp)
    ButtonStylePreset.PS5_DIODE -> RoundedCornerShape(if (compact) 14.dp else 18.dp)
    ButtonStylePreset.NEON_OUTLINE -> RoundedCornerShape(if (compact) 12.dp else 16.dp)
    ButtonStylePreset.ROUNDED -> RoundedCornerShape(palette.cardCornerDp.coerceIn(8, 28).dp)
  }

@Composable
fun liquidGlassBorder(
  accent: Color,
  highlighted: Boolean = false,
  width: Dp = 1.dp,
): BorderStroke {
  val palette = LocalNetConnectPalette.current
  val glowStrength = if (palette.glowEnabled) (0.35f + 0.65f * palette.glowIntensity) else 0.45f
  val borderGlow = if (palette.glowEnabled) palette.glowColor else accent
  val secondaryGlow = palette.secondaryAccent
  return when {
    palette.buttonStyle == ButtonStylePreset.PS5_DIODE ||
      palette.isPs5Theme ||
      (palette.glowEnabled && palette.glowStyle == GlowEffectStyle.DUALSENSE_SWEEP) ->
      BorderStroke(
        width = if (highlighted) 1.8.dp else 1.25.dp,
        brush = ps5DiodeBrush(accent = borderGlow, secondary = secondaryGlow, highlighted = highlighted),
      )
    palette.buttonStyle == ButtonStylePreset.NEON_OUTLINE ||
      (palette.glowEnabled && palette.glowStyle == GlowEffectStyle.NEON_EDGE) ->
      BorderStroke(
        width = if (highlighted) 2.dp else 1.4.dp,
        brush =
          Brush.linearGradient(
            colors =
              listOf(
                borderGlow.copy(alpha = (if (highlighted) 1f else 0.75f) * glowStrength),
                secondaryGlow.copy(alpha = (if (highlighted) 0.95f else 0.55f) * glowStrength),
                borderGlow.copy(alpha = (if (highlighted) 1f else 0.75f) * glowStrength),
              )
          ),
      )
    palette.buttonStyle == ButtonStylePreset.LIQUID_GLASS || palette.isLiquidGlass ->
      BorderStroke(
        width = if (highlighted) 1.4.dp else 1.05.dp,
        brush =
          Brush.linearGradient(
            colors =
              listOf(
                Color.White.copy(alpha = if (highlighted) 0.78f else 0.52f),
                Color.White.copy(alpha = 0.14f),
                borderGlow.copy(alpha = (if (highlighted) 0.82f else 0.42f) * glowStrength),
                Color.White.copy(alpha = if (highlighted) 0.36f else 0.18f),
              )
          ),
      )
    else ->
      BorderStroke(
        width = if (highlighted) (width + 0.5.dp) else width,
        color = if (highlighted) borderGlow else MaterialTheme.colorScheme.outlineVariant,
      )
  }
}

@Composable
fun LiquidGlassPillButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  selected: Boolean = false,
  enabled: Boolean = true,
  shape: Shape? = null,
  contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
  content: @Composable () -> Unit,
) {
  val palette = LocalNetConnectPalette.current
  val interaction = remember { MutableInteractionSource() }
  val pressed by interaction.collectIsPressedAsState()
  val scale by
    animateFloatAsState(
      targetValue = if (pressed) 0.94f else 1f,
      animationSpec =
        spring(
          dampingRatio = if (palette.isDynamicIsland || palette.isLiquidGlass) 0.76f else 0.58f,
          stiffness = Spring.StiffnessMediumLow,
        ),
      label = "liquid_pill_scale",
    )
  val buttonColor = palette.buttonAccent
  val resolvedShape = shape ?: creatorButtonShape(palette, compact = true)
  val border = liquidGlassBorder(accent = buttonColor, highlighted = selected, width = if (selected) 1.5.dp else 1.dp)
  val fillBrush =
    when {
      palette.buttonStyle == ButtonStylePreset.NEON_OUTLINE ->
        Brush.verticalGradient(
          colors =
            if (selected) {
              listOf(buttonColor.copy(alpha = 0.24f), palette.surface.copy(alpha = 0.92f))
            } else {
              listOf(palette.surface.copy(alpha = 0.9f), palette.background.copy(alpha = 0.95f))
            }
        )
      palette.buttonStyle == ButtonStylePreset.LIQUID_GLASS || palette.isLiquidGlass ->
        Brush.verticalGradient(
          colors =
            if (selected) {
              listOf(
                Color.White.copy(alpha = 0.28f),
                buttonColor.copy(alpha = 0.34f),
                buttonColor.copy(alpha = 0.14f),
                Color.White.copy(alpha = 0.12f),
              )
            } else {
              listOf(
                Color.White.copy(alpha = 0.25f),
                palette.surfaceElevated.copy(alpha = 0.44f),
                palette.surface.copy(alpha = 0.54f),
                Color.White.copy(alpha = 0.08f),
              )
            }
        )
      palette.buttonStyle == ButtonStylePreset.PS5_DIODE || palette.isPs5Theme ->
        Brush.verticalGradient(
          colors =
            if (selected) {
              listOf(
                buttonColor.copy(alpha = 0.42f),
                palette.surfaceElevated,
              )
            } else {
              listOf(
                palette.surfaceElevated.copy(alpha = 0.92f),
                palette.surface.copy(alpha = 0.95f),
              )
            }
        )
      else ->
        Brush.verticalGradient(
          colors =
            if (selected) {
              listOf(buttonColor.copy(alpha = 0.26f), buttonColor.copy(alpha = 0.14f))
            } else {
              listOf(palette.surfaceElevated.copy(alpha = 0.78f), palette.surfaceElevated.copy(alpha = 0.58f))
            }
        )
    }

  val pillGlowModifier =
    Modifier.creatorGlowAura(
      glowColor = palette.glowColor,
      secondaryColor = palette.secondaryAccent,
      cornerDp = palette.cardCornerDp.dp,
      highlighted = selected,
    )

  Surface(
    onClick = onClick,
    enabled = enabled,
    interactionSource = interaction,
    shape = resolvedShape,
    color = Color.Transparent,
    border = border,
    modifier = modifier.graphicsLayer { scaleX = scale; scaleY = scale }.then(pillGlowModifier),
  ) {
    Box(
      modifier = Modifier.background(fillBrush).padding(contentPadding),
      contentAlignment = Alignment.Center,
    ) {
      content()
    }
  }
}

@Composable
fun DynamicIslandHeader(
  connectionState: VpnConnectionState,
  elapsedSeconds: Long,
  activeServerName: String?,
  rxBytesPerSec: Long,
  txBytesPerSec: Long,
  onToggleConnect: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var expanded by remember { mutableStateOf(false) }
  val interaction = remember { MutableInteractionSource() }
  val pressed by interaction.collectIsPressedAsState()

  val pressScale by
    animateFloatAsState(
      targetValue = if (pressed) 0.95f else 1f,
      animationSpec = spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow),
      label = "island_press_scale",
    )

  val statusColor by
    animateColorAsState(
      targetValue =
        when (connectionState) {
          VpnConnectionState.CONNECTED -> StatusGreen
          VpnConnectionState.CONNECTING -> StatusAmber
          VpnConnectionState.DISCONNECTED -> MaterialTheme.colorScheme.primary
        },
      animationSpec = tween(380, easing = FastOutSlowInEasing),
      label = "island_status_color",
    )

  val infinite = rememberInfiniteTransition(label = "island_pulse")
  val liveAlpha by
    infinite.animateFloat(
      initialValue = 0.42f,
      targetValue = 1.0f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(1150, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "island_live_alpha",
    )
  val wavePhase by
    infinite.animateFloat(
      initialValue = 0f,
      targetValue = 6.283f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(1400, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "island_wave_phase",
    )

  val cornerRadius by
    animateDpAsState(
      targetValue = if (expanded) 28.dp else 34.dp,
      animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
      label = "island_corner",
    )

  val chevronRotation by
    animateFloatAsState(
      targetValue = if (expanded) 180f else 0f,
      animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
      label = "island_chevron",
    )

  Surface(
    shape = RoundedCornerShape(cornerRadius),
    color = IslandPillBlack,
    tonalElevation = 0.dp,
    shadowElevation = 18.dp,
    border =
      BorderStroke(
        width = 1.15.dp,
        brush =
          Brush.linearGradient(
            colors =
              listOf(
                Color.White.copy(alpha = 0.46f),
                statusColor.copy(alpha = if (connectionState == VpnConnectionState.DISCONNECTED) 0.24f else 0.72f),
                Color.White.copy(alpha = 0.16f),
              )
          ),
      ),
    modifier =
      modifier
        .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
        .animateContentSize(
          animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
        )
        .clip(RoundedCornerShape(cornerRadius))
        .clickable(
          interactionSource = interaction,
          indication = null,
          onClick = {
            Ps5SoundEngine.playFocusTick()
            expanded = !expanded
          },
        )
        .testTag("dynamic_island_pill"),
  ) {
    Column(
      modifier =
        Modifier.background(
          Brush.verticalGradient(
            colors =
              listOf(
                Color.White.copy(alpha = 0.10f),
                IslandPillBlack,
                statusColor.copy(alpha = 0.09f),
              )
          )
        )
          .padding(
            horizontal = if (expanded) 18.dp else 14.dp,
            vertical = if (expanded) 13.dp else 8.dp,
          ),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        // Left logo inside the Dynamic Island
        Box(
          modifier =
            Modifier.size(30.dp)
              .clip(CircleShape)
              .border(1.1.dp, statusColor.copy(alpha = 0.72f), CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          Image(
            painter = painterResource(id = R.drawable.brand_logo),
            contentDescription = stringResource(R.string.app_name),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        }

        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
          Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
          )
          AnimatedContent(
            targetState =
              when (connectionState) {
                VpnConnectionState.CONNECTED -> "Подключено • ${VpnUriParser.formatDuration(elapsedSeconds)}"
                VpnConnectionState.CONNECTING -> "Подключение…"
                VpnConnectionState.DISCONNECTED -> activeServerName ?: "Готов к запуску"
              },
            transitionSpec = {
              (fadeIn(tween(240, easing = FastOutSlowInEasing)) + expandVertically()).togetherWith(
                fadeOut(tween(160)) + shrinkVertically()
              )
            },
            label = "island_status_text",
          ) { statusLabel ->
            Text(
              text = statusLabel,
              style = MaterialTheme.typography.labelSmall,
              color = if (connectionState == VpnConnectionState.DISCONNECTED) Color.White.copy(alpha = 0.72f) else statusColor,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        Spacer(modifier = Modifier.width(4.dp))

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          if (connectionState != VpnConnectionState.DISCONNECTED) {
            // Live iPhone Dynamic Island equalizer waveform bars
            Canvas(modifier = Modifier.width(20.dp).height(14.dp)) {
              val barCount = 4
              val barW = size.width / (barCount * 2f - 1f)
              for (i in 0 until barCount) {
                val frac = 0.35f + 0.65f * ((sin(wavePhase + i * 1.15f) + 1f) * 0.5f)
                val barH = size.height * frac
                val left = i * barW * 2f
                drawRoundRect(
                  color = statusColor.copy(alpha = 0.92f),
                  topLeft = Offset(left, (size.height - barH) * 0.5f),
                  size = androidx.compose.ui.geometry.Size(barW, barH),
                  cornerRadius = CornerRadius(barW, barW),
                )
              }
            }
          } else {
            Box(
              modifier =
                Modifier.size(8.dp)
                  .clip(CircleShape)
                  .background(statusColor.copy(alpha = liveAlpha * 0.65f))
            )
          }
          Icon(
            imageVector = Icons.Rounded.ExpandMore,
            contentDescription = "Развернуть Dynamic Island",
            tint = Color.White.copy(alpha = 0.76f),
            modifier = Modifier.size(16.dp).graphicsLayer { rotationZ = chevronRotation },
          )
        }
      }

      AnimatedVisibility(
        visible = expanded,
        enter = fadeIn(tween(240)) + expandVertically(spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)),
        exit = fadeOut(tween(160)) + shrinkVertically(),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = activeServerName ?: "Сервер не выбран",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "↓ ${VpnUriParser.formatSpeed(rxBytesPerSec)}  •  ↑ ${VpnUriParser.formatSpeed(txBytesPerSec)}",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.75f),
              )
            }
            LiquidGlassPillButton(
              onClick = onToggleConnect,
              selected = connectionState == VpnConnectionState.CONNECTED,
              contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            ) {
              Text(
                text = if (connectionState == VpnConnectionState.DISCONNECTED) "Старт" else "Стоп",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
fun QuickConnectOrb(
  connectionState: VpnConnectionState,
  elapsedSeconds: Long,
  selectedServerName: String?,
  enabled: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalNetConnectPalette.current
  if (palette.isGta6Theme) {
    Gta6CoinConnectButton(
      connectionState = connectionState,
      elapsedSeconds = elapsedSeconds,
      selectedServerName = selectedServerName,
      enabled = enabled,
      onClick = onClick,
      modifier = modifier,
    )
    return
  }
  val interaction = remember { MutableInteractionSource() }
  val pressed by interaction.collectIsPressedAsState()

  val infinite = rememberInfiniteTransition(label = "orb_pulse")
  val pulseScale by
    infinite.animateFloat(
      initialValue = 0.92f,
      targetValue = 1.09f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(1800, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "pulse_scale",
    )

  val buttonScale by
    animateFloatAsState(
      targetValue =
        when {
          pressed -> 0.92f
          connectionState == VpnConnectionState.CONNECTING -> 0.95f
          else -> 1f
        },
      animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
      label = "button_scale",
    )

  val ringColor by
    animateColorAsState(
      targetValue =
        when (connectionState) {
          VpnConnectionState.CONNECTED -> StatusGreen
          VpnConnectionState.CONNECTING -> StatusAmber
          VpnConnectionState.DISCONNECTED -> palette.buttonAccent
        },
      animationSpec = tween(350),
      label = "ring_color",
    )

  Column(
    modifier = modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Box(
      modifier = Modifier.size(204.dp),
      contentAlignment = Alignment.Center,
    ) {
      val showDiodeRing =
        palette.isPs5Theme ||
          palette.buttonStyle == ButtonStylePreset.PS5_DIODE ||
          (palette.glowEnabled && palette.glowStyle == GlowEffectStyle.DUALSENSE_SWEEP)
      val showPulse =
        connectionState != VpnConnectionState.DISCONNECTED ||
          (palette.glowEnabled && palette.glowStyle == GlowEffectStyle.PULSE_RADIAL)
      val orbGlowColor =
        when (connectionState) {
          VpnConnectionState.CONNECTED -> StatusGreen
          VpnConnectionState.CONNECTING -> StatusAmber
          VpnConnectionState.DISCONNECTED -> if (palette.glowEnabled) palette.glowColor else ringColor
        }
      val orbSecondary =
        if (connectionState == VpnConnectionState.DISCONNECTED) palette.secondaryAccent else StatusGreen
      val glowStrength = if (palette.glowEnabled) palette.glowIntensity else 0f
      val diodeAngle = if (showDiodeRing) rememberPs5DiodeAngle(durationMs = 2800) else 0f
      Canvas(modifier = Modifier.fillMaxSize()) {
        val baseRadius = size.minDimension * 0.42f
        val glowRadius =
          if (showPulse) baseRadius * pulseScale * (1.14f + 0.14f * glowStrength)
          else baseRadius * (1.06f + 0.14f * glowStrength)

        if (palette.glowEnabled && palette.glowStyle != GlowEffectStyle.NONE) {
          drawCircle(
            brush =
              Brush.radialGradient(
                colors =
                  listOf(
                    orbGlowColor.copy(
                      alpha =
                        (when {
                          connectionState == VpnConnectionState.CONNECTED -> 0.40f
                          palette.glowStyle == GlowEffectStyle.NEON_EDGE -> 0.34f
                          palette.glowStyle == GlowEffectStyle.PULSE_RADIAL -> 0.34f
                          palette.isPs5Theme -> 0.32f
                          palette.isLiquidGlass -> 0.24f
                          else -> 0.20f
                        } * (0.35f + 0.65f * glowStrength)).coerceIn(0f, 0.55f)
                    ),
                    orbGlowColor.copy(alpha = 0f),
                  )
              ),
            radius = glowRadius,
          )
        }

        if (showDiodeRing) {
          // Outer clockwise DualSense / sweep circular LED diode ring
          rotate(degrees = diodeAngle) {
            drawCircle(
              brush =
                Brush.sweepGradient(
                  colors =
                    listOf(
                      orbGlowColor.copy(alpha = 0.14f),
                      orbSecondary,
                      Color.White.copy(alpha = 0.94f),
                      orbGlowColor,
                      orbGlowColor.copy(alpha = 0.14f),
                    )
                ),
              radius = baseRadius,
              style = Stroke(width = 3.5.dp.toPx()),
            )
          }
          // Counter-rotating inner orbital halo ring
          rotate(degrees = -diodeAngle * 1.4f) {
            drawCircle(
              brush =
                Brush.sweepGradient(
                  colors =
                    listOf(
                      Color.Transparent,
                      orbGlowColor.copy(alpha = 0.72f),
                      Color.White.copy(alpha = 0.5f),
                      Color.Transparent,
                    )
                ),
              radius = baseRadius * 1.11f,
              style = Stroke(width = 1.6.dp.toPx()),
            )
          }
        } else if (palette.glowEnabled && palette.glowStyle == GlowEffectStyle.NEON_EDGE) {
          drawCircle(
            brush = Brush.linearGradient(listOf(orbGlowColor, orbSecondary)),
            radius = baseRadius * 1.07f,
            style = Stroke(width = (1.5f + 2.5f * glowStrength).dp.toPx()),
          )
          drawCircle(
            color = orbGlowColor.copy(alpha = 0.9f),
            radius = baseRadius,
            style = Stroke(width = 2.8.dp.toPx()),
          )
        } else {
          drawCircle(
            color = ringColor.copy(alpha = if (connectionState == VpnConnectionState.DISCONNECTED) 0.38f else 0.88f),
            radius = baseRadius,
            style = Stroke(width = if (palette.isLiquidGlass) 2.5.dp.toPx() else 3.dp.toPx()),
          )
        }
      }

      Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interaction,
        shape = CircleShape,
        color = Color.Transparent,
        border =
          when {
            showDiodeRing ->
              BorderStroke(2.dp, ps5DiodeBrush(accent = orbGlowColor, secondary = orbSecondary, highlighted = true))
            palette.glowEnabled && palette.glowStyle == GlowEffectStyle.NEON_EDGE ->
              BorderStroke(2.dp, Brush.linearGradient(listOf(orbGlowColor, orbSecondary)))
            palette.isLiquidGlass ->
              BorderStroke(
                1.6.dp,
                Brush.linearGradient(
                  colors =
                    listOf(
                      Color.White.copy(alpha = 0.72f),
                      ringColor.copy(alpha = 0.85f),
                      Color.White.copy(alpha = 0.16f),
                    )
                ),
              )
            else -> BorderStroke(1.5.dp, ringColor)
          },
        modifier = Modifier.size(140.dp).graphicsLayer { scaleX = buttonScale; scaleY = buttonScale }.testTag("quick_connect_button"),
      ) {
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(
                when {
                  palette.isLiquidGlass ->
                    Brush.verticalGradient(
                      colors =
                        listOf(
                          Color.White.copy(alpha = 0.24f),
                          ringColor.copy(alpha = if (connectionState == VpnConnectionState.DISCONNECTED) 0.14f else 0.26f),
                          palette.surface.copy(alpha = 0.75f),
                        )
                    )
                  palette.isPs5Theme ->
                    Brush.radialGradient(
                      colors =
                        listOf(
                          ringColor.copy(alpha = 0.24f),
                          palette.surfaceElevated,
                          palette.background,
                        )
                    )
                  else ->
                    Brush.verticalGradient(
                      colors =
                        listOf(
                          when (connectionState) {
                            VpnConnectionState.CONNECTED -> StatusGreen.copy(alpha = 0.18f)
                            VpnConnectionState.CONNECTING -> StatusAmber.copy(alpha = 0.18f)
                            VpnConnectionState.DISCONNECTED -> MaterialTheme.colorScheme.surfaceVariant
                          },
                          when (connectionState) {
                            VpnConnectionState.CONNECTED -> StatusGreen.copy(alpha = 0.12f)
                            VpnConnectionState.CONNECTING -> StatusAmber.copy(alpha = 0.12f)
                            VpnConnectionState.DISCONNECTED -> MaterialTheme.colorScheme.surface
                          },
                        )
                    )
                }
              ),
          contentAlignment = Alignment.Center,
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
          ) {
            if (connectionState == VpnConnectionState.CONNECTING) {
              CircularProgressIndicator(
                modifier = Modifier.size(36.dp),
                color = ringColor,
                strokeWidth = 3.dp,
              )
            } else {
              Icon(
                imageVector = Icons.Rounded.PowerSettingsNew,
                contentDescription = stringResource(R.string.quick_connect),
                tint = ringColor,
                modifier = Modifier.size(40.dp),
              )
            }
            Spacer(modifier = Modifier.height(6.dp))
            AnimatedContent(
              targetState =
                when (connectionState) {
                  VpnConnectionState.DISCONNECTED -> "ПОДКЛЮЧИТЬ"
                  VpnConnectionState.CONNECTING -> "СОЕДИНЕНИЕ"
                  VpnConnectionState.CONNECTED -> "ЗАЩИЩЕНО"
                },
              transitionSpec = { fadeIn(tween(220)).togetherWith(fadeOut(tween(150))) },
              label = "orb_state_text",
            ) { label ->
              Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = ringColor,
              )
            }
          }
        }
      }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Text(
        text =
          if (connectionState == VpnConnectionState.CONNECTED) {
            "Сессия ${VpnUriParser.formatDuration(elapsedSeconds)}"
          } else {
            selectedServerName ?: "Выберите сервер"
          },
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
      )
      if (connectionState == VpnConnectionState.CONNECTED && selectedServerName != null) {
        Text(
          text = selectedServerName,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
fun LiveTrafficCard(
  rxBytesPerSec: Long,
  txBytesPerSec: Long,
  sessionBytesRx: Long,
  sessionBytesTx: Long,
  peakRxBytesPerSec: Long = 0L,
  peakTxBytesPerSec: Long = 0L,
  rxHistory: List<Long> = emptyList(),
  txHistory: List<Long> = emptyList(),
  modifier: Modifier = Modifier,
) {
  val palette = LocalNetConnectPalette.current
  val accent = MaterialTheme.colorScheme.primary
  val cardShape = RoundedCornerShape(palette.cardCornerDp.dp)

  Surface(
    shape = cardShape,
    color = if (palette.isLiquidGlass || palette.isPs5Theme) Color.Transparent else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
    border = liquidGlassBorder(accent = accent, highlighted = rxBytesPerSec > 0L || txBytesPerSec > 0L),
    modifier = modifier.fillMaxWidth().testTag("live_traffic_card"),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .then(
            if (palette.isLiquidGlass || palette.isPs5Theme) {
              Modifier.background(liquidGlassBrush(accent = accent, tintAlpha = 0.08f))
            } else {
              Modifier
            }
          )
          .padding(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Box(
            modifier =
              Modifier.size(36.dp)
                .clip(CircleShape)
                .background(StatusGreen.copy(alpha = 0.16f))
                .border(1.dp, StatusGreen.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.ArrowDownward,
              contentDescription = "Входящий трафик",
              tint = StatusGreen,
              modifier = Modifier.size(18.dp),
            )
          }
          Column {
            Text(
              text = "Получено",
              style = MaterialTheme.typography.labelSmall,
              color = StatusGreen,
            )
            Text(
              text = VpnUriParser.formatSpeed(rxBytesPerSec),
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text =
                if (peakRxBytesPerSec > 0L) "Всего: ${VpnUriParser.formatBytes(sessionBytesRx)} • Пик ${VpnUriParser.formatSpeed(peakRxBytesPerSec)}"
                else "Всего: ${VpnUriParser.formatBytes(sessionBytesRx)}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Box(
            modifier =
              Modifier.size(36.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.ArrowUpward,
              contentDescription = "Исходящий трафик",
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
          }
          Column {
            Text(
              text = "Отправлено",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = VpnUriParser.formatSpeed(txBytesPerSec),
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text =
                if (peakTxBytesPerSec > 0L) "Всего: ${VpnUriParser.formatBytes(sessionBytesTx)} • Пик ${VpnUriParser.formatSpeed(peakTxBytesPerSec)}"
                else "Всего: ${VpnUriParser.formatBytes(sessionBytesTx)}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      if (rxHistory.size >= 2 || txHistory.size >= 2) {
        LiveTrafficSparkline(
          rxHistory = rxHistory,
          txHistory = txHistory,
          rxColor = StatusGreen,
          txColor = accent,
        )
      }
    }
  }
}

@Composable
fun ServerCard(
  server: VpnServer,
  selected: Boolean,
  isPinging: Boolean,
  isFavorite: Boolean = false,
  onSelect: () -> Unit,
  onPing: () -> Unit,
  onToggleFavorite: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val palette = LocalNetConnectPalette.current
  val accent = MaterialTheme.colorScheme.primary
  val interaction = remember { MutableInteractionSource() }
  val pressed by interaction.collectIsPressedAsState()
  val scale by
    animateFloatAsState(
      targetValue = if (pressed) 0.96f else if (selected && palette.isPs5Theme) 1.015f else 1f,
      animationSpec = spring(dampingRatio = 0.56f, stiffness = Spring.StiffnessMedium),
      label = "server_card_scale",
    )

  val pingColor =
    when {
      server.pingMs < 0 -> MaterialTheme.colorScheme.onSurfaceVariant
      server.pingMs <= 90 -> StatusGreen
      server.pingMs <= 200 -> StatusAmber
      else -> StatusCoral
    }

  val cardShape = RoundedCornerShape(palette.cardCornerDp.dp)
  Surface(
    shape = cardShape,
    color =
      when {
        palette.isLiquidGlass || palette.isPs5Theme -> Color.Transparent
        selected -> accent.copy(alpha = 0.12f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.58f)
      },
    border =
      liquidGlassBorder(
        accent = accent,
        highlighted = selected,
        width = if (selected) 1.5.dp else 1.dp,
      ),
    modifier =
      modifier
        .fillMaxWidth()
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clip(cardShape)
        .clickable(
          interactionSource = interaction,
          indication = androidx.compose.material3.ripple(),
          onClick = onSelect,
        )
        .testTag("server_card_${server.id}"),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .then(
            if (palette.isLiquidGlass || palette.isPs5Theme) {
              Modifier.background(
                liquidGlassBrush(
                  accent = accent,
                  tintAlpha = if (selected) 0.22f else 0.08f,
                )
              )
            } else {
              Modifier
            }
          )
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = server.name,
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            if (selected) {
              Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Выбранный сервер",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
              )
            }
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = server.region,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.surface.copy(alpha = if (palette.isLiquidGlass) 0.55f else 1f),
            ) {
              Text(
                text = "${server.protocolEnum.displayName} • ${server.clientSourceEnum.label}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
              )
            }
          }
          if (server.speedBps > 0L) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Bolt,
                contentDescription = null,
                tint = StatusGreen,
                modifier = Modifier.size(14.dp),
              )
              Text(
                text = "Скорость: ${VpnUriParser.formatSpeedMbps(server.speedBps)}",
                style = MaterialTheme.typography.labelSmall,
                color = StatusGreen,
              )
            }
          }
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(0.dp),
        ) {
          if (onToggleFavorite != null) {
            IconButton(
              onClick = onToggleFavorite,
              modifier = Modifier.size(48.dp).testTag("favorite_server_${server.id}"),
            ) {
              Icon(
                imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                contentDescription = if (isFavorite) "Убрать из избранного" else "В избранное",
                tint = if (isFavorite) StatusAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
              )
            }
          }
          Text(
            text = if (server.pingMs >= 0) "${server.pingMs} мс" else "—",
            style = MaterialTheme.typography.labelMedium,
            color = pingColor,
          )
          IconButton(
            onClick = onPing,
            modifier = Modifier.size(48.dp).testTag("ping_server_${server.id}"),
          ) {
            if (isPinging) {
              CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
              )
            } else {
              Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = "Проверить пинг",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }

      if (palette.isPs5Theme) {
        Ps5FocusLightBar(
          active = selected,
          accentColor = accent,
          modifier = Modifier.padding(bottom = if (selected) 4.dp else 0.dp),
        )
      }
    }
  }
}

@Composable
fun MaintenanceOverlayScreen(
  message: String,
  userEmail: String?,
  isAdmin: Boolean,
  onEnterAdminCode: () -> Unit,
  onSignOut: () -> Unit,
) {
  val palette = LocalNetConnectPalette.current
  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(palette.background)
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(24.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
      Image(
        painter = painterResource(id = R.drawable.brand_logo),
        contentDescription = stringResource(R.string.app_name),
        contentScale = ContentScale.Crop,
        modifier =
          Modifier.size(96.dp)
            .clip(CircleShape)
            .border(1.5.dp, StatusAmber, CircleShape),
      )
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = StatusAmber.copy(alpha = 0.14f),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Build,
            contentDescription = null,
            tint = StatusAmber,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = stringResource(R.string.maintenance_title),
            style = MaterialTheme.typography.labelLarge,
            color = StatusAmber,
          )
        }
      }
      Text(
        text = message.ifBlank { "Сервис временно на техническом обслуживании." },
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
      )
      if (!userEmail.isNullOrBlank()) {
        Text(
          text = userEmail,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      if (isAdmin) {
        Button(
          onClick = onEnterAdminCode,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("maintenance_admin_button"),
        ) {
          Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null)
          Spacer(Modifier.width(8.dp))
          Text("Войти в консоль администратора")
        }
      }
      OutlinedButton(
        onClick = onSignOut,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("maintenance_signout_button"),
      ) {
        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.sign_out))
      }
    }
  }
}

@Composable
fun AdminPasscodeDialog(
  onDismiss: () -> Unit,
  onSubmit: (String) -> Boolean,
) {
  var code by remember { mutableStateOf("") }
  var showError by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.AdminPanelSettings,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Text("Доступ администратора", style = MaterialTheme.typography.titleLarge)
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Введите секретный код для входа в панель управления NetConnect.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = code,
          onValueChange = {
            code = it
            showError = false
          },
          label = { Text("Секретный код") },
          singleLine = true,
          visualTransformation = PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
          isError = showError,
          modifier = Modifier.fillMaxWidth().testTag("admin_passcode_input"),
        )
        if (showError) {
          Text(
            text = "Доступ отклонен. Проверьте код или права администратора.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (onSubmit(code)) onDismiss() else showError = true
        },
        modifier = Modifier.testTag("admin_passcode_submit"),
      ) {
        Text("Войти")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Отмена")
      }
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BroadcastSheet(
  broadcasts: List<BroadcastMessage>,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Notifications,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Text("Уведомления системы", style = MaterialTheme.typography.headlineSmall)
      }

      if (broadcasts.isEmpty()) {
        Text(
          text = "Новых объявлений от администратора пока нет.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(vertical = 24.dp),
        )
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          items(broadcasts, key = { it.id }) { item ->
            val accent =
              when (item.priorityEnum) {
                BroadcastPriority.CRITICAL -> StatusCoral
                BroadcastPriority.WARNING -> StatusAmber
                BroadcastPriority.INFO -> MaterialTheme.colorScheme.primary
              }
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.surfaceVariant,
              border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = item.priorityEnum.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                  )
                }
                Text(
                  text = item.message,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountSettingsSheet(
  userEmail: String?,
  profile: UserProfile?,
  appliedOtaVersion: Int = 0,
  appConfig: AppConfig = AppConfig(),
  userPrefs: UserPrefsState = UserPrefsState(),
  broadcastsCount: Int = 0,
  hasCoreLogs: Boolean = false,
  isFindingFastest: Boolean = false,
  onToggleSounds: (Boolean) -> Unit = {},
  onToggleHaptics: (Boolean) -> Unit = {},
  onToggleAutoConnect: (Boolean) -> Unit = {},
  onSelectRoutingMode: (RoutingMode) -> Unit = {},
  onOpenSplitTunneling: () -> Unit = {},
  onOpenNotifications: () -> Unit = {},
  onOpenDoctor: () -> Unit = {},
  onFindFastestServer: () -> Unit = {},
  onOpenCoreLogs: () -> Unit = {},
  onCheckOtaUpdate: () -> Unit = {},
  onOpenAdminDialog: () -> Unit,
  onSignOut: () -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text("Настройки и инструменты", style = MaterialTheme.typography.headlineSmall)

      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = profile?.displayName?.ifBlank { "Пользователь" } ?: "Пользователь",
            style = MaterialTheme.typography.titleMedium,
          )
          Text(
            text = userEmail?.ifBlank { "Email не указан" } ?: "Email не указан",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (profile != null) {
            Text(
              text = "Трафик аккаунта: ↓ ${VpnUriParser.formatBytes(profile.totalBytesRx)} • ↑ ${VpnUriParser.formatBytes(profile.totalBytesTx)}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
            if (profile.trafficLimitMb > 0L) {
              Text(
                text = "Квота: ${profile.trafficLimitMb} МБ",
                style = MaterialTheme.typography.labelSmall,
                color = StatusAmber,
              )
            }
          }
          val otaLabel = if (appliedOtaVersion <= 0) "Базовая (v0)" else "v$appliedOtaVersion"
          Text(
            text = "OTA-сборка: $otaLabel (${appConfig.otaVersionName}) • DNS ${appConfig.dnsServer}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      // Quick Tools moved off the main screen for clean layout
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Инструменты и диагностика", style = MaterialTheme.typography.titleSmall)
          OutlinedButton(
            onClick = {
              Ps5SoundEngine.playConfirm()
              onDismiss()
              onFindFastestServer()
            },
            enabled = !isFindingFastest,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_fastest_server_button"),
          ) {
            Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (isFindingFastest) "Замер скорости серверов…" else "Самый быстрый сервер (Тест скорости)")
          }
          OutlinedButton(
            onClick = {
              Ps5SoundEngine.playConfirm()
              onDismiss()
              onOpenDoctor()
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_doctor_button"),
          ) {
            Icon(Icons.Rounded.HealthAndSafety, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Мой IP и Доктор сети")
          }
          OutlinedButton(
            onClick = {
              Ps5SoundEngine.playConfirm()
              onDismiss()
              onOpenNotifications()
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_notifications_button"),
          ) {
            Icon(Icons.Rounded.Notifications, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (broadcastsCount > 0) "Уведомления ($broadcastsCount)" else "Уведомления системы")
          }
          if (hasCoreLogs) {
            OutlinedButton(
              onClick = {
                Ps5SoundEngine.playConfirm()
                onDismiss()
                onOpenCoreLogs()
              },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_core_logs_button"),
            ) {
              Icon(Icons.Rounded.Terminal, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(8.dp))
              Text("Логи ядра VPN")
            }
          }
        }
      }

      val hasNewOta = appConfig.otaVersion > appliedOtaVersion
      OutlinedButton(
        onClick = {
          Ps5SoundEngine.playConfirm()
          onDismiss()
          onCheckOtaUpdate()
        },
        shape = RoundedCornerShape(14.dp),
        border =
          if (hasNewOta) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
          else ButtonDefaults.outlinedButtonBorder(enabled = true),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("check_ota_button"),
      ) {
        Icon(
          Icons.Rounded.SystemUpdate,
          contentDescription = null,
          tint = if (hasNewOta) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(8.dp))
        Text(
          text =
            if (hasNewOta) "Обновление доступно (v${appConfig.otaVersion})"
            else "Проверить OTA-обновление",
        )
      }

      // Comfort, PS5 Audio & Haptics Preferences
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Text("Ощущения PS5 и комфорт", style = MaterialTheme.typography.titleSmall)
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Звуки кнопок PS5", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Switch(
              checked = userPrefs.soundsEnabled,
              onCheckedChange = onToggleSounds,
              modifier = Modifier.testTag("settings_sounds_switch"),
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Виброотклик DualSense", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Switch(
              checked = userPrefs.hapticsEnabled,
              onCheckedChange = onToggleHaptics,
              modifier = Modifier.testTag("settings_haptics_switch"),
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Автоподключение при входе", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Switch(
              checked = userPrefs.autoConnectOnStart,
              onCheckedChange = onToggleAutoConnect,
              modifier = Modifier.testTag("settings_autoconnect_switch"),
            )
          }
        }
      }

      // Smart Routing & Split Tunneling
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.Route, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Text("Маршрутизация трафика", style = MaterialTheme.typography.titleSmall)
          }
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            RoutingMode.entries.forEach { mode ->
              FilterChip(
                selected = userPrefs.routingMode == mode,
                onClick = { onSelectRoutingMode(mode) },
                label = { Text(mode.label, maxLines = 1) },
                modifier = Modifier.testTag("routing_mode_${mode.name.lowercase()}"),
              )
            }
          }
          Text(
            text = userPrefs.routingMode.subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedButton(
            onClick = {
              Ps5SoundEngine.playConfirm()
              onDismiss()
              onOpenSplitTunneling()
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("split_tunneling_button"),
          ) {
            Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Приложения и домены (${userPrefs.excludedPackages.size + userPrefs.customWhitelistDomains.size})")
          }
        }
      }

      OutlinedButton(
        onClick = {
          Ps5SoundEngine.playConfirm()
          onDismiss()
          onOpenAdminDialog()
        },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_admin_login_button"),
      ) {
        Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text("Режим администратора")
      }

      Button(
        onClick = {
          Ps5SoundEngine.playBack()
          onDismiss()
          onSignOut()
        },
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
            contentColor = MaterialTheme.colorScheme.error,
          ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button"),
      ) {
        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.sign_out))
      }

      Spacer(modifier = Modifier.height(16.dp))
    }
  }
}

@Composable
fun BlockedAccountOverlayScreen(
  reason: String,
  userEmail: String?,
  onSignOut: () -> Unit,
) {
  val palette = LocalNetConnectPalette.current
  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(palette.background)
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(24.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.Block,
        contentDescription = null,
        tint = StatusCoral,
        modifier = Modifier.size(56.dp),
      )
      Text(
        text = "Аккаунт временно ограничен",
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
      )
      Text(
        text = reason.ifBlank { "Доступ приостановлен администратором NetConnect." },
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      if (!userEmail.isNullOrBlank()) {
        Text(
          text = userEmail,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      OutlinedButton(
        onClick = onSignOut,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("blocked_signout_button"),
      ) {
        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.sign_out))
      }
    }
  }
}

@Composable
fun OtaUpdateDialog(
  appConfig: AppConfig,
  onStartApply: (restartAfter: Boolean) -> Unit,
  onOpenExternalDownload: (String) -> Unit,
  onDismissLater: () -> Unit,
) {
  var isApplying by remember { mutableStateOf(false) }
  var progress by remember { mutableFloatStateOf(0.08f) }
  var stageText by remember { mutableStateOf("Подготовка OTA-пакета…") }

  LaunchedEffect(isApplying) {
    if (!isApplying) return@LaunchedEffect
    stageText = "Загрузка параметров сети и маршрутов…"
    progress = 0.35f
    delay(450L)
    stageText = "Применение конфигурации серверов и DNS…"
    progress = 0.72f
    delay(450L)
    stageText =
      if (appConfig.otaForceRestart) "Перезапуск NetConnect для применения…"
      else "Завершение обновления…"
    progress = 1.0f
    delay(400L)
    onStartApply(appConfig.otaForceRestart)
  }

  AlertDialog(
    onDismissRequest = {
      if (!isApplying && !appConfig.otaMandatory) onDismissLater()
    },
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Image(
          painter = painterResource(id = R.drawable.brand_logo),
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier =
            Modifier.size(38.dp)
              .clip(CircleShape)
              .border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape),
        )
        Column {
          Text("Обновление NetConnect", style = MaterialTheme.typography.titleLarge)
          Text(
            text = "Версия v${appConfig.otaVersion} • ${appConfig.otaVersionName}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text =
            appConfig.otaNotes.ifBlank {
              "Доступно новое обновление конфигурации, маршрутов VPN и темы оформления от администратора."
            },
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        if (appConfig.otaForceRestart) {
          Text(
            text = "После нажатия «Обновить» приложение применит настройки, аккуратно выйдет и сразу откроется снова.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (isApplying) {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            LinearProgressIndicator(
              progress = { progress },
              modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)),
            )
            Text(
              text = stageText,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }
    },
    confirmButton = {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Button(
          enabled = !isApplying,
          onClick = { isApplying = true },
          modifier = Modifier.testTag("ota_apply_button"),
        ) {
          Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(if (isApplying) "Обновление…" else "Обновить приложение")
        }
        if (appConfig.otaDownloadUrl.isNotBlank() && !isApplying) {
          OutlinedButton(
            onClick = { onOpenExternalDownload(appConfig.otaDownloadUrl) },
          ) {
            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Скачать файл сборки")
          }
        }
      }
    },
    dismissButton = {
      if (!appConfig.otaMandatory && !isApplying) {
        TextButton(onClick = onDismissLater) {
          Text("Позже")
        }
      }
    },
  )
}

