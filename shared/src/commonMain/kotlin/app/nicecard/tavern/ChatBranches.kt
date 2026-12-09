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
