package app.nicecard.tavern

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class ConversationGroupsTest {
    @Test
    fun resolvesNamesAndDistinguishesAllChatsFromUngroupedChats() {
        val groups = conversationGroupNames(listOf(null, "Garden", "garden", "月下"))
        assertEquals(listOf("Garden", "月下"), groups)
        assertEquals("Garden", resolveConversationGroup("  GARDEN  ", groups))
        assertEquals("Moon Garden", resolveConversationGroup("Moon\t\nGarden", groups))
        assertNull(resolveConversationGroup(" \t ", groups))

        assertTrue(matchesConversationGroup("Garden", "garden"))
        assertFalse(matchesConversationGroup("Garden party", "Garden"))
        assertTrue(matchesConversationGroup(null, ""))
        assertFalse(matchesConversationGroup("Garden", ""))
        assertTrue(matchesConversationGroup("Garden", null))
        assertTrue(matchesConversationGroup(null, null))
    }

    @Test
    fun allowsCaseOnlyRenamesAndRejectsAnotherGroupsName() {
        val groups = listOf("Garden", "Observatory", "月下")
        assertFalse(hasConversationGroupNameConflict("GARDEN", "Garden", groups))
        assertFalse(hasConversationGroupNameConflict("River", "Garden", groups))
        assertTrue(hasConversationGroupNameConflict("observatory", "Garden", groups))
        assertTrue(hasConversationGroupNameConflict("月下", "Garden", groups))
    }

    @Test
    fun restoresGroupAssignmentsAlongsideArchivedChatsAndBranchLinks() = runBlocking {
        val chats = listOf(
            LibraryChat(2L, archived = false, branchSourceIndex = 1, group = "月下花园"),
            LibraryChat(1L, archived = true, pinned = true, group = "月下花园"),
            LibraryChat(3L, archived = false),
        )
        val zip = ByteArrayOutputStream()
        ChatLibrary.write(zip, chats) { ChatBackup(null, listOf(ChatTurn("user", "The fictional garden."))) }
        val bytes = zip.toByteArray()
        ZipInputStream(bytes.inputStream()).use {
            assertEquals("library.json", it.nextEntry.name)
            assertTrue(it.readBytes().decodeToString().contains("\"version\":8"))
        }
        val restored = mutableListOf<LibraryChat>()
        ChatLibrary.read(bytes.inputStream(), expectedOverview = ChatLibrary.readOverview(bytes.inputStream())) { _, chat, _ ->
            restored += chat
        }
        assertEquals(chats, restored)
    }

    @Test
    fun refusesGroupMetadataFromOldVersionsAndInvalidGroupNames() {
        for ((version, group) in listOf(7 to "\"Garden\"", 8 to "\"  Garden\"", 8 to "\"\"", 8 to "null", 8 to "1")) {
            val zip = ByteArrayOutputStream()
            ZipOutputStream(zip).use {
                it.putNextEntry(ZipEntry("library.json"))
                it.write("""
                    {"format":"nicecard-library","version":$version,"chats":[
                        {"updatedAt":1,"archived":false,"group":$group}
                    ]}
                """.trimIndent().encodeToByteArray())
            }
            assertThrows(RuntimeException::class.java) {
                ChatLibrary.readOverview(zip.toByteArray().inputStream())
            }
        }
    }
}
