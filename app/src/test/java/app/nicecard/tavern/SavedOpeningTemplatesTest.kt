package app.nicecard.tavern

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.DataInputStream
import java.nio.file.Files
import java.util.UUID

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
        assertEquals(
            OpeningTemplateDetails(listOf("Iona", "Arden"), "Traveler", listOf("Harbor", "Tides"), "demo-model"),
            reopened.details(item.id),
        )
    }

    @Test
    fun renamesARestoredTemplateInPlaceAndKeepsItsNameWhenRestoredAgain() {
        val root = folder.root.toPath()
        val batch = root.resolve("restored")
        val local = root.resolve("opening-templates")
        val store = SavedOpeningTemplates(local) { listOf(batch) }
        val localSetup = ChatBackup(null, emptyList(), userName = "Mira")
        store.save("Harbor", localSetup, "sample-local-model")
        val localId = store.list().single().id
        val restoredId = UUID.randomUUID()
        val incoming = OpeningTemplate(localSetup.copy(title = "River", userName = "Arden"), "sample-restored-model")
        store.restoredTemplateWriter { batch }(restoredId, incoming)
        val file = batch.resolve("opening-templates/$restoredId.template")
        fun payload() = DataInputStream(Files.newInputStream(file)).use { input ->
            input.readInt()
            input.readUTF()
            input.readBytes()
        }
        val before = payload()

        assertEquals("HARBOR", store.rename(localId, "HARBOR"))
        assertEquals("harbor (2)", store.rename(restoredId, " harbor "))
        assertThrows(IllegalArgumentException::class.java) { store.rename(restoredId, "   ") }
        assertArrayEquals(before, payload())
        val reopened = SavedOpeningTemplates(local) { listOf(batch) }
        val unusedBatch = root.resolve("another-restore")
        reopened.restoredTemplateWriter { unusedBatch }(restoredId, incoming)

        assertTrue(Files.notExists(unusedBatch))
        assertEquals(listOf(OpeningTemplateSummary(localId, "HARBOR"), OpeningTemplateSummary(restoredId, "harbor (2)")), reopened.list())
        val renamed = reopened.read(restoredId)
        assertEquals("Arden", renamed.setup.userName)
        assertEquals("sample-restored-model", renamed.modelOverride)
    }

    @Test
    fun anUnavailableTemplateModelRequiresAChoiceForOnlyTheNewChat() {
        val first = requireNotNull(ModelConnection.parse("https://fixture.example/v1", "fixture-default", "synthetic-key"))
        val second = requireNotNull(ModelConnection.parse("https://fixture.example/v1", "fixture-alternate", "synthetic-key"))
        val unavailable = requireNotNull(ModelConnection.parse("https://fixture.example/v1", "fixture-removed", "synthetic-key"))
        val profiles = ConnectionProfiles(listOf(first, second))
        val store = SavedOpeningTemplates(folder.root.toPath())
        store.save("Fictional observatory", ChatBackup(null, emptyList()), unavailable.storageKey)
        val template = store.read(store.list().single().id)

        assertNull(template.launchModel(profiles, requested = null))
        assertNull(template.launchModel(profiles, OpeningTemplateLaunchModel(unavailable.storageKey)))
        assertEquals(OpeningTemplateLaunchModel(second.storageKey), template.launchModel(profiles, OpeningTemplateLaunchModel(second.storageKey)))
        assertEquals(OpeningTemplateLaunchModel(null), template.launchModel(profiles, OpeningTemplateLaunchModel(null)))
        assertEquals(OpeningTemplateLaunchModel(null), template.launchModel(ConnectionProfiles(), OpeningTemplateLaunchModel(null)))
        assertEquals(OpeningTemplateLaunchModel(unavailable.storageKey), template.launchModel(profiles.save(unavailable, makeDefault = false), requested = null))
        assertEquals(unavailable.storageKey, store.read(store.list().single().id).modelOverride)
        assertEquals(first.id, profiles.active?.id)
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
