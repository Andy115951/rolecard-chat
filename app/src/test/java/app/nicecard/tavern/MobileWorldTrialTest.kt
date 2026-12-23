package app.nicecard.tavern

import app.nicecard.tavern.ui.WorldEntryFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MobileWorldTrialTest {
    private val book = WorldInfo.read("""
        {"entries":{
          "1":{"comment":"Gate","key":["tower","wharf"],"content":"The ferry leaves."},
          "2":{"comment":"Map","key":[],"constant":true,"content":"Map of the coast."},
          "3":{"comment":"Secret","key":["wharf"],"disable":true,"constant":true,"content":"Hidden."}
        }}
    """.trimIndent().encodeToByteArray(), "Port")
    private val prompt = ChatPrompt(null, "", book.lore, "", "", HistoryLength.Standard, "", worldInfoName = book.name)

    @Test
    fun trialUsesTheActualKeyAndAddsDisabledEntriesOnlyToTheLocalReport() {
        val trial = prompt.worldBookTrial(emptyList(), "At the wharf")
        assertEquals("wharf", trial.entries.single { it.title == "Gate" }.matchedKey)
        assertNull(trial.entries.single { it.title == "Map" }.matchedKey)
        assertEquals(2, trial.entries.size)
        val other = WorldInfo.read("""
            {"entries":{"5":{"comment":"Fog","disable":true,"key":["wharf"],"content":"Overcast."}}}
        """.trimIndent().encodeToByteArray(), "Weather")
        val report = trial.withDisabledEntries(book, listOf(book, other), null, guest = false)
        val disabled = report.entries.filter { it.exclusion == LoreTrialExclusion.Disabled }
        assertEquals(listOf("Secret", "Fog"), disabled.map { it.title })
        assertEquals(listOf(LoreTrialEditTarget.Book(null, "3"), LoreTrialEditTarget.Book("Weather", "5")), disabled.map { it.editTarget })
        assertEquals(trial.entries, report.entries.filter { it.exclusion != LoreTrialExclusion.Disabled })
    }

    @Test
    fun aGuestCardCanExplainDisabledEntriesWithoutLinkingToTheMainCardEditor() {
        val card = CharacterCards.read("""
            {"spec":"chara_card_v2","spec_version":"2.0","data":{
              "name":"Maris","description":"A fictional pilot.","first_mes":"",
              "character_book":{"entries":[{"keys":["bay"],"content":"East","enabled":false,"insertion_order":0}]}
            }}
        """.trimIndent().encodeToByteArray())
        val trial = prompt.worldBookTrial(emptyList(), "At the wharf")
        fun row(guest: Boolean) = trial.withDisabledEntries(book, emptyList(), card, guest).entries.single { it.fromCard }
        assertEquals(LoreTrialEditTarget.Embedded(0), row(false).editTarget)
        assertNull(row(true).editTarget)
    }

    @Test
    fun disabledConstantsAreExcludedFromTheAlwaysOnFilter() {
        fun ids(filter: WorldEntryFilter) = book.entries.filter(filter::matches).map { it.id }.toSet()
        assertEquals(setOf("1", "2", "3"), ids(WorldEntryFilter.All))
        assertEquals(setOf("1", "2"), ids(WorldEntryFilter.Enabled))
        assertEquals(setOf("2"), ids(WorldEntryFilter.Always))
        assertEquals(setOf("3"), ids(WorldEntryFilter.Disabled))
    }
}
