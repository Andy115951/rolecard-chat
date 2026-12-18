package app.nicecard.tavern

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class WorldInfoActivationDelayTest {
    @Test
    fun delaysKeywordAndRecursiveEntriesUntilEnoughMessagesCanBeSent() {
        val book = WorldInfo.read(
            """
            {"originalData":{"recursive_scanning":true},"entries":{
              "0":{"comment":"Gate","key":["gate"],"content":"The corridor has a lantern.","delay":2},
              "1":{"comment":"Lantern","key":["lantern"],"content":"The lantern is silver.","delay":3},
              "2":{"comment":"Notice","key":[],"content":"The archive is quiet.","constant":true,"delay":2}
            }}
            """.trimIndent().encodeToByteArray(),
            "Fictional archive",
        )
        assertFalse(book.limited)
        val prompt = ChatPrompt(null, "", book.lore, "", "", HistoryLength.Custom(1_000), "")
        val draft = "gate " + "sage ".repeat(210).trimEnd()
        val old = ChatTurn("user", "Fictional history that exceeds the limit.")
        val hidden = ChatTurn("assistant", "Do not send this message.", excludedFromContext = true)
        val opening = ChatTurn("assistant", "The archive welcomes you.")

        assertEquals(emptyList<IncludedLore>(), prompt.preview(listOf(hidden), draft).worldInfo)
        val boundary = prompt.preview(listOf(old, hidden), draft)
        assertEquals(1, boundary.history.omittedByLimit)
        assertEquals(1, boundary.history.excludedByUser)
        assertEquals(
            setOf(IncludedLore("Gate", false, LoreActivation.Keyword), IncludedLore("Notice", false, LoreActivation.Always)),
            boundary.worldInfo?.toSet(),
        )
        assertEquals(prompt.request(listOf(old, hidden, ChatTurn("user", draft))), boundary.messages)

        val unlocked = prompt.preview(listOf(old, opening), draft)
        assertTrue(unlocked.worldInfo.orEmpty().contains(IncludedLore("Lantern", false, LoreActivation.Recursive)))
        val stored = listOf(old, ChatTurn("user", draft), opening)
        val regenerate = prompt.preview(stored, "", action = ChatPreviewAction.Regenerate)
        assertEquals(boundary.worldInfo, regenerate.worldInfo)
        assertEquals(prompt.request(stored, ChatGeneration.Regenerate), regenerate.messages)
    }

    @Test
    fun preservesEditedDelayInStandaloneExportsAndChatBackups() {
        val book = WorldInfo.read(
            """
            {"entries":{"1":{"uid":1,"key":["gate"],"content":"A fictional gate.","delay":2}},
             "originalData":{"entries":[{"id":1,"extensions":{"delay":2}}]}}
            """.trimIndent().encodeToByteArray(),
            "Fictional archive",
        )
        val entry = book.entries.single().details
        assertEquals(2, entry.rules.activationDelay)
        val edited = book.withEntry("1", entry.copy(rules = entry.rules.copy(activationDelay = 4)))
        val document = JSONObject(edited.original.decodeToString())
        assertEquals(4, document.getJSONObject("entries").getJSONObject("1").getInt("delay"))
        val mirroredEntry = document.getJSONObject("originalData").getJSONArray("entries").getJSONObject(0)
        assertEquals(4, mirroredEntry.getJSONObject("extensions").getInt("delay"))

        val archive = ByteArrayOutputStream()
        ChatBackups.write(archive, ChatBackup(null, listOf(ChatTurn("user", "gate")), worldInfo = edited))
        val restored = requireNotNull(ChatBackups.read(archive.toByteArray().inputStream()).worldInfo)
        assertEquals(4, restored.lore.entries.single().activationDelay)
    }

    @Test
    fun supportsCardEmbeddedDelayAndClearsItThroughTheEntryEditor() {
        for (version in listOf(2, 3)) {
            val bytes = """
                {"spec":"chara_card_v$version","spec_version":"$version.0","data":{
                  "name":"Iona","character_book":{"entries":[
                    {"name":"Archive","keys":["gate"],"content":"The fictional archive opens.","extensions":{"delay":2}}
                  ]}
                }}
            """.trimIndent().encodeToByteArray()
            val card = CharacterCards.read(bytes)
            assertFalse(card.hasUnsupportedFeatures)
            val entry = card.embeddedLore.single().editableDetails()
            assertEquals(2, entry.rules.activationDelay)
            val draft = "Open the gate."
            val prompt = ChatPrompt(card, "", null, "", "", HistoryLength.Standard, "")
            assertEquals(emptyList<IncludedLore>(), prompt.preview(emptyList(), draft).worldInfo)
            val greeting = ChatTurn("assistant", "Welcome to the archive.")
            val active = listOf(IncludedLore("Archive", true, LoreActivation.Keyword))
            assertEquals(active, prompt.preview(listOf(greeting), draft).worldInfo)

            val updated = entry.copy(rules = entry.rules.copy(activationDelay = 0))
            val edited = CharacterCards.read(CharacterCards.editEmbeddedLore(bytes, 0, updated))
            assertEquals(updated, edited.embeddedLore.single().editableDetails())
            assertEquals(active, ChatPrompt(edited, "", null, "", "", HistoryLength.Standard, "").preview(emptyList(), draft).worldInfo)
        }
    }
}
