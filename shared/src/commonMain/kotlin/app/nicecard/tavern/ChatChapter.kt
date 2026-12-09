package app.nicecard.tavern

const val MAX_CHAPTER_NOTE_LENGTH = 600

data class ChatChapter(
    val title: String,
    val events: String = "",
    val relationships: String = "",
    val openThreads: String = "",
) {
    init {
        require(title.isNotBlank() && title == cleanConversationTitle(title))
        require(listOf(events, relationships, openThreads).all { it.length <= MAX_CHAPTER_NOTE_LENGTH })
    }

    val hasNotes: Boolean
        get() = events.isNotBlank() || relationships.isNotBlank() || openThreads.isNotBlank()
}
