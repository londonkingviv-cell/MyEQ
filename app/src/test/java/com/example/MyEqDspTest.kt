package com.example

import com.example.dsp.AutoEqParser
import com.example.dsp.BiquadMath
import com.example.model.BuiltInPresets
import com.example.model.EqMode
import com.example.model.EqState
import com.example.model.FilterType
import com.example.model.GraphicBandCount
import com.example.model.HighPassSettings
import com.example.model.LoudnessSettings
import com.example.model.ParametricBand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MyEqDspTest {

  @Test
  fun autoPreampMatchesMinusHighestPositiveBoost() {
    val state = EqState(
      mode = EqMode.PARAMETRIC,
      parametricBands = listOf(
        ParametricBand(id = 1, frequencyHz = 1000f, gainDb = 6.0f, q = 1.0f, type = FilterType.BELL)
      ),
      highPass = HighPassSettings(enabled = false),
      loudness = LoudnessSettings(enabled = false)
    )
    val telemetry = BiquadMath.computeTelemetry(state, volumeFraction = 1.0f)
    assertEquals(-6.0f, telemetry.effectivePreampDb, 0.25f)
  }

  @Test
  fun autoPreampIsZeroWhenOnlyCutsAreApplied() {
    val state = EqState(
      mode = EqMode.PARAMETRIC,
      parametricBands = listOf(
        ParametricBand(id = 1, frequencyHz = 250f, gainDb = -4.0f, q = 1.0f, type = FilterType.BELL)
      ),
      highPass = HighPassSettings(enabled = false),
      loudness = LoudnessSettings(enabled = false)
    )
    val telemetry = BiquadMath.computeTelemetry(state, volumeFraction = 1.0f)
    assertEquals(0.0f, telemetry.effectivePreampDb, 0.01f)
  }

  @Test
  fun loudnessCompensationBoostsMoreAtLowVolumeThanHighVolume() {
    val settings = LoudnessSettings(enabled = true, intensity = 1.0f)
    val (lowVolBass, lowVolTreble) = BiquadMath.loudnessBoosts(settings, volumeFraction = 0.2f)
    val (highVolBass, highVolTreble) = BiquadMath.loudnessBoosts(settings, volumeFraction = 0.95f)
    assertTrue("Expected positive bass lift at low volume", lowVolBass > 2.0f)
    assertTrue("Expected positive treble lift at low volume", lowVolTreble > 1.0f)
    assertEquals(0f, highVolBass, 0.01f)
    assertEquals(0f, highVolTreble, 0.01f)
  }

  @Test
  fun graphicUnlinkedChannelsComputeIndependentPreamp() {
    val left = MutableList(32) { 0f }.apply { this[2] = 6.0f }
    val right = MutableList(32) { 0f }.apply { this[2] = 2.0f }
    val state = EqState(
      mode = EqMode.GRAPHIC,
      graphicBandCount = GraphicBandCount.TEN,
      graphicLeftDb = left,
      graphicRightDb = right,
      highPass = HighPassSettings(enabled = false),
      loudness = LoudnessSettings(enabled = false)
    )
    val telemetry = BiquadMath.computeTelemetry(state, volumeFraction = 1.0f)
    assertEquals(-6.0f, telemetry.leftPreampDb, 0.2f)
    assertEquals(-2.0f, telemetry.rightPreampDb, 0.2f)
  }

  @Test
  fun autoEqParserHandlesStandardFiltersAndPreamp() {
    val text = """
      Preamp: -4.5 dB
      Filter 1: ON LSC Fc 105 Hz Gain 3.8 dB Q 0.70
      Filter 2: ON PK Fc 250 Hz Gain -2.5 dB Q 1.00
      Filter 3: ON HSC Fc 10000 Hz Gain 2.5 dB Q 0.70
      Filter 4: OFF PK Fc 500 Hz Gain 4.0 dB Q 2.00
      Filter 5: ON HPQ Fc 28 Hz Q 0.71
    """.trimIndent()
    val parsed = AutoEqParser.parseAutoEqText(text)
    assertEquals(-4.5f, parsed.declaredPreampDb ?: 0f, 0.01f)
    assertEquals(5, parsed.bands.size)
    assertEquals(FilterType.LOW_SHELF, parsed.bands[0].type)
    assertEquals(105f, parsed.bands[0].frequencyHz, 0.1f)
    assertEquals(3.8f, parsed.bands[0].gainDb, 0.01f)
    assertEquals(false, parsed.bands[3].enabled)
    assertEquals(FilterType.HIGH_PASS, parsed.bands[4].type)
  }

  @Test
  fun builtInPresetsHaveRequiredExactValues() {
    val flat = BuiltInPresets.flatClearLoud
    assertEquals(28f, flat.highPass.cutoffHz, 0.1f)
    assertTrue(flat.compressor.enabled)
    assertTrue(flat.limiter.enabled)
    assertEquals(-1.0f, flat.limiter.ceilingDb, 0.01f)
    assertEquals(2.0f, flat.compressor.ratio, 0.01f)

    val speaker = BuiltInPresets.phoneSpeakerLoud
    assertEquals(120f, speaker.highPass.cutoffHz, 0.1f)
    assertEquals(3.0f, speaker.compressor.ratio, 0.01f)
    assertTrue(speaker.compressor.enabled)
    assertTrue(speaker.limiter.enabled)

    val bass = BuiltInPresets.bassTightNotBoomy
    assertEquals(32f, bass.highPass.cutoffHz, 0.1f)
  }

  @Test
  fun jsonRoundTripPreservesPresetSettings() {
    val original = BuiltInPresets.flatClearLoud
    val json = AutoEqParser.toJson(original)
    val decoded = AutoEqParser.fromJson(json)
    assertEquals(original.name, decoded.name)
    assertEquals(original.mode, decoded.mode)
    assertEquals(original.parametricBands.size, decoded.parametricBands.size)
    assertEquals(original.limiter.ceilingDb, decoded.limiter.ceilingDb, 0.01f)
    assertEquals(original.compressor.ratio, decoded.compressor.ratio, 0.01f)
    assertEquals(original.highPass.cutoffHz, decoded.highPass.cutoffHz, 0.1f)
  }
}
