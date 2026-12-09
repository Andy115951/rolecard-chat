package app.nicecard.tavern

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.file.Files
import java.util.UUID

class LocalBackupsTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun savesOnlyWhenDueAndRetainsFiveAuthenticVersions() {
        runBlocking {
            val directory = temporary.newFolder().toPath()
            var key: ByteArray? = null
            var timestamp = 100L
            var fail = false
            val title = "Fictional beacon notes"
            val backups = LocalBackups(directory, { create -> keyForTest(key, create) { key = it } }, { timestamp }) { output ->
                ChatLibrary.write(output, listOf(LibraryChat(timestamp, false))) {
                    if (fail) throw IOException("Synthetic write failure")
                    ChatBackup(null, listOf(ChatTurn("user", title)))
                }
                true
            }
            assertEquals(LocalBackupResult.Unchanged, backups.create())
            backups.setEnabled(true)
            assertEquals(LocalBackupResult.Saved, backups.create())
            assertEquals(LocalBackupResult.Unchanged, backups.create())
            timestamp += LOCAL_BACKUP_INTERVAL_MS
            assertEquals(LocalBackupResult.Saved, backups.create())
            repeat(5) {
                timestamp++
                assertEquals(LocalBackupResult.Saved, backups.create(force = true))
            }
            val versions = backups.state.value.versions
            assertEquals(LOCAL_BACKUP_RETENTION, versions.size)
            val newest = versions.first()
            assertEquals(timestamp, newest.createdAt)
            val encrypted = Files.readAllBytes(directory.resolve("${newest.id}.rcbackup"))
            assertFalse(encrypted.decodeToString().contains(title))
            val overview = backups.open(newest).use(ChatLibrary::readOverview)
            assertEquals(1, overview.chatCount)
            var restoredTitle: String? = null
            backups.open(newest).use { input ->
                ChatLibrary.read(input, expectedOverview = overview, verifySourceEnd = true) { _, _, item ->
                    restoredTitle = item.turns.single().content
                }
            }
            assertEquals(title, restoredTitle)

            fail = true
            timestamp++
            assertEquals(LocalBackupResult.Failed, backups.create(force = true))
            assertEquals(versions, backups.state.value.versions)
            assertTrue(Files.newDirectoryStream(directory, ".backup-*.tmp").use { it.none() })
            backups.setEnabled(false)
            assertEquals(versions, backups.refresh().versions)
            assertFalse(backups.state.value.enabled)
        }
    }

    @Test
    fun exportedHistoryContainsTheSelectedVersionsDraftAndLibrary() = runBlocking {
        val directory = temporary.newFolder().toPath()
        var key: ByteArray? = null
        var timestamp = 100L
        var draft = "An unsent fictional note from the shore."
        val rules = WorldInfo.create("Fictional lighthouse rules")
        val book = SavedWorldBooks(directory.resolve("books.json")).save(rules.name, rules).single()
        val card = CharacterCards.create("Fictional lighthouse keeper", "Keeps a fictional log.", "")
        val templateId = UUID.randomUUID()
        val template = OpeningTemplate(ChatBackup(null, emptyList(), title = "Fictional lighthouse visit"), null)
        val backups = LocalBackups(directory, { create -> keyForTest(key, create) { key = it } }, { timestamp }) { output ->
            ChatLibrary.write(
                output, listOf(LibraryChat(timestamp, true)),
                savedCardCount = 1, cardAt = { card },
                savedWorldBooks = listOf(book),
                userRoleLibrary = UserRoleLibrary(listOf(UserRole("Fictional navigator", "Reads the fictional map."))),
                generationPresets = listOf(GenerationPreset("Fictional low tide", GenerationSettings(temperature = 0.6))),
                quickPhrases = listOf(QuickPhrase("Fictional tide check", "What is the next tide?")),
                openingTemplateIds = listOf(templateId), openingTemplateAt = { template },
            ) {
                ChatBackup(null, listOf(ChatTurn("user", "A fictional shore")), draft = ChatDraft(0, draft))
            }
            true
        }
        assertEquals(LocalBackupResult.Saved, backups.create(force = true))
        val earlier = backups.state.value.versions.single()
        draft = "A newer fictional note from the hill."
        timestamp++
        assertEquals(LocalBackupResult.Saved, backups.create(force = true))
        val versions = backups.state.value.versions

        val output = ByteArrayOutputStream()
        backups.exportPortableZip(earlier) { it.copyTo(output) }
        val zip = output.toByteArray()
        val overview = zip.inputStream().use(ChatLibrary::readOverview)
        assertEquals(1, overview.archivedCount)
        assertEquals(1, overview.savedWorldBookCount)
        val inventory = backups.open(earlier).use { ChatLibrary.readItemInventory(it, overview) }
        assertEquals(
            mapOf(
                LibraryItemKind.CharacterCard to listOf("Fictional lighthouse keeper"),
                LibraryItemKind.WorldBook to listOf(book.name),
                LibraryItemKind.OpeningTemplate to listOf("Fictional lighthouse visit"),
                LibraryItemKind.UserRole to listOf("Fictional navigator"),
                LibraryItemKind.GenerationPreset to listOf("Fictional low tide"),
                LibraryItemKind.QuickPhrase to listOf("Fictional tide check"),
            ),
            inventory.names,
        )
        assertEquals(inventory, zip.inputStream().use { ChatLibrary.readItemInventory(it, overview) })
        val selection = LibraryItemRestoreSelection(
            "fictional-backup",
            setOf(
                LibraryItemPosition(LibraryItemKind.WorldBook, 0),
                LibraryItemPosition(LibraryItemKind.QuickPhrase, 0),
            ),
            inventory.sourceHash,
        )
        assertTrue(inventory.contains(selection))
        val selected = backups.open(earlier).use { source ->
            ChatLibrary.read(source, expectedOverview = overview, libraryItemsOnly = true, selectedItems = selection) { _, _, _ ->
                error("Selected items cannot restore chats")
            }
        }
        assertEquals(0, selected.chatCount)
        assertEquals(listOf(book), selected.savedWorldBooks)
        assertEquals(listOf("Fictional tide check"), selected.quickPhrases.map(QuickPhrase::name))
        assertTrue(selected.userRoleLibrary.roles.isEmpty())
        assertTrue(selected.generationPresets.isEmpty())
        var exported: ChatBackup? = null
        zip.inputStream().use { source ->
            ChatLibrary.read(
                source, restoreCard = { _, _ -> }, restoreTemplate = { _, _ -> },
                expectedOverview = overview, expectedSourceHash = inventory.sourceHash,
            ) { _, _, backup ->
                exported = backup
            }
        }
        assertEquals("A fictional shore", exported?.turns?.single()?.content)
        assertEquals("An unsent fictional note from the shore.", exported?.draft?.text)
        assertEquals(versions, backups.state.value.versions)
    }

    @Test
    fun aCorruptedFinalSegmentCannotPassRestoreValidation() {
        runBlocking {
            val directory = temporary.newFolder().toPath()
            var key: ByteArray? = null
            val archive = ByteArrayOutputStream()
            ChatLibrary.write(archive, listOf(LibraryChat(0, false))) {
                ChatBackup(null, listOf(ChatTurn("user", "A fictional shore")))
            }
            val backups = LocalBackups(directory, { create -> keyForTest(key, create) { key = it } }) { output ->
                archive.writeTo(output)
                // A ZIP reader can finish parsing entries before Tink reads its final segment.
                output.write(ByteArray(2_200_000))
                true
            }
            assertEquals(LocalBackupResult.Saved, backups.create(force = true))
            val version = backups.state.value.versions.single()
            val file = directory.resolve("${version.id}.rcbackup")
            val ciphertext = Files.readAllBytes(file)
            ciphertext[ciphertext.lastIndex] = (ciphertext.last().toInt() xor 1).toByte()
            Files.write(file, ciphertext)
            val overview = backups.open(version).use(ChatLibrary::readOverview)
            assertEquals(1, overview.chatCount)
            var destinationOpened = false
            assertThrows(IOException::class.java) {
                runBlocking { backups.exportPortableZip(version) { destinationOpened = true } }
            }
            assertFalse(destinationOpened)
            assertThrows(IOException::class.java) {
                runBlocking { backups.open(version).use { ChatLibrary.readChatChoices(it, overview) } }
            }
            for (selection in listOf(null, setOf(0))) {
                assertThrows(IOException::class.java) {
                    runBlocking {
                        backups.open(version).use { input ->
                            ChatLibrary.read(input, verifySourceEnd = true, selectedChats = selection) { _, _, _ -> }
                        }
                    }
                }
            }
        }
    }

    private fun keyForTest(existing: ByteArray?, create: (() -> ByteArray)?, save: (ByteArray) -> Unit): ByteArray =
        existing?.copyOf() ?: requireNotNull(create).invoke().also { save(it.copyOf()) }
}
