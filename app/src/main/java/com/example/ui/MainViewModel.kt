package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.MyEqApplication
import com.example.audio.EqualizerService
import com.example.dsp.AutoEqParser
import com.example.dsp.BiquadMath
import com.example.model.BuiltInPresets
import com.example.model.ChannelMode
import com.example.model.CompressorSettings
import com.example.model.EqMode
import com.example.model.EqPreset
import com.example.model.EqState
import com.example.model.FilterType
import com.example.model.GraphicBandCount
import com.example.model.HighPassSettings
import com.example.model.LimiterSettings
import com.example.model.LoudnessSettings
import com.example.model.OutputDeviceType
import com.example.model.ParametricBand
import com.example.model.PreampTelemetry
import com.example.model.EngineCapabilityStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader

enum class AppTab { EQ, DYNAMICS, PRESETS, ENGINE }

@OptIn(FlowPreview::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {

  private val app = application as MyEqApplication
  private val repository = app.repository
  private val engine = app.engineController

  val eqState: StateFlow<EqState> = engine.eqState
  val telemetry: StateFlow<PreampTelemetry> = engine.telemetry
  val engineStatus: StateFlow<EngineCapabilityStatus> = engine.status

  val customPresets: StateFlow<List<EqPreset>> = repository.customPresets
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val outputAssignments: StateFlow<Map<OutputDeviceType, String>> = repository.outputAssignments
    .stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000),
      OutputDeviceType.entries.associateWith { BuiltInPresets.defaultMappingFor(it) }
    )

  private val _currentTab = MutableStateFlow(AppTab.EQ)
  val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

  private val _selectedBandId = MutableStateFlow<Int?>(1)
  val selectedBandId: StateFlow<Int?> = _selectedBandId.asStateFlow()

  private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
  val events: SharedFlow<String> = _events.asSharedFlow()

  private var presetToExport: EqPreset? = null

  init {
    // Restore persisted prefs & last EQ snapshot once at startup.
    viewModelScope.launch {
      val prefs = repository.prefs.first()
      engine.setAutoSwitchByOutput(prefs.autoSwitchByOutput)
      if (prefs.legacySession0Enabled) {
        engine.setLegacySession0Enabled(true)
      }
      prefs.lastStateJson?.let { json ->
        runCatching { AutoEqParser.fromJson(json) }.getOrNull()?.let { saved ->
          engine.setEqState(
            EqState(
              masterEnabled = true,
              mode = saved.mode,
              graphicBandCount = saved.graphicBandCount,
              graphicLeftDb = saved.graphicLeftDb,
              graphicRightDb = saved.graphicRightDb,
              parametricBands = saved.parametricBands.ifEmpty { BuiltInPresets.flatClearLoud.parametricBands },
              limiter = saved.limiter,
              compressor = saved.compressor,
              highPass = saved.highPass,
              loudness = saved.loudness,
              activePresetId = saved.id,
              activePresetName = saved.name
            )
          )
          _selectedBandId.value = saved.parametricBands.firstOrNull()?.id
        }
      }
    }

    // Listen for physical output device changes and auto-switch preset.
    engine.setOutputAutoSwitchListener { device ->
      viewModelScope.launch {
        val map = outputAssignments.value
        val presetId = map[device] ?: BuiltInPresets.defaultMappingFor(device)
        val preset = findPresetById(presetId)
        if (preset != null) {
          applyPreset(preset)
          _events.tryEmit("Output switched to ${device.label} → ${preset.name}")
        }
      }
    }

    // Debounced auto-save of live EQ state snapshot.
    viewModelScope.launch {
      eqState.debounce(600).collect { state ->
        if (!state.abBypassActive) {
          repository.saveActiveStateSnapshot(state)
        }
      }
    }
  }

  fun selectTab(tab: AppTab) {
    _currentTab.value = tab
  }

  fun toggleMasterPower() {
    engine.updateEqState { it.copy(masterEnabled = !it.masterEnabled) }
  }

  fun setAbBypass(active: Boolean) {
    engine.updateEqState { it.copy(abBypassActive = active) }
  }

  fun setEqMode(mode: EqMode) {
    engine.updateEqState { it.copy(mode = mode) }
  }

  fun setGraphicBandCount(count: GraphicBandCount) {
    engine.updateEqState { it.copy(graphicBandCount = count) }
  }

  fun setChannelMode(mode: ChannelMode) {
    engine.updateEqState { it.copy(channelMode = mode) }
  }

  fun updateGraphicBand(index: Int, gainDb: Float) {
    val clamped = gainDb.coerceIn(-12f, 12f)
    engine.updateEqState { state ->
      val left = state.graphicLeftDb.toMutableList()
      val right = state.graphicRightDb.toMutableList()
      if (index !in left.indices) return@updateEqState state
      when (state.channelMode) {
        ChannelMode.LINKED -> {
          left[index] = clamped
          right[index] = clamped
        }
        ChannelMode.LEFT -> left[index] = clamped
        ChannelMode.RIGHT -> right[index] = clamped
      }
      state.copy(
        graphicLeftDb = left,
        graphicRightDb = right,
        activePresetId = null,
        activePresetName = "Custom"
      )
    }
  }

  fun resetGraphicFlat() {
    engine.updateEqState {
      it.copy(
        graphicLeftDb = List(32) { 0f },
        graphicRightDb = List(32) { 0f },
        activePresetId = null,
        activePresetName = "Flat"
      )
    }
    _events.tryEmit("Graphic EQ reset to flat 0.0 dB")
  }

  fun selectParametricBand(bandId: Int) {
    _selectedBandId.value = bandId
  }

  fun updateParametricBand(bandId: Int, transform: (ParametricBand) -> ParametricBand) {
    engine.updateEqState { state ->
      val updated = state.parametricBands.map { if (it.id == bandId) transform(it) else it }
      state.copy(
        parametricBands = updated,
        activePresetId = null,
        activePresetName = "Custom"
      )
    }
  }

  fun dragParametricBand(bandId: Int, freqHz: Float, gainDb: Float) {
    updateParametricBand(bandId) { band ->
      val lockedGain = band.type == FilterType.HIGH_PASS ||
        band.type == FilterType.LOW_PASS ||
        band.type == FilterType.NOTCH
      band.copy(
        frequencyHz = freqHz.coerceIn(20f, 20000f),
        gainDb = if (lockedGain) 0f else gainDb.coerceIn(-12f, 12f),
        enabled = true
      )
    }
  }

  fun addParametricBand() {
    val state = eqState.value
    if (state.parametricBands.size >= 16) {
      _events.tryEmit("Maximum 16 parametric bands reached")
      return
    }
    val nextId = (state.parametricBands.maxOfOrNull { it.id } ?: 0) + 1
    val newBand = ParametricBand(
      id = nextId,
      frequencyHz = 1500f,
      gainDb = 0f,
      q = 1.0f,
      type = FilterType.BELL,
      enabled = true
    )
    engine.updateEqState {
      it.copy(
        parametricBands = it.parametricBands + newBand,
        activePresetId = null,
        activePresetName = "Custom"
      )
    }
    _selectedBandId.value = nextId
  }

  fun removeSelectedParametricBand() {
    val state = eqState.value
    if (state.parametricBands.size <= 1) return
    val id = _selectedBandId.value ?: return
    val remaining = state.parametricBands.filterNot { it.id == id }
    engine.updateEqState {
      it.copy(
        parametricBands = remaining,
        activePresetId = null,
        activePresetName = "Custom"
      )
    }
    _selectedBandId.value = remaining.firstOrNull()?.id
  }

  fun resetParametricFlat() {
    engine.updateEqState { state ->
      state.copy(
        parametricBands = state.parametricBands.map { it.copy(gainDb = 0f, enabled = true) },
        activePresetId = null,
        activePresetName = "Flat"
      )
    }
  }

  fun updateLimiter(transform: (LimiterSettings) -> LimiterSettings) {
    engine.updateEqState { it.copy(limiter = transform(it.limiter)) }
  }

  fun updateCompressor(transform: (CompressorSettings) -> CompressorSettings) {
    engine.updateEqState { it.copy(compressor = transform(it.compressor)) }
  }

  fun updateHighPass(transform: (HighPassSettings) -> HighPassSettings) {
    engine.updateEqState { it.copy(highPass = transform(it.highPass)) }
  }

  fun updateLoudness(transform: (LoudnessSettings) -> LoudnessSettings) {
    engine.updateEqState { it.copy(loudness = transform(it.loudness)) }
  }

  fun applyPreset(preset: EqPreset) {
    engine.updateEqState { state ->
      state.copy(
        masterEnabled = true,
        abBypassActive = false,
        mode = preset.mode,
        graphicBandCount = preset.graphicBandCount,
        graphicLeftDb = preset.graphicLeftDb.ifEmpty { List(32) { 0f } },
        graphicRightDb = preset.graphicRightDb.ifEmpty { List(32) { 0f } },
        parametricBands = preset.parametricBands.ifEmpty { state.parametricBands },
        limiter = preset.limiter,
        compressor = preset.compressor,
        highPass = preset.highPass,
        loudness = preset.loudness,
        activePresetId = preset.id,
        activePresetName = preset.name
      )
    }
    _selectedBandId.value = preset.parametricBands.firstOrNull()?.id
  }

  fun saveCurrentAsPreset(name: String, description: String) {
    if (name.isBlank()) {
      _events.tryEmit("Please enter a preset name")
      return
    }
    viewModelScope.launch {
      val saved = repository.saveCustomPreset(name, description, eqState.value)
      engine.updateEqState { it.copy(activePresetId = saved.id, activePresetName = saved.name) }
      _events.tryEmit("Saved preset '${saved.name}'")
    }
  }

  fun deletePreset(presetId: String) {
    viewModelScope.launch {
      repository.deleteCustomPreset(presetId)
      _events.tryEmit("Deleted custom preset")
    }
  }

  fun assignPresetToOutput(output: OutputDeviceType, presetId: String) {
    viewModelScope.launch {
      repository.assignPresetToOutput(output, presetId)
      val name = findPresetById(presetId)?.name ?: "Preset"
      _events.tryEmit("${output.label} assigned to '$name'")
    }
  }

  fun applyAutoEqText(rawText: String, presetName: String) {
    val parsed = AutoEqParser.parseAutoEqText(rawText)
    if (parsed.bands.isEmpty()) {
      _events.tryEmit("No valid AutoEq filter lines found")
      return
    }
    val safeName = presetName.trim().ifBlank { "AutoEq Import" }
    engine.updateEqState { state ->
      state.copy(
        masterEnabled = true,
        mode = EqMode.PARAMETRIC,
        parametricBands = parsed.bands,
        activePresetId = null,
        activePresetName = safeName
      )
    }
    _selectedBandId.value = parsed.bands.firstOrNull()?.id
    viewModelScope.launch {
      repository.saveCustomPreset(
        name = safeName,
        description = "AutoEq (${parsed.bands.size} filters)",
        state = eqState.value
      )
    }
    _events.tryEmit("Applied ${parsed.bands.size} AutoEq filters with live auto-preamp")
    _currentTab.value = AppTab.EQ
  }

  fun prepareExport(preset: EqPreset? = null): String {
    val target = preset ?: buildCurrentPresetSnapshot()
    presetToExport = target
    val sanitized = target.name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "myeq_preset" }
    return "$sanitized.json"
  }

  fun writeExportToUri(context: Context, uri: Uri) {
    val target = presetToExport ?: buildCurrentPresetSnapshot()
    viewModelScope.launch(Dispatchers.IO) {
      val result = runCatching {
        val json = AutoEqParser.toJson(target)
        context.contentResolver.openOutputStream(uri)?.use { stream ->
          stream.write(json.toByteArray(Charsets.UTF_8))
        } ?: error("Cannot open destination stream")
      }
      withContext(Dispatchers.Main) {
        if (result.isSuccess) {
          _events.tryEmit("Exported '${target.name}'")
        } else {
          _events.tryEmit("Export failed: ${result.exceptionOrNull()?.message}")
        }
      }
    }
  }

  fun importFromUri(context: Context, uri: Uri) {
    viewModelScope.launch(Dispatchers.IO) {
      val result = runCatching {
        val text = context.contentResolver.openInputStream(uri)?.use { stream ->
          BufferedReader(InputStreamReader(stream)).readText()
        } ?: error("Cannot read selected file")
        AutoEqParser.importAny(text).getOrThrow()
      }
      withContext(Dispatchers.Main) {
        if (result.isSuccess) {
          val preset = result.getOrThrow()
          repository.upsertPreset(preset)
          applyPreset(preset)
          _events.tryEmit("Imported '${preset.name}'")
        } else {
          _events.tryEmit("Import failed: ${result.exceptionOrNull()?.message}")
        }
      }
    }
  }

  fun setAutoSwitchByOutput(enabled: Boolean) {
    engine.setAutoSwitchByOutput(enabled)
    viewModelScope.launch { repository.setAutoSwitchByOutput(enabled) }
  }

  fun setLegacySession0Enabled(enabled: Boolean) {
    engine.setLegacySession0Enabled(enabled)
    viewModelScope.launch { repository.setLegacySession0Enabled(enabled) }
  }

  fun toggleForegroundService(context: Context, enable: Boolean) {
    if (enable) {
      EqualizerService.start(context)
    } else {
      EqualizerService.stop(context)
    }
    viewModelScope.launch { repository.setForegroundServiceWanted(enable) }
  }

  fun toggleTestTone() {
    engine.toggleTestTone()
  }

  fun refreshEngineStatus() {
    engine.refreshOutputDevice(triggerAutoSwitch = false)
    engine.recomputeAndApplyAll()
  }

  fun buildCurrentPresetSnapshot(): EqPreset {
    val s = eqState.value
    return EqPreset(
      id = s.activePresetId ?: "snapshot",
      name = s.activePresetName,
      description = "${s.mode.label} snapshot",
      mode = s.mode,
      graphicBandCount = s.graphicBandCount,
      graphicLeftDb = s.graphicLeftDb,
      graphicRightDb = s.graphicRightDb,
      parametricBands = s.parametricBands,
      limiter = s.limiter,
      compressor = s.compressor,
      highPass = s.highPass,
      loudness = s.loudness
    )
  }

  fun findPresetById(id: String): EqPreset? {
    return BuiltInPresets.all.firstOrNull { it.id == id }
      ?: customPresets.value.firstOrNull { it.id == id }
  }
}
