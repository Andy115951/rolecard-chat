package app.nicecard.tavern

import androidx.compose.runtime.saveable.SaverScope
import app.nicecard.tavern.ui.LibraryExportRequest
import app.nicecard.tavern.ui.chatIdListSaver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.util.UUID

class LibraryExportRequestTest {
    private val scope = SaverScope { it is Boolean || it is LongArray || it is ArrayList<*> }

    @Test
    fun documentPickerRestoresTheExactArchiveAndSelection() {
        val chatbox = LibraryExportRequest(
            chatIds = listOf("harbor", "tower"),
            chatbox = ChatboxExportOptions(includeVersions = false, includeExcluded = true),
        )
        val requests = listOf(
            chatbox,
            LibraryExportRequest(chatIds = listOf("harbor"), includeDrafts = true),
            LibraryExportRequest(includeDrafts = true),
            LibraryExportRequest(libraryItemsOnly = true),
        )
        for (request in requests) {
            val saved = with(libraryRequestSaver) { scope.save(request) }
            assertEquals(request, libraryRequestSaver.restore(requireNotNull(saved)))
        }
        assertEquals("rolecard-chatbox-v2.zip", chatbox.filename)
    }

    @Test
    fun largeChatSelectionKeepsExactIdsAndOrderAcrossPickerAndConfirmation() {
        val ids = List(10_000) { UUID(-it.toLong(), it.toLong()).toString() }
        val packed = with(chatIdListSaver) { requireNotNull(scope.save(ids)) }
        assertEquals(20_000, (packed as LongArray).size)
        assertEquals(ids, chatIdListSaver.restore(packed))
        val request = LibraryExportRequest(chatIds = ids, chatbox = ChatboxExportOptions())
        val saved = with(libraryRequestSaver) { requireNotNull(scope.save(request)) }
        assertEquals(request, libraryRequestSaver.restore(saved))
    }

    @Test
    fun otherPickersCanKeepOpaqueAndCaseSensitiveIds() {
        val ids = listOf(UUID(1, 2).toString(), "ABCDEF12-ABCD-4444-CCCC-12ABCDEF0000", "import-42")
        val state = with(chatIdListSaver) { requireNotNull(scope.save(ids)) }
        assertEquals(ids, chatIdListSaver.restore(state))
    }

    @Test
    fun chatboxCannotFallBackToTheWholeLibraryOrIncludeDrafts() {
        val options = ChatboxExportOptions()
        assertThrows(IllegalArgumentException::class.java) { LibraryExportRequest(chatbox = options) }
        assertThrows(IllegalArgumentException::class.java) { LibraryExportRequest(chatIds = emptyList(), chatbox = options) }
        assertThrows(IllegalArgumentException::class.java) {
            LibraryExportRequest(chatIds = listOf("harbor"), includeDrafts = true, chatbox = options)
        }
    }
}
