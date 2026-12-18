package app.nicecard.tavern

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class DraftAutosaveTest {
    @Test
    fun aSlowWriteCoalescesLaterEditsAndOpeningAChatReadsTheLatestDraft() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val firstStarted = CompletableDeferred<Unit>()
        val finishFirst = CountDownLatch(1)
        val persisted = ConcurrentHashMap<String, ChatDraft>()
        val written = CopyOnWriteArrayList<ChatDraft>()
        val caller = Thread.currentThread()
        val first = ChatDraft(2, "A fictional first caption")
        val latest = ChatDraft(2, "An updated fictional caption")
        val errors = CopyOnWriteArrayList<Unit>()
        val saver = DraftAutosave<String>(
            scope, persisted::get,
            write = { id, draft ->
                check(Thread.currentThread() != caller)
                if (draft == first) {
                    firstStarted.complete(Unit)
                    check(finishFirst.await(5, TimeUnit.SECONDS))
                }
                written.add(draft)
                persisted[id] = draft
            },
            intervalMs = 100,
            onError = { errors.add(Unit) },
        )
        try {
            saver.update("observatory", first)
            withTimeout(5_000) { firstStarted.await() }
            repeat(40) { edit -> saver.update("observatory", ChatDraft(2, "Fictional caption $edit")) }
            saver.update("observatory", latest)
            assertEquals(latest, saver.load("observatory", 2))
            assertNull(saver.load("observatory", 3))
            assertTrue("observatory" in saver.pendingIds())
            finishFirst.countDown()
            assertTrue(saver.flush())
            assertEquals(listOf(first, latest), written)
            assertEquals(latest, persisted["observatory"])
            assertTrue(saver.pendingIds().isEmpty())
            assertTrue(errors.isEmpty())
        } finally {
            finishFirst.countDown()
            scope.cancel()
        }
    }

    @Test
    fun sendingAndDeletingDoNotLetAnOlderQueuedDraftReturn() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val persisted = ConcurrentHashMap<String, ChatDraft>()
        val saver = DraftAutosave<String>(
            scope,
            persisted::get,
            write = { id, draft -> if (draft.isEmpty) persisted.remove(id) else persisted[id] = draft },
            intervalMs = 10_000,
            onError = { error("Could not write a fixture draft.") },
        )
        try {
            val draft = ChatDraft(1, "Fictional notes")
            saver.update("sent", draft)
            saver.commit("sent", ChatDraft(-1, ""))
            saver.update("deleted", draft)
            runCatching { saver.discard("deleted") { error("Simulate a failed deletion.") } }
            assertEquals(draft, saver.load("deleted", 1))
            saver.discard("deleted") { persisted.remove("deleted") }
            assertTrue(saver.flush())
            assertFalse(persisted.containsKey("sent"))
            assertFalse(persisted.containsKey("deleted"))
        } finally {
            scope.cancel()
        }
    }
}
