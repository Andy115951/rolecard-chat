package app.nicecard.tavern

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatDraftTest {
    @Test
    fun interruptedDeletionKeepsTheSameDraftOnEitherSideOfTheHistoryWrite() {
        val text = "Keep the map\nand the lantern."
        val previous = ChatDraft(4, text)
        assertEquals(previous, ChatDraft.decode("4\n$text"))
        val staged = ChatDraft(2, text, beforeDeletion = 4)
        val restored = requireNotNull(ChatDraft.decode(staged.encode()))
        assertEquals(staged, restored)
        assertTrue(restored.matches(4))
        assertTrue(restored.matches(2))
        assertFalse(restored.matches(3))
        assertFalse(staged.copy(beforeDeletion = null).matches(4))
        assertNull(ChatDraft.decode("2,-2\n$text"))
    }
}
