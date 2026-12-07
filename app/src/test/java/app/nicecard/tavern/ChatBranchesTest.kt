package app.nicecard.tavern

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ChatBranchesTest {
    private data class Chat(val id: Int, val source: Int? = null)

    @Test
    fun findsSourceChildrenAndSiblingBranchesWithoutInferringLinksFromUnrelatedChats() {
        val source = Chat(1)
        val current = Chat(2, source.id)
        val sibling = Chat(3, source.id)
        val child = Chat(4, current.id)
        val unrelated = Chat(5)
        val all = listOf(unrelated, sibling, child, current, source)
        assertEquals(
            listOf(
                RelatedChat(source, ChatBranchRelation.Source),
                RelatedChat(child, ChatBranchRelation.Child),
                RelatedChat(sibling, ChatBranchRelation.Sibling),
            ),
            relatedChats(current, all, Chat::id, Chat::source),
        )
        assertEquals(
            listOf(RelatedChat(child, ChatBranchRelation.Child), RelatedChat(sibling, ChatBranchRelation.Sibling)),
            relatedChats(current, all - source, Chat::id, Chat::source),
        )
        assertEquals(emptyList<RelatedChat<Chat>>(), relatedChats(unrelated, all, Chat::id, Chat::source))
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
