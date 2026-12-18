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

data class ConversationMessageHit<Key>(
    val match: MessageSearchMatch<Key>,
    val role: String,
    val speaker: String?,
)

enum class ConversationSearchScope {
    All, Titles, Messages, Bookmarks;

    val bookmarkedOnly: Boolean get() = this == Bookmarks

    fun messageQuery(term: String): String = if (this == Titles) "" else term

    fun matches(title: String, term: String, hasMessageMatch: Boolean): Boolean =
        (term.isEmpty() && !bookmarkedOnly) ||
            (this != Titles && hasMessageMatch) ||
            ((this == All || this == Titles) && title.contains(term, ignoreCase = true))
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

data class SearchableChatMessage(val content: String, val speaker: String = "", val bookmarked: Boolean = false)

suspend fun findChatMessages(
    messages: List<SearchableChatMessage>,
    query: String,
    bookmarkedOnly: Boolean = false,
    bySpeaker: Boolean = false,
): List<ChatMessageMatch> {
    val term = query.trim()
    if (term.isEmpty()) return emptyList()
    val context = currentCoroutineContext()
    return messages.indices.reversed().mapNotNull { index ->
        context.ensureActive()
        val message = messages[index]
        when {
            bookmarkedOnly && !message.bookmarked -> null
            !bySpeaker -> matchChatMessage(index, message.content, term)
            message.speaker.contains(term, ignoreCase = true) -> bookmarkPreview(index, message.content.trim())
            else -> null
        }
    }
}

data class BookmarkedMessage(
    val index: Int,
    val speaker: String,
    val content: String,
    val image: ChatImage? = null,
)

data class BookmarkSearchResult(val message: BookmarkedMessage, val excerpt: ChatMessageMatch? = null)

suspend fun findBookmarkedMessages(bookmarks: List<BookmarkedMessage>, query: String): List<BookmarkSearchResult> {
    val term = query.trim()
    if (term.isEmpty()) return bookmarks.map { BookmarkSearchResult(it) }
    val context = currentCoroutineContext()
    return bookmarks.mapNotNull { bookmark ->
        context.ensureActive()
        val excerpt = matchChatMessage(bookmark.index, bookmark.content, term)
        if (excerpt != null || bookmark.speaker.contains(term, ignoreCase = true)) {
            BookmarkSearchResult(bookmark, excerpt)
        } else null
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

fun <T> bookmarkPreview(messageIndex: T, text: String): MessageSearchMatch<T> =
    MessageSearchMatch(messageIndex, before = chatMessageExcerpt(text), matchedText = "", after = "")

/** Returns an empty excerpt for a picture-only message and null when there is nothing to show. */
fun readingMessageExcerpt(content: String, hasImage: Boolean): String? =
    chatMessageExcerpt(content.trim()).takeIf { it.isNotEmpty() || hasImage }

internal fun chatMessageExcerpt(text: String): String = chatMessageExcerpt(text, maxLength = 160)

internal fun chatMessageExcerpt(text: String, maxLength: Int): String {
    val end = text.safeBoundary(text.length.coerceAtMost(maxLength))
    return text.preview(0, end) + if (end < text.length) "…" else ""
}

private fun String.safeBoundary(index: Int): Int =
    if (getOrNull(index)?.isLowSurrogate() == true && getOrNull(index - 1)?.isHighSurrogate() == true) index - 1 else index

private fun String.preview(start: Int, end: Int): String =
    substring(start, end).replace('\n', ' ').replace('\r', ' ').replace('\t', ' ')
