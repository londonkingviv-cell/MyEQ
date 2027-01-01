package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.myEqDataStore: DataStore<Preferences> by preferencesDataStore(name = "myeq_prefs")

data class EnginePrefs(
  val lastStateJson: String? = null,
  val autoSwitchByOutput: Boolean = true,
  val legacySession0Enabled: Boolean = false,
  val foregroundServiceWanted: Boolean = true
)

class EqPreferences(private val context: Context) {
  private val keyLastStateJson = stringPreferencesKey("last_state_json")
  private val keyAutoSwitch = booleanPreferencesKey("auto_switch_by_output")
  private val keyLegacySession0 = booleanPreferencesKey("legacy_session_0")
  private val keyForegroundWanted = booleanPreferencesKey("foreground_service_wanted")

  val prefs: Flow<EnginePrefs> = context.myEqDataStore.data.map { p ->
    EnginePrefs(
      lastStateJson = p[keyLastStateJson],
      autoSwitchByOutput = p[keyAutoSwitch] ?: true,
      legacySession0Enabled = p[keyLegacySession0] ?: false,
      foregroundServiceWanted = p[keyForegroundWanted] ?: true
    )
  }

  suspend fun saveLastStateJson(json: String) {
    context.myEqDataStore.edit { it[keyLastStateJson] = json }
  }

  suspend fun setAutoSwitchByOutput(enabled: Boolean) {
    context.myEqDataStore.edit { it[keyAutoSwitch] = enabled }
  }

  suspend fun setLegacySession0Enabled(enabled: Boolean) {
    context.myEqDataStore.edit { it[keyLegacySession0] = enabled }
  }

  suspend fun setForegroundServiceWanted(wanted: Boolean) {
    context.myEqDataStore.edit { it[keyForegroundWanted] = wanted }
  }
}
