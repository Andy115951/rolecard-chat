package app.nicecard.tavern.desktop

import app.nicecard.tavern.CardFormat
import app.nicecard.tavern.AuthorNote
import app.nicecard.tavern.AuthorNotePosition
import app.nicecard.tavern.QuickPhrase
import app.nicecard.tavern.MAX_CHAT_DRAFT_LENGTH
import app.nicecard.tavern.MAX_MEMORY_SOURCE_LENGTH
import app.nicecard.tavern.appendQuickPhrase
import app.nicecard.tavern.CharacterCards
import app.nicecard.tavern.CardImportStatus
import app.nicecard.tavern.SavedCharacterCards
import app.nicecard.tavern.characterCardId
import app.nicecard.tavern.conversationSearchCandidates
import app.nicecard.tavern.CharacterDetails
import app.nicecard.tavern.ChatBackup
import app.nicecard.tavern.ChatboxExportOptions
import app.nicecard.tavern.AdvancedSampling
import app.nicecard.tavern.ChatGeneration
import app.nicecard.tavern.ChatBackups
import app.nicecard.tavern.ChatDraft
import app.nicecard.tavern.ChatImage
import app.nicecard.tavern.ChatReadingPosition
import app.nicecard.tavern.completeSpeakerMention
import app.nicecard.tavern.ChatExportFormat
import app.nicecard.tavern.ChatImportFailure
import app.nicecard.tavern.ChatImportIssue
import app.nicecard.tavern.ChatImportResult
import app.nicecard.tavern.ChatImports
import app.nicecard.tavern.ChatLibrary
import app.nicecard.tavern.ChatMigrationSource
import app.nicecard.tavern.ChatPreviewAction
import app.nicecard.tavern.chatPreviewActions
import app.nicecard.tavern.ChatPromptOverrides
import app.nicecard.tavern.ChatTurn
import app.nicecard.tavern.ChatTokenUsage
import app.nicecard.tavern.ReplyUsageRecord
import app.nicecard.tavern.TokenUsage
import app.nicecard.tavern.ReplyVersion
import app.nicecard.tavern.ReplyCharacterCard
import app.nicecard.tavern.SpeakerListChoice
import app.nicecard.tavern.SpeakerListEdit
import app.nicecard.tavern.replyRoundOptions
import app.nicecard.tavern.replyRoundRequest
import app.nicecard.tavern.withSavedReplyCharacter
import app.nicecard.tavern.withPreferredReplyCharacter
import app.nicecard.tavern.ConnectionTest
import app.nicecard.tavern.ConnectionId
import app.nicecard.tavern.ConnectionProfiles
import app.nicecard.tavern.GenerationPreset
import app.nicecard.tavern.GenerationSettings
import app.nicecard.tavern.LibraryRestoreSelection
import app.nicecard.tavern.LibraryRestoreSourceChanged
import app.nicecard.tavern.LoreSpeakerFilter
import app.nicecard.tavern.LoreSpeakerMode
import app.nicecard.tavern.OpeningTemplateChoices
import app.nicecard.tavern.OpeningTemplateGreeting
import app.nicecard.tavern.OpeningTemplateLaunchModel
import app.nicecard.tavern.SillyTavernBackup
import app.nicecard.tavern.InvalidSillyTavernGenerationPreset
import app.nicecard.tavern.DeepSeekThinking
import app.nicecard.tavern.EmbeddedLoreEdit
import app.nicecard.tavern.editableDetails
import app.nicecard.tavern.renderOpening
import app.nicecard.tavern.HistoryLength
import app.nicecard.tavern.versionsAt
import app.nicecard.tavern.historicalSpeakerNames
import app.nicecard.tavern.speakerCardsByName
import app.nicecard.tavern.ModelClient
import app.nicecard.tavern.ModelConnection
import app.nicecard.tavern.ModelError
import app.nicecard.tavern.OpeningChatSettings
import app.nicecard.tavern.OpeningWorldBook
import app.nicecard.tavern.UnfinishedReplyRound
import app.nicecard.tavern.LibraryBackupOverview
import app.nicecard.tavern.LibraryItemKind
import app.nicecard.tavern.LibraryItemPosition
import app.nicecard.tavern.LibraryItemRestoreSelection
import app.nicecard.tavern.LibraryRestoreCancelled
import app.nicecard.tavern.LibraryRestorePhase
import app.nicecard.tavern.LibraryRestoreTask
import app.nicecard.tavern.LibraryChat
import app.nicecard.tavern.LocalBackupResult
import app.nicecard.tavern.LocalBackups
import app.nicecard.tavern.UserRole
import app.nicecard.tavern.WorldInfo
import app.nicecard.tavern.SavedWorldBook
import app.nicecard.tavern.SavedMessageTranslation
import app.nicecard.tavern.LoreActivation
import app.nicecard.tavern.LoreTrialExclusion
import app.nicecard.tavern.WorldBookTrialEdit
import app.nicecard.tavern.WorldInfoEntryDetails
import app.nicecard.tavern.WorldInfoSettings
import app.nicecard.tavern.WorldInfoEntryRules
import app.nicecard.tavern.WorldInfoMatching
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import app.nicecard.tavern.RecentReplySpeaker
import app.nicecard.tavern.recentReplySpeakers
import app.nicecard.tavern.storyBranches
import app.nicecard.tavern.ui.chatToResume
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.QueueDispatcher
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.FileTime
import java.nio.file.NoSuchFileException
import java.util.concurrent.TimeUnit
import java.util.concurrent.LinkedBlockingQueue
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import java.io.ByteArrayOutputStream
import java.io.FilterInputStream
import java.awt.image.BufferedImage
import javax.imageio.ImageIO

class DesktopTavernTest {
    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun chatboxExportUsesTheCurrentTitleAndOnlyTheRequestedChats() = runBlocking<Unit> {
        val root = temporary.newFolder().toPath()
        val storage = DesktopStorage(root.resolve("library"))
        val first = storage.create(ChatBackup(null, listOf(ChatTurn("user", "Lantern")), title = "Old title"))
        val other = storage.create(ChatBackup(null, listOf(ChatTurn("assistant", "Other chat")), title = "Sea"))
        val current = storage.setPinned(storage.rename(first.summary, "Harbor"), true)
        val archive = root.resolve("export-v2.zip")
        storage.exportChatbox(archive, setOf(current.id), ChatboxExportOptions())
        ZipFile(archive.toFile()).use { zip ->
            val manifest = JSONObject(zip.getInputStream(zip.getEntry("manifest.json")).reader().use { it.readText() })
            assertEquals(1, manifest.getJSONArray("sessions").length())
            val item = manifest.getJSONArray("sessions").getJSONObject(0)
            assertNotEquals(current.id.toString(), item.getString("id"))
            val session = JSONObject(zip.getInputStream(zip.getEntry(item.getString("path"))).reader().use { it.readText() })
            assertEquals("Harbor", session.getString("name"))
            assertTrue(session.getBoolean("starred"))
            assertFalse(session.toString().contains("Other chat"))
        }
        val before = Files.readAllBytes(archive)
        val invalid = setOf(other.summary.id, UUID.randomUUID())
        val failure = runCatching { storage.exportChatbox(archive, invalid, ChatboxExportOptions()) }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
        assertTrue(before.contentEquals(Files.readAllBytes(archive)))
    }

    @Test
    fun previewsChatboxBackupAndRestoresOnlySelectedChats() = runBlocking<Unit> {
        val root = Files.createTempDirectory("rolecard-chatbox-flow")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val archive = root.resolve("fictional-chatbox.zip")
            ZipOutputStream(Files.newOutputStream(archive)).use { zip ->
                val files = mapOf(
                    "manifest.json" to """{"format":"chatbox-backup","formatVersion":2,"sessions":[{"path":"sessions/a/session.json"},{"path":"sessions/b/session.json"}]}""",
                    "sessions/a/session.json" to """{"name":"Harbor","messages":[{"role":"user","content":"Where is the map?"}]}""",
                    "sessions/b/session.json" to """{"name":"Archive","messages":[{"role":"assistant","content":"On the blue shelf."}]}""",
                )
                for ((name, contents) in files) {
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(contents.encodeToByteArray())
                    zip.closeEntry()
                }
            }
            val storage = DesktopStorage(root.resolve("library"))
            val tavern = DesktopTavern(scope, storage, TestConnections())
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            requireNotNull(tavern.importConversation(archive)).join()
            val preview = requireNotNull(tavern.state.value.libraryRestore)
            assertEquals(ChatMigrationSource.Chatbox, preview.migration?.source)
            assertTrue(storage.list().isEmpty())
            val choices = tavern.readLibraryRestoreChats(preview)
            val selected = choices.chats.single { it.preview.title == "Archive" }
            val selection = LibraryRestoreSelection(preview.selectionSourceId, setOf(selected.position), choices.sourceHash)
            requireNotNull(tavern.confirmLibraryRestore(selection)).join()
            val restored = storage.list().single()
            assertEquals("Archive", restored.title)
            assertEquals("On the blue shelf.", storage.open(restored.id).backup.turns.single().content)
            assertEquals(ChatMigrationSource.Chatbox, tavern.state.value.libraryRestoreNotice?.source)
            assertFalse(requireNotNull(preview.migration).file.exists())
        } finally {
            scope.cancel()
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun editedCharacterChangesNewRequestsAndOpeningsWhileKeepingHistoryAndDraft() = runBlocking {
        val folder = temporary.newFolder().toPath()
        val store = DesktopStorage(folder.resolve("chats"))
        val original = CharacterCards.create("Arden", "Organises the old archive.", "The old archive is open.")
        val opening = ChatTurn("assistant", "The old archive is open.")
        val source = store.create(ChatBackup(original, listOf(opening), title = "Archive visit"))
        val second = store.create(ChatBackup(original, listOf(opening)))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val connection = ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")
                val tavern = DesktopTavern(scope, store, TestConnections(connection))
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.open(source.summary.id)).join()
                tavern.draft("Where can I find the map?")
                val edit = CharacterCards.read(original).details.copy(
                    name = "Iona",
                    description = "Keeps the blue maps.",
                    opening = "The map room is open, {{user}}.",
                    personality = "Patient with visitors.",
                    scenario = "An atlas is missing.",
                    examples = "{{char}}: Let’s check the reading room.",
                    tags = listOf("Imaginary moon charts", "Blue atlas"),
                )
                requireNotNull(tavern.editCharacter(edit) {}).join()
                val saved = store.open(source.summary.id)
                assertEquals(edit, saved.card?.details)
                assertEquals("Archive visit", saved.summary.title)
                assertEquals(listOf(opening), saved.backup.turns)
                assertEquals("Where can I find the map?", tavern.state.value.draft)
                assertArrayEquals(original, store.open(second.summary.id).backup.originalCard)
                assertEquals(0, server.requestCount)

                val export = folder.resolve("edited.zip")
                withTimeout(5_000) { requireNotNull(tavern.export(export, ChatExportFormat.Backup)).join() }
                val backup = Files.newInputStream(export).use(ChatBackups::read)
                assertEquals(edit, CharacterCards.read(requireNotNull(backup.originalCard)).details)

                server.enqueue(stream("Look upstairs."))
                tavern.send()
                withTimeout(5_000) {
                    tavern.state.first { it.partial == null && it.active?.backup?.turns?.lastOrNull()?.content == "Look upstairs." }
                }
                val request = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8()
                val system = JSONObject(request).getJSONArray("messages").getJSONObject(0).getString("content")
                assertTrue(system.contains(edit.description))
                assertTrue(system.contains("Personality: Patient with visitors."))
                assertTrue(system.contains("Scenario: An atlas is missing."))
                assertTrue(system.contains("Iona: Let’s check the reading room."))
                assertTrue(request.contains(opening.content))
                assertFalse(request.contains("Organises the old archive."))
                assertFalse(request.contains("Imaginary moon charts"))

                tavern.newChatWithCharacter()
                val newChat = withTimeout(5_000) {
                    tavern.state.first { !it.busy && it.active?.summary?.id != source.summary.id }
                }.active!!
                assertEquals("Iona", newChat.summary.title)
                assertEquals(listOf(ChatTurn("assistant", "The map room is open, User.")), newChat.backup.turns)
                assertEquals(1, server.requestCount)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun createdCharacterOpensLocallyAndSurvivesExportAndRestore() = runBlocking {
        val folder = temporary.newFolder().toPath()
        val store = DesktopStorage(folder.resolve("chats"))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val connection = ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")
                val tavern = DesktopTavern(scope, store, TestConnections(connection))
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                val description = "Keeps the fictional city maps."
                val greeting = "Welcome, {{user}}. {{char}} saved you a map."
                val details = CharacterDetails("Arden", description, "The archive is open.")
                requireNotNull(tavern.createCharacter(details, listOf(greeting))).join()
                assertEquals(listOf(details.opening, greeting), tavern.state.value.cardSelection?.card?.greetings)
                assertTrue(store.list().isEmpty())
                tavern.dismissCardSelection()
                assertNull(tavern.state.value.cardSelection)
                assertTrue(store.list().isEmpty())
                requireNotNull(tavern.createCharacter(details, listOf(greeting))).join()
                tavern.confirmCard(1)
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                val session = requireNotNull(tavern.state.value.active)
                assertEquals("Arden", session.summary.title)
                val opening = ChatTurn("assistant", "Welcome, User. Arden saved you a map.")
                assertEquals(listOf(opening), session.backup.turns)
                assertEquals(listOf("Arden"), tavern.listCharacters().map { it.name })
                assertEquals(0, server.requestCount)

                val cardPath = folder.resolve("arden.json")
                withTimeout(5_000) { requireNotNull(tavern.export(cardPath, ChatExportFormat.OriginalCard)).join() }
                val originalCard = Files.readAllBytes(cardPath)
                assertArrayEquals(session.backup.originalCard, originalCard)

                val archivePath = folder.resolve("arden.zip")
                withTimeout(5_000) { requireNotNull(tavern.export(archivePath, ChatExportFormat.Backup)).join() }
                tavern.importConversation(archivePath)
                val restored = withTimeout(5_000) { tavern.state.first { !it.busy } }.active!!
                assertTrue(session.summary.id != restored.summary.id)
                assertEquals(listOf(opening), restored.backup.turns)
                assertArrayEquals(originalCard, restored.backup.originalCard)
                assertEquals(description, restored.card?.description)
                assertEquals(0, server.requestCount)

                server.enqueue(stream("Here it is."))
                tavern.draft("May I see the map?")
                tavern.send()
                withTimeout(5_000) {
                    tavern.state.first { it.partial == null && it.active?.backup?.turns?.lastOrNull()?.content == "Here it is." }
                }
                val request = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8()
                assertTrue(request.contains(description))
                assertTrue(request.contains(opening.content))
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun regeneratingAnEarlierReplySendsOnlyTheBranchPrefixAndKeepsBothVersions() = runBlocking {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val turns = listOf(
            ChatTurn("user", "Where is the lantern?"),
            ChatTurn("assistant", "It is under the stairs."),
            ChatTurn("user", "Bring it to the garden."),
            ChatTurn("assistant", "The lantern lights the garden."),
        )
        val versions = listOf(turns[1].content, "It is beside the fountain.")
        val source = store.create(ChatBackup(null, turns, mapOf(1 to versions), "The Lantern", "Mira"))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val connection = ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")
                val tavern = DesktopTavern(scope, store, TestConnections(connection))
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.open(source.summary.id)).join()
                val sourceDraft = "A question about the lantern for later."
                tavern.draft(sourceDraft)
                val newReply = "It is in the boathouse."
                server.enqueue(stream(newReply))
                tavern.branchFromMessage(1, regenerate = true)

                val state = withTimeout(5_000) {
                    tavern.state.first { it.partial == null && it.active?.backup?.turns?.lastOrNull()?.content == newReply }
                }
                val branch = store.open(requireNotNull(state.active).summary.id)
                assertEquals(source.summary.id, branch.summary.branchSourceId)
                assertEquals(1, state.messageBranchNotice?.sourceMessageKey)
                assertEquals(listOf(turns.first(), turns[1].copy(content = newReply)), branch.backup.turns)
                assertEquals(versions + newReply, branch.backup.alternatives[1])
                assertEquals("", state.draft)
                val original = store.open(source.summary.id)
                assertEquals(turns, original.backup.turns)
                assertEquals(versions, original.backup.alternatives[1])
                requireNotNull(tavern.open(source.summary.id)).join()
                assertEquals(sourceDraft, tavern.state.value.draft)

                val messages = JSONObject(requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8())
                    .getJSONArray("messages")
                val chatMessages = (0 until messages.length()).map(messages::getJSONObject)
                    .filter { it.getString("role") != "system" }
                assertEquals(listOf(turns.first().content), chatMessages.map { it.getString("content") })
                assertEquals(1, server.requestCount)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun branchesThroughAnAlternateReplyAndKeepsOriginalArchiveAndDraft() = runBlocking {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val card = """{"spec":"chara_card_v2","spec_version":"2.0","data":{"name":"Iona"}}""".encodeToByteArray()
        val turns = listOf(
            ChatTurn("user", "Where is the garden?"),
            ChatTurn("assistant", "Follow the stone path."),
            ChatTurn("user", "Is the gate locked?"),
            ChatTurn("assistant", "The gate is open."),
        )
        val alternatives = mapOf(
            1 to listOf("Walk past the fountain.", turns[1].content),
            3 to listOf(turns[3].content, "There is a lock on the gate."),
        )
        val source = store.create(ChatBackup(card, turns, alternatives, "Garden", "Mira"))
        val savedPosition = ChatReadingPosition(2, 19, turns.size)
        store.writeReadingPosition(source.summary.id, savedPosition)
        store.setArchived(source.summary, true)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val connection = ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")
                val tavern = DesktopTavern(scope, store, TestConnections(connection))
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                tavern.open(source.summary.id)?.join()
                tavern.draft("A question for the original conversation")
                tavern.branchFromMessage(1, "A reply outside the saved versions.")
                assertEquals(source.summary.id, tavern.state.value.active?.summary?.id)
                assertFalse(tavern.state.value.busy)
                val selected = alternatives.getValue(1).first()
                tavern.branchFromMessage(1, selected)

                val state = withTimeout(5_000) {
                    tavern.state.first { !it.busy && it.active?.summary?.id != source.summary.id }
                }
                val branch = store.open(requireNotNull(state.active).summary.id)
                assertEquals(tr("Branch · Garden", "分支 · Garden"), branch.summary.title)
                assertEquals(source.summary.id, branch.summary.branchSourceId)
                val notice = requireNotNull(state.messageBranchNotice)
                assertEquals(branch.summary.id, notice.branchId)
                assertEquals(source.summary.id, notice.sourceId)
                assertEquals(1, notice.sourceMessageKey)
                tavern.dismissMessageBranchNotice(source.summary.id)
                assertEquals(notice, tavern.state.value.messageBranchNotice)
                assertFalse(branch.summary.isArchived)
                assertEquals(listOf(turns.first(), ChatTurn("assistant", selected)), branch.backup.turns)
                assertEquals(mapOf(1 to alternatives.getValue(1)), branch.backup.alternatives)
                assertArrayEquals(card, branch.backup.originalCard)
                assertEquals("Mira", branch.backup.userName)
                assertEquals("", state.draft)
                assertNull(store.readDraft(branch.summary.id))
                assertEquals(0, server.requestCount)

                server.enqueue(stream("Beyond the fountain."))
                tavern.draft("Where does that lead?")
                tavern.send()
                withTimeout(5_000) {
                    tavern.state.first { it.partial == null && it.active?.backup?.turns?.lastOrNull()?.content == "Beyond the fountain." }
                }
                val request = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8()
                assertTrue(request.contains(selected))
                assertFalse(request.contains(turns[1].content))
                assertFalse(request.contains(turns[3].content))

                val comparison = tavern.compareStoryBranch(branch, source.summary.id)
                assertEquals(1, comparison.sharedMessages)
                assertEquals(selected, comparison.current.firstDifference?.content)
                assertEquals(turns[1].content, comparison.other.firstDifference?.content)
                assertEquals(1, comparison.current.openAt)
                assertEquals(1, comparison.other.openAt)
                assertEquals(branch.summary.id, tavern.state.value.active?.summary?.id)

                requireNotNull(tavern.open(notice.sourceId, revealMessageIndex = notice.sourceMessageKey)).join()
                tavern.dismissMessageBranchNotice(branch.summary.id)
                assertNull(tavern.state.value.messageBranchNotice)
                val original = requireNotNull(tavern.state.value.active)
                assertEquals(1, original.openingMessage?.key)
                assertTrue(requireNotNull(original.openingMessage).temporary)
                assertEquals(savedPosition, original.validReadingPosition)
                assertTrue(original.summary.isArchived)
                assertEquals("Garden", original.summary.title)
                assertEquals(turns, original.backup.turns)
                assertEquals(alternatives, original.backup.alternatives)
                assertEquals("A question for the original conversation", tavern.state.value.draft)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun deletesOnlyTheChosenArchivedChatAndKeepsExportedBackups() = runBlocking {
        val root = temporary.newFolder().toPath()
        val store = DesktopStorage(root.resolve("chats"))
        val card = """{"spec":"chara_card_v2","spec_version":"2.0","data":{"name":"Iona"}}""".encodeToByteArray()
        val turns = listOf(ChatTurn("user", "A fictional question."), ChatTurn("assistant", "A fictional answer."))
        val backup = ChatBackup(card, turns, mapOf(1 to listOf("A fictional answer.", "Another answer.")), "Fixture to remove")
        val target = store.create(backup)
        val retained = store.create(backup.copy(title = "Fixture to keep"))
        val export = root.resolve("existing-export.zip")
        store.export(export, backup, ChatExportFormat.Backup)
        assertThrows(IllegalStateException::class.java) { store.deleteArchived(target.summary.id) }
        assertEquals(turns, store.open(target.summary.id).backup.turns)
        store.setArchived(target.summary, true)

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, store, TestConnections())
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            tavern.open(target.summary.id)?.join()
            tavern.draft("Remove this fictional draft too.")
            tavern.deleteArchivedChat(target.summary.id)
            val deleted = withTimeout(5_000) {
                tavern.state.first { !it.busy && it.sessions.none { session -> session.id == target.summary.id } }
            }
            assertNull(deleted.active)
            assertEquals("", deleted.draft)
            assertEquals(listOf(retained.summary), store.list())
            assertNull(store.readDraft(target.summary.id))
            assertThrows(NoSuchFileException::class.java) { store.open(target.summary.id) }
            assertArrayEquals(card, store.open(retained.summary.id).backup.originalCard)
            val exported = ChatBackups.read(Files.newInputStream(export))
            assertArrayEquals(card, exported.originalCard)
            assertEquals(backup.alternatives, exported.alternatives)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun retriesInterruptedFileCleanupWithoutFollowingLinks() {
        val root = temporary.newFolder().toPath()
        val pending = Files.createDirectory(root.resolve(".deleting-" + UUID.randomUUID()))
        val retained = Files.writeString(root.resolve("retained.txt"), "Keep this fixture")
        Files.createSymbolicLink(pending.resolve("link-to-retained"), retained)
        Files.writeString(pending.resolve("draft.txt"), "Remove this fixture")
        val unrelated = Files.createDirectory(root.resolve(".deleting-other"))
        val store = DesktopStorage(root)
        store.finishPendingDeletions()
        store.finishPendingDeletions()
        assertFalse(Files.exists(pending))
        assertEquals("Keep this fixture", Files.readString(retained))
        assertTrue(Files.isDirectory(unrelated))
    }

    @Test
    fun startsAFreshCharacterChatWithoutChangingTheOriginal() = runBlocking {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val card = """
            {"spec":"chara_card_v3","spec_version":"3.0","data":{"name":"Iona Vale","nickname":"Iona",
             "first_mes":"{{char}} opens the archive.","alternate_greetings":["{{char}} offers {{user}} a map."]}}
        """.trimIndent().encodeToByteArray()
        val turns = listOf(ChatTurn("user", "Previous story"), ChatTurn("assistant", "An existing reply."))
        val choices = mapOf(1 to listOf("An existing reply.", "An alternate reply."))
        val original = store.create(ChatBackup(card, turns, choices, "Earlier adventure"), LibraryChat(1000, true))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, store, TestConnections())
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            tavern.open(original.summary.id)?.join()
            tavern.draft("Continue the earlier story")

            tavern.newChatWithCharacter()
            val selecting = withTimeout(5_000) { tavern.state.first { !it.busy && it.cardSelection != null } }
            assertEquals(original.summary.id, selecting.active?.summary?.id)
            tavern.dismissCardSelection()
            assertEquals(listOf(original.summary), store.list())
            assertEquals("Continue the earlier story", tavern.state.value.draft)

            tavern.newChatWithCharacter()
            withTimeout(5_000) { tavern.state.first { !it.busy && it.cardSelection != null } }
            tavern.confirmCard(1)
            val created = withTimeout(5_000) {
                tavern.state.first { !it.busy && it.active?.summary?.id != original.summary.id }
            }
            val fresh = requireNotNull(created.active)
            assertEquals("Iona Vale", fresh.summary.title)
            assertFalse(fresh.summary.isArchived)
            assertFalse(created.configuring)
            assertEquals("", created.draft)
            assertArrayEquals(card, fresh.backup.originalCard)
            assertEquals(listOf(ChatTurn("assistant", "Iona offers User a map.")), fresh.backup.turns)
            assertTrue(fresh.backup.alternatives.isEmpty())

            tavern.open(original.summary.id)?.join()
            val reopened = requireNotNull(tavern.state.value.active)
            assertEquals(original.summary, reopened.summary)
            assertEquals(turns, reopened.backup.turns)
            assertEquals(choices, reopened.backup.alternatives)
            assertEquals("Continue the earlier story", tavern.state.value.draft)
            assertEquals("Continue the earlier story", store.readDraft(original.summary.id)?.text)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun libraryRestoresBranchLinksToItsOwnCopiesAndKeepsBranchesWhenTheSourceIsDeleted() = runBlocking {
        val root = temporary.newFolder().toPath()
        val sourceStore = DesktopStorage(root.resolve("source"))
        val turns = listOf(ChatTurn("user", "Where is the fictional moon?"))
        val source = sourceStore.create(ChatBackup(null, turns, title = "Map"))
        val branch = sourceStore.create(ChatBackup(null, turns, title = "Garden"), branchSourceId = source.summary.id)
        val child = sourceStore.create(ChatBackup(null, turns, title = "Observatory"), branchSourceId = branch.summary.id)
        sourceStore.setArchived(source.summary, true)

        val archive = root.resolve("library.zip")
        sourceStore.exportLibrary(archive)
        ZipFile(archive.toFile()).use { zip ->
            val json = zip.getInputStream(zip.getEntry("library.json")).reader().use { it.readText() }
            assertEquals(7, JSONObject(json).getInt("version"))
            assertFalse(json.contains(source.summary.id.toString()))
        }

        val targetRoot = root.resolve("restored")
        val target = DesktopStorage(targetRoot)
        Files.newInputStream(archive).use { target.restoreLibrary(it) }
        val restored = DesktopStorage(targetRoot).list().associateBy { it.title }
        val newSource = restored.getValue("Map")
        val newBranch = restored.getValue("Garden")
        val newChild = restored.getValue("Observatory")
        assertTrue(newSource.isArchived)
        assertNotEquals(source.summary.id, newSource.id)
        assertEquals(newSource.id, newBranch.branchSourceId)
        assertEquals(newBranch.id, newChild.branchSourceId)
        assertEquals(turns, target.open(newBranch.id).backup.turns)

        Files.newInputStream(archive).use { target.restoreLibrary(it) }
        val copies = target.list().filter { it.id !in restored.values.map(SessionSummary::id) }.associateBy { it.title }
        assertEquals(copies.getValue("Map").id, copies.getValue("Garden").branchSourceId)
        assertEquals(copies.getValue("Garden").id, copies.getValue("Observatory").branchSourceId)

        val selected = root.resolve("selected.zip")
        sourceStore.exportLibrary(selected, setOf(child.summary.id))
        val selectedStore = DesktopStorage(root.resolve("selected"))
        Files.newInputStream(selected).use { selectedStore.restoreLibrary(it) }
        assertNull(selectedStore.list().single().branchSourceId)

        assertTrue(target.deleteArchived(newSource.id))
        assertEquals(turns, target.open(newBranch.id).backup.turns)
        assertEquals(newBranch.id, target.open(newChild.id).summary.branchSourceId)
    }

    @Test
    fun deletedIntermediateBranchesKeepDescendantsConnectedAcrossRestartAndBackup() = runBlocking {
        val root = temporary.newFolder().toPath()
        val sourcePath = root.resolve("source")
        val storage = DesktopStorage(sourcePath)
        fun chat(title: String, parent: UUID? = null) = storage.create(
            ChatBackup(null, listOf(ChatTurn("user", "A fictional route.")), title = title),
            branchSourceId = parent,
        ).summary
        val mainline = chat("Harbor")
        val passage = chat("Passage", mainline.id)
        val gate = chat("Gate", passage.id)
        val ferry = chat("Ferry", gate.id)
        val sibling = chat("Lantern", mainline.id)
        val draft = ChatDraft(0, "The fictional ferry draft.")
        storage.writeDraft(ferry.id, draft)
        for (removed in listOf(gate, passage)) {
            storage.setArchived(removed, true)
            assertTrue(storage.deleteArchived(removed.id))
        }

        val reopened = DesktopStorage(sourcePath)
        val retained = reopened.list()
        assertEquals(setOf(mainline.id, ferry.id, sibling.id), retained.map(SessionSummary::id).toSet())
        assertEquals(gate.id, reopened.open(ferry.id).summary.branchSourceId)
        assertEquals(draft, reopened.readDraft(ferry.id))
        val family = storyBranches(mainline, retained, SessionSummary::id, SessionSummary::branchSourceId, reopened.deletedStorySources())
        assertEquals(retained.map(SessionSummary::id).toSet(), family.map { it.chat.id }.toSet())
        assertNull(family.single { it.chat.id == ferry.id }.source)
        assertEquals(mainline.id, family.single { it.chat.id == ferry.id }.availableSource?.id)

        val backup = root.resolve("remaining-story.zip")
        reopened.exportLibrary(backup, draftFor = reopened::readDraft)
        val restored = DesktopStorage(root.resolve("restored"))
        Files.newInputStream(backup).use { restored.restoreLibrary(it) }
        val copies = restored.list().associateBy(SessionSummary::title)
        assertEquals(setOf("Harbor", "Ferry", "Lantern"), copies.keys)
        assertEquals(copies.getValue("Harbor").id, copies.getValue("Ferry").branchSourceId)
        assertEquals(draft, restored.readDraft(copies.getValue("Ferry").id))

        reopened.setArchived(mainline, true)
        assertTrue(reopened.deleteArchived(mainline.id))
        val survivors = reopened.list()
        val afterMainline = storyBranches(ferry, survivors, SessionSummary::id, SessionSummary::branchSourceId, reopened.deletedStorySources())
        assertEquals(setOf(ferry.id, sibling.id), afterMainline.map { it.chat.id }.toSet())
        assertNull(afterMainline.single { it.isCurrent }.availableSource)
    }

    @Test
    fun movingAChatBetweenGroupsPreservesItsDataAndTheLibraryRestoresTheGroup() = runBlocking {
        val root = temporary.newFolder().toPath()
        val store = DesktopStorage(root.resolve("source"))
        val turns = listOf(ChatTurn("user", "The fictional library is open."))
        val session = store.create(ChatBackup(null, turns, title = "Garden"))
        val id = session.summary.id
        val draft = ChatDraft(0, "An unsent fictional line.")
        store.writeDraft(id, draft)
        store.setPinned(session.summary, true)
        store.setArchived(session.summary, true)

        store.moveToGroup(setOf(id), "月下花园")
        val reloadedStore = DesktopStorage(root.resolve("source"))
        val grouped = reloadedStore.open(id)
        assertEquals("月下花园", grouped.summary.chatGroup)
        assertEquals(session.summary.updatedAt, grouped.summary.updatedAt)
        assertTrue(grouped.summary.isPinned)
        assertTrue(grouped.summary.isArchived)
        assertEquals(turns, grouped.backup.turns)
        assertEquals(draft, reloadedStore.readDraft(id))

        val archive = root.resolve("library.zip")
        reloadedStore.exportLibrary(archive, setOf(id))
        val restoredStore = DesktopStorage(root.resolve("restored"))
        Files.newInputStream(archive).use { restoredStore.restoreLibrary(it) }
        assertEquals("月下花园", restoredStore.list().single().chatGroup)

        reloadedStore.moveToGroup(setOf(id), null)
        assertNull(store.list().single().chatGroup)
        assertEquals(draft, store.readDraft(id))
    }

    @Test
    fun batchGroupChangesIncludeArchivedChatsAndNeverLeavePartialAssignments() = runBlocking {
        val root = temporary.newFolder().toPath()
        val store = DesktopStorage(root)
        val turns = listOf(ChatTurn("user", "The fictional atlas is open."))
        val first = store.create(ChatBackup(null, turns, title = "Atlas"), group = "Garden")
        val archived = store.create(
            ChatBackup(null, turns, title = "Lantern"),
            LibraryChat(1000, archived = true, pinned = true, group = "garden"),
            branchSourceId = first.summary.id,
        )
        val untouched = store.create(ChatBackup(null, turns, title = "Observatory"), group = "Sky")
        val draft = ChatDraft(0, "An unsent fictional lantern.")
        store.writeDraft(archived.summary.id, draft)
        assertThrows(IllegalStateException::class.java) {
            store.moveToGroup(setOf(first.summary.id, UUID.randomUUID()), "Rain")
        }
        assertEquals("Garden", store.open(first.summary.id).summary.chatGroup)

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, store, TestConnections())
            withTimeout(5_000) { tavern.state.first { it.sessions.size == 3 && !it.busy } }
            requireNotNull(tavern.changeGroup("Garden", "SKY") { error("A conflicting name was saved") }).join()
            assertEquals(chatGroupError(), tavern.state.value.feedback)
            assertEquals("Garden", store.open(first.summary.id).summary.chatGroup)

            requireNotNull(tavern.changeGroup("Garden", "GARDEN") { assertEquals("GARDEN", it) }).join()
            requireNotNull(tavern.changeGroup("GARDEN", null) { assertNull(it) }).join()
            val reloaded = DesktopStorage(root)
            assertNull(reloaded.open(first.summary.id).summary.chatGroup)
            assertEquals(archived.summary.copy(chatGroup = null), reloaded.open(archived.summary.id).summary)

            val both = setOf(first.summary.id, archived.summary.id)
            requireNotNull(tavern.moveToGroup(both, "sky") {}).join()

            val stored = reloaded.list().associateBy(SessionSummary::id)
            assertEquals(first.summary.copy(chatGroup = "Sky"), stored[first.summary.id])
            assertEquals(archived.summary.copy(chatGroup = "Sky"), stored[archived.summary.id])
            assertEquals(untouched.summary, stored[untouched.summary.id])
            assertEquals(turns, reloaded.open(archived.summary.id).backup.turns)
            assertEquals(draft, reloaded.readDraft(archived.summary.id))
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun usesTheSavedRoleInRequestsAndKeepsTheOriginalDraftAndGreeting() = runBlocking {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val card = """
            {"spec":"chara_card_v2","spec_version":"2.0","data":{"name":"Iona",
             "first_mes":"Welcome, {{user}}.","mes_example":"{{user}} asks {{char}} about the moon."}}
        """.trimIndent().encodeToByteArray()
        val greeting = ChatTurn("assistant", "Welcome, User.")
        val original = store.create(ChatBackup(card, listOf(greeting)))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val connection = ModelConnection(server.url("/v1"), "fixture-model", "fake-roleplay-key")
                val tavern = DesktopTavern(scope, store, TestConnections(connection))
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                tavern.open(original.summary.id)?.join()
                tavern.draft("Which map is next?")
                val persona = "Keeps sketches of imaginary constellations."
                tavern.changeUserRole("  Mira 月 ", "  $persona  ") {}
                val changed = withTimeout(5_000) { tavern.state.first { !it.busy && it.active?.backup?.userName == "Mira 月" } }
                assertEquals("Which map is next?", changed.draft)
                assertEquals(listOf(greeting), changed.active?.backup?.turns)
                assertEquals("Mira 月", store.open(original.summary.id).backup.userName)
                assertEquals(persona, store.open(original.summary.id).backup.userPersona)
                assertEquals(0, server.requestCount)

                server.enqueue(stream("The cobalt map, Mira."))
                tavern.send()
                withTimeout(5_000) { tavern.state.first { it.partial == null && it.active?.backup?.turns?.size == 3 } }
                val request = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS))
                val messages = JSONObject(request.body.readUtf8()).getJSONArray("messages")
                val prompt = messages.getJSONObject(0).getString("content")
                assertTrue(prompt.contains("User name: Mira 月"))
                assertTrue(prompt.contains("User persona\n$persona"))
                assertTrue(prompt.contains("Mira 月 asks Iona"))
                assertEquals(greeting.content, messages.getJSONObject(1).getString("content"))

                tavern.branchFromMessage(0)
                val branch = withTimeout(5_000) { tavern.state.first { !it.busy && it.active?.summary?.id != original.summary.id } }
                assertEquals(persona, branch.active?.backup?.userPersona)
                assertEquals(listOf(greeting), branch.active?.backup?.turns)
                tavern.open(original.summary.id)?.join()
                tavern.newChatWithCharacter()
                val fresh = withTimeout(5_000) { tavern.state.first { !it.busy && it.active?.summary?.id != original.summary.id } }
                assertEquals("Mira 月", fresh.active?.backup?.userName)
                assertEquals(persona, fresh.active?.backup?.userPersona)
                assertEquals("Welcome, Mira 月.", fresh.active?.backup?.turns?.single()?.content)
                assertNull(fresh.active?.summary?.branchSourceId)
                tavern.changeUserRole("", "") {}
                val cleared = withTimeout(5_000) { tavern.state.first { !it.busy && it.active?.backup?.userName == "" } }
                assertEquals("Welcome, Mira 月.", cleared.active?.backup?.turns?.single()?.content)
                assertEquals("", cleared.active?.backup?.userPersona)
                assertEquals("Mira 月", store.open(original.summary.id).backup.userName)
                assertEquals(persona, store.open(original.summary.id).backup.userPersona)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun appliesAReusableRoleInAFreeChatAndClearsItForLaterRequests() = runBlocking {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val role = UserRole("Mira", "Draws imaginary maps.")
        store.savedUserRoles.save(role)
        try {
            MockWebServer().use { server ->
                val connection = ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")
                val tavern = DesktopTavern(scope, store, TestConnections(connection))
                val ready = withTimeout(5_000) { tavern.state.first { !it.busy } }
                tavern.newChat()?.join()
                val id = requireNotNull(tavern.state.value.active).summary.id
                assertEquals("", tavern.state.value.active?.backup?.userName)
                val saved = ready.savedUserRoles.single()
                tavern.changeUserRole(saved.name, saved.description) {}
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                assertNull(store.open(id).backup.originalCard)
                assertEquals(role.description, store.open(id).backup.userPersona)
                assertEquals(0, server.requestCount)

                server.enqueue(stream("The map is here."))
                tavern.draft("Where is the map?")
                tavern.send()
                withTimeout(5_000) { tavern.state.first { it.active?.backup?.turns?.size == 2 && it.partial == null } }
                val request = JSONObject(requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8())
                val prompt = request.getJSONArray("messages").getJSONObject(0)
                assertEquals("system", prompt.getString("role"))
                assertTrue(prompt.getString("content").contains("User name: Mira\n\nUser persona\nDraws imaginary maps."))

                tavern.changeUserRole("", "") {}
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                assertEquals("", store.open(id).backup.userName)
                assertEquals("", store.open(id).backup.userPersona)
                server.enqueue(stream("It is blue."))
                tavern.draft("What color is it?")
                tavern.send()
                withTimeout(5_000) { tavern.state.first { it.active?.backup?.turns?.size == 4 && it.partial == null } }
                val messages = JSONObject(requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8())
                    .getJSONArray("messages")
                assertEquals("user", messages.getJSONObject(0).getString("role"))
                assertEquals("Where is the map?", messages.getJSONObject(0).getString("content"))
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun configuresASingleOpeningWithATemporaryRoleOrLetsThePlayerStart() = runBlocking {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val card = CharacterCards.create(CharacterDetails("Iona", "The archivist.", "Welcome, {{user}}. {{persona}}"))
        store.savedCharacters.save(card)
        val role = UserRole("Mira", "A cartographer from the valley.")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, store, TestConnections())
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            val character = tavern.listCharacters().single()

            requireNotNull(tavern.newChatWithCharacter(character, showSetup = true)).join()
            assertEquals(1, tavern.state.value.cardSelection?.card?.greetings?.size)
            assertTrue(store.list().isEmpty())
            tavern.chooseOpeningRole(role)
            tavern.confirmCard(null)
            val playerStarts = withTimeout(5_000) {
                requireNotNull(tavern.state.first { !it.busy && it.active != null }.active)
            }
            assertTrue(playerStarts.backup.turns.isEmpty())
            assertEquals(role.name, playerStarts.backup.userName)
            assertEquals(role.description, playerStarts.backup.userPersona)
            assertArrayEquals(card, playerStarts.backup.originalCard)
            assertTrue(store.savedUserRoles.load().roles.isEmpty())

            requireNotNull(tavern.newChatWithCharacter(character, showSetup = true)).join()
            assertEquals(UserRole(), tavern.state.value.cardSelection?.openingRole)
            tavern.chooseOpeningRole(role)
            tavern.confirmCard(0)
            val characterStarts = withTimeout(5_000) {
                requireNotNull(tavern.state.first { !it.busy && it.active?.summary?.id != playerStarts.summary.id }.active)
            }
            assertEquals("Welcome, Mira. A cartographer from the valley.", characterStarts.backup.turns.single().content)
            assertTrue(store.open(playerStarts.summary.id).backup.turns.isEmpty())
            assertArrayEquals(card, store.savedCharacters.read(character.id))
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun usesOpeningSelectionsOnTheFirstRequestWithoutChangingDefaults() = runBlocking<Unit> {
        val root = temporary.newFolder().toPath()
        val store = DesktopStorage(root.resolve("chats"))
        val card = CharacterCards.create("Iona", "Keeps a fictional atlas.", "The archive is open.")
        val source = store.create(ChatBackup(card, listOf(ChatTurn("assistant", "Welcome.")), title = "Old entry"))
        store.savedCharacters.save(card)
        val atlas = WorldInfo.create("Quay atlas").withEntry(null, WorldInfoEntryDetails(
            "Green lamp", listOf("quay"), "The fictional quay has a green lamp.", true, false,
        ))
        val preset = GenerationPreset("Measured", GenerationSettings(
            temperature = 0.45, maxOutputTokens = 750, advancedSampling = AdvancedSampling(topP = 0.9),
        ))
        val worldBookFile = Files.write(root.resolve("Atlas.json"), atlas.original)
        val harborBook = WorldInfo.create("Fictional harbor").withEntry(null, WorldInfoEntryDetails(
            "White tower", listOf("quay"), "A white tower watches the fictional quay.", true, false,
        ))
        val harborFile = Files.write(root.resolve("Harbor.json"), harborBook.original)
        store.savedGenerationPresets.save(preset)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val default = ModelConnection(server.url("/v1"), "fixture-default", "synthetic-test-key")
                val model = ModelConnection(server.url("/v1"), "fixture-opening", "synthetic-test-key")
                val connections = TestConnections(default).apply { save(model, makeDefault = false) }
                val tavern = DesktopTavern(scope, store, connections)
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.open(source.summary.id)).join()
                tavern.draft("Keep the source draft.")
                val character = tavern.listCharacters().single()
                val savedPreset = tavern.loadGenerationPresets().single()
                requireNotNull(tavern.newChatWithCharacter(character, showSetup = true)).join()
                var books = emptyList<SavedWorldBook>()
                requireNotNull(tavern.importSavedWorldBooks(listOf(worldBookFile, harborFile)) { result ->
                    books = result.imported.map { it.book }
                }).join()
                assertEquals(listOf("Atlas", "Harbor"), books.map { it.name })
                val selected = OpeningChatSettings(
                    model.storageKey, savedPreset.settings, books.map { OpeningWorldBook.Saved(it) }, savedPreset.name,
                )

                tavern.chooseOpeningSettings(selected)
                tavern.dismissCardSelection()
                assertEquals(source.summary.id, tavern.state.value.active?.summary?.id)
                assertEquals("Keep the source draft.", tavern.state.value.draft)
                assertEquals(1, store.list().size)
                assertEquals(books.toSet(), tavern.loadSavedWorldBooks().toSet())
                assertEquals(0, server.requestCount)

                requireNotNull(tavern.newChatWithCharacter(character, showSetup = true)).join()
                assertNull(tavern.state.value.cardSelection?.openingSettings)
                tavern.chooseOpeningSettings(selected)
                tavern.confirmCard(null)
                val opened = withTimeout(5_000) {
                    requireNotNull(tavern.state.first { !it.busy && it.active?.summary?.id != source.summary.id }.active)
                }
                assertEquals(model.storageKey, opened.modelOverride)
                assertEquals(preset.settings, opened.backup.generationSettings)
                assertEquals("Atlas", opened.backup.worldInfo?.name)
                assertArrayEquals(atlas.original, opened.backup.worldInfo?.original)
                assertArrayEquals(harborBook.original, opened.backup.additionalWorldBooks.single().original)
                assertTrue(opened.backup.turns.isEmpty())
                assertEquals(default.id, tavern.state.value.profiles.active?.id)
                assertEquals(GenerationSettings(), tavern.state.value.newChatGeneration)
                assertEquals(0, server.requestCount)

                server.enqueue(stream("Follow the light."))
                tavern.draft("Where is the quay?")
                tavern.send()
                withTimeout(5_000) { tavern.state.first { it.active?.backup?.turns?.lastOrNull()?.content == "Follow the light." } }
                val request = JSONObject(requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8())
                assertEquals(model.model, request.getString("model"))
                assertEquals(0.45, request.getDouble("temperature"), 0.001)
                assertEquals(0.9, request.getDouble("top_p"), 0.001)
                assertFalse(request.has("frequency_penalty"))
                assertFalse(request.has("presence_penalty"))
                assertEquals(750, request.getInt("max_tokens"))
                val prompt = request.getJSONArray("messages").getJSONObject(0).getString("content")
                assertTrue(prompt.contains("The fictional quay has a green lamp."))
                assertTrue(prompt.contains("A white tower watches the fictional quay."))
                assertNull(store.open(source.summary.id).backup.worldInfo)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun createsEditsAndRemovesReusableRolesWithoutChangingAnExistingChat() = runBlocking {
        val directory = temporary.newFolder().toPath()
        val store = DesktopStorage(directory)
        val firstCard = CharacterCards.create("Arden", "Draws imaginary maps.", "The atlas is open.")
        val source = store.create(ChatBackup(firstCard, listOf(ChatTurn("assistant", "The atlas is open."))))
        val role = UserRole("Mira", "Keeps sketches of imaginary constellations.")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val first = DesktopTavern(scope, store, TestConnections())
            withTimeout(5_000) { first.state.first { !it.busy } }
            first.saveUserRole(role)
            val saved = withTimeout(5_000) { first.state.first { !it.busy } }
            assertEquals(listOf(role), saved.savedUserRoles)
            assertNull(saved.userRoleLibrary.defaultRole)
            assertNull(saved.active)
            first.setDefaultUserRole(role) {}
            withTimeout(5_000) { first.state.first { !it.busy && it.userRoleLibrary.defaultRole == role } }
            assertEquals("", store.open(source.summary.id).backup.userName)

            val app = DesktopTavern(scope, DesktopStorage(directory), TestConnections())
            val loaded = withTimeout(5_000) { app.state.first { !it.busy } }
            assertEquals(listOf(role), loaded.savedUserRoles)
            assertEquals(role, loaded.userRoleLibrary.defaultRole)

            val card = CharacterDetails("Iona", "Looks after the archive.", "Welcome, {{user}}.")
            requireNotNull(app.createCharacter(card, emptyList())).join()
            val selection = requireNotNull(app.state.value.cardSelection)
            assertEquals(role, selection.openingRole)
            assertEquals("Welcome, Mira.", selection.card.renderOpening(
                selection.card.greetings.single(), role.name, role.description,
            ))
            assertNull(app.state.value.active)
            val overrideRole = UserRole("Quill", "Draws fictional city maps.")
            app.chooseOpeningRole(overrideRole)
            app.confirmCard(0)
            val opened = withTimeout(5_000) { app.state.first { !it.busy && it.active != null } }
            val session = requireNotNull(opened.active)
            assertEquals("Welcome, Quill.", session.backup.turns.single().content)
            assertEquals(overrideRole.name, session.backup.userName)
            assertEquals(overrideRole.description, session.backup.userPersona)
            requireNotNull(app.newChat()).join()
            val free = requireNotNull(app.state.value.active)
            assertEquals(role.name, free.backup.userName)
            assertEquals(role.description, free.backup.userPersona)
            requireNotNull(app.open(session.summary.id)).join()

            val updated = UserRole("Rowan", "Collects fictional star charts.")
            app.saveUserRole(updated, replacing = role)
            val edited = withTimeout(5_000) { app.state.first { !it.busy } }
            assertEquals(listOf(updated), edited.savedUserRoles)
            val persisted = DesktopStorage(directory).savedUserRoles.load()
            assertEquals(listOf(updated), persisted.roles)
            assertEquals(updated, persisted.defaultRole)
            assertEquals(overrideRole.name, edited.active?.backup?.userName)
            assertEquals(overrideRole.description, edited.active?.backup?.userPersona)
            app.newChatWithCharacter()
            withTimeout(5_000) { app.state.first { !it.busy && it.cardSelection != null } }
            assertEquals(overrideRole, app.state.value.cardSelection?.openingRole)
            app.dismissCardSelection()

            app.removeUserRole(updated)
            val removed = withTimeout(5_000) { app.state.first { !it.busy } }
            assertTrue(removed.savedUserRoles.isEmpty())
            assertNull(removed.userRoleLibrary.defaultRole)
            assertTrue(DesktopStorage(directory).savedUserRoles.load().roles.isEmpty())
            assertEquals(overrideRole.name, store.open(session.summary.id).backup.userName)
            assertEquals(overrideRole.description, store.open(session.summary.id).backup.userPersona)
            assertEquals(role.name, store.open(free.summary.id).backup.userName)
            requireNotNull(app.newChat()).join()
            assertEquals("", app.state.value.active?.backup?.userName)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun opensARecentCharacterFromAnArchivedChatWithoutOpeningItsHistory() = runBlocking {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val card = """
            {"spec":"chara_card_v2","spec_version":"2.0","data":{"name":"Iona",
             "first_mes":"Welcome to the archive.","alternate_greetings":["Have a map."]}}
        """.trimIndent().encodeToByteArray()
        val story = listOf(ChatTurn("user", "A fictional question"), ChatTurn("assistant", "An earlier answer"))
        val source = store.create(ChatBackup(card, story, title = "Earlier adventure"), LibraryChat(5000, true))
        val older = store.create(ChatBackup(card, emptyList()), LibraryChat(1000, false))
        val archivedDraft = "Continue the earlier adventure."
        store.writeDraft(source.summary.id, ChatDraft(0, archivedDraft))
        val free = store.create(ChatBackup(null, emptyList(), title = "Free chat"))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, store, TestConnections())
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            tavern.open(free.summary.id)?.join()
            tavern.draft("A draft in another chat")
            val listed = tavern.listCharacters().single()
            assertEquals(source.summary, listed.source)
            assertEquals(listOf(source.summary, older.summary), listed.sources)
            assertEquals("Iona", listed.name)

            tavern.newChatWithCharacter(listed)?.join()
            assertEquals(free.summary.id, tavern.state.value.active?.summary?.id)
            tavern.dismissCardSelection()
            assertEquals("A draft in another chat", tavern.state.value.draft)

            tavern.newChatWithCharacter(listed)?.join()
            tavern.confirmCard(1)
            val fresh = withTimeout(5_000) {
                tavern.state.first { !it.busy && it.active?.summary?.id != free.summary.id }
            }.active!!
            assertEquals(listOf(ChatTurn("assistant", "Have a map.")), fresh.backup.turns)
            assertArrayEquals(card, fresh.backup.originalCard)
            assertFalse(fresh.summary.isArchived)
            assertEquals(story, store.open(source.summary.id).backup.turns)
            assertTrue(store.open(source.summary.id).summary.isArchived)
            assertEquals("A draft in another chat", store.readDraft(free.summary.id)?.text)

            store.savedCharacters.save(card)
            val saved = tavern.listCharacters().single()
            assertTrue(saved.saved)
            assertEquals(listOf(fresh.summary.id, source.summary.id, older.summary.id), saved.sources.map { it.id })
            val archived = saved.sources.single { it.isArchived }
            requireNotNull(tavern.open(archived.id)).join()
            assertEquals(source.summary.id, tavern.state.value.active?.summary?.id)
            assertEquals(story, tavern.state.value.active?.backup?.turns)
            assertEquals(archivedDraft, tavern.state.value.draft)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun resumesTheLastOpenedChatAcrossRestartsWithoutChangingActivityOrder() = runBlocking {
        val directory = temporary.newFolder().toPath()
        val store = DesktopStorage(directory)
        val older = store.create(
            ChatBackup(null, listOf(ChatTurn("user", "Where is the fictional quay?"), ChatTurn("assistant", "By the lamp.")),
                title = "Fictional harbor journal"),
            restored = LibraryChat(updatedAt = 1_000, archived = false),
        )
        val recent = store.create(
            ChatBackup(null, emptyList(), title = "Fictional atlas notes"),
            restored = LibraryChat(updatedAt = 2_000, archived = false, pinned = true),
        )
        val savedPosition = ChatReadingPosition(0, 22, 2)
        store.writeReadingPosition(older.summary.id, savedPosition)
        store.writeDraft(older.summary.id, ChatDraft(0, "Draft for the next tide"))
        fun resume(state: DesktopState) = chatToResume(
            state.sessions, state.lastOpenedChatId, SessionSummary::id, SessionSummary::isArchived, SessionSummary::updatedAt,
        )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val first = DesktopTavern(scope, store, TestConnections())
            assertEquals(recent.summary.id, resume(withTimeout(5_000) { first.state.first { !it.busy } })?.id)
            requireNotNull(first.open(older.summary.id)).join()
            assertEquals(listOf(recent.summary.id, older.summary.id), store.list().map { it.id })

            val reopened = DesktopTavern(scope, DesktopStorage(directory), TestConnections())
            val loaded = withTimeout(5_000) { reopened.state.first { !it.busy } }
            assertNull(loaded.active)
            assertEquals(older.summary.id, resume(loaded)?.id)
            requireNotNull(reopened.open(requireNotNull(resume(loaded)).id)).join()
            assertEquals("Draft for the next tide", reopened.state.value.draft)
            assertEquals(savedPosition, reopened.state.value.active?.validReadingPosition)

            requireNotNull(reopened.setArchived(true)).join()
            assertEquals(recent.summary.id, resume(reopened.state.value)?.id)
            requireNotNull(reopened.open(older.summary.id)).join()
            assertEquals(recent.summary.id, resume(reopened.state.value)?.id)
            requireNotNull(reopened.newChat()).join()
            assertEquals(reopened.state.value.active?.summary?.id, store.lastOpenedChatId())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun keepsSavedCharactersAfterDeletingTheSourceAndCanRemoveThemWithoutDeletingChats() = runBlocking<Unit> {
        val root = temporary.newFolder().toPath()
        val store = DesktopStorage(root)
        val card = """
            {"spec":"chara_card_v2","spec_version":"2.0","data":{"name":"Iona",
             "first_mes":"Welcome, {{user}}.","alternate_greetings":["Here is a map."]}}
        """.trimIndent().encodeToByteArray()
        val otherCard = CharacterCards.create("Iona", "Keeps a different map.", "")
        val source = store.create(ChatBackup(card, emptyList(), userName = "Mira"))
        val other = store.create(ChatBackup(otherCard, emptyList(), title = "Other card"))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val restartedScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, store, TestConnections())
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            requireNotNull(tavern.open(source.summary.id)).join()
            tavern.draft("Draft for this story")
            repeat(2) { requireNotNull(tavern.saveActiveCharacter()).join() }
            val listed = tavern.listCharacters()
            assertEquals(2, listed.size)
            assertTrue(listed.first().saved)
            assertEquals(source.summary.id, listed.first().source?.id)
            assertEquals(other.summary.id, listed.last().source?.id)
            assertEquals("Draft for this story", tavern.state.value.draft)
            val savedId = listed.first().id
            assertArrayEquals(card, store.savedCharacters.read(savedId))

            tavern.setArchived(true)
            withTimeout(5_000) { tavern.state.first { !it.busy && it.active == null } }
            requireNotNull(tavern.open(source.summary.id)).join()
            tavern.deleteArchivedChat(source.summary.id)
            withTimeout(5_000) { tavern.state.first { !it.busy && it.active == null } }
            scope.cancel()
            assertEquals(listOf(other.summary.id), store.list().map { it.id })

            val restartedStore = DesktopStorage(root)
            val restarted = DesktopTavern(restartedScope, restartedStore, TestConnections())
            withTimeout(5_000) { restarted.state.first { !it.busy } }
            val saved = restarted.listCharacters().first()
            assertTrue(saved.saved)
            assertNull(saved.source)
            assertEquals(savedId, saved.id)
            requireNotNull(restarted.newChatWithCharacter(saved)).join()
            assertEquals(2, restarted.state.value.cardSelection?.card?.greetings?.size)
            restarted.confirmCard(1)
            withTimeout(5_000) { restarted.state.first { !it.busy && it.active != null } }
            val started = requireNotNull(restarted.state.value.active)
            assertEquals(listOf(ChatTurn("assistant", "Here is a map.")), started.backup.turns)
            assertArrayEquals(card, started.backup.originalCard)

            restarted.removeSavedCharacter(savedId)
            assertFalse(restarted.listCharacters().any { it.saved })
            assertEquals(started.backup.turns, restartedStore.open(started.summary.id).backup.turns)
            assertArrayEquals(card, restartedStore.open(started.summary.id).backup.originalCard)
            assertThrows(IllegalArgumentException::class.java) { restartedStore.savedCharacters.remove("../bad") }
        } finally {
            scope.cancel()
            restartedScope.cancel()
        }
    }

    @Test
    fun importReportsTheNewLibraryIdWhenAnEditedCardOccupiesTheOriginalSlot() = runBlocking<Unit> {
        val cards = SavedCharacterCards(temporary.newFolder().toPath())
        val original = CharacterCards.create("Iona", "Catalogues the fictional archive.", "Welcome.")
        val originalId = characterCardId(original)
        cards.save(original)
        cards.edit(originalId, originalId, CharacterDetails("Iona revised", "Works in the fictional archive.", ""), null)

        val result = cards.importCards(listOf(original, original)) { it }
        val added = result.addedCardIds.single()
        assertEquals(1, result.duplicates)
        assertEquals(0, result.failed)
        assertTrue(added != originalId)
        assertArrayEquals(original, cards.read(added))
        assertEquals("Iona revised", CharacterCards.read(cards.read(originalId)).name)
    }

    @Test
    fun importsMultipleCardsAndReportsDuplicatesAndFailuresIndependentlyOfChats() = runBlocking<Unit> {
        val folder = temporary.newFolder().toPath()
        val store = DesktopStorage(folder.resolve("chats"))
        val source = CharacterCards.create("Iona", "Catalogues the fictional archive.", "Welcome.")
        val imported = JSONObject(source.decodeToString()).apply {
            getJSONObject("data").put("tags", org.json.JSONArray(listOf("Archive", "Mystery")))
                .put("creator_notes", "The fictional maps are arranged by color.")
        }.toString().encodeToByteArray()
        val cardFile = Files.write(folder.resolve("archive-card.json"), imported)
        val invalid = Files.writeString(folder.resolve("invalid-card.json"), "{}")
        val duplicate = Files.write(folder.resolve("duplicate-card.json"), imported)
        val otherCard = CharacterCards.create("Atlas", "Keeps fictional charts.", "The chart is open.")
        val otherFile = Files.write(folder.resolve("atlas-card.json"), otherCard)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, store, TestConnections())
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            requireNotNull(tavern.importLibraryCards(listOf(cardFile, invalid, duplicate, otherFile))).join()
            assertEquals(1, tavern.state.value.characterLibraryRevision)
            assertEquals(
                CardImportStatus.Complete(setOf(characterCardId(imported), characterCardId(otherCard)), 1, 1),
                tavern.state.value.cardImport,
            )
            val cards = tavern.listCharacters()
            assertEquals(setOf("Iona", "Atlas"), cards.map { it.name }.toSet())
            val saved = cards.single { it.name == "Iona" }
            assertEquals(listOf("Archive", "Mystery"), saved.tags)
            assertEquals("The fictional maps are arranged by color.", tavern.loadLibraryCard(saved).creatorNotesFor("en"))
            assertTrue(saved.saved)
            assertEquals(CardFormat.Json, saved.format)
            assertNull(saved.source)
            assertNull(tavern.state.value.active)
            assertTrue(store.list().isEmpty())

            requireNotNull(tavern.importLibraryCards(listOf(duplicate, invalid))).join()
            assertEquals(CardImportStatus.Complete(emptySet(), 1, 1), tavern.state.value.cardImport)
            assertEquals(1, tavern.state.value.characterLibraryRevision)
            assertEquals(cards, tavern.listCharacters())

            val savedExport = folder.resolve("saved-export.json")
            requireNotNull(tavern.exportLibraryCard(savedExport, saved)).join()
            assertArrayEquals(imported, Files.readAllBytes(savedExport))
            assertEquals(libraryCardExported(), tavern.state.value.feedback)
            assertTrue(store.list().isEmpty())

            requireNotNull(tavern.createCharacter(CharacterDetails("Arden", "Collects blue maps.", ""), emptyList())).join()
            val session = requireNotNull(tavern.state.value.active)
            val recent = tavern.listCharacters().single { it.name == "Arden" }
            assertFalse(recent.saved)
            assertEquals("Collects blue maps.", tavern.loadLibraryCard(recent).description)
            val recentExport = folder.resolve("recent-export.json")
            requireNotNull(tavern.exportLibraryCard(recentExport, recent)).join()
            assertArrayEquals(session.backup.originalCard, Files.readAllBytes(recentExport))
            assertEquals(session.summary.id, tavern.state.value.active?.summary?.id)
            assertEquals(1, store.list().size)
            assertEquals(cards.map { it.id }.toSet(), tavern.listCharacters().filter { it.saved }.map { it.id }.toSet())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun previewsPastedCardsBeforeSavingThemToTheLibrary() = runBlocking {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, store, TestConnections(null))
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            val original = CharacterCards.create(
                CharacterDetails("Iona", "A fictional keeper of maps.", "Welcome to the archive."),
                listOf("Take a map, {{user}}."),
            )
            var previewOpened = false
            requireNotNull(tavern.pasteCard("This is ordinary copied text.") { previewOpened = true }).join()
            assertFalse(previewOpened)
            assertNull(tavern.state.value.cardSelection)
            assertEquals(pasteCardError(), tavern.state.value.feedback)

            val fenced = "```json\n${original.decodeToString()}\n```"
            requireNotNull(tavern.pasteCard(fenced) { previewOpened = true }).join()
            assertTrue(previewOpened)
            val selection = requireNotNull(tavern.state.value.cardSelection)
            assertEquals("Iona", selection.card.name)
            assertTrue(selection.canSaveToLibrary)
            assertTrue(store.savedCharacters.ids().isEmpty())

            tavern.dismissCardSelection()
            assertTrue(store.savedCharacters.ids().isEmpty())
            requireNotNull(tavern.pasteCard(fenced) {}).join()
            val role = UserRole("Quill", "A fictional cartographer.")
            val settings = OpeningChatSettings(null, GenerationSettings(temperature = 0.4), emptyList())
            tavern.chooseOpeningRole(role)
            tavern.chooseOpeningSettings(settings)
            requireNotNull(tavern.saveImportedCard()).join()
            val id = store.savedCharacters.ids().single()
            assertArrayEquals(original, store.savedCharacters.read(id))
            val savedPreview = requireNotNull(tavern.state.value.cardSelection)
            assertTrue(savedPreview.savedToLibrary)
            assertEquals(role, savedPreview.openingRole)
            assertEquals(settings, savedPreview.openingSettings)
            assertTrue(tavern.state.value.hasSavedCharacters)
            assertEquals(1, tavern.state.value.characterLibraryRevision)
            assertNull(tavern.saveImportedCard())
            assertTrue(store.list().isEmpty())

            tavern.confirmCard(1)
            val chat = withTimeout(5_000) { tavern.state.first { !it.busy && it.active != null } }.active!!
            assertEquals("Take a map, Quill.", chat.backup.turns.single().content)
            assertEquals(settings.generation, chat.backup.generationSettings)
            assertNull(tavern.state.value.cardSelection)
            assertEquals(listOf(id), store.savedCharacters.ids())

            val legacy = """{"char_name":"Arden","char_persona":"Makes fictional maps.","char_greeting":"Welcome, {{user}}."}"""
            requireNotNull(tavern.pasteCard(legacy) {}).join()
            val selected = requireNotNull(tavern.state.value.cardSelection)
            assertEquals("Arden", selected.card.name)
            assertEquals("Welcome, Mira.", selected.card.renderOpening(selected.card.opening, "Mira"))
            requireNotNull(tavern.saveImportedCard()).join()
            val legacyEntry = tavern.listCharacters().single { it.name == "Arden" }
            assertArrayEquals(legacy.encodeToByteArray(), store.savedCharacters.read(legacyEntry.id))
            tavern.dismissCardSelection()
            assertNull(tavern.state.value.cardSelection)
            assertEquals(listOf(chat.summary.id), store.list().map { it.id })
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun createsAndSavesCardsFromTheLibraryWithoutOpeningChats() = runBlocking<Unit> {
        val root = temporary.newFolder().toPath()
        val store = DesktopStorage(root)
        val original = CharacterCards.create("Iona", "Catalogues a fictional archive.", "Welcome.")
        val archived = store.create(ChatBackup(original, emptyList()), LibraryChat(1000, archived = true))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, store, TestConnections())
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            val details = CharacterDetails("Arden", "Collects blue maps.", "The tower is open.", personality = "Patient.")
            val alternate = "Follow the lanterns."
            requireNotNull(tavern.saveNewLibraryCharacter(details.copy(description = ""), listOf(alternate))).join()
            assertEquals(characterCreateError(), tavern.state.value.feedback)
            assertEquals(0, tavern.state.value.characterLibraryRevision)

            requireNotNull(tavern.saveNewLibraryCharacter(details, listOf(alternate))).join()
            val created = tavern.listCharacters().single { it.name == details.name }
            assertTrue(created.saved)
            assertNull(created.source)
            val card = CharacterCards.read(DesktopStorage(root).savedCharacters.read(created.id))
            assertEquals(listOf(details.opening, alternate), card.greetings)
            assertEquals(details.personality, card.personality)

            val recent = tavern.listCharacters().single { !it.saved }
            repeat(2) { requireNotNull(tavern.saveRecentLibraryCharacter(recent)).join() }
            assertEquals(listOf(created.id, recent.id).sorted(), tavern.listCharacters().filter { it.saved }.map { it.id }.sorted())
            assertArrayEquals(original, DesktopStorage(root).savedCharacters.read(recent.id))
            assertNull(tavern.state.value.active)
            assertEquals(listOf(archived.summary), store.list())
            assertEquals(3, tavern.state.value.characterLibraryRevision)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun editsSavedCardLoreWithoutOpeningAChatAndUsesItForNewChats() = runBlocking<Unit> {
        val root = temporary.newFolder().toPath()
        val store = DesktopStorage(root)
        val original = CharacterCards.create("Fictional Keeper", "Tends the archive.", "")
        val oldChat = store.create(ChatBackup(original, emptyList()))
        store.savedCharacters.save(original)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, store, TestConnections())
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            val saved = tavern.listCharacters().single { it.saved }
            val before = tavern.loadLibraryCharacterEditor(saved.id)
            val entry = WorldInfoEntryDetails(
                "Tower key", listOf("tower"), "The fictional key is silver.", enabled = true, alwaysOn = false,
                rules = WorldInfoEntryRules(matching = WorldInfoMatching(wholeWords = true)),
            )
            val added = tavern.editLibraryLore(saved.id, before.contentId, EmbeddedLoreEdit.Add(entry))
            val index = added.card.embeddedLore.single().index
            val stale = runCatching {
                tavern.editLibraryLore(saved.id, before.contentId, EmbeddedLoreEdit.Remove(index))
            }.exceptionOrNull()
            assertTrue(stale is IllegalArgumentException)

            val disabled = tavern.editLibraryLore(saved.id, added.contentId, EmbeddedLoreEdit.SetEnabled(index, false))
            assertTrue(disabled.card.lore.isEmpty())
            val revised = entry.copy(content = "The fictional key is brass.")
            val updated = tavern.editLibraryLore(saved.id, disabled.contentId, EmbeddedLoreEdit.Update(index, revised))
            assertEquals(revised, updated.card.embeddedLore.single().editableDetails())
            val extra = tavern.editLibraryLore(
                saved.id, updated.contentId, EmbeddedLoreEdit.Add(entry.copy(title = "Temporary entry")),
            )
            val finished = tavern.editLibraryLore(
                saved.id, extra.contentId, EmbeddedLoreEdit.Remove(extra.card.embeddedLore.last().index),
            )
            assertEquals(updated, finished)

            val listed = tavern.listCharacters().single { it.saved }
            assertEquals(saved.id, listed.id)
            assertEquals(finished.contentId, listed.contentId)
            assertEquals(finished, DesktopStorage(root).savedCharacters.readForEditing(saved.id))
            assertNull(tavern.state.value.active)
            assertEquals(listOf(oldChat.summary), store.list())
            assertArrayEquals(original, store.open(oldChat.summary.id).backup.originalCard)

            val exported = root.resolve("fictional-keeper.json")
            requireNotNull(tavern.exportLibraryCard(exported, listed)).join()
            assertEquals(revised, CharacterCards.read(Files.readAllBytes(exported)).embeddedLore.single().editableDetails())

            requireNotNull(tavern.newChatWithCharacter(listed)).join()
            tavern.draft("Where is the tower?")
            val preview = tavern.requestPreview(tavern.state.value, ChatPreviewAction.Send)
            assertEquals(listOf(revised.title), preview.worldInfo?.map { it.title })
            assertTrue(preview.messages.any { revised.content in it.content })
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun editsAnIndependentCardAndKeepsOlderChatCopiesAndBackupVersions() = runBlocking<Unit> {
        val root = temporary.newFolder().toPath()
        val store = DesktopStorage(root.resolve("library"))
        val original = CharacterCards.create("Lantern Keeper", "Keeps fictional charts.", "The harbor is quiet.")
        val opening = ChatTurn("assistant", "The harbor is quiet.")
        val source = store.create(ChatBackup(original, listOf(opening)))
        store.savedCharacters.save(original)
        val oldArchive = root.resolve("before-edit.zip")
        store.exportLibrary(oldArchive)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, store, TestConnections())
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            val saved = tavern.listCharacters().single()
            val editor = tavern.loadLibraryCharacterEditor(saved.id)
            val details = editor.card.details.copy(name = "Harbor Keeper", opening = "The light is on.", scenario = "The ferry is late.")
            val alternateOpenings = listOf("The bridge is clear.")
            requireNotNull(tavern.editSavedLibraryCharacter(saved.id, editor.contentId, details, alternateOpenings)).join()
            val updated = tavern.listCharacters().single { it.saved }
            assertEquals(saved.id, updated.id)
            assertEquals(details.name, updated.name)
            assertEquals(editor.card.name, tavern.listCharacters().single { !it.saved }.name)
            assertEquals(listOf(opening), store.open(source.summary.id).backup.turns)
            assertArrayEquals(original, store.open(source.summary.id).backup.originalCard)

            val edited = DesktopStorage(root.resolve("library")).savedCharacters.read(saved.id)
            val exported = root.resolve("edited-card.json")
            requireNotNull(tavern.exportLibraryCard(exported, updated)).join()
            assertArrayEquals(edited, Files.readAllBytes(exported))
            assertEquals(details, CharacterCards.read(edited).details)
            requireNotNull(tavern.editSavedLibraryCharacter(saved.id, editor.contentId, editor.card.details, null)).join()
            assertEquals(characterEditError(), tavern.state.value.feedback)
            assertArrayEquals(edited, store.savedCharacters.read(saved.id))

            requireNotNull(tavern.newChatWithCharacter(updated)).join()
            assertEquals(listOf(details.opening) + alternateOpenings, tavern.state.value.cardSelection?.card?.greetings)
            tavern.confirmCard(1)
            val started = withTimeout(5_000) { tavern.state.first { !it.busy } }.active!!
            assertEquals(listOf(ChatTurn("assistant", alternateOpenings.single())), started.backup.turns)

            val updatedArchive = root.resolve("after-edit.zip")
            store.exportLibrary(updatedArchive)
            val receiver = DesktopStorage(root.resolve("receiver"))
            repeat(2) { Files.newInputStream(updatedArchive).use { receiver.restoreLibrary(it) } }
            assertEquals(1, receiver.savedCharacters.ids().size)
            assertArrayEquals(edited, receiver.savedCharacters.read(receiver.savedCharacters.ids().single()))

            Files.newInputStream(oldArchive).use { store.restoreLibrary(it) }
            assertEquals(2, store.savedCharacters.ids().size)
            assertArrayEquals(edited, store.savedCharacters.read(saved.id))
            val restoredOriginal = store.savedCharacters.ids().single { it != saved.id }
            assertArrayEquals(original, store.savedCharacters.read(restoredOriginal))
            store.savedCharacters.remove(saved.id)
            assertEquals(listOf(restoredOriginal), store.savedCharacters.ids())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun exportsOnlySelectedChatsAndTheirAttachedData() = runBlocking {
        val root = temporary.newFolder().toPath()
        val source = DesktopStorage(root.resolve("source"))
        val card = """{"spec":"chara_card_v2","spec_version":"2.0","data":{"name":"Iona"}}""".encodeToByteArray()
        val archivedChat = ChatBackup(card, listOf(ChatTurn("assistant", "Have you seen the map?")), title = "Archive map")
        val currentChat = ChatBackup(null, listOf(ChatTurn("user", "We could try the northern road.")), title = "Routes")
        val archived = source.create(archivedChat, LibraryChat(5000, archived = true, pinned = true)).summary
        val current = source.create(currentChat, LibraryChat(7000, archived = false)).summary
        source.create(ChatBackup(null, emptyList(), title = "Other notes"), LibraryChat(9000, archived = false))
        source.savedCharacters.save(card)
        source.savedUserRoles.save(UserRole("Mira", "Draws imaginary maps."))
        source.savedGenerationPresets.save(GenerationPreset("Notes", GenerationSettings(temperature = 0.7)))

        val archive = root.resolve("selected.zip")
        source.exportLibrary(archive, setOf(archived.id, current.id))
        val overview = Files.newInputStream(archive).use(ChatLibrary::readOverview)
        assertEquals(LibraryBackupOverview(2, 1, 0, false), overview)
        val restored = DesktopStorage(root.resolve("restored"))
        Files.newInputStream(archive).use { restored.restoreLibrary(it, overview) }

        val chats = restored.list().associateBy { it.title }
        assertEquals(setOf("Archive map", "Routes"), chats.keys)
        val restoredArchived = chats.getValue("Archive map")
        assertEquals(archived.copy(id = restoredArchived.id), restoredArchived)
        assertArrayEquals(card, restored.open(restoredArchived.id).backup.originalCard)
        assertEquals(archivedChat.turns, restored.open(restoredArchived.id).backup.turns)
        assertEquals(currentChat.turns, restored.open(chats.getValue("Routes").id).backup.turns)
        assertTrue(restored.savedCharacters.ids().isEmpty())
        assertTrue(restored.savedUserRoles.load().roles.isEmpty())
        assertTrue(restored.savedGenerationPresets.load().isEmpty())

        val originalBytes = Files.readAllBytes(archive)
        val missingSelection = runCatching { source.exportLibrary(archive, setOf(current.id, UUID.randomUUID())) }
        assertTrue(missingSelection.exceptionOrNull() is IllegalArgumentException)
        assertArrayEquals(originalBytes, Files.readAllBytes(archive))
    }

    @Test
    fun restoresAnEncryptedLibraryWithTheDesktopBackupWriter() = runBlocking {
        val root = temporary.newFolder().toPath()
        val source = DesktopStorage(root.resolve("source"))
        val turn = ChatTurn("user", "Turn toward the fictional harbor.")
        val gateText = "The fictional gate is open.\nThe fictional road is clear."
        val mainline = source.create(ChatBackup(null, listOf(ChatTurn("user", gateText)), title = "Gate notes"))
        source.create(ChatBackup(null, emptyList(), title = "Harbor notes"))
        val conversation = source.create(
            ChatBackup(null, listOf(turn), title = "Harbor notes"),
            LibraryChat(1000, archived = true, pinned = true, group = "Fictional voyage"),
            branchSourceId = mainline.summary.id,
        )
        source.savedCharacters.save(CharacterCards.create("Fictional ferryman", "Waits by a fictional harbor.", "Welcome."))
        val draft = ChatDraft(0, "A fictional continuation")
        source.writeDraft(conversation.summary.id, draft)
        var keyset: ByteArray? = null
        val backups = LocalBackups(root.resolve("versions"), { generate ->
            keyset?.copyOf() ?: requireNotNull(generate).invoke().also { keyset = it.copyOf() }
        }) {
            source.writeLibrary(it, draftFor = source::readDraft)
        }
        assertEquals(LocalBackupResult.Saved, backups.create(force = true))
        val newest = backups.state.value.versions.single()
        val overview = backups.open(newest).use(ChatLibrary::readOverview)
        assertEquals(3, overview.chatCount)
        assertEquals(1, overview.savedCardCount)
        val choices = backups.open(newest).use { ChatLibrary.readChatChoices(it, overview) }
        val gate = choices.single { it.preview.title == "Gate notes" }
        assertEquals("The fictional gate is open. The fictional road is clear.", gate.preview.lastMessageExcerpt)
        val harbors = choices.filter { it.preview.title == "Harbor notes" }.sortedBy { it.preview.messageCount }
        assertEquals(listOf(0, 1), harbors.map { it.preview.messageCount })
        assertNull(harbors.first().preview.lastMessageExcerpt)
        val harbor = harbors.last()
        assertEquals(turn.content, harbor.preview.lastMessageExcerpt)
        assertTrue(harbor.record.archived)
        val recent = backups.open(newest).use { ChatLibrary.readChatPreview(it, overview, harbor) }.single()
        assertEquals(turn.content, recent.excerpt)
        assertEquals("user", recent.role)
        assertTrue(backups.open(newest).use { ChatLibrary.readChatPreview(it, overview, harbors.first()) }.isEmpty())

        val destination = DesktopStorage(root.resolve("restored"))
        val restored = backups.open(newest).use {
            destination.restoreLibrary(it, overview, verifySourceEnd = true, selectedChats = setOf(harbor.position))
        }.single()
        assertEquals(listOf(turn), destination.open(restored).backup.turns)
        assertEquals(draft, destination.readDraft(restored))
        val summary = destination.list().single()
        assertTrue(summary.isArchived)
        assertTrue(summary.isPinned)
        assertEquals("Fictional voyage", summary.chatGroup)
        assertNull(summary.branchSourceId)
        assertTrue(destination.savedCharacters.ids().isEmpty())

        val complete = DesktopStorage(root.resolve("complete"))
        val restoredPair = backups.open(newest).use {
            complete.restoreLibrary(it, overview, verifySourceEnd = true, selectedChats = setOf(gate.position, harbor.position))
        }
        assertEquals(2, restoredPair.size)
        val restoredTitles = complete.list().associateBy { it.title }
        assertEquals(restoredTitles.getValue("Gate notes").id, restoredTitles.getValue("Harbor notes").branchSourceId)
        assertTrue(complete.savedCharacters.ids().isEmpty())

        val items = DesktopStorage(root.resolve("library-items"))
        assertTrue(backups.open(newest).use { items.restoreLibrary(it, overview, libraryItemsOnly = true) }.isEmpty())
        assertTrue(items.list().isEmpty())
        assertEquals("Fictional ferryman", CharacterCards.read(items.savedCharacters.read(items.savedCharacters.ids().single())).name)
    }

    @Test
    fun exportsOnlyReusableLibraryItemsEvenWhenTheCurrentChatHasADraft() = runBlocking {
        val root = temporary.newFolder().toPath()
        val source = DesktopStorage(root.resolve("source"))
        val chat = source.create(ChatBackup(null, listOf(ChatTurn("user", "The fictional door is open.")), title = "Fictional private scene"))
        val draft = ChatDraft(0, "A fictional scene draft.")
        source.writeDraft(chat.summary.id, draft)
        val archive = root.resolve("library-items.zip")
        assertTrue(runCatching { source.exportLibrary(archive, libraryItemsOnly = true) }.isFailure)
        assertFalse(Files.exists(archive))

        val card = CharacterCards.create("Iona", "A fictional map maker.", "")
        source.savedCharacters.save(card)
        source.savedCharacters.setFavorite(characterCardId(card), true)
        val atlas = WorldInfo.create("Harbor atlas")
        source.savedWorldBooks.setDefault(source.savedWorldBooks.save(atlas.name, atlas).single())
        val role = UserRole("Navigator", "Reads a fictional map.")
        source.savedUserRoles.save(role)
        source.savedGenerationPresets.save(GenerationPreset("Quiet replies", GenerationSettings(temperature = 0.5)))
        source.savedQuickPhrases.save(QuickPhrase("Check the tide", "Look at the fictional tide chart."), null)
        source.openingTemplates.save("Harbor opening", ChatBackup(null, emptyList()), null)

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, source, TestConnections())
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            requireNotNull(tavern.open(chat.summary.id)).join()
            assertEquals(draft.text, tavern.state.value.draft)
            requireNotNull(tavern.exportLibrary(archive, null, includeDrafts = true, libraryItemsOnly = true)).join()
            assertEquals(draft.text, tavern.state.value.draft)

            val destination = DesktopStorage(root.resolve("destination"))
            val restored = DesktopTavern(scope, destination, TestConnections())
            withTimeout(5_000) { restored.state.first { !it.busy } }
            requireNotNull(restored.importConversation(archive)).join()
            val preview = requireNotNull(restored.state.value.libraryRestore)
            assertEquals(0, preview.overview.chatCount)
            assertTrue(preview.libraryItemsOnly)
            assertEquals(
                mapOf(
                    LibraryItemKind.CharacterCard to listOf("Iona"),
                    LibraryItemKind.WorldBook to listOf(atlas.name),
                    LibraryItemKind.OpeningTemplate to listOf("Harbor opening"),
                    LibraryItemKind.UserRole to listOf(role.name),
                    LibraryItemKind.GenerationPreset to listOf("Quiet replies"),
                    LibraryItemKind.QuickPhrase to listOf("Check the tide"),
                ),
                restored.readLibraryRestoreItems(preview).names,
            )
            requireNotNull(restored.confirmLibraryRestore()).join()
            assertTrue(requireNotNull(restored.state.value.libraryRestoreNotice).libraryItemsOnly)
            assertTrue(destination.list().isEmpty())
            assertTrue(destination.savedCharacters.isFavorite(characterCardId(card)))
            assertEquals(atlas.name, destination.savedWorldBooks.load().single { it.defaultForNewChats }.name)
            assertEquals(listOf(role), destination.savedUserRoles.load().roles)

            val picked = DesktopStorage(root.resolve("selected-items"))
            val selective = DesktopTavern(scope, picked, TestConnections())
            withTimeout(5_000) { selective.state.first { !it.busy } }
            requireNotNull(selective.importConversation(archive)).join()
            val pending = requireNotNull(selective.state.value.libraryRestore)
            val inventory = selective.readLibraryRestoreItems(pending)
            val selection = LibraryItemRestoreSelection(
                pending.selectionSourceId,
                setOf(
                    LibraryItemPosition(LibraryItemKind.CharacterCard, 0),
                    LibraryItemPosition(LibraryItemKind.OpeningTemplate, 0),
                ),
                inventory.sourceHash,
            )
            assertEquals(null, selective.confirmLibraryRestore(itemSelection = selection.copy(sourceId = "different-source")))
            requireNotNull(selective.confirmLibraryRestore(itemSelection = selection)).join()
            assertTrue(requireNotNull(selective.state.value.libraryRestoreNotice).libraryItemsOnly)
            assertTrue(picked.savedCharacters.isFavorite(characterCardId(card)))
            assertEquals(listOf("Harbor opening"), picked.openingTemplates.list().map { it.name })
            assertTrue(picked.list().isEmpty())
            assertTrue(picked.savedWorldBooks.load().isEmpty())
            assertTrue(picked.savedUserRoles.load().roles.isEmpty())
            assertTrue(picked.savedGenerationPresets.load().isEmpty())
            assertTrue(picked.savedQuickPhrases.load().isEmpty())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun restoresAPhraseOnlyLibraryAndKeepsConflictingPhrasesWithoutDuplicates() = runBlocking {
        val root = temporary.newFolder().toPath()
        val source = DesktopStorage(root.resolve("source"))
        val archive = root.resolve("phrases.zip")
        val incoming = QuickPhrase("Check the gate", "Look for the fictional key.\n")
        val local = QuickPhrase("CHECK THE GATE", "Wait in the fictional courtyard.")
        source.savedQuickPhrases.save(incoming, null)
        source.exportLibrary(archive)
        val overview = Files.newInputStream(archive).use(ChatLibrary::readOverview)
        assertEquals(LibraryBackupOverview(0, 0, 0, false, quickPhraseCount = 1), overview)

        val target = DesktopStorage(root.resolve("target"))
        target.savedQuickPhrases.save(local, null)
        repeat(2) { Files.newInputStream(archive).use { target.restoreLibrary(it, overview) } }
        val restored = DesktopStorage(root.resolve("target"))
        val imported = incoming.copy(name = "Check the gate (2)")
        assertEquals(listOf(local, imported), restored.savedQuickPhrases.load())
        val revised = imported.copy(name = "Find the key")
        assertEquals(listOf(local, revised), restored.savedQuickPhrases.save(revised, imported))
        assertEquals(listOf(revised), restored.savedQuickPhrases.remove(local))
        assertEquals(listOf(revised), DesktopStorage(root.resolve("target")).savedQuickPhrases.load())

        val chat = source.create(ChatBackup(null, listOf(ChatTurn("user", "Fictional draft.")))).summary.id
        source.exportLibrary(archive, setOf(chat))
        assertEquals(0, Files.newInputStream(archive).use(ChatLibrary::readOverview).quickPhraseCount)
        assertEquals("Open the door.\nLook for the fictional key.\n", appendQuickPhrase("Open the door.", incoming))
        assertEquals("Open the door.\nLook for the fictional key.\n", appendQuickPhrase("Open the door.\n", incoming))
        assertNull(appendQuickPhrase("x".repeat(MAX_CHAT_DRAFT_LENGTH), incoming))
    }

    @Test
    fun indexesOnlyDraftsThatCanStillBeOpened() = runBlocking<Unit> {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val turns = listOf(
            ChatTurn("assistant", "The fictional archive is open."),
            ChatTurn("user", "A committed fictional message."),
            ChatTurn("assistant", "A fictional reply."),
        )
        val ready = store.create(ChatBackup(null, turns, title = "Fictional archive")).summary
        val recycled = store.create(ChatBackup(null, turns, title = "Fictional tower")).summary
        val whitespace = store.create(ChatBackup(null, emptyList(), title = "Fictional grove")).summary
        val archived = store.create(ChatBackup(null, emptyList(), title = "Fictional harbor")).summary
        store.setArchived(archived, true)
        store.writeDraft(ready.id, ChatDraft(0, "A fictional pending outline.", beforeDeletion = 1))
        store.writeDraft(recycled.id, ChatDraft(-1, "An already committed fictional draft."))
        store.writeDraft(whitespace.id, ChatDraft(-1, "   "))
        store.writeDraft(archived.id, ChatDraft(-1, "A fictional older outline."))

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, store, TestConnections())
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            assertEquals(setOf(ready.id, archived.id), tavern.state.value.draftChats)
            requireNotNull(tavern.open(ready.id)).join()
            assertEquals("A fictional pending outline.", tavern.state.value.draft)
            tavern.draft("")
            assertEquals(setOf(archived.id), tavern.state.value.draftChats)
            requireNotNull(tavern.open(whitespace.id)).join()
            tavern.draft("A new fictional note.")
            assertEquals(setOf(archived.id, whitespace.id), tavern.state.value.draftChats)
            tavern.send(ReplyAction.AddWithoutReply)
            withTimeout(5_000) { tavern.state.first { !it.busy && it.active?.backup?.turns?.size == 1 } }
            assertEquals(setOf(archived.id), tavern.state.value.draftChats)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun sendsOnlyTheDraftAndChatThatWerePreviewed() = runBlocking<Unit> {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val first = store.create(ChatBackup(null, emptyList(), title = "Fictional archive"))
        val other = store.create(ChatBackup(null, emptyList(), title = "Fictional map"))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val connection = ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")
                val tavern = DesktopTavern(scope, store, TestConnections(connection))
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.open(first.summary.id)).join()
                tavern.draft("Open the fictional archive.")
                val reviewed = tavern.state.value
                assertEquals(reviewed.draft, tavern.requestPreview(reviewed, ChatPreviewAction.Send).messages.last().content)

                requireNotNull(tavern.open(other.summary.id)).join()
                tavern.draft(reviewed.draft)
                assertFalse(tavern.sendPreviewedRequest(ChatPreviewAction.Send, reviewed.requestPreviewSource))

                requireNotNull(tavern.open(first.summary.id)).join()
                val revised = "Read the fictional archive map."
                tavern.draft(revised)
                assertFalse(tavern.sendPreviewedRequest(ChatPreviewAction.Send, reviewed.requestPreviewSource))
                assertEquals(0, server.requestCount)
                assertEquals(revised, tavern.state.value.draft)

                val current = tavern.state.value
                val preview = tavern.requestPreview(current, ChatPreviewAction.Send)
                server.enqueue(stream("The fictional map is ready."))
                assertTrue(tavern.sendPreviewedRequest(ChatPreviewAction.Send, current.requestPreviewSource))
                val request = JSONObject(requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8())
                val messages = request.getJSONArray("messages")
                assertEquals(preview.messages.map(ChatTurn::content), List(messages.length()) { messages.getJSONObject(it).getString("content") })
                withTimeout(5_000) { tavern.state.first { it.partial == null && it.active?.backup?.turns?.size == 2 } }
                assertEquals(1, server.requestCount)
                assertTrue(store.open(other.summary.id).backup.turns.isEmpty())
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun runsTheReviewedReplyActionWithoutSendingTheDraft() = runBlocking<Unit> {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val draft = "An unsent fictional question about the courtyard."
        val question = ChatTurn("user", "Where is the fictional atlas?")
        val original = ChatTurn("assistant", "The atlas is beside the lamp.")
        val actions = listOf(ChatPreviewAction.Retry, ChatPreviewAction.Next, ChatPreviewAction.Regenerate, ChatPreviewAction.Continue)
        try {
            MockWebServer().use { server ->
                val connection = ModelConnection(server.url("/v1"), "fixture-review-model", "synthetic-test-key")
                val tavern = DesktopTavern(scope, store, TestConnections(connection))
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                for (action in actions) {
                    val waiting = action == ChatPreviewAction.Retry
                    val history = if (waiting) listOf(question) else listOf(question, original)
                    val chat = store.create(ChatBackup(null, history))
                    requireNotNull(tavern.open(chat.summary.id)).join()
                    tavern.draft(draft)

                    val stale = tavern.state.value
                    assertEquals(action, tavern.requestPreview(stale, action).action)
                    val instruction = "Write in short sentences."
                    tavern.changeReplyInstructions(instruction) {}
                    val snapshot = withTimeout(5_000) {
                        tavern.state.first { !it.busy && it.active?.backup?.replyInstructions == instruction }
                    }
                    val completedRequests = server.requestCount
                    assertFalse(tavern.sendPreviewedRequest(action, stale.requestPreviewSource))
                    val unavailable = if (waiting) ChatPreviewAction.Continue else ChatPreviewAction.Retry
                    assertFalse(tavern.sendPreviewedRequest(unavailable, snapshot.requestPreviewSource))
                    assertEquals(completedRequests, server.requestCount)

                    val preview = tavern.requestPreview(snapshot, action)
                    assertTrue(preview.messages.none { it.content.contains(draft) })
                    val answer = "The lamp has a paper shade."
                    server.enqueue(stream(answer))
                    assertTrue(tavern.sendPreviewedRequest(action, snapshot.requestPreviewSource))
                    val payload = JSONObject(requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8())
                    val messages = payload.getJSONArray("messages")
                    assertEquals(connection.model, payload.getString("model"))
                    assertEquals(preview.messages.map { it.role to it.content }, List(messages.length()) {
                        val turn = messages.getJSONObject(it)
                        turn.getString("role") to turn.getString("content")
                    })

                    val finished = withTimeout(5_000) {
                        tavern.state.first { it.partial == null && it.active?.backup?.turns?.last()?.content?.endsWith(answer) == true }
                    }
                    assertEquals(draft, finished.draft)
                    val saved = store.open(chat.summary.id).backup
                    assertEquals(listOf(question), saved.turns.filter { it.role == "user" })
                    when (action) {
                        ChatPreviewAction.Continue -> {
                            assertTrue(saved.turns.last().content.startsWith(original.content))
                            assertEquals(original.content, saved.alternatives[1]?.first())
                        }
                        ChatPreviewAction.Regenerate -> assertEquals(listOf(original.content, answer), saved.alternatives[1])
                        ChatPreviewAction.Next -> assertEquals(history, saved.turns.dropLast(1))
                        else -> assertEquals(answer, saved.turns.last().content)
                    }
                }
                assertEquals(actions.size, server.requestCount)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun persistsAndSavesMultipleImagesInAnImageOnlyDesktopDraft() = runBlocking {
        val root = temporary.newFolder().toPath()
        val storage = DesktopStorage(root.resolve("chats"))
        val original = storage.create(ChatBackup(null, emptyList(), title = "Fictional illustrations"))
        val file = root.resolve("fictional-colors.png")
        val pixels = BufferedImage(20, 14, BufferedImage.TYPE_INT_ARGB)
        pixels.setRGB(5, 3, 0xff2c88aa.toInt())
        assertTrue(ImageIO.write(pixels, "png", file.toFile()))
        val other = root.resolve("fictional-other.png")
        pixels.setRGB(5, 3, 0xffaa5533.toInt())
        assertTrue(ImageIO.write(pixels, "png", other.toFile()))

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, storage, TestConnections())
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            requireNotNull(tavern.open(original.summary.id)).join()
            requireNotNull(tavern.attachDraftImages(original.summary.id, listOf(file, other))).join()
            val initialImages = tavern.state.value.draftImages
            assertEquals(2, initialImages.distinct().size)
            assertNull(tavern.attachDraftImages(original.summary.id, listOf(file, other, file)))
            assertEquals(initialImages, tavern.state.value.draftImages)
            tavern.removeDraftImage(original.summary.id, 0)
            requireNotNull(tavern.attachDraftImages(original.summary.id, listOf(file))).join()
            val pictures = initialImages.reversed()
            val attached = pictures.first()
            assertEquals(setOf(original.summary.id), tavern.state.value.draftChats)
            val exported = root.resolve("fictional-copy.jpg")
            Files.writeString(exported, "Previous fictional contents")
            requireNotNull(tavern.exportChatImage(exported, attached)).join()
            assertArrayEquals(attached.jpeg(), Files.readAllBytes(exported))
            assertEquals(20, ImageIO.read(exported.toFile()).width)
            assertEquals(imageSavedText(), tavern.state.value.feedback)
            requireNotNull(tavern.exportChatImage(root.resolve("missing/copy.jpg"), attached)).join()
            assertEquals(imageSaveFailedText(), tavern.state.value.feedback)
            assertFalse(tavern.state.value.imageSaving)
            assertEquals(pictures, tavern.state.value.draftImages)
            assertTrue(tavern.flushLocalChanges())
            assertEquals(pictures, storage.readDraft(original.summary.id)?.images)
            requireNotNull(tavern.open(original.summary.id)).join()
            assertEquals(pictures, tavern.state.value.draftImages)
            val preview = tavern.requestPreview(tavern.state.value, ChatPreviewAction.Send)
            assertEquals(pictures, preview.messages.last().images)
            tavern.send(ReplyAction.AddWithoutReply)
            withTimeout(5_000) { tavern.state.first { !it.busy && it.active?.backup?.turns?.size == 1 } }
            val turn = storage.open(original.summary.id).backup.turns.single()
            assertEquals("", turn.content)
            assertEquals(pictures, turn.images)
            assertTrue(tavern.state.value.draftImages.isEmpty())
            assertTrue(tavern.state.value.draftChats.isEmpty())
            assertTrue(tavern.flushLocalChanges())
            assertNull(storage.readDraft(original.summary.id))
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun importsAnAccountBackupWithChatLinksAndGroupSpeakerSettings() = runBlocking {
        val root = temporary.newFolder().toPath()
        val archive = root.resolve("fictional-account.zip")
        val iona = """
            {"name":"Iona","description":"Keeps the fictional archive.","first_mes":"","tags":"Mystery, cOaSt","fixture":"extra card field"}
        """.trimIndent().encodeToByteArray()
        val ardenCard = """
            {"spec":"chara_card_v2","spec_version":"2.0","data":{"name":"Arden","description":"Draws fictional maps."}}
        """.trimIndent().encodeToByteArray()
        val portrait = BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB).apply { setRGB(0, 0, 0x3355aa) }
        val arden = CharacterCards.withPortrait(
            ardenCard,
            ByteArrayOutputStream().apply { ImageIO.write(portrait, "png", this) }.toByteArray(),
        )
        val cartographer = UserRole("Mira", "Charts the fictional coastline.")
        val watcher = UserRole("Rowan", "Watches the fictional gate.")
        val files = linkedMapOf(
            "settings.json" to """
                {"fixture":"fictional-settings-marker","tags":[{"id":"coast-id","name":"Coast"},{"id":"mountain-id","name":"Mountain"},
                  {"id":"night-id","name":"Night watch"}],
                  "tag_map":{"Archive keeper.json":["coast-id","night-id"],"Map curator.png":["mountain-id","unknown-id"]},"power_user":{
                  "personas":{"mapper.png":"Mira","mapper-copy.png":"Mira","keeper.png":"Rowan"},
                  "persona_descriptions":{
                    "mapper.png":{"description":"${cartographer.description}","position":0},
                    "mapper-copy.png":{"description":"${cartographer.description}","position":0},
                    "keeper.png":{"description":"${watcher.description}","position":9}},
                  "default_persona":"keeper.png"}}
            """.trimIndent().encodeToByteArray(),
            "QuickReplies/Archivist.json" to """
                {"version":2,"name":"Archivist","qrList":[
                  {"label":"Look again","message":"Check the fictional blue shelf.","executeOnUser":true},
                  {"label":"Script fixture","message":"/echo fictional item"}
                ]}
            """.trimIndent().encodeToByteArray(),
            "characters/Archive keeper.json" to iona,
            "characters/Map curator.png" to arden,
            "chats/Archive keeper/Night watch.jsonl" to """
                {"user_name":"Quill","character_name":"Iona","chat_metadata":{"world_info":"Moon archive","persona":"mapper.png","note_prompt":"Speak softly in the fictional archive.","note_position":0,"note_interval":2}}
                {"name":"Quill","is_user":true,"mes":"May I enter the archive?","extra":{"memory":"Quill promised to return the fictional key."}}
                {"name":"Iona","is_user":false,"mes":"Take the key.","swipes":["Wait here.","Take the key."],"swipe_id":1}
            """.trimIndent().encodeToByteArray(),
            "chats/Former card/Old notes.jsonl" to """
                {"chat_metadata":{"persona":"former.png"}}
                {"name":"Mira","is_user":true,"mes":"The old archive is closed."}
            """.trimIndent().encodeToByteArray(),
            "chats/Archive keeper/Broken.jsonl" to "broken fixture".encodeToByteArray(),
            "groups/night-team.json" to """
                {"name":"Night team","members":["Archive keeper.json","Map curator.png"],"chats":["Evening round"]}
            """.trimIndent().encodeToByteArray(),
            "group chats/Evening round.jsonl" to """
                {"user_name":"unused","character_name":"unused","chat_metadata":{"world_info":"Moon archive","persona":"keeper.png","note_prompt":"Keep attention on the fictional map.","note_depth":0,"scenario":"The fictional map is in a glass case.","mes_example":"{{char}}: Mind the glass.","system_prompt":"Describe the map."}}
                {"name":"Mira","is_user":true,"mes":"Can you find the route?"}
                {"name":"Arden","is_user":false,"original_avatar":"Map curator.png","mes":"Check the blue map."}
            """.trimIndent().encodeToByteArray(),
            "worlds/Moon archive.json" to """
                {"entries":{
                  "0":{"key":["archive"],"content":"The archive closes at midnight."},
                  "1":{"key":[],"constant":true,"comment":"Coastal shelf","content":"The fictional shelf has a lantern.",
                    "characterFilter":{"names":["Archive keeper","Map curator"],"tags":["coast-id"]}},
                  "2":{"key":[],"constant":true,"comment":"Private atlas","content":"The fictional atlas is silver.",
                    "characterFilter":{"tags":["mountain-id"],"isExclude":true}},
                  "3":{"key":[],"constant":true,"comment":"Unknown card","content":"A fictional unavailable ledger.",
                    "characterFilter":{"names":["Former file"]}},
                  "4":{"key":[],"constant":true,"comment":"Existing override","content":"The fictional red route.",
                    "characterFilter":{"names":["Archive keeper"]},"nicecard_speaker_filter":{"mode":"only","names":["Arden"]}},
                  "5":{"key":[],"constant":true,"comment":"Night shelf","content":"The fictional key stays on the night shelf.",
                    "nicecard_speaker_filter":{"mode":"only","tags":["Night watch"]}}
                }}
            """.trimIndent().encodeToByteArray(),
        )
        ZipOutputStream(Files.newOutputStream(archive)).use { zip ->
            for ((name, bytes) in files) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }

        val storage = DesktopStorage(root.resolve("target"))
        storage.savedUserRoles.save(watcher)
        val existing = storage.create(ChatBackup(null, emptyList(), title = "Existing chat"))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, storage, TestConnections())
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            requireNotNull(tavern.open(existing.summary.id)).join()
            tavern.draft("Unsent fictional draft")
            requireNotNull(tavern.importConversation(archive)).join()
            val preview = requireNotNull(tavern.state.value.libraryRestore?.migration)
            assertEquals(LibraryBackupOverview(3, 0, 2, true, savedWorldBookCount = 1, quickPhraseCount = 1), preview.overview)
            assertEquals(1, preview.skippedFiles)
            assertEquals(listOf(existing.summary), storage.list())
            ZipFile(preview.file).use { prepared -> assertNull(prepared.getEntry("settings.json")) }
            tavern.dismissLibraryRestore()
            assertFalse(preview.file.exists())
            assertTrue(storage.savedCharacters.ids().isEmpty())
            assertTrue(storage.savedWorldBooks.load().isEmpty())
            assertTrue(storage.savedQuickPhrases.load().isEmpty())
            assertEquals(listOf(watcher), storage.savedUserRoles.load().roles)
            assertEquals("Unsent fictional draft", tavern.state.value.draft)

            val selectedStore = DesktopStorage(root.resolve("selected-target"))
            val selectiveTavern = DesktopTavern(scope, selectedStore, TestConnections())
            withTimeout(5_000) { selectiveTavern.state.first { !it.busy } }
            requireNotNull(selectiveTavern.importConversation(archive)).join()
            val selectivePreview = requireNotNull(selectiveTavern.state.value.libraryRestore)
            val choices = selectiveTavern.readLibraryRestoreChats(selectivePreview)
            assertEquals(setOf("Night watch", "Old notes", "Night team · Evening round"), choices.chats.map { it.preview.title }.toSet())
            val groupChoice = choices.chats.single { it.preview.title == "Night team · Evening round" }
            val recent = selectiveTavern.readLibraryRestoreChatPreview(selectivePreview, groupChoice)
            assertEquals(listOf("Can you find the route?", "Check the blue map."), recent.map { it.excerpt })
            assertEquals("Arden", recent.last().speaker)
            val selected = setOf(groupChoice.position)
            val selection = LibraryRestoreSelection(selectivePreview.selectionSourceId, selected, choices.sourceHash)
            assertNull(selectiveTavern.confirmLibraryRestore(selection.copy(sourceId = "different-backup")))
            assertNull(selectiveTavern.confirmLibraryRestore(selection.copy(positions = setOf(choices.chats.size))))
            assertTrue(selectedStore.list().isEmpty())
            requireNotNull(selectiveTavern.confirmLibraryRestore(selection)).join()
            assertFalse(requireNotNull(selectivePreview.migration).file.exists())
            val selectedChat = selectedStore.list().single()
            assertEquals("Night team · Evening round", selectedChat.title)
            val importedGroup = selectedStore.open(selectedChat.id).backup
            assertEquals(importedGroup.turns.size, groupChoice.preview.messageCount)
            assertEquals(importedGroup.turns.last().content, groupChoice.preview.lastMessageExcerpt)
            assertEquals("Moon archive", importedGroup.worldInfo?.name)
            assertEquals("Rowan", importedGroup.userName)
            assertEquals(2, importedGroup.savedReplyCharacterIds.size)
            assertEquals("Arden", importedGroup.turns.last().speakerName)
            assertTrue(selectedStore.savedCharacters.ids().isEmpty())
            assertTrue(selectedStore.savedWorldBooks.load().isEmpty())
            assertTrue(selectedStore.savedUserRoles.load().roles.isEmpty())
            assertTrue(selectedStore.savedQuickPhrases.load().isEmpty())

            val itemsStore = DesktopStorage(root.resolve("library-items-target"))
            val local = itemsStore.create(ChatBackup(null, emptyList(), title = "Fictional local chat"))
            itemsStore.savedUserRoles.save(watcher)
            val itemsTavern = DesktopTavern(scope, itemsStore, TestConnections())
            withTimeout(5_000) { itemsTavern.state.first { !it.busy } }
            requireNotNull(itemsTavern.open(local.summary.id)).join()
            itemsTavern.draft("A fictional draft that stays here.")
            repeat(2) {
                requireNotNull(itemsTavern.importConversation(archive)).join()
                requireNotNull(itemsTavern.confirmLibraryRestore(libraryItemsOnly = true)).join()
                val imported = requireNotNull(itemsTavern.state.value.libraryRestoreNotice)
                assertTrue(imported.libraryItemsOnly)
                assertTrue(imported.fromSillyTavern)
                assertFalse(imported.addsChats)
                assertTrue(itemsTavern.state.value.lastMigratedChatIds.isEmpty())
                assertTrue(itemsTavern.state.value.hasSavedCharacters)
                assertTrue(itemsTavern.state.value.hasSavedWorldBooks)
                assertEquals("A fictional draft that stays here.", itemsTavern.state.value.draft)
                assertEquals(listOf(local.summary), itemsStore.list())
                assertEquals(2, itemsStore.savedCharacters.ids().size)
                assertEquals(listOf("Moon archive"), itemsStore.savedWorldBooks.load().map { it.name })
                assertEquals(1, itemsStore.savedQuickPhrases.load().size)
                assertTrue(itemsStore.savedUserRoles.load().roles.contains(watcher))
            }

            requireNotNull(tavern.importConversation(archive)).join()
            val confirmed = requireNotNull(tavern.state.value.libraryRestore?.migration)
            requireNotNull(tavern.confirmLibraryRestore()).join()
            assertFalse(confirmed.file.exists())
            assertEquals(existing.summary.id, tavern.state.value.active?.summary?.id)
            assertEquals("Unsent fictional draft", tavern.state.value.draft)
            val byTitle = storage.list().associateBy { it.title }
            assertEquals(setOf("Existing chat", "Night watch", "Old notes", "Night team · Evening round"), byTitle.keys)
            val solo = storage.open(byTitle.getValue("Night watch").id).backup
            val taggedSoloCard = requireNotNull(solo.originalCard)
            val expectedIonaTags = listOf("Mystery", "cOaSt", "Night watch")
            assertEquals(expectedIonaTags, CharacterCards.read(taggedSoloCard).tags)
            assertEquals("extra card field", JSONObject(taggedSoloCard.decodeToString()).getString("fixture"))
            assertEquals("Mira", solo.userName)
            assertEquals(cartographer.description, solo.userPersona)
            assertEquals("Quill promised to return the fictional key.", solo.memory)
            assertEquals(
                AuthorNote("Speak softly in the fictional archive.", position = AuthorNotePosition.AfterScenario, interval = 2),
                solo.authorNote,
            )
            assertEquals("Quill", solo.turns.first().speakerName)
            assertEquals("Moon archive", solo.worldInfo?.name)
            assertEquals("Take the key.", solo.turns.last().content)
            assertEquals(listOf("Wait here.", "Take the key."), solo.alternatives[1])
            val unlinked = storage.open(byTitle.getValue("Old notes").id).backup
            assertNull(unlinked.originalCard)
            assertEquals("Mira", unlinked.userName)
            assertEquals("", unlinked.userPersona)
            val group = storage.open(byTitle.getValue("Night team · Evening round").id)
            assertEquals("Rowan", group.backup.userName)
            assertEquals(AuthorNote("Keep attention on the fictional map.", depth = 0), group.backup.authorNote)
            val previewNote = group.prompt().preview(group.backup.turns, "We check the map again.")
            assertTrue(previewNote.messages.any { it.content.contains("Keep attention on the fictional map.") })
            assertEquals(
                ChatPromptOverrides("The fictional map is in a glass case.", "{{char}}: Mind the glass.", "Describe the map."),
                group.backup.promptOverrides,
            )
            assertTrue(previewNote.messages.first().content.contains("Scenario: The fictional map is in a glass case."))
            assertTrue(previewNote.messages.first().content.contains("Describe the map."))
            assertTrue(previewNote.messages.first().content.contains("Mind the glass."))
            assertEquals("", group.backup.userPersona)
            assertEquals("Mira", group.backup.turns.first().speakerName)
            assertEquals("Arden", group.backup.turns.last().speakerName)
            val groupCards = group.backup.replyRoundOrder.map { id ->
                CharacterCards.read(group.backup.replyCharacterCards.getValue(id))
            }
            assertEquals(listOf("Iona", "Arden"), groupCards.map { it.name })
            assertEquals(listOf(expectedIonaTags, listOf("Mountain")), groupCards.map { it.tags })
            assertEquals(group.backup.replyRoundOrder[1], group.backup.turns.last().replyCharacterId)
            val savedBook = storage.savedWorldBooks.load().single().open()
            val filters = savedBook.entries.associate { it.id to it.details.rules.speakerFilter }
            assertEquals(LoreSpeakerFilter(LoreSpeakerMode.Only, names = listOf("Iona")), filters["1"])
            assertEquals(LoreSpeakerFilter(LoreSpeakerMode.Except, names = listOf("Arden")), filters["2"])
            assertEquals(LoreSpeakerMode.Imported, filters.getValue("3").mode)
            assertEquals(LoreSpeakerFilter(LoreSpeakerMode.Only, names = listOf("Arden")), filters["4"])
            assertArrayEquals(savedBook.original, requireNotNull(group.backup.worldInfo).original)
            assertArrayEquals(savedBook.original, requireNotNull(solo.worldInfo).original)
            val entry = JSONObject(savedBook.original.decodeToString()).getJSONObject("entries").getJSONObject("1")
            assertEquals("coast-id", entry.getJSONObject("characterFilter").getJSONArray("tags").getString(0))
            val expectedEntries = listOf(setOf("Coastal shelf", "Private atlas", "Night shelf"), setOf("Existing override"))
            for ((card, expected) in groupCards.zip(expectedEntries)) {
                val reading = group.prompt().preview(group.backup.turns, "Check the fictional coast.", replyAs = card)
                assertEquals(expected, reading.worldInfo.orEmpty().map { it.title }.toSet())
            }
            val importedRoles = storage.savedUserRoles.load()
            assertEquals(listOf(watcher, cartographer), importedRoles.roles)
            assertNull(importedRoles.defaultRole)
            assertEquals(listOf("Moon archive"), storage.savedWorldBooks.load().map { it.name })
            assertEquals(listOf(QuickPhrase("Look again", "Check the fictional blue shelf.")), tavern.state.value.savedQuickPhrases)
            val cards = storage.savedCharacters.list(emptyList<String>()) { null }.associateBy { it.name }
            assertEquals(setOf("Iona", "Arden"), cards.keys)
            val savedIona = cards.getValue("Iona")
            val savedArden = cards.getValue("Arden")
            assertEquals(expectedIonaTags, savedIona.tags)
            assertArrayEquals(taggedSoloCard, storage.savedCharacters.read(savedIona.id))
            assertEquals(listOf("Mountain"), savedArden.tags)
            assertEquals(CardFormat.Png, savedArden.format)
            val savedPortrait = ImageIO.read(storage.savedCharacters.read(savedArden.id).inputStream())
            assertEquals(portrait.getRGB(0, 0), savedPortrait.getRGB(0, 0))
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun importsAStandaloneSillyTavernPresetAndReusesANumberedCopy() = runBlocking {
        val root = temporary.newFolder().toPath()
        val store = DesktopStorage(root.resolve("target"))
        val local = GenerationPreset("Tide study", GenerationSettings(temperature = 0.3))
        store.savedGenerationPresets.save(local)
        val source = root.resolve("Tide study.JSON")
        Files.writeString(source, """{"temperature":0.75,"openai_max_tokens":320,"frequency_penalty":0,"top_p":"0.85"}""")
        val invalid = root.resolve("Prompt only.json")
        Files.writeString(invalid, """{"prompts":[{"content":"A fictional prompt"}]}""")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, store, TestConnections())
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            val first = tavern.importGenerationPreset(source)
            val expected = GenerationPreset("Tide study (2)", GenerationSettings(
                temperature = 0.75, maxOutputTokens = 320,
                advancedSampling = AdvancedSampling(topP = 0.85, frequencyPenalty = 0.0),
            ))
            assertTrue(first.added)
            assertEquals(expected, first.preset)
            assertEquals(listOf(expected, local), first.presets)
            assertEquals(first.copy(added = false), tavern.importGenerationPreset(source))
            assertTrue(runCatching { tavern.importGenerationPreset(invalid) }.exceptionOrNull() is InvalidSillyTavernGenerationPreset)
            assertEquals(first.presets, DesktopStorage(root.resolve("target")).savedGenerationPresets.load())
            assertEquals(GenerationSettings(), tavern.state.value.newChatGeneration)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun usesAUniqueNicknameForAWorldRuleAndLeavesAnAmbiguousFilterForReview() = runBlocking {
        val root = temporary.newFolder().toPath()
        val source = root.resolve("fictional-repeated-character-names.zip")
        val cardsAndWorld = mapOf(
            "characters/East file.json" to """
                {"spec":"chara_card_v3","spec_version":"3.0","data":{"name":"Iona","nickname":"Reef keeper",
                  "description":"Guards a fictional reef."}}
            """.trimIndent().encodeToByteArray(),
            "characters/West file.json" to CharacterCards.create("Iona", "Charts a fictional mountain.", ""),
            "worlds/Fictional limits.json" to """
                {"entries":{
                  "0":{"key":[],"constant":true,"content":"The fictional reef opens.","characterFilter":{"names":["East file"]}},
                  "1":{"key":[],"constant":true,"content":"The fictional mountain is closed.","characterFilter":{"names":["West file"],"isExclude":true}}
                }}
            """.trimIndent().encodeToByteArray(),
        )
        ZipOutputStream(Files.newOutputStream(source)).use { zip ->
            for ((name, data) in cardsAndWorld) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(data)
                zip.closeEntry()
            }
        }
        val prepared = requireNotNull(SillyTavernBackup.prepare(source.toFile()))
        try {
            val storage = DesktopStorage(root.resolve("target"))
            prepared.file.inputStream().use { storage.restoreLibrary(it, prepared.overview) }
            val book = storage.savedWorldBooks.load().single().open()
            assertEquals(LoreSpeakerFilter(LoreSpeakerMode.Only, names = listOf("Reef keeper")), book.entries[0].details.rules.speakerFilter)
            assertEquals(LoreSpeakerMode.Imported, book.entries[1].details.rules.speakerFilter.mode)
            assertTrue(book.limited)
        } finally {
            prepared.file.delete()
        }
    }

    @Test
    fun importsAnAccountBackupContainingOnlyGenerationPresetsWithoutChangingTheCurrentChat() = runBlocking {
        val root = temporary.newFolder().toPath()
        val archive = root.resolve("fictional-generation-backup.zip")
        val files = linkedMapOf(
            "OpenAI Settings/Measured.json" to """
                {"temperature":0.65,"openai_max_tokens":"640","top_p":"0.85","frequency_penalty":0,"presence_penalty":-0.25,
                "openai_max_context":24000,"prompts":[{"content":"Synthetic prompt marker"}],
                "custom_url":"https://example.test/fictional-route","custom_include_headers":"Synthetic header marker"}
            """.trimIndent(),
            "OpenAI Settings/Partly valid.json" to """
                {"temperature":2.1,"openai_max_tokens":16.5,"top_p":0,"frequency_penalty":[],"presence_penalty":"NaN"}
            """.trimIndent(),
            "OpenAI Settings/Unsupported.json" to """{"top_k":40,"openai_max_tokens":2147483648}""",
            "OpenAI Settings/Broken.json" to """{"temperature":0.5} trailing text""",
            "TextGen Settings/Other format.json" to """{"temperature":0.3}""",
        )
        ZipOutputStream(Files.newOutputStream(archive)).use { zip ->
            for ((name, data) in files) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(data.encodeToByteArray())
                zip.closeEntry()
            }
        }

        val base = GenerationSettings(temperature = 0.2)
        val local = GenerationPreset("measured", base)
        val imported = GenerationPreset("Measured (2)", GenerationSettings(
            temperature = 0.65, maxOutputTokens = 640,
            advancedSampling = AdvancedSampling(topP = 0.85, frequencyPenalty = 0.0, presencePenalty = -0.25),
        ))
        val partial = GenerationPreset("Partly valid", GenerationSettings(advancedSampling = AdvancedSampling(topP = 0.0)))
        val storage = DesktopStorage(root.resolve("target"))
        val existing = storage.create(ChatBackup(null, emptyList(), title = "Existing chat", generationSettings = base))
        storage.saveNewChatGeneration(base)
        storage.savedGenerationPresets.save(local)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, storage, TestConnections())
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            requireNotNull(tavern.open(existing.summary.id)).join()
            tavern.draft("Keep the fictional draft.")
            repeat(2) { attempt ->
                requireNotNull(tavern.importConversation(archive)).join()
                val preview = requireNotNull(tavern.state.value.libraryRestore?.migration)
                assertEquals(LibraryBackupOverview(0, 0, 0, false, generationPresetCount = 2), preview.overview)
                assertEquals(2, preview.skippedFiles)
                assertEquals(if (attempt == 0) listOf(local) else listOf(local, imported, partial), storage.savedGenerationPresets.load())
                ZipFile(preview.file).use { prepared ->
                    assertEquals(setOf("library.json", "generation-presets.json"), prepared.entries().asSequence().map { it.name }.toSet())
                    val saved = prepared.getInputStream(prepared.getEntry("generation-presets.json")).use { it.readBytes() }
                    val contents = saved.decodeToString()
                    assertFalse(contents.contains("Synthetic prompt marker"))
                    assertFalse(contents.contains("Synthetic header marker"))
                    assertFalse(contents.contains("fictional-route"))
                }
                requireNotNull(tavern.confirmLibraryRestore()).join()
                assertEquals(listOf(local, imported, partial), tavern.loadGenerationPresets())
                assertEquals(listOf(existing.summary), storage.list())
                assertEquals(base, tavern.state.value.newChatGeneration)
                assertEquals(base, tavern.state.value.active?.backup?.generationSettings)
                assertEquals("Keep the fictional draft.", tavern.state.value.draft)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun importsChatPicturesFromTheSelectedSillyTavernAccountBackup() = runBlocking {
        val root = temporary.newFolder().toPath()
        val archive = root.resolve("fictional-picture-backup.zip")
        fun picture(color: Int): ByteArray {
            val pixels = BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB)
            pixels.setRGB(3, 5, color)
            return ByteArrayOutputStream().also { check(ImageIO.write(pixels, "png", it)) }.toByteArray()
        }
        val selected = picture(0xff388aea.toInt())
        val legacy = picture(0xffae4aae.toInt())
        val otherPictures = listOf(0xff549f65, 0xffe6b44b, 0xff994e43, 0xff3e3657).map { picture(it.toInt()) }
        val media = listOf("older.png", "Missing.png", "gold.png", "red.png", "purple.png", "Blue%20map.png", "older.png")
            .joinToString(",") { """{"type":"image","url":"/user/images/Gallery/$it"}""" }
        val files = linkedMapOf(
            "chats/Fictional archivist/Gallery.jsonl" to """
                {"chat_metadata":{}}
                {"name":"Mira","is_user":true,"mes":"The fictional blue map.","extra":{"media_index":5,"media":[$media]}}
                {"name":"Iona","is_user":false,"mes":"","extra":{"image":"/user/images/Gallery/Legacy.png"}}
                {"name":"Mira","is_user":true,"mes":"Keep this fictional text.","extra":{"media":[{"type":"image","url":"https://example.test/remote.png"},{"type":"image","url":"/user/images/%2e%2e/Unrelated.png"},{"type":"image","url":"/user/images/Gallery/Missing.png"},{"type":"image","url":"/user/images/Gallery/Broken.png"}]}}
            """.trimIndent().encodeToByteArray(),
            "group chats/Picture only.jsonl" to """
                {"chat_metadata":{}}
                {"name":"Mira","is_user":true,"mes":"","extra":{"image":"/user/images/Gallery/Blue%20map.png"}}
            """.trimIndent().encodeToByteArray(),
            "chats/Fictional archivist/Unavailable.jsonl" to """
                {"chat_metadata":{}}
                {"name":"Mira","is_user":true,"mes":"","extra":{"image":"/user/images/Gallery/Missing.png"}}
            """.trimIndent().encodeToByteArray(),
            "user/images/Gallery/Blue map.png" to selected,
            "user/images/Gallery/Legacy.png" to legacy,
            "user/images/Gallery/older.png" to otherPictures[0],
            "user/images/Gallery/gold.png" to otherPictures[1],
            "user/images/Gallery/red.png" to otherPictures[2],
            "user/images/Gallery/purple.png" to otherPictures[3],
            "user/images/Gallery/Broken.png" to "This fixture is not an image.".encodeToByteArray(),
            "user/Unrelated.png" to picture(0xff110022.toInt()),
        )
        ZipOutputStream(Files.newOutputStream(archive)).use { zip ->
            for ((name, bytes) in files) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }

        val storage = DesktopStorage(root.resolve("chats"))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, storage, TestConnections())
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            requireNotNull(tavern.importConversation(archive)).join()
            val preview = requireNotNull(tavern.state.value.libraryRestore?.migration)
            assertEquals(2, preview.overview.chatCount)
            assertEquals(6, preview.importedImages)
            assertEquals(6, preview.skippedImages)
            assertEquals(1, preview.skippedFiles)
            assertTrue(storage.list().isEmpty())
            requireNotNull(tavern.confirmLibraryRestore()).join()

            val chats = storage.list().associateBy { it.title }
            val gallery = storage.open(chats.getValue("Gallery").id).backup.turns
            val blue = encodeSelectedChatImage(selected)
            assertEquals(listOf("The fictional blue map.", "", "Keep this fictional text."), gallery.map(ChatTurn::content))
            assertEquals(listOf(blue) + otherPictures.take(3).map(::encodeSelectedChatImage), gallery.first().images)
            assertEquals("assistant", gallery[1].role)
            assertEquals(listOf(encodeSelectedChatImage(legacy)), gallery[1].images)
            assertTrue(gallery.last().images.isEmpty())
            val onlyPicture = storage.open(chats.getValue("Picture only").id).backup.turns.single()
            assertEquals("", onlyPicture.content)
            assertEquals(listOf(blue), onlyPicture.images)

            val id = chats.getValue("Gallery").id
            requireNotNull(tavern.open(id)).join()
            tavern.setMessageBookmark(1, true)
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            requireNotNull(tavern.open(id)).join()
            val bookmarked = requireNotNull(tavern.state.value.active).backup.turns[1]
            assertEquals(gallery[1].copy(bookmarked = true), bookmarked)
            tavern.setMessageBookmark(1, false)
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            assertEquals(gallery[1], storage.open(id).backup.turns[1])
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun previewsAndConfirmsAnEntireBackupThroughTheChatImportAction() = runBlocking {
        val root = temporary.newFolder().toPath()
        val source = DesktopStorage(root.resolve("source"))
        val card = """{"spec":"chara_card_v2","spec_version":"2.0","data":{"name":"Iona"}}""".encodeToByteArray()
        val turns = listOf(ChatTurn("user", "Where is the map?"), ChatTurn("assistant", "At the desk."))
        val replies = mapOf(1 to listOf("At the desk.", "In the cabinet."))
        val mapSource = source.create(ChatBackup(card, turns, replies, "Maps"), LibraryChat(5000, archived = true, pinned = true))
        source.writeReadingPosition(mapSource.summary.id, ChatReadingPosition(0, 34, turns.size))
        val freeChat = ChatBackup(null, listOf(ChatTurn("user", "Free chat fixture")), title = "Notes")
        val notesSource = source.create(freeChat, LibraryChat(9000, false))
        val notesDraft = ChatDraft(0, "A draft from the fictional notebook.")
        source.writeDraft(notesSource.summary.id, notesDraft)
        source.savedCharacters.save(card)
        val role = UserRole("Mira", "Maps the fictional archive.")
        source.savedUserRoles.save(role)
        val archive = root.resolve("renamed-backup.zip")
        source.exportLibrary(archive, draftFor = source::readDraft)
        val originalArchive = Files.readAllBytes(archive)

        val target = DesktopStorage(root.resolve("target"))
        val original = target.create(ChatBackup(null, emptyList(), title = "Existing chat"))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, target, TestConnections())
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            requireNotNull(tavern.open(original.summary.id)).join()
            tavern.draft("Keep this fictional draft.")
            requireNotNull(tavern.importConversation(archive)).join()
            assertEquals(LibraryBackupOverview(2, 1, 1, true), tavern.state.value.libraryRestore?.overview)
            assertEquals(listOf(original.summary), target.list())
            assertTrue(target.savedCharacters.ids().isEmpty())
            assertTrue(target.savedUserRoles.load().roles.isEmpty())
            tavern.dismissLibraryRestore()
            assertNull(tavern.state.value.libraryRestore)
            assertEquals("Keep this fictional draft.", tavern.state.value.draft)
            assertEquals(listOf(original.summary), target.list())

            requireNotNull(tavern.importConversation(archive)).join()
            val reviewed = requireNotNull(tavern.state.value.libraryRestore)
            val inventory = tavern.readLibraryRestoreItems(reviewed)
            assertEquals(
                mapOf(LibraryItemKind.CharacterCard to listOf("Iona"), LibraryItemKind.UserRole to listOf("Mira")),
                inventory.names,
            )
            assertEquals(inventory, tavern.state.value.libraryRestore?.itemInventory)
            assertTrue(target.savedCharacters.ids().isEmpty())
            assertTrue(target.savedUserRoles.load().roles.isEmpty())

            source.savedUserRoles.save(UserRole("Fictional stowaway", "A changed backup."))
            source.exportLibrary(archive, draftFor = source::readDraft)
            assertEquals(reviewed.overview, Files.newInputStream(archive).use(ChatLibrary::readOverview))
            requireNotNull(tavern.confirmLibraryRestore(libraryItemsOnly = true)).join()
            assertEquals(
                tr("This backup changed. Open it again to review its contents.", "备份文件已变化，请重新打开查看内容。"),
                tavern.state.value.fileNotice,
            )
            assertEquals(listOf(original.summary), target.list())
            assertTrue(target.savedCharacters.ids().isEmpty())
            assertTrue(target.savedUserRoles.load().roles.isEmpty())
            Files.write(archive, originalArchive)

            requireNotNull(tavern.importConversation(archive)).join()
            Files.newOutputStream(archive).use { ChatLibrary.write(it, listOf(LibraryChat(9000, false))) { freeChat } }
            requireNotNull(tavern.confirmLibraryRestore()).join()
            assertTrue(tavern.state.value.libraryRestoreFailed)
            assertEquals(listOf(original.summary), target.list())
            Files.write(archive, originalArchive)
            requireNotNull(tavern.confirmLibraryRestore()).join()
            val restored = withTimeout(5_000) { tavern.state.first { !it.busy && it.sessions.size == 3 } }
            assertEquals(original.summary, restored.sessions.single { it.title == "Existing chat" })
            val maps = restored.sessions.single { it.title == "Maps" }
            assertTrue(maps.isArchived)
            assertTrue(maps.isPinned)
            assertTrue(target.open(maps.id).summary.isPinned)
            assertEquals(5000L, maps.updatedAt)
            val restoredCard = target.open(maps.id).backup
            assertEquals(ChatReadingPosition(0, 0, turns.size), target.open(maps.id).validReadingPosition)
            assertNull(restoredCard.readingMessageIndex)
            assertArrayEquals(card, restoredCard.originalCard)
            assertEquals(turns, restoredCard.turns)
            assertEquals(replies, restoredCard.alternatives)
            val notes = restored.sessions.single { it.title == "Notes" }
            assertEquals(setOf(maps.id, notes.id), restored.lastMigratedChatIds)
            assertFalse(notes.isArchived)
            assertFalse(notes.isPinned)
            assertEquals(9000L, notes.updatedAt)
            assertEquals(freeChat.copy(title = null), target.open(notes.id).backup)
            assertEquals(notesDraft, target.readDraft(notes.id))
            assertTrue(notes.id in restored.draftChats)
            assertEquals("Keep this fictional draft.", restored.draft)
            assertEquals(original.summary.id, restored.active?.summary?.id)
            assertEquals("Keep this fictional draft.", restored.draft)
            assertEquals(listOf(role), restored.savedUserRoles)
            assertArrayEquals(card, target.savedCharacters.read(characterCardId(card)))
            assertNull(restored.libraryRestore)

            val reopened = DesktopTavern(scope, DesktopStorage(root.resolve("target")), TestConnections())
            val afterRestart = withTimeout(5_000) { reopened.state.first { !it.busy } }
            assertEquals(setOf(maps.id, notes.id), afterRestart.lastMigratedChatIds)
            assertNull(afterRestart.libraryRestoreNotice)

            val assets = root.resolve("roles-only.zip")
            val guest = UserRole("Rowan", "Watches the fictional gate.")
            source.savedUserRoles.save(guest)
            Files.newOutputStream(assets).use {
                ChatLibrary.write(it, emptyList(), userRoleLibrary = source.savedUserRoles.load()) { error("No chats") }
            }
            requireNotNull(reopened.importConversation(assets)).join()
            requireNotNull(reopened.confirmLibraryRestore()).join()
            assertEquals(setOf(maps.id, notes.id), reopened.state.value.lastMigratedChatIds)
            assertEquals(false, reopened.state.value.libraryRestoreNotice?.addsChats)
            assertTrue(guest in reopened.state.value.savedUserRoles)
            assertEquals(setOf(maps.id, notes.id), DesktopStorage(root.resolve("target")).lastMigratedChatIds())

            val later = root.resolve("maps-only.zip")
            Files.newOutputStream(later).use {
                ChatLibrary.write(it, listOf(LibraryChat(5000, archived = true))) { restoredCard.copy(title = "Maps") }
            }
            requireNotNull(reopened.importConversation(later)).join()
            requireNotNull(reopened.confirmLibraryRestore()).join()
            val latestIds = reopened.state.value.lastMigratedChatIds
            assertEquals(1, latestIds.size)
            assertFalse(maps.id in latestIds)
            assertEquals("Maps", target.open(latestIds.single()).summary.title)
            assertEquals(latestIds, DesktopStorage(root.resolve("target")).lastMigratedChatIds())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun restoresOnlySelectedChatsFromTheReviewedLibraryZip() = runBlocking<Unit> {
        val root = temporary.newFolder().toPath()
        val archive = root.resolve("fictional-library.zip")
        val card = CharacterCards.create("Iona", "Keeps fictional maps.", "")
        val draft = ChatDraft(0, "An unsent fictional line.")
        val main = ChatBackup(null, listOf(ChatTurn("user", "The fictional atlas.")), title = "Atlas")
        val branch = ChatBackup(
            card, listOf(ChatTurn("user", "The blue fictional atlas.")), title = "Blue atlas", draft = draft,
        )
        val skipped = ChatBackup(null, listOf(ChatTurn("user", "A fictional guide.")), title = "Guide")
        val records = listOf(LibraryChat(100, false), LibraryChat(200, true, branchSourceIndex = 0), LibraryChat(300, false))
        suspend fun write(chats: List<ChatBackup>) {
            Files.newOutputStream(archive).use { output ->
                ChatLibrary.write(output, records, savedCardCount = 1, cardAt = { card }) { chats[it] }
            }
        }
        write(listOf(main, branch, skipped))

        val target = DesktopStorage(root.resolve("target"))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, target, TestConnections())
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            requireNotNull(tavern.importConversation(archive)).join()
            val firstPreview = requireNotNull(tavern.state.value.libraryRestore)
            val choices = tavern.readLibraryRestoreChats(firstPreview)
            assertEquals(listOf("Atlas", "Blue atlas", "Guide"), choices.chats.map { it.preview.title })
            val wanted = choices.chats.filter { it.preview.title != "Guide" }.mapTo(mutableSetOf()) { it.position }
            val oldSelection = LibraryRestoreSelection(firstPreview.selectionSourceId, wanted, choices.sourceHash)
            val guideChoice = choices.chats.single { it.preview.title == "Guide" }
            val branchChoice = choices.chats.single { it.preview.title == "Blue atlas" }
            assertEquals(branch.turns.single().content, tavern.readLibraryRestoreChatPreview(firstPreview, branchChoice).single().excerpt)
            assertTrue(target.list().isEmpty())

            // The index and selected entries still match. Even a change after the last selected entry rejects this restore.
            val newGuide = skipped.copy(turns = List(24) { index ->
                ChatTurn("assistant", "Fictional waypoint ${index + 1}.", speakerName = "Fictional guide")
            })
            write(listOf(main, branch, newGuide))
            val changed = runCatching { tavern.readLibraryRestoreChatPreview(firstPreview, guideChoice) }
            assertTrue(changed.exceptionOrNull() is LibraryRestoreSourceChanged)
            requireNotNull(tavern.confirmLibraryRestore(oldSelection)).join()
            assertNull(tavern.state.value.libraryRestore)
            assertEquals(tr("This backup changed. Open it again to choose chats.", "备份文件已变化，请重新打开并选择会话。"), tavern.state.value.fileNotice)
            assertTrue(target.list().isEmpty())
            assertTrue(target.lastMigratedChatIds().isEmpty())

            requireNotNull(tavern.importConversation(archive)).join()
            val refreshed = requireNotNull(tavern.state.value.libraryRestore)
            val refreshedChoices = tavern.readLibraryRestoreChats(refreshed)
            val refreshedGuide = refreshedChoices.chats.single { it.preview.title == "Guide" }
            val recentGuide = tavern.readLibraryRestoreChatPreview(refreshed, refreshedGuide)
            assertEquals(newGuide.turns.takeLast(20).map { it.content }, recentGuide.map { it.excerpt })
            assertTrue(recentGuide.all { it.speaker == "Fictional guide" })
            assertNull(tavern.confirmLibraryRestore(oldSelection))
            val selection = LibraryRestoreSelection(refreshed.selectionSourceId, wanted, refreshedChoices.sourceHash)
            requireNotNull(tavern.confirmLibraryRestore(selection)).join()
            val restored = target.list().associateBy { it.title }
            assertEquals(setOf("Atlas", "Blue atlas"), restored.keys)
            val restoredBranch = restored.getValue("Blue atlas")
            assertTrue(restoredBranch.isArchived)
            assertEquals(restored.getValue("Atlas").id, restoredBranch.branchSourceId)
            assertArrayEquals(card, target.open(restoredBranch.id).backup.originalCard)
            assertEquals(draft, target.readDraft(restoredBranch.id))
            assertTrue(target.savedCharacters.ids().isEmpty())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun findsTheNewestMessageInEachVisibleChatAndOpensTheMatch() = runBlocking {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val active = store.create(ChatBackup(null, listOf(
            ChatTurn("user", "Un café near the Atlas.", bookmarked = true),
            ChatTurn("assistant", "The moon atlas is open."),
            ChatTurn("user", "Meet at the CAFÉ after dusk."),
            ChatTurn("assistant", "The gate is closed."),
        ), alternatives = mapOf(3 to listOf("Hide at the café.", "The gate is closed.")), title = "Map notes"))
        val archived = store.create(ChatBackup(null, listOf(ChatTurn("user", "The café in the archive.")), title = "Archive"))
        store.setPinned(archived.summary, true)
        store.setArchived(archived.summary, true)
        val other = store.create(ChatBackup(null, listOf(ChatTurn("user", "There is a library.")), title = "Other chat"))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, store, TestConnections())
            val state = withTimeout(5_000) { tavern.state.first { !it.busy } }
            fun candidates(archivedOnly: Boolean, searching: Boolean) =
                conversationSearchCandidates(
                    state.sessions, archivedOnly, searching, SessionSummary::isArchived, SessionSummary::isPinned,
                ).map { it.id }

            assertEquals(setOf(active.summary.id, other.summary.id), candidates(false, false).toSet())
            val mixed = candidates(false, true)
            assertEquals(archived.summary.id, mixed.last())
            val matches = tavern.findConversationMessages(mixed, "café")
            assertEquals(setOf(active.summary.id, archived.summary.id), matches.keys)
            val match = requireNotNull(matches[active.summary.id])
            assertEquals(2, match.messageIndex)
            assertEquals("CAFÉ", match.matchedText)

            val allMatches = tavern.findConversationMessageMatches(active.summary.id, "café")
            assertEquals(listOf(2, 0), allMatches.map { it.match.messageIndex })
            assertEquals(listOf("CAFÉ", "café"), allMatches.map { it.match.matchedText })
            assertTrue(allMatches.all { it.role == "user" })
            val bookmarked = tavern.findConversationMessages(mixed, "café", bookmarkedOnly = true)
            assertEquals(setOf(active.summary.id), bookmarked.keys)
            assertEquals(0, bookmarked.getValue(active.summary.id).messageIndex)
            val browse = tavern.findConversationMessages(mixed, "", bookmarkedOnly = true)
            assertEquals(setOf(active.summary.id), browse.keys)
            assertEquals("Un café near the Atlas.", browse.getValue(active.summary.id).before)
            assertEquals("", browse.getValue(active.summary.id).matchedText)
            assertEquals(listOf(0), tavern.findConversationMessageMatches(active.summary.id, "", bookmarkedOnly = true)
                .map { it.match.messageIndex })
            assertTrue(tavern.findConversationMessages(mixed, "").isEmpty())
            assertEquals(listOf(0), tavern.findConversationMessageMatches(active.summary.id, "café", bookmarkedOnly = true)
                .map { it.match.messageIndex })
            requireNotNull(tavern.open(active.summary.id, 0, "café", bookmarkedOnly = true)).join()
            assertEquals(true, tavern.state.value.active?.openingMessage?.bookmarkedOnly)
            val older = allMatches.last().match
            requireNotNull(tavern.open(active.summary.id, older.messageIndex, "café")).join()
            val olderOpening = requireNotNull(tavern.state.value.active?.openingMessage)
            assertEquals(0, olderOpening.key)
            assertEquals("café", olderOpening.searchTerm)
            assertTrue(olderOpening.temporary)
            val archiveScope = candidates(true, true)
            assertEquals(listOf(archived.summary.id), archiveScope)
            val archivedMatch = tavern.findConversationMessages(archiveScope, "café").getValue(archived.summary.id)
            requireNotNull(tavern.open(archived.summary.id, archivedMatch.messageIndex)).join()
            assertEquals(true, tavern.state.value.active?.summary?.isArchived)
            assertEquals(0, tavern.state.value.active?.openingMessage?.key)
            assertTrue(tavern.findConversationMessages(listOf(other.summary.id), "café").isEmpty())

            tavern.open(active.summary.id, match.messageIndex)?.join()
            val firstOpening = requireNotNull(tavern.state.value.active?.openingMessage)
            assertEquals(2, firstOpening.key)
            assertTrue(firstOpening.temporary)
            requireNotNull(tavern.open(active.summary.id, match.messageIndex, "café")).join()
            val nextOpening = requireNotNull(tavern.state.value.active?.openingMessage)
            tavern.clearOpeningMessage(active.summary.id, firstOpening)
            assertSame(nextOpening, tavern.state.value.active?.openingMessage)
            tavern.clearOpeningMessage(active.summary.id, nextOpening)
            assertNull(tavern.state.value.active?.openingMessage)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun backsUpSavedCardsWithoutChatsAndRestoresThemWithoutDuplicatingExistingCards() = runBlocking<Unit> {
        val root = temporary.newFolder().toPath()
        val source = DesktopStorage(root.resolve("source"))
        val card = CharacterCards.create("Iona", "Draws a fictional garden.", "")
        val otherCard = CharacterCards.create("Arden", "Keeps imaginary maps.", "")
        source.savedCharacters.save(card)
        source.savedCharacters.save(otherCard)
        source.savedCharacters.setFavorite(characterCardId(card), true)
        source.savedCharacters.setFavorite(characterCardId(otherCard), true)
        assertTrue(source.list().isEmpty())
        val archive = root.resolve("cards-only.zip")
        source.exportLibrary(archive)

        val targetRoot = root.resolve("target")
        val target = DesktopStorage(targetRoot)
        target.savedCharacters.save(card)
        val existing = target.create(ChatBackup(null, emptyList(), title = "Existing chat"))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, target, TestConnections())
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            requireNotNull(tavern.importConversation(archive)).join()
            assertEquals(LibraryBackupOverview(0, 0, 2, false), tavern.state.value.libraryRestore?.overview)
            requireNotNull(tavern.confirmLibraryRestore()).join()
            assertEquals(listOf(existing.summary), tavern.state.value.sessions)
            assertTrue(tavern.state.value.hasSavedCharacters)
            assertNull(tavern.state.value.active)
            val reopened = DesktopStorage(targetRoot)
            assertEquals(2, reopened.savedCharacters.ids().size)
            assertArrayEquals(otherCard, reopened.savedCharacters.read(characterCardId(otherCard)))
            assertArrayEquals(card, reopened.savedCharacters.read(characterCardId(card)))
            assertEquals(listOf("Arden", "Iona"), tavern.listCharacters().map { it.name })
            assertEquals(listOf(true, false), tavern.listCharacters().map { it.favorite })
            val folderCount = Files.list(targetRoot).use { it.count() }
            Files.newInputStream(archive).use { reopened.restoreLibrary(it) }
            assertEquals(folderCount, Files.list(targetRoot).use { it.count() })

            val savedRole = UserRole("Mira", "Draws imaginary maps.")
            reopened.savedUserRoles.save(savedRole)
            val merged = root.resolve("merged.zip")
            reopened.exportLibrary(merged)
            val restored = DesktopStorage(root.resolve("restored"))
            Files.newInputStream(merged).use { restored.restoreLibrary(it) }
            assertEquals(listOf("Existing chat"), restored.list().map { it.title })
            assertEquals(reopened.savedCharacters.ids().toSet(), restored.savedCharacters.ids().toSet())
            assertEquals(listOf(savedRole), restored.savedUserRoles.load().roles)
            val favoriteId = characterCardId(otherCard)
            assertTrue(restored.savedCharacters.isFavorite(favoriteId))
            assertFalse(restored.savedCharacters.isFavorite(characterCardId(card)))
            val cardEditor = restored.savedCharacters.readForEditing(favoriteId)
            restored.savedCharacters.edit(favoriteId, cardEditor.contentId, CharacterDetails(
                "Arden North", "Keeps imaginary maps.", "",
            ), null)
            assertTrue(restored.savedCharacters.isFavorite(favoriteId))
            requireNotNull(tavern.setLibraryCharacterFavorite(favoriteId, false)).join()
            assertFalse(reopened.savedCharacters.isFavorite(favoriteId))
            restored.savedCharacters.remove(favoriteId)
            assertEquals(listOf(characterCardId(card)), restored.savedCharacters.ids())
            restored.savedCharacters.save(otherCard)
            assertFalse(restored.savedCharacters.isFavorite(favoriteId))
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun backsUpRolesWithoutChatsAndMergesThemWithLocalRoles() = runBlocking {
        val root = temporary.newFolder().toPath()
        val source = DesktopStorage(root.resolve("source"))
        val shared = UserRole("Mira", "Draws imaginary maps.")
        val imported = UserRole("Mira", "Sketches imaginary birds.")
        val local = UserRole("Rowan", "Collects fictional star charts.")
        source.savedUserRoles.save(imported)
        source.savedUserRoles.save(shared)
        source.savedUserRoles.setDefault(imported)
        val archive = root.resolve("roles-only.zip")
        source.exportLibrary(archive)
        assertEquals(LibraryBackupOverview(0, 0, 0, true), Files.newInputStream(archive).use(ChatLibrary::readOverview))

        val targetRoot = root.resolve("target")
        val target = DesktopStorage(targetRoot)
        target.savedUserRoles.save(local)
        target.savedUserRoles.save(shared)
        target.savedUserRoles.setDefault(local)
        // Restore twice before loading, as if an app quit right after publication.
        repeat(2) { Files.newInputStream(archive).use { target.restoreLibrary(it) } }

        val reopened = DesktopStorage(targetRoot)
        val restored = reopened.savedUserRoles.load()
        assertEquals(listOf(shared, local, imported), restored.roles)
        assertEquals(local, restored.defaultRole)
        val emptyTarget = DesktopStorage(root.resolve("empty-target"))
        Files.newInputStream(archive).use { emptyTarget.restoreLibrary(it) }
        assertEquals(imported, emptyTarget.savedUserRoles.load().defaultRole)
        emptyTarget.savedUserRoles.setDefault(null)
        assertNull(emptyTarget.savedUserRoles.load().defaultRole)
        assertEquals(listOf(shared, imported), emptyTarget.savedUserRoles.load().roles)
        assertTrue(reopened.savedCharacters.ids().isEmpty())
        assertTrue(reopened.list().isEmpty())
        reopened.savedUserRoles.remove(imported)
        assertEquals(listOf(shared, local), DesktopStorage(targetRoot).savedUserRoles.load().roles)
    }

    @Test
    fun restoresPresetOnlyBackupsAndPreservesBothValuesOnNameConflict() = runBlocking<Unit> {
        val root = temporary.newFolder().toPath()
        val source = DesktopStorage(root.resolve("source"))
        val target = DesktopStorage(root.resolve("target"))
        val name = "L".repeat(78) + "🗺️".take(2)
        val local = GenerationPreset(name.lowercase(), GenerationSettings(maxOutputTokens = 250))
        val imported = GenerationPreset(name, GenerationSettings(maxOutputTokens = 600))
        val reserved = GenerationPreset(name.take(76) + " (2)", GenerationSettings(maxOutputTokens = 1000))
        source.savedGenerationPresets.save(reserved)
        source.savedGenerationPresets.save(imported)
        target.savedGenerationPresets.save(local)
        val archive = root.resolve("presets-only.zip")
        source.exportLibrary(archive)
        val overview = Files.newInputStream(archive).use(ChatLibrary::readOverview)
        assertEquals(LibraryBackupOverview(0, 0, 0, false, 2), overview)

        // Restore twice before loading the published preset snapshot into the main file.
        repeat(2) { Files.newInputStream(archive).use { target.restoreLibrary(it, overview) } }
        val reopened = DesktopStorage(root.resolve("target"))
        val copied = imported.copy(name = name.take(76) + " (3)")
        assertEquals(listOf(local, copied, reserved), reopened.savedGenerationPresets.load())
        assertTrue(reopened.list().isEmpty())

        reopened.savedGenerationPresets.remove(reserved)
        Files.newInputStream(archive).use { reopened.restoreLibrary(it, overview) }
        assertEquals(listOf(local, copied, reserved), reopened.savedGenerationPresets.load())
        reopened.savedGenerationPresets.remove(copied)
        assertEquals(listOf(local, reserved), DesktopStorage(root.resolve("target")).savedGenerationPresets.load())

        val role = UserRole("Fictional curator", "Collects imaginary records.")
        source.savedUserRoles.save(role)
        source.create(ChatBackup(null, emptyList(), title = "Fictional scene"))
        source.savedCharacters.save(CharacterCards.create("Fictional visitor", "Reads imaginary maps.", ""))
        val mixed = root.resolve("mixed-backup.zip")
        source.exportLibrary(mixed)
        val restored = DesktopStorage(root.resolve("fresh"))
        val mixedOverview = Files.newInputStream(mixed).use(ChatLibrary::readOverview)
        assertEquals(LibraryBackupOverview(1, 0, 1, true, 2), mixedOverview)
        Files.newInputStream(mixed).use { restored.restoreLibrary(it, mixedOverview) }
        assertEquals(listOf(imported, reserved), restored.savedGenerationPresets.load())
        assertEquals(listOf(role), restored.savedUserRoles.load().roles)
        assertEquals(1, restored.savedCharacters.ids().size)
        assertEquals("Fictional scene", restored.list().single().title)
    }

    @Test
    fun savesAppliesAndRestoresIndependentWorldBookCopies() = runBlocking<Unit> {
        val root = temporary.newFolder().toPath()
        val source = DesktopStorage(root.resolve("source"))
        val target = DesktopStorage(root.resolve("target"))
        val sourceEntry = WorldInfoEntryDetails("Quay", listOf("quay"), "A lantern marks the fictional quay.", true, false)
        val localEntry = WorldInfoEntryDetails("Tower", listOf("tower"), "The imaginary tower has a clock.", true, false)
        val sourceWorld = WorldInfo.create("Quayside").withEntry(null, sourceEntry)
            .withSettings(WorldInfoSettings(2, recursive = true))
        val localWorld = WorldInfo.create("Towerside").withEntry(null, localEntry)
        source.savedWorldBooks.save("City atlas", sourceWorld)
        target.savedWorldBooks.save("CITY ATLAS", localWorld)

        val archive = root.resolve("books-only.zip")
        source.exportLibrary(archive)
        val overview = Files.newInputStream(archive).use(ChatLibrary::readOverview)
        assertEquals(LibraryBackupOverview(0, 0, 0, false, savedWorldBookCount = 1), overview)
        repeat(2) { Files.newInputStream(archive).use { target.restoreLibrary(it, overview) } }
        val books = target.savedWorldBooks.load()
        assertEquals(listOf("CITY ATLAS", "City atlas (2)"), books.map { it.name })
        assertArrayEquals(sourceWorld.original, books.last().open().original)
        assertEquals(sourceWorld.settings, books.last().open().settings)

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val original = target.create(ChatBackup(null, emptyList(), title = "Fictional chat", worldInfo = localWorld))
            val tavern = DesktopTavern(scope, target, TestConnections())
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            requireNotNull(tavern.open(original.summary.id)).join()
            tavern.draft("Keep this fictional draft.")

            val merged = CompletableDeferred<Unit>()
            tavern.applyWorldBook(books.last(), true) { merged.complete(Unit) }
            withTimeout(5_000) { merged.await(); tavern.state.first { !it.busy } }
            val updated = requireNotNull(target.open(original.summary.id).backup.worldInfo)
            assertEquals(localWorld.name, updated.name)
            assertEquals(localWorld.settings, updated.settings)
            assertEquals(setOf(sourceEntry.title, localEntry.title), updated.entries.map { it.details.title }.toSet())
            assertEquals("Keep this fictional draft.", tavern.state.value.draft)

            val selected = root.resolve("selected.zip")
            target.exportLibrary(selected, setOf(original.summary.id))
            assertEquals(LibraryBackupOverview(1, 0, 0, false), Files.newInputStream(selected).use(ChatLibrary::readOverview))
            Files.newInputStream(selected).use { source.restoreLibrary(it) }
            assertEquals(updated.entries, source.open(source.list().single().id).backup.worldInfo?.entries)

            val saved = CompletableDeferred<Unit>()
            tavern.saveWorldBook(books.last().name, books.last()) { saved.complete(Unit) }
            withTimeout(5_000) { saved.await(); tavern.state.first { !it.busy } }
            val revised = target.savedWorldBooks.load().first()
            assertEquals(books.last().name, revised.name)
            assertArrayEquals(updated.original, revised.open().original)
            target.savedWorldBooks.remove(revised)
            assertEquals(listOf("CITY ATLAS"), DesktopStorage(root.resolve("target")).savedWorldBooks.load().map { it.name })
            assertArrayEquals(updated.original, target.open(original.summary.id).backup.worldInfo?.original)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun editsSavedWorldBookWithoutChangingExistingChatCopiesOrItsDefaultFlag() = runBlocking {
        val storage = DesktopStorage(temporary.newFolder().toPath())
        val entry = WorldInfoEntryDetails("Harbor signal", listOf("bell"), "A fictional bell rings.", true, false)
        val before = WorldInfo.create("Fictional harbor").withEntry(null, entry)
        val saved = storage.savedWorldBooks.setDefault(storage.savedWorldBooks.save(before.name, before).single()).single()
        val chat = storage.create(ChatBackup(null, emptyList(), worldInfo = before))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, storage, TestConnections())
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            requireNotNull(tavern.open(chat.summary.id)).join()
            val updated = CompletableDeferred<SavedWorldBook>()
            requireNotNull(tavern.editSavedWorldBook(saved, { world ->
                world.withEntry(world.entries.single().id, entry.copy(keywords = listOf("lantern")))
                    .withSettings(WorldInfoSettings(3, recursive = true))
            }) { books -> updated.complete(books.single()) }).join()
            val revised = withTimeout(5_000) { updated.await() }
            assertTrue(revised.defaultForNewChats)
            assertEquals(revised, tavern.state.value.defaultWorldBook)
            assertEquals(listOf("bell"), tavern.state.value.active?.backup?.worldInfo?.entries?.single()?.details?.keywords)
            assertArrayEquals(before.original, storage.open(chat.summary.id).backup.worldInfo?.original)

            var staleEditSaved = false
            requireNotNull(tavern.editSavedWorldBook(saved, { it.withoutEntry(it.entries.single().id) }) {
                staleEditSaved = true
            }).join()
            assertFalse(staleEditSaved)
            assertEquals(revised, storage.savedWorldBooks.load().single())

            requireNotNull(tavern.newChat()).join()
            val next = requireNotNull(tavern.state.value.active?.backup?.worldInfo)
            assertEquals(listOf("lantern"), next.entries.single().details.keywords)
            assertEquals(WorldInfoSettings(3, recursive = true), next.settings)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun freeCharacterAndGroupOpeningsCanOverrideTheDefaultWorldBook() = runBlocking<Unit> {
        val storage = DesktopStorage(temporary.newFolder().toPath())
        val world = WorldInfo.create("Fictional atlas").withEntry(null, WorldInfoEntryDetails(
            "Ferry", listOf("ferry"), "A fictional ferry follows the moon.", true, false,
        ))
        val older = storage.create(ChatBackup(null, emptyList(), title = "Earlier chat"))
        storage.savedWorldBooks.save("Atlas", world)
        storage.savedCharacters.save(CharacterCards.create("Ari", "Draws fictional maps.", "Hello."))
        storage.savedCharacters.save(CharacterCards.create("Neri", "Keeps fictional maps.", "Welcome."))

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val default = requireNotNull(ModelConnection.parse("https://fixture.example/v1", "fixture-default", "synthetic-key"))
            val alternate = requireNotNull(ModelConnection.parse("https://fixture.example/v1", "fixture-chat", "synthetic-key"))
            val connections = TestConnections(default).apply { save(alternate, makeDefault = false) }
            val tavern = DesktopTavern(scope, storage, connections)
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            val book = tavern.loadSavedWorldBooks().single()
            requireNotNull(tavern.setDefaultWorldBook(book) {}).join()
            assertTrue(tavern.state.value.defaultWorldBook?.defaultForNewChats == true)

            requireNotNull(tavern.newChat()).join()
            val free = requireNotNull(tavern.state.value.active)
            assertArrayEquals(world.original, free.backup.worldInfo?.original)
            val preview = tavern.requestPreview(tavern.state.value.copy(draft = "ferry"), ChatPreviewAction.Send)
            assertEquals("Ferry", preview.worldInfo?.single()?.title)
            assertNull(storage.open(older.summary.id).backup.worldInfo)

            val tower = WorldInfo.create("Fictional tower").withEntry(null, WorldInfoEntryDetails(
                "Tower bell", listOf("tower"), "The fictional tower bell is silver.", true, false,
            ))
            val selected = storage.savedWorldBooks.save("Tower", tower).single { it.name == "Tower" }
            requireNotNull(tavern.newChat(selected)).join()
            val fromBook = requireNotNull(tavern.state.value.active)
            assertTrue(fromBook.backup.turns.isEmpty())
            val selectedPreview = tavern.requestPreview(tavern.state.value.copy(draft = "tower ferry"), ChatPreviewAction.Send)
            assertEquals("Tower bell", selectedPreview.worldInfo?.single()?.title)
            assertEquals("Atlas", tavern.state.value.defaultWorldBook?.name)
            assertArrayEquals(tower.original, storage.open(fromBook.summary.id).backup.worldInfo?.original)

            val preset = GenerationPreset("Fictional settings", GenerationSettings(temperature = 0.4, maxOutputTokens = 420))
            storage.savedGenerationPresets.save(preset)
            val settings = OpeningChatSettings(
                alternate.storageKey, preset.settings,
                listOf(OpeningWorldBook.Saved(selected), OpeningWorldBook.Saved(book)), preset.name,
            )
            tavern.chooseFreeOpeningSettings(settings)
            val beforeTrial = storage.list().size
            val trial = tavern.freeOpeningWorldBookTrial(tavern.state.value, settings, "tower ferry")
            assertEquals(setOf("Tower bell", "Ferry"), trial.entries.filter { it.activation != null }.map { it.title }.toSet())
            assertEquals(beforeTrial, storage.list().size)
            requireNotNull(tavern.newChat(settings = tavern.state.value.freeOpeningSettings)).join()
            val configured = requireNotNull(tavern.state.value.active)
            assertTrue(configured.backup.turns.isEmpty())
            assertNull(configured.backup.originalCard)
            assertEquals(alternate.storageKey, storage.open(configured.summary.id).modelOverride)
            assertEquals(preset.settings, configured.backup.generationSettings)
            assertEquals(default.id, tavern.state.value.profiles.active?.id)
            assertEquals(alternate.id, tavern.state.value.connection?.id)
            val configuredPreview = tavern.requestPreview(tavern.state.value.copy(draft = "tower ferry"), ChatPreviewAction.Send)
            assertEquals(setOf("Tower bell", "Ferry"), configuredPreview.worldInfo.orEmpty().map { it.title }.toSet())
            requireNotNull(tavern.newChat(settings = settings.copy(books = emptyList()))).join()
            assertNull(tavern.state.value.active?.backup?.worldInfo)
            assertEquals("Atlas", tavern.state.value.defaultWorldBook?.name)
            requireNotNull(tavern.newChat()).join()
            assertEquals(default.id, tavern.state.value.connection?.id)
            assertArrayEquals(world.original, tavern.state.value.active?.backup?.worldInfo?.original)
            assertEquals(GenerationSettings(), tavern.state.value.active?.backup?.generationSettings)

            val roster = tavern.listCharacters()
            val character = roster.first()
            requireNotNull(tavern.newChatWithCharacter(character, showSetup = true)).join()
            val oldChat = tavern.state.value.active?.summary?.id
            tavern.confirmCard(null)
            val withCard = withTimeout(5_000) {
                requireNotNull(tavern.state.first { !it.busy && it.active?.summary?.id != oldChat }.active)
            }
            assertArrayEquals(world.original, withCard.backup.worldInfo?.original)

            requireNotNull(tavern.newChatWithCharacter(character, showSetup = true)).join()
            tavern.chooseOpeningSettings(OpeningChatSettings(null, GenerationSettings(), emptyList()))
            tavern.confirmCard(null)
            val withoutBook = withTimeout(5_000) {
                requireNotNull(tavern.state.first { !it.busy && it.active?.summary?.id != withCard.summary.id }.active)
            }
            assertNull(withoutBook.backup.worldInfo)
            requireNotNull(tavern.startFreshWithSettings()).join()
            assertNull(tavern.state.value.active?.backup?.worldInfo)

            requireNotNull(tavern.startGroupChat(roster)).join()
            assertArrayEquals(world.original, tavern.state.value.active?.backup?.worldInfo?.original)
            val withoutWorldBooks = OpeningChatSettings(null, GenerationSettings(), emptyList())
            requireNotNull(tavern.startGroupChat(roster, settings = withoutWorldBooks)).join()
            assertNull(tavern.state.value.active?.backup?.worldInfo)
            assertTrue(tavern.state.value.defaultWorldBook?.defaultForNewChats == true)
            requireNotNull(tavern.setDefaultWorldBook(null) {}).join()
            requireNotNull(tavern.newChat()).join()
            assertNull(tavern.state.value.active?.backup?.worldInfo)
            assertArrayEquals(world.original, storage.open(free.summary.id).backup.worldInfo?.original)
            assertTrue(storage.savedWorldBooks.load().none { it.defaultForNewChats })
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun restoresTheDefaultWorldBookThroughConflictsWithoutOverwritingALocalChoice() = runBlocking<Unit> {
        val root = temporary.newFolder().toPath()
        val source = DesktopStorage(root.resolve("source"))
        val target = DesktopStorage(root.resolve("target"))
        val incoming = WorldInfo.create("Fictional atlas").withSettings(WorldInfoSettings(2, recursive = true, tokenBudget = 32))
        val local = WorldInfo.create("Local atlas")
        source.savedWorldBooks.setDefault(source.savedWorldBooks.save("Atlas", incoming).single())
        target.savedWorldBooks.setDefault(target.savedWorldBooks.save("ATLAS", local).single())

        val archive = root.resolve("default-world-book.zip")
        source.exportLibrary(archive)
        suspend fun restore() {
            Files.newInputStream(archive).use { target.restoreLibrary(it) }
        }

        restore()
        assertEquals("ATLAS", target.savedWorldBooks.load().single { it.defaultForNewChats }.name)
        target.savedWorldBooks.setDefault(null)
        repeat(2) { restore() }
        val books = DesktopStorage(root.resolve("target")).savedWorldBooks.load()
        assertEquals(listOf("ATLAS", "Atlas (2)"), books.map { it.name })
        val default = books.single { it.defaultForNewChats }
        assertEquals("Atlas (2)", default.name)
        assertEquals(incoming.settings, default.open().settings)

        val revised = target.savedWorldBooks.save(default.name, local, replacing = default).first()
        assertTrue(revised.defaultForNewChats)
        assertTrue(target.savedWorldBooks.remove(revised).none { it.defaultForNewChats })
    }

    @Test
    fun importsStandaloneWorldBooksWithoutReplacingTheDefaultOrDuplicatingANumberedCopy() = runBlocking<Unit> {
        val directory = temporary.newFolder().toPath()
        val books = DesktopStorage(directory).savedWorldBooks
        val original = WorldInfo.create("Fictional coast")
        val default = books.save("ATLAS", original).single()
        books.setDefault(default)

        val fixture = """{
            "entries":{"0":{"key":["beacon"],"comment":"Fictional beacon","content":"A fictional beacon on the hill."}}
        }""".trimIndent().encodeToByteArray()
        val other = WorldInfo.create("Fictional harbor").original
        val files = listOf(
            "Atlas.json" to fixture,
            "Invalid.json" to "{}".encodeToByteArray(),
            "Oversized.json" to ByteArray(WorldInfo.MAX_FILE_BYTES + 1),
            "Harbor.json" to other,
            "Atlas.json" to fixture,
        )
        val batch = books.importSillyTavern(files, { it.first }, { it.second.inputStream() })
        assertEquals(listOf("Atlas (2)", "Harbor", "Atlas (2)"), batch.imported.map { it.book.name })
        assertEquals(listOf(true, true, false), batch.imported.map { it.added })
        assertTrue(batch.imported.none { it.limited })
        assertEquals(listOf("Invalid.json", "Oversized.json"), batch.skipped.map { it.filename })
        assertTrue(batch.skipped.none { it.libraryFull })
        assertEquals("ATLAS", batch.books.single { it.defaultForNewChats }.name)
        assertArrayEquals(original.original, batch.books.single { it.defaultForNewChats }.open().original)

        val reopened = DesktopStorage(directory).savedWorldBooks
        val repeated = reopened.importSillyTavern(files, { it.first }, { it.second.inputStream() })
        assertTrue(repeated.imported.none { it.added })
        assertEquals(batch.books, repeated.books)
        assertEquals("Fictional beacon", repeated.imported.first().book.open().entries.single().details.title)
        assertEquals(batch.books, reopened.load())
    }

    @Test
    fun savesTheBooksThatFitAndReusesDuplicatesEvenWhenTheWorldBookLibraryIsFull() = runBlocking<Unit> {
        val books = DesktopStorage(temporary.newFolder().toPath()).savedWorldBooks
        val book = WorldInfo.create("Fictional chart").original
        val files = (1..129).map { "Fictional chart $it.json" } + "Fictional chart 1.json"
        val batch = books.importSillyTavern(files, { it }, { book.inputStream() })

        assertEquals(128, batch.imported.count { it.added })
        assertEquals(128, batch.books.size)
        assertEquals("Fictional chart 129.json", batch.skipped.single().filename)
        assertTrue(batch.skipped.single().libraryFull)
        assertEquals("Fictional chart 1", batch.imported.last().book.name)
        assertFalse(batch.imported.last().added)
        assertEquals(batch.books, books.load())
    }

    @Test
    fun templateOnlyLibraryRestoresAcrossDevicesAndKeepsConflictingNamesSeparate() = runBlocking {
        val root = temporary.newFolder().toPath()
        val source = DesktopStorage(root.resolve("source"))
        val target = DesktopStorage(root.resolve("target"))
        val speaker = ReplyCharacterCard.from(CharacterCards.create("Iona", "Keeps a fictional lighthouse.", ""))
        val setup = ChatBackup(
            originalCard = null,
            turns = listOf(ChatTurn("user", "A previous fictional voyage")),
            userName = "Marin",
            generationSettings = GenerationSettings(temperature = 0.7),
            additionalWorldBooks = listOf(WorldInfo.read("""{"entries":{}}""".encodeToByteArray(), "Tides")),
        ).withSavedReplyCharacter(speaker).withPreferredReplyCharacter(speaker)
        val modelRef = requireNotNull(ModelConnection.parse("https://example.org/v1", "fictional-model", "fictional-key")).storageKey
        source.openingTemplates.save("Harbor", setup, modelRef)
        val original = source.openingTemplates.list().single()
        target.openingTemplates.save("HARBOR", ChatBackup(null, emptyList(), userName = "Rin"), null)

        val archive = root.resolve("fictional-library.zip")
        source.exportLibrary(archive)
        val overview = Files.newInputStream(archive).use(ChatLibrary::readOverview)
        assertEquals(1, overview.openingTemplateCount)
        assertEquals(0, overview.chatCount)
        repeat(2) {
            val task = LibraryRestoreTask(overview)
            Files.newInputStream(archive).use { target.restoreLibrary(it, overview, task) }
            assertEquals(task.total, task.progress.value.processed)
        }

        val reopened = DesktopStorage(root.resolve("target"))
        assertEquals(listOf("HARBOR", "Harbor (2)"), reopened.openingTemplates.list().map { it.name })
        val restored = reopened.openingTemplates.read(original.id)
        assertEquals("Harbor (2)", restored.setup.title)
        assertEquals(setup.userName, restored.setup.userName)
        assertEquals(setup.generationSettings, restored.setup.generationSettings)
        assertEquals(speaker.id, restored.setup.preferredReplyCharacterId)
        assertEquals(listOf("Tides"), restored.setup.additionalWorldBooks.map(WorldInfo::name))
        assertTrue(restored.setup.turns.isEmpty())
        assertEquals(modelRef, restored.modelOverride)
        assertTrue(reopened.list().isEmpty())
        reopened.openingTemplates.remove(original.id)
        assertEquals("HARBOR", reopened.openingTemplates.list().single().name)

        val chat = source.create(ChatBackup(null, emptyList(), title = "Fictional chat"))
        source.exportLibrary(archive, setOf(chat.summary.id))
        assertEquals(0, Files.newInputStream(archive).use(ChatLibrary::readOverview).openingTemplateCount)
    }

    @Test
    fun incompleteTemplateLibraryRollsBackStagedChatsAndEarlierTemplates() = runBlocking {
        val root = temporary.newFolder().toPath()
        val source = DesktopStorage(root.resolve("source"))
        val target = DesktopStorage(root.resolve("target"))
        val setup = ChatBackup(null, emptyList(), title = "Fictional chat")
        source.create(setup, LibraryChat(1000, false, group = "Fictional group"))
        source.openingTemplates.save("East Harbor", setup, null)
        source.openingTemplates.save("West Harbor", setup, null)
        val archive = root.resolve("fictional-library.zip")
        source.exportLibrary(archive)

        val omitted = source.openingTemplates.list().last().id.toString() + ".template"
        val incomplete = ByteArrayOutputStream()
        ZipFile(archive.toFile()).use { input ->
            ZipOutputStream(incomplete).use { output ->
                input.entries().asSequence().filterNot { it.name.endsWith(omitted) }.forEach { entry ->
                    output.putNextEntry(ZipEntry(entry.name))
                    input.getInputStream(entry).use { it.copyTo(output) }
                    output.closeEntry()
                }
            }
        }
        val bytes = incomplete.toByteArray()
        val preview = ChatLibrary.readOverview(bytes.inputStream())
        assertEquals(2, preview.openingTemplateCount)
        assertTrue(runCatching { target.restoreLibrary(bytes.inputStream(), preview) }.isFailure)
        assertTrue(target.list().isEmpty())
        assertTrue(target.openingTemplates.list().isEmpty())

        Files.newInputStream(archive).use { target.restoreLibrary(it, preview) }
        assertEquals("Fictional group", target.list().single().chatGroup)
        assertEquals(2, target.openingTemplates.list().size)
    }

    @Test
    fun cancellingLibraryRestoreRollsBackAndTheSameBackupCanBeRetried() = runBlocking {
        val root = temporary.newFolder().toPath()
        val target = DesktopStorage(root)
        val existing = target.create(ChatBackup(null, emptyList(), title = "Existing fictional chat"))
        val archive = ByteArrayOutputStream()
        ChatLibrary.write(archive, List(2) { LibraryChat(0L, false) }) { position ->
            ChatBackup(null, emptyList(), title = "Fictional import " + (position + 1))
        }
        val bytes = archive.toByteArray()
        val overview = ChatLibrary.readOverview(bytes.inputStream())
        val task = LibraryRestoreTask(overview)
        val source = object : FilterInputStream(bytes.inputStream()) {
            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                if (task.progress.value.processed == 1) task.cancel()
                return super.read(buffer, offset, minOf(32, length))
            }
        }
        val failure = runCatching { target.restoreLibrary(source, overview, task) }.exceptionOrNull()
        assertTrue(failure is LibraryRestoreCancelled)
        task.markCancelled()
        assertEquals(LibraryRestorePhase.Cancelled, task.progress.value.phase)
        assertEquals(1, task.progress.value.processed)
        assertEquals(listOf(existing.summary.id), target.list().map { it.id })
        Files.list(root).use { entries ->
            assertFalse(entries.anyMatch { it.fileName.toString().startsWith(".library-restore-") })
        }

        val retry = LibraryRestoreTask(overview)
        target.restoreLibrary(bytes.inputStream(), overview, retry)
        retry.cancel()
        assertEquals(LibraryRestorePhase.Saving, retry.progress.value.phase)
        assertEquals(2, retry.progress.value.processed)
        assertEquals(
            setOf("Existing fictional chat", "Fictional import 1", "Fictional import 2"),
            target.list().map { it.title }.toSet(),
        )
    }

    @Test
    fun presetCountMismatchRollsBackTheWholeLibraryImport() = runBlocking<Unit> {
        val root = temporary.newFolder().toPath()
        val archive = ByteArrayOutputStream()
        val chat = ByteArrayOutputStream().also {
            ChatBackups.write(it, ChatBackup(null, emptyList(), title = "Fictional staged chat"))
        }
        ZipOutputStream(archive).use { zip ->
            val index = """{"format":"nicecard-library","version":4,"chats":[{"updatedAt":0,"archived":false}],"generationPresets":2}"""
            val presets = """{"version":1,"presets":[{"name":"Fictional preset","settings":{"temperature":0.4}}]}"""
            for ((name, bytes) in listOf(
                "library.json" to index.encodeToByteArray(),
                "chats/1.zip" to chat.toByteArray(),
                "generation-presets.json" to presets.encodeToByteArray(),
            )) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        val target = DesktopStorage(root)
        val local = GenerationPreset("Local fictional preset", GenerationSettings(temperature = 0.7))
        target.savedGenerationPresets.save(local)
        val overview = ChatLibrary.readOverview(archive.toByteArray().inputStream())
        assertEquals(2, overview.generationPresetCount)
        assertTrue(runCatching { target.restoreLibrary(archive.toByteArray().inputStream(), overview) }.isFailure)
        assertTrue(target.list().isEmpty())
        assertEquals(listOf(local), target.savedGenerationPresets.load())
    }

    @Test
    fun invalidRolesRollBackChatsAndCardsInTheSameBackup() = runBlocking {
        val root = temporary.newFolder().toPath()
        val archive = ByteArrayOutputStream()
        val card = CharacterCards.create("Atlas", "Draws fictional maps.", "")
        val chat = ByteArrayOutputStream().also { ChatBackups.write(it, ChatBackup(null, emptyList(), title = "Chat")) }
        ZipOutputStream(archive).use { zip ->
            val index = """{"format":"nicecard-library","version":3,"chats":[{"updatedAt":1000,"archived":false}],"savedCards":1}"""
            val invalid = """{"version":1,"roles":[{"name":"","description":""}]}"""
            for ((name, bytes) in listOf(
                "library.json" to index.encodeToByteArray(),
                "chats/1.zip" to chat.toByteArray(),
                "cards/1.card" to card,
                "user-roles.json" to invalid.encodeToByteArray(),
            )) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        val target = DesktopStorage(root.resolve("target"))
        val local = UserRole("Mira", "Draws imaginary maps.")
        target.savedUserRoles.save(local)
        assertTrue(runCatching { target.restoreLibrary(archive.toByteArray().inputStream()) }.isFailure)
        assertTrue(target.list().isEmpty())
        assertTrue(target.savedCharacters.ids().isEmpty())
        assertEquals(listOf(local), target.savedUserRoles.load().roles)
    }

    @Test
    fun invalidSavedCardRollsBackTheWholeLibraryImport() = runBlocking<Unit> {
        val root = temporary.newFolder().toPath()
        val target = DesktopStorage(root)
        val existing = target.create(ChatBackup(null, emptyList(), title = "Existing chat"))
        val saved = CharacterCards.create("Iona", "Existing fictional card.", "")
        target.savedCharacters.save(saved)
        val chat = ByteArrayOutputStream().also {
            ChatBackups.write(it, ChatBackup(null, emptyList(), title = "New chat"))
        }.toByteArray()
        val newCard = CharacterCards.create("Arden", "New fictional card.", "")
        val broken = ByteArrayOutputStream()
        ZipOutputStream(broken).use { zip ->
            val index = """{"format":"nicecard-library","version":2,"chats":[{"updatedAt":1000,"archived":false}],"savedCards":2}"""
            for ((name, bytes) in listOf(
                "library.json" to index.encodeToByteArray(),
                "chats/1.zip" to chat,
                "cards/1.card" to newCard,
                "cards/2.card" to "{}".encodeToByteArray(),
            )) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        assertTrue(runCatching { target.restoreLibrary(broken.toByteArray().inputStream()) }.isFailure)
        assertEquals(listOf(existing.summary), target.list())
        assertEquals(listOf(characterCardId(saved)), target.savedCharacters.ids())
    }

    @Test
    fun missingConversationInLibraryLeavesTheTargetUnchanged() = runBlocking {
        val desktop = DesktopStorage(temporary.newFolder().toPath())
        val original = desktop.create(ChatBackup(null, emptyList(), title = "Existing chat"))
        val firstChat = ByteArrayOutputStream().also {
            ChatBackups.write(it, ChatBackup(null, emptyList(), title = "First chat"))
        }.toByteArray()
        val archive = ByteArrayOutputStream()
        ZipOutputStream(archive).use {
            it.putNextEntry(ZipEntry("library.json"))
            it.write(
                """{"format":"nicecard-library","version":1,"chats":[
                   {"updatedAt":1000,"archived":false},{"updatedAt":2000,"archived":true}]}""".encodeToByteArray(),
            )
            it.closeEntry()
            it.putNextEntry(ZipEntry("chats/1.zip"))
            it.write(firstChat)
            it.closeEntry()
        }
        assertTrue(runCatching { desktop.restoreLibrary(archive.toByteArray().inputStream()) }.isFailure)
        assertEquals(listOf(original.summary), desktop.list())
    }

    @Test
    fun restoreStreamRegenerateEditAndReopen() = runBlocking {
        val root = temporary.newFolder().toPath()
        val source = root.resolve("android-backup.zip")
        val card = """
            {"spec":"chara_card_v3","spec_version":"3.0","data":{"name":"Iona","nickname":"Keeper",
            "description":"A fictional archive keeper.",
            "first_mes":"Welcome to the archive.",
            "character_book":{"recursive_scanning":true,"entries":[
            {"keys":["lantern"],"content":"A silver lantern lights the landing.","enabled":true,
             "use_regex":false,"insertion_order":1,"extensions":{"match_whole_words":true}},
            {"keys":["landing"],"content":"The landing leads to the midnight gallery.","enabled":true,
             "use_regex":false,"insertion_order":2},
            {"keys":["landing"],"content":"An empty crate sits here.","enabled":true,"use_regex":false,
             "extensions":{"exclude_recursion":true}}]}}}
        """.trimIndent().encodeToByteArray()
        val original = listOf(ChatTurn("assistant", "Welcome to the archive."))
        ChatBackups.write(Files.newOutputStream(source), ChatBackup(card, original))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val store = DesktopStorage(root.resolve("conversations"))
        try {
            MockWebServer().use { server ->
                val connection = ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")
                val keys = TestConnections(connection)
                val tavern = DesktopTavern(scope, store, keys)
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                tavern.importConversation(source)
                val restored = withTimeout(5_000) { tavern.state.first { !it.busy && it.active != null }.active!! }
                assertArrayEquals(card, restored.backup.originalCard)
                assertEquals(original, restored.backup.turns)
                assertEquals("Iona", restored.summary.title)
                tavern.renameConversation("  Lantern\n maps  ")
                val renamed = withTimeout(5_000) { tavern.state.first { !it.busy && it.active?.summary?.title == "Lantern maps" } }.active!!
                assertEquals("Iona", renamed.card?.name)
                assertEquals("Keeper", renamed.card?.chatName)
                assertEquals("Lantern maps", store.open(restored.summary.id).summary.title)

                server.enqueue(stream("First ", "reply"))
                tavern.draft("Where is the lantern?")
                tavern.send()
                withTimeout(5_000) { tavern.state.first { it.partial == null && it.active?.backup?.turns?.size == 3 } }
                val firstRequest = JSONObject(server.takeRequest(2, TimeUnit.SECONDS)!!.body.readUtf8())
                    .getJSONArray("messages")
                assertTrue(firstRequest.getJSONObject(0).getString("content").contains("A silver lantern lights the landing."))
                assertTrue(firstRequest.getJSONObject(0).getString("content").contains("The landing leads to the midnight gallery."))
                assertFalse(firstRequest.getJSONObject(0).getString("content").contains("An empty crate sits here."))
                assertTrue(firstRequest.getJSONObject(0).getString("content").contains("Character: Keeper"))
                assertEquals("Where is the lantern?", firstRequest.getJSONObject(firstRequest.length() - 1).getString("content"))

                server.enqueue(stream("Second ", "reply"))
                tavern.send(ReplyAction.Regenerate)
                withTimeout(5_000) { tavern.state.first {
                    it.partial == null && it.active?.backup?.turns?.last()?.content == "Second reply"
                } }
                val retryRequest = server.takeRequest(2, TimeUnit.SECONDS)!!.body.readUtf8()
                assertFalse(retryRequest.contains("First reply"))
                tavern.switchReply(-1)
                withTimeout(5_000) { tavern.state.first {
                    !it.busy && it.active?.backup?.turns?.last()?.content == "First reply"
                } }
                val persisted = DesktopStorage(root.resolve("conversations")).open(restored.summary.id)
                assertEquals(listOf("First reply", "Second reply"), persisted.backup.alternatives[2])

                server.enqueue(stream("An unfinished replacement.", finishReason = "aborted"))
                tavern.send(ReplyAction.Regenerate)
                val interrupted = withTimeout(5_000) { tavern.state.first { it.partial == null && it.feedback != null } }
                assertEquals("First reply", interrupted.active?.backup?.turns?.last()?.content)
                assertEquals(persisted.backup.alternatives, store.open(restored.summary.id).backup.alternatives)
                assertTrue(server.takeRequest(2, TimeUnit.SECONDS) != null)

                server.enqueue(stream("Edited ", "reply"))
                tavern.editMessage(1, "Which map is on the desk?", sendInNewChat = true)
                val branch = withTimeout(5_000) { tavern.state.first {
                    !it.busy && it.partial == null && it.active?.backup?.turns?.last()?.content == "Edited reply"
                }.active!! }
                val editRequest = server.takeRequest(2, TimeUnit.SECONDS)!!.body.readUtf8()
                assertTrue(editRequest.contains("Which map is on the desk?"))
                assertFalse(editRequest.contains("Where is the lantern?"))
                assertTrue(branch.summary.id != restored.summary.id)
                assertEquals("First reply", store.open(restored.summary.id).backup.turns.last().content)

                val exported = root.resolve("desktop-backup.zip")
                withTimeout(5_000) { requireNotNull(tavern.export(exported, ChatExportFormat.Backup)).join() }
                val archive = ChatBackups.read(Files.newInputStream(exported))
                assertArrayEquals(card, archive.originalCard)
                assertEquals(branch.backup.turns, archive.turns)
                assertEquals(branch.summary.title, archive.title)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun editsImagesOnSavedUserMessagesAndSendsTheEditedBranchImage() = runBlocking<Unit> {
        val folder = temporary.newFolder().toPath()
        val store = DesktopStorage(folder.resolve("chats"))
        fun picture(name: String, color: Int): Path {
            val image = BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB)
            for (x in 0 until image.width) for (y in 0 until image.height) image.setRGB(x, y, color)
            return folder.resolve(name).also { check(ImageIO.write(image, "png", it.toFile())) }
        }
        val red = picture("fictional-red.png", 0x991122)
        val blue = picture("fictional-blue.png", 0x224499)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val model = ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")
                val tavern = DesktopTavern(scope, store, TestConnections(model))
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                val oldImage = tavern.loadChatImage(red)
                val newImage = tavern.loadChatImage(blue)
                val first = ChatTurn("user", "", bookmarked = true, images = listOf(oldImage))
                val second = ChatTurn("user", "A fictional map.")
                val reply = ChatTurn("assistant", "It is ready.")
                val variants = mapOf(2 to listOf(reply.content, "Under the lamp."))
                val source = store.create(ChatBackup(null, listOf(first, second, reply), variants, title = "Fictional maps"))
                requireNotNull(tavern.open(source.summary.id)).join()
                val draft = "An unrelated draft."
                tavern.draft(draft)

                assertNull(tavern.editMessage(0, "", saveInThisChat = true, images = emptyList()))
                requireNotNull(tavern.editMessage(0, "", saveInThisChat = true, images = listOf(newImage))).join()
                requireNotNull(tavern.editMessage(1, second.content, saveInThisChat = true, images = listOf(oldImage))).join()
                val edited = store.open(source.summary.id).backup
                assertEquals(listOf(first.copy(images = listOf(newImage)), second.copy(images = listOf(oldImage)), reply), edited.turns)
                assertEquals(variants, edited.alternatives)
                assertEquals(draft, tavern.state.value.draft)
                val preview = tavern.requestPreview(tavern.state.value, ChatPreviewAction.Send)
                assertEquals(listOf(newImage, oldImage), preview.messages.flatMap(ChatTurn::images))

                requireNotNull(tavern.editMessage(1, second.content, saveInThisChat = true, images = emptyList())).join()
                val withoutSecondImage = store.open(source.summary.id).backup
                assertEquals(edited.turns.toMutableList().apply { set(1, second) }, withoutSecondImage.turns)
                assertEquals(0, server.requestCount)

                server.enqueue(stream("The fictional image arrived."))
                requireNotNull(tavern.editMessage(0, "", sendInNewChat = true, images = listOf(oldImage))).join()
                val request = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8()
                assertTrue(oldImage.base64 in request)
                assertFalse(newImage.base64 in request)
                val branch = withTimeout(5_000) {
                    requireNotNull(tavern.state.first { !it.busy && it.active?.backup?.turns?.lastOrNull()?.content == "The fictional image arrived." }.active)
                }
                assertEquals(source.summary.id, branch.summary.branchSourceId)
                assertEquals(first.copy(bookmarked = false), branch.backup.turns.first())
                val comparison = tavern.compareStoryBranch(branch, source.summary.id)
                assertEquals(0, comparison.sharedMessages)
                assertEquals(listOf(oldImage), comparison.current.firstDifference?.images)
                assertEquals(listOf(newImage), comparison.other.firstDifference?.images)
                assertEquals("", comparison.current.firstDifference?.content)
                assertEquals("", comparison.other.firstDifference?.content)
                assertEquals(0, comparison.current.openAt)
                assertEquals(0, comparison.other.openAt)
                requireNotNull(tavern.open(source.summary.id)).join()
                assertEquals(withoutSecondImage.turns, tavern.state.value.active?.backup?.turns)
                assertEquals(draft, tavern.state.value.draft)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun savesUserEditsInPlaceOrInABranchUntilAReplyIsRequested() = runBlocking {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val card = CharacterCards.create("Iona", "A fictional archivist.", "")
        val guest = CharacterCards.create("Arden", "Keeps fictional maps.", "")
        val guestId = characterCardId(guest)
        val guestReply = ChatTurn("assistant", "The archive is open.", "Arden", replyCharacterId = guestId)
        val earlier = ChatTurn("user", "I brought the red atlas.", "Mira", bookmarked = true)
        val latest = ChatTurn("user", "I left it in the wrong room.", "Mira", bookmarked = true)
        val history = listOf(guestReply, earlier, ChatTurn("assistant", "Thank you."), latest)
        val variants = mapOf(0 to listOf("Come in.", guestReply.content))
        val backup = ChatBackup(
            card, history, variants, title = "Fictional archive", memory = "Keep the blue lamp lit.",
            replyCharacterCards = mapOf(guestId to guest),
        )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val model = ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")
                val storeConnections = TestConnections(model)
                val source = store.create(backup, modelOverride = model.storageKey)
                val tavern = DesktopTavern(scope, store, storeConnections)
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.open(source.summary.id)).join()
                val draft = "A separate fictional draft."
                tavern.draft(draft)

                val corrected = latest.copy(content = "I left it by the blue lamp.")
                requireNotNull(tavern.editMessage(history.lastIndex, "  ${corrected.content}  ")).join()
                val savedHistory = history.dropLast(1) + corrected
                assertEquals(source.summary.id, tavern.state.value.active?.summary?.id)
                assertEquals(source.summary.title, tavern.state.value.active?.summary?.title)
                assertEquals(draft, tavern.state.value.draft)
                assertEquals(savedHistory, store.open(source.summary.id).backup.turns)
                assertEquals(1, store.list().size)

                val revisedEarlier = earlier.copy(content = "I brought the blue atlas.")
                requireNotNull(tavern.editMessage(1, revisedEarlier.content)).join()
                val branch = requireNotNull(tavern.state.value.active)
                assertTrue(source.summary.id != branch.summary.id)
                assertEquals("", tavern.state.value.draft)
                assertEquals(listOf(guestReply, revisedEarlier), branch.backup.turns)
                assertEquals(variants, branch.backup.alternatives)
                assertEquals(listOf(guestId, guestId), branch.backup.versionsAt(0).map { it.replyCharacterId })
                assertArrayEquals(guest, branch.backup.replyCharacterCards.getValue(guestId))
                assertEquals(backup.memory, branch.backup.memory)
                assertEquals(source.modelOverride, branch.modelOverride)
                assertEquals(savedHistory, store.open(source.summary.id).backup.turns)
                assertEquals(0, server.requestCount)

                server.enqueue(stream("I'll put it beside the lamp."))
                tavern.send(ReplyAction.Retry)
                val messages = JSONObject(requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8())
                    .getJSONArray("messages")
                assertEquals("[Speaker: Mira]\n${revisedEarlier.content}", messages.getJSONObject(messages.length() - 1).getString("content"))
                assertFalse(messages.toString().contains(earlier.content))
                assertFalse(messages.toString().contains(corrected.content))
                withTimeout(5_000) { tavern.state.first {
                    it.partial == null && it.active?.backup?.turns?.lastOrNull()?.content == "I'll put it beside the lamp."
                } }
                requireNotNull(tavern.open(source.summary.id)).join()
                assertEquals(draft, tavern.state.value.draft)
                assertEquals(savedHistory, tavern.state.value.active?.backup?.turns)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun exportsAReadingPositionInZipWhileLeavingTheDraftOnTheDevice() = runBlocking {
        val root = temporary.newFolder().toPath()
        val store = DesktopStorage(root.resolve("chats"))
        val turns = listOf(ChatTurn("user", "Where is the garden?"), ChatTurn("assistant", "Follow the stone path."))
        val alternatives = mapOf(1 to listOf("Walk past the gate.", "Follow the stone path."))
        val chat = store.create(ChatBackup(null, turns, alternatives))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, store, TestConnections())
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            tavern.open(chat.summary.id)?.join()
            tavern.draft("An unsent fictional draft")
            tavern.rememberReadingPosition(chat.summary.id, ChatReadingPosition(0, 19, turns.size))
            val chatBackup = root.resolve("garden.zip")
            requireNotNull(tavern.export(chatBackup, ChatExportFormat.Backup)).join()
            val copy = store.importBackup(chatBackup)
            assertEquals(ChatReadingPosition(0, 0, turns.size), copy.validReadingPosition)
            assertEquals(copy.validReadingPosition, store.open(copy.summary.id).validReadingPosition)
            assertNull(copy.backup.readingMessageIndex)
            assertNull(store.readDraft(copy.summary.id))

            val path = root.resolve("garden.jsonl")
            withTimeout(5_000) { requireNotNull(tavern.export(path, ChatExportFormat.SillyTavern)).join() }

            val imported = ChatImports.read(Files.newInputStream(path), path.fileName.toString())
            assertEquals(turns, imported.turns)
            assertEquals(alternatives, imported.alternatives)
            assertNull(imported.originalCard)
            assertNull(imported.readingMessageIndex)

            val markdownPath = root.resolve("garden.md")
            withTimeout(5_000) { requireNotNull(tavern.export(markdownPath, ChatExportFormat.Markdown)).join() }
            val markdown = Files.readString(markdownPath)
            assertTrue(markdown.contains("> Where is the garden?") && markdown.contains("> Follow the stone path."))
            assertFalse("Walk past the gate." in markdown)
            assertFalse("An unsent fictional draft" in markdown)

            val htmlPath = root.resolve("garden.html")
            withTimeout(5_000) { requireNotNull(tavern.export(htmlPath, ChatExportFormat.Html)).join() }
            val html = Files.readString(htmlPath)
            assertTrue("<p>Where is the garden?</p>" in html && "<p>Follow the stone path.</p>" in html)
            assertFalse("Walk past the gate." in html)
            assertFalse("An unsent fictional draft" in html)
            assertEquals("An unsent fictional draft", tavern.state.value.draft)
            assertEquals(chat.summary.id, tavern.state.value.active?.summary?.id)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun fillsAnOldFreeChatTitleFromTheFirstUserMessage() {
        val root = temporary.newFolder().toPath()
        val storage = DesktopStorage(root)
        val original = storage.create(ChatBackup(null, listOf(ChatTurn("user", "Which map is next?"))))
        val titleFile = root.resolve(original.summary.id.toString()).resolve("title.txt")
        Files.writeString(titleFile, "")
        assertEquals("Which map is next?", storage.list().single().title)
        assertEquals("Which map is next?", Files.readString(titleFile))
    }

    @Test
    fun aConnectionTestLeavesTheDraftHistoryAndSavedProfileAlone() = runBlocking {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val original = listOf(ChatTurn("assistant", "Welcome to the archive."))
        val session = store.create(ChatBackup(null, original))
        val saved = ModelConnection.parse("https://api.example.test/v1", "saved-model", "synthetic-saved-key")!!
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val keys = TestConnections(saved)
        val client = ModelClient(OkHttpClient.Builder().addInterceptor { chain ->
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body("""{"choices":[{"message":{"content":"OK"}}]}""".toResponseBody("application/json".toMediaType()))
                .build()
        }.build())
        try {
            val tavern = DesktopTavern(scope, store, keys, client)
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            tavern.open(session.summary.id)?.join()
            tavern.draft("Which map is blue?")
            tavern.configure()
            tavern.testConnection("http://api.example.test/v1", "unsaved-model", "synthetic-draft-key")
            assertEquals(ConnectionTest.Invalid, tavern.state.value.connectionTest)
            tavern.testConnection("https://api.example.test/v1", "unsaved-model", "synthetic-draft-key")
            withTimeout(5_000) { tavern.state.first { it.connectionTest == ConnectionTest.Passed } }
            assertTrue(tavern.state.value.configuring)
            assertEquals("saved-model", tavern.state.value.connection?.model)
            assertEquals("Which map is blue?", tavern.state.value.draft)
            assertEquals(original, store.open(session.summary.id).backup.turns)
            assertEquals(0, keys.saves)
            tavern.cancelConfiguration()
            assertNull(tavern.state.value.connectionTest)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun savingOnlyKeepsTheDraftAndLetsTheUserRetryAnUnansweredMessageLater() = runBlocking<Unit> {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val chat = store.create(ChatBackup(null, emptyList()))
        val original = "Which fictional lantern is lit?"
        val laterDraft = "Ask about the tide next."
        val connections = TestConnections()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val tavern = DesktopTavern(scope, store, connections)
                val address = server.url("/v1").toString()
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.open(chat.summary.id)).join()
                tavern.draft(original)
                tavern.send()
                assertEquals(ReplyAction.Send, tavern.state.value.pending?.action)

                tavern.saveConnection(address, "fictional-first", "", resumeAfterSave = false)
                val saved = withTimeout(5_000) { tavern.state.first { !it.configuring && !it.busy } }
                assertNull(saved.pending)
                assertEquals(original, saved.draft)
                assertTrue(store.open(chat.summary.id).backup.turns.isEmpty())
                assertNull(server.takeRequest(150, TimeUnit.MILLISECONDS))

                server.enqueue(MockResponse().setResponseCode(401))
                tavern.send()
                withTimeout(5_000) { tavern.state.first { it.replyChat == null && it.recoverableModelReply != null } }
                assertNotNull(server.takeRequest(2, TimeUnit.SECONDS))
                tavern.draft(laterDraft)
                tavern.repairChatConnection()
                assertEquals(ReplyAction.Retry, tavern.state.value.pending?.action)

                tavern.saveConnection(address, "fictional-repaired", "", resumeAfterSave = false)
                val repaired = withTimeout(5_000) { tavern.state.first { !it.configuring && !it.busy } }
                assertEquals("fictional-repaired", repaired.connection?.model)
                assertEquals("fictional-first", repaired.profiles.active?.model)
                assertEquals(laterDraft, repaired.draft)
                assertEquals(listOf(original), store.open(chat.summary.id).backup.turns.map(ChatTurn::content))
                assertNull(server.takeRequest(150, TimeUnit.MILLISECONDS))

                server.enqueue(stream("The blue lantern is lit."))
                tavern.send(ReplyAction.Retry)
                val complete = withTimeout(5_000) {
                    tavern.state.first { it.replyChat == null && it.active?.backup?.turns?.size == 2 }
                }
                val request = JSONObject(requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8())
                assertEquals("fictional-repaired", request.getString("model"))
                assertEquals(laterDraft, complete.draft)
                assertEquals(listOf(original, "The blue lantern is lit."), store.open(chat.summary.id).backup.turns.map(ChatTurn::content))
                assertEquals(2, server.requestCount)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun testingACompleteReplyKeepsTheFirstDraftUntilTheConnectionIsSaved() = runBlocking<Unit> {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val chat = store.create(ChatBackup(null, emptyList()))
        val draft = "Where is the fictional archive?"
        val answer = "The fictional archive is beside the garden."
        val connections = TestConnections()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val tavern = DesktopTavern(scope, store, connections)
                val address = server.url("/v1").toString()
                val model = "fictional-archive"
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.open(chat.summary.id)).join()
                tavern.draft(draft)
                tavern.send()
                assertTrue(tavern.state.value.configuring)
                assertEquals(0, server.requestCount)

                MockWebServer().use { waiting ->
                    waiting.enqueue(MockResponse().setHeadersDelay(2, TimeUnit.SECONDS))
                    tavern.testConnection(waiting.url("/v1").toString(), model, "")
                    assertNotNull(waiting.takeRequest(2, TimeUnit.SECONDS))
                    assertEquals(ConnectionTest.Checking, tavern.state.value.connectionTest)
                    tavern.stopConnectionTest()
                    assertEquals(ConnectionTest.Stopped, tavern.state.value.connectionTest)
                    assertTrue(tavern.state.value.configuring)
                    assertEquals(ReplyAction.Send, tavern.state.value.pending?.action)
                    assertEquals(draft, tavern.state.value.draft)
                    assertEquals(0, connections.saves)
                }

                server.enqueue(MockResponse().setResponseCode(400))
                tavern.testConnection(address, model, "", streamReplies = true)
                val retest = withTimeout(5_000) { tavern.state.first { it.connectionTest != ConnectionTest.Checking } }
                assertEquals("Requests received: ${server.requestCount}", ConnectionTest.Reply, retest.connectionTest)
                fun fullReply(text: String) = MockResponse().setHeader("Content-Type", "application/json")
                    .setBody("""{"choices":[{"message":{"content":${JSONObject.quote(text)}},"finish_reason":"stop"}]}""")
                server.enqueue(fullReply("OK"))
                tavern.testConnection(address, model, "", streamReplies = false)
                withTimeout(5_000) { tavern.state.first { it.connectionTest == ConnectionTest.Passed } }
                assertEquals(draft, tavern.state.value.draft)
                assertEquals(0, connections.saves)
                assertTrue(store.open(chat.summary.id).backup.turns.isEmpty())

                server.enqueue(fullReply(answer))
                tavern.saveConnection(address, model, "", streamReplies = false)
                withTimeout(5_000) { tavern.state.first { it.active?.backup?.turns?.size == 2 && it.replyChat == null } }
                assertEquals(listOf(draft, answer), store.open(chat.summary.id).backup.turns.map(ChatTurn::content))
                assertFalse(requireNotNull(connections.load().active).streamReplies)
                assertEquals(1, connections.saves)

                val requests = List(3) {
                    JSONObject(requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8())
                }
                assertEquals(listOf(true, false, false), requests.map { it.getBoolean("stream") })
                val prompts = requests.map { request ->
                    val messages = request.getJSONArray("messages")
                    messages.getJSONObject(messages.length() - 1).getString("content")
                }
                assertEquals(listOf("Reply with OK.", "Reply with OK.", draft), prompts)
                assertEquals(3, server.requestCount)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun fixingFirstReplyConnectionAndRetryingKeepOneMessageAndTheNewDraft() = runBlocking<Unit> {
        for (failure in listOf("auth", "endpoint", "network")) {
            val store = DesktopStorage(temporary.newFolder().toPath())
            val chat = store.create(ChatBackup(null, emptyList()))
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            try {
                MockWebServer().use { server ->
                    val workingAddress = server.url("/v1")
                    val initialAddress = if (failure == "network") {
                        MockWebServer().use { offline -> offline.url("/v1") }
                    } else workingAddress
                    val original = ModelConnection(initialAddress, "fictional-model", "fixture-old-key")
                    val tavern = DesktopTavern(scope, store, TestConnections(original))
                    withTimeout(5_000) { tavern.state.first { !it.busy } }
                    requireNotNull(tavern.open(chat.summary.id)).join()
                    val message = "Where is the fictional observatory?"
                    val nextDraft = "Can I bring a compass?"
                    tavern.draft(message)
                    if (failure != "network") server.enqueue(
                        MockResponse().setResponseCode(if (failure == "auth") 401 else 404),
                    )
                    tavern.send()
                    val failed = withTimeout(5_000) { tavern.state.first { it.partial == null && it.canRepairConnection } }
                    assertEquals(ReplyAction.Retry, failed.recoverableModelReply?.action)
                    assertEquals(listOf(ChatTurn("user", message)), store.open(chat.summary.id).backup.turns)

                    tavern.draft(nextDraft)
                    tavern.repairChatConnection()
                    assertEquals(ReplyAction.Retry, tavern.state.value.pending?.action)
                    assertEquals(original.id, tavern.state.value.configurationProfile?.id)
                    tavern.cancelConfiguration()
                    assertEquals(failed.feedback, tavern.state.value.feedback)
                    assertEquals(ReplyAction.Retry.takeIf { failure == "network" }, tavern.state.value.replyRetryAction)
                    val initialRequests = if (failure == "network") 0 else 1
                    assertEquals(initialRequests, server.requestCount)

                    tavern.repairChatConnection()
                    server.enqueue(MockResponse().setResponseCode(503))
                    tavern.saveConnection(workingAddress.toString(), "fictional-fixed-model", "fixture-new-key")
                    withTimeout(5_000) { tavern.state.first { it.partial == null && it.replyRetryAction == ReplyAction.Retry } }
                    server.enqueue(stream("Follow the lanterns."))
                    tavern.retryFailedReply()
                    val completed = withTimeout(5_000) {
                        tavern.state.first { it.partial == null && it.active?.backup?.turns?.size == 2 }
                    }
                    assertEquals(nextDraft, completed.draft)
                    assertEquals(listOf(message, "Follow the lanterns."), store.open(chat.summary.id).backup.turns.map(ChatTurn::content))
                    assertEquals(initialRequests + 2, server.requestCount)
                    if (initialRequests == 1) requireNotNull(server.takeRequest(2, TimeUnit.SECONDS))
                    repeat(2) {
                        val request = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS))
                        assertEquals("Bearer fixture-new-key", request.getHeader("Authorization"))
                        val body = JSONObject(request.body.readUtf8())
                        assertEquals("fictional-fixed-model", body.getString("model"))
                        val messages = body.getJSONArray("messages")
                        assertEquals(message, messages.getJSONObject(messages.length() - 1).getString("content"))
                        assertFalse(messages.toString().contains(nextDraft))
                    }
                }
            } finally {
                scope.cancel()
            }
        }
    }

    @Test
    fun switchingModelsAfterFirstReplyFailsRetriesTheSavedMessageAndKeepsTheNewDraft() =
        switchModelsWhenFirstReplyFails(401)

    @Test
    fun switchesModelsWhenLimitedBeforeTheFirstReplyAndKeepsTheNewDraft() =
        switchModelsWhenFirstReplyFails(429)

    @Test
    fun exposesModelIdRepairAndSwitchesModelsWhenTheFirstModelIsUnavailable() =
        switchModelsWhenFirstReplyFails(404)

    private fun switchModelsWhenFirstReplyFails(statusCode: Int) = runBlocking<Unit> {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val chat = store.create(ChatBackup(null, emptyList()))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { primary ->
                MockWebServer().use { alternate ->
                    val original = ModelConnection(primary.url("/v1"), "fictional-original", "")
                    val backup = ModelConnection(alternate.url("/v1"), "fictional-alternate", "")
                    val profiles = TestConnections(original).apply { save(backup, makeDefault = false) }
                    val tavern = DesktopTavern(scope, store, profiles)
                    withTimeout(5_000) { tavern.state.first { !it.busy } }
                    requireNotNull(tavern.open(chat.summary.id)).join()
                    val message = "Where is the fictional observatory?"
                    val nextDraft = "Can I bring a compass?"
                    val rejection = MockResponse().setResponseCode(statusCode)
                    if (statusCode == 404) rejection.setBody("""{"error":{"code":"model_not_found"}}""")
                    primary.enqueue(rejection)
                    tavern.draft(message)
                    tavern.send()
                    val failed = withTimeout(5_000) { tavern.state.first { it.hasAlternativeReplyModel } }
                    assertEquals(ReplyAction.Retry, failed.recoverableModelReply?.action)
                    if (statusCode == 429) {
                        assertEquals(rateLimitError(), failed.feedback)
                        assertEquals(ReplyAction.Retry, failed.replyRetryAction)
                        assertFalse(failed.canRepairConnection)
                    }
                    assertEquals(original.id, failed.connection?.id)
                    assertEquals(listOf(ChatTurn("user", message)), store.open(chat.summary.id).backup.turns)

                    tavern.draft(nextDraft)
                    if (statusCode == 404) {
                        assertEquals(modelUnavailableError(), failed.feedback)
                        assertNull(failed.replyRetryAction)
                        tavern.repairChatConnection()
                        assertEquals(ConnectionTest.ModelUnavailable, tavern.state.value.connectionTest)
                        assertEquals(original.id, tavern.state.value.configurationProfile?.id)
                        tavern.cancelConfiguration()
                    }
                    tavern.changeModelForReply()
                    assertEquals(original.id, tavern.state.value.modelRecovery?.failedModel)
                    tavern.cancelModelRecovery()
                    assertEquals(failed.feedback, tavern.state.value.feedback)
                    assertEquals(failed.canRepairConnection, tavern.state.value.canRepairConnection)
                    assertEquals(failed.replyRetryAction, tavern.state.value.replyRetryAction)
                    assertEquals(0, alternate.requestCount)

                    tavern.changeModelForReply()
                    val answer = "Follow the fictional lanterns."
                    alternate.enqueue(stream(answer))
                    tavern.sendWithModel(backup.id)
                    val finished = withTimeout(5_000) {
                        tavern.state.first { it.partial == null && it.active?.backup?.turns?.size == 2 }
                    }
                    val saved = store.open(chat.summary.id)
                    assertEquals(listOf(message, answer), saved.backup.turns.map(ChatTurn::content))
                    assertEquals(nextDraft, finished.draft)
                    assertEquals(backup.storageKey, saved.modelOverride)
                    assertEquals(original.id, profiles.load().active?.id)
                    assertEquals(1, primary.requestCount)
                    assertEquals(1, alternate.requestCount)
                    val request = JSONObject(requireNotNull(alternate.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8())
                    assertEquals(backup.model, request.getString("model"))
                    val messages = request.getJSONArray("messages")
                    assertEquals(message, messages.getJSONObject(messages.length() - 1).getString("content"))
                    assertFalse(messages.toString().contains(nextDraft))
                }
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun switchingToCompleteRepliesRetriesTheSavedMessageAndKeepsTheNewDraft() = runBlocking<Unit> {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val session = store.create(ChatBackup(null, emptyList()))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val address = server.url("/v1")
                val connection = ModelConnection(address, "fictional-archive", "")
                val connections = TestConnections(connection)
                val tavern = DesktopTavern(scope, store, connections)
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.open(session.summary.id)).join()
                val original = "Where is the fictional archive?"
                val draft = "Can I bring a compass?"
                tavern.draft(original)
                server.enqueue(MockResponse().setResponseCode(400)
                    .setBody("""{"error":{"param":"stream","message":"Use complete replies."}}"""))
                tavern.send()
                val failed = withTimeout(5_000) { tavern.state.first { it.replyChat == null && it.canRepairConnection } }
                assertEquals(streamUnsupportedError(), failed.feedback)
                assertNull(failed.replyRetryAction)
                assertEquals(ReplyAction.Retry, failed.recoverableModelReply?.action)
                assertEquals(listOf(original), store.open(session.summary.id).backup.turns.map(ChatTurn::content))

                tavern.draft(draft)
                tavern.repairChatConnection()
                assertEquals(streamUnsupportedError(), tavern.state.value.pending?.failureMessage)
                tavern.cancelConfiguration()
                assertEquals(1, server.requestCount)
                assertEquals(0, connections.saves)
                assertEquals(draft, tavern.state.value.draft)

                tavern.repairChatConnection()
                server.enqueue(MockResponse().setHeader("Content-Type", "application/json")
                    .setBody("""{"choices":[{"message":{"content":"The fictional archive is beside the garden."}}]}"""))
                tavern.saveConnection(address.toString(), connection.model, "", streamReplies = false)
                val finished = withTimeout(5_000) {
                    tavern.state.first { it.replyChat == null && it.active?.backup?.turns?.size == 2 }
                }
                assertEquals(draft, finished.draft)
                assertFalse(requireNotNull(connections.load().active).streamReplies)
                assertEquals(2, server.requestCount)
                for (streaming in listOf(true, false)) {
                    val request = JSONObject(requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8())
                    assertEquals(streaming, request.getBoolean("stream"))
                    val messages = request.getJSONArray("messages")
                    assertEquals(original, messages.getJSONObject(messages.length() - 1).getString("content"))
                    assertFalse(messages.toString().contains(draft))
                }
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun switchingToASavedModelAfterItRejectsAnImageKeepsTheSpeakerAndDraft() = runBlocking<Unit> {
        val root = temporary.newFolder().toPath()
        val store = DesktopStorage(root.resolve("chats"))
        val host = CharacterCards.create("Pip", "Guards the fictional gallery.", "")
        val guest = ReplyCharacterCard.from(CharacterCards.create("Neri", "Catalogs fictional drawings.", ""))
        val chat = store.create(ChatBackup(host, emptyList()).withSavedReplyCharacter(guest))
        val id = chat.summary.id
        val sketch = root.resolve("fictional-sketch.png")
        assertTrue(ImageIO.write(BufferedImage(20, 14, BufferedImage.TYPE_INT_ARGB), "png", sketch.toFile()))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val original = ModelConnection(server.url("/v1"), "fictional-text-model", "")
                val replacement = ModelConnection(server.url("/v1"), "fictional-image-model", "")
                val connections = TestConnections(original).apply { save(replacement, makeDefault = false) }
                val tavern = DesktopTavern(scope, store, connections)
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.open(id)).join()
                requireNotNull(tavern.selectSavedReplyCharacter(id, guest.id)).join()
                val question = "What is in this fictional sketch?"
                val draft = "Another fictional question for later."
                tavern.draft(question)
                requireNotNull(tavern.attachDraftImages(id, listOf(sketch))).join()
                val image = tavern.state.value.draftImages.single()
                server.enqueue(MockResponse().setResponseCode(415))
                tavern.send()
                val failed = withTimeout(5_000) {
                    tavern.state.first { it.partial == null && it.feedback == imageInputError() }
                }
                assertEquals(ReplyAction.Retry, failed.recoverableModelReply?.action)
                assertEquals(listOf(ChatTurn("user", question, images = listOf(image))), store.open(id).backup.turns)

                tavern.draft(draft)
                tavern.changeModelForReply()
                assertEquals(ReplyAction.Retry, tavern.state.value.modelRecovery?.action)
                tavern.cancelModelRecovery()
                assertEquals(imageInputError(), tavern.state.value.feedback)
                assertEquals(1, server.requestCount)

                tavern.changeModelForReply()
                server.enqueue(stream("A fictional lantern."))
                tavern.sendWithModel(replacement.id)
                val replied = withTimeout(5_000) {
                    tavern.state.first { it.partial == null && it.active?.backup?.turns?.size == 2 }
                }
                assertEquals(draft, replied.draft)
                assertEquals("Neri", replied.active?.backup?.turns?.last()?.speakerName)
                assertEquals(listOf(question, "A fictional lantern."), store.open(id).backup.turns.map(ChatTurn::content))
                assertEquals(original.id, connections.load().active?.id)
                assertEquals(replacement.id, replied.connection?.id)
                assertEquals(2, server.requestCount)
                val first = JSONObject(requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8())
                val second = JSONObject(requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8())
                val messages = second.getJSONArray("messages").toString()
                assertEquals(messages, first.getJSONArray("messages").toString())
                assertTrue(messages.contains("Catalogs fictional drawings."))
                assertTrue(messages.contains("image_url"))
                assertFalse(messages.contains(draft))
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun quotaFailureResumesWithASavedOrNewModelWithoutSendingTheDraftTwice() = runBlocking<Unit> {
        for (replacementSaved in listOf(false, true)) {
            val store = DesktopStorage(temporary.newFolder().toPath())
            val chat = store.create(ChatBackup(null, emptyList()))
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            try {
                MockWebServer().use { server ->
                    val original = ModelConnection(server.url("/v1"), "fictional-quota-model", "")
                    val replacement = ModelConnection(server.url("/v1"), "fictional-replacement", "")
                    val connections = TestConnections(original).apply {
                        if (replacementSaved) save(replacement, makeDefault = false)
                    }
                    val tavern = DesktopTavern(scope, store, connections)
                    withTimeout(5_000) { tavern.state.first { !it.busy } }
                    requireNotNull(tavern.open(chat.summary.id)).join()
                    val question = "Where is the fictional garden?"
                    tavern.draft(question)
                    server.enqueue(MockResponse().setResponseCode(429).addHeader("Content-Type", "application/json")
                        .setBody("""{"error":{"code":"insufficient_quota"}}"""))
                    tavern.send()
                    val failed = withTimeout(5_000) { tavern.state.first { it.partial == null && it.feedback == quotaError() } }
                    assertTrue(failed.canRepairConnection)
                    assertEquals(listOf(ChatTurn("user", question)), store.open(chat.summary.id).backup.turns)

                    tavern.draft("A fictional follow-up.")
                    tavern.changeModelForReply()
                    if (replacementSaved) {
                        assertEquals(ReplyAction.Retry, tavern.state.value.modelRecovery?.action)
                        assertFalse(tavern.state.value.configuring)
                        tavern.sendWithModel(original.id)
                        assertNotNull(tavern.state.value.modelRecovery)
                        tavern.cancelModelRecovery()
                    } else {
                        assertEquals(ReplyAction.Retry, tavern.state.value.pending?.action)
                        assertTrue(tavern.state.value.configuring)
                        tavern.cancelConfiguration()
                    }
                    assertEquals(quotaError(), tavern.state.value.feedback)
                    assertEquals(original.id, tavern.state.value.connection?.id)
                    assertEquals(1, server.requestCount)

                    tavern.changeModelForReply()
                    server.enqueue(stream("Follow the map."))
                    if (replacementSaved) tavern.sendWithModel(replacement.id)
                    else tavern.saveConnection(replacement.address.toString(), replacement.model, "")
                    val completed = withTimeout(5_000) {
                        tavern.state.first { it.partial == null && it.active?.backup?.turns?.size == 2 }
                    }
                    assertEquals("A fictional follow-up.", completed.draft)
                    assertEquals(original.id, connections.load().active?.id)
                    assertEquals(replacement.storageKey, store.open(chat.summary.id).modelOverride)
                    assertEquals(listOf(question, "Follow the map."), store.open(chat.summary.id).backup.turns.map(ChatTurn::content))
                    assertEquals(2, server.requestCount)
                    requireNotNull(server.takeRequest(2, TimeUnit.SECONDS))
                    val retry = JSONObject(requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8())
                    assertEquals(replacement.model, retry.getString("model"))
                    val messages = retry.getJSONArray("messages")
                    assertEquals(question, messages.getJSONObject(messages.length() - 1).getString("content"))
                    assertFalse(messages.toString().contains(completed.draft))
                }
            } finally {
                scope.cancel()
            }
        }
    }

    @Test
    fun changingModelsAfterAnInterruptedGroupReplyKeepsCompletedSpeakersAndPartialText() = runBlocking<Unit> {
        for (failure in listOf("quota", "partial_quota", "partial_rate", "interrupted")) {
            val hasPartial = failure != "quota"
            val notice = when (failure) {
                "interrupted" -> interruptedReplySaved()
                "partial_rate" -> rateLimitError(replySaved = true)
                else -> quotaError(hasPartial)
            }
            val store = DesktopStorage(temporary.newFolder().toPath())
            val host = CharacterCards.create("Pip", "Guards the fictional observatory.", "")
            val guest = ReplyCharacterCard.from(CharacterCards.create("Neri", "Draws a fictional map.", ""))
            val third = ReplyCharacterCard.from(CharacterCards.create("Tess", "Carries a fictional compass.", ""))
            val chat = store.create(ChatBackup(host, emptyList()).withSavedReplyCharacter(guest).withSavedReplyCharacter(third))
            val id = chat.summary.id
            val hostKey = replyRoundOptions(chat.card, chat.savedReplyCharacters).first().key
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            try {
                MockWebServer().use { server ->
                    val exhausted = ModelConnection(server.url("/v1"), "fixture-exhausted", "")
                    val replacement = ModelConnection(server.url("/v1"), "fixture-replacement", "")
                    val connections = TestConnections(exhausted).apply { save(replacement, makeDefault = false) }
                    val tavern = DesktopTavern(scope, store, connections)
                    withTimeout(5_000) { tavern.state.first { !it.busy } }
                    requireNotNull(tavern.open(id)).join()
                    server.enqueue(stream("Here is the map."))
                    val quota = """{"error":{"code":"insufficient_quota"}}"""
                    val partial = "The observatory"
                    val errorEvent = when (failure) {
                        "interrupted" -> ""
                        "partial_rate" -> """data: {"error":{"code":"rate_limit_exceeded"}}""" + "\n\n"
                        else -> "data: $quota\n\n"
                    }
                    val error = if (hasPartial) MockResponse().addHeader("Content-Type", "text/event-stream").setBody(
                        """data: {"choices":[{"delta":{"content":"$partial"}}]}""" + "\n\n" + errorEvent,
                    ) else MockResponse().setResponseCode(429).setBody(quota)
                    server.enqueue(error)
                    tavern.draft("Where should we go?")
                    tavern.replyRound(id, listOf(guest.id, hostKey, third.id))
                    val paused = withTimeout(5_000) { tavern.state.first { it.partial == null && it.feedback == notice } }
                    assertEquals(hasPartial, paused.canContinueWithAnotherModel)
                    tavern.draft("An unsent line")
                    val before = store.open(id).backup.turns
                    assertEquals(if (hasPartial) listOf(null, "Neri", "Pip") else listOf(null, "Neri"),
                        before.map(ChatTurn::speakerName))

                    tavern.changeModelForReply()
                    val expectedAction = if (hasPartial) ReplyAction.Continue else ReplyAction.Next
                    assertEquals(expectedAction, tavern.state.value.modelRecovery?.action)
                    tavern.cancelModelRecovery()
                    assertEquals(notice, tavern.state.value.feedback)
                    assertEquals(exhausted.id, tavern.state.value.connection?.id)
                    assertEquals(2, server.requestCount)
                    tavern.changeModelForReply()
                    server.enqueue(stream(if (hasPartial) " is open." else "The observatory is open."))
                    server.enqueue(stream("I will lead the way."))
                    tavern.sendWithModel(replacement.id)
                    withTimeout(5_000) {
                        tavern.state.first { it.partial == null && it.active?.backup?.turns?.getOrNull(2)?.content == "The observatory is open." }
                    }
                    if (hasPartial) tavern.resumeReplyRound(id)
                    withTimeout(5_000) { tavern.state.first { it.partial == null && it.active?.backup?.turns?.size == 4 } }

                    val after = store.open(id).backup.turns
                    assertEquals("An unsent line", tavern.state.value.draft)
                    assertEquals(exhausted.id, tavern.state.value.profiles.active?.id)
                    assertEquals(replacement.storageKey, store.open(id).modelOverride)
                    assertEquals(listOf(null, "Neri", "Pip", "Tess"), after.map(ChatTurn::speakerName))
                    assertEquals(before.take(2), after.take(2))
                    assertEquals("I will lead the way.", after.last().content)
                    assertEquals(4, server.requestCount)
                    val requests = List(4) { JSONObject(requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8()) }
                    assertEquals(listOf(exhausted.model, exhausted.model, replacement.model, replacement.model),
                        requests.map { it.getString("model") })
                    assertTrue(requests[2].getJSONArray("messages").toString().contains("Guards the fictional observatory."))
                    if (hasPartial) assertTrue(requests[2].getJSONArray("messages").toString().contains(partial))
                    assertTrue(requests[3].getJSONArray("messages").toString().contains("Carries a fictional compass."))
                }
            } finally {
                scope.cancel()
            }
        }
    }

    @Test
    fun repairsTheFailedChatConnectionWithoutChangingTheDefaultOrResending() = runBlocking<Unit> {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val session = store.create(ChatBackup(null, emptyList()))
        val default = ModelConnection.parse("https://default.example.test/v1", "default-model", "synthetic-default-key")!!
        val failing = ModelConnection.parse("https://repair.example.test/v1", "old-model", "synthetic-old-key")!!
        val keys = TestConnections(default).apply { save(failing, makeDefault = false) }
        store.writeModelOverride(session.summary.id, failing.storageKey)
        val requests = LinkedBlockingQueue<Request>()
        val model = ModelClient(OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            requests.add(request)
            val authorized = request.header("Authorization") == "Bearer synthetic-replacement-key"
            val json = if (authorized) """{"choices":[{"message":{"content":"The map is ready."}}]}""" else "{}"
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                .code(if (authorized) 200 else 401).message(if (authorized) "OK" else "Unauthorized")
                .body(json.toResponseBody("application/json".toMediaType())).build()
        }.build())
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, store, keys, model)
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            tavern.open(session.summary.id)?.join()
            tavern.draft("Where is the map?")
            tavern.send()
            withTimeout(5_000) { tavern.state.first { it.canRepairConnection && it.partial == null } }
            val failed = requireNotNull(requests.poll())
            assertEquals(failing.chatUrl, failed.url)
            assertEquals("Bearer synthetic-old-key", failed.header("Authorization"))
            tavern.draft("Keep the next question as a draft.")

            tavern.configureForChat()
            assertEquals(failing.id, tavern.state.value.configurationProfile?.id)
            assertEquals(session.summary.id, tavern.state.value.configurationChatId)
            tavern.saveConnection(failing.address.toString(), "updated-model", "synthetic-replacement-key")
            val repaired = withTimeout(5_000) { tavern.state.first { !it.busy && !it.configuring } }
            assertEquals("updated-model", repaired.connection?.model)
            assertEquals(repaired.connection?.storageKey, store.open(session.summary.id).modelOverride)
            assertEquals(default.id, keys.load().active?.id)
            assertEquals(default.apiKey, keys.load().active?.apiKey)
            assertEquals("synthetic-replacement-key", keys.load().find(failing.id)?.apiKey)
            assertEquals(listOf(ChatTurn("user", "Where is the map?")), store.open(session.summary.id).backup.turns)
            assertTrue(requests.isEmpty())

            tavern.send(ReplyAction.Retry)
            val completed = withTimeout(5_000) {
                tavern.state.first { it.partial == null && it.active?.backup?.turns?.lastOrNull()?.content == "The map is ready." }
            }
            val retried = requireNotNull(requests.poll())
            assertEquals(failing.chatUrl, retried.url)
            assertEquals("Bearer synthetic-replacement-key", retried.header("Authorization"))
            assertEquals(listOf(ChatTurn("user", "Where is the map?"), ChatTurn("assistant", "The map is ready.")), completed.active?.backup?.turns)
            assertEquals("Keep the next question as a draft.", completed.draft)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun selectingAChatModelKeepsTheDefaultAndDoesNotFallBackAfterRemoval() = runBlocking {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val session = store.create(ChatBackup(null, emptyList(), title = "Fixture chat"))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { firstServer ->
                MockWebServer().use { secondServer ->
                    val first = ModelConnection(firstServer.url("/v1"), "fixture-one", "fake-key-one")
                    val second = ModelConnection(secondServer.url("/v1"), "fixture-two", "fake-key-two")
                    val sibling = ModelConnection(first.address, "fixture-sibling", first.apiKey)
                    val keys = TestConnections(first).apply { save(second); save(sibling) }
                    val tavern = DesktopTavern(scope, store, keys)
                    withTimeout(5_000) { tavern.state.first { !it.busy } }
                    tavern.open(session.summary.id)?.join()
                    tavern.draft("Keep this draft")
                    tavern.selectChatModel(second.id)
                    val selected = withTimeout(5_000) { tavern.state.first { !it.busy && it.connection?.id == second.id } }
                    assertEquals("Keep this draft", selected.draft)
                    assertEquals(session.summary.id, selected.active?.summary?.id)
                    assertEquals(sibling.id, keys.load().active?.id)
                    assertEquals(second.storageKey, store.open(session.summary.id).modelOverride)
                    assertEquals(second.storageKey, ModelConnection(second.address, second.model, "updated-fixture-key").storageKey)
                    assertEquals(second.apiKey, keys.load().forAddress(second.address.toString())?.apiKey)
                    assertEquals(0, firstServer.requestCount)
                    assertEquals(0, secondServer.requestCount)

                    secondServer.enqueue(stream("From the selected model."))
                    tavern.send()
                    withTimeout(5_000) {
                        tavern.state.first {
                            it.partial == null && it.active?.backup?.turns?.lastOrNull()?.content == "From the selected model."
                        }
                    }
                    val request = requireNotNull(secondServer.takeRequest(2, TimeUnit.SECONDS))
                    assertEquals("Bearer fake-key-two", request.getHeader("Authorization"))
                    val body = JSONObject(request.body.readUtf8())
                    assertEquals(second.model, body.getString("model"))
                    assertEquals("Keep this draft", body.getJSONArray("messages").getJSONObject(0).getString("content"))
                    assertEquals(0, firstServer.requestCount)

                    tavern.branchFromMessage(0)
                    val branch = withTimeout(5_000) {
                        tavern.state.first { !it.busy && it.active?.summary?.id != session.summary.id }
                    }
                    assertEquals(second.id, branch.connection?.id)
                    assertEquals(second.storageKey, store.open(requireNotNull(branch.active).summary.id).modelOverride)
                    tavern.newChat()?.join()
                    assertNull(tavern.state.value.modelOverride)
                    assertEquals(sibling.id, tavern.state.value.connection?.id)
                    tavern.open(session.summary.id)?.join()
                    assertEquals(second.id, tavern.state.value.connection?.id)

                    val backup = temporary.newFolder().toPath().resolve("fixture.zip")
                    withTimeout(5_000) { requireNotNull(tavern.export(backup, ChatExportFormat.Backup)).join() }
                    val restored = store.importBackup(backup)
                    assertNull(restored.modelOverride)
                    assertEquals("From the selected model.", restored.backup.turns.last().content)

                    tavern.configure()
                    tavern.removeConnection(second.id)
                    withTimeout(5_000) { tavern.state.first { !it.busy && it.profiles.find(second.id) == null } }
                    tavern.cancelConfiguration()
                    tavern.draft("Send after choosing a model")
                    tavern.send()
                    assertNull(tavern.state.value.connection)
                    assertEquals(ReplyAction.Send, tavern.state.value.modelRecovery?.action)
                    tavern.sendWithModel(second.id)
                    assertEquals(ReplyAction.Send, tavern.state.value.modelRecovery?.action)
                    tavern.cancelModelRecovery()
                    assertNull(tavern.state.value.modelRecovery)
                    assertEquals("Send after choosing a model", tavern.state.value.draft)
                    assertEquals(second.storageKey, store.open(session.summary.id).modelOverride)
                    assertEquals(0, firstServer.requestCount)
                    assertEquals(1, secondServer.requestCount)
                    assertEquals(2, store.open(session.summary.id).backup.turns.size)

                    firstServer.enqueue(stream("From the replacement model."))
                    tavern.send()
                    tavern.sendWithModel(first.id)
                    tavern.sendWithModel(first.id)
                    val recovered = withTimeout(5_000) {
                        tavern.state.first {
                            it.partial == null && it.active?.backup?.turns?.lastOrNull()?.content == "From the replacement model."
                        }
                    }
                    val replacement = store.open(session.summary.id)
                    assertEquals(first.storageKey, replacement.modelOverride)
                    assertEquals(sibling.id, recovered.profiles.active?.id)
                    assertEquals("", recovered.draft)
                    assertEquals(4, replacement.backup.turns.size)
                    assertEquals("Send after choosing a model", replacement.backup.turns[2].content)
                    assertEquals(1, firstServer.requestCount)
                    assertEquals(1, secondServer.requestCount)
                    val replacementRequest = requireNotNull(firstServer.takeRequest(2, TimeUnit.SECONDS))
                    assertEquals("Bearer fake-key-one", replacementRequest.getHeader("Authorization"))
                    assertEquals(first.model, JSONObject(replacementRequest.body.readUtf8()).getString("model"))
                }
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun switchingTheDefaultUsesSavedModelsAndPreservesChatOverrides() = runBlocking {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val history = listOf(ChatTurn("assistant", "Welcome to the archive."))
        val following = store.create(ChatBackup(null, history))
        val overridden = store.create(ChatBackup(null, history))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val first = ModelConnection(server.url("/v1"), "fixture-first", "fake-shared-key")
                val second = ModelConnection(first.address, "fixture-second", first.apiKey)
                val keys = TestConnections(first).apply { save(second, makeDefault = false) }
                store.writeModelOverride(overridden.summary.id, first.storageKey)
                val tavern = DesktopTavern(scope, store, keys)
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.open(overridden.summary.id)).join()
                tavern.draft("Keep the map nearby.")
                tavern.selectDefaultModel(second.id)
                val switched = withTimeout(5_000) {
                    tavern.state.first { !it.busy && it.profiles.active?.id == second.id }
                }
                assertEquals(first.id, switched.connection?.id)
                assertEquals("Keep the map nearby.", switched.draft)
                assertEquals(history, switched.active?.backup?.turns)
                assertEquals(first.storageKey, store.open(overridden.summary.id).modelOverride)
                assertEquals(listOf(second.id, first.id), keys.load().entries.map { it.id })
                assertEquals(listOf(first.apiKey, first.apiKey), keys.load().entries.map { it.apiKey })
                assertEquals(0, server.requestCount)

                val reopened = DesktopTavern(scope, store, keys)
                withTimeout(5_000) { reopened.state.first { !it.busy } }
                requireNotNull(reopened.open(following.summary.id)).join()
                assertEquals(second.id, reopened.state.value.connection?.id)
                assertNull(reopened.state.value.modelOverride)

                server.enqueue(stream("The map is here."))
                reopened.draft("Where is the map?")
                reopened.send()
                withTimeout(5_000) { reopened.state.first { it.partial == null && !it.committingMessage } }
                val request = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS))
                assertEquals("Bearer fake-shared-key", request.getHeader("Authorization"))
                assertEquals(second.model, JSONObject(request.body.readUtf8()).getString("model"))
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun switchingBackCanUseTheSavedKeyForAnInactiveAddress() = runBlocking {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val first = ModelConnection.parse("https://one.example.test/v1", "first-model", "fake-first-key")!!
        val second = "https://two.example.test/v1"
        val keys = TestConnections(first)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, store, keys)
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            tavern.configure()
            tavern.saveConnection(second, "second-model", "fake-second-key")
            withTimeout(5_000) { tavern.state.first { !it.busy && it.connection?.model == "second-model" } }
            tavern.configure()
            tavern.saveConnection(first.address.toString(), "first-new-model", "")
            val switched = withTimeout(5_000) { tavern.state.first { !it.busy && it.connection?.model == "first-new-model" } }
            assertEquals("fake-first-key", switched.connection?.apiKey)
            assertEquals("fake-second-key", switched.profiles.forAddress(second)?.apiKey)
            assertEquals(3, keys.load().entries.size)
            assertEquals("fake-first-key", switched.profiles.find(first.id)?.apiKey)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun removingSavedConnectionsKeepsTheChatAndDraftAndPersistsTheNextDefault() = runBlocking {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val history = listOf(ChatTurn("assistant", "Welcome to the archive."))
        val chat = store.create(ChatBackup(null, history))
        val next = ModelConnection.parse("https://next.example.test/v1", "next-model", "fake-next-key")!!
        val active = ModelConnection.parse("https://active.example.test/v1", "active-model", "fake-active-key")!!
        val keys = TestConnections(next).apply { save(active) }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, store, keys)
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            tavern.open(chat.summary.id)?.join()
            tavern.draft("An unsent message")
            tavern.configure()
            tavern.removeConnection(active.id)
            val updated = withTimeout(5_000) { tavern.state.first { !it.busy && it.connection?.model == next.model } }
            assertTrue(updated.configuring)
            assertEquals("An unsent message", updated.draft)
            assertEquals(history, updated.active?.backup?.turns)
            assertNull(keys.load().forAddress(active.address.toString()))
            assertEquals("fake-next-key", keys.load().active?.apiKey)

            val restarted = DesktopTavern(scope, store, keys)
            val loaded = withTimeout(5_000) { restarted.state.first { !it.busy } }
            assertEquals(next.model, loaded.connection?.model)
            restarted.configure()
            restarted.removeConnection(next.id)
            withTimeout(5_000) { restarted.state.first { !it.busy && it.connection == null } }
            assertTrue(keys.load().entries.isEmpty())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun keepsSpeakerAcrossRepliesAndReopeningWhileAllowingAOneReplyOverride() = runBlocking {
        val root = temporary.newFolder().toPath()
        val store = DesktopStorage(root.resolve("conversations"))
        val main = CharacterCards.create("Iona", "Keeps the fictional archive.", "")
        val preferred = CharacterCards.create("Arden", "Draws fictional maps.", "")
        val guest = CharacterCards.create("Tess", "Repairs fictional clocks.", "")
        store.savedCharacters.save(preferred)
        store.savedCharacters.save(guest)
        val user = ChatTurn("user", "Is the tower open?")
        val original = store.create(ChatBackup(main, listOf(user), title = "Tower"))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val tavern = DesktopTavern(
                    scope, store, TestConnections(ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")),
                )
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.open(original.summary.id)).join()
                val cards = tavern.listCharacters().filter { it.saved }.associateBy { it.name }
                val guestId = characterCardId(guest)
                requireNotNull(tavern.selectReplyCharacter(original.summary.id, cards.getValue("Tess")) {}).join()
                tavern.draft("An unsent fictional draft.")
                tavern.saveReplyCharacterForChat()
                val listed = withTimeout(5_000) {
                    tavern.state.first { !it.busy && it.active?.backup?.savedReplyCharacterIds == setOf(guestId) }
                }
                assertFalse(listed.usingPreferredSpeaker)
                assertEquals("An unsent fictional draft.", listed.draft)
                assertEquals(listOf(user), listed.active?.backup?.turns)
                tavern.clearReplyCharacter()
                store.savedCharacters.remove(cards.getValue("Tess").id)

                requireNotNull(tavern.selectReplyCharacter(original.summary.id, cards.getValue("Arden")) {}).join()
                tavern.keepReplyCharacter()
                val saved = withTimeout(5_000) { tavern.state.first { !it.busy && it.usingPreferredSpeaker } }
                assertEquals("An unsent fictional draft.", saved.draft)
                val preferredId = characterCardId(preferred)
                assertEquals(preferredId, store.open(original.summary.id).backup.preferredReplyCharacterId)
                assertEquals(0, server.requestCount)

                requireNotNull(tavern.open(original.summary.id)).join()
                assertTrue(tavern.state.value.usingPreferredSpeaker)
                assertEquals("Arden", tavern.state.value.nextSpeaker?.name)
                assertEquals("An unsent fictional draft.", tavern.state.value.draft)
                assertEquals(listOf("Tess"), tavern.state.value.active?.savedReplyCharacters?.map { it.card.chatName })

                suspend fun send(expectedSpeaker: String, expectedRules: String, answer: String) {
                    tavern.draft("Can you check the door?")
                    val before = tavern.state.value
                    val session = requireNotNull(before.active)
                    val preview = session.prompt().preview(session.backup.turns, before.draft, before.nextSpeaker).messages
                    assertTrue(preview.first().content.contains(expectedRules))
                    server.enqueue(stream(answer))
                    tavern.send()
                    val body = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8()
                    val messages = JSONObject(body).getJSONArray("messages")
                    assertEquals(preview.map { it.content }, List(messages.length()) { messages.getJSONObject(it).getString("content") })
                    val replied = withTimeout(5_000) { tavern.state.first {
                        it.partial == null && it.active?.backup?.turns?.lastOrNull()?.content == answer
                    } }
                    assertEquals(expectedSpeaker, replied.active?.backup?.turns?.last()?.speakerName)
                }

                send("Arden", "Draws fictional maps.", "The tower is open.")
                assertTrue(tavern.state.value.usingPreferredSpeaker)
                requireNotNull(tavern.selectSavedReplyCharacter(original.summary.id, guestId)).join()
                send("Tess", "Repairs fictional clocks.", "I will check the tower clock.")
                assertTrue(tavern.state.value.usingPreferredSpeaker)
                tavern.removeSavedReplyCharacter(guestId)
                withTimeout(5_000) { tavern.state.first { !it.busy && it.active?.backup?.savedReplyCharacterIds?.isEmpty() == true } }
                assertEquals(guestId, store.open(original.summary.id).backup.turns.last().replyCharacterId)
                assertTrue(tavern.state.value.usingPreferredSpeaker)
                send("Arden", "Draws fictional maps.", "I'll mark that on the map.")
                tavern.clearReplyCharacter()
                val cleared = withTimeout(5_000) { tavern.state.first { !it.busy && it.nextSpeaker == null } }
                assertNull(cleared.active?.backup?.preferredReplyCharacterId)
                val persisted = store.open(original.summary.id).backup
                assertNull(persisted.preferredReplyCharacterId)
                assertEquals(setOf(preferredId, characterCardId(guest)), persisted.replyCharacterCards.keys)
                assertEquals(3, server.requestCount)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun selectedCharacterRepliesInPlaceAndSurvivesAnEmptyFailureUntilRetried() = runBlocking {
        val root = temporary.newFolder().toPath()
        val store = DesktopStorage(root.resolve("conversations"))
        val primary = CharacterCards.create("Iona", "Keeps the fictional archive.", "")
        val guest = CharacterCards.create("Arden", "Draws fictional maps.", "Separate opening.")
        store.savedCharacters.save(guest)
        val opening = ChatTurn("assistant", "The archive is open.")
        val original = store.create(
            ChatBackup(primary, listOf(opening), title = "Archive room", memory = "The lantern is blue."),
        )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val tavern = DesktopTavern(
                    scope, store, TestConnections(ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")),
                )
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.open(original.summary.id)).join()
                val card = tavern.listCharacters().single { it.saved }
                tavern.draft("Who moved the lantern?")
                requireNotNull(tavern.selectReplyCharacter(original.summary.id, card) {}).join()
                val selection = tavern.state.value
                assertEquals("Arden", selection.nextSpeaker?.name)
                val preview = tavern.requestPreview(selection, ChatPreviewAction.Send).messages
                assertTrue(preview.first().content.contains("Draws fictional maps."))
                assertTrue(preview.first().content.contains("The lantern is blue."))
                assertFalse(preview.first().content.contains("Keeps the fictional archive."))
                assertEquals(ChatTurn("assistant", "[Speaker: Iona]\nThe archive is open."), preview[1])
                assertEquals(ChatTurn("user", "Who moved the lantern?"), preview.last())
                assertEquals(0, server.requestCount)

                fun readRequest(): List<ChatTurn> {
                    val body = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8()
                    val messages = JSONObject(body).getJSONArray("messages")
                    return List(messages.length()) { index ->
                        val message = messages.getJSONObject(index)
                        ChatTurn(message.getString("role"), message.getString("content"))
                    }
                }

                server.enqueue(MockResponse().setResponseCode(401))
                tavern.send()
                assertEquals(preview, readRequest())
                withTimeout(5_000) { tavern.state.first { it.partial == null && it.feedback != null } }
                assertEquals("Arden", tavern.state.value.nextSpeaker?.name)
                assertEquals(listOf(opening, ChatTurn("user", "Who moved the lantern?")), store.open(original.summary.id).backup.turns)

                server.enqueue(stream("I carried it upstairs."))
                tavern.send(ReplyAction.Retry)
                assertEquals(preview, readRequest())
                val replied = withTimeout(5_000) { tavern.state.first {
                    it.partial == null && it.active?.backup?.turns?.lastOrNull()?.content == "I carried it upstairs."
                } }
                assertNull(replied.nextSpeaker)
                val guestId = characterCardId(guest)
                val firstReply = ChatTurn("assistant", "I carried it upstairs.", "Arden", replyCharacterId = guestId)
                assertEquals(firstReply, replied.active?.backup?.turns?.last())
                assertArrayEquals(primary, store.open(original.summary.id).backup.originalCard)
                assertEquals(1, store.list().size)

                tavern.draft("This is an unsent fictional draft.")
                requireNotNull(tavern.selectSavedReplyCharacter(original.summary.id, guestId)).join()
                server.enqueue(stream("It is beside the window now."))
                tavern.send(ReplyAction.Next)
                val nextRequest = readRequest()
                assertTrue(nextRequest.any { "[Speaker: Arden]\nI carried it upstairs." in it.content })
                assertTrue(nextRequest.last().content.startsWith("Advance the scene"))
                assertFalse(nextRequest.any { "This is an unsent fictional draft." in it.content })
                val next = withTimeout(5_000) { tavern.state.first {
                    it.partial == null && it.active?.backup?.turns?.lastOrNull()?.content == "It is beside the window now."
                } }
                assertNull(next.nextSpeaker)
                assertEquals("Arden", next.active?.backup?.turns?.last()?.speakerName)
                assertEquals("This is an unsent fictional draft.", next.draft)
                assertEquals(opening, next.active?.backup?.turns?.first())

                val active = requireNotNull(next.active)
                assertEquals(setOf(guestId), active.backup.replyCharacterCards.keys)
                assertArrayEquals(guest, active.backup.replyCharacterCards.getValue(guestId))
                val backup = root.resolve("Archive room backup.zip")
                Files.newOutputStream(backup).use {
                    ChatBackups.write(it, active.backup.copy(title = "Restored archive"))
                }
                store.savedCharacters.remove(card.id)
                requireNotNull(tavern.importConversation(backup)).join()
                val copy = requireNotNull(tavern.state.value.active)
                assertEquals("Restored archive", copy.summary.title)
                assertArrayEquals(primary, copy.backup.originalCard)
                assertEquals(guestId, copy.backup.turns.last().replyCharacterId)
                requireNotNull(tavern.open(copy.summary.id)).join()

                val editedGuest = CharacterCards.create("Arden", "Catalogs fictional stars.", "")
                store.savedCharacters.save(editedGuest)
                val newestFirst = copy.backup.turns.asReversed().asSequence()
                assertEquals(
                    listOf(RecentReplySpeaker(guestId, "Arden", "It is beside the window now.")),
                    recentReplySpeakers(newestFirst),
                )
                assertEquals(
                    listOf(
                        RecentReplySpeaker(characterCardId(editedGuest), "Arden", "The stars are out."),
                        RecentReplySpeaker(guestId, "Arden", "It is beside the window now."),
                    ),
                    recentReplySpeakers(sequenceOf(
                        ChatTurn("assistant", "The stars are out.", "Arden", replyCharacterId = characterCardId(editedGuest)),
                        ChatTurn("assistant", "Signed without a card.", "Arden"),
                    ) + newestFirst),
                )
                val requestCount = server.requestCount
                val draft = "Keep this fictional draft."
                tavern.draft(draft)
                requireNotNull(tavern.selectSavedReplyCharacter(copy.summary.id, guestId)).join()
                val reused = tavern.state.value
                val reusedChat = requireNotNull(reused.active)
                val reusedPreview = reusedChat.prompt().preview(reusedChat.backup.turns, reused.draft, reused.nextSpeaker).messages
                assertEquals(copy.backup.turns, reusedChat.backup.turns)
                assertEquals(draft, reused.draft)
                assertTrue(reusedPreview.first().content.contains("Draws fictional maps."))
                assertFalse(reusedPreview.first().content.contains("Catalogs fictional stars."))
                assertEquals(requestCount, server.requestCount)
                val otherCard = Files.write(root.resolve("Other speaker.json"), editedGuest)
                requireNotNull(tavern.selectReplyCharacter(copy.summary.id, otherCard) {}).join()
                val selected = tavern.state.value
                val sendPreview = tavern.requestPreview(selected, ChatPreviewAction.Send)
                assertTrue(sendPreview.messages.first().content.contains("Catalogs fictional stars."))
                val regeneratePreview = tavern.requestPreview(selected, ChatPreviewAction.Regenerate)
                assertEquals(requestCount, server.requestCount)
                assertEquals(selected, tavern.state.value)

                server.enqueue(stream("The lantern is by the window."))
                tavern.send(ReplyAction.Regenerate)
                val regeneratedRequest = readRequest()
                assertEquals(regeneratePreview.messages, regeneratedRequest)
                assertTrue(regeneratedRequest.first().content.contains("Draws fictional maps."))
                assertFalse(regeneratedRequest.first().content.contains("Keeps the fictional archive."))
                assertFalse(regeneratedRequest.any { "It is beside the window now." in it.content })
                val regenerated = withTimeout(5_000) { tavern.state.first {
                    it.partial == null && it.active?.backup?.turns?.lastOrNull()?.content == "The lantern is by the window."
                } }.active!!
                assertEquals(guestId, regenerated.backup.turns.last().replyCharacterId)
                assertEquals(List(2) { guestId }, regenerated.backup.versionsAt(regenerated.backup.turns.lastIndex).map { it.replyCharacterId })

                val continuePreview = tavern.requestPreview(tavern.state.value, ChatPreviewAction.Continue)
                server.enqueue(stream(" I left it there."))
                tavern.send(ReplyAction.Continue)
                val continuedRequest = readRequest()
                assertEquals(continuePreview.messages, continuedRequest)
                assertTrue(continuedRequest.first().content.contains("Draws fictional maps."))
                assertTrue(continuedRequest.last().content.contains("marked speaker's voice"))
                val continued = withTimeout(5_000) { tavern.state.first {
                    it.partial == null && it.active?.backup?.turns?.lastOrNull()?.content == "The lantern is by the window. I left it there."
                } }.active!!
                assertEquals(guestId, continued.backup.turns.last().replyCharacterId)
                assertArrayEquals(guest, continued.backup.replyCharacterCards.getValue(guestId))

                requireNotNull(tavern.open(original.summary.id)).join()
                val defaultPreview = active.prompt().preview(active.backup.turns, next.draft).messages
                assertTrue(defaultPreview.first().content.contains("Keeps the fictional archive."))
                server.enqueue(stream("I see it now."))
                tavern.send()
                assertEquals(defaultPreview, readRequest())
                val restored = withTimeout(5_000) { tavern.state.first {
                    it.partial == null && it.active?.backup?.turns?.lastOrNull()?.content == "I see it now."
                } }.active
                assertEquals(ChatTurn("assistant", "I see it now."), restored?.backup?.turns?.last())
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun singleChatImportCanBeCancelledAndConfirmUsesTheReviewedSnapshot() = runBlocking {
        val root = temporary.newFolder().toPath()
        val store = DesktopStorage(root.resolve("conversations"))
        val card = """
            {"spec":"chara_card_v3","spec_version":"3.0","data":{
                "name":"Iona Vale","nickname":"Iona","description":"Draws fictional maps.","first_mes":"The archive is open."
            }}
        """.trimIndent().encodeToByteArray()
        store.savedCharacters.save(card)
        val transcript = """
            {"user_name":"unused","character_name":"unused","chat_metadata":{}}
            {"is_user":true,"mes":"Where is the fictional map?"}
            {"name":"IONA","is_user":false,"mes":"By the copper lamp."}
        """.trimIndent()
        val file = Files.writeString(root.resolve("Fictional map.jsonl"), transcript)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, store, TestConnections())
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            var opened = 0

            requireNotNull(tavern.importConversations(listOf(file), reviewBeforeImport = true) { opened++ }).join()
            val cancelled = requireNotNull(tavern.state.value.pendingChatImport)
            assertEquals("Fictional map", cancelled.preview.title)
            assertEquals("Iona Vale", cancelled.preview.card?.name)
            assertTrue(cancelled.preview.matchedSavedCard)
            assertEquals("By the copper lamp.", cancelled.preview.recentMessages.last().excerpt)
            assertTrue(store.list().isEmpty())
            assertEquals(0, opened)
            tavern.dismissChatImport(cancelled)
            assertNull(tavern.state.value.pendingChatImport)
            assertTrue(store.list().isEmpty())

            requireNotNull(tavern.importConversations(listOf(file), reviewBeforeImport = true) { opened++ }).join()
            val pending = requireNotNull(tavern.state.value.pendingChatImport)
            assertNull(tavern.confirmChatImport(cancelled))
            Files.writeString(file, """{"is_user":true,"mes":"This file has changed."}""")
            requireNotNull(tavern.confirmChatImport(pending)).join()

            assertNull(tavern.state.value.pendingChatImport)
            assertEquals(1, opened)
            val saved = store.open(store.list().single().id)
            assertEquals(pending.preview.backup.turns, saved.backup.turns)
            assertArrayEquals(card, saved.backup.originalCard)
            assertEquals("IONA", saved.backup.turns.last().speakerName)
            assertEquals(saved.summary.id, tavern.state.value.active?.summary?.id)

            val arden = CharacterCards.create("Arden", "Carries a fictional compass.", "")
            store.savedCharacters.save(arden)
            val group = Files.writeString(root.resolve("Fictional group.jsonl"), transcript + "\n" +
                """{"name":"Arden","is_user":false,"mes":"The compass points west."}""")
            requireNotNull(tavern.importConversations(listOf(group), reviewBeforeImport = true)).join()
            val groupPreview = requireNotNull(tavern.state.value.pendingChatImport)
            assertNull(groupPreview.preview.card)
            assertEquals(mapOf("iona" to characterCardId(card), "arden" to characterCardId(arden)), groupPreview.preview.groupAssignments)
            requireNotNull(tavern.confirmChatImport(groupPreview)).join()
            val savedGroup = requireNotNull(tavern.state.value.active)
            assertEquals(setOf("Iona", "Arden"), savedGroup.savedReplyCharacters.map { it.card.chatName }.toSet())
            assertEquals(groupPreview.preview.backup.replyRoundOrder, store.open(savedGroup.summary.id).backup.replyRoundOrder)
            val request = tavern.requestPreview(tavern.state.value, ChatPreviewAction.Send)
            assertTrue(request.messages.first().content.contains("Draws fictional maps."))
            tavern.draft("@Arden: Where does the compass point?")
            val addressed = tavern.requestPreview(tavern.state.value, ChatPreviewAction.Send)
            assertTrue(addressed.messages.first().content.contains("Carries a fictional compass."))

            store.savedCharacters.save(CharacterCards.create("Iona", "Keeps a different fictional archive.", "Welcome."))
            Files.writeString(file, transcript)
            requireNotNull(tavern.importConversations(listOf(file), reviewBeforeImport = true)).join()
            val ambiguous = requireNotNull(tavern.state.value.pendingChatImport)
            assertFalse(ambiguous.preview.matchedSavedCard)
            assertNull(ambiguous.preview.card)
            assertEquals(setOf(saved.summary.id, savedGroup.summary.id), store.list().map { it.id }.toSet())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun attachesAMissingWorldBookDuringChatImportAndUsesItInTheNextReply() = runBlocking {
        val root = temporary.newFolder().toPath()
        val store = DesktopStorage(root.resolve("conversations"))
        val transcript = Files.writeString(root.resolve("Fictional archive.jsonl"), """
            {"chat_metadata":{"world_info":"Fictional atlas"}}
            {"name":"Mira","is_user":true,"mes":"Where is the archive?"}
            {"name":"Archivist","is_user":false,"mes":"Through the painted door."}
        """.trimIndent())
        val invalid = Files.writeString(root.resolve("Invalid.json"), "{}")
        val book = Files.writeString(root.resolve("Fictional atlas.json"), """
            {"entries":{"0":{"key":["atlas"],"content":"The atlas has a copper cover."}}}
        """.trimIndent())
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val tavern = DesktopTavern(scope, store, TestConnections(ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")))
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.importConversations(listOf(transcript), reviewBeforeImport = true)).join()
                val missing = requireNotNull(tavern.state.value.pendingChatImport)
                assertEquals("Fictional atlas", missing.preview.unresolvedWorldBookName)
                assertNull(missing.preview.backup.worldInfo)

                requireNotNull(tavern.selectChatImportWorldBook(missing, invalid)).join()
                assertSame(missing, tavern.state.value.pendingChatImport)
                assertEquals(chatImportWorldBookError(), tavern.state.value.feedback)

                requireNotNull(tavern.selectChatImportWorldBook(missing, book)).join()
                val selected = requireNotNull(tavern.state.value.pendingChatImport)
                assertEquals(listOf("Fictional atlas"), selected.preview.worldBooks)
                requireNotNull(tavern.selectChatImportWorldBook(selected, null)).join()
                val cleared = requireNotNull(tavern.state.value.pendingChatImport)
                assertNull(cleared.preview.backup.worldInfo)
                assertEquals("Fictional atlas", cleared.preview.unresolvedWorldBookName)
                assertTrue(store.list().isEmpty())

                requireNotNull(tavern.selectChatImportWorldBook(cleared, book)).join()
                val reviewed = requireNotNull(tavern.state.value.pendingChatImport)
                assertEquals(missing.preview.backup.turns, reviewed.preview.backup.turns)
                Files.delete(book)
                requireNotNull(tavern.confirmChatImport(reviewed)).join()
                val imported = requireNotNull(tavern.state.value.active)
                assertEquals("Fictional atlas", store.open(imported.summary.id).backup.worldInfo?.name)
                assertTrue(store.savedWorldBooks.load().isEmpty())
                assertEquals(0, server.requestCount)

                server.enqueue(stream("I’ll bring it to you."))
                tavern.draft("Can I see the atlas?")
                tavern.send()
                val request = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8()
                val messages = JSONObject(request).getJSONArray("messages")
                assertTrue((0 until messages.length()).any {
                    messages.getJSONObject(it).getString("content").contains("The atlas has a copper cover.")
                })
                val replied = withTimeout(5_000) {
                    tavern.state.first { state -> state.active?.backup?.turns?.lastOrNull()?.content == "I’ll bring it to you." }
                }
                assertEquals(imported.summary.id, replied.active?.summary?.id)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun chatImportCardSelectionChangesTheNextPromptAndPreservesTheTranscript() = runBlocking {
        val root = temporary.newFolder().toPath()
        val store = DesktopStorage(root.resolve("conversations"))
        store.savedCharacters.save(CharacterCards.create("Ari", "Draws fictional maps.", "Welcome."))
        val card = CharacterCards.create("Iona", "Keeps the fictional atlas.", "This greeting should stay in the card.")
        val cardFile = Files.write(root.resolve("Iona.json"), card)
        val invalid = Files.writeString(root.resolve("Invalid card.json"), "{}")
        val transcript = Files.writeString(root.resolve("Fictional crossing.jsonl"), """
            {"name":"Mira","is_user":true,"mes":"Where is the fictional ferry?"}
            {"name":"Neri","is_user":false,"mes":"Across the cove."}
            {"name":"Neri","is_user":false,"mes":"Follow the silver bells.","swipe_id":1,"swipes":["Follow the blue flags.","Follow the silver bells."]}
        """.trimIndent())
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val tavern = DesktopTavern(
                    scope, store, TestConnections(ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")),
                )
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.importConversations(listOf(transcript), reviewBeforeImport = true)).join()
                val original = requireNotNull(tavern.state.value.pendingChatImport)
                assertTrue(original.preview.canChooseCard)
                assertNull(original.preview.card)

                requireNotNull(tavern.selectChatImportCard(original, tavern.listCharacters().single())).join()
                val selected = requireNotNull(tavern.state.value.pendingChatImport)
                assertEquals("Ari", selected.preview.card?.name)
                requireNotNull(tavern.selectChatImportCard(selected, invalid)).join()
                assertSame(selected, tavern.state.value.pendingChatImport)
                assertEquals(chatImportCardError(), tavern.state.value.feedback)
                requireNotNull(tavern.clearChatImportCard(selected)).join()
                val cleared = requireNotNull(tavern.state.value.pendingChatImport)
                assertNull(cleared.preview.card)
                assertTrue(store.list().isEmpty())
                assertNull(tavern.confirmChatImport(selected))

                requireNotNull(tavern.selectChatImportCard(cleared, cardFile)).join()
                val reviewed = requireNotNull(tavern.state.value.pendingChatImport)
                assertEquals("Iona", reviewed.preview.card?.name)
                Files.delete(cardFile)
                requireNotNull(tavern.confirmChatImport(reviewed)).join()

                val saved = store.open(store.list().single().id)
                assertEquals(original.preview.backup.turns, saved.backup.turns)
                assertEquals(listOf("Mira", "Neri", "Neri"), saved.backup.turns.map(ChatTurn::speakerName))
                assertEquals(original.preview.backup.alternatives, saved.backup.alternatives)
                assertArrayEquals(card, saved.backup.originalCard)
                assertEquals("Mira", saved.backup.userName)
                tavern.draft("Show me the route.")
                val preview = tavern.requestPreview(tavern.state.value, ChatPreviewAction.Send).messages
                assertTrue(preview.first().content.contains("Keeps the fictional atlas."))
                assertFalse(preview.any { it.content.contains("This greeting should stay in the card.") })
                assertTrue(preview.any { it.content.contains("[Speaker: Neri]\nAcross the cove.") })
                server.enqueue(stream("The fictional ferry is ready."))
                tavern.send()
                val body = requireNotNull(server.takeRequest(5, TimeUnit.SECONDS)).body.readUtf8()
                val messages = JSONObject(body).getJSONArray("messages")
                assertEquals(preview.map(ChatTurn::content), List(messages.length()) { messages.getJSONObject(it).getString("content") })
                val finished = withTimeout(5_000) { tavern.state.first {
                    it.partial == null && it.active?.backup?.turns?.lastOrNull()?.content == "The fictional ferry is ready."
                } }
                assertEquals(saved.summary.id, finished.active?.summary?.id)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun latestMigrationSurvivesRestartAndFollowsSuccessfulImportAndRestoreOrder() = runBlocking {
        val root = temporary.newFolder().toPath()
        val chats = root.resolve("conversations")
        val first = Files.writeString(root.resolve("Fictional Beacon.jsonl"), """{"is_user":true,"mes":"A fictional beacon."}""")
        val second = Files.writeString(root.resolve("Fictional Coast.jsonl"), """{"is_user":true,"mes":"A fictional coast."}""")
        val invalid = Files.writeString(root.resolve("Fictional broken.jsonl"), "Not a chat.")
        val otherInvalid = Files.writeString(root.resolve("Fictional rejected.jsonl"), "Also not a chat.")
        val archive = root.resolve("Fictional library.zip")
        Files.newOutputStream(archive).use { file ->
            ChatLibrary.write(file, listOf(LibraryChat(5000, archived = true))) {
                ChatBackup(null, listOf(ChatTurn("user", "A fictional map.")), title = "Archived map")
            }
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val storage = DesktopStorage(chats)
            val tavern = DesktopTavern(scope, storage, TestConnections())
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            requireNotNull(tavern.importConversations(listOf(first, second))).join()
            val batchIds = requireNotNull(tavern.state.value.chatImportResult).importedIds
            assertEquals(2, batchIds.size)
            assertEquals(batchIds, tavern.state.value.lastMigratedChatIds)
            tavern.dismissChatImportResult()
            requireNotNull(tavern.importConversations(listOf(invalid, otherInvalid))).join()
            assertEquals(0, tavern.state.value.chatImportResult?.added)
            assertEquals(batchIds, tavern.state.value.lastMigratedChatIds)
            tavern.dismissChatImportResult()

            val reopenedStorage = DesktopStorage(chats)
            val reopened = DesktopTavern(scope, reopenedStorage, TestConnections())
            val loaded = withTimeout(5_000) { reopened.state.first { !it.busy } }
            assertEquals(batchIds, loaded.lastMigratedChatIds)
            assertNull(loaded.chatImportResult)
            Files.setLastModifiedTime(chats.resolve("restored-chat-ids.txt"), FileTime.fromMillis(System.currentTimeMillis() + 60_000))

            requireNotNull(reopened.importConversation(archive)).join()
            requireNotNull(reopened.confirmLibraryRestore()).join()
            val archived = reopenedStorage.list().single { it.title == "Archived map" }
            assertTrue(archived.isArchived)
            assertEquals(setOf(archived.id), DesktopStorage(chats).lastMigratedChatIds())

            requireNotNull(reopened.importConversations(listOf(first), reviewBeforeImport = true)).join()
            val single = requireNotNull(reopened.state.value.pendingChatImport)
            requireNotNull(reopened.confirmChatImport(single)).join()
            val singleId = requireNotNull(reopened.state.value.active).summary.id
            assertFalse(singleId in batchIds)
            assertEquals(setOf(singleId), reopened.state.value.lastMigratedChatIds)
            assertEquals(setOf(singleId), DesktopStorage(chats).lastMigratedChatIds())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun batchReviewKeepsPerFileRoleCardChoicesAndRejectsChangedMatches() = runBlocking {
        val root = temporary.newFolder().toPath()
        val store = DesktopStorage(root.resolve("conversations"))
        val iona = CharacterCards.create("Iona", "Draws fictional maps.", "Welcome.")
        val arden = CharacterCards.create("Arden", "Keeps fictional maps.", "Welcome.")
        store.savedCharacters.save(iona)
        store.savedCharacters.save(arden)
        fun transcript(speaker: String, avatar: String? = null) = JSONObject()
            .put("name", speaker).put("is_user", false).put("mes", "The fictional atlas is open.")
            .put("original_avatar", avatar).toString()

        val first = Files.writeString(root.resolve("Blue map.jsonl"), transcript("Iona"))
        val second = Files.writeString(root.resolve("Red map.jsonl"), transcript("Arden"))
        val group = Files.writeString(root.resolve("Group map.jsonl"), listOf(
            transcript("Iona", "iona.png"),
            transcript("Arden", "arden.png"),
            transcript("Fictional guide", "guide.png"),
        ).joinToString("\n"))
        val ambiguous = Files.writeString(root.resolve("Shared nickname.jsonl"), listOf(
            transcript("Iona", "iona.png"),
            transcript("Iona", "other-iona.png"),
        ).joinToString("\n"))
        val files = listOf(first, second, group, ambiguous)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, store, TestConnections())
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            requireNotNull(tavern.importConversations(files, reviewBeforeImport = true)).join()
            val reviewed = requireNotNull(tavern.state.value.chatImportBatch)
            assertEquals(listOf("Iona", "Arden", null, null), reviewed.files.map { it.matchedCard?.name })
            assertTrue(requireNotNull(reviewed.files[3].matchedGroup).cards.isEmpty())
            val reviewedGroup = requireNotNull(reviewed.files[2].matchedGroup)
            assertEquals(3, reviewedGroup.speakerCount)
            assertEquals(listOf("Iona", "Arden"), reviewedGroup.cards.map { it.name })
            assertTrue(store.list().isEmpty())

            requireNotNull(tavern.confirmChatImportBatch(reviewed, setOf(0, 1, 2))).join()
            val chats = store.list().associate { it.title to store.open(it.id).backup }
            assertArrayEquals(iona, chats.getValue("Blue map").originalCard)
            assertArrayEquals(arden, chats.getValue("Red map").originalCard)
            val importedGroup = chats.getValue("Group map")
            assertNull(importedGroup.originalCard)
            val ionaSnapshot = ReplyCharacterCard.from(iona).id
            val ardenSnapshot = ReplyCharacterCard.from(arden).id
            assertEquals(ionaSnapshot, importedGroup.preferredReplyCharacterId)
            assertEquals(listOf(ionaSnapshot, ardenSnapshot), importedGroup.replyRoundOrder)
            assertEquals(listOf(ionaSnapshot, ardenSnapshot, null), importedGroup.turns.map { it.replyCharacterId })
            assertEquals(listOf("Iona", "Arden", "Fictional guide"), importedGroup.turns.map { it.speakerName })
            assertEquals("Iona", chats.getValue("Blue map").turns.single().speakerName)
            assertEquals("Arden", chats.getValue("Red map").turns.single().speakerName)
            tavern.dismissChatImportResult()

            requireNotNull(tavern.importConversations(files, reviewBeforeImport = true)).join()
            val withMatchesOff = requireNotNull(tavern.state.value.chatImportBatch)
            requireNotNull(tavern.confirmChatImportBatch(withMatchesOff, setOf(0, 2), useMatchedCards = false)).join()
            val withoutMatches = requireNotNull(tavern.state.value.chatImportResult).importedIds
                .map(store::open).associate { it.summary.title to it.backup }
            val freeChat = withoutMatches.getValue("Blue map")
            assertNull(freeChat.originalCard)
            assertEquals("Iona", freeChat.turns.single().speakerName)
            val groupWithoutMatches = withoutMatches.getValue("Group map")
            assertTrue(groupWithoutMatches.savedReplyCharacterIds.isEmpty())
            assertEquals(importedGroup.turns.map { it.copy(replyCharacterId = null) }, groupWithoutMatches.turns)
            tavern.dismissChatImportResult()

            requireNotNull(tavern.importConversations(files, reviewBeforeImport = true)).join()
            val stale = requireNotNull(tavern.state.value.chatImportBatch)
            Files.writeString(first, transcript("Arden"))
            store.savedCharacters.remove(requireNotNull(stale.files[1].matchedCard).cardId)
            requireNotNull(tavern.confirmChatImportBatch(stale, setOf(0, 1, 2))).join()
            assertEquals(
                ChatImportResult<UUID>(emptySet(), listOf(
                    ChatImportFailure("Blue map.jsonl", ChatImportIssue.ReviewedMatchChanged),
                    ChatImportFailure("Red map.jsonl", ChatImportIssue.ReviewedMatchChanged),
                    ChatImportFailure("Group map.jsonl", ChatImportIssue.ReviewedMatchChanged),
                )),
                tavern.state.value.chatImportResult,
            )
            assertEquals(5, store.list().size)
            tavern.dismissChatImportResult()

            requireNotNull(tavern.importConversations(files, reviewBeforeImport = true)).join()
            val changedGroup = requireNotNull(tavern.state.value.chatImportBatch)
            assertEquals(listOf("Iona"), changedGroup.files[2].matchedGroup?.cards?.map { it.name })
            Files.writeString(group, listOf(
                transcript("Arden", "arden.png"),
                transcript("Fictional guide", "guide.png"),
                transcript("Fictional visitor", "visitor.png"),
            ).joinToString("\n"))
            requireNotNull(tavern.confirmChatImportBatch(changedGroup, setOf(2))).join()
            assertEquals(
                ChatImportResult<UUID>(emptySet(), listOf(ChatImportFailure("Group map.jsonl", ChatImportIssue.ReviewedMatchChanged))),
                tavern.state.value.chatImportResult,
            )
            assertEquals(5, store.list().size)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun batchImportsKeepTheSourceAndReportFilesThatNeedAttention() = runBlocking {
        val root = temporary.newFolder().toPath()
        val store = DesktopStorage(root.resolve("conversations"))
        val card = CharacterCards.create("Iona", "Keeps fictional maps.", "The archive is open.")
        val source = store.create(
            ChatBackup(
                card, listOf(ChatTurn("assistant", "The archive is open.")), title = "Original",
                userName = "Mira", userPersona = "A fictional visitor.",
                worldInfo = WorldInfo.create("Archive lore"), replyInstructions = "Use short sentences.",
            ),
        )
        val first = Files.writeString(root.resolve("Blue map.jsonl"), """
            {"is_user":true,"mes":"Where is the map?"}
            {"name":"Iona","is_user":false,"mes":"On the desk.","swipe_id":1,"swipes":["Upstairs.","On the desk."]}
        """.trimIndent())
        val second = Files.writeString(root.resolve("Red map.jsonl"), """{"is_user":true,"mes":"Is the map folded?"}""")
        val invalid = Files.writeString(root.resolve("Unreadable.jsonl"), "an unrelated document")
        val library = root.resolve("Whole library.zip")
        store.exportLibrary(library)
        val chatZip = root.resolve("Individual chat.zip")
        val zipBackup = ChatBackup(null, listOf(ChatTurn("user", "Is the door open?")), title = "Door")
        Files.newOutputStream(chatZip).use { ChatBackups.write(it, zipBackup) }

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, store, TestConnections())
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            requireNotNull(tavern.open(source.summary.id)).join()
            tavern.draft("Keep my fictional draft.")
            val failures = listOf(
                ChatImportFailure("Unreadable.jsonl", ChatImportIssue.ReadFailed),
                ChatImportFailure("Whole library.zip", ChatImportIssue.LibraryBackup),
            )

            val mixed = listOf(first, invalid, library, chatZip, first, second)
            requireNotNull(tavern.importConversations(mixed, reviewBeforeImport = true)).join()
            val cancelled = requireNotNull(tavern.state.value.chatImportBatch)
            assertEquals(mixed.distinct().map { it.fileName.toString() }, cancelled.files.map { it.filename })
            tavern.dismissChatImportBatch(cancelled)
            assertNull(tavern.state.value.chatImportBatch)
            assertEquals(listOf(source.summary.id), store.list().map(SessionSummary::id))

            requireNotNull(tavern.importConversations(mixed, reviewBeforeImport = true)).join()
            val batch = requireNotNull(tavern.state.value.chatImportBatch)
            assertNull(tavern.confirmChatImportBatch(cancelled, setOf(0)))
            assertNull(tavern.confirmChatImportBatch(batch, emptySet()))
            requireNotNull(tavern.confirmChatImportBatch(batch, setOf(0, 1, 2, 3))).join()
            assertNull(tavern.state.value.chatImportBatch)
            assertNull(tavern.state.value.libraryRestore)
            val firstBatch = store.list().associateBy { it.title }
            assertEquals(setOf("Original", "Blue map", "Door"), firstBatch.keys)
            assertEquals(
                ChatImportResult(setOf(firstBatch.getValue("Blue map").id, firstBatch.getValue("Door").id), failures),
                tavern.state.value.chatImportResult,
            )
            assertNull(store.open(firstBatch.getValue("Blue map").id).backup.originalCard)
            assertEquals(zipBackup.turns, store.open(firstBatch.getValue("Door").id).backup.turns)
            tavern.dismissChatImportResult()

            requireNotNull(tavern.importConversations(listOf(first, second), withCurrentCard = true, reviewBeforeImport = true)).join()
            val characterBatch = requireNotNull(tavern.state.value.chatImportBatch)
            assertEquals("Iona", characterBatch.cardName)
            requireNotNull(tavern.confirmChatImportBatch(characterBatch, setOf(0, 1))).join()
            val added = store.list().filter { it.id !in firstBatch.values.map(SessionSummary::id) }
                .map { store.open(it.id) }
            assertEquals(setOf("Blue map", "Red map"), added.map { it.summary.title }.toSet())
            assertEquals(ChatImportResult(added.map { it.summary.id }.toSet(), emptyList()), tavern.state.value.chatImportResult)
            for (chat in added) {
                assertArrayEquals(card, chat.backup.originalCard)
                assertEquals("Mira", chat.backup.userName)
                assertEquals("A fictional visitor.", chat.backup.userPersona)
                assertEquals("Use short sentences.", chat.backup.replyInstructions)
                assertEquals("Archive lore", chat.backup.worldInfo?.name)
                assertEquals("user", chat.backup.turns.first().role)
            }
            assertEquals(listOf("Upstairs.", "On the desk."), added.single { it.summary.title == "Blue map" }.backup.alternatives[1])
            assertEquals(source.summary.id, tavern.state.value.active?.summary?.id)
            assertEquals("Keep my fictional draft.", tavern.state.value.draft)
            assertEquals(source.backup.turns, store.open(source.summary.id).backup.turns)
            tavern.dismissChatImportResult()
            assertNull(tavern.state.value.chatImportResult)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun recoversImportedGroupSpeakersWithExplicitCardChoices() = runBlocking<Unit> {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val arrival = ChatImports.readSillyTavern(
            """
            {"is_user":false,"name":"Night Guide","mes":"Follow the lights."}
            {"is_user":true,"name":"Mira","mes":"Which door is open?"}
            {"is_user":false,"name":"Iona","mes":"Use the brass key."}
            """.trimIndent().byteInputStream(), "Fictional group.jsonl",
        )
        val source = store.create(arrival)
        val guide = JSONObject(CharacterCards.create("Moth Archivist", "Keeps an imaginary map.", "").decodeToString())
            .put("spec", "chara_card_v3").put("spec_version", "3.0")
        guide.getJSONObject("data").put("nickname", "Night Guide")
        val selectedIona = CharacterCards.create("Iona", "Runs the fictional lighthouse.", "")
        store.savedCharacters.importCards(
            listOf(guide.toString().encodeToByteArray(), selectedIona, CharacterCards.create("Iona", "Collects fictional stamps.", "")),
        ) { it }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, store, TestConnections())
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            requireNotNull(tavern.open(source.summary.id)).join()
            tavern.draft("Keep this fictional draft.")
            assertEquals(listOf("Iona", "Night Guide"), historicalSpeakerNames(arrival.turns.asReversed(), emptyList()))
            val matches = speakerCardsByName(tavern.listCharacters())
            assertEquals("Moth Archivist", matches.getValue("night guide").single().name)
            assertEquals(2, matches.getValue("iona").size)
            val chosen = matches.getValue("iona").single { it.descriptionPreview == "Runs the fictional lighthouse." }
            val done = CompletableDeferred<Unit>()
            requireNotNull(tavern.saveHistoricalSpeakers(listOf(chosen, matches.getValue("night guide").single())) {
                done.complete(Unit)
            }).join()
            assertTrue(done.isCompleted)
            val stored = store.open(source.summary.id)
            assertEquals(arrival.turns, stored.backup.turns)
            assertEquals(setOf("Iona", "Night Guide"), stored.savedReplyCharacters.map { it.card.chatName }.toSet())
            assertTrue(historicalSpeakerNames(arrival.turns.asReversed(), stored.savedReplyCharacters.map { it.card }).isEmpty())
            assertNull(tavern.state.value.nextSpeaker)
            assertEquals("Keep this fictional draft.", tavern.state.value.draft)
            requireNotNull(tavern.selectSavedReplyCharacter(source.summary.id, characterCardId(selectedIona))).join()
            val preview = tavern.requestPreview(tavern.state.value, ChatPreviewAction.Send)
            assertTrue(preview.messages.first().content.contains("Runs the fictional lighthouse."))
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun startsAGroupFromSavedAndRecentCardsWithoutSendingAnOpening() = runBlocking<Unit> {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val host = CharacterCards.create("Pip", "Guards a fictional observatory.", "Welcome to the observatory.")
        val hostOpening = ChatTurn("assistant", "Welcome to the observatory.")
        val source = store.create(ChatBackup(host, listOf(hostOpening)))
        val guest = JSONObject(CharacterCards.create("Moth Archivist", "Keeps a fictional sky atlas.", "Welcome to the library.").decodeToString())
            .put("spec", "chara_card_v3").put("spec_version", "3.0")
        guest.getJSONObject("data").put("nickname", "Night Guide")
            .put("group_only_greetings", org.json.JSONArray(listOf("{{char}} shows {{user}} the atlas. {{group}} listen.")))
        val guestBytes = guest.toString().encodeToByteArray()
        store.savedCharacters.save(guestBytes)
        val player = UserRole("Mira", "Draws fictional star charts.")
        store.savedUserRoles.save(player)
        store.savedUserRoles.setDefault(player)
        val atlas = WorldInfo.create("Fictional sky atlas").withEntry(null, WorldInfoEntryDetails(
            "Lantern", listOf("atlas"), "A fictional blue lantern marks the atlas shelf.", true, false,
        ))
        val book = store.savedWorldBooks.save("Sky atlas", atlas).single()
        val observatory = WorldInfo.create("Fictional observatory guide").withEntry(null, WorldInfoEntryDetails(
            "Staircase", listOf("atlas"), "A fictional silver staircase leads to the atlas room.", true, false,
        ))
        val guide = store.savedWorldBooks.save("Observatory guide", observatory).first { it.name == "Observatory guide" }
        val preset = GenerationPreset("Fictional notes", GenerationSettings(temperature = 0.45, maxOutputTokens = 750))
        store.savedGenerationPresets.save(preset)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val connection = ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")
                val openingModel = ModelConnection(server.url("/v1"), "fixture-opening", "synthetic-test-key")
                val connections = TestConnections(connection).apply { save(openingModel, makeDefault = false) }
                val tavern = DesktopTavern(scope, store, connections)
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.open(source.summary.id)).join()
                val draft = "Keep my fictional observatory draft."
                tavern.draft(draft)
                val defaults = GenerationSettings(temperature = 0.25, maxOutputTokens = 512)
                tavern.changeNewChatGeneration(defaults) {}
                withTimeout(5_000) { tavern.state.first { !it.busy && it.newChatGeneration == defaults } }
                val library = tavern.listCharacters()
                val saved = library.single { it.saved }
                val recent = library.single { !it.saved }

                requireNotNull(tavern.startGroupChat(listOf(saved, saved))).join()
                assertEquals(duplicateGroupSpeakersError(), tavern.state.value.feedback)
                requireNotNull(tavern.startGroupChat(listOf(saved.copy(contentId = recent.contentId), recent))).join()
                assertEquals(groupChatError(), tavern.state.value.feedback)
                assertEquals(listOf(source.summary.id), store.list().map { it.id })
                assertEquals(draft, tavern.state.value.draft)

                requireNotNull(tavern.startGroupChat(listOf(saved, recent))).join()
                val group = requireNotNull(tavern.state.value.active)
                assertEquals("Night Guide · Pip", group.summary.title)
                assertTrue(group.backup.turns.isEmpty())
                assertNull(group.backup.originalCard)
                assertEquals(defaults, group.backup.generationSettings)
                assertEquals(player.name, group.backup.userName)
                assertEquals(player.description, group.backup.userPersona)
                assertEquals("", tavern.state.value.draft)
                assertEquals("Night Guide", tavern.state.value.nextSpeaker?.chatName)
                assertEquals(0, server.requestCount)

                server.enqueue(stream("The atlas is on the table."))
                tavern.draft("Where is the fictional atlas?")
                tavern.send()
                withTimeout(5_000) { tavern.state.first { it.partial == null } }
                val request = JSONObject(requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8())
                assertTrue(request.getJSONArray("messages").getJSONObject(0).getString("content").contains("Keeps a fictional sky atlas."))
                val savedGroup = store.open(group.summary.id).backup
                val guestId = ReplyCharacterCard.from(guestBytes).id
                assertEquals(guestId, savedGroup.preferredReplyCharacterId)
                assertEquals(setOf(guestId, ReplyCharacterCard.from(host).id), savedGroup.savedReplyCharacterIds)
                assertEquals(listOf(guestId, ReplyCharacterCard.from(host).id), savedGroup.replyRoundOrder)
                assertEquals(listOf(
                    ChatTurn("user", "Where is the fictional atlas?"),
                    ChatTurn("assistant", "The atlas is on the table.", "Night Guide", replyCharacterId = guestId),
                ), savedGroup.turns)
                assertEquals(listOf(hostOpening), store.open(source.summary.id).backup.turns)
                assertEquals(draft, store.readDraft(source.summary.id)?.text)

                val roster = listOf(recent, saved)
                val opening = tavern.previewGroupOpenings(roster, player)
                    .single { it.speakerName == "Night Guide" }.openings.first()
                val settings = OpeningChatSettings(
                    openingModel.storageKey, preset.settings,
                    listOf(OpeningWorldBook.Saved(book), OpeningWorldBook.Saved(guide)), preset.name,
                )
                val beforeOpening = tavern.state.value
                val withoutGreeting = tavern.groupOpeningWorldBookTrial(beforeOpening, roster, null, "Follow me.", settings)
                assertTrue(withoutGreeting.entries.none { it.activation != null })
                val oneBook = tavern.groupOpeningWorldBookTrial(
                    beforeOpening, roster, opening.selection, "@Night Guide: Follow me.",
                    settings.copy(books = settings.books.take(1)),
                )
                assertEquals(listOf("Lantern"), oneBook.entries.filter { it.activation != null }.map { it.title })
                val withGreeting = tavern.groupOpeningWorldBookTrial(
                    beforeOpening, roster, opening.selection, "@Night Guide: Follow me.", settings,
                )
                assertEquals("Night Guide", withGreeting.speaker)
                assertEquals(setOf("Lantern", "Staircase"), withGreeting.entries.filter { it.activation != null }.map { it.title }.toSet())
                assertEquals(1, server.requestCount)
                assertEquals(2, store.list().size)
                assertNull(tavern.state.value.groupOpeningSettings)
                tavern.chooseGroupOpeningSettings(settings)
                requireNotNull(tavern.startGroupChat(roster, opening.selection, tavern.state.value.groupOpeningSettings)).join()
                val openedWithGreeting = requireNotNull(tavern.state.value.active)
                val reopened = store.open(openedWithGreeting.summary.id)
                val storedOpening = reopened.backup
                assertEquals("Night Guide shows Mira the atlas. Pip, Night Guide listen.", opening.text)
                assertEquals(listOf(ChatTurn("assistant", opening.text, "Night Guide", replyCharacterId = guestId)),
                    storedOpening.turns)
                assertEquals(ReplyCharacterCard.from(host).id, storedOpening.preferredReplyCharacterId)
                assertEquals(openingModel.storageKey, reopened.modelOverride)
                assertEquals(preset.settings, storedOpening.generationSettings)
                assertArrayEquals(atlas.original, storedOpening.worldInfo?.original)
                assertArrayEquals(observatory.original, storedOpening.additionalWorldBooks.single().original)
                assertEquals(connection.id, tavern.state.value.profiles.active?.id)
                assertEquals(defaults, tavern.state.value.newChatGeneration)
                assertEquals(1, server.requestCount)
                tavern.draft("May I look at the atlas?")
                val preview = tavern.requestPreview(tavern.state.value, ChatPreviewAction.Send)
                assertTrue(preview.messages.first().content.contains("Guards a fictional observatory."))
                assertTrue(preview.messages.any { it.role == "assistant" && it.content.contains(opening.text) })
                assertEquals(
                    mapOf("Lantern" to "Sky atlas", "Staircase" to "Observatory guide"),
                    preview.worldInfo.orEmpty().associate { it.title to (it.bookName ?: preview.worldInfoName) },
                )
                server.enqueue(stream("Look beside the lantern."))
                tavern.send()
                withTimeout(5_000) { tavern.state.first { it.partial == null && it.active?.backup?.turns?.size == 3 } }
                val firstGroupRequest = JSONObject(requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8())
                assertEquals(openingModel.model, firstGroupRequest.getString("model"))
                assertEquals(750, firstGroupRequest.getInt("max_tokens"))
                assertEquals(0.45, firstGroupRequest.getDouble("temperature"), 0.001)
                assertTrue(firstGroupRequest.getJSONArray("messages").getJSONObject(0).getString("content")
                    .contains("A fictional blue lantern marks the atlas shelf."))
                assertTrue(firstGroupRequest.getJSONArray("messages").getJSONObject(0).getString("content")
                    .contains("A fictional silver staircase leads to the atlas room."))

                val finished = store.open(openedWithGreeting.summary.id).backup
                tavern.draft("Keep this draft in the original group.")
                requireNotNull(tavern.saveOpeningTemplate("Fictional observatory")).join()
                val template = tavern.listOpeningTemplates().single()
                val details = tavern.readOpeningTemplateDetails(template.id)
                val templateOpening = details.openings.single { it.speakerName == "Night Guide" }
                    .openings.single { it.groupOnly }
                assertEquals(opening.text, templateOpening.text)
                val roleOverride = UserRole("Sable", "A fictional navigator.")
                val alternateDetails = tavern.readOpeningTemplateDetails(template.id, roleOverride)
                val alternateOpening = alternateDetails.openings.single { it.speakerName == "Night Guide" }
                    .openings.single { it.groupOnly }
                assertEquals(details.playerRole, alternateDetails.playerRole)
                assertEquals(templateOpening.selection, alternateOpening.selection)
                assertEquals(opening.text.replace("Mira", "Sable"), alternateOpening.text)
                val reopenedTavern = DesktopTavern(scope, store, TestConnections(connection))
                withTimeout(5_000) { reopenedTavern.state.first { !it.busy } }
                val temporarySettings = details.settings.copy(
                    generation = details.settings.generation.copy(temperature = 0.72),
                    books = listOf(OpeningWorldBook.Saved(guide)),
                )
                val choices = OpeningTemplateChoices(
                    opening = OpeningTemplateGreeting(alternateOpening.selection),
                    roleOverride = roleOverride,
                    settings = temporarySettings,
                )
                var needsModel = false
                requireNotNull(reopenedTavern.startFromOpeningTemplate(
                    template.id, choices, { needsModel = true }, { error("Unexpected opening") },
                )).join()
                assertTrue(needsModel)
                assertNull(reopenedTavern.state.value.active)
                requireNotNull(reopenedTavern.startFromOpeningTemplate(
                    template.id, choices.copy(model = OpeningTemplateLaunchModel(connection.storageKey)),
                    { error("Expected a saved model") }, {},
                )).join()
                val started = requireNotNull(reopenedTavern.state.value.active)
                val clonedGroup = store.open(started.summary.id)
                assertEquals(listOf(storedOpening.turns.first().copy(content = alternateOpening.text)), clonedGroup.backup.turns)
                assertEquals(roleOverride.name, clonedGroup.backup.userName)
                assertEquals(roleOverride.description, clonedGroup.backup.userPersona)
                assertEquals(temporarySettings.generation, clonedGroup.backup.generationSettings)
                assertArrayEquals(observatory.original, clonedGroup.backup.worldInfo?.original)
                assertTrue(clonedGroup.backup.additionalWorldBooks.isEmpty())
                val savedTemplate = reopenedTavern.readOpeningTemplateDetails(template.id)
                assertEquals(details.playerRole, savedTemplate.playerRole)
                assertEquals(details.openings, savedTemplate.openings)
                assertEquals(details.settings.modelOverride, savedTemplate.settings.modelOverride)
                assertEquals(preset.settings, savedTemplate.settings.generation)
                assertEquals(listOf("Sky atlas", "Observatory guide"), savedTemplate.settings.books.map(OpeningWorldBook::name))
                assertEquals(storedOpening.replyRoundOrder, clonedGroup.backup.replyRoundOrder)
                assertEquals(storedOpening.preferredReplyCharacterId, clonedGroup.backup.preferredReplyCharacterId)
                assertEquals(connection.storageKey, clonedGroup.modelOverride)
                assertEquals(finished.turns, store.open(openedWithGreeting.summary.id).backup.turns)
                reopenedTavern.draft("Fictional draft stays in this conversation.")
                var updatedTemplate = false
                requireNotNull(reopenedTavern.updateOpeningTemplate(template.id) { updatedTemplate = true }).join()
                assertTrue(updatedTemplate)
                assertEquals(listOf(template), reopenedTavern.listOpeningTemplates())
                val updatedSetup = reopenedTavern.readOpeningTemplateDetails(template.id)
                assertEquals(roleOverride, updatedSetup.playerRole)
                assertEquals(connection.storageKey, updatedSetup.settings.modelOverride)
                val updatedOpening = updatedSetup.openings.single { it.speakerName == "Night Guide" }
                    .openings.single { it.groupOnly }
                assertEquals(storedOpening.turns.first().content.replace("Mira", "Sable"), updatedOpening.text)
                assertEquals(clonedGroup.backup.turns, store.open(started.summary.id).backup.turns)
                assertEquals("Fictional draft stays in this conversation.", reopenedTavern.state.value.draft)
                assertEquals(2, server.requestCount)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun editsMembersAndDefaultTogetherWhileKeepingTheOriginalReplySettings() = runBlocking<Unit> {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val original = ReplyCharacterCard.from(CharacterCards.create("Iona", "Runs the fictional lighthouse.", ""))
        val retained = ReplyCharacterCard.from(CharacterCards.create("Pip", "Guards a fictional observatory.", ""))
        val alternate = ReplyCharacterCard.from(CharacterCards.create("Mira", "Sketches an imaginary harbor.", ""))
        val newCard = CharacterCards.create("Neri", "Maps the fictional sky.", "")
        store.savedCharacters.save(newCard)
        val originalBackup = ChatBackup(
            originalCard = null,
            turns = listOf(
                ChatTurn("user", "Which door is open?"),
                ChatTurn("assistant", "Use the brass key.", "Iona", replyCharacterId = original.id),
            ),
            alternatives = mapOf(1 to listOf("Use the brass key.", "The east gate is open.")),
            alternativeSpeakers = mapOf(1 to listOf("Iona", "Mira")),
            alternativeCharacterIds = mapOf(1 to listOf(original.id, alternate.id)),
            savedReplyCharacterIds = setOf(original.id, retained.id),
            preferredReplyCharacterId = original.id,
            replyCharacterCards = listOf(original, retained, alternate).associate { it.id to it.metadata },
        )
        val chat = store.create(originalBackup)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, store, TestConnections())
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            requireNotNull(tavern.open(chat.summary.id)).join()
            requireNotNull(tavern.selectSavedReplyCharacter(chat.summary.id, original.id)).join()
            val draft = "Keep the fictional night watch draft."
            tavern.draft(draft)
            val card = tavern.listCharacters().single()
            val edit = SpeakerListEdit(setOf(retained.id), listOf(card), SpeakerListChoice.Library(card.contentId))
            val stale = edit.copy(add = listOf(card.copy(contentId = original.id)))
            requireNotNull(tavern.editSpeakerList(chat.summary.id, stale)).join()
            assertEquals(speakerListSaveError(), tavern.state.value.feedback)
            assertEquals(originalBackup.savedReplyCharacterIds, store.open(chat.summary.id).backup.savedReplyCharacterIds)
            assertEquals(original.id, store.open(chat.summary.id).backup.preferredReplyCharacterId)

            requireNotNull(tavern.editSpeakerList(chat.summary.id, edit)).join()
            val revised = store.open(chat.summary.id).backup
            val newSpeakerId = ReplyCharacterCard.from(newCard).id
            assertEquals(setOf(retained.id, newSpeakerId), revised.savedReplyCharacterIds)
            assertEquals(newSpeakerId, revised.preferredReplyCharacterId)
            assertEquals(originalBackup.turns, revised.turns)
            assertEquals(originalBackup.versionsAt(1), revised.versionsAt(1))
            assertEquals(setOf(original.id, retained.id, alternate.id, newSpeakerId), revised.replyCharacterCards.keys)
            assertNull(tavern.state.value.temporaryReplySnapshot)
            assertEquals(draft, tavern.state.value.draft)
            assertTrue(tavern.requestPreview(tavern.state.value, ChatPreviewAction.Send).messages.first().content
                .contains("Maps the fictional sky."))
            assertTrue(tavern.requestPreview(tavern.state.value, ChatPreviewAction.Continue).messages.first().content
                .contains("Runs the fictional lighthouse."))
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun aMentionChoosesTheSpeakerForPreviewSendAndRetryWithoutChangingTheDefault() = runBlocking<Unit> {
        val store = DesktopStorage(temporary.newFolder().toPath())
        fun guide(name: String, description: String): ReplyCharacterCard {
            val card = JSONObject(CharacterCards.create(name, description, "").decodeToString())
                .put("spec", "chara_card_v3").put("spec_version", "3.0")
            card.getJSONObject("data").put("nickname", "Guide")
            return ReplyCharacterCard.from(card.toString().encodeToByteArray())
        }
        val default = guide("Iona", "Keeps the fictional archive.")
        val addressed = guide("Neri", "Maps the fictional sky.")
        val chat = store.create(ChatBackup(null, emptyList()).withSavedReplyCharacter(default)
            .withSavedReplyCharacter(addressed).withPreferredReplyCharacter(default))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val tavern = DesktopTavern(
                    scope, store, TestConnections(ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")),
                )
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                val id = chat.summary.id
                requireNotNull(tavern.open(id)).join()
                val ambiguous = "@Guide: What do you see?"
                tavern.draft(ambiguous)
                assertTrue(tavern.state.value.needsSpeakerChoice(ChatPreviewAction.Send))
                tavern.send()
                assertEquals(ambiguousSpeakerMention(), tavern.state.value.feedback)
                assertEquals(ambiguous, tavern.state.value.draft)
                assertTrue(store.open(id).backup.turns.isEmpty())
                assertEquals(0, server.requestCount)
                val question = requireNotNull(completeSpeakerMention(ambiguous, "Neri")).text
                tavern.draft(question)
                val preview = tavern.requestPreview(tavern.state.value, ChatPreviewAction.Send)
                assertTrue(preview.messages.first().content.contains("Maps the fictional sky."))
                assertEquals(question, preview.messages.last().content)
                assertEquals(0, server.requestCount)

                server.enqueue(MockResponse().setResponseCode(401))
                tavern.send()
                withTimeout(5_000) { tavern.state.first { it.partial == null && it.active?.backup?.turns?.size == 1 } }
                val first = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8()
                assertTrue(first.contains("Maps the fictional sky."))
                assertEquals(question, store.open(id).backup.turns.single().content)

                val unsent = "Another fictional draft"
                tavern.draft(unsent)
                val retry = tavern.requestPreview(tavern.state.value, ChatPreviewAction.Retry)
                assertEquals(preview.messages, retry.messages)
                server.enqueue(stream("The moon is blue."))
                tavern.send(ReplyAction.Retry)
                withTimeout(5_000) { tavern.state.first { it.partial == null && it.active?.backup?.turns?.size == 2 } }
                val second = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8()
                assertTrue(second.contains("Maps the fictional sky."))
                val saved = store.open(id).backup
                assertEquals(addressed.id, saved.turns.last().replyCharacterId)
                assertEquals("Guide", saved.turns.last().speakerName)
                assertEquals(default.id, saved.preferredReplyCharacterId)
                assertEquals(unsent, tavern.state.value.draft)

                tavern.draft("@Guide: Can you check again?")
                requireNotNull(tavern.selectSavedReplyCharacter(id, default.id)).join()
                assertFalse(tavern.state.value.needsSpeakerChoice(ChatPreviewAction.Send))
                val manual = tavern.requestPreview(tavern.state.value, ChatPreviewAction.Send)
                assertTrue(manual.messages.first().content.contains("Keeps the fictional archive."))
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun aSpeakerRoundSendsTheDraftOnceAndStopsAtAnInterruptedReply() = runBlocking<Unit> {
        val root = temporary.newFolder().toPath()
        val store = DesktopStorage(root)
        val original = CharacterCards.create("Pip", "Guards the observatory.", "")
        val guest = ReplyCharacterCard.from(CharacterCards.create("Neri", "Maps the fictional sky.", ""))
        val third = ReplyCharacterCard.from(CharacterCards.create("Tessa", "Carries a fictional compass.", ""))
        val guestLore = "Neri carries the fictional silver atlas."
        val world = WorldInfo.create("Private atlas").withEntry(null, WorldInfoEntryDetails(
            "Atlas", emptyList(), guestLore, enabled = true, alwaysOn = true,
            rules = WorldInfoEntryRules(speakerFilter = LoreSpeakerFilter(LoreSpeakerMode.Only, names = listOf("neri"))),
        ))
        val start = store.create(ChatBackup(original, emptyList(), worldInfo = world)
            .withSavedReplyCharacter(guest).withSavedReplyCharacter(third))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val connections = TestConnections(ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key"))
                val tavern = DesktopTavern(scope, store, connections)
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                val id = start.summary.id
                requireNotNull(tavern.open(id)).join()
                requireNotNull(tavern.selectSavedReplyCharacter(id, third.id)).join()
                val originalKey = replyRoundOptions(start.card, start.savedReplyCharacters).first().key
                val question = ChatTurn("user", "What can we see?")
                tavern.draft(question.content)
                tavern.replyRound(id, listOf(guest.id, guest.id))
                tavern.replyRound(id, listOf(guest.id, "missing-card"))
                tavern.replyRound(id, listOf(guest.id, originalKey), keepDraft = true)
                assertNull(tavern.state.value.partial)
                assertEquals(question.content, tavern.state.value.draft)
                assertEquals(0, server.requestCount)

                val snapshot = tavern.state.value
                val round = requireNotNull(replyRoundRequest(
                    replyRoundOptions(start.card, start.savedReplyCharacters), listOf(guest.id, originalKey),
                    start.backup.turns, hasDraft = true, keepDraft = false,
                ))
                val preview = tavern.requestPreview(snapshot, round.action, firstSpeaker = round.speakers.first())
                assertEquals(listOf("Neri", "Pip"), round.speakers.map { it.displayName })
                assertEquals(listOf("Atlas"), preview.includedLoreDetails.map { it.title })
                assertEquals(0, server.requestCount)
                tavern.draft("A more recent fictional draft.")
                assertFalse(tavern.sendReplyRound(round, reviewed = snapshot.requestPreviewSource))
                assertEquals(0, server.requestCount)
                tavern.draft(question.content)

                server.enqueue(stream("The moon is blue."))
                server.enqueue(stream("Look through this telescope."))
                assertTrue(tavern.sendReplyRound(round, reviewed = tavern.state.value.requestPreviewSource))
                withTimeout(5_000) { tavern.state.first { it.partial == null } }
                val first = server.takeRequest(2, TimeUnit.SECONDS)?.body?.readUtf8().orEmpty()
                val second = server.takeRequest(2, TimeUnit.SECONDS)?.body?.readUtf8().orEmpty()
                val sentMessages = JSONObject(first).getJSONArray("messages")
                assertEquals(preview.messages.map { it.role to it.content }, (0 until sentMessages.length()).map { index ->
                    val message = sentMessages.getJSONObject(index)
                    message.getString("role") to message.getString("content")
                })
                assertTrue(first.contains("Maps the fictional sky."))
                assertTrue(first.contains(guestLore))
                assertTrue(first.contains(question.content))
                assertFalse(first.contains("Guards the observatory."))
                assertTrue(second.contains("Guards the observatory."))
                assertFalse(second.contains(guestLore))
                assertTrue(second.contains("[Speaker: Neri]"))
                assertTrue(second.contains("The moon is blue."))
                val complete = store.open(id).backup
                assertEquals(listOf("What can we see?", "The moon is blue.", "Look through this telescope."), complete.turns.map { it.content })
                assertEquals(listOf(null, "Neri", "Pip"), complete.turns.map { it.speakerName })
                assertEquals(listOf(null, guest.id, ReplyCharacterCard.from(original).id), complete.turns.map { it.replyCharacterId })
                assertEquals(setOf(guest.id, third.id), complete.savedReplyCharacterIds)
                assertEquals(listOf(guest.id, originalKey), complete.replyRoundOrder)
                assertEquals(third.id, tavern.state.value.temporaryReplySnapshot?.id)
                assertEquals("", tavern.state.value.draft)

                server.enqueue(stream("There is also a comet."))
                server.enqueue(MockResponse().addHeader("Content-Type", "text/event-stream").setBody(
                    "data: {\"choices\":[{\"delta\":{\"content\":\"It is near\"}}]}\n\n",
                ))
                tavern.replyRound(id, listOf(guest.id, originalKey, third.id))
                withTimeout(5_000) { tavern.state.first { it.partial == null && it.feedback == interruptedReplySaved() } }
                assertEquals(4, server.requestCount)
                val reopened = store.open(id)
                assertEquals(ChatTokenUsage(3, 0, latest = ReplyUsageRecord("fixture-model", null)), reopened.tokenUsage)
                val interrupted = reopened.backup.turns
                assertEquals(complete.turns, interrupted.dropLast(2))
                assertEquals(listOf("Neri", "Pip"), interrupted.takeLast(2).map { it.speakerName })
                assertEquals(listOf("There is also a comet.", "It is near"), interrupted.takeLast(2).map { it.content })
                assertEquals(third.id, tavern.state.value.temporaryReplySnapshot?.id)
                val savedOrder = listOf(guest.id, originalKey, third.id)
                assertEquals(savedOrder, store.open(id).backup.replyRoundOrder)

                val draft = "A separate fictional question."
                tavern.draft(draft)
                assertTrue(tavern.prepareToClose())
                val restarted = DesktopTavern(scope, DesktopStorage(root), connections)
                withTimeout(5_000) { restarted.state.first { !it.busy } }
                assertEquals(4, server.requestCount)
                requireNotNull(restarted.open(id)).join()
                assertEquals(draft, restarted.state.value.draft)
                server.enqueue(stream("I can find it with the compass."))
                restarted.resumeReplyRound(id)
                val resumed = withTimeout(5_000) {
                    restarted.state.first { it.partial == null && it.active?.backup?.turns?.size == interrupted.size + 1 }
                }
                val finished = store.open(id).backup
                assertEquals(interrupted, finished.turns.dropLast(1))
                assertEquals("Tessa", finished.turns.last().speakerName)
                assertEquals(savedOrder, finished.replyRoundOrder)
                assertEquals(draft, resumed.draft)
                assertNull(resumed.unfinishedReplyRounds[id])
                assertNull(store.loadUnfinishedRound(reopened))
                assertEquals(5, server.requestCount)
                repeat(2) { requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)) }
                val resumedRequest = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8()
                assertTrue(resumedRequest.contains("Carries a fictional compass."))
                assertTrue(resumedRequest.contains("It is near"))
                assertFalse(resumedRequest.contains(draft))

                restarted.removeSavedReplyCharacter(guest.id)
                withTimeout(5_000) { restarted.state.first { !it.busy && it.active?.backup?.replyRoundOrder == listOf(originalKey, third.id) } }
                assertEquals(listOf(originalKey, third.id), store.open(id).backup.replyRoundOrder)
                assertEquals(finished.turns, store.open(id).backup.turns)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun aSpeakerRoundCanReplyToSavedMessagesWhileKeepingDraftTextAndImages() = runBlocking<Unit> {
        val root = temporary.newFolder().toPath()
        val store = DesktopStorage(root.resolve("chats"))
        val host = CharacterCards.create("Pip", "Guards a fictional garden.", "")
        val guest = ReplyCharacterCard.from(CharacterCards.create("Neri", "Carries the fictional map.", ""))
        val previous = ChatTurn("user", "Where is the fictional garden?")
        val chat = store.create(ChatBackup(host, listOf(previous)).withSavedReplyCharacter(guest))
        val id = chat.summary.id
        val hostKey = replyRoundOptions(chat.card, chat.savedReplyCharacters).first().key
        val draft = "One more question for later."
        val picture = root.resolve("fictional-draft.png")
        assertTrue(ImageIO.write(BufferedImage(20, 14, BufferedImage.TYPE_INT_ARGB), "png", picture.toFile()))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val tavern = DesktopTavern(
                    scope, store, TestConnections(ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")),
                )
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.open(id)).join()
                tavern.draft(draft)
                requireNotNull(tavern.attachDraftImages(id, listOf(picture))).join()
                val image = tavern.state.value.draftImages.single()

                server.enqueue(stream("Follow the map."))
                server.enqueue(stream("The garden is open."))
                tavern.replyRound(id, listOf(guest.id, hostKey), keepDraft = true)
                val replied = withTimeout(5_000) {
                    tavern.state.first { it.partial == null && it.active?.backup?.turns?.size == 3 }
                }
                assertEquals(draft, replied.draft)
                assertEquals(listOf(image), replied.draftImages)
                assertEquals(listOf(previous.content, "Follow the map.", "The garden is open."),
                    store.open(id).backup.turns.map(ChatTurn::content))

                server.enqueue(stream("The gate has a blue sign."))
                server.enqueue(stream("I will wait by the gate."))
                tavern.replyRound(id, listOf(hostKey, guest.id), keepDraft = true)
                val continued = withTimeout(5_000) {
                    tavern.state.first { it.partial == null && it.active?.backup?.turns?.size == 5 }
                }
                assertEquals(draft, continued.draft)
                assertEquals(listOf(image), continued.draftImages)
                val saved = store.open(id).backup.turns
                assertEquals(listOf(null, "Neri", "Pip", "Pip", "Neri"), saved.map(ChatTurn::speakerName))
                assertEquals(previous, saved.single { it.role == "user" })
                assertEquals(4, server.requestCount)
                repeat(4) { index ->
                    val request = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8()
                    assertTrue(request.contains(previous.content))
                    assertFalse(request.contains(draft))
                    assertFalse(request.contains("image_url"))
                    if (index >= 2) assertTrue(request.contains("The garden is open."))
                }
                requireNotNull(tavern.open(id)).join()
                assertEquals(draft, tavern.state.value.draft)
                assertEquals(listOf(image), tavern.state.value.draftImages)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun endingAPausedRoundKeepsTheRepliesDraftAndSavedOrderAcrossRestart() = runBlocking<Unit> {
        val root = temporary.newFolder().toPath()
        val store = DesktopStorage(root)
        val cards = listOf("Iona", "Pip", "Neri").map { name ->
            ReplyCharacterCard.from(CharacterCards.create(name, "Explores the fictional harbor.", ""))
        }
        val turns = listOf(
            ChatTurn("user", "Where is the fictional harbor?"),
            ChatTurn("assistant", "The lantern marks the route.", "Iona", replyCharacterId = cards.first().id),
        )
        val order = cards.map(ReplyCharacterCard::id)
        val backup = cards.fold(ChatBackup(null, turns, replyRoundOrder = order)) { chat, card ->
            chat.withSavedReplyCharacter(card)
        }
        val session = store.create(backup)
        val id = session.summary.id
        val options = replyRoundOptions(session.card, session.savedReplyCharacters).associateBy { it.key }
        val round = requireNotNull(UnfinishedReplyRound.fromSavedHistory(order.map(options::getValue), 1, turns.size, turns.last()))
        store.writeUnfinishedRound(id, round.encode())
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val connections = TestConnections(ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key"))
                val tavern = DesktopTavern(scope, store, connections)
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.open(id)).join()
                val loadedRound = tavern.state.value.unfinishedReplyRounds.getValue(id)
                val draft = "The next fictional question."
                tavern.draft(draft)
                assertNull(tavern.endReplyRound(id, round))
                requireNotNull(tavern.endReplyRound(id, loadedRound)).join()
                tavern.resumeReplyRound(id)
                assertEquals(0, server.requestCount)
                assertEquals(draft, tavern.state.value.draft)
                assertTrue(tavern.prepareToClose())

                val reopenedStore = DesktopStorage(root)
                val restarted = DesktopTavern(scope, reopenedStore, connections)
                withTimeout(5_000) { restarted.state.first { !it.busy } }
                requireNotNull(restarted.open(id)).join()
                assertNull(restarted.state.value.unfinishedReplyRounds[id])
                assertEquals(draft, restarted.state.value.draft)
                assertEquals(turns, reopenedStore.open(id).backup.turns)
                assertEquals(order, reopenedStore.open(id).backup.replyRoundOrder)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun editingAPausedRoundPersistsOnlyItsRemainingSpeakersAndUsesTheNewOrder() = runBlocking<Unit> {
        val root = temporary.newFolder().toPath()
        val store = DesktopStorage(root)
        val cards = listOf("Iona", "Pip", "Neri", "Uma").map { name ->
            ReplyCharacterCard.from(CharacterCards.create(name, "Explores the fictional harbor.", ""))
        }
        val turns = listOf(
            ChatTurn("user", "Where is the fictional harbor?"),
            ChatTurn("assistant", "The lantern marks the route.", "Iona", replyCharacterId = cards.first().id),
        )
        val originalOrder = cards.map(ReplyCharacterCard::id)
        val backup = cards.fold(ChatBackup(null, turns, replyRoundOrder = originalOrder)) { chat, card ->
            chat.withSavedReplyCharacter(card)
        }
        val session = store.create(backup)
        val id = session.summary.id
        val options = replyRoundOptions(session.card, session.savedReplyCharacters).associateBy { it.key }
        val round = requireNotNull(
            UnfinishedReplyRound.fromSavedHistory(originalOrder.map(options::getValue), 1, turns.size, turns.last()),
        )
        store.writeUnfinishedRound(id, round.encode())
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val connections = TestConnections(ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key"))
                val tavern = DesktopTavern(scope, store, connections)
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.open(id)).join()
                val paused = tavern.state.value.unfinishedReplyRounds.getValue(id)
                val draft = "The next fictional question."
                tavern.draft(draft)

                val newOrder = listOf(cards[3].id, cards[1].id)
                assertNull(tavern.adjustReplyRound(id, paused, listOf(cards[0].id)))
                assertNull(tavern.adjustReplyRound(id, paused, listOf(cards[1].id, cards[1].id)))
                assertNull(tavern.adjustReplyRound(id, paused, emptyList()))
                requireNotNull(tavern.adjustReplyRound(id, paused, newOrder)).join()
                assertNull(tavern.adjustReplyRound(id, paused, listOf(cards[2].id)))
                assertEquals(0, server.requestCount)
                assertEquals(draft, tavern.state.value.draft)
                assertTrue(tavern.prepareToClose())

                val reopenedStore = DesktopStorage(root)
                val restarted = DesktopTavern(scope, reopenedStore, connections)
                withTimeout(5_000) { restarted.state.first { !it.busy } }
                requireNotNull(restarted.open(id)).join()
                val restored = restarted.state.value.unfinishedReplyRounds.getValue(id)
                assertEquals(newOrder, restored.remainingSpeakers(turns.size, turns.last(), options.values.toList())?.map { it.key })
                assertEquals(originalOrder, reopenedStore.open(id).backup.replyRoundOrder)

                server.enqueue(stream("Take the ferry."))
                server.enqueue(stream("It departs at sunset."))
                restarted.resumeReplyRound(id)
                val completed = withTimeout(5_000) {
                    restarted.state.first { it.partial == null && it.active?.backup?.turns?.size == 4 }
                }
                val saved = reopenedStore.open(id).backup
                assertEquals(turns, saved.turns.take(2))
                assertEquals(newOrder, saved.turns.drop(2).map(ChatTurn::replyCharacterId))
                assertEquals(originalOrder, saved.replyRoundOrder)
                assertEquals(draft, completed.draft)
                assertEquals(2, server.requestCount)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun savesAnOversizedContinuationUpToTheTurnLimitAndCanStartAnotherReply() = runBlocking<Unit> {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val question = ChatTurn("user", "Describe the fictional atlas.")
        val original = "Fictional atlas. ".padEnd(ChatBackups.MAX_TURN_CHARS - 4, 'a')
        val session = store.create(ChatBackup(null, listOf(question, ChatTurn("assistant", original))))
        val id = session.summary.id
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val tavern = DesktopTavern(
                    scope, store, TestConnections(ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")),
                )
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.open(id)).join()
                val draft = "A separate fictional draft."
                tavern.draft(draft)
                server.enqueue(stream(" End", " This would exceed the turn limit."))
                tavern.send(ReplyAction.Continue)
                val limited = withTimeout(5_000) {
                    tavern.state.first { it.partial == null && it.feedback == localReplyLimitSaved() }
                }
                val saved = store.open(id).backup
                val extended = original + " End"
                assertEquals(listOf(question, ChatTurn("assistant", extended)), saved.turns)
                assertEquals(listOf(original, extended), saved.alternatives[1])
                assertEquals(draft, limited.draft)
                assertFalse(ChatPreviewAction.Continue in chatPreviewActions(saved.turns, ""))
                assertTrue(ChatPreviewAction.Next in chatPreviewActions(saved.turns, ""))
                requireNotNull(server.takeRequest(2, TimeUnit.SECONDS))

                server.enqueue(stream("The fictional atlas is closed."))
                tavern.send(ReplyAction.Next)
                val next = withTimeout(5_000) {
                    tavern.state.first { it.partial == null && it.active?.backup?.turns?.size == 3 }
                }
                assertEquals(saved.turns + ChatTurn("assistant", "The fictional atlas is closed."), next.active?.backup?.turns)
                assertEquals(draft, next.draft)
                assertFalse(requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8().contains(draft))
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun firstGroupSendResumesInTheChosenOrderOnlyAfterSavingTheConnection() = runBlocking<Unit> {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val host = CharacterCards.create("Pip", "Guards a fictional garden.", "")
        val guest = ReplyCharacterCard.from(CharacterCards.create("Neri", "Carries the fictional map.", ""))
        val chat = store.create(ChatBackup(host, emptyList()).withSavedReplyCharacter(guest))
        val id = chat.summary.id
        val hostKey = replyRoundOptions(chat.card, chat.savedReplyCharacters).first().key
        val round = listOf(guest.id, hostKey)
        val connections = TestConnections()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val tavern = DesktopTavern(scope, store, connections)
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.open(id)).join()
                val draft = "Where is the fictional garden?"
                tavern.draft(draft)

                tavern.replyRound(id, listOf(hostKey, guest.id))
                assertTrue(tavern.state.value.configuring)
                tavern.cancelConfiguration()
                assertNull(tavern.state.value.pending)
                assertEquals(draft, tavern.state.value.draft)
                assertTrue(store.open(id).backup.replyRoundOrder.isEmpty())
                assertEquals(0, connections.saves)
                assertEquals(0, server.requestCount)

                tavern.replyRound(id, round)
                assertEquals(id, tavern.state.value.configurationChatId)
                assertTrue(store.open(id).backup.turns.isEmpty())
                assertEquals(0, server.requestCount)

                server.enqueue(stream("Follow the map."))
                server.enqueue(stream("The garden is open."))
                tavern.saveConnection(server.url("/v1").toString(), "fixture-model", "synthetic-test-key")
                withTimeout(5_000) { tavern.state.first { it.partial == null && it.active?.backup?.turns?.size == 3 } }

                val completed = store.open(id).backup
                assertEquals(listOf(draft, "Follow the map.", "The garden is open."), completed.turns.map(ChatTurn::content))
                assertEquals(listOf(null, "Neri", "Pip"), completed.turns.map(ChatTurn::speakerName))
                assertEquals(round, completed.replyRoundOrder)
                assertEquals("", tavern.state.value.draft)
                assertFalse(tavern.state.value.configuring)
                assertEquals(1, connections.saves)
                assertEquals(2, server.requestCount)
                val first = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8()
                val second = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8()
                assertTrue(first.contains("Carries the fictional map."))
                assertTrue(first.contains(draft))
                assertTrue(second.contains("Guards a fictional garden."))
                assertTrue(second.contains("Follow the map."))
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun savesAndClearsSpeakingOrderWithoutSendingTheDraft() = runBlocking<Unit> {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val host = CharacterCards.create("Pip", "Guards a fictional garden.", "")
        val guest = ReplyCharacterCard.from(CharacterCards.create("Neri", "Carries the fictional map.", ""))
        val chat = store.create(ChatBackup(host, emptyList()).withSavedReplyCharacter(guest))
        val id = chat.summary.id
        val hostKey = replyRoundOptions(chat.card, chat.savedReplyCharacters).first().key
        val order = listOf(guest.id, hostKey)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val tavern = DesktopTavern(
                    scope, store, TestConnections(ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")),
                )
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.open(id)).join()
                val draft = "Where is the fictional garden?"
                tavern.draft(draft)
                var saved = false
                requireNotNull(tavern.saveReplyRoundOrder(id, order) { saved = true }).join()
                assertTrue(saved)
                assertEquals(0, server.requestCount)
                assertEquals(draft, tavern.state.value.draft)
                assertTrue(store.open(id).backup.turns.isEmpty())
                requireNotNull(tavern.open(id)).join()
                assertEquals(order, tavern.state.value.active?.backup?.replyRoundOrder)
                assertEquals(draft, tavern.state.value.draft)

                server.enqueue(stream("Follow the map."))
                server.enqueue(stream("The garden is open."))
                val savedOrder = requireNotNull(tavern.state.value.active).backup.replyRoundOrder
                tavern.replyRound(id, savedOrder)
                withTimeout(5_000) { tavern.state.first { it.partial == null && it.active?.backup?.turns?.size == 3 } }
                val completed = store.open(id).backup
                assertEquals(listOf(draft, "Follow the map.", "The garden is open."), completed.turns.map(ChatTurn::content))
                assertEquals(listOf(null, "Neri", "Pip"), completed.turns.map(ChatTurn::speakerName))
                assertTrue(requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8().contains("Carries the fictional map."))
                val second = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8()
                assertTrue(second.contains("Guards a fictional garden."))
                assertTrue(second.contains("Follow the map."))

                tavern.draft("A fictional unsent note.")
                requireNotNull(tavern.saveReplyRoundOrder(id, emptyList()) {}).join()
                requireNotNull(tavern.open(id)).join()
                assertEquals(emptyList<String>(), tavern.state.value.active?.backup?.replyRoundOrder)
                assertEquals("A fictional unsent note.", tavern.state.value.draft)
                assertEquals(completed.turns, store.open(id).backup.turns)
                assertEquals(2, server.requestCount)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun savesOutputLimitedReplyStopsTheRoundAndContinuesTheSameSpeaker() = runBlocking<Unit> {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val host = CharacterCards.create("Pip", "Guards a fictional garden.", "")
        val opening = ChatTurn("assistant", "Welcome to the garden.")
        val guest = ReplyCharacterCard.from(CharacterCards.create("Neri", "Carries the fictional map.", ""))
        val session = store.create(ChatBackup(host, listOf(opening)).withSavedReplyCharacter(guest))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val tavern = DesktopTavern(
                    scope, store, TestConnections(ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")),
                )
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.open(session.summary.id)).join()
                val originalKey = replyRoundOptions(session.card, session.savedReplyCharacters).first().key
                val question = ChatTurn("user", "What is beyond the garden?")
                val incomplete = "Open the gate."
                val extension = "The stream is on the other side."
                tavern.draft(question.content)
                val reported = TokenUsage(37, 13, 50)
                server.enqueue(stream(incomplete, finishReason = "length", usage = reported))
                tavern.replyRound(session.summary.id, listOf(guest.id, originalKey))

                val limited = withTimeout(5_000) {
                    tavern.state.first { it.partial == null && it.feedback == outputLimitedReplySaved(roundStopped = true) }
                }
                val before = store.open(session.summary.id).backup
                assertEquals(1, server.requestCount)
                assertEquals(listOf(opening, question, ChatTurn("assistant", incomplete, "Neri", replyCharacterId = guest.id)),
                    before.turns)
                assertEquals(before.turns, limited.active?.backup?.turns)
                assertEquals(ChatTokenUsage(1, 1, reported, ReplyUsageRecord("fixture-model", reported)), limited.active?.tokenUsage)
                assertEquals(listOf(guest.id, originalKey), before.replyRoundOrder)
                assertTrue(ChatPreviewAction.Continue in chatPreviewActions(before.turns, ""))
                assertTrue(requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8().contains(question.content))

                val draft = "A new fictional draft."
                tavern.draft(draft)
                server.enqueue(stream(" $extension", finishReason = "stop"))
                tavern.send(ReplyAction.Continue)
                val after = withTimeout(5_000) {
                    tavern.state.first { it.partial == null && it.active?.backup?.turns?.lastOrNull()?.content?.endsWith(extension) == true }
                }
                val request = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8()
                val messages = JSONObject(request).getJSONArray("messages")
                assertTrue(messages.getJSONObject(0).getString("content").contains("Carries the fictional map."))
                assertTrue(messages.toString().contains(incomplete))
                assertFalse(messages.toString().contains(draft))
                assertEquals(2, server.requestCount)
                assertEquals(draft, after.draft)
                assertNull(after.feedback)
                val saved = store.open(session.summary.id).backup
                val continued = "$incomplete $extension"
                assertEquals(before.turns.dropLast(1) + ChatTurn("assistant", continued, "Neri", replyCharacterId = guest.id),
                    saved.turns)
                assertEquals(listOf(incomplete, continued), saved.alternatives[2])
                val usage = ChatTokenUsage(2, 1, reported, ReplyUsageRecord("fixture-model", null))
                assertEquals(usage, after.active?.tokenUsage)
                assertEquals(usage, store.open(session.summary.id).tokenUsage)
                assertEquals(ChatTokenUsage(), store.create(saved).tokenUsage)
                assertNull(store.loadUnfinishedRound(session.copy(backup = before)))
                assertTrue(store.loadUnfinishedRound(store.open(session.summary.id)) != null)

                server.enqueue(stream("Follow me through the gate."))
                tavern.resumeReplyRound(session.summary.id)
                val resumed = withTimeout(5_000) {
                    tavern.state.first { it.partial == null && it.active?.backup?.turns?.size == 4 }
                }
                assertEquals(saved.turns, resumed.active?.backup?.turns?.dropLast(1))
                assertEquals("Pip", resumed.active?.backup?.turns?.last()?.speakerName)
                assertEquals(before.replyRoundOrder, resumed.active?.backup?.replyRoundOrder)
                assertEquals(draft, resumed.draft)
                assertEquals(3, server.requestCount)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun continuesImportedSillyTavernHistoryWithTheSelectedCard() = runBlocking {
        val root = temporary.newFolder().toPath()
        val store = DesktopStorage(root.resolve("conversations"))
        val card = """{"spec":"chara_card_v2","spec_version":"2.0","data":{"name":"Iona"}}""".encodeToByteArray()
        val original = store.create(ChatBackup(card, listOf(ChatTurn("assistant", "Original opening."))))
        val file = root.resolve("Cobalt map.jsonl")
        Files.writeString(file, """
            {"chat_metadata":{},"user_name":"unused","character_name":"unused"}
            {"name":"Visitor","is_user":true,"mes":"Where is the cobalt map?"}
            {"name":"Iona","is_user":false,"mes":"On the desk.","swipe_id":1,"swipes":["On the stairs.","On the desk."],"swipe_info":[{"extra":{"nicecard_speaker_name":"Arden"}},{"extra":{}}]}
        """.trimIndent())
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val connection = ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")
                val keys = TestConnections(connection)
                val tavern = DesktopTavern(scope, store, keys)
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                tavern.open(original.summary.id)?.join()
                tavern.importConversation(file, withCurrentCard = true)
                val imported = withTimeout(5_000) {
                    tavern.state.first { !it.busy && it.active?.summary?.title == "Cobalt map" }.active!!
                }
                assertArrayEquals(card, imported.backup.originalCard)
                assertEquals(listOf("On the stairs.", "On the desk."), imported.backup.alternatives[1])
                assertEquals("On the desk.", imported.backup.turns.last().content)
                assertNull(imported.backup.turns.last().speakerName)
                assertEquals("Original opening.", store.open(original.summary.id).backup.turns.single().content)

                tavern.switchReply(-1)
                withTimeout(5_000) { tavern.state.first { !it.busy && it.active?.backup?.turns?.last()?.content == "On the stairs." } }
                tavern.draft("Can I borrow it?")
                server.enqueue(stream("Of course."))
                tavern.send()
                withTimeout(5_000) { tavern.state.first { it.partial == null && it.active?.backup?.turns?.last()?.content == "Of course." } }
                val messages = JSONObject(server.takeRequest(2, TimeUnit.SECONDS)!!.body.readUtf8()).getJSONArray("messages")
                assertTrue(messages.getJSONObject(0).getString("content").contains("Character: Iona"))
                assertEquals("Where is the cobalt map?", messages.getJSONObject(1).getString("content"))
                assertEquals("[Speaker: Arden]\nOn the stairs.", messages.getJSONObject(2).getString("content"))
                assertEquals("Can I borrow it?", messages.getJSONObject(3).getString("content"))
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun continuesAChatWithAnotherCardAndKeepsTheSourceConversation() = runBlocking<Unit> {
        val folder = temporary.newFolder().toPath()
        val store = DesktopStorage(folder.resolve("conversations"))
        val turns = listOf(ChatTurn("user", "Where is the atlas?"), ChatTurn("assistant", "On the blue shelf."))
        val formerSpeaker = tr("Assistant", "助手")
        val frozen = listOf(turns[0], turns[1].copy(speakerName = formerSpeaker))
        val replies = mapOf(1 to listOf("In the tower.", "On the blue shelf."))
        val world = WorldInfo.create("Archive lore")
        val generation = GenerationSettings(historyLength = HistoryLength.Extended)
        val original = ChatBackup(
            null, turns, replies, "Old maps", "Mira", world, "The bridge is closed.",
            "A fictional visitor.", generation,
        )
        val card = CharacterCards.create("Iona", "Keeps the first archive.", "A new greeting.")
        store.savedCharacters.save(card)
        val otherCard = CharacterCards.create("Arden", "Keeps the second archive.", "Another new greeting.")
        val otherFile = Files.write(folder.resolve("arden.json"), otherCard)
        val invalid = Files.writeString(folder.resolve("invalid-card.json"), "{}")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val connection = ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")
                val source = store.create(original, modelOverride = connection.storageKey)
                val tavern = DesktopTavern(scope, store, TestConnections(connection))
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.open(source.summary.id)).join()
                tavern.draft("Keep the source draft.")
                val selected = tavern.listCharacters().single()
                requireNotNull(tavern.continueWithCard(source.summary.id, selected)).join()
                val first = requireNotNull(tavern.state.value.active)
                assertEquals("Iona · Old maps", first.summary.title)
                assertEquals(source.summary.id, first.summary.branchSourceId)
                assertArrayEquals(card, first.backup.originalCard)
                assertEquals(frozen, first.backup.turns)
                assertEquals(replies, first.backup.alternatives)
                assertEquals("", tavern.state.value.draft)

                requireNotNull(tavern.continueWithCard(first.summary.id, invalid)).join()
                assertEquals(continueCharacterError(), tavern.state.value.feedback)
                assertEquals(first.summary.id, tavern.state.value.active?.summary?.id)
                assertEquals(2, store.list().size)

                requireNotNull(tavern.continueWithCard(first.summary.id, otherFile)).join()
                val second = requireNotNull(tavern.state.value.active)
                assertArrayEquals(otherCard, second.backup.originalCard)
                assertEquals(first.summary.id, second.summary.branchSourceId)
                assertEquals(frozen, second.backup.turns)
                assertEquals(replies, second.backup.alternatives)
                assertEquals("Mira", second.backup.userName)
                assertEquals("A fictional visitor.", second.backup.userPersona)
                assertEquals("The bridge is closed.", second.backup.memory)
                assertArrayEquals(world.original, second.backup.worldInfo?.original)
                assertEquals(generation, second.backup.generationSettings)
                assertEquals(connection.storageKey, second.modelOverride)
                assertEquals(3, store.list().size)
                assertEquals(0, server.requestCount)

                val inherited = tavern.compareStoryBranch(second, source.summary.id)
                assertEquals(turns.size, inherited.sharedMessages)
                assertNull(inherited.current.firstDifference)
                assertNull(inherited.other.firstDifference)

                server.enqueue(stream("On the second shelf."))
                tavern.send(ReplyAction.Regenerate)
                val regenerated = withTimeout(5_000) {
                    tavern.state.first { it.partial == null && it.active?.backup?.turns?.lastOrNull()?.content == "On the second shelf." }
                }.active!!
                assertNull(regenerated.backup.turns.last().speakerName)
                assertEquals(listOf(formerSpeaker, formerSpeaker, null), regenerated.backup.versionsAt(1).map { it.speakerName })
                val sameText = regenerated.copy(backup = regenerated.backup.copy(turns = turns))
                val compared = tavern.compareStoryBranch(sameText, source.summary.id)
                assertEquals(1, compared.sharedMessages)
                assertEquals("Arden", compared.current.firstDifference?.speaker)
                assertEquals(formerSpeaker, compared.other.firstDifference?.speaker)
                val regeneration = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8()
                assertFalse(regeneration.contains("[Speaker:"))
                tavern.switchReply(-1)
                withTimeout(5_000) {
                    tavern.state.first { !it.busy && it.active?.backup?.turns == frozen }
                }

                val extendedReply = "On the blue shelf. Beside the lantern."
                server.enqueue(stream(" Beside the lantern."))
                tavern.send(ReplyAction.Continue)
                val continued = withTimeout(5_000) {
                    tavern.state.first { it.partial == null && it.active?.backup?.turns?.lastOrNull()?.content == extendedReply }
                }.active!!
                assertEquals(ChatTurn("assistant", extendedReply, formerSpeaker), continued.backup.turns.last())
                val continuation = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8()
                val continuationMessages = JSONObject(continuation).getJSONArray("messages")
                assertEquals("[Speaker: $formerSpeaker]\n${turns[1].content}", continuationMessages.getJSONObject(2).getString("content"))
                assertEquals("user", continuationMessages.getJSONObject(3).getString("role"))
                assertTrue(continuationMessages.getJSONObject(3).getString("content").contains("marked speaker's voice"))

                server.enqueue(stream("Follow the steps."))
                tavern.draft("Which way now?")
                tavern.send()
                val sent = withTimeout(5_000) {
                    tavern.state.first { it.partial == null && it.active?.backup?.turns?.lastOrNull()?.content == "Follow the steps." }
                }.active!!
                assertNull(sent.backup.turns.last().speakerName)
                val request = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8()
                val messages = JSONObject(request).getJSONArray("messages")
                val prompt = messages.getJSONObject(0).getString("content")
                assertTrue(prompt.contains("Character: Arden"))
                assertTrue(prompt.contains("Keeps the second archive."))
                assertFalse(prompt.contains("Keeps the first archive."))
                assertTrue(prompt.contains("leading [Speaker: …]"))
                assertEquals(turns[0].content, messages.getJSONObject(1).getString("content"))
                assertEquals("assistant", messages.getJSONObject(2).getString("role"))
                assertEquals("[Speaker: $formerSpeaker]\n$extendedReply", messages.getJSONObject(2).getString("content"))

                requireNotNull(tavern.open(source.summary.id)).join()
                assertNull(tavern.state.value.active?.card)
                assertEquals(turns, tavern.state.value.active?.backup?.turns)
                assertEquals("Keep the source draft.", tavern.state.value.draft)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun importsHistoryFromSavedAndRecentCharactersWithoutCreatingAnOpeningChat() = runBlocking<Unit> {
        val root = temporary.newFolder().toPath()
        val store = DesktopStorage(root.resolve("conversations"))
        val savedCard = CharacterCards.create("Iona", "Keeps fictional maps.", "The archive is open.")
        val recentCard = CharacterCards.create("Arden", "Draws fictional maps.", "Welcome to the tower.")
        store.savedCharacters.save(savedCard)
        val world = WorldInfo.create("Tower lore")
        val referenced = WorldInfo.create("Moon Atlas").withEntry(null, WorldInfoEntryDetails(
            "Silver compass", listOf("atlas"), "The fictional atlas has a silver compass.", true, false,
        ))
        store.savedWorldBooks.save(referenced.name, referenced)
        val source = store.create(
            ChatBackup(recentCard, listOf(ChatTurn("assistant", "The tower is open.")),
                userName = "Mira", userPersona = "A fictional visitor.", worldInfo = world),
            LibraryChat(1000, archived = true),
        )
        val file = Files.writeString(root.resolve("Old maps.jsonl"), """
            {"user_name":"Quill","character_name":"Archivist","chat_metadata":{"world_info":"moon atlas"}}
            {"is_user":true,"mes":"Where is the atlas?"}
            {"name":"Archivist","is_user":false,"mes":"Upstairs.","swipe_id":1,"swipes":["On the desk.","Upstairs."]}
        """.trimIndent())
        val invalid = Files.writeString(root.resolve("Wrong file.json"), savedCard.decodeToString())
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, store, TestConnections())
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            val cards = tavern.listCharacters()
            val saved = cards.single { it.saved }
            requireNotNull(tavern.importLibraryHistory(invalid, saved)).join()
            assertEquals(sillyTavernHistoryImportError(), tavern.state.value.feedback)
            assertNull(tavern.state.value.active)
            assertEquals(listOf(source.summary), store.list())

            requireNotNull(tavern.importLibraryHistory(file, saved)).join()
            val imported = requireNotNull(tavern.state.value.active)
            assertEquals("Old maps", imported.summary.title)
            assertArrayEquals(savedCard, imported.backup.originalCard)
            assertEquals(listOf(ChatTurn("user", "Where is the atlas?"), ChatTurn("assistant", "Upstairs.")), imported.backup.turns)
            assertEquals(listOf("On the desk.", "Upstairs."), imported.backup.alternatives[1])
            assertEquals(2, store.list().size)
            assertEquals("Quill", imported.backup.userName)
            assertEquals("Moon Atlas", imported.backup.worldInfo?.name)
            assertArrayEquals(referenced.original, imported.backup.worldInfo?.original)
            val prompt = imported.prompt().preview(imported.backup.turns, "I look at the atlas.")
            assertTrue(prompt.messages.any { it.content.contains("The fictional atlas has a silver compass.") })

            tavern.draft("Keep the draft in the first import.")
            requireNotNull(tavern.importLibraryHistory(file, cards.single { !it.saved })).join()
            val recentImport = requireNotNull(tavern.state.value.active)
            assertArrayEquals(recentCard, recentImport.backup.originalCard)
            assertEquals(imported.backup.turns, recentImport.backup.turns)
            assertEquals("Mira", recentImport.backup.userName)
            assertEquals("A fictional visitor.", recentImport.backup.userPersona)
            assertEquals(world.name, recentImport.backup.worldInfo?.name)
            assertArrayEquals(world.original, recentImport.backup.worldInfo?.original)
            assertEquals(3, store.list().size)
            assertEquals(source.summary, store.open(source.summary.id).summary)
            assertEquals(source.backup.turns, store.open(source.summary.id).backup.turns)
            requireNotNull(tavern.open(imported.summary.id)).join()
            assertEquals("Keep the draft in the first import.", tavern.state.value.draft)

            val missingBook = Files.writeString(root.resolve("Unlinked maps.jsonl"),
                Files.readString(file).replace("moon atlas", "missing atlas"))
            requireNotNull(tavern.importConversations(listOf(file, missingBook))).join()
            assertEquals(2, tavern.state.value.chatImportResult?.added)
            val batch = store.list().filter { it.id !in setOf(source.summary.id, imported.summary.id, recentImport.summary.id) }
                .associate { it.title to store.open(it.id).backup }
            assertEquals(setOf("Old maps", "Unlinked maps"), batch.keys)
            assertEquals("Moon Atlas", batch.getValue("Old maps").worldInfo?.name)
            assertNull(batch.getValue("Unlinked maps").worldInfo)
            assertTrue(batch.values.all { it.userName == "Quill" && it.originalCard == null })
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun retriesAnImportedOversizedTurnWithoutChangingItsText() = runBlocking {
        val root = temporary.newFolder().toPath()
        val store = DesktopStorage(root.resolve("conversations"))
        val text = "Begin fixture\n" + "a".repeat(25_000) + "\nEnd fixture"
        val source = root.resolve("Long note.jsonl")
        Files.writeString(source, JSONObject().put("is_user", true).put("mes", text).toString())
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val connection = ModelConnection(server.url("/v1"), "fixture-model", "fake-fixture-key")
                val tavern = DesktopTavern(scope, store, TestConnections(connection))
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                tavern.importConversation(source)
                val imported = withTimeout(5_000) {
                    tavern.state.first { !it.busy && it.active != null }
                }.active!!

                server.enqueue(MockResponse().setResponseCode(413))
                tavern.send(ReplyAction.Retry)
                val failed = withTimeout(5_000) { tavern.state.first { it.partial == null && it.feedback != null } }
                assertEquals(requestSizeError(), failed.feedback)
                assertEquals(listOf(ChatTurn("user", text)), failed.active?.backup?.turns)
                val rejectedRequest = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS))
                val rejectedMessages = JSONObject(rejectedRequest.body.readUtf8()).getJSONArray("messages")
                assertEquals(text, rejectedMessages.getJSONObject(0).getString("content"))

                val shortHistory = GenerationSettings(historyLength = HistoryLength.Short)
                assertEquals(ReplyAction.Retry, failed.generationReplyRecovery?.action)
                tavern.draft("An unsent follow-up.")
                server.enqueue(stream("Received both ends."))
                tavern.changeGenerationSettings(shortHistory, retryFailedReply = true) {}
                withTimeout(5_000) {
                    tavern.state.first { it.partial == null && it.active?.backup?.turns?.size == 2 }
                }
                val retried = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS))
                val requestMessages = JSONObject(retried.body.readUtf8()).getJSONArray("messages")
                assertEquals(text, requestMessages.getJSONObject(0).getString("content"))
                assertFalse(requestMessages.toString().contains("An unsent follow-up."))
                assertEquals("An unsent follow-up.", tavern.state.value.draft)
                assertEquals(shortHistory, store.open(imported.summary.id).backup.generationSettings)
                assertEquals(
                    listOf(ChatTurn("user", text), ChatTurn("assistant", "Received both ends.")),
                    store.open(imported.summary.id).backup.turns,
                )
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun generationSettingsRetryFinishesTheSameSpeakerAfterAContextError() = runBlocking<Unit> {
        for (hasPartial in listOf(false, true)) {
            val store = DesktopStorage(temporary.newFolder().toPath())
            val host = CharacterCards.create("Mira", "Tracks the fictional tides.", "")
            val guest = ReplyCharacterCard.from(CharacterCards.create("Quill", "Draws a fictional chart.", ""))
            val chat = store.create(ChatBackup(host, emptyList()).withSavedReplyCharacter(guest))
            val id = chat.summary.id
            val hostKey = replyRoundOptions(chat.card, chat.savedReplyCharacters).first().key
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            try {
                MockWebServer().use { server ->
                    val connection = ModelConnection(server.url("/v1"), "fictional-navigator", "")
                    val tavern = DesktopTavern(scope, store, TestConnections(connection))
                    withTimeout(5_000) { tavern.state.first { !it.busy } }
                    requireNotNull(tavern.open(id)).join()

                    val contextError = """{"error":{"code":"context_length_exceeded"}}"""
                    val reply = if (hasPartial) MockResponse().addHeader("Content-Type", "text/event-stream").setBody(
                        """data: {"choices":[{"delta":{"content":"The chart"}}]}""" + "\n\ndata: $contextError\n\n",
                    ) else MockResponse().setResponseCode(400).setBody(contextError)
                    server.enqueue(reply)
                    tavern.draft("Where do we dock?")
                    tavern.replyRound(id, listOf(guest.id, hostKey))
                    val failed = withTimeout(5_000) { tavern.state.first { it.partial == null && it.feedback == contextLengthError() } }
                    assertEquals(if (hasPartial) ReplyAction.Continue else ReplyAction.Retry, failed.generationReplyRecovery?.action)

                    tavern.draft("Do not send this draft.")
                    server.enqueue(stream(if (hasPartial) " shows the harbor." else "The chart shows the harbor."))
                    server.enqueue(stream("The tide is turning."))
                    val settings = GenerationSettings(maxOutputTokens = 512, historyLength = HistoryLength.Short)
                    tavern.changeGenerationSettings(settings, retryFailedReply = true) {}
                    withTimeout(5_000) {
                        tavern.state.first {
                            it.partial == null && it.active?.backup?.turns?.getOrNull(1)?.content == "The chart shows the harbor."
                        }
                    }
                    if (hasPartial) tavern.resumeReplyRound(id)
                    withTimeout(5_000) { tavern.state.first { it.partial == null && it.active?.backup?.turns?.size == 3 } }

                    val turns = store.open(id).backup.turns
                    assertEquals(listOf(null, "Quill", "Mira"), turns.map(ChatTurn::speakerName))
                    assertEquals(listOf("Where do we dock?", "The chart shows the harbor.", "The tide is turning."), turns.map(ChatTurn::content))
                    assertEquals("Do not send this draft.", tavern.state.value.draft)
                    assertEquals(3, server.requestCount)
                    requireNotNull(server.takeRequest(2, TimeUnit.SECONDS))
                    repeat(2) {
                        val request = JSONObject(requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8())
                        assertEquals(512, request.getInt("max_tokens"))
                        assertFalse(request.getJSONArray("messages").toString().contains("Do not send this draft."))
                    }
                }
            } finally {
                scope.cancel()
            }
        }
    }

    @Test
    fun customHistoryPreviewMatchesTheRequestAndSurvivesReopening() = runBlocking<Unit> {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val newest = "Which door can we open?"
        val source = store.create(ChatBackup(null, listOf(
            ChatTurn("user", "An old fictional note."),
            ChatTurn("assistant", "Excluded fictional note.", excludedFromContext = true),
            ChatTurn("assistant", "Fictional beginning " + "x".repeat(1_400) + " and a useful ending."),
            ChatTurn("user", newest),
        )))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val connection = ModelConnection(server.url("/v1"), "fixture-model", "fake-fixture-key")
                val tavern = DesktopTavern(scope, store, TestConnections(connection))
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.open(source.summary.id)).join()
                val settings = GenerationSettings(historyLength = HistoryLength.Custom(1_000))
                tavern.changeGenerationSettings(settings) {}
                val ready = withTimeout(5_000) {
                    tavern.state.first { !it.busy && it.active?.backup?.generationSettings == settings }
                }

                val preview = tavern.requestPreview(ready, ChatPreviewAction.Retry)
                assertEquals(1, preview.history.omittedByLimit)
                assertEquals(1, preview.history.excludedByUser)
                assertTrue(preview.history.shortenedOldest)
                assertEquals(0, server.requestCount)

                server.enqueue(stream("The brass door."))
                tavern.send(ReplyAction.Retry)
                val request = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS))
                val messages = JSONObject(request.body.readUtf8()).getJSONArray("messages")
                assertEquals(preview.messages.map { it.content },
                    List(messages.length()) { messages.getJSONObject(it).getString("content") })
                withTimeout(5_000) {
                    tavern.state.first { it.partial == null && it.active?.backup?.turns?.lastOrNull()?.content == "The brass door." }
                }
                assertEquals(settings, store.open(source.summary.id).backup.generationSettings)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun pinsArchivesAndRestoresAConversationWithItsDraftAndReplyAlternatives() = runBlocking {
        val root = temporary.newFolder().toPath()
        val storage = DesktopStorage(root.resolve("conversations"))
        val card = """{"spec":"chara_card_v2","spec_version":"2.0","data":{"name":"Iona"}}""".encodeToByteArray()
        val turns = listOf(ChatTurn("user", "Where is the archive?"), ChatTurn("assistant", "Past the lantern."))
        val alternatives = mapOf(1 to listOf("Upstairs.", "Past the lantern."))
        val session = storage.create(ChatBackup(card, turns, alternatives, title = "Moonlit notes"))
        val id = session.summary.id
        assertFalse(session.summary.isArchived)
        val keys = TestConnections()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val reopenedScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, storage, keys)
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            tavern.open(id)?.join()
            tavern.draft("Ask about the brass key")
            assertFalse(session.summary.isPinned)
            requireNotNull(tavern.setPinned(true)).join()
            assertTrue(tavern.state.value.active?.summary?.isPinned == true)
            assertTrue(tavern.state.value.sessions.single().isPinned)
            assertEquals("Ask about the brass key", tavern.state.value.draft)
            tavern.setArchived(true)
            withTimeout(5_000) { tavern.state.first { !it.busy && it.active == null } }
            assertTrue(tavern.state.value.sessions.single().isArchived)
            scope.cancel()

            val reopenedStorage = DesktopStorage(root.resolve("conversations"))
            val reopened = DesktopTavern(reopenedScope, reopenedStorage, keys)
            withTimeout(5_000) { reopened.state.first { !it.busy } }
            assertTrue(reopened.state.value.sessions.single().isArchived)
            assertTrue(reopened.state.value.sessions.single().isPinned)
            reopened.open(id)?.join()
            assertEquals("Ask about the brass key", reopened.state.value.draft)
            assertEquals(alternatives, reopened.state.value.active?.backup?.alternatives)
            val exported = root.resolve("archived-chat.zip")
            withTimeout(5_000) { requireNotNull(reopened.export(exported, ChatExportFormat.Backup)).join() }
            val imported = reopenedStorage.importBackup(exported)
            assertFalse(imported.summary.isArchived)
            assertFalse(imported.summary.isPinned)
            assertEquals("Moonlit notes", imported.summary.title)
            assertArrayEquals(card, imported.backup.originalCard)
            assertEquals(turns, imported.backup.turns)

            reopened.setArchived(false)
            withTimeout(5_000) { reopened.state.first { !it.busy && it.active == null } }
            val restored = reopenedStorage.open(id)
            assertFalse(restored.summary.isArchived)
            assertTrue(restored.summary.isPinned)
            assertEquals(session.summary.updatedAt, restored.summary.updatedAt)
            assertEquals(turns, restored.backup.turns)
            assertEquals("Ask about the brass key", reopenedStorage.readDraft(id)?.text)

            requireNotNull(reopened.open(id)).join()
            requireNotNull(reopened.setPinned(false)).join()
            val unpinned = reopenedStorage.open(id)
            assertFalse(unpinned.summary.isPinned)
            assertFalse(reopened.state.value.sessions.single { it.id == id }.isPinned)
            assertEquals(session.summary.updatedAt, unpinned.summary.updatedAt)
            assertEquals("Ask about the brass key", reopened.state.value.draft)
        } finally {
            scope.cancel()
            reopenedScope.cancel()
        }
    }

    @Test
    fun managesListedChatsWithoutReplacingTheOpenConversation() = runBlocking {
        val storage = DesktopStorage(temporary.newFolder().toPath())
        val turns = listOf(ChatTurn("user", "Where is the garden?"), ChatTurn("assistant", "Past the arch."))
        val listed = storage.create(ChatBackup(null, turns, emptyMap(), title = "Garden route"))
        val open = storage.create(ChatBackup(null, emptyList(), emptyMap(), title = "Clock tower"))
        val id = listed.summary.id
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, storage, TestConnections())
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            requireNotNull(tavern.open(open.summary.id)).join()
            tavern.draft("Ask about the bells")
            fun listEntry() = tavern.state.value.sessions.single { it.id == id }

            requireNotNull(tavern.renameConversation("A walk in the garden", listEntry())).join()
            assertEquals("A walk in the garden", listEntry().title)
            requireNotNull(tavern.setPinned(true, listEntry())).join()
            assertTrue(listEntry().isPinned)
            requireNotNull(tavern.setArchived(true, listEntry())).join()
            assertTrue(listEntry().isArchived)
            assertTrue(storage.open(id).summary.isArchived)
            requireNotNull(tavern.setArchived(false, listEntry())).join()

            assertEquals(open.summary, tavern.state.value.active?.summary)
            assertEquals("Ask about the bells", tavern.state.value.draft)
            val restored = storage.open(id)
            assertEquals(listEntry(), restored.summary)
            assertEquals("A walk in the garden", restored.summary.title)
            assertFalse(restored.summary.isArchived)
            assertTrue(restored.summary.isPinned)
            assertEquals(listed.summary.updatedAt, restored.summary.updatedAt)
            assertEquals(turns, restored.backup.turns)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun readingPositionsSurviveSwitchingAndRestartAndCanBeReset() = runBlocking {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val history = listOf(
            ChatTurn("user", "Where is the map?"),
            ChatTurn("assistant", "Look under the lantern."),
            ChatTurn("user", "I found it."),
        )
        val atlas = store.create(ChatBackup(null, history, title = "Atlas"))
        val journal = store.create(ChatBackup(null, history, title = "Journal"))
        val atlasPosition = ChatReadingPosition(1, 40, history.size)
        val journalPosition = ChatReadingPosition(0, 12, history.size)
        val ids = setOf(atlas.summary.id, journal.summary.id, UUID.randomUUID())
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, store, TestConnections())
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            assertTrue(tavern.chatsWithReadingPositions(ids).isEmpty())
            requireNotNull(tavern.open(atlas.summary.id)).join()
            tavern.rememberReadingPosition(atlas.summary.id, atlasPosition)
            assertEquals(setOf(atlas.summary.id), tavern.chatsWithReadingPositions(ids))
            assertEquals("Look under the lantern.", tavern.readingPositionExcerpt(atlas.summary.id))
            assertNull(tavern.readingPositionExcerpt(journal.summary.id))
            requireNotNull(tavern.open(journal.summary.id)).join()
            assertEquals("Look under the lantern.", tavern.readingPositionExcerpt(atlas.summary.id))
            assertNull(tavern.state.value.active?.readingPosition)
            tavern.rememberReadingPosition(journal.summary.id, journalPosition)
            requireNotNull(tavern.open(atlas.summary.id)).join()
            assertEquals(atlasPosition, tavern.state.value.active?.readingPosition)
            assertEquals(setOf(atlas.summary.id, journal.summary.id), tavern.chatsWithReadingPositions(ids))
            assertTrue(tavern.flushLocalChanges())

            val reopened = DesktopTavern(scope, store, TestConnections())
            withTimeout(5_000) { reopened.state.first { !it.busy } }
            requireNotNull(reopened.open(journal.summary.id)).join()
            assertEquals(journalPosition, reopened.state.value.active?.readingPosition)
            assertEquals("Where is the map?", reopened.readingPositionExcerpt(journal.summary.id))
            reopened.rememberReadingPosition(journal.summary.id, null)
            assertEquals(setOf(atlas.summary.id), reopened.chatsWithReadingPositions(ids))
            assertNull(reopened.readingPositionExcerpt(journal.summary.id))
            assertTrue(reopened.flushLocalChanges())
            assertNull(store.open(journal.summary.id).readingPosition)
            assertEquals(atlasPosition, store.open(atlas.summary.id).readingPosition)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun addingAnImageKeepsBothDraftsEditableAndSavesTheImageToItsSourceChat() = runBlocking {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val atlas = store.create(ChatBackup(null, emptyList(), title = "Fictional atlas"))
        val garden = store.create(ChatBackup(null, emptyList(), title = "Fictional garden"))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, store, TestConnections())
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            requireNotNull(tavern.open(atlas.summary.id)).join()
            val ready = CompletableDeferred<List<ChatImage>>()
            val adding = requireNotNull(tavern.addDraftImages(atlas.summary.id, 1, "Could not attach the fictional map.") {
                ready.await()
            })
            assertTrue(tavern.state.value.addingDraftImagesHere)
            tavern.draft("Keep the caption of the imaginary map.")
            tavern.send(ReplyAction.AddWithoutReply)
            assertTrue(store.open(atlas.summary.id).backup.turns.isEmpty())

            requireNotNull(tavern.open(garden.summary.id)).join()
            assertFalse(tavern.state.value.addingDraftImagesHere)
            tavern.draft("A note about the fictional garden.")
            tavern.send(ReplyAction.AddWithoutReply)
            withTimeout(5_000) { tavern.state.first { !it.busy && it.active?.backup?.turns?.size == 1 } }
            tavern.draft("Later garden notes.")
            val file = temporary.newFile("fictional-map.png")
            ImageIO.write(BufferedImage(40, 30, BufferedImage.TYPE_INT_RGB), "png", file)
            val image = readChatImage(file.toPath())
            ready.complete(listOf(image))
            withTimeout(5_000) { adding.join() }

            assertEquals("Later garden notes.", tavern.state.value.draft)
            assertTrue(tavern.state.value.draftImages.isEmpty())
            assertNull(tavern.state.value.pendingDraftImages)
            assertTrue(tavern.flushLocalChanges())
            requireNotNull(tavern.open(atlas.summary.id)).join()
            assertEquals("Keep the caption of the imaginary map.", tavern.state.value.draft)
            assertEquals(listOf(image), tavern.state.value.draftImages)
            assertEquals(tavern.state.value.draft, store.readDraft(atlas.summary.id)?.text)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun draftsSurviveRestartAndCanBeRestoredFromAnOptInChatBackup() = runBlocking {
        val root = temporary.newFolder().toPath()
        val store = DesktopStorage(root.resolve("conversations"))
        val keys = TestConnections()
        val firstScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val secondScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(firstScope, store, keys)
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            tavern.newChat()?.join()
            val original = tavern.state.value.active!!.summary.id
            repeat(20) { tavern.draft("Moon map ${it + 1}") }
            tavern.newChat()?.join()
            val second = tavern.state.value.active!!.summary.id
            assertEquals("", tavern.state.value.draft)
            tavern.draft(" Ask about the cobalt map.\n第二行 ")
            tavern.open(original)?.join()
            assertEquals("Moon map 20", tavern.state.value.draft)
            val zip = root.resolve("export.zip")
            withTimeout(5_000) { requireNotNull(tavern.export(zip, ChatExportFormat.Backup)).join() }
            val imported = store.importBackup(zip)
            assertTrue(imported.backup.turns.isEmpty())
            assertEquals(null, store.readDraft(imported.summary.id))

            val picture = temporary.newFile("fictional-draft.png")
            assertTrue(ImageIO.write(BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB), "png", picture))
            requireNotNull(tavern.attachDraftImages(original, listOf(picture.toPath()))).join()
            val expectedDraft = ChatDraft(-1, "Moon map 20", images = tavern.state.value.draftImages)
            val portable = root.resolve("portable-draft.zip")
            requireNotNull(tavern.export(portable, ChatExportFormat.Backup, includeDraft = true)).join()
            requireNotNull(tavern.importConversation(portable)).join()
            val copy = requireNotNull(tavern.state.value.active)
            assertNotEquals(original, copy.summary.id)
            assertTrue(copy.backup.turns.isEmpty())
            assertNull(copy.backup.draft)
            assertEquals(expectedDraft, store.readDraft(copy.summary.id))
            assertEquals(expectedDraft.text, tavern.state.value.draft)
            assertEquals(expectedDraft.images, tavern.state.value.draftImages)
            assertTrue(copy.summary.id in tavern.state.value.draftChats)
            assertTrue(tavern.flushLocalChanges())
            firstScope.cancel()
            val restarted = DesktopTavern(secondScope, DesktopStorage(root.resolve("conversations")), keys)
            withTimeout(5_000) { restarted.state.first { !it.busy } }
            restarted.open(second)?.join()
            assertEquals(" Ask about the cobalt map.\n第二行 ", restarted.state.value.draft)
            restarted.open(original)?.join()
            assertEquals("Moon map 20", restarted.state.value.draft)
        } finally {
            firstScope.cancel()
            secondScope.cancel()
        }
    }

    @Test
    fun batchDeletionReindexesVersionsAndKeepsTheDraftAndReadingPositionAfterReopening() = runBlocking {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val turns = listOf(
            ChatTurn("user", "Where is the garden?"),
            ChatTurn("assistant", "Follow the stones."),
            ChatTurn("user", "Remove this question."),
            ChatTurn("user", "Where is the lantern?"),
            ChatTurn("assistant", "Remove this answer."),
            ChatTurn("assistant", "Near the gate."),
        )
        val versions = mapOf(
            1 to listOf(turns[1].content, "Take the bridge."),
            4 to listOf(turns[4].content, "Discard this alternate reply."),
            5 to listOf(turns[5].content, "By the oak."),
        )
        val source = store.create(ChatBackup(null, turns, versions, title = "Garden fixture"))
        val untouched = store.create(ChatBackup(null, turns, versions, title = "Other fixture"))
        val draft = "Can I borrow it?"
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val connection = ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")
                val tavern = DesktopTavern(scope, store, TestConnections(connection))
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.open(source.summary.id)).join()
                tavern.draft(draft)
                val picture = temporary.newFile("fictional-garden.png")
                assertTrue(ImageIO.write(BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB), "png", picture))
                requireNotNull(tavern.attachDraftImages(source.summary.id, listOf(picture.toPath()))).join()
                val image = tavern.state.value.draftImages.single()
                assertNull(tavern.deleteMessages(untouched.summary.id, setOf(2, 4)))
                assertNull(tavern.deleteMessages(source.summary.id, setOf(2, 6)))
                assertEquals(turns, store.open(source.summary.id).backup.turns)
                tavern.rememberReadingPosition(source.summary.id, ChatReadingPosition(3, 17, turns.size))
                requireNotNull(tavern.deleteMessages(source.summary.id, setOf(2, 4))).join()

                val cleaned = store.open(source.summary.id)
                assertEquals("Garden fixture", cleaned.summary.title)
                assertEquals(listOf(turns[0], turns[1], turns[3], turns[5]), cleaned.backup.turns)
                assertEquals(mapOf(1 to versions.getValue(1), 3 to versions.getValue(5)), cleaned.backup.alternatives)
                assertEquals(ChatReadingPosition(2, 17, 4), cleaned.validReadingPosition)
                assertEquals(turns, store.open(untouched.summary.id).backup.turns)
                assertEquals(0, server.requestCount)
                assertEquals(ChatDraft(2, draft, beforeDeletion = 3, images = listOf(image)), store.readDraft(source.summary.id))

                val export = temporary.newFolder().toPath().resolve("remaining-garden.zip")
                withTimeout(5_000) { requireNotNull(tavern.export(export, ChatExportFormat.Backup)).join() }
                val restored = Files.newInputStream(export).use(ChatBackups::read)
                assertEquals(cleaned.backup.turns, restored.turns)
                assertEquals(cleaned.backup.alternatives, restored.alternatives)

                requireNotNull(tavern.open(untouched.summary.id)).join()
                requireNotNull(tavern.open(source.summary.id)).join()
                assertEquals(draft, tavern.state.value.draft)
                assertEquals(listOf(image), tavern.state.value.draftImages)
                assertEquals(cleaned.validReadingPosition, tavern.state.value.active?.validReadingPosition)
                tavern.rememberReadingPosition(source.summary.id, ChatReadingPosition(3, 21, 4))
                requireNotNull(tavern.deleteMessage(3)).join()
                assertEquals("user", tavern.state.value.active?.backup?.turns?.last()?.role)
                assertEquals(ChatReadingPosition(2, 0, 3), store.open(source.summary.id).validReadingPosition)
                server.enqueue(stream("Of course."))
                tavern.send()
                withTimeout(5_000) {
                    tavern.state.first { it.partial == null && it.active?.backup?.turns?.lastOrNull()?.content == "Of course." }
                }
                val request = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8()
                assertTrue(request.contains(draft))
                assertTrue(request.contains(turns[0].content))
                assertFalse(request.contains(turns[2].content))
                assertFalse(request.contains(turns[4].content))
                assertFalse(request.contains(turns[5].content))
                assertEquals("", tavern.state.value.draft)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun addsMultipleMessagesLocallyBeforeAskingTheSelectedCharacterToReply() = runBlocking {
        val root = temporary.newFolder().toPath()
        val store = DesktopStorage(root.resolve("conversations"))
        val session = store.create(ChatBackup(null, emptyList()))
        val guest = CharacterCards.create("Arden", "Draws fictional maps.", "")
        store.savedCharacters.save(guest)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val offline = DesktopTavern(scope, store, TestConnections())
            withTimeout(5_000) { offline.state.first { !it.busy } }
            requireNotNull(offline.open(session.summary.id)).join()
            val first = ChatTurn("user", "I enter the archive.")
            offline.draft("  ${first.content}  ")
            offline.send(ReplyAction.AddWithoutReply)
            offline.send(ReplyAction.AddWithoutReply)
            val recorded = withTimeout(5_000) { offline.state.first { !it.busy } }
            assertFalse(recorded.configuring)
            assertNull(recorded.connection)
            assertNull(recorded.partial)
            assertEquals("", recorded.draft)
            assertEquals(first.content, recorded.active?.summary?.title)
            assertEquals(listOf(first), store.open(session.summary.id).backup.turns)
            assertTrue(offline.flushLocalChanges())

            MockWebServer().use { server ->
                val connection = ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")
                val tavern = DesktopTavern(scope, store, TestConnections(connection))
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.open(session.summary.id)).join()
                assertEquals("", tavern.state.value.draft)
                val card = tavern.listCharacters().single { it.saved }
                requireNotNull(tavern.selectReplyCharacter(session.summary.id, card) {}).join()
                val second = ChatTurn("user", "I put the lantern on the desk.")
                tavern.draft(second.content)
                tavern.send(ReplyAction.AddWithoutReply)
                val waiting = withTimeout(5_000) { tavern.state.first { !it.busy } }
                val history = listOf(first, second)
                assertEquals(history, waiting.active?.backup?.turns)
                assertEquals(history, store.open(session.summary.id).backup.turns)
                assertEquals("", waiting.draft)
                assertEquals("Arden", waiting.nextSpeaker?.name)
                assertNull(waiting.partial)
                assertEquals(0, server.requestCount)

                val preview = requireNotNull(waiting.active).prompt().preview(history, "", waiting.nextSpeaker)
                val draft = "Keep this fictional draft."
                tavern.draft(draft)
                server.enqueue(stream("I'll mark the desk on the map."))
                tavern.send(ReplyAction.Retry)
                val reply = ChatTurn(
                    "assistant", "I'll mark the desk on the map.", "Arden", replyCharacterId = characterCardId(guest),
                )
                val completed = withTimeout(5_000) { tavern.state.first {
                    it.partial == null && it.active?.backup?.turns?.lastOrNull() == reply
                } }
                val request = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS))
                val messages = JSONObject(request.body.readUtf8()).getJSONArray("messages")
                val sent = List(messages.length()) { index ->
                    messages.getJSONObject(index).let { ChatTurn(it.getString("role"), it.getString("content")) }
                }
                assertEquals(1, server.requestCount)
                assertEquals(preview.messages, sent)
                assertEquals(history, sent.takeLast(2))
                assertTrue(sent.first().content.contains("Draws fictional maps."))
                assertEquals(history + reply, store.open(session.summary.id).backup.turns)
                assertNull(completed.nextSpeaker)
                assertEquals(draft, completed.draft)
                assertTrue(tavern.flushLocalChanges())
                requireNotNull(tavern.open(session.summary.id)).join()
                assertEquals(draft, tavern.state.value.draft)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun aFailedReplyKeepsTheCommittedTurnAndAnIdenticalNewDraft() = runBlocking {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val key = ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")
                val keys = TestConnections(key)
                val tavern = DesktopTavern(scope, store, keys)
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                tavern.newChat()?.join()
                val id = tavern.state.value.active!!.summary.id
                val message = "Where is the archive?"
                tavern.draft(message)
                server.enqueue(stream("An unfinished answer.", finishReason = "aborted").setBodyDelay(250, TimeUnit.MILLISECONDS))
                tavern.send()
                withTimeout(5_000) { tavern.state.first { !it.committingMessage && it.active?.lastUserIndex == 0 } }
                tavern.draft(message)
                withTimeout(5_000) { tavern.state.first { it.partial == null } }
                assertEquals(message, tavern.state.value.draft)
                assertEquals(listOf(ChatTurn("user", message)), store.open(id).backup.turns)
                assertTrue(tavern.flushLocalChanges())
                assertEquals(ChatDraft(0, message), store.readDraft(id))

                server.enqueue(stream("Past the lantern."))
                tavern.send(ReplyAction.Retry)
                withTimeout(5_000) { tavern.state.first { it.partial == null && it.active?.backup?.turns?.size == 2 } }
                assertEquals(message, tavern.state.value.draft)
                assertEquals(
                    listOf(ChatTurn("user", message), ChatTurn("assistant", "Past the lantern.")),
                    store.open(id).backup.turns,
                )

                // Treat an unremoved pre-send draft as consumed when the user turn is already durable.
                store.writeDraft(id, ChatDraft(-1, message))
                tavern.open(id)?.join()
                assertEquals("", tavern.state.value.draft)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun copiesWorldInfoFromAnArchivedChatAndEditsTheCopyIndependently() = runBlocking {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val sourceWorld = WorldInfo.create("Moon atlas").withEntry(
            null, WorldInfoEntryDetails("Moon gate", listOf("gate"), "The gate opens at dusk.", true, false),
        )
        val source = store.create(ChatBackup(null, emptyList(), title = "Observatory journal", worldInfo = sourceWorld))
        store.setArchived(source.summary, true)
        store.create(ChatBackup(null, emptyList(), title = "A chat without world info"))
        val turns = listOf(ChatTurn("user", "Where is the garden?"), ChatTurn("assistant", "Beyond the gate."))
        val target = store.create(ChatBackup(null, turns, title = "Garden chat", worldInfo = WorldInfo.create("Previous book")))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, store, TestConnections())
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            val sources = tavern.worldInfoSources(target.summary.id)
            val available = sources.single()
            assertEquals(source.summary.id.toString(), available.conversationId)
            assertEquals("Observatory journal", available.title)
            assertEquals("Moon atlas", available.worldName)
            assertTrue(available.archived)
            tavern.open(target.summary.id)?.join()
            tavern.draft("A question for the copied world.")
            tavern.copyWorldInfo(available.conversationId) {}
            val copied = withTimeout(5_000) { tavern.state.first { !it.busy && it.active?.backup?.worldInfo?.name == "Moon atlas" } }
            assertEquals("A question for the copied world.", copied.draft)
            assertEquals(turns, copied.active?.backup?.turns)
            val persistedWorld = requireNotNull(store.readWorldInfo(target.summary.id))
            assertArrayEquals(sourceWorld.original, persistedWorld.original)

            val entry = persistedWorld.entries.single()
            val edited = "The gate opens at dawn."
            tavern.saveWorldInfoEntry(entry.id, entry.details.copy(content = edited)) {}
            withTimeout(5_000) {
                tavern.state.first { !it.busy && it.active?.backup?.worldInfo?.entries?.single()?.details?.content == edited }
            }
            assertEquals(edited, store.readWorldInfo(target.summary.id)?.entries?.single()?.details?.content)
            val settings = WorldInfoSettings(2, true)
            tavern.saveWorldInfoSettings(settings) {}
            withTimeout(5_000) {
                tavern.state.first { !it.busy && it.active?.backup?.worldInfo?.settings == settings }
            }
            requireNotNull(tavern.open(target.summary.id)).join()
            assertEquals(settings, tavern.state.value.active?.backup?.worldInfo?.settings)
            assertEquals(settings, store.readWorldInfo(target.summary.id)?.settings)
            assertEquals("A question for the copied world.", tavern.state.value.draft)
            assertArrayEquals(sourceWorld.original, requireNotNull(store.readWorldInfo(source.summary.id)).original)
            assertTrue(store.open(source.summary.id).summary.isArchived)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun attachesWorldInfoToOneChatAndKeepsItThroughBranchAndRestore() = runBlocking {
        val root = temporary.newFolder().toPath()
        val source = Files.writeString(root.resolve("Glass garden.json"), """
            {"entries":{"0":{"key":["cartographer"],"content":"The iron gate opens with a blue key.","position":4,"depth":0,"role":0,
            "matchPersonaDescription":true,"triggers":["normal","continue"]}}}
        """.trimIndent())
        val store = DesktopStorage(root.resolve("chats"))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val connection = ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")
                val tavern = DesktopTavern(scope, store, TestConnections(connection))
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                val id = store.create(ChatBackup(null, emptyList(), userPersona = "A cartographer.")).summary.id
                requireNotNull(tavern.open(id)).join()
                tavern.draft("Where is the gate?")
                tavern.importWorldInfo(id, source)
                val attached = withTimeout(5_000) { tavern.state.first { !it.busy && it.active?.backup?.worldInfo != null } }
                assertEquals("Where is the gate?", attached.draft)
                assertFalse(requireNotNull(attached.active?.backup?.worldInfo).limited)
                assertEquals(0, server.requestCount)
                val invalid = Files.writeString(root.resolve("Invalid.json"), """{"entries":[]}""")
                tavern.importWorldInfo(id, invalid)
                withTimeout(5_000) { tavern.state.first { !it.busy && it.feedback != null } }
                assertEquals("Glass garden", store.open(id).backup.worldInfo?.name)

                val originalEntry = requireNotNull(store.open(id).backup.worldInfo).entries.single()
                val updated = "The iron gate opens with a copper key."
                tavern.saveWorldInfoEntry(originalEntry.id, originalEntry.details.copy(content = updated)) {}
                withTimeout(5_000) {
                    tavern.state.first { !it.busy && it.active?.backup?.worldInfo?.entries?.single()?.details?.content == updated }
                }
                val editedBytes = requireNotNull(store.open(id).backup.worldInfo).original
                val exportedWorld = root.resolve("Edited world.json")
                requireNotNull(tavern.exportWorldInfo(exportedWorld, id)).join()
                assertArrayEquals(editedBytes, Files.readAllBytes(exportedWorld))

                val beforeSend = tavern.state.value
                val prompt = requireNotNull(beforeSend.active).prompt()
                val preview = prompt.preview(emptyList(), beforeSend.draft)
                val retry = prompt.preview(listOf(ChatTurn("user", beforeSend.draft)), "")
                assertEquals(ChatPreviewAction.Retry, retry.action)
                assertEquals(preview.messages, retry.messages)
                assertEquals(ChatTurn("system", updated), preview.messages.last())
                assertEquals(0, server.requestCount)

                server.enqueue(stream("Try the blue key."))
                tavern.send()
                withTimeout(5_000) { tavern.state.first { it.partial == null && it.active?.backup?.turns?.size == 2 } }
                val payload = JSONObject(server.takeRequest(2, TimeUnit.SECONDS)!!.body.readUtf8()).getJSONArray("messages")
                assertEquals(3, payload.length())
                assertEquals("Where is the gate?", payload.getJSONObject(1).getString("content"))
                assertEquals("system", payload.getJSONObject(2).getString("role"))
                assertEquals(updated, payload.getJSONObject(2).getString("content"))
                assertEquals(preview.messages.map { it.content }, List(payload.length()) { payload.getJSONObject(it).getString("content") })

                server.enqueue(stream("Use the map."))
                tavern.send(ReplyAction.Regenerate)
                withTimeout(5_000) { tavern.state.first { it.partial == null && it.active?.backup?.turns?.last()?.content == "Use the map." } }
                val regenerated = JSONObject(server.takeRequest(2, TimeUnit.SECONDS)!!.body.readUtf8()).getJSONArray("messages")
                assertEquals(2, regenerated.length())
                assertFalse(regenerated.toString().contains(updated))

                server.enqueue(stream(" The gate is marked."))
                tavern.send(ReplyAction.Continue)
                withTimeout(5_000) {
                    tavern.state.first { it.partial == null && it.active?.backup?.turns?.last()?.content == "Use the map. The gate is marked." }
                }
                val continued = JSONObject(server.takeRequest(2, TimeUnit.SECONDS)!!.body.readUtf8()).getJSONArray("messages")
                assertEquals(updated, continued.getJSONObject(2).getString("content"))
                assertEquals("Use the map.", continued.getJSONObject(3).getString("content"))

                tavern.branchFromMessage(0)
                val branch = withTimeout(5_000) { tavern.state.first { !it.busy && it.active?.summary?.id != id }.active!! }
                val archive = root.resolve("branch.zip")
                withTimeout(5_000) { requireNotNull(tavern.export(archive, ChatExportFormat.Backup)).join() }
                val restored = ChatBackups.read(Files.newInputStream(archive))
                assertNull(restored.originalCard)
                assertArrayEquals(editedBytes, requireNotNull(restored.worldInfo).original)
                assertEquals(listOf(ChatTurn("user", "Where is the gate?")), restored.turns)

                tavern.removeWorldInfoEntry(originalEntry.id) {}
                withTimeout(5_000) { tavern.state.first { !it.busy && it.active?.backup?.worldInfo?.entries?.isEmpty() == true } }
                tavern.saveWorldInfoEntry(null, WorldInfoEntryDetails("Lantern", emptyList(), "A lantern glows.", true, true)) {}
                withTimeout(5_000) {
                    tavern.state.first { !it.busy && it.active?.backup?.worldInfo?.entries?.singleOrNull()?.details?.title == "Lantern" }
                }
                assertArrayEquals(editedBytes, requireNotNull(store.open(id).backup.worldInfo).original)
                tavern.removeWorldInfo()
                withTimeout(5_000) { tavern.state.first { !it.busy && it.active?.backup?.worldInfo == null } }
                assertNull(store.open(branch.summary.id).backup.worldInfo)
                assertEquals("Glass garden", store.open(id).backup.worldInfo?.name)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun usesSeparateWorldBooksInTheRequestAndKeepsThemThroughBranchAndRestore() = runBlocking {
        val root = temporary.newFolder().toPath()
        val store = DesktopStorage(root.resolve("chats"))
        fun book(name: String, document: String): WorldInfo = WorldInfo.read(document.trimIndent().encodeToByteArray(), name)
        val primary = book("Atlas", """
            {"entries":{"0":{"key":["map"],"comment":"Atlas note","content":"A fictional map mentions a copper gate."}}}
        """)
        val coast = book("Coast", """
            {"token_budget":3,"entries":{
              "0":{"key":["map"],"comment":"Coast note","content":"Blue dock."},
              "1":{"key":["map"],"comment":"Too long","content":"This long fictional coast entry exceeds its own budget."},
              "2":{"key":["copper gate"],"comment":"Cross-book trigger","content":"Gate."}
            }}
        """).withSettings(WorldInfoSettings(scanDepth = 2, recursive = true, tokenBudget = 3))
        val hills = book("Hills", """
            {"token_budget":3,"entries":{"0":{"key":["map"],"comment":"Hill note","content":"High ridge."}}}
        """)
        store.savedWorldBooks.save(coast.name, coast)
        store.savedWorldBooks.save(hills.name, hills)
        val savedBooks = store.savedWorldBooks.load().associateBy { it.name }
        val start = store.create(ChatBackup(null, emptyList(), worldInfo = primary))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val connection = ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")
                val tavern = DesktopTavern(scope, store, TestConnections(connection))
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.open(start.summary.id)).join()
                val question = "Where is the fictional map?"
                tavern.draft(question)
                for (name in listOf(coast.name, hills.name, coast.name)) {
                    tavern.attachWorldBook(savedBooks.getValue(name)) {}
                    withTimeout(5_000) { tavern.state.first { !it.busy } }
                }
                val snapshot = tavern.state.value
                val coastTrial = tavern.worldBookTrial(
                    snapshot, question, WorldBookTrialEdit.Book.Settings(coast.name, coast.settings.copy(tokenBudget = 1)),
                ).entries.associateBy { it.title }
                assertEquals(LoreTrialExclusion.Budget, coastTrial.getValue("Coast note").exclusion)
                assertNotNull(coastTrial.getValue("Atlas note").activation)
                assertNotNull(coastTrial.getValue("Hill note").activation)
                val atlasTrial = tavern.worldBookTrial(
                    snapshot, question, WorldBookTrialEdit.Book.Settings(null, primary.settings.copy(tokenBudget = 1)),
                ).entries.associateBy { it.title }
                assertEquals(LoreTrialExclusion.Budget, atlasTrial.getValue("Atlas note").exclusion)
                assertNotNull(atlasTrial.getValue("Coast note").activation)
                assertEquals(coast.settings, store.readWorldInfo(start.summary.id, coast.name)?.settings)
                assertEquals(primary.settings, store.readWorldInfo(start.summary.id, null)?.settings)
                assertEquals(0, server.requestCount)
                assertEquals(question, tavern.state.value.draft)

                val note = coast.entries.first()
                val edit = note.details.copy(title = "Local coast note", content = "Grey dock.")
                tavern.saveWorldInfoEntry(note.id, edit, coast.name) {}
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                val localSettings = coast.settings.copy(scanDepth = 3)
                tavern.saveWorldInfoSettings(localSettings, coast.name) {}
                withTimeout(5_000) { tavern.state.first { !it.busy } }

                val temporaryNote = WorldInfoEntryDetails("Temporary note", emptyList(), "Fictional note.", true, true)
                tavern.saveWorldInfoEntry(null, temporaryNote, coast.name) {}
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                val added = requireNotNull(store.readWorldInfo(start.summary.id, coast.name)).entries.single {
                    it.details.title == temporaryNote.title
                }
                tavern.removeWorldInfoEntry(added.id, coast.name) {}
                withTimeout(5_000) { tavern.state.first { !it.busy } }

                val reopened = DesktopStorage(root.resolve("chats")).open(start.summary.id)
                assertEquals(listOf("Coast", "Hills"), reopened.backup.additionalWorldBooks.map { it.name })
                val localCoast = reopened.backup.additionalWorldBooks.first()
                assertEquals(localSettings, localCoast.settings)
                assertEquals(coast.entries.size, localCoast.entries.size)
                assertEquals(edit, localCoast.entries.first().details)
                assertArrayEquals(primary.original, requireNotNull(reopened.backup.worldInfo).original)
                assertArrayEquals(coast.original, store.savedWorldBooks.load().single { it.name == coast.name }.open().original)
                val exportedBook = root.resolve("coast-copy.json")
                requireNotNull(tavern.exportWorldInfo(exportedBook, start.summary.id, coast.name)).join()
                assertArrayEquals(localCoast.original, Files.readAllBytes(exportedBook))
                assertEquals(question, tavern.state.value.draft)
                val preview = reopened.prompt().preview(emptyList(), question)
                assertEquals(
                    setOf("Atlas note" to null, "Local coast note" to "Coast", "Hill note" to "Hills"),
                    preview.worldInfo.orEmpty().map { it.title to it.bookName }.toSet(),
                )
                assertEquals(1, preview.skippedByLoreBudget)
                assertEquals(primary.name, preview.worldInfoName)

                server.enqueue(stream("Follow the fictional map."))
                tavern.send()
                withTimeout(5_000) { tavern.state.first { it.partial == null && it.active?.backup?.turns?.size == 2 } }
                val messages = JSONObject(requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8()).getJSONArray("messages")
                assertEquals(preview.messages.map { it.content }, List(messages.length()) { messages.getJSONObject(it).getString("content") })

                tavern.branchFromMessage(0)
                val branch = requireNotNull(withTimeout(5_000) {
                    tavern.state.first { !it.busy && it.active?.summary?.id != start.summary.id }
                }.active)
                val archive = root.resolve("fictional-branch.zip")
                withTimeout(5_000) { requireNotNull(tavern.export(archive, ChatExportFormat.Backup)).join() }
                val restored = Files.newInputStream(archive).use(ChatBackups::read)
                assertEquals(listOf("Coast", "Hills"), restored.additionalWorldBooks.map { it.name })
                assertArrayEquals(localCoast.original, restored.additionalWorldBooks.first().original)
                assertArrayEquals(hills.original, restored.additionalWorldBooks.last().original)
                assertArrayEquals(primary.original, requireNotNull(restored.worldInfo).original)

                tavern.draft("Keep the fictional draft.")
                tavern.detachWorldBook(coast.name)
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                assertEquals("Keep the fictional draft.", tavern.state.value.draft)
                assertEquals(listOf("Hills"), store.open(branch.summary.id).backup.additionalWorldBooks.map { it.name })
                assertEquals(listOf("Coast", "Hills"), store.open(start.summary.id).backup.additionalWorldBooks.map { it.name })
                assertEquals(listOf("Coast", "Hills"), store.savedWorldBooks.load().map { it.name }.sorted())
                assertEquals(1, server.requestCount)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun newChatDefaultsPersistAndOnlyApplyToFreshChats() = runBlocking {
        val folder = temporary.newFolder().toPath()
        val store = DesktopStorage(folder.resolve("chats"))
        val savedGeneration = GenerationSettings(maxOutputTokens = 256, historyLength = HistoryLength.Short)
        val saved = store.create(ChatBackup(null, listOf(ChatTurn("user", "Where is the atlas?")), generationSettings = savedGeneration))
        val defaults = GenerationSettings(
            temperature = 0.25, maxOutputTokens = 900, historyLength = HistoryLength.Extended,
            advancedSampling = AdvancedSampling(frequencyPenalty = 0.35),
        )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val first = DesktopTavern(scope, store, TestConnections())
            withTimeout(5_000) { first.state.first { !it.busy } }
            requireNotNull(first.open(saved.summary.id)).join()
            first.draft("Keep the map nearby.")
            first.changeNewChatGeneration(defaults) {}
            withTimeout(5_000) { first.state.first { !it.busy && it.newChatGeneration == defaults } }
            assertEquals(savedGeneration, first.state.value.active?.backup?.generationSettings)
            assertEquals("Keep the map nearby.", first.state.value.draft)

            val reopened = DesktopTavern(scope, store, TestConnections())
            withTimeout(5_000) { reopened.state.first { !it.busy } }
            assertEquals(defaults, reopened.state.value.newChatGeneration)
            requireNotNull(reopened.newChat()).join()
            val fresh = requireNotNull(reopened.state.value.active)
            assertEquals(defaults, store.open(fresh.summary.id).backup.generationSettings)

            val card = folder.resolve("archive.json")
            Files.write(card, CharacterCards.create("Mira", "Maps the old library.", "Welcome to the archive."))
            requireNotNull(reopened.importCard(card)).join()
            val preview = requireNotNull(reopened.state.value.cardSelection)
            assertEquals("Mira", preview.card.name)
            assertTrue(preview.canSaveToLibrary)
            assertEquals(fresh.summary.id, reopened.state.value.active?.summary?.id)
            reopened.confirmCard(0)
            val started = withTimeout(5_000) {
                requireNotNull(reopened.state.first { !it.busy && it.active?.summary?.id != fresh.summary.id }.active)
            }
            assertEquals(defaults, started.backup.generationSettings)
            assertEquals("Mira", started.card?.name)
            assertEquals("Welcome to the archive.", started.backup.turns.single().content)

            val export = folder.resolve("archive-chat.zip")
            store.export(export, saved.backup, ChatExportFormat.Backup)
            requireNotNull(reopened.importConversation(export)).join()
            assertEquals(savedGeneration, reopened.state.value.active?.backup?.generationSettings)
            assertEquals(defaults, reopened.state.value.newChatGeneration)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun savesReplacesAndReusesGenerationPresetsIndependentlyOfChats() = runBlocking<Unit> {
        val root = temporary.newFolder().toPath()
        val store = DesktopStorage(root)
        val conversation = store.create(ChatBackup(null, emptyList()))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, store, TestConnections())
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            requireNotNull(tavern.open(conversation.summary.id)).join()
            tavern.draft("Keep this fictional draft.")
            assertTrue(tavern.loadGenerationPresets().isEmpty())

            val original = GenerationPreset("Fictional interview", GenerationSettings(
                temperature = 0.3, maxOutputTokens = 450, historyLength = HistoryLength.Short,
                deepSeekThinking = DeepSeekThinking.Disabled,
            ))
            assertEquals(listOf(original), tavern.saveGenerationPreset(original, null))
            assertEquals(GenerationSettings(), tavern.state.value.active?.backup?.generationSettings)
            val other = GenerationPreset("Fictional long story", GenerationSettings(historyLength = HistoryLength.Extended))
            assertEquals(listOf(other, original), tavern.saveGenerationPreset(other, null))

            val revised = original.copy(name = "Fictional Interview", settings = original.settings.copy(maxOutputTokens = 650))
            val unexpectedSave = runCatching { tavern.saveGenerationPreset(revised, null) }.exceptionOrNull()
            assertTrue(unexpectedSave is IllegalArgumentException)
            assertEquals(listOf(other, original), tavern.loadGenerationPresets())
            assertEquals(listOf(revised, other), tavern.saveGenerationPreset(revised, original))
            assertEquals(listOf(revised, other), DesktopStorage(root).savedGenerationPresets.load())

            tavern.changeGenerationSettings(revised.settings) {}
            withTimeout(5_000) { tavern.state.first { !it.busy && it.active?.backup?.generationSettings == revised.settings } }
            assertEquals(revised.settings, store.open(conversation.summary.id).backup.generationSettings)
            assertEquals("Keep this fictional draft.", tavern.state.value.draft)
            assertEquals(listOf(other), tavern.removeGenerationPreset(revised))
            assertEquals(listOf(other), DesktopStorage(root).savedGenerationPresets.load())
            assertEquals(revised.settings, store.open(conversation.summary.id).backup.generationSettings)

            tavern.changeNewChatGeneration(other.settings) {}
            withTimeout(5_000) { tavern.state.first { !it.busy && it.newChatGeneration == other.settings } }
            requireNotNull(tavern.newChat()).join()
            assertEquals(other.settings, tavern.state.value.active?.backup?.generationSettings)
            assertEquals(revised.settings, store.open(conversation.summary.id).backup.generationSettings)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun startsFreshWithTheCurrentSetupAndKeepsTheSourceScene() = runBlocking<Unit> {
        val root = temporary.newFolder().toPath()
        val store = DesktopStorage(root)
        val card = CharacterCards.create(
            CharacterDetails("Fictional archivist", "Looks after an imaginary collection.", "Welcome, {{user}}."),
            listOf("The archive is open, {{user}}."),
        )
        val previousSpeaker = ReplyCharacterCard.from(CharacterCards.create("Fictional guest", "Draws maps.", ""))
        val preferred = ReplyCharacterCard.from(CharacterCards.create("Fictional keeper", "Labels books.", ""))
        val world = WorldInfo.create("Fictional archive").withEntry(
            null, WorldInfoEntryDetails("Archive rule", emptyList(), "The fictional key is silver.", true, true),
        )
        val generation = GenerationSettings(temperature = 0.3, maxOutputTokens = 300, historyLength = HistoryLength.Short)
        val oldTurns = listOf(
            ChatTurn("user", "The fictional map has been found.", bookmarked = true),
            ChatTurn("assistant", "I will shelve it.", previousSpeaker.card.name, replyCharacterId = previousSpeaker.id),
        )
        val example = ChatBackup(
            card, oldTurns, title = "Old fictional scene", userName = "Mira", worldInfo = world,
            memory = "Mira found the map.", userPersona = "A fictional visitor.",
            replyInstructions = "Keep replies to two sentences.", generationSettings = generation,
            alternatives = mapOf(1 to listOf(oldTurns[1].content, "I will put it on the desk.")),
            replyCharacterCards = mapOf(previousSpeaker.id to previousSpeaker.metadata, preferred.id to preferred.metadata),
            preferredReplyCharacterId = preferred.id,
        )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val model = ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")
                val source = store.create(example, LibraryChat(1000, archived = true), modelOverride = model.storageKey)
                val tavern = DesktopTavern(scope, store, TestConnections(model))
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.open(source.summary.id)).join()
                val oldDraft = "Keep this fictional draft."
                tavern.draft(oldDraft)
                requireNotNull(tavern.startFreshWithSettings()).join()
                val pending = requireNotNull(tavern.state.value.cardSelection)
                assertEquals(UserRole("Mira", example.userPersona), pending.openingRole)
                tavern.dismissCardSelection()
                assertEquals(listOf(source.summary.id), store.list().map { it.id })
                assertEquals(oldDraft, tavern.state.value.draft)

                requireNotNull(tavern.startFreshWithSettings()).join()
                tavern.confirmCard(1)
                val started = requireNotNull(withTimeout(5_000) {
                    tavern.state.first { !it.busy && it.active?.summary?.id != source.summary.id }
                }.active)
                val saved = store.open(started.summary.id)
                assertEquals(listOf(ChatTurn("assistant", "The archive is open, Mira.")), saved.backup.turns)
                assertArrayEquals(card, saved.backup.originalCard)
                assertArrayEquals(world.original, saved.backup.worldInfo?.original)
                assertEquals(generation, saved.backup.generationSettings)
                assertEquals(example.replyInstructions, saved.backup.replyInstructions)
                assertEquals(example.userPersona, saved.backup.userPersona)
                assertEquals(model.storageKey, saved.modelOverride)
                assertEquals(preferred.id, saved.backup.preferredReplyCharacterId)
                assertEquals(setOf(preferred.id), saved.backup.replyCharacterCards.keys)
                assertEquals("", saved.backup.memory)
                assertTrue(saved.backup.alternatives.isEmpty())
                assertFalse(saved.summary.isArchived)
                assertEquals("", tavern.state.value.draft)
                val original = store.open(source.summary.id)
                assertEquals(oldTurns, original.backup.turns)
                assertEquals(example.memory, original.backup.memory)
                assertEquals(example.alternatives, original.backup.alternatives)
                assertTrue(original.summary.isArchived)
                requireNotNull(tavern.open(source.summary.id)).join()
                assertEquals(oldDraft, tavern.state.value.draft)

                val plain = store.create(example.copy(originalCard = null, title = "Fictional free chat"))
                requireNotNull(tavern.open(plain.summary.id)).join()
                requireNotNull(tavern.startFreshWithSettings()).join()
                val freshPlain = requireNotNull(tavern.state.value.active)
                assertNull(freshPlain.card)
                assertNull(freshPlain.modelOverride)
                assertTrue(freshPlain.backup.turns.isEmpty())
                assertEquals(generation, freshPlain.backup.generationSettings)
                assertEquals(example.replyInstructions, freshPlain.backup.replyInstructions)
                assertEquals(preferred.id, freshPlain.backup.preferredReplyCharacterId)
                assertEquals(0, server.requestCount)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun conversationMemoryReplyInstructionsAndGenerationSettingsAreIndependentInBranches() = runBlocking {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val history = listOf(
            ChatTurn("user", "The older orchard story"),
            ChatTurn("assistant", "x".repeat(25_000)),
        )
        val source = store.create(ChatBackup(null, history, title = "Archive"))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val connection = ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")
                val tavern = DesktopTavern(scope, store, TestConnections(connection))
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                tavern.open(source.summary.id)?.join()
                tavern.draft("Where is the map?")
                val memory = "Mira has the blue lantern."
                tavern.changeMemory(memory) {}
                withTimeout(5_000) { tavern.state.first { !it.busy && it.active?.backup?.memory == memory } }
                val instructions = "Reply in short paragraphs."
                tavern.changeReplyInstructions("  $instructions  ") {}
                withTimeout(5_000) { tavern.state.first { !it.busy && it.active?.backup?.replyInstructions == instructions } }
                val generation = GenerationSettings(
                    temperature = 0.0, maxOutputTokens = 768, historyLength = HistoryLength.Extended,
                    deepSeekThinking = DeepSeekThinking.Disabled,
                    advancedSampling = AdvancedSampling(topP = 0.82, frequencyPenalty = 0.35, presencePenalty = -0.2),
                )
                tavern.changeGenerationSettings(generation) {}
                withTimeout(5_000) { tavern.state.first { !it.busy && it.active?.backup?.generationSettings == generation } }
                assertEquals(memory, store.open(source.summary.id).backup.memory)
                assertEquals(instructions, store.open(source.summary.id).backup.replyInstructions)
                assertEquals(generation, store.open(source.summary.id).backup.generationSettings)
                assertEquals(0, server.requestCount)

                tavern.branchFromMessage(0)
                val branch = withTimeout(5_000) {
                    tavern.state.first { !it.busy && it.active?.summary?.id != source.summary.id }.active!!
                }
                assertEquals(memory, branch.backup.memory)
                assertEquals(instructions, branch.backup.replyInstructions)
                assertEquals(generation, branch.backup.generationSettings)
                tavern.changeMemory("") {}
                withTimeout(5_000) { tavern.state.first { !it.busy && it.active?.backup?.memory == "" } }
                assertEquals("", store.open(branch.summary.id).backup.memory)
                assertEquals(memory, store.open(source.summary.id).backup.memory)
                tavern.changeReplyInstructions("") {}
                withTimeout(5_000) { tavern.state.first { !it.busy && it.active?.backup?.replyInstructions == "" } }
                assertEquals("", store.open(branch.summary.id).backup.replyInstructions)
                assertEquals(instructions, store.open(source.summary.id).backup.replyInstructions)
                tavern.changeGenerationSettings(GenerationSettings()) {}
                withTimeout(5_000) { tavern.state.first { !it.busy && it.active?.backup?.generationSettings == GenerationSettings() } }
                assertEquals(generation, store.open(source.summary.id).backup.generationSettings)
                assertEquals(0, server.requestCount)

                tavern.open(source.summary.id)?.join()
                val beforeSend = tavern.state.value
                val active = requireNotNull(beforeSend.active)
                assertEquals("Where is the map?", beforeSend.draft)
                val preview = active.prompt().preview(active.backup.turns, beforeSend.draft)
                assertEquals(ChatPreviewAction.Send, preview.action)
                assertEquals(0, server.requestCount)
                assertEquals(history, store.open(source.summary.id).backup.turns)
                server.enqueue(stream("On the desk."))
                tavern.send()
                withTimeout(5_000) {
                    tavern.state.first { it.partial == null && it.active?.backup?.turns?.lastOrNull()?.content == "On the desk." }
                }
                val request = server.takeRequest(2, TimeUnit.SECONDS)!!.body.readUtf8()
                val payload = JSONObject(request)
                assertEquals(generation.temperature, payload.getDouble("temperature"))
                assertEquals(generation.maxOutputTokens, payload.getInt("max_tokens"))
                assertEquals(generation.advancedSampling.topP, payload.getDouble("top_p"))
                assertEquals(generation.advancedSampling.frequencyPenalty, payload.getDouble("frequency_penalty"))
                assertEquals(generation.advancedSampling.presencePenalty, payload.getDouble("presence_penalty"))
                val messages = payload.getJSONArray("messages")
                val sent = List(messages.length()) { index ->
                    messages.getJSONObject(index).let { ChatTurn(it.getString("role"), it.getString("content")) }
                }
                assertEquals(preview.messages, sent)
                assertEquals(ChatTurn("system", "Conversation memory\n$memory"), sent.first())
                assertEquals(ChatTurn("user", "Where is the map?\n\nReply instructions\n$instructions"), sent.last())
                assertEquals(history[0].content, messages.getJSONObject(1).getString("content"))
                assertEquals(history[1].content, messages.getJSONObject(2).getString("content"))
                assertFalse(payload.has("historyLength"))
                assertFalse(payload.has("thinking"))
                assertEquals(
                    history + ChatTurn("user", "Where is the map?") + ChatTurn("assistant", "On the desk."),
                    store.open(source.summary.id).backup.turns,
                )
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun translatesWithTheConversationModelAndKeepsTheOriginalChat() = runBlocking {
        val root = temporary.newFolder().toPath()
        val storage = DesktopStorage(root)
        val original = ChatTurn("assistant", "The fictional lantern is lit.")
        val other = ChatTurn("user", "Fictional background dialogue.")
        val backup = ChatBackup(null, listOf(other, original), memory = "Fictional memory to leave out.")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val default = ModelConnection(server.url("/v1"), "default-fixture", "synthetic-test-key")
                val translation = ModelConnection(server.url("/v1"), "translation-fixture", "synthetic-test-key")
                val connections = TestConnections(default).apply { save(translation, makeDefault = false) }
                val chat = storage.create(backup, modelOverride = translation.storageKey)
                val tavern = DesktopTavern(scope, storage, connections)
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.open(chat.summary.id)).join()
                val draft = "An unrelated fictional draft."
                tavern.draft(draft)
                val translated = "La lanterne fictive est allumée."
                server.enqueue(stream(translated))
                assertEquals(translated, tavern.translateChatMessage(chat.summary.id, original.content, Locale.FRENCH))
                val payload = JSONObject(requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8())
                assertEquals(translation.model, payload.getString("model"))
                val messages = payload.getJSONArray("messages")
                assertEquals(2, messages.length())
                assertTrue(messages.getJSONObject(0).getString("content").contains("French"))
                assertEquals(original.content, messages.getJSONObject(1).getString("content"))
                assertEquals(backup.turns, storage.open(chat.summary.id).backup.turns)
                assertEquals(draft, tavern.state.value.draft)

                server.enqueue(stream("La lanterne", finishReason = "length"))
                val failure = runCatching {
                    tavern.translateChatMessage(chat.summary.id, original.content, Locale.FRENCH)
                }.exceptionOrNull() as? ModelError
                assertEquals("output_limit", failure?.reason)
                assertEquals(backup.turns, storage.open(chat.summary.id).backup.turns)

                val offline = DesktopTavern(scope, DesktopStorage(root), TestConnections())
                withTimeout(5_000) { offline.state.first { !it.busy } }
                requireNotNull(offline.open(chat.summary.id)).join()
                assertNull(offline.state.value.connection)
                assertEquals(
                    listOf(SavedMessageTranslation(Locale.FRENCH, translated)),
                    offline.savedMessageTranslations(chat.summary.id, original.content),
                )
                assertTrue(offline.savedMessageTranslations(chat.summary.id, other.content).isEmpty())
                assertEquals(2, server.requestCount)
                requireNotNull(offline.deleteMessage(1)).join()
                assertTrue(offline.savedMessageTranslations(chat.summary.id, original.content).isEmpty())
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun excludingSeveralMessagesSurvivesReopenAndKeepsThemOutOfModelRequests() = runBlocking {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val included = ChatTurn("user", "May I see the atlas?")
        val excludedNote = ChatTurn("user", "A fictional private annotation.", bookmarked = true)
        val excludedReply = ChatTurn("assistant", "A fictional sidebar aside.")
        val turns = listOf(excludedNote, included, excludedReply)
        val alternatives = mapOf(2 to listOf(excludedReply.content, "An alternate fictional aside."))
        val source = store.create(ChatBackup(null, turns, alternatives))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val connection = ModelConnection(server.url("/v1"), "context-fixture", "synthetic-test-key")
                val tavern = DesktopTavern(scope, store, TestConnections(connection))
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.open(source.summary.id)).join()
                val draft = "I can return it tomorrow."
                tavern.draft(draft)
                assertTrue(tavern.flushLocalChanges())
                requireNotNull(tavern.setMessagesExcluded(source.summary.id, setOf(0, 2), true)).join()
                assertNull(tavern.setMessagesExcluded(source.summary.id, setOf(1, 99), true))
                assertNull(tavern.setMessagesExcluded(source.summary.id, setOf(0, 2), true))
                assertEquals(0, server.requestCount)
                requireNotNull(tavern.open(source.summary.id)).join()
                val reopened = requireNotNull(tavern.state.value.active)
                assertEquals(
                    listOf(excludedNote.copy(excludedFromContext = true), included, excludedReply.copy(excludedFromContext = true)),
                    reopened.backup.turns,
                )
                assertEquals(alternatives, reopened.backup.alternatives)
                assertEquals(draft, tavern.state.value.draft)

                val preview = tavern.requestPreview(tavern.state.value, ChatPreviewAction.Send)
                assertEquals(listOf(included.content, draft), preview.messages.map(ChatTurn::content))
                assertEquals(2, preview.history.excludedByUser)
                tavern.send(ReplyAction.Continue)
                assertEquals(0, server.requestCount)

                fun checkRequest() {
                    val payload = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8()
                    assertTrue(payload.contains(included.content))
                    assertFalse(payload.contains(excludedNote.content))
                    assertFalse(payload.contains(excludedReply.content))
                }
                server.enqueue(stream("The visitor wants the atlas."))
                tavern.draftMemory(source.summary.id, "")
                checkRequest()
                server.enqueue(stream("I will sign for it."))
                tavern.draftPlayerReply(source.summary.id, "")
                checkRequest()

                server.enqueue(stream("The atlas is ready."))
                tavern.send()
                checkRequest()
                withTimeout(5_000) { tavern.state.first { !it.busy && it.active?.backup?.turns?.size == 5 } }
                requireNotNull(tavern.setMessagesExcluded(source.summary.id, setOf(0, 1, 2), false)).join()
                val restored = requireNotNull(tavern.state.value.active)
                assertEquals(turns, restored.backup.turns.take(3))
                val visible = tavern.requestPreview(tavern.state.value, ChatPreviewAction.Next).messages.map(ChatTurn::content)
                assertTrue(excludedNote.content in visible)
                assertTrue(excludedReply.content in visible)
                assertEquals(3, server.requestCount)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun draftsAsThePlayerWithTheChatModelAndKeepsTheComposerAndTranscriptUntilAccepted() = runBlocking {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val card = CharacterCards.create("Iona", "An archivist.", "")
        val history = listOf(
            ChatTurn("assistant", "The archive is open."),
            ChatTurn("user", "I leave the atlas on the desk.", "Mira"),
            ChatTurn("assistant", "The map is by the blue lamp.", "Arden"),
        )
        val backup = ChatBackup(
            card, history, memory = "The lamp stays lit.", userName = "Mira",
            userPersona = "A visitor who speaks tersely.", replyInstructions = "Assistant instruction to skip.",
        )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val default = ModelConnection(server.url("/v1"), "default-model", "synthetic-test-key")
                val chosen = ModelConnection(server.url("/v1"), "draft-fixture", "synthetic-test-key")
                val connections = TestConnections(default).apply { save(chosen, makeDefault = false) }
                val session = store.create(backup, modelOverride = chosen.storageKey)
                val tavern = DesktopTavern(scope, store, connections)
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.open(session.summary.id)).join()
                tavern.draft("The original composer draft.")
                val edited = "Can I borrow the map?"

                server.enqueue(stream("An incomplete suggestion.", finishReason = "aborted"))
                val failure = runCatching { tavern.draftPlayerReply(session.summary.id, edited) }.exceptionOrNull()
                assertEquals("stream", (failure as? ModelError)?.reason)
                requireNotNull(server.takeRequest(2, TimeUnit.SECONDS))
                assertEquals("The original composer draft.", tavern.state.value.draft)
                assertEquals(history, store.open(session.summary.id).backup.turns)

                val suggested = "May I borrow the map by the lamp?"
                server.enqueue(stream("  $suggested  "))
                assertEquals(suggested, tavern.draftPlayerReply(session.summary.id, edited))
                val payload = JSONObject(requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8())
                assertEquals(chosen.model, payload.getString("model"))
                val messages = payload.getJSONArray("messages")
                assertEquals(2, messages.length())
                assertTrue(messages.getJSONObject(0).getString("content").contains("as the player Mira"))
                val context = messages.getJSONObject(1).getString("content")
                assertTrue(context.contains("A visitor who speaks tersely."))
                assertTrue(context.contains("The lamp stays lit."))
                assertTrue(context.contains("[Character: Iona] The archive is open."))
                assertTrue(context.contains("[Player: Mira] I leave the atlas on the desk."))
                assertTrue(context.contains("[Character: Arden] The map is by the blue lamp."))
                assertTrue(context.endsWith("Current player draft\n$edited"))
                assertFalse(context.contains("Assistant instruction to skip."))
                assertFalse(context.contains("The original composer draft."))
                assertEquals("The original composer draft.", tavern.state.value.draft)
                assertEquals(history, store.open(session.summary.id).backup.turns)

                val approved = "May I borrow the atlas instead?"
                tavern.draft(approved)
                assertTrue(tavern.flushLocalChanges())
                requireNotNull(tavern.open(session.summary.id)).join()
                assertEquals(approved, tavern.state.value.draft)
                assertEquals(history, store.open(session.summary.id).backup.turns)
                assertEquals(2, server.requestCount)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun draftsMemoryWithTheChatModelAndAppliesItOnlyAfterSaving() = runBlocking {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val card = CharacterCards.create("Iona", "Unsent fictional card setting.", "")
        val history = listOf(
            ChatTurn("user", "Unsent older fictional history."),
            ChatTurn("assistant", "x".repeat(13_000) + "I left the atlas on the desk.", "Arden"),
            ChatTurn("user", "Where is the key?"),
        )
        val backup = ChatBackup(
            card, history, memory = "Saved original notes.", userName = "Mira",
            generationSettings = GenerationSettings(maxOutputTokens = 64, historyLength = HistoryLength.Short),
        )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val default = ModelConnection(server.url("/v1"), "default-model", "synthetic-test-key")
                val chosen = ModelConnection(server.url("/v1"), "memory-fixture", "synthetic-test-key")
                val connections = TestConnections(default).apply { save(chosen, makeDefault = false) }
                val session = store.create(backup, modelOverride = chosen.storageKey)
                val tavern = DesktopTavern(scope, store, connections)
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                tavern.open(session.summary.id)?.join()
                tavern.draft("A separate unsent chat draft.")

                server.enqueue(stream("a".repeat(4_001)))
                val failure = runCatching { tavern.draftMemory(session.summary.id, "Current edited notes.") }.exceptionOrNull()
                assertEquals("memory_size", (failure as? ModelError)?.reason)
                requireNotNull(server.takeRequest(2, TimeUnit.SECONDS))
                assertEquals(backup.memory, store.open(session.summary.id).backup.memory)

                val proposed = "Arden left the atlas on the desk. Mira is looking for the key."
                server.enqueue(stream(proposed))
                val result = tavern.draftMemory(session.summary.id, "Keep the atlas safe.")
                assertEquals(proposed, result)
                val payload = JSONObject(requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8())
                assertEquals(chosen.model, payload.getString("model"))
                assertFalse(payload.has("max_tokens"))
                val messages = payload.getJSONArray("messages")
                assertEquals(2, messages.length())
                val material = messages.getJSONObject(1).getString("content")
                assertTrue(material.contains("Keep the atlas safe."))
                assertTrue(material.contains("[Arden] [Earlier part of this message omitted]"))
                assertTrue(material.contains("I left the atlas on the desk."))
                assertTrue(material.contains("[Mira] Where is the key?"))
                assertFalse(material.contains("Unsent"))
                assertFalse(material.contains("Saved original notes."))
                assertFalse(material.contains("A separate unsent chat draft."))
                assertEquals(backup.memory, store.open(session.summary.id).backup.memory)
                assertEquals(history, store.open(session.summary.id).backup.turns)
                assertEquals("A separate unsent chat draft.", tavern.state.value.draft)

                val approved = "$result The lamp is lit."
                tavern.changeMemory(approved) {}
                withTimeout(5_000) { tavern.state.first { !it.busy && it.active?.backup?.memory == approved } }
                assertEquals(approved, store.open(session.summary.id).backup.memory)
                assertEquals(history, store.open(session.summary.id).backup.turns)
                assertEquals("A separate unsent chat draft.", tavern.state.value.draft)
                assertEquals(2, server.requestCount)

                server.enqueue(stream("Under the lamp."))
                tavern.send()
                withTimeout(5_000) { tavern.state.first { it.partial == null && it.active?.backup?.turns?.last()?.content == "Under the lamp." } }
                val next = JSONObject(requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8())
                assertTrue(next.getJSONArray("messages").getJSONObject(0).getString("content").contains(approved))
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun condensesLongEditedNotesWithoutSendingOtherChatContent() = runBlocking {
        val storage = DesktopStorage(temporary.newFolder().toPath())
        val original = ChatBackup(
            null,
            listOf(ChatTurn("user", "Unselected fictional message.")),
            memory = "Previously saved fictional notes.",
            generationSettings = GenerationSettings(historyLength = HistoryLength.Short),
        )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val connection = ModelConnection(server.url("/v1"), "memory-fixture", "synthetic-test-key")
                val session = storage.create(original)
                val tavern = DesktopTavern(scope, storage, TestConnections(connection))
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.open(session.summary.id)).join()
                tavern.draft("Unsent fictional draft.")

                val beginning = "Edited notes about the fictional observatory.\n"
                val ending = "\nThe selected message ends at the blue gate."
                val selection = beginning + "x".repeat(MAX_MEMORY_SOURCE_LENGTH - beginning.length - ending.length) + ending
                val rejected = runCatching {
                    tavern.draftMemory(session.summary.id, selection + "x", notesOnly = true)
                }.exceptionOrNull()
                assertTrue(rejected is IllegalArgumentException)
                assertEquals(0, server.requestCount)

                val proposed = "The fictional observatory is past the blue gate."
                server.enqueue(stream(proposed))
                assertEquals(proposed, tavern.draftMemory(session.summary.id, selection, notesOnly = true))
                val payload = JSONObject(requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8())
                val messages = payload.getJSONArray("messages")
                assertEquals(2, messages.length())
                assertEquals(selection, messages.getJSONObject(1).getString("content"))
                assertEquals(connection.model, payload.getString("model"))
                assertEquals(original.memory, storage.open(session.summary.id).backup.memory)
                assertEquals("Unsent fictional draft.", tavern.state.value.draft)

                tavern.changeMemory(proposed) {}
                withTimeout(5_000) { tavern.state.first { !it.busy && it.active?.backup?.memory == proposed } }
                val stored = storage.open(session.summary.id).backup
                assertEquals(proposed, stored.memory)
                assertEquals(original.turns, stored.turns)
                assertEquals(1, server.requestCount)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun managesReplyVersionsWithoutChangingEarlierMessagesOrDrafts() = runBlocking<Unit> {
        val root = temporary.newFolder().toPath()
        val store = DesktopStorage(root)
        val obsolete = CharacterCards.create("Fictional guest", "Sorts maps.", "")
        val keeper = CharacterCards.create("Fictional keeper", "Holds keys.", "")
        val obsoleteId = characterCardId(obsolete)
        val keeperId = characterCardId(keeper)
        val turns = listOf(
            ChatTurn("user", "Where is the map?"),
            ChatTurn("assistant", "The map is folded.", bookmarked = true),
            ChatTurn("user", "Where is the key?"),
            ChatTurn("assistant", "The key is by the window."),
        )
        val before = store.create(ChatBackup(
            null, turns,
            alternatives = mapOf(
                1 to listOf(turns[1].content, "The map is upstairs."),
                3 to listOf(turns[3].content, "The key is in the cupboard.", "The key is under the lantern."),
            ),
            alternativeSpeakers = mapOf(1 to listOf(null, "Fictional guest"), 3 to listOf(null, "Fictional keeper", null)),
            alternativeCharacterIds = mapOf(1 to listOf(null, obsoleteId), 3 to listOf(null, keeperId, null)),
            replyCharacterCards = mapOf(obsoleteId to obsolete, keeperId to keeper),
            preferredReplyCharacterId = keeperId,
        ))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, store, TestConnections())
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            requireNotNull(tavern.open(before.summary.id)).join()
            tavern.draft("Keep the fictional draft.")
            assertNull(tavern.chooseReplyVersion(1, "The map is upstairs."))
            requireNotNull(tavern.deleteReplyVersion(1, turns[1].content)).join()
            assertEquals(replyVersionDeleteError(), tavern.state.value.feedback)

            requireNotNull(tavern.deleteReplyVersion(1, "The map is upstairs.")).join()
            val withoutOld = store.open(before.summary.id).backup
            assertEquals(turns, withoutOld.turns)
            assertTrue(withoutOld.versionsAt(1).isEmpty())
            assertEquals(setOf(keeperId), withoutOld.replyCharacterCards.keys)

            requireNotNull(tavern.chooseReplyVersion(3, "The key is in the cupboard.")).join()
            requireNotNull(tavern.deleteReplyVersion(3, turns[3].content)).join()
            val updated = store.open(before.summary.id).backup
            assertEquals(turns.dropLast(1), updated.turns.dropLast(1))
            assertEquals("Fictional keeper", updated.turns.last().speakerName)
            assertEquals(keeperId, updated.turns.last().replyCharacterId)
            assertEquals(keeperId, updated.preferredReplyCharacterId)
            assertEquals(listOf("The key is in the cupboard.", "The key is under the lantern."), updated.alternatives[3])
            assertEquals(listOf(keeperId, null), updated.versionsAt(3).map { it.replyCharacterId })
            assertEquals("Keep the fictional draft.", tavern.state.value.draft)

            val exported = root.resolve("fictional-versions.zip")
            store.export(exported, updated, ChatExportFormat.Backup)
            val restored = Files.newInputStream(exported).use { ChatBackups.read(it) }
            assertEquals(updated.turns, restored.turns)
            assertEquals(updated.versionsAt(3), restored.versionsAt(3))
            assertEquals(setOf(keeperId), restored.replyCharacterCards.keys)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun movesSelectedChatsTogetherAndPreservesAnActiveDraft() = runBlocking {
        val directory = temporary.newFolder().toPath()
        val store = DesktopStorage(directory)
        val messages = listOf(ChatTurn("user", "Find the fictional chart."))
        val pinned = store.create(
            ChatBackup(null, messages, title = "Harbor chart"),
            LibraryChat(5000, archived = false, pinned = true),
        ).summary
        val selected = store.create(ChatBackup(null, emptyList(), title = "Tower map"), LibraryChat(7000, false)).summary
        val untouched = store.create(ChatBackup(null, emptyList(), title = "Old notes"), LibraryChat(9000, true)).summary
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, store, TestConnections())
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            requireNotNull(tavern.open(pinned.id)).join()
            tavern.draft("Keep the fictional draft.")

            val ids = setOf(pinned.id, selected.id)
            requireNotNull(tavern.archiveSelected(ids, archived = true) { assertEquals(2, it) }).join()
            assertEquals(pinned.copy(isArchived = true), tavern.state.value.active?.summary)
            assertEquals("Keep the fictional draft.", tavern.state.value.draft)
            val archived = DesktopStorage(directory).list().associateBy { it.id }
            assertEquals(pinned.copy(isArchived = true), archived[pinned.id])
            assertEquals(selected.copy(isArchived = true), archived[selected.id])
            assertEquals(untouched, archived[untouched.id])
            assertEquals(messages, store.open(pinned.id).backup.turns)

            val move = requireNotNull(tavern.state.value.archiveMove)
            assertEquals(ids, move.chatIds)
            requireNotNull(tavern.undoArchiveMove(move)).join()
            assertEquals(pinned, tavern.state.value.active?.summary)
            assertEquals("Keep the fictional draft.", tavern.state.value.draft)
            assertEquals(setOf(pinned, selected, untouched), DesktopStorage(directory).list().toSet())
            assertNull(tavern.state.value.archiveMove)

            requireNotNull(tavern.archiveSelected(ids, archived = true) { assertEquals(2, it) }).join()
            assertNull(tavern.undoArchiveMove(move))
            val superseded = requireNotNull(tavern.state.value.archiveMove)
            requireNotNull(tavern.archiveSelected(ids, archived = false) { assertEquals(2, it) }).join()
            assertNull(tavern.undoArchiveMove(superseded))
            val restore = requireNotNull(tavern.state.value.archiveMove)
            requireNotNull(tavern.undoArchiveMove(restore)).join()
            assertEquals(archived, DesktopStorage(directory).list().associateBy { it.id })
            requireNotNull(tavern.archiveSelected(ids, archived = false) { assertEquals(2, it) }).join()
            assertEquals(setOf(pinned, selected, untouched), DesktopStorage(directory).list().toSet())
            assertEquals("Keep the fictional draft.", tavern.state.value.draft)
            requireNotNull(tavern.open(pinned.id)).join()
            assertEquals("Keep the fictional draft.", tavern.state.value.draft)

            val missing = selected.copy(id = UUID.randomUUID())
            assertEquals(listOf(selected.copy(isArchived = true)), store.archiveSelected(listOf(missing, selected), true))
            assertEquals(null, DesktopStorage(directory).list().firstOrNull { it.id == missing.id })
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun editsEarlierTurnsInTheSameChatAndRestoresAnEarlierReplyVersion() = runBlocking {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val turns = listOf(
            ChatTurn("user", "Where is the observatory?", speakerName = "Mira", bookmarked = true),
            ChatTurn("assistant", "Follow the river.", speakerName = "Iona", bookmarked = true),
            ChatTurn("user", "Can we go now?"),
            ChatTurn("assistant", "After sunset."),
        )
        val base = ChatBackup(
            null, turns,
            alternatives = mapOf(1 to listOf("Follow the river.", "Take the stairs."), 3 to listOf("At noon.", "After sunset.")),
            title = "Night walk",
            alternativeSpeakers = mapOf(1 to listOf("Iona", "Vale")),
        )
        val source = store.create(base)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val connection = ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")
                val tavern = DesktopTavern(scope, store, TestConnections(connection))
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.open(source.summary.id)).join()
                tavern.draft("Bring a lantern.")

                val correctedQuestion = "Where is the northern observatory?"
                requireNotNull(tavern.editMessage(0, correctedQuestion, saveInThisChat = true)).join()
                val correctedReply = "Follow the paved path."
                tavern.editReply(1, correctedReply, saveInThisChat = true)
                val edited = withTimeout(5_000) {
                    tavern.state.first { !it.busy && it.active?.backup?.turns?.get(1)?.content == correctedReply }
                }
                val expected = listOf(turns[0].copy(content = correctedQuestion), turns[1].copy(content = correctedReply)) + turns.drop(2)
                assertEquals(source.summary.id, edited.active?.summary?.id)
                assertEquals("Night walk", edited.active?.summary?.title)
                assertEquals("Bring a lantern.", edited.draft)
                val saved = store.open(source.summary.id).backup
                assertEquals(expected, saved.turns)
                assertEquals(base.versionsAt(1) + ReplyVersion(correctedReply, "Iona"), saved.versionsAt(1))
                assertEquals(base.versionsAt(3), saved.versionsAt(3))
                assertEquals(listOf(source.summary.id), store.list().map { it.id })

                requireNotNull(tavern.chooseReplyVersion(1, "Take the stairs.", allowEarlier = true)).join()
                val restored = store.open(source.summary.id).backup
                assertEquals(expected.toMutableList().apply {
                    set(1, turns[1].copy(content = "Take the stairs.", speakerName = "Vale"))
                }, restored.turns)
                assertEquals(saved.versionsAt(1), restored.versionsAt(1))
                assertEquals(base.versionsAt(3), restored.versionsAt(3))
                assertEquals("Bring a lantern.", tavern.state.value.draft)
                assertEquals(0, server.requestCount)

                server.enqueue(stream("I’ll meet you outside."))
                tavern.send()
                withTimeout(5_000) { tavern.state.first { !it.busy && it.active?.backup?.turns?.size == 6 } }
                val messages = JSONObject(server.takeRequest(2, TimeUnit.SECONDS)!!.body.readUtf8()).getJSONArray("messages")
                val sent = (0 until messages.length()).map { messages.getJSONObject(it).getString("content") }
                assertTrue(sent.any { it.contains(correctedQuestion) })
                assertTrue(sent.any { it.contains("Take the stairs.") })
                assertTrue(sent.any { it.contains("After sunset.") })
                assertTrue(sent.none { it.contains(correctedReply) })
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun editReplyKeepsLatestVersionsAndBranchesEarlierRepliesWithoutSending() = runBlocking {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val card = """{"spec":"chara_card_v2","spec_version":"2.0","data":{"name":"Iona"}}""".encodeToByteArray()
        val world = WorldInfo.read(
            """{"entries":{"0":{"key":[],"constant":true,"content":"The archive has a clock tower."}}}""".encodeToByteArray(),
            "Archive world",
        )
        val original = listOf(
            ChatTurn("assistant", "Welcome to the archive."),
            ChatTurn("user", "Is the map room open?"),
            ChatTurn("assistant", "The map room is locked."),
        )
        val source = store.create(ChatBackup(card, original, title = "Archive", userName = "Mira", worldInfo = world))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val connection = ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")
                val tavern = DesktopTavern(scope, store, TestConnections(connection))
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                tavern.open(source.summary.id)?.join()
                tavern.draft("Keep this draft.")

                val corrected = "  The map room is open.\n"
                tavern.editReply(2, corrected)
                val revised = withTimeout(5_000) {
                    tavern.state.first { !it.busy && it.active?.backup?.turns?.last()?.content == corrected }
                }
                assertEquals(source.summary.id, revised.active?.summary?.id)
                assertEquals("Keep this draft.", revised.draft)
                val saved = store.open(source.summary.id).backup
                assertEquals(original.dropLast(1) + ChatTurn("assistant", corrected), saved.turns)
                assertEquals(mapOf(2 to listOf(original.last().content, corrected)), saved.alternatives)

                val newOpening = "Mira, welcome to the archive."
                tavern.editReply(0, newOpening)
                val branch = withTimeout(5_000) {
                    tavern.state.first { !it.busy && it.active?.summary?.id != source.summary.id }.active!!
                }
                assertEquals(listOf(ChatTurn("assistant", newOpening)), branch.backup.turns)
                assertEquals(mapOf(0 to listOf(original.first().content, newOpening)), branch.backup.alternatives)
                assertArrayEquals(card, branch.backup.originalCard)
                assertArrayEquals(world.original, requireNotNull(branch.backup.worldInfo).original)
                assertEquals("Mira", branch.backup.userName)
                assertEquals("", tavern.state.value.draft)
                assertEquals("Keep this draft.", store.readDraft(source.summary.id)?.text)
                assertEquals(saved.turns, store.open(source.summary.id).backup.turns)
                assertEquals(0, server.requestCount)

                tavern.switchReply(-1)
                withTimeout(5_000) {
                    tavern.state.first { !it.busy && it.active?.backup?.turns?.singleOrNull()?.content == original.first().content }
                }
                tavern.switchReply(1)
                withTimeout(5_000) {
                    tavern.state.first { !it.busy && it.active?.backup?.turns?.singleOrNull()?.content == newOpening }
                }
                server.enqueue(stream("The map is on the desk."))
                tavern.draft("Where is the map?")
                tavern.send()
                withTimeout(5_000) {
                    tavern.state.first { it.partial == null && it.active?.backup?.turns?.size == 3 }
                }
                val request = JSONObject(server.takeRequest(2, TimeUnit.SECONDS)!!.body.readUtf8()).getJSONArray("messages")
                assertEquals(newOpening, request.getJSONObject(1).getString("content"))
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun switchingChatsDuringAReplyKeepsBothDraftsAndSavesTheReplyToItsSource() = runBlocking {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val source = store.create(ChatBackup(null, emptyList(), title = "Fictional archive"))
        val other = store.create(ChatBackup(null, listOf(ChatTurn("user", "A note about a fictional garden.")), title = "Garden"))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val connection = ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")
                val tavern = DesktopTavern(scope, store, TestConnections(connection))
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.open(source.summary.id)).join()
                val firstPart = "The fictional archive at the end of the long passage"
                val finished = "$firstPart is open."
                val firstEvent = "data: {\"choices\":[{\"delta\":{\"content\":${JSONObject.quote(firstPart)}}}]}\n\n"
                server.enqueue(stream(firstPart, " is open.").throttleBody(firstEvent.length.toLong(), 4, TimeUnit.SECONDS))
                tavern.draft("Is the archive open?")
                tavern.send()
                withTimeout(5_000) { tavern.state.first { it.partial == firstPart } }
                assertTrue(tavern.state.value.replyingHere)
                tavern.draft("An archive follow-up.")
                tavern.rememberReadingPosition(source.summary.id, ChatReadingPosition(0L, 22, 1))

                requireNotNull(tavern.open(other.summary.id)).join()
                assertFalse(tavern.state.value.replyingHere)
                assertEquals(source.summary.id, tavern.state.value.replyChat?.summary?.id)
                tavern.draft("An unsent thought about the garden.")
                tavern.send()
                assertEquals(1, server.requestCount)
                assertEquals(other.backup.turns, tavern.state.value.active?.backup?.turns)

                requireNotNull(tavern.open(source.summary.id)).join()
                assertTrue(tavern.state.value.replyingHere)
                assertEquals(listOf(ChatTurn("user", "Is the archive open?")), tavern.state.value.active?.backup?.turns)
                assertEquals("An archive follow-up.", tavern.state.value.draft)
                assertEquals(ChatReadingPosition(0L, 22, 1), tavern.state.value.active?.readingPosition)
                requireNotNull(tavern.open(other.summary.id)).join()

                val completed = withTimeout(7_000) { tavern.state.first { it.replyChat == null } }
                assertEquals(other.summary.id, completed.active?.summary?.id)
                assertEquals(other.backup.turns, completed.active?.backup?.turns)
                assertEquals("An unsent thought about the garden.", completed.draft)
                assertEquals(listOf(ChatTurn("user", "Is the archive open?"), ChatTurn("assistant", finished)), store.open(source.summary.id).backup.turns)
                requireNotNull(tavern.open(source.summary.id)).join()
                assertEquals("An archive follow-up.", tavern.state.value.draft)
                assertEquals(ChatReadingPosition(0L, 22, 2), tavern.state.value.active?.readingPosition)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun failedBackgroundReplyShowsItsConnectionErrorOnlyInTheRequestingChat() = runBlocking {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val source = store.create(ChatBackup(null, emptyList(), title = "Archive"))
        val other = store.create(ChatBackup(null, emptyList(), title = "Garden"))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val connection = ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")
                val tavern = DesktopTavern(scope, store, TestConnections(connection))
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.open(source.summary.id)).join()
                server.enqueue(MockResponse().setResponseCode(401).setHeadersDelay(2, TimeUnit.SECONDS))
                tavern.draft("May I enter the archive?")
                tavern.send()
                withTimeout(5_000) { tavern.state.first { it.replyingHere && !it.committingMessage } }
                requireNotNull(tavern.open(other.summary.id)).join()
                tavern.draft("A fictional garden draft.")
                val finished = withTimeout(5_000) { tavern.state.first { it.replyChat == null } }
                assertEquals(other.summary.id, finished.active?.summary?.id)
                assertNull(finished.feedback)
                assertFalse(finished.canRepairConnection)
                assertEquals("A fictional garden draft.", finished.draft)

                requireNotNull(tavern.open(source.summary.id)).join()
                assertEquals(tr("Check the API key and model access.", "请检查 API Key 和模型权限。"), tavern.state.value.feedback)
                assertTrue(tavern.state.value.canRepairConnection)
                assertEquals(listOf(ChatTurn("user", "May I enter the archive?")), tavern.state.value.active?.backup?.turns)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun retriesAFailedBackgroundContinuationInItsOriginalChat() = runBlocking<Unit> {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val question = ChatTurn("user", "Where is the fictional atlas?")
        val reply = ChatTurn("assistant", "The atlas is")
        val source = store.create(ChatBackup(null, listOf(question, reply), title = "Fictional archive"))
        val other = store.create(ChatBackup(null, emptyList(), title = "Fictional garden"))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val connection = ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")
                val tavern = DesktopTavern(scope, store, TestConnections(connection))
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.open(source.summary.id)).join()
                val draft = "Keep this separate fictional draft."
                tavern.draft(draft)
                server.enqueue(MockResponse().setResponseCode(429).setHeadersDelay(1, TimeUnit.SECONDS))
                tavern.send(ReplyAction.Continue)
                val initial = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8()
                requireNotNull(tavern.open(other.summary.id)).join()
                val background = withTimeout(5_000) { tavern.state.first { it.replyChat == null } }
                assertEquals(other.summary.id, background.active?.summary?.id)
                assertNull(background.replyRetryAction)
                assertNull(background.feedback)

                requireNotNull(tavern.open(source.summary.id)).join()
                assertEquals(ReplyAction.Continue, tavern.state.value.replyRetryAction)
                assertEquals(rateLimitError(), tavern.state.value.feedback)
                assertEquals(listOf(question, reply), store.open(source.summary.id).backup.turns)
                assertEquals(draft, tavern.state.value.draft)

                server.enqueue(stream(" on the shelf."))
                tavern.retryFailedReply()
                val completed = withTimeout(5_000) { tavern.state.first { it.partial == null } }
                val retry = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8()
                assertEquals(initial, retry)
                assertTrue(retry.contains("Continue your last reply"))
                assertFalse(retry.contains(draft))
                assertEquals(draft, completed.draft)
                assertNull(completed.replyRetryAction)
                val saved = store.open(source.summary.id).backup
                assertEquals(listOf(question, ChatTurn("assistant", "The atlas is on the shelf.")), saved.turns)
                assertEquals(listOf("The atlas is", "The atlas is on the shelf."), saved.alternatives[1])
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun stopsAndContinuesAReplyWithoutAddingAnotherUserTurn() = runBlocking {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                server.start(java.net.InetAddress.getByName("127.0.0.1"), 0)
                val url = server.url("/v1").newBuilder().host("127.0.0.1").build()
                val connection = ModelConnection(url, "fixture-model", "synthetic-test-key")
                val tavern = DesktopTavern(scope, store, TestConnections(connection))
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                tavern.newChat()?.join()
                val id = requireNotNull(tavern.state.value.active).summary.id
                val originalQuestion = "Where is the archive?"
                val partial = "It is past"
                val body = "data: {\"choices\":[{\"delta\":{\"content\":${JSONObject.quote(partial)}}}]}\n\n"
                server.enqueue(stream("A late reply.").addHeader("Connection", "close")
                    .setBodyDelay(2, TimeUnit.SECONDS))
                tavern.draft(originalQuestion)
                tavern.send()
                assertTrue(server.takeRequest(2, TimeUnit.SECONDS) != null)
                tavern.stop()
                withTimeout(5_000) { tavern.state.first { it.partial == null } }
                assertEquals(listOf(ChatTurn("user", originalQuestion)), store.open(id).backup.turns)

                server.enqueue(stream(partial).addHeader("Connection", "close")
                    .throttleBody(body.length.toLong(), 2, TimeUnit.SECONDS))
                tavern.send(ReplyAction.Retry)
                val receiving = withTimeout(5_000) { tavern.state.first { it.partial == partial || it.partial == null } }
                assertEquals(receiving.feedback, partial, receiving.partial)
                assertTrue(server.takeRequest(2, TimeUnit.SECONDS) != null)
                tavern.draft("A separate unsent question.")
                assertTrue(tavern.prepareToClose())
                assertNull(tavern.state.value.partial)
                assertEquals(stoppedReplySaved(), tavern.state.value.feedback)
                assertEquals(
                    listOf(ChatTurn("user", originalQuestion), ChatTurn("assistant", partial)),
                    store.open(id).backup.turns,
                )
                assertEquals("A separate unsent question.", tavern.state.value.draft)

                server.enqueue(stream(" the fountain."))
                tavern.send(ReplyAction.Continue)
                val continued = withTimeout(5_000) { tavern.state.first { it.partial == null } }
                val request = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)) {
                    "Expected a continuation request. Feedback: ${continued.feedback}"
                }.body.readUtf8()
                val messages = JSONObject(request).getJSONArray("messages")
                assertEquals(3, messages.length())
                assertEquals(partial, messages.getJSONObject(1).getString("content"))
                assertEquals("user", messages.getJSONObject(2).getString("role"))
                assertTrue(messages.getJSONObject(2).getString("content").startsWith("Continue your last reply from where it ended."))
                assertFalse(request.contains("A separate unsent question."))
                val completed = "It is past the fountain."
                val persisted = store.open(id).backup
                assertEquals(listOf(ChatTurn("user", originalQuestion), ChatTurn("assistant", completed)), persisted.turns)
                assertEquals(mapOf(1 to listOf(partial, completed)), persisted.alternatives)
                assertEquals("A separate unsent question.", continued.draft)
                assertNull(continued.feedback)

                server.enqueue(stream(" An unfinished continuation.", finishReason = "aborted"))
                tavern.send(ReplyAction.Continue)
                withTimeout(5_000) { tavern.state.first { it.partial == null } }
                assertTrue(server.takeRequest(2, TimeUnit.SECONDS) != null)
                assertEquals(persisted.turns, store.open(id).backup.turns)
                assertEquals(persisted.alternatives, store.open(id).backup.alternatives)

                tavern.switchReply(-1)
                withTimeout(5_000) { tavern.state.first { !it.busy && it.active?.backup?.turns?.last()?.content == partial } }
                assertEquals(partial, store.open(id).backup.turns.last().content)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun recoveringAReplyKeepsTheSavedReadingPositionAndHonorsExplicitSearchResults() = runBlocking {
        val root = temporary.newFolder().toPath()
        val storage = DesktopStorage(root)
        val turns = listOf(
            ChatTurn("user", "Where is the fictional atlas?"),
            ChatTurn("assistant", "Under the lamp by the spiral stairs."),
            ChatTurn("user", "What is on the next floor?"),
        )
        val id = storage.create(ChatBackup(null, turns)).summary.id
        val position = ChatReadingPosition(0, 24, turns.size)
        storage.writeReadingPosition(id, position)
        val fragment = DesktopReplyFragment("A fictional observatory.", false, null, null)
        storage.saveReplyCheckpoint(id, storage.replyArchiveHash(id), fragment)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val tavern = DesktopTavern(scope, storage, TestConnections())
            withTimeout(5_000) { tavern.state.first { !it.busy } }
            requireNotNull(tavern.open(id)).join()
            val recovered = requireNotNull(tavern.state.value.active)
            assertEquals(recoveredReply(), tavern.state.value.feedback)
            assertNull(recovered.openingMessage?.key)
            assertEquals(fragment.content, recovered.backup.turns.last().content)
            val updatedPosition = position.copy(messageCount = turns.size + 1)
            assertEquals(updatedPosition, recovered.validReadingPosition)
            assertEquals(updatedPosition, DesktopStorage(root).open(id).validReadingPosition)

            storage.saveReplyCheckpoint(id, storage.replyArchiveHash(id), fragment.copy(content = "The telescopes are ready."))
            requireNotNull(tavern.open(id, revealMessageIndex = 1, searchTerm = "spiral stairs")).join()
            val openedFromSearch = requireNotNull(tavern.state.value.active)
            assertEquals(recoveredReply(), tavern.state.value.feedback)
            assertEquals(1, openedFromSearch.openingMessage?.key)
            assertEquals("spiral stairs", openedFromSearch.openingMessage?.searchTerm)
            assertTrue(requireNotNull(openedFromSearch.openingMessage).temporary)
            val saved = position.copy(messageCount = turns.size + 2)
            assertEquals(saved, openedFromSearch.validReadingPosition)

            requireNotNull(tavern.open(id, revealMessageIndex = 2)).join()
            val openedFromBranch = requireNotNull(tavern.state.value.active)
            val branchJump = requireNotNull(openedFromBranch.openingMessage)
            assertEquals(2, branchJump.key)
            assertTrue(branchJump.temporary)
            assertNull(branchJump.searchTerm)
            assertEquals(saved, openedFromBranch.validReadingPosition)
            assertEquals(saved, storage.open(id).validReadingPosition)

            requireNotNull(tavern.open(id, revealMessageIndex = turns.size + 10)).join()
            assertNull(tavern.state.value.active?.openingMessage)
            assertEquals(saved, tavern.state.value.active?.validReadingPosition)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun recoversBothBurstsAndTheGuestSpeakerAfterTheReplySessionIsLost() = runBlocking {
        val root = temporary.newFolder().toPath()
        val storage = DesktopStorage(root)
        val originalScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val reopenScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val connection = ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")
                val tavern = DesktopTavern(originalScope, storage, TestConnections(connection))
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.newChat()).join()
                val id = requireNotNull(tavern.state.value.active).summary.id
                val guest = ReplyCharacterCard.from(CharacterCards.create("Iona", "Keeps the fictional map.", ""))
                val guestFile = Files.write(root.resolve("fictional-guest.json"), guest.metadata)
                requireNotNull(tavern.selectReplyCharacter(id, guestFile) {}).join()

                val checkpoint = root.resolve(id.toString()).resolve("reply-recovery.json")
                val question = "Where is the map?"
                val bursts = listOf("The blue map", " is by the fictional gate.")
                val expected = bursts.joinToString("")
                val bodyPrefix = bursts.joinToString("") {
                    "data: {\"choices\":[{\"delta\":{\"content\":${JSONObject.quote(it)}}}]}\n\n"
                }
                server.enqueue(stream(*bursts.toTypedArray())
                    .addHeader("Connection", "close").throttleBody(bodyPrefix.length.toLong(), 4, TimeUnit.SECONDS))
                tavern.draft(question)
                tavern.send()
                withTimeout(5_000) { tavern.state.first { it.partial == expected } }
                withTimeout(3_000) {
                    while (runCatching { JSONObject(Files.readString(checkpoint)).getString("content") }.getOrNull() != expected) {
                        delay(25)
                    }
                }
                requireNotNull(originalScope.coroutineContext[Job]).cancelAndJoin()
                assertEquals(listOf(ChatTurn("user", question)), storage.open(id).backup.turns)
                assertTrue(Files.exists(checkpoint))

                val reopened = DesktopTavern(reopenScope, DesktopStorage(root), TestConnections(connection))
                withTimeout(5_000) { reopened.state.first { !it.busy } }
                requireNotNull(reopened.open(id)).join()
                val recovered = requireNotNull(reopened.state.value.active)
                assertEquals(recoveredReply(), reopened.state.value.feedback)
                assertEquals(1, recovered.openingMessage?.key)
                assertFalse(requireNotNull(recovered.openingMessage).temporary)
                assertEquals(
                    listOf(ChatTurn("user", question), ChatTurn("assistant", expected, "Iona", replyCharacterId = guest.id)),
                    recovered.backup.turns,
                )
                assertArrayEquals(guest.metadata, recovered.backup.replyCharacterCards[guest.id])
                assertFalse(Files.exists(checkpoint))
                requireNotNull(reopened.open(id)).join()
                assertNull(reopened.state.value.feedback)
                assertEquals(recovered.backup.turns, reopened.state.value.active?.backup?.turns)
                assertEquals(1, server.requestCount)
            }
        } finally {
            originalScope.cancel()
            reopenScope.cancel()
        }
    }

    @Test
    fun recoversASpeakerRoundAfterTheReplySessionIsLost() = runBlocking {
        val root = temporary.newFolder().toPath()
        val storage = DesktopStorage(root)
        val host = CharacterCards.create("Pip", "Guards the fictional garden.", "")
        val guest = ReplyCharacterCard.from(CharacterCards.create("Iona", "Keeps the fictional map.", ""))
        val last = ReplyCharacterCard.from(CharacterCards.create("Neri", "Carries a fictional lantern.", ""))
        val chat = storage.create(ChatBackup(host, emptyList()).withSavedReplyCharacter(guest).withSavedReplyCharacter(last))
        val id = chat.summary.id
        val speakers = replyRoundOptions(chat.card, chat.savedReplyCharacters)
        val order = listOf(speakers.first().key, guest.id, last.id)
        val originalScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val reopenScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                // Throttle the streamed response after dispatch, leaving request reads at full speed.
                server.dispatcher = object : QueueDispatcher() {
                    override fun peek() = MockResponse()
                }
                val connections = TestConnections(ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key"))
                val tavern = DesktopTavern(originalScope, storage, connections)
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.open(id)).join()
                val question = "Is the fictional garden open?"
                val partial = "The fictional map shows a path."
                val bodyPrefix = "data: {\"choices\":[{\"delta\":{\"content\":${JSONObject.quote(partial)}}}]}\n\n"
                server.enqueue(stream("The gate is open."))
                server.enqueue(stream(partial).addHeader("Connection", "close")
                    .throttleBody(bodyPrefix.length.toLong(), 4, TimeUnit.SECONDS))
                tavern.draft(question)
                tavern.replyRound(id, order)
                repeat(2) { index ->
                    requireNotNull(server.takeRequest(5, TimeUnit.SECONDS)) {
                        val state = tavern.state.value
                        "Expected request ${index + 1}. Received: ${server.requestCount}. " +
                            "Speaker: ${state.replyingSpeaker}. Preview: ${state.partial}. Feedback: ${state.feedback}."
                    }
                }
                val checkpoint = root.resolve(id.toString()).resolve("reply-recovery.json")
                val receiving = withTimeout(5_000) { tavern.state.first { it.partial == partial || it.partial == null } }
                assertEquals(receiving.feedback, partial, receiving.partial)
                withTimeout(5_000) {
                    while (runCatching { JSONObject(Files.readString(checkpoint)).getString("content") }.getOrNull() != partial) {
                        delay(25)
                    }
                }
                requireNotNull(originalScope.coroutineContext[Job]).cancelAndJoin()
                assertEquals(listOf(question, "The gate is open."), storage.open(id).backup.turns.map(ChatTurn::content))

                val reopened = DesktopTavern(reopenScope, DesktopStorage(root), connections)
                withTimeout(5_000) { reopened.state.first { !it.busy } }
                requireNotNull(reopened.open(id)).join()
                val recovered = requireNotNull(reopened.state.value.active).backup.turns
                assertEquals(listOf(question, "The gate is open.", partial), recovered.map(ChatTurn::content))
                assertEquals(listOf(null, "Pip", "Iona"), recovered.map(ChatTurn::speakerName))
                assertEquals(2, server.requestCount)
                assertFalse(Files.exists(checkpoint))

                val draft = "A separate fictional draft."
                reopened.draft(draft)
                server.enqueue(stream("Take the lantern."))
                reopened.resumeReplyRound(id)
                val completed = withTimeout(5_000) {
                    reopened.state.first { it.partial == null && it.active?.backup?.turns?.size == 4 }
                }
                assertEquals("Neri", completed.active?.backup?.turns?.last()?.speakerName)
                assertEquals(recovered, completed.active?.backup?.turns?.dropLast(1))
                assertEquals(draft, completed.draft)
                assertEquals(3, server.requestCount)
                assertNull(storage.loadUnfinishedRound(storage.open(id)))
                val resumedRequest = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8()
                assertTrue(resumedRequest.contains("Carries a fictional lantern."))
                assertTrue(resumedRequest.contains(partial))
                assertFalse(resumedRequest.contains(draft))
            }
        } finally {
            originalScope.cancel()
            reopenScope.cancel()
        }
    }

    @Test
    fun restoresTheWorldInfoTimerWithARecoveredReply() = runBlocking {
        val root = temporary.newFolder().toPath()
        val storage = DesktopStorage(root)
        val world = WorldInfo.read(
            """{"entries":{"0":{"comment":"Fictional gate","key":["gate"],"content":"A fictional gate glows.","sticky":3,"scanDepth":1}}}"""
                .encodeToByteArray(),
            "Fictional archive",
        )
        val session = storage.create(ChatBackup(null, listOf(ChatTurn("user", "Find the gate.")), worldInfo = world))
        val id = session.summary.id
        val prepared = session.prompt().prepareRequest(session.backup.turns, ChatGeneration.Normal)
        val fragment = DesktopReplyFragment("A fictional reply.", false, null, null, prepared.loreActivations)
        storage.saveReplyCheckpoint(id, storage.replyArchiveHash(id), fragment)

        val reopened = DesktopStorage(root)
        val recovered = requireNotNull(reopened.recoverReply(id))
        assertEquals(1, recovered.backup.turns.last().loreActivations.size)
        assertEquals(prepared.loreActivations, recovered.backup.turns.last().loreActivations)
        assertEquals(LoreActivation.Sticky, recovered.prompt().preview(recovered.backup.turns, "Look around.").worldInfo?.single()?.activation)
        assertNull(reopened.recoverReply(id))
    }

    @Test
    fun restoresAnAlternativeAndDiscardsACheckpointForAnOlderArchive() {
        val storage = DesktopStorage(temporary.newFolder().toPath())
        val card = ReplyCharacterCard.from(CharacterCards.create("Iona", "Keeps the fictional map.", ""))
        val turns = listOf(
            ChatTurn("user", "Where is the map?"),
            ChatTurn("assistant", "On the desk.", "Iona", replyCharacterId = card.id),
        )
        val session = storage.create(ChatBackup(null, turns, replyCharacterCards = mapOf(card.id to card.metadata)))
        val id = session.summary.id
        val replacement = DesktopReplyFragment("On the blue desk.", replacesReply = true, speakerName = "Iona", snapshot = null)
        storage.saveReplyCheckpoint(id, storage.replyArchiveHash(id), replacement)

        val recovered = requireNotNull(storage.recoverReply(id))
        assertEquals("On the blue desk.", recovered.backup.turns.last().content)
        assertEquals(listOf("On the desk.", "On the blue desk."), recovered.backup.alternatives[1])
        assertEquals(card.id, recovered.backup.turns.last().replyCharacterId)
        assertArrayEquals(card.metadata, recovered.backup.replyCharacterCards[card.id])
        assertTrue(recovered.hasUnfinishedReply)
        assertTrue(storage.open(id).hasUnfinishedReply)
        assertFalse(recovered.copy(backup = recovered.backup.copy(
            turns = recovered.backup.turns.dropLast(1) + recovered.backup.turns.last().copy(content = "On the desk."),
        )).hasUnfinishedReply)
        assertNull(storage.recoverReply(id))

        storage.saveReplyCheckpoint(id, storage.replyArchiveHash(id), replacement.copy(content = "A stale ending."))
        storage.save(recovered, recovered.backup.copy(memory = "New notes for the fictional scene."))
        assertNull(storage.recoverReply(id))
        assertEquals(recovered.backup.turns, storage.open(id).backup.turns)
        assertNull(storage.recoverReply(id))
    }

    @Test
    fun keepsAReplyWhenTheConnectionEndsEarlyAndContinuesItInPlace() = runBlocking {
        val root = temporary.newFolder().toPath()
        val store = DesktopStorage(root)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val connection = ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")
                val connections = TestConnections(connection)
                val tavern = DesktopTavern(scope, store, connections)
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                requireNotNull(tavern.newChat()).join()
                val id = requireNotNull(tavern.state.value.active).summary.id
                val question = ChatTurn("user", "Where is the atlas?")
                val partial = "It is beside"
                server.enqueue(MockResponse().addHeader("Content-Type", "text/event-stream").setBody(
                    "data: {\"choices\":[{\"delta\":{\"content\":${JSONObject.quote(partial)}}}]}\n\n",
                ))
                tavern.draft(question.content)
                tavern.send()
                withTimeout(5_000) { tavern.state.first { it.partial == null && it.feedback == interruptedReplySaved() } }
                assertEquals(listOf(question, ChatTurn("assistant", partial)), store.open(id).backup.turns)
                assertTrue(server.takeRequest(2, TimeUnit.SECONDS) != null)

                tavern.draft("Keep this unsent question.")
                assertTrue(tavern.prepareToClose())
                val restarted = DesktopTavern(scope, DesktopStorage(root), connections)
                withTimeout(5_000) { restarted.state.first { !it.busy } }
                requireNotNull(restarted.open(id)).join()
                assertTrue(requireNotNull(restarted.state.value.active).hasUnfinishedReply)
                assertEquals("Keep this unsent question.", restarted.state.value.draft)
                assertEquals(1, server.requestCount)

                server.enqueue(stream(" the fountain."))
                restarted.send(ReplyAction.Continue)
                withTimeout(5_000) { restarted.state.first { it.partial == null } }
                val request = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8()
                val messages = JSONObject(request).getJSONArray("messages")
                assertEquals(3, messages.length())
                assertEquals(question.content, messages.getJSONObject(0).getString("content"))
                assertEquals(partial, messages.getJSONObject(1).getString("content"))
                assertTrue(messages.getJSONObject(2).getString("content").startsWith("Continue your last reply"))
                val completed = "It is beside the fountain."
                val saved = store.open(id)
                assertEquals(listOf(question, ChatTurn("assistant", completed)), saved.backup.turns)
                assertEquals(listOf(partial, completed), saved.backup.alternatives[1])
                assertFalse(saved.hasUnfinishedReply)
                assertEquals("Keep this unsent question.", restarted.state.value.draft)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun generatesAndRegeneratesNewRepliesWithoutSendingTheDraft() = runBlocking {
        val store = DesktopStorage(temporary.newFolder().toPath())
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            MockWebServer().use { server ->
                val connection = ModelConnection(server.url("/v1"), "fixture-model", "synthetic-test-key")
                val tavern = DesktopTavern(scope, store, TestConnections(connection))
                withTimeout(5_000) { tavern.state.first { !it.busy } }
                val card = CharacterCards.create("Iona", "A fictional cartographer.", "The lantern is lit.")
                val greeting = ChatTurn("assistant", "The lantern is lit.")
                val draft = "Keep this for later."
                for (originalCard in listOf(null, card)) {
                    val history = if (originalCard == null) listOf(ChatTurn("user", "Is it dark?"), greeting) else listOf(greeting)
                    val source = store.create(ChatBackup(originalCard, history, replyInstructions = "Use short sentences."))
                    val id = source.summary.id
                    requireNotNull(tavern.open(id)).join()
                    tavern.draft(draft)

                    suspend fun requestReply(action: ReplyAction?, response: MockResponse): List<ChatTurn> {
                        server.enqueue(response)
                        if (action == null) tavern.retryFailedReply() else tavern.send(action)
                        withTimeout(5_000) { tavern.state.first { it.partial == null } }
                        val request = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS))
                        val messages = JSONObject(request.body.readUtf8()).getJSONArray("messages")
                        return List(messages.length()) { index ->
                            messages.getJSONObject(index).let { ChatTurn(it.getString("role"), it.getString("content")) }
                        }
                    }

                    val firstTry = requestReply(ReplyAction.Next, stream("An interrupted reply.", finishReason = "aborted"))
                    assertEquals(history, store.open(id).backup.turns)
                    assertEquals(ReplyAction.Next, tavern.state.value.replyRetryAction)
                    val instructionPrefix = "Reply instructions\nUse short sentences.\n\n"
                    val firstDialogueIndex = if (originalCard == null) 0 else 1
                    val prompt = firstTry.last()
                    assertEquals("user", prompt.role)
                    val actionPrefix = if (originalCard == null) "Write a new follow-up" else "Advance the scene"
                    assertTrue(prompt.content.startsWith(instructionPrefix + actionPrefix))
                    assertEquals(history, firstTry.drop(firstDialogueIndex).dropLast(1))

                    assertEquals(firstTry, requestReply(null, stream("The hall lights up.")))
                    assertEquals(history + ChatTurn("assistant", "The hall lights up."), store.open(id).backup.turns)

                    val failedRegeneration = requestReply(ReplyAction.Regenerate, MockResponse().setResponseCode(429))
                    assertEquals(ReplyAction.Regenerate, tavern.state.value.replyRetryAction)
                    assertEquals(firstTry, failedRegeneration)
                    assertEquals(firstTry, requestReply(null, stream("A light appears.")))
                    val saved = store.open(id).backup
                    assertEquals(history + ChatTurn("assistant", "A light appears."), saved.turns)
                    assertEquals(listOf("The hall lights up.", "A light appears."), saved.alternatives[history.size])

                    val earlierTurns = history.dropLast(1)
                    val combined = "${greeting.content}\n\nA light appears."
                    val extended = requestReply(ReplyAction.Continue, stream(" It moves closer."))
                    assertEquals(earlierTurns + ChatTurn("assistant", combined), extended.drop(firstDialogueIndex).dropLast(1))
                    assertTrue(extended.last().content.startsWith(instructionPrefix + "Continue your last reply"))
                    val afterExtension = history + ChatTurn("assistant", "A light appears. It moves closer.")
                    val preview = store.open(id).prompt().preview(afterExtension, "")
                    assertEquals(ChatPreviewAction.Next, preview.action)
                    val following = requestReply(ReplyAction.Next, stream("The light stops."))
                    assertEquals(preview.messages, following)
                    assertEquals(earlierTurns + ChatTurn("assistant", "$combined It moves closer."), following.drop(firstDialogueIndex).dropLast(1))
                    assertEquals(afterExtension + ChatTurn("assistant", "The light stops."), store.open(id).backup.turns)
                    assertEquals(draft, tavern.state.value.draft)
                }
            }
        } finally {
            scope.cancel()
        }
    }

    private fun stream(vararg delta: String, finishReason: String? = null, usage: TokenUsage? = null): MockResponse = MockResponse()
        .addHeader("Content-Type", "text/event-stream")
        .setBody(buildString {
            for (part in delta) {
                append("data: {\"choices\":[{\"delta\":{\"content\":${JSONObject.quote(part)}}}]}\n\n")
            }
            if (finishReason != null) {
                append("data: {\"choices\":[{\"delta\":{},\"finish_reason\":${JSONObject.quote(finishReason)}}]}\n\n")
            }
            if (usage != null) {
                val counts = JSONObject().put("prompt_tokens", usage.input).put("completion_tokens", usage.output).put("total_tokens", usage.total)
                append("data: {\"choices\":[],\"usage\":$counts}\n\n")
            }
            append("data: [DONE]\n\n")
        })

    private class TestConnections(initial: ModelConnection? = null) : DesktopConnectionStore {
        private var profiles = ConnectionProfiles(listOfNotNull(initial))
        var saves = 0
            private set

        override fun load() = profiles

        override fun save(connection: ModelConnection, makeDefault: Boolean): ConnectionProfiles {
            profiles = profiles.save(connection, makeDefault)
            saves++
            return profiles
        }

        override fun addCatalogModels(
            address: String,
            apiKey: String,
            modelIds: List<String>,
            streamReplies: Boolean,
        ): ConnectionProfiles {
            val updated = profiles.addCatalogModels(address, apiKey, modelIds, streamReplies)
            if (updated !== profiles) saves++
            profiles = updated
            return profiles
        }

        override fun selectDefault(id: ConnectionId): ConnectionProfiles {
            profiles = profiles.select(id)
            return profiles
        }

        override fun remove(id: ConnectionId): ConnectionProfiles {
            profiles = profiles.remove(id)
            return profiles
        }
    }
}
