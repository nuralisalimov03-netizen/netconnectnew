package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.example.model.ButtonStylePreset
import com.example.model.GlowEffectStyle
import com.example.model.ThemePreset

// Brand logo palette (#2A2A34 core slate)
val SlateBase = Color(0xFF282A36)
val SlateDeep = Color(0xFF1E2029)
val SlateSurface = Color(0xFF2F3241)
val SlateBorder = Color(0xFF40445A)
val PureWhite = Color(0xFFF8F9FA)
val MutedSilver = Color(0xFFA6ACCD)

// Semantic status accents
val StatusGreen = Color(0xFF34D399)
val StatusAmber = Color(0xFFFBBF24)
val StatusCoral = Color(0xFFFB7185)
val ElectricCyan = Color(0xFF38BDF8)

// Obsidian Emerald preset
val ObsidianBg = Color(0xFF0F1418)
val ObsidianSurface = Color(0xFF172026)
val ObsidianSurfaceVar = Color(0xFF212D35)

// Midnight Indigo preset
val IndigoBg = Color(0xFF131424)
val IndigoSurface = Color(0xFF1C1E33)
val IndigoSurfaceVar = Color(0xFF272A45)

// Minimal Light preset
val LightBg = Color(0xFFF5F7FA)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVar = Color(0xFFE9EEF5)
val LightText = Color(0xFF181A20)
val LightTextMuted = Color(0xFF5C6378)

// Dynamic Island + Liquid Glass preset
val IslandBg = Color(0xFF06080F)
val IslandSurface = Color(0xFF0F1422)
val IslandSurfaceVar = Color(0xFF192136)
val IslandBorder = Color(0xFF3A4766)
val IslandPillBlack = Color(0xFF000000)

// PS5 DualSense Cosmic Blue preset
val Ps5Bg = Color(0xFF040711)
val Ps5Surface = Color(0xFF0B1224)
val Ps5SurfaceVar = Color(0xFF131E3A)
val Ps5Border = Color(0xFF2A4684)
val Ps5DiodeBlue = Color(0xFF0070FF)
val Ps5DiodeCyan = Color(0xFF4CC9FF)

// Cyberpunk Neon creator template tokens
val CyberBg = Color(0xFF070914)
val CyberSurface = Color(0xFF11162B)
val CyberPink = Color(0xFFFF2A85)
val CyberCyan = Color(0xFF00F0FF)

// Crimson Drive creator template tokens
val CrimsonBg = Color(0xFF140A0E)
val CrimsonSurface = Color(0xFF221118)
val CrimsonAccent = Color(0xFFFB7185)
val CrimsonButton = Color(0xFFF43F5E)

// iOS 26 Liquid Glass + Dynamic Island preset
val IosGlassBg = Color(0xFF040711)
val IosGlassSurface = Color(0xFF0E1528)
val IosGlassSurfaceVar = Color(0xFF17223B)
val IosGlassBorder = Color(0xFF425582)

// GTA VI Vice City preset (Pure Black when disconnected, Vice Pink & Sunset Gold)
val Gta6Pink = Color(0xFFFF4DCA)
val Gta6SunsetGold = Color(0xFFFFB84D)
val Gta6Purple = Color(0xFF7C3AED)
val Gta6Surface = Color(0xFF120C1A)
val Gta6SurfaceVar = Color(0xFF1D132B)
val Gta6Border = Color(0xFF4A2569)

// Royal Gold luxury preset
val RoyalGoldBg = Color(0xFF090806)
val RoyalGoldSurface = Color(0xFF14110C)
val RoyalGoldSurfaceVar = Color(0xFF1F1A12)
val RoyalGoldBorder = Color(0xFF524224)
val RoyalGoldAccent = Color(0xFFF5C451)
val RoyalGoldSecondary = Color(0xFFFFE082)

data class NetConnectPalette(
  val background: Color,
  val surface: Color,
  val surfaceElevated: Color,
  val border: Color,
  val primaryAccent: Color,
  val secondaryAccent: Color,
  val buttonAccent: Color,
  val textPrimary: Color,
  val textSecondary: Color,
  val isDark: Boolean,
  val preset: ThemePreset = ThemePreset.LOGO_SLATE,
  val buttonStyle: ButtonStylePreset = ButtonStylePreset.ROUNDED,
  val cardCornerDp: Int = 20,
  val glowEnabled: Boolean = true,
  val glowStyle: GlowEffectStyle = GlowEffectStyle.SOFT_AMBIENT,
  val glowIntensity: Float = 0.65f,
  val glowColor: Color = ElectricCyan,
  val isLiquidGlass: Boolean = false,
  val isDynamicIsland: Boolean = false,
  val isPs5Theme: Boolean = false,
  val isGta6Theme: Boolean = false,
  val enableAmbientParticles: Boolean = true,
)

fun parseHexColorOrDefault(hex: String, fallback: Color = ElectricCyan): Color {
  return try {
    val clean = hex.trim().removePrefix("#")
    val parsed =
      when (clean.length) {
        6 -> ("FF$clean").toLong(16)
        8 -> clean.toLong(16)
        else -> return fallback
      }
    Color(parsed)
  } catch (_: Exception) {
    fallback
  }
}

fun paletteFor(
  preset: ThemePreset,
  accentHex: String,
  secondaryHex: String = "#4CC9FF",
  buttonStyle: ButtonStylePreset =
    when (preset) {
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
): NetConnectPalette {
  val parsedAccent = parseHexColorOrDefault(accentHex, ElectricCyan)
  val parsedSecondary =
    if (secondaryHex.isNotBlank()) parseHexColorOrDefault(secondaryHex, lerp(parsedAccent, Color.White, 0.25f))
    else lerp(parsedAccent, Ps5DiodeCyan, 0.35f)
  val basePalette =
    when (preset) {
      ThemePreset.LOGO_SLATE ->
        NetConnectPalette(
          background = SlateDeep,
          surface = SlateBase,
          surfaceElevated = SlateSurface,
          border = SlateBorder,
          primaryAccent = parsedAccent,
          secondaryAccent = parsedSecondary,
          buttonAccent = parsedAccent,
          textPrimary = PureWhite,
          textSecondary = MutedSilver,
          isDark = true,
          preset = preset,
        )
      ThemePreset.IOS_LIQUID_GLASS -> {
        val iosAccent = if (accentHex.equals("#38BDF8", ignoreCase = true)) Color(0xFF5AC8FA) else parsedAccent
        val iosSec = if (secondaryHex.isBlank() || secondaryHex.equals("#4CC9FF", ignoreCase = true)) Color(0xFF818CF8) else parsedSecondary
        NetConnectPalette(
          background = IosGlassBg,
          surface = IosGlassSurface,
          surfaceElevated = IosGlassSurfaceVar,
          border = IosGlassBorder,
          primaryAccent = iosAccent,
          secondaryAccent = iosSec,
          buttonAccent = iosAccent,
          textPrimary = PureWhite,
          textSecondary = Color(0xFFC2D0EE),
          isDark = true,
          preset = preset,
          isLiquidGlass = true,
          isDynamicIsland = true,
          enableAmbientParticles = false,
        )
      }
      ThemePreset.GTA_6 ->
        NetConnectPalette(
          background = Color.Black,
          surface = Gta6Surface,
          surfaceElevated = Gta6SurfaceVar,
          border = Gta6Border,
          primaryAccent = Gta6Pink,
          secondaryAccent = Gta6SunsetGold,
          buttonAccent = Gta6Pink,
          textPrimary = PureWhite,
          textSecondary = Color(0xFFD8B4FE),
          isDark = true,
          preset = preset,
          isLiquidGlass = true,
          isGta6Theme = true,
          glowColor = Gta6SunsetGold,
          enableAmbientParticles = false,
        )
      ThemePreset.DYNAMIC_ISLAND ->
        NetConnectPalette(
          background = IslandBg,
          surface = IslandSurface,
          surfaceElevated = IslandSurfaceVar,
          border = IslandBorder,
          primaryAccent = parsedAccent,
          secondaryAccent = parsedSecondary,
          buttonAccent = parsedAccent,
          textPrimary = PureWhite,
          textSecondary = Color(0xFFB6C2E2),
          isDark = true,
          preset = preset,
          isLiquidGlass = true,
          isDynamicIsland = true,
        )
      ThemePreset.PS5_DUALSENSE -> {
        val ps5Accent = if (accentHex.equals("#38BDF8", ignoreCase = true)) Ps5DiodeBlue else parsedAccent
        val ps5Sec = if (secondaryHex.isBlank()) Ps5DiodeCyan else parsedSecondary
        NetConnectPalette(
          background = Ps5Bg,
          surface = Ps5Surface,
          surfaceElevated = Ps5SurfaceVar,
          border = Ps5Border,
          primaryAccent = ps5Accent,
          secondaryAccent = ps5Sec,
          buttonAccent = ps5Accent,
          textPrimary = PureWhite,
          textSecondary = Color(0xFFA8C5F0),
          isDark = true,
          preset = preset,
          isLiquidGlass = false,
          isPs5Theme = true,
        )
      }
      ThemePreset.CYBERPUNK_NEON ->
        NetConnectPalette(
          background = CyberBg,
          surface = CyberSurface,
          surfaceElevated = Color(0xFF192140),
          border = Color(0xFF31447A),
          primaryAccent = CyberCyan,
          secondaryAccent = CyberPink,
          buttonAccent = CyberPink,
          textPrimary = PureWhite,
          textSecondary = Color(0xFF9DE8FF),
          isDark = true,
          preset = preset,
          glowColor = CyberCyan,
        )
      ThemePreset.CRIMSON_VELVET ->
        NetConnectPalette(
          background = CrimsonBg,
          surface = CrimsonSurface,
          surfaceElevated = Color(0xFF321922),
          border = Color(0xFF5B2738),
          primaryAccent = CrimsonAccent,
          secondaryAccent = StatusAmber,
          buttonAccent = CrimsonButton,
          textPrimary = PureWhite,
          textSecondary = Color(0xFFF3B8C4),
          isDark = true,
          preset = preset,
          glowColor = CrimsonButton,
        )
      ThemePreset.ROYAL_GOLD ->
        NetConnectPalette(
          background = RoyalGoldBg,
          surface = RoyalGoldSurface,
          surfaceElevated = RoyalGoldSurfaceVar,
          border = RoyalGoldBorder,
          primaryAccent = RoyalGoldAccent,
          secondaryAccent = RoyalGoldSecondary,
          buttonAccent = RoyalGoldAccent,
          textPrimary = PureWhite,
          textSecondary = Color(0xFFD6C291),
          isDark = true,
          preset = preset,
          glowColor = RoyalGoldAccent,
          enableAmbientParticles = false,
        )
      ThemePreset.OBSIDIAN_EMERALD ->
        NetConnectPalette(
          background = ObsidianBg,
          surface = ObsidianSurface,
          surfaceElevated = ObsidianSurfaceVar,
          border = Color(0xFF2B3A44),
          primaryAccent = if (accentHex.equals("#38BDF8", ignoreCase = true)) StatusGreen else parsedAccent,
          secondaryAccent = parsedSecondary,
          buttonAccent = if (accentHex.equals("#38BDF8", ignoreCase = true)) StatusGreen else parsedAccent,
          textPrimary = PureWhite,
          textSecondary = Color(0xFF94A3B8),
          isDark = true,
          preset = preset,
        )
      ThemePreset.MIDNIGHT_INDIGO ->
        NetConnectPalette(
          background = IndigoBg,
          surface = IndigoSurface,
          surfaceElevated = IndigoSurfaceVar,
          border = Color(0xFF373B60),
          primaryAccent = parsedAccent,
          secondaryAccent = parsedSecondary,
          buttonAccent = parsedAccent,
          textPrimary = PureWhite,
          textSecondary = Color(0xFFA5B4FC),
          isDark = true,
          preset = preset,
        )
      ThemePreset.MINIMAL_LIGHT ->
        NetConnectPalette(
          background = LightBg,
          surface = LightSurface,
          surfaceElevated = LightSurfaceVar,
          border = Color(0xFFD5DCE6),
          primaryAccent = parsedAccent,
          secondaryAccent = parsedSecondary,
          buttonAccent = parsedAccent,
          textPrimary = LightText,
          textSecondary = LightTextMuted,
          isDark = false,
          preset = preset,
          enableAmbientParticles = false,
        )
      ThemePreset.SIMPLE_BUTTON_SERVER ->
        NetConnectPalette(
          background = Color(0xFF0D0F14),
          surface = Color(0xFF151922),
          surfaceElevated = Color(0xFF1E2430),
          border = Color(0xFF2D3545),
          primaryAccent = parsedAccent,
          secondaryAccent = parsedSecondary,
          buttonAccent = parsedAccent,
          textPrimary = PureWhite,
          textSecondary = MutedSilver,
          isDark = true,
          preset = preset,
          enableAmbientParticles = false,
        )
    }

  val resolvedBg =
    if (customBgHex.isNotBlank() && preset != ThemePreset.GTA_6) parseHexColorOrDefault(customBgHex, basePalette.background)
    else basePalette.background
  val isDark = resolvedBg.luminance() < 0.45f

  val resolvedSurface =
    if (customSurfaceHex.isNotBlank()) parseHexColorOrDefault(customSurfaceHex, basePalette.surface)
    else if (customBgHex.isNotBlank() && preset != ThemePreset.GTA_6) {
      lerp(resolvedBg, if (isDark) Color.White else Color.Black, 0.06f)
    } else basePalette.surface

  val resolvedElevated =
    if (customSurfaceHex.isNotBlank() || (customBgHex.isNotBlank() && preset != ThemePreset.GTA_6)) {
      lerp(resolvedSurface, if (isDark) Color.White else Color.Black, 0.08f)
    } else basePalette.surfaceElevated

  val resolvedBorder =
    if (customSurfaceHex.isNotBlank() || (customBgHex.isNotBlank() && preset != ThemePreset.GTA_6)) {
      lerp(resolvedElevated, if (isDark) Color.White else Color.Black, 0.22f)
    } else basePalette.border

  val resolvedButtonAccent =
    if (customButtonHex.isNotBlank()) parseHexColorOrDefault(customButtonHex, basePalette.primaryAccent)
    else basePalette.buttonAccent

  val resolvedGlowColor =
    if (glowColorHex.isNotBlank()) parseHexColorOrDefault(glowColorHex, resolvedButtonAccent)
    else if (preset == ThemePreset.GTA_6 || preset == ThemePreset.CYBERPUNK_NEON || preset == ThemePreset.CRIMSON_VELVET || preset == ThemePreset.ROYAL_GOLD) basePalette.glowColor
    else resolvedButtonAccent

  val resolvedGlowStyle =
    if (!glowEnabled) GlowEffectStyle.NONE else glowStyle

  val resolvedLiquidGlass =
    basePalette.isLiquidGlass || buttonStyle == ButtonStylePreset.LIQUID_GLASS
  val resolvedPs5 =
    basePalette.isPs5Theme || buttonStyle == ButtonStylePreset.PS5_DIODE

  return basePalette.copy(
    background = resolvedBg,
    surface = resolvedSurface,
    surfaceElevated = resolvedElevated,
    border = resolvedBorder,
    buttonAccent = resolvedButtonAccent,
    textPrimary = if (isDark) PureWhite else LightText,
    textSecondary = if (isDark) basePalette.textSecondary else LightTextMuted,
    isDark = isDark,
    buttonStyle = buttonStyle,
    cardCornerDp = cardCornerDp.coerceIn(8, 28),
    glowEnabled = glowEnabled && resolvedGlowStyle != GlowEffectStyle.NONE,
    glowStyle = resolvedGlowStyle,
    glowIntensity = glowIntensity.coerceIn(0f, 1f),
    glowColor = resolvedGlowColor,
    isLiquidGlass = resolvedLiquidGlass,
    isDynamicIsland = basePalette.isDynamicIsland,
    isPs5Theme = resolvedPs5,
    isGta6Theme = basePalette.isGta6Theme,
    enableAmbientParticles = enableAmbientParticles && basePalette.enableAmbientParticles,
  )
}
