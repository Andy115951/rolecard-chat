package app.nicecard.tavern

enum class LoreKeyFormat {
    Literal,
    SillyTavern,
    CardRegex;

    fun hasText(key: String): Boolean = if (this == CardRegex) key.isNotEmpty() else key.isNotBlank()
}

private const val MAX_REGEX_LENGTH = 512

internal class LoreRegex(val size: Int, val findsMatchIn: (String) -> Boolean)

internal expect fun compileLoreRegex(pattern: String, flags: String): LoreRegex?
internal expect fun escapeLoreRegex(text: String): String

internal data class LoreRegexSource(val pattern: String, val flags: String) {
    fun compile(macros: CardMacros, substitute: (String) -> String = ::escapeLoreRegex): LoreRegex? {
        if (pattern.length !in 1..MAX_REGEX_LENGTH ||
            flags.any { it !in "gims" } || flags.toSet().size != flags.length
        ) return null
        val expanded = macros.render(pattern, MAX_REGEX_LENGTH + 1, substitute)
        if (expanded.length !in 1..MAX_REGEX_LENGTH) return null
        return compileLoreRegex(expanded, flags)
    }
}

internal fun LoreKeyFormat.regexSource(key: String, caseSensitive: Boolean): LoreRegexSource? = when (this) {
    LoreKeyFormat.Literal -> null
    LoreKeyFormat.CardRegex -> LoreRegexSource(key, if (caseSensitive) "" else "i")
    LoreKeyFormat.SillyTavern -> {
        val delimiter = key.lastIndexOf('/')
        if (key.startsWith('/') && delimiter > 0) {
            LoreRegexSource(key.substring(1, delimiter), key.substring(delimiter + 1))
        } else null
    }
}

fun LoreKeyFormat.hasUnsupportedRegex(keys: List<String>, caseSensitive: Boolean): Boolean {
    if (this == LoreKeyFormat.Literal) return false
    val macros = CardMacros(null, "", "")
    // Validate syntax independently of the conversation's player name and card fields.
    return keys.any { key ->
        val source = regexSource(key, caseSensitive)
        source != null && source.compile(macros) { "name" } == null
    }
}
