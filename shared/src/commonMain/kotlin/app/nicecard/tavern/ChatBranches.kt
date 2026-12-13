package app.nicecard.tavern

data class StoryBranch<T>(
    val chat: T,
    val isMainline: Boolean,
    val isCurrent: Boolean,
    val source: T?,
    val availableSource: T? = source,
)

fun <T : Any, Id : Any> storyBranches(
    current: T,
    chats: List<T>,
    idOf: (T) -> Id,
    sourceOf: (T) -> Id?,
    deletedSources: Map<Id, Id> = emptyMap(),
): List<StoryBranch<T>> {
    val currentId = idOf(current)
    val chatsById = chats.associateByTo(mutableMapOf(), idOf).apply { put(currentId, current) }
    val sources = chatsById.mapValues { (_, chat) -> survivingStorySource(sourceOf(chat), deletedSources, chatsById::containsKey) }
    val childrenBySource = chatsById.keys.groupBy(sources::get)
    val ancestors = mutableSetOf<Id>()
    var start = currentId
    while (ancestors.add(start)) {
        start = sources[start] ?: break
    }
    val mainlineId = start.takeIf { id -> chatsById[id]?.let { sourceOf(it) == null } == true }

    // The original chat may be gone. Its ID still links the branches that survived.
    val relatedIds = mutableSetOf<Id>()
    val pending = ArrayDeque<Id>()
    pending.add(start)
    while (pending.isNotEmpty()) {
        val id = pending.removeFirst()
        if (relatedIds.add(id)) {
            pending.addAll(childrenBySource[id].orEmpty())
        }
    }

    val orderedIds = linkedSetOf<Id>()
    mainlineId?.let { orderedIds.add(it) }
    orderedIds.add(currentId)
    orderedIds.addAll(chatsById.keys.filter { it in relatedIds })
    if (orderedIds.size < 2) return emptyList()
    return orderedIds.map { id ->
        val chat = chatsById.getValue(id)
        val source = sourceOf(chat)?.takeUnless { it == id }?.let(chatsById::get)
        val availableSource = sources[id]?.takeUnless { it == id }?.let(chatsById::get)
        StoryBranch(chat, id == mainlineId, id == currentId, source, availableSource)
    }
}

/** Skips removed ancestors while keeping a missing root as the key for siblings. */
fun <Id : Any> survivingStorySource(source: Id?, deletedSources: Map<Id, Id>, exists: (Id) -> Boolean): Id? {
    var id = source ?: return null
    if (exists(id) || id !in deletedSources) return id
    val seen = mutableSetOf<Id>()
    while (!exists(id)) {
        if (!seen.add(id)) return null
        id = deletedSources[id] ?: return id
    }
    return id
}

fun distinctBranchTitle(title: String, siblingTitles: List<String>): String {
    val base = cleanConversationTitle(title)
    if (base.isEmpty()) return base
    val used = siblingTitles.mapTo(mutableSetOf()) { it.lowercase() }
    if (base.lowercase() !in used) return base
    return generateSequence(2) { it + 1 }.map { number ->
        val suffix = " ($number)"
        cleanConversationTitle(base.take(MAX_CONVERSATION_TITLE_LENGTH - suffix.length)) + suffix
    }.first { it.lowercase() !in used }
}

data class StorySpeakerNames(val user: String, val assistant: String) {
    fun resolve(role: String, speakerName: String?): String =
        speakerName ?: if (role == "user") user else assistant
}

data class StoryComparisonMessage(
    val content: String,
    val speaker: String,
    val images: List<ChatImage>,
    val textDifference: StoryTextExcerpt? = null,
)

data class StoryTextExcerpt(val before: String, val changed: String, val after: String)

data class StoryComparisonSide<Key : Any>(
    val firstDifference: StoryComparisonMessage?,
    val openAt: Key?,
)

data class StoryComparison<Key : Any>(
    val sharedMessages: Int,
    val current: StoryComparisonSide<Key>,
    val other: StoryComparisonSide<Key>,
)

fun <Message, Key : Any> compareStoryTranscripts(
    current: List<Message>,
    other: List<Message>,
    sameMessage: (Message, Message) -> Boolean,
    previewCurrent: (Message) -> StoryComparisonMessage,
    previewOther: (Message) -> StoryComparisonMessage,
    keyOf: (Int, Message) -> Key,
): StoryComparison<Key> {
    val sharedLimit = minOf(current.size, other.size)
    var shared = 0
    while (shared < sharedLimit && sameMessage(current[shared], other[shared])) shared++

    fun side(messages: List<Message>, preview: (Message) -> StoryComparisonMessage): StoryComparisonSide<Key> {
        val openingIndex = minOf(shared, messages.lastIndex)
        return StoryComparisonSide(
            messages.getOrNull(shared)?.let(preview),
            messages.getOrNull(openingIndex)?.let { keyOf(openingIndex, it) },
        )
    }
    val currentSide = side(current, previewCurrent)
    val otherSide = side(other, previewOther)
    val first = currentSide.firstDifference
    val second = otherSide.firstDifference
    if (first == null || second == null || first.content == second.content) {
        return StoryComparison(shared, currentSide, otherSide)
    }

    val (currentText, otherText) = textDifferenceExcerpts(first.content, second.content)
    return StoryComparison(
        shared,
        currentSide.copy(firstDifference = first.copy(textDifference = currentText)),
        otherSide.copy(firstDifference = second.copy(textDifference = otherText)),
    )
}

private const val STORY_LEADING_CONTEXT = 16
private const val STORY_TRAILING_CONTEXT = 32
private const val STORY_CHANGED_TEXT_LIMIT = 64

fun textDifferenceExcerpts(current: String, other: String): Pair<StoryTextExcerpt, StoryTextExcerpt> {
    val shorterLength = minOf(current.length, other.length)
    var prefix = 0
    while (prefix < shorterLength && current[prefix] == other[prefix]) prefix++
    if (current.splitsSurrogatePair(prefix) || other.splitsSurrogatePair(prefix)) prefix--

    var suffix = 0
    while (suffix < shorterLength - prefix && current[current.lastIndex - suffix] == other[other.lastIndex - suffix]) {
        suffix++
    }
    if (current.splitsSurrogatePair(current.length - suffix) || other.splitsSurrogatePair(other.length - suffix)) suffix--

    return current.storyTextExcerpt(prefix, current.length - suffix) to other.storyTextExcerpt(prefix, other.length - suffix)
}

private fun String.storyTextExcerpt(start: Int, end: Int): StoryTextExcerpt {
    val contextStart = (start - STORY_LEADING_CONTEXT).coerceAtLeast(0).let { it + if (splitsSurrogatePair(it)) 1 else 0 }
    val visibleEnd = minOf(end, start + STORY_CHANGED_TEXT_LIMIT).let { it - if (splitsSurrogatePair(it)) 1 else 0 }
    val contextEnd = minOf(length, end + STORY_TRAILING_CONTEXT).let { it - if (splitsSurrogatePair(it)) 1 else 0 }
    val changedText = substring(start, visibleEnd)
    val whitespaceOnly = changedText.all(Char::isWhitespace)

    val before = (if (contextStart > 0) "…" else "") + substring(contextStart, start).onOneLine()
    val changed = buildString {
        for (character in changedText) {
            append(when {
                character == '\n' -> '↵'
                character == '\r' -> '␍'
                character == '\t' -> '⇥'
                whitespaceOnly && character.isWhitespace() -> '·'
                character.isWhitespace() -> ' '
                else -> character
            })
        }
    }
    val after = if (visibleEnd < end) "…" else {
        substring(end, contextEnd).onOneLine() + if (contextEnd < length) "…" else ""
    }
    return StoryTextExcerpt(before, changed, after)
}

private fun String.onOneLine() = buildString(length) {
    for (character in this@onOneLine) append(if (character.isWhitespace()) ' ' else character)
}

private fun String.splitsSurrogatePair(index: Int): Boolean =
    index > 0 && index < length && this[index - 1].isHighSurrogate() && this[index].isLowSurrogate()
