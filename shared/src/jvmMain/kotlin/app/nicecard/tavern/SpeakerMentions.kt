package app.nicecard.tavern

class SpeakerMentions(speakers: List<ReplyCharacterCard>) {
    private val aliases = speakers.distinctBy(ReplyCharacterCard::id).flatMap { speaker ->
        listOf(speaker.card.chatName, speaker.card.name)
            .map(String::trim)
            .filter { it.isNotEmpty() && it.none { char -> char == ':' || char == '：' || char.isISOControl() } }
            .distinctBy(::speakerNameKey)
            .map { it to speaker }
    }.groupBy { (name, _) -> speakerNameKey(name) }.values.mapNotNull { it.singleOrNull() }

    val isAvailable: Boolean get() = aliases.isNotEmpty()

    fun target(message: String): ReplyCharacterCard? {
        val heading = message.mentionHeading() ?: return null
        val colon = heading.indexOfFirst { it == ':' || it == '：' }
        if (colon < 0) return null
        val key = speakerNameKey(heading.substring(0, colon))
        return aliases.firstOrNull { (name, _) -> speakerNameKey(name) == key }?.second
    }

    fun targetFor(action: ChatPreviewAction, draft: String, unansweredMessage: String?): ReplyCharacterCard? =
        when (action) {
            ChatPreviewAction.Send -> target(draft)
            ChatPreviewAction.Retry -> unansweredMessage?.let(::target)
            else -> null
        }

    fun suggestions(draft: String): List<String> {
        val heading = draft.mentionHeading() ?: return emptyList()
        if (heading.any { it == ':' || it == '：' }) return emptyList()
        val query = heading.trim()
        return aliases.filter { (name, _) -> name.startsWith(query, ignoreCase = true) }
            .distinctBy { (_, speaker) -> speaker.id }
            .map { (name, _) -> name }
    }
}

private fun String.mentionHeading(): String? {
    val line = trimStart().lineSequence().first()
    return line.takeIf { it.startsWith('@') || it.startsWith('＠') }?.drop(1)
}

data class SpeakerMentionEdit(val text: String, val cursor: Int)

fun startSpeakerMention(draft: String): SpeakerMentionEdit? {
    if (draft.mentionHeading() != null) return null
    val text = if (draft.isEmpty()) "@" else "@\n$draft"
    return SpeakerMentionEdit(text, 1).takeIf { text.length <= MAX_CHAT_DRAFT_LENGTH }
}

fun completeSpeakerMention(draft: String, name: String): SpeakerMentionEdit? {
    val prefix = "@$name:"
    val trimmed = draft.trimStart()
    val nextLine = trimmed.indexOfFirst { it == '\r' || it == '\n' }
    val suffix = if (nextLine < 0) " " else trimmed.substring(nextLine)
    val completed = prefix + suffix
    val separatorLength = if (suffix.startsWith("\r\n")) 2 else 1
    return SpeakerMentionEdit(completed, prefix.length + separatorLength).takeIf { completed.length <= MAX_CHAT_DRAFT_LENGTH }
}
