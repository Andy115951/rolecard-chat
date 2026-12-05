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

data class GenerationSettings(
    val temperature: Double? = null,
    val maxOutputTokens: Int? = null,
    val historyLength: HistoryLength = HistoryLength.Standard,
) {
    init {
        require(temperature == null || temperature in 0.0..2.0)
        require(maxOutputTokens == null || maxOutputTokens > 0)
    }

    val usesModelDefaults: Boolean get() = temperature == null && maxOutputTokens == null
}
