package app.nicecard.tavern

import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class ChatBackupsTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun preparesAMessageWithItsSpeakerForMemoryReview() {
        val before = "The archive closes at dusk."
        val source = "Use the blue key.\n    map.txt"
        val proposed = memoryDraftWithMessage(before, "Iona\nVale", source)
        assertEquals("$before\n\n[Iona Vale]\n$source", proposed)
        assertEquals("[Iona Vale]\n$source", memoryDraftWithMessage("", "Iona Vale", source))

        val turns = listOf(ChatTurn("user", "Where is the gate?"))
        val restored = roundTrip(ChatBackup(null, turns, memory = proposed))
        assertEquals(proposed, restored.memory)
        assertEquals(turns, restored.turns)
        assertTrue(chatContext(null, turns, memory = restored.memory).first().content.contains(proposed))

        val longMessage = "x".repeat(MAX_CONVERSATION_MEMORY_LENGTH) + "End of the message."
        assertTrue(memoryDraftWithMessage(before, "Iona", longMessage).endsWith(longMessage))
    }

    @Test
    fun preparesSeveralBookmarkedMessagesForMemoryReviewInOrder() {
        val notes = "The archive closes at dusk."
        val selections = listOf(
            "Iona\nVale" to "Use the blue key.\n    map.txt",
            "Mira" to "I’ll bring it to the gate.",
        )
        val draft = memoryDraftWithMessages(notes, selections)
        assertEquals(
            "The archive closes at dusk.\n\n[Iona Vale]\nUse the blue key.\n    map.txt\n\n[Mira]\nI’ll bring it to the gate.",
            draft,
        )
        assertEquals(draft.length.toLong(), memoryDraftSourceLength("$notes  ", selections))
        assertEquals(memoryDraftWithMessages("", selections).length.toLong(), memoryDraftSourceLength("  ", selections))
        val restored = roundTrip(ChatBackup(null, emptyList(), memory = draft))
        assertEquals(draft, restored.memory)
        assertTrue(chatContext(null, emptyList(), memory = restored.memory).first().content.contains(draft))
    }

    private val turns = listOf(ChatTurn("assistant", "欢迎"), ChatTurn("user", "Hello"))

    @Test
    fun savesAnOptionalReadingIndexWithoutChangingBackupVersion() {
        val backup = ChatBackup(null, turns)
        val marked = backup.copy(readingMessageIndex = 0)
        fun manifest(chat: ChatBackup): JSONObject {
            val archive = ByteArrayOutputStream().also { ChatBackups.write(it, chat) }
            return ZipInputStream(archive.toByteArray().inputStream()).use { zip ->
                assertEquals("conversation.json", zip.nextEntry.name)
                JSONObject(zip.readBytes().decodeToString())
            }
        }
        val original = manifest(backup)
        val portable = manifest(marked)
        assertEquals(original.getInt("version"), portable.getInt("version"))
        assertEquals(0, portable.getInt("readingMessageIndex"))
        assertNull(roundTrip(backup).readingMessageIndex)
        val restored = roundTrip(marked)
        assertEquals(ChatReadingPosition(70, 0, 2), restored.restoredReadingPosition { 70 + it.toLong() })
        assertEquals(marked.turns, restored.turns)
        assertEquals(0, roundTrip(backup.copy(readingMessageIndex = 1).withoutTurn(0)).readingMessageIndex)
        assertNull(roundTrip(marked.withoutTurn(0)).readingMessageIndex)
        for (invalid in listOf(-1, turns.size, "0", 1.5, JSONObject.NULL)) {
            val archive = zip("conversation.json" to portable.put("readingMessageIndex", invalid).toString())
            val chat = ChatBackups.read(archive.inputStream())
            assertEquals(turns, chat.turns)
            assertNull(chat.readingMessageIndex)
        }
    }

    @Test
    fun portableDraftsKeepTheCurrentAnchorTextAndOrderedPictures() {
        val image = ChatImage.fromJpeg(byteArrayOf(0xff.toByte(), 0xd8.toByte(), 1, 0xff.toByte(), 0xd9.toByte()))
        val other = ChatImage.fromJpeg(byteArrayOf(0xff.toByte(), 0xd8.toByte(), 2, 0xff.toByte(), 0xd9.toByte()))
        val book = WorldInfo.create("Fictional atlas")
        val card = CharacterCards.create("Pip", "Guards the fictional observatory.", "")
        val backup = ChatBackup(card, turns, additionalWorldBooks = listOf(book))
        val staged = ChatDraft(0, " First line\n第二行 ", beforeDeletion = 1, images = listOf(image, other))
        assertNull(roundTrip(backup).draft)
        assertNull(backup.withDraftForExport(staged.copy(beforeDeletion = null)).draft)
        val restored = roundTrip(backup.withDraftForExport(staged))
        assertEquals(ChatDraft(1, staged.text, images = staged.images), restored.draft)
        assertEquals(turns, restored.turns)
        assertEquals(book.name, restored.additionalWorldBooks.single().name)
        assertArrayEquals(card, restored.originalCard)

        val imageOnly = ChatDraft(-1, "", images = listOf(image))
        assertEquals(imageOnly, roundTrip(ChatBackup(null, emptyList(), draft = imageOnly)).draft)
        assertThrows(IllegalArgumentException::class.java) {
            roundTrip(backup.copy(draft = imageOnly))
        }
        for (invalid in listOf(
            zip("conversation.json" to """{"format":"nicecard-conversation","version":19,"card":null,"messages":[]}"""),
            zip("conversation.json" to """{"format":"nicecard-conversation","version":2,"card":null,"messages":[]}""",
                "draft.txt" to "-1\nFictional draft"),
        )) {
            assertThrows(IllegalArgumentException::class.java) { ChatBackups.read(invalid.inputStream()) }
        }
    }

    @Test
    fun chaptersRoundTripWithDraftsAndFollowTheirMessages() {
        val chapter = ChatChapter("The west pier", "The lamp went out.", "Mira trusts Pip.", "Find the missing map.")
        val before = ChatTurn("user", "Did you see the lamp?")
        val anchor = ChatTurn("assistant", "It went out.", chapter = chapter)
        val backup = ChatBackup(null, listOf(before, anchor))
        assertEquals(listOf(before, anchor), roundTrip(backup).turns)

        val draft = ChatDraft(0, "Let's check the pier.")
        val book = WorldInfo.create("Fictional atlas")
        val withDraft = backup.copy(draft = draft, additionalWorldBooks = listOf(book), readingMessageIndex = 1)
        val restored = roundTrip(withDraft.withReplyVersion("The flame went out."))
        assertEquals(chapter, restored.turns.last().chapter)
        assertEquals(draft, restored.draft)
        assertEquals(book.name, restored.additionalWorldBooks.single().name)
        assertEquals(1, restored.readingMessageIndex)
        assertEquals(listOf(before), restored.withoutTurn(1).turns)
    }

    @Test
    fun bookmarksFollowTheMessageThroughBackupDeletionAndReplySelection() {
        val messages = listOf(ChatTurn("user", "Where is the old map?"), ChatTurn(
            "assistant", "Under the lantern.", "Iona", bookmarked = true,
        ))
        val alternatives = mapOf(1 to listOf("Under the lantern.", "In the drawer."))
        val restored = roundTrip(ChatBackup(null, messages, alternatives))
        assertEquals(messages, restored.turns)
        assertEquals(alternatives, restored.alternatives)

        val selected = restored.withReplyVersion("In the drawer.").withoutTurn(0)
        assertEquals(listOf(ChatTurn("assistant", "In the drawer.", "Iona", bookmarked = true)), selected.turns)
        assertEquals(alternatives.getValue(1), selected.alternatives.getValue(0))
        assertTrue(selected.withoutTurn(0).turns.isEmpty())
    }

    @Test
    fun keepsOriginalCardBytesAndMessageOrder() {
        val card = requireNotNull(javaClass.getResourceAsStream("/moonlit-archive.json")).use { it.readBytes() }
        val recovered = roundTrip(ChatBackup(card, turns))
        assertArrayEquals(card, recovered.originalCard)
        assertEquals(turns, recovered.turns)
    }

    @Test
    fun freeChatDoesNotAcquireACardOnRestore() {
        val recovered = roundTrip(ChatBackup(null, turns, title = "  Moonlit\n archive  "))
        assertNull(recovered.originalCard)
        assertEquals(turns, recovered.turns)
        assertEquals("Moonlit archive", recovered.title)
    }

    @Test
    fun restoresAnIndependentWorldWithoutACharacterCard() {
        val original = requireNotNull(javaClass.getResourceAsStream("/glass-garden-world.json")).use { it.readBytes() }
        val world = WorldInfo.read(original, "  Glass\n garden  ")
        val chat = listOf(ChatTurn("user", "Where is the gate?"), ChatTurn("assistant", "Look west."))
        val alternatives = mapOf(1 to listOf("Look west.", "Use the map."))
        val restored = roundTrip(ChatBackup(null, chat, alternatives, worldInfo = world))
        val info = requireNotNull(restored.worldInfo)
        assertNull(restored.originalCard)
        assertEquals(chat, restored.turns)
        assertEquals(alternatives, restored.alternatives)
        assertEquals("Glass garden", info.name)
        assertArrayEquals(original, info.original)
        assertFalse(info.limited)

        val context = chatContext(null, chat, worldInfo = info.lore)
        assertEquals("system", context.first().role)
        assertEquals(chat, context.drop(1))
        assertTrue(context.first().content.contains("glass garden"))
        assertTrue(context.first().content.contains("blue key"))
        assertFalse(context.first().content.contains("red door"))
        assertTrue(context.first().content.contains("silver door"))
        for (text in listOf("The gatehouse is tall.", "Paint the gate.")) {
            val request = chatContext(null, listOf(ChatTurn("user", text)), worldInfo = info.lore)
            assertTrue(request.first().content.contains("glass garden"))
            assertFalse(request.first().content.contains("blue key"))
        }
    }

    @Test
    fun conversationMemoryRoundTripsWithWorldInfoAndSurvivesHistoryTrimming() {
        val raw = requireNotNull(javaClass.getResourceAsStream("/glass-garden-world.json")).use { it.readBytes() }
        val world = WorldInfo.read(raw, "Glass garden")
        val memory = "Mira is looking for the moon key. Keep {{char}} literal.\nThe clock is stopped."
        val history = listOf(
            ChatTurn("user", "A distant conversation about the orchard."),
            ChatTurn("assistant", "x".repeat(25_000)),
            ChatTurn("user", "Where is the gate?"),
        )
        val restored = roundTrip(ChatBackup(null, history, worldInfo = world, memory = memory))
        assertEquals(memory, restored.memory)
        assertEquals("", restored.userPersona)
        assertArrayEquals(raw, requireNotNull(restored.worldInfo).original)
        assertEquals(history, restored.turns)
        val context = chatContext(null, restored.turns, worldInfo = restored.worldInfo?.lore, memory = restored.memory)
        assertEquals("system", context.first().role)
        assertTrue(context.first().content.contains("blue key"))
        assertTrue(context.first().content.endsWith("Conversation memory\n$memory"))
        assertEquals(history.last(), context.last())
        assertFalse(context.any { it.content.contains("distant conversation") })
    }

    @Test
    fun roleDescriptionUsesVersionFiveAndRoundTripsWithOtherChatSettings() {
        val card = CharacterCards.create("Iona", "Keeps a fictional archive.", "Welcome, {{user}}.")
        val raw = requireNotNull(javaClass.getResourceAsStream("/glass-garden-world.json")).use { it.readBytes() }
        val world = WorldInfo.read(raw, "Glass garden")
        val persona = "A mapmaker seeking the silver garden.\nKeeps a journal of fictional journeys."
        val generation = GenerationSettings(
            temperature = 0.65, maxOutputTokens = 768, historyLength = HistoryLength.Extended,
            deepSeekThinking = DeepSeekThinking.Disabled,
            advancedSampling = AdvancedSampling(topP = 0.85, frequencyPenalty = 0.0, presencePenalty = -0.5),
        )
        val source = ChatBackup(
            card, turns, userName = "Mira", worldInfo = world, memory = "The gate is open.", userPersona = persona,
            generationSettings = generation,
        )
        val output = ByteArrayOutputStream()
        ChatBackups.write(output, source)
        val archive = output.toByteArray()
        ZipInputStream(archive.inputStream()).use { zip ->
            assertEquals("conversation.json", zip.nextEntry.name)
            assertEquals(5, JSONObject(zip.readBytes().decodeToString()).getInt("version"))
        }

        val restored = ChatBackups.read(archive.inputStream())
        assertArrayEquals(card, restored.originalCard)
        assertEquals(turns, restored.turns)
        assertEquals("Mira", restored.userName)
        assertEquals(persona, restored.userPersona)
        assertEquals(source.memory, restored.memory)
        assertEquals(generation, restored.generationSettings)
        assertArrayEquals(raw, requireNotNull(restored.worldInfo).original)
        assertEquals(persona, roundTrip(ChatBackup(card, turns, userPersona = persona)).userPersona)
        assertEquals(GenerationSettings(), roundTrip(ChatBackup(card, turns)).generationSettings)
        val customHistory = GenerationSettings(historyLength = HistoryLength.Short)
        assertTrue(customHistory.usesModelDefaults)
        assertEquals(customHistory, roundTrip(ChatBackup(null, turns, generationSettings = customHistory)).generationSettings)
        assertThrows(IllegalArgumentException::class.java) {
            roundTrip(source.copy(userPersona = "a".repeat(MAX_USER_PERSONA_LENGTH + 1)))
        }
        val defaultName = chatContext(CharacterCards.read(card), turns, userPersona = persona)
        assertTrue(defaultName.first().content.contains("User name: User"))
        assertTrue(defaultName.first().content.contains("User persona\n$persona"))
        assertEquals(turns, defaultName.drop(1))
    }

    @Test
    fun freeChatRoleRoundTripsWithWorldInfoAndMemory() {
        val raw = requireNotNull(javaClass.getResourceAsStream("/glass-garden-world.json")).use { it.readBytes() }
        val world = WorldInfo.read(raw, "Glass garden")
        val history = listOf(ChatTurn("user", "Where is the gate?"))
        val source = ChatBackup(
            null, history, userName = "Mira", worldInfo = world,
            userPersona = "A fictional cartographer.", memory = "The map is incomplete.",
        )
        val output = ByteArrayOutputStream()
        ChatBackups.write(output, source)
        val archive = output.toByteArray()
        ZipInputStream(archive.inputStream()).use { zip ->
            assertEquals("conversation.json", zip.nextEntry.name)
            val manifest = JSONObject(zip.readBytes().decodeToString())
            assertEquals(6, manifest.getInt("version"))
            assertTrue(manifest.isNull("card"))
        }
        val restored = ChatBackups.read(archive.inputStream())
        assertNull(restored.originalCard)
        assertEquals(source.userName, restored.userName)
        assertEquals(source.userPersona, restored.userPersona)
        assertEquals(source.memory, restored.memory)
        assertArrayEquals(raw, requireNotNull(restored.worldInfo).original)
        val context = chatContext(null, restored.turns, restored.userName, restored.worldInfo?.lore, restored.memory, restored.userPersona)
        val prompt = context.first().content
        assertTrue(prompt.contains("User name: Mira"))
        assertTrue(prompt.contains("User persona\nA fictional cartographer."))
        assertTrue(prompt.contains("blue key"))
        assertTrue(prompt.endsWith("Conversation memory\nThe map is incomplete."))
        assertEquals(history, context.drop(1))
    }

    @Test
    fun replyInstructionsSurviveBackupsAndReachBothKindsOfChat() {
        val instructions = "Answer in Mandarin.\nKeep the literal label {{char}}."
        val card = CharacterCards.create("Iona", "A fictional keeper.", "")
        for (original in listOf(null, card)) {
            val restored = roundTrip(ChatBackup(original, turns, replyInstructions = instructions))
            assertEquals(instructions, restored.replyInstructions)
            assertEquals(turns, restored.turns)
            val restoredCard = restored.originalCard?.let(CharacterCards::read)
            val request = chatContext(restoredCard, restored.turns, replyInstructions = restored.replyInstructions)
            val dialogue = if (restoredCard == null) request else request.drop(1)
            assertEquals(turns.dropLast(1), dialogue.dropLast(1))
            assertEquals(turns.last().copy(content = "Hello\n\nReply instructions\n$instructions"), dialogue.last())
        }
        assertEquals("", roundTrip(ChatBackup(null, turns)).replyInstructions)
        assertThrows(IllegalArgumentException::class.java) {
            roundTrip(ChatBackup(null, turns, replyInstructions = "x".repeat(MAX_REPLY_INSTRUCTIONS_LENGTH + 1)))
        }
    }

    @Test
    fun mergesWorldInfoWithoutReplacingSettingsOrCollidingWithExistingIds() {
        val target = WorldInfo.create("Garden").withEntry(
            null, WorldInfoEntryDetails("Fountain", listOf("water"), "The fountain has a brass handle.", true, false),
        ).withSettings(WorldInfoSettings(2, true))
        val source = WorldInfo.read("""
            {
              "entries": {
                "0": {
                  "uid": 0, "comment": "Bridge", "key": ["stone"], "content": "The bridge is made of slate.",
                  "position": 4, "role": 0, "depth": 1, "scanDepth": 3, "matchWholeWords": true,
                  "extensions": {"fictionalNote": "Slate bridge"}
                },
                "1": {
                  "uid": 1, "comment": "Gate", "key": ["gate"], "content": "A decorative gate.",
                  "sticky": 3
                }
              },
              "originalData": {
                "recursive_scanning": false, "scan_depth": 8,
                "entries": [{"id": 0, "comment": "Bridge", "extensions": {"fictionalNote": "Slate bridge"}}]
              }
            }
        """.trimIndent().encodeToByteArray(), "River")
        val merged = target.withEntriesFrom(source)
        assertEquals("Garden", merged.name)
        assertEquals(target.settings, merged.settings)
        assertEquals(listOf("Fountain", "Bridge", "Gate"), merged.entries.map { it.details.title })
        assertEquals(listOf("Fountain", "Bridge", "Gate"), merged.lore.entries.map { it.title })
        assertEquals(LoreTiming(sticky = 3), merged.lore.entries.last().timing)
        assertEquals(3, merged.entries[1].details.rules.matching.scanDepth)
        assertEquals(LorePosition.InChat(1, LoreRole.System), merged.entries[1].details.rules.position)
        assertFalse(merged.limited)
        val raw = JSONObject(merged.original.decodeToString())
        val records = raw.getJSONObject("entries")
        assertEquals(1, records.getJSONObject("1").getInt("uid"))
        assertEquals(3, records.getJSONObject("2").getInt("sticky"))
        val mirror = raw.getJSONObject("originalData").getJSONArray("entries").getJSONObject(0)
        assertEquals(1, mirror.getInt("id"))
        assertEquals("Slate bridge", mirror.getJSONObject("extensions").getString("fictionalNote"))
        assertArrayEquals(merged.original, merged.withEntriesFrom(source).original)
        val restored = WorldInfo.read(merged.original, merged.name)
        assertArrayEquals(merged.original, restored.withEntriesFrom(source).original)
        assertEquals("0", target.entries.single().id)
        assertEquals("0", source.entries.first().id)
    }

    @Test
    fun rejectsWorldInfoMergeThatWouldOverflowTheBook() {
        val full = WorldInfo.read(
            JSONObject().put("entries", JSONObject().apply {
                repeat(128) { put(it.toString(), JSONObject().put("key", JSONArray()).put("content", "Entry $it")) }
            }).toString().encodeToByteArray(), "Full book",
        )
        val source = WorldInfo.create("Other book").withEntry(
            null, WorldInfoEntryDetails("Bridge", listOf("stone"), "The bridge is made of slate.", true, false),
        )
        val original = full.original.copyOf()
        assertThrows(IllegalArgumentException::class.java) { full.withEntriesFrom(source) }
        assertArrayEquals(original, full.original)
        assertEquals(128, full.entries.size)

        fun largeBook(title: String, letter: Char): WorldInfo {
            val entry = JSONObject().put("key", JSONArray()).put("content", letter.toString().repeat(270_000))
            val book = JSONObject().put("entries", JSONObject().put("0", entry))
            return WorldInfo.read(book.toString().encodeToByteArray(), title)
        }
        val large = largeBook("Large book", 'a')
        assertThrows(IllegalArgumentException::class.java) {
            large.withEntriesFrom(largeBook("Another large book", 'b'))
        }
        assertEquals(1, large.entries.size)
    }

    @Test
    fun editsStandaloneWorldInfoWithoutDiscardingAdvancedOrOriginalCharacterBookData() {
        val raw = requireNotNull(javaClass.getResourceAsStream("/glass-garden-world.json")).use { it.readBytes() }
        val source = JSONObject(raw.decodeToString())
        val entries = source.getJSONObject("entries")
        entries.getJSONObject("1").put("uid", 1).put("futureRule", "fictional metadata")
        val originalEntry = JSONObject().put("id", 1).put("content", "The iron gate opens with a blue key.")
            .put("extensions", JSONObject().put("example.test", true))
        source.put("originalData", JSONObject().put("scan_depth", 2).put("entries", JSONArray().put(originalEntry)))
        val world = WorldInfo.read(source.toString().encodeToByteArray(), "Glass garden")
        val details = world.entries.single { it.id == "1" }.details.copy(
            title = "Copper gate", keywords = listOf("arch"), content = "A copper key fits the arch.", enabled = false,
        )
        val edited = world.withEntry("1", details)
        assertTrue(edited.lore.entries.none { it.content == details.content })
        val encoded = JSONObject(edited.original.decodeToString())
        assertEquals(entries.getJSONObject("3").toString(), encoded.getJSONObject("entries").getJSONObject("3").toString())
        val active = encoded.getJSONObject("entries").getJSONObject("1")
        assertEquals("fictional metadata", active.getString("futureRule"))
        assertEquals("paint", active.getJSONArray("keysecondary").getString(0))
        assertTrue(active.getBoolean("matchWholeWords"))
        val mirrored = encoded.getJSONObject("originalData").getJSONArray("entries").getJSONObject(0)
        assertEquals("arch", mirrored.getJSONArray("keys").getString(0))
        assertEquals(details.content, mirrored.getString("content"))
        assertFalse(mirrored.getBoolean("enabled"))
        assertTrue(mirrored.getJSONObject("extensions").getBoolean("example.test"))
        assertEquals(2, edited.lore.scanDepth)

        val added = edited.withEntry(null, WorldInfoEntryDetails("Lantern", emptyList(), "The lantern glows.", true, true))
        assertTrue(added.lore.entries.any { it.content == "The lantern glows." && it.alwaysOn })
        val removed = added.withoutEntry("1")
        assertFalse(removed.entries.any { it.id == "1" })
        val remainingMirror = JSONObject(removed.original.decodeToString()).getJSONObject("originalData").getJSONArray("entries")
        assertEquals(1, remainingMirror.length())
        assertEquals("The lantern glows.", remainingMirror.getJSONObject(0).getString("content"))
    }

    @Test
    fun togglesSeveralWorldInfoEntriesWithoutRewritingOtherEntryData() {
        val world = WorldInfo.read("""
            {"entries":{
              "1":{"uid":11,"comment":"Gate","key":["harbor"],"content":"The fictional gate is open.","futureRule":"keep"},
              "2":{"uid":22,"comment":"Light","key":[],"constant":true,"content":"The fictional lamp glows."},
              "3":{"uid":33,"comment":"Map","key":["harbor"],"content":"A fictional map is on the table."},
              "4":{"uid":44,"comment":"Unfinished","key":[],"content":"","disable":true}
            },"originalData":{"entries":[{"id":11,"enabled":true,"extensions":{"example.test":true}}]}}
        """.trimIndent().encodeToByteArray(), "Fictional harbor")
        val paused = world.withEntriesEnabled(setOf("1", "2"), false)
        assertEquals(listOf(false, false, true, false), paused.entries.map { it.details.enabled })
        val output = JSONObject(paused.original.decodeToString())
        assertEquals("keep", output.getJSONObject("entries").getJSONObject("1").getString("futureRule"))
        val mirrored = output.getJSONObject("originalData").getJSONArray("entries").getJSONObject(0)
        assertFalse(mirrored.getBoolean("enabled"))
        assertTrue(mirrored.getJSONObject("extensions").getBoolean("example.test"))
        assertThrows(IllegalArgumentException::class.java) { paused.withEntriesEnabled(setOf("1", "4"), true) }
        assertThrows(IllegalArgumentException::class.java) { paused.withEntriesEnabled(setOf("1", "missing"), false) }
        assertEquals(listOf(true, true, true, false),
            paused.withEntriesEnabled(setOf("1", "2"), true).entries.map { it.details.enabled })
        assertEquals(listOf(true, true, true, false), world.entries.map { it.details.enabled })
    }

    @Test
    fun speakerFiltersGateAlwaysActiveEntriesBeforeRecursionAndSurviveBackups() {
        val source = WorldInfo.read("""
            {"entries":{"0":{"key":[],"content":"The fictional compass is brass.","constant":true,
              "characterFilter":{"names":["Fictional file name"],"tags":["fictional-foreign-tag"]}},
              "1":{"key":["brass"],"content":"The fictional gallery opens."}}}
        """.trimIndent().encodeToByteArray(), "Compass book").withSettings(WorldInfoSettings(4, recursive = true))
        val entry = source.entries.first().details
        val card = CharacterCards.read(CharacterCards.create("Iona", "Keeps the fictional coast.", ""))
            .copy(chatName = "Io", tags = listOf("Coast"))
        fun included(book: WorldInfo, replyAs: CharacterCard?) = buildList {
            chatContext(replyAs, turns, worldInfo = book.lore, onLoreIncluded = { add(it.title) })
        }.size

        assertEquals(LoreSpeakerMode.Imported, entry.rules.speakerFilter.mode)
        assertTrue(source.limited)
        assertEquals(0, included(source, card))
        val filter = LoreSpeakerFilter(LoreSpeakerMode.Only, listOf("io"), listOf("coast"))
        val updated = source.withEntry("0", entry.copy(rules = entry.rules.copy(speakerFilter = filter)))
        val restored = requireNotNull(roundTrip(ChatBackup(null, turns, worldInfo = updated)).worldInfo)
        assertFalse(restored.limited)
        assertEquals(filter, restored.entries.first().details.rules.speakerFilter)
        assertEquals(2, included(restored, card))
        assertEquals(0, included(restored, card.copy(tags = listOf("Mountain"))))
        assertEquals(0, included(restored, card.copy(chatName = "Iona")))
        assertEquals(0, included(restored, null))
        val exclude = restored.withEntry("0", restored.entries.first().details.let {
            it.copy(rules = it.rules.copy(speakerFilter = filter.copy(mode = LoreSpeakerMode.Except)))
        })
        assertEquals(0, included(exclude, card.copy(chatName = "Iona")))
        assertEquals(2, included(exclude, null))
        val encoded = JSONObject(exclude.original.decodeToString()).getJSONObject("entries").getJSONObject("0")
        assertEquals("Fictional file name", encoded.getJSONObject("characterFilter").getJSONArray("names").getString(0))
    }

    @Test
    fun editsBookScanDepthAndRecursionWithoutChangingTheImportedDefaults() {
        val source = WorldInfo.read("""
            {
              "originalData":{"scan_depth":2,"recursive_scanning":false,"entries":[{"id":0,"extensions":{"fixture":true}},{"id":1}]},
              "entries":{
                "0":{"key":["lantern"],"content":"The lantern hangs near the tower.","futureRule":"fixture"},
                "1":{"key":["tower"],"content":"A fictional bell rings."}
              }
            }
        """.trimIndent().encodeToByteArray(), "Lantern book")
        val messages = listOf(ChatTurn("user", "Check the lantern."), ChatTurn("user", "What do you see?"))
        fun prompt(world: WorldInfo) = chatContext(null, messages, worldInfo = world.lore)
            .firstOrNull { it.role == "system" }?.content.orEmpty()

        assertEquals(WorldInfoSettings(2, false), source.settings)
        assertTrue(prompt(source).contains("near the tower"))
        assertFalse(prompt(source).contains("bell rings"))

        val recursive = source.withSettings(WorldInfoSettings(2, true))
        assertTrue(prompt(recursive).contains("bell rings"))
        val shallow = recursive.withSettings(WorldInfoSettings(1, true))
        assertFalse(prompt(shallow).contains("near the tower"))

        val primary = shallow.entries.first { it.id == "0" }.details
        val override = shallow.withEntry("0", primary.copy(
            rules = primary.rules.copy(matching = primary.rules.matching.copy(scanDepth = 2)),
        ))
        assertTrue(prompt(override).contains("bell rings"))

        val secondary = override.entries.first { it.id == "1" }.details
        val excluded = override.withEntry("1", secondary.copy(rules = secondary.rules.copy(excludeRecursion = true)))
        assertTrue(prompt(excluded).contains("near the tower"))
        assertFalse(prompt(excluded).contains("bell rings"))
        val restoredPrimary = override.entries.first { it.id == "0" }.details
        val prevented = override.withEntry("0", restoredPrimary.copy(rules = restoredPrimary.rules.copy(preventRecursion = true)))
        assertTrue(prompt(prevented).contains("near the tower"))
        assertFalse(prompt(prevented).contains("bell rings"))

        val exported = JSONObject(prevented.original.decodeToString())
        val mirror = exported.getJSONObject("originalData")
        assertEquals(2, mirror.getInt("scan_depth"))
        assertFalse(mirror.getBoolean("recursive_scanning"))
        val extensions = mirror.getJSONArray("entries").getJSONObject(0).getJSONObject("extensions")
        assertTrue(extensions.getBoolean("fixture"))
        assertTrue(extensions.getBoolean("prevent_recursion"))
        assertEquals("fixture", exported.getJSONObject("entries").getJSONObject("0").getString("futureRule"))
        assertTrue(JSONObject(excluded.original.decodeToString()).getJSONObject("originalData")
            .getJSONArray("entries").getJSONObject(1).getJSONObject("extensions").getBoolean("exclude_recursion"))

        val fromJson = WorldInfo.read(prevented.original, source.name)
        val fromBackup = requireNotNull(roundTrip(ChatBackup(null, messages, worldInfo = prevented)).worldInfo)
        assertEquals(WorldInfoSettings(1, true), fromJson.settings)
        assertEquals(fromJson.settings, fromBackup.settings)
        assertEquals(prompt(prevented), prompt(fromBackup))
        assertEquals(WorldInfoSettings(2, false), source.settings)
        assertThrows(IllegalArgumentException::class.java) { source.withSettings(WorldInfoSettings(-1, true)) }
    }

    @Test
    fun standaloneRecursionUsesTheExplicitSourceBookPreference() {
        val data = """{
           "originalData":{"recursive_scanning":true,"scan_depth":0},
           "entries":{
               "0":{"key":[],"constant":true,"content":"The garden has a fountain."},
               "1":{"key":["fountain"],"content":"There is a stone crab."},
               "2":{"key":["fountain"],"content":"An excluded note.","excludeRecursion":true},
               "3":{"key":["lantern"],"content":"A lantern on the steps."}
           }
        }""".encodeToByteArray()
        val info = WorldInfo.read(data, "Garden")
        val history = listOf(ChatTurn("user", "Find the lantern."))
        val prompt = chatContext(null, history, worldInfo = info.lore).first().content
        assertTrue(prompt.contains("stone crab"))
        assertFalse(prompt.contains("excluded note"))
        assertFalse(prompt.contains("lantern on the steps"))
    }

    @Test
    fun editsWorldInfoPlacementSourcesAndActionsWithoutLosingImportedFields() {
        val source = WorldInfo.read("""
            {"entries":{"0":{"key":["cartographer"],"content":"An atlas is on the desk.","position":7,
              "outletName":"fixture","triggers":["quiet"]}},
             "originalData":{"entries":[{"id":0,"position":"after_char",
              "extensions":{"position":7,"outlet_name":"fixture","triggers":["quiet"]}}]}}
        """.trimIndent().encodeToByteArray(), "Archive")
        val details = source.entries.single().details
        assertEquals(LorePosition.Outlet("fixture"), details.rules.position)
        val renamed = source.withEntry("0", details.copy(title = "Atlas"))
        val imported = JSONObject(renamed.original.decodeToString()).getJSONObject("entries").getJSONObject("0")
        assertEquals(7, imported.getInt("position"))
        assertEquals("quiet", imported.getJSONArray("triggers").getString(0))

        val rules = WorldInfoEntryRules(
            position = LorePosition.InChat(0, LoreRole.User),
            matchSources = setOf(LoreSource.Persona),
            generationTriggers = setOf("continue", "quiet"),
        )
        val edited = renamed.withEntry("0", renamed.entries.single().details.copy(rules = rules))
        assertEquals(rules, edited.entries.single().details.rules)
        val json = JSONObject(edited.original.decodeToString())
        val active = json.getJSONObject("entries").getJSONObject("0")
        val mirrored = json.getJSONObject("originalData").getJSONArray("entries").getJSONObject(0)
        val extensions = mirrored.getJSONObject("extensions")
        assertEquals(4, active.getInt("position"))
        assertEquals(0, active.getInt("depth"))
        assertEquals(1, active.getInt("role"))
        assertTrue(active.getBoolean("matchPersonaDescription"))
        assertEquals("fixture", active.getString("outletName"))
        assertEquals("after_char", mirrored.getString("position"))
        assertEquals(4, extensions.getInt("position"))
        assertEquals(0, extensions.getInt("depth"))
        assertEquals(1, extensions.getInt("role"))
        assertTrue(extensions.getBoolean("match_persona_description"))
        assertEquals("fixture", extensions.getString("outlet_name"))
        assertEquals("[\"continue\",\"quiet\"]", extensions.getJSONArray("triggers").toString())

        val history = listOf(ChatTurn("user", "Any news?"), ChatTurn("assistant", "Welcome."))
        val restored = roundTrip(ChatBackup(null, history, worldInfo = edited, userPersona = "A cartographer."))
        val lore = requireNotNull(restored.worldInfo).lore
        val request = chatContext(null, history, worldInfo = lore, userPersona = restored.userPersona, generation = ChatGeneration.Continue)
        assertEquals(ChatTurn("user", "An atlas is on the desk."), request[2])
        assertEquals(history.last(), request.last())
        assertFalse(chatContext(null, history, worldInfo = lore, userPersona = restored.userPersona).any { it.content == details.content })
        val invalid = details.copy(rules = rules.copy(position = LorePosition.InChat(-1, LoreRole.User)))
        assertThrows(IllegalArgumentException::class.java) { source.withEntry("0", invalid) }
    }

    @Test
    fun placesWorldInfoAroundExamplesAndTheActiveAuthorsNoteAndExpandsOnlyReferencedOutlets() {
        val world = WorldInfo.read("""
            {"entries":{
              "0":{"key":[],"constant":true,"comment":"Note start","position":2,"content":"The fictional garden opens."},
              "1":{"key":[],"constant":true,"comment":"Note end","position":3,"content":"The gate shuts at sunset."},
              "2":{"key":[],"constant":true,"comment":"Example start","position":5,"content":"Before the map."},
              "3":{"key":[],"constant":true,"comment":"Example end","position":6,"content":"After the map."},
              "4":{"key":[],"constant":true,"comment":"First map","position":7,"outletName":"Map","order":1,"content":"{{char}} holds the lantern."},
              "5":{"key":[],"constant":true,"comment":"Second map","position":7,"outletName":"Map","order":2,"content":"{{user}} reads the sign."},
              "6":{"key":[],"constant":true,"comment":"Unreferenced","position":7,"outletName":"Missing","content":"A private fictional map."}
            }}
        """.trimIndent().encodeToByteArray(), "Garden")
        assertFalse(world.limited)
        val archiveCard = CharacterCards.fromJson("""
            {"spec":"chara_card_v2","spec_version":"2.0","data":{"name":"Iona","mes_example":"Card example.","system_prompt":"Before the atlas. {{outlet:: Map }} After the atlas."}}
        """.trimIndent())
        val note = AuthorNote("Remember the garden rules.", depth = 1, role = LoreRole.User, interval = 2)
        val history = listOf(ChatTurn("user", "Which gate?"), ChatTurn("assistant", "The green one."))
        val draft = "Where does it lead?"
        val overrides = ChatPromptOverrides(examples = "Chat example.")
        val prompt = ChatPrompt(
            archiveCard, "Mira", world.lore, "", "", HistoryLength.Standard,
            "Use the map. {{outlet::Map}} {{outlet::map}}", authorNote = note, promptOverrides = overrides,
        )

        val preview = prompt.preview(history, draft)
        val system = preview.messages.first().content
        assertTrue(system.startsWith("Before the atlas. Iona holds the lantern.\nMira reads the sign. After the atlas."))
        assertTrue(system.contains("Example dialogue:\nBefore the map.\nChat example.\nAfter the map."))
        val expectedNote = ChatTurn("user", "The fictional garden opens.\nRemember the garden rules.\nThe gate shuts at sunset.")
        assertEquals(expectedNote, preview.messages[preview.messages.lastIndex - 1])
        assertEquals(listOf("First map", "Second map", "Example start", "Example end", "Note start", "Note end").sorted(),
            requireNotNull(preview.worldInfo).map(IncludedLore::title).sorted())
        assertTrue(preview.messages.last().content.contains("Use the map. Iona holds the lantern.\nMira reads the sign."))
        assertFalse(preview.messages.any { "{{outlet::" in it.content || "private fictional map" in it.content })
        assertEquals(prompt.request(history + ChatTurn("user", draft)), preview.messages)

        val paused = chatContext(null, history, worldInfo = world.lore, authorNote = note.copy(interval = 0))
        assertEquals("Example dialogue:\nBefore the map.\nAfter the map.", paused.first().content)
        assertFalse(paused.any { "garden opens" in it.content || "sunset" in it.content || "holds the lantern" in it.content })
        val inSystem = chatContext(
            null, history, worldInfo = world.lore, authorNote = note.copy(interval = 1, position = AuthorNotePosition.BeforePrompt),
        )
        assertTrue(inSystem.first().content.startsWith(expectedNote.content))

        val restored = roundTrip(ChatBackup(null, history, worldInfo = world, authorNote = note, promptOverrides = overrides))
        assertEquals(world.entries, restored.worldInfo?.entries)
        val revised = world.withEntry("4", world.entries.first { it.id == "4" }.details.let {
            it.copy(rules = it.rules.copy(position = LorePosition.Outlet("Atlas")))
        })
        val json = JSONObject(revised.original.decodeToString()).getJSONObject("entries").getJSONObject("4")
        assertEquals(7, json.getInt("position"))
        assertEquals("Atlas", json.getString("outletName"))
        assertEquals(LorePosition.Outlet("Atlas"), WorldInfo.read(revised.original, "Garden").entries.first { it.id == "4" }.details.rules.position)
    }

    @Test
    fun editedWorldInfoMatchRulesAffectPromptAndSurviveExportAndBackup() {
        val source = WorldInfo.read("""
            {"entries":{"4":{"uid":4,"key":["Gate"],"content":"The archive opens at noon.",
              "keysecondary":["dust"],"selective":false,"scanDepth":9,"automationId":"fixture"}},
             "originalData":{"entries":[{"id":4,"secondary_keys":["dust"],"selective":false,
              "extensions":{"scan_depth":9,"automation_id":"fixture"}}]}}
        """.trimIndent().encodeToByteArray(), "Archive")
        val original = source.entries.single().details
        assertTrue(original.rules.matching.secondaryKeywords.isEmpty())
        val renamed = source.withEntry("4", original.copy(title = "Archive gate"))
        fun record(world: WorldInfo) = JSONObject(world.original.decodeToString()).getJSONObject("entries").getJSONObject("4")
        assertEquals("dust", record(renamed).getJSONArray("keysecondary").getString(0))
        assertFalse(record(renamed).getBoolean("selective"))

        val match = WorldInfoMatching(true, true, 2, listOf("Moon", "Atlas"), LoreSecondaryRule.All)
        val edited = source.withEntry("4", original.copy(rules = original.rules.copy(matching = match)))
        val exported = JSONObject(edited.original.decodeToString())
        val mirror = exported.getJSONObject("originalData").getJSONArray("entries").getJSONObject(0)
        val extensions = mirror.getJSONObject("extensions")
        assertTrue(record(edited).getBoolean("matchWholeWords"))
        assertEquals("fixture", record(edited).getString("automationId"))
        assertTrue(mirror.getBoolean("selective"))
        assertEquals("Atlas", mirror.getJSONArray("secondary_keys").getString(1))
        assertTrue(extensions.getBoolean("case_sensitive"))
        assertEquals(2, extensions.getInt("scan_depth"))
        assertEquals(3, extensions.getInt("selectiveLogic"))
        assertEquals("fixture", extensions.getString("automation_id"))

        val restored = requireNotNull(roundTrip(ChatBackup(null, emptyList(), worldInfo = edited)).worldInfo)
        assertEquals(match, restored.entries.single().details.rules.matching)
        fun matches(book: WorldInfo, vararg messages: String) =
            chatContext(null, messages.map { ChatTurn("user", it) }, worldInfo = book.lore)
                .any { original.content in it.content }

        val reopened = WorldInfo.read(edited.original, "Archive")
        assertTrue(matches(reopened, "Moon and Atlas.", "Gate."))
        assertFalse(matches(reopened, "Moon and Atlas.", "Welcome.", "Gate."))
        assertFalse(matches(reopened, "Gates, Moon, Atlas."))
        assertFalse(matches(reopened, "gate, Moon, Atlas."))
        assertFalse(matches(reopened, "Gate, Moon."))
        val zero = restored.withEntry("4", original.copy(rules = original.rules.copy(matching = match.copy(scanDepth = 0))))
        assertFalse(matches(zero, "Gate, Moon, Atlas."))
        val cleared = restored.withEntry("4", original.copy(rules = original.rules.copy(
            matching = match.copy(scanDepth = null, secondaryKeywords = emptyList()),
        )))
        assertTrue(record(cleared).isNull("scanDepth"))
        assertFalse(record(cleared).getBoolean("selective"))
        assertTrue(matches(cleared, "Gate."))
        val invalid = original.copy(rules = original.rules.copy(matching = match.copy(scanDepth = WorldInfo.MAX_SCAN_DEPTH + 1)))
        assertThrows(IllegalArgumentException::class.java) { source.withEntry("4", invalid) }
    }

    @Test
    fun rejectsArchivesWithUnexpectedPathsOrMissingCards() {
        val metadata = """{"format":"nicecard-conversation","version":1,"card":"card.png","messages":[]}"""
        assertThrows(IllegalArgumentException::class.java) {
            ChatBackups.read(zip("conversation.json" to metadata).inputStream())
        }
        assertThrows(IllegalStateException::class.java) {
            ChatBackups.read(zip("../other.txt" to "unexpected").inputStream())
        }
    }

    @Test
    fun rejectsUnknownVersionsAndMessageRoles() {
        val unknown = """{"format":"nicecard-conversation","version":99,"card":null,"messages":[]}"""
        val system = """{"format":"nicecard-conversation","version":1,"card":null,"messages":[{"role":"system","content":"Unexpected role"}]}"""
        assertThrows(IllegalArgumentException::class.java) {
            ChatBackups.read(zip("conversation.json" to unknown).inputStream())
        }
        assertThrows(IllegalArgumentException::class.java) {
            ChatBackups.read(zip("conversation.json" to system).inputStream())
        }
    }

    @Test
    fun keepsTheSelectedReplyAndItsAlternatives() {
        val conversation = listOf(ChatTurn("user", "Hi"), ChatTurn("assistant", "Second reply"))
        val alternatives = mapOf(1 to listOf("First reply", "Second reply"))
        val restored = roundTrip(ChatBackup(null, conversation, alternatives))
        assertEquals(conversation, restored.turns)
        assertEquals(alternatives, restored.alternatives)
    }

    @Test
    fun preservesTheOptionalRoleplayNameInThePortableBackup() {
        val card = requireNotNull(javaClass.getResourceAsStream("/moonlit-archive.json")).use { it.readBytes() }
        val restored = roundTrip(ChatBackup(card, turns, userName = "  Mira\n月  "))
        assertEquals("Mira 月", restored.userName)
        assertEquals(turns, restored.turns)
        assertArrayEquals(card, restored.originalCard)
    }

    @Test
    fun canRestoreThePreviousVersionWithoutAlternatives() {
        val old = """{"format":"nicecard-conversation","version":1,"card":null,"messages":[{"role":"user","content":"Hello"}]}"""
        val restored = ChatImports.read(zip("conversation.json" to old).inputStream(), "an-old-archive.zip")
        assertEquals(listOf(ChatTurn("user", "Hello")), restored.turns)
        assertEquals(emptyMap<Int, List<String>>(), restored.alternatives)
        assertNull(restored.title)
        assertEquals("", restored.userName)
    }

    @Test
    fun sillyTavernHistoryKeepsTextOrderAndTheEditedSelectedSwipe() {
        val input = requireNotNull(javaClass.getResourceAsStream("/moon-chart-history.jsonl")).readBytes()
        val recovered = ChatImports.read(input.inputStream(), "Moon chart.JSONL")
        assertEquals("Moon chart", recovered.title)
        assertEquals("Visitor", recovered.userName)
        assertNull(recovered.originalCard)
        assertEquals(
            listOf(
                ChatTurn("assistant", "The observatory is open."),
                ChatTurn("user", "Where is the cobalt comet?"),
                ChatTurn("assistant", "At the north window."),
            ),
            recovered.turns,
        )
        assertEquals(mapOf(2 to listOf("Look past the dome.", "At the north window.")), recovered.alternatives)
        assertEquals(recovered, roundTrip(recovered))
        val withBom = "\uFEFF\n".encodeToByteArray() + input
        assertEquals(recovered, ChatImports.read(withBom.inputStream(), "Moon chart.jsonl"))
    }

    @Test
    fun restoresUniquelyMatchedGroupSpeakersWhenImportingAStandaloneChat() = runBlocking {
        val input = requireNotNull(javaClass.getResourceAsStream("/archive-group-history.jsonl")).use { it.readBytes() }
        val library = SavedCharacterCards(temporary.newFolder().toPath())
        val archivist = JSONObject(CharacterCards.create("The Archivist", "An archivist.", "").decodeToString())
            .put("spec", "chara_card_v3").put("spec_version", "3.0")
        archivist.getJSONObject("data").put("nickname", "Iona")
        val iona = archivist.toString().encodeToByteArray()
        val arden = CharacterCards.create("Arden", "A mapmaker.", "")
        val ionaId = characterCardId(iona)
        val ardenId = characterCardId(arden)
        library.save(iona)
        library.save(arden)

        val preview = ChatImports.previewSillyTavern(input.inputStream(), "Archive circle.jsonl", { null }, library)
        assertEquals(listOf("Iona", "Arden"), preview.groupSpeakers)
        assertEquals(mapOf("iona" to ionaId, "arden" to ardenId), preview.groupAssignments)
        val original = ChatImports.read(input.inputStream(), "Archive circle.jsonl")
        val restored = roundTrip(preview.backup)
        val ionaSnapshotId = ReplyCharacterCard.from(iona).id
        val ardenSnapshotId = ReplyCharacterCard.from(arden).id
        assertEquals(listOf(ionaSnapshotId, ardenSnapshotId), restored.replyRoundOrder)
        assertEquals(ionaSnapshotId, restored.preferredReplyCharacterId)
        assertEquals(setOf(ionaSnapshotId, ardenSnapshotId), restored.savedReplyCharacterIds)
        assertEquals(original.turns, restored.turns.map { it.copy(replyCharacterId = null) })
        assertEquals(ardenSnapshotId, restored.turns[2].replyCharacterId)
        assertEquals(listOf(ardenSnapshotId, ardenSnapshotId), restored.versionsAt(2).map { it.replyCharacterId })
        val ardenCard = library.list<Unit>(emptyList()) { null }.single { it.contentId == ardenId }
        val changed = preview.withGroupSpeakers(mapOf("Iona" to null, "Arden" to ardenCard)) { library.read(it.id) }
        assertEquals("", changed.groupAssignments.getValue("iona"))
        assertNull(changed.backup.turns.first().replyCharacterId)
        assertEquals(ardenSnapshotId, changed.backup.preferredReplyCharacterId)
        assertTrue(changed.backup.replyRoundOrder.isEmpty())
        assertTrue(changed.withGroupSpeakers<Unit>(mapOf("Iona" to null, "Arden" to null)) {
            error("No cards should be read")
        }.backup.savedReplyCharacterIds.isEmpty())
    }

    @Test
    fun leavesAmbiguousGroupSpeakersForManualReview() = runBlocking {
        val library = SavedCharacterCards(temporary.newFolder().toPath())
        library.save(CharacterCards.create("Iona", "Keeps the blue atlas.", ""))
        library.save(CharacterCards.create("Iona", "Keeps the red atlas.", ""))
        library.save(CharacterCards.create("Arden", "A mapmaker.", ""))
        val neri = CharacterCards.create("Neri", "A guide.", "")
        library.save(neri)
        val input = """
            {"is_user":false,"name":"Iona","mes":"The archive is open."}
            {"is_user":false,"name":"Arden","original_avatar":"map.png","mes":"Here is the map."}
            {"is_user":false,"name":"Arden","original_avatar":"river.png","mes":"The river is rising."}
            {"is_user":false,"name":"Neri","mes":"Take the path to the west."}
            {"is_user":false,"name":"Pip","mes":"I'll stay behind."}
        """.trimIndent()
        val preview = ChatImports.previewSillyTavern(input.byteInputStream(), "Archive circle.jsonl", { null }, library)
        assertEquals(listOf("Iona", "Arden", "Neri", "Pip"), preview.groupSpeakers)
        assertEquals(mapOf("neri" to characterCardId(neri)), preview.groupAssignments)
        val neriSnapshotId = ReplyCharacterCard.from(neri).id
        assertEquals(neriSnapshotId, preview.backup.preferredReplyCharacterId)
        assertEquals(listOf(null, null, null, neriSnapshotId, null), preview.backup.turns.map { it.replyCharacterId })
    }

    @Test
    fun previewsTheTranscriptWhenMatchedGroupCardsExceedTheSettingsLimit() = runBlocking {
        val library = SavedCharacterCards(temporary.newFolder().toPath())
        val padding = "x".repeat(500_000)
        val transcript = (1..17).joinToString("\n") { number ->
            val name = "Fictional guide $number"
            val card = JSONObject(CharacterCards.create(name, "Draws fictional maps.", "").decodeToString())
                .put("fixture_padding", padding)
                .toString().encodeToByteArray()
            library.save(card)
            JSONObject().put("is_user", false).put("name", name).put("mes", "Map note $number").toString()
        }
        val preview = ChatImports.previewSillyTavern(transcript.byteInputStream(), "Fictional guides.jsonl", { null }, library)
        assertTrue(preview.groupSpeakerSettingsLimited)
        assertTrue(preview.groupAssignments.isEmpty())
        assertTrue(roundTrip(preview.backup).savedReplyCharacterIds.isEmpty())
        assertEquals(17, preview.backup.turns.size)
        assertTrue(preview.withCard(null).groupSpeakerSettingsLimited)

        val selected = library.list<Unit>(emptyList()) { null }.first()
        val repaired = preview.withGroupSpeakers(preview.groupSpeakers.associateWith {
            selected.takeIf { card -> it == card.name }
        }) { library.read(it.id) }
        assertFalse(repaired.groupSpeakerSettingsLimited)
        assertEquals(1, repaired.backup.savedReplyCharacterIds.size)
    }

    @Test
    fun importsAndBacksUpGroupHistoryWithParticipantNamesAndReplies() {
        val input = requireNotNull(javaClass.getResourceAsStream("/archive-group-history.jsonl")).use { it.readBytes() }
        val history = ChatImports.read(input.inputStream(), "Archive circle.jsonl")
        val turns = listOf(
            ChatTurn("assistant", "The archive is open.", "Iona"),
            ChatTurn("user", "Where is the blue atlas?", "Mira"),
            ChatTurn("assistant", "I moved it to the desk.", "Arden"),
            ChatTurn("assistant", "I'll check the desk.", "Iona"),
            ChatTurn("user", "I'll come with you.", "The visitor"),
        )
        val variants = listOf(ReplyVersion("Try the tower.", "Arden"), ReplyVersion("I moved it to the desk.", "Arden"))
        assertEquals("Archive circle", history.title)
        assertNull(history.originalCard)
        assertEquals(turns, history.turns)
        assertEquals(variants, history.versionsAt(2))
        assertEquals(history, roundTrip(history))

        val older = input.decodeToString().lineSequence().filter(String::isNotBlank).drop(1)
            .map { JSONObject(it).apply { remove("original_avatar") }.toString() }.joinToString("\n")
        assertEquals(history, ChatImports.read(older.byteInputStream(), "Archive circle.jsonl"))

        val exported = ByteArrayOutputStream()
        ChatExports.write(exported, history, ChatExportFormat.SillyTavern)
        assertEquals(history, ChatImports.read(exported.toByteArray().inputStream(), "Archive circle.jsonl"))

        val groupFile = ByteArrayOutputStream()
        ChatExports.write(groupFile, history, ChatExportFormat.SillyTavernGroup)
        val rows = groupFile.toString(Charsets.UTF_8.name()).trimEnd().lines().map(::JSONObject)
        val header = rows.first()
        assertEquals("unused", header.getString("user_name"))
        assertEquals("unused", header.getString("character_name"))
        assertEquals(0, header.getJSONObject("chat_metadata").length())
        assertEquals(turns.map { it.speakerName }, rows.drop(1).map { it.getString("name") })
        assertEquals(turns.map { it.content }, rows.drop(1).map { it.getString("mes") })
        assertEquals(turns.map { it.role == "user" }, rows.drop(1).map { it.getBoolean("is_user") })
        assertEquals(1, rows[3].getInt("swipe_id"))
        assertEquals(variants.map { it.content }, (0..1).map { rows[3].getJSONArray("swipes").getString(it) })
        assertEquals(history, ChatImports.read(groupFile.toByteArray().inputStream(), "Archive circle.jsonl"))

        val onlyOneMember = rows.take(3).joinToString("\n")
        assertEquals(turns.take(2), ChatImports.read(onlyOneMember.byteInputStream(), "One member.jsonl").turns)

        val markdown = ByteArrayOutputStream()
        ChatExports.write(markdown, history, ChatExportFormat.Markdown)
        assertEquals(
            listOf("**Iona**", "**Mira**", "**Arden**", "**Iona**", "**The visitor**"),
            markdown.toString(Charsets.UTF_8.name()).lines().filter { it.startsWith("**") },
        )

        val card = CharacterCards.create("Iona", "An archivist.", "unused opening")
        val continued = ChatImports.readForCharacter(
            input.inputStream(), "Archive circle.jsonl", ChatBackup(card, emptyList(), userName = "A new visitor"),
        )
        assertArrayEquals(card, continued.originalCard)
        assertEquals(turns, continued.turns)
        val request = ChatPrompt(
            CharacterCards.read(card), continued.userName, null, "", "", HistoryLength.Standard, "",
        ).preview(continued.turns, "Let's go.").messages
        assertTrue(request.first().content.contains("Character: Iona"))
        assertTrue(request.first().content.contains("User name: A new visitor"))
        assertEquals(
            listOf(
                ChatTurn("assistant", "[Speaker: Iona]\nThe archive is open."),
                ChatTurn("user", "[Speaker: Mira]\nWhere is the blue atlas?"),
                ChatTurn("assistant", "[Speaker: Arden]\nI moved it to the desk.\n\n[Speaker: Iona]\nI'll check the desk."),
                ChatTurn("user", "[Speaker: The visitor]\nI'll come with you."),
                ChatTurn("user", "Let's go."),
            ),
            request.drop(1).map { ChatTurn(it.role, it.content) },
        )
    }

    @Test
    fun keepsTheNameWhenOnlyOneGroupMemberHasSpoken() {
        val line = """{"name":"Iona","is_user":false,"original_avatar":"iona.png","mes":"The archive is open."}"""
        val restored = ChatImports.read(line.byteInputStream(), "An opening.jsonl")
        assertEquals(listOf(ChatTurn("assistant", "The archive is open.", "Iona")), restored.turns)
    }

    @Test
    fun exportsSillyTavernRowsWithTheSelectedSwipeAndOriginalText() {
        val card = requireNotNull(javaClass.getResourceAsStream("/moonlit-archive.json")).use { it.readBytes() }
        val selected = "夜空🌙\n\"The moon is up.\""
        val messages = listOf(ChatTurn("user", "Where is the moon?"), ChatTurn("assistant", selected))
        val alternatives = mapOf(1 to listOf("Look west.", selected))
        val output = ByteArrayOutputStream()
        ChatExports.write(output, ChatBackup(card, messages, alternatives, userName = "Mira 月"), ChatExportFormat.SillyTavern)

        val (header, user, reply) = output.toString(Charsets.UTF_8.name()).trimEnd().lines().map(::JSONObject)
        val character = CharacterCards.read(card).chatName
        assertEquals(character, header.getString("character_name"))
        assertEquals("Mira 月", header.getString("user_name"))
        assertEquals(0, header.getJSONObject("chat_metadata").length())
        assertEquals(true, user.getBoolean("is_user"))
        assertEquals("Mira 月", user.getString("name"))
        assertEquals(false, reply.getBoolean("is_user"))
        assertEquals(character, reply.getString("name"))
        val swipes = reply.getJSONArray("swipes")
        assertEquals(2, reply.getJSONArray("swipe_info").length())
        assertEquals(1, reply.getInt("swipe_id"))
        assertEquals(selected, swipes.getString(reply.getInt("swipe_id")))

        val imported = ChatImports.read(output.toByteArray().inputStream(), "Moon chat.jsonl")
        assertEquals(messages, imported.turns)
        assertEquals(alternatives, imported.alternatives)
        assertNull(imported.originalCard)
    }

    @Test
    fun removesNonAdjacentTurnsAndKeepsTheRemainingReplySettingsTogether() {
        val remaining = ReplyCharacterCard.from(CharacterCards.create("Arden", "Keeps the fictional atlas.", ""))
        val removed = ReplyCharacterCard.from(CharacterCards.create("Iona", "Keeps the fictional door.", ""))
        val selected = ChatTurn(
            "assistant", "Take the atlas.", "Arden", bookmarked = true,
            replyCharacterId = remaining.id, excludedFromContext = true,
        )
        val transcript = listOf(
            ChatTurn("user", "I approach."),
            ChatTurn("user", "May I see the atlas?"),
            ChatTurn("assistant", "Welcome.", "Iona", replyCharacterId = removed.id),
            selected,
        )
        val backup = ChatBackup(
            null, transcript,
            alternatives = mapOf(2 to listOf("Welcome.", "Wait outside."), 3 to listOf(selected.content, "Open the atlas.")),
            alternativeSpeakers = mapOf(3 to listOf("Arden", "Mira")),
            alternativeCharacterIds = mapOf(3 to listOf(remaining.id, null)),
            replyCharacterCards = mapOf(remaining.id to remaining.metadata, removed.id to removed.metadata),
        )
        val restored = roundTrip(backup.withoutTurns(setOf(0, 2)))
        assertEquals(listOf(transcript[1], selected), restored.turns)
        assertEquals(mapOf(1 to backup.alternatives.getValue(3)), restored.alternatives)
        assertEquals(mapOf(1 to listOf("Arden", "Mira")), restored.alternativeSpeakers)
        assertEquals(mapOf(1 to listOf(remaining.id, null)), restored.alternativeCharacterIds)
        assertEquals(setOf(remaining.id), restored.replyCharacterCards.keys)
    }

    @Test
    fun matchesSavedCharacterSettingsToTheSelectedReplyVersion() {
        val scratch = ReplyCharacterCard.from(CharacterCards.create("Iona", "First fictional archive.", ""))
        val revised = ReplyCharacterCard.from(CharacterCards.create("Iona", "Second fictional archive.", ""))
        val selected = ChatTurn("assistant", "The tower is open.", "Iona", replyCharacterId = revised.id)
        val messages = listOf(ChatTurn("user", "May I enter?"), selected)
        val backup = ChatBackup(
            null, messages,
            alternatives = mapOf(1 to listOf("The archive is open.", selected.content)),
            replyCharacterCards = mapOf(scratch.id to scratch.metadata, revised.id to revised.metadata),
            alternativeCharacterIds = mapOf(1 to listOf(scratch.id, revised.id)),
        )
        val restored = roundTrip(backup)
        assertEquals(messages, restored.turns)
        assertEquals(backup.alternativeCharacterIds, restored.alternativeCharacterIds)
        val first = roundTrip(restored.withReplyVersion("The archive is open."))
        assertEquals(scratch.id, first.turns.last().replyCharacterId)
        assertArrayEquals(scratch.metadata, first.replyCharacterCards.getValue(scratch.id))
        assertEquals(revised.id, first.versionsAt(1).last().replyCharacterId)
        assertTrue(roundTrip(first.withoutTurn(1)).replyCharacterCards.isEmpty())
        assertThrows(IllegalArgumentException::class.java) {
            roundTrip(backup.copy(replyCharacterCards = mapOf(revised.id to scratch.metadata, scratch.id to scratch.metadata)))
        }
    }

    @Test
    fun restoresPreferredCharacterBeforeItsFirstReplyAndPrunesItWhenCleared() {
        val guest = ReplyCharacterCard.from(CharacterCards.create("Iona", "Keeps a fictional archive.", ""))
        val earlier = ReplyCharacterCard.from(CharacterCards.create("Arden", "Draws fictional maps.", ""))
        val historical = ChatTurn("assistant", "The map is upstairs.", "Arden", replyCharacterId = earlier.id)
        val source = ChatBackup(null, listOf(historical), replyCharacterCards = mapOf(earlier.id to earlier.metadata))
        val selected = source.withPreferredReplyCharacter(guest)
        val restored = roundTrip(selected)
        assertEquals(guest.id, restored.preferredReplyCharacterId)
        assertEquals(listOf(historical), restored.turns)
        assertArrayEquals(guest.metadata, restored.replyCharacterCards.getValue(guest.id))
        assertEquals(setOf(guest.id), roundTrip(restored.withoutTurn(0)).replyCharacterCards.keys)

        val cleared = roundTrip(restored.withPreferredReplyCharacter(null))
        assertNull(cleared.preferredReplyCharacterId)
        assertEquals(setOf(earlier.id), cleared.replyCharacterCards.keys)
        assertThrows(IllegalArgumentException::class.java) {
            roundTrip(selected.copy(replyCharacterCards = source.replyCharacterCards))
        }
    }

    @Test
    fun keepsSavedSpeakersBeforeTheySpeakAndKeepsHistoricalRepliesAfterRemoval() {
        val unused = ReplyCharacterCard.from(CharacterCards.create("Iona", "Keeps a fictional archive.", ""))
        val earlier = ReplyCharacterCard.from(CharacterCards.create("Arden", "Draws fictional maps.", ""))
        val historical = ChatTurn("assistant", "The map is upstairs.", "Arden", replyCharacterId = earlier.id)
        val source = ChatBackup(null, listOf(historical))
            .withPreferredReplyCharacter(earlier)
            .withSavedReplyCharacter(earlier)
            .withSavedReplyCharacter(unused)
        val zip = ByteArrayOutputStream().also { ChatBackups.write(it, source) }.toByteArray()
        ZipInputStream(zip.inputStream()).use {
            assertEquals("conversation.json", it.nextEntry.name)
            assertEquals(10, JSONObject(it.readBytes().decodeToString()).getInt("version"))
        }
        val restored = ChatBackups.read(zip.inputStream())
        assertEquals(setOf(earlier.id, unused.id), restored.savedReplyCharacterIds)
        assertEquals(earlier.id, restored.preferredReplyCharacterId)
        assertArrayEquals(unused.metadata, restored.replyCharacterCards.getValue(unused.id))

        val fresh = roundTrip(restored.freshSetup())
        assertTrue(fresh.turns.isEmpty())
        assertEquals(restored.savedReplyCharacterIds, fresh.savedReplyCharacterIds)
        assertEquals(restored.replyCharacterCards.keys, fresh.replyCharacterCards.keys)

        val removed = roundTrip(restored.withoutSavedReplyCharacter(earlier.id).withoutSavedReplyCharacter(unused.id))
        assertTrue(removed.savedReplyCharacterIds.isEmpty())
        assertEquals(earlier.id, removed.preferredReplyCharacterId)
        assertEquals(listOf(historical), removed.turns)
        assertArrayEquals(earlier.metadata, removed.replyCharacterCards.getValue(earlier.id))
        assertEquals(setOf(earlier.id), removed.replyCharacterCards.keys)
        assertThrows(IllegalArgumentException::class.java) {
            roundTrip(source.copy(replyCharacterCards = mapOf(earlier.id to earlier.metadata)))
        }
    }

    @Test
    fun branchSpeakersSurviveReplySelectionAndExports() {
        val earlier = ChatTurn("assistant", "The first archive is open.")
        val question = ChatTurn("user", "Where is the atlas?")
        val source = ChatBackup(
            CharacterCards.create("Iona", "Keeps the first archive.", ""),
            listOf(question, earlier),
            alternatives = mapOf(1 to listOf("Check at the end of the hall.", earlier.content)),
        )
        val changed = source.freezeAssistantSpeakers("Iona")
            .copy(originalCard = CharacterCards.create("Arden", "Keeps the second archive.", ""))
            .withReplyVersion("The atlas is upstairs now.", speakerName = null)
        val restored = roundTrip(changed)
        assertEquals(changed.turns, restored.turns)
        assertEquals(changed.alternatives, restored.alternatives)
        assertEquals(listOf("Iona", "Iona", null), restored.versionsAt(1).map(ReplyVersion::speakerName))
        assertNull(restored.turns.last().speakerName)

        val selected = restored.withReplyVersion(earlier.content)
        assertEquals(earlier.copy(speakerName = "Iona"), selected.turns.last())
        val rebranched = selected.freezeAssistantSpeakers("Arden").withoutTurn(0)
        assertEquals(listOf("Iona", "Iona", "Arden"), roundTrip(rebranched).versionsAt(0).map(ReplyVersion::speakerName))
        assertEquals("Arden", rebranched.withReplyVersion("The atlas is upstairs now.").turns.last().speakerName)
        val output = ByteArrayOutputStream()
        ChatExports.write(output, selected, ChatExportFormat.Markdown)
        assertTrue(output.toString(Charsets.UTF_8.name()).contains("**Iona**"))
        assertFalse(output.toString(Charsets.UTF_8.name()).contains("**Arden**"))
    }

    @Test
    fun roundTripsExcludedSillyTavernMessagesAndSkipsSystemNotices() {
        val jsonl = """
            {"chat_metadata":{}}
            {"name":"Mira","is_user":true,"is_system":true,"mes":"A fictional player aside."}
            {"name":"Iona","is_user":false,"is_system":true,"mes":"The earlier map.","swipes":["The earlier map.","The updated map."],"swipe_id":0}
            {"name":"SillyTavern System","is_user":false,"is_system":true,"mes":"A fictional notice."}
            {"name":"Iona","is_user":false,"is_system":true,"mes":"A fictional tool call.","extra":{"tool_invocations":[]}}
            {"name":"Iona","is_user":false,"is_system":false,"mes":"Take the atlas."}
        """.trimIndent()
        val imported = ChatImports.read(jsonl.byteInputStream(), "Archive.jsonl")
        assertEquals(listOf("user", "assistant", "assistant"), imported.turns.map(ChatTurn::role))
        assertEquals(listOf(true, true, false), imported.turns.map(ChatTurn::excludedFromContext))
        assertEquals(listOf("The earlier map.", "The updated map."), imported.alternatives[1])
        for (format in listOf(ChatExportFormat.SillyTavern, ChatExportFormat.SillyTavernGroup)) {
            val exported = ByteArrayOutputStream().also { ChatExports.write(it, imported, format) }
            val restored = ChatImports.read(exported.toByteArray().inputStream(), "Archive.jsonl")
            assertEquals(imported.turns.map(ChatTurn::content), restored.turns.map(ChatTurn::content))
            assertEquals(imported.turns.map(ChatTurn::excludedFromContext), restored.turns.map(ChatTurn::excludedFromContext))
            assertEquals(imported.alternatives, restored.alternatives)
        }
    }

    @Test
    fun importsSillyTavernsCurrentSummaryIntoConversationMemory() {
        val summary = "The fictional map is in the blue cabinet."
        val jsonl = """
            {"chat_metadata":{}}
            {"name":"Mira","is_user":true,"mes":"Let’s check the door.","extra":{"memory":"The old map was outdoors."}}
            {"name":"Iona","is_user":false,"mes":"It’s unlocked.","extra":{"memory":"$summary"}}
            {"name":"Mira","is_user":true,"mes":"What now?","extra":{"memory":"Uncommitted final summary."}}
        """.trimIndent()
        val imported = ChatImports.read(jsonl.byteInputStream(), "Archive.jsonl")
        assertEquals(3, imported.turns.size)
        assertEquals(summary, imported.memory)
        assertEquals(summary, roundTrip(imported).memory)
        assertEquals("Conversation memory\n$summary", chatContext(null, imported.turns, memory = imported.memory).first().content)
        val target = ChatBackup(CharacterCards.create("Iona", "Keeps a fictional map.", ""), emptyList(), memory = "Source chat's notes")
        assertEquals(summary, ChatImports.readForCharacter(jsonl.byteInputStream(), "Archive.jsonl", target).memory)

        val nearLimit = "界".repeat(MAX_CONVERSATION_MEMORY_LENGTH - 1)
        val extra = JSONObject().put("memory", "$nearLimit🌙")
        val one = JSONObject().put("is_user", true).put("mes", "A single message.").put("extra", extra)
        assertEquals(nearLimit, ChatImports.read(one.toString().byteInputStream(), "Opening.jsonl").memory)
    }

    @Test
    fun authorNoteUsesPlayerMessageFrequencyAndAppearsInPreviewAtItsDepth() {
        val note = AuthorNote("Keep {{user}}’s fictional lantern lit.", interval = 2, depth = 1)
        val prompt = ChatPrompt(null, "Mira", null, "", "", HistoryLength.Standard, "", authorNote = note)
        val first = ChatTurn("user", "May I enter?")
        val reply = ChatTurn("assistant", "The fictional archive is open.")
        val draft = "Where is the map?"
        val expected = ChatTurn("system", "Keep Mira’s fictional lantern lit.")
        assertFalse(prompt.preview(emptyList(), first.content).messages.contains(expected))
        val next = prompt.preview(listOf(first, reply), draft)
        val second = ChatTurn("user", draft)
        assertEquals(prompt.request(listOf(first, reply, second)), next.messages)
        assertEquals(listOf("assistant", "system", "user"), next.messages.takeLast(3).map(ChatTurn::role))
        assertEquals(expected, next.messages[next.messages.lastIndex - 1])

        val anotherReply = ChatTurn("assistant", "It is on the shelf.")
        val full = listOf(first, reply, second, anotherReply)
        val continued = prompt.request(full, ChatGeneration.Continue)
        assertTrue(continued.indexOf(expected) in 1 until continued.indexOf(anotherReply))
        assertFalse(prompt.preview(full, "I will take the lantern.").messages.contains(expected))
        val paused = chatContext(null, full, userName = "Mira", authorNote = note.copy(interval = 0))
        assertFalse(paused.contains(expected))

        val card = CharacterCards.fromJson("""
            {"spec":"chara_card_v2","spec_version":"2.0","data":{"name":"Iona","scenario":"The fictional hall is silent."}}
        """.trimIndent())
        val before = chatContext(card, emptyList(), authorNote = note.copy(
            content = "The lamps are out.", position = AuthorNotePosition.BeforePrompt, interval = 1,
        )).first().content
        assertTrue(before.startsWith("The lamps are out.\n\n"))
        val after = chatContext(card, full, authorNote = note.copy(
            content = "Speak in whispers.", position = AuthorNotePosition.AfterScenario,
        )).first().content
        assertTrue(after.contains("Scenario: The fictional hall is silent.\n\nSpeak in whispers."))
    }

    @Test
    fun roundTripsAuthorNotesInNativeBackupsAndOnlyExportsThemToSillyTavernWhenSelected() {
        val content = "Keep the fictional door closed."
        val source = """
            {"chat_metadata":{"note_prompt":"$content","note_interval":0,"note_depth":2,"note_position":1,"note_role":2}}
            {"name":"Mira","is_user":true,"mes":"Is the door open?"}
        """.trimIndent()
        val note = AuthorNote(content, interval = 0, depth = 2, role = LoreRole.Assistant)
        val imported = ChatImports.read(source.byteInputStream(), "Archive.jsonl")
        assertEquals(note, imported.authorNote)
        assertEquals(note, roundTrip(imported).authorNote)
        assertEquals(imported.turns, roundTrip(imported).turns)
        assertNull(imported.freshSetup().authorNote)
        val chosenCard = ChatBackup(
            CharacterCards.create("Iona", "Keeps the fictional archive.", ""), emptyList(),
            authorNote = AuthorNote("A different chat’s note."),
        )
        assertEquals(note, ChatImports.readForCharacter(source.byteInputStream(), "Archive.jsonl", chosenCard).authorNote)

        for (format in listOf(ChatExportFormat.SillyTavern, ChatExportFormat.SillyTavernGroup)) {
            val omitted = ByteArrayOutputStream()
            ChatExports.write(omitted, imported, format)
            assertFalse(omitted.toString(Charsets.UTF_8.name()).contains(content))
            assertNull(ChatImports.read(omitted.toByteArray().inputStream(), "Archive.jsonl").authorNote)

            val included = ByteArrayOutputStream()
            ChatExports.write(included, imported, format, includeSillyTavernAuthorNote = true)
            assertEquals(note, ChatImports.read(included.toByteArray().inputStream(), "Archive.jsonl").authorNote)
        }
    }

    @Test
    fun importsChatPromptOverridesAndExportsThemOnlyWhenSelected() {
        val overrides = ChatPromptOverrides("The fictional glasshouse is closed.", "{{char}}: Use the side gate.", "Speak softly.")
        val note = AuthorNote("Keep the lantern lit.", interval = 0)
        val source = """
            {"chat_metadata":{"scenario":"${overrides.scenario}","mes_example":"${overrides.examples}","system_prompt":"${overrides.systemPrompt}","note_prompt":"${note.content}","note_interval":0}}
            {"name":"Mira","is_user":true,"mes":"Where is the gate?"}
        """.trimIndent()
        val original = CharacterCards.create("Iona", "Looks after the fictional garden.", "")
        val imported = ChatImports.readForCharacter(source.byteInputStream(), "Glasshouse.jsonl", ChatBackup(original, emptyList()))
        assertEquals(overrides, imported.promptOverrides)
        assertEquals(overrides, imported.freshSetup().promptOverrides)
        val restored = roundTrip(imported)
        assertEquals(overrides, restored.promptOverrides)
        assertEquals(note, restored.authorNote)
        assertArrayEquals(original, restored.originalCard)
        assertEquals(ChatPromptOverrides(), roundTrip(restored.copy(promptOverrides = ChatPromptOverrides())).promptOverrides)

        for (format in listOf(ChatExportFormat.SillyTavern, ChatExportFormat.SillyTavernGroup)) {
            val omitted = ByteArrayOutputStream()
            ChatExports.write(omitted, restored, format)
            val omittedHeader = JSONObject(omitted.toString(Charsets.UTF_8.name()).lineSequence().first())
            assertEquals(0, omittedHeader.getJSONObject("chat_metadata").length())
            val included = ByteArrayOutputStream()
            ChatExports.write(
                included, restored, format, includeSillyTavernAuthorNote = true, includeSillyTavernPromptOverrides = true,
            )
            val exported = ChatImports.read(included.toByteArray().inputStream(), "Glasshouse.jsonl")
            assertEquals(overrides, exported.promptOverrides)
            assertEquals(note, exported.authorNote)
            assertEquals(overrides, roundTrip(exported.copy(authorNote = null)).promptOverrides)
        }
    }

    @Test
    fun chatPromptOverridesReplaceCardFieldsAndApplyToRequestsAndScenarioLore() {
        val card = CharacterCards.fromJson("""
            {"spec":"chara_card_v2","spec_version":"2.0","data":{"name":"Iona","scenario":"The fictional archive is open.","mes_example":"A quiet day.","system_prompt":"{{original}} Keep records.","first_mes":"Welcome to {{scenario}}"}}
        """.trimIndent())
        val guest = card.copy(name = "Arden", chatName = "Arden", systemPrompt = "Draw maps as {{char}}.")
        val overrides = ChatPromptOverrides("The fictional garden of {{user}}.", "{{char}}: Bring the lantern.", "{{original}} Speak softly.")
        val lore = LoreEntry(
            listOf("garden of Mira"), emptyList(), "Map annotation: {{scenario}}",
            alwaysOn = false, caseSensitive = false, order = 0, position = LorePosition.AfterCharacter,
            matchSources = setOf(LoreSource.Scenario),
        )
        val world = LoreBook(listOf(lore), scanDepth = 1, recursive = false)
        val prompt = ChatPrompt(card, "Mira", world, "", "", HistoryLength.Standard, "", promptOverrides = overrides)
        val turn = ChatTurn("user", "Where is the gate?")
        val preview = prompt.preview(emptyList(), turn.content)
        val system = preview.messages.first().content
        assertEquals(prompt.request(listOf(turn)), preview.messages)
        assertTrue(system.startsWith("Roleplay as Iona. Stay in character and respond to the latest message. Keep records. Speak softly."))
        assertTrue(system.contains("Scenario: The fictional garden of Mira."))
        assertTrue(system.contains("Example dialogue:\nIona: Bring the lantern."))
        assertTrue(system.contains("Map annotation: The fictional garden of Mira."))
        assertFalse(system.contains("The fictional archive is open."))
        assertFalse(system.contains("A quiet day."))

        val alternate = prompt.request(listOf(turn), replyAs = guest).first().content
        assertTrue(alternate.startsWith("Draw maps as Arden. Speak softly."))
        assertTrue(alternate.contains("Scenario: The fictional garden of Mira."))
        assertTrue(alternate.contains("Example dialogue:\nArden: Bring the lantern."))
        val freeChat = chatContext(null, listOf(turn), userName = "Mira", promptOverrides = overrides).first().content
        assertTrue(freeChat.contains("Speak softly."))
        assertTrue(freeChat.contains("Scenario: The fictional garden of Mira."))
        assertTrue(freeChat.contains("Example dialogue:\nAssistant: Bring the lantern."))
        assertFalse(freeChat.contains("{{original}}"))
        val opening = ChatBackup(null, emptyList(), promptOverrides = overrides).withOpening(card, 0, UserRole("Mira"))
        assertEquals("Welcome to The fictional garden of Mira.", opening.turns.single().content)

        val defaults = chatContext(card, listOf(turn), userName = "Mira", worldInfo = world).first().content
        assertTrue(defaults.contains("Scenario: The fictional archive is open."))
        assertTrue(defaults.contains("Example dialogue:\nA quiet day."))
        assertFalse(defaults.contains("Speak softly."))
        assertFalse(defaults.contains("Map annotation:"))
    }

    @Test
    fun exportsConversationMemoryOnlyWhenSelectedAndOnTheCurrentSwipe() {
        val turns = listOf(ChatTurn("assistant", "Take the blue map.", "Iona"), ChatTurn("user", "I will.", "Mira"))
        val backup = ChatBackup(
            null, turns, mapOf(0 to listOf("Wait here.", turns[0].content)), memory = "The map is a fictional heirloom.",
        )
        for (format in listOf(ChatExportFormat.SillyTavern, ChatExportFormat.SillyTavernGroup)) {
            val omitted = ByteArrayOutputStream()
            ChatExports.write(omitted, backup, format)
            assertFalse(omitted.toString(Charsets.UTF_8.name()).contains(backup.memory))
            assertEquals("", ChatImports.read(omitted.toByteArray().inputStream(), "Archive.jsonl").memory)

            val included = ByteArrayOutputStream()
            ChatExports.write(included, backup, format, includeSillyTavernMemory = true)
            val rows = included.toString(Charsets.UTF_8.name()).trimEnd().lines().map(::JSONObject)
            assertEquals(3, rows.size)
            assertEquals(backup.memory, rows[1].getJSONObject("extra").getString("memory"))
            assertFalse(rows[2].getJSONObject("extra").has("memory"))
            val variants = rows[1].getJSONArray("swipe_info")
            assertFalse(variants.getJSONObject(0).getJSONObject("extra").has("memory"))
            assertEquals(backup.memory, variants.getJSONObject(1).getJSONObject("extra").getString("memory"))
            val imported = ChatImports.read(included.toByteArray().inputStream(), "Archive.jsonl")
            assertEquals(backup.memory, imported.memory)
            assertEquals(turns, imported.turns)
            assertEquals(backup.alternatives, imported.alternatives)
        }
    }

    @Test
    fun sillyTavernRoundTripKeepsHistoricalSpeakersAcrossSwipeSelection() {
        val card = CharacterCards.create("Arden", "Keeps the second archive.", "")
        val previousSpeaker = "伊欧娜"
        val messages = listOf(
            ChatTurn("assistant", "The first archive is open.", previousSpeaker),
            ChatTurn("user", "Where is the atlas?"),
            ChatTurn("assistant", "On the new shelf."),
        )
        val replies = mapOf(2 to listOf("On the desk.\nBeside the lamp.", messages.last().content))
        val speakers = mapOf(2 to listOf(previousSpeaker, null))
        val backup = ChatBackup(card, messages, replies, alternativeSpeakers = speakers)
        val output = ByteArrayOutputStream()
        ChatExports.write(output, backup, ChatExportFormat.SillyTavern)

        val records = output.toString(Charsets.UTF_8.name()).trimEnd().lines().map(::JSONObject)
        assertEquals(listOf("Arden", "Arden"), records.drop(1).filterNot { it.getBoolean("is_user") }.map { it.getString("name") })
        val restored = ChatImports.readSillyTavern(output.toByteArray().inputStream(), "Atlas.jsonl", card)
        assertEquals(messages, restored.turns)
        assertEquals(replies, restored.alternatives)
        assertEquals(speakers, restored.alternativeSpeakers)

        val last = records.last()
        val oldReply = last.getJSONArray("swipes").getString(0)
        last.put("swipe_id", 0).put("mes", "$oldReply Edit.").put(
            "extra", last.getJSONArray("swipe_info").getJSONObject(0).getJSONObject("extra"),
        )
        val edited = ChatImports.read(records.joinToString("\n").byteInputStream(), "Atlas.jsonl")
        assertEquals(ChatTurn("assistant", "$oldReply Edit.", previousSpeaker), edited.turns.last())
        assertEquals(listOf("$oldReply Edit.", messages.last().content), edited.alternatives[2])
        assertEquals(speakers, edited.alternativeSpeakers)
        assertEquals(edited, roundTrip(edited))

        val groupFile = ByteArrayOutputStream()
        ChatExports.write(groupFile, backup.copy(userName = "Mira"), ChatExportFormat.SillyTavernGroup)
        val groupRows = groupFile.toString(Charsets.UTF_8.name()).trimEnd().lines().map(::JSONObject)
        assertEquals(listOf(previousSpeaker, "Mira", "Arden"), groupRows.drop(1).map { it.getString("name") })
        val lastGroupRow = groupRows.last()
        assertEquals(1, lastGroupRow.getInt("swipe_id"))
        val previousSwipe = lastGroupRow.getJSONArray("swipe_info").getJSONObject(0)
        lastGroupRow.put("swipe_id", 0).put("mes", oldReply).put("extra", previousSwipe.getJSONObject("extra"))
        val switchedGroup = ChatImports.read(groupRows.joinToString("\n").byteInputStream(), "Atlas group.jsonl")
        assertEquals(ChatTurn("assistant", oldReply, previousSpeaker), switchedGroup.turns.last())
        assertEquals(mapOf(2 to listOf(previousSpeaker, "Arden")), switchedGroup.alternativeSpeakers)
        assertEquals(replies, switchedGroup.alternatives)
    }

    @Test
    fun exportsReadableMarkdownWithSelectedRepliesAndSeparateTurns() {
        val card = requireNotNull(javaClass.getResourceAsStream("/moonlit-archive.json")).use { it.readBytes() }
        val selected = "~~~text\nMoon coordinates"
        val backup = ChatBackup(
            card, listOf(ChatTurn("user", "**星图** 🌙"), ChatTurn("assistant", selected), ChatTurn("user", "The next turn.")),
            mapOf(1 to listOf(selected, "An unused alternative")),
            title = "Moon [chart]", userName = "Mira *Moon*", memory = "Private fictional note",
        )
        val output = ByteArrayOutputStream()
        ChatExports.write(output, backup, ChatExportFormat.Markdown)
        val markdown = output.toString(Charsets.UTF_8.name())
        assertTrue(markdown.startsWith("# Moon \\[chart\\]\n"))
        assertTrue("> **星图** 🌙" in markdown)
        assertFalse("An unused alternative" in markdown)
        assertFalse("Private fictional note" in markdown)

        val blocks = MessageMarkdown.render(markdown)
        assertEquals(
            listOf(
                "Moon [chart]", "Mira *Moon*", "› 星图 🌙",
                CharacterCards.read(card).name, "Mira *Moon*", "› The next turn.",
            ),
            blocks.filterIsInstance<MessageBlock.Text>().map { it.content },
        )
        assertEquals(listOf(MessageBlock.CodeSnippet("Moon coordinates")), blocks.filterIsInstance<MessageBlock.CodeSnippet>())
        assertEquals("Moon _ Star_ Night.md", ChatExports.markdownFilename("Moon / Star: Night"))
        assertEquals("nicecard-conversation.md", ChatExports.markdownFilename(" ... "))
    }

    @Test
    fun rejectsMalformedHistoryWithoutReturningPartialMessages() {
        val first = """{"name":"Arden","is_user":false,"mes":"First"}"""
        for (file in listOf("$first\ntruncated", "$first unexpected", """{"chat_metadata":{}}""")) {
            assertThrows(Exception::class.java) {
                ChatImports.read(file.byteInputStream(), "history.jsonl")
            }
        }
    }

    @Test
    fun suggestsATitleFromTheFirstUserTurnAndKeepsUnicodeIntact() {
        assertEquals("Hello", suggestedConversationTitle(turns + ChatTurn("user", "Another message")))
        val prefix = "夜".repeat(MAX_CONVERSATION_TITLE_LENGTH - 1)
        assertEquals(prefix, cleanConversationTitle(prefix + "🌙 above the archive"))
    }

    private fun roundTrip(backup: ChatBackup): ChatBackup {
        val output = ByteArrayOutputStream()
        ChatBackups.write(output, backup)
        return ChatBackups.read(output.toByteArray().inputStream())
    }

    private fun zip(vararg entries: Pair<String, String>): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { archive ->
            for ((name, content) in entries) {
                archive.putNextEntry(ZipEntry(name))
                archive.write(content.encodeToByteArray())
                archive.closeEntry()
            }
        }
        return output.toByteArray()
    }
}
