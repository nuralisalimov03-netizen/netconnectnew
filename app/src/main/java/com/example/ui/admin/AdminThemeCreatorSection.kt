package com.example.ui.admin

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.Ps5SoundEngine
import com.example.model.ButtonStylePreset
import com.example.model.GlowEffectStyle
import com.example.model.ThemePreset
import com.example.ui.ps5DiodeBrush
import com.example.ui.rememberPs5DiodeAngle
import com.example.ui.theme.IslandPillBlack
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.paletteFor
import com.example.ui.theme.parseHexColorOrDefault
import kotlin.math.roundToInt

data class UniqueThemeShowcase(
  val id: String,
  val title: String,
  val subtitle: String,
  val badge: String?,
  val preset: ThemePreset,
  val buttonStyle: ButtonStylePreset,
  val accentHex: String,
  val secondaryHex: String,
  val previewBgHex: String,
  val cardCornerDp: Int,
  val glowEnabled: Boolean,
  val glowStyle: GlowEffectStyle,
  val glowIntensity: Float,
  val enableAmbientParticles: Boolean,
)

private val uniqueThemeShowcases =
  listOf(
    UniqueThemeShowcase(
      id = "ios_liquid_glass",
      title = "iOS Жидкое стекло",
      subtitle = "Островок + плавный iPhone UI",
      badge = "NEW",
      preset = ThemePreset.IOS_LIQUID_GLASS,
      buttonStyle = ButtonStylePreset.LIQUID_GLASS,
      accentHex = "#5AC8FA",
      secondaryHex = "#818CF8",
      previewBgHex = "#040711",
      cardCornerDp = 24,
      glowEnabled = true,
      glowStyle = GlowEffectStyle.SOFT_AMBIENT,
      glowIntensity = 0.72f,
      enableAmbientParticles = false,
    ),
    UniqueThemeShowcase(
      id = "gta_6",
      title = "GTA VI (Vice City)",
      subtitle = "Монетка-лого + 6 фонов",
      badge = "HOT",
      preset = ThemePreset.GTA_6,
      buttonStyle = ButtonStylePreset.LIQUID_GLASS,
      accentHex = "#FF4DCA",
      secondaryHex = "#FFB84D",
      previewBgHex = "#000000",
      cardCornerDp = 22,
      glowEnabled = true,
      glowStyle = GlowEffectStyle.DUALSENSE_SWEEP,
      glowIntensity = 0.88f,
      enableAmbientParticles = false,
    ),
    UniqueThemeShowcase(
      id = "dynamic_island",
      title = "Dynamic Island",
      subtitle = "Островок + частицы",
      badge = null,
      preset = ThemePreset.DYNAMIC_ISLAND,
      buttonStyle = ButtonStylePreset.LIQUID_GLASS,
      accentHex = "#38BDF8",
      secondaryHex = "#818CF8",
      previewBgHex = "#06080F",
      cardCornerDp = 24,
      glowEnabled = true,
      glowStyle = GlowEffectStyle.SOFT_AMBIENT,
      glowIntensity = 0.68f,
      enableAmbientParticles = true,
    ),
    UniqueThemeShowcase(
      id = "ps5_dualsense",
      title = "PS5 DualSense",
      subtitle = "LED-диод, волны и звуки",
      badge = null,
      preset = ThemePreset.PS5_DUALSENSE,
      buttonStyle = ButtonStylePreset.PS5_DIODE,
      accentHex = "#0070FF",
      secondaryHex = "#4CC9FF",
      previewBgHex = "#040711",
      cardCornerDp = 20,
      glowEnabled = true,
      glowStyle = GlowEffectStyle.DUALSENSE_SWEEP,
      glowIntensity = 0.90f,
      enableAmbientParticles = true,
    ),
    UniqueThemeShowcase(
      id = "cyberpunk_neon",
      title = "Киберпанк Неон",
      subtitle = "Неон + Маджента контур",
      badge = "NEW",
      preset = ThemePreset.CYBERPUNK_NEON,
      buttonStyle = ButtonStylePreset.NEON_OUTLINE,
      accentHex = "#00F0FF",
      secondaryHex = "#FF2A85",
      previewBgHex = "#070914",
      cardCornerDp = 18,
      glowEnabled = true,
      glowStyle = GlowEffectStyle.NEON_EDGE,
      glowIntensity = 0.85f,
      enableAmbientParticles = true,
    ),
    UniqueThemeShowcase(
      id = "crimson_velvet",
      title = "Алый Драйв",
      subtitle = "Рубиновый градиент",
      badge = "NEW",
      preset = ThemePreset.CRIMSON_VELVET,
      buttonStyle = ButtonStylePreset.SHARP,
      accentHex = "#FB7185",
      secondaryHex = "#FBBF24",
      previewBgHex = "#140A0E",
      cardCornerDp = 14,
      glowEnabled = true,
      glowStyle = GlowEffectStyle.NEON_EDGE,
      glowIntensity = 0.80f,
      enableAmbientParticles = true,
    ),
    UniqueThemeShowcase(
      id = "royal_gold",
      title = "Золотой Люкс",
      subtitle = "Премиум чёрный и золото",
      badge = "NEW",
      preset = ThemePreset.ROYAL_GOLD,
      buttonStyle = ButtonStylePreset.PILL,
      accentHex = "#F5C451",
      secondaryHex = "#FFE082",
      previewBgHex = "#090806",
      cardCornerDp = 22,
      glowEnabled = true,
      glowStyle = GlowEffectStyle.PULSE_RADIAL,
      glowIntensity = 0.75f,
      enableAmbientParticles = false,
    ),
    UniqueThemeShowcase(
      id = "obsidian_emerald",
      title = "Обсидиан Изумруд",
      subtitle = "Глубокий тёмно-зелёный",
      badge = null,
      preset = ThemePreset.OBSIDIAN_EMERALD,
      buttonStyle = ButtonStylePreset.PILL,
      accentHex = "#34D399",
      secondaryHex = "#06B6D4",
      previewBgHex = "#0F1418",
      cardCornerDp = 20,
      glowEnabled = true,
      glowStyle = GlowEffectStyle.PULSE_RADIAL,
      glowIntensity = 0.70f,
      enableAmbientParticles = false,
    ),
    UniqueThemeShowcase(
      id = "midnight_indigo",
      title = "Полночный Индиго",
      subtitle = "Мягкий фиолетовый",
      badge = null,
      preset = ThemePreset.MIDNIGHT_INDIGO,
      buttonStyle = ButtonStylePreset.ROUNDED,
      accentHex = "#818CF8",
      secondaryHex = "#38BDF8",
      previewBgHex = "#131424",
      cardCornerDp = 20,
      glowEnabled = true,
      glowStyle = GlowEffectStyle.SOFT_AMBIENT,
      glowIntensity = 0.65f,
      enableAmbientParticles = false,
    ),
    UniqueThemeShowcase(
      id = "logo_slate",
      title = "Графит (Лого)",
      subtitle = "Фирменная палитра",
      badge = null,
      preset = ThemePreset.LOGO_SLATE,
      buttonStyle = ButtonStylePreset.ROUNDED,
      accentHex = "#38BDF8",
      secondaryHex = "#4CC9FF",
      previewBgHex = "#1E2029",
      cardCornerDp = 20,
      glowEnabled = true,
      glowStyle = GlowEffectStyle.SOFT_AMBIENT,
      glowIntensity = 0.60f,
      enableAmbientParticles = false,
    ),
    UniqueThemeShowcase(
      id = "minimal_light",
      title = "Светлый Эфир",
      subtitle = "Чистый белый стиль",
      badge = null,
      preset = ThemePreset.MINIMAL_LIGHT,
      buttonStyle = ButtonStylePreset.ROUNDED,
      accentHex = "#0EA5E9",
      secondaryHex = "#6366F1",
      previewBgHex = "#F5F7FA",
      cardCornerDp = 18,
      glowEnabled = false,
      glowStyle = GlowEffectStyle.NONE,
      glowIntensity = 0.25f,
      enableAmbientParticles = false,
    ),
    UniqueThemeShowcase(
      id = "simple_btn_server",
      title = "Кнопка и сервер",
      subtitle = "Максимум скорости и простоты",
      badge = null,
      preset = ThemePreset.SIMPLE_BUTTON_SERVER,
      buttonStyle = ButtonStylePreset.PILL,
      accentHex = "#38BDF8",
      secondaryHex = "#4CC9FF",
      previewBgHex = "#0D0F14",
      cardCornerDp = 16,
      glowEnabled = false,
      glowStyle = GlowEffectStyle.NONE,
      glowIntensity = 0.0f,
      enableAmbientParticles = false,
    ),
  )

// Highlight Liquid Glass ("Жидкое стекло") first in the button style selector
private val orderedButtonStyles =
  listOf(
    ButtonStylePreset.LIQUID_GLASS,
    ButtonStylePreset.PS5_DIODE,
    ButtonStylePreset.NEON_OUTLINE,
    ButtonStylePreset.PILL,
    ButtonStylePreset.ROUNDED,
    ButtonStylePreset.SHARP,
  )

@Composable
fun AdminThemeCreatorSection(
  selectedPreset: ThemePreset,
  buttonStyle: ButtonStylePreset,
  cardCornerDp: Int,
  accentHex: String,
  secondaryHex: String,
  glowEnabled: Boolean,
  glowStyle: GlowEffectStyle,
  glowIntensity: Float,
  enableAmbientParticles: Boolean,
  onSelectUniqueTheme: (UniqueThemeShowcase) -> Unit,
  onButtonStyleChange: (ButtonStylePreset) -> Unit,
  onCardCornerChange: (Int) -> Unit,
  onGlowEnabledChange: (Boolean) -> Unit,
  onGlowStyleChange: (GlowEffectStyle) -> Unit,
  onGlowIntensityChange: (Float) -> Unit,
  onAmbientParticlesChange: (Boolean) -> Unit,
) {
  val previewPalette =
    paletteFor(
      preset = selectedPreset,
      accentHex = accentHex,
      secondaryHex = secondaryHex,
      buttonStyle = buttonStyle,
      cardCornerDp = cardCornerDp,
      glowEnabled = glowEnabled,
      glowStyle = glowStyle,
      glowIntensity = glowIntensity,
      enableAmbientParticles = enableAmbientParticles,
    )

  Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
      Text("Уникальные темы и стиль кнопок", style = MaterialTheme.typography.titleMedium)
    }

    // 1. Unique Built-in Themes Carousel (No custom DIY themes)
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      uniqueThemeShowcases.forEach { themeItem ->
        val isActive = selectedPreset == themeItem.preset
        val cardBg = parseHexColorOrDefault(themeItem.previewBgHex)
        val itemAccent = parseHexColorOrDefault(themeItem.accentHex)
        val itemSecondary = parseHexColorOrDefault(themeItem.secondaryHex)

        Surface(
          onClick = {
            Ps5SoundEngine.playFocusTick()
            onSelectUniqueTheme(themeItem)
          },
          shape = RoundedCornerShape(18.dp),
          color = cardBg,
          border =
            BorderStroke(
              width = if (isActive) 2.2.dp else 1.dp,
              color = if (isActive) itemAccent else itemAccent.copy(alpha = 0.42f),
            ),
          modifier = Modifier.width(172.dp).testTag("unique_theme_${themeItem.id}"),
        ) {
          Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Row(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(Modifier.size(14.dp).clip(CircleShape).background(itemAccent))
              Box(Modifier.size(14.dp).clip(CircleShape).background(itemSecondary))
              Spacer(Modifier.weight(1f))
              if (themeItem.badge != null) {
                Surface(
                  shape = RoundedCornerShape(8.dp),
                  color = itemAccent.copy(alpha = 0.22f),
                ) {
                  Text(
                    text = themeItem.badge,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = itemAccent,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                  )
                }
              }
              if (isActive) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = itemAccent, modifier = Modifier.size(16.dp))
              }
            }
            Text(
              text = themeItem.title,
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
              color = if (themeItem.preset == ThemePreset.MINIMAL_LIGHT) Color(0xFF181A20) else Color.White,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = themeItem.subtitle,
              style = MaterialTheme.typography.labelSmall,
              color = itemAccent,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }

    // 2. Live Interactive Preview
    val previewShape = RoundedCornerShape(previewPalette.cardCornerDp.dp)
    val previewBtnShape =
      when (previewPalette.buttonStyle) {
        ButtonStylePreset.PILL -> RoundedCornerShape(50)
        ButtonStylePreset.SHARP -> RoundedCornerShape(8.dp)
        ButtonStylePreset.LIQUID_GLASS -> RoundedCornerShape(22.dp)
        ButtonStylePreset.PS5_DIODE -> RoundedCornerShape(16.dp)
        ButtonStylePreset.NEON_OUTLINE -> RoundedCornerShape(14.dp)
        ButtonStylePreset.ROUNDED -> RoundedCornerShape(previewPalette.cardCornerDp.dp)
      }
    val previewGlowStrength = if (previewPalette.glowEnabled) previewPalette.glowIntensity else 0f
    val previewBorder =
      when {
        previewPalette.buttonStyle == ButtonStylePreset.PS5_DIODE ||
          (previewPalette.glowEnabled && previewPalette.glowStyle == GlowEffectStyle.DUALSENSE_SWEEP) ->
          BorderStroke(
            1.8.dp,
            ps5DiodeBrush(
              accent = previewPalette.glowColor,
              secondary = previewPalette.secondaryAccent,
              highlighted = true,
            ),
          )
        previewPalette.buttonStyle == ButtonStylePreset.NEON_OUTLINE ||
          (previewPalette.glowEnabled && previewPalette.glowStyle == GlowEffectStyle.NEON_EDGE) ->
          BorderStroke(
            1.8.dp,
            Brush.linearGradient(listOf(previewPalette.glowColor, previewPalette.secondaryAccent, previewPalette.glowColor)),
          )
        previewPalette.buttonStyle == ButtonStylePreset.LIQUID_GLASS ->
          BorderStroke(
            1.3.dp,
            Brush.linearGradient(
              listOf(
                Color.White.copy(alpha = 0.72f),
                previewPalette.glowColor.copy(alpha = 0.65f),
                Color.White.copy(alpha = 0.16f),
              )
            ),
          )
        else -> BorderStroke(1.2.dp, previewPalette.border)
      }
    val previewSweep = rememberPs5DiodeAngle(durationMs = 2600)

    Surface(
      shape = previewShape,
      color = previewPalette.background,
      border = previewBorder,
      modifier = Modifier.fillMaxWidth().testTag("theme_creator_live_preview"),
    ) {
      Column(
        modifier = Modifier.padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = "Предпросмотр • ${selectedPreset.label} • Кнопки: ${previewPalette.buttonStyle.label}",
          style = MaterialTheme.typography.labelMedium,
          color = previewPalette.textSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )

        AnimatedVisibility(visible = previewPalette.isDynamicIsland) {
          Surface(
            shape = RoundedCornerShape(32.dp),
            color = IslandPillBlack,
            border = BorderStroke(1.dp, previewPalette.primaryAccent.copy(alpha = 0.65f)),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Image(
                painter = painterResource(id = R.drawable.brand_logo),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(22.dp).clip(CircleShape).border(1.dp, StatusGreen, CircleShape),
              )
              Text("Островок iPhone • NetConnect", style = MaterialTheme.typography.labelMedium, color = Color.White)
            }
          }
        }

        // Mini Connect Button Preview (GTA 6 Coin OR Standard/Glass Orb)
        if (previewPalette.isGta6Theme) {
          Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Surface(
              onClick = { Ps5SoundEngine.playConfirm() },
              shape = CircleShape,
              color = Color(0xFF140920),
              border =
                BorderStroke(
                  2.dp,
                  Brush.linearGradient(listOf(previewPalette.secondaryAccent, Color.White, previewPalette.primaryAccent)),
                ),
              modifier = Modifier.size(74.dp),
            ) {
              Image(
                painter = painterResource(id = R.drawable.gta6_logo),
                contentDescription = "GTA VI логотип",
                contentScale = ContentScale.Fit,
                modifier = Modifier.padding(8.dp),
              )
            }
            Text(
              text = "ПОДКЛЮЧЕНО",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
              color = StatusGreen,
            )
          }
        } else {
          Box(modifier = Modifier.size(86.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(86.dp)) {
              val baseR = size.minDimension * 0.38f
              if (previewPalette.glowEnabled && previewPalette.glowStyle != GlowEffectStyle.NONE) {
                drawCircle(
                  brush =
                    Brush.radialGradient(
                      colors = listOf(previewPalette.glowColor.copy(alpha = (0.48f * previewGlowStrength).coerceIn(0f, 0.55f)), Color.Transparent)
                    ),
                  radius = baseR * (1.25f + 0.25f * previewGlowStrength),
                )
              }
              if (previewPalette.glowStyle == GlowEffectStyle.DUALSENSE_SWEEP || previewPalette.buttonStyle == ButtonStylePreset.PS5_DIODE) {
                rotate(previewSweep) {
                  drawCircle(
                    brush = Brush.sweepGradient(listOf(Color.Transparent, previewPalette.secondaryAccent, Color.White, previewPalette.glowColor, Color.Transparent)),
                    radius = baseR,
                    style = Stroke(width = 3.dp.toPx()),
                  )
                }
              } else {
                drawCircle(
                  brush = Brush.linearGradient(listOf(previewPalette.glowColor, previewPalette.secondaryAccent)),
                  radius = baseR,
                  style = Stroke(width = 2.5.dp.toPx()),
                )
              }
            }
            Surface(
              onClick = { Ps5SoundEngine.playConfirm() },
              shape = CircleShape,
              color =
                if (previewPalette.buttonStyle == ButtonStylePreset.LIQUID_GLASS) Color.White.copy(alpha = 0.14f)
                else previewPalette.buttonAccent.copy(alpha = 0.22f),
              border =
                if (previewPalette.buttonStyle == ButtonStylePreset.LIQUID_GLASS) previewBorder
                else BorderStroke(1.5.dp, previewPalette.buttonAccent),
              modifier = Modifier.size(52.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Rounded.PowerSettingsNew,
                  contentDescription = null,
                  tint = previewPalette.buttonAccent,
                  modifier = Modifier.size(24.dp),
                )
              }
            }
          }
        }

        Surface(
          shape = previewShape,
          color = previewPalette.surface,
          border = previewBorder,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(Modifier.weight(1f)) {
              Text(
                text = "Frankfurt VLESS",
                style = MaterialTheme.typography.titleSmall,
                color = previewPalette.textPrimary,
              )
              Text(
                text = "Скругление ${previewPalette.cardCornerDp} dp • ${previewPalette.glowStyle.label}",
                style = MaterialTheme.typography.labelSmall,
                color = previewPalette.primaryAccent,
              )
            }
            Surface(
              onClick = { Ps5SoundEngine.playConfirm() },
              shape = previewBtnShape,
              color =
                when (previewPalette.buttonStyle) {
                  ButtonStylePreset.NEON_OUTLINE -> Color.Transparent
                  ButtonStylePreset.LIQUID_GLASS -> Color.White.copy(alpha = 0.16f)
                  else -> previewPalette.buttonAccent.copy(alpha = 0.24f)
                },
              border = previewBorder,
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(Icons.Rounded.Bolt, contentDescription = null, tint = previewPalette.buttonAccent, modifier = Modifier.size(16.dp))
                Text(
                  text = previewPalette.buttonStyle.label,
                  style = MaterialTheme.typography.labelLarge,
                  color = previewPalette.textPrimary,
                )
              }
            }
          }
        }
      }
    }

    // 3. Button Style ("Жидкое стекло" & others) + Card Corner Radius
    Text("Вид оформления кнопок", style = MaterialTheme.typography.labelLarge)
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      orderedButtonStyles.forEach { style ->
        FilterChip(
          selected = buttonStyle == style,
          onClick = {
            Ps5SoundEngine.playFocusTick()
            onButtonStyleChange(style)
          },
          label = { Text(style.label) },
          modifier = Modifier.testTag("button_style_${style.name.lowercase()}"),
        )
      }
    }

    Column {
      Text(
        text = "Скругление карточек и кнопок: $cardCornerDp dp",
        style = MaterialTheme.typography.labelMedium,
      )
      Slider(
        value = cardCornerDp.toFloat(),
        onValueChange = { onCardCornerChange(it.roundToInt().coerceIn(8, 28)) },
        valueRange = 8f..28f,
        steps = 9,
      )
    }

    // 4. Glow Effects Panel (No custom HEX inputs)
    CreatorGlowEffectsPanel(
      glowEnabled = glowEnabled,
      glowStyle = glowStyle,
      glowIntensity = glowIntensity,
      enableAmbientParticles = enableAmbientParticles,
      onGlowEnabledChange = onGlowEnabledChange,
      onGlowStyleChange = onGlowStyleChange,
      onGlowIntensityChange = onGlowIntensityChange,
      onAmbientParticlesChange = onAmbientParticlesChange,
    )
  }
}
