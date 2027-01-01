package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.dsp.BiquadMath
import com.example.model.ChannelMode
import com.example.model.EqMode
import com.example.model.EqState
import com.example.model.FilterType
import com.example.model.FrequencyTables
import com.example.model.PreampTelemetry
import com.example.ui.theme.MonoFont
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioCoral
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.TextMuted
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Interactive high-precision frequency response curve graph.
 * Shows the REAL combined curve including automatic negative preamp,
 * a subtle dashed ghost curve before preamp, limiter ceiling line,
 * and draggable Parametric EQ nodes (Horizontal = log Hz, Vertical = dB).
 */
@Composable
fun ResponseCurveGraph(
  state: EqState,
  telemetry: PreampTelemetry,
  selectedBandId: Int?,
  onSelectBand: (Int) -> Unit,
  onDragBand: (bandId: Int, freqHz: Float, gainDb: Float) -> Unit,
  modifier: Modifier = Modifier
) {
  val cd = stringResource(R.string.cd_eq_curve_graph)
  val textMeasurer = rememberTextMeasurer()

  val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
  val zeroLineColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
  val bgTop = MaterialTheme.colorScheme.surfaceContainerLowest
  val bgBottom = MaterialTheme.colorScheme.surface
  val borderColor = MaterialTheme.colorScheme.outline
  val labelStyle = TextStyle(
    fontFamily = MonoFont,
    fontSize = 9.sp,
    color = TextMuted
  )
  val nodeNumberStyle = TextStyle(
    fontFamily = MonoFont,
    fontSize = 9.sp,
    fontWeight = FontWeight.Bold,
    color = Color(0xFF0B0E12)
  )

  val latestState by rememberUpdatedState(state)
  val latestOnSelect by rememberUpdatedState(onSelectBand)
  val latestOnDrag by rememberUpdatedState(onDragBand)
  var draggingBandId by remember { mutableStateOf<Int?>(null) }

  val minDb = -15f
  val maxDb = 15f
  val dbSpan = maxDb - minDb

  val rawLeftCurve = remember(state, telemetry.mediaVolumeFraction) {
    BiquadMath.sampleCurve(
      state = state,
      volumeFraction = telemetry.mediaVolumeFraction,
      isLeft = true,
      includePreamp = false,
      preampDb = 0f,
      points = 160
    )
  }
  val combinedLeftCurve = remember(state, telemetry) {
    BiquadMath.sampleCurve(
      state = state,
      volumeFraction = telemetry.mediaVolumeFraction,
      isLeft = true,
      includePreamp = true,
      preampDb = telemetry.leftPreampDb,
      points = 160
    )
  }
  val showSeparateRight = state.mode == EqMode.GRAPHIC && (
    state.channelMode == ChannelMode.RIGHT ||
      state.graphicLeftDb.zip(state.graphicRightDb).any { abs(it.first - it.second) > 0.05f }
    )
  val combinedRightCurve = remember(state, telemetry, showSeparateRight) {
    if (!showSeparateRight) null
    else BiquadMath.sampleCurve(
      state = state,
      volumeFraction = telemetry.mediaVolumeFraction,
      isLeft = false,
      includePreamp = true,
      preampDb = telemetry.rightPreampDb,
      points = 160
    )
  }

  Box(
    modifier = modifier
      .fillMaxWidth()
      .height(226.dp)
      .clip(RoundedCornerShape(16.dp))
      .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
      .border(1.dp, if (state.abBypassActive) StudioCoral.copy(alpha = 0.7f) else borderColor, RoundedCornerShape(16.dp))
      .semantics { contentDescription = cd }
  ) {
    Canvas(
      modifier = Modifier
        .fillMaxSize()
        .padding(start = 32.dp, end = 12.dp, top = 12.dp, bottom = 22.dp)
        .pointerInput(Unit) {
          awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val s = latestState
            if (s.mode != EqMode.PARAMETRIC || !s.masterEnabled || s.abBypassActive) return@awaitEachGesture

            val w = size.width.toFloat().coerceAtLeast(1f)
            val h = size.height.toFloat().coerceAtLeast(1f)
            val hitRadiusPx = 30.dp.toPx()

            fun bandPos(freqHz: Float, gainDb: Float): Offset {
              val x = BiquadMath.freqToNormalized(freqHz) * w
              val y = ((maxDb - gainDb.coerceIn(-12f, 12f)) / dbSpan) * h
              return Offset(x, y)
            }

            // Pick closest parametric node within generous touch radius.
            val hit = s.parametricBands.minByOrNull { b ->
              val visualGain = if (b.type == FilterType.HIGH_PASS || b.type == FilterType.LOW_PASS || b.type == FilterType.NOTCH) 0f else b.gainDb
              val p = bandPos(b.frequencyHz, visualGain)
              hypot(down.position.x - p.x, down.position.y - p.y)
            }

            val hitDist = hit?.let { b ->
              val visualGain = if (b.type == FilterType.HIGH_PASS || b.type == FilterType.LOW_PASS || b.type == FilterType.NOTCH) 0f else b.gainDb
              val p = bandPos(b.frequencyHz, visualGain)
              hypot(down.position.x - p.x, down.position.y - p.y)
            } ?: Float.MAX_VALUE

            if (hit == null || hitDist > hitRadiusPx) return@awaitEachGesture

            down.consume()
            draggingBandId = hit.id
            latestOnSelect(hit.id)

            while (true) {
              val event = awaitPointerEvent()
              val change = event.changes.firstOrNull { it.id == down.id } ?: break
              if (!change.pressed) {
                change.consume()
                break
              }
              change.consume()
              val xNorm = (change.position.x / w).coerceIn(0f, 1f)
              val newFreq = BiquadMath.normalizedToFreq(xNorm)
              val newGain = (maxDb - (change.position.y / h) * dbSpan).coerceIn(-12f, 12f)
              latestOnDrag(hit.id, newFreq, newGain)
            }
            draggingBandId = null
          }
        }
    ) {
      val w = size.width
      val h = size.height

      fun dbToY(db: Float): Float = ((maxDb - db.coerceIn(minDb, maxDb)) / dbSpan) * h
      fun freqToX(freq: Float): Float = BiquadMath.freqToNormalized(freq) * w

      // Vertical frequency grid lines
      val gridFreqs = listOf(20f, 50f, 100f, 250f, 500f, 1000f, 2000f, 5000f, 10000f, 20000f)
      gridFreqs.forEach { f ->
        val x = freqToX(f)
        drawLine(
          color = gridColor,
          start = Offset(x, 0f),
          end = Offset(x, h),
          strokeWidth = 1f
        )
        val txt = FrequencyTables.formatHz(f)
        val measured = textMeasurer.measure(txt, labelStyle)
        drawText(
          textLayoutResult = measured,
          topLeft = Offset(
            (x - measured.size.width / 2f).coerceIn(0f, w - measured.size.width),
            h + 5.dp.toPx()
          )
        )
      }

      // Horizontal dB grid lines
      val gridDbs = listOf(12f, 6f, 0f, -6f, -12f)
      gridDbs.forEach { db ->
        val y = dbToY(db)
        val isZero = db == 0f
        drawLine(
          color = if (isZero) zeroLineColor else gridColor,
          start = Offset(0f, y),
          end = Offset(w, y),
          strokeWidth = if (isZero) 1.5f else 1f
        )
        val label = if (db > 0f) "+${db.toInt()}" else db.toInt().toString()
        val measured = textMeasurer.measure(label, labelStyle)
        drawText(
          textLayoutResult = measured,
          topLeft = Offset(
            -measured.size.width - 6.dp.toPx(),
            y - measured.size.height / 2f
          )
        )
      }

      // Limiter ceiling line (-1.0 dB default) when active
      if (state.limiter.enabled && state.masterEnabled && !state.abBypassActive) {
        val limY = dbToY(state.limiter.ceilingDb)
        drawLine(
          color = StudioAmber.copy(alpha = 0.7f),
          start = Offset(0f, limY),
          end = Offset(w, limY),
          strokeWidth = 1.2f,
          pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
        )
      }

      val isBypassed = !state.masterEnabled || state.abBypassActive

      if (isBypassed) {
        val flatY = dbToY(0f)
        drawLine(
          color = if (state.abBypassActive) StudioCoral else TextMuted,
          start = Offset(0f, flatY),
          end = Offset(w, flatY),
          strokeWidth = 3f,
          cap = StrokeCap.Round
        )
      } else {
        // 1. Subtle dashed raw curve (WITHOUT preamp) so user visually sees anti-clipping pull-down
        if (telemetry.leftPreampDb < -0.1f) {
          val rawPath = Path()
          rawLeftCurve.forEachIndexed { idx, db ->
            val x = (idx.toFloat() / (rawLeftCurve.size - 1)) * w
            val y = dbToY(db)
            if (idx == 0) rawPath.moveTo(x, y) else rawPath.lineTo(x, y)
          }
          drawPath(
            path = rawPath,
            color = StudioAmber.copy(alpha = 0.42f),
            style = Stroke(
              width = 1.5.dp.toPx(),
              cap = StrokeCap.Round,
              pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
            )
          )
        }

        // 2. Right channel curve when Graphic EQ is unlinked
        combinedRightCurve?.let { rightPts ->
          val rightPath = Path()
          rightPts.forEachIndexed { idx, db ->
            val x = (idx.toFloat() / (rightPts.size - 1)) * w
            val y = dbToY(db)
            if (idx == 0) rightPath.moveTo(x, y) else rightPath.lineTo(x, y)
          }
          drawPath(
            path = rightPath,
            color = StudioAmber.copy(alpha = 0.9f),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
          )
        }

        // 3. Combined Left/Linked curve WITH automatic negative preamp + glowing fill
        val curvePath = Path()
        val fillPath = Path()
        val zeroY = dbToY(0f)
        fillPath.moveTo(0f, zeroY)
        combinedLeftCurve.forEachIndexed { idx, db ->
          val x = (idx.toFloat() / (combinedLeftCurve.size - 1)) * w
          val y = dbToY(db)
          if (idx == 0) curvePath.moveTo(x, y) else curvePath.lineTo(x, y)
          fillPath.lineTo(x, y)
        }
        fillPath.lineTo(w, zeroY)
        fillPath.close()

        drawPath(
          path = fillPath,
          brush = Brush.verticalGradient(
            colors = listOf(
              StudioCyan.copy(alpha = 0.28f),
              StudioCyan.copy(alpha = 0.04f)
            ),
            startY = 0f,
            endY = h
          )
        )
        // Subtle glow understroke
        drawPath(
          path = curvePath,
          color = StudioCyan.copy(alpha = 0.24f),
          style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
          path = curvePath,
          color = StudioCyan,
          style = Stroke(width = 2.3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
      }

      // 4. Draggable Parametric EQ nodes
      if (state.mode == EqMode.PARAMETRIC && !isBypassed) {
        state.parametricBands.forEach { band ->
          val visualGain = if (band.type == FilterType.HIGH_PASS || band.type == FilterType.LOW_PASS || band.type == FilterType.NOTCH) {
            0f
          } else {
            band.gainDb
          }
          val cx = freqToX(band.frequencyHz)
          val cy = dbToY(visualGain)
          val isSelected = band.id == selectedBandId
          val isDragging = band.id == draggingBandId

          val nodeColor = when {
            !band.enabled -> TextMuted.copy(alpha = 0.5f)
            isDragging -> Color.White
            isSelected -> StudioCyan
            else -> StudioCyan.copy(alpha = 0.85f)
          }

          if (isSelected || isDragging) {
            drawCircle(
              color = StudioCyan.copy(alpha = if (isDragging) 0.35f else 0.22f),
              radius = if (isDragging) 18.dp.toPx() else 14.dp.toPx(),
              center = Offset(cx, cy)
            )
          }

          drawCircle(
            color = nodeColor,
            radius = if (isSelected) 9.dp.toPx() else 7.dp.toPx(),
            center = Offset(cx, cy)
          )

          val numLayout = textMeasurer.measure(band.id.toString(), nodeNumberStyle)
          drawText(
            textLayoutResult = numLayout,
            topLeft = Offset(cx - numLayout.size.width / 2f, cy - numLayout.size.height / 2f)
          )
        }
      }
    }

    // Status corner pill inside graph
    val cornerLabel = when {
      state.abBypassActive -> "A/B: ORIGINAL FLAT"
      !state.masterEnabled -> "EQ BYPASSED"
      draggingBandId != null -> {
        val band = state.parametricBands.firstOrNull { it.id == draggingBandId }
        if (band != null) {
          "B${band.id} • ${FrequencyTables.formatHzFull(band.frequencyHz)} • ${FrequencyTables.formatDb(band.gainDb)}"
        } else "ADJUSTING"
      }
      state.mode == EqMode.PARAMETRIC -> "DRAG NODES • W/ PREAMP"
      showSeparateRight -> "L (CYAN) / R (AMBER)"
      else -> "COMBINED W/ PREAMP"
    }
    Box(
      modifier = Modifier
        .align(Alignment.TopEnd)
        .padding(top = 8.dp, end = 10.dp)
        .clip(RoundedCornerShape(6.dp))
        .background(
          if (state.abBypassActive) StudioCoral.copy(alpha = 0.22f)
          else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
        )
        .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
      Text(
        text = cornerLabel,
        style = MaterialTheme.typography.labelSmall,
        color = if (state.abBypassActive) StudioCoral else MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
  }
}
