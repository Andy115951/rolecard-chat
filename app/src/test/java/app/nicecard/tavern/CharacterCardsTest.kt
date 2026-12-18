package app.nicecard.tavern

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.util.Base64
import java.util.zip.CRC32

class CharacterCardsTest {
    @Test
    fun aRoundKeepsDistinctDisplayNamesWhenTheRosterIsReorderedOrResumed() {
        fun card(name: String, nickname: String, description: String): ReplyCharacterCard {
            val model = JSONObject(CharacterCards.create(name, description, "").decodeToString())
                .put("spec", "chara_card_v3").put("spec_version", "3.0")
            model.getJSONObject("data").put("nickname", nickname)
            return ReplyCharacterCard.from(model.toString().encodeToByteArray())
        }
        val amber = card("Amber Cartographer", "Guide", "Charts the fictional amber coast.")
        val indigo = card("Indigo Navigator", "Guide", "Tracks the fictional indigo current.")
        val otherIndigo = card("Indigo Navigator", "Guide", "Lives in the fictional east tower.")
        val existingSuffix = card("Indigo Navigator (1)", "Indigo Navigator (1)", "Studies a fictional map.")
        val roster = listOf(amber, indigo, otherIndigo, existingSuffix)
        val options = replyRoundOptions(null, roster)
        val names = options.associate { it.key to it.displayName }
        assertEquals("Amber Cartographer", names[amber.id])
        assertEquals("Indigo Navigator (1)", names[existingSuffix.id])
        assertEquals(setOf("Indigo Navigator (2)", "Indigo Navigator (3)"), setOf(names[indigo.id], names[otherIndigo.id]))
        assertEquals(names, replyRoundOptions(null, roster.reversed()).associate { it.key to it.displayName })
        assertEquals(listOf("Guide", "Guide", "Guide", "Indigo Navigator (1)"), options.map(ReplyRoundSpeaker::name))

        val round = requireNotNull(chooseReplyRound(options, listOf(indigo.id, amber.id, otherIndigo.id)))
        val latest = ChatTurn("assistant", "The fictional map is ready.", "Guide", replyCharacterId = indigo.id)
        val paused = requireNotNull(UnfinishedReplyRound.fromSavedHistory(round, 1, 2, latest))
        val remaining = requireNotNull(paused.remainingSpeakers(2, latest, options))
        assertEquals(listOf(names[amber.id], names[otherIndigo.id]), remaining.map(ReplyRoundSpeaker::displayName))
    }

    @Test
    fun matchesOnlyUnambiguousSpeakerMentionsAndPreservesTheDraft() {
        fun speaker(name: String, nickname: String): ReplyCharacterCard {
            val card = JSONObject(CharacterCards.create(name, "Fictional speaker", "").decodeToString())
                .put("spec", "chara_card_v3").put("spec_version", "3.0")
            card.getJSONObject("data").put("nickname", nickname)
            return ReplyCharacterCard.from(card.toString().encodeToByteArray())
        }
        val first = speaker("Neri Blue", "Guide")
        val second = speaker("岚", "Guide")
        val third = speaker("Tessa Vale", "Tess")
        val mentions = SpeakerMentions(listOf(first, second, third))
        assertEquals(listOf("Neri Blue", "岚", "Tess"), mentions.suggestions("@"))
        assertEquals(listOf("Tessa Vale"), mentions.suggestions("@Tessa"))
        assertEquals(listOf("Neri Blue", "岚"), mentions.suggestions("@gui"))
        assertEquals(listOf("Neri Blue", "岚"), mentions.suggestions("  ＠Guide：看地图。"))
        assertTrue(mentions.isAmbiguous("@Guide: Look outside."))
        assertFalse(mentions.isAmbiguous("@Unknown: Look outside."))
        assertFalse(mentions.isAmbiguous("@Guide"))
        assertEquals("Neri Blue", mentions.displayName(first))
        assertEquals(second.id, mentions.target("  ＠岚：看地图。")?.id)
        assertEquals(first.id, mentions.target("@neri blue: Look outside.")?.id)
        assertNull(mentions.target("@Guide: Look outside."))
        assertNull(mentions.target("Ask @Neri Blue: Look outside."))
        assertNull(mentions.target("@Tessa V: Look outside."))
        assertEquals(third.id, mentions.targetFor(ChatPreviewAction.Retry, "@岚：Draft", "@Tess: Saved question")?.id)
        assertNull(mentions.targetFor(ChatPreviewAction.Next, "@Tess: Draft", "@Tess: Saved question"))

        val draft = "  First line\r\nSecond line"
        val started = requireNotNull(startSpeakerMention(draft))
        assertEquals(SpeakerMentionEdit("@\n$draft", 1), started)
        val completed = requireNotNull(completeSpeakerMention(started.text, "Neri Blue"))
        assertEquals("@Neri Blue:\n$draft", completed.text)
        assertEquals(draft, completed.text.substring(completed.cursor))
        val revised = requireNotNull(completeSpeakerMention("  ＠Guide：看地图。\r\n保留这行。", "岚"))
        assertEquals("  ＠岚：看地图。\r\n保留这行。", revised.text)
        assertEquals(second.id, mentions.target(revised.text)?.id)
        assertNull(startSpeakerMention("x".repeat(MAX_CHAT_DRAFT_LENGTH)))
        assertNull(completeSpeakerMention("@\n" + "x".repeat(MAX_CHAT_DRAFT_LENGTH - 2), "Neri Blue"))
    }

    private val fixture = requireNotNull(javaClass.getResourceAsStream("/moonlit-archive.json")).readBytes()
    private val v3Fixture = requireNotNull(javaClass.getResourceAsStream("/cobalt-observatory-v3.json")).readBytes()

    @Test
    fun addsPortraitsToBothJsonFormatsAndPreservesDualPngCardMetadata() {
        val portrait = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+ogfsAAAAASUVORK5CYII=",
        )
        for (json in listOf(fixture, v3Fixture)) {
            val updated = CharacterCards.withPortrait(json, portrait)
            assertEquals(CardFormat.Png, CharacterCards.format(updated))
            assertEquals(CharacterCards.read(json), CharacterCards.read(updated))
            assertArrayEquals(json, ReplyCharacterCard.from(updated).metadata)
            assertArrayEquals(updated, CharacterCards.withPortrait(updated, portrait))
        }
        val asset = "chara-ext-asset_:fixture.txt" to "Fictional asset".encodeToByteArray()
        val oldPng = pngWithCards("chara" to fixture, "ccv3" to v3Fixture, asset)
        val updated = CharacterCards.withPortrait(oldPng, portrait)
        val expected = portrait.copyOfRange(0, portrait.size - 12) + oldPng.copyOfRange(8, oldPng.size)
        assertArrayEquals(expected, updated)
        assertEquals(CharacterCards.read(oldPng), CharacterCards.read(updated))
        assertThrows(IllegalArgumentException::class.java) { CharacterCards.withPortrait(fixture, oldPng) }
    }

    @Test
    fun readsAndEditsLegacyTavernJsonAndPngWithoutLosingCardMetadata() {
        val legacy = """
            {"name":"Iona","description":"Guards the fictional archive.","personality":"Curious.",
             "scenario":"A fictional courtyard.","first_mes":"Welcome, <USER>. I am <BOT>.",
             "mes_example":"{{char}}: Follow the lantern.","creatorcomment":"Fictional author’s note.",
             "tags":" Archive, Moonlight ","alternate_greetings":"The back door is open.",
             "depth_prompt_prompt":"Keep the lantern lit.","depth_prompt_depth":2,"depth_prompt_role":"assistant",
             "fixture":{"color":"blue"}}
        """.trimIndent().encodeToByteArray()
        val png = pngWithCards("note" to "Fictional portrait note.".encodeToByteArray(), "chara" to legacy)
        val restored = CharacterCards.read(png)
        assertEquals(restored, CharacterCards.read(legacy))
        assertEquals("Welcome, Mira. I am Iona.", restored.renderOpening(restored.greetings.first(), "Mira"))
        assertEquals(listOf("Welcome, <USER>. I am <BOT>.", "The back door is open."), restored.greetings)
        assertEquals(listOf("Archive", "Moonlight"), restored.tags)
        assertEquals("Fictional author’s note.", restored.creatorNotes)
        assertEquals(CharacterNote("Keep the lantern lit.", depth = 2, role = LoreRole.Assistant), restored.note)
        val request = chatContext(restored, listOf(ChatTurn("user", "Which door?")), userName = "Mira")
        assertTrue(request.first().content.contains("Scenario: A fictional courtyard."))
        assertTrue(request.first().content.contains("Example dialogue:\nIona: Follow the lantern."))
        assertArrayEquals(legacy, ReplyCharacterCard.from(png).metadata)
        for (file in listOf(legacy, png)) {
            assertSame(file, CharacterCards.edit(file, restored.details))
            val output = ByteArrayOutputStream()
            ChatBackups.write(output, ChatBackup(file, listOf(ChatTurn("user", "Which door?"))))
            assertArrayEquals(file, ChatBackups.read(output.toByteArray().inputStream()).originalCard)
        }

        val revised = CharacterCards.edit(png, restored.details.copy(name = "Archivist Iona"), listOf("Check the blue map."))
        val revisedCard = CharacterCards.read(revised)
        assertEquals("Archivist Iona", revisedCard.name)
        assertEquals(listOf("Check the blue map."), revisedCard.alternateGreetings)
        assertEquals(restored.note, revisedCard.note)
        val upgraded = ReplyCharacterCard.from(revised).metadata
        val metadata = JSONObject(upgraded.decodeToString())
        assertEquals("chara_card_v2", metadata.getString("spec"))
        assertEquals("blue", metadata.getJSONObject("fixture").getString("color"))
        assertArrayEquals(pngWithCards("note" to "Fictional portrait note.".encodeToByteArray(), "chara" to upgraded), revised)

        val world = WorldInfoEntryDetails("Blue lamp", listOf("lantern"), "A fictional key.", true, false)
        val withLore = CharacterCards.read(CharacterCards.addEmbeddedLore(png, world))
        assertEquals(world, withLore.embeddedLore.single().editableDetails())
        assertEquals(restored.greetings, withLore.greetings)
    }

    @Test
    fun acceptsLegacyPygmalionPastesAndRejectsNonCardsAndMislabeledVersions() {
        val json = """
            {"char_name":"Arden","char_persona":"Makes fictional maps.","char_greeting":"Ready, {{user}}?",
             "world_scenario":"A fictional passage.","example_dialogue":"{{char}}: Here is the map.",
             "creator_notes":"Fictional creator notes.","fixture":"legacy"}
        """.trimIndent()
        val (bytes, card) = CharacterCards.readPastedJson("```json\n$json\n```")
        assertEquals(json, bytes.decodeToString())
        assertEquals("Arden", card.name)
        assertEquals("Makes fictional maps.", card.description)
        assertEquals("Ready, Mira?", card.renderOpening(card.opening, "Mira"))
        assertEquals("A fictional passage.", card.scenario)
        assertEquals("{{char}}: Here is the map.", card.examples)
        assertEquals("Fictional creator notes.", card.creatorNotes)
        val edited = CharacterCards.edit(bytes, card.details.copy(systemPrompt = "Speak softly."))
        assertEquals("Speak softly.", CharacterCards.read(edited).systemPrompt)
        assertEquals(card.greetings, CharacterCards.read(edited).greetings)
        assertEquals("legacy", JSONObject(edited.decodeToString()).getString("fixture"))

        for (invalid in listOf(
            """{"name":"Fictional label"}""",
            """{"name":"Fictional label","description":42}""",
            """{"name":45,"description":"Fictional description"}""",
            """{"spec":"unknown","name":"Iona","description":"Fictional description."}""",
            """{"spec_version":"1.0","name":"Iona","description":"Fictional description."}""",
            json + "{}",
        )) {
            assertThrows(IllegalArgumentException::class.java) { CharacterCards.read(invalid.encodeToByteArray()) }
        }
        assertThrows(IllegalArgumentException::class.java) { CharacterCards.read(pngWithCards("ccv3" to bytes)) }
    }

    @Test
    fun readsPastedV2AndV3JsonWithOrWithoutCodeFences() {
        for (fixtureBytes in listOf(fixture, v3Fixture)) {
            val json = fixtureBytes.decodeToString().trim()
            val original = CharacterCards.read(fixtureBytes)
            for (copied in listOf(" \uFEFF$json ", "```JSON\r\n$json\r\n```", "```\n$json\n```")) {
                val (bytes, card) = CharacterCards.readPastedJson(copied)
                assertEquals(json, bytes.decodeToString())
                assertEquals(original.name, card.name)
                assertEquals(original.greetings, card.greetings)
            }
            assertThrows(IllegalArgumentException::class.java) { CharacterCards.readPastedJson("$json\n{}") }
        }
        assertThrows(IllegalArgumentException::class.java) { CharacterCards.readPastedJson("```text\n{}\n```") }
    }

    @Test
    fun savesAuthoredPromptsAndExpandsOriginalOnlyInTheRequest() {
        val details = CharacterDetails(
            name = "Iona",
            description = "A fictional cartographer.",
            opening = "",
            systemPrompt = "{{ORIGINAL}}\nAddress {{user}} by name.",
            postHistory = "{{original}}\nMention the moon.",
        )
        val created = CharacterCards.create(details)
        val card = CharacterCards.read(created)
        assertEquals(details.systemPrompt, card.details.systemPrompt)
        assertEquals(details.postHistory, card.details.postHistory)
        val preview = ChatPrompt(
            card, "Mira", null, "", "", HistoryLength.Standard, "Use one short paragraph.",
        ).preview(emptyList(), "Show me the atlas.").messages
        assertTrue(preview.first().content.startsWith("Roleplay as Iona. Stay in character and respond to the latest message."))
        assertTrue("Address Mira by name." in preview.first().content)
        assertFalse("Mention the moon." in preview.first().content)
        assertFalse("{{original}}" in preview.first().content.lowercase())
        assertEquals(
            ChatTurn("user", "Show me the atlas.\n\nCharacter reply instructions\nMention the moon.\n\n" +
                "Reply instructions\nUse one short paragraph."),
            preview.last(),
        )
        assertTrue("{{ORIGINAL}}" in created.decodeToString())
        assertTrue("{{original}}" in created.decodeToString())

        val replaced = CharacterCards.read(CharacterCards.edit(created, details.copy(systemPrompt = "Use a formal tone.")))
        val turns = listOf(ChatTurn("user", "Open the atlas."))
        val system = chatContext(replaced, turns).first().content
        assertTrue(system.startsWith("Use a formal tone."))
        assertFalse("Roleplay as Iona." in system)
        val cleared = CharacterCards.read(CharacterCards.edit(created, details.copy(systemPrompt = "", postHistory = "")))
        assertTrue(chatContext(cleared, turns).first().content.startsWith("Roleplay as Iona."))
        assertEquals(turns.single(), chatContext(cleared, turns).last())
    }

    @Test
    fun keepsReplyInstructionsLateInEveryGenerationAction() {
        val card = CharacterCards.read(fixture).copy(postHistory = "Use {{char}}'s voice.")
        val rules = "Character reply instructions\nUse ${card.chatName}'s voice.\n\nReply instructions\nUse short paragraphs."
        val prompt = ChatPrompt(card, "", null, "", "", HistoryLength.Standard, "Use short paragraphs.")
        val history = listOf(
            ChatTurn("user", "Do you have the map?"),
            ChatTurn("assistant", "I found it."),
        )
        val user = ChatTurn("user", "Please open it.")
        val rejected = ChatTurn("assistant", "The map is still folded.")
        val userWithRules = user.copy(content = "${user.content}\n\n$rules")

        val send = prompt.preview(history, user.content)
        val retry = prompt.preview(history + user, "")
        assertEquals(ChatPreviewAction.Send, send.action)
        assertEquals(ChatPreviewAction.Retry, retry.action)
        assertEquals(send.messages, retry.messages)
        assertEquals(history + userWithRules, send.messages.drop(1))
        assertEquals(send.messages, prompt.request(history + user + rejected, ChatGeneration.Regenerate))
        assertEquals(user, (history + user).last())

        val next = prompt.preview(history, "")
        assertEquals(ChatPreviewAction.Next, next.action)
        assertEquals(history, next.messages.drop(1).dropLast(1))
        assertEquals(ChatTurn("user", "$rules\n\n${nextReplyPrompt(true).content}"), next.messages.last())

        val continued = prompt.request(history, ChatGeneration.Continue)
        assertEquals(history, continued.drop(1).dropLast(1))
        assertEquals(ChatTurn("user", "$rules\n\n${continueReplyPrompt(history.last()).content}"), continued.last())
    }

    @Test
    fun requestPreviewActionsUseTheHistoryAndApplyTheirOwnLoreTriggers() {
        val user = ChatTurn("user", "Open the fictional archive.")
        val assistant = ChatTurn("assistant", "The door is ajar.")
        val history = listOf(user, assistant)
        val draft = "Keep this draft."
        assertEquals(emptyList<ChatPreviewAction>(), chatPreviewActions(emptyList(), " "))
        assertEquals(listOf(ChatPreviewAction.Send), chatPreviewActions(emptyList(), draft))
        assertEquals(listOf(ChatPreviewAction.Retry), chatPreviewActions(listOf(user), ""))
        assertEquals(listOf(ChatPreviewAction.Next), chatPreviewActions(listOf(assistant), ""))
        assertEquals(
            listOf(ChatPreviewAction.Next, ChatPreviewAction.Regenerate),
            chatPreviewActions(listOf(user, assistant.copy(content = "a".repeat(ChatBackups.MAX_TURN_CHARS))), ""),
        )
        assertEquals(
            listOf(ChatPreviewAction.Send, ChatPreviewAction.Next, ChatPreviewAction.Regenerate, ChatPreviewAction.Continue),
            chatPreviewActions(history, draft),
        )

        val book = WorldInfo.read(
            """
            {"entries":{
                "0":{"comment":"Normal","key":[],"constant":true,"content":"A copper latch.","triggers":["normal"]},
                "1":{"comment":"Regenerate","key":[],"constant":true,"content":"A silver latch.","triggers":["regenerate"]},
                "2":{"comment":"Continue","key":[],"constant":true,"content":"A brass latch.","triggers":["continue"]}
            }}
            """.trimIndent().encodeToByteArray(),
            "Fictional archive",
        )
        val prompt = ChatPrompt(null, "", book.lore, "", "", HistoryLength.Standard, "", book.name)
        val next = prompt.preview(history, draft, action = ChatPreviewAction.Next)
        val regenerated = prompt.preview(history, draft, action = ChatPreviewAction.Regenerate)
        val continued = prompt.preview(history, draft, action = ChatPreviewAction.Continue)
        assertEquals(listOf("Normal"), next.worldInfo?.map { it.title })
        assertEquals(listOf("Regenerate"), regenerated.worldInfo?.map { it.title })
        assertEquals(listOf("Continue"), continued.worldInfo?.map { it.title })
        assertEquals(setOf("Regenerate", "Continue"), next.skippedLore.map { it.title }.toSet())
        assertEquals(setOf("Normal", "Continue"), regenerated.skippedLore.map { it.title }.toSet())
        assertEquals(setOf("Normal", "Regenerate"), continued.skippedLore.map { it.title }.toSet())
        assertTrue(listOf(next, regenerated, continued).all { preview ->
            preview.skippedLore.all { it.exclusion == LoreTrialExclusion.Generation }
        })
        assertTrue(regenerated.messages.none { it.role == "assistant" })
        assertTrue(assistant in continued.messages)
        assertTrue(listOf(next, regenerated, continued).none { preview -> preview.messages.any { draft in it.content } })
    }

    @Test
    fun previewReportsIncludedLoreForTheNextSpeakerAndAttachedBook() {
        val main = cardWithLore(2, """
            {"entries":[{"name":"Old room","constant":true,"content":"The former room is quiet."}]}
        """.trimIndent())
        val guest = cardWithLore(2, """
            {"entries":[{"name":"Rain","constant":true,"content":"Rain taps on the window."}]}
        """.trimIndent())
        val book = WorldInfo.read(
            """
            {"entries":{
                "0":{"comment":"Lantern","key":["lantern"],"content":"The lantern hangs near the tower.","order":1},
                "1":{"comment":"Tower","key":["tower"],"content":"A bell rings.","order":2},
                "2":{"comment":"Harbor","key":["harbor"],"content":"A boat arrives.","order":3}
            }}
            """.trimIndent().encodeToByteArray(),
            "Lantern book",
        ).withSettings(WorldInfoSettings(scanDepth = 4, recursive = true))
        val prompt = ChatPrompt(main, "", book.lore, "", "", HistoryLength.Standard, "", book.name)
        val draft = "Check the lantern."
        val preview = prompt.preview(emptyList(), draft, replyAs = guest)
        assertEquals(prompt.request(listOf(ChatTurn("user", draft)), replyAs = guest), preview.messages)
        assertEquals("Lantern book", preview.worldInfoName)
        assertEquals(
            listOf(
                IncludedLore("Rain", true, LoreActivation.Always),
                IncludedLore("Lantern", false, LoreActivation.Keyword),
                IncludedLore("Tower", false, LoreActivation.Recursive),
            ),
            preview.worldInfo,
        )
        val freeChat = ChatPrompt(null, "", book.lore, "", "", HistoryLength.Standard, "")
        assertEquals(emptyList<IncludedLore>(), freeChat.preview(emptyList(), "Good morning.").worldInfo)
    }

    @Test
    fun previewOmitsLoreWithNoContentInTheRequest() {
        val book = WorldInfo.read(
            """
            {"entries":{
                "0":{"key":["lantern"],"content":"${"a".repeat(6_000)}","position":4,"order":0},
                "1":{"comment":"Too late in chat","key":[],"constant":true,"content":"A chime.","position":4,"order":1},
                "2":{"comment":"Blank after expansion","key":[],"constant":true,"content":"{{persona}}","order":2},
                "3":{"comment":"Full setting","key":[],"constant":true,"content":"${"b".repeat(12_000)}","order":3},
                "4":{"comment":"Too late in setting","key":[],"constant":true,"content":"A map.","order":4}
            }}
            """.trimIndent().encodeToByteArray(),
            "Lantern book",
        )
        val prompt = ChatPrompt(null, "", book.lore, "", "", HistoryLength.Standard, "")
        val draft = "Check the lantern."
        val preview = prompt.preview(emptyList(), draft)
        assertEquals(prompt.request(listOf(ChatTurn("user", draft))), preview.messages)
        assertEquals(
            listOf(
                IncludedLore("lantern", false, LoreActivation.Keyword),
                IncludedLore("Full setting", false, LoreActivation.Always),
            ),
            preview.worldInfo,
        )
        assertFalse(preview.messages.any { "A chime." in it.content || "A map." in it.content })
        val noBook = ChatPrompt(null, "", null, "", "", HistoryLength.Standard, "")
        assertEquals(null, noBook.preview(emptyList(), draft).worldInfo)
    }

    @Test
    fun editsPromptsInBothPngRepresentationsAndKeepsOmittedFields() {
        val metadata = "Fictional portrait metadata".encodeToByteArray()
        val png = pngWithCards("note" to metadata, "chara" to fixture, "ccv3" to v3Fixture)
        val card = CharacterCards.read(png)
        val custom = "Tell the story through {{char}}."
        val updated = CharacterCards.edit(png, card.details.copy(systemPrompt = custom, postHistory = null))
        val v2 = CharacterCards.read(fixture)
        val v3 = CharacterCards.read(v3Fixture)
        assertArrayEquals(
            pngWithCards(
                "note" to metadata,
                "chara" to CharacterCards.edit(fixture, v2.details.copy(systemPrompt = custom, postHistory = null)),
                "ccv3" to CharacterCards.edit(v3Fixture, v3.details.copy(systemPrompt = custom, postHistory = null)),
            ),
            updated,
        )
        val reopened = CharacterCards.read(updated)
        assertEquals(custom, reopened.systemPrompt)
        assertEquals(card.postHistory, reopened.postHistory)
        assertEquals(card.embeddedLore, reopened.embeddedLore)
    }

    @Test
    fun placesCharacterNotesAtTheirDepthForNewRepliesAndContinuations() {
        val details = CharacterDetails("Iona", "An archivist.", "")
        val note = CharacterNote("Keep the scene between {{user}} and {{char}} quiet.", 2, LoreRole.User)
        val card = CharacterCards.read(CharacterCards.create(details.copy(note = note)))
        assertEquals(note, card.details.note)
        assertFalse(card.hasUnsupportedFeatures)

        val opening = ChatTurn("assistant", "The archive is open.")
        val question = ChatTurn("user", "Can I see the atlas?")
        val answer = ChatTurn("assistant", "The atlas is on the table.")
        val history = listOf(opening, question, answer)
        val draft = ChatTurn("user", "I'll open the atlas.")
        val rendered = "Keep the scene between Mira and Iona quiet."
        val noteTurn = ChatTurn("user", rendered)
        val prompt = ChatPrompt(card, "Mira", null, "", "", HistoryLength.Standard, "")
        assertEquals(listOf(opening, question, noteTurn, answer, draft), prompt.preview(history, draft.content).messages.drop(1))

        val late = ChatPrompt(
            card.copy(note = note.copy(depth = 0, role = LoreRole.System)), "Mira", null, "", "", HistoryLength.Standard, "",
        )
        val lateNote = ChatTurn("system", rendered)
        val request = late.preview(history, draft.content).messages
        assertEquals(history + listOf(draft, lateNote, ChatTurn("user", "Respond to the latest user message.")), request.drop(1))
        assertEquals(request, late.preview(history + draft, "").messages)
        assertEquals(request, late.request(history + draft + answer, ChatGeneration.Regenerate))
        assertEquals(history + listOf(lateNote, nextReplyPrompt(true)), late.request(history).drop(1))
        assertEquals(
            listOf(opening, question, lateNote, answer, continueReplyPrompt(answer)),
            late.request(history, ChatGeneration.Continue).drop(1),
        )
    }

    @Test
    fun editsClearsAndPreservesTheCharacterNoteAcrossCardFormats() {
        val note = CharacterNote("Remember the blue lantern.", role = LoreRole.Assistant)
        val data = JSONObject(v3Fixture.decodeToString()).apply {
            getJSONObject("data").put("extensions", JSONObject()
                .put("fictional_setting", "preserve")
                .put("depth_prompt", JSONObject()
                    .put("prompt", note.content)
                    .put("role", 2)
                    .put("fictional_label", "preserve")))
        }.toString().encodeToByteArray()

        assertEquals(note, CharacterCards.read(data).note)
        val newNote = CharacterNote("Mention a moonlit map.", depth = 1, role = LoreRole.User)
        val v2 = CharacterCards.read(fixture)
        val v3 = CharacterCards.read(data)
        val png = pngWithCards("chara" to fixture, "ccv3" to data)
        assertSame(png, CharacterCards.edit(png, v3.details.copy(note = null)))
        val edited = CharacterCards.edit(png, v3.details.copy(note = newNote))
        val v3Edited = CharacterCards.edit(data, v3.details.copy(note = newNote))
        assertArrayEquals(
            pngWithCards("chara" to CharacterCards.edit(fixture, v2.details.copy(note = newNote)), "ccv3" to v3Edited),
            edited,
        )
        val backup = ByteArrayOutputStream().also {
            ChatBackups.write(it, ChatBackup(edited, listOf(ChatTurn("user", "Hello."))))
        }.toByteArray()
        val restored = ChatBackups.read(backup.inputStream())
        val restoredCard = CharacterCards.read(requireNotNull(restored.originalCard))
        assertEquals(newNote, restoredCard.note)
        val extensions = JSONObject(v3Edited.decodeToString()).getJSONObject("data").getJSONObject("extensions")
        assertEquals("preserve", extensions.getString("fictional_setting"))
        val noteJson = extensions.getJSONObject("depth_prompt")
        assertEquals("preserve", noteJson.getString("fictional_label"))
        assertEquals("user", noteJson.getString("role"))
        val cleared = CharacterCards.edit(edited, restoredCard.details.copy(note = newNote.copy(content = "")))
        assertEquals(null, CharacterCards.read(cleared).note)
    }

    @Test
    fun togglesAnEmbeddedEntryWithoutLosingItsRules() {
        val entry = JSONObject("""
            {"id":8,"keys":["gate"],"secondary_keys":["moon"],"selective":true,
             "content":"The gate opens at dusk.","comment":"Archive gate",
             "extensions":{"fixture_rule":"preserve"}}
        """.trimIndent())
        val json = withEmbeddedEntries(fixture, entry)
        val original = CharacterCards.read(json)
        val turn = listOf(ChatTurn("user", "The gate under the moon."))
        val detail = original.embeddedLore.single()
        assertEquals("Archive gate", detail.title)
        assertEquals(listOf("moon"), detail.secondaryKeywords)
        assertTrue(detail.enabled)
        assertTrue(chatContext(original, turn).any { detail.content in it.content })
        assertSame(json, CharacterCards.setEmbeddedLoreEnabled(json, detail.index, true))

        val disabledJson = CharacterCards.setEmbeddedLoreEnabled(json, detail.index, false)
        val disabled = CharacterCards.read(disabledJson)
        assertEquals(detail.copy(enabled = false), disabled.embeddedLore.single())
        assertTrue(disabled.lore.isEmpty())
        assertFalse(chatContext(disabled, turn).any { detail.content in it.content })
        assertTrue(CharacterCards.read(json).embeddedLore.single().enabled)
        val saved = JSONObject(disabledJson.decodeToString()).getJSONObject("data")
            .getJSONObject("character_book").getJSONArray("entries").getJSONObject(0)
        assertEquals("preserve", saved.getJSONObject("extensions").getString("fixture_rule"))
        assertEquals(original.lore, CharacterCards.read(CharacterCards.setEmbeddedLoreEnabled(disabledJson, 0, true)).lore)
    }

    @Test
    fun changesOnlyTheMatchingEntryInEachPngRepresentation() {
        val gate = JSONObject("""{"id":8,"keys":["gate"],"content":"The gate opens at dusk."}""")
        val other = JSONObject("""{"id":9,"keys":["gate"],"content":"The side gate stays shut."}""")
        val v2 = withEmbeddedEntries(fixture, other, gate)
        val v3 = withEmbeddedEntries(v3Fixture, gate, other)
        val note = "Synthetic image metadata".encodeToByteArray()
        val source = pngWithCards("note" to note, "chara" to v2, "ccv3" to v3)
        val updatedV3 = CharacterCards.setEmbeddedLoreEnabled(v3, 0, false)
        assertArrayEquals(
            pngWithCards("note" to note, "chara" to CharacterCards.setEmbeddedLoreEnabled(v2, 1, false), "ccv3" to updatedV3),
            CharacterCards.setEmbeddedLoreEnabled(source, 0, false),
        )
        val ambiguous = withEmbeddedEntries(fixture, gate, gate)
        assertArrayEquals(
            pngWithCards("chara" to ambiguous, "ccv3" to updatedV3),
            CharacterCards.setEmbeddedLoreEnabled(pngWithCards("chara" to ambiguous, "ccv3" to v3), 0, false),
        )
        val badV3 = pngWithCards("ccv3" to v2, "chara" to v2)
        assertArrayEquals(
            pngWithCards("ccv3" to v2, "chara" to CharacterCards.setEmbeddedLoreEnabled(v2, 1, false)),
            CharacterCards.setEmbeddedLoreEnabled(badV3, 1, false),
        )
    }

    @Test
    fun replacingAnImportedSpeakerFilterKeepsTheOriginalRuleInTheCard() {
        val entry = JSONObject("""{
            "keys":[],"constant":true,"content":"The fictional beacon is green.",
            "extensions":{"characterFilter":{"names":["Fictional filename"]}}
        }""")
        val bytes = withEmbeddedEntries(fixture, entry)
        val original = CharacterCards.read(bytes)
        val imported = original.embeddedLore.single()
        assertTrue(imported.skipped)
        assertEquals(LoreSpeakerMode.Imported, imported.rules.speakerFilter.mode)
        val filter = LoreSpeakerFilter(LoreSpeakerMode.Only, listOf(original.name))
        val updated = CharacterCards.applyLoreEdit(bytes, EmbeddedLoreEdit.Update(0, imported.editableDetails().copy(
            rules = imported.rules.copy(speakerFilter = filter),
        )))
        val card = CharacterCards.read(updated)
        assertEquals(filter, card.embeddedLore.single().rules.speakerFilter)
        assertFalse(card.embeddedLore.single().skipped)
        val extension = JSONObject(updated.decodeToString()).getJSONObject("data").getJSONObject("character_book")
            .getJSONArray("entries").getJSONObject(0).getJSONObject("extensions")
        assertEquals("Fictional filename", extension.getJSONObject("characterFilter").getJSONArray("names").getString(0))
        val turns = listOf(ChatTurn("user", "Check the coast."))
        assertTrue(chatContext(card, turns).any { it.content.contains("fictional beacon") })
        assertFalse(chatContext(card.copy(name = "Visitor", chatName = "Visitor"), turns).any { it.content.contains("fictional beacon") })
    }

    @Test
    fun togglesSeveralEmbeddedEntriesAsOneEdit() {
        val original = CharacterCards.create("Fictional keeper", "Keeps the fictional lanterns lit.", "Hello.")
        val card = JSONObject(original.decodeToString())
        card.getJSONObject("data").put("character_book", JSONObject(
            """{"entries":[
              {"id":1,"keys":["gate"],"content":"The fictional gate is open.","extensions":{"futureRule":"keep"}},
              {"id":2,"keys":["lamp"],"content":"The fictional lamp glows."},
              {"id":3,"keys":["map"],"content":"A fictional map is on the table."}
            ]}""",
        ))
        val bytes = card.toString().encodeToByteArray()
        val paused = CharacterCards.applyLoreEdit(bytes, EmbeddedLoreEdit.SetEntriesEnabled(setOf(0, 1), false))
        assertEquals(listOf(false, false, true), CharacterCards.read(paused).embeddedLore.map { it.enabled })
        val entry = JSONObject(paused.decodeToString()).getJSONObject("data")
            .getJSONObject("character_book").getJSONArray("entries").getJSONObject(0)
        assertEquals("keep", entry.getJSONObject("extensions").getString("futureRule"))
        val restored = CharacterCards.applyLoreEdit(paused, EmbeddedLoreEdit.SetEntriesEnabled(setOf(0, 1), true))
        assertEquals(listOf(true, true, true), CharacterCards.read(restored).embeddedLore.map { it.enabled })
    }

    @Test
    fun editsEmbeddedLoreInDualCardsAndUsesTheNewTriggerAfterBackupRestore() {
        val gate = JSONObject("""
            {"id":8,"keys":["gate"],"secondary_keys":["moon"],"selective":true,
             "content":"The gate opens at dusk.","name":"Gate note","comment":"Gate memo","insertion_order":17,
             "extensions":{"scan_depth":2,"selectiveLogic":0,"position":18,"fixture_rule":"preserve"}}
        """.trimIndent())
        val other = JSONObject("""{"id":9,"keys":["harbor"],"content":"The harbor is quiet."}""")
        val v2 = withEmbeddedEntries(fixture, other, gate)
        val v3 = withEmbeddedEntries(v3Fixture, gate, other)
        val note = "Synthetic image metadata".encodeToByteArray()
        val source = pngWithCards("note" to note, "chara" to v2, "ccv3" to v3)
        val original = CharacterCards.read(source)
        val before = original.embeddedLore.first().editableDetails()
        assertEquals(null, before.rules.position)
        assertEquals(WorldInfoMatching(scanDepth = 2, secondaryKeywords = listOf("moon")), before.rules.matching)
        val matching = WorldInfoMatching(
            caseSensitive = true, wholeWords = true, scanDepth = 1,
            secondaryKeywords = listOf("moon", "lantern"), secondaryRule = LoreSecondaryRule.All,
        )
        val edit = before.copy(
            title = "Archive pier", keywords = listOf("Pier"), content = "The lantern is kept at the pier.",
            rules = before.rules.copy(matching = matching),
        )
        val edited = CharacterCards.editEmbeddedLore(source, 0, edit)
        val editedV2 = CharacterCards.editEmbeddedLore(v2, 1, edit)
        val editedV3 = CharacterCards.editEmbeddedLore(v3, 0, edit)
        assertArrayEquals(pngWithCards("note" to note, "chara" to editedV2, "ccv3" to editedV3), edited)
        assertSame(edited, CharacterCards.editEmbeddedLore(edited, 0, edit))
        val stored = JSONObject(editedV3.decodeToString()).getJSONObject("data")
            .getJSONObject("character_book").getJSONArray("entries").getJSONObject(0)
        assertEquals(edit.title, stored.getString("name"))
        assertEquals(edit.title, stored.getString("comment"))
        assertEquals(17, stored.getInt("insertion_order"))
        val extensions = stored.getJSONObject("extensions")
        assertEquals("preserve", extensions.getString("fixture_rule"))
        assertEquals(18, extensions.getInt("position"))
        assertEquals(1, extensions.getInt("scan_depth"))
        assertTrue(extensions.getBoolean("match_whole_words"))
        assertTrue(extensions.getBoolean("case_sensitive"))
        assertEquals(3, extensions.getInt("selectiveLogic"))

        val backedUp = java.io.ByteArrayOutputStream().also {
            ChatBackups.write(it, ChatBackup(edited, listOf(ChatTurn("user", "Bring a lantern to Pier under the moon."))))
        }.toByteArray()
        val restored = ChatBackups.read(backedUp.inputStream())
        assertArrayEquals(edited, restored.originalCard)
        val card = CharacterCards.read(requireNotNull(restored.originalCard))
        assertEquals(edit, card.embeddedLore.first().editableDetails())
        assertEquals(original.embeddedLore.last(), card.embeddedLore.last())
        assertTrue(chatContext(card, restored.turns).any { edit.content in it.content })
        for (text in listOf("Bring a lantern to pier under the moon.", "Bring a lantern to Piercing under the moon.", "Look for Pier by moon.")) {
            assertFalse(chatContext(card, listOf(ChatTurn("user", text))).any { edit.content in it.content })
        }
        val olderMatch = restored.turns + ChatTurn("user", "Now where are we?")
        assertFalse(chatContext(card, olderMatch).any { edit.content in it.content })
        val reset = edit.copy(rules = edit.rules.copy(matching = WorldInfoMatching()))
        val resetCard = CharacterCards.read(CharacterCards.editEmbeddedLore(edited, 0, reset))
        assertEquals(reset, resetCard.embeddedLore.first().editableDetails())
        assertTrue(chatContext(resetCard, olderMatch).any { edit.content in it.content })
        assertEquals(before, CharacterCards.read(source).embeddedLore.first().editableDetails())
    }

    @Test
    fun readsAndEditsExampleNoteAndOutletPositionsInCharacterBooks() {
        val source = """
            {"spec":"chara_card_v3","spec_version":"3.0","data":{"name":"Mira","system_prompt":"Use {{outlet::map}}.",
              "mes_example":"Card example.","character_book":{"entries":[
              {"keys":[],"constant":true,"content":"Note prefix.","position":"after_char","extensions":{"position":2}},
              {"keys":[],"constant":true,"content":"Note suffix.","position":"after_char","extensions":{"position":3}},
              {"keys":[],"constant":true,"content":"Sample prefix.","position":"after_char","extensions":{"position":5}},
              {"keys":[],"constant":true,"content":"Sample suffix.","position":"after_char","extensions":{"position":6}},
              {"keys":[],"constant":true,"content":"The fictional map.","position":"after_char","extensions":{"position":7,"outlet_name":"map"}}
            ]}}}
        """.trimIndent().encodeToByteArray()
        val card = CharacterCards.read(source)
        assertFalse(card.hasUnsupportedFeatures)
        assertEquals(
            listOf(LorePosition.BeforeAuthorNote, LorePosition.AfterAuthorNote, LorePosition.BeforeExamples,
                LorePosition.AfterExamples, LorePosition.Outlet("map")),
            card.embeddedLore.map { it.rules.position },
        )
        val history = listOf(ChatTurn("user", "Where is the gate?"))
        val context = chatContext(
            card, history, authorNote = AuthorNote("This is a note.", position = AuthorNotePosition.AfterScenario),
        ).first().content
        assertTrue(context.startsWith("Use The fictional map.."))
        assertTrue(context.contains("Example dialogue:\nSample prefix.\nCard example.\nSample suffix."))
        assertTrue(context.contains("Note prefix.\nThis is a note.\nNote suffix."))

        val entry = card.embeddedLore.last().editableDetails()
        val updated = entry.copy(rules = entry.rules.copy(position = LorePosition.Outlet("atlas")))
        val edited = CharacterCards.editEmbeddedLore(source, 4, updated)
        assertEquals(updated, CharacterCards.read(edited).embeddedLore.last().editableDetails())
        val entryJson = JSONObject(edited.decodeToString()).getJSONObject("data").getJSONObject("character_book")
            .getJSONArray("entries").getJSONObject(4).getJSONObject("extensions")
        assertEquals(7, entryJson.getInt("position"))
        assertEquals("atlas", entryJson.getString("outlet_name"))

        val invalid = source.decodeToString().replace("\"outlet_name\":\"map\"", "\"outlet_name\":\"\"")
        val invalidCard = CharacterCards.fromJson(invalid)
        assertTrue(invalidCard.hasUnsupportedFeatures)
        assertTrue(invalidCard.embeddedLore.last().skipped)
        assertFalse(chatContext(invalidCard, history).first().content.contains("fictional map"))
        assertThrows(IllegalArgumentException::class.java) {
            CharacterCards.editEmbeddedLore(source, 4, entry.copy(rules = entry.rules.copy(position = LorePosition.Outlet("{map}"))))
        }
    }

    @Test
    fun authorsAdvancedEmbeddedRulesAndBookSettingsAcrossCardFormats() {
        val v2 = CharacterCards.create("Iona", "A fictional archivist.", "")
        val v3 = JSONObject(v2.decodeToString()).put("spec", "chara_card_v3").put("spec_version", "3.0")
            .toString().encodeToByteArray()
        val note = "Fictional portrait metadata".encodeToByteArray()
        val png = pngWithCards("note" to note, "chara" to v2, "ccv3" to v3)
        val bell = WorldInfoEntryDetails(
            "Bell", listOf("bell"), "A brass lantern guides visitors.", true, false,
            WorldInfoEntryRules(
                position = LorePosition.InChat(1, LoreRole.Assistant),
                matchSources = setOf(LoreSource.Persona),
                generationTriggers = setOf(ChatGeneration.Regenerate.loreTrigger),
            ),
        )
        val stairs = WorldInfoEntryDetails(
            "Stairs", listOf("brass lantern"), "The tower stairs are clear.", true, false,
            WorldInfoEntryRules(preventRecursion = true),
        )
        val door = WorldInfoEntryDetails("Door", listOf("tower stairs"), "The painted door opens.", true, false)
        val direct = stairs.copy(title = "Direct only", content = "The tower window is open.",
            rules = WorldInfoEntryRules(excludeRecursion = true))
        val settings = EmbeddedLoreEdit.SetBookSettings(WorldInfoSettings(2, recursive = true))
        val changes = listOf(settings) + listOf(bell, stairs, door, direct).map { EmbeddedLoreEdit.Add(it) }
        fun applyChanges(source: ByteArray) = changes.fold(source, CharacterCards::applyLoreEdit)
        val edited = applyChanges(png)
        assertArrayEquals(pngWithCards("note" to note, "chara" to applyChanges(v2), "ccv3" to applyChanges(v3)), edited)
        assertSame(edited, CharacterCards.applyLoreEdit(edited, settings))
        assertThrows(IllegalArgumentException::class.java) {
            CharacterCards.applyLoreEdit(edited, EmbeddedLoreEdit.SetBookSettings(WorldInfoSettings(-1, true)))
        }

        val history = listOf(ChatTurn("assistant", "The bell is quiet."), ChatTurn("user", "May I enter?"))
        val zip = ByteArrayOutputStream().also { ChatBackups.write(it, ChatBackup(edited, history)) }
        val restored = ChatBackups.read(zip.toByteArray().inputStream())
        assertArrayEquals(edited, restored.originalCard)
        val card = CharacterCards.read(requireNotNull(restored.originalCard))
        assertEquals(2, card.scanDepth)
        assertTrue(card.recursiveLore)
        assertEquals(listOf(bell, stairs, door, direct), card.embeddedLore.map { it.editableDetails() })
        val included = mutableListOf<IncludedLore>()
        val request = chatContext(card, history, generation = ChatGeneration.Regenerate, onLoreIncluded = included::add)
        assertEquals(listOf(history[0], ChatTurn("assistant", bell.content), history[1]), request.drop(1))
        assertEquals(setOf("Bell", "Stairs"), included.map { it.title }.toSet())
        assertTrue(request[0].content.contains(stairs.content))
        assertFalse(chatContext(card, history).any { bell.content in it.content })
        assertTrue(chatContext(card, history.takeLast(1), userPersona = "I carry a bell.",
            generation = ChatGeneration.Regenerate).any { bell.content in it.content })
        assertFalse(chatContext(card, history.takeLast(1), generation = ChatGeneration.Regenerate)
            .any { bell.content in it.content })

        val revised = bell.copy(rules = WorldInfoEntryRules(position = LorePosition.AfterCharacter))
        val revisedBytes = CharacterCards.editEmbeddedLore(edited, 0, revised)
        val nonrecursive = CharacterCards.read(CharacterCards.applyLoreEdit(
            revisedBytes, EmbeddedLoreEdit.SetBookSettings(WorldInfoSettings(2, recursive = false)),
        ))
        assertEquals(revised, nonrecursive.embeddedLore.first().editableDetails())
        val ordinary = chatContext(nonrecursive, history)
        assertTrue(bell.content in ordinary.first().content)
        assertFalse(stairs.content in ordinary.first().content)
    }

    @Test
    fun createsTheFirstEmbeddedEntryAndRemovesItAfterRestoringTheCard() {
        val source = CharacterCards.create("Iona", "A fictional archivist.", "")
        val details = WorldInfoEntryDetails("Lantern", listOf("lantern"), "A lantern hangs by the door.", true, false)
        val added = CharacterCards.addEmbeddedLore(source, details)
        val original = CharacterCards.read(source)
        val card = CharacterCards.read(added)
        assertTrue(original.embeddedLore.isEmpty())
        assertTrue(original.canAddEmbeddedLore)
        assertEquals(details, card.embeddedLore.single().editableDetails())

        val history = listOf(ChatTurn("user", "Where is the lantern?"))
        val backup = ByteArrayOutputStream().also { ChatBackups.write(it, ChatBackup(added, history)) }.toByteArray()
        val restored = ChatBackups.read(backup.inputStream())
        assertArrayEquals(added, restored.originalCard)
        val restoredCard = CharacterCards.read(requireNotNull(restored.originalCard))
        assertTrue(chatContext(restoredCard, history).any { details.content in it.content })
        assertFalse(chatContext(restoredCard, listOf(ChatTurn("user", "Is it noon?"))).any { details.content in it.content })
        val removed = CharacterCards.read(CharacterCards.removeEmbeddedLore(requireNotNull(restored.originalCard), 0))
        assertTrue(removed.embeddedLore.isEmpty())
        assertTrue(removed.canAddEmbeddedLore)
        assertFalse(chatContext(removed, history).any { details.content in it.content })
        assertThrows(IllegalArgumentException::class.java) {
            CharacterCards.addEmbeddedLore(source, details.copy(keywords = emptyList()))
        }
    }

    @Test
    fun keepsBothPngRepresentationsInSyncWithoutDeletingAnIdenticalEntry() {
        val details = WorldInfoEntryDetails("Lantern", listOf("lantern"), "A lantern hangs by the door.", true, false)
        val existing = JSONObject().put("keys", JSONArray(details.keywords)).put("content", details.content)
        val v2 = withEmbeddedEntries(fixture, existing)
        val v3 = withEmbeddedEntries(v3Fixture, existing).let { bytes ->
            val root = JSONObject(bytes.decodeToString())
            root.getJSONObject("data").put("name", CharacterCards.read(v2).name)
            root.toString().encodeToByteArray()
        }
        val note = "Synthetic image metadata".encodeToByteArray()
        val source = pngWithCards("note" to note, "chara" to v2, "ccv3" to v3)
        val one = CharacterCards.addEmbeddedLore(v2, details)
        val two = CharacterCards.addEmbeddedLore(v3, details)
        val added = CharacterCards.addEmbeddedLore(source, details)
        assertArrayEquals(pngWithCards("note" to note, "chara" to one, "ccv3" to two), added)
        assertEquals(details, CharacterCards.read(added).embeddedLore.last().editableDetails())
        val addedEntry = JSONObject(two.decodeToString()).getJSONObject("data")
            .getJSONObject("character_book").getJSONArray("entries").getJSONObject(1)
        assertFalse(addedEntry.getBoolean("use_regex"))
        val removed = CharacterCards.removeEmbeddedLore(added, 1)
        assertArrayEquals(
            pngWithCards(
                "note" to note,
                "chara" to CharacterCards.removeEmbeddedLore(one, 1),
                "ccv3" to CharacterCards.removeEmbeddedLore(two, 1),
            ),
            removed,
        )
        assertEquals(CharacterCards.read(source).embeddedLore, CharacterCards.read(removed).embeddedLore)
    }

    @Test
    fun observesTheRawEmbeddedEntryLimitAndCanAddAgainAfterRemoval() {
        val entry = JSONObject("""{"keys":["gate"],"content":"A fictional gate."}""")
        val source = withEmbeddedEntries(fixture, *Array(128) { entry })
        val details = WorldInfoEntryDetails("Map", listOf("map"), "The map is folded.", true, false)
        assertFalse(CharacterCards.read(source).canAddEmbeddedLore)
        assertThrows(IllegalArgumentException::class.java) { CharacterCards.addEmbeddedLore(source, details) }
        val removed = CharacterCards.removeEmbeddedLore(source, 0)
        assertTrue(CharacterCards.read(removed).canAddEmbeddedLore)
        val added = CharacterCards.read(CharacterCards.addEmbeddedLore(removed, details))
        assertFalse(added.canAddEmbeddedLore)
        assertEquals(details, added.embeddedLore.last().editableDetails())
    }

    @Test
    fun createsV2CardWithOptionalOpeningAndPreservesDescription() {
        val description = "守着一座虚构档案馆。\nKeeps \"the map\" folded."
        val bytes = CharacterCards.create(" Iona\nVale ", description, " ")
        val card = CharacterCards.read(bytes)
        assertEquals("Iona Vale", card.name)
        assertEquals(description, card.description)
        assertTrue(card.greetings.isEmpty())
        assertFalse(card.hasUnsupportedFeatures)
        val root = JSONObject(bytes.decodeToString())
        assertEquals("chara_card_v2", root.getString("spec"))
        assertEquals("2.0", root.getString("spec_version"))
        val data = root.getJSONObject("data")
        assertEquals("", data.getString("first_mes"))
        assertEquals(0, data.getJSONArray("alternate_greetings").length())
        assertEquals(0, data.getJSONObject("extensions").length())
        assertThrows(IllegalArgumentException::class.java) { CharacterCards.create(" ", description, "") }
        assertThrows(IllegalArgumentException::class.java) { CharacterCards.create("Iona", " ", "") }
        assertThrows(IllegalArgumentException::class.java) {
            CharacterCards.create("Iona", description, "a".repeat(CharacterCards.MAX_TEXT_LENGTH + 1))
        }
    }

    @Test
    fun createsAndUpdatesRoleSettingsUsedInChatContext() {
        val details = CharacterDetails(
            name = "Map keeper",
            description = "Keeps a fictional archive.",
            opening = "Welcome.",
            personality = "Curious",
            scenario = "A bridge is closed.",
            examples = "<START>\n{{user}}: Can we cross?\n{{char}}: Follow the blue lanterns.",
        )
        val source = CharacterCards.create(details)
        val card = CharacterCards.read(source)
        assertEquals(details, card.details)
        val system = chatContext(card, emptyList(), "Mira").first().content
        assertTrue(system.contains("Personality: Curious"))
        assertTrue(system.contains("Scenario: A bridge is closed."))
        assertTrue(system.contains("Mira: Can we cross?\nMap keeper: Follow the blue lanterns."))

        val updated = CharacterCards.read(CharacterCards.edit(source, details.copy(personality = "", scenario = "The bridge is open.")))
        val nextSystem = chatContext(updated, emptyList(), "Mira").first().content
        assertEquals("", updated.personality)
        assertEquals(details.examples, updated.examples)
        assertTrue(nextSystem.contains("Scenario: The bridge is open."))
        assertFalse(nextSystem.contains("Personality:"))
        assertThrows(IllegalArgumentException::class.java) {
            CharacterCards.edit(source, details.copy(examples = "x".repeat(CharacterCards.MAX_TEXT_LENGTH + 1)))
        }
    }

    @Test
    fun editsJsonWithoutDiscardingAlternateOpeningsOrUnknownFields() {
        val root = JSONObject(v3Fixture.decodeToString())
        val data = root.getJSONObject("data")
        data.put("extensions", JSONObject().put("example.test", JSONObject().put("revision", 17)))
        data.put("first_mes", "")
        root.put("name", data.getString("name"))
        val source = root.toString().encodeToByteArray()
        val card = CharacterCards.read(source)
        assertEquals("", card.opening)
        assertTrue(card.greetings.isNotEmpty())
        assertArrayEquals(source, CharacterCards.edit(source, card.details))

        val details = card.details.copy(name = "The Archivist", description = "", opening = "Welcome back, {{user}}.")
        val edited = CharacterCards.edit(source, details)
        assertEquals(details, CharacterCards.read(edited).details)
        val editedRoot = JSONObject(edited.decodeToString())
        assertEquals(details.name, editedRoot.getString("name"))
        val editedData = editedRoot.getJSONObject("data")
        for (key in listOf("nickname", "extensions", "character_book", "alternate_greetings")) {
            assertEquals(data.get(key).toString(), editedData.get(key).toString())
        }
    }

    @Test
    fun createsAndEditsTagsInJsonAndBothPngRepresentations() {
        val tags = listOf("Moon maps", "深夜")
        assertEquals(tags, CharacterCards.parseTags(" Moon maps \r\n\r\nmoon MAPS\n 深夜 "))
        val details = CharacterDetails("The Archivist", "Keeps maps by moonlight.", "", tags = tags)
        assertEquals(tags, CharacterCards.read(CharacterCards.create(details)).tags)

        val root = JSONObject(v3Fixture.decodeToString())
        val originalTags = JSONArray(listOf(" Early tag ", "early TAG", "A second tag"))
        root.put("tags", originalTags)
        root.getJSONObject("data").put("tags", originalTags)
        val v3 = root.toString().encodeToByteArray()
        val source = CharacterCards.read(v3)
        assertEquals(listOf("Early tag", "A second tag"), source.tags)
        val omitted = CharacterCards.edit(v3, source.details.copy(name = "Cartographer", tags = null))
        val unchanged = CharacterCards.edit(v3, source.details.copy(name = "Cartographer"))
        assertArrayEquals(omitted, unchanged)
        assertEquals(
            originalTags.toString(),
            JSONObject(unchanged.decodeToString()).getJSONObject("data").getJSONArray("tags").toString(),
        )

        val asset = "chara-ext-asset_:fixture.txt" to "Fictional map".encodeToByteArray()
        val png = pngWithCards("chara" to fixture, "ccv3" to v3, asset)
        val edited = CharacterCards.edit(png, source.details.copy(tags = tags))
        val v2Edited = CharacterCards.edit(fixture, CharacterCards.read(fixture).details.copy(tags = tags))
        val v3Edited = CharacterCards.edit(v3, source.details.copy(tags = tags))
        val update = JSONObject(v3Edited.decodeToString())
        assertEquals(JSONArray(tags).toString(), update.getJSONArray("tags").toString())
        assertEquals(tags, CharacterCards.read(edited).tags)
        assertArrayEquals(pngWithCards("chara" to v2Edited, "ccv3" to v3Edited, asset), edited)
        assertEquals(emptyList<String>(), CharacterCards.read(
            CharacterCards.edit(edited, CharacterCards.read(edited).details.copy(tags = emptyList())),
        ).tags)
    }

    @Test
    fun editsBothPngCardVersionsWhileKeepingOtherChunks() {
        val note = "A fictional illustration".encodeToByteArray()
        val details = CharacterDetails("The Archivist", "Keeps maps by moonlight.", "The archive is open.", scenario = "The moon is rising.")
        val source = pngWithCards("note" to note, "chara" to fixture, "CCV3" to v3Fixture)
        val updated = CharacterCards.edit(source, details)
        val preferredCard = CharacterCards.read(updated)
        assertEquals(details.name, preferredCard.name)
        assertEquals(details.description, preferredCard.description)
        assertEquals(details.opening, preferredCard.opening)
        assertEquals(details.scenario, preferredCard.scenario)
        assertEquals(CharacterCards.read(v3Fixture).examples, preferredCard.examples)
        assertArrayEquals(
            pngWithCards("note" to note, "chara" to CharacterCards.edit(fixture, details), "CCV3" to CharacterCards.edit(v3Fixture, details)),
            updated,
        )

        val invalidV3 = "Invalid metadata.".encodeToByteArray()
        val fallback = CharacterCards.edit(pngWithCards("ccv3" to invalidV3, "chara" to fixture), details)
        val fallbackCard = CharacterCards.read(fallback)
        assertEquals(details.scenario, fallbackCard.scenario)
        assertEquals(CharacterCards.read(fixture).personality, fallbackCard.personality)
        assertEquals(CharacterCards.read(fixture).examples, fallbackCard.examples)
        assertTrue(fallbackCard.hasUnsupportedFeatures)
        assertArrayEquals(pngWithCards("ccv3" to invalidV3, "chara" to CharacterCards.edit(fixture, details)), fallback)
    }

    @Test
    fun changesSelectableOpeningsInBothPngRepresentationsWithoutDroppingOtherEntries() {
        val root = JSONObject(v3Fixture.decodeToString())
        val data = root.getJSONObject("data")
        val tooLong = "x".repeat(CharacterCards.MAX_TEXT_LENGTH + 1)
        val unsupportedEntry = JSONObject().put("fixture", true)
        data.put("alternate_greetings", JSONArray(listOf("A spare chart awaits.", tooLong, unsupportedEntry)))
        val source = root.toString().encodeToByteArray()
        val alternatives = listOf("The tower is open.", "A map waits upstairs.")
        val details = CharacterCards.read(source).details
        val png = pngWithCards("note" to "A fictional image".encodeToByteArray(), "chara" to fixture, "ccv3" to source)
        assertEquals(listOf("A spare chart awaits."), CharacterCards.read(png).alternateGreetings)

        val edited = CharacterCards.edit(png, details, alternatives)
        val editedCard = CharacterCards.read(edited)
        assertEquals(details, editedCard.details)
        assertEquals(alternatives, editedCard.alternateGreetings)
        assertEquals(listOf(details.opening) + alternatives, editedCard.greetings.take(3))
        val standalone = CharacterCards.edit(source, details, alternatives)
        val editedData = JSONObject(standalone.decodeToString()).getJSONObject("data")
        val editedArray = editedData.getJSONArray("alternate_greetings")
        assertEquals(JSONArray(alternatives + listOf(tooLong, unsupportedEntry)).toString(), editedArray.toString())
        assertEquals(data.getJSONArray("group_only_greetings").toString(), editedData.getJSONArray("group_only_greetings").toString())
        assertArrayEquals(
            pngWithCards(
                "note" to "A fictional image".encodeToByteArray(),
                "chara" to CharacterCards.edit(fixture, CharacterCards.read(fixture).details, alternatives),
                "ccv3" to standalone,
            ),
            edited,
        )

        val removed = CharacterCards.read(CharacterCards.edit(edited, details, emptyList()))
        assertTrue(removed.alternateGreetings.isEmpty())
        assertEquals(details.opening, removed.greetings.first())
    }

    @Test
    fun usesTheRoleplayNameInCardMacrosWhilePreservingMessageText() {
        val card = CharacterCards.read(v3Fixture).copy(examples = "{{user}} greets {{char}}.")
        val turns = listOf(ChatTurn("assistant", "Welcome, User."), ChatTurn("user", "Hello."))
        val context = chatContext(card, turns, "Mira 月")
        assertTrue(context.first().content.contains("User name: Mira 月"))
        assertTrue(context.first().content.contains("Mira 月 greets Arden."))
        assertEquals(turns, context.drop(1))
        assertEquals(listOf(ChatTurn("system", "User name: Mira 月")) + turns, chatContext(null, turns, "Mira 月"))
        assertEquals("Welcome, User.", addNames("Welcome, {{user}}.", card.chatName))
    }

    @Test
    fun expandsCardFieldsAndLegacyNamesInOpeningsAndRecursiveLore() {
        val card = CharacterCards.read(v3Fixture).copy(
            description = "<CHAR> watches {{scenario}}.",
            personality = "Patient with <USER>.",
            scenario = "North gate",
            systemPrompt = "{{ original }}\nStart in {{ scenario }}.",
            postHistory = "Keep this player role: {{persona}}.",
            examples = "{{user}} and {{charIfNotGroup}} enter {{scenario}}.",
            recursiveLore = true,
            lore = listOf(
                LoreEntry(
                    listOf("{{scenario}}"), emptyList(), "{{description}}",
                    false, false, 0, LorePosition.BeforeCharacter,
                ),
                LoreEntry(
                    listOf("Arden watches"), emptyList(), "A signal for {{persona}}.",
                    false, false, 1, LorePosition.InChat(0, LoreRole.System),
                ),
            ),
        )
        val persona = "{{user}} carries a lens"
        val opening = "At {{ scenario }}, <USER> meets {{charIfNotGroup}}. {{persona}}."
        assertEquals(
            "At North gate, Mira meets Arden. Mira carries a lens.",
            card.renderOpening(opening, "Mira", persona),
        )
        assertEquals("User and Arden", card.renderOpening("<USER> and <GROUP>"))
        assertEquals("Unknown {{roll:2d6}}", card.renderOpening("Unknown {{roll:2d6}}"))

        val draft = "North gate. Keep {{description}} in this sentence."
        val memory = "A literal {{scenario}} appears in the note."
        val history = listOf(ChatTurn("assistant", "Wait for <USER>."))
        val prompt = ChatPrompt(card, "Mira", null, memory, persona, HistoryLength.Standard, "")
        val preview = prompt.preview(history, draft).messages
        assertEquals(prompt.request(history + ChatTurn("user", draft)), preview)
        val system = preview.first().content
        assertTrue(system.startsWith("Roleplay as Arden."))
        assertTrue("Start in North gate." in system)
        assertTrue("Arden watches North gate." in system)
        assertTrue("Personality: Patient with Mira." in system)
        assertTrue("Example dialogue:\nMira and Arden enter North gate." in system)
        assertFalse("Keep this player role: Mira carries a lens." in system)
        assertTrue(memory in system)
        assertEquals(ChatTurn("assistant", "Wait for <USER>."), preview[1])
        assertEquals(ChatTurn("user", draft), preview[2])
        assertEquals(ChatTurn("system", "A signal for Mira carries a lens."), preview[3])
        assertEquals(ChatTurn("user", "Character reply instructions\nKeep this player role: Mira carries a lens."), preview[4])
    }

    @Test
    fun boundsRepeatedAndCircularFieldReferences() {
        val card = CharacterCards.read(v3Fixture)
        val circular = card.copy(description = "{{scenario}}", scenario = "{{description}}")
        assertEquals("{{description}}", circular.renderOpening("{{description}}"))
        val empty = card.copy(
            description = "{{personality}}".repeat(100),
            personality = "{{scenario}}".repeat(100),
            scenario = "{{persona}}".repeat(100),
        )
        assertEquals("", empty.renderOpening("{{description}}"))
        val long = card.copy(scenario = "a".repeat(12_000))
        assertEquals(24_000, long.renderOpening("{{scenario}}".repeat(8)).length)
    }

    @Test
    fun readsTagsFromBothCardFormatsAndPreservesTheirStoredValues() {
        val tags = JSONArray(listOf("  Mystery  ", "mystery", "森林", "", 42))
        val v2 = JSONObject(fixture.decodeToString()).apply {
            getJSONObject("data").put("tags", tags)
        }.toString().encodeToByteArray()
        val v3 = JSONObject(v3Fixture.decodeToString()).apply {
            getJSONObject("data").put("tags", tags)
        }.toString().encodeToByteArray()

        assertEquals(listOf("Mystery", "森林"), CharacterCards.read(v2).tags)
        val png = pngWithCards("ccv3" to v3)
        assertEquals(listOf("Mystery", "森林"), CharacterCards.read(png).tags)
        val edited = CharacterCards.edit(v2, CharacterCards.read(v2).details.copy(name = "Map keeper"))
        assertEquals(tags.toString(), JSONObject(edited.decodeToString()).getJSONObject("data").getJSONArray("tags").toString())
    }

    @Test
    fun parsesCreatorNotesForDisplayWithoutChangingChatContext() {
        val legacyNotes = "The red map is a fictional prop."
        val localizedNotes = JSONObject().put("EN", "Read the blue chart.").put("zh", "请看虚构地图。")
            .put("fr", " ").put("de", 27)
        val sourceV2 = JSONObject(fixture.decodeToString()).apply {
            getJSONObject("data").put("creator", "Fictional Archivist").put("character_version", "2.1")
                .put("creator_notes", legacyNotes)
        }.toString().encodeToByteArray()
        val v2 = CharacterCards.read(sourceV2)
        assertEquals("Fictional Archivist", v2.creator)
        assertEquals("2.1", v2.characterVersion)
        assertEquals(legacyNotes, v2.creatorNotesFor("zh"))
        assertEquals(chatContext(CharacterCards.read(fixture), emptyList()), chatContext(v2, emptyList()))

        val sourceV3 = JSONObject(v3Fixture.decodeToString())
        sourceV3.getJSONObject("data")
            .put("creator_notes", legacyNotes).put("creator_notes_multilingual", localizedNotes)
        val v3 = CharacterCards.read(pngWithCards("ccv3" to sourceV3.toString().encodeToByteArray()))
        assertEquals("请看虚构地图。", v3.creatorNotesFor("zh"))
        assertEquals("Read the blue chart.", v3.creatorNotesFor("fr"))
        assertEquals(setOf("en", "zh"), v3.localizedCreatorNotes.keys)
        assertEquals(chatContext(CharacterCards.read(v3Fixture), emptyList()), chatContext(v3, emptyList()))

        localizedNotes.remove("EN")
        assertEquals(legacyNotes, CharacterCards.read(sourceV3.toString().encodeToByteArray()).creatorNotesFor("de"))
    }

    @Test
    fun recentCharactersKeepTheNewestCopyAndDifferentCardsWithTheSameName() = runBlocking {
        val variant = JSONObject(fixture.decodeToString()).apply {
            getJSONObject("data").put("description", "A fictional keeper from a different archive.")
        }.toString().encodeToByteArray()
        val cards = linkedMapOf(
            "recent" to fixture,
            "free chat" to null,
            "damaged" to "Invalid fixture".encodeToByteArray(),
            "variant" to variant,
            "older copy" to fixture.copyOf(),
        )
        val listed = recentCharacters(cards.keys.toList(), cards::get)
        assertEquals(listOf("recent" to "Iona", "variant" to "Iona"), listed.map { it.source to it.name })
        assertEquals(2, listed.map { it.id }.toSet().size)
        assertEquals(listOf(listOf("recent", "older copy"), listOf("variant")), listed.map { it.sources })
    }

    @Test
    fun v2MetadataSurvivesBothSupportedContainers() {
        val card = CharacterCards.read(fixture)
        assertEquals(card, CharacterCards.read(pngWithCards("chara" to fixture)))
        assertEquals("Iona", card.name)
        assertEquals(2, card.greetings.size)
        assertEquals("Welcome, User. Which map are you looking for?", addNames(card.greetings.first(), card.name))
        assertThrows(IllegalArgumentException::class.java) {
            CharacterCards.read(pngWithCards("chara" to fixture).also { it[30] = (it[30].toInt() xor 1).toByte() })
        }
    }

    @Test
    fun v3UsesNicknameInPromptsAndOffersOnlySoloOpenings() {
        val card = CharacterCards.read(v3Fixture)
        assertEquals(card, CharacterCards.read(pngWithCards("CCV3" to v3Fixture)))
        assertEquals("Arden Vale", card.name)
        assertEquals("Arden", card.chatName)
        assertEquals(
            listOf("Welcome, User. Arden is keeping the observatory open.", "Arden set a chart on the table."),
            card.greetings.map { addNames(it, card.chatName) },
        )
        val prompt = chatContext(card, listOf(ChatTurn("user", "Can I see the comet?"))).first().content
        assertTrue(prompt.contains("Arden keeps a fictional observatory."))
        assertTrue(prompt.contains("The cobalt comet crosses the north window."))
        assertTrue(prompt.contains("regex-only"))
        assertFalse(prompt.contains("decorated entry"))
        assertTrue(card.hasUnsupportedFeatures)
    }

    @Test
    fun v3RegexKeysRespectCaseAndPreservePatternsWhenEdited() {
        val cardJson = JSONObject(v3Fixture.decodeToString())
        val entries = cardJson.getJSONObject("data").getJSONObject("character_book").getJSONArray("entries")
        val expression = """ {{user}}\s+star\d{2,3}"""
        entries.getJSONObject(1).put("id", 15).put("keys", JSONArray(listOf(expression))).put("case_sensitive", true)
            .put("constant", true).put("selective", true).put("secondary_keys", JSONArray(listOf("obtain the key")))
        entries.put(JSONObject().put("keys", JSONArray(listOf("(?<=comet)tail")))
            .put("content", "The invalid entry must stay out.").put("use_regex", true))
        val original = cardJson.toString().encodeToByteArray()
        val card = CharacterCards.read(original)
        val entry = card.embeddedLore.single { it.index == 1 }
        assertEquals(listOf(expression), entry.keywords)
        assertFalse(entry.skipped)
        assertTrue(card.embeddedLore.last().skipped)
        fun request(currentCard: CharacterCard, draft: String) =
            chatContext(currentCard, listOf(ChatTurn("user", draft)), userName = "Mira.").first().content
        assertTrue(request(card, "Ask Mira. star23").contains("regex-only"))
        for (draft in listOf("Mira. star23", "Ask MiraX star23", "Ask mira. star23", "comettail")) {
            val content = request(card, draft)
            assertFalse(draft, content.contains("regex-only"))
            assertFalse(draft, content.contains("The invalid entry"))
        }
        val newExpression = """ {{user}}\s+star\d{3,4}"""
        val v2 = JSONObject(original.decodeToString()).put("spec", "chara_card_v2").put("spec_version", "2.0")
        v2.getJSONObject("data").getJSONObject("character_book").getJSONArray("entries").getJSONObject(1)
            .put("keys", JSONArray(listOf("literal fallback")))
        val fallback = v2.toString().encodeToByteArray()
        val dual = pngWithCards("chara" to fallback, "CCV3" to original)
        val details = entry.editableDetails().copy(keywords = listOf(newExpression))
        val edited = CharacterCards.editEmbeddedLore(dual, entry.index, details)
        val restored = CharacterCards.read(edited)
        assertEquals(listOf(newExpression), restored.embeddedLore[1].keywords)
        assertTrue(request(restored, "Ask Mira. star123").contains("regex-only"))
        assertFalse(request(restored, "Ask Mira. star23").contains("regex-only"))
        val editedV3 = CharacterCards.editEmbeddedLore(original, entry.index, details)
        assertArrayEquals(pngWithCards("chara" to fallback, "CCV3" to editedV3), edited)
    }

    @Test
    fun standaloneRegexKeysSurviveEditsAndReachPreviewAndRequestOnlyWhenMatched() {
        val source = """
            {"entries":{
              "0":{"comment":"Atlas","key":["/\\bcomet\\s{1,3}\\d{1,2}\\b/i","observatory"],
                   "keysecondary":["/polar\\s+sigil/i"],"selective":true,"matchWholeWords":true,
                   "caseSensitive":true,"content":"An atlas lies open."},
              "1":{"comment":"Ribbon","key":["/^KITE/m"],"content":"A ribbon drifts."},
              "2":{"comment":"Map","key":["/star\\/map/i"],"content":"A parchment unfolds."},
              "3":{"comment":"Glossary","key":["/^NORTH.*SOUTH$/s"],"content":"A glossary lists both."},
              "4":{"comment":"Unsupported","key":["/(?<=comet)tail/"],"content":"This must stay out."},
              "5":{"comment":"Bad secondary","key":["comet"],"selective":true,"selectiveLogic":2,
                   "keysecondary":["/(([)))/"],"content":"An invalid secondary is not a negative match."}
            }}
        """.trimIndent()
        val book = WorldInfo.read(source.encodeToByteArray(), "Fictional charts")
        assertTrue(book.limited)
        val atlas = book.entries.first().details
        val edited = book.withEntry("0", atlas.copy(content = "An atlas is open."))
        val restored = WorldInfo.read(edited.original, edited.name)
        assertEquals(atlas.keywords, restored.entries.first().details.keywords)
        assertEquals(atlas.rules.matching.secondaryKeywords, restored.entries.first().details.rules.matching.secondaryKeywords)

        val prompt = ChatPrompt(null, "", restored.lore, "", "", HistoryLength.Standard, "", restored.name)
        val draft = "COMET  23 polar sigil\nKITE and STAR/MAP"
        val preview = prompt.preview(emptyList(), draft)
        assertEquals(prompt.request(listOf(ChatTurn("user", draft))), preview.messages)
        assertEquals(setOf("Atlas", "Ribbon", "Map"), requireNotNull(preview.worldInfo).map { it.title }.toSet())
        assertTrue(preview.messages.first().content.contains("An atlas is open."))
        assertTrue(requireNotNull(prompt.preview(emptyList(), "comet 2 kite").worldInfo).isEmpty())
        val multiline = prompt.preview(emptyList(), "NORTH\nSOUTH")
        assertEquals(listOf("Glossary"), requireNotNull(multiline.worldInfo).map { it.title })
        assertTrue(requireNotNull(prompt.preview(emptyList(), "comettail").worldInfo).isEmpty())
    }

    @Test
    fun v3WinsRegardlessOfMetadataOrderAndInvalidV3FallsBack() {
        val expected = CharacterCards.read(v3Fixture)
        assertEquals(expected, CharacterCards.read(pngWithCards("chara" to fixture, "ccv3" to v3Fixture)))
        assertEquals(expected, CharacterCards.read(pngWithCards("ccv3" to v3Fixture, "chara" to fixture)))
        val recovered = CharacterCards.read(pngWithCards("ccv3" to fixture, "chara" to fixture))
        assertEquals(CharacterCards.read(fixture).copy(hasUnsupportedFeatures = true), recovered)
        assertThrows(IllegalArgumentException::class.java) {
            CharacterCards.read(pngWithCards("ccv3" to fixture))
        }
    }

    @Test
    fun contextCarriesCharacterAndOnlyMatchingEnabledLore() {
        val turns = listOf(
            ChatTurn("assistant", "Welcome."),
            ChatTurn("user", "Where is the LANTERN?"),
        )
        val prompt = chatContext(CharacterCards.read(fixture), turns)
        assertEquals("system", prompt.first().role)
        val content = prompt.first().content
        assertTrue(content.contains("Iona is the fictional keeper"))
        assertTrue(content.contains("A visitor arrives after closing time"))
        assertTrue(content.contains("Can I borrow a map?"))
        assertTrue(content.contains("The silver lantern lights the stairs."))
        assertFalse(content.contains("blue orchard"))
        assertFalse(content.contains("disabled entry"))
        assertEquals(turns, prompt.drop(1))
    }

    @Test
    fun loreDoesNotScanOutsideCardDepth() {
        val turns = listOf(
            ChatTurn("user", "I brought a lantern."),
            ChatTurn("assistant", "Welcome."),
            ChatTurn("user", "May I enter?"),
        )
        assertFalse(chatContext(CharacterCards.read(fixture), turns).first().content.contains("silver lantern"))
    }

    @Test
    fun placesEmbeddedLoreAtTheConfiguredDepthAndRole() {
        val book = """
            {"entries":[
              {"keys":["gate"],"content":"A note from {{char}}.","position":"after_char",
               "extensions":{"position":4,"depth":1,"role":2}},
              {"keys":["gate"],"content":"{{user}} knows the route.","position":"before_char","insertion_order":2,
               "extensions":{"position":4,"depth":0,"role":0}},
              {"keys":["gate"],"content":"The route is marked.","position":"before_char","insertion_order":1,
               "extensions":{"position":4,"depth":0}},
              {"keys":["gate"],"content":"Look at the map.","position":"before_char",
               "extensions":{"position":4,"depth":1,"role":1}},
              {"keys":["route"],"content":"An unmatched entry.","position":"before_char","extensions":{"position":4}},
              {"keys":["gate"],"content":"Background setting.","position":"after_char"}
            ]}
        """.trimIndent()
        val earlier = ChatTurn("assistant", "Welcome.")
        val latest = ChatTurn("user", "Is the gate open?")
        val first = ChatTurn("assistant", "A note from Iona.")
        val second = ChatTurn("user", "Look at the map.")
        val reminder = ChatTurn("system", "The route is marked.\nMira knows the route.")
        for (version in listOf(2, 3)) {
            val card = cardWithLore(version, book)
            assertFalse(card.hasUnsupportedFeatures)
            val request = chatContext(card, listOf(earlier, latest), userName = "Mira")
            assertTrue(request.first().content.contains("Background setting."))
            assertFalse(request.first().content.contains("The route is marked."))
            assertFalse(request.any { it.content.contains("An unmatched entry.") })
            assertEquals(listOf(earlier, first, second, latest, reminder), request.drop(1))

            val continuation = chatContext(card, listOf(latest, earlier), userName = "Mira", generation = ChatGeneration.Continue)
            assertEquals(listOf(latest, first, second, reminder, earlier), continuation.drop(1))
        }
    }

    @Test
    fun anchorsDepthLoreBeforeTheRetainedHistoryWhenThereAreTooFewTurns() {
        val card = cardWithLore(3, """
            {"entries":[{"keys":["gate"],"content":"Bring the map.","position":"after_char","extensions":{"position":4}}]}
        """.trimIndent())
        val latest = ChatTurn("user", "The gate is open. " + "x".repeat(HistoryLength.Short.characters))
        val older = ChatTurn("assistant", "A lost message.")
        val request = chatContext(card, listOf(older, latest), historyLength = HistoryLength.Short)
        assertEquals(listOf(ChatTurn("system", "Bring the map."), latest), request.drop(1))
    }

    @Test
    fun embeddedLoreHonorsTheOptedInSourcesAndGenerationType() {
        val fields = JSONObject("""
            {
              "name":"Iona",
              "description":"A keeper of celestial maps.",
              "personality":"Always patient.",
              "scenario":"The vault is closed.",
              "creator_notes":"Author-only criterion.",
              "extensions":{"depth_prompt":{"prompt":"Note-only criterion."}},
              "character_book":{"entries":[
                {"keys":["{{user}}"],"secondary_keys":["vault"],"selective":true,"content":"Persona and scene matched.",
                 "extensions":{"match_persona_description":true,"match_scenario":true,"selectiveLogic":3,"triggers":["normal"]}},
                {"keys":["celestial"],"content":"Description matched.","extensions":{"match_character_description":true}},
                {"keys":["patient"],"content":"Personality matched.","extensions":{"match_character_personality":true}},
                {"keys":["Note-only"],"content":"Depth note matched.","extensions":{"match_character_depth_prompt":true}},
                {"keys":["Author-only"],"content":"Creator notes matched.","extensions":{"match_creator_notes":true,"triggers":["regenerate"]}},
                {"keys":["celestial"],"content":"Source disabled.","extensions":{"match_character_description":false}},
                {"keys":["vault"],"content":"Zero depth.","extensions":{"match_scenario":true,"scan_depth":0}},
                {"constant":true,"content":"Quiet only.","extensions":{"triggers":["quiet"]}}
              ]}
            }
        """.trimIndent())
        val history = listOf(ChatTurn("user", "May I enter?"))
        for (version in listOf(2, 3)) {
            val card = CharacterCards.fromJson(JSONObject()
                .put("spec", "chara_card_v$version").put("spec_version", "$version.0").put("data", fields).toString())
            val persona = "{{user}} brings a wax seal."
            val normal = chatContext(card, history, userName = "Mira", userPersona = persona).first().content
            for (note in listOf("Persona and scene matched.", "Description matched.", "Personality matched.", "Depth note matched.")) {
                assertTrue(note, normal.contains(note))
            }
            for (note in listOf("Creator notes matched.", "Source disabled.", "Zero depth.", "Quiet only.", "Note-only criterion.")) {
                assertFalse(note, normal.contains(note))
            }

            val regenerated = chatContext(
                card, history, userName = "Mira", userPersona = persona, generation = ChatGeneration.Regenerate,
            ).first().content
            assertTrue(regenerated.contains("Creator notes matched."))
            assertFalse(regenerated.contains("Author-only criterion."))
            assertFalse(regenerated.contains("Persona and scene matched."))
            assertFalse(regenerated.contains("Quiet only."))

            val updated = chatContext(card.copy(scenario = "The observatory is closed."), history, userName = "Mira", userPersona = persona)
            assertFalse(updated.first().content.contains("Persona and scene matched."))
        }
    }

    @Test
    fun delayedStandaloneLoreWaitsForEarlierLevelsAndMatchesTheRequestPreview() {
        val source = """
            {"originalData":{"recursive_scanning":true,"entries":[{"id":1,"extensions":{"delay_until_recursion":true}}]},
             "entries":{
                "0":{"comment":"Gate","key":["gate"],"content":"The brass corridor is lit.","order":0},
                "1":{"comment":"Seal","key":["brass corridor"],"content":"A silver seal sits on the wall.",
                     "uid":1,"delayUntilRecursion":true,"order":1},
                "2":{"comment":"Chamber","key":["brass corridor"],"keysecondary":["silver seal"],"selectiveLogic":3,
                     "content":"The chamber opens.","delayUntilRecursion":9,"order":2},
                "3":{"comment":"Decoy","key":["brass corridor"],"keysecondary":["silver seal"],"selectiveLogic":2,
                     "content":"The decoy opens.","delayUntilRecursion":9,"order":3},
                "4":{"comment":"Excluded","key":["gate"],"excludeRecursion":true,
                     "content":"This entry must stay out.","delayUntilRecursion":9,"order":4}
             }}
        """.trimIndent()
        val book = WorldInfo.read(source.encodeToByteArray(), "Fictional archive")
        assertFalse(book.limited)
        val seal = book.entries.single { it.id == "1" }.details
        assertEquals(1, seal.rules.recursionDelayLevel)
        val edited = book.withEntry("1", seal.copy(rules = seal.rules.copy(recursionDelayLevel = 4)))
        val exported = JSONObject(edited.original.decodeToString())
        val mirror = exported.getJSONObject("originalData").getJSONArray("entries").getJSONObject(0)
        assertEquals(4, mirror.getJSONObject("extensions").getInt("delay_until_recursion"))
        val restored = WorldInfo.read(edited.original, edited.name)
        assertEquals(4, restored.entries.single { it.id == "1" }.details.rules.recursionDelayLevel)

        val draft = "I open the gate and check the brass corridor."
        val prompt = ChatPrompt(null, "", restored.lore, "", "", HistoryLength.Standard, "", restored.name)
        val preview = prompt.preview(emptyList(), draft)
        assertEquals(prompt.request(listOf(ChatTurn("user", draft))), preview.messages)
        assertEquals(listOf(
            IncludedLore("Gate", false, LoreActivation.Keyword),
            IncludedLore("Seal", false, LoreActivation.Recursive),
            IncludedLore("Chamber", false, LoreActivation.Recursive),
        ), preview.worldInfo)
        assertTrue(preview.messages.first().content.contains("The chamber opens."))
        assertFalse(preview.messages.first().content.contains("The decoy opens."))

        val disabled = restored.withSettings(restored.settings.copy(recursive = false))
        val direct = ChatPrompt(null, "", disabled.lore, "", "", HistoryLength.Standard, "")
        assertEquals(listOf(IncludedLore("Gate", false, LoreActivation.Keyword)), direct.preview(emptyList(), draft).worldInfo)
    }

    @Test
    fun embeddedRecursionDelaySurvivesCardEditsAndCanBeCleared() {
        val fields = JSONObject("""
            {"name":"Iona","character_book":{"recursive_scanning":true,"entries":[
                {"name":"Gate","keys":["gate"],"content":"The brass corridor is lit.","insertion_order":0},
                {"name":"Seal","keys":["brass corridor"],"content":"A silver seal sits on the wall.","insertion_order":1,
                 "extensions":{"delay_until_recursion":"42"}},
                {"name":"Disabled","keys":["brass corridor"],"content":"This entry must stay out.","enabled":false,
                 "extensions":{"delay_until_recursion":true}}
            ]}}
        """.trimIndent())
        for (version in listOf(2, 3)) {
            val bytes = JSONObject().put("spec", "chara_card_v$version").put("spec_version", "$version.0")
                .put("data", fields).toString().encodeToByteArray()
            val card = CharacterCards.read(bytes)
            assertFalse(card.hasUnsupportedFeatures)
            val seal = card.embeddedLore[1].editableDetails()
            assertEquals(42, seal.rules.recursionDelayLevel)
            fun loreFor(current: CharacterCard, draft: String): List<IncludedLore>? =
                ChatPrompt(current, "", null, "", "", HistoryLength.Standard, "").preview(emptyList(), draft).worldInfo

            assertEquals(emptyList<IncludedLore>(), loreFor(card, "What is in the brass corridor?"))
            assertEquals(listOf(
                IncludedLore("Gate", true, LoreActivation.Keyword),
                IncludedLore("Seal", true, LoreActivation.Recursive),
            ), loreFor(card, "I open the gate."))
            val updated = seal.copy(rules = seal.rules.copy(recursionDelayLevel = 0))
            val reread = CharacterCards.read(CharacterCards.editEmbeddedLore(bytes, 1, updated))
            assertEquals(updated, reread.embeddedLore[1].editableDetails())
            assertEquals(listOf(IncludedLore("Seal", true, LoreActivation.Keyword)),
                loreFor(reread, "What is in the brass corridor?"))
        }
    }

    @Test
    fun recursiveLoreFollowsActiveEntriesOnceAndKeepsPromptOrder() {
        val turns = listOf(
            ChatTurn("user", "I saw an hourglass earlier."),
            ChatTurn("assistant", "Welcome."),
            ChatTurn("user", "Where is the LANTERN at moonrise?"),
        )

        for (version in listOf(2, 3)) {
            val card = recursiveCard(version, true)
            val prompt = chatContext(card, turns).first().content
            assertTrue(card.recursiveLore)
            assertFalse(card.hasUnsupportedFeatures)
            assertTrue(prompt.contains("A Brass Key is on the landing."))
            assertTrue(prompt.contains("The silver gate leads to the lantern."))
            assertTrue(prompt.contains("The gate opens onto the observatory."))
            assertTrue(prompt.contains("The midnight bell keeps time."))
            assertEquals(1, prompt.lines().count { it == "A Brass Key is on the landing." })
            assertTrue(prompt.indexOf("The gate opens onto the observatory.") < prompt.indexOf("A Brass Key is on the landing."))
            assertFalse(prompt.contains("The hourglass has stopped."))
            assertFalse(prompt.contains("The disabled entry must stay out."))
        }
    }

    @Test
    fun recursiveLoreRequiresAnExplicitOptInAndRespectsSecondaryKeys() {
        val withSecondary = listOf(ChatTurn("user", "Find the lantern at moonrise."))
        for (setting in listOf(null, false)) {
            val card = recursiveCard(3, setting)
            val prompt = chatContext(card, withSecondary).first().content
            assertFalse(card.recursiveLore)
            assertTrue(prompt.contains("A Brass Key is on the landing."))
            assertFalse(prompt.contains("The silver gate leads to the lantern."))
            assertFalse(prompt.contains("The midnight bell keeps time."))
        }

        val withoutSecondary = listOf(ChatTurn("user", "Find the lantern."))
        val prompt = chatContext(recursiveCard(3, true), withoutSecondary).first().content
        assertTrue(prompt.contains("A Brass Key is on the landing."))
        assertFalse(prompt.contains("The silver gate leads to the lantern."))
    }

    @Test
    fun loreUsesEntryScanDepthCaseAndWholeWordSettings() {
        val history = listOf(
            ChatTurn("user", "Bring the MAP."),
            ChatTurn("assistant", "I have a mapcase and a MAP_2."),
            ChatTurn("user", "Find the lunar mapcase. 这里有一扇月门。"),
        )
        val book = """
            {
              "scan_depth": 1,
              "entries": [
                {"keys":["MAP"], "content":"Deep map.", "extensions":{"scan_depth":3,"case_sensitive":true,"match_whole_words":true}},
                {"keys":["MAP"], "content":"Shallow map.", "extensions":{"scan_depth":2,"case_sensitive":true,"match_whole_words":true}},
                {"keys":["MAP"], "content":"Substring map.", "extensions":{"match_whole_words":false}},
                {"keys":["map"], "content":"Lowercase map.", "case_sensitive":true, "extensions":{"scan_depth":3,"match_whole_words":true}},
                {"keys":["LUNAR MAP"], "content":"Case override.", "case_sensitive":false, "extensions":{"case_sensitive":true}},
                {"keys":["lunar map"], "content":"Phrase match.", "extensions":{"match_whole_words":true}},
                {"keys":["月门"], "content":"Moon gate.", "extensions":{"match_whole_words":true}},
                {"keys":["mapcase"], "content":"No scan.", "extensions":{"scan_depth":0}},
                {"keys":["star"], "content":"Past the scan limit.", "extensions":{"scan_depth":90}}
              ]
            }
        """
        for (version in listOf(2, 3)) {
            val card = cardWithLore(version, book)
            val prompt = chatContext(card, history).first().content
            assertFalse(card.hasUnsupportedFeatures)
            for (line in listOf("Deep map.", "Substring map.", "Phrase match.", "Moon gate.")) {
                assertTrue(line, prompt.contains(line))
            }
            for (line in listOf("Shallow map.", "Lowercase map.", "Case override.", "No scan.")) {
                assertFalse(line, prompt.contains(line))
            }
            val zeroDepthCard = cardWithLore(version, JSONObject(book).put("scan_depth", 0).toString())
            val zeroDepth = chatContext(zeroDepthCard, history).first().content
            assertFalse(zeroDepth.contains("Phrase match."))
            assertTrue(zeroDepth.contains("Deep map."))
            val longHistory = listOf(ChatTurn("user", "star")) + List(12) { ChatTurn("assistant", "The sky is clear.") }
            assertFalse(chatContext(card, longHistory).first().content.contains("Past the scan limit."))
        }
    }

    @Test
    fun selectiveLoreSupportsAllSecondaryKeyCombinations() {
        val card = cardWithLore(2, """
            {
              "entries": [
                {"keys":["gate"], "content":"Either found.", "selective":true, "secondary_keys":["oak","pine"], "extensions":{"selectiveLogic":0}},
                {"keys":["gate"], "content":"At least one missing.", "selective":true, "secondary_keys":["oak","pine"], "extensions":{"selectiveLogic":1}},
                {"keys":["gate"], "content":"Neither found.", "selective":true, "secondary_keys":["oak","pine"], "extensions":{"selectiveLogic":2}},
                {"keys":["gate"], "content":"Both found.", "selective":true, "secondary_keys":["oak","pine"], "extensions":{"selectiveLogic":3}},
                {"keys":["gate"], "content":"Always with gate.", "secondary_keys":["pine"], "extensions":{"selectiveLogic":3}}
              ]
            }
        """)
        fun matches(message: String): List<String> =
            chatContext(card, listOf(ChatTurn("user", message))).first().content.split("\n")
                .filter { it.endsWith('.') && !it.startsWith("Roleplay") }
        assertEquals(emptyList<String>(), matches("oak pine"))
        assertEquals(listOf("At least one missing.", "Neither found.", "Always with gate."), matches("gate"))
        assertEquals(listOf("Either found.", "At least one missing.", "Always with gate."), matches("gate oak"))
        assertEquals(listOf("Either found.", "Both found.", "Always with gate."), matches("gate oak pine"))
    }

    @Test
    fun recursiveLoreEvaluatesAWholeRoundAndHonorsBothRecursionFlags() {
        val card = cardWithLore(3, """
            {
              "recursive_scanning":true,
              "entries": [
                {"keys":["lantern"], "content":"First source: copper."},
                {"keys":["lantern"], "content":"Second source: glass."},
                {"keys":["copper"], "content":"Excluded from recursive matches.", "extensions":{"exclude_recursion":true}},
                {"keys":["copper"], "content":"This source mentions ivory.", "extensions":{"prevent_recursion":true}},
                {"keys":["ivory"], "content":"Unexpected third match."},
                {"keys":["copper"], "content":"Unexpected negative match.", "selective":true, "secondary_keys":["glass"], "extensions":{"selectiveLogic":2}},
                {"keys":["copper"], "content":"Both sources match.", "selective":true, "secondary_keys":["glass","lantern"], "extensions":{"selectiveLogic":3}}
              ]
            }
        """)
        val recursive = chatContext(card, listOf(ChatTurn("user", "Where is the lantern?"))).first().content
        assertTrue(recursive.contains("This source mentions ivory."))
        assertTrue(recursive.contains("Both sources match."))
        assertFalse(recursive.contains("Excluded from recursive matches."))
        assertFalse(recursive.contains("Unexpected third match."))
        assertFalse(recursive.contains("Unexpected negative match."))
        val direct = chatContext(card, listOf(ChatTurn("user", "I am looking for copper."))).first().content
        assertTrue(direct.contains("Excluded from recursive matches."))
    }

    @Test
    fun plainChatKeepsConversationWithoutAddingCharacterInstructions() {
        val turns = listOf(
            ChatTurn("user", "Hello!"),
            ChatTurn("assistant", "Hi there."),
            ChatTurn("user", "Can you help me brainstorm?"),
        )
        assertEquals(turns, chatContext(null, turns))
    }

    @Test
    fun keepsTheWholeLatestUserMessageWhenItExceedsTheHistoryWindow() {
        val latest = ChatTurn("user", "Take this note.\n" + "a".repeat(25_000) + "\nWhat changed?")
        val history = listOf(ChatTurn("assistant", "Earlier note."), latest)
        assertEquals(listOf(latest), chatContext(null, history))
        val cardRequest = chatContext(CharacterCards.read(fixture), history)
        assertEquals("system", cardRequest.first().role)
        assertEquals(listOf(latest), cardRequest.drop(1))
    }

    @Test
    fun historyLengthControlsWhichEarlierTurnsReachTheRequest() {
        val distant = ChatTurn("user", "Tell me about the fictional orchard.")
        val pastAnswer = ChatTurn("assistant", "a".repeat(13_000))
        val recent = ChatTurn("user", "Where did we put the map?")
        val recentAnswer = ChatTurn("assistant", "b".repeat(13_000))
        val latest = ChatTurn("user", "What was beside it?")
        val history = listOf(distant, pastAnswer, recent, recentAnswer, latest)

        val short = chatContext(null, history, historyLength = HistoryLength.Short)
        assertEquals(2, short.size)
        assertTrue(short.first().content.startsWith("[Earlier part of this message omitted]"))
        assertTrue(short.sumOf { it.content.length } <= HistoryLength.Short.characters)
        assertEquals(latest, short.last())
        val standard = chatContext(null, history)
        assertEquals(listOf(recent, recentAnswer, latest), standard.takeLast(3))
        assertFalse(distant in standard)
        assertTrue(standard.sumOf { it.content.length } <= HistoryLength.Standard.characters)
        assertEquals(history, chatContext(null, history, historyLength = HistoryLength.Extended))
        val oversizedLatest = ChatTurn("user", "z".repeat(HistoryLength.Short.characters + 1))
        assertEquals(
            listOf(oversizedLatest),
            chatContext(null, history + oversizedLatest, historyLength = HistoryLength.Short),
        )
    }

    @Test
    fun keepsTheUsefulTailOfAnOlderMessageWithoutSplittingAnEmoji() {
        val marker = "[Earlier part of this message omitted]\n"
        val tail = "The LANTERN is here."
        val question = ChatTurn("user", "x".repeat(24_000 - marker.length - tail.length - 1))
        val answer = ChatTurn("assistant", "There is an orchard. ".repeat(5) + "🗺" + tail)
        val card = CharacterCards.read(fixture)
        val request = chatContext(card, listOf(ChatTurn("user", "An older question."), answer, question))
        assertEquals(3, request.size)
        assertEquals(ChatTurn("assistant", marker + tail), request[1])
        assertTrue(question == request[2])
        assertTrue(request.first().content.contains("The silver lantern lights the stairs."))
        assertFalse(request.first().content.contains("blue orchard"))
    }

    @Test
    fun budgetsHistoricalSpeakerLabelsWithoutScanningThemForLore() {
        val speaker = "[Speaker: Orchard Keeper]\n"
        val marker = "[Earlier part of this message omitted]\n"
        val tail = "The LANTERN is here."
        val limit = HistoryLength.Short.characters
        val question = ChatTurn("user", "x".repeat(limit - speaker.length - marker.length - tail.length))
        val answer = ChatTurn("assistant", "a".repeat(limit) + tail, speakerName = "Orchard\nKeeper")
        val card = CharacterCards.read(fixture)

        val request = chatContext(card, listOf(answer, question), historyLength = HistoryLength.Short)
        assertEquals(3, request.size)
        assertEquals(answer.copy(content = speaker + marker + tail), request[1])
        assertEquals(question, request.last())
        assertEquals(limit, request.drop(1).sumOf { it.content.length })
        assertTrue(request.first().content.contains("leading [Speaker: …]"))
        assertTrue(request.first().content.contains("The silver lantern lights the stairs."))
        assertFalse(request.first().content.contains("blue orchard"))

        val latest = ChatTurn("user", "a".repeat(limit))
        assertEquals(listOf(latest), chatContext(null, listOf(answer, latest), historyLength = HistoryLength.Short))
        val latestReply = chatContext(null, listOf(question, answer), historyLength = HistoryLength.Short)
        assertEquals(2, latestReply.size)
        assertEquals(answer.copy(content = speaker + answer.content), latestReply[1])
    }

    private fun recursiveCard(version: Int, recursive: Boolean?): CharacterCard {
        val metadata = JSONObject(
            """
            {
              "data": {
                "name": "Iona",
                "character_book": {
                  "scan_depth": 1,
                  "entries": [
                    {
                      "keys": ["lantern"], "content": "A Brass Key is on the landing.",
                      "enabled": true, "use_regex": false, "insertion_order": 4
                    },
                    {
                      "keys": ["Brass Key"], "content": "The silver gate leads to the lantern.",
                      "enabled": true, "use_regex": false, "insertion_order": 2,
                      "case_sensitive": true, "selective": true, "secondary_keys": ["moonrise"]
                    },
                    {
                      "keys": ["silver gate"], "content": "The gate opens onto the observatory.",
                      "enabled": true, "use_regex": false, "insertion_order": 1
                    },
                    {
                      "keys": [], "content": "The bell rings in the tower.",
                      "enabled": true, "use_regex": false, "insertion_order": 0, "constant": true
                    },
                    {
                      "keys": ["tower"], "content": "The midnight bell keeps time.",
                      "enabled": true, "use_regex": false, "insertion_order": 3
                    },
                    {
                      "keys": ["hourglass"], "content": "The hourglass has stopped.",
                      "enabled": true, "use_regex": false, "insertion_order": 5
                    },
                    {
                      "keys": ["silver gate"], "content": "The disabled entry must stay out.",
                      "enabled": false, "use_regex": false, "insertion_order": 6
                    }
                  ]
                }
              }
            }
            """.trimIndent(),
        ).put("spec", "chara_card_v" + version).put("spec_version", version.toString() + ".0")
        if (recursive != null) {
            metadata.getJSONObject("data").getJSONObject("character_book").put("recursive_scanning", recursive)
        }
        return CharacterCards.fromJson(metadata.toString())
    }

    private fun cardWithLore(version: Int, book: String): CharacterCard = CharacterCards.fromJson(
        JSONObject()
            .put("spec", "chara_card_v$version")
            .put("spec_version", "$version.0")
            .put("data", JSONObject().put("name", "Iona").put("character_book", JSONObject(book)))
            .toString(),
    )

    private fun withEmbeddedEntries(bytes: ByteArray, vararg entries: JSONObject): ByteArray {
        val root = JSONObject(bytes.decodeToString())
        root.getJSONObject("data").put("character_book", JSONObject().put("entries", JSONArray(entries.toList())))
        return root.toString().encodeToByteArray()
    }

    private fun pngWithCards(vararg cards: Pair<String, ByteArray>): ByteArray {
        val container = ByteArrayOutputStream()
        DataOutputStream(container).use { output ->
            output.write(byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10))
            fun chunk(type: String, data: ByteArray) {
                val typed = type.encodeToByteArray() + data
                val crc = CRC32().apply { update(typed) }
                output.writeInt(data.size)
                output.write(typed)
                output.writeInt(crc.value.toInt())
            }
            cards.forEach { (key, bytes) ->
                chunk("tEXt", "$key\u0000".encodeToByteArray() + Base64.getEncoder().encode(bytes))
            }
            chunk("IEND", byteArrayOf())
        }
        return container.toByteArray()
    }
}
