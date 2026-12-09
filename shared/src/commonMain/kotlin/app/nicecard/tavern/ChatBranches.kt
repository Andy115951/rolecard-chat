package app.nicecard.tavern

data class StoryBranch<T>(
    val chat: T,
    val isMainline: Boolean,
    val isCurrent: Boolean,
    val source: T?,
)

fun <T : Any, Id : Any> storyBranches(
    current: T,
    chats: List<T>,
    idOf: (T) -> Id,
    sourceOf: (T) -> Id?,
): List<StoryBranch<T>> {
    val currentId = idOf(current)
    val chatsById = chats.associateByTo(mutableMapOf(), idOf).apply { put(currentId, current) }
    val childrenBySource = chatsById.values.groupBy(sourceOf)
    val ancestors = mutableSetOf<Id>()
    var start = currentId
    while (ancestors.add(start)) {
        start = chatsById[start]?.let(sourceOf) ?: break
    }
    val mainlineId = start.takeIf { id -> chatsById[id]?.let { sourceOf(it) == null } == true }

    // The original chat may be gone. Its ID still links the branches that survived.
    val relatedIds = mutableSetOf<Id>()
    val pending = ArrayDeque<Id>()
    pending.add(start)
    while (pending.isNotEmpty()) {
        val id = pending.removeFirst()
        if (relatedIds.add(id)) {
            for (child in childrenBySource[id].orEmpty()) pending.add(idOf(child))
        }
    }

    val orderedIds = linkedSetOf<Id>()
    mainlineId?.let { orderedIds.add(it) }
    orderedIds.add(currentId)
    orderedIds.addAll(chatsById.keys.filter { it in relatedIds })
    if (orderedIds.size < 2) return emptyList()
    return orderedIds.map { id ->
        val chat = chatsById.getValue(id)
        val sourceId = sourceOf(chat)
        StoryBranch(chat, id == mainlineId, id == currentId, sourceId?.takeUnless { it == id }?.let(chatsById::get))
    }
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
)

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
    return StoryComparison(shared, side(current, previewCurrent), side(other, previewOther))
}
