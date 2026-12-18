package app.nicecard.tavern

data class CharacterFilters(val favoritesOnly: Boolean = false, val tags: List<String> = emptyList()) {
    val count: Int get() = tags.size + if (favoritesOnly) 1 else 0

    fun includesTag(tag: String): Boolean {
        val key = tag.lowercase()
        return tags.any { it.lowercase() == key }
    }

    fun withTag(tag: String, selected: Boolean): CharacterFilters {
        val key = tag.lowercase()
        val others = tags.filterNot { it.lowercase() == key }
        return copy(tags = if (selected) others + tag else others)
    }
}

fun characterFilterTags(tags: Sequence<String>): List<String> =
    tags.distinctBy(String::lowercase).sortedBy(String::lowercase).toList()

fun <T : Any> filterCharacters(
    cards: List<LibraryCharacter<T>>,
    search: String,
    filters: CharacterFilters,
): List<LibraryCharacter<T>> {
    val query = search.trim()
    val selectedTags = filters.tags.map(String::lowercase)
    return cards.filter { card ->
        (!filters.favoritesOnly || card.favorite) &&
            selectedTags.all { selected -> card.tags.any { it.lowercase() == selected } } &&
            (card.name.contains(query, ignoreCase = true) || card.speakerName.contains(query, ignoreCase = true) ||
                card.tags.any { it.contains(query, ignoreCase = true) })
    }
}
