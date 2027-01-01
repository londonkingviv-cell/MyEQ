package com.example

import android.app.Application
import com.example.audio.AudioEngineController
import com.example.data.EqDatabase
import com.example.data.EqPreferences
import com.example.data.EqRepository

class MyEqApplication : Application() {
  lateinit var repository: EqRepository
    private set

  lateinit var engineController: AudioEngineController
    private set

  override fun onCreate() {
    super.onCreate()
    val db = EqDatabase.get(this)
    val prefs = EqPreferences(this)
    repository = EqRepository(db.presetDao(), prefs)
    engineController = AudioEngineController.get(this)
  }
}
