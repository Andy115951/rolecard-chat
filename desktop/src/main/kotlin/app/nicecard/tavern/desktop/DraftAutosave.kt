package app.nicecard.tavern.desktop

import app.nicecard.tavern.ChatDraft
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

internal class DraftAutosave(
    scope: CoroutineScope,
    private val storage: DesktopStorage,
    private val onError: () -> Unit,
) {
    private val pending = ConcurrentHashMap<UUID, ChatDraft>()
    private val changed = Channel<Unit>(Channel.CONFLATED)
    private val writer = Mutex()

    init {
        scope.launch {
            for (signal in changed) flush()
        }
    }

    fun update(id: UUID, draft: ChatDraft) {
        pending[id] = draft
        changed.trySend(Unit)
    }

    fun load(id: UUID, afterUserTurn: Int): String {
        val draft = try {
            pending[id] ?: storage.readDraft(id)
        } catch (_: Exception) {
            onError()
            null
        }
        return draft?.takeIf { it.matches(afterUserTurn) }?.text.orEmpty()
    }

    suspend fun commit(id: UUID, draft: ChatDraft): Unit = withContext(Dispatchers.IO) {
        writer.withLock {
            storage.writeDraft(id, draft)
            pending.remove(id)
        }
    }

    suspend fun forget(id: UUID) {
        writer.withLock { pending.remove(id) }
    }

    suspend fun flush(): Boolean = withContext(Dispatchers.IO) {
        writer.withLock {
            try {
                for ((id, draft) in pending.entries.toList()) {
                    storage.writeDraft(id, draft)
                    pending.remove(id, draft)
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
