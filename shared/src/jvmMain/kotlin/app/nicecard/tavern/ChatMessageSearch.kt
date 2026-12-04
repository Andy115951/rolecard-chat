package app.nicecard.tavern

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

data class ChatMessageMatch(
    val messageIndex: Int,
    val before: String,
    val matchedText: String,
    val after: String,
)

suspend fun findChatMessages(messages: List<String>, query: String): List<ChatMessageMatch> {
    val term = query.trim()
    if (term.isEmpty()) return emptyList()
    val context = currentCoroutineContext()
    return buildList {
        for (index in messages.indices.reversed()) {
            context.ensureActive()
            val text = messages[index]
            val hit = text.indexOf(term, ignoreCase = true)
            if (hit < 0) continue
            val start = text.safeBoundary((hit - 32).coerceAtLeast(0))
            val matchEnd = text.safeBoundary(hit + term.length.coerceAtMost(80))
            val end = text.safeBoundary((matchEnd + 60).coerceAtMost(text.length))
            add(
                ChatMessageMatch(
                    messageIndex = index,
                    before = (if (start > 0) "…" else "") + text.preview(start, hit),
                    matchedText = text.preview(hit, matchEnd),
                    after = text.preview(matchEnd, end) + if (end < text.length) "…" else "",
                ),
            )
        }
    }
}

private fun String.safeBoundary(index: Int): Int =
    if (getOrNull(index)?.isLowSurrogate() == true && getOrNull(index - 1)?.isHighSurrogate() == true) index - 1 else index

private fun String.preview(start: Int, end: Int): String =
    substring(start, end).replace('\n', ' ').replace('\r', ' ').replace('\t', ' ')
