package app.nicecard.tavern

enum class ChatBranchRelation { Source, Child, Sibling }

data class RelatedChat<T>(val chat: T, val relation: ChatBranchRelation)

fun <T, Id : Any> relatedChats(
    current: T,
    chats: List<T>,
    idOf: (T) -> Id,
    sourceOf: (T) -> Id?,
): List<RelatedChat<T>> {
    val currentId = idOf(current)
    val source = sourceOf(current)
    val related = chats.mapNotNull { chat ->
        val id = idOf(chat)
        if (id == currentId) return@mapNotNull null
        val relation = when {
            id == source -> ChatBranchRelation.Source
            sourceOf(chat) == currentId -> ChatBranchRelation.Child
            source != null && sourceOf(chat) == source -> ChatBranchRelation.Sibling
            else -> return@mapNotNull null
        }
        RelatedChat(chat, relation)
    }
    return related.sortedBy { it.relation }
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
