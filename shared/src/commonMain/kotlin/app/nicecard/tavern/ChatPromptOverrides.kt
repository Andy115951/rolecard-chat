package app.nicecard.tavern

data class ChatPromptOverrides(
    val scenario: String = "",
    val examples: String = "",
    val systemPrompt: String = "",
) {
    init {
        require(scenario.length <= MAX_FIELD_CHARS)
        require(examples.length <= MAX_FIELD_CHARS)
        require(systemPrompt.length <= MAX_FIELD_CHARS)
    }

    val isEmpty: Boolean
        get() = scenario.isBlank() && examples.isBlank() && systemPrompt.isBlank()

    companion object {
        const val MAX_FIELD_CHARS = 12_000
    }
}
