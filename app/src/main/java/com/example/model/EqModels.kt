package com.example.model

import androidx.compose.runtime.Immutable

enum class EqMode(val label: String) {
  PARAMETRIC("Parametric"),
  GRAPHIC("Graphic")
}

enum class FilterType(val label: String, val shortCode: String) {
  BELL("Bell", "PK"),
  LOW_SHELF("Low Shelf", "LS"),
  HIGH_SHELF("High Shelf", "HS"),
  HIGH_PASS("High Pass", "HP"),
  LOW_PASS("Low Pass", "LP"),
  NOTCH("Notch", "NO")
}

enum class GraphicBandCount(val count: Int, val label: String) {
  TEN(10, "10"),
  SIXTEEN(16, "16"),
  THIRTY_TWO(32, "32")
}

enum class ChannelMode(val label: String) {
  LINKED("Linked"),
  LEFT("Left"),
  RIGHT("Right")
}

enum class OutputDeviceType(val id: String, val label: String) {
  SPEAKER("speaker", "Phone Speaker"),
  WIRED("wired", "Wired"),
  BLUETOOTH("bluetooth", "Bluetooth"),
  USB_DAC("usb_dac", "USB DAC");

  companion object {
    fun fromId(id: String): OutputDeviceType = entries.firstOrNull { it.id == id } ?: SPEAKER
  }
}

enum class ActiveEngineType(val label: String) {
  DYNAMICS_PROCESSING("DynamicsProcessing"),
  LEGACY_FALLBACK("Legacy Fallback"),
  STANDBY("Standby")
}

@Immutable
data class ParametricBand(
  val id: Int,
  val frequencyHz: Float,
  val gainDb: Float,
  val q: Float,
  val type: FilterType = FilterType.BELL,
  val enabled: Boolean = true
)

@Immutable
data class LimiterSettings(
  val enabled: Boolean = true,
  val ceilingDb: Float = -1.0f,
  val attackMs: Float = 1.0f,
  val releaseMs: Float = 100.0f
)

@Immutable
data class CompressorSettings(
  val enabled: Boolean = true,
  val thresholdDb: Float = -18.0f,
  val ratio: Float = 2.0f,
  val attackMs: Float = 10.0f,
  val releaseMs: Float = 200.0f,
  val autoMakeup: Boolean = true
) {
  /** Computed gentle auto makeup gain so output is louder & clearer without clipping. */
  val makeupGainDb: Float
    get() {
      if (!enabled || !autoMakeup || ratio <= 1.0f) return 0f
      // Standard soft auto-makeup estimate: recover ~45% of theoretical reduction at 0 dBFS.
      val reduction = kotlin.math.abs(thresholdDb) * (1f - 1f / ratio)
      return (reduction * 0.45f).coerceIn(0f, 9.0f)
    }
}

@Immutable
data class HighPassSettings(
  val enabled: Boolean = true,
  val cutoffHz: Float = 28.0f
)

@Immutable
data class LoudnessSettings(
  val enabled: Boolean = false,
  val intensity: Float = 1.0f // 0.0 to 1.5
)

@Immutable
data class EqState(
  val masterEnabled: Boolean = true,
  val abBypassActive: Boolean = false,
  val mode: EqMode = EqMode.PARAMETRIC,
  val graphicBandCount: GraphicBandCount = GraphicBandCount.TEN,
  val channelMode: ChannelMode = ChannelMode.LINKED,
  val graphicLeftDb: List<Float> = List(32) { 0f },
  val graphicRightDb: List<Float> = List(32) { 0f },
  val parametricBands: List<ParametricBand> = BuiltInPresets.flatClearLoud.parametricBands,
  val limiter: LimiterSettings = LimiterSettings(),
  val compressor: CompressorSettings = CompressorSettings(),
  val highPass: HighPassSettings = HighPassSettings(),
  val loudness: LoudnessSettings = LoudnessSettings(),
  val activePresetId: String? = BuiltInPresets.flatClearLoud.id,
  val activePresetName: String = BuiltInPresets.flatClearLoud.name
)

@Immutable
data class EqPreset(
  val id: String,
  val name: String,
  val description: String = "",
  val isBuiltIn: Boolean = false,
  val mode: EqMode = EqMode.PARAMETRIC,
  val graphicBandCount: GraphicBandCount = GraphicBandCount.TEN,
  val graphicLeftDb: List<Float> = List(32) { 0f },
  val graphicRightDb: List<Float> = List(32) { 0f },
  val parametricBands: List<ParametricBand> = emptyList(),
  val limiter: LimiterSettings = LimiterSettings(),
  val compressor: CompressorSettings = CompressorSettings(),
  val highPass: HighPassSettings = HighPassSettings(),
  val loudness: LoudnessSettings = LoudnessSettings(),
  val createdAtMs: Long = System.currentTimeMillis()
)

@Immutable
data class PreampTelemetry(
  val leftPreampDb: Float = 0f,
  val rightPreampDb: Float = 0f,
  val leftRawPeakBoostDb: Float = 0f,
  val rightRawPeakBoostDb: Float = 0f,
  val loudnessBassBoostDb: Float = 0f,
  val loudnessTrebleBoostDb: Float = 0f,
  val mediaVolumeFraction: Float = 0.65f
) {
  val effectivePreampDb: Float
    get() = minOf(leftPreampDb, rightPreampDb)
}

@Immutable
data class AudioSessionInfo(
  val sessionId: Int,
  val packageName: String,
  val engineType: ActiveEngineType,
  val isLegacyGlobal: Boolean = false,
  val isTestTone: Boolean = false,
  val errorWarning: String? = null,
  val openedAtMs: Long = System.currentTimeMillis()
)

@Immutable
data class EngineCapabilityStatus(
  val supportsDynamicsProcessing: Boolean,
  val apiLevel: Int,
  val maxPreEqBands: Int,
  val activeEngine: ActiveEngineType,
  val activeSessions: List<AudioSessionInfo> = emptyList(),
  val detectedOutput: OutputDeviceType = OutputDeviceType.SPEAKER,
  val detectedDeviceName: String = "Built-in Speaker",
  val foregroundServiceRunning: Boolean = false,
  val legacySession0Enabled: Boolean = false,
  val autoSwitchByOutput: Boolean = true,
  val warningMessage: String? = null,
  val testTonePlaying: Boolean = false,
  val testToneSessionId: Int? = null
)

object FrequencyTables {
  val graphic10Hz = listOf(
    31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f
  )

  val graphic16Hz = listOf(
    25f, 40f, 63f, 100f, 160f, 250f, 400f, 630f,
    1000f, 1600f, 2500f, 4000f, 6300f, 10000f, 12500f, 16000f
  )

  val graphic32Hz = listOf(
    20f, 25f, 31.5f, 40f, 50f, 63f, 80f, 100f,
    125f, 160f, 200f, 250f, 315f, 400f, 500f, 630f,
    800f, 1000f, 1250f, 1600f, 2000f, 2500f, 3150f, 4000f,
    5000f, 6300f, 8000f, 10000f, 12500f, 16000f, 18000f, 20000f
  )

  fun forCount(count: GraphicBandCount): List<Float> = when (count) {
    GraphicBandCount.TEN -> graphic10Hz
    GraphicBandCount.SIXTEEN -> graphic16Hz
    GraphicBandCount.THIRTY_TWO -> graphic32Hz
  }

  fun formatHz(freqHz: Float): String = when {
    freqHz >= 1000f -> {
      val k = freqHz / 1000f
      if (k % 1f < 0.05f || k >= 10f) "${k.toInt()}k" else String.format(java.util.Locale.US, "%.1fk", k)
    }
    freqHz % 1f < 0.05f -> freqHz.toInt().toString()
    else -> String.format(java.util.Locale.US, "%.1f", freqHz)
  }

  fun formatHzFull(freqHz: Float): String = when {
    freqHz >= 1000f -> String.format(java.util.Locale.US, "%.2f kHz", freqHz / 1000f)
    freqHz >= 100f -> "${freqHz.toInt()} Hz"
    else -> String.format(java.util.Locale.US, "%.1f Hz", freqHz)
  }

  fun formatDb(db: Float): String {
    val rounded = if (kotlin.math.abs(db) < 0.05f) 0f else db
    return String.format(java.util.Locale.US, "%+.1f dB", rounded)
  }

  fun formatDbShort(db: Float): String {
    val rounded = if (kotlin.math.abs(db) < 0.05f) 0f else db
    return String.format(java.util.Locale.US, "%+.1f", rounded)
  }
}
