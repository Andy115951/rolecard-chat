package app.nicecard.tavern.desktop

import app.nicecard.tavern.CharacterCard
import app.nicecard.tavern.CharacterCards
import app.nicecard.tavern.ChatBackup
import app.nicecard.tavern.ChatBackups
import app.nicecard.tavern.ChatDraft
import app.nicecard.tavern.MAX_CHAT_DRAFT_LENGTH
import app.nicecard.tavern.readBounded
import app.nicecard.tavern.suggestedConversationTitle
import java.io.OutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.UUID
import kotlin.io.path.exists
import kotlin.io.path.isDirectory

internal data class SessionSummary(val id: UUID, val title: String, val updatedAt: Long, val isArchived: Boolean)
internal data class DesktopSession(val summary: SessionSummary, val backup: ChatBackup, val card: CharacterCard?) {
    val lastUserIndex: Int get() = backup.turns.indexOfLast { it.role == "user" }
}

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
        val backup = readArchive(id)
        return DesktopSession(summary(id) { backup }, backup, backup.originalCard?.let(CharacterCards::read))
    }

    fun create(backup: ChatBackup): DesktopSession {
        val card = backup.originalCard?.let(CharacterCards::read)
        val title = backup.title ?: card?.name ?: suggestedConversationTitle(backup.turns)
        Files.createDirectories(root)
        val id = UUID.randomUUID()
        Files.createDirectory(folder(id))
        try {
            writeTitle(id, title)
            return save(id, backup, card)
        } catch (failure: Exception) {
            Files.deleteIfExists(titleFile(id))
            Files.deleteIfExists(archive(id))
            Files.deleteIfExists(folder(id))
            throw failure
        }
    }

    fun save(session: DesktopSession, backup: ChatBackup): DesktopSession =
        save(session.summary.id, backup, session.card)

    private fun save(id: UUID, backup: ChatBackup, card: CharacterCard?): DesktopSession {
        val conversation = backup.copy(title = null)
        export(archive(id), conversation, cardOnly = false)
        return DesktopSession(summary(id) { conversation }, conversation, card)
    }

    fun rename(session: DesktopSession, title: String): SessionSummary {
        writeTitle(session.summary.id, title)
        return session.summary.copy(title = title)
    }

    fun setArchived(session: DesktopSession, archived: Boolean): SessionSummary {
        val marker = archiveMarker(session.summary.id)
        if (archived) writeAtomically(marker) {} else Files.deleteIfExists(marker)
        return session.summary.copy(isArchived = archived)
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

    fun readDraft(id: UUID): ChatDraft? = try {
        Files.newInputStream(draftFile(id)).use {
            ChatDraft.decode(it.readBounded(MAX_CHAT_DRAFT_LENGTH * 4 + 32).decodeToString())
        }
    } catch (_: NoSuchFileException) {
        null
    }

    fun writeDraft(id: UUID, draft: ChatDraft) {
        val file = draftFile(id)
        if (draft.text.isEmpty()) Files.deleteIfExists(file)
        else writeAtomically(file) { it.write(draft.encode().encodeToByteArray()) }
    }

    private fun summary(id: UUID, load: () -> ChatBackup = { readArchive(id) }): SessionSummary {
        val updatedAt = Files.getLastModifiedTime(archive(id)).toMillis()
        val title = Files.readString(titleFile(id)).ifBlank {
            val suggestion = suggestedConversationTitle(load().turns)
            // Older free chats have an empty title file. The message archive remains authoritative.
            if (suggestion.isNotEmpty()) runCatching { writeTitle(id, suggestion) }
            suggestion
        }
        return SessionSummary(id, title, updatedAt, archiveMarker(id).exists())
    }

    private fun writeTitle(id: UUID, title: String) = writeAtomically(titleFile(id)) { it.write(title.encodeToByteArray()) }
    private fun readArchive(id: UUID) = ChatBackups.read(Files.newInputStream(archive(id)))
    private fun titleFile(id: UUID) = folder(id).resolve("title.txt")
    private fun draftFile(id: UUID) = folder(id).resolve("draft.txt")
    private fun archiveMarker(id: UUID) = folder(id).resolve(".archived")
    private fun archive(id: UUID) = folder(id).resolve("conversation.zip")
    private fun folder(id: UUID) = root.resolve(id.toString())
}
