package com.example.audio

import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import com.example.dsp.BiquadMath
import com.example.model.ActiveEngineType
import com.example.model.EqMode
import com.example.model.EqState
import com.example.model.PreampTelemetry
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Abstraction for a real Android audio effect chain bound to a single audioSessionId.
 */
interface SessionAudioEngine {
  val sessionId: Int
  val engineType: ActiveEngineType
  val maxPreEqBands: Int
  val warningMessage: String?

  fun apply(state: EqState, telemetry: PreampTelemetry)
  fun release()
}

object AudioEngineFactory {
  private const val TAG = "MyEqEngineFactory"

  fun createForSession(sessionId: Int): Result<SessionAudioEngine> {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      // Try 32 bands first for true 1:1 32-band Graphic & high-res Parametric curves,
      // then fall back to 16 / 10 bands if a vendor HAL enforces a lower limit.
      for (preBands in listOf(32, 16, 10)) {
        val attempt = runCatching {
          DynamicsProcessingEngine(sessionId = sessionId, preEqBandCount = preBands)
        }
        if (attempt.isSuccess) {
          return attempt
        } else {
          Log.w(TAG, "DynamicsProcessing($preBands bands) failed on session $sessionId: ${attempt.exceptionOrNull()?.message}")
        }
      }
    }

    // Fall back cleanly to Equalizer + BassBoost + LoudnessEnhancer.
    return runCatching {
      LegacyFallbackEngine(sessionId = sessionId)
    }
  }
}

/**
 * Primary engine for Android 9+ (API 28+) using android.media.audiofx.DynamicsProcessing.
 * Pipeline: Input Gain (anti-clipping negative preamp) -> Pre-EQ (Graphic/Parametric, independent L/R)
 * -> Multi-Band Compressor (4-band gentle compressor with auto makeup) -> Post-EQ (HPF + Loudness Compensation)
 * -> Limiter (-1.0 dB ceiling, 1ms attack, 100ms release).
 */
@RequiresApi(Build.VERSION_CODES.P)
class DynamicsProcessingEngine(
  override val sessionId: Int,
  private val preEqBandCount: Int = 32
) : SessionAudioEngine {

  override val engineType: ActiveEngineType = ActiveEngineType.DYNAMICS_PROCESSING
  override val maxPreEqBands: Int = preEqBandCount
  override val warningMessage: String? =
    if (preEqBandCount < 32) {
      "Device HAL capped Pre-EQ to $preEqBandCount bands instead of 32."
    } else {
      null
    }

  private val postEqBandCount = 16
  private val mbcBandCount = 4
  private val mbcCutoffs = floatArrayOf(120f, 800f, 4500f, 20000f)

  private val preCutoffs = BiquadMath.dynamicsBandCutoffs(preEqBandCount)
  private val postCutoffs = BiquadMath.dynamicsBandCutoffs(postEqBandCount)

  private val dp: DynamicsProcessing = run {
    val config = DynamicsProcessing.Config.Builder(
      DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
      2, // stereo: independent Left (0) and Right (1)
      true, preEqBandCount,
      true, mbcBandCount,
      true, postEqBandCount,
      true
    ).build()
    DynamicsProcessing(0, sessionId, config).apply {
      enabled = true
    }
  }

  private val leftPreEq = DynamicsProcessing.Eq(true, true, preEqBandCount)
  private val rightPreEq = DynamicsProcessing.Eq(true, true, preEqBandCount)
  private val postEq = DynamicsProcessing.Eq(true, true, postEqBandCount)
  private val mbc = DynamicsProcessing.Mbc(true, false, mbcBandCount)

  init {
    // Initialize band cutoffs once.
    for (i in 0 until preEqBandCount) {
      leftPreEq.setBand(i, DynamicsProcessing.EqBand(true, preCutoffs[i], 0f))
      rightPreEq.setBand(i, DynamicsProcessing.EqBand(true, preCutoffs[i], 0f))
    }
    for (i in 0 until postEqBandCount) {
      postEq.setBand(i, DynamicsProcessing.EqBand(true, postCutoffs[i], 0f))
    }
  }

  override fun apply(state: EqState, telemetry: PreampTelemetry) {
    try {
      val processingActive = state.masterEnabled && !state.abBypassActive
      dp.enabled = processingActive

      if (!processingActive) {
        // Explicit flat reset ensures instant clean A/B comparison on devices that cache gain.
        dp.setInputGainAllChannelsTo(0f)
        return
      }

      // 1. Anti-distortion automatic negative preamp per channel.
      dp.setInputGainbyChannel(0, telemetry.leftPreampDb.coerceIn(-24f, 0f))
      dp.setInputGainbyChannel(1, telemetry.rightPreampDb.coerceIn(-24f, 0f))

      // 2. Pre-EQ: Graphic EQ (10/16/32 bands, L/R or Linked) or Parametric EQ (8+ biquad bands).
      leftPreEq.isEnabled = true
      rightPreEq.isEnabled = true
      for (i in 0 until preEqBandCount) {
        val centerHz = BiquadMath.bandCenterFrequency(i, preCutoffs)
        val gainL: Float
        val gainR: Float
        when (state.mode) {
          EqMode.PARAMETRIC -> {
            val valDb = BiquadMath.parametricResponseDb(centerHz, state.parametricBands)
              .toFloat()
              .coerceIn(-24f, 24f)
            gainL = valDb
            gainR = valDb
          }
          EqMode.GRAPHIC -> {
            gainL = BiquadMath.graphicResponseDb(
              freqHz = centerHz,
              bandCount = state.graphicBandCount,
              gainsDb = state.graphicLeftDb
            ).toFloat().coerceIn(-24f, 24f)
            gainR = BiquadMath.graphicResponseDb(
              freqHz = centerHz,
              bandCount = state.graphicBandCount,
              gainsDb = state.graphicRightDb
            ).toFloat().coerceIn(-24f, 24f)
          }
        }
        leftPreEq.getBand(i).gain = gainL
        rightPreEq.getBand(i).gain = gainR
      }
      dp.setPreEqByChannelIndex(0, leftPreEq)
      dp.setPreEqByChannelIndex(1, rightPreEq)

      // 3. Post-EQ: High-Pass Filter (28Hz default) + volume-reactive Loudness Compensation.
      val postActive = state.highPass.enabled ||
        telemetry.loudnessBassBoostDb > 0.05f ||
        telemetry.loudnessTrebleBoostDb > 0.05f
      postEq.isEnabled = postActive
      for (i in 0 until postEqBandCount) {
        val centerHz = BiquadMath.bandCenterFrequency(i, postCutoffs)
        val gain = if (postActive) {
          BiquadMath.utilityStagesDb(
            freqHz = centerHz,
            highPass = state.highPass,
            loudnessBassDb = telemetry.loudnessBassBoostDb,
            loudnessTrebleDb = telemetry.loudnessTrebleBoostDb
          ).toFloat().coerceIn(-36f, 18f)
        } else {
          0f
        }
        postEq.getBand(i).gain = gain
      }
      dp.setPostEqAllChannelsTo(postEq)

      // 4. Multi-Band Compressor (gentle 4-band compressor with auto makeup gain).
      val comp = state.compressor
      mbc.isEnabled = comp.enabled
      val makeup = comp.makeupGainDb
      for (i in 0 until mbcBandCount) {
        val band = DynamicsProcessing.MbcBand(
          comp.enabled,
          mbcCutoffs[i],
          comp.attackMs.coerceIn(1f, 200f),
          comp.releaseMs.coerceIn(10f, 1000f),
          comp.ratio.coerceIn(1.0f, 20.0f),
          comp.thresholdDb.coerceIn(-60f, 0f),
          6.0f,    // musical soft knee width (dB)
          -90.0f,  // noise gate disabled
          1.0f,    // expander ratio 1:1 (off)
          0.0f,    // preGain
          makeup   // auto makeup gain
        )
        mbc.setBand(i, band)
      }
      dp.setMbcAllChannelsTo(mbc)

      // 5. Limiter (ceiling -1.0dB, attack 1ms, release 100ms, default ON).
      val lim = state.limiter
      val limiter = DynamicsProcessing.Limiter(
        true,
        lim.enabled,
        0,
        lim.attackMs.coerceIn(0.5f, 50f),
        lim.releaseMs.coerceIn(10f, 500f),
        10.0f, // brickwall ratio
        lim.ceilingDb.coerceIn(-12f, 0f),
        0.0f
      )
      dp.setLimiterAllChannelsTo(limiter)
    } catch (e: Exception) {
      Log.e("DynamicsProcessingEng", "Failed to apply settings to session $sessionId: ${e.message}")
    }
  }

  override fun release() {
    runCatching { dp.release() }
  }
}

/**
 * Fallback engine using standard Equalizer + BassBoost + LoudnessEnhancer
 * when DynamicsProcessing is unavailable or rejected by the device HAL.
 */
class LegacyFallbackEngine(override val sessionId: Int) : SessionAudioEngine {

  override val engineType: ActiveEngineType = ActiveEngineType.LEGACY_FALLBACK

  private val equalizer: Equalizer? = runCatching {
    Equalizer(0, sessionId).apply { enabled = true }
  }.getOrNull()

  private val bassBoost: BassBoost? = runCatching {
    BassBoost(0, sessionId).apply { enabled = true }
  }.getOrNull()

  private val loudnessEnhancer: LoudnessEnhancer? = runCatching {
    LoudnessEnhancer(sessionId).apply { enabled = true }
  }.getOrNull()

  override val maxPreEqBands: Int = equalizer?.numberOfBands?.toInt() ?: 0

  override val warningMessage: String =
    "DynamicsProcessing unavailable on this device/session. Using Legacy Fallback " +
      "(Equalizer ${maxPreEqBands} bands + BassBoost + LoudnessEnhancer). " +
      "Independent L/R bands, 28Hz HPF, Multi-Band Compressor, and -1dB Limiter are unavailable in fallback mode."

  override fun apply(state: EqState, telemetry: PreampTelemetry) {
    val active = state.masterEnabled && !state.abBypassActive
    try {
      equalizer?.let { eq ->
        eq.enabled = active
        if (active) {
          val range = eq.bandLevelRange
          val minMb = range[0].toInt()
          val maxMb = range[1].toInt()
          val bands = eq.numberOfBands.toInt()
          for (i in 0 until bands) {
            val centerHz = eq.getCenterFreq(i.toShort()) / 1000.0
            val rawDb = BiquadMath.combinedRawDbAt(
              freqHz = centerHz,
              state = state,
              isLeft = true,
              volumeFraction = telemetry.mediaVolumeFraction
            )
            // Apply preamp offset inside Equalizer level when possible.
            val targetDb = rawDb + telemetry.effectivePreampDb
            val targetMb = (targetDb * 100.0).roundToInt().coerceIn(minMb, maxMb).toShort()
            eq.setBandLevel(i.toShort(), targetMb)
          }
        }
      }

      bassBoost?.let { bb ->
        val strength = if (active && telemetry.loudnessBassBoostDb > 0.2f) {
          (telemetry.loudnessBassBoostDb / 6.0f * 1000f).roundToInt().coerceIn(0, 1000).toShort()
        } else {
          0.toShort()
        }
        bb.enabled = active && strength > 0
        if (bb.enabled) bb.setStrength(strength)
      }

      loudnessEnhancer?.let { le ->
        // Approximate compressor makeup gain cleanly on fallback engine.
        val targetGainDb = if (active && state.compressor.enabled) {
          state.compressor.makeupGainDb
        } else {
          0f
        }
        val gainMb = (targetGainDb * 100f).roundToInt().coerceIn(-1200, 1200)
        le.enabled = active && abs(gainMb) > 10
        if (le.enabled) le.setTargetGain(gainMb)
      }
    } catch (e: Exception) {
      Log.e("LegacyFallbackEngine", "Failed to apply legacy effect on session $sessionId: ${e.message}")
    }
  }

  override fun release() {
    runCatching { equalizer?.release() }
    runCatching { bassBoost?.release() }
    runCatching { loudnessEnhancer?.release() }
  }
}
