package app.nicecard.tavern

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

class DraftAutosave<Id : Any>(
    scope: CoroutineScope,
    private val read: (Id) -> ChatDraft?,
    private val write: (Id, ChatDraft) -> Unit,
    private val intervalMs: Long = 0,
    private val onError: () -> Unit,
) {
    // Keep each queued revision distinct, including when the draft returns to its earlier text.
    private class Revision(val draft: ChatDraft)

    private val pending = ConcurrentHashMap<Id, Revision>()
    private val changed = Channel<Unit>(Channel.CONFLATED)
    private val writer = Mutex()

    init {
        scope.launch {
            for (signal in changed) {
                if (intervalMs > 0) delay(intervalMs)
                flush()
            }
        }
    }

    fun update(id: Id, draft: ChatDraft) {
        pending[id] = Revision(draft)
        changed.trySend(Unit)
    }

    fun pendingIds(): Set<Id> = pending.keys.toSet()

    fun readCurrent(id: Id): ChatDraft? = try {
        pending[id]?.draft ?: read(id)
    } catch (_: Exception) {
        onError()
        null
    }

    fun load(id: Id, afterUserTurn: Int): ChatDraft? =
        readCurrent(id)?.takeIf { it.matches(afterUserTurn) }

    suspend fun commit(id: Id, draft: ChatDraft): Unit = withContext(Dispatchers.IO) {
        writer.withLock {
            val previous = pending[id]
            write(id, draft)
            if (previous != null) pending.remove(id, previous)
        }
    }

    suspend fun <Result> discard(id: Id, delete: suspend () -> Result): Result = withContext(Dispatchers.IO) {
        writer.withLock {
            delete().also { pending.remove(id) }
        }
    }

    suspend fun flush(): Boolean = withContext(Dispatchers.IO) {
        writer.withLock {
            try {
                for ((id, revision) in pending.entries.toList()) {
                    write(id, revision.draft)
                    pending.remove(id, revision)
                }
                true
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                onError()
                false
            }
        }
    }
}
