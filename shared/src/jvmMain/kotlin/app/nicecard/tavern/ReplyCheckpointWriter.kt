package app.nicecard.tavern

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Keep the newest text queued through a model pause, with at most one write per second. */
suspend fun withReplyCheckpoints(
    persist: suspend (String) -> Unit,
    stream: suspend (publish: (String) -> Unit) -> Unit,
) = coroutineScope {
    val pending = Channel<String>(Channel.CONFLATED)
    val writer = launch {
        for (fragment in pending) {
            try {
                persist(fragment)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // The visible reply can continue if a recovery write fails.
            }
            delay(1_000)
        }
    }
    try {
        stream { fragment -> if (fragment.isNotBlank()) pending.trySend(fragment) }
    } finally {
        // Wait for in-flight writes before finalizing or rejecting the reply.
        pending.cancel()
        withContext(NonCancellable) { writer.cancelAndJoin() }
    }
}
