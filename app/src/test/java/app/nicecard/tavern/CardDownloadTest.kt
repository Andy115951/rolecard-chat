package app.nicecard.tavern

import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class CardDownloadTest {
    @Test
    fun acceptsDirectHttpsLinksIncludingSignedQueryParameters() {
        val url = parseCardLink(" https://cards.example/download?fixture=synthetic&format=png ")
        assertNotNull(url)
        assertEquals("synthetic", url?.queryParameter("fixture"))
        assertEquals("png", url?.queryParameter("format"))
        assertNull(parseCardLink("http://cards.example/card.json"))
        assertNull(parseCardLink("https://fixture-user:fixture-password@cards.example/card.json"))
        assertNull(parseCardLink("file:///card.json"))
        assertNull(parseCardLink("https://cards.example/card.json\nhttps://example.test/other"))
        assertNull(parseCardLink("https://cards.example/card.json extra text"))
        assertNull(parseCardLink("https:/cards.example/card.json"))
        assertNull(parseCardLink("https://cards.example/" + "x".repeat(MAX_CARD_LINK_LENGTH)))
    }

    @Test
    fun downloadsTheOriginalCardBytesAndRejectsPagesAndOversizedFiles() {
        val original = CharacterCards.create("Iona", "A fictional keeper of maps.", "Welcome to the archive.")
        val legacy = """{"name":"Mira","first_mes":"Welcome to the fictional tower."}""".encodeToByteArray()
        val link = "https://cards.example"
        val client = CardDownloadClient(OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            assertEquals("GET", request.method)
            assertNull(request.header("Authorization"))
            assertNull(request.header("Cookie"))
            val (status, body) = when (request.url.encodedPath) {
                "/card" -> 200 to original.toResponseBody("application/octet-stream".toMediaType())
                "/legacy" -> 200 to legacy.toResponseBody("application/json".toMediaType())
                "/large" -> 200 to ByteArray(CharacterCards.MAX_FILE_BYTES + 1).toResponseBody()
                "/page" -> 200 to "<html>Fictional card gallery</html>".toResponseBody("text/html".toMediaType())
                else -> 404 to "Missing card".toResponseBody()
            }
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(status).message("Fixture")
                .body(body).build()
        }.build())

        val (bytes, card) = runBlocking { client.fetch(requireNotNull(parseCardLink("$link/card"))) }
        assertArrayEquals(original, bytes)
        assertEquals("Iona", card.name)
        val (legacyBytes, legacyCard) = runBlocking { client.fetch(requireNotNull(parseCardLink("$link/legacy"))) }
        assertArrayEquals(legacy, legacyBytes)
        assertEquals("Mira", legacyCard.name)
        assertEquals("Welcome to the fictional tower.", legacyCard.opening)
        for (path in listOf("large", "page")) {
            assertThrows(InvalidDownloadedCard::class.java) {
                runBlocking { client.fetch(requireNotNull(parseCardLink("$link/$path"))) }
            }
        }
        assertThrows(IOException::class.java) {
            runBlocking { client.fetch(requireNotNull(parseCardLink("$link/missing"))) }
        }
    }
}
