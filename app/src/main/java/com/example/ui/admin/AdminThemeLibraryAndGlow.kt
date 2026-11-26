package com.example.ui.admin

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Flare
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.audio.Ps5SoundEngine
import com.example.model.GlowEffectStyle
import kotlin.math.roundToInt

@Composable
fun CreatorGlowEffectsPanel(
  glowEnabled: Boolean,
  glowStyle: GlowEffectStyle,
  glowIntensity: Float,
  enableAmbientParticles: Boolean,
  onGlowEnabledChange: (Boolean) -> Unit,
  onGlowStyleChange: (GlowEffectStyle) -> Unit,
  onGlowIntensityChange: (Float) -> Unit,
  onAmbientParticlesChange: (Boolean) -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier.fillMaxWidth().testTag("creator_glow_panel"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(Icons.Rounded.Flare, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Column {
            Text("Свечение и эффекты интерфейса", style = MaterialTheme.typography.titleSmall)
            Text(
              text = "Ореол сферы подключения, неоновые контуры и диодная подсветка",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Switch(
          checked = glowEnabled,
          onCheckedChange = onGlowEnabledChange,
          modifier = Modifier.testTag("glow_enabled_switch"),
        )
      }

      AnimatedVisibility(visible = glowEnabled) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Режим свечения", style = MaterialTheme.typography.labelLarge)
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            GlowEffectStyle.entries.filter { it != GlowEffectStyle.NONE }.forEach { style ->
              FilterChip(
                selected = glowStyle == style,
                onClick = {
                  Ps5SoundEngine.playFocusTick()
                  onGlowStyleChange(style)
                },
                label = { Text(style.label) },
                modifier = Modifier.testTag("glow_style_${style.name.lowercase()}"),
              )
            }
          }

          Column {
            Text(
              text = "Интенсивность свечения: ${(glowIntensity * 100f).roundToInt()}%",
              style = MaterialTheme.typography.labelMedium,
            )
            Slider(
              value = glowIntensity.coerceIn(0f, 1f),
              onValueChange = { onGlowIntensityChange(it.coerceIn(0f, 1f)) },
              valueRange = 0f..1f,
              modifier = Modifier.testTag("glow_intensity_slider"),
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Светящиеся частицы на фоне",
          style = MaterialTheme.typography.bodyMedium,
          modifier = Modifier.weight(1f),
        )
        Switch(
          checked = enableAmbientParticles,
          onCheckedChange = onAmbientParticlesChange,
          modifier = Modifier.testTag("ambient_particles_switch"),
        )
      }
    }
  }
}
