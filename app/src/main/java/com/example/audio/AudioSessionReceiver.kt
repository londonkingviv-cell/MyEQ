package com.example.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.audiofx.AudioEffect

/**
 * Listens for third-party media apps opening or closing audio sessions
 * (e.g., Spotify, YouTube Music, Plex, VLC, podcasts) and binds the MyEQ engine automatically.
 */
class AudioSessionReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context?, intent: Intent?) {
    if (context == null || intent == null) return
    val action = intent.action ?: return
    val sessionId = intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, -1)
    val packageName = intent.getStringExtra(AudioEffect.EXTRA_PACKAGE_NAME) ?: "External Audio App"
    if (sessionId < 0) return

    val controller = AudioEngineController.get(context)
    when (action) {
      AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION -> {
        controller.openAudioSession(sessionId = sessionId, packageName = packageName)
      }
      AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION -> {
        controller.closeAudioSession(sessionId = sessionId)
      }
    }
  }
}
