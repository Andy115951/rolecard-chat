package app.nicecard.tavern

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.StandardCopyOption

data class LibraryCharacter<T : Any>(
    val id: String,
    val name: String,
    val source: T?,
    val saved: Boolean,
    val isPng: Boolean,
)

class SavedCharacterCards(
    private val directory: Path,
    private val restoredDirectories: () -> List<Path> = { emptyList() },
) {
    private val cardIdPattern = Regex("[A-Za-z0-9_-]{43}")

    fun save(bytes: ByteArray) {
        CharacterCards.read(bytes)
        val id = characterCardId(bytes)
        if (contains(id)) return
        val target = directory.resolve(cardFilename(id))
        Files.createDirectories(directory)
        val temporary = Files.createTempFile(directory, ".saving-", ".tmp")
        try {
            Files.write(temporary, bytes)
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            Files.deleteIfExists(temporary)
        }
    }

    fun read(id: String): ByteArray {
        val filename = cardFilename(id)
        for (folder in directories()) {
            val file = folder.resolve(filename)
            if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) continue
            val bytes = runCatching {
                Files.newInputStream(file).use { it.readBounded(CharacterCards.MAX_FILE_BYTES) }
            }.getOrNull()
            if (bytes != null && characterCardId(bytes) == id) return bytes
        }
        error("Saved character card is unavailable.")
    }

    fun contains(id: String): Boolean = runCatching { read(id) }.isSuccess

    fun remove(id: String) {
        val filename = cardFilename(id)
        directories().forEach { Files.deleteIfExists(it.resolve(filename)) }
    }

    suspend fun <T : Any> list(sources: List<T>, readCard: (T) -> ByteArray?): List<LibraryCharacter<T>> {
        val recent = recentCharacters(sources, readCard).associateByTo(linkedMapOf()) { it.id }
        val saved = ids().mapNotNull { id ->
            currentCoroutineContext().ensureActive()
            try {
                val previous = recent[id]
                val bytes = read(id)
                val name = CharacterCards.read(bytes).name
                recent.remove(id)
                LibraryCharacter(id, name, previous?.source, saved = true, isPng = CharacterCards.isPng(bytes))
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                null
            }
        }
        return saved + recent.values.map { LibraryCharacter(it.id, it.name, it.source, saved = false, isPng = it.isPng) }
    }

    fun ids(): List<String> = directories().flatMap { folder ->
        if (!Files.isDirectory(folder, LinkOption.NOFOLLOW_LINKS)) emptyList() else {
            Files.newDirectoryStream(folder, "*.card").use { files ->
                files.filter { Files.isRegularFile(it, LinkOption.NOFOLLOW_LINKS) }
                    .map { it.fileName.toString().removeSuffix(".card") to Files.getLastModifiedTime(it).toMillis() }
            }
        }
    }.filter { cardIdPattern.matches(it.first) }.sortedByDescending { it.second }.map { it.first }.distinct()

    private fun directories(): List<Path> = listOf(directory) + restoredDirectories()

    private fun cardFilename(id: String): String {
        require(cardIdPattern.matches(id))
        return "$id.card"
    }
}
