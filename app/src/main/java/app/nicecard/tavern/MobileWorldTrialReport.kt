package app.nicecard.tavern

/** Disabled entries do not participate in a request. Add them only to the local trial display. */
internal fun WorldBookTrial.withDisabledEntries(
    primary: WorldInfo?,
    attached: List<WorldInfo>,
    card: CharacterCard?,
    guest: Boolean,
): WorldBookTrial {
    val extra = buildList {
        fun disabled(book: WorldInfo, attachment: String?) {
            book.entries.forEach { entry ->
                val details = entry.details
                if (!details.enabled) add(
                    LoreTrialEntry(
                        details.title.ifBlank { details.keywords.firstOrNull().orEmpty() }, false, book.name,
                        null, LoreTrialExclusion.Disabled, LoreTrialEditTarget.Book(attachment, entry.id),
                    ),
                )
            }
        }
        if (primary != null) disabled(primary, null)
        val included = attached.forPromptAlongside(primary).map { it.name }.toSet()
        attached.filter { it.name in included }.forEach { disabled(it, it.name) }
        card?.embeddedLore?.forEach { entry ->
            if (!entry.enabled) add(
                LoreTrialEntry(
                    entry.title.ifBlank { entry.keywords.firstOrNull().orEmpty() }, true, null,
                    null, LoreTrialExclusion.Disabled, if (guest) null else LoreTrialEditTarget.Embedded(entry.index),
                ),
            )
        }
    }
    return if (extra.isEmpty()) this else copy(entries = entries + extra)
}
