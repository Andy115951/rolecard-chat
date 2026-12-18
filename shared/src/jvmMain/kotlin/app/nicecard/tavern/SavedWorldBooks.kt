package app.nicecard.tavern

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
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
)

data class SkippedWorldBook(val filename: String?, val libraryFull: Boolean = false)

data class WorldBookImportResult(
    val imported: List<ImportedWorldBook>,
    val skipped: List<SkippedWorldBook>,
    val books: List<SavedWorldBook>,
)

fun List<WorldInfo>.withNewSavedWorldBooks(primary: WorldInfo?, selected: List<SavedWorldBook>): List<WorldInfo> {
    require(selected.isNotEmpty() && selected.size <= MAX_ADDITIONAL_WORLD_BOOKS - size)
    val existingNames = mapTo(TreeSet(String.CASE_INSENSITIVE_ORDER), WorldInfo::name)
    primary?.let { existingNames.add(it.name) }
    require(selected.all { existingNames.add(it.name) })
    return this + selected.map(SavedWorldBook::open)
}

private fun SavedWorldBook.toJson() = JSONObject().put("name", name).put("document", document).apply {
    if (defaultForNewChats) put("defaultForNewChats", true)
}

internal fun encodeSavedWorldBooks(snapshot: SavedListSnapshot<SavedWorldBook>): ByteArray {
    require(snapshot.entries.size <= MAX_SAVED_WORLD_BOOKS && snapshot.entries.count { it.defaultForNewChats } <= 1)
    return snapshot.encode("books", MAX_SAVED_WORLD_BOOK_BYTES, SavedWorldBook::toJson)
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

    suspend fun <T> importSillyTavern(
        files: List<T>,
        filename: (T) -> String?,
        open: (T) -> InputStream,
    ): WorldBookImportResult {
        val context = currentCoroutineContext()
        val imported = mutableListOf<ImportedWorldBook>()
        val skipped = mutableListOf<SkippedWorldBook>()
        val books = store.update { current ->
            val accepted = current.toMutableList()
            // Reserve space for the revision and JSON separators alongside the individual entries.
            val envelope = encodeSavedWorldBooks(SavedListSnapshot(emptyList(), Long.MAX_VALUE)).size
            var payloadBytes = current.sumOf { it.toJson().toString().encodeToByteArray().size }
            for (file in files) {
                context.ensureActive()
                var name: String? = null
                val world = try {
                    name = filename(file)
                    open(file).use {
                        WorldInfo.read(it.readBounded(WorldInfo.MAX_FILE_BYTES), name.orEmpty().substringBeforeLast('.'))
                    }
                } catch (failure: Exception) {
                    if (failure is CancellationException) throw failure
                    skipped += SkippedWorldBook(name)
                    continue
                }
                val candidate = SavedWorldBook(world.name, world.original.decodeToString(throwOnInvalidSequence = true))
                var resolved = candidate
                val merged = mergeNamedCopies(
                    accepted, listOf(candidate), SavedWorldBook::name, SavedWorldBook::document,
                    onResolved = { _, saved -> resolved = saved },
                ) { book, revised -> book.copy(name = revised) }
                val added = merged.size > accepted.size
                if (added) {
                    val newBytes = resolved.toJson().toString().encodeToByteArray().size
                    if (accepted.size >= MAX_SAVED_WORLD_BOOKS ||
                        envelope + payloadBytes + newBytes + accepted.size > MAX_SAVED_WORLD_BOOK_BYTES
                    ) {
                        skipped += SkippedWorldBook(name, libraryFull = true)
                        continue
                    }
                    accepted.add(0, resolved)
                    payloadBytes += newBytes
                }
                imported += ImportedWorldBook(resolved, added, world.limited)
            }
            context.ensureActive()
            accepted.toList()
        }
        return WorldBookImportResult(imported.toList(), skipped.toList(), books)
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
