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

class SavedCharacterCards(private val directory: Path) {
    private val cardIdPattern = Regex("[A-Za-z0-9_-]{43}")

    fun save(bytes: ByteArray) {
        CharacterCards.read(bytes)
        val target = path(characterCardId(bytes))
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
        val file = path(id)
        check(Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS))
        val bytes = Files.newInputStream(file).use { it.readBounded(CharacterCards.MAX_FILE_BYTES) }
        check(characterCardId(bytes) == id)
        return bytes
    }

    fun remove(id: String) {
        Files.deleteIfExists(path(id))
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

    private fun ids(): List<String> {
        if (!Files.isDirectory(directory)) return emptyList()
        return Files.newDirectoryStream(directory, "*.card").use { files ->
            files.filter { Files.isRegularFile(it, LinkOption.NOFOLLOW_LINKS) }
                .sortedByDescending { Files.getLastModifiedTime(it).toMillis() }
                .map { it.fileName.toString().removeSuffix(".card") }
                .filter(cardIdPattern::matches)
        }
    }

    private fun path(id: String): Path {
        require(cardIdPattern.matches(id))
        return directory.resolve("$id.card")
    }
}
