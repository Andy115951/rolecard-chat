package app.nicecard.tavern

import org.json.JSONObject
import java.io.InputStream
import java.nio.file.Path
import java.util.TreeSet
import kotlin.coroutines.cancellation.CancellationException

internal const val MAX_SAVED_WORLD_BOOKS = 128
internal const val MAX_SAVED_WORLD_BOOK_BYTES = 16 * 1024 * 1024

@ConsistentCopyVisibility
data class SavedWorldBook internal constructor(
    val name: String,
    internal val document: String,
    val defaultForNewChats: Boolean = false,
) {
    init {
        require(name.isNotBlank() && cleanConversationTitle(name) == name)
    }

    fun open(): WorldInfo = WorldInfo.read(document.encodeToByteArray(), name)
}

data class ImportedWorldBook(
    val book: SavedWorldBook,
    val added: Boolean,
    val limited: Boolean,
    val books: List<SavedWorldBook>,
)

internal fun encodeSavedWorldBooks(snapshot: SavedListSnapshot<SavedWorldBook>): ByteArray {
    require(snapshot.entries.size <= MAX_SAVED_WORLD_BOOKS && snapshot.entries.count { it.defaultForNewChats } <= 1)
    return snapshot.encode("books", MAX_SAVED_WORLD_BOOK_BYTES) {
        JSONObject().put("name", it.name).put("document", it.document).apply {
            if (it.defaultForNewChats) put("defaultForNewChats", true)
        }
    }
}

internal fun readSavedWorldBooks(source: InputStream): SavedListSnapshot<SavedWorldBook> {
    val snapshot = readSavedList(source, "books", MAX_SAVED_WORLD_BOOK_BYTES) { entry ->
        SavedWorldBook(
            entry.get("name") as String,
            entry.get("document") as String,
            defaultForNewChats = entry.has("defaultForNewChats") && entry.get("defaultForNewChats") as Boolean,
        )
    }
    val names = TreeSet(String.CASE_INSENSITIVE_ORDER)
    require(snapshot.entries.size <= MAX_SAVED_WORLD_BOOKS && snapshot.entries.all { names.add(it.name) })
    require(snapshot.entries.count { it.defaultForNewChats } <= 1)
    snapshot.entries.forEach { it.open() }
    return snapshot
}

class SavedWorldBooks(path: Path, restoredFolders: () -> List<Path> = { emptyList() }) {
    private val store = SavedListStore(path, restoredFolders, ::readSavedWorldBooks, ::encodeSavedWorldBooks)

    fun load(): List<SavedWorldBook> = store.load()

    fun chatImportLookup(): (String) -> WorldInfo? {
        val books by lazy {
            try {
                load()
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                // The referenced book is optional when importing a transcript.
                emptyList()
            }
        }
        return { name -> books.firstOrNull { it.name.equals(name, ignoreCase = true) }?.open() }
    }

    fun save(name: String, world: WorldInfo, replacing: SavedWorldBook? = null): List<SavedWorldBook> =
        store.update { books ->
            val previous = books.firstOrNull { it.name.equals(name, ignoreCase = true) }
            require(previous == replacing)
            val book = SavedWorldBook(
                name, world.original.decodeToString(throwOnInvalidSequence = true), previous?.defaultForNewChats == true,
            )
            if (previous == book) books else listOf(book) + books.filterNot { it == previous }
        }

    fun importSillyTavern(source: InputStream, filename: String?): ImportedWorldBook {
        val world = WorldInfo.read(source.readBounded(WorldInfo.MAX_FILE_BYTES), filename.orEmpty().substringBeforeLast('.'))
        val imported = SavedWorldBook(world.name, world.original.decodeToString(throwOnInvalidSequence = true))
        var resolved = imported
        var added = false
        val books = store.update { current ->
            val merged = mergeNamedCopies(
                current, listOf(imported), SavedWorldBook::name, SavedWorldBook::document,
                onResolved = { _, saved -> resolved = saved },
            ) { book, name -> book.copy(name = name) }
            added = merged.size > current.size
            if (added) listOf(resolved) + current else current
        }
        return ImportedWorldBook(resolved, added, world.limited, books)
    }

    fun remove(book: SavedWorldBook): List<SavedWorldBook> = store.update {
        require(book in it)
        it - book
    }

    fun setDefault(book: SavedWorldBook?): List<SavedWorldBook> = store.update { books ->
        require(book == null || book in books)
        books.map { it.copy(defaultForNewChats = it == book) }
    }

    fun stageRestore(books: List<SavedWorldBook>, staging: () -> Path): Boolean =
        books.isNotEmpty() && store.stageRestore(staging) { current ->
            var defaultName = current.firstOrNull { it.defaultForNewChats }?.name
            val merged = mergeNamedCopies(
                current, books, SavedWorldBook::name, SavedWorldBook::document,
                onResolved = { incoming, resolved ->
                    if (defaultName == null && incoming.defaultForNewChats) defaultName = resolved.name
                },
            ) { book, name -> book.copy(name = name) }
            merged.map { it.copy(defaultForNewChats = it.name == defaultName) }
        }
}
