package app.nicecard.tavern

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.util.UUID
import kotlinx.coroutines.runBlocking

class SavedOpeningTemplatesTest {
    @get:Rule val folder = TemporaryFolder()

    @Test
    fun openingSettingsKeepOriginalBooksAndCopyReusedBooksIntoTheNewChat() {
        fun world(name: String, text: String) = WorldInfo.read(
            """{"entries":{"0":{"key":["harbor"],"content":"$text"}}}""".encodeToByteArray(), name,
        )
        val original = world("Harbor", "The fictional harbor is quiet.")
        val attached = world("Tides", "The fictional tide is rising.")
        val library = SavedWorldBooks(folder.root.toPath().resolve("world-books.json"))
        val chart = library.save("Chart", world("Chart", "A fictional route crosses the bay.")).single()
        val beacon = library.save("Beacon", world("Beacon", "A fictional beacon marks the inlet."))
            .first { it.name == "Beacon" }
        val setup = ChatBackup(null, emptyList(), worldInfo = original, additionalWorldBooks = listOf(attached))
        val settings = OpeningChatSettings(null, GenerationSettings(), setup.openingWorldBooks(chart))
        val unchanged = settings.applyTo(setup)
        assertEquals(original, unchanged.worldInfo)
        assertEquals(listOf(attached), unchanged.additionalWorldBooks)

        val configured = settings.copy(books = settings.books + OpeningWorldBook.Saved(chart)).applyTo(setup)
        val out = ByteArrayOutputStream()
        ChatBackups.write(out, configured)
        val restored = ChatBackups.read(out.toByteArray().inputStream())
        assertEquals("Harbor", restored.worldInfo?.name)
        assertEquals(listOf("Tides", "Chart"), restored.additionalWorldBooks.map(WorldInfo::name))
        assertEquals(listOf("Tides"), setup.additionalWorldBooks.map(WorldInfo::name))

        val fresh = settings.copy(books = null.openingWorldBooks(chart) + OpeningWorldBook.Saved(beacon)).applyTo(setup)
        assertEquals("Chart", fresh.worldInfo?.name)
        assertEquals(listOf("Beacon"), fresh.additionalWorldBooks.map(WorldInfo::name))

        val withoutPrimary = settings.copy(books = settings.books.drop(1)).applyTo(setup)
        assertNull(withoutPrimary.worldInfo)
        assertEquals(listOf(attached), withoutPrimary.additionalWorldBooks)
    }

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
        val details = reopened.details(item.id)
        assertEquals(listOf("Iona", "Arden"), details.characters)
        assertEquals(UserRole("Traveler", "Fictional adventurer"), details.playerRole)
        assertEquals(listOf("Harbor", "Tides"), details.settings.books.map(OpeningWorldBook::name))
        assertEquals(group.generationSettings, details.settings.generation)
        assertEquals("demo-model", details.settings.modelOverride)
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
    fun replacesARestoredTemplateWithoutDuplicatingItOrChangingItsName() {
        val root = folder.root.toPath()
        val batch = root.resolve("restored")
        val local = root.resolve("opening-templates")
        val store = SavedOpeningTemplates(local) { listOf(batch) }
        val id = UUID.randomUUID()
        val old = OpeningTemplate(ChatBackup(null, emptyList(), title = "Harbor", userName = "Mira"), "fixture-model")
        store.restoredTemplateWriter { batch }(id, old)
        val setup = ChatBackup(
            originalCard = null,
            turns = listOf(ChatTurn("user", "Fictional log entry")),
            title = "Current chat title",
            userName = "Arden",
            worldInfo = WorldInfo.read("""{"entries":{}}""".encodeToByteArray(), "Tides"),
            draft = ChatDraft(0, "Fictional draft"),
            memory = "Fictional memory",
        )

        assertThrows(IllegalArgumentException::class.java) {
            store.update(id, setup.copy(savedReplyCharacterIds = setOf("missing-snapshot")), null)
        }
        assertEquals(old, store.read(id))
        store.update(id, setup, null)

        val reopened = SavedOpeningTemplates(local) { listOf(batch) }
        assertEquals(listOf(OpeningTemplateSummary(id, "Harbor")), reopened.list())
        assertTrue(Files.notExists(local.resolve("$id.template")))
        val updated = reopened.read(id)
        assertEquals("Harbor", updated.setup.title)
        assertEquals("Arden", updated.setup.userName)
        assertEquals("Tides", updated.setup.worldInfo?.name)
        assertNull(updated.modelOverride)
        assertTrue(updated.setup.turns.isEmpty())
        assertTrue(updated.setup.memory.isEmpty())
        assertNull(updated.setup.draft)
        assertThrows(NoSuchFileException::class.java) { store.update(UUID.randomUUID(), setup, null) }
        assertEquals(listOf(OpeningTemplateSummary(id, "Harbor")), reopened.list())
    }

    @Test
    fun pinsARestoredTemplateWithoutChangingItsSetupAndClearsThePinWhenRemoved() {
        val directory = folder.root.toPath().resolve("opening-templates")
        val batch = folder.root.toPath().resolve("restored")
        val store = SavedOpeningTemplates(directory) { listOf(batch) }
        val id = UUID.randomUUID()
        val setup = ChatBackup(null, emptyList(), title = "Zeta", userName = "Fictional navigator")
        val template = OpeningTemplate(setup, "fixture-model")
        store.save("Aster", setup, null)
        store.restoredTemplateWriter { batch }(id, template)
        assertEquals(listOf("Aster", "Zeta"), store.list().map(OpeningTemplateSummary::name))

        store.setPinned(id, true)
        store.setPinned(id, true)
        val reopened = SavedOpeningTemplates(directory) { listOf(batch) }
        assertEquals(OpeningTemplateSummary(id, "Zeta", pinned = true), reopened.list().first())
        assertEquals(template, reopened.read(id))
        assertEquals("Zephyr", reopened.rename(id, "Zephyr"))
        assertEquals(OpeningTemplateSummary(id, "Zephyr", pinned = true), reopened.list().first())

        reopened.setPinned(id, false)
        assertEquals(listOf("Aster", "Zephyr"), reopened.list().map(OpeningTemplateSummary::name))
        reopened.setPinned(id, true)
        reopened.remove(id)
        reopened.restoredTemplateWriter { batch }(id, template)
        assertEquals(OpeningTemplateSummary(id, "Zeta"), reopened.list().last())
    }

    @Test
    fun editsSavedTemplateSettingsInPlaceAndKeepsTheGroupSetup() {
        val root = folder.root.toPath()
        val batch = root.resolve("restored")
        val store = SavedOpeningTemplates(root.resolve("opening-templates")) { listOf(batch) }
        val navigator = ReplyCharacterCard.from(CharacterCards.create("Arden", "Draws fictional maps.", ""))
        val keeper = ReplyCharacterCard.from(CharacterCards.create("Iona", "Keeps a fictional lighthouse.", ""))
        val harbor = WorldInfo.read("""{"entries":{}}""".encodeToByteArray(), "Fictional harbor")
        val initial = ChatBackup(null, emptyList(), title = "Fictional voyage", userName = "Traveler", worldInfo = harbor)
            .withSavedReplyCharacter(navigator)
            .withSavedReplyCharacter(keeper)
            .withPreferredReplyCharacter(keeper)
            .copy(replyRoundOrder = listOf(keeper.id, navigator.id), replyInstructions = "Keep replies brief.")
        val id = UUID.randomUUID()
        store.restoredTemplateWriter { batch }(id, OpeningTemplate(initial, "fixture-model"))

        val narrator = UserRole("Navigator", "Charts the fictional islands.")
        val generation = GenerationSettings(temperature = 0.4)
        val settings = OpeningChatSettings(null, generation, emptyList())
        store.editSetup(id, narrator, null)
        val roleOnly = store.read(id)
        assertEquals("fixture-model", roleOnly.modelOverride)
        assertEquals(harbor.name, roleOnly.setup.worldInfo?.name)

        val newOrder = listOf(navigator.id, keeper.id)
        assertEquals(listOf(keeper.id, navigator.id), store.details(id).replyRoundOrder)
        val singleChat = roleOnly.launchSetup(OpeningTemplateChoices(replyRoundOrder = newOrder)).setup
        assertEquals(newOrder, singleChat.replyRoundOrder)
        assertEquals(keeper.id, singleChat.preferredReplyCharacterId)
        assertEquals(initial.replyRoundOrder, store.read(id).setup.replyRoundOrder)

        store.editSetup(id, null, settings, replyRoundOrder = newOrder)
        val reopened = SavedOpeningTemplates(root.resolve("opening-templates")) { listOf(batch) }
        assertEquals(listOf(OpeningTemplateSummary(id, "Fictional voyage")), reopened.list())
        assertEquals(narrator, reopened.details(id).playerRole)
        val edited = reopened.read(id)
        assertNull(edited.modelOverride)
        assertNull(edited.setup.worldInfo)
        assertEquals(generation, edited.setup.generationSettings)
        assertEquals(initial.savedReplyCharacterIds, edited.setup.savedReplyCharacterIds)
        assertEquals(initial.preferredReplyCharacterId, edited.setup.preferredReplyCharacterId)
        assertEquals(newOrder, edited.setup.replyRoundOrder)
        assertEquals(newOrder, edited.launchSetup(OpeningTemplateChoices()).setup.replyRoundOrder)
        assertEquals(initial.replyInstructions, edited.setup.replyInstructions)
        val withoutOrder = edited.launchSetup(OpeningTemplateChoices(replyRoundOrder = emptyList())).setup
        assertTrue(withoutOrder.replyRoundOrder.isEmpty())
        assertEquals(initial.savedReplyCharacterIds, withoutOrder.savedReplyCharacterIds)
        assertEquals(newOrder, reopened.read(id).setup.replyRoundOrder)
        assertTrue(Files.notExists(root.resolve("opening-templates/$id.template")))
    }

    @Test
    fun storesAGroupOpeningWithTheTemplateAndAllowsASingleChatToSkipIt() = runBlocking {
        val navigator = ReplyCharacterCard.from(CharacterCards.create("Arden", "Draws fictional maps.", ""))
        val keeper = ReplyCharacterCard.from(CharacterCards.create("Iona", "Keeps a fictional lighthouse.", "Welcome, {{user}}."))
        val setup = ChatBackup(null, emptyList(), userName = "Traveler")
            .withSavedReplyCharacter(navigator).withSavedReplyCharacter(keeper)
            .withPreferredReplyCharacter(navigator)
            .copy(replyRoundOrder = listOf(navigator.id, keeper.id))
        val store = SavedOpeningTemplates(folder.root.toPath().resolve("opening-templates"))
        store.save("Fictional harbor", setup, null)
        val id = store.list().single().id
        assertTrue(store.read(id).launchSetup(OpeningTemplateChoices()).setup.turns.isEmpty())

        val opening = store.details(id).openings.single { it.speakerName == "Iona" }.openings.single().selection
        store.editSetup(id, null, null, OpeningTemplateGreeting(opening))
        store.editSetup(id, UserRole("Mariner"), null)
        val saved = store.read(id)
        assertTrue(saved.setup.turns.isEmpty())
        assertEquals(OpeningTemplateGreeting(opening), store.details(id).defaultOpening)
        assertEquals("Welcome, Mariner.", saved.launchSetup(OpeningTemplateChoices()).setup.turns.single().content)
        val temporary = saved.launchSetup(OpeningTemplateChoices(roleOverride = UserRole("Visitor"))).setup
        assertEquals("Welcome, Visitor.", temporary.turns.single().content)
        assertEquals(keeper.id, temporary.turns.single().replyCharacterId)
        assertEquals(navigator.id, temporary.preferredReplyCharacterId)
        assertEquals(setup.replyRoundOrder, temporary.replyRoundOrder)
        assertTrue(saved.launchSetup(OpeningTemplateChoices(opening = OpeningTemplateGreeting(null))).setup.turns.isEmpty())
        assertEquals(OpeningTemplateGreeting(opening), store.read(id).defaultOpening)

        val library = ByteArrayOutputStream()
        ChatLibrary.write(library, emptyList(), openingTemplateIds = listOf(id), openingTemplateAt = store::read) {
            error("No conversations expected")
        }
        var restored: OpeningTemplate? = null
        ChatLibrary.read(library.toByteArray().inputStream(), restoreTemplate = { restoredId, template ->
            assertEquals(id, restoredId)
            restored = template
        }) { _, _, _ -> error("No conversations expected") }
        assertEquals(OpeningTemplateGreeting(opening), requireNotNull(restored).defaultOpening)
        assertEquals("Welcome, Mariner.", requireNotNull(restored).launchSetup(OpeningTemplateChoices()).setup.turns.single().content)

        store.update(id, setup, null)
        assertEquals(OpeningTemplateGreeting(opening), store.read(id).defaultOpening)
        store.editSetup(id, null, null, OpeningTemplateGreeting(null))
        assertEquals(OpeningTemplateGreeting(null), store.read(id).defaultOpening)
    }

    @Test
    fun remembersAnExplicitSoloGreetingOrPlayerOpeningAcrossABackup() = runBlocking {
        val card = CharacterCards.create(
            CharacterDetails("Fictional keeper", "Keeps an imaginary harbor.", "The dock is quiet."),
            listOf("Welcome to the fictional harbor, {{user}}."),
        )
        val source = ChatBackup(card, emptyList(), userName = "Traveler")
        val store = SavedOpeningTemplates(folder.root.toPath().resolve("opening-templates"))
        store.save("Fictional solo harbor", source, null)
        val id = store.list().single().id
        assertTrue(store.read(id).launchSetup(OpeningTemplateChoices()).chooseSoloOpening)

        val opening = store.details(id).openings.single().openings[1]
        assertEquals("Welcome to the fictional harbor, Traveler.", opening.text)
        store.editSetup(id, null, null, OpeningTemplateGreeting(opening.selection))
        val alternate = store.read(id).launchSetup(OpeningTemplateChoices(roleOverride = UserRole("Visitor")))
        assertFalse(alternate.chooseSoloOpening)
        assertEquals("Welcome to the fictional harbor, Visitor.", alternate.setup.turns.single().content)

        store.update(id, source.copy(originalCard = CharacterCards.create("Fictional archivist", "Keeps an imaginary archive.", "Come in.")), null)
        assertNull(store.read(id).defaultOpening)
        assertTrue(store.read(id).launchSetup(OpeningTemplateChoices()).chooseSoloOpening)

        store.editSetup(id, null, null, OpeningTemplateGreeting(null))
        val library = ByteArrayOutputStream()
        ChatLibrary.write(library, emptyList(), openingTemplateIds = listOf(id), openingTemplateAt = store::read) {
            error("No conversations expected")
        }
        var restored: OpeningTemplate? = null
        ChatLibrary.read(library.toByteArray().inputStream(), restoreTemplate = { _, template ->
            restored = template
        }) { _, _, _ -> error("No conversations expected") }
        assertEquals(OpeningTemplateGreeting(null), requireNotNull(restored).defaultOpening)
        val blank = requireNotNull(restored).launchSetup(OpeningTemplateChoices())
        assertFalse(blank.chooseSoloOpening)
        assertTrue(blank.setup.turns.isEmpty())
        assertEquals("Traveler", blank.setup.userName)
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
