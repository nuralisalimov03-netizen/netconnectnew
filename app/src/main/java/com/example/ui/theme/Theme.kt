package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.model.ButtonStylePreset
import com.example.model.GlowEffectStyle
import com.example.model.ThemePreset

val LocalNetConnectPalette = staticCompositionLocalOf {
  paletteFor(ThemePreset.LOGO_SLATE, "#38BDF8")
}

@Composable
fun NetConnectTheme(
  themePreset: ThemePreset = ThemePreset.LOGO_SLATE,
  accentHex: String = "#38BDF8",
  secondaryHex: String = "#4CC9FF",
  buttonStyle: ButtonStylePreset =
    when (themePreset) {
      ThemePreset.IOS_LIQUID_GLASS,
      ThemePreset.DYNAMIC_ISLAND,
      ThemePreset.GTA_6 -> ButtonStylePreset.LIQUID_GLASS
      ThemePreset.PS5_DUALSENSE -> ButtonStylePreset.PS5_DIODE
      ThemePreset.CYBERPUNK_NEON -> ButtonStylePreset.NEON_OUTLINE
      ThemePreset.ROYAL_GOLD -> ButtonStylePreset.PILL
      else -> ButtonStylePreset.ROUNDED
    },
  cardCornerDp: Int = 20,
  customBgHex: String = "",
  customSurfaceHex: String = "",
  customButtonHex: String = "",
  glowEnabled: Boolean = true,
  glowStyle: GlowEffectStyle = GlowEffectStyle.SOFT_AMBIENT,
  glowIntensity: Float = 0.65f,
  glowColorHex: String = "",
  enableAmbientParticles: Boolean = true,
  content: @Composable () -> Unit,
) {
  val clampedCorner = cardCornerDp.coerceIn(8, 28)
  val palette =
    androidx.compose.runtime.remember(
      themePreset,
      accentHex,
      secondaryHex,
      buttonStyle,
      clampedCorner,
      customBgHex,
      customSurfaceHex,
      customButtonHex,
      glowEnabled,
      glowStyle,
      glowIntensity,
      glowColorHex,
      enableAmbientParticles,
    ) {
      paletteFor(
        preset = themePreset,
        accentHex = accentHex,
        secondaryHex = secondaryHex,
        buttonStyle = buttonStyle,
        cardCornerDp = clampedCorner,
        customBgHex = customBgHex,
        customSurfaceHex = customSurfaceHex,
        customButtonHex = customButtonHex,
        glowEnabled = glowEnabled,
        glowStyle = glowStyle,
        glowIntensity = glowIntensity,
        glowColorHex = glowColorHex,
        enableAmbientParticles = enableAmbientParticles,
      )
    }
  val onAccent = if (palette.isDark) Color(0xFF0A1018) else Color.White

  val dynamicShapes =
    Shapes(
      small = RoundedCornerShape((clampedCorner - 6).coerceAtLeast(6).dp),
      medium = RoundedCornerShape((clampedCorner - 2).coerceAtLeast(8).dp),
      large = RoundedCornerShape(clampedCorner.dp),
      extraLarge = RoundedCornerShape((clampedCorner + 8).coerceAtMost(32).dp),
    )

  val colorScheme =
    if (palette.isDark) {
      darkColorScheme(
        primary = palette.primaryAccent,
        onPrimary = onAccent,
        primaryContainer = palette.primaryAccent.copy(alpha = 0.16f),
        onPrimaryContainer = palette.primaryAccent,
        secondary = StatusGreen,
        onSecondary = Color(0xFF062016),
        background = palette.background,
        onBackground = palette.textPrimary,
        surface = palette.surface,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.surfaceElevated,
        onSurfaceVariant = palette.textSecondary,
        outline = palette.border,
        outlineVariant = palette.border.copy(alpha = 0.5f),
        error = StatusCoral,
        onError = Color.White,
      )
    } else {
      lightColorScheme(
        primary = palette.primaryAccent,
        onPrimary = Color.White,
        primaryContainer = palette.primaryAccent.copy(alpha = 0.14f),
        onPrimaryContainer = palette.primaryAccent,
        secondary = Color(0xFF059669),
        onSecondary = Color.White,
        background = palette.background,
        onBackground = palette.textPrimary,
        surface = palette.surface,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.surfaceElevated,
        onSurfaceVariant = palette.textSecondary,
        outline = palette.border,
        outlineVariant = palette.border.copy(alpha = 0.6f),
        error = Color(0xFFE11D48),
        onError = Color.White,
      )
    }

  CompositionLocalProvider(LocalNetConnectPalette provides palette) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = NetConnectTypography,
      shapes = dynamicShapes,
      content = content,
    )
  }
}
