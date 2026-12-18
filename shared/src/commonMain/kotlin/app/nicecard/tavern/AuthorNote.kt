package app.nicecard.tavern

enum class AuthorNotePosition { BeforePrompt, AfterScenario, InChat }

data class AuthorNote(
    val content: String,
    val position: AuthorNotePosition = AuthorNotePosition.InChat,
    val interval: Int = 1,
    val depth: Int = CharacterNote.DEFAULT_DEPTH,
    val role: LoreRole = LoreRole.System,
) {
    init {
        require(content.isNotBlank() && content.length <= MAX_CONTENT)
        require(interval in 0..MAX_INTERVAL)
        require(depth in 0..CharacterNote.MAX_DEPTH)
    }

    internal fun appliesTo(history: List<ChatTurn>): Boolean {
        if (interval <= 1) return interval == 1
        val playerMessages = history.count { it.role == "user" }
        return playerMessages >= interval && playerMessages % interval == 0
    }

    companion object {
        const val MAX_CONTENT = 4_000
        const val MAX_INTERVAL = 9_999
    }
}
