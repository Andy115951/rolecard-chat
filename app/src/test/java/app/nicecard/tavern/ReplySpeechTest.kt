package app.nicecard.tavern

import app.nicecard.tavern.ui.MessageSpeechLabels
import app.nicecard.tavern.ui.messageAction
import app.nicecard.tavern.ui.replySpeechSource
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
import java.util.Locale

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

        speech.toggle(1, ReplySpeechSource("**Fictional gate.** [Read the map.](https://example.com/map)"))
        assertEquals("Fictional gate. Read the map.", withTimeout(5000) { started.receive() })
        speech.toggle(2, ReplySpeechSource("The fictional archive is open."))
        assertEquals("Fictional gate. Read the map.", withTimeout(5000) { stopped.receive() })
        assertEquals("The fictional archive is open.", withTimeout(5000) { started.receive() })
        assertEquals(2, speech.state.value.message)
        speech.stopIfChanged { if (it == 2) ReplySpeechSource("The fictional archive is closed.") else null }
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
        speech.toggle(4, ReplySpeechSource(text))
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
        speech.stopIfChanged { ReplySpeechSource("The fictional archive has closed.") }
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
        speech.toggle(11, ReplySpeechSource("虚构档案馆已经开放。"))
        val unavailable = withTimeout(5000) { speech.state.first { it.issue != null }.issue }
        assertEquals(SpeechIssue.VoiceUnavailable, unavailable)
        assertNull(speech.state.value.message)
        speech.stop()
        assertNull(speech.state.value.issue)
    }

    @Test
    fun theVisibleTranslationUsesItsSelectedVoiceAndStopsWhenRevealingTheOriginal() = runBlocking {
        val started = Channel<Pair<List<String>, Locale>>(Channel.UNLIMITED)
        val stopped = Channel<Unit>(Channel.UNLIMITED)
        val wait = CompletableDeferred<Unit>()
        val speech = ReplySpeech<Int>(this) { segments, locale, _ ->
            try {
                started.send(segments to locale)
                wait.await()
            } finally {
                stopped.trySend(Unit)
            }
        }
        val original = "The fictional harbor opens at dawn."
        val translated = SavedMessageTranslation(Locale.CANADA_FRENCH, "**Le port fictif ouvre à l’aube.**")
        val source = replySpeechSource(original, own = false, translation = translated)
        val labels = MessageSpeechLabels("Read aloud", "Read translation aloud", "Resume reading", "Stop reading")
        val action = requireNotNull(speech.messageAction(2, source, speech.state.value, labels))
        assertEquals(labels.readTranslation, action.label)
        action.perform()
        val expected = listOf("Le port fictif ouvre à l’aube.") to Locale.CANADA_FRENCH
        assertEquals(expected, withTimeout(5_000) { started.receive() })
        assertEquals(Locale.CANADA_FRENCH, speech.state.value.translationLocale)

        speech.pauseOrResume()
        withTimeout(5_000) { stopped.receive() }
        assertEquals(labels.resume, speech.messageAction(2, source, speech.state.value, labels)?.label)
        speech.pauseOrResume()
        assertEquals(expected, withTimeout(5_000) { started.receive() })

        speech.stopIfChanged { replySpeechSource(original, own = false, translation = null) }
        withTimeout(5_000) { stopped.receive() }
        assertNull(speech.state.value.message)
        assertTrue(started.tryReceive().isFailure)
        assertNull(replySpeechSource(original, own = true, translation = null))
        assertEquals(source, replySpeechSource(original, own = true, translation = translated))
    }
}
