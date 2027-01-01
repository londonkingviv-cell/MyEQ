package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.dsp.BiquadMath
import com.example.model.ActiveEngineType
import com.example.model.ChannelMode
import com.example.model.EngineCapabilityStatus
import com.example.model.EqMode
import com.example.model.EqState
import com.example.model.FilterType
import com.example.model.FrequencyTables
import com.example.model.GraphicBandCount
import com.example.model.OutputDeviceType
import com.example.model.ParametricBand
import com.example.model.PreampTelemetry
import com.example.ui.components.GraphicEqFaders
import com.example.ui.components.HoldAbCompareButton
import com.example.ui.components.NumericStepperRow
import com.example.ui.components.RackCard
import com.example.ui.components.ResponseCurveGraph
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioCoral
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.TextMuted
import java.util.Locale

@Composable
fun EqScreen(
  state: EqState,
  telemetry: PreampTelemetry,
  status: EngineCapabilityStatus,
  selectedBandId: Int?,
  onTogglePower: () -> Unit,
  onAbBypassChanged: (Boolean) -> Unit,
  onModeChanged: (EqMode) -> Unit,
  onGraphicBandCountChanged: (GraphicBandCount) -> Unit,
  onChannelModeChanged: (ChannelMode) -> Unit,
  onGraphicBandChange: (Int, Float) -> Unit,
  onResetGraphic: () -> Unit,
  onSelectBand: (Int) -> Unit,
  onDragBand: (Int, Float, Float) -> Unit,
  onUpdateBand: (Int, (ParametricBand) -> ParametricBand) -> Unit,
  onAddBand: () -> Unit,
  onRemoveBand: () -> Unit,
  onResetParametric: () -> Unit,
  onOpenPresetsTab: () -> Unit,
  onOpenEngineTab: () -> Unit,
  modifier: Modifier = Modifier
) {
  val scrollState = rememberScrollState()

  Column(
    modifier = modifier
      .fillMaxSize()
      .verticalScroll(scrollState)
      .padding(horizontal = 16.dp, vertical = 12.dp),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Column(
      modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      // Top studio control bar
      EqTopHeader(
        state = state,
        status = status,
        onTogglePower = onTogglePower,
        onAbBypassChanged = onAbBypassChanged,
        onOpenPresetsTab = onOpenPresetsTab,
        onOpenEngineTab = onOpenEngineTab
      )

      // Honest fallback warning banner when DynamicsProcessing is unavailable
      if (status.warningMessage != null && status.activeEngine == ActiveEngineType.LEGACY_FALLBACK) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(StudioAmber.copy(alpha = 0.14f))
            .border(1.dp, StudioAmber.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            .clickable { onOpenEngineTab() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = StudioAmber, modifier = Modifier.size(18.dp))
          Text(
            text = status.warningMessage,
            style = MaterialTheme.typography.bodySmall,
            color = StudioAmber,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
          )
        }
      }

      // Live response curve graph (combined with auto preamp)
      ResponseCurveGraph(
        state = state,
        telemetry = telemetry,
        selectedBandId = selectedBandId,
        onSelectBand = onSelectBand,
        onDragBand = onDragBand
      )

      // Live anti-clipping preamp & dynamics telemetry strip
      TelemetryReadoutStrip(state = state, telemetry = telemetry)

      // Mode switcher: Parametric | Graphic
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(12.dp))
          .background(MaterialTheme.colorScheme.surface)
          .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
          .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        EqMode.entries.forEach { mode ->
          val selected = state.mode == mode
          Box(
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 44.dp)
              .clip(RoundedCornerShape(9.dp))
              .background(if (selected) StudioCyan.copy(alpha = 0.18f) else Color.Transparent)
              .border(
                1.dp,
                if (selected) StudioCyan.copy(alpha = 0.6f) else Color.Transparent,
                RoundedCornerShape(9.dp)
              )
              .clickable { onModeChanged(mode) }
              .testTag("mode_${mode.name.lowercase()}"),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = "${mode.label} EQ",
              style = MaterialTheme.typography.labelLarge,
              color = if (selected) StudioCyan else MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }

      if (state.mode == EqMode.PARAMETRIC) {
        ParametricInspectorPanel(
          bands = state.parametricBands,
          selectedBandId = selectedBandId,
          onSelectBand = onSelectBand,
          onUpdateBand = onUpdateBand,
          onAddBand = onAddBand,
          onRemoveBand = onRemoveBand,
          onResetFlat = onResetParametric
        )
      } else {
        // Graphic controls row: 10 / 16 / 32 bands + Linked / L / R
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GraphicBandCount.entries.forEach { count ->
              FilterChip(
                selected = state.graphicBandCount == count,
                onClick = { onGraphicBandCountChanged(count) },
                label = {
                  Text("${count.label}B", style = MaterialTheme.typography.labelMedium)
                },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = StudioCyan.copy(alpha = 0.2f),
                  selectedLabelColor = StudioCyan
                ),
                modifier = Modifier.testTag("graphic_count_${count.count}")
              )
            }
          }
          IconButton(onClick = onResetGraphic) {
            Icon(Icons.Rounded.Refresh, contentDescription = "Reset Graphic EQ to flat", tint = TextMuted)
          }
        }

        // Channel mode chips
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          ChannelMode.entries.forEach { ch ->
            val selected = state.channelMode == ch
            val accent = if (ch == ChannelMode.RIGHT) StudioAmber else StudioCyan
            FilterChip(
              selected = selected,
              onClick = { onChannelModeChanged(ch) },
              label = { Text(ch.label, style = MaterialTheme.typography.labelMedium) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = accent.copy(alpha = 0.2f),
                selectedLabelColor = accent
              ),
              modifier = Modifier.weight(1f).testTag("channel_${ch.name.lowercase()}")
            )
          }
        }

        GraphicEqFaders(
          bandCount = state.graphicBandCount,
          channelMode = state.channelMode,
          leftGainsDb = state.graphicLeftDb,
          rightGainsDb = state.graphicRightDb,
          onBandChange = onGraphicBandChange
        )
      }

      Spacer(Modifier.height(12.dp))
    }
  }
}

@Composable
private fun EqTopHeader(
  state: EqState,
  status: EngineCapabilityStatus,
  onTogglePower: () -> Unit,
  onAbBypassChanged: (Boolean) -> Unit,
  onOpenPresetsTab: () -> Unit,
  onOpenEngineTab: () -> Unit
) {
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground
          )
          // Active engine status pill
          val engineDotColor = when (status.activeEngine) {
            ActiveEngineType.DYNAMICS_PROCESSING -> StudioEmerald
            ActiveEngineType.LEGACY_FALLBACK -> StudioAmber
            ActiveEngineType.STANDBY -> TextMuted
          }
          Row(
            modifier = Modifier
              .clip(RoundedCornerShape(6.dp))
              .background(engineDotColor.copy(alpha = 0.14f))
              .clickable { onOpenEngineTab() }
              .padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(engineDotColor))
            Text(
              text = when (status.activeEngine) {
                ActiveEngineType.DYNAMICS_PROCESSING -> "DP"
                ActiveEngineType.LEGACY_FALLBACK -> "LEGACY"
                ActiveEngineType.STANDBY -> "STANDBY"
              },
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = engineDotColor
            )
          }
        }
        Text(
          text = state.activePresetName,
          style = MaterialTheme.typography.bodySmall,
          color = StudioCyan,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.clickable { onOpenPresetsTab() }
        )
      }

      HoldAbCompareButton(
        isBypassing = state.abBypassActive,
        onPressChanged = onAbBypassChanged
      )

      IconButton(
        onClick = onTogglePower,
        modifier = Modifier
          .clip(RoundedCornerShape(12.dp))
          .background(
            if (state.masterEnabled) StudioCyan.copy(alpha = 0.18f)
            else MaterialTheme.colorScheme.surfaceContainerHigh
          )
          .border(
            1.dp,
            if (state.masterEnabled) StudioCyan else MaterialTheme.colorScheme.outline,
            RoundedCornerShape(12.dp)
          )
          .testTag("master_power_button")
      ) {
        Icon(
          imageVector = Icons.Rounded.PowerSettingsNew,
          contentDescription = stringResource(R.string.cd_power_toggle),
          tint = if (state.masterEnabled) StudioCyan else TextMuted,
          modifier = Modifier.size(22.dp)
        )
      }
    }

    // Output route pill bar
    val deviceIcon = when (status.detectedOutput) {
      OutputDeviceType.SPEAKER -> Icons.Rounded.Speaker
      OutputDeviceType.WIRED -> Icons.Rounded.Headphones
      OutputDeviceType.BLUETOOTH -> Icons.Rounded.BluetoothAudio
      OutputDeviceType.USB_DAC -> Icons.Rounded.Usb
    }
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(10.dp))
        .background(MaterialTheme.colorScheme.surface)
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
        .clickable { onOpenPresetsTab() }
        .padding(horizontal = 12.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Icon(deviceIcon, contentDescription = stringResource(R.string.cd_output_device), tint = StudioCyan, modifier = Modifier.size(16.dp))
      Text(
        text = "${status.detectedOutput.label}: ${status.detectedDeviceName}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f)
      )
      Text(
        text = if (status.autoSwitchByOutput) "AUTO" else "MANUAL",
        style = MaterialTheme.typography.labelSmall,
        color = if (status.autoSwitchByOutput) StudioEmerald else TextMuted
      )
    }
  }
}

@Composable
private fun TelemetryReadoutStrip(
  state: EqState,
  telemetry: PreampTelemetry
) {
  val isBypassed = !state.masterEnabled || state.abBypassActive
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    val preampText = if (isBypassed) "0.0 dB" else {
      val showSplit = state.mode == EqMode.GRAPHIC && kotlin.math.abs(telemetry.leftPreampDb - telemetry.rightPreampDb) > 0.1f
      if (showSplit) String.format(Locale.US, "L%.1f/R%.1f", telemetry.leftPreampDb, telemetry.rightPreampDb)
      else FrequencyTables.formatDb(telemetry.effectivePreampDb)
    }
    TelemetryChip(
      label = "AUTO PREAMP",
      value = preampText,
      accent = if (telemetry.effectivePreampDb < -0.1f && !isBypassed) StudioAmber else StudioCyan,
      modifier = Modifier.weight(1.35f)
    )
    TelemetryChip(
      label = "LIMITER",
      value = if (state.limiter.enabled) "${String.format(Locale.US, "%.1f", state.limiter.ceilingDb)} dB" else "OFF",
      accent = if (state.limiter.enabled) StudioAmber else TextMuted,
      modifier = Modifier.weight(1f)
    )
    TelemetryChip(
      label = "COMP",
      value = if (state.compressor.enabled) "${String.format(Locale.US, "%.0f", state.compressor.ratio)}:1" else "OFF",
      accent = if (state.compressor.enabled) StudioEmerald else TextMuted,
      modifier = Modifier.weight(0.9f)
    )
    TelemetryChip(
      label = "HPF",
      value = if (state.highPass.enabled) "${state.highPass.cutoffHz.toInt()} Hz" else "OFF",
      accent = if (state.highPass.enabled) StudioCyan else TextMuted,
      modifier = Modifier.weight(0.9f)
    )
  }
}

@Composable
private fun TelemetryChip(
  label: String,
  value: String,
  accent: Color,
  modifier: Modifier = Modifier
) {
  Column(
    modifier = modifier
      .clip(RoundedCornerShape(10.dp))
      .background(MaterialTheme.colorScheme.surface)
      .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
      .padding(horizontal = 8.dp, vertical = 7.dp),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
      color = TextMuted,
      maxLines = 1
    )
    Text(
      text = value,
      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
      color = accent,
      maxLines = 1
    )
  }
}

@Composable
private fun ParametricInspectorPanel(
  bands: List<ParametricBand>,
  selectedBandId: Int?,
  onSelectBand: (Int) -> Unit,
  onUpdateBand: (Int, (ParametricBand) -> ParametricBand) -> Unit,
  onAddBand: () -> Unit,
  onRemoveBand: () -> Unit,
  onResetFlat: () -> Unit
) {
  val selectedBand = bands.firstOrNull { it.id == selectedBandId } ?: bands.firstOrNull() ?: return
  val isGainFilter = selectedBand.type == FilterType.BELL ||
    selectedBand.type == FilterType.LOW_SHELF ||
    selectedBand.type == FilterType.HIGH_SHELF

  RackCard {
    // Band selector pill strip
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Row(
        modifier = Modifier
          .weight(1f)
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        bands.forEach { band ->
          val active = band.id == selectedBand.id
          Column(
            modifier = Modifier
              .widthIn(min = 52.dp)
              .heightIn(min = 48.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(
                when {
                  active -> StudioCyan.copy(alpha = 0.2f)
                  band.enabled -> MaterialTheme.colorScheme.surfaceContainer
                  else -> MaterialTheme.colorScheme.surfaceContainerLowest
                }
              )
              .border(
                1.dp,
                when {
                  active -> StudioCyan
                  band.enabled -> MaterialTheme.colorScheme.outline
                  else -> MaterialTheme.colorScheme.outlineVariant
                },
                RoundedCornerShape(10.dp)
              )
              .clickable { onSelectBand(band.id) }
              .padding(horizontal = 8.dp, vertical = 6.dp)
              .testTag("param_band_chip_${band.id}"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
          ) {
            Text(
              text = "B${band.id} ${band.type.shortCode}",
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
              color = if (active) StudioCyan else if (band.enabled) MaterialTheme.colorScheme.onSurface else TextMuted
            )
            Text(
              text = FrequencyTables.formatHz(band.frequencyHz),
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
              color = if (band.enabled) MaterialTheme.colorScheme.onSurfaceVariant else TextMuted
            )
          }
        }
      }
      IconButton(onClick = onAddBand) {
        Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.action_add_band), tint = StudioCyan)
      }
    }

    Spacer(Modifier.height(12.dp))

    // Selected band header + Enable switch + Delete
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Band ${selectedBand.id}",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface
        )
        Switch(
          checked = selectedBand.enabled,
          onCheckedChange = { enabled -> onUpdateBand(selectedBand.id) { it.copy(enabled = enabled) } },
          colors = SwitchDefaults.colors(
            checkedThumbColor = Color(0xFF0B0E12),
            checkedTrackColor = StudioCyan
          )
        )
      }
      Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = onResetFlat) {
          Text("Flat", color = TextMuted)
        }
        IconButton(onClick = onRemoveBand, enabled = bands.size > 1) {
          Icon(
            Icons.Rounded.DeleteOutline,
            contentDescription = stringResource(R.string.action_remove_band),
            tint = if (bands.size > 1) StudioCoral else TextMuted.copy(alpha = 0.4f)
          )
        }
      }
    }

    // Filter Type chips (Bell, Low Shelf, High Shelf, High Pass, Low Pass, Notch)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      FilterType.entries.forEach { ft ->
        FilterChip(
          selected = selectedBand.type == ft,
          onClick = { onUpdateBand(selectedBand.id) { it.copy(type = ft) } },
          label = { Text(ft.label, style = MaterialTheme.typography.labelMedium) },
          colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = StudioCyan.copy(alpha = 0.2f),
            selectedLabelColor = StudioCyan
          ),
          modifier = Modifier.testTag("filter_type_${ft.name.lowercase()}")
        )
      }
    }

    Spacer(Modifier.height(10.dp))

    // Frequency (log slider 20Hz - 20kHz)
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text("FREQUENCY", style = MaterialTheme.typography.labelSmall, color = TextMuted)
      Text(
        text = FrequencyTables.formatHzFull(selectedBand.frequencyHz),
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        color = StudioCyan
      )
    }
    Slider(
      value = BiquadMath.freqToNormalized(selectedBand.frequencyHz),
      onValueChange = { norm ->
        onUpdateBand(selectedBand.id) { it.copy(frequencyHz = BiquadMath.normalizedToFreq(norm)) }
      },
      colors = SliderDefaults.colors(
        thumbColor = StudioCyan,
        activeTrackColor = StudioCyan
      ),
      modifier = Modifier.testTag("param_freq_slider")
    )

    // Gain (-12 to +12 dB) — disabled for HP/LP/Notch
    if (isGainFilter) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text("GAIN", style = MaterialTheme.typography.labelSmall, color = TextMuted)
        Text(
          text = FrequencyTables.formatDb(selectedBand.gainDb),
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
          color = if (selectedBand.gainDb > 0.05f) StudioCyan else if (selectedBand.gainDb < -0.05f) StudioAmber else MaterialTheme.colorScheme.onSurface
        )
      }
      Slider(
        value = selectedBand.gainDb,
        onValueChange = { g ->
          onUpdateBand(selectedBand.id) { it.copy(gainDb = g.coerceIn(-12f, 12f)) }
        },
        valueRange = -12f..12f,
        colors = SliderDefaults.colors(
          thumbColor = StudioCyan,
          activeTrackColor = StudioCyan
        ),
        modifier = Modifier.testTag("param_gain_slider")
      )
    }

    // Q Factor (0.3 - 10.0) with stepper precision
    Spacer(Modifier.height(4.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Column(modifier = Modifier.weight(1.3f)) {
        Text("Q FACTOR (0.3 – 10.0)", style = MaterialTheme.typography.labelSmall, color = TextMuted)
        Slider(
          value = selectedBand.q,
          onValueChange = { q ->
            onUpdateBand(selectedBand.id) { it.copy(q = q.coerceIn(0.3f, 10.0f)) }
          },
          valueRange = 0.3f..10.0f,
          colors = SliderDefaults.colors(
            thumbColor = StudioCyan,
            activeTrackColor = StudioCyan
          ),
          modifier = Modifier.testTag("param_q_slider")
        )
      }
      NumericStepperRow(
        label = "Q",
        valueText = String.format(Locale.US, "%.2f", selectedBand.q),
        onDecrement = {
          onUpdateBand(selectedBand.id) { it.copy(q = (it.q - 0.1f).coerceIn(0.3f, 10.0f)) }
        },
        onIncrement = {
          onUpdateBand(selectedBand.id) { it.copy(q = (it.q + 0.1f).coerceIn(0.3f, 10.0f)) }
        },
        modifier = Modifier.weight(1f)
      )
    }
  }
}
