package com.example.dsp

import com.example.model.CompressorSettings
import com.example.model.EqMode
import com.example.model.EqPreset
import com.example.model.FilterType
import com.example.model.GraphicBandCount
import com.example.model.HighPassSettings
import com.example.model.LimiterSettings
import com.example.model.LoudnessSettings
import com.example.model.ParametricBand
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

data class AutoEqParseResult(
  val bands: List<ParametricBand>,
  val declaredPreampDb: Float?,
  val warnings: List<String> = emptyList()
)

/**
 * Parses AutoEq / Equalizer APO parametric EQ text files and handles full JSON preset export/import.
 */
object AutoEqParser {

  private val preampRegex = Regex("""(?i)preamp\s*:\s*([+-]?\d+(?:\.\d+)?)\s*db""")
  private val filterRegex = Regex(
    """(?i)filter\s+\d*\s*:\s*(on|off)\s+(pk|peaking|ls|lsc|lsh|hs|hsc|hsh|hp|hpq|lp|lpq|no|notch)\s+fc\s+(\d+(?:\.\d+)?)\s*hz(?:\s+gain\s+([+-]?\d+(?:\.\d+)?)\s*db)?(?:\s+q\s+(\d+(?:\.\d+)?))?"""
  )

  fun parseAutoEqText(raw: String): AutoEqParseResult {
    var declaredPreamp: Float? = null
    val bands = mutableListOf<ParametricBand>()
    val warnings = mutableListOf<String>()

    raw.lineSequence().forEach { line ->
      val trimmed = line.trim()
      if (trimmed.isEmpty() || trimmed.startsWith("#")) return@forEach

      preampRegex.find(trimmed)?.let { match ->
        declaredPreamp = match.groupValues[1].toFloatOrNull()
        return@forEach
      }

      val match = filterRegex.find(trimmed)
      if (match != null) {
        val enabled = match.groupValues[1].equals("ON", ignoreCase = true)
        val typeCode = match.groupValues[2].uppercase(Locale.US)
        val freq = match.groupValues[3].toFloatOrNull() ?: return@forEach
        val gain = match.groupValues[4].toFloatOrNull() ?: 0f
        val q = match.groupValues[5].toFloatOrNull() ?: 0.707f

        val filterType = when (typeCode) {
          "PK", "PEAKING" -> FilterType.BELL
          "LS", "LSC", "LSH" -> FilterType.LOW_SHELF
          "HS", "HSC", "HSH" -> FilterType.HIGH_SHELF
          "HP", "HPQ" -> FilterType.HIGH_PASS
          "LP", "LPQ" -> FilterType.LOW_PASS
          "NO", "NOTCH" -> FilterType.NOTCH
          else -> {
            warnings.add("Unknown filter code '$typeCode', mapped to Bell")
            FilterType.BELL
          }
        }

        bands.add(
          ParametricBand(
            id = bands.size + 1,
            frequencyHz = freq.coerceIn(20f, 20000f),
            gainDb = gain.coerceIn(-12f, 12f),
            q = q.coerceIn(0.3f, 10.0f),
            type = filterType,
            enabled = enabled
          )
        )
      }
    }

    if (declaredPreamp != null) {
      warnings.add("AutoEq preamp (${String.format(Locale.US, "%+.1f dB", declaredPreamp)}) is automatically overridden by MyEQ live anti-clipping preamp.")
    }

    return AutoEqParseResult(
      bands = bands.take(16),
      declaredPreampDb = declaredPreamp,
      warnings = warnings
    )
  }

  /** Serializes a preset to clean AutoEq / Equalizer APO text format. */
  fun toAutoEqText(preset: EqPreset, autoPreampDb: Float): String {
    val sb = StringBuilder()
    sb.appendLine("# MyEQ Export: ${preset.name}")
    sb.appendLine(String.format(Locale.US, "Preamp: %.2f dB", autoPreampDb))
    if (preset.highPass.enabled) {
      sb.appendLine(String.format(Locale.US, "Filter 1: ON HPQ Fc %.1f Hz Q 0.71", preset.highPass.cutoffHz))
    }
    val offset = if (preset.highPass.enabled) 2 else 1
    preset.parametricBands.forEachIndexed { idx, band ->
      val code = when (band.type) {
        FilterType.BELL -> "PK"
        FilterType.LOW_SHELF -> "LSC"
        FilterType.HIGH_SHELF -> "HSC"
        FilterType.HIGH_PASS -> "HPQ"
        FilterType.LOW_PASS -> "LPQ"
        FilterType.NOTCH -> "NO"
      }
      val state = if (band.enabled) "ON" else "OFF"
      sb.appendLine(
        String.format(
          Locale.US,
          "Filter %d: %s %s Fc %.1f Hz Gain %.2f dB Q %.2f",
          idx + offset,
          state,
          code,
          band.frequencyHz,
          band.gainDb,
          band.q
        )
      )
    }
    return sb.toString()
  }

  /** Serializes a full preset including dynamics & graphic EQ to JSON. */
  fun toJson(preset: EqPreset): String {
    val root = JSONObject()
    root.put("format", "myeq-preset-v1")
    root.put("name", preset.name)
    root.put("description", preset.description)
    root.put("mode", preset.mode.name)
    root.put("graphicBandCount", preset.graphicBandCount.name)
    root.put("graphicLeftDb", JSONArray(preset.graphicLeftDb.map { it.toDouble() }))
    root.put("graphicRightDb", JSONArray(preset.graphicRightDb.map { it.toDouble() }))

    val bandsArr = JSONArray()
    preset.parametricBands.forEach { b ->
      bandsArr.put(
        JSONObject().apply {
          put("id", b.id)
          put("frequencyHz", b.frequencyHz.toDouble())
          put("gainDb", b.gainDb.toDouble())
          put("q", b.q.toDouble())
          put("type", b.type.name)
          put("enabled", b.enabled)
        }
      )
    }
    root.put("parametricBands", bandsArr)

    root.put("limiter", JSONObject().apply {
      put("enabled", preset.limiter.enabled)
      put("ceilingDb", preset.limiter.ceilingDb.toDouble())
      put("attackMs", preset.limiter.attackMs.toDouble())
      put("releaseMs", preset.limiter.releaseMs.toDouble())
    })
    root.put("compressor", JSONObject().apply {
      put("enabled", preset.compressor.enabled)
      put("thresholdDb", preset.compressor.thresholdDb.toDouble())
      put("ratio", preset.compressor.ratio.toDouble())
      put("attackMs", preset.compressor.attackMs.toDouble())
      put("releaseMs", preset.compressor.releaseMs.toDouble())
      put("autoMakeup", preset.compressor.autoMakeup)
    })
    root.put("highPass", JSONObject().apply {
      put("enabled", preset.highPass.enabled)
      put("cutoffHz", preset.highPass.cutoffHz.toDouble())
    })
    root.put("loudness", JSONObject().apply {
      put("enabled", preset.loudness.enabled)
      put("intensity", preset.loudness.intensity.toDouble())
    })
    return root.toString(2)
  }

  /** Imports either a MyEQ JSON preset OR an AutoEq text preset transparently. */
  fun importAny(rawContent: String, fallbackName: String = "Imported Preset"): Result<EqPreset> {
    val trimmed = rawContent.trim()
    if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("Preset file is empty"))

    return if (trimmed.startsWith("{")) {
      runCatching { fromJson(trimmed) }
    } else {
      val parsed = parseAutoEqText(trimmed)
      if (parsed.bands.isEmpty()) {
        Result.failure(IllegalArgumentException("No valid AutoEq filter lines found"))
      } else {
        Result.success(
          EqPreset(
            id = "custom_${UUID.randomUUID()}",
            name = fallbackName,
            description = "Imported ${parsed.bands.size} AutoEq parametric filters",
            isBuiltIn = false,
            mode = EqMode.PARAMETRIC,
            parametricBands = parsed.bands
          )
        )
      }
    }
  }

  fun fromJson(json: String): EqPreset {
    val root = JSONObject(json)
    val name = root.optString("name", "Imported Preset").ifBlank { "Imported Preset" }
    val desc = root.optString("description", "Imported MyEQ preset")
    val mode = runCatching { EqMode.valueOf(root.optString("mode")) }.getOrDefault(EqMode.PARAMETRIC)
    val bandCount = runCatching {
      GraphicBandCount.valueOf(root.optString("graphicBandCount"))
    }.getOrDefault(GraphicBandCount.TEN)

    val leftList = readFloatList(root.optJSONArray("graphicLeftDb"), 32)
    val rightList = readFloatList(root.optJSONArray("graphicRightDb"), 32)

    val bandsArr = root.optJSONArray("parametricBands")
    val bands = mutableListOf<ParametricBand>()
    if (bandsArr != null) {
      for (i in 0 until bandsArr.length()) {
        val obj = bandsArr.getJSONObject(i)
        bands.add(
          ParametricBand(
            id = obj.optInt("id", i + 1),
            frequencyHz = obj.optDouble("frequencyHz", 1000.0).toFloat().coerceIn(20f, 20000f),
            gainDb = obj.optDouble("gainDb", 0.0).toFloat().coerceIn(-12f, 12f),
            q = obj.optDouble("q", 1.0).toFloat().coerceIn(0.3f, 10f),
            type = runCatching { FilterType.valueOf(obj.optString("type")) }.getOrDefault(FilterType.BELL),
            enabled = obj.optBoolean("enabled", true)
          )
        )
      }
    }

    val limObj = root.optJSONObject("limiter")
    val limiter = LimiterSettings(
      enabled = limObj?.optBoolean("enabled", true) ?: true,
      ceilingDb = limObj?.optDouble("ceilingDb", -1.0)?.toFloat()?.coerceIn(-12f, 0f) ?: -1.0f,
      attackMs = limObj?.optDouble("attackMs", 1.0)?.toFloat()?.coerceIn(0.5f, 50f) ?: 1.0f,
      releaseMs = limObj?.optDouble("releaseMs", 100.0)?.toFloat()?.coerceIn(10f, 500f) ?: 100.0f
    )

    val compObj = root.optJSONObject("compressor")
    val compressor = CompressorSettings(
      enabled = compObj?.optBoolean("enabled", false) ?: false,
      thresholdDb = compObj?.optDouble("thresholdDb", -18.0)?.toFloat()?.coerceIn(-48f, 0f) ?: -18.0f,
      ratio = compObj?.optDouble("ratio", 2.0)?.toFloat()?.coerceIn(1.0f, 10.0f) ?: 2.0f,
      attackMs = compObj?.optDouble("attackMs", 10.0)?.toFloat()?.coerceIn(1f, 100f) ?: 10.0f,
      releaseMs = compObj?.optDouble("releaseMs", 200.0)?.toFloat()?.coerceIn(20f, 1000f) ?: 200.0f,
      autoMakeup = compObj?.optBoolean("autoMakeup", true) ?: true
    )

    val hpfObj = root.optJSONObject("highPass")
    val highPass = HighPassSettings(
      enabled = hpfObj?.optBoolean("enabled", true) ?: true,
      cutoffHz = hpfObj?.optDouble("cutoffHz", 28.0)?.toFloat()?.coerceIn(20f, 250f) ?: 28.0f
    )

    val loudObj = root.optJSONObject("loudness")
    val loudness = LoudnessSettings(
      enabled = loudObj?.optBoolean("enabled", false) ?: false,
      intensity = loudObj?.optDouble("intensity", 1.0)?.toFloat()?.coerceIn(0f, 1.5f) ?: 1.0f
    )

    return EqPreset(
      id = "custom_${UUID.randomUUID()}",
      name = name,
      description = desc,
      isBuiltIn = false,
      mode = mode,
      graphicBandCount = bandCount,
      graphicLeftDb = leftList,
      graphicRightDb = rightList,
      parametricBands = bands,
      limiter = limiter,
      compressor = compressor,
      highPass = highPass,
      loudness = loudness
    )
  }

  private fun readFloatList(array: JSONArray?, targetSize: Int): List<Float> {
    return List(targetSize) { idx ->
      if (array != null && idx < array.length()) {
        array.optDouble(idx, 0.0).toFloat().coerceIn(-12f, 12f)
      } else {
        0f
      }
    }
  }
}
