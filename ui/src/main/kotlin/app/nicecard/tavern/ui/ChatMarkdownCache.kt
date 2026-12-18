package app.nicecard.tavern.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import app.nicecard.tavern.MessageBlock
import app.nicecard.tavern.MessageMarkdown
import app.nicecard.tavern.RenderedMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val MAX_CACHED_MESSAGES = 96
private const val MAX_CACHED_MARKDOWN_CHARS = 256 * 1024
private const val MAX_CACHEABLE_MESSAGE_CHARS = 32 * 1024

internal val LocalChatMarkdownCache = staticCompositionLocalOf<ChatMarkdownCache?> { null }

/** Recently displayed Markdown, scoped to the current conversation's history. */
internal class ChatMarkdownCache {
    private val entries = LinkedHashMap<String, RenderedMessage>(16, 0.75f, true)
    private var sourceChars = 0

    @Synchronized
    operator fun get(content: String): RenderedMessage? =
        if (content.length <= MAX_CACHEABLE_MESSAGE_CHARS) entries[content] else null

    @Synchronized
    fun put(content: String, blocks: RenderedMessage) {
        if (content.length > MAX_CACHEABLE_MESSAGE_CHARS) return
        if (entries.put(content, blocks) == null) sourceChars += content.length
        while (entries.size > MAX_CACHED_MESSAGES || sourceChars > MAX_CACHED_MARKDOWN_CHARS) {
            val oldest = entries.keys.first()
            sourceChars -= oldest.length
            entries.remove(oldest)
        }
    }
}

@Composable
internal fun rememberRenderedMessage(content: String): RenderedMessage? {
    val cache = LocalChatMarkdownCache.current
    return key(content, cache) {
        val cached = remember { cache?.get(content) }
        cached ?: produceState<RenderedMessage?>(null) {
            value = withContext(Dispatchers.Default) {
                try {
                    cache?.get(content) ?: MessageMarkdown.renderWithSource(content).also { cache?.put(content, it) }
                } catch (_: RuntimeException) {
                    RenderedMessage(listOf(MessageBlock.Text(content)), listOf(emptyList()))
                }
            }
        }.value
    }
}
