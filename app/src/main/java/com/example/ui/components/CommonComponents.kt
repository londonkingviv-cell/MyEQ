package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.dsp.BiquadMath
import com.example.model.EqPreset
import com.example.model.EqState
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioCoral
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.TextMuted

@Composable
fun RackCard(
  modifier: Modifier = Modifier,
  borderColor: Color = MaterialTheme.colorScheme.outline,
  content: @Composable ColumnScope.() -> Unit
) {
  Column(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(16.dp))
      .background(MaterialTheme.colorScheme.surface)
      .border(1.dp, borderColor, RoundedCornerShape(16.dp))
      .padding(16.dp),
    content = content
  )
}

/**
 * Tactile HOLD-to-compare A/B button.
 * Holding down bypasses EQ/HPF/Compressor/Preamp so user hears original flat sound;
 * releasing immediately restores active EQ.
 */
@Composable
fun HoldAbCompareButton(
  isBypassing: Boolean,
  onPressChanged: (Boolean) -> Unit,
  modifier: Modifier = Modifier
) {
  val latestCallback by rememberUpdatedState(onPressChanged)
  val cd = stringResource(R.string.cd_ab_compare)
  val bgColor = if (isBypassing) StudioCoral else MaterialTheme.colorScheme.surfaceContainerHigh
  val fgColor = if (isBypassing) Color(0xFF0B0E12) else MaterialTheme.colorScheme.onSurface
  val borderColor = if (isBypassing) StudioCoral else MaterialTheme.colorScheme.outline

  Row(
    modifier = modifier
      .heightIn(min = 48.dp)
      .clip(RoundedCornerShape(12.dp))
      .background(bgColor)
      .border(1.dp, borderColor, RoundedCornerShape(12.dp))
      .pointerInput(Unit) {
        awaitEachGesture {
          awaitFirstDown(requireUnconsumed = false)
          latestCallback(true)
          waitForUpOrCancellation()
          latestCallback(false)
        }
      }
      .padding(horizontal = 12.dp)
      .semantics { contentDescription = cd }
      .testTag("ab_compare_button"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp)
  ) {
    Icon(
      imageVector = Icons.AutoMirrored.Rounded.CompareArrows,
      contentDescription = null,
      tint = fgColor,
      modifier = Modifier.size(18.dp)
    )
    Text(
      text = if (isBypassing) stringResource(R.string.action_ab_flat) else stringResource(R.string.action_ab_hold),
      style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
      color = fgColor,
      maxLines = 1
    )
  }
}

@Composable
fun MiniCurvePreview(
  preset: EqPreset,
  isSelected: Boolean,
  modifier: Modifier = Modifier
) {
  val points = remember(preset) {
    val state = EqState(
      mode = preset.mode,
      graphicBandCount = preset.graphicBandCount,
      graphicLeftDb = preset.graphicLeftDb,
      graphicRightDb = preset.graphicRightDb,
      parametricBands = preset.parametricBands,
      highPass = preset.highPass,
      loudness = preset.loudness
    )
    val tele = BiquadMath.computeTelemetry(state, volumeFraction = 0.65f, sampleCount = 60)
    BiquadMath.sampleCurve(
      state = state,
      volumeFraction = 0.65f,
      isLeft = true,
      includePreamp = true,
      preampDb = tele.leftPreampDb,
      points = 48
    )
  }

  val strokeColor = if (isSelected) StudioCyan else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
  val zeroColor = MaterialTheme.colorScheme.outline

  Box(
    modifier = modifier
      .width(68.dp)
      .height(36.dp)
      .clip(RoundedCornerShape(8.dp))
      .background(MaterialTheme.colorScheme.surfaceContainerLowest)
      .border(1.dp, if (isSelected) StudioCyan.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
      .padding(horizontal = 4.dp, vertical = 4.dp)
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      val minDb = -10f
      val maxDb = 6f
      val span = maxDb - minDb
      fun dbToY(db: Float) = ((maxDb - db.coerceIn(minDb, maxDb)) / span) * h

      val zy = dbToY(0f)
      drawLine(zeroColor, Offset(0f, zy), Offset(w, zy), strokeWidth = 1f)

      val path = Path()
      points.forEachIndexed { idx, db ->
        val x = (idx.toFloat() / (points.size - 1)) * w
        val y = dbToY(db)
        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
      }
      drawPath(path, strokeColor, style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
  }
}

@Composable
fun SignalChainStrip(
  state: EqState,
  preampDb: Float,
  modifier: Modifier = Modifier
) {
  val scrollState = rememberScrollState()
  val stages = listOf(
    Triple("PREAMP", if (preampDb < -0.05f) String.format(java.util.Locale.US, "%.1fdB", preampDb) else "0dB", StudioAmber),
    Triple("EQ", state.mode.label.take(4).uppercase(), StudioCyan),
    Triple("HPF", if (state.highPass.enabled) "${state.highPass.cutoffHz.toInt()}Hz" else "OFF", if (state.highPass.enabled) StudioCyan else TextMuted),
    Triple("LOUD", if (state.loudness.enabled) "ON" else "OFF", if (state.loudness.enabled) StudioCyan else TextMuted),
    Triple("MBC", if (state.compressor.enabled) "${String.format(java.util.Locale.US, "%.0f", state.compressor.ratio)}:1" else "OFF", if (state.compressor.enabled) StudioEmerald else TextMuted),
    Triple("LIMIT", if (state.limiter.enabled) String.format(java.util.Locale.US, "%.1fdB", state.limiter.ceilingDb) else "OFF", if (state.limiter.enabled) StudioAmber else TextMuted)
  )

  Row(
    modifier = modifier
      .fillMaxWidth()
      .horizontalScroll(scrollState),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp)
  ) {
    stages.forEachIndexed { idx, (label, value, accent) ->
      Column(
        modifier = Modifier
          .clip(RoundedCornerShape(10.dp))
          .background(MaterialTheme.colorScheme.surfaceContainer)
          .border(1.dp, accent.copy(alpha = if (accent == TextMuted) 0.25f else 0.55f), RoundedCornerShape(10.dp))
          .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
          color = TextMuted
        )
        Text(
          text = value,
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
          color = accent
        )
      }
      if (idx < stages.lastIndex) {
        Icon(
          imageVector = Icons.Rounded.ChevronRight,
          contentDescription = null,
          tint = TextMuted,
          modifier = Modifier.size(14.dp)
        )
      }
    }
  }
}

@Composable
fun NumericStepperRow(
  label: String,
  valueText: String,
  onDecrement: () -> Unit,
  onIncrement: () -> Unit,
  modifier: Modifier = Modifier,
  valueColor: Color = StudioCyan
) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .background(MaterialTheme.colorScheme.surfaceContainer),
    verticalAlignment = Alignment.CenterVertically
  ) {
    IconButton(onClick = onDecrement) {
      Icon(Icons.Rounded.Remove, contentDescription = "Decrease $label", modifier = Modifier.size(18.dp))
    }
    Column(
      modifier = Modifier.weight(1f),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = TextMuted
      )
      Text(
        text = valueText,
        style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
        color = valueColor
      )
    }
    IconButton(onClick = onIncrement) {
      Icon(Icons.Rounded.Add, contentDescription = "Increase $label", modifier = Modifier.size(18.dp))
    }
  }
}
