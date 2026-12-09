package app.nicecard.tavern

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ChatImagesTest {
    private val fictionalJpeg = requireNotNull(javaClass.getResourceAsStream("/fictional-color-card.jpg")).use { it.readBytes() }

    private fun image(marker: Int): ChatImage {
        val comment = byteArrayOf(0xff.toByte(), 0xfe.toByte(), 0, 3, marker.toByte())
        return ChatImage.fromJpeg(fictionalJpeg.copyOfRange(0, 2) + comment + fictionalJpeg.copyOfRange(2, fictionalJpeg.size))
    }

    @Test
    fun restoresImageOnlyDraftsAndRoundTripsImagesThroughLibraryBackups() = runBlocking {
        val picture = image(1)
        val pictures = listOf(picture, image(10), image(11))
        val draft = ChatDraft(4, "", beforeDeletion = 6, images = pictures)
        assertEquals(listOf(picture), ChatDraft.decode("image:4\n${picture.base64}\n")?.images)
        assertEquals(draft, ChatDraft.decode(draft.encode()))
        assertFalse(draft.isEmpty)
        assertEquals(ChatDraft(4, "A fictional caption."), ChatDraft.decode("4\nA fictional caption."))
        val turn = ChatTurn("user", "", bookmarked = true, images = pictures)
        val backup = ChatBackup(null, listOf(turn, ChatTurn("assistant", "I see a blue detail.")))
        val file = ByteArrayOutputStream().also {
            ChatLibrary.write(it, listOf(LibraryChat(10, false))) { backup }
        }
        val restored = mutableListOf<ChatBackup>()
        val overview = ChatLibrary.readOverview(file.toByteArray().inputStream())
        ChatLibrary.read(file.toByteArray().inputStream(), expectedOverview = overview) { _, _, item -> restored += item }
        assertEquals(listOf(backup), restored)

        val guest = ReplyCharacterCard.from(CharacterCards.create("Iona", "Keeps the fictional archive.", ""))
        val group = backup.copy(
            savedReplyCharacterIds = setOf(guest.id),
            preferredReplyCharacterId = guest.id,
            replyCharacterCards = mapOf(guest.id to guest.metadata),
        )
        val groupZip = ByteArrayOutputStream().also { ChatBackups.write(it, group) }
        val reread = ChatBackups.read(groupZip.toByteArray().inputStream())
        assertEquals(group.turns, reread.turns)
        assertEquals(setOf(guest.id), reread.savedReplyCharacterIds)
        assertEquals(guest.id, reread.preferredReplyCharacterId)
    }

    @Test
    fun excludesHiddenImagesAndTheirWorldInfoTriggersWhilePreservingTheBackup() {
        val picture = image(1)
        val hidden = ChatTurn("user", "A fictional amber beacon.", images = listOf(picture), excludedFromContext = true)
        val visible = ChatTurn("user", "A fictional stone bridge.")
        val history = listOf(visible, hidden)
        val lore = LoreEntry(
            listOf("beacon"), emptyList(), "The beacon matches.", false, false, 0, LorePosition.BeforeCharacter,
        )
        val prompt = ChatPrompt(null, "", LoreBook(listOf(lore), 2, false), "", "", HistoryLength.Standard, "")
        assertEquals(emptyList<ChatPreviewAction>(), chatPreviewActions(listOf(hidden), ""))
        assertEquals(listOf(ChatPreviewAction.Next), chatPreviewActions(history, ""))
        assertEquals(listOf(visible), prompt.preview(history, "").messages)
        assertTrue(prompt.request(history).none { it.images.isNotEmpty() || it.content.contains("beacon") })
        assertTrue(prompt.request(listOf(visible, hidden.copy(excludedFromContext = false))).any { it.content.contains(lore.content) })

        val backup = ChatBackup(null, history)
        val zip = ByteArrayOutputStream().also { ChatBackups.write(it, backup) }
        assertEquals(history, ChatBackups.read(zip.toByteArray().inputStream()).turns)
        val groupZip = ByteArrayOutputStream()
        val guest = ReplyCharacterCard.from(CharacterCards.create("Iona", "Keeps a fictional beacon.", ""))
        val withSpeaker = backup.copy(
            savedReplyCharacterIds = setOf(guest.id),
            preferredReplyCharacterId = guest.id,
            replyCharacterCards = mapOf(guest.id to guest.metadata),
        )
        ChatBackups.write(groupZip, withSpeaker)
        val group = ChatBackups.read(groupZip.toByteArray().inputStream())
        assertEquals(history, group.turns)
        assertEquals(withSpeaker.savedReplyCharacterIds, group.savedReplyCharacterIds)
        assertEquals(guest.id, group.preferredReplyCharacterId)
    }

    @Test
    fun preparesPicturesWhenAnAccountBackupArrivesAsAnInputStream() = runBlocking {
        val picture = image(12)
        val earlier = image(13)
        val source = ByteArrayOutputStream().also { buffer ->
            ZipOutputStream(buffer).use { zip ->
                val entries = mapOf(
                    "group chats/Fictional gallery.jsonl" to """
                        {"name":"Mira","is_user":true,"mes":"","extra":{"image":"/user/images/Blue+map.jpg","image_swipes":["/user/images/Red.jpg","/user/images/Blue+map.jpg"]}}
                    """.trimIndent().encodeToByteArray(),
                    "user/images/Blue+map.jpg" to picture.jpeg(),
                    "user/images/Red.jpg" to earlier.jpeg(),
                )
                for ((name, bytes) in entries) {
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(bytes)
                    zip.closeEntry()
                }
            }
        }
        val cache = Files.createTempDirectory("fictional-picture-backup").toFile()
        try {
            val preview = source.toByteArray().inputStream().use {
                requireNotNull(SillyTavernBackup.prepare(it, cache, ChatImage::fromJpeg))
            }
            assertEquals(2, preview.importedImages)
            assertEquals(0, preview.skippedImages)
            assertEquals(listOf(preview.file), cache.listFiles()?.toList())
            val restored = mutableListOf<ChatBackup>()
            ChatLibrary.read(preview.file.inputStream(), expectedOverview = preview.overview) { _, _, item -> restored += item }
            assertEquals(listOf(picture, earlier), restored.single().turns.single().images)
        } finally {
            cache.deleteRecursively()
        }
    }

    @Test
    fun keepsAssistantPicturesInBackupsAndOutOfVisionRequests() {
        val userImage = image(14)
        val assistantImage = image(15)
        val user = ChatTurn("user", "", images = listOf(userImage), bookmarked = true)
        val assistant = ChatTurn("assistant", "Here is a fictional map.", images = listOf(assistantImage))
        val pictureOnly = ChatTurn("assistant", "", images = listOf(assistantImage))
        val history = listOf(user, assistant, pictureOnly)
        val backup = ChatBackup(null, history)
        val output = ByteArrayOutputStream().also { ChatBackups.write(it, backup) }
        assertEquals(history, ChatBackups.read(output.toByteArray().inputStream()).turns)
        val note = AuthorNote("Keep the fictional map dry.")
        val withNote = ByteArrayOutputStream().also { ChatBackups.write(it, backup.copy(authorNote = note)) }
        val restored = ChatBackups.read(withNote.toByteArray().inputStream())
        assertEquals(history, restored.turns)
        assertEquals(note, restored.authorNote)

        val prompt = ChatPrompt(null, "", null, "", "", HistoryLength.Standard, "")
        assertEquals(emptyList<ChatPreviewAction>(), chatPreviewActions(listOf(pictureOnly), ""))
        assertEquals(listOf(ChatPreviewAction.Next), chatPreviewActions(history, ""))
        val preview = prompt.preview(history, "")
        assertEquals(listOf(userImage), preview.messages.flatMap(ChatTurn::images))
        assertTrue(preview.messages.any { it.content.contains(assistant.content) })
        assertTrue(preview.messages.none { it.role == "assistant" && it.content.isBlank() })
        assertEquals(listOf(userImage), prompt.request(history).flatMap(ChatTurn::images))
    }

    @Test
    fun sendsRecentImagesAndCaptionsWithTheCorrectPartsForEachProvider() = runBlocking {
        val oldPictures = List(4) { image(it + 2) }
        val latest = listOf(image(6), image(7))
        val history = oldPictures.mapIndexed { index, picture ->
            ChatTurn("user", "Fictional caption $index", images = listOf(picture))
        }
        val prompt = ChatPrompt(null, "", null, "", "", HistoryLength.Standard, "")
        val allTurns = history + ChatTurn("user", "", images = latest)
        for (preset in listOf(ModelPreset.OpenAI, ModelPreset.Anthropic, ModelPreset.Gemini)) {
            MockWebServer().use { server ->
                val config = requireNotNull(ModelConnection.parse(preset.address, preset.model, "synthetic-vision-key"))
                val fixture = when {
                    config.usesGeminiContent -> "data: " +
                        """{"candidates":[{"content":{"parts":[{"text":"Blue."}]},"finishReason":"STOP"}]}""" + "\n\n"
                    config.usesClaudeMessages ->
                        "data: " + """{"type":"content_block_delta","delta":{"type":"text_delta","text":"Blue."}}""" + "\n\n" +
                            "data: " + """{"type":"message_delta","delta":{"stop_reason":"end_turn"}}""" + "\n\n" +
                            "data: " + """{"type":"message_stop"}""" + "\n\n"
                    else -> "data: " + """{"choices":[{"delta":{"content":"Blue."},"finish_reason":"stop"}]}""" +
                        "\n\ndata: [DONE]\n\n"
                }
                server.enqueue(MockResponse().addHeader("Content-Type", "text/event-stream").setBody(fixture))
                val model = ModelClient(OkHttpClient.Builder().addInterceptor { chain ->
                    val request = chain.request()
                    check(request.url.isHttps && request.url.host == config.address.host)
                    val url = server.url(request.url.encodedPath).newBuilder().encodedQuery(request.url.encodedQuery).build()
                    chain.proceed(request.newBuilder().url(url).build())
                }.build())

                val preview = prompt.preview(history, "", connection = config, draftImages = latest)
                assertEquals(ChatPreviewAction.Send, preview.action)
                assertEquals(oldPictures.drop(2) + latest, preview.messages.flatMap(ChatTurn::images))
                val caller = Thread.currentThread()
                val prepared = prompt.request(allTurns)
                val messages = object : AbstractList<ChatTurn>() {
                    override val size: Int get() = prepared.size

                    override fun get(index: Int): ChatTurn {
                        check(Thread.currentThread() !== caller) { "Model requests must encode their history off the caller thread" }
                        return prepared[index]
                    }
                }
                val response = model.reply(config, messages)
                assertEquals(listOf("Blue."), response.toList())
                val payload = JSONObject(requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)).body.readUtf8())
                val last = if (config.usesGeminiContent) {
                    val parts = payload.getJSONArray("contents").getJSONObject(0).getJSONArray("parts")
                    val orderedParts = List(parts.length(), parts::getJSONObject)
                    val imageParts = orderedParts.mapNotNull { it.optJSONObject("inlineData")?.getString("data") }
                    assertEquals((oldPictures.drop(2) + latest).map(ChatImage::base64), imageParts)
                    val firstImage = orderedParts.indexOfFirst { it.has("inlineData") }
                    assertEquals("Fictional caption 2", orderedParts[firstImage + 1].getString("text"))
                    imageParts.takeLast(latest.size)
                } else {
                    val messages = payload.getJSONArray("messages")
                    assertEquals("Fictional caption 0", messages.getJSONObject(0).getString("content"))
                    val content = messages.getJSONObject(messages.length() - 1).getJSONArray("content")
                    List(content.length()) { index ->
                        val part = content.getJSONObject(index)
                        if (config.usesClaudeMessages) {
                            val source = part.getJSONObject("source")
                            assertEquals(ChatImage.MIME_TYPE, source.getString("media_type"))
                            source.getString("data")
                        } else part.getJSONObject("image_url").getString("url").removePrefix("data:image/jpeg;base64,")
                    }
                }
                assertEquals(latest.map(ChatImage::base64), last)
                assertTrue(preview.messages.last().content.isEmpty())
            }
        }
    }
}
