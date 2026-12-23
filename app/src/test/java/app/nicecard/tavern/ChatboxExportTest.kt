package app.nicecard.tavern

import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipFile

class ChatboxExportTest {
    @get:Rule val temporary = TemporaryFolder()

    private val time = 1_792_501_800_000L
    private val image = requireNotNull(javaClass.getResourceAsStream("/fictional-color-card.jpg"))
        .use { ChatImage.fromJpeg(it.readBytes()) }
    private val question = "Wharf \"A\" \\ north\n\n码头 🚤\t"
    private val example = ChatBackup(
        originalCard = null,
        title = "../Port/湾",
        userName = "Linn",
        turns = listOf(
            ChatTurn("user", question, images = listOf(image)),
            ChatTurn("assistant", "Omitted text", excludedFromContext = true),
            ChatTurn("assistant", "East", "Iona"),
            ChatTurn("assistant", "", images = listOf(image)),
            ChatTurn("user", "What next?"),
            ChatTurn("assistant", "A lantern"),
        ),
        alternatives = mapOf(1 to listOf("Omitted text", "Omitted version"), 2 to listOf("West", "East")),
        alternativeSpeakers = mapOf(2 to listOf("Robin", "Iona")),
        draft = ChatDraft(4, "Unsent line"),
        userPersona = "Persona text",
        memory = "Story memory",
        replyInstructions = "Do not export instructions",
    )

    private suspend fun archive(
        chats: List<ChatBackup> = listOf(example),
        options: ChatboxExportOptions = ChatboxExportOptions(),
    ): File {
        val file = temporary.newFile()
        val index = chats.indices.map { LibraryChat(time - it, archived = it == 0, pinned = it == 0) }
        file.outputStream().use { output -> ChatboxExport.write(output, index, options, "Free chat") { chats[it] } }
        return file
    }

    private fun ZipFile.bytes(path: String) = getInputStream(requireNotNull(getEntry(path))).use { it.readBytes() }
    private fun ZipFile.manifest() = JSONObject(bytes("manifest.json").decodeToString())
    private fun ZipFile.session(index: Int = 0) =
        JSONObject(bytes(manifest().getJSONArray("sessions").getJSONObject(index).getString("path")).decodeToString())

    @Test
    fun v2DescriptorsMatchTheExactUtf8AndImageBytesWithoutPrivateSettings() = runBlocking {
        ZipFile(archive()).use { zip ->
            val manifest = zip.manifest()
            assertEquals("chatbox-backup", manifest.getString("format"))
            assertEquals(2, manifest.getInt("formatVersion"))
            assertEquals(0, manifest.getJSONObject("data").length())
            assertEquals("""["conversations"]""", manifest.getJSONArray("exportItems").toString())
            assertEquals(1, manifest.getJSONObject("stats").getInt("sessionCount"))
            assertEquals(1, manifest.getJSONObject("stats").getInt("resourceCount"))
            assertEquals(3, zip.size())
            val descriptor = manifest.getJSONArray("sessions").getJSONObject(0)
            val resource = manifest.getJSONArray("resources").getJSONObject(0)
            for (item in listOf(descriptor, resource)) {
                val bytes = zip.bytes(item.getString("path"))
                val checksum = item.getJSONObject("checksum")
                assertEquals(bytes.size, item.getInt("size"))
                assertEquals("sha256", checksum.getString("algorithm"))
                assertEquals(MessageDigest.getInstance("SHA-256").digest(bytes).toHexString(), checksum.getString("value"))
            }
            val session = zip.session()
            val id = session.getString("id")
            assertEquals("sessions/$id/session.json", descriptor.getString("path"))
            assertEquals(id, descriptor.getJSONObject("meta").getString("id"))
            assertEquals(example.title, session.getString("name"))
            assertEquals(time, session.getLong("archivedAt"))
            assertTrue(session.getBoolean("starred"))
            assertTrue(session.getJSONObject("settings").length() == 0)
            val raw = session.toString() + manifest.toString()
            for (hidden in listOf("Omitted", "Unsent line", example.userPersona, example.memory, example.replyInstructions)) {
                assertFalse(raw.contains(hidden))
            }
            assertArrayEquals(image.jpeg(), zip.bytes(resource.getString("path")))
            assertEquals("image/jpeg", resource.getString("mimeType"))
            assertEquals("data-url-base64", resource.getString("encoding"))
            assertEquals(id, resource.getJSONArray("sessionIds").getString(0))
            assertEquals(resource.getString("id"), descriptor.getJSONArray("resourceIds").getString(0))
            val key = resource.getJSONArray("originalStorageKeys").getString(0)
            val messages = session.getJSONArray("messages")
            assertEquals(5, messages.length())
            val first = messages.getJSONObject(0)
            assertEquals("Linn", first.getString("name"))
            assertEquals("user", first.getString("role"))
            assertEquals(question, first.getJSONArray("contentParts").getJSONObject(0).getString("text"))
            assertEquals(key, first.getJSONArray("contentParts").getJSONObject(1).getString("storageKey"))
            val imageOnly = messages.getJSONObject(2).getJSONArray("contentParts")
            assertEquals(1, imageOnly.length())
            assertEquals(key, imageOnly.getJSONObject(0).getString("storageKey"))
        }
    }

    @Test
    fun selectedPathStaysInMessagesAndThePreviousVisibleTurnOwnsTheFork() = runBlocking {
        ZipFile(archive()).use { zip ->
            val session = zip.session()
            val messages = session.getJSONArray("messages")
            val pivot = messages.getJSONObject(0).getString("id")
            val selected = messages.getJSONObject(1)
            assertEquals("Iona", selected.getString("name"))
            assertEquals("East", selected.getJSONArray("contentParts").getJSONObject(0).getString("text"))
            val forks = session.getJSONObject("messageForksHash")
            assertEquals(1, forks.length())
            val fork = forks.getJSONObject(pivot)
            assertEquals(1, fork.getInt("position"))
            val branches = fork.getJSONArray("lists")
            assertEquals(0, branches.getJSONObject(1).getJSONArray("messages").length())
            val alternate = branches.getJSONObject(0).getJSONArray("messages").getJSONObject(0)
            assertNotEquals(selected.getString("id"), alternate.getString("id"))
            assertEquals("Robin", alternate.getString("name"))
            assertEquals("West", alternate.getJSONArray("contentParts").getJSONObject(0).getString("text"))
        }
    }

    @Test
    fun explicitInclusionAndSelectedOnlyApplyToEverySessionAndNeverReuseIds() = runBlocking {
        val options = ChatboxExportOptions(includeVersions = false, includeExcluded = true)
        val chats = listOf(example, example)
        val ids = mutableSetOf<String>()
        val keys = mutableSetOf<String>()
        repeat(2) {
            ZipFile(archive(chats, options)).use { zip ->
                for (index in chats.indices) {
                    val session = zip.session(index)
                    assertTrue(ids.add(session.getString("id")))
                    val messages = session.getJSONArray("messages")
                    assertEquals(6, messages.length())
                    assertTrue(messages.getJSONObject(1).toString().contains("Omitted text"))
                    assertFalse(session.toString().contains("Omitted version"))
                    assertFalse(session.has("messageForksHash"))
                    assertTrue(keys.add(messages.getJSONObject(0).getJSONArray("contentParts").getJSONObject(1).getString("storageKey")))
                }
            }
        }
    }

    @Test
    fun alternateOpeningsAreHistoryThreadsAndRoundTripAsReadableChats() = runBlocking {
        val opening = ChatBackup(
            originalCard = null, title = "Night ferry",
            turns = listOf(ChatTurn("assistant", "Sunset"), ChatTurn("user", "Board")),
            alternatives = mapOf(0 to listOf("Dawn", "Sunset")),
        )
        val archive = archive(listOf(opening))
        ZipFile(archive).use { zip ->
            val session = zip.session()
            assertFalse(session.has("messageForksHash"))
            assertEquals(1, session.getJSONArray("threads").length())
        }
        val loaded = requireNotNull(ChatBackupMigration.prepare(archive, temporary.root))
        assertEquals(ChatMigrationSource.Chatbox, loaded.source)
        assertEquals(0, loaded.skippedFiles)
        val chats = loaded.file.inputStream().use { ChatLibrary.readRestoreChoices(it, loaded.overview).chats }
        assertEquals(2, chats.size)
        val text = chats.map { chat ->
            loaded.file.inputStream().use { ChatLibrary.readChatPreview(it, loaded.overview, chat) }.map { it.excerpt }
        }
        assertEquals(listOf(listOf("Sunset", "Board"), listOf("Dawn")), text)
    }
}
