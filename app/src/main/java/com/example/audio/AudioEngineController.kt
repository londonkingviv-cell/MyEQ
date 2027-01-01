package com.example.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.example.dsp.BiquadMath
import com.example.model.ActiveEngineType
import com.example.model.AudioSessionInfo
import com.example.model.EngineCapabilityStatus
import com.example.model.EqState
import com.example.model.OutputDeviceType
import com.example.model.PreampTelemetry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.ConcurrentHashMap

/**
 * Central real-time audio engine coordinator.
 * Manages per-session DynamicsProcessing / Fallback engines, Legacy session 0 mode,
 * AudioDeviceCallback auto-switching, and live STREAM_MUSIC volume monitoring for Loudness Compensation.
 */
class AudioEngineController private constructor(private val appContext: Context) {

  private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
  private val engines = ConcurrentHashMap<Int, SessionAudioEngine>()
  private val sessionMeta = ConcurrentHashMap<Int, AudioSessionInfo>()

  private val _eqState = MutableStateFlow(EqState())
  val eqState: StateFlow<EqState> = _eqState.asStateFlow()

  private val _telemetry = MutableStateFlow(PreampTelemetry())
  val telemetry: StateFlow<PreampTelemetry> = _telemetry.asStateFlow()

  private val _status = MutableStateFlow(
    EngineCapabilityStatus(
      supportsDynamicsProcessing = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P,
      apiLevel = Build.VERSION.SDK_INT,
      maxPreEqBands = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) 32 else 0,
      activeEngine = ActiveEngineType.STANDBY
    )
  )
  val status: StateFlow<EngineCapabilityStatus> = _status.asStateFlow()

  private var onOutputDeviceAutoSwitch: ((OutputDeviceType) -> Unit)? = null
  private var deviceCallbackRegistered = false
  private var volumeReceiverRegistered = false

  private val testToneGenerator = TestToneGenerator { sessionId ->
    if (sessionId != null) {
      openAudioSession(sessionId, appContext.packageName, isTestTone = true)
      _status.update { it.copy(testTonePlaying = true, testToneSessionId = sessionId) }
    } else {
      _status.value.testToneSessionId?.let { oldId ->
        closeAudioSession(oldId)
      }
      _status.update { it.copy(testTonePlaying = false, testToneSessionId = null) }
    }
  }

  private val deviceCallback = object : AudioDeviceCallback() {
    override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
      refreshOutputDevice(triggerAutoSwitch = true)
    }

    override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
      refreshOutputDevice(triggerAutoSwitch = true)
    }
  }

  private val volumeReceiver = object : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
      if (intent?.action == "android.media.VOLUME_CHANGED_ACTION") {
        recomputeAndApplyAll()
      }
    }
  }

  init {
    registerCallbacks()
    refreshOutputDevice(triggerAutoSwitch = false)
    recomputeAndApplyAll()
  }

  fun setOutputAutoSwitchListener(listener: (OutputDeviceType) -> Unit) {
    onOutputDeviceAutoSwitch = listener
  }

  fun updateEqState(transform: (EqState) -> EqState) {
    _eqState.update(transform)
    recomputeAndApplyAll()
  }

  fun setEqState(newState: EqState) {
    _eqState.value = newState
    recomputeAndApplyAll()
  }

  fun setAutoSwitchByOutput(enabled: Boolean) {
    _status.update { it.copy(autoSwitchByOutput = enabled) }
  }

  fun setForegroundServiceRunning(running: Boolean) {
    _status.update { it.copy(foregroundServiceRunning = running) }
  }

  fun setLegacySession0Enabled(enabled: Boolean) {
    _status.update { it.copy(legacySession0Enabled = enabled) }
    if (enabled) {
      openAudioSession(sessionId = 0, packageName = "Global Mix (Session 0)", isLegacyGlobal = true)
    } else {
      closeAudioSession(0)
    }
  }

  fun toggleTestTone() {
    if (testToneGenerator.isPlaying) {
      testToneGenerator.stop()
    } else {
      testToneGenerator.start()
    }
  }

  fun stopTestTone() {
    testToneGenerator.stop()
  }

  fun currentVolumeFraction(): Float {
    val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, max)
    return cur.toFloat() / max.toFloat()
  }

  fun openAudioSession(
    sessionId: Int,
    packageName: String,
    isLegacyGlobal: Boolean = false,
    isTestTone: Boolean = false
  ) {
    if (sessionId < 0) return
    if (engines.containsKey(sessionId)) {
      // Refresh metadata if already attached
      sessionMeta[sessionId]?.let { existing ->
        sessionMeta[sessionId] = existing.copy(packageName = packageName)
      }
      refreshStatusSnapshot()
      return
    }

    val result = AudioEngineFactory.createForSession(sessionId)
    if (result.isSuccess) {
      val engine = result.getOrThrow()
      engines[sessionId] = engine
      val state = _eqState.value
      val tele = BiquadMath.computeTelemetry(state, currentVolumeFraction())
      _telemetry.value = tele
      engine.apply(state, tele)

      val info = AudioSessionInfo(
        sessionId = sessionId,
        packageName = packageName,
        engineType = engine.engineType,
        isLegacyGlobal = isLegacyGlobal,
        isTestTone = isTestTone,
        errorWarning = engine.warningMessage
      )
      sessionMeta[sessionId] = info
      Log.i(TAG, "Attached ${engine.engineType} to session $sessionId ($packageName)")
    } else {
      val err = result.exceptionOrNull()?.message ?: "Device blocked audio effect attachment"
      val warning = if (isLegacyGlobal) {
        "Legacy Session 0 is restricted by this Android build/device: $err"
      } else {
        "Could not attach EQ to session $sessionId ($packageName): $err"
      }
      sessionMeta[sessionId] = AudioSessionInfo(
        sessionId = sessionId,
        packageName = packageName,
        engineType = ActiveEngineType.STANDBY,
        isLegacyGlobal = isLegacyGlobal,
        isTestTone = isTestTone,
        errorWarning = warning
      )
      Log.w(TAG, warning)
    }
    refreshStatusSnapshot()
  }

  fun closeAudioSession(sessionId: Int) {
    engines.remove(sessionId)?.release()
    sessionMeta.remove(sessionId)
    refreshStatusSnapshot()
  }

  fun recomputeAndApplyAll() {
    val state = _eqState.value
    val vol = currentVolumeFraction()
    val tele = BiquadMath.computeTelemetry(state, vol)
    _telemetry.value = tele

    engines.values.forEach { engine ->
      engine.apply(state, tele)
    }
  }

  fun refreshOutputDevice(triggerAutoSwitch: Boolean) {
    val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
    val selected = selectPrimaryOutput(devices)
    val previous = _status.value.detectedOutput
    _status.update {
      it.copy(
        detectedOutput = selected.first,
        detectedDeviceName = selected.second
      )
    }
    if (triggerAutoSwitch && selected.first != previous && _status.value.autoSwitchByOutput) {
      onOutputDeviceAutoSwitch?.invoke(selected.first)
    }
  }

  private fun selectPrimaryOutput(devices: Array<AudioDeviceInfo>): Pair<OutputDeviceType, String> {
    // Priority: USB DAC > Bluetooth > Wired > Phone Speaker
    devices.firstOrNull {
      it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
        it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
        it.type == AudioDeviceInfo.TYPE_USB_ACCESSORY
    }?.let { return OutputDeviceType.USB_DAC to (it.productName?.toString()?.ifBlank { "USB DAC" } ?: "USB DAC") }

    devices.firstOrNull {
      it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
        (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && (
          it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
            it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER
          ))
    }?.let { return OutputDeviceType.BLUETOOTH to (it.productName?.toString()?.ifBlank { "Bluetooth Audio" } ?: "Bluetooth Audio") }

    devices.firstOrNull {
      it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
        it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
        it.type == AudioDeviceInfo.TYPE_LINE_ANALOG
    }?.let { return OutputDeviceType.WIRED to (it.productName?.toString()?.ifBlank { "Wired Headphones" } ?: "Wired Headphones") }

    return OutputDeviceType.SPEAKER to "Built-in Speaker"
  }

  private fun refreshStatusSnapshot() {
    val list = sessionMeta.values.sortedByDescending { it.openedAtMs }
    val primaryEngine = when {
      engines.values.any { it.engineType == ActiveEngineType.DYNAMICS_PROCESSING } ->
        ActiveEngineType.DYNAMICS_PROCESSING
      engines.values.any { it.engineType == ActiveEngineType.LEGACY_FALLBACK } ->
        ActiveEngineType.LEGACY_FALLBACK
      else -> ActiveEngineType.STANDBY
    }
    val maxBands = engines.values.maxOfOrNull { it.maxPreEqBands }
      ?: if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) 32 else 0

    val deviceWarning = when {
      Build.VERSION.SDK_INT < Build.VERSION_CODES.P ->
        "Android 8 or lower detected: DynamicsProcessing requires Android 9+. Using Legacy Fallback engine."
      primaryEngine == ActiveEngineType.LEGACY_FALLBACK ->
        engines.values.firstOrNull { it.warningMessage != null }?.warningMessage
          ?: "Using Legacy Fallback engine (Equalizer + BassBoost + LoudnessEnhancer)."
      list.any { it.errorWarning != null } ->
        list.firstNotNullOfOrNull { it.errorWarning }
      else -> null
    }

    _status.update {
      it.copy(
        activeEngine = primaryEngine,
        maxPreEqBands = maxBands,
        activeSessions = list,
        warningMessage = deviceWarning
      )
    }
  }

  private fun registerCallbacks() {
    if (!deviceCallbackRegistered) {
      audioManager.registerAudioDeviceCallback(deviceCallback, Handler(Looper.getMainLooper()))
      deviceCallbackRegistered = true
    }
    if (!volumeReceiverRegistered) {
      val filter = IntentFilter("android.media.VOLUME_CHANGED_ACTION")
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        appContext.registerReceiver(volumeReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
      } else {
        appContext.registerReceiver(volumeReceiver, filter)
      }
      volumeReceiverRegistered = true
    }
  }

  fun releaseAll() {
    stopTestTone()
    engines.values.forEach { it.release() }
    engines.clear()
    sessionMeta.clear()
    refreshStatusSnapshot()
  }

  companion object {
    private const val TAG = "AudioEngineController"

    @Volatile
    private var instance: AudioEngineController? = null

    fun get(context: Context): AudioEngineController {
      return instance ?: synchronized(this) {
        instance ?: AudioEngineController(context.applicationContext).also { instance = it }
      }
    }
  }
}
