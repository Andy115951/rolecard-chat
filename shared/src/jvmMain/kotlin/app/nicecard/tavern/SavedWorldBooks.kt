package app.nicecard.tavern

import org.json.JSONObject
import java.io.InputStream
import java.nio.file.Path
import java.util.TreeSet

internal const val MAX_SAVED_WORLD_BOOKS = 128
internal const val MAX_SAVED_WORLD_BOOK_BYTES = 16 * 1024 * 1024

@ConsistentCopyVisibility
data class SavedWorldBook internal constructor(val name: String, internal val document: String) {
    init {
        require(name.isNotBlank() && cleanConversationTitle(name) == name)
    }

    fun open(): WorldInfo = WorldInfo.read(document.encodeToByteArray(), name)
}

internal fun encodeSavedWorldBooks(snapshot: SavedListSnapshot<SavedWorldBook>): ByteArray {
    require(snapshot.entries.size <= MAX_SAVED_WORLD_BOOKS)
    return snapshot.encode("books", MAX_SAVED_WORLD_BOOK_BYTES) {
        JSONObject().put("name", it.name).put("document", it.document)
    }
}

internal fun readSavedWorldBooks(source: InputStream): SavedListSnapshot<SavedWorldBook> {
    val snapshot = readSavedList(source, "books", MAX_SAVED_WORLD_BOOK_BYTES) { entry ->
        SavedWorldBook(entry.get("name") as String, entry.get("document") as String)
    }
    val names = TreeSet(String.CASE_INSENSITIVE_ORDER)
    require(snapshot.entries.size <= MAX_SAVED_WORLD_BOOKS && snapshot.entries.all { names.add(it.name) })
    snapshot.entries.forEach { it.open() }
    return snapshot
}

class SavedWorldBooks(path: Path, restoredFolders: () -> List<Path> = { emptyList() }) {
    private val store = SavedListStore(path, restoredFolders, ::readSavedWorldBooks, ::encodeSavedWorldBooks)

    fun load(): List<SavedWorldBook> = store.load()

    fun save(name: String, world: WorldInfo, replacing: SavedWorldBook? = null): List<SavedWorldBook> =
        store.update { books ->
            val book = SavedWorldBook(name, world.original.decodeToString(throwOnInvalidSequence = true))
            val previous = books.firstOrNull { it.name.equals(name, ignoreCase = true) }
            require(previous == replacing)
            if (previous == book) books else listOf(book) + books.filterNot { it == previous }
        }

    fun remove(book: SavedWorldBook): List<SavedWorldBook> = store.update {
        require(book in it)
        it - book
    }

    fun stageRestore(books: List<SavedWorldBook>, staging: () -> Path): Boolean =
        books.isNotEmpty() && store.stageRestore(staging) { current ->
            mergeNamedCopies(current, books, SavedWorldBook::name, SavedWorldBook::document) { book, name ->
                book.copy(name = name)
            }
        }
}
