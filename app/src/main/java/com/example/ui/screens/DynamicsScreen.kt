package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.CompressorSettings
import com.example.model.EqState
import com.example.model.FrequencyTables
import com.example.model.HighPassSettings
import com.example.model.LimiterSettings
import com.example.model.LoudnessSettings
import com.example.model.PreampTelemetry
import com.example.ui.components.RackCard
import com.example.ui.components.SignalChainStrip
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.TextMuted
import java.util.Locale

@Composable
fun DynamicsScreen(
  state: EqState,
  telemetry: PreampTelemetry,
  onUpdateLimiter: ((LimiterSettings) -> LimiterSettings) -> Unit,
  onUpdateCompressor: ((CompressorSettings) -> CompressorSettings) -> Unit,
  onUpdateHighPass: ((HighPassSettings) -> HighPassSettings) -> Unit,
  onUpdateLoudness: ((LoudnessSettings) -> LoudnessSettings) -> Unit,
  modifier: Modifier = Modifier
) {
  Column(
    modifier = modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp, vertical = 12.dp),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Column(
      modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Column {
        Text("Dynamics & Protection", style = MaterialTheme.typography.headlineSmall)
        Text(
          "Real DynamicsProcessing stages preventing clipping & boosting clarity",
          style = MaterialTheme.typography.bodySmall,
          color = TextMuted
        )
      }

      SignalChainStrip(state = state, preampDb = telemetry.effectivePreampDb)

      // 1. Automatic Anti-Distortion Preamp
      RackCard(borderColor = StudioAmber.copy(alpha = 0.45f)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Rounded.Shield, contentDescription = null, tint = StudioAmber, modifier = Modifier.size(22.dp))
            Column {
              Text("Auto Anti-Distortion Preamp", style = MaterialTheme.typography.titleMedium)
              Text("Locked to −(highest positive EQ boost)", style = MaterialTheme.typography.bodySmall, color = TextMuted)
            }
          }
          Text(
            text = FrequencyTables.formatDb(telemetry.effectivePreampDb),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = StudioAmber
          )
        }
        Spacer(Modifier.height(10.dp))
        val attenuationFrac = (kotlin.math.abs(telemetry.effectivePreampDb) / 12f).coerceIn(0f, 1f)
        LinearProgressIndicator(
          progress = { attenuationFrac },
          modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
          color = StudioAmber,
          trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
        )
        Spacer(Modifier.height(6.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Text(
            text = "Peak Boost: ${FrequencyTables.formatDb(maxOf(telemetry.leftRawPeakBoostDb, telemetry.rightRawPeakBoostDb))}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          Text(
            text = "Headroom Safe: 0.0 dBFS Max",
            style = MaterialTheme.typography.labelSmall,
            color = StudioEmerald
          )
        }
      }

      // 2. Limiter (default ON, ceiling -1.0 dB, attack 1ms, release 100ms)
      RackCard {
        val lim = state.limiter
        ModuleHeader(
          icon = Icons.Rounded.GraphicEq,
          title = "Brickwall Limiter",
          subtitle = "Prevents inter-sample peaks & sudden loud spikes",
          accent = StudioAmber,
          checked = lim.enabled,
          onCheckedChange = { enabled -> onUpdateLimiter { it.copy(enabled = enabled) } },
          testTag = "limiter_switch"
        )
        Spacer(Modifier.height(10.dp))
        ParamSliderRow(
          label = "Ceiling",
          valueText = String.format(Locale.US, "%.1f dB", lim.ceilingDb),
          value = lim.ceilingDb,
          range = -6.0f..0.0f,
          accent = StudioAmber,
          enabled = lim.enabled,
          onValueChange = { v -> onUpdateLimiter { it.copy(ceilingDb = v) } }
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          Box(Modifier.weight(1f)) {
            ParamSliderRow(
              label = "Attack",
              valueText = "${lim.attackMs.toInt()} ms",
              value = lim.attackMs,
              range = 0.5f..20f,
              accent = StudioAmber,
              enabled = lim.enabled,
              onValueChange = { v -> onUpdateLimiter { it.copy(attackMs = v) } }
            )
          }
          Box(Modifier.weight(1f)) {
            ParamSliderRow(
              label = "Release",
              valueText = "${lim.releaseMs.toInt()} ms",
              value = lim.releaseMs,
              range = 20f..300f,
              accent = StudioAmber,
              enabled = lim.enabled,
              onValueChange = { v -> onUpdateLimiter { it.copy(releaseMs = v) } }
            )
          }
        }
      }

      // 3. Gentle Multi-Band Compressor (threshold -18dB, ratio 2:1, attack 10ms, release 200ms, auto makeup)
      RackCard {
        val comp = state.compressor
        ModuleHeader(
          icon = Icons.Rounded.Compress,
          title = "Gentle Compressor (4-Band MBC)",
          subtitle = "Louder, balanced clarity without harsh distortion",
          accent = StudioEmerald,
          checked = comp.enabled,
          onCheckedChange = { enabled -> onUpdateCompressor { it.copy(enabled = enabled) } },
          testTag = "compressor_switch"
        )
        Spacer(Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Auto Makeup Gain",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = FrequencyTables.formatDb(comp.makeupGainDb),
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = if (comp.enabled && comp.autoMakeup) StudioEmerald else TextMuted
            )
            Switch(
              checked = comp.autoMakeup,
              enabled = comp.enabled,
              onCheckedChange = { auto -> onUpdateCompressor { it.copy(autoMakeup = auto) } },
              colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF0B0E12), checkedTrackColor = StudioEmerald)
            )
          }
        }
        ParamSliderRow(
          label = "Threshold",
          valueText = String.format(Locale.US, "%.1f dB", comp.thresholdDb),
          value = comp.thresholdDb,
          range = -36f..-6f,
          accent = StudioEmerald,
          enabled = comp.enabled,
          onValueChange = { v -> onUpdateCompressor { it.copy(thresholdDb = v) } }
        )
        ParamSliderRow(
          label = "Ratio",
          valueText = String.format(Locale.US, "%.1f:1", comp.ratio),
          value = comp.ratio,
          range = 1.2f..6.0f,
          accent = StudioEmerald,
          enabled = comp.enabled,
          onValueChange = { v -> onUpdateCompressor { it.copy(ratio = v) } }
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          Box(Modifier.weight(1f)) {
            ParamSliderRow(
              label = "Attack",
              valueText = "${comp.attackMs.toInt()} ms",
              value = comp.attackMs,
              range = 1f..60f,
              accent = StudioEmerald,
              enabled = comp.enabled,
              onValueChange = { v -> onUpdateCompressor { it.copy(attackMs = v) } }
            )
          }
          Box(Modifier.weight(1f)) {
            ParamSliderRow(
              label = "Release",
              valueText = "${comp.releaseMs.toInt()} ms",
              value = comp.releaseMs,
              range = 40f..500f,
              accent = StudioEmerald,
              enabled = comp.enabled,
              onValueChange = { v -> onUpdateCompressor { it.copy(releaseMs = v) } }
            )
          }
        }
      }

      // 4. High-Pass Filter (28Hz default)
      RackCard {
        val hpf = state.highPass
        ModuleHeader(
          icon = Icons.Rounded.FilterAlt,
          title = "High-Pass Filter (Sub Rumble Cut)",
          subtitle = "Removes inaudible sub-bass that wastes headroom",
          accent = StudioCyan,
          checked = hpf.enabled,
          onCheckedChange = { enabled -> onUpdateHighPass { it.copy(enabled = enabled) } },
          testTag = "hpf_switch"
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf(28f, 32f, 60f, 120f).forEach { hz ->
            FilterChip(
              selected = kotlin.math.abs(hpf.cutoffHz - hz) < 2f,
              onClick = { onUpdateHighPass { it.copy(enabled = true, cutoffHz = hz) } },
              label = { Text("${hz.toInt()}Hz", style = MaterialTheme.typography.labelMedium) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = StudioCyan.copy(alpha = 0.2f),
                selectedLabelColor = StudioCyan
              )
            )
          }
        }
        ParamSliderRow(
          label = "Cutoff Frequency",
          valueText = "${hpf.cutoffHz.toInt()} Hz",
          value = hpf.cutoffHz,
          range = 20f..200f,
          accent = StudioCyan,
          enabled = hpf.enabled,
          onValueChange = { v -> onUpdateHighPass { it.copy(cutoffHz = v) } }
        )
      }

      // 5. Volume-Adaptive Loudness Compensation
      RackCard {
        val loud = state.loudness
        ModuleHeader(
          icon = Icons.Rounded.VolumeUp,
          title = "Loudness Compensation",
          subtitle = "ISO 226 bass & treble contour reacts live to media volume",
          accent = StudioCyan,
          checked = loud.enabled,
          onCheckedChange = { enabled -> onUpdateLoudness { it.copy(enabled = enabled) } },
          testTag = "loudness_switch"
        )
        Spacer(Modifier.height(8.dp))
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("VOLUME", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            Text(
              "${(telemetry.mediaVolumeFraction * 100).toInt()}%",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurface
            )
          }
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("BASS LIFT", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            Text(
              FrequencyTables.formatDb(telemetry.loudnessBassBoostDb),
              style = MaterialTheme.typography.labelMedium,
              color = if (loud.enabled) StudioCyan else TextMuted
            )
          }
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("TREBLE LIFT", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            Text(
              FrequencyTables.formatDb(telemetry.loudnessTrebleBoostDb),
              style = MaterialTheme.typography.labelMedium,
              color = if (loud.enabled) StudioCyan else TextMuted
            )
          }
        }
        Spacer(Modifier.height(4.dp))
        ParamSliderRow(
          label = "Contour Intensity",
          valueText = "${(loud.intensity * 100).toInt()}%",
          value = loud.intensity,
          range = 0.3f..1.5f,
          accent = StudioCyan,
          enabled = loud.enabled,
          onValueChange = { v -> onUpdateLoudness { it.copy(intensity = v) } }
        )
      }

      Spacer(Modifier.height(12.dp))
    }
  }
}

@Composable
private fun ModuleHeader(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  subtitle: String,
  accent: Color,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    Box(
      modifier = Modifier
        .size(38.dp)
        .clip(RoundedCornerShape(10.dp))
        .background(if (checked) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainer),
      contentAlignment = Alignment.Center
    ) {
      Icon(icon, contentDescription = null, tint = if (checked) accent else TextMuted, modifier = Modifier.size(20.dp))
    }
    Column(modifier = Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.titleSmall)
      Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextMuted)
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF0B0E12), checkedTrackColor = accent),
      modifier = Modifier.testTag(testTag)
    )
  }
}

@Composable
private fun ParamSliderRow(
  label: String,
  valueText: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  accent: Color,
  enabled: Boolean,
  onValueChange: (Float) -> Unit
) {
  Column {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
      Text(
        valueText,
        style = MaterialTheme.typography.labelMedium,
        color = if (enabled) accent else TextMuted
      )
    }
    Slider(
      value = value,
      onValueChange = onValueChange,
      valueRange = range,
      enabled = enabled,
      colors = SliderDefaults.colors(
        thumbColor = accent,
        activeTrackColor = accent
      )
    )
  }
}
