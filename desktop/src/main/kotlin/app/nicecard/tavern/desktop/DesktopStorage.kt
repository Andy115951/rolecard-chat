package app.nicecard.tavern.desktop

import app.nicecard.tavern.CharacterCard
import app.nicecard.tavern.CharacterCards
import app.nicecard.tavern.ChatBackup
import app.nicecard.tavern.ChatboxExport
import app.nicecard.tavern.ChatboxExportOptions
import app.nicecard.tavern.cleanConversationGroup
import app.nicecard.tavern.ChatImage
import app.nicecard.tavern.ChatTokenUsage
import app.nicecard.tavern.ReplyUsageRecord
import app.nicecard.tavern.ChatOpeningMessage
import app.nicecard.tavern.ChatReadingPosition
import app.nicecard.tavern.restoredReadingPosition
import app.nicecard.tavern.ChatReadingPreferences
import app.nicecard.tavern.ChatBackups
import app.nicecard.tavern.UnfinishedReplyRound
import app.nicecard.tavern.unfinishedReplyKey
import app.nicecard.tavern.ReplyCharacterCard
import app.nicecard.tavern.withReferencedReplyCards
import app.nicecard.tavern.ChatDraft
import app.nicecard.tavern.ChatExportFormat
import app.nicecard.tavern.ChatExports
import app.nicecard.tavern.ChatLibrary
import app.nicecard.tavern.GenerationSettings
import app.nicecard.tavern.LibraryBackupOverview
import app.nicecard.tavern.LocalBackups
import app.nicecard.tavern.LocalMessageTranslations
import app.nicecard.tavern.LibraryItemRestoreSelection
import app.nicecard.tavern.LibraryRestoreTask
import app.nicecard.tavern.readLastMigratedChatIds
import app.nicecard.tavern.DeletedStoryLinks
import app.nicecard.tavern.survivingStorySource
import app.nicecard.tavern.recordImportedChatIds
import app.nicecard.tavern.stageRestoredChatIds
import app.nicecard.tavern.LibraryChat
import app.nicecard.tavern.TranscriptExportLabels
import app.nicecard.tavern.SillyTavernExportOptions
import app.nicecard.tavern.MessageSearchMatch
import app.nicecard.tavern.SavedCharacterCards
import app.nicecard.tavern.SavedGenerationPresets
import app.nicecard.tavern.SavedOpeningTemplates
import app.nicecard.tavern.SavedQuickPhrases
import app.nicecard.tavern.SavedUserRoles
import app.nicecard.tavern.UserRoleLibrary
import app.nicecard.tavern.SavedWorldBooks
import app.nicecard.tavern.SpeakerMentions
import app.nicecard.tavern.WorldInfo
import app.nicecard.tavern.WorldInfoSource
import app.nicecard.tavern.toChatPrompt
import app.nicecard.tavern.MAX_ENCODED_CHAT_DRAFT_BYTES
import app.nicecard.tavern.withDraftForExport
import app.nicecard.tavern.MAX_MESSAGE_IMAGES
import app.nicecard.tavern.readBounded
import app.nicecard.tavern.readGenerationSettings
import app.nicecard.tavern.suggestedConversationTitle
import app.nicecard.tavern.toJson
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.json.JSONObject
import java.io.InputStream
import java.io.IOException
import java.io.OutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.FileTime
import java.security.DigestInputStream
import java.security.MessageDigest
import java.util.HexFormat
import java.util.UUID
import kotlin.io.path.exists
import kotlin.io.path.isDirectory

internal data class SessionSummary(
    val id: UUID,
    val title: String,
    val updatedAt: Long,
    val isArchived: Boolean,
    val isPinned: Boolean,
    val branchSourceId: UUID? = null,
    val chatGroup: String? = null,
)
private fun ChatReadingPosition?.forHistory(messageCount: Int): ChatReadingPosition? =
    this?.takeIf { it.messageCount == messageCount && it.messageKey in 0L until messageCount.toLong() }

internal data class DesktopSession(
    val summary: SessionSummary,
    val backup: ChatBackup,
    val card: CharacterCard?,
    val modelOverride: String? = null,
    val openingMessage: ChatOpeningMessage<Int>? = null,
    val readingPosition: ChatReadingPosition? = null,
    val tokenUsage: ChatTokenUsage = ChatTokenUsage(),
    val unfinishedReplyKey: String? = null,
) {
    val lastUserIndex: Int get() = backup.turns.indexOfLast { it.role == "user" }

    val hasUnfinishedReply: Boolean by lazy {
        unfinishedReplyKey != null &&
            backup.turns.lastOrNull()?.unfinishedReplyKey(backup.turns.lastIndex.toLong()) == unfinishedReplyKey
    }

    val validReadingPosition: ChatReadingPosition?
        get() = readingPosition.forHistory(backup.turns.size)

    val preferredReplySnapshot: ReplyCharacterCard? by lazy {
        backup.preferredReplyCharacterId?.let { id -> ReplyCharacterCard.from(backup.replyCharacterCards.getValue(id)) }
    }

    val savedReplyCharacters: List<ReplyCharacterCard> by lazy {
        backup.savedReplyCharacterIds.map { ReplyCharacterCard.from(backup.replyCharacterCards.getValue(it)) }
    }

    val speakerMentions by lazy { SpeakerMentions(savedReplyCharacters) }

    fun prompt(
        primary: WorldInfo? = backup.worldInfo,
        attachments: List<WorldInfo> = backup.additionalWorldBooks,
        promptCard: CharacterCard? = card,
    ) = backup.toChatPrompt(promptCard, primary, attachments)
}

internal class DesktopStorage(private val root: Path, keychainService: String = DESKTOP_KEYCHAIN_SERVICE) {
    private val backupKey = MacKeychainItem("automatic-library-backup", keychainService)
    private val localBackupDirectory = root.resolve("automatic-library-backups")
    val translations = LocalMessageTranslations(root.resolve("recent-translations.json"))
    val localBackups = LocalBackups(localBackupDirectory, backupKey::getOrCreate) {
        writeLibrary(it, draftFor = ::readDraft)
    }
    val openingTemplates = SavedOpeningTemplates(root.resolve("opening-templates"), ::publishedLibraries)
    val savedGenerationPresets = SavedGenerationPresets(root.resolve("generation-presets.json"), ::publishedLibraries)
    val savedWorldBooks = SavedWorldBooks(root.resolve("world-books.json"), ::publishedLibraries)
    val savedQuickPhrases = SavedQuickPhrases(root.resolve("quick-phrases.json"), ::publishedLibraries)
    val savedUserRoles = SavedUserRoles(root.resolve("user-roles.json"), ::publishedLibraries)
    val savedCharacters = SavedCharacterCards(root.resolve(SAVED_CARDS)) {
        publishedLibraries().map { it.resolve(SAVED_CARDS) }
    }

    private val newChatGenerationFile = root.resolve("new-chat-generation.json")
    private val lastOpenedChatFile = root.resolve("last-opened-chat")
    private val groupAssignmentsFile = root.resolve("chat-group-assignments.json")
    private val deletedStoryLinks = DeletedStoryLinks(root)

    private val readingPreferencesFile = root.resolve("reading-preferences")

    fun loadReadingPreferences(): ChatReadingPreferences = runCatching {
        Files.newInputStream(readingPreferencesFile).use {
            ChatReadingPreferences.decode(it.readBounded(128).decodeToString())
        }
    }.getOrDefault(ChatReadingPreferences())

    fun saveReadingPreferences(preferences: ChatReadingPreferences) {
        Files.createDirectories(root)
        writeAtomically(readingPreferencesFile) { it.write(preferences.encode().encodeToByteArray()) }
    }

    fun loadNewChatGeneration(): GenerationSettings = try {
        Files.newInputStream(newChatGenerationFile).use {
            readGenerationSettings(JSONObject(it.readBounded(4096).decodeToString()))
        }
    } catch (_: NoSuchFileException) {
        GenerationSettings()
    }

    fun saveNewChatGeneration(settings: GenerationSettings) {
        Files.createDirectories(root)
        writeAtomically(newChatGenerationFile) { it.write(settings.toJson().toString().encodeToByteArray()) }
    }

    fun lastOpenedChatId(): UUID? = runCatching {
        Files.newInputStream(lastOpenedChatFile).use { UUID.fromString(it.readBounded(36).decodeToString()) }
    }.getOrNull()

    fun recordOpenedChat(id: UUID) {
        writeAtomically(lastOpenedChatFile) { it.write(id.toString().encodeToByteArray()) }
    }

    fun lastMigratedChatIds(): Set<UUID> =
        readLastMigratedChatIds(publishedLibraries() + listOf(root)).mapTo(mutableSetOf(), UUID::fromString)

    fun recordImportedChats(ids: Set<UUID>) {
        // A lookup failure must not invalidate conversations already written to disk.
        runCatching { recordImportedChatIds(root, ids.map(UUID::toString), publishedLibraries()) }
    }

    fun list(): List<SessionSummary> {
        if (!root.exists()) return emptyList()
        val folders = directories(root)
        val restored = folders.filter { it.isPublishedLibrary() }.flatMap(::directories)
        val groups = readGroupAssignments()
        return (folders + restored).mapNotNull { path ->
            val id = runCatching { UUID.fromString(path.fileName.toString()) }.getOrNull()
            id?.let { runCatching { summary(it, path, groups) }.getOrNull() }
        }.sortedByDescending { it.updatedAt }
    }

    suspend fun findConversationMessages(ids: List<UUID>, term: String, bookmarkedOnly: Boolean = false): Map<UUID, MessageSearchMatch<Int>> {
        if (term.isEmpty() && !bookmarkedOnly) return emptyMap()
        val context = currentCoroutineContext()
        return buildMap {
            for (id in ids) {
                context.ensureActive()
                val match = try {
                    ChatBackups.findMessage(archive(id).toFile(), term, bookmarkedOnly)
                } catch (_: NoSuchFileException) {
                    continue
                }
                if (match != null) put(id, match)
            }
        }
    }

    suspend fun findConversationMessageMatches(id: UUID, term: String, bookmarkedOnly: Boolean = false) =
        ChatBackups.findMessages(archive(id).toFile(), term, bookmarkedOnly = bookmarkedOnly)

    fun open(id: UUID): DesktopSession {
        val backup = readArchive(id)
        return DesktopSession(
            summary(id) { backup }, backup, backup.originalCard?.let(CharacterCards::read), readModelOverride(id),
            readingPosition = readReadingPosition(id),
            tokenUsage = readTokenUsage(id),
            unfinishedReplyKey = readUnfinishedReplyKey(id),
        )
    }

    fun replyArchiveHash(id: UUID): String {
        val digest = MessageDigest.getInstance("SHA-256")
        DigestInputStream(Files.newInputStream(archive(id)), digest).use { it.transferTo(OutputStream.nullOutputStream()) }
        return HexFormat.of().formatHex(digest.digest())
    }

    fun loadUnfinishedRound(session: DesktopSession): UnfinishedReplyRound? = runCatching {
        val file = unfinishedRoundFile(session.summary.id)
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) return null
        val record = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS).use {
            it.readBounded(UnfinishedReplyRound.MAX_RECORD_BYTES).decodeToString()
        }
        val turns = session.backup.turns
        UnfinishedReplyRound.restore(record, turns.size, turns::getOrNull) { round ->
            runCatching { writeUnfinishedRound(session.summary.id, round?.encode()) }
        }
    }.getOrNull()

    fun writeUnfinishedRound(id: UUID, record: String?) {
        val file = unfinishedRoundFile(id)
        if (record == null) Files.deleteIfExists(file) else {
            writeAtomically(file) { it.write(record.encodeToByteArray()) }
        }
    }

    fun saveReplyCheckpoint(id: UUID, archiveHash: String, fragment: DesktopReplyFragment) {
        writeAtomically(replyCheckpointFile(id)) { it.write(fragment.encode(archiveHash)) }
    }

    fun discardReplyCheckpoint(id: UUID) {
        Files.deleteIfExists(replyCheckpointFile(id))
    }

    fun hasReplyCheckpoint(id: UUID): Boolean = Files.isRegularFile(replyCheckpointFile(id), LinkOption.NOFOLLOW_LINKS)

    @Synchronized
    fun recoverReply(id: UUID): DesktopSession? {
        val file = replyCheckpointFile(id)
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) return null
        val document = runCatching {
            Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS).use {
                JSONObject(it.readBounded(3 * 1024 * 1024).decodeToString(throwOnInvalidSequence = true))
            }
        }.getOrNull() ?: return null
        // An archive replacement invalidates any checkpoint from its previous contents.
        if (document.optString("archiveHash") != replyArchiveHash(id)) {
            runCatching { discardReplyCheckpoint(id) }
            return null
        }
        val fragment = runCatching { DesktopReplyFragment.read(document) }.getOrNull() ?: return null
        val session = open(id)
        val restored = saveReply(session, fragment.applyTo(session.backup), unfinished = true)
        runCatching { discardReplyCheckpoint(id) }
        val adjusted = session.validReadingPosition?.copy(messageCount = restored.backup.turns.size)
        if (adjusted != session.readingPosition) runCatching { writeReadingPosition(id, adjusted) }
        return restored.copy(readingPosition = adjusted)
    }

    fun create(
        backup: ChatBackup,
        restored: LibraryChat? = null,
        modelOverride: String? = null,
        branchSourceId: UUID? = null,
        group: String? = restored?.group,
        id: UUID = UUID.randomUUID(),
    ): DesktopSession {
        require(branchSourceId != id)
        val card = backup.originalCard?.let(CharacterCards::read)
        val title = backup.title ?: card?.name ?: suggestedConversationTitle(backup.turns)
        Files.createDirectories(root)
        Files.createDirectory(folder(id))
        try {
            writeTitle(id, title)
            if (modelOverride != null) writeModelOverride(id, modelOverride)
            if (branchSourceId != null) {
                writeAtomically(folder(id).resolve(BRANCH_SOURCE)) { it.write(branchSourceId.toString().encodeToByteArray()) }
            }
            if (group != null) writeInitialGroup(id, group)
            backup.draft?.let { writeDraft(id, it) }
            val position = backup.restoredReadingPosition(Int::toLong)
            val session = save(id, backup.copy(draft = null, readingMessageIndex = null), card, modelOverride)
                .copy(readingPosition = position)
            if (position != null) writeReadingPosition(id, position)
            if (restored == null) return session
            if (restored.archived) setArchived(session.summary, true)
            if (restored.pinned) setPinned(session.summary, true)
            Files.setLastModifiedTime(archive(id), FileTime.fromMillis(restored.updatedAt))
            return session.copy(summary = summary(id) { session.backup })
        } catch (failure: Exception) {
            Files.deleteIfExists(archiveMarker(id))
            Files.deleteIfExists(pinMarker(id))
            Files.deleteIfExists(modelFile(id))
            Files.deleteIfExists(titleFile(id))
            Files.deleteIfExists(folder(id).resolve(BRANCH_SOURCE))
            Files.deleteIfExists(folder(id).resolve(CHAT_GROUP))
            Files.deleteIfExists(draftFile(id))
            Files.deleteIfExists(readingPositionFile(id))
            Files.deleteIfExists(archive(id))
            Files.deleteIfExists(folder(id))
            throw failure
        }
    }

    fun save(session: DesktopSession, backup: ChatBackup): DesktopSession {
        val card = if (backup.originalCard === session.backup.originalCard) session.card
        else backup.originalCard?.let(CharacterCards::read)
        return save(session.summary.id, backup, card, session.modelOverride).copy(
            readingPosition = session.readingPosition,
            tokenUsage = session.tokenUsage,
            unfinishedReplyKey = session.unfinishedReplyKey,
        )
    }

    fun saveReply(session: DesktopSession, backup: ChatBackup, unfinished: Boolean): DesktopSession {
        val saved = save(session, backup)
        val turns = saved.backup.turns
        val key = if (unfinished) turns.lastOrNull()?.unfinishedReplyKey(turns.lastIndex.toLong()) else null
        val file = unfinishedReplyFile(session.summary.id)
        runCatching {
            if (key == null) Files.deleteIfExists(file)
            else writeAtomically(file) { it.write(key.encodeToByteArray()) }
        }
        return saved.copy(unfinishedReplyKey = key)
    }

    private fun readUnfinishedReplyKey(id: UUID): String? = runCatching {
        Files.newInputStream(unfinishedReplyFile(id), LinkOption.NOFOLLOW_LINKS).use {
            it.readBounded(128).decodeToString(throwOnInvalidSequence = true)
        }
    }.getOrNull()

    fun recordReplyUsage(session: DesktopSession, reply: ReplyUsageRecord): DesktopSession {
        val updated = session.tokenUsage.record(reply)
        try {
            writeAtomically(tokenUsageFile(session.summary.id)) { it.write(updated.encode().encodeToByteArray()) }
        } catch (_: IOException) {
            return session
        } catch (_: SecurityException) {
            return session
        }
        return session.copy(tokenUsage = updated)
    }

    private fun readTokenUsage(id: UUID): ChatTokenUsage {
        val value = runCatching {
            Files.newInputStream(tokenUsageFile(id), LinkOption.NOFOLLOW_LINKS).use {
                it.readBounded(8 * 1024).decodeToString(throwOnInvalidSequence = true)
            }
        }.getOrNull()
        return ChatTokenUsage.decode(value)
    }

    private fun save(id: UUID, backup: ChatBackup, card: CharacterCard?, modelOverride: String?): DesktopSession {
        val conversation = backup.copy(title = null).withReferencedReplyCards()
        export(archive(id), conversation, ChatExportFormat.Backup)
        return DesktopSession(summary(id) { conversation }, conversation, card, modelOverride)
    }

    fun rename(session: SessionSummary, title: String): SessionSummary {
        writeTitle(session.id, title)
        return session.copy(title = title)
    }

    @Synchronized
    fun moveToGroup(ids: Set<UUID>, group: String?) {
        check(ids.isNotEmpty() && ids.all { Files.isRegularFile(archive(it), LinkOption.NOFOLLOW_LINKS) })
        require(group == null || (group.isNotEmpty() && group == cleanConversationGroup(group)))
        val groups = readGroupAssignments()
        ids.forEach { groups.put(it.toString(), group ?: JSONObject.NULL) }
        writeGroupAssignments(groups)
    }

    // A single atomic write commits all assignments. Explicit null clears a group from an older sidecar.
    private fun readGroupAssignments(): JSONObject = try {
        JSONObject(Files.readString(groupAssignmentsFile))
    } catch (_: NoSuchFileException) {
        JSONObject()
    }

    private fun writeGroupAssignments(groups: JSONObject) =
        writeAtomically(groupAssignmentsFile) { it.write(groups.toString().encodeToByteArray()) }

    private fun writeInitialGroup(id: UUID, group: String) =
        writeAtomically(folder(id).resolve(CHAT_GROUP)) { it.write(group.encodeToByteArray(throwOnInvalidSequence = true)) }

    @Synchronized
    fun setArchived(session: SessionSummary, archived: Boolean): SessionSummary {
        val marker = archiveMarker(session.id)
        if (archived) writeAtomically(marker) {} else Files.deleteIfExists(marker)
        return session.copy(isArchived = archived)
    }

    @Synchronized
    fun archiveSelected(sessions: List<SessionSummary>, archived: Boolean): List<SessionSummary> =
        sessions.mapNotNull { session ->
            try {
                if (Files.isRegularFile(archive(session.id), LinkOption.NOFOLLOW_LINKS)) setArchived(session, archived)
                else null
            } catch (_: IOException) {
                null
            } catch (_: SecurityException) {
                null
            }
        }

    @Synchronized
    fun setPinned(session: SessionSummary, pinned: Boolean): SessionSummary {
        val marker = pinMarker(session.id)
        if (pinned) writeAtomically(marker) {} else Files.deleteIfExists(marker)
        return session.copy(isPinned = pinned)
    }

    @Synchronized
    fun deleteArchived(id: UUID): Boolean {
        val session = folder(id)
        check(Files.isDirectory(session, LinkOption.NOFOLLOW_LINKS))
        check(Files.isRegularFile(session.resolve(".archived"), LinkOption.NOFOLLOW_LINKS))
        val pending = root.resolve(DELETION_PREFIX + id)
        check(!Files.exists(pending, LinkOption.NOFOLLOW_LINKS))
        deletedStoryLinks.record(id.toString(), readBranchSource(session)?.toString())
        // Remove the conversation from the list in one move, then clean its files.
        try {
            Files.move(session, pending, StandardCopyOption.ATOMIC_MOVE)
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(session, pending)
        }
        runCatching {
            val groups = readGroupAssignments()
            if (groups.remove(id.toString()) != null) writeGroupAssignments(groups)
        }
        return cleanDeletedConversation(pending)
    }

    fun deletedStorySources(): Map<UUID, UUID> = deletedStoryLinks.load().entries.associate { (id, source) ->
        UUID.fromString(id) to UUID.fromString(source)
    }

    @Synchronized
    fun finishPendingDeletions() {
        if (!root.exists()) return
        val pending = Files.list(root).use { children ->
            children.filter { path ->
                val name = path.fileName.toString()
                val suffix = name.removePrefix(DELETION_PREFIX)
                name.startsWith(DELETION_PREFIX) &&
                    runCatching { UUID.fromString(suffix).toString() == suffix }.getOrDefault(false)
            }.toList()
        }
        pending.forEach { cleanDeletedConversation(it) }
    }

    private fun cleanDeletedConversation(path: Path): Boolean = runCatching {
        translations.remove(path.fileName.toString().removePrefix(DELETION_PREFIX))
        // Files.walk skips symlink targets by default.
        val entries = Files.walk(path).use { it.sorted(Comparator.reverseOrder()).toList() }
        entries.forEach { Files.deleteIfExists(it) }
    }.isSuccess

    fun export(file: Path, backup: ChatBackup, format: ChatExportFormat, options: SillyTavernExportOptions = SillyTavernExportOptions()) {
        val labels = TranscriptExportLabels(
            title = tr("Free chat", "自由聊天"),
            user = tr("You", "你"),
            assistant = tr("Assistant", "助手"),
            image = tr("Image attached", "已添加的图片"),
            language = java.util.Locale.getDefault().toLanguageTag(),
        )
        writeAtomically(file) {
            ChatExports.write(
                it, backup, format, labels,
                includeSillyTavernMemory = options.includeMemory,
                includeSillyTavernAuthorNote = options.includeAuthorNote,
                includeSillyTavernPromptOverrides = options.includePromptOverrides,
            )
        }
    }

    suspend fun worldInfoSources(excluding: UUID): List<WorldInfoSource> {
        val context = currentCoroutineContext()
        return list().filter { it.id != excluding }.sortedBy { it.isArchived }.mapNotNull { session ->
            context.ensureActive()
            val name = runCatching { ChatBackups.worldInfoName(archive(session.id).toFile()) }.getOrNull()
                ?: return@mapNotNull null
            WorldInfoSource(session.id.toString(), sessionTitle(session), name, session.isArchived)
        }
    }

    fun readWorldInfo(id: UUID, attachedName: String? = null): WorldInfo? =
        ChatBackups.readWorldInfo(archive(id).toFile(), attachedName)

    fun exportChatImage(file: Path, image: ChatImage) {
        writeAtomically(file) { it.write(image.jpeg()) }
    }

    fun exportWorldInfo(file: Path, world: WorldInfo) {
        writeAtomically(file) { it.write(world.original) }
    }

    suspend fun exportChatbox(file: Path, chatIds: Set<UUID>, options: ChatboxExportOptions) {
        val chats = list().filter { it.id in chatIds }
        require(chats.isNotEmpty() && chats.size == chatIds.size)
        val index = chats.map { LibraryChat(it.updatedAt, it.isArchived, it.isPinned) }
        writeAtomically(file) { output ->
            ChatboxExport.write(output, index, options, tr("Free chat", "自由聊天")) { position ->
                val chat = chats[position]
                readArchive(chat.id).copy(title = chat.title)
            }
        }
    }

    suspend fun exportLibrary(
        file: Path,
        chatIds: Set<UUID>? = null,
        draftFor: ((UUID) -> ChatDraft?)? = null,
        libraryItemsOnly: Boolean = false,
    ) {
        writeAtomically(file) { output -> require(writeLibrary(output, chatIds, draftFor, libraryItemsOnly)) }
    }

    suspend fun exportBackupVersion(file: Path, write: suspend (OutputStream) -> Unit) {
        val absolute = file.toAbsolutePath()
        val destination = absolute.parent.toRealPath().resolve(absolute.fileName)
        require(!destination.startsWith(localBackupDirectory.toRealPath()))
        writeAtomically(destination) { write(it) }
    }

    suspend fun writeLibrary(
        output: OutputStream,
        chatIds: Set<UUID>? = null,
        draftFor: ((UUID) -> ChatDraft?)? = null,
        libraryItemsOnly: Boolean = false,
    ): Boolean {
        require(!libraryItemsOnly || chatIds == null)
        val sessions = when {
            libraryItemsOnly -> emptyList()
            chatIds == null -> list()
            else -> list().filter { it.id in chatIds }
                .also { require(it.isNotEmpty() && it.size == chatIds.size) }
        }
        val positions = sessions.mapIndexed { index, session -> session.id to index }.toMap()
        val deletedSources = deletedStorySources()
        val index = sessions.map {
            val source = survivingStorySource(it.branchSourceId, deletedSources, positions::containsKey)
            LibraryChat(it.updatedAt, it.isArchived, it.isPinned, source?.let(positions::get), it.chatGroup)
        }
        val cards = if (chatIds == null) savedCharacters.ids() else emptyList()
        val roles = if (chatIds == null) savedUserRoles.load() else UserRoleLibrary()
        val presets = if (chatIds == null) savedGenerationPresets.load() else emptyList()
        val books = if (chatIds == null) savedWorldBooks.load() else emptyList()
        val phrases = if (chatIds == null) savedQuickPhrases.load() else emptyList()
        val templates = if (chatIds == null) openingTemplates.list() else emptyList()
        if (index.isEmpty() && cards.isEmpty() && roles.roles.isEmpty() &&
            presets.isEmpty() && books.isEmpty() && phrases.isEmpty() && templates.isEmpty()
        ) return false
        ChatLibrary.write(
            output, index,
            savedCardCount = cards.size,
            cardAt = { savedCharacters.read(cards[it]) },
            userRoleLibrary = roles,
            generationPresets = presets,
            savedWorldBooks = books,
            quickPhrases = phrases,
            openingTemplateIds = templates.map { it.id },
            openingTemplateAt = { id ->
                currentCoroutineContext().ensureActive()
                openingTemplates.read(id)
            },
            favoriteCardPositions = cards.indices.filterTo(mutableSetOf()) { savedCharacters.isFavorite(cards[it]) },
        ) { position ->
            currentCoroutineContext().ensureActive()
            val session = sessions[position]
            val chat = readArchive(session.id)
            val readingIndex = readReadingPosition(session.id).forHistory(chat.turns.size)?.messageKey?.toInt()
            val backup = chat.copy(title = session.title, readingMessageIndex = readingIndex)
            if (draftFor == null) backup else backup.withDraftForExport(draftFor(session.id))
        }
        return true
    }

    suspend fun restoreLibrary(
        source: InputStream,
        overview: LibraryBackupOverview? = null,
        task: LibraryRestoreTask? = null,
        verifySourceEnd: Boolean = false,
        selectedChats: Set<Int>? = null,
        expectedSourceHash: String? = null,
        libraryItemsOnly: Boolean = false,
        selectedItems: LibraryItemRestoreSelection? = null,
    ): Set<UUID> {
        Files.createDirectories(root)
        val staging = Files.createTempDirectory(root, ".library-restore-")
        try {
            val stagedStorage = DesktopStorage(staging)
            val restoredIds = mutableMapOf<Int, UUID>()
            fun restoreId(position: Int) = restoredIds.getOrPut(position, UUID::randomUUID)
            val restoreCard = savedCharacters.restoredCardWriter { stagedStorage.savedCharacters }
            val restoreTemplate = openingTemplates.restoredTemplateWriter { staging }
            val imported = ChatLibrary.read(
                task?.checkedInput(source) ?: source,
                restoreCard = { bytes, favorite ->
                    currentCoroutineContext().ensureActive()
                    restoreCard(bytes, favorite)
                    task?.entryProcessed()
                },
                expectedOverview = overview,
                verifySourceEnd = verifySourceEnd,
                selectedChats = selectedChats,
                expectedSourceHash = expectedSourceHash,
                libraryItemsOnly = libraryItemsOnly,
                selectedItems = selectedItems,
                restoreTemplate = { id, template ->
                    currentCoroutineContext().ensureActive()
                    restoreTemplate(id, template)
                    task?.entryProcessed()
                },
            ) { position, record, backup ->
                currentCoroutineContext().ensureActive()
                stagedStorage.create(
                    backup, record, branchSourceId = record.branchSourceIndex?.let(::restoreId), id = restoreId(position),
                )
                task?.entryProcessed()
            }
            currentCoroutineContext().ensureActive()
            val rolesAdded = savedUserRoles.stageRestore(imported.userRoleLibrary) { staging }
            val presetsAdded = savedGenerationPresets.stageRestore(imported.generationPresets) { staging }
            val booksAdded = savedWorldBooks.stageRestore(imported.savedWorldBooks) { staging }
            val phrasesAdded = savedQuickPhrases.stageRestore(imported.quickPhrases) { staging }
            task?.beginSaving()
            if (imported.chatCount == 0 && stagedStorage.savedCharacters.ids().isEmpty() &&
                !rolesAdded && !presetsAdded && !booksAdded && !phrasesAdded &&
                stagedStorage.openingTemplates.list().isEmpty()
            ) return emptySet()
            if (restoredIds.isNotEmpty()) {
                stageRestoredChatIds(staging, restoredIds.values.map(UUID::toString), publishedLibraries() + listOf(root))
            }
            val published = root.resolve("library-" + UUID.randomUUID())
            try {
                Files.move(staging, published, StandardCopyOption.ATOMIC_MOVE)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(staging, published)
            }
            return restoredIds.values.toSet()
        } finally {
            staging.toFile().deleteRecursively()
        }
    }

    private inline fun writeAtomically(file: Path, write: (OutputStream) -> Unit) {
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

    fun readOriginalCard(id: UUID, portraitOnly: Boolean = false): ByteArray? =
        ChatBackups.readOriginalCard(archive(id).toFile(), portraitOnly)

    private fun readingPositionFile(id: UUID): Path = folder(id).resolve("reading-position")

    private fun readReadingPosition(id: UUID): ChatReadingPosition? = runCatching {
        Files.newInputStream(readingPositionFile(id)).use { ChatReadingPosition.decode(it.readBounded(128).decodeToString()) }
    }.getOrNull()

    fun readingPositionExcerpt(id: UUID): String? {
        val position = readReadingPosition(id) ?: return null
        return ChatBackups.readReadingExcerpt(archive(id).toFile(), position)
    }

    suspend fun chatsWithReadingPositions(ids: Set<UUID>): Set<UUID> {
        val context = currentCoroutineContext()
        return ids.filterTo(mutableSetOf()) { id ->
            context.ensureActive()
            readReadingPosition(id) != null
        }
    }

    @Synchronized
    fun writeReadingPosition(id: UUID, position: ChatReadingPosition?) {
        val directory = folder(id)
        if (!Files.isDirectory(directory)) return
        val file = readingPositionFile(id)
        if (position == null) Files.deleteIfExists(file)
        else writeAtomically(file) { it.write(position.encode().encodeToByteArray()) }
    }

    fun readDraft(id: UUID): ChatDraft? = try {
        Files.newInputStream(draftFile(id)).use {
            ChatDraft.decode(it.readBounded(MAX_ENCODED_CHAT_DRAFT_BYTES).decodeToString())
        }
    } catch (_: NoSuchFileException) {
        null
    }

    suspend fun chatsWithDrafts(sessions: List<SessionSummary>): Set<UUID> {
        val context = currentCoroutineContext()
        return buildSet {
            for (session in sessions) {
                context.ensureActive()
                val id = session.id
                val hasDraft = runCatching {
                    val draft = readDraft(id)
                    draft != null && draft.hasContent && draft.matches(ChatBackups.lastUserTurnIndex(archive(id).toFile()))
                }.getOrDefault(false)
                if (hasDraft) add(id)
            }
        }
    }

    fun writeDraft(id: UUID, draft: ChatDraft) {
        val file = draftFile(id)
        if (draft.isEmpty) Files.deleteIfExists(file)
        else writeAtomically(file) { it.write(draft.encode().encodeToByteArray()) }
    }

    private fun readModelOverride(id: UUID): String? = try {
        Files.newInputStream(modelFile(id)).use { it.readBounded(128).decodeToString() }
    } catch (_: NoSuchFileException) {
        null
    }

    fun writeModelOverride(id: UUID, modelOverride: String?) {
        val file = modelFile(id)
        if (modelOverride == null) Files.deleteIfExists(file)
        else writeAtomically(file) { it.write(modelOverride.encodeToByteArray()) }
    }

    private fun summary(
        id: UUID,
        directory: Path = folder(id),
        groups: JSONObject = readGroupAssignments(),
        load: () -> ChatBackup = { ChatBackups.read(Files.newInputStream(directory.resolve("conversation.zip"))) },
    ): SessionSummary {
        val updatedAt = Files.getLastModifiedTime(directory.resolve("conversation.zip")).toMillis()
        val titlePath = directory.resolve("title.txt")
        val title = Files.readString(titlePath).ifBlank {
            val suggestion = suggestedConversationTitle(load().turns)
            // Older free chats have an empty title file. The message archive remains authoritative.
            if (suggestion.isNotEmpty()) runCatching { writeAtomically(titlePath) { it.write(suggestion.encodeToByteArray()) } }
            suggestion
        }
        return SessionSummary(
            id, title, updatedAt,
            isArchived = directory.resolve(".archived").exists(),
            isPinned = directory.resolve(".pinned").exists(),
            branchSourceId = readBranchSource(directory)?.takeUnless { it == id },
            chatGroup = if (groups.has(id.toString())) groups.opt(id.toString()) as? String else readInitialGroup(directory),
        )
    }

    private fun readInitialGroup(directory: Path): String? = runCatching {
        Files.newInputStream(directory.resolve(CHAT_GROUP)).use { source ->
            source.readBounded(320).decodeToString(throwOnInvalidSequence = true)
                .takeIf { it.isNotEmpty() && it == cleanConversationGroup(it) }
        }
    }.getOrNull()

    private fun readBranchSource(directory: Path): UUID? = runCatching {
        Files.newInputStream(directory.resolve(BRANCH_SOURCE)).use { source ->
            val value = source.readBounded(36).decodeToString()
            UUID.fromString(value).takeIf { it.toString() == value }
        }
    }.getOrNull()

    private fun writeTitle(id: UUID, title: String) = writeAtomically(titleFile(id)) { it.write(title.encodeToByteArray()) }
    private fun readArchive(id: UUID) = ChatBackups.read(Files.newInputStream(archive(id)))
    private fun titleFile(id: UUID) = folder(id).resolve("title.txt")
    private fun draftFile(id: UUID) = folder(id).resolve("draft.txt")
    private fun modelFile(id: UUID) = folder(id).resolve("model.txt")
    private fun archiveMarker(id: UUID) = folder(id).resolve(".archived")
    private fun pinMarker(id: UUID) = folder(id).resolve(".pinned")
    private fun archive(id: UUID) = folder(id).resolve("conversation.zip")
    private fun tokenUsageFile(id: UUID) = folder(id).resolve("token-usage.json")
    private fun replyCheckpointFile(id: UUID) = folder(id).resolve("reply-recovery.json")
    private fun unfinishedReplyFile(id: UUID) = folder(id).resolve("unfinished-reply")

    private fun unfinishedRoundFile(id: UUID) = folder(id).resolve("unfinished-round.json")
    private fun folder(id: UUID): Path {
        val direct = root.resolve(id.toString())
        if (direct.exists() || !root.exists()) return direct
        return directories(root).asSequence().filter { it.isPublishedLibrary() }
            .map { it.resolve(id.toString()) }.firstOrNull { it.exists() } ?: direct
    }

    private fun directories(parent: Path): List<Path> =
        Files.list(parent).use { stream -> stream.filter { it.isDirectory() }.toList() }

    private fun publishedLibraries(): List<Path> =
        if (root.exists()) directories(root).filter { it.isPublishedLibrary() } else emptyList()

    private fun Path.isPublishedLibrary(): Boolean = fileName.toString().startsWith("library-")

    private companion object {
        const val BRANCH_SOURCE = "branch-source.txt"
        private const val CHAT_GROUP = "chat-group.txt"
        const val DELETION_PREFIX = ".deleting-"
        const val SAVED_CARDS = ".saved-characters"
    }
}
