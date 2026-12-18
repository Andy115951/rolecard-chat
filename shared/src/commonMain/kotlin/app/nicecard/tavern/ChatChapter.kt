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

data class ChapterRecap(val events: String, val relationships: String, val openThreads: String)

fun List<ChatTurn>.chapterEndIndex(anchor: Int): Int {
    require(anchor in indices)
    val next = (anchor + 1 until size).firstOrNull { this[it].chapter != null } ?: size
    return next - 1
}

fun List<ChatTurn>.chapterTurns(anchor: Int): List<ChatTurn> =
    subList(anchor, chapterEndIndex(anchor) + 1)

val ChatTurn.canUseForChapterRecap: Boolean
    get() = includedInModelHistory && content.isNotBlank()
