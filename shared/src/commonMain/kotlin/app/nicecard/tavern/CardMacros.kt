package app.nicecard.tavern

private val cardMacro = Regex(
    """\{\{[ \t]*(char|user|group|groupNotMuted|charIfNotGroup|description|personality|scenario|persona)[ \t]*\}\}|<(char|bot|user|group|charIfNotGroup)>""",
    RegexOption.IGNORE_CASE,
)
internal const val MAX_EXPANDED_CARD_TEXT = 24_000

fun addNames(text: String, name: String, userName: String = ""): String =
    cardMacro.replace(text) { match -> participantName(match.macroName(), name, userName) ?: match.value }

fun CharacterCard.renderOpening(
    text: String,
    userName: String = "",
    userPersona: String = "",
    scenarioOverride: String = "",
    groupMembers: List<String> = emptyList(),
): String = CardMacros(
    this, userName, userPersona.take(MAX_USER_PERSONA_LENGTH), scenarioOverride, groupMembers,
).render(text)

fun CharacterCard.renderDescription(userName: String = "", userPersona: String = ""): String =
    CardMacros(this, userName, userPersona.take(MAX_USER_PERSONA_LENGTH)).field("description")

internal class CardMacros(
    card: CharacterCard?,
    userName: String,
    persona: String,
    scenarioOverride: String = "",
    groupMembers: List<String> = emptyList(),
) {
    val characterName = card?.chatName ?: "Assistant"
    val playerName = userName.ifBlank { DEFAULT_USER_NAME }
    private val groupNames = groupMembers.takeIf { it.isNotEmpty() }?.joinToString(", ")
    private val fields = mapOf(
        "description" to card?.description.orEmpty(),
        "personality" to card?.personality.orEmpty(),
        "scenario" to scenarioOverride.ifBlank { card?.scenario.orEmpty() },
        "persona" to persona,
    )

    private val expandedFields = mutableMapOf<Pair<String, Set<String>>, String>()

    fun field(name: String, limit: Int = MAX_EXPANDED_CARD_TEXT): String =
        expandField(name, emptySet()).take(limit).dropLastWhile(Char::isHighSurrogate)

    private fun expandField(name: String, visiting: Set<String>): String =
        expandedFields.getOrPut(name to visiting) {
            render(fields.getValue(name), MAX_EXPANDED_CARD_TEXT, alreadyVisited = visiting + name)
        }

    fun render(
        text: String,
        limit: Int = MAX_EXPANDED_CARD_TEXT,
        substitute: (String) -> String = { it },
    ): String = render(text, limit, alreadyVisited = emptySet(), substitute = substitute)

    private fun render(
        text: String,
        limit: Int,
        alreadyVisited: Set<String>,
        substitute: (String) -> String = { it },
    ): String = buildString {
        appendMacros(text, limit, alreadyVisited, substitute)
    }.dropLastWhile(Char::isHighSurrogate)

    private fun StringBuilder.appendMacros(
        text: String,
        limit: Int,
        visiting: Set<String>,
        substitute: (String) -> String,
    ) {
        var start = 0
        for (match in cardMacro.findAll(text)) {
            appendWithinLimit(text, limit, start, match.range.first)
            if (length == limit) return
            val key = match.macroName()
            val name = participantName(key, characterName, playerName, groupNames)
            when {
                name != null -> appendWithinLimit(substitute(name), limit)
                key in fields && key !in visiting -> appendWithinLimit(substitute(expandField(key, visiting)), limit)
                else -> appendWithinLimit(match.value, limit)
            }
            if (length == limit) return
            start = match.range.last + 1
        }
        appendWithinLimit(text, limit, start)
    }

    private fun StringBuilder.appendWithinLimit(text: String, limit: Int, start: Int = 0, end: Int = text.length) {
        append(text, start, start + minOf(end - start, limit - length))
    }
}

private fun MatchResult.macroName(): String = groupValues[1].ifEmpty { groupValues[2] }.lowercase()

private fun participantName(macro: String, characterName: String, userName: String, groupNames: String? = null): String? = when (macro) {
    "user" -> userName.ifBlank { DEFAULT_USER_NAME }
    "char", "bot" -> characterName
    "group", "groupnotmuted" -> groupNames ?: characterName
    "charifnotgroup" -> if (groupNames == null) characterName else ""
    else -> null
}
