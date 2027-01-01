package com.example.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.audiofx.AudioEffect
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

/**
 * Foreground service keeping the DynamicsProcessing engine, audio session receiver,
 * and output device auto-switching active when the user switches to music/video apps.
 */
class EqualizerService : Service() {

  private var dynamicReceiver: AudioSessionReceiver? = null

  override fun onCreate() {
    super.onCreate()
    createNotificationChannel()
    registerDynamicSessionReceiver()
    AudioEngineController.get(this).setForegroundServiceRunning(true)
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_STOP -> {
        stopSelf()
        return START_NOT_STICKY
      }
      ACTION_TOGGLE_BYPASS -> {
        val controller = AudioEngineController.get(this)
        controller.updateEqState { it.copy(masterEnabled = !it.masterEnabled) }
      }
    }

    val notification = buildNotification()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      startForeground(
        NOTIFICATION_ID,
        notification,
        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
      )
    } else {
      startForeground(NOTIFICATION_ID, notification)
    }
    AudioEngineController.get(this).setForegroundServiceRunning(true)
    return START_STICKY
  }

  override fun onDestroy() {
    dynamicReceiver?.let {
      runCatching { unregisterReceiver(it) }
    }
    dynamicReceiver = null
    AudioEngineController.get(this).setForegroundServiceRunning(false)
    super.onDestroy()
  }

  override fun onBind(intent: Intent?): IBinder? = null

  private fun registerDynamicSessionReceiver() {
    if (dynamicReceiver != null) return
    val receiver = AudioSessionReceiver()
    val filter = IntentFilter().apply {
      addAction(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION)
      addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
    } else {
      registerReceiver(receiver, filter)
    }
    dynamicReceiver = receiver
  }

  private fun createNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val channel = NotificationChannel(
        CHANNEL_ID,
        getString(R.string.engine_notification_channel),
        NotificationManager.IMPORTANCE_LOW
      ).apply {
        description = "Keeps MyEQ audio processing active in the background"
        setShowBadge(false)
      }
      val nm = getSystemService(NotificationManager::class.java)
      nm.createNotificationChannel(channel)
    }
  }

  private fun buildNotification(): Notification {
    val openIntent = PendingIntent.getActivity(
      this,
      0,
      Intent(this, MainActivity::class.java),
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
    val stopIntent = PendingIntent.getService(
      this,
      1,
      Intent(this, EqualizerService::class.java).apply { action = ACTION_STOP },
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    val controller = AudioEngineController.get(this)
    val activeName = controller.eqState.value.activePresetName
    val engineLabel = controller.status.value.activeEngine.label

    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.mipmap.ic_launcher)
      .setContentTitle(getString(R.string.engine_notification_title))
      .setContentText("$activeName • $engineLabel")
      .setOngoing(true)
      .setContentIntent(openIntent)
      .addAction(0, "Stop", stopIntent)
      .setPriority(NotificationCompat.PRIORITY_LOW)
      .build()
  }

  companion object {
    private const val CHANNEL_ID = "myeq_engine_channel"
    private const val NOTIFICATION_ID = 4201
    const val ACTION_START = "com.example.myeq.START"
    const val ACTION_STOP = "com.example.myeq.STOP"
    const val ACTION_TOGGLE_BYPASS = "com.example.myeq.TOGGLE_BYPASS"

    fun start(context: Context) {
      val intent = Intent(context, EqualizerService::class.java).apply { action = ACTION_START }
      ContextCompat.startForegroundService(context, intent)
    }

    fun stop(context: Context) {
      val intent = Intent(context, EqualizerService::class.java).apply { action = ACTION_STOP }
      context.stopService(intent)
    }
  }
}
