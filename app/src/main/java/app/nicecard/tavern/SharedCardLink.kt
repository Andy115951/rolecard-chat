package app.nicecard.tavern

import android.content.Intent
import android.os.BadParcelableException
import okhttp3.HttpUrl

internal fun Intent.readSharedCardLink(): HttpUrl? {
    val text = try {
        val clip = clipData
        if (clip != null && clip.itemCount != 1) return null
        getCharSequenceExtra(Intent.EXTRA_TEXT) ?: clip?.getItemAt(0)?.text
    } catch (_: BadParcelableException) {
        null
    }
    return parseSharedCardLink(text)
}

internal fun parseSharedCardLink(text: CharSequence?): HttpUrl? {
    if (text == null || text.length > MAX_CARD_LINK_LENGTH * 2) return null
    // A browser may share a page title on a separate line.
    val links = text.toString().lineSequence().map(String::trim).filter { line ->
        line.startsWith("https://", ignoreCase = true) || line.startsWith("http://", ignoreCase = true)
    }.distinct().take(2).toList()
    return links.singleOrNull()?.let(::parseCardLink)
}
