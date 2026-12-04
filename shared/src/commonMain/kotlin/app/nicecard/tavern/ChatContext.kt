package app.nicecard.tavern

data class CharacterCard(
    val name: String,
    val greetings: List<String>,
    val description: String,
    val personality: String,
    val scenario: String,
    val examples: String,
    val systemPrompt: String,
    val postHistory: String,
    val lore: List<LoreEntry>,
    val scanDepth: Int,
    val hasUnsupportedFeatures: Boolean,
    val chatName: String = name,
    val recursiveLore: Boolean = false,
)

data class LoreEntry(
    val keywords: List<String>,
    val secondary: List<String>,
    val content: String,
    val alwaysOn: Boolean,
    val caseSensitive: Boolean,
    val order: Int,
    val afterCharacter: Boolean,
)

data class ChatTurn(val role: String, val content: String)

private val nameMacro = Regex("""\{\{(char|user)\}\}|<(?:char|bot)>""", RegexOption.IGNORE_CASE)

fun addNames(text: String, name: String): String =
    nameMacro.replace(text) { match ->
        if (match.groupValues[1].equals("user", true)) "User" else name
    }

private class LoreMatch(val entry: LoreEntry) {
    private var primaryFound = false
    private var secondaryFound = entry.secondary.isEmpty()
    val active get() = entry.alwaysOn || (primaryFound && secondaryFound)

    fun scan(text: String): Boolean {
        if (active) return true
        fun contains(key: String) = text.contains(key, ignoreCase = !entry.caseSensitive)
        primaryFound = primaryFound || entry.keywords.any(::contains)
        secondaryFound = secondaryFound || entry.secondary.any(::contains)
        return active
    }
}

private fun CharacterCard.activeLore(history: String): List<LoreEntry> {
    val matches = lore.map(::LoreMatch)
    val pending = matches.toMutableList()
    val sources = ArrayDeque(listOf(history))
    while (sources.isNotEmpty() && pending.isNotEmpty()) {
        val source = sources.removeFirst()
        val candidates = pending.iterator()
        while (candidates.hasNext()) {
            val match = candidates.next()
            if (!match.scan(source)) continue
            candidates.remove()
            if (recursiveLore && match.entry.content.isNotBlank()) sources.addLast(match.entry.content)
        }
    }
    return matches.filter { it.active }.map { it.entry }
}

fun chatContext(card: CharacterCard?, history: List<ChatTurn>): List<ChatTurn> {
    var remaining = 24_000
    val recent = history.asReversed().takeWhile { turn ->
        remaining -= turn.content.length
        remaining >= 0
    }.asReversed()
    if (card == null) return recent
    val scan = recent.takeLast(card.scanDepth).joinToString("\n") { it.content }
    val activeLore = card.activeLore(scan)
    fun lore(after: Boolean) = activeLore.filter { it.afterCharacter == after }
        .joinToString("\n") { it.content }.take(6_000)

    val statement = buildList {
        add(card.systemPrompt.ifBlank { "Roleplay as {{char}}. Stay in character and respond to the latest message." })
        add(lore(false))
        add("Character: {{char}}")
        if (card.description.isNotBlank()) add(card.description)
        if (card.personality.isNotBlank()) add("Personality: ${card.personality}")
        if (card.scenario.isNotBlank()) add("Scenario: ${card.scenario}")
        add(lore(true))
        if (card.examples.isNotBlank()) add("Example dialogue:\n${card.examples}")
        if (card.postHistory.isNotBlank()) add(card.postHistory)
    }.filter { it.isNotBlank() }.joinToString("\n\n")
    return listOf(ChatTurn("system", addNames(statement, card.chatName))) + recent
}
