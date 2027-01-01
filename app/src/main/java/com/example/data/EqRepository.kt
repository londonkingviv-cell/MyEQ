package com.example.data

import com.example.dsp.AutoEqParser
import com.example.model.BuiltInPresets
import com.example.model.EqPreset
import com.example.model.EqState
import com.example.model.OutputDeviceType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class EqRepository(
  private val presetDao: PresetDao,
  private val preferences: EqPreferences
) {
  val prefs: Flow<EnginePrefs> = preferences.prefs

  val customPresets: Flow<List<EqPreset>> = presetDao.observeCustomPresets().map { entities ->
    entities.mapNotNull { entity ->
      runCatching {
        AutoEqParser.fromJson(entity.jsonPayload).copy(
          id = entity.id,
          name = entity.name,
          description = entity.description,
          isBuiltIn = false,
          createdAtMs = entity.createdAtMs
        )
      }.getOrNull()
    }
  }

  val outputAssignments: Flow<Map<OutputDeviceType, String>> =
    presetDao.observeOutputAssignments().map { rows ->
      val defaults = OutputDeviceType.entries.associateWith { BuiltInPresets.defaultMappingFor(it) }
        .toMutableMap()
      rows.forEach { row ->
        val device = OutputDeviceType.fromId(row.outputTypeId)
        defaults[device] = row.presetId
      }
      defaults
    }

  suspend fun saveCustomPreset(name: String, description: String, state: EqState): EqPreset {
    val preset = EqPreset(
      id = "custom_${UUID.randomUUID()}",
      name = name.trim(),
      description = description.trim().ifBlank {
        "${state.mode.label} • HPF ${if (state.highPass.enabled) "${state.highPass.cutoffHz.toInt()}Hz" else "OFF"}"
      },
      isBuiltIn = false,
      mode = state.mode,
      graphicBandCount = state.graphicBandCount,
      graphicLeftDb = state.graphicLeftDb,
      graphicRightDb = state.graphicRightDb,
      parametricBands = state.parametricBands,
      limiter = state.limiter,
      compressor = state.compressor,
      highPass = state.highPass,
      loudness = state.loudness,
      createdAtMs = System.currentTimeMillis()
    )
    upsertPreset(preset)
    return preset
  }

  suspend fun upsertPreset(preset: EqPreset) {
    val entity = PresetEntity(
      id = preset.id,
      name = preset.name,
      description = preset.description,
      jsonPayload = AutoEqParser.toJson(preset),
      createdAtMs = preset.createdAtMs
    )
    presetDao.upsertPreset(entity)
  }

  suspend fun deleteCustomPreset(presetId: String) {
    presetDao.deletePresetById(presetId)
  }

  suspend fun assignPresetToOutput(output: OutputDeviceType, presetId: String) {
    presetDao.upsertOutputAssignment(OutputAssignmentEntity(output.id, presetId))
  }

  suspend fun saveActiveStateSnapshot(state: EqState) {
    val tempPreset = EqPreset(
      id = state.activePresetId ?: "active",
      name = state.activePresetName,
      mode = state.mode,
      graphicBandCount = state.graphicBandCount,
      graphicLeftDb = state.graphicLeftDb,
      graphicRightDb = state.graphicRightDb,
      parametricBands = state.parametricBands,
      limiter = state.limiter,
      compressor = state.compressor,
      highPass = state.highPass,
      loudness = state.loudness
    )
    preferences.saveLastStateJson(AutoEqParser.toJson(tempPreset))
  }

  suspend fun setAutoSwitchByOutput(enabled: Boolean) = preferences.setAutoSwitchByOutput(enabled)
  suspend fun setLegacySession0Enabled(enabled: Boolean) = preferences.setLegacySession0Enabled(enabled)
  suspend fun setForegroundServiceWanted(wanted: Boolean) = preferences.setForegroundServiceWanted(wanted)
}
