package app.nicecard.tavern

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatDraftTest {
    @Test
    fun addsAMultilineQuoteBelowTheExistingReplyAndKeepsItOnReopen() {
        val reply = "Can we use the map?"
        val quote = "The cabinet is locked.\r\n\r\n    Use the blue key."
        val draft = chatDraftWithQuote(reply, "Iona\nVale", quote)
        val expected = "$reply\n\n> [Iona Vale]\n>\n> The cabinet is locked.\n>\n>     Use the blue key."
        assertEquals(expected, draft)
        val reopened = requireNotNull(ChatDraft.decode(ChatDraft(2, draft).encode()))
        assertEquals(expected, reopened.text)
        val preview = ChatPrompt(null, "", null, "", "", HistoryLength.Standard, "").preview(emptyList(), reopened.text)
        assertEquals(ChatTurn("user", expected), preview.messages.last())
        assertEquals("\n\n> [Iona]\n>\n> Read the atlas.", chatDraftWithQuote("", "Iona", "Read the atlas."))
    }

    @Test
    fun keepsOverLimitQuotedTextAvailableForReview() {
        val draft = "r".repeat(MAX_CHAT_DRAFT_LENGTH - 8)
        val proposed = chatDraftWithQuote(draft, "Iona", "Read the atlas.")
        assertTrue(proposed.startsWith(draft))
        assertTrue(proposed.endsWith("Read the atlas."))
        assertNull(ChatDraft.decode(ChatDraft(1, proposed).encode()))
    }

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
