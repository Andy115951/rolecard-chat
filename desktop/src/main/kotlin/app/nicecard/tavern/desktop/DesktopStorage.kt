package app.nicecard.tavern.desktop

import app.nicecard.tavern.CharacterCards
import app.nicecard.tavern.ChatBackup
import app.nicecard.tavern.ChatBackups
import app.nicecard.tavern.readBounded
import java.io.OutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.UUID
import kotlin.io.path.exists
import kotlin.io.path.isDirectory

internal data class SessionSummary(val id: UUID, val name: String?, val updatedAt: Long)
internal data class DesktopSession(val summary: SessionSummary, val backup: ChatBackup)

internal class DesktopStorage(private val root: Path) {
    fun list(): List<SessionSummary> {
        if (!root.exists()) return emptyList()
        return Files.list(root).use { directories ->
            directories.filter { it.isDirectory() }.map { path ->
                val id = runCatching { UUID.fromString(path.fileName.toString()) }.getOrNull()
                id?.let { runCatching { summary(it) }.getOrNull() }
            }.toList().filterNotNull().sortedByDescending { it.updatedAt }
        }
    }

    fun open(id: UUID): DesktopSession {
        val backup = ChatBackups.read(Files.newInputStream(archive(id)))
        return DesktopSession(summary(id), backup)
    }

    fun create(backup: ChatBackup): DesktopSession {
        val name = backup.originalCard?.let { CharacterCards.read(it).name }
        Files.createDirectories(root)
        val id = UUID.randomUUID()
        Files.createDirectory(folder(id))
        try {
            Files.writeString(folder(id).resolve("title.txt"), name.orEmpty())
            return save(id, backup)
        } catch (failure: Exception) {
            Files.deleteIfExists(folder(id).resolve("title.txt"))
            Files.deleteIfExists(archive(id))
            Files.deleteIfExists(folder(id))
            throw failure
        }
    }

    fun save(id: UUID, backup: ChatBackup): DesktopSession {
        export(archive(id), backup, cardOnly = false)
        return DesktopSession(summary(id), backup)
    }

    fun export(file: Path, backup: ChatBackup, cardOnly: Boolean) {
        writeAtomically(file) { output ->
            if (cardOnly) output.write(requireNotNull(backup.originalCard))
            else ChatBackups.write(output, backup)
        }
    }

    private fun writeAtomically(file: Path, write: (OutputStream) -> Unit) {
        val temporary = Files.createTempFile(file.toAbsolutePath().parent, ".nicecard-", ".tmp")
        try {
            Files.newOutputStream(temporary).use(write)
            try {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            Files.deleteIfExists(temporary)
        }
    }

    fun importBackup(file: Path): DesktopSession = create(ChatBackups.read(Files.newInputStream(file)))

    fun readCard(file: Path): ByteArray = Files.newInputStream(file).use {
        it.readBounded(CharacterCards.MAX_FILE_BYTES)
    }

    private fun summary(id: UUID): SessionSummary {
        val updatedAt = Files.getLastModifiedTime(archive(id)).toMillis()
        val name = Files.readString(folder(id).resolve("title.txt")).ifBlank { null }
        return SessionSummary(id, name, updatedAt)
    }

    private fun archive(id: UUID) = folder(id).resolve("conversation.zip")
    private fun folder(id: UUID) = root.resolve(id.toString())
}
