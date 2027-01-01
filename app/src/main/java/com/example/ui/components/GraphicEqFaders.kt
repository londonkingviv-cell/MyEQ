package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ChannelMode
import com.example.model.FrequencyTables
import com.example.model.GraphicBandCount
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.TextMuted
import kotlin.math.abs

/**
 * Horizontal scrollable vertical studio faders supporting 10 / 16 / 32 bands,
 * range -12 dB to +12 dB, double-tap to reset to 0 dB, and Linked / L / R channels.
 */
@Composable
fun GraphicEqFaders(
  bandCount: GraphicBandCount,
  channelMode: ChannelMode,
  leftGainsDb: List<Float>,
  rightGainsDb: List<Float>,
  onBandChange: (index: Int, gainDb: Float) -> Unit,
  modifier: Modifier = Modifier
) {
  val freqs = FrequencyTables.forCount(bandCount)
  val activeGains = if (channelMode == ChannelMode.RIGHT) rightGainsDb else leftGainsDb
  val accentColor = if (channelMode == ChannelMode.RIGHT) StudioAmber else StudioCyan
  val scrollState = rememberScrollState()

  val faderWidth = when (bandCount) {
    GraphicBandCount.TEN -> 44.dp
    GraphicBandCount.SIXTEEN -> 46.dp
    GraphicBandCount.THIRTY_TWO -> 46.dp
  }

  Column(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(16.dp))
      .background(MaterialTheme.colorScheme.surface)
      .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
      .padding(vertical = 12.dp)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(scrollState)
        .padding(horizontal = 8.dp),
      horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
      freqs.forEachIndexed { index, freqHz ->
        val gain = activeGains.getOrElse(index) { 0f }
        VerticalStudioFader(
          freqHz = freqHz,
          gainDb = gain,
          accentColor = accentColor,
          onGainChange = { onBandChange(index, it) },
          modifier = Modifier
            .width(faderWidth)
            .testTag("graphic_fader_${bandCount.count}_$index")
        )
      }
    }

    if (bandCount != GraphicBandCount.TEN) {
      Text(
        text = "Swipe horizontally for all ${bandCount.count} bands • Double-tap fader to zero",
        style = MaterialTheme.typography.labelSmall,
        color = TextMuted,
        textAlign = TextAlign.Center,
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 6.dp)
      )
    } else {
      Text(
        text = "Double-tap any fader to reset to 0.0 dB",
        style = MaterialTheme.typography.labelSmall,
        color = TextMuted,
        textAlign = TextAlign.Center,
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 6.dp)
      )
    }
  }
}

@Composable
private fun VerticalStudioFader(
  freqHz: Float,
  gainDb: Float,
  accentColor: Color,
  onGainChange: (Float) -> Unit,
  modifier: Modifier = Modifier
) {
  val latestOnChange by rememberUpdatedState(onGainChange)
  val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
  val tickColor = MaterialTheme.colorScheme.outline

  Column(
    modifier = modifier,
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Text(
      text = FrequencyTables.formatDbShort(gainDb),
      style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
      color = if (abs(gainDb) > 0.05f) accentColor else TextMuted,
      maxLines = 1
    )

    Box(
      modifier = Modifier
        .height(172.dp)
        .fillMaxWidth()
        .pointerInput(Unit) {
          detectTapGestures(
            onDoubleTap = { latestOnChange(0f) },
            onTap = { offset ->
              val norm = 1f - (offset.y / size.height.toFloat()).coerceIn(0f, 1f)
              latestOnChange(((norm * 24f) - 12f).coerceIn(-12f, 12f))
            }
          )
        }
        .pointerInput(Unit) {
          detectVerticalDragGestures { change, _ ->
            change.consume()
            val norm = 1f - (change.position.y / size.height.toFloat()).coerceIn(0f, 1f)
            latestOnChange(((norm * 24f) - 12f).coerceIn(-12f, 12f))
          }
        }
    ) {
      Canvas(modifier = Modifier.fillMaxWidth().fillMaxHeight().padding(vertical = 10.dp)) {
        val cx = size.width / 2f
        val h = size.height
        val zeroY = h / 2f
        val thumbNorm = ((gainDb + 12f) / 24f).coerceIn(0f, 1f)
        val thumbY = (1f - thumbNorm) * h

        // Center notch & +/-6dB tick marks
        listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
          val y = frac * h
          val halfW = if (frac == 0.5f) 11.dp.toPx() else 6.dp.toPx()
          drawLine(
            color = if (frac == 0.5f) accentColor.copy(alpha = 0.45f) else tickColor.copy(alpha = 0.4f),
            start = Offset(cx - halfW, y),
            end = Offset(cx + halfW, y),
            strokeWidth = 1.dp.toPx()
          )
        }

        // Rail groove
        val railW = 4.dp.toPx()
        drawRoundRect(
          color = trackColor,
          topLeft = Offset(cx - railW / 2f, 0f),
          size = Size(railW, h),
          cornerRadius = CornerRadius(railW / 2f)
        )

        // Active fill bar from 0dB center to thumb
        val fillTop = minOf(zeroY, thumbY)
        val fillHeight = abs(thumbY - zeroY).coerceAtLeast(1f)
        drawRoundRect(
          color = accentColor.copy(alpha = 0.85f),
          topLeft = Offset(cx - railW / 2f, fillTop),
          size = Size(railW, fillHeight),
          cornerRadius = CornerRadius(railW / 2f)
        )

        // Studio fader cap
        val capW = 20.dp.toPx()
        val capH = 12.dp.toPx()
        drawRoundRect(
          color = if (abs(gainDb) > 0.05f) accentColor else Color(0xFF3A4656),
          topLeft = Offset(cx - capW / 2f, thumbY - capH / 2f),
          size = Size(capW, capH),
          cornerRadius = CornerRadius(4.dp.toPx())
        )
        drawLine(
          color = Color(0xFF0B0E12),
          start = Offset(cx - capW * 0.3f, thumbY),
          end = Offset(cx + capW * 0.3f, thumbY),
          strokeWidth = 1.5.dp.toPx()
        )
      }
    }

    Text(
      text = FrequencyTables.formatHz(freqHz),
      style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1
    )
  }
}
