package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/**
 * Generates a warm, full-spectrum stereo harmonic synth pad via AudioTrack so users
 * can immediately hear EQ, HPF, Loudness, Compressor, Limiter, L/R pan, and A/B Compare
 * with zero external music app required. Exposes a real AudioTrack session ID.
 */
class TestToneGenerator(
  private val onSessionChanged: (sessionId: Int?) -> Unit
) {
  private val sampleRate = 48000
  private var track: AudioTrack? = null
  private var renderJob: Job? = null
  private val scope = CoroutineScope(Dispatchers.Default)

  val isPlaying: Boolean
    get() = renderJob?.isActive == true

  val currentSessionId: Int?
    get() = track?.audioSessionId?.takeIf { it > 0 }

  fun start() {
    if (isPlaying) return

    val minBuf = AudioTrack.getMinBufferSize(
      sampleRate,
      AudioFormat.CHANNEL_OUT_STEREO,
      AudioFormat.ENCODING_PCM_16BIT
    ).coerceAtLeast(4096)

    val audioTrack = AudioTrack.Builder()
      .setAudioAttributes(
        AudioAttributes.Builder()
          .setUsage(AudioAttributes.USAGE_MEDIA)
          .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
          .build()
      )
      .setAudioFormat(
        AudioFormat.Builder()
          .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
          .setSampleRate(sampleRate)
          .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
          .build()
      )
      .setBufferSizeInBytes(minBuf * 2)
      .setTransferMode(AudioTrack.MODE_STREAM)
      .build()

    track = audioTrack
    val sessionId = audioTrack.audioSessionId
    onSessionChanged(sessionId)
    audioTrack.play()

    renderJob = scope.launch {
      // Full-spectrum gentle harmonic bed covering sub-bass (55Hz), warmth (110/220Hz),
      // mids (440/660Hz), vocal clarity (2.2kHz), and air/shimmer (6.6k/10kHz).
      val freqs = doubleArrayOf(55.0, 110.0, 164.81, 220.0, 329.63, 440.0, 659.25, 2200.0, 6600.0, 10000.0)
      val amps = doubleArrayOf(0.20, 0.16, 0.11, 0.12, 0.09, 0.08, 0.06, 0.04, 0.03, 0.022)
      val phases = DoubleArray(freqs.size)
      val chunkFrames = 1024
      val pcm = ShortArray(chunkFrames * 2)
      var lfoPhase = 0.0

      while (isActive) {
        for (frame in 0 until chunkFrames) {
          lfoPhase += 2.0 * PI * 0.25 / sampleRate
          if (lfoPhase > 2.0 * PI) lfoPhase -= 2.0 * PI
          val pulse = 0.85 + 0.15 * sin(lfoPhase)

          var sampleL = 0.0
          var sampleR = 0.0
          for (h in freqs.indices) {
            phases[h] += 2.0 * PI * freqs[h] / sampleRate
            if (phases[h] > 2.0 * PI) phases[h] -= 2.0 * PI
            val v = sin(phases[h]) * amps[h]
            // Gentle stereo width so Left/Right graphic faders are immediately audible.
            val pan = if (h % 2 == 0) 0.62 else 0.38
            sampleL += v * pan * 1.4
            sampleR += v * (1.0 - pan) * 1.4
          }

          val outL = (sampleL * pulse).coerceIn(-0.95, 0.95)
          val outR = (sampleR * pulse).coerceIn(-0.95, 0.95)
          pcm[frame * 2] = (outL * Short.MAX_VALUE).toInt().toShort()
          pcm[frame * 2 + 1] = (outR * Short.MAX_VALUE).toInt().toShort()
        }
        val written = audioTrack.write(pcm, 0, pcm.size)
        if (written < 0) break
      }
    }
  }

  fun stop() {
    val job = renderJob
    renderJob = null
    job?.cancel()
    val oldTrack = track
    track = null
    runCatching {
      oldTrack?.pause()
      oldTrack?.flush()
      oldTrack?.release()
    }
    onSessionChanged(null)
  }
}
