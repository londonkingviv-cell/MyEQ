package com.example.dsp

import com.example.model.EqMode
import com.example.model.EqState
import com.example.model.FilterType
import com.example.model.FrequencyTables
import com.example.model.GraphicBandCount
import com.example.model.HighPassSettings
import com.example.model.LoudnessSettings
import com.example.model.ParametricBand
import com.example.model.PreampTelemetry
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * RBJ Audio EQ Cookbook biquad math, Graphic EQ smooth interpolation,
 * ISO 226 Loudness Compensation, and anti-clipping Automatic Negative Preamp calculation.
 */
object BiquadMath {

  const val MIN_FREQ_HZ = 20.0
  const val MAX_FREQ_HZ = 20000.0
  const val SAMPLE_RATE_HZ = 48000.0

  private data class BiquadCoeffs(
    val b0: Double,
    val b1: Double,
    val b2: Double,
    val a0: Double,
    val a1: Double,
    val a2: Double
  )

  /** Normalized log-scale position [0f, 1f] for a frequency in [20, 20000] Hz. */
  fun freqToNormalized(freqHz: Float): Float {
    val f = freqHz.toDouble().coerceIn(MIN_FREQ_HZ, MAX_FREQ_HZ)
    val logMin = ln(MIN_FREQ_HZ)
    val logMax = ln(MAX_FREQ_HZ)
    return ((ln(f) - logMin) / (logMax - logMin)).toFloat()
  }

  /** Frequency in Hz from normalized log-scale position [0f, 1f]. */
  fun normalizedToFreq(norm: Float): Float {
    val n = norm.toDouble().coerceIn(0.0, 1.0)
    val logMin = ln(MIN_FREQ_HZ)
    val logMax = ln(MAX_FREQ_HZ)
    return kotlin.math.exp(logMin + n * (logMax - logMin)).toFloat()
  }

  /** Compute magnitude response in dB of a single RBJ biquad filter at [freqHz]. */
  fun singleFilterDb(
    freqHz: Double,
    centerHz: Double,
    gainDb: Double,
    q: Double,
    type: FilterType,
    sampleRate: Double = SAMPLE_RATE_HZ
  ): Double {
    val f0 = centerHz.coerceIn(10.0, sampleRate * 0.49)
    val safeQ = q.coerceIn(0.1, 20.0)
    if (type == FilterType.BELL || type == FilterType.LOW_SHELF || type == FilterType.HIGH_SHELF) {
      if (abs(gainDb) < 0.001) return 0.0
    }

    val coeffs = computeCoeffs(f0, gainDb, safeQ, type, sampleRate)
    val omega = 2.0 * PI * freqHz.coerceIn(1.0, sampleRate * 0.495) / sampleRate
    val cosW = cos(omega)
    val sinW = sin(omega)
    val cos2W = cos(2.0 * omega)
    val sin2W = sin(2.0 * omega)

    val numRe = coeffs.b0 + coeffs.b1 * cosW + coeffs.b2 * cos2W
    val numIm = -(coeffs.b1 * sinW + coeffs.b2 * sin2W)
    val denRe = coeffs.a0 + coeffs.a1 * cosW + coeffs.a2 * cos2W
    val denIm = -(coeffs.a1 * sinW + coeffs.a2 * sin2W)

    val numMagSq = numRe * numRe + numIm * numIm
    val denMagSq = (denRe * denRe + denIm * denIm).coerceAtLeast(1e-24)
    val mag = sqrt(numMagSq / denMagSq).coerceAtLeast(1e-6)
    return (20.0 * log10(mag)).coerceIn(-48.0, 24.0)
  }

  private fun computeCoeffs(
    f0: Double,
    gainDb: Double,
    q: Double,
    type: FilterType,
    sampleRate: Double
  ): BiquadCoeffs {
    val a = 10.0.pow(gainDb / 40.0)
    val w0 = 2.0 * PI * f0 / sampleRate
    val cosW0 = cos(w0)
    val sinW0 = sin(w0)
    val alpha = sinW0 / (2.0 * q)

    return when (type) {
      FilterType.BELL -> BiquadCoeffs(
        b0 = 1.0 + alpha * a,
        b1 = -2.0 * cosW0,
        b2 = 1.0 - alpha * a,
        a0 = 1.0 + alpha / a,
        a1 = -2.0 * cosW0,
        a2 = 1.0 - alpha / a
      )
      FilterType.LOW_SHELF -> {
        val sqrtA = sqrt(a)
        val twoSqrtAAlpha = 2.0 * sqrtA * alpha
        BiquadCoeffs(
          b0 = a * ((a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha),
          b1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0),
          b2 = a * ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha),
          a0 = (a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha,
          a1 = -2.0 * ((a - 1.0) + (a + 1.0) * cosW0),
          a2 = (a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha
        )
      }
      FilterType.HIGH_SHELF -> {
        val sqrtA = sqrt(a)
        val twoSqrtAAlpha = 2.0 * sqrtA * alpha
        BiquadCoeffs(
          b0 = a * ((a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha),
          b1 = -2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0),
          b2 = a * ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha),
          a0 = (a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha,
          a1 = 2.0 * ((a - 1.0) - (a + 1.0) * cosW0),
          a2 = (a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha
        )
      }
      FilterType.HIGH_PASS -> BiquadCoeffs(
        b0 = (1.0 + cosW0) / 2.0,
        b1 = -(1.0 + cosW0),
        b2 = (1.0 + cosW0) / 2.0,
        a0 = 1.0 + alpha,
        a1 = -2.0 * cosW0,
        a2 = 1.0 - alpha
      )
      FilterType.LOW_PASS -> BiquadCoeffs(
        b0 = (1.0 - cosW0) / 2.0,
        b1 = 1.0 - cosW0,
        b2 = (1.0 - cosW0) / 2.0,
        a0 = 1.0 + alpha,
        a1 = -2.0 * cosW0,
        a2 = 1.0 - alpha
      )
      FilterType.NOTCH -> BiquadCoeffs(
        b0 = 1.0,
        b1 = -2.0 * cosW0,
        b2 = 1.0,
        a0 = 1.0 + alpha,
        a1 = -2.0 * cosW0,
        a2 = 1.0 - alpha
      )
    }
  }

  /**
   * Computes bass and treble shelf boosts (dB) for ISO 226-inspired loudness compensation
   * based on real device media volume fraction [0f..1f].
   * Boosts slightly at low volume and fades smoothly to 0 dB at high volume (>= 0.85).
   */
  fun loudnessBoosts(settings: LoudnessSettings, volumeFraction: Float): Pair<Float, Float> {
    if (!settings.enabled) return 0f to 0f
    val v = volumeFraction.coerceIn(0f, 1f)
    val attenuationFactor = ((0.85f - v) / 0.85f).coerceIn(0f, 1f)
    // Gentle non-linear taper so quiet listening gets rich warmth without muddiness.
    val shaped = attenuationFactor.toDouble().pow(1.25).toFloat() * settings.intensity.coerceIn(0f, 1.5f)
    val bassBoost = (shaped * 5.0f).coerceIn(0f, 6.5f)
    val trebleBoost = (shaped * 2.5f).coerceIn(0f, 3.5f)
    return bassBoost to trebleBoost
  }

  /** Combined dB contribution of HPF (2nd-order Butterworth, Q=0.707) + Loudness Compensation. */
  fun utilityStagesDb(
    freqHz: Double,
    highPass: HighPassSettings,
    loudnessBassDb: Float,
    loudnessTrebleDb: Float
  ): Double {
    var total = 0.0
    if (highPass.enabled) {
      total += singleFilterDb(
        freqHz = freqHz,
        centerHz = highPass.cutoffHz.toDouble().coerceIn(18.0, 400.0),
        gainDb = 0.0,
        q = 0.7071,
        type = FilterType.HIGH_PASS
      )
    }
    if (loudnessBassDb > 0.01f) {
      total += singleFilterDb(
        freqHz = freqHz,
        centerHz = 95.0,
        gainDb = loudnessBassDb.toDouble(),
        q = 0.7071,
        type = FilterType.LOW_SHELF
      )
    }
    if (loudnessTrebleDb > 0.01f) {
      total += singleFilterDb(
        freqHz = freqHz,
        centerHz = 9500.0,
        gainDb = loudnessTrebleDb.toDouble(),
        q = 0.7071,
        type = FilterType.HIGH_SHELF
      )
    }
    return total
  }

  /** Evaluates parametric EQ bands summed at [freqHz]. */
  fun parametricResponseDb(freqHz: Double, bands: List<ParametricBand>): Double {
    var sum = 0.0
    for (band in bands) {
      if (!band.enabled) continue
      sum += singleFilterDb(
        freqHz = freqHz,
        centerHz = band.frequencyHz.toDouble(),
        gainDb = band.gainDb.toDouble(),
        q = band.q.toDouble(),
        type = band.type
      )
    }
    return sum
  }

  /**
   * Evaluates Graphic EQ response smoothly using log-frequency cubic/linear interpolation
   * between adjacent band center frequencies for natural, artifact-free curves.
   */
  fun graphicResponseDb(
    freqHz: Double,
    bandCount: GraphicBandCount,
    gainsDb: List<Float>
  ): Double {
    val centers = FrequencyTables.forCount(bandCount)
    val n = centers.size
    if (n == 0) return 0.0

    val x = ln(freqHz.coerceIn(MIN_FREQ_HZ, MAX_FREQ_HZ))
    val firstLog = ln(centers.first().toDouble())
    val lastLog = ln(centers.last().toDouble())

    if (x <= firstLog) return gainsDb.getOrElse(0) { 0f }.toDouble()
    if (x >= lastLog) return gainsDb.getOrElse(n - 1) { 0f }.toDouble()

    // Find segment containing x.
    var i = 0
    while (i < n - 2 && x > ln(centers[i + 1].toDouble())) {
      i++
    }
    val x0 = ln(centers[i].toDouble())
    val x1 = ln(centers[i + 1].toDouble())
    val y0 = gainsDb.getOrElse(i) { 0f }.toDouble()
    val y1 = gainsDb.getOrElse(i + 1) { 0f }.toDouble()

    val t = ((x - x0) / (x1 - x0)).coerceIn(0.0, 1.0)
    // Smoothstep cosine easing for studio-grade interpolation without overshoot
    val smoothT = 0.5 - 0.5 * cos(PI * t)
    return y0 + (y1 - y0) * smoothT
  }

  /** Full raw combined EQ gain (before auto negative preamp) at [freqHz] for channel (isLeft). */
  fun combinedRawDbAt(
    freqHz: Double,
    state: EqState,
    isLeft: Boolean,
    volumeFraction: Float
  ): Double {
    val (loudBass, loudTreble) = loudnessBoosts(state.loudness, volumeFraction)
    val eqDb = when (state.mode) {
      EqMode.PARAMETRIC -> parametricResponseDb(freqHz, state.parametricBands)
      EqMode.GRAPHIC -> graphicResponseDb(
        freqHz = freqHz,
        bandCount = state.graphicBandCount,
        gainsDb = if (isLeft) state.graphicLeftDb else state.graphicRightDb
      )
    }
    return eqDb + utilityStagesDb(freqHz, state.highPass, loudBass, loudTreble)
  }

  /**
   * Computes exact automatic negative preamp for anti-distortion.
   * Preamp gain ALWAYS equals minus the highest positive EQ boost across the entire
   * audible spectrum (20 Hz - 20 kHz), recalculated live on every change.
   * Returns 0f if peak boost is <= 0 dB.
   */
  fun computeTelemetry(
    state: EqState,
    volumeFraction: Float,
    sampleCount: Int = 200
  ): PreampTelemetry {
    val (loudBass, loudTreble) = loudnessBoosts(state.loudness, volumeFraction)
    if (!state.masterEnabled || state.abBypassActive) {
      return PreampTelemetry(
        leftPreampDb = 0f,
        rightPreampDb = 0f,
        leftRawPeakBoostDb = 0f,
        rightRawPeakBoostDb = 0f,
        loudnessBassBoostDb = loudBass,
        loudnessTrebleBoostDb = loudTreble,
        mediaVolumeFraction = volumeFraction
      )
    }

    val logMin = ln(MIN_FREQ_HZ)
    val logMax = ln(MAX_FREQ_HZ)
    var maxLeft = 0.0
    var maxRight = 0.0

    for (i in 0 until sampleCount) {
      val f = kotlin.math.exp(logMin + (i.toDouble() / (sampleCount - 1)) * (logMax - logMin))
      val l = combinedRawDbAt(f, state, isLeft = true, volumeFraction = volumeFraction)
      if (l > maxLeft) maxLeft = l
      if (state.mode == EqMode.GRAPHIC) {
        val r = combinedRawDbAt(f, state, isLeft = false, volumeFraction = volumeFraction)
        if (r > maxRight) maxRight = r
      } else {
        maxRight = maxLeft
      }
    }

    // Clamp extremely sharp resonance spikes to realistic bounds while never under-attenuating.
    val leftPeak = maxLeft.toFloat().coerceAtLeast(0f)
    val rightPeak = maxRight.toFloat().coerceAtLeast(0f)

    return PreampTelemetry(
      leftPreampDb = if (leftPeak > 0.01f) -leftPeak else 0f,
      rightPreampDb = if (rightPeak > 0.01f) -rightPeak else 0f,
      leftRawPeakBoostDb = leftPeak,
      rightRawPeakBoostDb = rightPeak,
      loudnessBassBoostDb = loudBass,
      loudnessTrebleBoostDb = loudTreble,
      mediaVolumeFraction = volumeFraction
    )
  }

  /** Samples log-spaced response curve points (freqNorm, gainDb) for graph rendering. */
  fun sampleCurve(
    state: EqState,
    volumeFraction: Float,
    isLeft: Boolean,
    includePreamp: Boolean,
    preampDb: Float,
    points: Int = 160
  ): FloatArray {
    val result = FloatArray(points)
    val logMin = ln(MIN_FREQ_HZ)
    val logMax = ln(MAX_FREQ_HZ)
    for (i in 0 until points) {
      val f = kotlin.math.exp(logMin + (i.toDouble() / (points - 1)) * (logMax - logMin))
      val raw = combinedRawDbAt(f, state, isLeft, volumeFraction).toFloat()
      result[i] = if (includePreamp) raw + preampDb else raw
    }
    return result
  }

  /**
   * Generates log-spaced upper cutoff frequencies for DynamicsProcessing Pre-EQ / Post-EQ bands.
   */
  fun dynamicsBandCutoffs(bandCount: Int): FloatArray {
    val cutoffs = FloatArray(bandCount)
    val minHz = 28.0
    val maxHz = 20000.0
    val logMin = ln(minHz)
    val logMax = ln(maxHz)
    for (i in 0 until bandCount) {
      val frac = (i + 1).toDouble() / bandCount
      cutoffs[i] = kotlin.math.exp(logMin + frac * (logMax - logMin)).toFloat()
    }
    cutoffs[bandCount - 1] = 20000f
    return cutoffs
  }

  /**
   * Geometric center frequency of DynamicsProcessing band [index] given [cutoffs].
   */
  fun bandCenterFrequency(index: Int, cutoffs: FloatArray): Double {
    val high = cutoffs[index].toDouble()
    val low = if (index == 0) 20.0 else cutoffs[index - 1].toDouble()
    return sqrt(low * high)
  }
}
