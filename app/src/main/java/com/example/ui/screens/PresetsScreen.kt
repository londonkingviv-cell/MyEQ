package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.example.dsp.AutoEqParser
import com.example.model.BuiltInPresets
import com.example.model.EngineCapabilityStatus
import com.example.model.EqPreset
import com.example.model.OutputDeviceType
import com.example.ui.components.MiniCurvePreview
import com.example.ui.components.RackCard
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioCoral
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.TextMuted

@Composable
fun PresetsScreen(
  activePresetId: String?,
  customPresets: List<EqPreset>,
  outputAssignments: Map<OutputDeviceType, String>,
  status: EngineCapabilityStatus,
  onApplyPreset: (EqPreset) -> Unit,
  onSavePreset: (name: String, description: String) -> Unit,
  onDeletePreset: (String) -> Unit,
  onAssignToOutput: (OutputDeviceType, String) -> Unit,
  onAutoSwitchChanged: (Boolean) -> Unit,
  onApplyAutoEq: (rawText: String, presetName: String) -> Unit,
  onExportPreset: (EqPreset?) -> Unit,
  onImportFile: () -> Unit,
  modifier: Modifier = Modifier
) {
  var showSaveDialog by remember { mutableStateOf(false) }
  var showAutoEqDialog by remember { mutableStateOf(false) }
  val allPresets = remember(customPresets) { BuiltInPresets.all + customPresets }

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
        Text("Presets & Output Profiles", style = MaterialTheme.typography.headlineSmall)
        Text(
          "Auto-switch EQ when output hardware changes, save unlimited profiles, or import AutoEq",
          style = MaterialTheme.typography.bodySmall,
          color = TextMuted
        )
      }

      // Action buttons grid (Save, Import AutoEq, Import File, Export File)
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Button(
            onClick = { showSaveDialog = true },
            colors = ButtonDefaults.buttonColors(containerColor = StudioCyan, contentColor = Color(0xFF0B0E12)),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("save_preset_button")
          ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(6.dp))
            Text(stringResource(R.string.preset_save_custom), maxLines = 1)
          }
          OutlinedButton(
            onClick = { showAutoEqDialog = true },
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("import_autoeq_button")
          ) {
            Icon(Icons.Rounded.Code, contentDescription = null, tint = StudioCyan, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(6.dp))
            Text(stringResource(R.string.preset_import_autoeq), color = StudioCyan, maxLines = 1)
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          OutlinedButton(
            onClick = onImportFile,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("import_file_button")
          ) {
            Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(6.dp))
            Text(stringResource(R.string.preset_import_file), maxLines = 1)
          }
          OutlinedButton(
            onClick = { onExportPreset(null) },
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("export_file_button")
          ) {
            Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(6.dp))
            Text(stringResource(R.string.preset_export_file), maxLines = 1)
          }
        }
      }

      // Per-Output Device Auto-Switch Matrix
      RackCard {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Per-Output Auto-Switch", style = MaterialTheme.typography.titleMedium)
            Text("Automatically applies preset when output changes", style = MaterialTheme.typography.bodySmall, color = TextMuted)
          }
          Switch(
            checked = status.autoSwitchByOutput,
            onCheckedChange = onAutoSwitchChanged,
            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF0B0E12), checkedTrackColor = StudioEmerald)
          )
        }
        Spacer(Modifier.height(10.dp))
        OutputDeviceType.entries.forEachIndexed { idx, device ->
          val assignedId = outputAssignments[device] ?: BuiltInPresets.defaultMappingFor(device)
          val assignedPreset = allPresets.firstOrNull { it.id == assignedId }
          val isConnected = status.detectedOutput == device
          OutputMappingRow(
            device = device,
            isConnected = isConnected,
            assignedPresetName = assignedPreset?.name ?: "Flat Clear Loud",
            allPresets = allPresets,
            onSelectPreset = { onAssignToOutput(device, it.id) }
          )
          if (idx < OutputDeviceType.entries.lastIndex) {
            Spacer(Modifier.height(6.dp))
          }
        }
      }

      // Built-in Studio Presets
      Text(
        "Built-in Studio Presets",
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 4.dp)
      )
      BuiltInPresets.all.forEach { preset ->
        PresetItemCard(
          preset = preset,
          isSelected = preset.id == activePresetId,
          onApply = { onApplyPreset(preset) },
          onExport = { onExportPreset(preset) },
          onDelete = null
        )
      }

      // Custom Saved Presets
      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text("Custom Presets (${customPresets.size})", style = MaterialTheme.typography.titleMedium)
      }
      if (customPresets.isEmpty()) {
        RackCard {
          Text(
            "No custom presets saved yet. Dial your sound, paste an AutoEq profile, or import a preset file.",
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted
          )
        }
      } else {
        customPresets.forEach { preset ->
          PresetItemCard(
            preset = preset,
            isSelected = preset.id == activePresetId,
            onApply = { onApplyPreset(preset) },
            onExport = { onExportPreset(preset) },
            onDelete = { onDeletePreset(preset.id) }
          )
        }
      }

      Spacer(Modifier.height(12.dp))
    }
  }

  if (showSaveDialog) {
    SavePresetDialog(
      onDismiss = { showSaveDialog = false },
      onSave = { name, desc ->
        onSavePreset(name, desc)
        showSaveDialog = false
      }
    )
  }

  if (showAutoEqDialog) {
    AutoEqImportDialog(
      onDismiss = { showAutoEqDialog = false },
      onApply = { name, text ->
        onApplyAutoEq(text, name)
        showAutoEqDialog = false
      }
    )
  }
}

@Composable
private fun OutputMappingRow(
  device: OutputDeviceType,
  isConnected: Boolean,
  assignedPresetName: String,
  allPresets: List<EqPreset>,
  onSelectPreset: (EqPreset) -> Unit
) {
  var expanded by remember { mutableStateOf(false) }
  val icon = when (device) {
    OutputDeviceType.SPEAKER -> Icons.Rounded.Speaker
    OutputDeviceType.WIRED -> Icons.Rounded.Headphones
    OutputDeviceType.BLUETOOTH -> Icons.Rounded.BluetoothAudio
    OutputDeviceType.USB_DAC -> Icons.Rounded.Usb
  }

  Box {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 52.dp)
        .clip(RoundedCornerShape(10.dp))
        .background(if (isConnected) StudioCyan.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceContainer)
        .border(
          1.dp,
          if (isConnected) StudioCyan.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant,
          RoundedCornerShape(10.dp)
        )
        .clickable { expanded = true }
        .padding(horizontal = 12.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Icon(icon, contentDescription = null, tint = if (isConnected) StudioCyan else TextMuted, modifier = Modifier.size(18.dp))
      Column(modifier = Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(device.label, style = MaterialTheme.typography.titleSmall)
          if (isConnected) {
            Text(
              "ACTIVE",
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
              color = StudioEmerald
            )
          }
        }
        Text(assignedPresetName, style = MaterialTheme.typography.bodySmall, color = StudioCyan, maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
      Text("CHANGE", style = MaterialTheme.typography.labelSmall, color = TextMuted)
    }

    DropdownMenu(
      expanded = expanded,
      onDismissRequest = { expanded = false }
    ) {
      allPresets.forEach { preset ->
        DropdownMenuItem(
          text = { Text(preset.name) },
          onClick = {
            expanded = false
            onSelectPreset(preset)
          }
        )
      }
    }
  }
}

@Composable
private fun PresetItemCard(
  preset: EqPreset,
  isSelected: Boolean,
  onApply: () -> Unit,
  onExport: () -> Unit,
  onDelete: (() -> Unit)?
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(14.dp))
      .background(if (isSelected) StudioCyan.copy(alpha = 0.1f) else MaterialTheme.colorScheme.surface)
      .border(
        1.dp,
        if (isSelected) StudioCyan.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outline,
        RoundedCornerShape(14.dp)
      )
      .clickable { onApply() }
      .padding(horizontal = 12.dp, vertical = 12.dp)
      .testTag("preset_card_${preset.id}"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    MiniCurvePreview(preset = preset, isSelected = isSelected)
    Column(modifier = Modifier.weight(1f)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = preset.name,
          style = MaterialTheme.typography.titleSmall,
          color = if (isSelected) StudioCyan else MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        if (isSelected) {
          Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = StudioCyan, modifier = Modifier.size(14.dp))
        }
      }
      if (preset.description.isNotBlank()) {
        Text(
          text = preset.description,
          style = MaterialTheme.typography.bodySmall,
          color = TextMuted,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis
        )
      }
      Spacer(Modifier.height(4.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (preset.highPass.enabled) MiniTag("HPF ${preset.highPass.cutoffHz.toInt()}Hz", StudioCyan)
        if (preset.compressor.enabled) MiniTag("COMP ${String.format(java.util.Locale.US, "%.0f", preset.compressor.ratio)}:1", StudioEmerald)
        if (preset.limiter.enabled) MiniTag("LIM", StudioAmber)
      }
    }
    Column {
      IconButton(onClick = onExport) {
        Icon(
          Icons.Rounded.FileDownload,
          contentDescription = stringResource(R.string.cd_export_preset),
          tint = TextMuted,
          modifier = Modifier.size(18.dp)
        )
      }
      if (onDelete != null) {
        IconButton(onClick = onDelete) {
          Icon(
            Icons.Rounded.DeleteOutline,
            contentDescription = stringResource(R.string.cd_delete_preset),
            tint = StudioCoral,
            modifier = Modifier.size(18.dp)
          )
        }
      }
    }
  }
}

@Composable
private fun MiniTag(label: String, color: Color) {
  Box(
    modifier = Modifier
      .clip(RoundedCornerShape(5.dp))
      .background(color.copy(alpha = 0.14f))
      .padding(horizontal = 5.dp, vertical = 2.dp)
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
      color = color
    )
  }
}

@Composable
private fun SavePresetDialog(
  onDismiss: () -> Unit,
  onSave: (String, String) -> Unit
) {
  var name by remember { mutableStateOf("") }
  var description by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Save Custom Preset") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Preset Name") },
          placeholder = { Text("e.g. Sony XM5 Travel") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("save_preset_name_input")
        )
        OutlinedTextField(
          value = description,
          onValueChange = { description = it },
          label = { Text("Notes (optional)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSave(name, description) },
        enabled = name.isNotBlank()
      ) {
        Text(stringResource(R.string.action_save))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel))
      }
    }
  )
}

@Composable
private fun AutoEqImportDialog(
  onDismiss: () -> Unit,
  onApply: (String, String) -> Unit
) {
  var name by remember { mutableStateOf("AutoEq Profile") }
  var rawText by remember { mutableStateOf("") }
  val preview = remember(rawText) { AutoEqParser.parseAutoEqText(rawText) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Import AutoEq Parametric") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          "Paste Equalizer APO / AutoEq lines (Preamp & Filter lines with Fc, Gain, Q).",
          style = MaterialTheme.typography.bodySmall,
          color = TextMuted
        )
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Profile Name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
          value = rawText,
          onValueChange = { rawText = it },
          label = { Text("AutoEq Text") },
          placeholder = {
            Text(
              "Preamp: -4.2 dB\nFilter 1: ON LSC Fc 105 Hz Gain 3.8 dB Q 0.70\nFilter 2: ON PK Fc 250 Hz Gain -2.0 dB Q 1.20"
            )
          },
          minLines = 5,
          maxLines = 8,
          modifier = Modifier.fillMaxWidth().testTag("autoeq_text_input")
        )
        if (rawText.isNotBlank()) {
          Text(
            text = if (preview.bands.isNotEmpty()) {
              "Detected ${preview.bands.size} valid filter(s). Live auto-preamp will protect against clipping."
            } else {
              "No valid Filter lines detected yet."
            },
            style = MaterialTheme.typography.labelSmall,
            color = if (preview.bands.isNotEmpty()) StudioEmerald else StudioAmber
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onApply(name, rawText) },
        enabled = preview.bands.isNotEmpty(),
        modifier = Modifier.testTag("autoeq_apply_button")
      ) {
        Text(stringResource(R.string.action_apply))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel))
      }
    }
  )
}
