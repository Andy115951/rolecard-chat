package app.nicecard.tavern

const val MAX_CONVERSATION_TITLE_LENGTH = 80

private val breaks = Regex("[\\s\\p{Z}]+")

fun cleanConversationTitle(text: String): String =
    breaks.replace(text.take(320), " ")
        .trim()
        .take(MAX_CONVERSATION_TITLE_LENGTH)
        .trimEnd()
        .let { if (it.lastOrNull()?.isHighSurrogate() == true) it.dropLast(1) else it }

fun suggestedConversationTitle(turns: List<ChatTurn>): String =
    turns.firstOrNull { it.role == "user" }?.content?.let(::cleanConversationTitle).orEmpty()
