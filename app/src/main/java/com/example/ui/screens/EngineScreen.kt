package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.ActiveEngineType
import com.example.model.EngineCapabilityStatus
import com.example.ui.components.RackCard
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioCoral
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.TextMuted

@Composable
fun EngineScreen(
  status: EngineCapabilityStatus,
  onToggleForegroundService: (Boolean) -> Unit,
  onToggleLegacySession0: (Boolean) -> Unit,
  onToggleTestTone: () -> Unit,
  onRefresh: () -> Unit,
  modifier: Modifier = Modifier
) {
  Column(
    modifier = modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp, vertical = 12.dp),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Column(
      modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("Audio Engine & Sessions", style = MaterialTheme.typography.headlineSmall)
          Text(
            "Hardware capability report, background service & session monitor",
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted
          )
        }
        IconButton(onClick = onRefresh) {
          Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.action_refresh), tint = StudioCyan)
        }
      }

      // Active Engine Card
      val engineAccent = when (status.activeEngine) {
        ActiveEngineType.DYNAMICS_PROCESSING -> StudioEmerald
        ActiveEngineType.LEGACY_FALLBACK -> StudioAmber
        ActiveEngineType.STANDBY -> if (status.supportsDynamicsProcessing) StudioCyan else StudioAmber
      }
      RackCard(borderColor = engineAccent.copy(alpha = 0.55f)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          Box(
            modifier = Modifier
              .size(44.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(engineAccent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
          ) {
            Icon(Icons.Rounded.Memory, contentDescription = null, tint = engineAccent, modifier = Modifier.size(24.dp))
          }
          Column(modifier = Modifier.weight(1f)) {
            Text("ACTIVE DSP ENGINE", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            Text(
              text = when (status.activeEngine) {
                ActiveEngineType.DYNAMICS_PROCESSING -> "DynamicsProcessing (API ${status.apiLevel})"
                ActiveEngineType.LEGACY_FALLBACK -> "Legacy Fallback (Equalizer + BB + LE)"
                ActiveEngineType.STANDBY -> if (status.supportsDynamicsProcessing) "DynamicsProcessing Ready" else "Legacy Fallback Only"
              },
              style = MaterialTheme.typography.titleMedium,
              color = engineAccent
            )
            Text(
              text = if (status.activeEngine == ActiveEngineType.STANDBY) {
                "Waiting for an audio session — open Spotify/YouTube or tap Test Audio below."
              } else {
                "Pre-EQ ${status.maxPreEqBands} bands • MBC 4 bands • Post-EQ 16 bands • Limiter"
              },
              style = MaterialTheme.typography.bodySmall,
              color = TextMuted
            )
          }
        }

        if (status.warningMessage != null) {
          Spacer(Modifier.height(10.dp))
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .background(StudioAmber.copy(alpha = 0.14f))
              .border(1.dp, StudioAmber.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
              .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = StudioAmber, modifier = Modifier.size(18.dp))
            Text(status.warningMessage, style = MaterialTheme.typography.bodySmall, color = StudioAmber)
          }
        }

        Spacer(Modifier.height(12.dp))
        // Honest Device Capability Matrix
        CapabilityRow("DynamicsProcessing (API 28+)", status.supportsDynamicsProcessing && status.activeEngine != ActiveEngineType.LEGACY_FALLBACK)
        CapabilityRow("Pre-EQ & Post-EQ Stages (Up to 32B)", status.supportsDynamicsProcessing && status.activeEngine != ActiveEngineType.LEGACY_FALLBACK)
        CapabilityRow("Independent L/R Stereo Bands", status.supportsDynamicsProcessing && status.activeEngine != ActiveEngineType.LEGACY_FALLBACK)
        CapabilityRow("4-Band Compressor & -1dB Limiter", status.supportsDynamicsProcessing && status.activeEngine != ActiveEngineType.LEGACY_FALLBACK)
        CapabilityRow("Auto Anti-Clipping Preamp", true)
        CapabilityRow("No Ads / No Premium Lock", true)
      }

      // Built-in Real AudioTrack Test Tone Generator
      RackCard {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          Box(
            modifier = Modifier
              .size(40.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(if (status.testTonePlaying) StudioCyan.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainer),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              Icons.Rounded.MusicNote,
              contentDescription = null,
              tint = if (status.testTonePlaying) StudioCyan else TextMuted
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text("Audition Test Synth", style = MaterialTheme.typography.titleSmall)
            Text(
              text = if (status.testTonePlaying) {
                "Playing full-spectrum stereo chord (Session #${status.testToneSessionId ?: "-"})"
              } else {
                "Plays real AudioTrack so you can test EQ, L/R & A/B right now"
              },
              style = MaterialTheme.typography.bodySmall,
              color = TextMuted
            )
          }
          Button(
            onClick = onToggleTestTone,
            colors = ButtonDefaults.buttonColors(
              containerColor = if (status.testTonePlaying) StudioCoral else StudioCyan,
              contentColor = Color(0xFF0B0E12)
            ),
            modifier = Modifier.heightIn(min = 48.dp).testTag("test_tone_button")
          ) {
            Icon(
              imageVector = if (status.testTonePlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
              contentDescription = null,
              modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.size(4.dp))
            Text(if (status.testTonePlaying) "Stop" else "Play")
          }
        }
      }

      // Foreground Service & Legacy Session 0
      RackCard {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
          ) {
            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = StudioCyan, modifier = Modifier.size(20.dp))
            Column {
              Text("Foreground Service", style = MaterialTheme.typography.titleSmall)
              Text("Keeps EQ & session detection alive across other apps", style = MaterialTheme.typography.bodySmall, color = TextMuted)
            }
          }
          Switch(
            checked = status.foregroundServiceRunning,
            onCheckedChange = onToggleForegroundService,
            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF0B0E12), checkedTrackColor = StudioCyan),
            modifier = Modifier.testTag("foreground_service_switch")
          )
        }

        Spacer(Modifier.height(14.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text("Legacy Session 0 Mode", style = MaterialTheme.typography.titleSmall)
            Text(
              "Attempts global mix attachment. Note: Android 9+ may ignore or reject session 0 on some devices.",
              style = MaterialTheme.typography.bodySmall,
              color = TextMuted
            )
          }
          Switch(
            checked = status.legacySession0Enabled,
            onCheckedChange = onToggleLegacySession0,
            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF0B0E12), checkedTrackColor = StudioAmber),
            modifier = Modifier.testTag("legacy_session0_switch")
          )
        }
      }

      // Detected Audio Sessions
      RackCard {
        Text("Active Audio Sessions (${status.activeSessions.size})", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        if (status.activeSessions.isEmpty()) {
          Text(
            "No third-party audio sessions detected yet. Start music playback in another app or use the Audition Test Synth above.",
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted
          )
        } else {
          status.activeSessions.forEach { session ->
            val dotColor = when (session.engineType) {
              ActiveEngineType.DYNAMICS_PROCESSING -> StudioEmerald
              ActiveEngineType.LEGACY_FALLBACK -> StudioAmber
              ActiveEngineType.STANDBY -> StudioCoral
            }
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Box(Modifier.size(8.dp).clip(CircleShape).background(dotColor))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = session.packageName,
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                  text = "Session #${session.sessionId} • ${session.engineType.label}" +
                    if (session.isTestTone) " • Internal Test" else "",
                  style = MaterialTheme.typography.labelSmall,
                  color = TextMuted
                )
                session.errorWarning?.let { warn ->
                  Text(warn, style = MaterialTheme.typography.labelSmall, color = StudioAmber)
                }
              }
            }
          }
        }
      }

      Spacer(Modifier.height(12.dp))
    }
  }
}

@Composable
private fun CapabilityRow(label: String, supported: Boolean) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      Icon(
        imageVector = if (supported) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
        contentDescription = null,
        tint = if (supported) StudioEmerald else StudioAmber,
        modifier = Modifier.size(14.dp)
      )
      Text(
        text = if (supported) "ACTIVE" else "UNAVAILABLE",
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
        color = if (supported) StudioEmerald else StudioAmber
      )
    }
  }
}
