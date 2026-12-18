package app.nicecard.tavern

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class WorldInfoBudgetTest {
    @Test
    fun trialReportsTheSameIncludedEntriesAsPreviewAndExplainsExclusions() {
        val world = WorldInfo.read("""
            {"nicecard_settings":{"token_budget":3,"recursive_scanning":true},"entries":{
              "0":{"comment":"Signal","key":["gate"],"content":"Bell","order":100},
              "1":{"comment":"Long entry","key":["gate"],"content":"A beacon shines on the fictional shore.","order":200},
              "2":{"comment":"Locked crossing","key":["gate"],"keysecondary":["pass"],"selective":true,"content":"Closed"},
              "3":{"comment":"Far shore","key":["shore"],"content":"Sand"},
              "4":{"comment":"Bell tower","key":["Bell"],"content":"Map"},
              "5":{"comment":"Rare signal","key":["gate"],"content":"Star","probability":0,"useProbability":true}
            }}
        """.trimIndent().encodeToByteArray(), "Fictional coast")
        val attached = WorldInfo.read("""
            {"entries":{"0":{"comment":"Tide chart","key":["gate"],"content":"Low tide"}}}
        """.trimIndent().encodeToByteArray(), "Fictional tides")
        fun promptFor(card: CharacterCard?) = ChatPrompt(
            card, "", world.lore, "", "", HistoryLength.Standard, "",
            worldInfoName = world.name, additionalWorldBooks = listOf(NamedLoreBook(attached.name, attached.lore)),
        )
        val prompt = promptFor(null)
        val history = listOf(ChatTurn("user", "The shore is quiet.", excludedFromContext = true))
        val preview = prompt.preview(history, "gate")
        val trial = prompt.worldBookTrial(history, "gate")
        val rows = trial.entries.associateBy(LoreTrialEntry::title)
        assertEquals(
            trial.entries.filter { it.exclusion != null }.associateBy(LoreTrialEntry::title),
            preview.skippedLore.associateBy(LoreTrialEntry::title),
        )
        assertEquals(
            preview.worldInfo.orEmpty().map { it.title to it.activation }.toSet(),
            trial.entries.mapNotNull { row -> row.activation?.let { row.title to it } }.toSet(),
        )
        assertEquals(LoreActivation.Recursive, rows.getValue("Bell tower").activation)
        assertEquals(LoreTrialExclusion.Budget, rows.getValue("Long entry").exclusion)
        assertEquals(LoreTrialExclusion.Secondary, rows.getValue("Locked crossing").exclusion)
        assertEquals(LoreTrialExclusion.NoKeyword, rows.getValue("Far shore").exclusion)
        assertEquals(LoreTrialExclusion.Chance, rows.getValue("Rare signal").exclusion)
        assertEquals("Fictional coast", rows.getValue("Signal").bookName)
        assertEquals("Fictional tides", rows.getValue("Tide chart").bookName)
        assertEquals(LoreTrialEditTarget.Book(null, "0"), rows.getValue("Signal").editTarget)
        assertEquals(LoreTrialEditTarget.Book(null, "1"), rows.getValue("Long entry").editTarget)
        assertEquals(LoreTrialEditTarget.Book(attached.name, "0"), rows.getValue("Tide chart").editTarget)
        assertEquals(
            mapOf("Signal" to LoreTrialEditTarget.Book(null, "0"), "Tide chart" to LoreTrialEditTarget.Book(attached.name, "0")),
            preview.includedLoreDetails.filter { it.title in setOf("Signal", "Tide chart") }.associate { it.title to it.editTarget },
        )

        val card = CharacterCards.read("""
            {"spec":"chara_card_v2","spec_version":"2.0","data":{
              "name":"Iona","description":"A fictional archivist.","first_mes":"",
              "character_book":{"entries":[
                {"keys":["gate"],"content":"Unused","enabled":false,"insertion_order":0},
                {"keys":["gate"],"content":"The bell rings.","comment":"Bell note","enabled":true,"insertion_order":1},
                {"keys":["quay"],"content":"The tide recedes.","comment":"Tide note","enabled":true,"insertion_order":2}
              ]}
            }}
        """.trimIndent().encodeToByteArray())
        val ownCardTrial = promptFor(card).worldBookTrial(history, "gate").entries.filter { it.fromCard }
        val guestCardTrial = prompt.worldBookTrial(history, "gate", replyAs = card).entries.filter { it.fromCard }
        assertEquals(setOf(LoreTrialEditTarget.Embedded(1), LoreTrialEditTarget.Embedded(2)), ownCardTrial.map { it.editTarget }.toSet())
        assertEquals(ownCardTrial.map { it.copy(editTarget = null) }, guestCardTrial)

        val ownPreview = promptFor(card).preview(history, "gate")
        assertEquals(LoreTrialEditTarget.Embedded(1), ownPreview.includedLoreDetails.single { it.fromCard }.editTarget)
        assertEquals(LoreTrialEditTarget.Embedded(2), ownPreview.skippedLore.single { it.fromCard }.editTarget)
        val guestPreview = promptFor(card).preview(history, "gate", replyAs = card)
        assertEquals(null, guestPreview.includedLoreDetails.single { it.fromCard }.editTarget)
        assertEquals(null, guestPreview.skippedLore.single { it.fromCard }.editTarget)
        assertEquals(LoreTrialEditTarget.Book(attached.name, "0"), guestPreview.includedLoreDetails.single { it.bookName == attached.name }.editTarget)
    }

    @Test
    fun draftTrialUsesTheFullDraftAndAcceptsImageOnlyDrafts() {
        val world = WorldInfo.read("""
            {"nicecard_settings":{"scan_depth":1},"entries":{
              "0":{"comment":"Beacon","key":["starlight"],"content":"The fictional beacon is lit."},
              "1":{"comment":"Harbor","key":[],"constant":true,"content":"The fictional harbor is open."}
            }}
        """.trimIndent().encodeToByteArray(), "Fictional coast")
        val prompt = prompt(world)
        val history = listOf(ChatTurn("user", "The fictional watch needs starlight."))
        val longDraft = "A fictional voyage. ".repeat(130) + "Signal with starlight."
        assertTrue(longDraft.length > MAX_WORLD_BOOK_TRIAL_LINE)
        val image = requireNotNull(javaClass.getResourceAsStream("/fictional-color-card.jpg"))
            .use { ChatImage.fromJpeg(it.readBytes()) }

        for ((draft, images, titles) in listOf(
            Triple(longDraft, emptyList(), setOf("Beacon", "Harbor")),
            Triple("", listOf(image), setOf("Harbor")),
        )) {
            val trial = prompt.worldBookDraftTrial(history, draft, images)
            val preview = prompt.preview(history, draft, draftImages = images)
            assertEquals(titles, trial.entries.filter { it.activation != null }.map { it.title }.toSet())
            assertEquals(preview.includedLoreDetails.toSet(), trial.entries.filter { it.activation != null }.toSet())
            assertEquals(preview.skippedLore.toSet(), trial.entries.filter { it.exclusion != null }.toSet())
        }
    }

    @Test
    fun skipsWholeEntriesAndKeepsTheirTextOutOfRecursionAndReplyTimers() {
        val world = WorldInfo.read("""
            {"nicecard_settings":{"token_budget":4,"recursive_scanning":true},"entries":{
              "0":{"comment":"Mist","key":[],"constant":true,"content":"雾港","order":1},
              "1":{"comment":"Long","key":["gate"],"content":"A fictional beacon flashes.","order":300,"sticky":2},
              "2":{"comment":"Short","key":["gate"],"content":"MoonGate","order":200},
              "3":{"comment":"Extra","key":["gate"],"content":"Left","order":100},
              "4":{"comment":"Followup","key":["beacon"],"content":"Bell"},
              "5":{"comment":"Exempt","key":["gate"],"content":"The fictional archive is open.","ignoreBudget":true,"order":500}
            }}
        """.trimIndent().encodeToByteArray(), "Fictional coast")
        val prompt = prompt(world)
        val preview = prompt.preview(emptyList(), "gate")
        assertEquals(listOf("Mist", "Short", "Exempt"), preview.worldInfo?.map { it.title })
        assertEquals(2, preview.skippedByLoreBudget)

        val prepared = prompt.prepareRequest(listOf(ChatTurn("user", "gate")), ChatGeneration.Normal)
        assertEquals(preview.messages, prepared.messages)
        assertTrue(prepared.loreActivations.isEmpty())
        assertFalse(prepared.messages.any { "beacon" in it.content || "Bell" in it.content })

        val unlimited = prompt(world.withSettings(world.settings.copy(tokenBudget = 0)))
        val uncapped = unlimited.preview(emptyList(), "gate")
        assertEquals(0, uncapped.skippedByLoreBudget)
        assertEquals(LoreActivation.Recursive, uncapped.worldInfo?.first { it.title == "Followup" }?.activation)
    }

    @Test
    fun givesTheCardItsOwnBudgetAndHonorsImportedPriorityAndExpandedText() {
        val world = WorldInfo.read("""
            {"token_budget":1,"entries":{"0":{"comment":"Signal","key":["gate"],"content":"Mark"}}}
        """.trimIndent().encodeToByteArray(), "Fictional coast")
        val card = CharacterCards.read(cardBytes())
        val prompt = prompt(world, card)
        val preview = prompt.preview(emptyList(), "gate")
        assertEquals(listOf("Key", "Signal"), preview.worldInfo?.map { it.title })
        assertEquals(2, preview.skippedByLoreBudget)
        assertTrue(preview.messages.any { "Key." in it.content && "Map." !in it.content })

        val shortName = prompt(world, card, userName = "Ari").preview(emptyList(), "gate")
        assertEquals(listOf("Signal", "Name"), shortName.worldInfo?.map { it.title })
    }

    @Test
    fun preservesEditsAndUnknownFieldsAcrossJsonAndConversationBackup() {
        val original = WorldInfo.read("""
            {"entries":{"0":{"uid":0,"key":["gate"],"content":"Mark"}},
             "originalData":{"token_budget":18,"entries":[{"id":0,"extensions":{"fixture":"keep"}}]}}
        """.trimIndent().encodeToByteArray(), "Fictional coast")
        assertEquals(18, original.settings.tokenBudget)
        val entry = original.entries.single().details
        val world = original.withSettings(original.settings.copy(tokenBudget = 1))
            .withEntry("0", entry.copy(rules = entry.rules.copy(ignoreBudget = true)))
        val exported = JSONObject(world.original.decodeToString())
        val mirror = exported.getJSONObject("originalData")
        val extensions = mirror.getJSONArray("entries").getJSONObject(0).getJSONObject("extensions")
        assertEquals(1, mirror.getInt("token_budget"))
        assertTrue(extensions.getBoolean("ignore_budget"))
        assertEquals("keep", extensions.getString("fixture"))
        assertEquals(0, world.withSettings(world.settings.copy(tokenBudget = 0)).lore.tokenBudget)

        val bytes = cardBytes()
        val cardEntry = CharacterCards.read(bytes).embeddedLore.first().editableDetails()
        val edited = CharacterCards.editEmbeddedLore(bytes, 0, cardEntry.copy(rules = cardEntry.rules.copy(ignoreBudget = true)))
        val card = CharacterCards.applyLoreEdit(edited, EmbeddedLoreEdit.SetBookSettings(WorldInfoSettings(4, false, 2)))
        val zip = ByteArrayOutputStream()
        ChatBackups.write(zip, ChatBackup(card, listOf(ChatTurn("user", "gate")), worldInfo = world))
        val restored = ChatBackups.read(zip.toByteArray().inputStream())
        assertEquals(world.settings, restored.worldInfo?.settings)
        assertTrue(requireNotNull(restored.worldInfo).lore.entries.single().ignoreBudget)
        val restoredCard = CharacterCards.read(requireNotNull(restored.originalCard))
        assertEquals(2, restoredCard.loreTokenBudget)
        assertTrue(restoredCard.embeddedLore.first().rules.ignoreBudget)
        assertFalse(restoredCard.hasUnsupportedFeatures)
    }

    private fun prompt(
        world: WorldInfo,
        card: CharacterCard? = null,
        userName: String = "Fictional Visitor",
    ) = ChatPrompt(card, userName, world.lore, "", "", HistoryLength.Standard, "")

    private fun cardBytes(): ByteArray = """
        {"spec":"chara_card_v2","spec_version":"2.0","data":{"name":"Iona","character_book":{"token_budget":1,"entries":[
          {"name":"Map","keys":["gate"],"content":"Map.","insertion_order":100,"priority":-1},
          {"name":"Key","keys":["gate"],"content":"Key.","insertion_order":75,"priority":10},
          {"name":"Name","keys":["gate"],"content":"{{user}}","insertion_order":102,"priority":20}
        ]}}}
    """.trimIndent().encodeToByteArray()
}
