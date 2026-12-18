package app.nicecard.tavern

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ChatBranchesTest {
    private data class Chat(val id: Int, val source: Int? = null)

    @Test
    fun findsEveryGenerationOfOneStoryAndKeepsMainlineAndCurrentChatFirst() {
        val mainline = Chat(1)
        val upperBranch = Chat(2, mainline.id)
        val current = Chat(3, upperBranch.id)
        val nextBranch = Chat(4, current.id)
        val distantBranch = Chat(5, nextBranch.id)
        val otherBranch = Chat(6, mainline.id)
        val otherLeaf = Chat(7, otherBranch.id)
        val unrelated = Chat(8)
        val all = listOf(unrelated, otherLeaf, distantBranch, nextBranch, current, upperBranch, otherBranch, mainline)
        assertEquals(
            listOf(
                StoryBranch(mainline, isMainline = true, isCurrent = false, source = null),
                StoryBranch(current, isMainline = false, isCurrent = true, source = upperBranch),
                StoryBranch(otherLeaf, isMainline = false, isCurrent = false, source = otherBranch),
                StoryBranch(distantBranch, isMainline = false, isCurrent = false, source = nextBranch),
                StoryBranch(nextBranch, isMainline = false, isCurrent = false, source = current),
                StoryBranch(upperBranch, isMainline = false, isCurrent = false, source = mainline),
                StoryBranch(otherBranch, isMainline = false, isCurrent = false, source = mainline),
            ),
            storyBranches(current, all, Chat::id, Chat::source),
        )
        assertEquals(
            StoryBranch(mainline, isMainline = true, isCurrent = true, source = null),
            storyBranches(mainline, all, Chat::id, Chat::source).first(),
        )
        assertEquals(emptyList<StoryBranch<Chat>>(), storyBranches(unrelated, all, Chat::id, Chat::source))
    }

    @Test
    fun keepsSurvivingBranchesTogetherWhenTheirOriginalChatIsMissing() {
        val firstBranch = Chat(2, 1)
        val secondBranch = Chat(3, 1)
        val leaf = Chat(4, firstBranch.id)
        assertEquals(
            listOf(
                StoryBranch(leaf, isMainline = false, isCurrent = true, source = firstBranch),
                StoryBranch(secondBranch, isMainline = false, isCurrent = false, source = null),
                StoryBranch(firstBranch, isMainline = false, isCurrent = false, source = null),
            ),
            storyBranches(leaf, listOf(Chat(5), secondBranch, firstBranch), Chat::id, Chat::source),
        )
    }

    @Test
    fun keepsLeavesUnderTheSameStoryWhenIntermediateBranchesWereDeleted() {
        val mainline = Chat(1)
        val sibling = Chat(4, mainline.id)
        val leaf = Chat(5, 3)
        val links = mapOf(3 to 2, 2 to 1)
        val withMainline = storyBranches(leaf, listOf(mainline, sibling), Chat::id, Chat::source, links)
        assertEquals(listOf(mainline, leaf, sibling), withMainline.map { it.chat })
        assertEquals(null, withMainline.single { it.chat == leaf }.source)
        assertEquals(mainline, withMainline.single { it.isCurrent }.availableSource)

        val withoutMainline = storyBranches(leaf, listOf(sibling), Chat::id, Chat::source, links)
        assertEquals(listOf(leaf, sibling), withoutMainline.map { it.chat })
        assertTrue(withoutMainline.none { it.isMainline })
        assertEquals(null, withoutMainline.single { it.isCurrent }.availableSource)

        val presentSource = Chat(3, sibling.id)
        val liveStory = storyBranches(leaf, listOf(mainline, sibling, presentSource), Chat::id, Chat::source, links)
        assertEquals(presentSource, liveStory.single { it.isCurrent }.source)
        assertEquals(presentSource, liveStory.single { it.isCurrent }.availableSource)
    }

    @Test
    fun visitsEachChatOnceWithoutInventingAMainlineWhenOldLinksAreCyclic() {
        val first = Chat(1, 2)
        val second = Chat(2, 1)
        val current = Chat(3, first.id)
        val story = storyBranches(current, listOf(first, second, current), Chat::id, Chat::source)
        assertEquals(listOf(current, first, second), story.map { it.chat })
        assertEquals(listOf(current), story.filter { it.isCurrent }.map { it.chat })
        assertEquals(emptyList<StoryBranch<Chat>>(), story.filter { it.isMainline })
    }

    @Test
    fun comparesUnevenTranscriptsAtTheLastSharedMessageOrTheFirstDifference() {
        val first = "A fictional bridge"
        val longer = listOf(first, "A fictional stairway")
        val preview = { content: String -> StoryComparisonMessage(content, "Cal", emptyList()) }
        val compare = compareStoryTranscripts(
            listOf(first), longer, String::equals, preview, preview, { index, _ -> index },
        )
        assertEquals(1, compare.sharedMessages)
        assertEquals(null, compare.current.firstDifference)
        assertEquals(0, compare.current.openAt)
        assertEquals(longer.last(), compare.other.firstDifference?.content)
        assertEquals(1, compare.other.openAt)
        val empty = compareStoryTranscripts(
            emptyList(), longer, String::equals, preview, preview, { index, _ -> index },
        )
        assertEquals(0, empty.sharedMessages)
        assertEquals(null, empty.current.openAt)
        assertEquals(first, empty.other.firstDifference?.content)
        assertEquals(0, empty.other.openAt)
    }

    @Test
    fun previewsTheChangeNearTheEndOfALongSharedReply() {
        val beginning = "A page from the fictional archive.\n".repeat(90) + "The door is "
        val ending = ". Mira sets down a lantern."
        val other = beginning + "closed" + ending
        val current = beginning + "open" + ending
        val comparison = compareReplyText(current, other)
        val currentMessage = requireNotNull(comparison.current.firstDifference)
        val otherMessage = requireNotNull(comparison.other.firstDifference)
        val currentExcerpt = requireNotNull(currentMessage.textDifference)
        val otherExcerpt = requireNotNull(otherMessage.textDifference)
        assertEquals(current, currentMessage.content)
        assertEquals(other, otherMessage.content)
        assertTrue(currentExcerpt.before.startsWith("…"))
        assertTrue(currentExcerpt.before.endsWith("The door is "))
        assertEquals(currentExcerpt.before, otherExcerpt.before)
        assertEquals("open", currentExcerpt.changed)
        assertEquals("closed", otherExcerpt.changed)
        assertEquals(ending, currentExcerpt.after)
        assertEquals(ending, otherExcerpt.after)
    }

    @Test
    fun previewsAnInsertionAndMakesWhitespaceChangesVisible() {
        val insertion = compareReplyText("Follow the blue path.", "Follow the path.")
        assertEquals(StoryTextExcerpt("Follow the ", "blue ", "path."), insertion.current.firstDifference?.textDifference)
        assertEquals(StoryTextExcerpt("Follow the ", "", "path."), insertion.other.firstDifference?.textDifference)

        val whitespace = compareReplyText("Follow\nMira.", "Follow Mira.")
        assertEquals("↵", whitespace.current.firstDifference?.textDifference?.changed)
        assertEquals("·", whitespace.other.firstDifference?.textDifference?.changed)
    }

    @Test
    fun keepsEmojiWholeAcrossChangedTextBoundaries() {
        val pairs = listOf("🐈" to "🐕", "\uD83C\uDF00" to "\uD83D\uDF00")
        for ((current, other) in pairs) {
            val compared = compareReplyText("A sign $current appears.", "A sign $other appears.")
            assertEquals(StoryTextExcerpt("A sign ", current, " appears."), compared.current.firstDifference?.textDifference)
            assertEquals(StoryTextExcerpt("A sign ", other, " appears."), compared.other.firstDifference?.textDifference)
        }
    }

    private fun compareReplyText(current: String, other: String): StoryComparison<Int> {
        val preview = { content: String -> StoryComparisonMessage(content, "Cal", emptyList()) }
        return compareStoryTranscripts(listOf(current), listOf(other), String::equals, preview, preview) { index, _ -> index }
    }

    @Test
    fun distinguishesBranchTitlesEvenWithLongSourceTitles() {
        assertEquals("Garden", distinctBranchTitle("Garden", emptyList()))
        assertEquals("Garden (3)", distinctBranchTitle("Garden", listOf("garden", "Garden (2)")))
        val title = "A".repeat(MAX_CONVERSATION_TITLE_LENGTH)
        assertEquals(title.take(MAX_CONVERSATION_TITLE_LENGTH - 4) + " (2)", distinctBranchTitle(title, listOf(title)))
    }

    @Test
    fun libraryPreservesAnIndexLinkWhenTheSourceIsAfterTheBranch() = runBlocking {
        val chats = listOf(LibraryChat(2L, archived = false, branchSourceIndex = 1), LibraryChat(1L, archived = true))
        val content = listOf("The fictional branch.", "The fictional source.")
        val zip = ByteArrayOutputStream()
        ChatLibrary.write(zip, chats) { index ->
            ChatBackup(null, listOf(ChatTurn("user", content[index])))
        }

        val restored = mutableListOf<LibraryChat>()
        val overview = ChatLibrary.readOverview(zip.toByteArray().inputStream())
        ChatLibrary.read(zip.toByteArray().inputStream(), expectedOverview = overview) { index, chat, backup ->
            assertEquals(content[index], backup.turns.single().content)
            restored += chat
        }
        assertEquals(chats, restored)
    }

    @Test
    fun refusesInvalidOrCyclicBranchLinksBeforeRestoringChats() {
        val indexes = listOf(7 to "1", 7 to "2", 7 to "0", 1 to "1")
        for ((version, source) in indexes) {
            val file = ByteArrayOutputStream()
            ZipOutputStream(file).use { zip ->
                zip.putNextEntry(ZipEntry("library.json"))
                val index = """
                    {"format":"nicecard-library","version":$version,"chats":[
                      {"updatedAt":1,"archived":false,"branchSourceIndex":$source},
                      {"updatedAt":2,"archived":false,"branchSourceIndex":0}]}
                """.trimIndent()
                zip.write(index.encodeToByteArray())
                zip.closeEntry()
            }
            assertThrows(IllegalArgumentException::class.java) {
                ChatLibrary.readOverview(file.toByteArray().inputStream())
            }
        }
    }
}
