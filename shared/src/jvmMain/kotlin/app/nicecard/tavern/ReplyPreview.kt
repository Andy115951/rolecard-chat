package app.nicecard.tavern

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val REPLY_PREVIEW_INTERVAL_MILLIS = 32L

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
                delay(REPLY_PREVIEW_INTERVAL_MILLIS)
                publishLatest()
            }
        }
        var started = false
        try {
            stream { delta ->
                if (delta.isNotEmpty()) {
                    synchronized(response) { response.append(delta) }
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
