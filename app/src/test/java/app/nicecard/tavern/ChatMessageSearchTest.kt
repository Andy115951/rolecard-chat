package app.nicecard.tavern

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
        assertEquals(messageHits.toList(), results(ConversationSearchScope.Bookmarks))
        assertEquals(messageHits.toList(), results(ConversationSearchScope.Bookmarks, ""))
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
        ).map { SearchableChatMessage(it) }
        val results = findChatMessages(messages, "  cobalt LANTERN  ")
        assertEquals(listOf(2, 0), results.map { it.messageIndex })
        assertEquals(listOf("cobalt lantern", "COBALT Lantern"), results.map { it.matchedText })
        assertTrue(findChatMessages(messages, " ").isEmpty())
        assertTrue(findChatMessages(messages, "window").isEmpty())
    }

    @Test
    fun canFindOneSpeakersTextAndPictureMessagesWithinBookmarks() = runBlocking {
        val messages = listOf(
            SearchableChatMessage("The fictional room is open.", "Neri", bookmarked = true),
            SearchableChatMessage("Tell Neri to bring a map.", "Mira", bookmarked = true),
            SearchableChatMessage("", "Neri", bookmarked = true),
            SearchableChatMessage("Follow the fictional lanterns.", "Neri"),
        )

        val speakerMatches = findChatMessages(messages, " neRI ", bySpeaker = true)
        assertEquals(listOf(3, 2, 0), speakerMatches.map { it.messageIndex })
        assertEquals("Follow the fictional lanterns.", speakerMatches.first().before)
        assertEquals("", speakerMatches[1].before)
        val bookmarks = findChatMessages(messages, "Neri", bookmarkedOnly = true, bySpeaker = true)
        assertEquals(listOf(2, 0), bookmarks.map { it.messageIndex })
        assertEquals(listOf(1), findChatMessages(messages, "Neri", bookmarkedOnly = true).map { it.messageIndex })
    }

    @Test
    fun bookmarkSearchFindsSpeakersAndMatchesBeyondTheVisibleExcerpt() = runBlocking {
        val body = "A fictional guide describes the observatory. ".repeat(12) + "The COBALT Lantern opens the door."
        val latest = BookmarkedMessage(41, "Cobalt Keeper", "The annotated map is on the desk.")
        val older = BookmarkedMessage(5, "Iona", body)
        val unrelated = BookmarkedMessage(0, "Arden", "The stairs are open.")
        val bookmarks = listOf(latest, older, unrelated)

        val results = findBookmarkedMessages(bookmarks, "  cobalt  ")
        assertEquals(listOf(41, 5), results.map { it.message.index })
        assertNull(results.first().excerpt)
        assertEquals("COBALT", results.last().excerpt?.matchedText)
        assertEquals(" Lantern opens the door.", results.last().excerpt?.after)
        assertEquals(bookmarks, findBookmarkedMessages(bookmarks, "").map { it.message })
        assertTrue(findBookmarkedMessages(bookmarks, "missing").isEmpty())
    }

    @Test
    fun showsAShortUnicodePreviewWithContextAroundTheMatch() = runBlocking {
        val text = "An earlier paragraph. 🌙" + "a".repeat(30) + "\n天文台\n" + "b".repeat(59) + "🌙"
        val match = findChatMessages(listOf(SearchableChatMessage(text)), "天文台").single()
        assertEquals("天文台", match.matchedText)
        assertTrue(match.before.startsWith("…🌙"))
        assertTrue(match.before.endsWith(" "))
        assertEquals(" " + "b".repeat(59) + "…", match.after)
    }
}
