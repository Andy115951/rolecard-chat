package app.nicecard.tavern

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

data class MessageSearchMatch<T>(
    val messageIndex: T,
    val before: String,
    val matchedText: String,
    val after: String,
)

typealias ChatMessageMatch = MessageSearchMatch<Int>

enum class ConversationSearchScope {
    All, Titles, Messages;

    fun messageQuery(term: String): String = if (this == Titles) "" else term

    fun matches(title: String, term: String, hasMessageMatch: Boolean): Boolean =
        term.isEmpty() ||
            (this != Titles && hasMessageMatch) ||
            (this != Messages && title.contains(term, ignoreCase = true))
}

fun <T> conversationSearchCandidates(
    chats: List<T>,
    archivedOnly: Boolean,
    searching: Boolean,
    isArchived: (T) -> Boolean,
    isPinned: (T) -> Boolean,
): List<T> = chats
    .filter { if (archivedOnly) isArchived(it) else searching || !isArchived(it) }
    .sortedWith(compareBy<T>(isArchived).thenByDescending(isPinned))

suspend fun findChatMessages(messages: List<String>, query: String): List<ChatMessageMatch> {
    val term = query.trim()
    if (term.isEmpty()) return emptyList()
    val context = currentCoroutineContext()
    return messages.indices.reversed().mapNotNull { index ->
        context.ensureActive()
        matchChatMessage(index, messages[index], term)
    }
}

fun <T> matchChatMessage(messageIndex: T, text: String, term: String): MessageSearchMatch<T>? {
    if (term.isEmpty()) return null
    val hit = text.indexOf(term, ignoreCase = true)
    if (hit < 0) return null
    val start = text.safeBoundary((hit - 32).coerceAtLeast(0))
    val matchEnd = text.safeBoundary(hit + term.length.coerceAtMost(80))
    val end = text.safeBoundary((matchEnd + 60).coerceAtMost(text.length))
    return MessageSearchMatch(
        messageIndex = messageIndex,
        before = (if (start > 0) "…" else "") + text.preview(start, hit),
        matchedText = text.preview(hit, matchEnd),
        after = text.preview(matchEnd, end) + if (end < text.length) "…" else "",
    )
}

private fun String.safeBoundary(index: Int): Int =
    if (getOrNull(index)?.isLowSurrogate() == true && getOrNull(index - 1)?.isHighSurrogate() == true) index - 1 else index

private fun String.preview(start: Int, end: Int): String =
    substring(start, end).replace('\n', ' ').replace('\r', ' ').replace('\t', ' ')
