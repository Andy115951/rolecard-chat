package app.nicecard.tavern

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReplyCheckpointTest {
    private val player = Message(
        id = 4, conversationId = "fictional-archive", role = "user", content = "Where is the blue map?",
    )
    private val checkpoint = ReplyCheckpoint(
        player.conversationId, player.id, originalReply = null, content = "The blue map",
        speakerName = "Iona", replyCharacterMetadata = null, useCurrentSpeaker = false,
    )

    @Test
    fun anAppendedReplyRequiresTheSameLastMessageInTheSameConversation() {
        assertTrue(checkpoint.matches(player))
        assertFalse(checkpoint.matches(player.copy(conversationId = "fictional-garden")))
        assertFalse(checkpoint.matches(player.copy(id = 5, role = "assistant")))
        assertFalse(checkpoint.matches(null))
    }

    @Test
    fun aRecoveredAlternativeRequiresTheOriginalSelectedReply() {
        val selected = player.copy(role = "assistant", content = "The blue map is at the door.")
        val replacement = checkpoint.copy(originalReply = selected.content)
        assertTrue(replacement.matches(selected))
        assertFalse(replacement.matches(selected.copy(content = "Look inside the cabinet.")))
        assertFalse(replacement.matches(selected.copy(role = "user")))
    }
}
