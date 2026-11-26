package com.example

import androidx.compose.ui.graphics.Color
import com.example.model.AppConfig
import com.example.model.AppIconStyle
import com.example.model.ButtonStylePreset
import com.example.model.CustomTheme
import com.example.model.GlowEffectStyle
import com.example.model.SavedThemePack
import com.example.model.ThemeMusicMode
import com.example.model.ThemePreset
import com.example.ui.theme.paletteFor
import com.example.ui.theme.parseHexColorOrDefault
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeCreatorTest {
  @Test
  fun paletteForResolvesGlowAndSecondaryPaletteTokens() {
    val palette =
      paletteFor(
        preset = ThemePreset.LOGO_SLATE,
        accentHex = "#00F0FF",
        secondaryHex = "#FF2A85",
        buttonStyle = ButtonStylePreset.NEON_OUTLINE,
        cardCornerDp = 24,
        customBgHex = "#070914",
        customSurfaceHex = "#11162B",
        customButtonHex = "#FF2A85",
        glowEnabled = true,
        glowStyle = GlowEffectStyle.PULSE_RADIAL,
        glowIntensity = 0.85f,
        glowColorHex = "#34D399",
      )

    assertEquals(parseHexColorOrDefault("#00F0FF"), palette.primaryAccent)
    assertEquals(parseHexColorOrDefault("#FF2A85"), palette.secondaryAccent)
    assertEquals(parseHexColorOrDefault("#FF2A85"), palette.buttonAccent)
    assertEquals(parseHexColorOrDefault("#34D399"), palette.glowColor)
    assertEquals(GlowEffectStyle.PULSE_RADIAL, palette.glowStyle)
    assertEquals(0.85f, palette.glowIntensity, 0.001f)
    assertTrue(palette.glowEnabled)
    assertEquals(24, palette.cardCornerDp)
  }

  @Test
  fun paletteForDisablesGlowCleanlyAndClampsOutOfRangeValues() {
    val palette =
      paletteFor(
        preset = ThemePreset.MINIMAL_LIGHT,
        accentHex = "#0EA5E9",
        buttonStyle = ButtonStylePreset.ROUNDED,
        cardCornerDp = 99,
        glowEnabled = false,
        glowStyle = GlowEffectStyle.NEON_EDGE,
        glowIntensity = 2.4f,
        glowColorHex = "",
      )

    assertFalse(palette.glowEnabled)
    assertEquals(GlowEffectStyle.NONE, palette.glowStyle)
    assertEquals(1.0f, palette.glowIntensity, 0.001f)
    assertEquals(28, palette.cardCornerDp)
    assertEquals(palette.buttonAccent, palette.glowColor)
  }

  @Test
  fun customThemeEnumFallbacksHandleUnknownValuesSafely() {
    val custom =
      CustomTheme(
        id = "t1",
        name = "Test Theme",
        basePreset = "UNKNOWN_PRESET",
        buttonStyle = "UNKNOWN_BTN",
        glowStyle = "UNKNOWN_GLOW",
      )

    assertEquals(ThemePreset.LOGO_SLATE, custom.basePresetEnum)
    assertEquals(ButtonStylePreset.ROUNDED, custom.buttonStyleEnum)
    assertEquals(GlowEffectStyle.SOFT_AMBIENT, custom.glowStyleEnum)
    assertEquals(Color(0xFF38BDF8), parseHexColorOrDefault("invalid", Color(0xFF38BDF8)))
  }

  @Test
  fun simpleButtonServerPresetResolvesMinimalPalette() {
    val palette =
      paletteFor(
        preset = ThemePreset.SIMPLE_BUTTON_SERVER,
        accentHex = "#38BDF8",
        enableAmbientParticles = false,
        glowEnabled = false,
      )

    assertEquals(ThemePreset.SIMPLE_BUTTON_SERVER, palette.preset)
    assertFalse(palette.enableAmbientParticles)
    assertFalse(palette.glowEnabled)
    assertFalse(palette.isPs5Theme)
    assertFalse(palette.isLiquidGlass)
  }

  @Test
  fun iosLiquidGlassPresetEnablesDynamicIslandAndLiquidGlass() {
    val palette =
      paletteFor(
        preset = ThemePreset.IOS_LIQUID_GLASS,
        accentHex = "#38BDF8",
      )

    assertEquals(ThemePreset.IOS_LIQUID_GLASS, palette.preset)
    assertTrue(palette.isDynamicIsland)
    assertTrue(palette.isLiquidGlass)
    assertEquals(ButtonStylePreset.LIQUID_GLASS, palette.buttonStyle)
    assertFalse(palette.isGta6Theme)
  }

  @Test
  fun gta6PresetUsesPureBlackBackgroundAndGta6Flag() {
    val palette =
      paletteFor(
        preset = ThemePreset.GTA_6,
        accentHex = "#FF4DCA",
        customBgHex = "#123456",
      )

    assertEquals(ThemePreset.GTA_6, palette.preset)
    assertTrue(palette.isGta6Theme)
    assertTrue(palette.isLiquidGlass)
    assertEquals(Color.Black, palette.background)
    assertEquals(ButtonStylePreset.LIQUID_GLASS, palette.buttonStyle)
  }

  @Test
  fun newUniquePresetsResolveDistinctAccentPalettes() {
    val cyber = paletteFor(preset = ThemePreset.CYBERPUNK_NEON, accentHex = "#00F0FF")
    val crimson = paletteFor(preset = ThemePreset.CRIMSON_VELVET, accentHex = "#FB7185")
    val gold = paletteFor(preset = ThemePreset.ROYAL_GOLD, accentHex = "#F5C451")

    assertEquals(ThemePreset.CYBERPUNK_NEON, cyber.preset)
    assertEquals(ButtonStylePreset.NEON_OUTLINE, cyber.buttonStyle)
    assertEquals(ThemePreset.CRIMSON_VELVET, crimson.preset)
    assertEquals(ThemePreset.ROYAL_GOLD, gold.preset)
    assertEquals(ButtonStylePreset.PILL, gold.buttonStyle)
  }

  @Test
  fun savedThemePackAndAppConfigResolveIconsMusicAndOtaMinVersion() {
    val pack =
      SavedThemePack(
        id = "ny_2026",
        title = "Новый год",
        basePreset = "IOS_LIQUID_GLASS",
        buttonStyle = "LIQUID_GLASS",
        iconStyle = "NEW_YEAR",
        musicMode = "CUSTOM_FILE",
        musicTitle = "Holiday.mp3",
      )
    assertEquals(ThemePreset.IOS_LIQUID_GLASS, pack.basePresetEnum)
    assertEquals(ButtonStylePreset.LIQUID_GLASS, pack.buttonStyleEnum)
    assertEquals(AppIconStyle.NEW_YEAR, pack.iconStyleEnum)
    assertEquals(ThemeMusicMode.CUSTOM_FILE, pack.musicModeEnum)

    assertEquals(AppIconStyle.DEFAULT, AppIconStyle.safeValueOf("UNKNOWN_ICON"))
    assertEquals(ThemeMusicMode.NONE, ThemeMusicMode.safeValueOf("UNKNOWN_MUSIC"))

    val defaultConfig = AppConfig()
    assertEquals(0, defaultConfig.otaMinVersion)
    assertEquals(AppIconStyle.DEFAULT, defaultConfig.appIconStyleEnum)
    assertEquals("", defaultConfig.activeThemePackId)

    val holidayConfig = AppConfig(appIconStyle = "EASTER", activeThemePackId = "easter_1", otaMinVersion = 0, otaVersion = 4)
    assertEquals(AppIconStyle.EASTER, holidayConfig.appIconStyleEnum)
    assertEquals("easter_1", holidayConfig.activeThemePackId)
    assertTrue(0 >= holidayConfig.otaMinVersion && holidayConfig.otaVersion > 0)
  }
}
