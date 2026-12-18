package app.nicecard.tavern

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.UUID

data class LibraryCharacter<T : Any>(
    val id: String,
    val name: String,
    val sources: List<T>,
    val saved: Boolean,
    val format: CardFormat,
    val tags: List<String> = emptyList(),
    val contentId: String = id,
    val speakerName: String = name,
    val descriptionPreview: String = "",
    val favorite: Boolean = false,
    val hasGroupOpenings: Boolean = false,
) {
    val source: T? get() = sources.firstOrNull()
}

data class SavedCharacterEditor(val card: CharacterCard, val contentId: String)

sealed interface CardImportStatus {
    data object Importing : CardImportStatus
    data class Complete(val addedCardIds: Set<String>, val duplicates: Int, val failed: Int) : CardImportStatus {
        val added: Int get() = addedCardIds.size
    }
}

class SavedCharacterCards(
    private val directory: Path,
    private val restoredDirectories: () -> List<Path> = { emptyList() },
) {
    private val cardIdPattern = Regex("[A-Za-z0-9_-]{43}")
    private data class StoredCard(val file: Path, val bytes: ByteArray, val contentId: String)

    @Synchronized
    fun save(bytes: ByteArray) {
        saveIfNew(bytes) { containsContent(it, contentIndex()) }
    }

    private fun saveIfNew(bytes: ByteArray, exists: (String) -> Boolean): StoredCard? {
        CharacterCards.read(bytes)
        val contentId = characterCardId(bytes)
        if (exists(contentId)) return null
        return StoredCard(writeNew(bytes, contentId), bytes, contentId)
    }

    suspend fun <T> importCards(sources: List<T>, readCard: (T) -> ByteArray): CardImportStatus.Complete {
        val context = currentCoroutineContext()
        return synchronized(this) {
            val existing = contentIndex()
            val addedContent = mutableSetOf<String>()
            val addedCardIds = linkedSetOf<String>()
            var duplicates = 0
            var failed = 0
            for (source in sources) {
                context.ensureActive()
                try {
                    val saved = saveIfNew(readCard(source)) { it in addedContent || containsContent(it, existing) }
                    if (saved == null) {
                        duplicates++
                    } else {
                        addedContent.add(saved.contentId)
                        addedCardIds.add(saved.file.fileName.toString().removeSuffix(".card"))
                    }
                } catch (failure: Exception) {
                    if (failure is CancellationException) throw failure
                    failed++
                }
            }
            CardImportStatus.Complete(addedCardIds, duplicates, failed)
        }
    }

    fun restoredCardWriter(destination: () -> SavedCharacterCards): (ByteArray, Boolean) -> Unit {
        val existing by lazy { contentIndex() }
        val occupiedSlots by lazy { ids().toSet() }
        val imported = mutableSetOf<String>()
        return { bytes, favorite ->
            val contentId = characterCardId(bytes)
            if (imported.add(contentId) && !containsContent(contentId, existing)) {
                val staged = destination()
                val file = staged.writeNew(bytes, contentId, occupiedSlots)
                if (favorite) Files.createFile(favoriteMarker(file))
            }
        }
    }

    fun readForEditing(id: String): SavedCharacterEditor = readRecord(id).editor()

    fun edit(id: String, expectedContentId: String, details: CharacterDetails, alternateGreetings: List<String>?) {
        update(id, expectedContentId) { CharacterCards.edit(it, details, alternateGreetings) }
    }

    fun setPortrait(id: String, expectedContentId: String, portrait: ByteArray) {
        update(id, expectedContentId) { CharacterCards.withPortrait(it, portrait) }
    }

    fun editLore(id: String, expectedContentId: String, edit: EmbeddedLoreEdit): SavedCharacterEditor =
        update(id, expectedContentId) { CharacterCards.applyLoreEdit(it, edit) }.editor()

    private fun StoredCard.editor() = SavedCharacterEditor(CharacterCards.read(bytes), contentId)

    @Synchronized
    private fun update(id: String, expectedContentId: String, change: (ByteArray) -> ByteArray): StoredCard {
        val stored = readRecord(id)
        require(stored.contentId == expectedContentId)
        val updated = change(stored.bytes)
        if (updated.contentEquals(stored.bytes)) return stored
        val contentId = characterCardId(updated)
        require(!containsContent(contentId, contentIndex()))
        write(stored.file, updated, contentId = contentId)
        return StoredCard(stored.file, updated, contentId)
    }

    private fun writeNew(bytes: ByteArray, contentId: String, occupiedSlots: Set<String> = emptySet()): Path {
        var id = contentId
        while (id in occupiedSlots || filesFor(id).any {
                Files.exists(it, LinkOption.NOFOLLOW_LINKS) || Files.exists(favoriteMarker(it), LinkOption.NOFOLLOW_LINKS)
            }) {
            id = characterCardId(UUID.randomUUID().toString().encodeToByteArray())
        }
        val target = directory.resolve(cardFilename(id))
        write(target, bytes, contentId = contentId.takeUnless { it == id })
        return target
    }

    private fun write(target: Path, bytes: ByteArray, contentId: String?) {
        Files.createDirectories(target.parent)
        val temporary = Files.createTempFile(target.parent, ".saving-", ".tmp")
        try {
            Files.newOutputStream(temporary).use { output ->
                if (contentId != null) {
                    output.write(EDITED_CARD_HEADER)
                    output.write(contentId.encodeToByteArray())
                }
                output.write(bytes)
            }
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            Files.deleteIfExists(temporary)
        }
    }

    fun read(id: String): ByteArray = readRecord(id).bytes

    suspend fun findUniqueSpeakerCard(name: String): ByteArray? {
        val key = speakerNameKey(name)
        var match: StoredCard? = null
        for (id in ids()) {
            currentCoroutineContext().ensureActive()
            val candidate = runCatching {
                val stored = readRecord(id)
                val card = CharacterCards.read(stored.bytes)
                stored.takeIf { key == speakerNameKey(card.name) || key == speakerNameKey(card.chatName) }
            }.getOrNull() ?: continue
            if (match != null && match.contentId != candidate.contentId) return null
            match = candidate
        }
        return match?.bytes
    }

    private fun readRecord(id: String): StoredCard {
        for (file in filesFor(id)) {
            if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) continue
            val stored = runCatching {
                Files.newInputStream(file).buffered().use { input ->
                    val contentId = input.storedContentId(id)
                    val bytes = input.readBounded(CharacterCards.MAX_FILE_BYTES)
                    require(characterCardId(bytes) == contentId)
                    StoredCard(file, bytes, contentId)
                }
            }.getOrNull()
            if (stored != null) return stored
        }
        error("Saved character card is unavailable.")
    }

    // Unedited files use their slot name as the hash. Edited files carry the hash in a header.
    private fun BufferedInputStream.storedContentId(id: String): String {
        mark(EDITED_CARD_HEADER.size)
        val input = DataInputStream(this)
        val marker = ByteArray(EDITED_CARD_HEADER.size)
        input.readFully(marker)
        if (!marker.contentEquals(EDITED_CARD_HEADER)) {
            reset()
            return id
        }
        val hash = ByteArray(id.length)
        input.readFully(hash)
        return hash.decodeToString().also { require(cardIdPattern.matches(it)) }
    }

    private fun contentIndex(): Map<String, List<String>> = storedFiles().mapNotNull { (id, file) ->
        runCatching {
            Files.newInputStream(file).buffered(EDITED_CARD_HEADER.size + id.length).use { it.storedContentId(id) } to id
        }.getOrNull()
    }.groupBy({ it.first }, { it.second })

    private fun containsContent(contentId: String, index: Map<String, List<String>>): Boolean =
        index[contentId].orEmpty().any { id -> runCatching { readRecord(id).contentId == contentId }.getOrDefault(false) }

    fun isFavorite(id: String): Boolean = filesFor(id)
        .firstOrNull { Files.isRegularFile(it, LinkOption.NOFOLLOW_LINKS) }
        ?.let(::hasFavoriteMarker) == true

    @Synchronized
    fun setFavorite(id: String, favorite: Boolean) {
        val file = readRecord(id).file
        if (favorite) {
            if (!hasFavoriteMarker(file)) Files.createFile(favoriteMarker(file))
        } else {
            Files.deleteIfExists(favoriteMarker(file))
        }
    }

    @Synchronized
    fun remove(id: String) {
        filesFor(id).forEach {
            Files.deleteIfExists(it)
            Files.deleteIfExists(favoriteMarker(it))
        }
    }

    private fun favoriteMarker(file: Path): Path = file.resolveSibling(file.fileName.toString() + ".favorite")

    private fun hasFavoriteMarker(file: Path): Boolean = Files.isRegularFile(favoriteMarker(file), LinkOption.NOFOLLOW_LINKS)

    suspend fun <T : Any> list(sources: List<T>, readCard: (T) -> ByteArray?): List<LibraryCharacter<T>> {
        val recent = recentCharacters(sources, readCard).associateByTo(linkedMapOf()) { it.id }
        val saved = ids().mapNotNull { id ->
            currentCoroutineContext().ensureActive()
            try {
                val stored = readRecord(id)
                val card = CharacterCards.read(stored.bytes)
                val previous = recent.remove(stored.contentId)
                LibraryCharacter(
                    id, card.name, previous?.sources.orEmpty(),
                    saved = true, format = CharacterCards.format(stored.bytes), tags = card.tags, contentId = stored.contentId,
                    speakerName = card.chatName, descriptionPreview = card.descriptionPreview(),
                    favorite = hasFavoriteMarker(stored.file),
                    hasGroupOpenings = card.hasGroupOpenings,
                )
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                null
            }
        }
        return saved.sortedByDescending { it.favorite } + recent.values.map {
            LibraryCharacter(
                it.id, it.name, it.sources, saved = false, format = it.format, tags = it.tags,
                speakerName = it.speakerName, descriptionPreview = it.descriptionPreview,
                hasGroupOpenings = it.hasGroupOpenings,
            )
        }
    }

    fun ids(): List<String> = storedFiles().sortedByDescending { Files.getLastModifiedTime(it.second).toMillis() }
        .map { it.first }.distinct()

    private fun storedFiles(): List<Pair<String, Path>> = directories().flatMap { folder ->
        if (!Files.isDirectory(folder, LinkOption.NOFOLLOW_LINKS)) emptyList() else {
            Files.newDirectoryStream(folder, "*.card").use { files ->
                files.filter { Files.isRegularFile(it, LinkOption.NOFOLLOW_LINKS) }
                    .map { it.fileName.toString().removeSuffix(".card") to it }
            }
        }
    }.filter { cardIdPattern.matches(it.first) }

    private fun directories(): List<Path> = listOf(directory) + restoredDirectories()

    private fun filesFor(id: String): List<Path> {
        val filename = cardFilename(id)
        return directories().map { it.resolve(filename) }
    }

    private fun cardFilename(id: String): String {
        require(cardIdPattern.matches(id))
        return "$id.card"
    }

    private companion object {
        val EDITED_CARD_HEADER = "\u0000NCTCARD1".encodeToByteArray()
    }
}

fun <T : Any> speakerCardsByName(cards: List<LibraryCharacter<T>>): Map<String, List<LibraryCharacter<T>>> =
    buildMap<String, MutableList<LibraryCharacter<T>>> {
        for (card in cards.distinctBy { it.contentId }) {
            val names = setOf(speakerNameKey(card.name), speakerNameKey(card.speakerName))
            names.filter(String::isNotEmpty).forEach { getOrPut(it) { mutableListOf() }.add(card) }
        }
    }
