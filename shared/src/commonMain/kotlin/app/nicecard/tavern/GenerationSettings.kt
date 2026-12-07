package app.nicecard.tavern

sealed class HistoryLength(val characters: Int) {
    data object Short : HistoryLength(12_000)
    data object Standard : HistoryLength(24_000)
    data object Extended : HistoryLength(48_000)
    data class Custom(val limit: Int) : HistoryLength(limit) {
        init {
            require(limit in MIN_CUSTOM_CHARACTERS..MAX_CUSTOM_CHARACTERS)
        }
    }

    val storedId: String?
        get() = when (this) {
            Short -> "short"
            Standard -> null
            Extended -> "extended"
            is Custom -> CUSTOM_PREFIX + limit
        }

    companion object {
        const val MIN_CUSTOM_CHARACTERS = 1_000
        const val MAX_CUSTOM_CHARACTERS = 256_000
        private const val CUSTOM_PREFIX = "custom:"
        val presets by lazy { listOf(Short, Standard, Extended) }

        fun fromId(id: String?): HistoryLength = when (id) {
            "short" -> Short
            "extended" -> Extended
            else -> id?.takeIf { it.startsWith(CUSTOM_PREFIX) }
                ?.removePrefix(CUSTOM_PREFIX)?.toIntOrNull()?.let(::customOrNull) ?: Standard
        }

        fun customOrNull(characters: Int): Custom? =
            if (characters in MIN_CUSTOM_CHARACTERS..MAX_CUSTOM_CHARACTERS) Custom(characters) else null
    }
}

enum class DeepSeekThinking(val storedId: String?) {
    Default(null), Enabled("enabled"), Disabled("disabled");

    companion object {
        fun fromId(id: String?): DeepSeekThinking = entries.firstOrNull { it.storedId == id } ?: Default
    }
}

data class GenerationSettings(
    val temperature: Double? = null,
    val maxOutputTokens: Int? = null,
    val historyLength: HistoryLength = HistoryLength.Standard,
    val deepSeekThinking: DeepSeekThinking = DeepSeekThinking.Default,
) {
    init {
        require(temperature == null || temperature in 0.0..2.0)
        require(maxOutputTokens == null || maxOutputTokens > 0)
    }

    val usesModelDefaults: Boolean
        get() = temperature == null && maxOutputTokens == null && deepSeekThinking == DeepSeekThinking.Default
}
