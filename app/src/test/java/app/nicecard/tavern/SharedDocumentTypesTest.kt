package app.nicecard.tavern

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class SharedDocumentTypesTest {
    @Test
    fun keepsCardsOnThePreviewRouteAndRecognizesChatsByTypeOrFilename() {
        val generic = SharedDocumentTypes.BINARY
        assertEquals(SharedDocumentKind.Card, SharedDocumentTypes.kind("image/png", null))
        assertEquals(SharedDocumentKind.Card, SharedDocumentTypes.kind("application/json", "Moonlit guide.json"))
        assertEquals(SharedDocumentKind.Card, SharedDocumentTypes.kind(generic, "Moonlit guide.PNG"))
        assertEquals(SharedDocumentKind.Card, SharedDocumentTypes.kind(SharedDocumentTypes.CHARX, null))
        assertEquals(SharedDocumentKind.Card, SharedDocumentTypes.kind(generic, "Archive guide.CHARX"))
        assertEquals(SharedDocumentKind.Card, SharedDocumentTypes.kind("application/zip", "Archive guide.charx"))
        assertEquals(SharedDocumentKind.Card, SharedDocumentTypes.kind("application/x-zip-compressed", "Archive guide.charx"))
        assertEquals(SharedDocumentKind.History, SharedDocumentTypes.kind("application/zip", null))
        assertEquals(SharedDocumentKind.History, SharedDocumentTypes.kind("application/x-ndjson", null))
        assertEquals(SharedDocumentKind.History, SharedDocumentTypes.kind("application/json", "Old maps.JSONL"))
        assertEquals(SharedDocumentKind.History, SharedDocumentTypes.kind(generic, "Old maps.zip"))
        assertEquals(SharedDocumentKind.History, SharedDocumentTypes.kind(generic, "Old maps.ndjson"))
        assertNull(SharedDocumentTypes.kind(generic, "Old maps.txt"))
        assertNull(SharedDocumentTypes.kind(generic, null))
        assertFalse(SharedDocumentTypes.accepts("text/plain"))
    }
}
