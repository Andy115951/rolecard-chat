package app.nicecard.tavern

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test

class ReplyPreviewTest {
    @Test
    fun showsTheFirstTextImmediatelyAndCombinesABurstWithoutLosingTheFinalText() = runBlocking {
        val response = StringBuilder()
        val previews = mutableListOf<String>()
        val burstShown = CompletableDeferred<Unit>()
        val first = "The map"
        val burst = " leads onward.".repeat(1_000)

        withReplyPreview(response, persist = {}, show = { fragment ->
            previews.add(fragment)
            if (fragment == first + burst) burstShown.complete(Unit)
        }) { append ->
            append(first)
            assertEquals(listOf(first), previews)
            repeat(1_000) { append(" leads onward.") }
            assertEquals(listOf(first), previews)
            // The latest preview must appear even if no more packets arrive during the pause.
            withTimeout(2_000) { burstShown.await() }
            append(" Done.")
        }

        val finished = first + burst + " Done."
        assertEquals(listOf(first, first + burst, finished), previews)
        assertEquals(finished, response.toString())
    }
}
