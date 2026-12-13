package app.nicecard.tavern

import java.io.DataInputStream
import java.io.DataOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.TreeSet
import java.util.UUID

data class OpeningTemplateSummary(val id: UUID, val name: String, val pinned: Boolean = false)

data class OpeningTemplate(
    val setup: ChatBackup,
    val modelOverride: String?,
    val defaultOpening: OpeningTemplateGreeting? = null,
) {
    fun launchModel(profiles: ConnectionProfiles, requested: OpeningTemplateLaunchModel?): OpeningTemplateLaunchModel? {
        val selected = requested ?: OpeningTemplateLaunchModel(modelOverride)
        return selected.takeIf { it.modelOverride == null || profiles.forChat(it.modelOverride) != null }
    }

    fun launchSetup(
        choices: OpeningTemplateChoices,
        card: CharacterCard? = setup.originalCard?.let(CharacterCards::read),
    ): OpeningTemplateLaunch {
        val opening = choices.opening ?: defaultOpening
        val prepared = setup.withTemplateRoundOrder(choices.replyRoundOrder)
            .withOpeningSettings(choices.settings, defaultBook = null).withUserRole(choices.roleOverride)
        if (card == null) return OpeningTemplateLaunch(prepared.withTemplateGroupOpening(opening?.selection))
        if (opening == null || !prepared.matchesSoloOpening(card, opening)) {
            return OpeningTemplateLaunch(prepared, chooseSoloOpening = true)
        }
        val role = UserRole(prepared.userName, prepared.userPersona)
        return OpeningTemplateLaunch(prepared.withOpening(card, opening.selection?.index, role))
    }
}

data class OpeningTemplateLaunch(val setup: ChatBackup, val chooseSoloOpening: Boolean = false)

data class OpeningTemplateLaunchModel(val modelOverride: String?)

// A missing override uses the saved opening. A choice with no selection starts without a greeting.
data class OpeningTemplateGreeting(val selection: GroupOpeningSelection?)

data class OpeningTemplateChoices(
    val model: OpeningTemplateLaunchModel? = null,
    val opening: OpeningTemplateGreeting? = null,
    val roleOverride: UserRole? = null,
    val settings: OpeningChatSettings? = null,
    val replyRoundOrder: List<String>? = null,
)

data class OpeningTemplateDetails(
    val characters: List<String>,
    val playerRole: UserRole,
    val settings: OpeningChatSettings,
    val openings: List<GroupOpeningSpeaker>,
    val solo: Boolean,
    val defaultOpening: OpeningTemplateGreeting?,
    val roundSpeakers: List<ReplyRoundSpeaker>,
    val replyRoundOrder: List<String>,
)

private fun ChatBackup.withTemplateRoundOrder(order: List<String>?): ChatBackup {
    if (order == null) return this
    require(order == validReplyRoundOrder(order, savedReplyCharacterIds, originalCard != null))
    return copy(replyRoundOrder = order.toList())
}

private fun ChatBackup.matchesSoloOpening(card: CharacterCard, opening: OpeningTemplateGreeting): Boolean {
    val selection = opening.selection ?: return true
    return selection.index in card.greetings.indices && selection.cardContentId == characterCardId(requireNotNull(originalCard))
}

private fun ChatBackup.templateOpenings(card: CharacterCard?, snapshots: List<ReplyCharacterCard>): List<GroupOpeningSpeaker> {
    if (card == null) return templateGroupOpenings(snapshots)
    val id = characterCardId(requireNotNull(originalCard))
    val greetings = card.greetings.mapIndexed { index, greeting ->
        val text = card.renderOpening(greeting, userName, userPersona, promptOverrides.scenario)
        GroupOpeningPreview(GroupOpeningSelection(id, index), text, groupOnly = false)
    }
    return if (greetings.isEmpty()) emptyList() else listOf(GroupOpeningSpeaker(card.name, card.chatName, greetings))
}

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
                    open(path).use { input -> OpeningTemplateSummary(id, input.readTemplateName(), Files.isRegularFile(pinPath(id))) }
                }.getOrNull()
            }
        }
    }.distinctBy(OpeningTemplateSummary::id)
        .sortedWith(compareByDescending(OpeningTemplateSummary::pinned).thenBy(String.CASE_INSENSITIVE_ORDER, OpeningTemplateSummary::name))

    @Synchronized
    fun save(name: String, setup: ChatBackup, modelOverride: String?) {
        val base = cleanConversationTitle(name)
        require(base.isNotBlank())
        val title = uniqueName(base, existingNames())
        store(directory, UUID.randomUUID(), OpeningTemplate(setup.copy(title = title), modelOverride))
    }

    @Synchronized
    fun update(id: UUID, setup: ChatBackup, modelOverride: String?) {
        val target = existingPath(id)
        val current = open(target).use(::readOpeningTemplate)
        val updated = setup.freshSetup().copy(title = current.setup.title)
        val card = updated.originalCard?.let(CharacterCards::read)
        val opening = current.defaultOpening?.takeIf { choice ->
            if (card != null) updated.matchesSoloOpening(card, choice)
            else choice.selection == null || updated.withTemplateGroupOpening(choice.selection).turns.isNotEmpty()
        }
        replace(target, OpeningTemplate(updated, modelOverride, opening))
    }

    @Synchronized
    fun editSetup(
        id: UUID,
        role: UserRole?,
        settings: OpeningChatSettings?,
        greeting: OpeningTemplateGreeting? = null,
        replyRoundOrder: List<String>? = null,
    ) {
        val target = existingPath(id)
        val current = open(target).use(::readOpeningTemplate)
        val setup = current.setup.withTemplateRoundOrder(replyRoundOrder)
            .withUserRole(role).withOpeningSettings(settings, defaultBook = null)
        val model = if (settings == null) current.modelOverride else settings.modelOverride
        val opening = greeting ?: current.defaultOpening
        replace(target, OpeningTemplate(setup, model, opening))
    }

    fun read(id: UUID): OpeningTemplate = open(existingPath(id)).use(::readOpeningTemplate)

    fun details(
        id: UUID,
        roleOverride: UserRole? = null,
        replyRoundOrder: List<String>? = null,
    ): OpeningTemplateDetails {
        val template = read(id)
        val setup = template.setup
        val card = setup.originalCard?.let(CharacterCards::read)
        val characterIds = setup.savedReplyCharacterIds + listOfNotNull(setup.preferredReplyCharacterId)
        val snapshots = characterIds.map { ReplyCharacterCard.from(setup.replyCharacterCards.getValue(it)) }
        val speakers = replyRoundOptions(card, snapshots)
        val roundSpeakers = replyRoundOptions(card, snapshots.filter { it.id in setup.savedReplyCharacterIds })
        val round = chooseReplyRound(roundSpeakers, setup.replyRoundOrder).orEmpty()
        val names = (round + speakers).distinctBy(ReplyRoundSpeaker::key).map(ReplyRoundSpeaker::displayName)
        val previewSetup = setup.withTemplateRoundOrder(replyRoundOrder).withUserRole(roleOverride)
        return OpeningTemplateDetails(
            characters = names,
            playerRole = UserRole(setup.userName, setup.userPersona),
            settings = OpeningChatSettings(template.modelOverride, setup.generationSettings, setup.openingWorldBooks(null)),
            openings = previewSetup.templateOpenings(card, snapshots),
            solo = card != null,
            defaultOpening = template.defaultOpening,
            roundSpeakers = roundSpeakers,
            replyRoundOrder = round.map(ReplyRoundSpeaker::key),
        )
    }

    @Synchronized
    fun rename(id: UUID, name: String): String {
        val base = cleanConversationTitle(name)
        require(base.isNotBlank())
        val title = uniqueName(base, existingNames(excluding = id))
        val target = existingPath(id)
        if (open(target).use { it.readTemplateName() } == title) return title
        // Keep the model selection and nested setup ZIP exactly as stored.
        writeTemplateFile(target, replace = true) { output ->
            open(target).use { input ->
                input.readTemplateName()
                output.writeTemplateName(title)
                input.copyTo(output)
            }
        }
        return title
    }

    @Synchronized
    fun setPinned(id: UUID, pinned: Boolean) {
        require(Files.isRegularFile(existingPath(id)))
        val marker = pinPath(id)
        if (pinned) {
            Files.createDirectories(directory)
            if (Files.notExists(marker)) Files.createFile(marker)
        } else {
            Files.deleteIfExists(marker)
        }
    }

    @Synchronized
    fun remove(id: UUID) {
        Files.deleteIfExists(existingPath(id))
        Files.deleteIfExists(pinPath(id))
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

    private fun pinPath(id: UUID): Path = directory.resolve("$id.pin")

    private fun existingNames(excluding: UUID? = null): Set<String> = list().asSequence()
        .filter { it.id != excluding }.map(OpeningTemplateSummary::name).toCollection(TreeSet(String.CASE_INSENSITIVE_ORDER))

    private fun uniqueName(base: String, names: Set<String>): String =
        if (base !in names) base else generateSequence(2) { it + 1 }
            .map { numberedCopyName(base, " ($it)") }
            .first { it !in names }

    private fun store(folder: Path, id: UUID, template: OpeningTemplate) =
        writeTemplateFile(folder.resolve("$id.template")) { writeOpeningTemplate(it, template) }

    private fun replace(target: Path, template: OpeningTemplate) =
        writeTemplateFile(target, replace = true) { writeOpeningTemplate(it, template) }

    private fun writeTemplateFile(target: Path, replace: Boolean = false, write: (DataOutputStream) -> Unit) {
        val folder = target.parent
        Files.createDirectories(folder)
        val temporary = Files.createTempFile(folder, ".opening-", ".tmp")
        val options = if (replace) arrayOf(StandardCopyOption.REPLACE_EXISTING) else emptyArray()
        try {
            DataOutputStream(Files.newOutputStream(temporary).buffered()).use(write)
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, *options)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temporary, target, *options)
            }
        } finally {
            Files.deleteIfExists(temporary)
        }
    }

    private fun open(path: Path) = DataInputStream(Files.newInputStream(path).buffered())
}

internal fun writeOpeningTemplate(output: DataOutputStream, template: OpeningTemplate) {
    output.writeTemplateName(requireNotNull(template.setup.title))
    output.writeUTF(template.modelOverride.orEmpty())
    ChatBackups.writeTemplateSetup(output, template.setup.freshSetup(), template.defaultOpening)
}

internal fun readOpeningTemplate(input: DataInputStream): OpeningTemplate {
    val name = input.readTemplateName()
    val model = input.readUTF().ifEmpty { null }
    val (setup, opening) = ChatBackups.readTemplateSetup(input)
    return OpeningTemplate(setup.freshSetup().copy(title = name), model, opening)
}

private fun DataOutputStream.writeTemplateName(name: String) {
    writeInt(1)
    writeUTF(name)
}

private fun DataInputStream.readTemplateName(): String {
    require(readInt() == 1)
    return readUTF().also { require(it.isNotBlank() && it == cleanConversationTitle(it)) }
}
