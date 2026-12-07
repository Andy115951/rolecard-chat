package app.nicecard.tavern

import org.json.JSONArray
import org.json.JSONObject

internal const val MAX_REPLY_LORE_ACTIVATIONS = 256
private val timingKeyPattern = Regex("[A-Za-z0-9_-]{43}")

internal fun JSONObject.readLoreTiming() = LoreTiming(
    sticky = optInt("sticky").coerceAtLeast(0),
    cooldown = optInt("cooldown").coerceAtLeast(0),
)

internal fun timedLoreKey(scope: String, id: String, raw: JSONObject): String =
    characterCardId(JSONArray(listOf(scope, id, raw.timingFields())).toString().encodeToByteArray())

// Arrays of sorted key/value pairs give both JVM JSON implementations the same fingerprint.
private fun JSONObject.timingFields(includeExtensions: Boolean = true): JSONArray =
    JSONArray(keys().asSequence().sorted().map { key ->
        val value = get(key)
        val normalized = when {
            value !is JSONObject -> value
            includeExtensions && key == "extensions" -> value.timingFields(includeExtensions = false)
            else -> JSONObject.NULL
        }
        JSONArray().put(key).put(normalized)
    }.toList())

fun encodeLoreReplyActivations(activations: List<LoreReplyActivation>): String? =
    activations.takeIf { it.isNotEmpty() }?.toLoreTimingJson()?.toString()

fun decodeLoreReplyActivations(value: String?): List<LoreReplyActivation> = value?.let {
    runCatching { JSONArray(it).readLoreReplyActivations() }.getOrNull()
}.orEmpty()

fun List<LoreReplyActivation>.toLoreTimingJson(): JSONArray {
    require(size <= MAX_REPLY_LORE_ACTIVATIONS && map { it.key }.distinct().size == size)
    return JSONArray(map { activation ->
        require(timingKeyPattern.matches(activation.key))
        if (activation.afterReply) "+" + activation.key else activation.key
    })
}

fun JSONArray.readLoreReplyActivations(): List<LoreReplyActivation> {
    require(length() <= MAX_REPLY_LORE_ACTIVATIONS)
    val keys = mutableSetOf<String>()
    return List(length()) { index ->
        val encoded = get(index) as String
        val key = encoded.removePrefix("+")
        require(timingKeyPattern.matches(key) && keys.add(key))
        LoreReplyActivation(key, afterReply = encoded != key)
    }
}
