package app.nicecard.tavern

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SharedCardLinkTest {
    @Test
    fun acceptsOneAddressWithOrWithoutATitle() {
        val address = "https://example.test/card?format=png&name=map%20room"
        assertEquals(address, parseSharedCardLink(address)?.toString())
        assertEquals(address, parseSharedCardLink(StringBuilder("Atlas card\r\n $address \r\n"))?.toString())
        assertEquals(address, parseSharedCardLink("$address\n$address")?.toString())
    }

    @Test
    fun rejectsAmbiguousSharesAndUnsupportedAddresses() {
        assertNull(parseSharedCardLink("Atlas card"))
        assertNull(parseSharedCardLink("http://example.test/card"))
        assertNull(parseSharedCardLink("https://example.test/card\nhttps://example.test/another"))
        assertNull(parseSharedCardLink("http://example.test/card\nhttps://example.test/another"))
        assertNull(parseSharedCardLink("https://fixture-key@example.test/card"))
        assertNull(parseSharedCardLink("https://example.test/" + "x".repeat(MAX_CARD_LINK_LENGTH)))
    }
}
