package app.nicecard.tavern

import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener
import java.io.InputStream
import java.nio.charset.CharacterCodingException

internal const val MAX_SILLY_TAVERN_PRESET_BYTES = 8 * 1024 * 1024

class InvalidSillyTavernGenerationPreset : IllegalArgumentException()

internal fun readSillyTavernGenerationPreset(source: InputStream, filename: String?): GenerationPreset = try {
    val text = source.readBounded(MAX_SILLY_TAVERN_PRESET_BYTES)
        .decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF")
    val parser = JSONTokener(text)
    val data = parser.nextValue()
    require(data is JSONObject && parser.nextClean() == '\u0000')

    fun number(key: String, range: ClosedFloatingPointRange<Double>): Double? = when (val value = data.opt(key)) {
        is Number -> value.toDouble()
        is String -> value.trim().toDoubleOrNull()
        else -> null
    }?.takeIf { it in range }

    val settings = GenerationSettings(
        temperature = number("temperature", GenerationSettings.TEMPERATURE_RANGE),
        maxOutputTokens = number("openai_max_tokens", 1.0..Int.MAX_VALUE.toDouble())
            ?.takeIf { it % 1 == 0.0 }?.toInt(),
        advancedSampling = AdvancedSampling(
            topP = number("top_p", AdvancedSampling.TOP_P_RANGE),
            frequencyPenalty = number("frequency_penalty", AdvancedSampling.PENALTY_RANGE),
            presencePenalty = number("presence_penalty", AdvancedSampling.PENALTY_RANGE),
        ),
    )
    require(!settings.usesModelDefaults)
    val basename = filename?.substringAfterLast('/')?.substringAfterLast('\\') ?: "SillyTavern"
    val name = if (basename.endsWith(".json", ignoreCase = true)) basename.dropLast(5) else basename
    GenerationPreset(cleanConversationTitle(name), settings)
} catch (_: IllegalArgumentException) {
    throw InvalidSillyTavernGenerationPreset()
} catch (_: JSONException) {
    throw InvalidSillyTavernGenerationPreset()
} catch (_: CharacterCodingException) {
    throw InvalidSillyTavernGenerationPreset()
}
