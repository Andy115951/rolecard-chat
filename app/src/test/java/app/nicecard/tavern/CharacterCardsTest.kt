package app.nicecard.tavern

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.util.Base64
import java.util.zip.CRC32

class CharacterCardsTest {
    private val fixture = requireNotNull(javaClass.getResourceAsStream("/moonlit-archive.json")).readBytes()
    private val v3Fixture = requireNotNull(javaClass.getResourceAsStream("/cobalt-observatory-v3.json")).readBytes()

    @Test
    fun usesTheRoleplayNameInCardMacrosWhilePreservingMessageText() {
        val card = CharacterCards.read(v3Fixture).copy(examples = "{{user}} greets {{char}}.")
        val turns = listOf(ChatTurn("assistant", "Welcome, User."), ChatTurn("user", "Hello."))
        val context = chatContext(card, turns, "Mira 月")
        assertTrue(context.first().content.contains("User name: Mira 月"))
        assertTrue(context.first().content.contains("Mira 月 greets Arden."))
        assertEquals(turns, context.drop(1))
        assertEquals(turns, chatContext(null, turns, "Mira 月"))
        assertEquals("Welcome, User.", addNames("Welcome, {{user}}.", card.chatName))
    }

    @Test
    fun recentCharactersKeepTheNewestCopyAndDifferentCardsWithTheSameName() = runBlocking {
        val variant = JSONObject(fixture.decodeToString()).apply {
            getJSONObject("data").put("description", "A fictional keeper from a different archive.")
        }.toString().encodeToByteArray()
        val cards = linkedMapOf(
            "recent" to fixture,
            "free chat" to null,
            "damaged" to "Invalid fixture".encodeToByteArray(),
            "variant" to variant,
            "older copy" to fixture.copyOf(),
        )
        val listed = recentCharacters(cards.keys.toList(), cards::get)
        assertEquals(listOf(RecentCharacter("recent", "Iona"), RecentCharacter("variant", "Iona")), listed)
    }

    @Test
    fun v2MetadataSurvivesBothSupportedContainers() {
        val card = CharacterCards.read(fixture)
        assertEquals(card, CharacterCards.read(pngWithCards("chara" to fixture)))
        assertEquals("Iona", card.name)
        assertEquals(2, card.greetings.size)
        assertEquals("Welcome, User. Which map are you looking for?", addNames(card.greetings.first(), card.name))
        assertThrows(IllegalArgumentException::class.java) {
            CharacterCards.read(pngWithCards("chara" to fixture).also { it[30] = (it[30].toInt() xor 1).toByte() })
        }
    }

    @Test
    fun v3UsesNicknameInPromptsAndOffersOnlySoloOpenings() {
        val card = CharacterCards.read(v3Fixture)
        assertEquals(card, CharacterCards.read(pngWithCards("CCV3" to v3Fixture)))
        assertEquals("Arden Vale", card.name)
        assertEquals("Arden", card.chatName)
        assertEquals(
            listOf("Welcome, User. Arden is keeping the observatory open.", "Arden set a chart on the table."),
            card.greetings.map { addNames(it, card.chatName) },
        )
        val prompt = chatContext(card, listOf(ChatTurn("user", "Can I see the comet?"))).first().content
        assertTrue(prompt.contains("Arden keeps a fictional observatory."))
        assertTrue(prompt.contains("The cobalt comet crosses the north window."))
        assertFalse(prompt.contains("regex-only"))
        assertFalse(prompt.contains("decorated entry"))
        assertTrue(card.hasUnsupportedFeatures)
    }

    @Test
    fun v3WinsRegardlessOfMetadataOrderAndInvalidV3FallsBack() {
        val expected = CharacterCards.read(v3Fixture)
        assertEquals(expected, CharacterCards.read(pngWithCards("chara" to fixture, "ccv3" to v3Fixture)))
        assertEquals(expected, CharacterCards.read(pngWithCards("ccv3" to v3Fixture, "chara" to fixture)))
        val recovered = CharacterCards.read(pngWithCards("ccv3" to fixture, "chara" to fixture))
        assertEquals(CharacterCards.read(fixture).copy(hasUnsupportedFeatures = true), recovered)
        assertThrows(IllegalArgumentException::class.java) {
            CharacterCards.read(pngWithCards("ccv3" to fixture))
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
    fun recursiveLoreFollowsActiveEntriesOnceAndKeepsPromptOrder() {
        val turns = listOf(
            ChatTurn("user", "I saw an hourglass earlier."),
            ChatTurn("assistant", "Welcome."),
            ChatTurn("user", "Where is the LANTERN at moonrise?"),
        )

        for (version in listOf(2, 3)) {
            val card = recursiveCard(version, true)
            val prompt = chatContext(card, turns).first().content
            assertTrue(card.recursiveLore)
            assertFalse(card.hasUnsupportedFeatures)
            assertTrue(prompt.contains("A Brass Key is on the landing."))
            assertTrue(prompt.contains("The silver gate leads to the lantern."))
            assertTrue(prompt.contains("The gate opens onto the observatory."))
            assertTrue(prompt.contains("The midnight bell keeps time."))
            assertEquals(1, prompt.lines().count { it == "A Brass Key is on the landing." })
            assertTrue(prompt.indexOf("The gate opens onto the observatory.") < prompt.indexOf("A Brass Key is on the landing."))
            assertFalse(prompt.contains("The hourglass has stopped."))
            assertFalse(prompt.contains("The disabled entry must stay out."))
        }
    }

    @Test
    fun recursiveLoreRequiresAnExplicitOptInAndRespectsSecondaryKeys() {
        val withSecondary = listOf(ChatTurn("user", "Find the lantern at moonrise."))
        for (setting in listOf(null, false)) {
            val card = recursiveCard(3, setting)
            val prompt = chatContext(card, withSecondary).first().content
            assertFalse(card.recursiveLore)
            assertTrue(prompt.contains("A Brass Key is on the landing."))
            assertFalse(prompt.contains("The silver gate leads to the lantern."))
            assertFalse(prompt.contains("The midnight bell keeps time."))
        }

        val withoutSecondary = listOf(ChatTurn("user", "Find the lantern."))
        val prompt = chatContext(recursiveCard(3, true), withoutSecondary).first().content
        assertTrue(prompt.contains("A Brass Key is on the landing."))
        assertFalse(prompt.contains("The silver gate leads to the lantern."))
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

    @Test
    fun keepsTheWholeLatestUserMessageWhenItExceedsTheHistoryWindow() {
        val latest = ChatTurn("user", "Take this note.\n" + "a".repeat(25_000) + "\nWhat changed?")
        val history = listOf(ChatTurn("assistant", "Earlier note."), latest)
        assertEquals(listOf(latest), chatContext(null, history))
        val cardRequest = chatContext(CharacterCards.read(fixture), history)
        assertEquals("system", cardRequest.first().role)
        assertEquals(listOf(latest), cardRequest.drop(1))
    }

    @Test
    fun keepsTheUsefulTailOfAnOlderMessageWithoutSplittingAnEmoji() {
        val marker = "[Earlier part of this message omitted]\n"
        val tail = "The LANTERN is here."
        val question = ChatTurn("user", "x".repeat(24_000 - marker.length - tail.length - 1))
        val answer = ChatTurn("assistant", "There is an orchard. ".repeat(5) + "🗺" + tail)
        val card = CharacterCards.read(fixture)
        val request = chatContext(card, listOf(ChatTurn("user", "An older question."), answer, question))
        assertEquals(3, request.size)
        assertEquals(ChatTurn("assistant", marker + tail), request[1])
        assertTrue(question == request[2])
        assertTrue(request.first().content.contains("The silver lantern lights the stairs."))
        assertFalse(request.first().content.contains("blue orchard"))
    }

    private fun recursiveCard(version: Int, recursive: Boolean?): CharacterCard {
        val metadata = JSONObject(
            """
            {
              "data": {
                "name": "Iona",
                "character_book": {
                  "scan_depth": 1,
                  "entries": [
                    {
                      "keys": ["lantern"], "content": "A Brass Key is on the landing.",
                      "enabled": true, "use_regex": false, "insertion_order": 4
                    },
                    {
                      "keys": ["Brass Key"], "content": "The silver gate leads to the lantern.",
                      "enabled": true, "use_regex": false, "insertion_order": 2,
                      "case_sensitive": true, "selective": true, "secondary_keys": ["moonrise"]
                    },
                    {
                      "keys": ["silver gate"], "content": "The gate opens onto the observatory.",
                      "enabled": true, "use_regex": false, "insertion_order": 1
                    },
                    {
                      "keys": [], "content": "The bell rings in the tower.",
                      "enabled": true, "use_regex": false, "insertion_order": 0, "constant": true
                    },
                    {
                      "keys": ["tower"], "content": "The midnight bell keeps time.",
                      "enabled": true, "use_regex": false, "insertion_order": 3
                    },
                    {
                      "keys": ["hourglass"], "content": "The hourglass has stopped.",
                      "enabled": true, "use_regex": false, "insertion_order": 5
                    },
                    {
                      "keys": ["silver gate"], "content": "The disabled entry must stay out.",
                      "enabled": false, "use_regex": false, "insertion_order": 6
                    }
                  ]
                }
              }
            }
            """.trimIndent(),
        ).put("spec", "chara_card_v" + version).put("spec_version", version.toString() + ".0")
        if (recursive != null) {
            metadata.getJSONObject("data").getJSONObject("character_book").put("recursive_scanning", recursive)
        }
        return CharacterCards.fromJson(metadata.toString())
    }

    private fun pngWithCards(vararg cards: Pair<String, ByteArray>): ByteArray {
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
            cards.forEach { (key, bytes) ->
                chunk("tEXt", "$key\u0000".encodeToByteArray() + Base64.getEncoder().encode(bytes))
            }
            chunk("IEND", byteArrayOf())
        }
        return container.toByteArray()
    }
}
