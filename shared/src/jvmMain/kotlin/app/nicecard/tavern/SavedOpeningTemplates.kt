package app.nicecard.tavern

import java.io.DataInputStream
import java.io.DataOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.TreeSet
import java.util.UUID

data class OpeningTemplateSummary(val id: UUID, val name: String)

data class OpeningTemplate(val setup: ChatBackup, val modelOverride: String?)

class SavedOpeningTemplates(
    private val directory: Path,
    private val restoredFolders: () -> List<Path> = { emptyList() },
) {
    fun list(): List<OpeningTemplateSummary> = directories().flatMap { folder ->
        if (Files.notExists(folder)) return@flatMap emptyList()
        Files.newDirectoryStream(folder, "*.template").use { paths ->
            paths.mapNotNull { path ->
                runCatching {
                    val id = UUID.fromString(path.fileName.toString().removeSuffix(".template"))
                    open(path).use { input -> OpeningTemplateSummary(id, input.readTemplateName()) }
                }.getOrNull()
            }
        }
    }.distinctBy(OpeningTemplateSummary::id)
        .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER, OpeningTemplateSummary::name))

    @Synchronized
    fun save(name: String, setup: ChatBackup, modelOverride: String?) {
        val base = cleanConversationTitle(name)
        require(base.isNotBlank())
        val names = TreeSet(String.CASE_INSENSITIVE_ORDER)
        list().mapTo(names, OpeningTemplateSummary::name)
        store(directory, UUID.randomUUID(), OpeningTemplate(setup.copy(title = uniqueName(base, names)), modelOverride))
    }

    fun read(id: UUID): OpeningTemplate = open(existingPath(id)).use(::readOpeningTemplate)

    fun remove(id: UUID) {
        Files.deleteIfExists(existingPath(id))
    }

    // Write into the same unpublished library batch as the restored chats and cards.
    fun restoredTemplateWriter(batch: () -> Path): (UUID, OpeningTemplate) -> Unit {
        val existing by lazy { list() }
        val ids by lazy { existing.mapTo(mutableSetOf(), OpeningTemplateSummary::id) }
        val names by lazy { existing.mapTo(TreeSet(String.CASE_INSENSITIVE_ORDER), OpeningTemplateSummary::name) }
        return { id, template ->
            if (ids.add(id)) {
                val name = uniqueName(requireNotNull(template.setup.title), names)
                names.add(name)
                store(batch().resolve(directory.fileName), id, template.copy(setup = template.setup.copy(title = name)))
            }
        }
    }

    private fun directories() = listOf(directory) + restoredFolders().map { it.resolve(directory.fileName) }

    private fun existingPath(id: UUID): Path {
        val file = "$id.template"
        return directories().map { it.resolve(file) }.firstOrNull { Files.isRegularFile(it) } ?: directory.resolve(file)
    }

    private fun uniqueName(base: String, names: Set<String>): String =
        if (base !in names) base else generateSequence(2) { it + 1 }
            .map { numberedCopyName(base, " ($it)") }
            .first { it !in names }

    private fun store(folder: Path, id: UUID, template: OpeningTemplate) {
        Files.createDirectories(folder)
        val temporary = Files.createTempFile(folder, ".opening-", ".tmp")
        try {
            DataOutputStream(Files.newOutputStream(temporary).buffered()).use { writeOpeningTemplate(it, template) }
            val target = folder.resolve("$id.template")
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temporary, target)
            }
        } finally {
            Files.deleteIfExists(temporary)
        }
    }

    private fun open(path: Path) = DataInputStream(Files.newInputStream(path).buffered())
}

internal fun writeOpeningTemplate(output: DataOutputStream, template: OpeningTemplate) {
    output.writeInt(1)
    output.writeUTF(requireNotNull(template.setup.title))
    output.writeUTF(template.modelOverride.orEmpty())
    ChatBackups.write(output, template.setup.freshSetup())
}

internal fun readOpeningTemplate(input: DataInputStream): OpeningTemplate {
    val name = input.readTemplateName()
    val model = input.readUTF().ifEmpty { null }
    return OpeningTemplate(ChatBackups.read(input).freshSetup().copy(title = name), model)
}

private fun DataInputStream.readTemplateName(): String {
    require(readInt() == 1)
    return readUTF().also { require(it.isNotBlank() && it == cleanConversationTitle(it)) }
}
