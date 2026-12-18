package app.nicecard.tavern

enum class LoreSpeakerMode { All, Only, Except, Imported }

data class LoreSpeakerFilter(
    val mode: LoreSpeakerMode = LoreSpeakerMode.All,
    val names: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
) {
    val hasTerms: Boolean get() = names.isNotEmpty() || tags.isNotEmpty()

    val valid: Boolean
        get() = when (mode) {
            LoreSpeakerMode.All, LoreSpeakerMode.Imported -> !hasTerms
            LoreSpeakerMode.Only, LoreSpeakerMode.Except -> hasTerms && names.validTerms() && tags.validTerms()
        }

    internal fun allows(card: CharacterCard?): Boolean = when (mode) {
        LoreSpeakerMode.All -> true
        LoreSpeakerMode.Imported -> false
        LoreSpeakerMode.Only, LoreSpeakerMode.Except -> {
            val matchesName = card != null && names.any {
                it.equals(card.name, ignoreCase = true) || it.equals(card.chatName, ignoreCase = true)
            }
            val matchesTag = card != null && tags.any { selected -> card.tags.any { it.equals(selected, ignoreCase = true) } }
            if (mode == LoreSpeakerMode.Only) {
                (names.isEmpty() || matchesName) && (tags.isEmpty() || matchesTag)
            } else !matchesName && !matchesTag
        }
    }

    companion object {
        const val MAX_TERMS = 32
        const val MAX_TERM_CHARS = 100

        private fun List<String>.validTerms(): Boolean = size <= MAX_TERMS && all { term ->
            term.isNotBlank() && term == term.trim() && term.length <= MAX_TERM_CHARS && term.none(Char::isISOControl)
        }
    }
}
