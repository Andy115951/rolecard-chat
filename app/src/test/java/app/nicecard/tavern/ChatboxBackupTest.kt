package app.nicecard.tavern

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ChatboxBackupTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun importsV2ChatAndOlderThreadAsSeparateConversations() = runBlocking {
        val input = archive(
            """{"format":"chatbox-backup","formatVersion":2,"sessions":[{"path":"sessions/demo/session.json"}]}""",
            "settings.json" to """{"apiKey":"fictional-test-key"}""",
            "sessions/demo/session.json" to """
                {"name":"Harbor","starred":true,"messages":[
                  {"role":"system","content":"Internal seed"},
                  {"role":"user","contentParts":[{"type":"text","text":"Where is the map?"}]},
                  {"role":"assistant","timestamp":1760000000000,"contentParts":[
                     {"type":"reasoning","text":"Internal thoughts"},
                     {"type":"text","text":"In the archive."},
                     {"type":"text","text":"Ask Mira."}
                  ]}],
                 "threads":[{"name":"Yesterday","messages":[{"role":"assistant","content":"The ferry arrived."}]}]
                }
            """.trimIndent(),
        )
        val migration = requireNotNull(input.inputStream().use { ChatBackupMigration.prepare(it, temporary.root) })
        val restored = chats(migration)
        assertEquals(ChatMigrationSource.Chatbox, migration.source)
        assertEquals(listOf("Harbor", "Harbor · Yesterday"), restored.map { it.preview.title })
        assertEquals(1760000000000L, restored.first().record.updatedAt)
        assertTrue(restored.all { it.record.pinned })
        val messages = migration.file.inputStream().use { ChatLibrary.readChatPreview(it, migration.overview, restored.first()) }
        assertEquals(listOf("Where is the map?", "In the archive.  Ask Mira."), messages.map { it.excerpt })
        assertFalse(migration.overview.hasLibraryItems)
    }

    @Test
    fun v3FollowsTheSelectedBranchAndReportsAnUnreadableSession() = runBlocking {
        val input = archive(
            """{"format":"chatbox-backup","formatVersion":3,"layout":"rows"}""",
            "sessions/demo.jsonl" to """
                {"type":"session","session":{"name":"Harbor","archivedAt":1760000000000}}
                {"type":"thread","thread":{"threadId":"thread","rootMessageId":"question"}}
                {"type":"message","message":{"messageId":"old","threadId":"thread","parentMessageId":"question","message":{"role":"assistant","content":"Unselected answer"}}}
                {"type":"message","message":{"messageId":"new","threadId":"thread","parentMessageId":"question","message":{"role":"assistant","contentParts":[{"type":"text","text":"Selected answer"},{"type":"tool-call","result":"Unimported tool output"}]}}}
                {"type":"message","message":{"messageId":"question","threadId":"thread","activeChildId":"new","message":{"role":"user","content":"Question"}}}
            """.trimIndent(),
            "sessions/broken.jsonl" to "not JSON",
        )
        val migration = requireNotNull(ChatBackupMigration.prepare(input, temporary.root))
        val chat = chats(migration).single()
        val messages = migration.file.inputStream().use { ChatLibrary.readChatPreview(it, migration.overview, chat) }
        assertEquals(listOf("Question", "Selected answer"), messages.map { it.excerpt })
        assertEquals(1, migration.skippedFiles)
        assertTrue(chat.record.archived)
    }

    @Test
    fun rejectsManifestPathsOutsideTheConversationDirectory() {
        val input = archive(
            """{"format":"chatbox-backup","formatVersion":2,"sessions":[{"path":"settings.json"}]}""",
            "settings.json" to """{"messages":[{"role":"assistant","content":"Do not import"}]}""",
        )
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { ChatBackupMigration.prepare(input, temporary.root) }
        }
    }

    private suspend fun chats(migration: PreparedChatMigration): List<LibraryRestoreChat> =
        migration.file.inputStream().use { ChatLibrary.readRestoreChoices(it, migration.overview).chats }

    private fun archive(manifest: String, vararg files: Pair<String, String>): File =
        temporary.newFile().also { file ->
            ZipOutputStream(file.outputStream()).use { zip ->
                for ((path, content) in listOf("manifest.json" to manifest) + files) {
                    zip.putNextEntry(ZipEntry(path))
                    zip.write(content.encodeToByteArray())
                    zip.closeEntry()
                }
            }
        }
}
