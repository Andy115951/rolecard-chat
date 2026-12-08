package app.nicecard.tavern

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatMessageSearchTest {
    @Test
    fun canSearchTitlesAndMessagesTogetherOrIndependently() {
        val titleHits = setOf("Amber notebook", "Amber guide")
        val messageHits = setOf("Garden notebook", "Amber guide")
        val chats = listOf("Amber notebook", "Garden notebook", "Amber guide", "Unrelated map")
        val term = "AMBER"
        fun results(scope: ConversationSearchScope, query: String = term): List<String> =
            chats.filter { scope.matches(it, query, it in messageHits) }

        assertEquals(chats.dropLast(1), results(ConversationSearchScope.All))
        assertEquals(titleHits.toList(), results(ConversationSearchScope.Titles))
        assertEquals(messageHits.toList(), results(ConversationSearchScope.Messages))
        assertEquals(chats, results(ConversationSearchScope.Messages, ""))
        assertEquals("", ConversationSearchScope.Titles.messageQuery(term))
        assertEquals(term, ConversationSearchScope.Messages.messageQuery(term))
        assertEquals(term, ConversationSearchScope.All.messageQuery(term))
    }

    @Test
    fun returnsEachMatchingMessageOnceStartingWithTheNewest() = runBlocking {
        val messages = listOf(
            "The COBALT Lantern is in the archive.",
            "A silver map is on the desk.",
            "Take the cobalt lantern. Return the cobalt lantern later.",
        )
        val results = findChatMessages(messages, "  cobalt LANTERN  ")
        assertEquals(listOf(2, 0), results.map { it.messageIndex })
        assertEquals(listOf("cobalt lantern", "COBALT Lantern"), results.map { it.matchedText })
        assertTrue(findChatMessages(messages, " ").isEmpty())
        assertTrue(findChatMessages(messages, "window").isEmpty())
    }

    @Test
    fun showsAShortUnicodePreviewWithContextAroundTheMatch() = runBlocking {
        val text = "An earlier paragraph. 🌙" + "a".repeat(30) + "\n天文台\n" + "b".repeat(59) + "🌙"
        val match = findChatMessages(listOf(text), "天文台").single()
        assertEquals("天文台", match.matchedText)
        assertTrue(match.before.startsWith("…🌙"))
        assertTrue(match.before.endsWith(" "))
        assertEquals(" " + "b".repeat(59) + "…", match.after)
    }
}
