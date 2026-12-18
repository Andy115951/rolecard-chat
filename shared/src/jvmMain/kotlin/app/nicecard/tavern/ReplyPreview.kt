package app.nicecard.tavern

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val REPLY_PREVIEW_INTERVAL_MILLIS = 32L
private const val LONG_REPLY_LINE_CHARS = 16 * 1024
private const val LONG_REPLY_LINE_INTERVAL_MILLIS = 96L

/**
 * Show the first visible text promptly and coalesce later deltas into one snapshot per interval.
 * The caller owns the full text for completion and interruption handling.
 */
suspend fun withReplyPreview(
    response: StringBuilder,
    persist: suspend (String) -> Unit,
    show: (String) -> Unit,
    stream: suspend (append: (String) -> Unit) -> Unit,
) = withReplyCheckpoints(persist) { checkpoint ->
    coroutineScope {
        val changes = Channel<Unit>(Channel.CONFLATED)
        var publishedLength = 0
        var lineStart = response.lastIndexOf('\n') + 1
        fun publishLatest() {
            val fragment = synchronized(response) {
                if (response.length == publishedLength) null
                else response.toString().also { publishedLength = it.length }
            } ?: return
            checkpoint(fragment)
            show(fragment)
        }

        val preview = launch {
            for (change in changes) {
                // A growing line without a hard break needs its text layout rebuilt on each update.
                val interval = synchronized(response) {
                    if (response.length - lineStart >= LONG_REPLY_LINE_CHARS) LONG_REPLY_LINE_INTERVAL_MILLIS
                    else REPLY_PREVIEW_INTERVAL_MILLIS
                }
                delay(interval)
                publishLatest()
            }
        }
        var started = false
        try {
            stream { delta ->
                if (delta.isNotEmpty()) {
                    synchronized(response) {
                        val newline = delta.lastIndexOf('\n')
                        if (newline >= 0) lineStart = response.length + newline + 1
                        response.append(delta)
                    }
                    if (started) {
                        changes.trySend(Unit)
                    } else if (delta.isNotBlank()) {
                        started = true
                        publishLatest()
                    }
                }
            }
        } finally {
            changes.cancel()
            withContext(NonCancellable) { preview.cancelAndJoin() }
        }
        if (started) publishLatest()
    }
}
