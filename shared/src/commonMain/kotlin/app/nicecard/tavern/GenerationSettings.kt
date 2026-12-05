package app.nicecard.tavern

enum class HistoryLength(val id: String, val characters: Int) {
    Short("short", 12_000),
    Standard("standard", 24_000),
    Extended("extended", 48_000);

    val storedId: String? get() = id.takeUnless { this == Standard }

    companion object {
        fun fromId(id: String?): HistoryLength = entries.firstOrNull { it.id == id } ?: Standard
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
