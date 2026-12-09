package app.nicecard.tavern

import java.io.DataInputStream
import java.io.DataOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.UUID

data class OpeningTemplateSummary(val id: UUID, val name: String)

data class OpeningTemplate(val setup: ChatBackup, val modelOverride: String?)

class SavedOpeningTemplates(private val directory: Path) {
    fun list(): List<OpeningTemplateSummary> {
        if (Files.notExists(directory)) return emptyList()
        return Files.newDirectoryStream(directory, "*.template").use { paths ->
            paths.mapNotNull { path ->
                runCatching {
                    val id = UUID.fromString(path.fileName.toString().removeSuffix(".template"))
                    open(path).use { input -> OpeningTemplateSummary(id, input.readName()) }
                }.getOrNull()
            }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER, OpeningTemplateSummary::name))
        }
    }

    @Synchronized
    fun save(name: String, setup: ChatBackup, modelOverride: String?) {
        val base = cleanConversationTitle(name)
        require(base.isNotBlank())
        val existing = list().map(OpeningTemplateSummary::name)
        val title = if (existing.none { it.equals(base, ignoreCase = true) }) base else {
            generateSequence(2) { it + 1 }
                .map { numberedCopyName(base, " ($it)") }
                .first { candidate -> existing.none { it.equals(candidate, ignoreCase = true) } }
        }
        Files.createDirectories(directory)
        val temporary = Files.createTempFile(directory, ".opening-", ".tmp")
        try {
            DataOutputStream(Files.newOutputStream(temporary).buffered()).use { output ->
                output.writeInt(1)
                output.writeUTF(title)
                output.writeUTF(modelOverride.orEmpty())
                ChatBackups.write(output, setup.freshSetup())
            }
            val target = path(UUID.randomUUID())
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temporary, target)
            }
        } finally {
            Files.deleteIfExists(temporary)
        }
    }

    fun read(id: UUID): OpeningTemplate = open(path(id)).use { input ->
        val name = input.readName()
        val model = input.readUTF().ifEmpty { null }
        OpeningTemplate(ChatBackups.read(input).freshSetup().copy(title = name), model)
    }

    fun remove(id: UUID) {
        Files.deleteIfExists(path(id))
    }

    private fun path(id: UUID): Path = directory.resolve("$id.template")

    private fun open(path: Path) = DataInputStream(Files.newInputStream(path).buffered())

    private fun DataInputStream.readName(): String {
        require(readInt() == 1)
        return readUTF().also { require(it.isNotBlank() && it == cleanConversationTitle(it)) }
    }
}
