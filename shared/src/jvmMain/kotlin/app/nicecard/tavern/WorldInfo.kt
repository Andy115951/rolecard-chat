package app.nicecard.tavern

import org.json.JSONArray
import org.json.JSONObject

class WorldInfo private constructor(
    val name: String,
    val original: ByteArray,
    val lore: LoreBook,
    val limited: Boolean,
) {
    companion object {
        const val MAX_FILE_BYTES = 512 * 1024

        fun read(bytes: ByteArray, name: String): WorldInfo {
            require(bytes.size in 1..MAX_FILE_BYTES)
            val root = JSONObject(bytes.decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF"))
            val entries = root.getJSONObject("entries")
            var limited = entries.length() > 128
            val lore = buildList {
                for (key in entries.keys().asSequence().sorted().take(128)) {
                    val entry = entries.getJSONObject(key)
                    val text = entry.get("content") as String
                    val primary = entry.getJSONArray("key").keywords()
                    if (entry.optBoolean("disable") || text.isBlank()) continue
                    val secondary = if (entry.optBoolean("selective", true)) {
                        entry.optJSONArray("keysecondary")?.keywords().orEmpty()
                    } else emptyList()
                    val position = entry.optInt("position")
                    if (entry.requiresAdvancedMatching() || position !in 0..1 ||
                        primary.any(::looksLikeRegex) || secondary.any(::looksLikeRegex) ||
                        text.lineSequence().any { it.trimStart().startsWith("@@") }
                    ) {
                        limited = true
                        continue
                    }
                    if (!entry.optBoolean("constant") && primary.isEmpty()) continue
                    add(LoreEntry(
                        keywords = primary,
                        secondary = secondary,
                        content = text.take(12_000),
                        alwaysOn = entry.optBoolean("constant"),
                        caseSensitive = entry.optBoolean("caseSensitive"),
                        order = entry.optInt("order", 100),
                        afterCharacter = position == 1,
                        scanDepth = entry.optInt("scanDepth", -1).takeIf { it >= 0 }?.coerceAtMost(12),
                        matchWholeWords = entry.optBoolean("matchWholeWords"),
                        secondaryRule = secondaryLoreRule(entry.optInt("selectiveLogic")),
                        excludeRecursion = entry.optBoolean("excludeRecursion"),
                        preventRecursion = entry.optBoolean("preventRecursion"),
                    ))
                }
            }.sortedBy { it.order }
            val label = cleanConversationTitle(name).ifBlank { "World Info" }
            val originalBook = root.optJSONObject("originalData")
            val depth = (originalBook?.optInt("scan_depth", 4) ?: 4).coerceIn(0, 12)
            return WorldInfo(label, bytes, LoreBook(lore, depth, originalBook?.optBoolean("recursive_scanning") == true), limited)
        }

        private fun JSONArray.keywords(): List<String> =
            (0 until minOf(64, length())).mapNotNull { index ->
                (get(index) as String).trim().take(12_000).takeIf { it.isNotEmpty() }
            }.distinct()

        private fun JSONObject.requiresAdvancedMatching(): Boolean =
            (optBoolean("useProbability", true) && optDouble("probability", 100.0) < 100) ||
                optBoolean("vectorized") || optBoolean("delayUntilRecursion") || optInt("delayUntilRecursion") > 0 ||
                optInt("delay") > 0 || optInt("cooldown") > 0 || optInt("sticky") > 0 ||
                optInt("selectiveLogic") !in 0..3 || optString("group").isNotBlank() ||
                (optJSONArray("triggers")?.length() ?: 0) > 0 ||
                optJSONObject("characterFilter")?.let {
                    (it.optJSONArray("names")?.length() ?: 0) > 0 || (it.optJSONArray("tags")?.length() ?: 0) > 0
                } == true

        private fun looksLikeRegex(key: String): Boolean = key.startsWith('/') && key.lastIndexOf('/') > 0
    }
}

internal fun secondaryLoreRule(value: Int): LoreSecondaryRule = when (value) {
    1 -> LoreSecondaryRule.NotAll
    2 -> LoreSecondaryRule.None
    3 -> LoreSecondaryRule.All
    else -> LoreSecondaryRule.Any
}
