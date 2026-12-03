package app.nicecard.tavern

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.util.Base64
import java.util.zip.CRC32

class CharacterCardsTest {
    private val fixture = requireNotNull(javaClass.getResourceAsStream("/moonlit-archive.json")).readBytes()

    @Test
    fun v2MetadataSurvivesBothSupportedContainers() {
        val card = CharacterCards.read(fixture)
        assertEquals(card, CharacterCards.read(pngWithCard(fixture)))
        assertEquals("Iona", card.name)
        assertEquals(2, card.greetings.size)
        assertEquals("Welcome, User. Which map are you looking for?", addNames(card.greetings.first(), card.name))
        assertThrows(IllegalArgumentException::class.java) {
            CharacterCards.read(pngWithCard(fixture).also { it[30] = (it[30].toInt() xor 1).toByte() })
        }
    }

    @Test
    fun contextCarriesCharacterAndOnlyMatchingEnabledLore() {
        val turns = listOf(
            ChatTurn("assistant", "Welcome."),
            ChatTurn("user", "Where is the LANTERN?"),
        )
        val prompt = chatContext(CharacterCards.read(fixture), turns)
        assertEquals("system", prompt.first().role)
        val content = prompt.first().content
        assertTrue(content.contains("Iona is the fictional keeper"))
        assertTrue(content.contains("A visitor arrives after closing time"))
        assertTrue(content.contains("Can I borrow a map?"))
        assertTrue(content.contains("The silver lantern lights the stairs."))
        assertFalse(content.contains("blue orchard"))
        assertFalse(content.contains("disabled entry"))
        assertEquals(turns, prompt.drop(1))
    }

    @Test
    fun loreDoesNotScanOutsideCardDepth() {
        val turns = listOf(
            ChatTurn("user", "I brought a lantern."),
            ChatTurn("assistant", "Welcome."),
            ChatTurn("user", "May I enter?"),
        )
        assertFalse(chatContext(CharacterCards.read(fixture), turns).first().content.contains("silver lantern"))
    }

    @Test
    fun plainChatKeepsConversationWithoutAddingCharacterInstructions() {
        val turns = listOf(
            ChatTurn("user", "Hello!"),
            ChatTurn("assistant", "Hi there."),
            ChatTurn("user", "Can you help me brainstorm?"),
        )
        assertEquals(turns, chatContext(null, turns))
    }

    private fun pngWithCard(bytes: ByteArray): ByteArray {
        val container = ByteArrayOutputStream()
        DataOutputStream(container).use { output ->
            output.write(byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10))
            fun chunk(type: String, data: ByteArray) {
                val typed = type.encodeToByteArray() + data
                val crc = CRC32().apply { update(typed) }
                output.writeInt(data.size)
                output.write(typed)
                output.writeInt(crc.value.toInt())
            }
            chunk("tEXt", "chara\u0000".encodeToByteArray() + Base64.getEncoder().encode(bytes))
            chunk("IEND", byteArrayOf())
        }
        return container.toByteArray()
    }
}
