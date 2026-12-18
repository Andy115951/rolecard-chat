package app.nicecard.tavern

import org.json.JSONObject
import java.io.InputStream
import java.nio.file.Path
import java.util.TreeSet

data class QuickPhrase(val name: String, val text: String) {
    init {
        require(name.isNotBlank() && cleanConversationTitle(name) == name)
        require(text.isNotBlank() && text.length <= MAX_CHAT_DRAFT_LENGTH)
    }
}

fun quickPhraseName(text: String): String =
    text.lineSequence().map(::cleanConversationTitle).firstOrNull(String::isNotEmpty).orEmpty()

fun appendQuickPhrase(draft: String, phrase: QuickPhrase): String? {
    val separator = if (draft.isEmpty() || draft.endsWith('\n')) "" else "\n"
    if (draft.length + separator.length + phrase.text.length > MAX_CHAT_DRAFT_LENGTH) return null
    return draft + separator + phrase.text
}

internal fun encodeQuickPhrases(snapshot: SavedListSnapshot<QuickPhrase>): ByteArray =
    snapshot.encode("phrases") { phrase ->
        JSONObject().put("name", phrase.name).put("text", phrase.text)
    }

internal fun readQuickPhrases(source: InputStream): SavedListSnapshot<QuickPhrase> {
    val snapshot = readSavedList(source, "phrases") { entry ->
        QuickPhrase(entry.get("name") as String, entry.get("text") as String)
    }
    val names = TreeSet(String.CASE_INSENSITIVE_ORDER)
    require(snapshot.entries.all { names.add(it.name) })
    return snapshot
}

internal fun mergeQuickPhrases(local: List<QuickPhrase>, imported: List<QuickPhrase>): List<QuickPhrase> =
    mergeNamedCopies(local, imported, QuickPhrase::name, QuickPhrase::text) { phrase, name -> phrase.copy(name = name) }

class SavedQuickPhrases(file: Path, restoredFolders: () -> List<Path> = { emptyList() }) {
    private val store = SavedListStore(file, restoredFolders, ::readQuickPhrases, ::encodeQuickPhrases)

    fun load(): List<QuickPhrase> = store.load()

    fun save(phrase: QuickPhrase, replacing: QuickPhrase?): List<QuickPhrase> = store.update { phrases ->
        require(replacing == null || replacing in phrases)
        require(phrases.none { it != replacing && it.name.equals(phrase.name, ignoreCase = true) })
        if (replacing == null) listOf(phrase) + phrases
        else phrases.map { if (it == replacing) phrase else it }
    }

    fun remove(phrase: QuickPhrase): List<QuickPhrase> = store.update { phrases ->
        require(phrase in phrases)
        phrases - phrase
    }

    fun stageRestore(phrases: List<QuickPhrase>, staging: () -> Path): Boolean =
        phrases.isNotEmpty() && store.stageRestore(staging) { mergeQuickPhrases(it, phrases) }
}
