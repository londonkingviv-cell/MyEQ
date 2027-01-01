package com.example.model

/**
 * Exact built-in professional mastering presets requested for MyEQ.
 */
object BuiltInPresets {

  val flatClearLoud = EqPreset(
    id = "builtin_flat_clear_loud",
    name = "Flat Clear Loud",
    description = "Clean headroom with HPF 28Hz, tight low shelf, cleared mud, subtle air, gentle 2:1 compressor & limiter.",
    isBuiltIn = true,
    mode = EqMode.PARAMETRIC,
    parametricBands = listOf(
      ParametricBand(id = 1, frequencyHz = 80f, gainDb = 3.0f, q = 0.7f, type = FilterType.LOW_SHELF),
      ParametricBand(id = 2, frequencyHz = 250f, gainDb = -2.5f, q = 1.0f, type = FilterType.BELL),
      ParametricBand(id = 3, frequencyHz = 400f, gainDb = -1.5f, q = 1.0f, type = FilterType.BELL),
      ParametricBand(id = 4, frequencyHz = 1000f, gainDb = 0.0f, q = 1.0f, type = FilterType.BELL),
      ParametricBand(id = 5, frequencyHz = 3000f, gainDb = 2.0f, q = 1.0f, type = FilterType.BELL),
      ParametricBand(id = 6, frequencyHz = 6000f, gainDb = 1.5f, q = 1.2f, type = FilterType.BELL),
      ParametricBand(id = 7, frequencyHz = 10000f, gainDb = 2.5f, q = 0.7f, type = FilterType.HIGH_SHELF),
      ParametricBand(id = 8, frequencyHz = 16000f, gainDb = 0.0f, q = 0.7f, type = FilterType.BELL, enabled = false)
    ),
    highPass = HighPassSettings(enabled = true, cutoffHz = 28.0f),
    compressor = CompressorSettings(enabled = true, thresholdDb = -18.0f, ratio = 2.0f, attackMs = 10.0f, releaseMs = 200.0f, autoMakeup = true),
    limiter = LimiterSettings(enabled = true, ceilingDb = -1.0f, attackMs = 1.0f, releaseMs = 100.0f),
    loudness = LoudnessSettings(enabled = false)
  )

  val bassTightNotBoomy = EqPreset(
    id = "builtin_bass_tight",
    name = "Bass Tight Not Boomy",
    description = "Punchy sub-bass lift with 32Hz HPF, scooped 250Hz boominess, and crisp presence sparkle.",
    isBuiltIn = true,
    mode = EqMode.PARAMETRIC,
    parametricBands = listOf(
      ParametricBand(id = 1, frequencyHz = 60f, gainDb = 4.0f, q = 1.0f, type = FilterType.BELL),
      ParametricBand(id = 2, frequencyHz = 120f, gainDb = 2.0f, q = 1.2f, type = FilterType.BELL),
      ParametricBand(id = 3, frequencyHz = 250f, gainDb = -3.0f, q = 1.3f, type = FilterType.BELL),
      ParametricBand(id = 4, frequencyHz = 1000f, gainDb = 0.0f, q = 1.0f, type = FilterType.BELL, enabled = false),
      ParametricBand(id = 5, frequencyHz = 3000f, gainDb = 1.5f, q = 1.0f, type = FilterType.BELL),
      ParametricBand(id = 6, frequencyHz = 10000f, gainDb = 2.0f, q = 0.7f, type = FilterType.HIGH_SHELF),
      ParametricBand(id = 7, frequencyHz = 6000f, gainDb = 0.0f, q = 1.0f, type = FilterType.BELL, enabled = false),
      ParametricBand(id = 8, frequencyHz = 14000f, gainDb = 0.0f, q = 0.7f, type = FilterType.BELL, enabled = false)
    ),
    highPass = HighPassSettings(enabled = true, cutoffHz = 32.0f),
    compressor = CompressorSettings(enabled = false, thresholdDb = -18.0f, ratio = 2.0f, attackMs = 10.0f, releaseMs = 200.0f, autoMakeup = true),
    limiter = LimiterSettings(enabled = true, ceilingDb = -1.0f, attackMs = 1.0f, releaseMs = 100.0f),
    loudness = LoudnessSettings(enabled = false)
  )

  val vocalClear = EqPreset(
    id = "builtin_vocal_clear",
    name = "Vocal Clear",
    description = "Forward intelligibility with lowered boxiness, 2.5kHz clarity, and gentle 8kHz de-ess control.",
    isBuiltIn = true,
    mode = EqMode.PARAMETRIC,
    parametricBands = listOf(
      ParametricBand(id = 1, frequencyHz = 200f, gainDb = -2.0f, q = 1.1f, type = FilterType.BELL),
      ParametricBand(id = 2, frequencyHz = 500f, gainDb = -1.0f, q = 1.2f, type = FilterType.BELL),
      ParametricBand(id = 3, frequencyHz = 1000f, gainDb = 0.0f, q = 1.0f, type = FilterType.BELL, enabled = false),
      ParametricBand(id = 4, frequencyHz = 2500f, gainDb = 3.0f, q = 1.0f, type = FilterType.BELL),
      ParametricBand(id = 5, frequencyHz = 5000f, gainDb = 2.0f, q = 1.1f, type = FilterType.BELL),
      ParametricBand(id = 6, frequencyHz = 8000f, gainDb = -1.0f, q = 2.0f, type = FilterType.BELL),
      ParametricBand(id = 7, frequencyHz = 12000f, gainDb = 0.0f, q = 0.7f, type = FilterType.HIGH_SHELF, enabled = false),
      ParametricBand(id = 8, frequencyHz = 80f, gainDb = 0.0f, q = 0.7f, type = FilterType.LOW_SHELF, enabled = false)
    ),
    highPass = HighPassSettings(enabled = true, cutoffHz = 28.0f),
    compressor = CompressorSettings(enabled = true, thresholdDb = -18.0f, ratio = 2.0f, attackMs = 10.0f, releaseMs = 200.0f, autoMakeup = true),
    limiter = LimiterSettings(enabled = true, ceilingDb = -1.0f, attackMs = 1.0f, releaseMs = 100.0f),
    loudness = LoudnessSettings(enabled = false)
  )

  val phoneSpeakerLoud = EqPreset(
    id = "builtin_phone_speaker_loud",
    name = "Phone Speaker Loud",
    description = "HPF 120Hz protects tiny drivers, stronger 3:1 compressor maximizes loudness without distortion.",
    isBuiltIn = true,
    mode = EqMode.PARAMETRIC,
    parametricBands = listOf(
      ParametricBand(id = 1, frequencyHz = 400f, gainDb = -2.0f, q = 1.1f, type = FilterType.BELL),
      ParametricBand(id = 2, frequencyHz = 1000f, gainDb = 2.0f, q = 1.0f, type = FilterType.BELL),
      ParametricBand(id = 3, frequencyHz = 3000f, gainDb = 3.0f, q = 1.0f, type = FilterType.BELL),
      ParametricBand(id = 4, frequencyHz = 8000f, gainDb = 2.0f, q = 1.0f, type = FilterType.BELL),
      ParametricBand(id = 5, frequencyHz = 250f, gainDb = 0.0f, q = 1.0f, type = FilterType.BELL, enabled = false),
      ParametricBand(id = 6, frequencyHz = 5000f, gainDb = 0.0f, q = 1.0f, type = FilterType.BELL, enabled = false),
      ParametricBand(id = 7, frequencyHz = 12000f, gainDb = 0.0f, q = 0.7f, type = FilterType.HIGH_SHELF, enabled = false),
      ParametricBand(id = 8, frequencyHz = 16000f, gainDb = 0.0f, q = 0.7f, type = FilterType.BELL, enabled = false)
    ),
    highPass = HighPassSettings(enabled = true, cutoffHz = 120.0f),
    compressor = CompressorSettings(enabled = true, thresholdDb = -18.0f, ratio = 3.0f, attackMs = 10.0f, releaseMs = 200.0f, autoMakeup = true),
    limiter = LimiterSettings(enabled = true, ceilingDb = -1.0f, attackMs = 1.0f, releaseMs = 100.0f),
    loudness = LoudnessSettings(enabled = false)
  )

  val harmanTarget = EqPreset(
    id = "builtin_harman_target",
    name = "Harman Target",
    description = "Warm +4dB bass shelf below 105Hz, smooth upper mids, gentle treble shelf with no harsh peaks above 8kHz.",
    isBuiltIn = true,
    mode = EqMode.PARAMETRIC,
    parametricBands = listOf(
      ParametricBand(id = 1, frequencyHz = 105f, gainDb = 4.0f, q = 0.71f, type = FilterType.LOW_SHELF),
      ParametricBand(id = 2, frequencyHz = 240f, gainDb = -0.8f, q = 0.9f, type = FilterType.BELL),
      ParametricBand(id = 3, frequencyHz = 1000f, gainDb = 0.0f, q = 1.0f, type = FilterType.BELL),
      ParametricBand(id = 4, frequencyHz = 2800f, gainDb = 1.5f, q = 0.9f, type = FilterType.BELL),
      ParametricBand(id = 5, frequencyHz = 5500f, gainDb = 1.5f, q = 0.7f, type = FilterType.HIGH_SHELF),
      ParametricBand(id = 6, frequencyHz = 9500f, gainDb = -0.5f, q = 0.8f, type = FilterType.BELL),
      ParametricBand(id = 7, frequencyHz = 14000f, gainDb = 0.0f, q = 0.7f, type = FilterType.BELL, enabled = false),
      ParametricBand(id = 8, frequencyHz = 500f, gainDb = 0.0f, q = 1.0f, type = FilterType.BELL, enabled = false)
    ),
    highPass = HighPassSettings(enabled = true, cutoffHz = 28.0f),
    compressor = CompressorSettings(enabled = false, thresholdDb = -18.0f, ratio = 2.0f, attackMs = 10.0f, releaseMs = 200.0f, autoMakeup = true),
    limiter = LimiterSettings(enabled = true, ceilingDb = -1.0f, attackMs = 1.0f, releaseMs = 100.0f),
    loudness = LoudnessSettings(enabled = false)
  )

  val all: List<EqPreset> = listOf(
    flatClearLoud,
    bassTightNotBoomy,
    vocalClear,
    phoneSpeakerLoud,
    harmanTarget
  )

  fun defaultMappingFor(output: OutputDeviceType): String = when (output) {
    OutputDeviceType.SPEAKER -> phoneSpeakerLoud.id
    OutputDeviceType.WIRED -> harmanTarget.id
    OutputDeviceType.BLUETOOTH -> flatClearLoud.id
    OutputDeviceType.USB_DAC -> harmanTarget.id
  }
}
