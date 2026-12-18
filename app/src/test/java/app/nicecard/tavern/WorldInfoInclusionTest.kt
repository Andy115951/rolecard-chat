package app.nicecard.tavern

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class WorldInfoInclusionTest {
    @Test
    fun prioritizesAcrossBooksAndOnlyLetsWinnersTriggerRecursion() {
        val world = WorldInfo.read("""
            {"originalData":{"recursive_scanning":true},"entries":{
              "0":{"comment":"Losing weather","key":["gate"],"content":"A fictional comet changes the weather.",
                   "group":"annex, sky, weather","groupOverride":true,"order":120},
              "1":{"comment":"Comet","key":["comet"],"content":"A comet tail lights the sky."},
              "2":{"comment":"Fountain","key":["gate"],"content":"A fountain stands by the gate."},
              "3":{"comment":"Losing late entry","key":["fountain"],"content":"This weather waits for recursion.",
                   "group":"weather","groupOverride":true,"order":400},
              "4":{"comment":"Water","key":["fountain"],"content":"The fictional water is warm."}
            }}
        """.trimIndent().encodeToByteArray(), "Fictional world")
        val card = CharacterCards.read(cardWithGroups())
        assertFalse(world.limited)
        assertFalse(card.hasUnsupportedFeatures)

        val prompt = ChatPrompt(card, "", world.lore, "", "", HistoryLength.Standard, "")
        val draft = "Open the fictional gate."
        val preview = prompt.preview(emptyList(), draft)

        assertEquals(
            setOf(
                IncludedLore("Clear sky", true, LoreActivation.Keyword),
                IncludedLore("Fountain", false, LoreActivation.Keyword),
                IncludedLore("Water", false, LoreActivation.Recursive),
            ),
            preview.worldInfo?.toSet(),
        )
        assertEquals(prompt.request(listOf(ChatTurn("user", draft))), preview.messages)
        val text = preview.messages.joinToString("\n") { it.content }
        assertTrue(text.contains("The fictional sky is clear."))
        assertFalse(text.contains("fictional comet"))
        assertFalse(text.contains("weather waits"))
    }

    @Test
    fun countsPrimaryAndSecondaryMatchesBeforeUsingGroupPriority() {
        val world = WorldInfo.read("""
            {"entries":{
              "0":{"comment":"Generic weather","key":["cloud","forecast"],"content":"A fictional breeze.",
                   "group":"weather","groupOverride":true,"order":400,"useGroupScoring":true},
              "1":{"comment":"Detailed weather","key":["cloud"],"keysecondary":["cobalt","tower"],"selectiveLogic":3,
                   "content":"A fictional tower holds a rain bell.","group":"weather","useGroupScoring":true}
            }}
        """.trimIndent().encodeToByteArray(), "Fictional world")
        val prompt = ChatPrompt(null, "", world.lore, "", "", HistoryLength.Standard, "")
        val generic = prompt.preview(emptyList(), "Describe the cloud forecast.").worldInfo.orEmpty()
        assertEquals(listOf("Generic weather"), generic.map(IncludedLore::title))
        val specific = prompt.preview(emptyList(), "Describe the cobalt tower cloud forecast.").worldInfo.orEmpty()
        assertEquals(listOf("Detailed weather"), specific.map(IncludedLore::title))
    }

    @Test
    fun weightsCompetingEntriesAndKeepsThePreviewAndRequestConsistent() {
        val world = WorldInfo.read("""
            {"entries":{
              "0":{"comment":"None","key":["moon"],"content":"An empty fictional sky.","group":"sky","groupWeight":0},
              "1":{"comment":"Silver","key":["moon"],"content":"A silver fictional moon.","group":"sky","groupWeight":25},
              "2":{"comment":"Amber","key":["moon"],"content":"An amber fictional moon.","group":"sky","groupWeight":100}
            }}
        """.trimIndent().encodeToByteArray(), "Fictional world")
        val prompt = ChatPrompt(null, "", world.lore, "", "", HistoryLength.Standard, "")
        val results = (1..96).groupingBy { index ->
            val draft = "Watch the fictional moon at hour $index."
            val preview = prompt.preview(emptyList(), draft)
            assertEquals(preview.messages, prompt.request(listOf(ChatTurn("user", draft))))
            preview.worldInfo.orEmpty().single().title
        }.eachCount()
        assertEquals(setOf("Silver", "Amber"), results.keys)
        assertTrue(results.getValue("Amber") > results.getValue("Silver"))
    }

    @Test
    fun preservesGroupEditsInBothStandaloneJsonLayoutsAndTheBackup() {
        val original = WorldInfo.read("""
            {"entries":{"0":{"uid":0,"key":["gate"],"content":"A fictional gate."}},
             "originalData":{"entries":[{"id":0,"extensions":{"fixture":"keep"}}]}}
        """.trimIndent().encodeToByteArray(), "Fictional world")
        val entry = original.entries.single().details
        val inclusion = LoreInclusion(listOf("sky", "天气"), priority = true, weight = 32, scoreKeys = true)
        val rules = entry.rules.copy(inclusion = inclusion, insertionOrder = 250)
        val book = original.withEntry("0", entry.copy(rules = rules))
        val root = JSONObject(book.original.decodeToString())
        val standalone = root.getJSONObject("entries").getJSONObject("0")
        val mirror = root.getJSONObject("originalData").getJSONArray("entries").getJSONObject(0)
        val extensions = mirror.getJSONObject("extensions")
        assertEquals("sky, 天气", standalone.getString("group"))
        assertTrue(standalone.getBoolean("groupOverride"))
        assertEquals(32, standalone.getInt("groupWeight"))
        assertTrue(standalone.getBoolean("useGroupScoring"))
        assertEquals(250, standalone.getInt("order"))
        assertEquals("sky, 天气", extensions.getString("group"))
        assertTrue(extensions.getBoolean("group_override"))
        assertEquals(32, extensions.getInt("group_weight"))
        assertTrue(extensions.getBoolean("use_group_scoring"))
        assertEquals("keep", extensions.getString("fixture"))
        assertEquals(250, mirror.getInt("insertion_order"))

        val cardOriginal = cardWithGroups()
        val cardEntry = CharacterCards.read(cardOriginal).embeddedLore.single().editableDetails()
        assertEquals(listOf("sky", "weather"), cardEntry.rules.inclusion.groups)
        val cardBytes = CharacterCards.editEmbeddedLore(cardOriginal, 0, cardEntry.copy(
            rules = cardEntry.rules.copy(inclusion = inclusion, insertionOrder = 260),
        ))
        val archive = ByteArrayOutputStream()
        ChatBackups.write(archive, ChatBackup(cardBytes, listOf(ChatTurn("user", "gate")), worldInfo = book))
        val restored = ChatBackups.read(archive.toByteArray().inputStream())
        assertEquals(rules, restored.worldInfo?.entries?.single()?.details?.rules)
        val restoredCardEntry = CharacterCards.read(requireNotNull(restored.originalCard)).lore.single()
        assertEquals(inclusion, restoredCardEntry.inclusion)
        assertEquals(260, restoredCardEntry.order)

        val cleared = book.withEntry("0", entry.copy(rules = rules.copy(inclusion = LoreInclusion())))
        assertEquals(LoreInclusion(), cleared.lore.entries.single().inclusion)
    }

    private fun cardWithGroups(): ByteArray = """
        {"spec":"chara_card_v2","spec_version":"2.0","data":{"name":"Iona","character_book":{"entries":[
          {"name":"Clear sky","keys":["gate"],"content":"The fictional sky is clear.","insertion_order":200,
           "extensions":{"group":"sky, weather","group_override":true,"group_weight":80,"use_group_scoring":true}}
        ]}}}
    """.trimIndent().encodeToByteArray()
}
