package app.nicecard.tavern

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReplySpeechTest {
    @Test
    fun switchingAndEditingStopThePreviousReplyWithoutStartingItAgain() = runBlocking {
        val started = Channel<String>(Channel.UNLIMITED)
        val stopped = Channel<String>(Channel.UNLIMITED)
        val wait = CompletableDeferred<Unit>()
        val speech = ReplySpeech<Int>(this) { segments, _, _ ->
            val text = segments.single()
            try {
                started.send(text)
                wait.await()
            } finally {
                stopped.trySend(text)
            }
        }

        speech.toggle(1, "**Fictional gate.** [Read the map.](https://example.com/map)")
        assertEquals("Fictional gate. Read the map.", withTimeout(5000) { started.receive() })
        speech.toggle(2, "The fictional archive is open.")
        assertEquals("Fictional gate. Read the map.", withTimeout(5000) { stopped.receive() })
        assertEquals("The fictional archive is open.", withTimeout(5000) { started.receive() })
        assertEquals(2, speech.state.value.message)
        speech.stopIfChanged { if (it == 2) "The fictional archive is closed." else null }
        assertEquals("The fictional archive is open.", withTimeout(5000) { stopped.receive() })
        assertNull(speech.state.value.message)
        assertNull(speech.state.value.issue)
        assertTrue(started.tryReceive().isFailure)
    }

    @Test
    fun pauseKeepsTheReplyAndResumingSkipsCompletedSegments() = runBlocking {
        val started = Channel<List<String>>(Channel.UNLIMITED)
        val stopped = Channel<Unit>(Channel.UNLIMITED)
        val wait = CompletableDeferred<Unit>()
        var first = true
        val speech = ReplySpeech<Int>(this) { segments, _, onSpoken ->
            try {
                if (first) {
                    first = false
                    onSpoken(1)
                }
                started.send(segments)
                wait.await()
            } finally {
                stopped.trySend(Unit)
            }
        }
        val text = "The fictional lantern glows at the edge of the archive. ".repeat(12).trim()
        speech.toggle(4, text)
        val original = withTimeout(5_000) { started.receive() }
        assertTrue(original.size >= 3)

        speech.pauseOrResume()
        withTimeout(5_000) { stopped.receive() }
        assertEquals(4, speech.state.value.message)
        assertTrue(speech.state.value.paused)
        assertTrue(started.tryReceive().isFailure)

        speech.pauseOrResume()
        assertEquals(original.drop(1), withTimeout(5_000) { started.receive() })
        assertFalse(speech.state.value.paused)

        speech.pauseOrResume()
        withTimeout(5_000) { stopped.receive() }
        speech.stopIfChanged { "The fictional archive has closed." }
        assertNull(speech.state.value.message)
        assertFalse(speech.state.value.paused)
        speech.pauseOrResume()
        assertTrue(started.tryReceive().isFailure)
    }

    @Test
    fun ttsChunksDoNotSplitSurrogatesAndUnavailableVoicesCanBeDismissed() = runBlocking {
        val phrase = "abcd🎭中文回覆。"
        val chunks = replySpeechChunks(phrase, 5)
        assertEquals(phrase, chunks.joinToString(""))
        assertTrue(chunks.all { it.length <= 5 })
        assertFalse(chunks.any { it.first().isLowSurrogate() || it.last().isHighSurrogate() })

        val speech = ReplySpeech<Long>(this) { _, _, _ -> throw SpeechFailure(SpeechIssue.VoiceUnavailable) }
        speech.toggle(11, "虚构档案馆已经开放。")
        val unavailable = withTimeout(5000) { speech.state.first { it.issue != null }.issue }
        assertEquals(SpeechIssue.VoiceUnavailable, unavailable)
        assertNull(speech.state.value.message)
        speech.stop()
        assertNull(speech.state.value.issue)
    }
}
