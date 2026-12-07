package app.nicecard.tavern

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class WorldInfoActivationChanceTest {
    @Test
    fun appliesChanceAfterGroupsAndBeforeRecursion() {
        val world = readWorld("""
            "0":{"comment":"Gate","key":["gate"],"content":"The fictional gate has ivy.","probability":100},
            "1":{"comment":"Ivy","key":["ivy"],"content":"The fictional ivy is green.","group":"garden","probability":100},
            "2":{"comment":"Moss","key":["gate"],"content":"A fictional moss lights up.","group":"garden","groupOverride":true,"probability":0},
            "3":{"comment":"Early foliage","key":["gate"],"content":"A fictional plant grows.","group":"garden","probability":100},
            "4":{"comment":"Lantern","key":["moss"],"content":"There is a fictional lantern."},
            "5":{"comment":"Always off","key":[],"constant":true,"content":"A fictional bell rolls down the lane.","probability":0},
            "6":{"comment":"Chance disabled","key":[],"constant":true,"content":"The fictional visitor is calm.",
                 "probability":0,"useProbability":false},
            "7":{"comment":"Ivy gate","key":["ivy"],"content":"A fictional sapphire is hidden.","probability":0},
            "8":{"comment":"Sapphire","key":["sapphire"],"content":"A fictional sapphire glows."}
        """)
        val draft = "Open the fictional gate."
        val prompt = makePrompt(world)
        val preview = prompt.preview(emptyList(), draft)

        assertFalse(world.limited)
        assertEquals(
            setOf(
                IncludedLore("Gate", false, LoreActivation.Keyword),
                IncludedLore("Ivy", false, LoreActivation.Recursive),
                IncludedLore("Chance disabled", false, LoreActivation.Always),
            ),
            preview.worldInfo?.toSet(),
        )
        assertEquals(preview.messages, prompt.request(listOf(ChatTurn("user", draft))))
    }

    @Test
    fun variesAcrossDraftsAndKeepsMatchingRequestsAndPreviewsInSync() {
        val world = readWorld("""
            "0":{"comment":"Chimes","key":["tower"],"content":"The fictional chimes ring.","probability":50.5},
            "1":{"comment":"Birds","key":["tower"],"content":"Fictional birds fly past.","probability":50.5}
        """)
        val prompt = makePrompt(world)
        val included = (1..64).map { index ->
            val draft = "Look at the fictional tower at hour $index."
            val preview = prompt.preview(emptyList(), draft)
            val history = listOf(ChatTurn("user", draft))

            assertEquals(preview.messages, prompt.request(history))
            assertEquals(preview.worldInfo, prompt.preview(history, "", action = ChatPreviewAction.Retry).worldInfo)
            val withReply = history + ChatTurn("assistant", "The fictional tower stands.")
            val regenerate = prompt.preview(withReply, "", action = ChatPreviewAction.Regenerate)
            assertEquals(regenerate.messages, prompt.request(withReply, ChatGeneration.Regenerate))
            preview.worldInfo.orEmpty().map(IncludedLore::title)
        }

        assertTrue(included.any { "Chimes" in it })
        assertTrue(included.any { "Chimes" !in it })
        assertTrue(included.any { it == listOf("Chimes") })
        assertTrue(included.any { it == listOf("Birds") })
    }

    @Test
    fun preservesDisabledPercentagesAcrossStandaloneCardAndZipRoundTrips() {
        val world = WorldInfo.read("""
            {"entries":{"0":{"uid":0,"key":["gate"],"content":"A fictional gate.","useProbability":false,"probability":29.5}},
             "originalData":{"entries":[{"id":0,"extensions":{"fixture":"preserved"}}]}}
        """.trimIndent().encodeToByteArray(), "Fictional world")
        val entry = world.entries.single().details
        assertEquals(LoreActivationChance(false, 29.5), entry.rules.chance)
        val updated = world.withEntry("0", entry.copy(rules = entry.rules.copy(chance = LoreActivationChance(true, 0.0))))
        val document = JSONObject(updated.original.decodeToString())
        val record = document.getJSONObject("entries").getJSONObject("0")
        val mirror = document.getJSONObject("originalData").getJSONArray("entries").getJSONObject(0).getJSONObject("extensions")
        assertTrue(record.getBoolean("useProbability"))
        assertEquals(0.0, record.getDouble("probability"), 0.0)
        assertTrue(mirror.getBoolean("useProbability"))
        assertEquals(0.0, mirror.getDouble("probability"), 0.0)
        assertEquals("preserved", mirror.getString("fixture"))
        assertThrows(IllegalArgumentException::class.java) {
            world.withEntry("0", entry.copy(rules = entry.rules.copy(chance = LoreActivationChance(true, 101.0))))
        }

        for (version in listOf(2, 3)) {
            val originalCard = """
                {"spec":"chara_card_v$version","spec_version":"$version.0","data":{"name":"Iona","character_book":{"entries":[
                  {"name":"Bell","keys":["gate"],"content":"The fictional bell rings.","extensions":{"probability":0}}
                ]}}}
            """.trimIndent().encodeToByteArray()
            val card = CharacterCards.read(originalCard)
            assertFalse(card.hasUnsupportedFeatures)
            assertEquals(emptyList<IncludedLore>(), makePrompt(card = card).preview(emptyList(), "gate").worldInfo)
            val details = card.embeddedLore.single().editableDetails()
            val chance = LoreActivationChance(false, 23.75)
            val editedCard = CharacterCards.editEmbeddedLore(originalCard, 0, details.copy(rules = details.rules.copy(chance = chance)))
            val zip = ByteArrayOutputStream()
            ChatBackups.write(zip, ChatBackup(editedCard, listOf(ChatTurn("user", "gate")), worldInfo = updated))
            val restored = ChatBackups.read(zip.toByteArray().inputStream())
            val restoredCard = CharacterCards.read(requireNotNull(restored.originalCard))
            assertEquals(chance, restoredCard.embeddedLore.single().rules.chance)
            assertEquals(LoreActivationChance(true, 0.0), restored.worldInfo?.entries?.single()?.details?.rules?.chance)
            assertEquals(
                listOf(IncludedLore("Bell", true, LoreActivation.Keyword)),
                makePrompt(restored.worldInfo, restoredCard).preview(emptyList(), "gate").worldInfo,
            )
        }
    }

    private fun readWorld(entries: String): WorldInfo = WorldInfo.read(
        """{"originalData":{"recursive_scanning":true},"entries":{$entries}}""".encodeToByteArray(), "Fictional world",
    )

    private fun makePrompt(world: WorldInfo? = null, card: CharacterCard? = null): ChatPrompt =
        ChatPrompt(card, "", world?.lore, "", "", HistoryLength.Standard, "")
}
