package app.nicecard.tavern

fun cleanConversationGroup(value: String): String =
    cleanConversationTitle(value.take(320).map { if (it.isISOControl()) ' ' else it }.joinToString(""))

fun conversationGroupNames(names: Iterable<String?>): List<String> =
    names.filterNotNull().distinctBy(String::lowercase).sortedBy(String::lowercase)

fun resolveConversationGroup(value: String, groups: List<String>): String? {
    val name = cleanConversationGroup(value)
    return groups.firstOrNull { matchesConversationGroup(it, name) } ?: name.ifEmpty { null }
}

fun matchesConversationGroup(group: String?, selected: String?): Boolean =
    selected == null || group.orEmpty().lowercase() == selected.lowercase()

fun hasConversationGroupNameConflict(name: String, source: String, groups: List<String>): Boolean =
    groups.any { !matchesConversationGroup(it, source) && matchesConversationGroup(it, name) }
