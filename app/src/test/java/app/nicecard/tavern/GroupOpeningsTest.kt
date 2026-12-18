package app.nicecard.tavern

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class GroupOpeningsTest {
    private val keeper = """
        {"spec":"chara_card_v3","spec_version":"3.0","data":{
            "name":"Lantern Keeper","nickname":"Iona",
            "description":"Keeper of the fictional garden.",
            "first_mes":"A quiet welcome for {{user}}.",
            "alternate_greetings":["A second quiet welcome."],
            "group_only_greetings":[
                "{{charIfNotGroup}}",
                "{{char}} greets {{user}} with {{group}} nearby. {{groupNotMuted}} wait.",
                "A quiet welcome for {{user}}.",
                "A quiet welcome for {{user}}.",
                "",
                false
            ]
        }}
    """.trimIndent().encodeToByteArray()
    private val scout = CharacterCards.create("Pip", "Scouts the fictional garden.", "")

    @Test
    fun parsesGroupOnlyOpeningsSeparatelyAndKeepsThemDuringCardEdits() {
        val card = CharacterCards.read(keeper)
        assertEquals(
            listOf("A quiet welcome for {{user}}.", "A second quiet welcome."),
            card.greetings,
        )
        assertEquals(listOf(
            "{{charIfNotGroup}}",
            "{{char}} greets {{user}} with {{group}} nearby. {{groupNotMuted}} wait.",
            "A quiet welcome for {{user}}.",
        ), card.groupOnlyGreetings)
        assertEquals("Iona", card.renderOpening("{{charIfNotGroup}}"))
        val edited = CharacterCards.edit(keeper, card.details.copy(description = "A fictional lantern keeper."))
        assertEquals(card.groupOnlyGreetings, CharacterCards.read(edited).groupOnlyGreetings)
        val legacy = keeper.decodeToString().replace("chara_card_v3", "chara_card_v2")
            .replace("\"3.0\"", "\"2.0\"").encodeToByteArray()
        assertTrue(CharacterCards.read(legacy).groupOnlyGreetings.isEmpty())
    }

    @Test
    fun opensWithPreviewedTextAndSpeakerWhileKeepingTheOriginalDefaultAndZipData() = runBlocking<Unit> {
        val cards = mapOf("Pip" to scout, "Iona" to keeper)
        val selection = cards.map { (name, bytes) ->
            val id = characterCardId(bytes)
            LibraryCharacter(id, name, listOf(name), saved = true, format = CardFormat.Json,
                hasGroupOpenings = name == "Iona")
        }
        val role = UserRole("Mira", "A fictional visitor.")
        val read = { card: LibraryCharacter<String> -> cards.getValue(requireNotNull(card.source)) }
        val previews = loadGroupOpeningPreviews(selection, role, read).single().openings
        assertEquals(3, previews.size)
        assertTrue(previews.first().groupOnly)
        assertFalse(previews.last().groupOnly)
        assertEquals("Iona greets Mira with Pip, Iona nearby. Pip, Iona wait.", previews.first().text)

        val blank = prepareGroupChat(selection, GenerationSettings(), role, readCard = read)
        val prepared = prepareGroupChat(selection, GenerationSettings(), role, previews.first().selection, read)
        val opening = prepared.turns.single()
        val keeperId = ReplyCharacterCard.from(keeper).id
        assertEquals(ChatTurn("assistant", previews.first().text, "Iona", replyCharacterId = keeperId), opening)
        assertTrue(blank.turns.isEmpty())
        assertEquals(ReplyCharacterCard.from(scout).id, prepared.preferredReplyCharacterId)
        assertEquals(blank.replyRoundOrder, prepared.replyRoundOrder)
        assertEquals(role.name, prepared.userName)

        val out = ByteArrayOutputStream()
        ChatBackups.write(out, prepared)
        val restored = ChatBackups.read(out.toByteArray().inputStream())
        assertEquals(prepared.turns, restored.turns)
        assertEquals(prepared.preferredReplyCharacterId, restored.preferredReplyCharacterId)
        assertEquals(prepared.savedReplyCharacterIds, restored.savedReplyCharacterIds)
        assertThrows(IllegalStateException::class.java) {
            runBlocking {
                prepareGroupChat(selection, GenerationSettings(), role, GroupOpeningSelection("unselected", 0), read)
            }
        }
    }
}
