package app.nicecard.tavern

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CharacterFiltersTest {
    private val luna = card("Luna Vale", tags = listOf("Archive", "幻想"), favorite = true, nickname = "Luna")
    private val quill = card("Quill", tags = listOf("archive", "幻想"))
    private val nea = card("Nea", tags = listOf("Archive wing", "幻想"), favorite = true)
    private val arden = card("Arden", tags = listOf("Archive"), favorite = true)
    private val characters = listOf(luna, nea, arden, quill)

    @Test
    fun combinesFavoritesAndExactTagMatchesAndKeepsTheExistingOrder() {
        val tags = CharacterFilters(tags = listOf("archive", "幻想"))
        assertEquals(listOf(luna, quill), filterCharacters(characters, "", tags))
        assertEquals(listOf(luna), filterCharacters(characters, "", tags.copy(favoritesOnly = true)))
        assertEquals(listOf(luna, nea, arden), filterCharacters(characters, "", CharacterFilters(favoritesOnly = true)))
        assertEquals(characters, filterCharacters(characters, "", CharacterFilters()))
    }

    @Test
    fun combinesTextSearchWithFiltersAndFindsNicknames() {
        val guest = card("Archivist Iona", tags = listOf("Library"), nickname = "Moonkeeper")
        assertEquals(listOf(guest), filterCharacters(characters + guest, "  moon  ", CharacterFilters()))
        assertEquals(emptyList<LibraryCharacter<Unit>>(),
            filterCharacters(characters + guest, "moon", CharacterFilters(tags = listOf("Archive"))))
        assertEquals(characters, filterCharacters(characters, "archive", CharacterFilters()))
        assertEquals(listOf(luna, quill), filterCharacters(characters, "幻想", CharacterFilters(tags = listOf("Archive"))))
    }

    @Test
    fun showsOneOptionPerTagAndTogglesItWithoutDuplicatingCaseVariants() {
        val labels = characterFilterTags(characters.asSequence().flatMap { it.tags.asSequence() })
        assertEquals(listOf("Archive", "Archive wing", "幻想"), labels)
        val filters = CharacterFilters(favoritesOnly = true).withTag("Archive", true).withTag("archive", true)
        assertEquals(2, filters.count)
        assertTrue(filters.includesTag("ARCHIVE"))
        assertFalse(filters.includesTag("Archive wing"))
        assertEquals(CharacterFilters(favoritesOnly = true), filters.withTag("ARCHIVE", false))
    }

    private fun card(
        name: String,
        tags: List<String>,
        favorite: Boolean = false,
        nickname: String = name,
    ): LibraryCharacter<Unit> = LibraryCharacter(
        name, name, emptyList(), saved = true, format = CardFormat.Json,
        tags = tags, favorite = favorite, speakerName = nickname,
    )
}
