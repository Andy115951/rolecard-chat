package app.nicecard.tavern

data class GenerationSettings(val temperature: Double? = null, val maxOutputTokens: Int? = null) {
    init {
        require(temperature == null || temperature in 0.0..2.0)
        require(maxOutputTokens == null || maxOutputTokens > 0)
    }

    val usesModelDefaults: Boolean get() = temperature == null && maxOutputTokens == null
}
