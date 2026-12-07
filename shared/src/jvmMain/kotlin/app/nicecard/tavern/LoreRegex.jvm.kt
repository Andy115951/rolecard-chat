package app.nicecard.tavern

import com.google.re2j.Pattern
import com.google.re2j.PatternSyntaxException

private const val MAX_REGEX_SIZE = 1_024

internal actual fun compileLoreRegex(pattern: String, flags: String): LoreRegex? {
    var options = 0
    if ('i' in flags) options = options or Pattern.CASE_INSENSITIVE
    if ('m' in flags) options = options or Pattern.MULTILINE
    if ('s' in flags) options = options or Pattern.DOTALL
    val compiled = try {
        Pattern.compile(pattern, options)
    } catch (_: PatternSyntaxException) {
        return null
    }
    val size = compiled.programSize()
    if (size > MAX_REGEX_SIZE) return null
    return LoreRegex(size) { compiled.matcher(it).find() }
}

internal actual fun escapeLoreRegex(text: String): String = Pattern.quote(text)
