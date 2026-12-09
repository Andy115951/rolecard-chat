package app.nicecard.tavern

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SavedOpeningTemplatesTest {
    @get:Rule val folder = TemporaryFolder()

    @Test
    fun restoresAnIndependentGroupSetupWithoutItsTranscriptOrDraft() {
        val navigator = ReplyCharacterCard.from(CharacterCards.create("Arden", "Draws fictional maps.", ""))
        val keeper = ReplyCharacterCard.from(CharacterCards.create("Iona", "Keeps a fictional lighthouse.", ""))
        val group = ChatBackup(
            originalCard = null,
            turns = listOf(ChatTurn("user", "Old fictional conversation")),
            title = "Existing conversation",
            userName = "Traveler",
            userPersona = "Fictional adventurer",
            worldInfo = WorldInfo.read("""{"entries":{}}""".encodeToByteArray(), "Harbor"),
            additionalWorldBooks = listOf(WorldInfo.read("""{"entries":{}}""".encodeToByteArray(), "Tides")),
            generationSettings = GenerationSettings(temperature = 0.6),
            memory = "Old fictional memory",
            draft = ChatDraft(0, "Old fictional draft"),
        ).withSavedReplyCharacter(navigator).withSavedReplyCharacter(keeper)
            .withPreferredReplyCharacter(keeper)
            .copy(replyRoundOrder = listOf(keeper.id, navigator.id))

        val root = folder.root.toPath().resolve("templates")
        SavedOpeningTemplates(root).save("Harbor story", group, "demo-model")
        val reopened = SavedOpeningTemplates(root)
        val item = reopened.list().single()
        val template = reopened.read(item.id)
        assertEquals("Harbor story", template.setup.title)
        assertEquals("demo-model", template.modelOverride)
        assertEquals(group.userName, template.setup.userName)
        assertEquals(group.userPersona, template.setup.userPersona)
        assertEquals("Harbor", template.setup.worldInfo?.name)
        assertEquals(listOf("Tides"), template.setup.additionalWorldBooks.map(WorldInfo::name))
        assertEquals(group.generationSettings, template.setup.generationSettings)
        assertEquals(group.savedReplyCharacterIds, template.setup.savedReplyCharacterIds)
        assertEquals(group.preferredReplyCharacterId, template.setup.preferredReplyCharacterId)
        assertEquals(group.replyRoundOrder, template.setup.replyRoundOrder)
        assertTrue(template.setup.turns.isEmpty())
        assertTrue(template.setup.memory.isEmpty())
        assertNull(template.setup.draft)
    }

    @Test
    fun keepsSeparateCopiesWhenNamesMatchAndRemovesOnlyTheChosenTemplate() {
        val store = SavedOpeningTemplates(folder.root.toPath())
        val blank = ChatBackup(null, emptyList())
        store.save("Harbor", blank, null)
        store.save("harbor", blank, "sample-model")
        val templates = store.list()
        assertEquals(listOf("Harbor", "harbor (2)"), templates.map(OpeningTemplateSummary::name))
        store.remove(templates.first().id)
        assertEquals(listOf(templates.last()), store.list())
        assertEquals("sample-model", store.read(templates.last().id).modelOverride)
    }
}
