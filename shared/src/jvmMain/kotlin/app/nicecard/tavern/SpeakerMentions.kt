package app.nicecard.tavern

class SpeakerMentions(speakers: List<ReplyCharacterCard>) {
    private val aliasesByName = speakers.distinctBy(ReplyCharacterCard::id).flatMap { speaker ->
        listOf(speaker.card.chatName, speaker.card.name)
            .map(String::trim)
            .filter { it.isNotEmpty() && it.none { char -> char == ':' || char == '：' || char.isISOControl() } }
            .distinctBy(::speakerNameKey)
            .map { it to speaker }
    }.groupBy { (name, _) -> speakerNameKey(name) }
    private val uniqueAliases = aliasesByName.values.mapNotNull { it.singleOrNull() }
    private val preferredAlias = uniqueAliases.groupBy { it.second.id }.mapValues { (_, names) -> names.first() }

    val isAvailable: Boolean get() = uniqueAliases.isNotEmpty()

    fun target(message: String): ReplyCharacterCard? = namedSpeakers(message)?.singleOrNull()?.second

    fun isAmbiguous(message: String): Boolean = (namedSpeakers(message)?.size ?: 0) > 1

    fun displayName(speaker: ReplyCharacterCard): String =
        if (aliasesByName[speakerNameKey(speaker.card.chatName)].orEmpty().size > 1) speaker.card.name else speaker.card.chatName

    fun targetFor(action: ChatPreviewAction, draft: String, unansweredMessage: String?): ReplyCharacterCard? =
        action.addressedMessage(draft, unansweredMessage)?.let(::target)

    fun isAmbiguousFor(action: ChatPreviewAction, draft: String, unansweredMessage: String?): Boolean =
        action.addressedMessage(draft, unansweredMessage)?.let(::isAmbiguous) == true

    fun suggestions(draft: String): List<String> {
        val heading = draft.mentionHeading() ?: return emptyList()
        if (heading.mentionColon() >= 0) {
            val shared = namedSpeakers(draft).orEmpty()
            if (shared.size < 2) return emptyList()
            return shared.mapNotNull { (_, speaker) -> preferredAlias[speaker.id]?.first }
        }
        val query = speakerNameKey(heading)
        val matching = uniqueAliases.filter { (name, _) -> speakerNameKey(name).startsWith(query) }
        val alternatives = if (query.isEmpty()) emptyList() else {
            aliasesByName.filter { (name, speakers) -> speakers.size > 1 && name.startsWith(query) }
                .values.flatten().mapNotNull { (_, speaker) -> preferredAlias[speaker.id] }
        }
        return (matching + alternatives)
            .distinctBy { (_, speaker) -> speaker.id }
            .map { (name, _) -> name }
    }

    private fun namedSpeakers(message: String): List<Pair<String, ReplyCharacterCard>>? {
        val heading = message.mentionHeading() ?: return null
        val colon = heading.mentionColon()
        return if (colon < 0) null else aliasesByName[speakerNameKey(heading.substring(0, colon))]
    }
}

private fun ChatPreviewAction.addressedMessage(draft: String, unansweredMessage: String?): String? = when (this) {
    ChatPreviewAction.Send -> draft
    ChatPreviewAction.Retry -> unansweredMessage
    else -> null
}

private fun String.mentionColon() = indexOfFirst { it == ':' || it == '：' }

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
    val colon = draft.mentionHeading()?.mentionColon() ?: -1
    if (colon >= 0) {
        val start = draft.indexOfFirst { !it.isWhitespace() }
        val completed = draft.take(start + 1) + name + draft.substring(start + 1 + colon)
        return SpeakerMentionEdit(completed, completed.length).takeIf { completed.length <= MAX_CHAT_DRAFT_LENGTH }
    }
    val prefix = "@$name:"
    val trimmed = draft.trimStart()
    val nextLine = trimmed.indexOfFirst { it == '\r' || it == '\n' }
    val suffix = if (nextLine < 0) " " else trimmed.substring(nextLine)
    val completed = prefix + suffix
    val separatorLength = if (suffix.startsWith("\r\n")) 2 else 1
    return SpeakerMentionEdit(completed, prefix.length + separatorLength).takeIf { completed.length <= MAX_CHAT_DRAFT_LENGTH }
}
