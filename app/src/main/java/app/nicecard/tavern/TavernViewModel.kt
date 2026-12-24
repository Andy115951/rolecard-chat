package app.nicecard.tavern

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Process
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.util.AtomicFile
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import java.io.File
import java.util.Locale

internal data class ActiveChat(
    val conversation: Conversation,
    val card: CharacterCard?,
    val messages: List<Message>,
    val replyVariants: Map<Long, List<ReplyVersion>>,
    val worldInfo: WorldInfo? = null,
    val openingMessage: ChatOpeningMessage<Long>? = null,
    val readingPosition: ChatReadingPosition? = null,
    val preferredReplySnapshot: ReplyCharacterCard? = null,
    val savedReplyCharacters: List<ReplyCharacterCard> = emptyList(),
    val additionalWorldBooks: List<WorldInfo> = emptyList(),
    val unfinishedReplyKey: String? = null,
) {
    val alternatives = replyVariants.mapValues { (_, replies) -> replies.map { it.content } }
    val replyRoundOrder: List<String> get() = decodeReplyRoundOrder(conversation.replyRoundOrder)
    val authorNote: AuthorNote? = decodeAuthorNote(conversation.authorNoteJson)
    val promptOverrides = decodeChatPromptOverrides(conversation.promptOverridesJson)
    val speakerMentions = SpeakerMentions(savedReplyCharacters)

    val lastUserIndex: Int get() = messages.indexOfLast { it.role == "user" }

    val lastAssistantMessage: Message? get() = messages.lastOrNull()?.takeIf { it.role == "assistant" }

    val hasUnfinishedReply: Boolean by lazy {
        unfinishedReplyKey != null && lastAssistantMessage?.let {
            it.toTurn().unfinishedReplyKey(it.id)
        } == unfinishedReplyKey
    }

    val latestReply: Message?
        get() = lastAssistantMessage?.takeIf { messages.size > 1 }

    fun prompt(
        primary: WorldInfo? = worldInfo,
        attachments: List<WorldInfo> = additionalWorldBooks,
        promptCard: CharacterCard? = card,
    ) = ChatPrompt(
        card = promptCard,
        userName = conversation.userName,
        worldInfo = primary?.lore,
        worldInfoName = primary?.name,
        memory = conversation.memory,
        userPersona = conversation.userPersona,
        historyLength = HistoryLength.fromId(conversation.historyLength),
        replyInstructions = conversation.replyInstructions,
        authorNote = authorNote,
        promptOverrides = promptOverrides,
        additionalWorldBooks = attachments.forPromptAlongside(primary),
    )

    fun backupAlternatives(upTo: List<Message> = messages): Map<Int, List<String>> =
        upTo.mapIndexedNotNull { index, message -> alternatives[message.id]?.let { index to it } }.toMap()

    fun backupAlternativeSpeakers(upTo: List<Message> = messages): Map<Int, List<String?>> =
        upTo.mapIndexedNotNull { index, message ->
            replyVariants[message.id]?.map { it.speakerName }
                ?.takeIf { names -> names.any { it != message.speakerName } }?.let { index to it }
        }.toMap()

    fun backupAlternativeCharacterIds(upTo: List<Message>): Map<Int, List<String?>> =
        upTo.mapIndexedNotNull { index, message ->
            replyVariants[message.id]?.map(ReplyVersion::replyCharacterId)
                ?.takeIf { ids -> ids.any { it != message.replyCharacterId } }?.let { index to it }
        }.toMap()
}

internal data class CardImport(
    val bytes: ByteArray,
    val card: CharacterCard,
    val initialRole: UserRole = UserRole(),
    val openingRole: UserRole = initialRole,
    val canSaveToLibrary: Boolean = false,
    val savedToLibrary: Boolean = false,
    val setup: ChatBackup? = null,
    val modelOverride: String? = null,
    val openingSettings: OpeningChatSettings? = null,
)

internal enum class SendAction(val previewAction: ChatPreviewAction?) {
    Send(ChatPreviewAction.Send),
    AddWithoutReply(null),
    Retry(ChatPreviewAction.Retry),
    Next(ChatPreviewAction.Next),
    Regenerate(ChatPreviewAction.Regenerate),
    Continue(ChatPreviewAction.Continue);

    val generation: ChatGeneration get() = previewAction?.generation ?: ChatGeneration.Normal
}

internal data class PendingSend(
    val chatId: String,
    val action: SendAction,
    val round: List<ReplyRoundSpeaker>?,
    val resumingRound: Boolean,
    val failedModel: ConnectionId? = null,
    @param:StringRes val failureMessage: Int? = null,
    val retryAction: SendAction? = null,
)

internal data class PendingLibraryRestore(
    val uri: Uri?,
    val filename: String?,
    val overview: LibraryBackupOverview,
    val migration: PreparedChatMigration? = null,
    val localVersion: LocalBackupVersion? = null,
    val selection: LibraryRestoreSelection? = null,
    val libraryItemsOnly: Boolean = migration == null && overview.chatCount == 0 && overview.hasLibraryItems,
    val selectionSourceId: String = UUID.randomUUID().toString(),
    val itemInventory: LibraryItemInventory? = null,
    val itemSelection: LibraryItemRestoreSelection? = null,
) {
    val selectedChats: Set<Int>? get() = selection?.positions
}

private fun Int?.isGenerationReplyError(): Boolean = when (this) {
    R.string.error_context_length, R.string.error_request_size,
    R.string.error_generation_rejected, R.string.error_output_limit -> true
    else -> false
}

internal data class ChatReplyFeedback(
    val error: Int,
    val retryAction: SendAction?,
    val pendingReplyRecovery: PendingSend?,
)

internal data class TavernState(
    val conversations: List<Conversation> = emptyList(),
    val lastOpenedChatId: String? = null,
    val deletedStorySources: Map<String, String> = emptyMap(),
    val draftChats: Set<String> = emptySet(),
    val active: ActiveChat? = null,
    val restoringOpenChat: Boolean = false,
    val imported: CardImport? = null,
    val libraryRestore: PendingLibraryRestore? = null,
    val libraryRestoreTask: LibraryRestoreTask? = null,
    val restoringLibrary: Boolean = false,
    val libraryRestoreHidden: Boolean = false,
    val libraryRestoreFailed: Boolean = false,
    val lastMigratedChatIds: Set<String> = emptySet(),
    val libraryRestoreNotice: LibraryRestoreNotice? = null,
    val chatImportPreview: ChatImportPreview? = null,
    val chatImportBatch: ChatImportBatch<Uri>? = null,
    val chatImportResult: ChatImportResult<String>? = null,
    val sharedCardLink: HttpUrl? = null,
    val userRoleLibrary: UserRoleLibrary = UserRoleLibrary(),
    val savedQuickPhrases: List<QuickPhrase> = emptyList(),
    val showConnection: Boolean = false,
    val connectionChatId: String? = null,
    val profiles: ConnectionProfiles = ConnectionProfiles(),
    val newChatGeneration: GenerationSettings = GenerationSettings(),
    val connectionTest: ConnectionTest? = null,
    val pendingSend: PendingSend? = null,
    val modelRecovery: PendingSend? = null,
    val archiveMove: ChatArchiveMove<String>? = null,
    val messageBranchNotice: MessageBranchNotice<String, Long>? = null,
    val nextReplyCharacter: NextReplyCharacter<String>? = null,
    val replyingSpeaker: String? = null,
    val replyChat: ActiveChat? = null,
    val backgroundReplyFeedback: Map<String, ChatReplyFeedback> = emptyMap(),
    val replyRetryAction: SendAction? = null,
    val pendingReplyRecovery: PendingSend? = null,
    val unfinishedReplyRounds: Map<String, UnfinishedReplyRound> = emptyMap(),
    val draft: String = "",
    val draftImages: List<ChatImage> = emptyList(),
    val pendingDraftImages: PendingDraftImages<String>? = null,
    val imageSaving: Boolean = false,
    val streaming: Boolean = false,
    val thinking: Boolean = false,
    val committingMessage: Boolean = false,
    val partial: String = "",
    val working: Boolean = true,
    val exporting: Boolean = false,
    @param:StringRes val fileNotice: Int? = null,
    val characterLibraryRevision: Int = 0,
    val cardImport: CardImportStatus? = null,
    val lastAddedCharacterIds: Set<String> = emptySet(),
    val hasSavedCharacters: Boolean = false,
    val openingTemplates: List<OpeningTemplateSummary> = emptyList(),
    val hasSavedGenerationPresets: Boolean = false,
    val hasSavedWorldBooks: Boolean = false,
    val defaultWorldBook: SavedWorldBook? = null,
    val groupOpeningSettings: OpeningChatSettings? = null,
    val freeOpeningSettings: OpeningChatSettings? = null,
    val templateOpeningSettings: OpeningChatSettings? = null,
    @param:StringRes val error: Int? = null,
    @param:StringRes val notice: Int? = null,
) {
    val savedUserRoles: List<UserRole> get() = userRoleLibrary.roles
    val hasSavedOpeningTemplates: Boolean get() = openingTemplates.isNotEmpty()

    val replyingHere: Boolean get() = replyChat?.conversation?.id?.let { it == active?.conversation?.id } == true
    val canSwitchChats: Boolean get() = !working && !committingMessage
    val writingBackup: Boolean get() = exporting || restoringLibrary
    val addingDraftImagesHere: Boolean get() = pendingDraftImages?.chatId?.let { it == active?.conversation?.id } == true
    val canModifyChats: Boolean get() = canSwitchChats && !streaming && !writingBackup && !addingDraftImagesHere
    val hasDraft: Boolean get() = draft.isNotBlank() || draftImages.isNotEmpty()
    private val recoveryInCurrentChat: PendingSend?
        get() = pendingReplyRecovery?.takeIf { it.chatId == active?.conversation?.id && it.failedModel == connection?.id }
    val recoverableModelReply: PendingSend?
        get() = recoveryInCurrentChat?.takeIf { it.failureMessage == error && !it.failureMessage.isGenerationReplyError() }
    val generationReplyRecovery: PendingSend?
        get() = recoveryInCurrentChat?.takeIf {
            it.failureMessage.isGenerationReplyError() && (error == it.failureMessage || error == R.string.error_generation_save)
        }
    val hasAlternativeReplyModel: Boolean
        get() = recoverableModelReply?.let { pending ->
            profiles.entries.any { it.id != pending.failedModel }
        } == true
    val canContinueWithAnotherModel: Boolean
        get() = recoverableModelReply?.action == SendAction.Continue && hasAlternativeReplyModel

    fun withDraft(id: String, draft: ChatDraft?): TavernState {
        val present = draft?.hasContent == true
        val revised = when {
            present == (id in draftChats) -> draftChats
            present -> draftChats + id
            else -> draftChats - id
        }
        val pending = pendingDraftImages?.let {
            if (it.chatId == id && draft != null) it.copy(draft = draft) else it
        }
        return if (active?.conversation?.id == id) copy(
            draft = draft?.text.orEmpty(), draftImages = draft?.images.orEmpty(), draftChats = revised, pendingDraftImages = pending,
        ) else copy(draftChats = revised, pendingDraftImages = pending)
    }

    fun withReplyChat(updated: ActiveChat): TavernState {
        val opened = active?.takeIf { it.conversation.id == updated.conversation.id }
        val view = opened ?: replyChat ?: updated
        val chat = updated.copy(readingPosition = view.readingPosition, openingMessage = null)
        return copy(
            active = if (opened == null) active else chat.copy(openingMessage = opened.openingMessage),
            replyChat = chat.takeIf { streaming },
        )
    }

    val temporaryReplySnapshot: ReplyCharacterCard? get() =
        nextReplyCharacter?.takeIf { it.chatId == active?.conversation?.id }?.snapshot
    val nextReplySnapshot: ReplyCharacterCard? get() = temporaryReplySnapshot ?: active?.preferredReplySnapshot
    val nextSpeaker: CharacterCard? get() = nextReplySnapshot?.card
    private val unansweredMessage: String?
        get() = active?.messages?.lastOrNull()?.takeIf { it.role == "user" && !it.excludedFromContext }?.content

    fun needsSpeakerChoice(action: ChatPreviewAction): Boolean =
        temporaryReplySnapshot == null && active?.speakerMentions?.isAmbiguousFor(action, draft, unansweredMessage) == true

    fun replySnapshotFor(action: ChatPreviewAction, draft: String = this.draft): ReplyCharacterCard? {
        val chat = active ?: return null
        return temporaryReplySnapshot ?: chat.speakerMentions.targetFor(action, draft, unansweredMessage) ?: chat.preferredReplySnapshot
    }
    val usingPreferredSpeaker: Boolean get() = temporaryReplySnapshot == null && active?.preferredReplySnapshot != null
    val modelOverride: String? get() = active?.conversation?.modelOverride
    val connection: ModelConnection? get() = profiles.forChat(modelOverride)
    val requestPreviewSource: RequestPreviewSource<ActiveChat>
        get() = RequestPreviewSource(active, draft, draftImages, temporaryReplySnapshot, connection)
    val configurationProfile: ModelConnection? get() = if (connectionChatId == null) profiles.active else connection ?: profiles.active
}

internal class TavernViewModel(private val app: Application, savedState: SavedStateHandle) : AndroidViewModel(app) {
    private companion object {
        const val OPEN_CHAT_STATE = "open-chat"
        const val CHAT_ID = "chat-id"
    }
    private val storage = ChatStorage(app)
    private val savedCharacters = storage.savedCharacters
    private val savedUserRoles = storage.savedUserRoles
    private val connections = ConnectionStore(app)
    val localBackups = AndroidBackups.get(app)
    private val modelClient = ModelClient()
    private val cardDownloads = CardDownloadClient()
    private val savedOpenChatId = savedState.get<Bundle>(OPEN_CHAT_STATE)?.getString(CHAT_ID)
    private val mutable = MutableStateFlow(TavernState(restoringOpenChat = savedOpenChatId != null))
    val ui = mutable.asStateFlow()
    private var reply: Job? = null
    private var testingConnection: Job? = null
    private val pendingChatImage = AtomicFile(File(app.noBackupFilesDir, "pending-chat-image.jpg"))
    private val migrationCache = File(app.cacheDir, "silly-tavern-imports")

    init {
        savedState.setSavedStateProvider(OPEN_CHAT_STATE) {
            val current = ui.value
            Bundle().apply {
                putString(CHAT_ID, current.active?.conversation?.id ?: savedOpenChatId.takeIf { current.restoringOpenChat })
            }
        }
        viewModelScope.launch {
            try {
                val enabled = localBackups.refresh().enabled
                AndroidBackups.schedule(app, enabled)
                if (enabled) localBackups.create()
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                setError(R.string.error_local_backup)
            }
        }
        viewModelScope.launch {
            storage.draftWriteFailures.collect {
                mutable.update { it.copy(fileNotice = R.string.error_chat_draft) }
            }
        }
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    migrationCache.listFiles()?.forEach { it.delete() }
                    storage.finishPendingDeletions()
                    storage.loadRestoredCardBatches()
                    storage.fillMissingTitles()
                    val conversations = storage.dao.conversations()
                    val deletedStorySources = storage.deletedStorySources()
                    val hasSavedCharacters = savedCharacters.ids().isNotEmpty()
                    val draftChats = storage.chatsWithDrafts(conversations)
                    val migrated = storage.lastMigratedChatIds()
                    val lastOpened = storage.lastOpenedChatId()
                    mutable.update {
                        it.copy(
                            conversations = conversations, hasSavedCharacters = hasSavedCharacters, deletedStorySources = deletedStorySources,
                            draftChats = draftChats, lastMigratedChatIds = migrated, lastOpenedChatId = lastOpened,
                        )
                    }
                }
                try {
                    refreshOpeningTemplateList()
                } catch (failure: Exception) {
                    if (failure is CancellationException) throw failure
                    setError(R.string.error_opening_templates)
                }
                try {
                    val roles = withContext(Dispatchers.IO) { savedUserRoles.load() }
                    mutable.update { it.copy(userRoleLibrary = roles) }
                } catch (failure: Exception) {
                    if (failure is CancellationException) throw failure
                    setError(R.string.error_saved_roles)
                }
                try {
                    val profiles = withContext(Dispatchers.IO) { connections.load() }
                    mutable.update { it.copy(profiles = profiles) }
                } catch (failure: Exception) {
                    if (failure is CancellationException) throw failure
                    setError(R.string.error_load_connection)
                }
                try {
                    loadGenerationPresets()
                } catch (failure: Exception) {
                    if (failure is CancellationException) throw failure
                    setError(R.string.generation_presets_error)
                }
                try {
                    loadSavedWorldBooks()
                } catch (failure: Exception) {
                    if (failure is CancellationException) throw failure
                    setError(R.string.error_saved_world_books)
                }
                try {
                    loadQuickPhrases()
                } catch (failure: Exception) {
                    if (failure is CancellationException) throw failure
                    setError(R.string.error_quick_phrases)
                }
                try {
                    val generation = withContext(Dispatchers.IO) { storage.loadNewChatGeneration() }
                    mutable.update { it.copy(newChatGeneration = generation) }
                } catch (failure: Exception) {
                    if (failure is CancellationException) throw failure
                    setError(R.string.error_load_new_chat_generation)
                }
                if (savedOpenChatId != null && ui.value.conversations.any { it.id == savedOpenChatId }) {
                    openChat(savedOpenChatId)
                }
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                setError(R.string.error_storage)
            } finally {
                mutable.update { it.copy(working = false, restoringOpenChat = false) }
            }
        }
    }

    fun cardFile(conversation: Conversation): File? =
        if (conversation.isPlain) null else storage.originalCard(conversation)

    fun cardFormat(conversation: Conversation): CardFormat = if (conversation.isPng) CardFormat.Png else {
        runCatching { CharacterCards.format(storage.originalCard(conversation)) }.getOrDefault(CardFormat.Json)
    }

    fun importCard(uri: Uri) = work(R.string.error_import) {
        val imported = withContext(Dispatchers.IO) { readCard(uri) }
        prepareCharacterChat(imported, showPreview = true)
    }

    fun pasteCard(text: CharSequence?, onPreview: () -> Unit) = work(R.string.error_paste_card) {
        val imported = withContext(Dispatchers.Default) {
            val (bytes, card) = CharacterCards.readPastedJson(requireNotNull(text))
            CardImport(bytes, card, canSaveToLibrary = true)
        }
        prepareCharacterChat(imported, showPreview = true)
        onPreview()
    }

    fun downloadCard(url: HttpUrl, onPreview: () -> Unit) = work(R.string.error_download_card) {
        val (bytes, card) = try {
            cardDownloads.fetch(url)
        } catch (_: InvalidDownloadedCard) {
            setError(R.string.error_downloaded_card)
            return@work
        }
        prepareCharacterChat(CardImport(bytes, card, canSaveToLibrary = true), showPreview = true)
        onPreview()
    }

    fun importSharedDocument(uri: Uri, mimeType: String?) = work(R.string.error_shared_document) {
        val (filename, kind) = withContext(Dispatchers.IO) {
            val permission = app.checkUriPermission(uri, Process.myPid(), Process.myUid(), Intent.FLAG_GRANT_READ_URI_PERMISSION)
            require(permission == PackageManager.PERMISSION_GRANTED)
            val name = documentName(uri)
            val type = mimeType ?: app.contentResolver.getType(uri)?.lowercase() ?: SharedDocumentTypes.BINARY
            name to requireNotNull(SharedDocumentTypes.kind(type, name ?: uri.lastPathSegment))
        }
        when (kind) {
            SharedDocumentKind.Card -> {
                val imported = withContext(Dispatchers.IO) { readCard(uri) }
                prepareCharacterChat(imported, showPreview = true)
            }
            SharedDocumentKind.History -> importHistory(uri, filename = filename)
        }
    }

    private fun readCard(uri: Uri): CardImport {
        val bytes = requireNotNull(app.contentResolver.openInputStream(uri)).use {
            it.readBounded(CharacterCards.MAX_FILE_BYTES)
        }
        return CardImport(bytes, CharacterCards.read(bytes), canSaveToLibrary = true)
    }

    private fun documentName(uri: Uri): String? = runCatching {
        app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
    }.getOrNull()

    fun reportUnavailableSharedDocument() = mutable.update { it.copy(notice = R.string.error_shared_document) }

    fun receiveSharedCardLink(link: HttpUrl) = mutable.update { it.copy(sharedCardLink = link, notice = null) }

    fun dismissSharedCardLink(link: HttpUrl? = null) = mutable.update {
        if (link == null || it.sharedCardLink == link) it.copy(sharedCardLink = null) else it
    }

    fun reportUnavailableSharedCardLink() = mutable.update { it.copy(notice = R.string.error_shared_card_link) }

    fun saveImportedCard() {
        val imported = ui.value.imported?.takeIf { it.canSaveToLibrary && !it.savedToLibrary } ?: return
        work(R.string.error_save_character) {
            withContext(Dispatchers.IO) { savedCharacters.save(imported.bytes) }
            mutable.update { current ->
                current.copy(
                    imported = current.imported?.let { pending ->
                        if (pending.bytes === imported.bytes) pending.copy(savedToLibrary = true) else pending
                    },
                    characterLibraryRevision = current.characterLibraryRevision + 1,
                    hasSavedCharacters = true,
                )
            }
        }
    }

    fun createCharacter(
        details: CharacterDetails,
        alternateGreetings: List<String>,
    ) = work(R.string.error_character_create) {
        val imported = withContext(Dispatchers.IO) {
            val bytes = CharacterCards.create(details, alternateGreetings)
            CardImport(bytes, CharacterCards.read(bytes))
        }
        prepareCharacterChat(imported, showPreview = false)
    }

    fun editCharacter(details: CharacterDetails, alternateGreetings: List<String>?, onSaved: () -> Unit) =
        changeCharacterCard(R.string.error_character_edit, onSaved) { CharacterCards.edit(it, details, alternateGreetings) }

    fun editEmbeddedLore(edit: EmbeddedLoreEdit, onSaved: () -> Unit) =
        changeCharacterCard(R.string.error_embedded_world_info_save, onSaved) { CharacterCards.applyLoreEdit(it, edit) }

    private fun changeCharacterCard(@StringRes error: Int, onSaved: () -> Unit = {}, change: (ByteArray) -> ByteArray) {
        val chat = ui.value.active?.takeIf { it.card != null } ?: return
        work(error) {
            val card = withContext(NonCancellable + Dispatchers.IO) {
                val original = requireNotNull(readCardBytes(chat.conversation))
                val bytes = change(original)
                if (bytes === original) requireNotNull(chat.card) else {
                    val updated = CharacterCards.read(bytes)
                    storage.replaceCard(chat.conversation, bytes)
                    updated
                }
            }
            mutable.update { it.copy(active = chat.copy(card = card)) }
            onSaved()
        }
    }

    fun importWorldInfo(id: String, uri: Uri, merge: Boolean) {
        val chat = ui.value.active?.takeIf { it.conversation.id == id } ?: return
        work(if (merge) R.string.error_world_info_merge else R.string.error_world_info) {
            val world = withContext(Dispatchers.IO) {
                val imported = readWorldBookFile(uri)
                val world = if (merge) requireNotNull(chat.worldInfo).withEntriesFrom(imported) else imported
                world.also { storage.setWorldInfo(id, it) }
            }
            val notice = when {
                world.limited -> R.string.world_info_limited
                merge -> R.string.world_info_merged
                else -> R.string.world_info_attached
            }
            mutable.update { it.copy(active = chat.copy(worldInfo = world), notice = notice) }
        }
    }

    private fun readWorldBookFile(uri: Uri): WorldInfo {
        val bytes = requireNotNull(app.contentResolver.openInputStream(uri)).use { it.readBounded(WorldInfo.MAX_FILE_BYTES) }
        return WorldInfo.read(bytes, documentName(uri)?.substringBeforeLast('.').orEmpty())
    }

    suspend fun worldInfoSources(excluding: String): List<WorldInfoSource> = withContext(Dispatchers.IO) {
        storage.dao.worldInfoSources(excluding).map {
            if (it.title.isBlank()) it.copy(title = app.getString(R.string.plain_chat)) else it
        }
    }

    fun copyWorldInfo(sourceId: String, merge: Boolean, onCopied: () -> Unit) {
        if (ui.value.active?.conversation?.id == sourceId) return
        val error = if (merge) R.string.error_world_info_merge else R.string.error_world_info_copy
        changeWorldInfo(onCopied, error = error) { current ->
            val source = requireNotNull(storage.worldInfo(sourceId))
            if (merge) requireNotNull(current).withEntriesFrom(source) else source
        }
    }

    suspend fun loadSavedWorldBooks(): List<SavedWorldBook> =
        withContext(Dispatchers.IO) { storage.savedWorldBooks.load() }.also(::updateSavedWorldBooks)

    private fun updateSavedWorldBooks(books: List<SavedWorldBook>) {
        mutable.update {
            it.copy(
                hasSavedWorldBooks = books.isNotEmpty(),
                defaultWorldBook = books.firstOrNull(SavedWorldBook::defaultForNewChats),
            )
        }
    }

    fun saveWorldBook(name: String, replacing: SavedWorldBook?, onSaved: () -> Unit) {
        val world = ui.value.active?.worldInfo ?: return
        work(R.string.error_saved_world_books) {
            val books = withContext(Dispatchers.IO) { storage.savedWorldBooks.save(name, world, replacing) }
            updateSavedWorldBooks(books)
            onSaved()
        }
    }

    fun importSavedWorldBooks(files: List<Uri>, onImported: (WorldBookImportResult) -> Unit) = work(R.string.error_import_saved_world_book) {
        val imported = withContext(Dispatchers.IO) {
            storage.savedWorldBooks.importSillyTavern(files, ::documentName, ::openHistory)
        }
        updateSavedWorldBooks(imported.books)
        onImported(imported)
    }

    fun editSavedWorldBook(
        book: SavedWorldBook,
        edit: (WorldInfo) -> WorldInfo,
        onSaved: (List<SavedWorldBook>) -> Unit,
    ) = work(R.string.error_saved_world_books) {
        val books = withContext(Dispatchers.IO) { storage.savedWorldBooks.save(book.name, edit(book.open()), book) }
        updateSavedWorldBooks(books)
        onSaved(books)
    }

    fun removeWorldBook(book: SavedWorldBook, onRemoved: () -> Unit) = work(R.string.error_saved_world_books) {
        val books = withContext(Dispatchers.IO) { storage.savedWorldBooks.remove(book) }
        updateSavedWorldBooks(books)
        onRemoved()
    }

    fun setDefaultWorldBook(book: SavedWorldBook?, onSaved: () -> Unit) = work(R.string.error_saved_world_books) {
        val books = withContext(Dispatchers.IO) { storage.savedWorldBooks.setDefault(book) }
        updateSavedWorldBooks(books)
        onSaved()
    }

    fun applyWorldBook(book: SavedWorldBook, merge: Boolean, onApplied: () -> Unit) =
        changeWorldInfo(onApplied, error = if (merge) R.string.error_world_info_merge else R.string.error_saved_world_books) { world ->
            val source = book.open()
            if (merge) requireNotNull(world).withEntriesFrom(source) else source
        }

    fun attachWorldBook(book: SavedWorldBook, onSaved: () -> Unit) =
        changeAdditionalWorldBooks(onSaved) { it.withAdditionalWorldBook(book.open()) }

    fun attachWorldBooks(books: List<SavedWorldBook>, onSaved: () -> Unit) {
        val primary = ui.value.active?.worldInfo
        changeAdditionalWorldBooks(onSaved) { it.withNewSavedWorldBooks(primary, books) }
    }

    fun detachWorldBook(name: String, onSaved: () -> Unit = {}) = changeAdditionalWorldBooks(onSaved) { books ->
        books.filterNot { it.name == name }
    }

    private fun changeAdditionalWorldBooks(
        onSaved: () -> Unit,
        @StringRes error: Int = R.string.error_saved_world_books,
        change: (List<WorldInfo>) -> List<WorldInfo>,
    ) {
        val chat = ui.value.active ?: return
        work(error) {
            val books = withContext(Dispatchers.IO) {
                change(chat.additionalWorldBooks).also { storage.setAdditionalWorldBooks(chat.conversation.id, it) }
            }
            mutable.update { it.copy(active = chat.copy(additionalWorldBooks = books)) }
            onSaved()
        }
    }

    fun removeWorldInfo() {
        val chat = ui.value.active?.takeIf { it.worldInfo != null } ?: return
        work(R.string.error_storage) {
            withContext(Dispatchers.IO) { storage.setWorldInfo(chat.conversation.id, null) }
            mutable.update { it.copy(active = chat.copy(worldInfo = null), notice = R.string.world_info_removed) }
        }
    }

    fun saveWorldInfoSettings(settings: WorldInfoSettings, attachedName: String? = null, onSaved: () -> Unit) =
        editWorldInfo(attachedName, onSaved) { requireNotNull(it).withSettings(settings) }

    fun saveWorldInfoEntry(
        id: String?, details: WorldInfoEntryDetails, attachedName: String? = null, onSaved: () -> Unit,
    ) = editWorldInfo(attachedName, onSaved) { current ->
        (current ?: WorldInfo.create(app.getString(R.string.world_info))).withEntry(id, details)
    }

    fun setWorldInfoEntriesEnabled(ids: Set<String>, enabled: Boolean, attachedName: String?, onSaved: () -> Unit) =
        editWorldInfo(attachedName, onSaved) { requireNotNull(it).withEntriesEnabled(ids, enabled) }

    fun removeWorldInfoEntry(id: String, attachedName: String? = null, onSaved: () -> Unit) =
        editWorldInfo(attachedName, onSaved) { requireNotNull(it).withoutEntry(id) }

    private fun editWorldInfo(attachedName: String?, onSaved: () -> Unit, edit: (WorldInfo?) -> WorldInfo) {
        if (attachedName == null) changeWorldInfo(onSaved, change = edit)
        else changeAdditionalWorldBooks(onSaved, error = R.string.error_world_info_save) { books ->
            books.editAdditionalWorldBook(attachedName, edit)
        }
    }

    private fun changeWorldInfo(
        onSaved: () -> Unit,
        @StringRes error: Int = R.string.error_world_info_save,
        change: suspend (WorldInfo?) -> WorldInfo,
    ) {
        val chat = ui.value.active ?: return
        work(error) {
            val world = withContext(Dispatchers.IO) {
                change(chat.worldInfo).also { storage.setWorldInfo(chat.conversation.id, it) }
            }
            mutable.update { it.copy(active = chat.copy(worldInfo = world)) }
            onSaved()
        }
    }

    fun exportWorldInfo(uri: Uri, id: String, attachedName: String? = null) = work(R.string.error_world_info_export) {
        withContext(Dispatchers.IO) {
            val world = requireNotNull(storage.worldInfo(id, attachedName))
            requireNotNull(app.contentResolver.openOutputStream(uri, "wt")).use { it.write(world.original) }
        }
        mutable.update { it.copy(notice = R.string.world_info_exported) }
    }

    fun newChatWithCharacter() {
        val chat = ui.value.active ?: return
        val card = chat.card ?: return
        work(R.string.error_storage) {
            val bytes = withContext(Dispatchers.IO) { requireNotNull(readCardBytes(chat.conversation)) }
            prepareCharacterChat(
                CardImport(bytes, card, UserRole(chat.conversation.userName, chat.conversation.userPersona)),
                showPreview = false, inheritRole = true,
            )
        }
    }

    fun startFreshWithSettings(): Job? {
        val state = ui.value
        val chat = state.active ?: return null
        return work(R.string.error_storage) {
            val backup = withContext(Dispatchers.IO) {
                storage.commitDraft(chat.conversation.id, ChatDraft(chat.lastUserIndex, state.draft, images = state.draftImages))
                chat.toBackup(readCardBytes(chat.conversation), included = emptyList()).freshSetup()
            }
            openFreshSetup(backup, chat.card, chat.conversation.modelOverride)
        }
    }

    fun saveOpeningTemplate(name: String, onSaved: () -> Unit = {}): Job? =
        writeOpeningTemplate(R.string.opening_template_saved, onSaved) { setup, model ->
            storage.openingTemplates.save(name, setup, model)
        }

    fun updateOpeningTemplate(id: UUID, onSaved: () -> Unit): Job? =
        writeOpeningTemplate(R.string.opening_template_updated, onSaved) { setup, model ->
            storage.openingTemplates.update(id, setup, model)
        }

    private fun writeOpeningTemplate(
        @StringRes notice: Int,
        onSaved: () -> Unit,
        write: (ChatBackup, String?) -> Unit,
    ): Job? {
        val chat = ui.value.active ?: return null
        return work(R.string.error_save_opening_template) {
            withContext(Dispatchers.IO) {
                val setup = chat.toBackup(readCardBytes(chat.conversation), included = emptyList())
                write(setup, chat.conversation.modelOverride)
            }
            refreshOpeningTemplateList()
            mutable.update { it.copy(notice = notice) }
            onSaved()
        }
    }

    suspend fun listOpeningTemplates() = withContext(Dispatchers.IO) { storage.openingTemplates.list() }

    suspend fun readOpeningTemplateDetails(
        id: UUID, roleOverride: UserRole? = null, replyRoundOrder: List<String>? = null,
    ) = withContext(Dispatchers.IO) {
        storage.openingTemplates.details(id, roleOverride, replyRoundOrder)
    }

    suspend fun editOpeningTemplateSetup(
        id: UUID, role: UserRole?, settings: OpeningChatSettings?, greeting: OpeningTemplateGreeting?,
        replyRoundOrder: List<String>? = null,
    ) = withContext(Dispatchers.IO) {
        storage.openingTemplates.editSetup(id, role, settings, greeting, replyRoundOrder)
    }

    suspend fun renameOpeningTemplate(id: UUID, name: String): String {
        val renamed = withContext(Dispatchers.IO) { storage.openingTemplates.rename(id, name) }
        refreshOpeningTemplateList()
        return renamed
    }

    suspend fun setOpeningTemplatePinned(id: UUID, pinned: Boolean) {
        withContext(Dispatchers.IO) { storage.openingTemplates.setPinned(id, pinned) }
        refreshOpeningTemplateList()
    }

    suspend fun removeOpeningTemplate(id: UUID) {
        withContext(Dispatchers.IO) { storage.openingTemplates.remove(id) }
        refreshOpeningTemplateList()
    }

    private suspend fun refreshOpeningTemplateList() {
        val templates = listOpeningTemplates()
        mutable.update { it.copy(openingTemplates = templates) }
    }

    fun startFromOpeningTemplate(
        id: UUID,
        choices: OpeningTemplateChoices,
        onModelUnavailable: () -> Unit,
        onOpened: () -> Unit,
    ) = work(R.string.error_open_opening_template) {
        val (template, card) = withContext(Dispatchers.IO) {
            val template = storage.openingTemplates.read(id)
            template to template.setup.originalCard?.let(CharacterCards::read)
        }
        val model = template.launchModel(ui.value.profiles, choices.model)
        if (model == null) {
            onModelUnavailable()
            return@work
        }
        val launch = withContext(Dispatchers.IO) { template.launchSetup(choices, card) }
        if (launch.chooseSoloOpening) openFreshSetup(launch.setup, card, model.modelOverride)
        else openCreatedChat(launch.setup, card, model.modelOverride)
        onOpened()
    }

    private suspend fun openFreshSetup(backup: ChatBackup, card: CharacterCard?, model: String?) {
        if (card == null) {
            openCreatedChat(backup, null, model)
        } else {
            prepareCharacterChat(
                CardImport(
                    requireNotNull(backup.originalCard), card, UserRole(backup.userName, backup.userPersona),
                    setup = backup, modelOverride = model,
                ),
                showPreview = false, inheritRole = true,
            )
        }
    }

    suspend fun listCharacters(): List<LibraryCharacter<Conversation>> = withContext(Dispatchers.IO) {
        savedCharacters.list(ui.value.conversations.filterNot { it.isPlain }, ::readCardBytes)
    }

    fun saveActiveCharacter() {
        val chat = ui.value.active?.takeIf { it.card != null } ?: return
        work(R.string.error_save_character) {
            withContext(Dispatchers.IO) { savedCharacters.save(requireNotNull(readCardBytes(chat.conversation))) }
            onCharacterSaved()
        }
    }

    fun saveNewLibraryCharacter(details: CharacterDetails, alternateGreetings: List<String>) = work(R.string.error_character_create) {
        withContext(Dispatchers.IO) {
            savedCharacters.save(CharacterCards.create(details, alternateGreetings))
        }
        onCharacterSaved()
    }

    suspend fun loadLibraryCharacterEditor(id: String) = withContext(Dispatchers.IO) {
        savedCharacters.readForEditing(id)
    }

    suspend fun editLibraryLore(id: String, contentId: String, edit: EmbeddedLoreEdit) =
        withContext(Dispatchers.IO) {
            savedCharacters.editLore(id, contentId, edit)
        }.also { onCharacterSaved() }

    fun editSavedLibraryCharacter(id: String, contentId: String, details: CharacterDetails, alternateGreetings: List<String>?) =
        work(R.string.error_character_edit) {
            withContext(Dispatchers.IO) { savedCharacters.edit(id, contentId, details, alternateGreetings) }
            onCharacterSaved()
        }

    fun saveRecentLibraryCharacter(character: LibraryCharacter<Conversation>) = work(R.string.error_save_character) {
        withContext(Dispatchers.IO) {
            val source = requireNotNull(storage.dao.conversation(requireNotNull(character.source).id))
            val bytes = requireNotNull(readCardBytes(source)).also { check(characterCardId(it) == character.id) }
            savedCharacters.save(bytes)
        }
        onCharacterSaved()
    }

    fun setLibraryCharacterFavorite(id: String, favorite: Boolean) = work(R.string.error_character_favorite) {
        withContext(Dispatchers.IO) { savedCharacters.setFavorite(id, favorite) }
        mutable.update { it.copy(characterLibraryRevision = it.characterLibraryRevision + 1) }
    }

    fun importLibraryCards(uris: List<Uri>) {
        if (uris.isEmpty()) return
        work(R.string.error_import_library_card) {
            mutable.update { it.copy(cardImport = CardImportStatus.Importing) }
            val result = withContext(Dispatchers.IO) {
                savedCharacters.importCards(uris) { uri ->
                    requireNotNull(app.contentResolver.openInputStream(uri)).use {
                        it.readBounded(CharacterCards.MAX_FILE_BYTES)
                    }
                }
            }
            mutable.update {
                it.copy(
                    characterLibraryRevision = it.characterLibraryRevision + if (result.added > 0) 1 else 0,
                    hasSavedCharacters = it.hasSavedCharacters || result.added > 0 || result.duplicates > 0,
                    cardImport = result,
                    lastAddedCharacterIds = result.addedCardIds,
                )
            }
        }
    }

    fun setLibraryPortrait(id: String, contentId: String, uri: Uri) = work(R.string.error_character_portrait) {
        withContext(Dispatchers.IO) {
            val bytes = requireNotNull(app.contentResolver.openInputStream(uri)).use {
                it.readBounded(CharacterCards.MAX_FILE_BYTES)
            }
            savedCharacters.setPortrait(id, contentId, encodeSelectedPortrait(bytes))
        }
        onCharacterSaved(R.string.character_portrait_saved)
    }

    fun exportLibraryCard(uri: Uri, cardId: String, sourceId: String?) = work(R.string.error_export_library_card) {
        withContext(Dispatchers.IO) {
            val bytes = if (sourceId == null) savedCharacters.read(cardId) else {
                val conversation = requireNotNull(storage.dao.conversation(sourceId))
                requireNotNull(readCardBytes(conversation)).also { check(characterCardId(it) == cardId) }
            }
            requireNotNull(app.contentResolver.openOutputStream(uri, "wt")).use { it.write(bytes) }
        }
        mutable.update { it.copy(notice = R.string.card_exported) }
    }

    private fun onCharacterSaved(@StringRes notice: Int = R.string.character_saved) {
        mutable.update {
            it.copy(
                characterLibraryRevision = it.characterLibraryRevision + 1,
                hasSavedCharacters = true,
                notice = notice,
            )
        }
    }

    suspend fun removeSavedCharacter(id: String) {
        val hasSavedCharacters = withContext(Dispatchers.IO) {
            savedCharacters.remove(id)
            savedCharacters.ids().isNotEmpty()
        }
        mutable.update { it.copy(hasSavedCharacters = hasSavedCharacters) }
    }

    suspend fun loadLibraryCard(character: LibraryCharacter<Conversation>): CharacterCard = withContext(Dispatchers.IO) {
        CharacterCards.read(readLibraryCardBytes(character))
    }

    fun readLibraryPortrait(character: LibraryCharacter<Conversation>): ByteArray? =
        if (character.format != CardFormat.Json) readLibraryCardBytes(character) else null

    private fun readLibraryCardBytes(character: LibraryCharacter<Conversation>): ByteArray =
        if (character.saved) savedCharacters.read(character.id)
        else requireNotNull(readCardBytes(requireNotNull(character.source))).also { check(characterCardId(it) == character.id) }

    fun newChatWithCharacter(character: LibraryCharacter<Conversation>, showSetup: Boolean = false) = work(R.string.error_storage) {
        val imported = withContext(Dispatchers.IO) {
            val source = character.source
            val bytes = readLibraryCardBytes(character)
            CardImport(bytes, CharacterCards.read(bytes), UserRole(source?.userName.orEmpty(), source?.userPersona.orEmpty()))
        }
        prepareCharacterChat(imported, showPreview = showSetup)
    }

    private suspend fun prepareCharacterChat(imported: CardImport, showPreview: Boolean, inheritRole: Boolean = false) {
        val preset = ui.value.userRoleLibrary.defaultRole.takeUnless { inheritRole }
        val selection = imported.copy(openingRole = preset ?: imported.openingRole)
        if (selection.card.greetings.size > 1 || showPreview || ui.value.savedUserRoles.isNotEmpty()) {
            mutable.update { it.copy(imported = selection) }
        } else createChat(selection, 0)
    }

    fun chooseOpeningRole(role: UserRole) = mutable.update {
        it.copy(imported = it.imported?.copy(openingRole = role))
    }

    fun chooseOpeningSettings(settings: OpeningChatSettings) = mutable.update {
        it.copy(imported = it.imported?.copy(openingSettings = settings))
    }

    fun chooseGroupOpeningSettings(settings: OpeningChatSettings?) = mutable.update {
        it.copy(groupOpeningSettings = settings)
    }

    fun chooseFreeOpeningSettings(settings: OpeningChatSettings?) = mutable.update {
        it.copy(freeOpeningSettings = settings)
    }

    fun chooseTemplateOpeningSettings(settings: OpeningChatSettings?) = mutable.update {
        it.copy(templateOpeningSettings = settings)
    }

    fun confirmImport(greeting: Int?) {
        val card = ui.value.imported ?: return
        work(R.string.error_storage) { createChat(card, greeting) }
    }

    private suspend fun createChat(imported: CardImport, greeting: Int?) {
        val current = ui.value
        val settings = imported.openingSettings
        val backup = withContext(Dispatchers.IO) {
            characterOpeningBackup(imported, greeting, current)
        }
        openCreatedChat(backup, imported.card, if (settings == null) imported.modelOverride else settings.modelOverride)
    }

    private fun characterOpeningBackup(imported: CardImport, greeting: Int?, snapshot: TavernState): ChatBackup {
        val setup = imported.setup ?: ChatBackup(imported.bytes, emptyList(), generationSettings = snapshot.newChatGeneration)
        return setup.withOpeningSettings(imported.openingSettings, snapshot.defaultWorldBook.takeIf { imported.setup == null })
            .withOpening(imported.card, greeting, imported.openingRole)
    }

    fun characterOpeningWorldBookTrial(snapshot: TavernState, imported: CardImport, greeting: Int?, line: String): WorldBookTrial =
        characterOpeningBackup(imported, greeting, snapshot).openingWorldBookTrial(line, imported.card)

    fun startPlainChat(
        book: SavedWorldBook? = null,
        settings: OpeningChatSettings? = null,
        onOpened: () -> Unit = {},
    ) {
        work(R.string.error_storage) {
            val current = ui.value
            val backup = withContext(Dispatchers.IO) {
                freeChatSetup(current.newChatGeneration, current.userRoleLibrary.defaultRole, book ?: current.defaultWorldBook, settings)
            }
            openCreatedChat(backup, null, settings?.modelOverride)
            onOpened()
        }
    }

    fun freeOpeningWorldBookTrial(snapshot: TavernState, settings: OpeningChatSettings, line: String): WorldBookTrial =
        freeChatSetup(snapshot.newChatGeneration, snapshot.userRoleLibrary.defaultRole, snapshot.defaultWorldBook, settings)
            .openingWorldBookTrial(line)

    suspend fun previewGroupOpenings(characters: List<LibraryCharacter<Conversation>>, userRole: UserRole) =
        withContext(Dispatchers.IO) { loadGroupOpeningPreviews(characters, userRole, ::readLibraryCardBytes) }

    private suspend fun groupOpeningBackup(
        snapshot: TavernState,
        characters: List<LibraryCharacter<Conversation>>,
        opening: GroupOpeningSelection?,
        settings: OpeningChatSettings?,
    ): ChatBackup = withContext(Dispatchers.IO) {
        prepareGroupChat(
            characters, snapshot.newChatGeneration, snapshot.userRoleLibrary.defaultRole ?: UserRole(),
            opening, ::readLibraryCardBytes,
        ).withOpeningSettings(settings, snapshot.defaultWorldBook)
    }

    suspend fun groupOpeningWorldBookTrial(
        snapshot: TavernState,
        characters: List<LibraryCharacter<Conversation>>,
        opening: GroupOpeningSelection?,
        line: String,
        settings: OpeningChatSettings,
    ): WorldBookTrial = groupOpeningBackup(snapshot, characters, opening, settings).openingWorldBookTrial(line)

    fun startGroupChat(
        characters: List<LibraryCharacter<Conversation>>,
        opening: GroupOpeningSelection?,
        settings: OpeningChatSettings? = null,
        onOpened: () -> Unit,
    ) =
        work(R.string.error_group_chat) {
            val backup = try {
                groupOpeningBackup(ui.value, characters, opening, settings)
            } catch (failure: GroupChatSetupError) {
                setError(when (failure.reason) {
                    GroupChatSetupError.Reason.DuplicateSpeakers -> R.string.error_group_duplicate_speakers
                    GroupChatSetupError.Reason.SpeakerSettingsTooLarge -> R.string.error_group_speaker_capacity
                })
                return@work
            }
            openCreatedChat(backup, null, settings?.modelOverride)
            onOpened()
        }

    fun importConversations(uris: List<Uri>, cardConversationId: String?, libraryCardId: String?): Job? {
        val files = uris.distinct()
        if (files.isEmpty()) return null
        val withCharacter = cardConversationId != null || libraryCardId != null
        val error = if (withCharacter) R.string.error_import_sillytavern_history else R.string.error_import_history
        return work(error) {
            val single = files.singleOrNull()
            if (single != null) {
                importHistory(single, cardConversationId, libraryCardId)
            } else {
                val batch = withContext(Dispatchers.IO) {
                    val character = if (withCharacter) readImportCharacter(cardConversationId, libraryCardId) else null
                    ChatImports.reviewBatch(
                        files.map { ChatImportFile(it, documentName(it)) }, character, ::openHistory, savedCharacters,
                    )
                }
                mutable.update { it.copy(chatImportBatch = batch) }
            }
        }
    }

    fun dismissChatImportBatch(batch: ChatImportBatch<Uri>) {
        mutable.update { if (!it.working && it.chatImportBatch === batch) it.copy(chatImportBatch = null) else it }
    }

    fun confirmChatImportBatch(batch: ChatImportBatch<Uri>, selection: Set<Int>, useMatchedCards: Boolean = true): Job? {
        if (ui.value.chatImportBatch !== batch) return null
        val files = batch.selected(selection, useMatchedCards)
        if (files.isEmpty()) return null
        return work(R.string.error_import_history) {
            val importedDrafts = mutableSetOf<String>()
            val result = withContext(Dispatchers.IO) {
                ChatImports.importChats(
                    files, batch.character, ::openHistory, storage.savedWorldBooks.chatImportLookup(), savedCharacters,
                ) { backup ->
                    val card = backup.originalCard?.let(CharacterCards::read)
                    withContext(NonCancellable) {
                        val chat = storage.create(backup, card)
                        if (backup.draft != null) importedDrafts.add(chat.id)
                        chat.id
                    }
                }.also { storage.recordImportedChats(it.importedIds) }
            }
            mutable.update {
                it.copy(
                    chatImportBatch = null, chatImportResult = result, draftChats = it.draftChats + importedDrafts,
                    lastMigratedChatIds = result.importedIds.ifEmpty { it.lastMigratedChatIds },
                    libraryRestoreNotice = it.libraryRestoreNotice.takeIf { result.added == 0 },
                )
            }
            if (result.added > 0) refreshConversations()
        }
    }

    private fun openHistory(uri: Uri) = requireNotNull(app.contentResolver.openInputStream(uri))

    private suspend fun readImportCharacter(cardConversationId: String?, libraryCardId: String?): ChatBackup {
        val source = cardConversationId?.let { requireNotNull(storage.dao.conversation(it)) }
        val bytes = if (source == null) savedCharacters.read(requireNotNull(libraryCardId))
        else requireNotNull(readCardBytes(source)).also {
            if (libraryCardId != null) check(characterCardId(it) == libraryCardId)
        }
        return ChatBackup(
            bytes, emptyList(),
            userName = source?.userName.orEmpty(),
            worldInfo = source?.let { storage.worldInfo(it.id) },
            userPersona = source?.userPersona.orEmpty(),
            replyInstructions = source?.replyInstructions.orEmpty(),
            additionalWorldBooks = source?.let { storage.additionalWorldBooks(it.id) }.orEmpty(),
        )
    }

    private suspend fun importHistory(
        uri: Uri,
        cardConversationId: String? = null,
        libraryCardId: String? = null,
        filename: String? = null,
    ) {
        val withCharacter = cardConversationId != null || libraryCardId != null
        val imported = withContext(Dispatchers.IO) {
            val name = filename ?: documentName(uri)
            openHistory(uri).buffered().use { input ->
                if (!withCharacter && ChatLibrary.matches(input)) {
                    val preview = PendingLibraryRestore(uri, name, ChatLibrary.readOverview(input))
                    setLibraryRestore(preview)
                    return@withContext null
                }
                val tryMigration = !withCharacter && ChatImports.isZip(input)
                val findWorldBook = storage.savedWorldBooks.chatImportLookup()
                if (!tryMigration) {
                    return@withContext if (withCharacter) ChatImports.previewSillyTavernForCharacter(
                        input, name, readImportCharacter(cardConversationId, libraryCardId), findWorldBook,
                    ) else ChatImports.previewSillyTavern(
                        input, name, findWorldBook, savedCharacters,
                    )
                }
                val backup = try {
                    ChatImports.read(input, name, findWorldBook)
                } catch (failure: Exception) {
                    if (failure is CancellationException) throw failure
                    check(migrationCache.isDirectory || migrationCache.mkdirs())
                    val migration = openHistory(uri).use { ChatBackupMigration.prepare(it, migrationCache, ::encodeSelectedChatImage) } ?: throw failure
                    setLibraryRestore(PendingLibraryRestore(uri, name, migration.overview, migration))
                    return@withContext null
                }
                ChatImportPreview(name, backup)
            }
        }
        if (imported != null) mutable.update { it.copy(chatImportPreview = imported) }
    }

    fun dismissChatImport(preview: ChatImportPreview) {
        mutable.update { if (!it.working && it.chatImportPreview === preview) it.copy(chatImportPreview = null) else it }
    }

    fun selectChatImportCard(preview: ChatImportPreview, uri: Uri, onSelected: () -> Unit) =
        setChatImportCard(preview, onSelected) {
            requireNotNull(app.contentResolver.openInputStream(uri)).use { it.readBounded(CharacterCards.MAX_FILE_BYTES) }
        }

    fun selectChatImportCard(preview: ChatImportPreview, character: LibraryCharacter<Conversation>, onSelected: () -> Unit) =
        setChatImportCard(preview, onSelected) { readLibraryCardBytes(character) }

    fun clearChatImportCard(preview: ChatImportPreview) = setChatImportCard(preview, {}) { null }

    fun selectChatImportWorldBook(preview: ChatImportPreview, uri: Uri?) = work(R.string.chat_import_world_book_error) {
        if (ui.value.chatImportPreview !== preview || preview.unresolvedWorldBookName == null) return@work
        val updated = withContext(Dispatchers.IO) { preview.withWorldBook(uri?.let(::readWorldBookFile)) }
        mutable.update { it.copy(chatImportPreview = updated) }
    }

    private fun setChatImportCard(preview: ChatImportPreview, onSelected: () -> Unit, load: suspend () -> ByteArray?) =
        work(R.string.chat_import_preview_card_error) {
            if (ui.value.chatImportPreview !== preview || !preview.canChooseCard) return@work
            val updated = withContext(Dispatchers.IO) { preview.withCard(load()) }
            mutable.update { it.copy(chatImportPreview = updated) }
            onSelected()
        }

    fun selectChatImportSpeakers(
        preview: ChatImportPreview,
        selection: Map<String, LibraryCharacter<Conversation>?>,
        onSelected: () -> Unit,
    ) = work(R.string.chat_import_speakers_error) {
        if (ui.value.chatImportPreview !== preview) return@work
        val updated = withContext(Dispatchers.IO) { preview.withGroupSpeakers(selection, ::readLibraryCardBytes) }
        mutable.update { it.copy(chatImportPreview = updated) }
        onSelected()
    }

    fun confirmChatImport(preview: ChatImportPreview) {
        if (ui.value.chatImportPreview !== preview) return
        work(R.string.chat_import_preview_save_error) {
            openCreatedChat(preview.backup, preview.card, onCreated = { conversation ->
                val ids = setOf(conversation.id)
                storage.recordImportedChats(ids)
                mutable.update { it.copy(chatImportPreview = null, lastMigratedChatIds = ids, libraryRestoreNotice = null) }
            })
            mutable.update { it.copy(notice = R.string.history_imported) }
        }
    }

    fun dismissChatImportResult() = mutable.update { it.copy(chatImportResult = null) }

    private fun setLibraryRestore(preview: PendingLibraryRestore?) {
        ui.value.libraryRestore?.migration?.file?.delete()
        mutable.update {
            it.copy(libraryRestore = preview, libraryRestoreTask = null, libraryRestoreHidden = false, libraryRestoreFailed = false)
        }
    }

    fun showLibraryRestore(show: Boolean) = mutable.update { it.copy(libraryRestoreHidden = !show) }

    fun dismissLibraryRestore() {
        if (!ui.value.restoringLibrary) setLibraryRestore(null)
    }

    override fun onCleared() {
        ui.value.libraryRestore?.migration?.file?.delete()
        super.onCleared()
    }

    fun setLocalBackupsEnabled(enabled: Boolean) = work(R.string.error_local_backup) {
        localBackups.setEnabled(enabled)
        try {
            AndroidBackups.schedule(app, enabled)
        } catch (failure: Exception) {
            localBackups.setEnabled(!enabled)
            throw failure
        }
        if (enabled) localBackups.create()
    }

    fun createLocalBackup() = work(R.string.error_local_backup) { localBackups.create(force = true) }

    fun previewLocalBackup(version: LocalBackupVersion, label: String, onPreview: () -> Unit) =
        work(R.string.error_local_backup) {
            val overview = withContext(Dispatchers.IO) { localBackups.open(version).use(ChatLibrary::readOverview) }
            setLibraryRestore(PendingLibraryRestore(null, label, overview, localVersion = version))
            onPreview()
        }

    fun exportLocalBackup(uri: Uri, sourceId: String, subset: LibraryExportSubset? = null) {
        val preview = ui.value.libraryRestore?.takeIf { it.selectionSourceId == sourceId } ?: return
        val version = preview.localVersion ?: return
        val started = exportWork(R.string.backup_exported) {
            val resolver = app.contentResolver
            try {
                if (subset == null) localBackups.exportPortableZip(version) { source ->
                    requireNotNull(resolver.openOutputStream(uri, "wt")).use { source.copyTo(it) }
                } else localBackups.exportPortableSelection(version, subset) { write ->
                    requireNotNull(resolver.openOutputStream(uri, "wt")).use { write(it) }
                }
            } catch (failure: Exception) {
                runCatching { DocumentsContract.deleteDocument(resolver, uri) }
                throw failure
            }
        }
        if (started != null) setLibraryRestore(null)
    }

    private fun openLibraryRestore(preview: PendingLibraryRestore) =
        preview.localVersion?.let(localBackups::open) ?: preview.migration?.file?.inputStream()
            ?: openHistory(requireNotNull(preview.uri))

    suspend fun readLibraryRestoreChats(preview: PendingLibraryRestore) = withContext(Dispatchers.IO) {
        openLibraryRestore(preview).use { ChatLibrary.readRestoreChoices(it, preview.overview) }
    }

    suspend fun readLibraryRestoreChatPreview(preview: PendingLibraryRestore, chat: LibraryRestoreChat) =
        withContext(Dispatchers.IO) {
            openLibraryRestore(preview).use { ChatLibrary.readChatPreview(it, preview.overview, chat) }
        }

    suspend fun readLibraryRestoreItems(preview: PendingLibraryRestore): LibraryItemInventory {
        preview.itemInventory?.let { return it }
        val inventory = withContext(Dispatchers.IO) {
            openLibraryRestore(preview).use { ChatLibrary.readItemInventory(it, preview.overview) }
        }
        mutable.update { current ->
            val open = current.libraryRestore
            if (open?.selectionSourceId == preview.selectionSourceId && !current.restoringLibrary) {
                current.copy(libraryRestore = open.copy(itemInventory = inventory))
            } else current
        }
        return inventory
    }

    fun confirmLibraryRestore(
        selection: LibraryRestoreSelection? = null,
        libraryItemsOnly: Boolean? = null,
        itemSelection: LibraryItemRestoreSelection? = null,
    ) {
        if (!ui.value.canModifyChats) return
        val pending = ui.value.libraryRestore ?: return
        if (selection != null && (pending.selectionSourceId != selection.sourceId || selection.positions.isEmpty() ||
                selection.positions.any { it !in 0 until pending.overview.chatCount })) return
        if (itemSelection != null && (selection != null || pending.selectionSourceId != itemSelection.sourceId ||
                pending.itemInventory?.contains(itemSelection) != true)) return
        val chosenItems = itemSelection?.copy(positions = itemSelection.positions.toSet())
            ?: pending.itemSelection?.takeIf { selection == null && libraryItemsOnly != false }
        val itemsOnly = chosenItems != null || (libraryItemsOnly ?: (selection == null && pending.libraryItemsOnly))
        if (itemsOnly && (selection != null || !pending.overview.hasLibraryItems)) return
        val chosenChats = if (itemsOnly) null else selection?.copy(positions = selection.positions.toSet()) ?: pending.selection
        val preview = pending.copy(selection = chosenChats, libraryItemsOnly = itemsOnly, itemSelection = chosenItems)
        val taskOverview = chosenItems?.overview() ?: if (itemsOnly) preview.overview.withoutChats() else preview.overview
        val task = LibraryRestoreTask(taskOverview, selective = preview.selectedChats != null)
        mutable.update {
            it.copy(
                libraryRestore = preview, restoringLibrary = true, libraryRestoreTask = task,
                libraryRestoreFailed = false, fileNotice = null,
            )
        }
        viewModelScope.launch {
            try {
                val restoredIds = withContext(Dispatchers.IO) {
                    openLibraryRestore(preview).use {
                        storage.restoreLibrary(
                            it, preview.overview, task, verifySourceEnd = preview.localVersion != null || preview.selectedChats != null,
                            selectedChats = preview.selectedChats,
                            expectedSourceHash = preview.selection?.sourceHash ?: preview.itemInventory?.sourceHash,
                            libraryItemsOnly = preview.libraryItemsOnly,
                            selectedItems = preview.itemSelection,
                        )
                    }
                }
                finishLibraryRestore(preview, restoredIds)
            } catch (_: LibraryRestoreCancelled) {
                task.markCancelled()
            } catch (_: LibraryRestoreSourceChanged) {
                setLibraryRestore(null)
                val notice = if (preview.selection != null) R.string.library_restore_source_changed
                else R.string.library_inventory_source_changed
                mutable.update { it.copy(fileNotice = notice) }
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                if (ui.value.libraryRestore != null) {
                    mutable.update { it.copy(libraryRestoreFailed = true) }
                } else {
                    setError(R.string.error_storage)
                }
            } finally {
                mutable.update { it.copy(restoringLibrary = false) }
            }
        }
    }

    fun dismissLibraryRestoreNotice() = mutable.update { it.copy(libraryRestoreNotice = null) }

    private suspend fun finishLibraryRestore(preview: PendingLibraryRestore, restoredIds: Set<String>) {
        try {
            refreshConversations()
            val restoredDrafts = withContext(Dispatchers.IO) {
                storage.chatsWithDrafts(ui.value.conversations.filter { it.id in restoredIds })
            }
            mutable.update { it.copy(draftChats = it.draftChats + restoredDrafts) }
            if (preview.selectedChats != null) return
            if (preview.overview.generationPresetCount > 0) loadGenerationPresets()
            if (preview.overview.savedWorldBookCount > 0) loadSavedWorldBooks()
            if (preview.overview.quickPhraseCount > 0) loadQuickPhrases()
            if (preview.overview.openingTemplateCount > 0) refreshOpeningTemplateList()
            val (hasSavedCharacters, roles) = withContext(Dispatchers.IO) {
                savedCharacters.ids().isNotEmpty() to savedUserRoles.load()
            }
            mutable.update {
                it.copy(
                    hasSavedCharacters = hasSavedCharacters,
                    userRoleLibrary = roles,
                    characterLibraryRevision = it.characterLibraryRevision + 1,
                )
            }
        } finally {
            setLibraryRestore(null)
            val notice = LibraryRestoreNotice(preview.migration?.source, restoredIds.isNotEmpty(), preview.libraryItemsOnly)
            mutable.update {
                it.copy(lastMigratedChatIds = restoredIds.ifEmpty { it.lastMigratedChatIds }, libraryRestoreNotice = notice)
            }
        }
    }

    fun exportChat(
        uri: Uri,
        id: String,
        format: ChatExportFormat,
        options: SillyTavernExportOptions,
        includeDraft: Boolean = false,
    ): Job? {
        val notice = when (format) {
            ChatExportFormat.Backup -> R.string.backup_exported
            ChatExportFormat.SillyTavern, ChatExportFormat.SillyTavernGroup -> R.string.sillytavern_exported
            ChatExportFormat.Markdown -> R.string.markdown_exported
            ChatExportFormat.Html -> R.string.chat_html_exported
            ChatExportFormat.OriginalCard -> R.string.card_exported
        }
        return exportWork(notice) {
            val conversation = requireNotNull(storage.dao.conversation(id))
            val backup = when (format) {
                ChatExportFormat.OriginalCard -> ChatBackup(requireNotNull(readCardBytes(conversation)), emptyList())
                ChatExportFormat.Backup -> storage.readBackupForExport(id, includeDraft)
                else -> readBackup(conversation)
            }
            requireNotNull(app.contentResolver.openOutputStream(uri, "wt")).use {
                val labels = TranscriptExportLabels(
                    title = app.getString(R.string.plain_chat),
                    user = app.getString(R.string.you),
                    assistant = app.getString(R.string.assistant),
                    image = app.getString(R.string.chat_image),
                    language = app.resources.configuration.locales[0]?.toLanguageTag() ?: "en",
                )
                ChatExports.write(
                    it, backup, format, labels,
                    includeSillyTavernMemory = options.includeMemory,
                    includeSillyTavernAuthorNote = options.includeAuthorNote,
                    includeSillyTavernPromptOverrides = options.includePromptOverrides,
                )
            }
        }
    }

    fun exportLibrary(
        uri: Uri,
        chatIds: Set<String>?,
        includeDrafts: Boolean = false,
        libraryItemsOnly: Boolean = false,
        chatbox: ChatboxExportOptions? = null,
    ) = exportWork(
        when {
            chatbox != null -> R.string.chatbox_export_saved
            libraryItemsOnly -> R.string.library_items_exported
            else -> R.string.backup_exported
        },
        waitForReady = true,
    ) {
        val staged = File.createTempFile("nicecard-library-", ".zip", app.cacheDir)
        try {
            staged.outputStream().use {
                if (chatbox != null) storage.writeChatbox(it, requireNotNull(chatIds), chatbox)
                else require(storage.writeLibrary(it, chatIds, includeDrafts, libraryItemsOnly))
            }
            requireNotNull(app.contentResolver.openOutputStream(uri, "wt")).use { destination ->
                staged.inputStream().use { it.copyTo(destination) }
            }
        } catch (failure: Exception) {
            runCatching { DocumentsContract.deleteDocument(app.contentResolver, uri) }
            throw failure
        } finally {
            staged.delete()
        }
    }

    private fun readCardBytes(conversation: Conversation) = storage.readCardBytes(conversation)

    private suspend fun readBackup(conversation: Conversation, originalCard: ByteArray? = readCardBytes(conversation)) =
        storage.readBackup(conversation, originalCard)

    private suspend fun ActiveChat.toBackup(
        originalCard: ByteArray?,
        title: String? = conversation.title,
        included: List<Message> = messages,
    ) = storage.toBackup(this, originalCard, title, included)

    fun dismissNotice() = mutable.update { it.copy(notice = null) }

    private suspend fun openCreatedChat(
        backup: ChatBackup,
        card: CharacterCard?,
        modelOverride: String? = null,
        branchSourceId: String? = null,
        onCreated: (Conversation) -> Unit = {},
    ) {
        val named = if (branchSourceId == null) backup else {
            val siblings = ui.value.conversations.filter { it.branchSourceId == branchSourceId }.map(Conversation::title)
            val title = backup.title ?: card?.name ?: suggestedConversationTitle(backup.turns)
            backup.copy(title = distinctBranchTitle(title, siblings))
        }
        val active = withContext(NonCancellable + Dispatchers.IO) {
            val group = branchSourceId?.let { sourceId ->
                ui.value.conversations.firstOrNull { it.id == sourceId }?.chatGroup
            }
            val conversation = storage.create(
                named, card, modelOverride = modelOverride, branchSourceId = branchSourceId, group = group,
            )
            onCreated(conversation)
            readChat(conversation, card)
        }
        val id = active.conversation.id
        storage.recordOpenedChat(id)
        mutable.update { it.copy(active = active, imported = null, lastOpenedChatId = id).withDraft(id, named.draft) }
        refreshConversations()
    }

    suspend fun findConversationMessages(ids: List<String>, term: String, bookmarkedOnly: Boolean = false) = withContext(Dispatchers.IO) {
        storage.findConversationMessages(ids, term, bookmarkedOnly)
    }

    suspend fun homePreviews(ids: List<String>): Map<String, String> = withContext(Dispatchers.IO) {
        storage.dao.homePreviews(ids).mapNotNull { row ->
            readingMessageExcerpt(row.excerpt, row.hasImage)?.let { row.conversationId to it }
        }.toMap()
    }

    suspend fun latestChapterTitle(id: String): String? = withContext(Dispatchers.IO) {
        storage.dao.latestChapter(id)?.let { decodeChatChapter(it).title }
    }

    suspend fun readingPositionExcerpt(id: String): String? = withContext(Dispatchers.IO) {
        val position = storage.loadReadingPosition(id) ?: return@withContext null
        val message = storage.dao.readingMessage(id, position.messageKey) ?: return@withContext null
        readingMessageExcerpt(message.content, message.hasImage)
    }

    suspend fun chatsWithReadingPositions(ids: Set<String>): Set<String> = withContext(Dispatchers.IO) {
        ids.filterTo(mutableSetOf()) { id -> storage.loadReadingPosition(id) != null }
    }

    suspend fun findConversationMessageMatches(id: String, term: String, bookmarkedOnly: Boolean = false) = withContext(Dispatchers.IO) {
        storage.findConversationMessageMatches(id, term, bookmarkedOnly = bookmarkedOnly)
    }

    suspend fun compareStoryBranch(current: ActiveChat, otherId: String): StoryComparison<Long> = withContext(Dispatchers.IO) {
        val live = ui.value.replyChat?.takeIf { it.conversation.id == otherId }
        val target = live?.conversation ?: requireNotNull(storage.dao.conversation(otherId))
        val targetCard = if (live != null) live.card else readCardBytes(target)?.let(CharacterCards::read)
        val targetMessages = live?.messages ?: storage.dao.messages(otherId)
        val currentNames = StorySpeakerNames(
            current.conversation.userName.ifBlank { app.getString(R.string.you) },
            current.card?.name ?: app.getString(R.string.assistant),
        )
        val targetNames = StorySpeakerNames(
            target.userName.ifBlank { app.getString(R.string.you) },
            targetCard?.name ?: app.getString(R.string.assistant),
        )
        fun Message.preview(names: StorySpeakerNames) =
            StoryComparisonMessage(content, names.resolve(role, speakerName), images)

        compareStoryTranscripts(
            current.messages, targetMessages,
            sameMessage = { first, second ->
                first.role == second.role && first.content == second.content &&
                    currentNames.resolve(first.role, first.speakerName) == targetNames.resolve(second.role, second.speakerName) &&
                    first.image == second.image && first.extraImages.orEmpty() == second.extraImages.orEmpty()
            },
            previewCurrent = { it.preview(currentNames) },
            previewOther = { it.preview(targetNames) },
            keyOf = { _, message -> message.id },
        )
    }

    fun open(
        conversation: Conversation, revealMessageId: Long? = null, searchTerm: String? = null, bookmarkedOnly: Boolean = false,
    ) = work(R.string.error_storage, navigation = true) {
        openChat(conversation.id, revealMessageId, searchTerm, bookmarkedOnly)
    }

    private suspend fun openChat(
        id: String, revealMessageId: Long? = null, searchTerm: String? = null, bookmarkedOnly: Boolean = false,
    ) {
        if (ui.value.writingBackup && withContext(Dispatchers.IO) { storage.dao.replyCheckpoint(id) != null } &&
            ui.value.writingBackup
        ) {
            setError(R.string.recover_after_backup)
            return
        }
        val live = ui.value.replyChat?.takeIf { it.conversation.id == id }
        suspend fun loadSavedChat() = withContext(Dispatchers.IO) {
            val restored = !ui.value.writingBackup && storage.recoverReply(id)
            val updated = requireNotNull(storage.dao.conversation(id))
            val card = if (updated.isPlain) null else CharacterCards.read(storage.originalCard(updated).readBytes())
            val chat = readChat(updated, card)
            Triple(chat, storage.loadDraft(id, chat.lastUserIndex), restored)
        }
        // The running request owns its checkpoint, so opening that chat must not recover it.
        val inProgress = live?.let { chat ->
            val draft = withContext(Dispatchers.IO) { storage.loadDraft(id, chat.lastUserIndex) }
            Triple(chat, draft, false).takeIf { ui.value.replyChat != null }
        }
        val (savedChat, draft, recovered) = inProgress ?: loadSavedChat()
        val savedRound = if (inProgress == null && id !in ui.value.unfinishedReplyRounds) {
            withContext(Dispatchers.IO) { storage.loadUnfinishedRound(id, savedChat.messages) }
        } else null
        val resumeId = id.takeUnless { savedChat.conversation.isArchived }
        if (resumeId != null && resumeId != ui.value.lastOpenedChatId) storage.recordOpenedChat(resumeId)
        mutable.update { current ->
            val chat = current.replyChat?.takeIf { it.conversation.id == id } ?: savedChat
            val readingKey = chat.readingPosition?.messageKey
            val showRecoveredReply = recovered && chat.messages.none { it.id == readingKey }
            val explicit = revealMessageId?.takeIf { target -> chat.messages.any { it.id == target } }
            val opening = explicit?.let { ChatOpeningMessage(it, temporary = true, searchTerm = searchTerm, bookmarkedOnly = bookmarkedOnly) }
                ?: chat.lastAssistantMessage?.id?.takeIf { showRecoveredReply }?.let { ChatOpeningMessage(it) }
            val feedback = current.backgroundReplyFeedback[id]
            current.copy(
                active = chat.copy(openingMessage = opening),
                lastOpenedChatId = resumeId ?: current.lastOpenedChatId,
                modelRecovery = null,
                error = if (recovered) R.string.recovered_reply else feedback?.error,
                notice = null,
                replyRetryAction = feedback?.retryAction.takeUnless { recovered },
                pendingReplyRecovery = feedback?.pendingReplyRecovery.takeUnless { recovered },
                backgroundReplyFeedback = current.backgroundReplyFeedback - id,
                unfinishedReplyRounds = if (savedRound != null && id !in current.unfinishedReplyRounds) {
                    current.unfinishedReplyRounds + (id to savedRound)
                } else current.unfinishedReplyRounds,
            ).withDraft(id, draft)
        }
        if (recovered) refreshConversations()
    }

    fun clearOpeningMessage(chatId: String, opening: ChatOpeningMessage<Long>) = mutable.update { current ->
        val chat = current.active
        if (chat?.conversation?.id == chatId && chat.openingMessage === opening) {
            current.copy(active = chat.copy(openingMessage = null))
        } else current
    }

    private suspend fun readChat(conversation: Conversation, card: CharacterCard?) = storage.readChat(conversation, card)

    fun renameConversation(value: String, conversation: Conversation? = ui.value.active?.conversation) {
        conversation ?: return
        val title = cleanConversationTitle(value)
        if (title.isEmpty() || title == conversation.title) return
        work(R.string.error_storage) {
            check(storage.dao.rename(conversation.id, title) == 1)
            mutable.update { state ->
                val active = state.active
                state.copy(
                    active = if (active?.conversation?.id == conversation.id) {
                        active.copy(conversation = active.conversation.copy(title = title))
                    } else active,
                    conversations = state.conversations.map {
                        if (it.id == conversation.id) it.copy(title = title) else it
                    },
                )
            }
        }
    }

    fun moveToGroup(ids: Set<String>, value: String, onMoved: () -> Unit) {
        work(R.string.error_chat_group) {
            val groups = conversationGroupNames(ui.value.conversations.map(Conversation::chatGroup))
            saveGroupAssignments(ids, resolveConversationGroup(value, groups))
            mutable.update { it.copy(notice = R.string.chat_groups_updated) }
            onMoved()
        }
    }

    fun changeGroup(source: String, value: String?, onChanged: (String?) -> Unit) {
        work(R.string.error_chat_group) {
            val conversations = ui.value.conversations
            val groups = conversationGroupNames(conversations.map(Conversation::chatGroup))
            val destination = value?.let(::cleanConversationGroup)
            check(destination == null || (destination.isNotEmpty() && !hasConversationGroupNameConflict(destination, source, groups)))
            val ids = conversations.filter { matchesConversationGroup(it.chatGroup, source) }.mapTo(mutableSetOf(), Conversation::id)
            saveGroupAssignments(ids, destination)
            mutable.update { it.copy(notice = if (destination == null) R.string.chat_group_removed else R.string.chat_group_renamed) }
            onChanged(destination)
        }
    }

    private suspend fun saveGroupAssignments(ids: Set<String>, group: String?) {
        check(ids.isNotEmpty())
        storage.moveToGroup(ids, group)
        mutable.update { state ->
            val active = state.active
            state.copy(
                active = if (active != null && active.conversation.id in ids) {
                    active.copy(conversation = active.conversation.copy(chatGroup = group))
                } else active,
                conversations = state.conversations.map { if (it.id in ids) it.copy(chatGroup = group) else it },
            )
        }
    }

    fun saveUserRole(role: UserRole, replacing: UserRole? = null, onSaved: () -> Unit = {}) {
        work(R.string.error_saved_roles) {
            val roles = withContext(Dispatchers.IO) { savedUserRoles.save(role, replacing) }
            mutable.update { it.copy(userRoleLibrary = roles) }
            onSaved()
        }
    }

    fun removeUserRole(role: UserRole, onRemoved: () -> Unit = {}) {
        work(R.string.error_saved_roles) {
            val roles = withContext(Dispatchers.IO) { savedUserRoles.remove(role) }
            mutable.update { it.copy(userRoleLibrary = roles) }
            onRemoved()
        }
    }

    fun setDefaultUserRole(role: UserRole?, onSaved: () -> Unit) {
        work(R.string.error_saved_roles) {
            val library = withContext(Dispatchers.IO) { savedUserRoles.setDefault(role) }
            mutable.update { it.copy(userRoleLibrary = library) }
            onSaved()
        }
    }

    fun changeUserRole(value: String, description: String, onSaved: () -> Unit) {
        val chat = ui.value.active ?: return
        val name = cleanConversationTitle(value)
        val persona = description.trim()
        if (persona.length > MAX_USER_PERSONA_LENGTH) return
        if (name == chat.conversation.userName && persona == chat.conversation.userPersona) return
        work(R.string.error_roleplay_save) {
            val updatedAt = System.currentTimeMillis()
            check(storage.dao.setUserRole(chat.conversation.id, name, persona, updatedAt) == 1)
            val conversation = chat.conversation.copy(userName = name, userPersona = persona, updatedAt = updatedAt)
            mutable.update { it.copy(active = chat.copy(conversation = conversation)) }
            onSaved()
            refreshConversations()
        }
    }

    suspend fun savedMessageTranslations(chatId: String, message: String): List<SavedMessageTranslation> =
        withContext(Dispatchers.IO) { storage.translations.find(chatId, message) }

    suspend fun translateChatMessage(chatId: String, message: String, target: Locale): String {
        val snapshot = ui.value
        if (snapshot.active?.conversation?.id != chatId) throw CancellationException()
        val connection = snapshot.connection ?: throw ModelError("translation_connection")
        val translated = modelClient.translateMessage(connection, message, target)
        withContext(Dispatchers.IO) { runCatching { storage.translations.save(chatId, message, target, translated) } }
        return translated
    }

    suspend fun draftPlayerReply(chatId: String, draft: String): String {
        val state = ui.value
        val chat = state.active?.takeIf { it.conversation.id == chatId } ?: throw CancellationException()
        val connection = state.connection ?: throw ModelError("reply_draft_connection")
        val history = withContext(Dispatchers.Default) { chat.messages.map(Message::toTurn) }
        return modelClient.draftPlayerReply(connection, chat.prompt(), history, draft)
    }

    suspend fun draftChapterRecap(chatId: String, chapter: List<ChatTurn>): ChapterRecap {
        val state = ui.value
        val chat = state.active?.takeIf { it.conversation.id == chatId } ?: throw CancellationException()
        val connection = state.connection ?: throw ModelError("chapter_recap_connection")
        return modelClient.draftChapterRecap(connection, chapter, chat.conversation.userName, chat.card?.chatName.orEmpty())
    }

    suspend fun draftMemory(chatId: String, notes: String, notesOnly: Boolean = false): String {
        val state = ui.value
        val chat = state.active?.takeIf { it.conversation.id == chatId } ?: throw CancellationException()
        val connection = state.connection ?: throw ModelError("memory_connection")
        if (notesOnly) return modelClient.condenseMemory(connection, notes)
        val history = withContext(Dispatchers.Default) { chat.messages.map(Message::toTurn) }
        return modelClient.draftMemory(
            connection, history, notes, chat.conversation.userName, chat.card?.chatName.orEmpty(),
            chat.conversation.generationSettings().historyLength,
        )
    }

    fun changeMemory(value: String, onSaved: () -> Unit) {
        val chat = ui.value.active ?: return
        val memory = value.trim()
        if (memory.length > MAX_CONVERSATION_MEMORY_LENGTH || memory == chat.conversation.memory) return
        work(R.string.error_memory_save) {
            val updatedAt = System.currentTimeMillis()
            check(storage.dao.setMemory(chat.conversation.id, memory, updatedAt) == 1)
            val conversation = chat.conversation.copy(memory = memory, updatedAt = updatedAt)
            mutable.update { it.copy(active = chat.copy(conversation = conversation)) }
            refreshConversations()
            onSaved()
        }
    }

    fun changeReplyInstructions(value: String, onSaved: () -> Unit) {
        val chat = ui.value.active ?: return
        val instructions = value.trim()
        if (instructions.length > MAX_REPLY_INSTRUCTIONS_LENGTH || instructions == chat.conversation.replyInstructions) return
        work(R.string.error_reply_instructions_save) {
            val updatedAt = System.currentTimeMillis()
            check(storage.dao.setReplyInstructions(chat.conversation.id, instructions, updatedAt) == 1)
            val conversation = chat.conversation.copy(replyInstructions = instructions, updatedAt = updatedAt)
            mutable.update { it.copy(active = chat.copy(conversation = conversation)) }
            refreshConversations()
            onSaved()
        }
    }

    fun changeAuthorNote(note: AuthorNote?, onSaved: () -> Unit) {
        val chat = ui.value.active ?: return
        if (note == chat.authorNote) return
        work(R.string.error_author_note_save) {
            val saved = encodeAuthorNote(note)
            val updatedAt = System.currentTimeMillis()
            check(storage.dao.setAuthorNote(chat.conversation.id, saved, updatedAt) == 1)
            val conversation = chat.conversation.copy(authorNoteJson = saved, updatedAt = updatedAt)
            mutable.update { it.copy(active = chat.copy(conversation = conversation)) }
            refreshConversations()
            onSaved()
        }
    }

    fun changePromptOverrides(overrides: ChatPromptOverrides, onSaved: () -> Unit) {
        val chat = ui.value.active ?: return
        if (overrides == chat.promptOverrides) return
        work(R.string.error_prompt_overrides_save) {
            val saved = encodeChatPromptOverrides(overrides)
            val updatedAt = System.currentTimeMillis()
            check(storage.dao.setPromptOverrides(chat.conversation.id, saved, updatedAt) == 1)
            val conversation = chat.conversation.copy(promptOverridesJson = saved, updatedAt = updatedAt)
            mutable.update { it.copy(active = chat.copy(conversation = conversation)) }
            refreshConversations()
            onSaved()
        }
    }

    suspend fun loadGenerationPresets() = withContext(Dispatchers.IO) {
        storage.savedGenerationPresets.load()
    }.also(::updatePresetAvailability)

    suspend fun saveGenerationPreset(preset: GenerationPreset, replacing: GenerationPreset?) = withContext(Dispatchers.IO) {
        storage.savedGenerationPresets.save(preset, replacing)
    }.also(::updatePresetAvailability)

    suspend fun importGenerationPreset(uri: Uri) = withContext(Dispatchers.IO) {
        openHistory(uri).use { storage.savedGenerationPresets.importSillyTavern(it, documentName(uri)) }
    }.also { updatePresetAvailability(it.presets) }

    suspend fun removeGenerationPreset(preset: GenerationPreset) = withContext(Dispatchers.IO) {
        storage.savedGenerationPresets.remove(preset)
    }.also(::updatePresetAvailability)

    private fun updatePresetAvailability(presets: List<GenerationPreset>) {
        mutable.update { it.copy(hasSavedGenerationPresets = presets.isNotEmpty()) }
    }

    fun changeNewChatGeneration(settings: GenerationSettings, onSaved: () -> Unit) {
        if (ui.value.newChatGeneration == settings) return
        work(R.string.error_save_new_chat_generation) {
            withContext(Dispatchers.IO) { storage.saveNewChatGeneration(settings) }
            mutable.update { it.copy(newChatGeneration = settings) }
            onSaved()
        }
    }

    fun changeGenerationSettings(settings: GenerationSettings, retryFailedReply: Boolean = false, onSaved: () -> Unit) {
        val current = ui.value
        val chat = current.active ?: return
        if (chat.conversation.generationSettings() == settings) return
        val recovery = current.generationReplyRecovery
        val retry = if (retryFailedReply) recovery ?: return else null
        work(R.string.error_generation_save) {
            mutable.update { it.copy(pendingReplyRecovery = recovery, error = current.error.takeIf { recovery != null }) }
            val updatedAt = System.currentTimeMillis()
            val advancedSampling = settings.advancedSampling.toJson()?.toString()
            check(storage.dao.setGenerationSettings(
                chat.conversation.id, settings.temperature, settings.maxOutputTokens, settings.historyLength.storedId,
                settings.deepSeekThinking.storedId, advancedSampling, updatedAt,
            ) == 1)
            val conversation = chat.conversation.copy(
                generationTemperature = settings.temperature,
                maxOutputTokens = settings.maxOutputTokens,
                historyLength = settings.historyLength.storedId,
                deepSeekThinking = settings.deepSeekThinking.storedId,
                advancedSamplingJson = advancedSampling,
                updatedAt = updatedAt,
            )
            mutable.update { it.copy(active = chat.copy(conversation = conversation), error = null, pendingReplyRecovery = null) }
            refreshConversations()
            onSaved()
        }?.invokeOnCompletion { cause ->
            val pending = retry ?: return@invokeOnCompletion
            val updated = ui.value
            val saved = updated.active?.conversation?.takeIf { it.id == pending.chatId }
            if (cause == null && updated.error == null && saved?.generationSettings() == settings &&
                updated.connection?.id == pending.failedModel
            ) {
                send(pending.action, pending.round, resumingRound = pending.resumingRound)
            }
        }
    }

    fun setPinned(pinned: Boolean, conversation: Conversation? = ui.value.active?.conversation) {
        if (conversation == null || conversation.isPinned == pinned) return
        work(R.string.error_storage) {
            check(storage.dao.setPinned(conversation.id, pinned) == 1)
            mutable.update { state ->
                val active = state.active
                state.copy(
                    active = if (active?.conversation?.id == conversation.id) {
                        active.copy(conversation = active.conversation.copy(isPinned = pinned))
                    } else active,
                    conversations = state.conversations.map {
                        if (it.id == conversation.id) it.copy(isPinned = pinned) else it
                    },
                    notice = if (pinned) R.string.chat_pinned else R.string.chat_unpinned,
                )
            }
        }
    }

    fun setArchived(archived: Boolean, conversation: Conversation? = ui.value.active?.conversation) {
        if (conversation == null || conversation.isArchived == archived) return
        moveArchivedChats(setOf(conversation.id), archived, closeActive = true)
    }

    fun archiveSelected(ids: List<String>, archived: Boolean, onMoved: () -> Unit) {
        moveArchivedChats(ids.toSet(), archived, onMoved = onMoved)
    }

    fun undoArchiveMove(move: ChatArchiveMove<String>) {
        if (ui.value.archiveMove !== move) return
        moveArchivedChats(move.chatIds, !move.archived, undo = move)
    }

    fun dismissArchiveMove(move: ChatArchiveMove<String>) = mutable.update {
        if (it.archiveMove === move) it.copy(archiveMove = null) else it
    }

    private fun moveArchivedChats(
        requested: Set<String>,
        archived: Boolean,
        closeActive: Boolean = false,
        undo: ChatArchiveMove<String>? = null,
        onMoved: () -> Unit = {},
    ) {
        val selected = ui.value.conversations.filter { it.id in requested && it.isArchived != archived }.map { it.id }
        if (selected.isEmpty()) {
            undo?.let(::dismissArchiveMove)
            return
        }
        val error = when {
            undo != null -> R.string.error_undo_archive_move
            closeActive -> R.string.error_storage
            else -> R.string.error_move_selected_chats
        }
        work(error) {
            check(undo != null || selected.size == requested.size)
            withContext(Dispatchers.IO) { storage.archiveSelected(selected, archived) }
            val moved = selected.toSet()
            mutable.update { state ->
                val active = state.active
                val movedActive = active?.takeIf { it.conversation.id in moved }
                val closesActive = closeActive && movedActive != null
                state.copy(
                    conversations = state.conversations.map {
                        if (it.id in moved) it.copy(isArchived = archived) else it
                    },
                    active = when {
                        closesActive -> null
                        movedActive != null -> movedActive.copy(conversation = movedActive.conversation.copy(isArchived = archived))
                        else -> active
                    },
                    draft = if (closesActive) "" else state.draft,
                    draftImages = if (closesActive) emptyList() else state.draftImages,
                    archiveMove = if (undo == null) ChatArchiveMove(moved, archived) else null,
                    notice = R.string.archive_move_undone.takeIf { undo != null },
                )
            }
            onMoved()
        }
    }

    fun deleteArchivedChat(id: String) {
        val conversation = ui.value.active?.conversation ?: return
        if (conversation.id != id || !conversation.isArchived) return
        work(R.string.error_delete_chat) {
            val (cleaned, deletedSources) = withContext(NonCancellable + Dispatchers.IO) {
                val cleaned = storage.deleteArchived(id)
                cleaned to storage.deletedStorySources()
            }
            mutable.update { current ->
                current.copy(
                    conversations = current.conversations.filterNot { it.id == id },
                    deletedStorySources = deletedSources,
                    draftChats = current.draftChats - id,
                    unfinishedReplyRounds = current.unfinishedReplyRounds - id,
                    active = null,
                    draft = "",
                    draftImages = emptyList(),
                    notice = if (cleaned) R.string.chat_deleted else R.string.chat_delete_cleanup_pending,
                )
            }
        }
    }

    fun setMessageBookmark(messageId: Long, bookmarked: Boolean) {
        val chat = ui.value.active ?: return
        val index = chat.messages.indexOfFirst { it.id == messageId }
        val message = chat.messages.getOrNull(index) ?: return
        if (message.bookmarked == bookmarked) return
        work(R.string.error_message_bookmark) {
            val updatedAt = System.currentTimeMillis()
            storage.setMessageBookmark(chat.conversation.id, messageId, bookmarked, updatedAt)
            val messages = chat.messages.toMutableList().apply { set(index, message.copy(bookmarked = bookmarked)) }
            mutable.update { current ->
                current.copy(active = current.active?.copy(
                    conversation = chat.conversation.copy(updatedAt = updatedAt),
                    messages = messages,
                ))
            }
            refreshConversations()
        }
    }

    fun saveMessageChapter(messageId: Long, chapter: ChatChapter?, onSaved: () -> Unit): Job? {
        val chat = ui.value.active ?: return null
        val index = chat.messages.indexOfFirst { it.id == messageId }
        val message = chat.messages.getOrNull(index) ?: return null
        return work(R.string.error_chapter_save) {
            val encoded = chapter?.encode()
            withContext(Dispatchers.IO) {
                check(storage.dao.setMessageChapter(chat.conversation.id, messageId, encoded) == 1)
            }
            val messages = chat.messages.toMutableList().apply { set(index, message.copy(chapterJson = encoded)) }
            mutable.update { current -> current.copy(active = current.active?.copy(messages = messages)) }
            onSaved()
        }
    }

    fun setMessageExcluded(messageId: Long, excluded: Boolean) {
        val chatId = ui.value.active?.conversation?.id ?: return
        setMessagesExcluded(chatId, setOf(messageId), excluded)
    }

    fun setMessagesExcluded(chatId: String, messageIds: Set<Long>, excluded: Boolean, onSaved: () -> Unit = {}) {
        val chat = ui.value.active?.takeIf { it.conversation.id == chatId } ?: return
        if (messageIds.isEmpty()) return
        val selected = chat.messages.filter { it.id in messageIds }
        if (selected.size != messageIds.size) return
        val changed = selected.filter { it.excludedFromContext != excluded }.mapTo(mutableSetOf(), Message::id)
        if (changed.isEmpty()) return

        work(R.string.error_message_context) {
            val updatedAt = System.currentTimeMillis()
            storage.setMessagesExcluded(chatId, changed, excluded, updatedAt)
            val messages = chat.messages.map { message ->
                if (message.id in changed) message.copy(excludedFromContext = excluded) else message
            }
            mutable.update {
                it.copy(active = chat.copy(conversation = chat.conversation.copy(updatedAt = updatedAt), messages = messages))
            }
            onSaved()
            refreshConversations()
        }
    }

    fun deleteMessage(messageId: Long, onDeleted: () -> Unit = {}) {
        deleteMessages(setOf(messageId), onDeleted)
    }

    fun deleteMessages(messageIds: Set<Long>, onDeleted: () -> Unit = {}) {
        if (messageIds.isEmpty()) return
        val current = ui.value
        val chat = current.active ?: return
        val remaining = chat.messages.filterNot { it.id in messageIds }
        if (chat.messages.size - remaining.size != messageIds.size) return
        val id = chat.conversation.id
        val before = chat.lastUserIndex
        val after = remaining.indexOfLast { it.role == "user" }
        val readingPosition = chat.readingPosition?.let { position ->
            val index = chat.messages.indexOfFirst { it.id == position.messageKey }
            readingMessageAfterDeletion(index, chat.messages.size) { chat.messages[it].id in messageIds }?.let { anchor ->
                val offset = if (anchor == index) position.scrollOffset else 0
                ChatReadingPosition(chat.messages[anchor].id, offset, remaining.size)
            }
        }
        work(if (messageIds.size == 1) R.string.error_delete_message else R.string.error_delete_selected_messages) {
            val updatedAt = System.currentTimeMillis()
            withContext(NonCancellable + Dispatchers.IO) {
                if (after != before) {
                    storage.commitDraft(id, ChatDraft(after, current.draft, beforeDeletion = before, images = current.draftImages))
                }
                storage.deleteMessages(id, messageIds, updatedAt)
                if (readingPosition != chat.readingPosition) storage.saveReadingPosition(id, readingPosition)
                val originals = chat.messages.filter { it.id in messageIds }.flatMap { message ->
                    listOf(message.content) + chat.replyVariants[message.id].orEmpty().map(ReplyVersion::content)
                }
                runCatching { storage.translations.remove(id, originals) }
            }
            val updated = chat.copy(
                conversation = chat.conversation.copy(updatedAt = updatedAt),
                messages = remaining,
                replyVariants = chat.replyVariants - messageIds,
                readingPosition = readingPosition,
            )
            mutable.update {
                it.copy(
                    active = updated,
                    notice = if (messageIds.size == 1) R.string.message_deleted else R.string.selected_messages_deleted,
                )
            }
            onDeleted()
            refreshConversations()
        }
    }

    fun selectReplyCharacter(chatId: String, uri: Uri) = selectReplyCharacter(chatId, {}) {
        requireNotNull(app.contentResolver.openInputStream(uri)).use { it.readBounded(CharacterCards.MAX_FILE_BYTES) }
    }

    fun selectReplyCharacter(chatId: String, character: LibraryCharacter<Conversation>, onSelected: () -> Unit) =
        selectReplyCharacter(chatId, onSelected) { readLibraryCardBytes(character) }

    fun selectSavedReplyCharacter(chatId: String, cardId: String, onSelected: () -> Unit = {}) =
        selectReplyCharacter(chatId, onSelected) { requireNotNull(storage.dao.replyCharacter(chatId, cardId)) }

    private fun selectReplyCharacter(chatId: String, onSelected: () -> Unit, load: suspend () -> ByteArray) =
        work(R.string.error_reply_character) {
            if (ui.value.active?.conversation?.id != chatId) return@work
            val snapshot = withContext(Dispatchers.IO) {
                ReplyCharacterCard.from(load()).takeIf { storage.canStoreReplyCharacter(chatId, it) }
            }
            if (snapshot == null) {
                setError(R.string.error_reply_character_capacity)
                return@work
            }
            mutable.update { it.copy(nextReplyCharacter = NextReplyCharacter(chatId, snapshot)) }
            onSelected()
        }

    fun keepReplyCharacter() {
        val snapshot = ui.value.temporaryReplySnapshot ?: return
        setPreferredReplyCharacter(snapshot)
    }

    fun saveReplyCharacterForChat() {
        val snapshot = ui.value.nextReplySnapshot ?: return
        changeSavedReplyCharacters(R.string.saved_reply_character_added) { id ->
            storage.saveReplyCharacters(id, listOf(snapshot))
        }
    }

    fun saveHistoricalSpeakers(characters: List<LibraryCharacter<Conversation>>, onSaved: () -> Unit) =
        changeSavedReplyCharacters(R.string.historical_speakers_added, onSaved) { id ->
            val snapshots = characters.map { character ->
                val bytes = readLibraryCardBytes(character)
                require(characterCardId(bytes) == character.contentId)
                ReplyCharacterCard.from(bytes)
            }
            storage.saveReplyCharacters(id, snapshots)
        }

    fun removeSavedReplyCharacter(cardId: String) =
        changeSavedReplyCharacters(R.string.saved_reply_character_removed) { id -> storage.removeSavedReplyCharacter(id, cardId) }

    fun editSpeakerList(chatId: String, edit: SpeakerListEdit<Conversation>, onSaved: () -> Unit) =
        work(R.string.error_manage_speakers) {
            val chat = ui.value.active?.takeIf { it.conversation.id == chatId } ?: return@work
            val (update, roundOrder) = try {
                withContext(Dispatchers.IO) {
                    val update = resolveSpeakerList(edit, chat.savedReplyCharacters, chat.preferredReplySnapshot, ::readLibraryCardBytes)
                    update to storage.replaceSpeakerList(chatId, update)
                }
            } catch (_: SpeakerSettingsLimit) {
                setError(R.string.error_manage_speakers_capacity)
                return@work
            }
            val revised = chat.copy(
                conversation = chat.conversation.copy(
                    preferredReplyCharacterId = update.preferred?.id,
                    replyRoundOrder = roundOrder,
                ),
                savedReplyCharacters = update.saved,
                preferredReplySnapshot = update.preferred,
            )
            mutable.update { state ->
                state.copy(
                    active = revised,
                    conversations = state.conversations.map { if (it.id == chatId) revised.conversation else it },
                    nextReplyCharacter = state.nextReplyCharacter?.takeIf {
                        it.keepAfterSpeakerListEdit(chatId, chat.savedReplyCharacters, chat.preferredReplySnapshot, update)
                    },
                    notice = R.string.speaker_list_updated,
                )
            }
            onSaved()
        }

    private fun changeSavedReplyCharacters(
        @StringRes notice: Int,
        onSaved: () -> Unit = {},
        change: suspend (String) -> Unit,
    ) {
        val chat = ui.value.active ?: return
        val id = chat.conversation.id
        work(R.string.error_saved_reply_character) {
            val (saved, conversation) = withContext(Dispatchers.IO) {
                change(id)
                storage.dao.savedReplyCharacters(id).map(ReplyCharacterCard::from) to requireNotNull(storage.dao.conversation(id))
            }
            mutable.update { state ->
                state.copy(
                    active = chat.copy(savedReplyCharacters = saved, conversation = conversation),
                    conversations = state.conversations.map { if (it.id == id) conversation else it },
                    notice = notice,
                )
            }
            onSaved()
        }
    }

    fun clearReplyCharacter() {
        val state = ui.value
        if (state.working || state.streaming) return
        if (state.temporaryReplySnapshot != null) mutable.update { it.copy(nextReplyCharacter = null) }
        else if (state.usingPreferredSpeaker) setPreferredReplyCharacter(null)
    }

    private fun setPreferredReplyCharacter(snapshot: ReplyCharacterCard?) {
        val chat = ui.value.active ?: return
        work(R.string.error_preferred_reply_character) {
            withContext(Dispatchers.IO) { storage.setPreferredReplyCharacter(chat.conversation.id, snapshot) }
            mutable.update {
                it.copy(
                    active = chat.copy(
                        conversation = chat.conversation.copy(preferredReplyCharacterId = snapshot?.id),
                        preferredReplySnapshot = snapshot,
                    ),
                    nextReplyCharacter = it.nextReplyCharacter.takeUnless { pending -> pending?.chatId == chat.conversation.id },
                )
            }
            refreshConversations()
        }
    }

    fun continueWithCard(chatId: String, uri: Uri) = continueWithCard(chatId) {
        requireNotNull(app.contentResolver.openInputStream(uri)).use { it.readBounded(CharacterCards.MAX_FILE_BYTES) }
    }

    fun continueWithCard(chatId: String, character: LibraryCharacter<Conversation>) = continueWithCard(chatId) {
        readLibraryCardBytes(character)
    }

    private fun continueWithCard(chatId: String, loadCard: () -> ByteArray) = work(R.string.error_continue_character) {
        val source = ui.value.active?.takeIf { it.conversation.id == chatId && it.messages.isNotEmpty() } ?: return@work
        val (backup, card) = withContext(Dispatchers.IO) {
            val bytes = loadCard()
            val card = CharacterCards.read(bytes)
            val title = source.conversation.title.ifBlank { app.getString(R.string.plain_chat) }
            val formerSpeaker = source.card?.name ?: app.getString(R.string.assistant)
            val backup = readBackup(source.conversation, bytes)
                .freezeAssistantSpeakers(formerSpeaker)
                .copy(title = cleanConversationTitle("${card.name} · $title"))
                .withPreferredReplyCharacter(null)
            backup to card
        }
        openCreatedChat(backup, card, source.conversation.modelOverride, branchSourceId = source.conversation.id)
    }

    fun branchFromMessage(
        messageId: Long,
        reply: String? = null,
        regenerate: Boolean = false,
        onBranched: () -> Unit = {},
    ) {
        val snapshot = ui.value
        val chat = snapshot.active ?: return
        val index = chat.messages.indexOfFirst { it.id == messageId }
        val message = chat.messages.getOrNull(index) ?: return
        if (reply != null && (message.role != "assistant" || reply !in chat.alternatives[messageId].orEmpty())) return
        if (regenerate && (
                snapshot.modelRecovery != null || index == chat.messages.lastIndex ||
                    ChatPreviewAction.Regenerate !in chatPreviewActions(chat.messages.take(index + 1).map(Message::toTurn), "")
            )
        ) return
        var createdId: String? = null
        val job = work(R.string.error_branch_chat) {
            val backup = withContext(Dispatchers.IO) {
                storage.commitDraft(chat.conversation.id, ChatDraft(chat.lastUserIndex, snapshot.draft, images = snapshot.draftImages))
                val prefix = prefixBackup(chat, index)
                if (reply != null) prefix.withReplyVersion(reply) else prefix
            }
            openCreatedChat(backup, chat.card, chat.conversation.modelOverride, branchSourceId = chat.conversation.id)
            createdId = ui.value.active?.conversation?.id
            mutable.update { current ->
                current.copy(messageBranchNotice = createdId?.let { MessageBranchNotice(it, chat.conversation.id, messageId) })
            }
            onBranched()
        }
        if (regenerate) job?.invokeOnCompletion { cause ->
            if (cause == null && createdId != null && ui.value.active?.conversation?.id == createdId) send(SendAction.Regenerate)
        }
    }

    fun dismissMessageBranchNotice(id: String) = mutable.update {
        if (it.messageBranchNotice?.branchId == id) it.copy(messageBranchNotice = null) else it
    }

    private suspend fun prefixBackup(chat: ActiveChat, index: Int): ChatBackup {
        val sourceTitle = chat.conversation.title.ifBlank { app.getString(R.string.plain_chat) }
        return chat.toBackup(
            readCardBytes(chat.conversation),
            title = cleanConversationTitle(app.getString(R.string.branch_title, sourceTitle)),
            included = chat.messages.take(index + 1),
        )
    }

    fun editMessage(
        messageId: Long,
        content: String,
        sendInNewChat: Boolean = false,
        saveInThisChat: Boolean = false,
        images: List<ChatImage>? = null,
        onSaved: () -> Unit = {},
    ): Job? {
        val state = ui.value
        val chat = state.active ?: return null
        val index = chat.messages.indexOfFirst { it.id == messageId && it.role == "user" }
        val message = chat.messages.getOrNull(index) ?: return null
        val edited = message.toTurn().withUserEdit(content, images, sendInNewChat) ?: return null
        val id = chat.conversation.id
        if (!sendInNewChat && (saveInThisChat || index == chat.messages.lastIndex)) {
            return work(R.string.error_edit_message) {
                val updatedAt = System.currentTimeMillis()
                val updated = message.copy(
                    content = edited.content, image = edited.images.firstOrNull(), extraImages = edited.images.encodeExtraImages(),
                )
                withContext(Dispatchers.IO) {
                    storage.editUserMessage(id, messageId, edited.content, edited.images, updatedAt, allowEarlier = saveInThisChat)
                }
                mutable.update {
                    it.copy(active = chat.copy(
                        conversation = chat.conversation.copy(updatedAt = updatedAt),
                        messages = chat.messages.toMutableList().apply { set(index, updated) },
                    ))
                }
                onSaved()
                refreshConversations()
            }
        }

        var createdId: String? = null
        val job = work(R.string.error_branch_chat) {
            val backup = withContext(Dispatchers.IO) {
                storage.commitDraft(id, ChatDraft(chat.lastUserIndex, state.draft, images = state.draftImages))
                val prefix = prefixBackup(chat, index)
                prefix.copy(
                    title = prefix.title.takeUnless { sendInNewChat },
                    turns = prefix.turns.dropLast(1) + edited,
                )
            }
            openCreatedChat(backup, chat.card, chat.conversation.modelOverride, branchSourceId = id)
            createdId = ui.value.active?.conversation?.id
            onSaved()
        }
        if (sendInNewChat) job?.invokeOnCompletion { cause ->
            if (cause == null && createdId != null && ui.value.active?.conversation?.id == createdId) send(SendAction.Retry)
        }
        return job
    }

    fun editReply(messageId: Long, content: String, saveInThisChat: Boolean = false, onSaved: () -> Unit = {}) {
        val state = ui.value
        val chat = state.active ?: return
        val index = chat.messages.indexOfFirst { it.id == messageId && it.role == "assistant" }
        if (index == -1 || content.isBlank() || content.length > ChatBackups.MAX_TURN_CHARS ||
            content == chat.messages[index].content
        ) return
        val id = chat.conversation.id
        if (index == chat.messages.lastIndex || saveInThisChat) {
            work(R.string.error_edit_message) {
                val active = withContext(Dispatchers.IO) {
                    storage.editReply(id, messageId, content)
                    readChat(requireNotNull(storage.dao.conversation(id)), chat.card)
                }
                mutable.update { it.copy(active = active) }
                onSaved()
                refreshConversations()
            }
        } else {
            work(R.string.error_branch_chat) {
                val backup = withContext(Dispatchers.IO) {
                    storage.commitDraft(id, ChatDraft(chat.lastUserIndex, state.draft, images = state.draftImages))
                    prefixBackup(chat, index).withReplyVersion(content)
                }
                openCreatedChat(backup, chat.card, chat.conversation.modelOverride, branchSourceId = id)
                onSaved()
            }
        }
    }

    fun switchReply(direction: Int) {
        val chat = ui.value.active ?: return
        val last = chat.lastAssistantMessage ?: return
        val replies = chat.alternatives[last.id] ?: return
        val selection = replies.indexOf(last.content)
        if (selection < 0) return
        val content = replies.getOrNull(selection + direction) ?: return
        chooseReplyVersion(last.id, content)
    }

    fun chooseReplyVersion(messageId: Long, content: String, allowEarlier: Boolean = false, onSaved: () -> Unit = {}) {
        val chat = ui.value.active ?: return
        if (!allowEarlier && chat.lastAssistantMessage?.id != messageId) return
        val id = chat.conversation.id
        work(R.string.error_storage) {
            val active = withContext(Dispatchers.IO) {
                storage.switchReply(id, messageId, content, allowEarlier)
                readChat(requireNotNull(storage.dao.conversation(id)), chat.card)
            }
            mutable.update { it.copy(active = active) }
            refreshConversations()
            onSaved()
        }
    }

    fun deleteReplyVersion(messageId: Long, content: String, onSaved: () -> Unit) {
        val chat = ui.value.active ?: return
        work(R.string.error_delete_reply_version) {
            val active = withContext(Dispatchers.IO) {
                storage.deleteReplyVersion(chat.conversation.id, messageId, content)
                readChat(chat.conversation, chat.card)
            }
            mutable.update { it.copy(active = active, notice = R.string.reply_version_deleted) }
            refreshConversations()
            onSaved()
        }
    }

    fun home() {
        if (ui.value.canSwitchChats) {
            mutable.update {
                it.copy(
                    active = null, modelRecovery = null, error = null, replyRetryAction = null, pendingReplyRecovery = null,
                    draft = "", draftImages = emptyList(),
                )
            }
        }
    }

    fun dismissImport() {
        if (!ui.value.working) mutable.update { it.copy(imported = null) }
    }

    fun rememberReadingPosition(chatId: String, position: ChatReadingPosition?) {
        val current = ui.value
        val chat = current.active?.takeIf { it.conversation.id == chatId } ?: return
        if (current.working || chat.readingPosition == position) return
        storage.saveReadingPosition(chatId, position)
        mutable.update {
            val revised = chat.copy(readingPosition = position)
            it.copy(active = revised, replyChat = if (it.replyingHere) revised else it.replyChat)
        }
    }

    fun flushDrafts() = storage.flushDrafts()

    fun setDraft(value: String) {
        val current = ui.value
        val chat = current.active ?: return
        if (current.working || current.committingMessage || value.length > MAX_CHAT_DRAFT_LENGTH) return
        val draft = ChatDraft(chat.lastUserIndex, value, images = current.draftImages)
        storage.queueDraft(chat.conversation.id, draft)
        mutable.update { it.withDraft(chat.conversation.id, draft) }
    }

    private suspend fun loadQuickPhrases() {
        val phrases = withContext(Dispatchers.IO) { storage.savedQuickPhrases.load() }
        mutable.update { it.copy(savedQuickPhrases = phrases) }
    }

    fun saveQuickPhrase(phrase: QuickPhrase, replacing: QuickPhrase?, onSaved: () -> Unit) =
        work(R.string.error_quick_phrases) {
            val phrases = withContext(Dispatchers.IO) { storage.savedQuickPhrases.save(phrase, replacing) }
            mutable.update { it.copy(savedQuickPhrases = phrases) }
            onSaved()
        }

    fun removeQuickPhrase(phrase: QuickPhrase, onRemoved: () -> Unit) = work(R.string.error_quick_phrases) {
        val phrases = withContext(Dispatchers.IO) { storage.savedQuickPhrases.remove(phrase) }
        mutable.update { it.copy(savedQuickPhrases = phrases) }
        onRemoved()
    }

    fun attachDraftImages(chatId: String, uris: List<Uri>): Job? =
        addDraftImages(chatId, uris.size, R.string.error_chat_image) { uris.map(::readChatImage) }

    suspend fun loadChatImage(uri: Uri): ChatImage = withContext(Dispatchers.IO) { readChatImage(uri) }

    fun pasteDraftImage(chatId: String) = pasteDraftImage(chatId) {
        app.getSystemService(ClipboardManager::class.java)?.primaryClip
    }

    fun pasteDraftImageFromKeyboard(chatId: String): Boolean {
        val clipboard = app.getSystemService(ClipboardManager::class.java) ?: return false
        val description = clipboard.primaryClipDescription ?: return false
        if (!description.hasMimeType("image/*") || description.hasMimeType("text/plain") ||
            description.hasMimeType("text/html")) return false
        val clip = clipboard.primaryClip ?: return false
        pasteDraftImage(chatId) { clip }
        return true
    }

    private fun pasteDraftImage(chatId: String, readClipboard: () -> ClipData?) =
        addDraftImages(chatId, 1, R.string.error_paste_chat_image) {
            val clip = requireNotNull(readClipboard())
            require(clip.itemCount == 1)
            val uri = requireNotNull(clip.getItemAt(0).uri)
            require(uri.scheme == "content")
            require(clip.description.hasMimeType("image/*") || app.contentResolver.getType(uri)?.startsWith("image/") == true)
            listOf(readChatImage(uri))
        }

    private fun addDraftImages(
        chatId: String, count: Int, @StringRes error: Int, read: suspend () -> List<ChatImage>,
    ): Job? {
        val current = ui.value
        val chat = current.active ?: return null
        if (count == 0 || chat.conversation.id != chatId || !current.canModifyChats || current.pendingDraftImages != null) return null
        if (current.draftImages.size + count > MAX_MESSAGE_IMAGES) {
            setError(R.string.error_too_many_message_images)
            return null
        }
        val draft = ChatDraft(chat.lastUserIndex, current.draft, images = current.draftImages)
        mutable.update { it.copy(pendingDraftImages = PendingDraftImages(chatId, draft)) }
        return viewModelScope.launch {
            try {
                val images = withContext(Dispatchers.IO) { read() }
                // Opening a chat reads its current draft before publishing the new active session.
                ui.first { it.canSwitchChats }
                val snapshot = ui.value
                if (snapshot.conversations.none { it.id == chatId }) return@launch
                val pending = requireNotNull(snapshot.pendingDraftImages)
                val updated = pending.draft.copy(images = pending.draft.images + images)
                storage.queueDraft(chatId, updated)
                mutable.update { it.withDraft(chatId, updated) }
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                if (ui.value.active?.conversation?.id == chatId) setError(error)
                else mutable.update { it.copy(fileNotice = error) }
            } finally {
                mutable.update { it.copy(pendingDraftImages = null) }
            }
        }
    }

    private fun readChatImage(uri: Uri): ChatImage {
        val bytes = requireNotNull(app.contentResolver.openInputStream(uri)).use {
            it.readBounded(MAX_CHAT_IMAGE_SOURCE_BYTES)
        }
        return encodeSelectedChatImage(bytes)
    }

    fun prepareChatImageExport(image: ChatImage, launchPicker: () -> Unit): Job? {
        if (ui.value.imageSaving) return null
        mutable.update { it.copy(imageSaving = true, notice = null) }
        return viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    // The document picker can outlive this activity or process.
                    val bytes = image.jpeg()
                    val stream = pendingChatImage.startWrite()
                    try {
                        stream.write(bytes)
                        pendingChatImage.finishWrite(stream)
                    } catch (failure: Exception) {
                        pendingChatImage.failWrite(stream)
                        throw failure
                    }
                }
                launchPicker()
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                withContext(Dispatchers.IO) { pendingChatImage.delete() }
                mutable.update { it.copy(imageSaving = false, notice = R.string.error_chat_image_export) }
            }
        }
    }

    fun finishChatImageExport(uri: Uri?) {
        mutable.update { it.copy(imageSaving = true) }
        viewModelScope.launch {
            val notice = withContext(Dispatchers.IO) {
                try {
                    if (uri == null) null else {
                        val bytes = pendingChatImage.openRead().use { it.readBounded(MAX_CHAT_IMAGE_BYTES) }
                        requireNotNull(app.contentResolver.openOutputStream(uri, "wt")).use { it.write(bytes) }
                        R.string.chat_image_saved
                    }
                } catch (failure: Exception) {
                    if (failure is CancellationException) throw failure
                    R.string.error_chat_image_export
                } finally {
                    pendingChatImage.delete()
                }
            }
            mutable.update { it.copy(imageSaving = false, notice = notice ?: it.notice) }
        }
    }

    fun removeDraftImage(chatId: String, index: Int) {
        val current = ui.value
        if (!current.canModifyChats || index !in current.draftImages.indices) return
        setDraftImages(chatId, current.draftImages.filterIndexed { position, _ -> position != index })
    }

    private fun setDraftImages(chatId: String, images: List<ChatImage>) {
        val current = ui.value
        val chat = current.active?.takeIf { it.conversation.id == chatId } ?: return
        if (images.size > MAX_MESSAGE_IMAGES) {
            setError(R.string.error_too_many_message_images)
            return
        }
        val draft = ChatDraft(chat.lastUserIndex, current.draft, images = images)
        storage.queueDraft(chatId, draft)
        mutable.update { it.withDraft(chatId, draft) }
    }

    fun showConnection() = openConnection(null)

    fun showChatConnection() {
        val id = ui.value.active?.conversation?.id ?: return
        openConnection(id)
    }

    fun changeModelForReply() = recoverModelConnection(offerSavedModels = true)

    fun repairChatConnection() = recoverModelConnection(offerSavedModels = false)

    private fun recoverModelConnection(offerSavedModels: Boolean) {
        val current = ui.value
        val chat = current.active ?: return
        if (!current.canModifyChats) return
        val pending = current.recoverableModelReply?.takeIf {
            it.action.previewAction in chatPreviewActions(chat.messages.map(Message::toTurn), current.draft, current.draftImages)
        }
        if (offerSavedModels && pending != null && current.profiles.entries.any { it.id != pending.failedModel }) {
            mutable.update { it.copy(modelRecovery = pending) }
        } else {
            openConnection(chat.conversation.id, pending)
        }
    }

    private fun openConnection(chatId: String?, pending: PendingSend? = null) = mutable.update { current ->
        current.copy(
            showConnection = true, connectionChatId = chatId, error = null, replyRetryAction = null,
            pendingSend = pending, modelRecovery = null,
            connectionTest = ConnectionTest.ModelUnavailable.takeIf {
                pending?.failureMessage == R.string.error_model_unavailable && pending.failedModel == current.connection?.id
            },
        )
    }

    fun dismissConnection() {
        if (ui.value.working) return
        resetConnectionTest()
        mutable.update {
            it.copy(
                showConnection = false, connectionChatId = null, pendingSend = null,
                error = it.pendingSend?.failureMessage,
                replyRetryAction = it.pendingSend?.retryAction,
            )
        }
    }

    fun testConnection(address: String, model: String, apiKey: String, streamReplies: Boolean = true) {
        val state = ui.value
        if (!state.showConnection || state.working || state.connectionTest == ConnectionTest.Checking) return
        val profile = ModelConnection.parse(address, model, apiKey, state.profiles.forAddress(address), streamReplies = streamReplies)
        mutable.update {
            it.copy(connectionTest = if (profile == null) ConnectionTest.Invalid else ConnectionTest.Checking, error = null)
        }
        if (profile == null) return
        testingConnection = viewModelScope.launch {
            val result = modelClient.testConnection(profile)
            mutable.update {
                coroutineContext.ensureActive()
                it.copy(connectionTest = result)
            }
        }
    }

    fun stopConnectionTest() {
        if (ui.value.connectionTest == ConnectionTest.Checking) resetConnectionTest(ConnectionTest.Stopped)
    }

    fun resetConnectionTest() = resetConnectionTest(null)

    private fun resetConnectionTest(result: ConnectionTest?) {
        testingConnection?.cancel()
        testingConnection = null
        mutable.update { it.copy(connectionTest = result) }
    }

    suspend fun listModels(address: String, apiKey: String): ModelCatalog {
        val endpoint = ModelEndpoint.parse(address, apiKey, ui.value.profiles.forAddress(address))
            ?: return ModelCatalog.Failure.Invalid
        return modelClient.listModels(endpoint)
    }

    fun saveConnection(
        address: String, model: String, apiKey: String, streamReplies: Boolean = true, resumeAfterSave: Boolean = true,
    ) {
        val current = ui.value
        if (current.connectionTest == ConnectionTest.Checking) return
        val chat = current.connectionChatId?.let { id -> current.active?.takeIf { it.conversation.id == id } ?: return }
        resetConnectionTest()
        val profile = ModelConnection.parse(address, model, apiKey, saved = current.profiles.forAddress(address), streamReplies = streamReplies)
        if (profile == null) {
            setError(R.string.error_profile)
            return
        }
        val next = current.pendingSend.takeIf { resumeAfterSave }
        work(R.string.error_secure_storage) {
            val profiles = withContext(Dispatchers.IO) { connections.save(profile, makeDefault = chat == null) }
            mutable.update { it.copy(profiles = profiles) }
            if (chat != null) {
                val override = profile.storageKey.takeUnless { chat.conversation.modelOverride == null && profiles.active?.id == profile.id }
                try {
                    applyChatModel(chat, override)
                } catch (failure: Exception) {
                    if (failure is CancellationException) throw failure
                    setError(R.string.error_chat_model_save)
                    return@work
                }
            }
            mutable.update { it.copy(showConnection = false, connectionChatId = null, pendingSend = null) }
        }?.invokeOnCompletion { cause ->
            val updated = ui.value
            if (cause == null && next != null && !updated.showConnection && updated.active?.conversation?.id == next.chatId) {
                send(next.action, next.round, resumingRound = next.resumingRound)
            }
        }
    }

    fun saveCatalogModels(address: String, apiKey: String, modelIds: List<String>, streamReplies: Boolean) {
        val current = ui.value
        if (!current.showConnection || current.connectionChatId != null || current.pendingSend != null ||
            current.connectionTest == ConnectionTest.Checking || modelIds.isEmpty()
        ) return
        work(R.string.error_secure_storage) {
            val profiles = withContext(Dispatchers.IO) {
                connections.addCatalogModels(address, apiKey, modelIds, streamReplies)
            }
            resetConnectionTest()
            mutable.update { it.copy(profiles = profiles, showConnection = false, notice = R.string.catalog_models_saved) }
        }
    }

    fun selectDefaultModel(id: ConnectionId) {
        val profiles = ui.value.profiles
        if (profiles.active?.id == id || profiles.find(id) == null) return
        work(R.string.error_default_model_save) {
            val updated = withContext(Dispatchers.IO) { connections.selectDefault(id) }
            mutable.update { it.copy(profiles = updated) }
        }
    }

    fun selectChatModel(id: ConnectionId?) {
        val current = ui.value
        val chat = current.active ?: return
        val modelOverride = if (id == null) null else current.profiles.find(id)?.storageKey ?: return
        if (chat.conversation.modelOverride == modelOverride) return
        work(R.string.error_chat_model_save) { applyChatModel(chat, modelOverride) }
    }

    fun cancelModelRecovery() {
        if (ui.value.working) return
        mutable.update {
            it.copy(
                modelRecovery = null, error = it.modelRecovery?.failureMessage,
                replyRetryAction = it.modelRecovery?.retryAction,
            )
        }
    }

    fun sendWithModel(id: ConnectionId) {
        val current = ui.value
        val pending = current.modelRecovery ?: return
        val chat = current.active?.takeIf { it.conversation.id == pending.chatId } ?: return
        val model = current.profiles.find(id)?.takeUnless { it.id == pending.failedModel } ?: return
        work(R.string.error_chat_model_save) {
            applyChatModel(chat, model.storageKey)
            mutable.update { it.copy(modelRecovery = null) }
        }?.invokeOnCompletion { cause ->
            val updated = ui.value
            if (cause == null && updated.modelRecovery == null &&
                updated.active?.conversation?.id == pending.chatId && updated.connection?.id == id
            ) {
                send(pending.action, pending.round, resumingRound = pending.resumingRound)
            }
        }
    }

    private suspend fun applyChatModel(chat: ActiveChat, modelOverride: String?) {
        if (chat.conversation.modelOverride == modelOverride) return
        check(storage.dao.setModelOverride(chat.conversation.id, modelOverride) == 1)
        val conversation = chat.conversation.copy(modelOverride = modelOverride)
        mutable.update { state ->
            state.copy(
                active = chat.copy(conversation = conversation),
                conversations = state.conversations.map { if (it.id == conversation.id) conversation else it },
            )
        }
    }

    fun removeConnection(id: ConnectionId) {
        val current = ui.value
        if (!current.showConnection || current.working || current.connectionTest == ConnectionTest.Checking ||
            current.profiles.find(id) == null
        ) return
        resetConnectionTest()
        work(R.string.error_remove_connection) {
            val profiles = withContext(Dispatchers.IO) { connections.remove(id) }
            mutable.update { it.copy(profiles = profiles, notice = R.string.connection_removed) }
        }
    }

    fun stop() {
        reply?.cancel(ReplyStopped())
    }

    private suspend fun storedReplyCard(chatId: String, cardId: String): CharacterCard =
        withContext(Dispatchers.IO) {
            CharacterCards.read(requireNotNull(storage.dao.replyCharacter(chatId, cardId)))
        }

    fun worldBookTrial(snapshot: TavernState, line: String?, edit: WorldBookTrialEdit?): WorldBookTrial {
        val chat = requireNotNull(snapshot.active)
        val book = edit as? WorldBookTrialEdit.Book
        val primary = if (book != null) book.primary(chat.worldInfo, app.getString(R.string.world_info)) else chat.worldInfo
        val books = book?.attachments(chat.additionalWorldBooks) ?: chat.additionalWorldBooks
        val card = if (edit is WorldBookTrialEdit.Embedded) {
            val original = requireNotNull(readCardBytes(chat.conversation))
            CharacterCards.read(CharacterCards.applyLoreEdit(original, edit.edit))
        } else chat.card
        val prompt = chat.prompt(primary, books, card)
        val history = chat.messages.map(Message::toTurn)
        val speaker = snapshot.replySnapshotFor(ChatPreviewAction.Send, line ?: snapshot.draft)?.card
        val trial = if (line != null) prompt.worldBookTrial(history, line, speaker) else {
            require(snapshot.hasDraft && !snapshot.needsSpeakerChoice(ChatPreviewAction.Send))
            prompt.worldBookDraftTrial(history, snapshot.draft, snapshot.draftImages, speaker)
        }
        return trial.withDisabledEntries(primary, books, speaker ?: card, guest = speaker != null)
    }

    suspend fun requestPreview(
        state: TavernState,
        action: ChatPreviewAction,
        firstSpeaker: ReplyRoundSpeaker? = null,
    ): ChatRequestPreview {
        require(firstSpeaker != null || !state.needsSpeakerChoice(action))
        val chat = requireNotNull(state.active)
        val speaker = firstSpeaker?.card ?: if (action.generation == ChatGeneration.Normal) state.replySnapshotFor(action)?.card
        else chat.latestReply?.replyCharacterId?.let { storedReplyCard(chat.conversation.id, it) }
        return chat.prompt().preview(chat.messages.map(Message::toTurn), state.draft, speaker, action, state.connection, state.draftImages)
    }

    fun replyRound(chatId: String, orderedKeys: List<String>, keepDraft: Boolean = false) {
        val state = ui.value
        val chat = state.active?.takeIf { it.conversation.id == chatId } ?: return
        val request = replyRoundRequest(
            replyRoundOptions(chat.card, chat.savedReplyCharacters), orderedKeys,
            chat.messages.map(Message::toTurn), state.hasDraft, keepDraft,
        ) ?: return
        sendReplyRound(request)
    }

    fun sendReplyRound(request: ReplyRoundRequest, reviewed: RequestPreviewSource<ActiveChat>? = null): Boolean {
        val action = SendAction.entries.firstOrNull { it.previewAction == request.action } ?: return false
        return send(action, request.speakers, reviewed = reviewed)
    }

    fun resumeReplyRound(chatId: String) {
        val state = ui.value
        val chat = state.active?.takeIf { it.conversation.id == chatId } ?: return
        val pending = pendingRoundResume(chat, state.unfinishedReplyRounds[chatId]) ?: return
        send(pending.action, pending.round, resumingRound = pending.resumingRound)
    }

    fun switchModelForReplyRound(chatId: String) {
        val state = ui.value
        val chat = state.active?.takeIf { it.conversation.id == chatId } ?: return
        if (!state.canModifyChats || state.modelRecovery != null || state.showConnection) return
        val pending = pendingRoundResume(chat, state.unfinishedReplyRounds[chatId]) ?: return
        val currentModel = state.connection?.id
        if (state.profiles.entries.none { it.id != currentModel }) return
        mutable.update {
            it.copy(modelRecovery = pending.copy(
                failedModel = currentModel,
                failureMessage = state.error,
                retryAction = state.replyRetryAction,
            ))
        }
    }

    fun adjustReplyRound(chatId: String, round: UnfinishedReplyRound, keys: List<String>): Job? {
        val state = ui.value
        val chat = state.active?.takeIf { it.conversation.id == chatId } ?: return null
        if (state.unfinishedReplyRounds[chatId] !== round || state.pendingSend != null || state.modelRecovery != null) {
            return null
        }
        val adjusted = round.withRemainingOrder(
            chat.messages.size, chat.messages.lastOrNull()?.toTurn(), replyRoundOptions(chat.card, chat.savedReplyCharacters), keys,
        ) ?: return null
        return work(R.string.error_adjust_reply_round) {
            withContext(Dispatchers.IO) { storage.writeUnfinishedRound(chatId, adjusted.encode()) }
            mutable.update {
                it.copy(
                    unfinishedReplyRounds = it.unfinishedReplyRounds + (chatId to adjusted),
                    backgroundReplyFeedback = it.backgroundReplyFeedback - chatId,
                    pendingReplyRecovery = null,
                )
            }
        }
    }

    fun endReplyRound(chatId: String, round: UnfinishedReplyRound): Job? {
        val state = ui.value
        if (state.active?.conversation?.id != chatId || state.unfinishedReplyRounds[chatId] !== round ||
            state.pendingSend != null || state.modelRecovery != null
        ) return null
        return work(R.string.error_end_reply_round) {
            withContext(Dispatchers.IO) { storage.writeUnfinishedRound(chatId, null) }
            mutable.update {
                it.copy(
                    unfinishedReplyRounds = it.unfinishedReplyRounds - chatId,
                    backgroundReplyFeedback = it.backgroundReplyFeedback - chatId,
                    pendingReplyRecovery = null,
                    notice = R.string.reply_round_ended,
                )
            }
        }
    }

    private fun pendingRoundResume(chat: ActiveChat, unfinished: UnfinishedReplyRound?): PendingSend? {
        val speakers = unfinished?.remainingSpeakers(
            chat.messages.size, chat.messages.lastOrNull()?.toTurn(), replyRoundOptions(chat.card, chat.savedReplyCharacters),
        ) ?: return null
        val action = if (ChatPreviewAction.Next in chatPreviewActions(chat.messages.map(Message::toTurn), "")) {
            SendAction.Next
        } else SendAction.Retry
        return PendingSend(chat.conversation.id, action, speakers, resumingRound = true)
    }

    fun saveReplyRoundOrder(chatId: String, keys: List<String>, onSaved: () -> Unit) =
        work(R.string.error_reply_round_order) {
            val chat = ui.value.active?.takeIf { it.conversation.id == chatId } ?: return@work
            require(keys.isEmpty() || chooseReplyRound(replyRoundOptions(chat.card, chat.savedReplyCharacters), keys) != null)
            val revised = rememberRoundOrder(chat, keys)
            mutable.update { state ->
                state.copy(
                    active = revised,
                    conversations = state.conversations.map { if (it.id == chatId) revised.conversation else it },
                )
            }
            onSaved()
        }

    fun send(action: SendAction) {
        send(action, null)
    }

    fun sendPreviewedRequest(action: ChatPreviewAction, source: RequestPreviewSource<ActiveChat>): Boolean {
        val requested = SendAction.entries.firstOrNull { it.previewAction == action } ?: return false
        return send(requested, null, reviewed = source)
    }

    fun retryFailedReply() {
        send(ui.value.replyRetryAction ?: return)
    }

    private suspend fun rememberRoundOrder(chat: ActiveChat, keys: List<String>): ActiveChat {
        val encoded = encodeReplyRoundOrder(keys)
        if (chat.conversation.replyRoundOrder == encoded) return chat
        withContext(Dispatchers.IO) { check(storage.dao.setReplyRoundOrder(chat.conversation.id, encoded) == 1) }
        return chat.copy(conversation = chat.conversation.copy(replyRoundOrder = encoded))
    }

    private fun send(
        action: SendAction,
        round: List<ReplyRoundSpeaker>?,
        resumingRound: Boolean = false,
        reviewed: RequestPreviewSource<ActiveChat>? = null,
    ): Boolean {
        val state = ui.value
        val active = state.active ?: return false
        if (!state.canModifyChats || state.modelRecovery != null) return false
        if (reviewed != null && (state.showConnection || state.requestPreviewSource != reviewed)) return false
        val draft = state.draft.trim()
        val addWithoutReply = action == SendAction.AddWithoutReply
        val commitsDraft = action == SendAction.Send || addWithoutReply
        if (commitsDraft && !state.hasDraft) return false
        if (!commitsDraft && action.previewAction !in chatPreviewActions(active.messages.map(Message::toTurn), "")) return false
        if (round == null && action.previewAction?.let(state::needsSpeakerChoice) == true) {
            setError(R.string.ambiguous_speaker_mention)
            return false
        }
        val replacedReply = when (action) {
            SendAction.Regenerate, SendAction.Continue -> active.latestReply ?: return false
            else -> null
        }
        val previousText = if (action == SendAction.Continue) requireNotNull(replacedReply).content else null
        val connection = state.connection
        val orderedKeys = round?.takeUnless { resumingRound }?.map(ReplyRoundSpeaker::key)
        if (connection == null && !addWithoutReply) {
            val pending = PendingSend(active.conversation.id, action, round, resumingRound)
            when {
                state.modelOverride != null && state.profiles.entries.isNotEmpty() -> mutable.update {
                    it.copy(modelRecovery = pending, error = null, replyRetryAction = null)
                }
                state.modelOverride != null || round != null -> openConnection(active.conversation.id, pending)
                else -> openConnection(null, pending)
            }
            return true
        }

        val nextSnapshot = action.previewAction?.takeIf {
            round == null && it.generation == ChatGeneration.Normal
        }?.let(state::replySnapshotFor)
        val consumesTemporarySpeaker = nextSnapshot != null && state.temporaryReplySnapshot != null
        val storedCharacterId = replacedReply?.replyCharacterId
        val speakerName = if (action == SendAction.Continue || storedCharacterId != null) replacedReply?.speakerName
        else nextSnapshot?.card?.chatName?.let(::cleanConversationTitle)
        val id = active.conversation.id
        val previousRound = state.unfinishedReplyRounds[id]
        val continuedRound = previousRound?.takeIf {
            action == SendAction.Continue && it.matches(active.messages.size, active.messages.lastOrNull()?.toTurn())
        }
        val firstReplyIndex = active.messages.size + if (commitsDraft) 1 else 0
        mutable.update {
            it.copy(
                unfinishedReplyRounds = it.unfinishedReplyRounds - id,
                working = addWithoutReply, streaming = !addWithoutReply, committingMessage = commitsDraft, partial = "",
                replyingSpeaker = round?.first()?.displayName ?: speakerName, error = null, notice = null,
                replyChat = active.takeUnless { addWithoutReply },
                replyRetryAction = null, pendingReplyRecovery = null,
            )
        }
        reply = viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            var supersededRound = previousRound == null || continuedRound != null || resumingRound
            var recordedRound = false
            var interrupted = false
            var leavingCheckpointForRecovery = false
            var sent = false
            var savedReply = false
            val response = StringBuilder()
            var replySnapshot = nextSnapshot
            var replyName = speakerName
            var anchorMessageId: Long? = null
            var loreActivationsJson: String? = null
            var replyError: Int? = null
            var retryAction: SendAction? = null
            fun setReplyError(@StringRes message: Int, retry: SendAction? = null) {
                replyError = message
                retryAction = retry
            }
            fun checkpoint(fragment: String) = ReplyCheckpoint(
                conversationId = id,
                anchorMessageId = requireNotNull(anchorMessageId),
                originalReply = replacedReply?.content,
                content = previousText?.let { extendReply(it, fragment) } ?: fragment,
                speakerName = replyName,
                replyCharacterMetadata = replySnapshot?.metadata,
                useCurrentSpeaker = action == SendAction.Regenerate && storedCharacterId == null,
                loreActivationsJson = loreActivationsJson,
            )
            suspend fun rejectReply(@StringRes cause: Int, retry: SendAction? = null) {
                val discarded = withContext(NonCancellable + Dispatchers.IO) {
                    runCatching { storage.dao.discardReplyCheckpoint(id) }.isSuccess
                }
                if (discarded) setReplyError(cause, retry) else setReplyError(R.string.error_storage)
            }
            suspend fun saveReply(
                usage: ReplyUsageRecord? = null,
                unfinished: Boolean = false,
            ) = withContext(NonCancellable) {
                val completed = checkpoint(response.toString())
                withContext(Dispatchers.IO) { storage.saveGeneratedReply(completed, usage, unfinished) }
                savedReply = true
            }
            suspend fun savePartialReply(onSaved: () -> Unit) {
                try {
                    saveReply(unfinished = true)
                    onSaved()
                } catch (_: ModelError) {
                    rejectReply(R.string.error_reply_size)
                } catch (_: Exception) {
                    setReplyError(R.string.error_storage)
                }
            }
            try {
                if (!supersededRound) withContext(NonCancellable + Dispatchers.IO) {
                    storage.writeUnfinishedRound(id, null)
                    supersededRound = true
                }
                val roundChat = if (orderedKeys == null) active else rememberRoundOrder(active, orderedKeys)
                val originalSnapshot = if (round?.any { it.snapshot == null } == true) {
                    withContext(Dispatchers.IO) {
                        val snapshot = ReplyCharacterCard.from(requireNotNull(readCardBytes(active.conversation)))
                        check(storage.canStoreReplyCharacter(id, snapshot))
                        snapshot
                    }
                } else null
                var messages = active.messages
                if (commitsDraft) {
                    messages = withContext(NonCancellable + Dispatchers.IO) {
                        // Remove any deletion fallback before a committed send advances the position.
                        storage.commitDraft(id, ChatDraft(active.lastUserIndex, state.draft, images = state.draftImages))
                        storage.append(id, ChatTurn("user", draft, images = state.draftImages))
                        sent = true
                        storage.commitDraft(id, ChatDraft(-1, ""))
                        storage.dao.messages(id)
                    }
                    mutable.update {
                        it.withReplyChat(roundChat.copy(messages = messages)).copy(committingMessage = false).withDraft(id, null)
                    }
                }
                if (addWithoutReply) return@launch

                if (round != null) withContext(NonCancellable + Dispatchers.IO) {
                    storage.writeUnfinishedRound(id, UnfinishedReplyRound.encodeRunning(
                        round, originalSnapshot, messages.size, messages.last().toTurn(),
                    ))
                    recordedRound = true
                }
                val generation = active.conversation.generationSettings()
                val storedCard = storedCharacterId?.let { storedReplyCard(id, it) }
                for ((index, participant) in (round ?: listOf(null)).withIndex()) {
                    coroutineContext.ensureActive()
                    if (participant != null) {
                        if (index > 0) messages = withContext(Dispatchers.IO) { storage.dao.messages(id) }
                        response.clear()
                        savedReply = false
                        replySnapshot = participant.snapshot ?: originalSnapshot
                        replyName = participant.name
                        mutable.update {
                            it.withReplyChat(roundChat.copy(messages = messages))
                                .copy(partial = "", thinking = false, replyingSpeaker = participant.displayName)
                        }
                    }
                    anchorMessageId = messages.last().id
                    val prepared = withContext(Dispatchers.Default) {
                        active.prompt().prepareRequest(
                            messages.map(Message::toTurn), action.generation,
                            replyAs = participant?.card ?: storedCard ?: nextSnapshot?.card,
                        )
                    }
                    loreActivationsJson = encodeLoreReplyActivations(prepared.loreActivations)
                    var hitOutputLimit = false
                    var reportedUsage: TokenUsage? = null
                    withReplyPreview(response = response, show = { fragment ->
                        mutable.update { it.copy(partial = fragment) }
                    }, persist = { fragment ->
                        val pending = checkpoint(fragment)
                        withContext(Dispatchers.IO) { storage.dao.saveReplyCheckpoint(pending) }
                    }) { append ->
                        modelClient.replyUpdates(
                            requireNotNull(connection), prepared.messages, generation,
                            remainingReplyChars = ChatBackups.MAX_TURN_CHARS - previousText.orEmpty().length,
                        ).collect { update ->
                            when (update) {
                                ReplyUpdate.Thinking -> mutable.update { it.copy(thinking = true) }
                                ReplyUpdate.OutputLimitReached -> hitOutputLimit = true
                                is ReplyUpdate.Usage -> reportedUsage = update.tokens
                                is ReplyUpdate.Text -> append(update.delta)
                            }
                        }
                    }
                    coroutineContext.ensureActive()
                    saveReply(ReplyUsageRecord(requireNotNull(connection).model, reportedUsage), unfinished = hitOutputLimit)
                    if (hitOutputLimit) {
                        interrupted = true
                        setReplyError(if (round != null && index < round.lastIndex) {
                            R.string.output_limited_round_stopped
                        } else R.string.output_limited_reply_saved)
                        break
                    }
                }
            } catch (cancelled: CancellationException) {
                leavingCheckpointForRecovery = cancelled !is ReplyStopped
                if (cancelled is ReplyStopped && (round != null || !savedReply)) {
                    interrupted = true
                    if (savedReply || response.isBlank()) {
                        setReplyError(if (replacedReply == null) R.string.reply_stopped else R.string.regenerate_stopped)
                    } else {
                        savePartialReply { setReplyError(R.string.partial_reply_saved) }
                    }
                }
                throw cancelled
            } catch (failure: ModelError) {
                interrupted = true
                if (failure.canSavePartialReply && !savedReply && response.isNotBlank()) {
                    savePartialReply {
                        setReplyError(when (failure.reason) {
                            "context_length" -> R.string.error_context_length
                            "reply_text_limit" -> R.string.local_reply_limit_saved
                            "quota" -> R.string.partial_reply_quota
                            "rate" -> R.string.partial_reply_rate
                            else -> R.string.interrupted_reply_saved
                        })
                    }
                } else {
                    val message = when (failure.reason) {
                        "auth" -> R.string.error_auth
                        "quota" -> R.string.error_quota
                        "endpoint" -> R.string.error_endpoint
                        "model_unavailable" -> R.string.error_model_unavailable
                        "request_size" -> R.string.error_request_size
                        "context_length" -> R.string.error_context_length
                        "generation_settings" -> R.string.error_generation_rejected
                        "output_limit" -> R.string.error_output_limit
                        "gemini_blocked" -> R.string.error_gemini_blocked
                        "image_input" -> R.string.error_image_input
                        "reply_size" -> R.string.error_reply_size
                        "rate" -> R.string.error_rate
                        "empty" -> R.string.error_empty
                        "network" -> R.string.error_network
                        "stream_unsupported" -> R.string.error_stream_unsupported
                        else -> R.string.error_reply
                    }
                    val retry = if (round == null && !savedReply && failure.canRetryWithoutChanges) {
                        if (sent) SendAction.Retry else action
                    } else null
                    rejectReply(message, retry)
                }
            } catch (_: ChatImageCapacityExceeded) {
                setReplyError(R.string.error_image_capacity)
            } catch (failure: Exception) {
                setReplyError(R.string.error_storage)
            } finally {
                withContext(NonCancellable) {
                    var updated: ActiveChat? = null
                    var conversations: List<Conversation>? = null
                    var unfinished = previousRound.takeIf { !supersededRound || resumingRound && !recordedRound }
                    try {
                        val saved = withContext(Dispatchers.IO) {
                            readChat(requireNotNull(storage.dao.conversation(id)), active.card)
                        }
                        updated = saved
                        val roundToPause = round?.takeIf { !leavingCheckpointForRecovery && (recordedRound || interrupted) }
                        if (supersededRound && (roundToPause != null || continuedRound != null)) {
                            withContext(Dispatchers.IO) {
                                val messages = saved.messages
                                val last = messages.lastOrNull()?.toTurn()
                                unfinished = if (roundToPause != null) {
                                    UnfinishedReplyRound.fromSavedHistory(roundToPause, firstReplyIndex, messages.size, last)
                                } else continuedRound?.afterContinuing(messages.size, last)
                                storage.writeUnfinishedRound(id, unfinished?.encode())
                            }
                        }
                        conversations = withContext(Dispatchers.IO) { storage.dao.conversations() }
                    } catch (failure: Exception) {
                        setReplyError(R.string.error_storage)
                    } finally {
                        val saved = updated
                        val pendingReplyRecovery = when {
                            saved == null -> null
                            replyError == R.string.partial_reply_quota ||
                                replyError == R.string.partial_reply_rate ||
                                replyError == R.string.interrupted_reply_saved ||
                                replyError == R.string.error_context_length && savedReply ->
                                PendingSend(id, SendAction.Continue, null, resumingRound = false)
                            replyError.isGenerationReplyError() ||
                                replyError in listOf(
                                    R.string.error_quota, R.string.error_auth, R.string.error_endpoint,
                                    R.string.error_model_unavailable, R.string.error_network, R.string.error_image_input, R.string.error_stream_unsupported,
                                    R.string.error_rate,
                                ) -> {
                                if (round != null) pendingRoundResume(saved, unfinished)
                                else PendingSend(id, if (sent) SendAction.Retry else action, null, resumingRound = false)
                            }
                            else -> null
                        }?.copy(failedModel = connection?.id, failureMessage = replyError, retryAction = retryAction)
                        mutable.update { current ->
                            // Replace the temporary row and show the saved reply in the same frame.
                            val showingReplyChat = current.active?.conversation?.id == id
                            val switchingChats = current.working && !addWithoutReply
                            val message = replyError
                            val backgroundFeedback = if ((!showingReplyChat || switchingChats) && message != null) {
                                current.backgroundReplyFeedback + (
                                    id to ChatReplyFeedback(message, retryAction, pendingReplyRecovery)
                                )
                            } else current.backgroundReplyFeedback
                            val finished = (updated?.let(current::withReplyChat) ?: current).copy(
                                conversations = conversations ?: current.conversations,
                                working = current.working && !addWithoutReply,
                                streaming = false, thinking = false, committingMessage = false, partial = "",
                                replyChat = null, replyingSpeaker = null,
                                error = if (showingReplyChat) replyError ?: current.error else current.error,
                                replyRetryAction = if (showingReplyChat) retryAction else current.replyRetryAction,
                                pendingReplyRecovery = if (showingReplyChat) pendingReplyRecovery else current.pendingReplyRecovery,
                                backgroundReplyFeedback = backgroundFeedback,
                                unfinishedReplyRounds = unfinished?.let { current.unfinishedReplyRounds + (id to it) }
                                    ?: current.unfinishedReplyRounds,
                                nextReplyCharacter = current.nextReplyCharacter.takeUnless {
                                    savedReply && consumesTemporarySpeaker && it?.chatId == id
                                },
                            )
                            if (updated != null && sent && current.committingMessage) finished.withDraft(id, null) else finished
                        }
                    }
                }
            }
        }
        return true
    }

    private suspend fun refreshConversations() {
        val conversations = withContext(Dispatchers.IO) { storage.dao.conversations() }
        mutable.update { it.copy(conversations = conversations) }
    }

    private fun setError(@StringRes message: Int) = mutable.update { it.copy(error = message, replyRetryAction = null) }

    fun dismissFileNotice() = mutable.update { it.copy(fileNotice = null) }

    private fun exportWork(
        @StringRes success: Int,
        waitForReady: Boolean = false,
        action: suspend () -> Unit,
    ): Job? {
        if (!waitForReady && !ui.value.canModifyChats) return null
        return viewModelScope.launch {
            // A restored document picker can deliver its URI while startup is still loading
            // the library. Dropping the request here leaves the newly created file empty.
            if (waitForReady) ui.first { it.canModifyChats }
            mutable.update { it.copy(exporting = true, fileNotice = null) }
            var notice: Int? = null
            try {
                withContext(Dispatchers.IO) { action() }
                notice = success
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                notice = R.string.error_export
            } finally {
                mutable.update { it.copy(exporting = false, fileNotice = notice) }
            }
        }
    }

    private fun work(@StringRes error: Int, navigation: Boolean = false, action: suspend () -> Unit): Job? {
        val current = ui.value
        val allowed = if (navigation) current.canSwitchChats else current.canModifyChats
        if (!allowed) return null
        mutable.update { it.copy(working = true, error = null, replyRetryAction = null, notice = null, cardImport = null) }
        return viewModelScope.launch {
            try {
                action()
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                setError(error)
            } finally {
                mutable.update { it.copy(working = false, cardImport = it.cardImport as? CardImportStatus.Complete) }
            }
        }
    }
}
