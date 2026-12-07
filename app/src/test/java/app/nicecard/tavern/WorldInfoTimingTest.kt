package app.nicecard.tavern

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

class WorldInfoTimingTest {
    @Test
    fun countsEligibleMessagesAndDoesNotExtendStickyOnRepeatedMatches() {
        val world = archive()
        val prompt = chatPrompt(world)
        val trigger = ChatTurn("user", "Open the fictional gate.")
        val activation = prompt.prepareRequest(listOf(trigger), ChatGeneration.Normal)
        assertEquals(1, activation.loreActivations.size)
        assertFalse(world.limited)
        assertEquals(emptyList<IncludedLore>(), prompt.preview(listOf(trigger), "Look around.").worldInfo)

        val firstReply = ChatTurn("assistant", "Welcome, visitor.", loreActivations = activation.loreActivations)
        val base = listOf(trigger, firstReply)
        val sticky = prompt.preview(base, "Look around.")
        assertEquals(listOf(IncludedLore("Gate", false, LoreActivation.Sticky)), sticky.worldInfo)
        assertEquals(sticky.messages, prompt.prepareRequest(base + ChatTurn("user", "Look around."), ChatGeneration.Normal).messages)

        val repeated = base + ChatTurn("user", "Look at the gate.")
        assertTrue(prompt.prepareRequest(repeated, ChatGeneration.Normal).loreActivations.isEmpty())
        val lastSticky = repeated + ChatTurn("assistant", "A fictional lamp shines.")
        assertEquals(LoreActivation.Sticky, prompt.preview(lastSticky, "", action = ChatPreviewAction.Next).worldInfo?.single()?.activation)

        val cooling = prompt.preview(lastSticky, "Open the gate.")
        assertEquals(emptyList<IncludedLore>(), cooling.worldInfo)
        val excluded = ChatTurn("assistant", "An excluded line.", excludedFromContext = true)
        assertEquals(cooling.worldInfo, prompt.preview(lastSticky + excluded, "Open the gate.").worldInfo)
        val stillCooling = lastSticky + ChatTurn("user", "Open the gate.")
        assertEquals(emptyList<IncludedLore>(), prompt.preview(stillCooling + ChatTurn("assistant", "Wait."), "", action = ChatPreviewAction.Next).worldInfo)
        val ready = stillCooling + ChatTurn("assistant", "Wait.")
        assertEquals(LoreActivation.Keyword, prompt.preview(ready, "Open the gate.").worldInfo?.single()?.activation)

        val draft = "quiet ".repeat(180)
        val cropped = chatPrompt(world, historyLength = HistoryLength.Custom(1_000)).preview(base, draft)
        assertEquals(2, cropped.history.omittedByLimit)
        assertEquals(LoreActivation.Sticky, cropped.worldInfo?.single()?.activation)
    }

    @Test
    fun preservesTimingThroughZipAndClearsAChangedEntryOrReply() {
        val world = archive()
        val first = ChatTurn("user", "The fictional gate.")
        val prompt = chatPrompt(world)
        val prepared = prompt.prepareRequest(listOf(first), ChatGeneration.Normal)
        val response = ChatTurn("assistant", "Welcome.", loreActivations = prepared.loreActivations)
        val source = ChatBackup(
            null, listOf(first, response, ChatTurn("user", "Quiet.")), worldInfo = world,
            promptOverrides = ChatPromptOverrides(scenario = "The fictional archive."), authorNote = AuthorNote("A fictional note."),
        )
        val zip = ByteArrayOutputStream()
        ChatBackups.write(zip, source)
        val bytes = zip.toByteArray()
        ZipInputStream(bytes.inputStream()).use {
            assertEquals("conversation.json", it.nextEntry.name)
            assertEquals(16, JSONObject(it.readBytes().decodeToString()).getInt("version"))
        }
        val restored = ChatBackups.read(bytes.inputStream())
        assertEquals(source.turns, restored.turns)
        assertEquals(source.promptOverrides, restored.promptOverrides)
        assertEquals(source.authorNote, restored.authorNote)
        val branch = restored.copy(turns = restored.turns.take(2))
        val book = requireNotNull(restored.worldInfo)
        assertEquals(LoreActivation.Sticky, chatPrompt(book).preview(branch.turns, "Quiet.").worldInfo?.single()?.activation)

        val revised = book.withEntry("0", book.entries.single().details.copy(content = "A revised fictional gate."))
        assertEquals(emptyList<IncludedLore>(), chatPrompt(revised).preview(branch.turns, "Quiet.").worldInfo)
        val changed = branch.withReplyVersion("Find another path.")
        assertTrue(changed.turns.last().loreActivations.isEmpty())
        assertEquals(emptyList<IncludedLore>(), chatPrompt(book).preview(changed.turns, "Quiet.").worldInfo)
    }

    @Test
    fun usesEmbeddedDurationsAndPreservesNewContinuationActivations() {
        val bytes = """
            {"spec":"chara_card_v2","spec_version":"2.0","data":{"name":"Iona","character_book":{"entries":[
              {"name":"Lantern","keys":["lantern"],"content":"A fictional lantern shines.","extensions":{"sticky":2,"cooldown":3}}
            ]}}}
        """.trimIndent().encodeToByteArray()
        val card = CharacterCards.read(bytes)
        assertFalse(card.hasUnsupportedFeatures)
        val details = card.embeddedLore.single().editableDetails()
        assertEquals(LoreTiming(2, 3), details.rules.timing)
        val edited = CharacterCards.editEmbeddedLore(bytes, 0, details.copy(rules = details.rules.copy(timing = LoreTiming(3, 1))))
        val changedCard = CharacterCards.read(edited)
        assertEquals(LoreTiming(3, 1), changedCard.embeddedLore.single().rules.timing)

        val prompt = chatPrompt(card = changedCard)
        val conversation = listOf(ChatTurn("user", "Hello."), ChatTurn("assistant", "Find the lantern."))
        val continuation = prompt.prepareRequest(conversation, ChatGeneration.Continue)
        assertEquals(true, continuation.loreActivations.single().afterReply)
        assertTrue(prompt.prepareRequest(conversation, ChatGeneration.Regenerate).loreActivations.isEmpty())
        val continued = conversation.dropLast(1) + conversation.last().copy(loreActivations = continuation.loreActivations)
        assertEquals(LoreActivation.Sticky, prompt.preview(continued, "Book.").worldInfo?.single()?.activation)
        assertEquals(continuation.loreActivations, prompt.prepareRequest(continued, ChatGeneration.Continue).loreActivations)
    }

    @Test
    fun stickyEntryReservesItsInclusionGroupAndCooldownAloneBlocksRematching() {
        val world = WorldInfo.read("""
            {"entries":{
              "0":{"comment":"Gate","key":["gate"],"content":"The fictional gate glows.","sticky":2,"group":"scene"},
              "1":{"comment":"Door","key":["door"],"content":"The fictional door glows.","group":"scene","groupOverride":true,"order":200},
              "2":{"comment":"Bell","key":["gate","door"],"content":"A fictional bell rings.","cooldown":2}
            }}
        """.trimIndent().encodeToByteArray(), "Fictional world")
        val prompt = chatPrompt(world)
        val first = ChatTurn("user", "Open the gate.")
        val recorded = prompt.prepareRequest(listOf(first), ChatGeneration.Normal).loreActivations
        assertEquals(2, recorded.size)
        val history = listOf(first, ChatTurn("assistant", "Welcome.", loreActivations = recorded))
        assertEquals(listOf(IncludedLore("Gate", false, LoreActivation.Sticky)), prompt.preview(history, "Try the door.").worldInfo)
        val advanced = history + listOf(ChatTurn("user", "Quiet."), ChatTurn("assistant", "Hello."))
        assertEquals(setOf("Door", "Bell"), prompt.preview(advanced, "Try the door.").worldInfo.orEmpty().map { it.title }.toSet())
    }

    private fun archive(): WorldInfo = WorldInfo.read("""
        {"entries":{"0":{"comment":"Gate","key":["gate"],"content":"The fictional gate glows.","scanDepth":1,"sticky":3,"cooldown":2}}}
    """.trimIndent().encodeToByteArray(), "Fictional archive")

    private fun chatPrompt(
        world: WorldInfo? = null,
        card: CharacterCard? = null,
        historyLength: HistoryLength = HistoryLength.Standard,
    ): ChatPrompt = ChatPrompt(card, "", world?.lore, "", "", historyLength, "")
}
