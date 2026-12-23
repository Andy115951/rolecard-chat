package app.nicecard.tavern.desktop

import app.nicecard.tavern.CharacterCard
import app.nicecard.tavern.CardFormat
import app.nicecard.tavern.CharacterCards
import app.nicecard.tavern.CardImportStatus
import app.nicecard.tavern.CardDownloadClient
import app.nicecard.tavern.InvalidDownloadedCard
import app.nicecard.tavern.MessageBranchNotice
import app.nicecard.tavern.characterCardId
import app.nicecard.tavern.CharacterDetails
import app.nicecard.tavern.ChatBackup
import app.nicecard.tavern.ChatboxExportOptions
import app.nicecard.tavern.ChapterRecap
import app.nicecard.tavern.ChatChapter
import app.nicecard.tavern.AuthorNote
import app.nicecard.tavern.ChatPromptOverrides
import app.nicecard.tavern.distinctBranchTitle
import app.nicecard.tavern.suggestedConversationTitle
import app.nicecard.tavern.ChatBackups
import app.nicecard.tavern.ChatExportFormat
import app.nicecard.tavern.SillyTavernExportOptions
import app.nicecard.tavern.ChatGeneration
import app.nicecard.tavern.LoreReplyActivation
import app.nicecard.tavern.ChatPreviewAction
import app.nicecard.tavern.chatPreviewActions
import app.nicecard.tavern.ChatRequestPreview
import app.nicecard.tavern.RequestPreviewSource
import app.nicecard.tavern.ChatDraft
import app.nicecard.tavern.withDraftForExport
import app.nicecard.tavern.ChatArchiveMove
import app.nicecard.tavern.DraftAutosave
import app.nicecard.tavern.UnfinishedReplyRound
import app.nicecard.tavern.PendingDraftImages
import app.nicecard.tavern.QuickPhrase
import app.nicecard.tavern.ChatImage
import app.nicecard.tavern.ChatImageCapacityExceeded
import app.nicecard.tavern.ChatOpeningMessage
import app.nicecard.tavern.ChatReadingPosition
import app.nicecard.tavern.ChatImportResult
import app.nicecard.tavern.ChatImportBatch
import app.nicecard.tavern.ChatImportFile
import app.nicecard.tavern.ChatImportPreview
import app.nicecard.tavern.ChatImports
import app.nicecard.tavern.WorldBookImportResult
import app.nicecard.tavern.PreparedChatMigration
import app.nicecard.tavern.ChatBackupMigration
import app.nicecard.tavern.ChatLibrary
import app.nicecard.tavern.ChatTurn
import app.nicecard.tavern.StoryComparison
import app.nicecard.tavern.StoryComparisonMessage
import app.nicecard.tavern.StorySpeakerNames
import app.nicecard.tavern.compareStoryTranscripts
import app.nicecard.tavern.withoutReplyVersion
import app.nicecard.tavern.ConnectionTest
import app.nicecard.tavern.ConnectionId
import app.nicecard.tavern.ConnectionProfiles
import app.nicecard.tavern.MAX_CHAT_DRAFT_LENGTH
import app.nicecard.tavern.MAX_MESSAGE_IMAGES
import app.nicecard.tavern.MAX_CONVERSATION_MEMORY_LENGTH
import app.nicecard.tavern.MAX_REPLY_INSTRUCTIONS_LENGTH
import app.nicecard.tavern.MAX_USER_PERSONA_LENGTH
import app.nicecard.tavern.ModelClient
import app.nicecard.tavern.ModelCatalog
import app.nicecard.tavern.OpeningTemplateChoices
import app.nicecard.tavern.OpeningTemplateGreeting
import app.nicecard.tavern.OpeningTemplateSummary
import app.nicecard.tavern.ModelConnection
import app.nicecard.tavern.OpeningChatSettings
import app.nicecard.tavern.NextReplyCharacter
import app.nicecard.tavern.ReplyCharacterCard
import app.nicecard.tavern.ReplyRoundSpeaker
import app.nicecard.tavern.SpeakerListEdit
import app.nicecard.tavern.SpeakerSettingsLimit
import app.nicecard.tavern.keepAfterSpeakerListEdit
import app.nicecard.tavern.resolveSpeakerList
import app.nicecard.tavern.withSpeakerList
import app.nicecard.tavern.chooseReplyRound
import app.nicecard.tavern.ReplyRoundRequest
import app.nicecard.tavern.replyRoundRequest
import app.nicecard.tavern.replyRoundOptions
import app.nicecard.tavern.MAX_REPLY_CHARACTER_BYTES
import app.nicecard.tavern.GenerationPreset
import app.nicecard.tavern.GenerationSettings
import app.nicecard.tavern.GroupChatSetupError
import app.nicecard.tavern.GroupOpeningSelection
import app.nicecard.tavern.loadGroupOpeningPreviews
import app.nicecard.tavern.prepareGroupChat
import app.nicecard.tavern.openingWorldBookTrial
import app.nicecard.tavern.LibraryBackupOverview
import app.nicecard.tavern.LibraryExportSubset
import app.nicecard.tavern.LibraryItemInventory
import app.nicecard.tavern.LocalBackupVersion
import app.nicecard.tavern.LibraryItemRestoreSelection
import app.nicecard.tavern.LibraryRestoreCancelled
import app.nicecard.tavern.LibraryRestoreChat
import app.nicecard.tavern.LibraryRestoreNotice
import app.nicecard.tavern.LibraryRestoreSelection
import app.nicecard.tavern.LibraryRestoreSourceChanged
import app.nicecard.tavern.LibraryRestoreTask
import app.nicecard.tavern.LibraryCharacter
import app.nicecard.tavern.ModelEndpoint
import app.nicecard.tavern.ModelError
import app.nicecard.tavern.ReplyUpdate
import app.nicecard.tavern.ReplyUsageRecord
import app.nicecard.tavern.TokenUsage
import app.nicecard.tavern.ReplyStopped
import app.nicecard.tavern.UserRole
import app.nicecard.tavern.UserRoleLibrary
import app.nicecard.tavern.WorldBookTrial
import app.nicecard.tavern.WorldBookTrialEdit
import app.nicecard.tavern.WorldInfo
import app.nicecard.tavern.SavedWorldBook
import app.nicecard.tavern.WorldInfoEntryDetails
import app.nicecard.tavern.EmbeddedLoreEdit
import app.nicecard.tavern.WorldInfoSettings
import app.nicecard.tavern.freshSetup
import app.nicecard.tavern.withOpening
import app.nicecard.tavern.withOpeningSettings
import app.nicecard.tavern.freeChatSetup
import app.nicecard.tavern.editAdditionalWorldBook
import app.nicecard.tavern.withAdditionalWorldBook
import app.nicecard.tavern.withNewSavedWorldBooks
import app.nicecard.tavern.withSavedReplyCharacter
import app.nicecard.tavern.withoutSavedReplyCharacter
import app.nicecard.tavern.cleanConversationTitle
import app.nicecard.tavern.cleanConversationGroup
import app.nicecard.tavern.conversationGroupNames
import app.nicecard.tavern.hasConversationGroupNameConflict
import app.nicecard.tavern.matchesConversationGroup
import app.nicecard.tavern.resolveConversationGroup
import app.nicecard.tavern.condenseMemory
import app.nicecard.tavern.draftChapterRecap
import app.nicecard.tavern.draftMemory
import app.nicecard.tavern.draftPlayerReply
import app.nicecard.tavern.translateMessage
import app.nicecard.tavern.SavedMessageTranslation
import app.nicecard.tavern.extendReply
import app.nicecard.tavern.withReplyPreview
import app.nicecard.tavern.readBounded
import app.nicecard.tavern.readingMessageAfterDeletion
import app.nicecard.tavern.readingMessageExcerpt
import app.nicecard.tavern.freezeAssistantSpeakers
import app.nicecard.tavern.withPreferredReplyCharacter
import app.nicecard.tavern.withReplyVersion
import app.nicecard.tavern.withoutTurns
import app.nicecard.tavern.withUserEdit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import java.awt.Toolkit
import java.awt.datatransfer.Transferable
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import java.util.UUID

internal enum class ReplyAction(val previewAction: ChatPreviewAction?) {
    Send(ChatPreviewAction.Send),
    AddWithoutReply(null),
    Retry(ChatPreviewAction.Retry),
    Next(ChatPreviewAction.Next),
    Regenerate(ChatPreviewAction.Regenerate),
    Continue(ChatPreviewAction.Continue);

    val generation: ChatGeneration get() = previewAction?.generation ?: ChatGeneration.Normal
}

internal data class PendingReply(
    val chatId: UUID,
    val action: ReplyAction,
    val round: List<ReplyRoundSpeaker>?,
    val resumingRound: Boolean,
    val failedModel: ConnectionId? = null,
    val failureMessage: String? = null,
    val retryAction: ReplyAction? = null,
    val canRepairConnectionOnCancel: Boolean? = null,
)

internal data class CardSelection(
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

internal data class PendingLibraryRestore(
    val path: Path?,
    val overview: LibraryBackupOverview,
    val migration: PreparedChatMigration? = null,
    val localVersion: LocalBackupVersion? = null,
    val label: String? = null,
    val selection: LibraryRestoreSelection? = null,
    val libraryItemsOnly: Boolean = migration == null && overview.chatCount == 0 && overview.hasLibraryItems,
    val selectionSourceId: String = UUID.randomUUID().toString(),
    val itemInventory: LibraryItemInventory? = null,
    val itemSelection: LibraryItemRestoreSelection? = null,
) {
    val selectedChats: Set<Int>? get() = selection?.positions
}

internal data class DesktopReplyFeedback(
    val message: String,
    val canRepairConnection: Boolean,
    val retryAction: ReplyAction?,
    val pendingReplyRecovery: PendingReply? = null,
)

internal data class PendingDesktopChatImport(val preview: ChatImportPreview, val onOpened: () -> Unit)

internal data class DesktopState(
    val sessions: List<SessionSummary> = emptyList(),
    val lastOpenedChatId: UUID? = null,
    val deletedStorySources: Map<UUID, UUID> = emptyMap(),
    val draftChats: Set<UUID> = emptySet(),
    val active: DesktopSession? = null,
    val profiles: ConnectionProfiles = ConnectionProfiles(),
    val newChatGeneration: GenerationSettings = GenerationSettings(),
    val connectionTest: ConnectionTest? = null,
    val connectionNotice: String? = null,
    val configuring: Boolean = false,
    val configurationChatId: UUID? = null,
    val cardSelection: CardSelection? = null,
    val libraryRestore: PendingLibraryRestore? = null,
    val libraryRestoreTask: LibraryRestoreTask? = null,
    val restoringLibrary: Boolean = false,
    val libraryRestoreHidden: Boolean = false,
    val libraryRestoreFailed: Boolean = false,
    val lastMigratedChatIds: Set<UUID> = emptySet(),
    val libraryRestoreNotice: LibraryRestoreNotice? = null,
    val pendingChatImport: PendingDesktopChatImport? = null,
    val chatImportBatch: ChatImportBatch<Path>? = null,
    val chatImportResult: ChatImportResult<UUID>? = null,
    val userRoleLibrary: UserRoleLibrary = UserRoleLibrary(),
    val savedQuickPhrases: List<QuickPhrase> = emptyList(),
    val pending: PendingReply? = null,
    val modelRecovery: PendingReply? = null,
    val archiveMove: ChatArchiveMove<UUID>? = null,
    val messageBranchNotice: MessageBranchNotice<UUID, Int>? = null,
    val nextReplyCharacter: NextReplyCharacter<UUID>? = null,
    val replyingSpeaker: String? = null,
    val replyChat: DesktopSession? = null,
    val backgroundReplyFeedback: Map<UUID, DesktopReplyFeedback> = emptyMap(),
    val replyRetryAction: ReplyAction? = null,
    val pendingReplyRecovery: PendingReply? = null,
    val unfinishedReplyRounds: Map<UUID, UnfinishedReplyRound> = emptyMap(),
    val draft: String = "",
    val draftImages: List<ChatImage> = emptyList(),
    val pendingDraftImages: PendingDraftImages<UUID>? = null,
    val imageSaving: Boolean = false,
    val committingMessage: Boolean = false,
    val partial: String? = null,
    val thinking: Boolean = false,
    val busy: Boolean = true,
    val exporting: Boolean = false,
    val fileNotice: String? = null,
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
    val feedback: String? = null,
    val canRepairConnection: Boolean = false,
) {
    val savedUserRoles: List<UserRole> get() = userRoleLibrary.roles
    val hasSavedOpeningTemplates: Boolean get() = openingTemplates.isNotEmpty()

    val replyingHere: Boolean get() = replyChat?.summary?.id?.let { it == active?.summary?.id } == true
    val canSwitchChats: Boolean get() = !busy && !committingMessage
    val writingBackup: Boolean get() = exporting || restoringLibrary
    val addingDraftImagesHere: Boolean get() = pendingDraftImages?.chatId?.let { it == active?.summary?.id } == true
    val canModifyChats: Boolean get() = canSwitchChats && partial == null && !writingBackup && !addingDraftImagesHere
    val hasDraft: Boolean get() = draft.isNotBlank() || draftImages.isNotEmpty()
    private val recoveryInCurrentChat: PendingReply?
        get() = pendingReplyRecovery?.takeIf { it.chatId == active?.summary?.id && it.failedModel == connection?.id }
    val recoverableModelReply: PendingReply?
        get() = recoveryInCurrentChat?.takeIf { it.failureMessage == feedback && !it.failureMessage.isGenerationReplyError() }
    val generationReplyRecovery: PendingReply?
        get() = recoveryInCurrentChat?.takeIf {
            it.failureMessage.isGenerationReplyError() && (feedback == it.failureMessage || feedback == generationSaveError())
        }
    val hasAlternativeReplyModel: Boolean
        get() = recoverableModelReply?.let { pending ->
            profiles.entries.any { it.id != pending.failedModel }
        } == true
    val canContinueWithAnotherModel: Boolean
        get() = recoverableModelReply?.action == ReplyAction.Continue && hasAlternativeReplyModel

    fun withDraft(id: UUID, draft: ChatDraft?): DesktopState {
        val present = draft?.hasContent == true
        val revised = when {
            present == (id in draftChats) -> draftChats
            present -> draftChats + id
            else -> draftChats - id
        }
        val pending = pendingDraftImages?.let {
            if (it.chatId == id && draft != null) it.copy(draft = draft) else it
        }
        return if (active?.summary?.id == id) copy(
            draft = draft?.text.orEmpty(), draftImages = draft?.images.orEmpty(), draftChats = revised, pendingDraftImages = pending,
        ) else copy(draftChats = revised, pendingDraftImages = pending)
    }

    fun withReplyChat(updated: DesktopSession): DesktopState {
        val opened = active?.takeIf { it.summary.id == updated.summary.id }
        val view = opened ?: replyChat ?: updated
        val chat = updated.copy(readingPosition = view.readingPosition, openingMessage = null)
        return copy(
            active = if (opened == null) active else chat.copy(openingMessage = opened.openingMessage),
            replyChat = chat.takeIf { partial != null },
        )
    }

    val temporaryReplySnapshot: ReplyCharacterCard? get() =
        nextReplyCharacter?.takeIf { it.chatId == active?.summary?.id }?.snapshot
    val nextReplySnapshot: ReplyCharacterCard? get() = temporaryReplySnapshot ?: active?.preferredReplySnapshot
    val nextSpeaker: CharacterCard? get() = nextReplySnapshot?.card
    private val unansweredMessage: String?
        get() = active?.backup?.turns?.lastOrNull()?.takeIf { it.role == "user" && it.includedInModelHistory }?.content

    fun needsSpeakerChoice(action: ChatPreviewAction): Boolean =
        temporaryReplySnapshot == null && active?.speakerMentions?.isAmbiguousFor(action, draft, unansweredMessage) == true

    fun replySnapshotFor(action: ChatPreviewAction, draft: String = this.draft): ReplyCharacterCard? {
        val chat = active ?: return null
        return temporaryReplySnapshot ?: chat.speakerMentions.targetFor(action, draft, unansweredMessage) ?: chat.preferredReplySnapshot
    }
    val usingPreferredSpeaker: Boolean get() = temporaryReplySnapshot == null && active?.preferredReplySnapshot != null
    val modelOverride: String? get() = active?.modelOverride
    val connection: ModelConnection? get() = profiles.forChat(modelOverride)
    val requestPreviewSource: RequestPreviewSource<DesktopSession>
        get() = RequestPreviewSource(active, draft, draftImages, temporaryReplySnapshot, connection)
    val configurationProfile: ModelConnection? get() = if (configurationChatId == null) profiles.active else connection ?: profiles.active
}

internal class DesktopTavern(
    private val scope: CoroutineScope,
    private val storage: DesktopStorage,
    private val connections: DesktopConnectionStore,
    private val model: ModelClient = ModelClient(),
) {
    val state = MutableStateFlow(DesktopState())
    val localBackups = storage.localBackups
    private val cardDownloads = CardDownloadClient()
    private val drafts = DraftAutosave(scope, storage::readDraft, storage::writeDraft) {
        feedback(tr("Couldn’t save or read the draft.", "无法保存或读取草稿。"))
    }
    private var request: Job? = null
    private var backupJob: Job? = null
    private var draftImageJob: Job? = null
    private var replySaveFailed = false
    private var preparingToClose = false
    private var testingConnection: Job? = null
    private val readingPreviewDispatcher = Dispatchers.IO.limitedParallelism(2)
    private var readingPositionWrite: Job? = null

    init {
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    storage.finishPendingDeletions()
                    val sessions = storage.list()
                    val saved = storage.savedCharacters.ids().isNotEmpty()
                    val draftChats = storage.chatsWithDrafts(sessions)
                    val migrated = storage.lastMigratedChatIds()
                    val deletedStorySources = storage.deletedStorySources()
                    val lastOpened = storage.lastOpenedChatId()
                    state.update {
                        it.copy(
                            sessions = sessions, hasSavedCharacters = saved, draftChats = draftChats,
                            lastMigratedChatIds = migrated, lastOpenedChatId = lastOpened,
                            deletedStorySources = deletedStorySources,
                        )
                    }
                }
                try {
                    refreshOpeningTemplateList()
                } catch (failure: Exception) {
                    if (failure is CancellationException) throw failure
                    feedback(tr("Couldn’t load opening templates.", "无法读取开局模板。"))
                }
                try {
                    val roles = withContext(Dispatchers.IO) { storage.savedUserRoles.load() }
                    state.update { it.copy(userRoleLibrary = roles) }
                } catch (failure: Exception) {
                    if (failure is CancellationException) throw failure
                    feedback(savedRolesError())
                }
                try {
                    loadGenerationPresets()
                } catch (failure: Exception) {
                    if (failure is CancellationException) throw failure
                    feedback(tr("Couldn’t load or save generation presets.", "无法读取或保存生成预设。"))
                }
                try {
                    loadSavedWorldBooks()
                } catch (failure: Exception) {
                    if (failure is CancellationException) throw failure
                    feedback(savedWorldBooksError())
                }
                try {
                    loadQuickPhrases()
                } catch (failure: Exception) {
                    if (failure is CancellationException) throw failure
                    feedback(quickPhrasesError())
                }
                try {
                    val generation = withContext(Dispatchers.IO) { storage.loadNewChatGeneration() }
                    state.update { it.copy(newChatGeneration = generation) }
                } catch (failure: Exception) {
                    if (failure is CancellationException) throw failure
                    feedback(tr("Couldn’t load new chat defaults.", "无法读取新会话默认设置。"))
                }
                val profiles = withContext(Dispatchers.IO) { connections.load() }
                state.update { it.copy(profiles = profiles) }
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                feedback(tr("Couldn’t load saved chats or model settings.", "无法读取会话或模型配置。"))
            } finally {
                state.update { it.copy(busy = false) }
            }
        }
    }

    fun newChat(
        book: SavedWorldBook? = null,
        settings: OpeningChatSettings? = null,
        onOpened: () -> Unit = {},
    ): Job? = work(newChatError()) {
        val current = state.value
        openNew(withContext(Dispatchers.IO) {
            val backup = freeChatSetup(
                current.newChatGeneration, current.userRoleLibrary.defaultRole, book ?: current.defaultWorldBook, settings,
            )
            storage.create(backup, modelOverride = settings?.modelOverride)
        })
        onOpened()
    }

    fun freeOpeningWorldBookTrial(snapshot: DesktopState, settings: OpeningChatSettings, line: String): WorldBookTrial =
        freeChatSetup(snapshot.newChatGeneration, snapshot.userRoleLibrary.defaultRole, snapshot.defaultWorldBook, settings)
            .openingWorldBookTrial(line)

    suspend fun previewGroupOpenings(characters: List<LibraryCharacter<SessionSummary>>, userRole: UserRole) =
        withContext(Dispatchers.IO) { loadGroupOpeningPreviews(characters, userRole, ::readLibraryCardBytes) }

    private suspend fun groupOpeningBackup(
        snapshot: DesktopState,
        characters: List<LibraryCharacter<SessionSummary>>,
        opening: GroupOpeningSelection?,
        settings: OpeningChatSettings?,
    ): ChatBackup = withContext(Dispatchers.IO) {
        prepareGroupChat(
            characters, snapshot.newChatGeneration, snapshot.userRoleLibrary.defaultRole ?: UserRole(),
            opening, ::readLibraryCardBytes,
        ).withOpeningSettings(settings, snapshot.defaultWorldBook)
    }

    suspend fun groupOpeningWorldBookTrial(
        snapshot: DesktopState,
        characters: List<LibraryCharacter<SessionSummary>>,
        opening: GroupOpeningSelection?,
        line: String,
        settings: OpeningChatSettings,
    ): WorldBookTrial = groupOpeningBackup(snapshot, characters, opening, settings).openingWorldBookTrial(line)

    fun startGroupChat(
        characters: List<LibraryCharacter<SessionSummary>>,
        opening: GroupOpeningSelection? = null,
        settings: OpeningChatSettings? = null,
        onOpened: () -> Unit = {},
    ) =
        work(groupChatError()) {
            if (!drafts.flush()) {
                feedback(groupChatError())
                return@work
            }
            val session = try {
                val backup = groupOpeningBackup(state.value, characters, opening, settings)
                withContext(Dispatchers.IO) {
                    storage.create(backup, modelOverride = settings?.modelOverride)
                }
            } catch (failure: GroupChatSetupError) {
                feedback(when (failure.reason) {
                    GroupChatSetupError.Reason.DuplicateSpeakers -> duplicateGroupSpeakersError()
                    GroupChatSetupError.Reason.SpeakerSettingsTooLarge -> groupSpeakerCapacityError()
                })
                return@work
            }
            openNew(session)
            onOpened()
        }

    suspend fun findConversationMessages(ids: List<UUID>, term: String, bookmarkedOnly: Boolean = false) = withContext(Dispatchers.IO) {
        storage.findConversationMessages(ids, term, bookmarkedOnly)
    }

    suspend fun readingPositionExcerpt(id: UUID): String? {
        val chat = state.value.active?.takeIf { it.summary.id == id }
        if (chat != null) {
            val position = chat.validReadingPosition ?: return null
            val message = chat.backup.turns[position.messageKey.toInt()]
            return readingMessageExcerpt(message.content, message.images.isNotEmpty())
        }
        readingPositionWrite?.join()
        return withContext(readingPreviewDispatcher) { storage.readingPositionExcerpt(id) }
    }

    suspend fun chatsWithReadingPositions(ids: Set<UUID>): Set<UUID> {
        readingPositionWrite?.join()
        return withContext(Dispatchers.IO) { storage.chatsWithReadingPositions(ids) }
    }

    suspend fun findConversationMessageMatches(id: UUID, term: String, bookmarkedOnly: Boolean = false) = withContext(Dispatchers.IO) {
        storage.findConversationMessageMatches(id, term, bookmarkedOnly = bookmarkedOnly)
    }

    suspend fun compareStoryBranch(current: DesktopSession, other: UUID): StoryComparison<Int> = withContext(Dispatchers.IO) {
        val target = state.value.replyChat?.takeIf { it.summary.id == other } ?: storage.open(other)
        fun DesktopSession.speakerNames() = StorySpeakerNames(
            backup.userName.ifBlank { tr("You", "你") },
            card?.name ?: tr("Assistant", "助手"),
        )
        fun ChatTurn.preview(names: StorySpeakerNames) =
            StoryComparisonMessage(content, names.resolve(role, speakerName), images)

        val currentNames = current.speakerNames()
        val targetNames = target.speakerNames()
        compareStoryTranscripts(
            current.backup.turns, target.backup.turns,
            sameMessage = { first, second ->
                first.role == second.role && first.content == second.content &&
                    currentNames.resolve(first.role, first.speakerName) == targetNames.resolve(second.role, second.speakerName) &&
                    first.images == second.images
            },
            previewCurrent = { it.preview(currentNames) },
            previewOther = { it.preview(targetNames) },
            keyOf = { index, _ -> index },
        )
    }

    fun open(
        id: UUID, revealMessageIndex: Int? = null, searchTerm: String? = null, bookmarkedOnly: Boolean = false,
    ) =
        work(tr("Couldn’t open this chat.", "无法打开此会话。"), navigation = true) {
            readingPositionWrite?.join()
            if (state.value.writingBackup && withContext(Dispatchers.IO) { storage.hasReplyCheckpoint(id) } &&
                state.value.writingBackup
            ) {
                feedback(tr("Open this chat after the backup finishes to recover its interrupted reply.", "备份处理完成后打开此会话，即可找回中断的回复。"))
                return@work
            }
            val live = state.value.replyChat?.takeIf { it.summary.id == id }
            suspend fun loadSavedChat() = withContext(Dispatchers.IO) {
                val restored = if (state.value.writingBackup) null else storage.recoverReply(id)
                val chat = restored ?: storage.open(id)
                Triple(chat, drafts.load(id, chat.lastUserIndex), restored != null)
            }
            // The running request owns its checkpoint, so opening that chat must not recover it.
            val inProgress = live?.let { chat ->
                val draft = withContext(Dispatchers.IO) { drafts.load(id, chat.lastUserIndex) }
                Triple(chat, draft, false).takeIf { state.value.replyChat != null }
            }
            val (savedChat, draft, recovered) = inProgress ?: loadSavedChat()
            val savedRound = if (inProgress == null && id !in state.value.unfinishedReplyRounds) {
                withContext(Dispatchers.IO) { storage.loadUnfinishedRound(savedChat) }
            } else null
            val resumeId = recordOpenedChat(savedChat.summary)
            state.update { current ->
                val chat = current.replyChat?.takeIf { it.summary.id == id } ?: savedChat
                val explicit = revealMessageIndex?.takeIf { it in chat.backup.turns.indices }
                val opening = explicit?.let { ChatOpeningMessage(it, temporary = true, searchTerm = searchTerm, bookmarkedOnly = bookmarkedOnly) }
                    ?: chat.backup.turns.lastIndex.takeIf { recovered && chat.validReadingPosition == null }
                        ?.let { ChatOpeningMessage(it) }
                val result = current.backgroundReplyFeedback[id]
                current.copy(
                    active = chat.copy(openingMessage = opening),
                    lastOpenedChatId = resumeId ?: current.lastOpenedChatId,
                    modelRecovery = null,
                    feedback = if (recovered) recoveredReply() else result?.message,
                    canRepairConnection = !recovered && result?.canRepairConnection == true,
                    replyRetryAction = result?.retryAction.takeUnless { recovered },
                    pendingReplyRecovery = result?.pendingReplyRecovery.takeUnless { recovered },
                    backgroundReplyFeedback = current.backgroundReplyFeedback - id,
                    unfinishedReplyRounds = if (savedRound != null && id !in current.unfinishedReplyRounds) {
                        current.unfinishedReplyRounds + (id to savedRound)
                    } else current.unfinishedReplyRounds,
                ).withDraft(id, draft)
            }
            if (recovered) refresh()
        }

    fun clearOpeningMessage(chatId: UUID, opening: ChatOpeningMessage<Int>) = state.update { current ->
        val chat = current.active
        if (chat?.summary?.id == chatId && chat.openingMessage === opening) {
            current.copy(active = chat.copy(openingMessage = null))
        } else current
    }

    fun importCard(path: Path) = work(tr("Choose a PNG, JSON, or CHARX character card.", "请选择 PNG、JSON 或 CHARX 角色卡。")) {
        val selection = withContext(Dispatchers.IO) {
            val bytes = storage.readCard(path)
            CardSelection(bytes, CharacterCards.read(bytes), canSaveToLibrary = true)
        }
        prepareCharacterChat(selection, showCompatibility = true)
    }

    fun pasteCard(text: String?, onPreview: () -> Unit) = work(pasteCardError()) {
        val selection = withContext(Dispatchers.Default) {
            val (bytes, card) = CharacterCards.readPastedJson(requireNotNull(text))
            CardSelection(bytes, card, canSaveToLibrary = true)
        }
        prepareCharacterChat(selection, showCompatibility = true)
        onPreview()
    }

    fun downloadCard(url: HttpUrl, onPreview: () -> Unit) = work(cardDownloadError()) {
        val (bytes, card) = try {
            cardDownloads.fetch(url)
        } catch (_: InvalidDownloadedCard) {
            feedback(downloadedCardError())
            return@work
        }
        prepareCharacterChat(CardSelection(bytes, card, canSaveToLibrary = true), showCompatibility = true)
        onPreview()
    }

    fun saveImportedCard(): Job? {
        val selection = state.value.cardSelection?.takeIf { it.canSaveToLibrary && !it.savedToLibrary } ?: return null
        return work(libraryCardSaveError()) {
            withContext(Dispatchers.IO) { storage.savedCharacters.save(selection.bytes) }
            state.update { current ->
                current.copy(
                    cardSelection = current.cardSelection?.let { pending ->
                        if (pending.bytes === selection.bytes) pending.copy(savedToLibrary = true) else pending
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
    ) = work(characterCreateError()) {
        val selection = withContext(Dispatchers.IO) {
            val bytes = CharacterCards.create(details, alternateGreetings)
            CardSelection(bytes, CharacterCards.read(bytes))
        }
        prepareCharacterChat(selection, showCompatibility = false)
    }

    fun editCharacter(
        details: CharacterDetails,
        alternateGreetings: List<String>? = null,
        onSaved: () -> Unit,
    ) = changeCharacterCard(characterEditError(), onSaved) { CharacterCards.edit(it, details, alternateGreetings) }

    fun editEmbeddedLore(edit: EmbeddedLoreEdit, onSaved: () -> Unit) =
        changeCharacterCard(embeddedWorldInfoSaveError(), onSaved) { CharacterCards.applyLoreEdit(it, edit) }

    private fun changeCharacterCard(error: String, onSaved: () -> Unit = {}, change: (ByteArray) -> ByteArray) = work(error) {
        val session = state.value.active ?: return@work
        val original = session.backup.originalCard ?: return@work
        val edited = withContext(Dispatchers.IO) {
            val bytes = change(original)
            if (bytes === original) session else storage.save(session, session.backup.copy(originalCard = bytes))
        }
        state.update { it.copy(active = edited) }
        onSaved()
        refresh()
    }

    fun importWorldInfo(id: UUID, path: Path, merge: Boolean = false) {
        val session = state.value.active?.takeIf { it.summary.id == id } ?: return
        val error = if (merge) worldInfoMergeError() else tr(
            "Couldn’t import this file. Choose a SillyTavern World Info JSON file up to 512 KB.",
            "无法导入。请选择不超过 512 KB 的 SillyTavern 世界书 JSON 文件。",
        )
        work(error) {
            val updated = withContext(Dispatchers.IO) {
                val imported = readWorldBookFile(path)
                val world = if (merge) requireNotNull(session.backup.worldInfo).withEntriesFrom(imported) else imported
                storage.save(session, session.backup.copy(worldInfo = world))
            }
            state.update { it.copy(active = updated) }
            feedback(when {
                updated.backup.worldInfo?.limited == true -> worldInfoLimited()
                merge -> tr("World info entries merged.", "世界书条目已合并。")
                else -> tr("World info attached to this chat.", "世界书已添加到此聊天。")
            })
            refresh()
        }
    }

    private fun readWorldBookFile(path: Path): WorldInfo {
        val bytes = Files.newInputStream(path).use { it.readBounded(WorldInfo.MAX_FILE_BYTES) }
        return WorldInfo.read(bytes, path.fileName.toString().substringBeforeLast('.'))
    }

    suspend fun worldInfoSources(excluding: UUID) = withContext(Dispatchers.IO) {
        storage.worldInfoSources(excluding)
    }

    fun copyWorldInfo(sourceId: String, merge: Boolean = false, onCopied: () -> Unit) {
        if (state.value.active?.summary?.id?.toString() == sourceId) return
        val error = if (merge) worldInfoMergeError() else worldInfoCopyError()
        changeWorldInfo(onCopied, error = error) { current ->
            val source = requireNotNull(storage.readWorldInfo(UUID.fromString(sourceId)))
            if (merge) requireNotNull(current).withEntriesFrom(source) else source
        }
    }

    suspend fun loadSavedWorldBooks(): List<SavedWorldBook> =
        withContext(Dispatchers.IO) { storage.savedWorldBooks.load() }.also(::updateSavedWorldBooks)

    private fun updateSavedWorldBooks(books: List<SavedWorldBook>) {
        state.update {
            it.copy(
                hasSavedWorldBooks = books.isNotEmpty(),
                defaultWorldBook = books.firstOrNull(SavedWorldBook::defaultForNewChats),
            )
        }
    }

    fun saveWorldBook(name: String, replacing: SavedWorldBook?, onSaved: () -> Unit) {
        val world = state.value.active?.backup?.worldInfo ?: return
        work(savedWorldBooksError()) {
            val books = withContext(Dispatchers.IO) { storage.savedWorldBooks.save(name, world, replacing) }
            updateSavedWorldBooks(books)
            onSaved()
        }
    }

    fun importSavedWorldBooks(files: List<Path>, onImported: (WorldBookImportResult) -> Unit) = work(savedWorldBookImportError()) {
        val imported = withContext(Dispatchers.IO) {
            storage.savedWorldBooks.importSillyTavern(files, { it.fileName?.toString() }, { Files.newInputStream(it) })
        }
        updateSavedWorldBooks(imported.books)
        onImported(imported)
    }

    fun editSavedWorldBook(
        book: SavedWorldBook,
        edit: (WorldInfo) -> WorldInfo,
        onSaved: (List<SavedWorldBook>) -> Unit,
    ) = work(savedWorldBooksError()) {
        val books = withContext(Dispatchers.IO) { storage.savedWorldBooks.save(book.name, edit(book.open()), book) }
        updateSavedWorldBooks(books)
        onSaved(books)
    }

    fun removeWorldBook(book: SavedWorldBook, onRemoved: () -> Unit) = work(savedWorldBooksError()) {
        val books = withContext(Dispatchers.IO) { storage.savedWorldBooks.remove(book) }
        updateSavedWorldBooks(books)
        onRemoved()
    }

    fun setDefaultWorldBook(book: SavedWorldBook?, onSaved: () -> Unit) = work(savedWorldBooksError()) {
        val books = withContext(Dispatchers.IO) { storage.savedWorldBooks.setDefault(book) }
        updateSavedWorldBooks(books)
        onSaved()
    }

    fun applyWorldBook(book: SavedWorldBook, merge: Boolean, onApplied: () -> Unit) =
        changeWorldInfo(onApplied, error = if (merge) worldInfoMergeError() else savedWorldBooksError()) { world ->
            val source = book.open()
            if (merge) requireNotNull(world).withEntriesFrom(source) else source
        }

    fun attachWorldBook(book: SavedWorldBook, onSaved: () -> Unit) =
        changeAdditionalWorldBooks(onSaved) { it.withAdditionalWorldBook(book.open()) }

    fun attachWorldBooks(books: List<SavedWorldBook>, onSaved: () -> Unit) {
        val primary = state.value.active?.backup?.worldInfo
        changeAdditionalWorldBooks(onSaved) { it.withNewSavedWorldBooks(primary, books) }
    }

    fun detachWorldBook(name: String, onSaved: () -> Unit = {}) = changeAdditionalWorldBooks(onSaved) { books ->
        books.filterNot { it.name == name }
    }

    private fun changeAdditionalWorldBooks(
        onSaved: () -> Unit,
        error: String = savedWorldBooksError(),
        change: (List<WorldInfo>) -> List<WorldInfo>,
    ) {
        val session = state.value.active ?: return
        work(error) {
            val updated = withContext(Dispatchers.IO) {
                storage.save(session, session.backup.copy(additionalWorldBooks = change(session.backup.additionalWorldBooks)))
            }
            state.update { it.copy(active = updated) }
            refresh()
            onSaved()
        }
    }

    fun removeWorldInfo() {
        val session = state.value.active?.takeIf { it.backup.worldInfo != null } ?: return
        work(tr("Couldn’t save the conversation.", "无法保存会话。")) {
            val updated = withContext(Dispatchers.IO) { storage.save(session, session.backup.copy(worldInfo = null)) }
            state.update { it.copy(active = updated) }
            feedback(tr("World info removed from this chat.", "世界书已从此聊天移除。"))
            refresh()
        }
    }

    fun saveWorldInfoSettings(settings: WorldInfoSettings, attachedName: String? = null, onSaved: () -> Unit) =
        editWorldInfo(attachedName, onSaved) { requireNotNull(it).withSettings(settings) }

    fun saveWorldInfoEntry(
        id: String?, details: WorldInfoEntryDetails, attachedName: String? = null, onSaved: () -> Unit,
    ) = editWorldInfo(attachedName, onSaved) { current ->
        (current ?: WorldInfo.create(tr("World info", "世界书"))).withEntry(id, details)
    }

    fun setWorldInfoEntriesEnabled(ids: Set<String>, enabled: Boolean, attachedName: String?, onSaved: () -> Unit) =
        editWorldInfo(attachedName, onSaved) { requireNotNull(it).withEntriesEnabled(ids, enabled) }

    fun removeWorldInfoEntry(id: String, attachedName: String? = null, onSaved: () -> Unit) =
        editWorldInfo(attachedName, onSaved) { requireNotNull(it).withoutEntry(id) }

    private fun editWorldInfo(attachedName: String?, onSaved: () -> Unit, edit: (WorldInfo?) -> WorldInfo) {
        if (attachedName == null) changeWorldInfo(onSaved, change = edit)
        else changeAdditionalWorldBooks(onSaved, error = worldInfoSaveError()) { books ->
            books.editAdditionalWorldBook(attachedName, edit)
        }
    }

    private fun changeWorldInfo(
        onSaved: () -> Unit,
        error: String = worldInfoSaveError(),
        change: (WorldInfo?) -> WorldInfo,
    ) {
        val session = state.value.active ?: return
        work(error) {
            val updated = withContext(Dispatchers.IO) {
                val world = change(session.backup.worldInfo)
                storage.save(session, session.backup.copy(worldInfo = world))
            }
            state.update { it.copy(active = updated) }
            refresh()
            onSaved()
        }
    }

    fun exportChatImage(path: Path, image: ChatImage): Job? {
        if (state.value.imageSaving) return null
        state.update { it.copy(imageSaving = true, feedback = null, canRepairConnection = false, replyRetryAction = null) }
        return scope.launch {
            val result = try {
                withContext(Dispatchers.IO) { storage.exportChatImage(path, image) }
                imageSavedText()
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                imageSaveFailedText()
            }
            state.update { it.copy(imageSaving = false, feedback = result, canRepairConnection = false, replyRetryAction = null) }
        }
    }

    fun exportWorldInfo(path: Path, id: UUID, attachedName: String? = null) =
        work(tr("Couldn’t export world info.", "无法导出世界书。")) {
            withContext(Dispatchers.IO) { storage.exportWorldInfo(path, requireNotNull(storage.readWorldInfo(id, attachedName))) }
            feedback(tr("World info exported.", "世界书已导出。"))
        }

    fun newChatWithCharacter() {
        val session = state.value.active ?: return
        val card = session.card ?: return
        val bytes = session.backup.originalCard ?: return
        work(tr("Couldn’t start a chat with this character.", "无法和此角色新聊。")) {
            if (!drafts.flush()) return@work
            prepareCharacterChat(
                CardSelection(bytes, card, UserRole(session.backup.userName, session.backup.userPersona)),
                showCompatibility = false, inheritRole = true,
            )
        }
    }

    fun startFreshWithSettings(): Job? {
        val source = state.value.active ?: return null
        return work(startFreshError()) {
            if (!drafts.flush()) return@work
            openFreshSetup(source.backup.freshSetup(), source.card, source.modelOverride)
        }
    }

    fun saveOpeningTemplate(name: String, onSaved: () -> Unit = {}): Job? =
        writeOpeningTemplate(tr("Opening template saved.", "开局模板已保存。"), onSaved) { setup, model ->
            storage.openingTemplates.save(name, setup, model)
        }

    fun updateOpeningTemplate(id: UUID, onSaved: () -> Unit): Job? =
        writeOpeningTemplate(tr("Opening template updated.", "开局模板已更新。"), onSaved) { setup, model ->
            storage.openingTemplates.update(id, setup, model)
        }

    private fun writeOpeningTemplate(
        notice: String,
        onSaved: () -> Unit,
        write: (ChatBackup, String?) -> Unit,
    ): Job? {
        val source = state.value.active ?: return null
        return work(openingTemplateSaveError()) {
            withContext(Dispatchers.IO) { write(source.backup, source.modelOverride) }
            refreshOpeningTemplateList()
            state.update { it.copy(fileNotice = notice) }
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
        state.update { it.copy(openingTemplates = templates) }
    }

    fun startFromOpeningTemplate(
        id: UUID,
        choices: OpeningTemplateChoices,
        onModelUnavailable: () -> Unit,
        onOpened: () -> Unit,
    ) = work(openingTemplateStartError()) {
        if (!drafts.flush()) return@work
        val (template, card) = withContext(Dispatchers.IO) {
            val template = storage.openingTemplates.read(id)
            template to template.setup.originalCard?.let(CharacterCards::read)
        }
        val model = template.launchModel(state.value.profiles, choices.model)
        if (model == null) {
            onModelUnavailable()
            return@work
        }
        val launch = withContext(Dispatchers.IO) { template.launchSetup(choices, card) }
        if (launch.chooseSoloOpening) openFreshSetup(launch.setup, card, model.modelOverride)
        else openNew(withContext(Dispatchers.IO) { storage.create(launch.setup, modelOverride = model.modelOverride) })
        onOpened()
    }

    private suspend fun openFreshSetup(backup: ChatBackup, card: CharacterCard?, model: String?) {
        if (card == null) {
            openNew(withContext(Dispatchers.IO) { storage.create(backup, modelOverride = model) })
        } else {
            prepareCharacterChat(
                CardSelection(
                    requireNotNull(backup.originalCard), card, UserRole(backup.userName, backup.userPersona),
                    setup = backup, modelOverride = model,
                ),
                showCompatibility = false, inheritRole = true,
            )
        }
    }

    suspend fun listCharacters(): List<LibraryCharacter<SessionSummary>> = withContext(Dispatchers.IO) {
        storage.savedCharacters.list(state.value.sessions) { storage.readOriginalCard(it.id) }
    }

    fun saveActiveCharacter(): Job? {
        val bytes = state.value.active?.backup?.originalCard ?: return null
        return work(libraryCardSaveError()) {
            withContext(Dispatchers.IO) { storage.savedCharacters.save(bytes) }
            onCharacterSaved()
        }
    }

    fun saveNewLibraryCharacter(details: CharacterDetails, alternateGreetings: List<String>) = work(characterCreateError()) {
        withContext(Dispatchers.IO) {
            storage.savedCharacters.save(CharacterCards.create(details, alternateGreetings))
        }
        onCharacterSaved()
    }

    suspend fun loadLibraryCharacterEditor(id: String) = withContext(Dispatchers.IO) {
        storage.savedCharacters.readForEditing(id)
    }

    suspend fun editLibraryLore(id: String, contentId: String, edit: EmbeddedLoreEdit) =
        withContext(Dispatchers.IO) {
            storage.savedCharacters.editLore(id, contentId, edit)
        }.also { onCharacterSaved() }

    fun editSavedLibraryCharacter(id: String, contentId: String, details: CharacterDetails, alternateGreetings: List<String>?) =
        work(characterEditError()) {
            withContext(Dispatchers.IO) { storage.savedCharacters.edit(id, contentId, details, alternateGreetings) }
            onCharacterSaved()
        }

    fun saveRecentLibraryCharacter(character: LibraryCharacter<SessionSummary>) = work(libraryCardSaveError()) {
        withContext(Dispatchers.IO) {
            val source = requireNotNull(character.source)
            val bytes = requireNotNull(storage.readOriginalCard(source.id)).also { check(characterCardId(it) == character.id) }
            storage.savedCharacters.save(bytes)
        }
        onCharacterSaved()
    }

    fun setLibraryCharacterFavorite(id: String, favorite: Boolean) = work(libraryCardFavoriteError()) {
        withContext(Dispatchers.IO) { storage.savedCharacters.setFavorite(id, favorite) }
        state.update { it.copy(characterLibraryRevision = it.characterLibraryRevision + 1) }
    }

    fun importLibraryCards(paths: List<Path>): Job? {
        if (paths.isEmpty()) return null
        return work(libraryCardImportError()) {
            state.update { it.copy(cardImport = CardImportStatus.Importing) }
            val result = withContext(Dispatchers.IO) {
                storage.savedCharacters.importCards(paths, storage::readCard)
            }
            state.update {
                it.copy(
                    characterLibraryRevision = it.characterLibraryRevision + if (result.added > 0) 1 else 0,
                    hasSavedCharacters = it.hasSavedCharacters || result.added > 0 || result.duplicates > 0,
                    cardImport = result,
                    lastAddedCharacterIds = result.addedCardIds,
                )
            }
        }
    }

    fun setLibraryPortrait(character: LibraryCharacter<SessionSummary>, path: Path) = work(libraryPortraitError()) {
        withContext(Dispatchers.IO) {
            require(character.saved)
            val bytes = Files.newInputStream(path).use { it.readBounded(CharacterCards.MAX_FILE_BYTES) }
            storage.savedCharacters.setPortrait(character.id, character.contentId, encodeSelectedPortrait(bytes))
        }
        onCharacterSaved(libraryPortraitSaved())
    }

    fun exportLibraryCard(path: Path, character: LibraryCharacter<SessionSummary>) = work(libraryCardExportError()) {
        withContext(Dispatchers.IO) {
            val source = character.source?.takeUnless { character.saved }
            val bytes = if (source == null) storage.savedCharacters.read(character.id) else {
                requireNotNull(storage.readOriginalCard(source.id)).also { check(characterCardId(it) == character.id) }
            }
            storage.export(path, ChatBackup(bytes, emptyList()), ChatExportFormat.OriginalCard)
        }
        feedback(libraryCardExported())
    }

    private fun onCharacterSaved(message: String = libraryCardSaved()) {
        state.update {
            it.copy(
                characterLibraryRevision = it.characterLibraryRevision + 1,
                hasSavedCharacters = true,
                feedback = message,
            )
        }
    }

    suspend fun removeSavedCharacter(id: String) {
        val hasSavedCharacters = withContext(Dispatchers.IO) {
            storage.savedCharacters.remove(id)
            storage.savedCharacters.ids().isNotEmpty()
        }
        state.update { it.copy(hasSavedCharacters = hasSavedCharacters) }
    }

    suspend fun loadLibraryCard(character: LibraryCharacter<SessionSummary>): CharacterCard = withContext(Dispatchers.IO) {
        CharacterCards.read(readLibraryCardBytes(character))
    }

    fun readLibraryPortrait(character: LibraryCharacter<SessionSummary>): ByteArray? =
        if (character.format != CardFormat.Json) readLibraryCardBytes(character) else null

    fun readSessionPortrait(id: UUID): ByteArray? = storage.readOriginalCard(id, portraitOnly = true)

    private fun readLibraryCardBytes(character: LibraryCharacter<SessionSummary>): ByteArray =
        if (character.saved) storage.savedCharacters.read(character.id)
        else requireNotNull(storage.readOriginalCard(requireNotNull(character.source).id)).also {
            check(characterCardId(it) == character.id)
        }

    fun newChatWithCharacter(character: LibraryCharacter<SessionSummary>, showSetup: Boolean = false) = work(
        tr("Couldn’t start a chat with this character.", "无法和此角色新聊。"),
    ) {
        if (!drafts.flush()) return@work
        val selection = withContext(Dispatchers.IO) {
            val source = character.source?.let { storage.open(it.id) }
            val bytes = if (character.saved) storage.savedCharacters.read(character.id)
            else requireNotNull(source?.backup?.originalCard)
            CardSelection(bytes, CharacterCards.read(bytes), UserRole(source?.backup?.userName.orEmpty(), source?.backup?.userPersona.orEmpty()))
        }
        prepareCharacterChat(selection, showCompatibility = showSetup)
    }

    private suspend fun prepareCharacterChat(selection: CardSelection, showCompatibility: Boolean, inheritRole: Boolean = false) {
        val preset = state.value.userRoleLibrary.defaultRole.takeUnless { inheritRole }
        val prepared = selection.copy(openingRole = preset ?: selection.openingRole)
        if (prepared.card.greetings.size > 1 || showCompatibility || state.value.savedUserRoles.isNotEmpty()) {
            state.update { it.copy(cardSelection = prepared) }
        } else createCharacterChat(prepared, 0)
    }

    fun dismissCardSelection() = state.update { it.copy(cardSelection = null) }

    fun chooseOpeningRole(role: UserRole) = state.update {
        it.copy(cardSelection = it.cardSelection?.copy(openingRole = role))
    }

    fun chooseOpeningSettings(settings: OpeningChatSettings) = state.update {
        it.copy(cardSelection = it.cardSelection?.copy(openingSettings = settings))
    }

    fun chooseGroupOpeningSettings(settings: OpeningChatSettings?) = state.update {
        it.copy(groupOpeningSettings = settings)
    }

    fun chooseFreeOpeningSettings(settings: OpeningChatSettings?) = state.update {
        it.copy(freeOpeningSettings = settings)
    }

    fun chooseTemplateOpeningSettings(settings: OpeningChatSettings?) = state.update {
        it.copy(templateOpeningSettings = settings)
    }

    fun confirmCard(greeting: Int?) {
        val selection = state.value.cardSelection ?: return
        work(tr("Couldn’t save this character.", "无法保存角色。")) { createCharacterChat(selection, greeting) }
    }

    private suspend fun createCharacterChat(selection: CardSelection, greeting: Int?) {
        val current = state.value
        val settings = selection.openingSettings
        val model = if (settings == null) selection.modelOverride else settings.modelOverride
        openNew(withContext(Dispatchers.IO) {
            storage.create(characterOpeningBackup(selection, greeting, current), modelOverride = model)
        })
    }

    private fun characterOpeningBackup(selection: CardSelection, greeting: Int?, snapshot: DesktopState): ChatBackup {
        val setup = selection.setup ?: ChatBackup(selection.bytes, emptyList(), generationSettings = snapshot.newChatGeneration)
        return setup.withOpeningSettings(selection.openingSettings, snapshot.defaultWorldBook.takeIf { selection.setup == null })
            .withOpening(selection.card, greeting, selection.openingRole)
    }

    fun characterOpeningWorldBookTrial(snapshot: DesktopState, selection: CardSelection, greeting: Int?, line: String): WorldBookTrial =
        characterOpeningBackup(selection, greeting, snapshot).openingWorldBookTrial(line, selection.card)

    fun importConversation(path: Path, withCurrentCard: Boolean = false, onOpened: () -> Unit = {}): Job? =
        importConversations(listOf(path), withCurrentCard, onOpened = onOpened)

    fun importConversations(
        paths: List<Path>,
        withCurrentCard: Boolean = false,
        reviewBeforeImport: Boolean = false,
        onOpened: () -> Unit = {},
    ): Job? {
        val source = if (withCurrentCard) {
            state.value.active?.backup?.takeIf { it.originalCard != null } ?: return null
        } else null
        return importFromFiles(paths, source?.let { { it } }, reviewBeforeImport, onOpened)
    }

    fun importLibraryHistory(path: Path, character: LibraryCharacter<SessionSummary>, onOpened: () -> Unit = {}) =
        importLibraryHistories(listOf(path), character, onOpened = onOpened)

    fun importLibraryHistories(
        paths: List<Path>,
        character: LibraryCharacter<SessionSummary>,
        reviewBeforeImport: Boolean = false,
        onOpened: () -> Unit = {},
    ) =
        importFromFiles(paths, readCharacterSource = {
            if (character.saved) ChatBackup(storage.savedCharacters.read(character.id), emptyList())
            else storage.open(requireNotNull(character.source).id).backup.also {
                check(characterCardId(requireNotNull(it.originalCard)) == character.id)
            }
        }, reviewBeforeImport = reviewBeforeImport, onOpened = onOpened)

    private fun importFromFiles(
        paths: List<Path>,
        readCharacterSource: (() -> ChatBackup)?,
        reviewBeforeImport: Boolean,
        onOpened: () -> Unit,
    ): Job? {
        val files = paths.distinct()
        if (files.isEmpty()) return null
        val error = if (readCharacterSource == null) {
            tr(
                "Couldn’t import this file. Choose a RoleCard Tavern, Chatbox, or SillyTavern backup ZIP, or a SillyTavern JSONL file up to 8 MB.",
                "无法导入。请选择罗卡、Chatbox 或酒馆的 ZIP 备份，或不超过 8 MB 的酒馆 JSONL 文件。",
            )
        } else {
            sillyTavernHistoryImportError()
        }
        return work(error) {
            val path = files.singleOrNull()
            if (path == null) {
                val batch = withContext(Dispatchers.IO) {
                    val imports = files.map { ChatImportFile(it, it.fileName?.toString()) }
                    val character = readCharacterSource?.invoke()
                    if (reviewBeforeImport) {
                        ChatImports.reviewBatch(imports, character, { Files.newInputStream(it) }, storage.savedCharacters)
                    } else ChatImportBatch(imports, character)
                }
                if (reviewBeforeImport) state.update { it.copy(chatImportBatch = batch) }
                else importChatBatch(batch.files, batch.character)
                return@work
            }
            val backup = withContext(Dispatchers.IO) {
                val name = path.fileName.toString()
                Files.newInputStream(path).buffered().use { input ->
                    if (readCharacterSource == null && ChatLibrary.matches(input)) {
                        val preview = PendingLibraryRestore(path, ChatLibrary.readOverview(input))
                        setLibraryRestore(preview)
                        return@withContext null
                    }
                    val tryMigration = readCharacterSource == null && ChatImports.isZip(input)
                    val source = readCharacterSource?.invoke()
                    val findWorldBook = storage.savedWorldBooks.chatImportLookup()
                    if (reviewBeforeImport && !tryMigration) {
                        val preview = if (source != null) ChatImports.previewSillyTavernForCharacter(
                            input, name, source, findWorldBook,
                        ) else ChatImports.previewSillyTavern(
                            input, name, findWorldBook, storage.savedCharacters,
                        )
                        state.update { it.copy(pendingChatImport = PendingDesktopChatImport(preview, onOpened)) }
                        return@withContext null
                    }
                    val imported = try {
                        if (source == null) ChatImports.read(input, name, findWorldBook)
                        else ChatImports.readForCharacter(input, name, source, findWorldBook)
                    } catch (failure: Exception) {
                        if (failure is CancellationException || !tryMigration) throw failure
                        val migration = ChatBackupMigration.prepare(path.toFile(), encodeImage = ::encodeSelectedChatImage) ?: throw failure
                        setLibraryRestore(PendingLibraryRestore(path, migration.overview, migration))
                        return@withContext null
                    }
                    if (reviewBeforeImport) {
                        val preview = ChatImportPreview(name, imported)
                        state.update { it.copy(pendingChatImport = PendingDesktopChatImport(preview, onOpened)) }
                        null
                    } else imported
                }
            } ?: return@work
            openImportedChat(backup, onOpened = onOpened)
        }
    }

    fun dismissChatImportBatch(batch: ChatImportBatch<Path>) {
        state.update { if (!it.busy && it.chatImportBatch === batch) it.copy(chatImportBatch = null) else it }
    }

    fun confirmChatImportBatch(batch: ChatImportBatch<Path>, selection: Set<Int>, useMatchedCards: Boolean = true): Job? {
        if (state.value.chatImportBatch !== batch) return null
        val files = batch.selected(selection, useMatchedCards)
        if (files.isEmpty()) return null
        return work(chatImportSaveError()) { importChatBatch(files, batch.character) }
    }

    private suspend fun importChatBatch(files: List<ChatImportFile<Path>>, character: ChatBackup?) {
        val importedDrafts = mutableSetOf<UUID>()
        val result = withContext(Dispatchers.IO) {
            ChatImports.importChats(
                files, character, { Files.newInputStream(it) }, storage.savedWorldBooks.chatImportLookup(), storage.savedCharacters,
            ) { backup ->
                val chat = storage.create(backup)
                if (backup.draft != null) importedDrafts.add(chat.summary.id)
                chat.summary.id
            }.also { storage.recordImportedChats(it.importedIds) }
        }
        state.update {
            it.copy(
                chatImportBatch = null, chatImportResult = result, draftChats = it.draftChats + importedDrafts,
                lastMigratedChatIds = result.importedIds.ifEmpty { it.lastMigratedChatIds },
                libraryRestoreNotice = it.libraryRestoreNotice.takeIf { result.added == 0 },
            )
        }
        if (result.added > 0) refresh()
    }

    fun dismissChatImport(pending: PendingDesktopChatImport) {
        state.update { if (!it.busy && it.pendingChatImport === pending) it.copy(pendingChatImport = null) else it }
    }

    fun selectChatImportCard(pending: PendingDesktopChatImport, path: Path, onSelected: () -> Unit = {}) =
        setChatImportCard(pending, onSelected) { storage.readCard(path) }

    fun selectChatImportCard(
        pending: PendingDesktopChatImport,
        character: LibraryCharacter<SessionSummary>,
        onSelected: () -> Unit = {},
    ) = setChatImportCard(pending, onSelected) { readLibraryCardBytes(character) }

    fun clearChatImportCard(pending: PendingDesktopChatImport) = setChatImportCard(pending, {}) { null }

    fun selectChatImportWorldBook(pending: PendingDesktopChatImport, path: Path?) = work(chatImportWorldBookError()) {
        if (state.value.pendingChatImport !== pending || pending.preview.unresolvedWorldBookName == null) return@work
        val updated = withContext(Dispatchers.IO) { pending.preview.withWorldBook(path?.let(::readWorldBookFile)) }
        state.update { it.copy(pendingChatImport = pending.copy(preview = updated)) }
    }

    private fun setChatImportCard(pending: PendingDesktopChatImport, onSelected: () -> Unit, load: () -> ByteArray?) =
        work(chatImportCardError()) {
            if (state.value.pendingChatImport !== pending || !pending.preview.canChooseCard) return@work
            val updated = withContext(Dispatchers.IO) { pending.preview.withCard(load()) }
            state.update { it.copy(pendingChatImport = pending.copy(preview = updated)) }
            onSelected()
        }

    fun selectChatImportSpeakers(
        pending: PendingDesktopChatImport,
        selection: Map<String, LibraryCharacter<SessionSummary>?>,
        onSelected: () -> Unit,
    ) = work(chatImportSpeakersError()) {
        if (state.value.pendingChatImport !== pending) return@work
        val updated = withContext(Dispatchers.IO) { pending.preview.withGroupSpeakers(selection, ::readLibraryCardBytes) }
        state.update { it.copy(pendingChatImport = pending.copy(preview = updated)) }
        onSelected()
    }

    fun confirmChatImport(pending: PendingDesktopChatImport): Job? {
        if (state.value.pendingChatImport !== pending) return null
        return work(chatImportSaveError()) {
            openImportedChat(pending.preview.backup, onCreated = {
                state.update { it.copy(pendingChatImport = null) }
            }, onOpened = pending.onOpened)
        }
    }

    private suspend fun openImportedChat(backup: ChatBackup, onCreated: () -> Unit = {}, onOpened: () -> Unit) {
        if (!drafts.flush()) {
            feedback(chatImportSaveError())
            return
        }
        val created = withContext(NonCancellable + Dispatchers.IO) {
            storage.create(backup).also { storage.recordImportedChats(setOf(it.summary.id)) }
        }
        state.update { it.copy(lastMigratedChatIds = setOf(created.summary.id), libraryRestoreNotice = null) }
        onCreated()
        openNew(created, backup.draft)
        onOpened()
        feedback(tr("Opened as a new conversation.", "已导入为新会话。"))
    }

    fun dismissChatImportResult() = state.update { it.copy(chatImportResult = null) }

    private fun setLibraryRestore(preview: PendingLibraryRestore?) {
        state.value.libraryRestore?.migration?.file?.delete()
        state.update {
            it.copy(libraryRestore = preview, libraryRestoreTask = null, libraryRestoreHidden = false, libraryRestoreFailed = false)
        }
    }

    fun showLibraryRestore(show: Boolean) = state.update { it.copy(libraryRestoreHidden = !show) }

    fun dismissLibraryRestore() {
        if (!state.value.restoringLibrary) setLibraryRestore(null)
    }

    suspend fun checkLocalBackups() {
        try {
            if (localBackups.refresh().enabled && state.value.canModifyChats && !preparingToClose) saveLocalBackup()
        } catch (failure: Exception) {
            if (failure is CancellationException) throw failure
            feedback(localBackupError())
        }
    }

    fun setLocalBackupsEnabled(enabled: Boolean) = work(localBackupError()) {
        localBackups.setEnabled(enabled)
        if (enabled) saveLocalBackup()
    }

    fun createLocalBackup() = work(localBackupError()) { saveLocalBackup(force = true) }

    private suspend fun saveLocalBackup(force: Boolean = false) {
        readingPositionWrite?.join()
        localBackups.create(force)
    }

    fun previewLocalBackup(version: LocalBackupVersion, label: String, onPreview: () -> Unit) =
        work(localBackupError()) {
            val overview = withContext(Dispatchers.IO) { localBackups.open(version).use(ChatLibrary::readOverview) }
            setLibraryRestore(PendingLibraryRestore(null, overview, localVersion = version, label = label))
            onPreview()
        }

    fun exportLocalBackup(path: Path, sourceId: String, subset: LibraryExportSubset? = null): Job? {
        val preview = state.value.libraryRestore?.takeIf { it.selectionSourceId == sourceId } ?: return null
        val version = preview.localVersion ?: return null
        val started = exportWork(tr("Chat backup saved.", "聊天备份已保存。")) {
            if (subset == null) localBackups.exportPortableZip(version) { source ->
                storage.exportBackupVersion(path) { source.copyTo(it) }
            } else localBackups.exportPortableSelection(version, subset) { write ->
                storage.exportBackupVersion(path, write)
            }
        }
        if (started != null) setLibraryRestore(null)
        return started
    }

    private fun openLibraryRestore(preview: PendingLibraryRestore) =
        preview.localVersion?.let(localBackups::open) ?: preview.migration?.file?.inputStream()
            ?: Files.newInputStream(requireNotNull(preview.path))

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
        state.update { current ->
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
    ): Job? {
        if (preparingToClose || !state.value.canModifyChats) return null
        val pending = state.value.libraryRestore ?: return null
        if (selection != null && (pending.selectionSourceId != selection.sourceId || selection.positions.isEmpty() ||
                selection.positions.any { it !in 0 until pending.overview.chatCount })) return null
        if (itemSelection != null && (selection != null || pending.selectionSourceId != itemSelection.sourceId ||
                pending.itemInventory?.contains(itemSelection) != true)) return null
        val chosenItems = itemSelection?.copy(positions = itemSelection.positions.toSet())
            ?: pending.itemSelection?.takeIf { selection == null && libraryItemsOnly != false }
        val itemsOnly = chosenItems != null || (libraryItemsOnly ?: (selection == null && pending.libraryItemsOnly))
        if (itemsOnly && (selection != null || !pending.overview.hasLibraryItems)) return null
        val chosenChats = if (itemsOnly) null else selection?.copy(positions = selection.positions.toSet()) ?: pending.selection
        val preview = pending.copy(selection = chosenChats, libraryItemsOnly = itemsOnly, itemSelection = chosenItems)
        val taskOverview = chosenItems?.overview() ?: if (itemsOnly) preview.overview.withoutChats() else preview.overview
        val task = LibraryRestoreTask(taskOverview, selective = preview.selectedChats != null)
        state.update {
            it.copy(
                libraryRestore = preview, restoringLibrary = true, libraryRestoreTask = task,
                libraryRestoreFailed = false, fileNotice = null,
            )
        }
        return scope.launch {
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
                val notice = if (preview.selection != null) tr(
                    "This backup changed. Open it again to choose chats.", "备份文件已变化，请重新打开并选择会话。",
                ) else tr(
                    "This backup changed. Open it again to review its contents.", "备份文件已变化，请重新打开查看内容。",
                )
                state.update { it.copy(fileNotice = notice) }
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                if (state.value.libraryRestore != null) {
                    state.update { it.copy(libraryRestoreFailed = true) }
                } else {
                    feedback(tr("Couldn’t refresh the library.", "无法刷新资料库。"))
                }
            } finally {
                state.update { it.copy(restoringLibrary = false) }
            }
        }.also { backupJob = it }
    }

    fun dismissLibraryRestoreNotice() = state.update { it.copy(libraryRestoreNotice = null) }

    private suspend fun finishLibraryRestore(preview: PendingLibraryRestore, restoredIds: Set<UUID>) {
        try {
            refresh()
            val restoredDrafts = withContext(Dispatchers.IO) {
                storage.chatsWithDrafts(state.value.sessions.filter { it.id in restoredIds })
            }
            state.update { it.copy(draftChats = it.draftChats + restoredDrafts) }
            if (preview.selectedChats != null) return
            if (preview.overview.generationPresetCount > 0) loadGenerationPresets()
            if (preview.overview.savedWorldBookCount > 0) loadSavedWorldBooks()
            if (preview.overview.quickPhraseCount > 0) loadQuickPhrases()
            if (preview.overview.openingTemplateCount > 0) refreshOpeningTemplateList()
            val (hasSavedCharacters, roles) = withContext(Dispatchers.IO) {
                storage.savedCharacters.ids().isNotEmpty() to storage.savedUserRoles.load()
            }
            state.update {
                it.copy(
                    hasSavedCharacters = hasSavedCharacters,
                    userRoleLibrary = roles,
                    characterLibraryRevision = it.characterLibraryRevision + 1,
                )
            }
        } finally {
            setLibraryRestore(null)
            val notice = LibraryRestoreNotice(preview.migration?.source, restoredIds.isNotEmpty(), preview.libraryItemsOnly)
            state.update {
                it.copy(lastMigratedChatIds = restoredIds.ifEmpty { it.lastMigratedChatIds }, libraryRestoreNotice = notice)
            }
        }
    }

    fun exportChatbox(path: Path, chatIds: Set<UUID>, options: ChatboxExportOptions) =
        exportWork(tr("Chatbox ZIP exported.", "已导出 Chatbox ZIP。")) { storage.exportChatbox(path, chatIds, options) }

    fun exportLibrary(
        path: Path,
        chatIds: Set<UUID>?,
        includeDrafts: Boolean = false,
        libraryItemsOnly: Boolean = false,
    ) = exportWork(
        if (libraryItemsOnly) tr("Library items exported.", "资料已导出。") else tr("Chat backup saved.", "聊天备份已保存。"),
    ) {
        if (!libraryItemsOnly) readingPositionWrite?.join()
        storage.exportLibrary(
            path, chatIds,
            draftFor = if (includeDrafts) drafts::readCurrent else null,
            libraryItemsOnly = libraryItemsOnly,
        )
    }

    fun export(
        path: Path,
        format: ChatExportFormat,
        options: SillyTavernExportOptions = SillyTavernExportOptions(),
        includeDraft: Boolean = false,
    ): Job? {
        val session = state.value.active ?: return null
        return exportWork(tr("Export saved.", "导出已保存。")) {
            val readingIndex = session.validReadingPosition?.messageKey?.toInt()?.takeIf { format == ChatExportFormat.Backup }
            val backup = session.backup.copy(title = session.summary.title, readingMessageIndex = readingIndex)
            val portable = if (format == ChatExportFormat.Backup && includeDraft) {
                backup.withDraftForExport(drafts.readCurrent(session.summary.id))
            } else backup
            storage.export(path, portable, format, options)
        }
    }

    fun renameConversation(value: String, target: SessionSummary? = state.value.active?.summary): Job? {
        target ?: return null
        val title = cleanConversationTitle(value)
        if (title.isEmpty() || title == target.title) return null
        return work(tr("Couldn’t rename this chat.", "无法重命名此会话。")) {
            val summary = withContext(Dispatchers.IO) { storage.rename(target, title) }
            state.update { current ->
                val active = current.active
                current.copy(
                    active = if (active?.summary?.id == summary.id) active.copy(summary = summary) else active,
                    sessions = current.sessions.map { if (it.id == summary.id) summary else it },
                )
            }
        }
    }

    fun moveToGroup(ids: Set<UUID>, value: String, onMoved: () -> Unit) = work(chatGroupError()) {
        val groups = conversationGroupNames(state.value.sessions.map(SessionSummary::chatGroup))
        saveGroupAssignments(ids, resolveConversationGroup(value, groups))
        feedback(tr("Chat groups updated.", "会话分组已更新。"))
        onMoved()
    }

    fun changeGroup(source: String, value: String?, onChanged: (String?) -> Unit) = work(chatGroupError()) {
        val sessions = state.value.sessions
        val groups = conversationGroupNames(sessions.map(SessionSummary::chatGroup))
        val destination = value?.let(::cleanConversationGroup)
        check(destination == null || (destination.isNotEmpty() && !hasConversationGroupNameConflict(destination, source, groups)))
        val ids = sessions.filter { matchesConversationGroup(it.chatGroup, source) }.mapTo(mutableSetOf(), SessionSummary::id)
        saveGroupAssignments(ids, destination)
        feedback(if (destination == null) tr("Group removed.", "分组已移除。") else tr("Group renamed.", "分组已改名。"))
        onChanged(destination)
    }

    private suspend fun saveGroupAssignments(ids: Set<UUID>, group: String?) {
        withContext(Dispatchers.IO) { storage.moveToGroup(ids, group) }
        state.update { current ->
            val active = current.active
            current.copy(
                active = if (active != null && active.summary.id in ids) {
                    active.copy(summary = active.summary.copy(chatGroup = group))
                } else active,
                sessions = current.sessions.map { if (it.id in ids) it.copy(chatGroup = group) else it },
            )
        }
    }

    fun saveUserRole(role: UserRole, replacing: UserRole? = null, onSaved: () -> Unit = {}) {
        work(savedRolesError()) {
            val roles = withContext(Dispatchers.IO) { storage.savedUserRoles.save(role, replacing) }
            state.update { it.copy(userRoleLibrary = roles) }
            onSaved()
        }
    }

    fun removeUserRole(role: UserRole, onRemoved: () -> Unit = {}) {
        work(savedRolesError()) {
            val roles = withContext(Dispatchers.IO) { storage.savedUserRoles.remove(role) }
            state.update { it.copy(userRoleLibrary = roles) }
            onRemoved()
        }
    }

    fun setDefaultUserRole(role: UserRole?, onSaved: () -> Unit) {
        work(savedRolesError()) {
            val library = withContext(Dispatchers.IO) { storage.savedUserRoles.setDefault(role) }
            state.update { it.copy(userRoleLibrary = library) }
            onSaved()
        }
    }

    fun changeUserRole(value: String, description: String, onSaved: () -> Unit) {
        val session = state.value.active ?: return
        val name = cleanConversationTitle(value)
        val persona = description.trim()
        if (persona.length > MAX_USER_PERSONA_LENGTH) return
        if (name == session.backup.userName && persona == session.backup.userPersona) return
        work(userRoleSaveError()) {
            val updated = withContext(Dispatchers.IO) {
                storage.save(session, session.backup.copy(userName = name, userPersona = persona))
            }
            state.update { it.copy(active = updated) }
            onSaved()
            refresh()
        }
    }

    suspend fun savedMessageTranslations(id: UUID, message: String): List<SavedMessageTranslation> =
        withContext(Dispatchers.IO) { storage.translations.find(id.toString(), message) }

    suspend fun translateChatMessage(id: UUID, message: String, target: Locale): String {
        val snapshot = state.value
        if (snapshot.active?.summary?.id != id) throw CancellationException()
        val connection = snapshot.connection ?: throw ModelError("translation_connection")
        val translated = model.translateMessage(connection, message, target)
        withContext(Dispatchers.IO) { runCatching { storage.translations.save(id.toString(), message, target, translated) } }
        return translated
    }

    suspend fun draftPlayerReply(id: UUID, draft: String): String {
        val snapshot = state.value
        val chat = snapshot.active?.takeIf { it.summary.id == id } ?: throw CancellationException()
        val connection = snapshot.connection ?: throw ModelError("reply_draft_connection")
        return model.draftPlayerReply(connection, chat.prompt(), chat.backup.turns, draft)
    }

    suspend fun draftChapterRecap(id: UUID, chapter: List<ChatTurn>): ChapterRecap {
        val snapshot = state.value
        val chat = snapshot.active?.takeIf { it.summary.id == id } ?: throw CancellationException()
        val connection = snapshot.connection ?: throw ModelError("chapter_recap_connection")
        return model.draftChapterRecap(connection, chapter, chat.backup.userName, chat.card?.chatName.orEmpty())
    }

    suspend fun draftMemory(id: UUID, notes: String, notesOnly: Boolean = false): String {
        val snapshot = state.value
        val chat = snapshot.active?.takeIf { it.summary.id == id } ?: throw CancellationException()
        val connection = snapshot.connection ?: throw ModelError("memory_connection")
        if (notesOnly) return model.condenseMemory(connection, notes)
        val backup = chat.backup
        return model.draftMemory(
            connection, backup.turns, notes, backup.userName, chat.card?.chatName.orEmpty(),
            backup.generationSettings.historyLength,
        )
    }

    fun changeMemory(value: String, onSaved: () -> Unit) {
        val session = state.value.active ?: return
        val memory = value.trim()
        if (memory.length > MAX_CONVERSATION_MEMORY_LENGTH || memory == session.backup.memory) return
        work(memorySaveError()) {
            val saved = withContext(Dispatchers.IO) { storage.save(session, session.backup.copy(memory = memory)) }
            state.update { it.copy(active = saved) }
            refresh()
            onSaved()
        }
    }

    fun changeReplyInstructions(value: String, onSaved: () -> Unit) {
        val session = state.value.active ?: return
        val instructions = value.trim()
        if (instructions.length > MAX_REPLY_INSTRUCTIONS_LENGTH || instructions == session.backup.replyInstructions) return
        work(replyInstructionsSaveError()) {
            val saved = withContext(Dispatchers.IO) { storage.save(session, session.backup.copy(replyInstructions = instructions)) }
            state.update { it.copy(active = saved) }
            refresh()
            onSaved()
        }
    }

    fun changeAuthorNote(note: AuthorNote?, onSaved: () -> Unit) {
        val session = state.value.active ?: return
        if (note == session.backup.authorNote) return
        work(authorNoteSaveError()) {
            val saved = withContext(Dispatchers.IO) { storage.save(session, session.backup.copy(authorNote = note)) }
            state.update { it.copy(active = saved) }
            refresh()
            onSaved()
        }
    }

    fun changePromptOverrides(overrides: ChatPromptOverrides, onSaved: () -> Unit) {
        val session = state.value.active ?: return
        if (overrides == session.backup.promptOverrides) return
        work(promptOverridesSaveError()) {
            val saved = withContext(Dispatchers.IO) { storage.save(session, session.backup.copy(promptOverrides = overrides)) }
            state.update { it.copy(active = saved) }
            refresh()
            onSaved()
        }
    }

    suspend fun loadGenerationPresets() = withContext(Dispatchers.IO) {
        storage.savedGenerationPresets.load()
    }.also(::updatePresetAvailability)

    suspend fun saveGenerationPreset(preset: GenerationPreset, replacing: GenerationPreset?) = withContext(Dispatchers.IO) {
        storage.savedGenerationPresets.save(preset, replacing)
    }.also(::updatePresetAvailability)

    suspend fun importGenerationPreset(path: Path) = withContext(Dispatchers.IO) {
        Files.newInputStream(path).use { storage.savedGenerationPresets.importSillyTavern(it, path.fileName?.toString()) }
    }.also { updatePresetAvailability(it.presets) }

    suspend fun removeGenerationPreset(preset: GenerationPreset) = withContext(Dispatchers.IO) {
        storage.savedGenerationPresets.remove(preset)
    }.also(::updatePresetAvailability)

    private fun updatePresetAvailability(presets: List<GenerationPreset>) {
        state.update { it.copy(hasSavedGenerationPresets = presets.isNotEmpty()) }
    }

    fun changeNewChatGeneration(settings: GenerationSettings, onSaved: () -> Unit) {
        if (state.value.newChatGeneration == settings) return
        work(newChatGenerationSaveError()) {
            withContext(Dispatchers.IO) { storage.saveNewChatGeneration(settings) }
            state.update { it.copy(newChatGeneration = settings) }
            onSaved()
        }
    }

    fun changeGenerationSettings(settings: GenerationSettings, retryFailedReply: Boolean = false, onSaved: () -> Unit) {
        val current = state.value
        val session = current.active ?: return
        if (session.backup.generationSettings == settings) return
        val recovery = current.generationReplyRecovery
        val retry = if (retryFailedReply) recovery ?: return else null
        work(generationSaveError()) {
            state.update { it.copy(pendingReplyRecovery = recovery, feedback = current.feedback.takeIf { recovery != null }) }
            val saved = withContext(Dispatchers.IO) { storage.save(session, session.backup.copy(generationSettings = settings)) }
            state.update { it.copy(active = saved, feedback = null, pendingReplyRecovery = null) }
            refresh()
            onSaved()
        }?.invokeOnCompletion { cause ->
            val pending = retry ?: return@invokeOnCompletion
            val updated = state.value
            val saved = updated.active?.takeIf { it.summary.id == pending.chatId }
            if (cause == null && updated.feedback == null && saved?.backup?.generationSettings == settings &&
                updated.connection?.id == pending.failedModel
            ) {
                send(pending.action, pending.round, resumingRound = pending.resumingRound)
            }
        }
    }

    fun setPinned(pinned: Boolean, target: SessionSummary? = state.value.active?.summary): Job? {
        if (target == null || target.isPinned == pinned) return null
        return work(tr("Couldn’t change the pinned status.", "无法更改会话的置顶状态。")) {
            val summary = withContext(Dispatchers.IO) { storage.setPinned(target, pinned) }
            state.update { current ->
                val active = current.active
                current.copy(
                    active = if (active?.summary?.id == summary.id) active.copy(summary = summary) else active,
                    sessions = current.sessions.map { if (it.id == summary.id) summary else it },
                    feedback = if (pinned) tr("Chat pinned.", "会话已置顶。") else tr("Chat unpinned.", "已取消置顶。"),
                )
            }
        }
    }

    fun setArchived(archived: Boolean, target: SessionSummary? = state.value.active?.summary): Job? {
        if (target == null || target.isArchived == archived) return null
        return moveArchivedChats(setOf(target.id), archived, closeActive = true)
    }

    fun archiveSelected(ids: Set<UUID>, archived: Boolean, onMoved: (Int) -> Unit): Job? =
        moveArchivedChats(ids, archived, onMoved = onMoved)

    fun undoArchiveMove(move: ChatArchiveMove<UUID>): Job? {
        if (state.value.archiveMove !== move) return null
        return moveArchivedChats(move.chatIds, !move.archived, undo = move)
    }

    fun dismissArchiveMove(move: ChatArchiveMove<UUID>) = state.update {
        if (it.archiveMove === move) it.copy(archiveMove = null) else it
    }

    private fun moveArchivedChats(
        requested: Set<UUID>,
        archived: Boolean,
        closeActive: Boolean = false,
        undo: ChatArchiveMove<UUID>? = null,
        onMoved: (Int) -> Unit = {},
    ): Job? {
        val selected = state.value.sessions.filter { it.id in requested && it.isArchived != archived }
        if (selected.isEmpty()) {
            undo?.let(::dismissArchiveMove)
            return null
        }
        val error = when {
            undo != null -> tr("Couldn’t undo the move.", "无法撤销移动。")
            closeActive -> tr("Couldn’t move this chat.", "无法移动此会话。")
            else -> archiveSelectedError()
        }
        return work(error) {
            if (closeActive && state.value.active?.summary?.id in requested && !drafts.flush()) return@work
            val updates = withContext(Dispatchers.IO) { storage.archiveSelected(selected, archived) }
            val moved = updates.associateBy { it.id }
            val expectedCount = if (undo == null) requested.size else selected.size
            val incomplete = updates.size < expectedCount
            state.update { current ->
                val active = current.active
                val movedActive = active?.let { moved[it.summary.id] }
                val closesActive = closeActive && movedActive != null
                current.copy(
                    sessions = current.sessions.map { moved[it.id] ?: it },
                    active = when {
                        closesActive -> null
                        movedActive != null -> active.copy(summary = movedActive)
                        else -> active
                    },
                    draft = if (closesActive) "" else current.draft,
                    draftImages = if (closesActive) emptyList() else current.draftImages,
                    archiveMove = if (undo == null && moved.isNotEmpty()) ChatArchiveMove(moved.keys, archived) else null,
                    feedback = error.takeIf { incomplete },
                    fileNotice = if (!incomplete && undo != null) tr("Chat move undone.", "已撤销会话移动。") else current.fileNotice,
                )
            }
            if (incomplete) refresh()
            onMoved(updates.size)
        }
    }

    fun deleteArchivedChat(id: UUID) {
        val session = state.value.active ?: return
        if (session.summary.id != id || !session.summary.isArchived) return
        work(tr("Couldn’t delete this chat.", "无法删除此会话。")) {
            val (cleaned, deletedSources) = withContext(NonCancellable + Dispatchers.IO) {
                val cleaned = drafts.discard(id) { storage.deleteArchived(id) }
                cleaned to storage.deletedStorySources()
            }
            state.update { current ->
                current.copy(
                    sessions = current.sessions.filterNot { it.id == id },
                    deletedStorySources = deletedSources,
                    draftChats = current.draftChats - id,
                    unfinishedReplyRounds = current.unfinishedReplyRounds - id,
                    active = null,
                    draft = "",
                    draftImages = emptyList(),
                    feedback = if (cleaned) tr("Chat deleted.", "会话已删除。") else tr(
                        "Chat removed. Local file cleanup will retry on the next launch.",
                        "会话已移出列表。下次启动时会继续清理本机文件。",
                    ),
                )
            }
        }
    }

    fun configure() = openConfiguration(null)

    fun configureForChat() {
        val id = state.value.active?.summary?.id ?: return
        openConfiguration(id)
    }

    fun changeModelForReply() = recoverModelConnection(offerSavedModels = true)

    fun repairChatConnection() = recoverModelConnection(offerSavedModels = false)

    private fun recoverModelConnection(offerSavedModels: Boolean) {
        val current = state.value
        val chat = current.active ?: return
        if (!current.canModifyChats) return
        val pending = current.recoverableModelReply?.takeIf {
            it.action.previewAction in chatPreviewActions(chat.backup.turns, current.draft, current.draftImages)
        }
        if (offerSavedModels && pending != null && current.profiles.entries.any { it.id != pending.failedModel }) {
            state.update { it.copy(modelRecovery = pending) }
        } else {
            openConfiguration(chat.summary.id, pending)
        }
    }

    private fun openConfiguration(chatId: UUID?, pending: PendingReply? = null) = state.update { current ->
        current.copy(
            configuring = true, configurationChatId = chatId, pending = pending, modelRecovery = null, feedback = null,
            canRepairConnection = false, replyRetryAction = null, connectionNotice = null,
            connectionTest = ConnectionTest.ModelUnavailable.takeIf {
                pending?.failureMessage == modelUnavailableError() && pending.failedModel == current.connection?.id
            },
        )
    }

    fun cancelConfiguration() {
        if (state.value.busy) return
        resetConnectionTest()
        state.update {
            it.copy(
                configuring = false, configurationChatId = null, pending = null,
                feedback = it.pending?.failureMessage, canRepairConnection = it.pending?.failureMessage != null,
                replyRetryAction = it.pending?.retryAction,
            )
        }
    }
    fun draft(value: String) {
        val current = state.value
        val session = current.active ?: return
        if (current.busy || current.committingMessage || value.length > MAX_CHAT_DRAFT_LENGTH) return
        val draft = ChatDraft(session.lastUserIndex, value, images = current.draftImages)
        drafts.update(session.summary.id, draft)
        state.update { it.withDraft(session.summary.id, draft) }
    }

    private suspend fun loadQuickPhrases() {
        val phrases = withContext(Dispatchers.IO) { storage.savedQuickPhrases.load() }
        state.update { it.copy(savedQuickPhrases = phrases) }
    }

    fun saveQuickPhrase(phrase: QuickPhrase, replacing: QuickPhrase?, onSaved: () -> Unit) =
        work(quickPhrasesError()) {
            val phrases = withContext(Dispatchers.IO) { storage.savedQuickPhrases.save(phrase, replacing) }
            state.update { it.copy(savedQuickPhrases = phrases) }
            onSaved()
        }

    fun removeQuickPhrase(phrase: QuickPhrase, onRemoved: () -> Unit) = work(quickPhrasesError()) {
        val phrases = withContext(Dispatchers.IO) { storage.savedQuickPhrases.remove(phrase) }
        state.update { it.copy(savedQuickPhrases = phrases) }
        onRemoved()
    }

    fun attachDraftImages(id: UUID, files: List<Path>): Job? = addDraftImages(
        id, files.size, tr("Choose a readable PNG or JPEG up to 20 MB.", "请选择不超过 20 MB 的 PNG 或 JPEG 图片。"),
    ) { files.map(::readChatImage) }

    suspend fun loadChatImage(file: Path): ChatImage = withContext(Dispatchers.IO) { readChatImage(file) }

    fun pasteDraftImage(id: UUID) = pasteDraftImage(id) {
        Toolkit.getDefaultToolkit().systemClipboard.getContents(null)
    }

    fun pasteDraftImageFromKeyboard(id: UUID): Boolean {
        val clipboard = runCatching { Toolkit.getDefaultToolkit().systemClipboard.getContents(null) }.getOrNull()
            ?: return false
        if (!clipboard.hasKeyboardPasteImage()) return false
        pasteDraftImage(id) { clipboard }
        return true
    }

    private fun pasteDraftImage(id: UUID, readClipboard: () -> Transferable?) = addDraftImages(
        id, 1, tr("Copy a readable image or a PNG or JPEG file, then try again.", "请复制可读取的图片或 PNG、JPEG 文件，再重试。"),
    ) { listOf(encodeClipboardChatImage(readClipboard())) }

    internal fun addDraftImages(
        id: UUID, count: Int, error: String, read: suspend () -> List<ChatImage>,
    ): Job? {
        val current = state.value
        val chat = current.active ?: return null
        if (preparingToClose || count == 0 || chat.summary.id != id || !current.canModifyChats || current.pendingDraftImages != null) return null
        if (current.draftImages.size + count > MAX_MESSAGE_IMAGES) {
            feedback(messageImageLimitError())
            return null
        }
        val draft = ChatDraft(chat.lastUserIndex, current.draft, images = current.draftImages)
        state.update { it.copy(pendingDraftImages = PendingDraftImages(id, draft)) }
        return scope.launch {
            try {
                val images = withContext(Dispatchers.IO) { read() }
                // Opening a chat reads its current draft before publishing the new active session.
                state.first { it.canSwitchChats }
                val snapshot = state.value
                if (snapshot.sessions.none { it.id == id }) return@launch
                val pending = requireNotNull(snapshot.pendingDraftImages)
                val updated = pending.draft.copy(images = pending.draft.images + images)
                drafts.update(id, updated)
                state.update { it.withDraft(id, updated) }
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                if (state.value.active?.summary?.id == id) feedback(error)
                else state.update { it.copy(fileNotice = error) }
            } finally {
                state.update { it.copy(pendingDraftImages = null) }
            }
        }.also { draftImageJob = it }
    }

    fun removeDraftImage(id: UUID, index: Int) {
        val current = state.value
        if (!current.canModifyChats || index !in current.draftImages.indices) return
        setDraftImages(id, current.draftImages.filterIndexed { position, _ -> position != index })
    }

    private fun setDraftImages(id: UUID, images: List<ChatImage>) {
        val current = state.value
        val chat = current.active?.takeIf { it.summary.id == id } ?: return
        if (images.size > MAX_MESSAGE_IMAGES) {
            feedback(messageImageLimitError())
            return
        }
        val draft = ChatDraft(chat.lastUserIndex, current.draft, images = images)
        drafts.update(id, draft)
        state.update { it.withDraft(id, draft) }
    }

    fun rememberReadingPosition(id: UUID, position: ChatReadingPosition?) {
        val current = state.value
        val session = current.active?.takeIf { it.summary.id == id } ?: return
        if (current.busy || session.readingPosition == position) return
        state.update {
            val revised = session.copy(readingPosition = position)
            it.copy(active = revised, replyChat = if (it.replyingHere) revised else it.replyChat)
        }
        writeReadingPosition(id, position)
    }

    private fun writeReadingPosition(id: UUID, position: ChatReadingPosition?) {
        val previous = readingPositionWrite
        readingPositionWrite = scope.launch {
            previous?.join()
            withContext(Dispatchers.IO) { runCatching { storage.writeReadingPosition(id, position) } }
        }
    }

    suspend fun prepareToClose(): Boolean {
        if (preparingToClose) return false
        preparingToClose = true
        return try {
            val running = request?.takeUnless(Job::isCompleted)
            if (running != null) {
                if (state.value.partial != null) running.cancel(ReplyStopped())
                running.join()
                if (replySaveFailed) return false
            }
            backupJob?.join()
            draftImageJob?.join()
            flushLocalChanges()
        } finally {
            preparingToClose = false
        }
    }

    suspend fun flushLocalChanges(): Boolean {
        readingPositionWrite?.join()
        return drafts.flush()
    }

    fun testConnection(address: String, modelId: String, key: String, streamReplies: Boolean = true) {
        val current = state.value
        if (!current.configuring || current.busy || current.connectionTest == ConnectionTest.Checking) return
        val profile = ModelConnection.parse(address, modelId, key, current.profiles.forAddress(address), streamReplies = streamReplies)
        state.update {
            it.copy(
                connectionTest = if (profile == null) ConnectionTest.Invalid else ConnectionTest.Checking,
                connectionNotice = null,
                feedback = null,
            )
        }
        if (profile == null) return
        testingConnection = scope.launch {
            val result = model.testConnection(profile)
            state.update {
                coroutineContext.ensureActive()
                it.copy(connectionTest = result)
            }
        }
    }

    fun stopConnectionTest() {
        if (state.value.connectionTest == ConnectionTest.Checking) resetConnectionTest(ConnectionTest.Stopped)
    }

    fun resetConnectionTest() = resetConnectionTest(null)

    private fun resetConnectionTest(result: ConnectionTest?) {
        testingConnection?.cancel()
        testingConnection = null
        state.update { it.copy(connectionTest = result, connectionNotice = null) }
    }

    suspend fun listModels(address: String, apiKey: String): ModelCatalog {
        val endpoint = ModelEndpoint.parse(address, apiKey, state.value.profiles.forAddress(address))
            ?: return ModelCatalog.Failure.Invalid
        return model.listModels(endpoint)
    }

    fun saveConnection(
        address: String, modelId: String, key: String, streamReplies: Boolean = true, resumeAfterSave: Boolean = true,
    ) {
        val current = state.value
        if (current.connectionTest == ConnectionTest.Checking) return
        val session = current.configurationChatId?.let { id -> current.active?.takeIf { it.summary.id == id } ?: return }
        resetConnectionTest()
        val saved = current.profiles.forAddress(address)
        val profile = ModelConnection.parse(address, modelId, key, saved, streamReplies = streamReplies)
        if (profile == null) {
            feedback(tr("Check the server address, model ID and authentication.", "请检查服务地址、模型 ID 和认证设置。"))
            return
        }
        val next = current.pending.takeIf { resumeAfterSave }
        work(tr("Couldn’t save the model connection securely.", "无法安全保存模型连接。")) {
            val profiles = withContext(Dispatchers.IO) { connections.save(profile, makeDefault = session == null) }
            state.update { it.copy(profiles = profiles) }
            if (session != null) {
                val override = profile.storageKey.takeUnless { session.modelOverride == null && profiles.active?.id == profile.id }
                try {
                    applyChatModel(session, override)
                } catch (failure: Exception) {
                    if (failure is CancellationException) throw failure
                    feedback(chatModelSaveError())
                    return@work
                }
            }
            state.update { it.copy(configuring = false, configurationChatId = null, pending = null) }
        }?.invokeOnCompletion { cause ->
            val updated = state.value
            if (cause == null && next != null && !updated.configuring && updated.active?.summary?.id == next.chatId) {
                send(next.action, next.round, resumingRound = next.resumingRound)
            }
        }
    }

    fun saveCatalogModels(address: String, apiKey: String, modelIds: List<String>, streamReplies: Boolean) {
        val current = state.value
        if (!current.configuring || current.configurationChatId != null || current.pending != null ||
            current.connectionTest == ConnectionTest.Checking || modelIds.isEmpty()
        ) return
        work(catalogModelSaveError()) {
            val profiles = withContext(Dispatchers.IO) {
                connections.addCatalogModels(address, apiKey, modelIds, streamReplies)
            }
            resetConnectionTest()
            state.update {
                it.copy(profiles = profiles, configuring = false, feedback = tr("Selected models saved.", "已保存所选模型。"))
            }
        }
    }

    fun selectDefaultModel(id: ConnectionId) {
        val profiles = state.value.profiles
        if (profiles.active?.id == id || profiles.find(id) == null) return
        work(tr("Couldn’t switch the default model.", "无法切换默认模型。")) {
            val updated = withContext(Dispatchers.IO) { connections.selectDefault(id) }
            state.update { it.copy(profiles = updated) }
        }
    }

    fun selectChatModel(id: ConnectionId?) {
        val current = state.value
        val session = current.active ?: return
        val modelOverride = if (id == null) null else current.profiles.find(id)?.storageKey ?: return
        if (session.modelOverride == modelOverride) return
        work(chatModelSaveError()) { applyChatModel(session, modelOverride) }
    }

    fun cancelModelRecovery() {
        if (state.value.busy) return
        state.update {
            it.copy(
                modelRecovery = null, feedback = it.modelRecovery?.failureMessage,
                canRepairConnection = it.modelRecovery?.canRepairConnectionOnCancel
                    ?: (it.modelRecovery?.failureMessage?.let { message -> message != rateLimitError() } == true),
                replyRetryAction = it.modelRecovery?.retryAction,
            )
        }
    }

    fun sendWithModel(id: ConnectionId) {
        val current = state.value
        val pending = current.modelRecovery ?: return
        val session = current.active?.takeIf { it.summary.id == pending.chatId } ?: return
        val model = current.profiles.find(id)?.takeUnless { it.id == pending.failedModel } ?: return
        work(chatModelSaveError()) {
            applyChatModel(session, model.storageKey)
            state.update { it.copy(modelRecovery = null) }
        }?.invokeOnCompletion { cause ->
            val updated = state.value
            if (cause == null && updated.modelRecovery == null &&
                updated.active?.summary?.id == pending.chatId && updated.connection?.id == id
            ) {
                send(pending.action, pending.round, resumingRound = pending.resumingRound)
            }
        }
    }

    private suspend fun applyChatModel(session: DesktopSession, modelOverride: String?) {
        if (session.modelOverride == modelOverride) return
        withContext(Dispatchers.IO) { storage.writeModelOverride(session.summary.id, modelOverride) }
        state.update { it.copy(active = session.copy(modelOverride = modelOverride)) }
    }

    fun removeConnection(id: ConnectionId) {
        val current = state.value
        if (!current.configuring || current.busy || current.connectionTest == ConnectionTest.Checking ||
            current.profiles.find(id) == null
        ) return
        resetConnectionTest()
        work(tr("Couldn’t remove the saved model.", "无法移除已保存的模型。")) {
            val profiles = withContext(Dispatchers.IO) { connections.remove(id) }
            state.update { it.copy(profiles = profiles, connectionNotice = tr("Saved model removed.", "已移除保存的模型。")) }
        }
    }

    private fun DesktopSession.storedReplyCard(cardId: String): CharacterCard =
        CharacterCards.read(backup.replyCharacterCards.getValue(cardId))

    fun worldBookTrial(snapshot: DesktopState, line: String?, edit: WorldBookTrialEdit?): WorldBookTrial {
        val chat = requireNotNull(snapshot.active)
        val book = edit as? WorldBookTrialEdit.Book
        val primary = if (book != null) book.primary(chat.backup.worldInfo, tr("World info", "世界书")) else chat.backup.worldInfo
        val books = book?.attachments(chat.backup.additionalWorldBooks) ?: chat.backup.additionalWorldBooks
        val card = if (edit is WorldBookTrialEdit.Embedded) {
            val original = requireNotNull(chat.backup.originalCard)
            CharacterCards.read(CharacterCards.applyLoreEdit(original, edit.edit))
        } else chat.card
        val prompt = chat.prompt(primary, books, card)
        val history = chat.backup.turns
        val speaker = snapshot.replySnapshotFor(ChatPreviewAction.Send, line ?: snapshot.draft)?.card
        return if (line != null) prompt.worldBookTrial(history, line, speaker) else {
            require(snapshot.hasDraft && !snapshot.needsSpeakerChoice(ChatPreviewAction.Send))
            prompt.worldBookDraftTrial(history, snapshot.draft, snapshot.draftImages, speaker)
        }
    }

    fun requestPreview(
        snapshot: DesktopState,
        action: ChatPreviewAction,
        firstSpeaker: ReplyRoundSpeaker? = null,
    ): ChatRequestPreview {
        require(firstSpeaker != null || !snapshot.needsSpeakerChoice(action))
        val session = requireNotNull(snapshot.active)
        val turns = session.backup.turns
        val speaker = firstSpeaker?.card ?: if (action.generation == ChatGeneration.Normal) snapshot.replySnapshotFor(action)?.card
        else turns.lastOrNull()?.replyCharacterId?.let { session.storedReplyCard(it) }
        return session.prompt().preview(turns, snapshot.draft, speaker, action, snapshot.connection, snapshot.draftImages)
    }

    fun replyRound(chatId: UUID, orderedKeys: List<String>, keepDraft: Boolean = false) {
        val before = state.value
        val chat = before.active?.takeIf { it.summary.id == chatId } ?: return
        val request = replyRoundRequest(
            replyRoundOptions(chat.card, chat.savedReplyCharacters), orderedKeys, chat.backup.turns, before.hasDraft, keepDraft,
        ) ?: return
        sendReplyRound(request)
    }

    fun sendReplyRound(request: ReplyRoundRequest, reviewed: RequestPreviewSource<DesktopSession>? = null): Boolean {
        val action = ReplyAction.entries.firstOrNull { it.previewAction == request.action } ?: return false
        return send(action, request.speakers, reviewed = reviewed)
    }

    fun resumeReplyRound(chatId: UUID) {
        val before = state.value
        val chat = before.active?.takeIf { it.summary.id == chatId } ?: return
        val pending = pendingRoundResume(chat, before.unfinishedReplyRounds[chatId]) ?: return
        send(pending.action, pending.round, resumingRound = pending.resumingRound)
    }

    fun switchModelForReplyRound(chatId: UUID) {
        val current = state.value
        val chat = current.active?.takeIf { it.summary.id == chatId } ?: return
        if (!current.canModifyChats || current.modelRecovery != null || current.configuring) return
        val pending = pendingRoundResume(chat, current.unfinishedReplyRounds[chatId]) ?: return
        val currentModel = current.connection?.id
        if (current.profiles.entries.none { it.id != currentModel }) return
        state.update {
            it.copy(modelRecovery = pending.copy(
                failedModel = currentModel,
                failureMessage = current.feedback,
                retryAction = current.replyRetryAction,
                canRepairConnectionOnCancel = current.canRepairConnection,
            ))
        }
    }

    fun adjustReplyRound(chatId: UUID, round: UnfinishedReplyRound, keys: List<String>): Job? {
        val current = state.value
        val chat = current.active?.takeIf { it.summary.id == chatId } ?: return null
        if (current.unfinishedReplyRounds[chatId] !== round || current.pending != null || current.modelRecovery != null) {
            return null
        }
        val turns = chat.backup.turns
        val adjusted = round.withRemainingOrder(
            turns.size, turns.lastOrNull(), replyRoundOptions(chat.card, chat.savedReplyCharacters), keys,
        ) ?: return null
        return work(adjustReplyRoundError()) {
            withContext(Dispatchers.IO) { storage.writeUnfinishedRound(chatId, adjusted.encode()) }
            state.update {
                it.copy(
                    unfinishedReplyRounds = it.unfinishedReplyRounds + (chatId to adjusted),
                    backgroundReplyFeedback = it.backgroundReplyFeedback - chatId,
                    pendingReplyRecovery = null,
                )
            }
        }
    }

    fun endReplyRound(chatId: UUID, round: UnfinishedReplyRound): Job? {
        val current = state.value
        if (current.active?.summary?.id != chatId || current.unfinishedReplyRounds[chatId] !== round ||
            current.pending != null || current.modelRecovery != null
        ) return null
        return work(tr("Couldn’t end this round.", "无法结束本轮发言。")) {
            withContext(Dispatchers.IO) { storage.writeUnfinishedRound(chatId, null) }
            state.update {
                it.copy(
                    unfinishedReplyRounds = it.unfinishedReplyRounds - chatId,
                    backgroundReplyFeedback = it.backgroundReplyFeedback - chatId,
                    pendingReplyRecovery = null,
                    fileNotice = tr("Round ended.", "本轮发言已结束。"),
                )
            }
        }
    }

    private fun pendingRoundResume(chat: DesktopSession, unfinished: UnfinishedReplyRound?): PendingReply? {
        val turns = chat.backup.turns
        val speakers = unfinished?.remainingSpeakers(
            turns.size, turns.lastOrNull(), replyRoundOptions(chat.card, chat.savedReplyCharacters),
        ) ?: return null
        val action = if (ChatPreviewAction.Next in chatPreviewActions(turns, "")) ReplyAction.Next else ReplyAction.Retry
        return PendingReply(chat.summary.id, action, speakers, resumingRound = true)
    }

    fun saveReplyRoundOrder(chatId: UUID, keys: List<String>, onSaved: () -> Unit) =
        work(replyRoundOrderError()) {
            val chat = state.value.active?.takeIf { it.summary.id == chatId } ?: return@work
            require(keys.isEmpty() || chooseReplyRound(replyRoundOptions(chat.card, chat.savedReplyCharacters), keys) != null)
            val revised = rememberRoundOrder(chat, keys)
            state.update { it.copy(active = revised) }
            refresh()
            onSaved()
        }

    fun send(action: ReplyAction = ReplyAction.Send) {
        send(action, null)
    }

    fun sendPreviewedRequest(action: ChatPreviewAction, source: RequestPreviewSource<DesktopSession>): Boolean {
        val requested = ReplyAction.entries.firstOrNull { it.previewAction == action } ?: return false
        return send(requested, null, reviewed = source)
    }

    fun retryFailedReply() {
        send(state.value.replyRetryAction ?: return)
    }

    private suspend fun rememberRoundOrder(chat: DesktopSession, keys: List<String>): DesktopSession =
        if (chat.backup.replyRoundOrder == keys) chat else withContext(Dispatchers.IO) {
            storage.save(chat, chat.backup.copy(replyRoundOrder = keys))
        }

    private fun send(
        action: ReplyAction,
        round: List<ReplyRoundSpeaker>?,
        resumingRound: Boolean = false,
        reviewed: RequestPreviewSource<DesktopSession>? = null,
    ): Boolean {
        val before = state.value
        var session = before.active ?: return false
        if (preparingToClose || !before.canModifyChats || before.modelRecovery != null) return false
        if (reviewed != null && (before.configuring || before.requestPreviewSource != reviewed)) return false
        val turns = session.backup.turns
        val message = before.draft.trim()
        val addWithoutReply = action == ReplyAction.AddWithoutReply
        val commitsDraft = action == ReplyAction.Send || addWithoutReply
        if (commitsDraft && !before.hasDraft) return false
        if (!commitsDraft && action.previewAction !in chatPreviewActions(turns, "")) return false
        if (round == null && action.previewAction?.let(before::needsSpeakerChoice) == true) {
            feedback(ambiguousSpeakerMention())
            return false
        }
        val replacesReply = action == ReplyAction.Regenerate || action == ReplyAction.Continue
        val previousText = if (action == ReplyAction.Continue) turns.last().content else null
        val connection = before.connection
        val orderedKeys = round?.takeUnless { resumingRound }?.map(ReplyRoundSpeaker::key)
        if (connection == null && !addWithoutReply) {
            val pending = PendingReply(session.summary.id, action, round, resumingRound)
            when {
                before.modelOverride != null && before.profiles.entries.isNotEmpty() -> state.update {
                    it.copy(modelRecovery = pending, feedback = null, canRepairConnection = false, replyRetryAction = null)
                }
                before.modelOverride != null || round != null -> openConfiguration(session.summary.id, pending)
                else -> openConfiguration(null, pending)
            }
            return true
        }

        val nextSnapshot = action.previewAction?.takeIf {
            round == null && it.generation == ChatGeneration.Normal
        }?.let(before::replySnapshotFor)
        val consumesTemporarySpeaker = nextSnapshot != null && before.temporaryReplySnapshot != null
        val lastReply = turns.lastOrNull().takeIf { replacesReply }
        val storedCharacterId = lastReply?.replyCharacterId
        val speakerName = if (action == ReplyAction.Continue || storedCharacterId != null) lastReply?.speakerName
        else nextSnapshot?.card?.chatName?.let(::cleanConversationTitle)
        val replyChatId = session.summary.id
        val previousRound = before.unfinishedReplyRounds[replyChatId]
        val continuedRound = previousRound?.takeIf {
            action == ReplyAction.Continue && it.matches(turns.size, turns.lastOrNull())
        }
        val firstReplyIndex = turns.size + if (commitsDraft) 1 else 0
        state.update {
            it.copy(
                unfinishedReplyRounds = it.unfinishedReplyRounds - replyChatId,
                busy = addWithoutReply, partial = if (addWithoutReply) null else "",
                committingMessage = commitsDraft, replyingSpeaker = round?.first()?.displayName ?: speakerName,
                replyChat = session.takeUnless { addWithoutReply },
                feedback = null, canRepairConnection = false, replyRetryAction = null, pendingReplyRecovery = null,
            )
        }
        replySaveFailed = false
        request = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            var supersededRound = previousRound == null || continuedRound != null || resumingRound
            var recordedRound = false
            var interrupted = false
            var leavingCheckpointForRecovery = false
            val result = StringBuilder()
            var replyFeedback: DesktopReplyFeedback? = null
            var replyRecoveryAllowed = false
            fun setReplyFeedback(message: String, canRepairConnection: Boolean = false, retry: ReplyAction? = null) {
                replyFeedback = DesktopReplyFeedback(message, canRepairConnection, retry)
            }
            var savedReply = false
            var replySnapshot = nextSnapshot
            var replyName = speakerName
            var loreActivations = emptyList<LoreReplyActivation>()
            fun replyFragment(fragment: String) = DesktopReplyFragment(
                previousText?.let { extendReply(it, fragment) } ?: fragment,
                replacesReply, if (replacesReply) speakerName else replyName, replySnapshot, loreActivations,
            )
            suspend fun discardCheckpoint() = withContext(NonCancellable + Dispatchers.IO) {
                runCatching { storage.discardReplyCheckpoint(session.summary.id) }
            }
            suspend fun saveReply(
                usage: ReplyUsageRecord? = null,
                unfinished: Boolean = false,
            ) = withContext(NonCancellable) {
                val backup = replyFragment(result.toString()).applyTo(session.backup)
                session = withContext(Dispatchers.IO) {
                    val saved = storage.saveReply(session, backup, unfinished)
                    if (usage == null) saved else storage.recordReplyUsage(saved, usage)
                }
                discardCheckpoint()
                savedReply = true
            }
            suspend fun savePartialReply(message: String, canRepairConnection: Boolean = false) {
                try {
                    saveReply(unfinished = true)
                    setReplyFeedback(message, canRepairConnection)
                } catch (_: ModelError) {
                    replySaveFailed = true
                    discardCheckpoint()
                    setReplyFeedback(replySizeError())
                } catch (_: Exception) {
                    replySaveFailed = true
                    setReplyFeedback(tr("Couldn’t save the conversation.", "无法保存会话。"))
                }
            }
            try {
                if (!supersededRound) withContext(NonCancellable + Dispatchers.IO) {
                    storage.writeUnfinishedRound(replyChatId, null)
                    supersededRound = true
                }
                val originalSnapshot = if (round?.any { it.snapshot == null } == true) {
                    withContext(Dispatchers.Default) {
                        val snapshot = ReplyCharacterCard.from(requireNotNull(session.backup.originalCard))
                        val otherCards = session.backup.replyCharacterCards.filterKeys { it != snapshot.id }
                        check(otherCards.values.sumOf { it.size.toLong() } + snapshot.metadata.size <= MAX_REPLY_CHARACTER_BYTES)
                        snapshot
                    }
                } else null
                if (commitsDraft) {
                    session = withContext(Dispatchers.IO + NonCancellable) {
                        // Remove any deletion fallback before a committed send advances the position.
                        drafts.commit(session.summary.id, ChatDraft(session.lastUserIndex, before.draft, images = before.draftImages))
                        storage.save(session, session.backup.copy(
                            turns = turns + ChatTurn("user", message, images = before.draftImages),
                            replyRoundOrder = orderedKeys ?: session.backup.replyRoundOrder,
                        ))
                    }
                    drafts.update(session.summary.id, ChatDraft(-1, ""))
                    state.update { it.withReplyChat(session).copy(committingMessage = false).withDraft(session.summary.id, null) }
                } else if (orderedKeys != null) {
                    session = rememberRoundOrder(session, orderedKeys)
                }
                if (addWithoutReply) return@launch

                if (round != null) withContext(NonCancellable + Dispatchers.IO) {
                    val messages = session.backup.turns
                    storage.writeUnfinishedRound(replyChatId, UnfinishedReplyRound.encodeRunning(
                        round, originalSnapshot, messages.size, messages.last(),
                    ))
                    recordedRound = true
                }
                val storedCard = withContext(Dispatchers.Default) { storedCharacterId?.let { session.storedReplyCard(it) } }
                for ((index, participant) in (round ?: listOf(null)).withIndex()) {
                    coroutineContext.ensureActive()
                    if (participant != null) {
                        result.clear()
                        savedReply = false
                        replySnapshot = participant.snapshot ?: originalSnapshot
                        replyName = participant.name
                        state.update {
                            it.withReplyChat(session).copy(partial = "", thinking = false, replyingSpeaker = participant.displayName)
                        }
                    }
                    val prepared = withContext(Dispatchers.Default) {
                        session.prompt().prepareRequest(
                            session.backup.turns, action.generation, replyAs = participant?.card ?: storedCard ?: nextSnapshot?.card,
                        )
                    }
                    loreActivations = prepared.loreActivations
                    val id = session.summary.id
                    val archiveHash = lazy { storage.replyArchiveHash(id) }
                    var hitOutputLimit = false
                    var reportedUsage: TokenUsage? = null
                    withReplyPreview(response = result, show = { fragment ->
                        state.update { it.copy(partial = fragment) }
                    }, persist = { fragment ->
                        val checkpoint = replyFragment(fragment)
                        withContext(Dispatchers.IO) { storage.saveReplyCheckpoint(id, archiveHash.value, checkpoint) }
                    }) { append ->
                        model.replyUpdates(
                            requireNotNull(connection), prepared.messages, session.backup.generationSettings,
                            remainingReplyChars = ChatBackups.MAX_TURN_CHARS - previousText.orEmpty().length,
                        ).collect { update ->
                            when (update) {
                                ReplyUpdate.Thinking -> state.update { it.copy(thinking = true) }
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
                        setReplyFeedback(outputLimitedReplySaved(roundStopped = round != null && index < round.lastIndex))
                        break
                    }
                }
            } catch (cancelled: CancellationException) {
                leavingCheckpointForRecovery = cancelled !is ReplyStopped
                if (cancelled is ReplyStopped && (round != null || !savedReply)) {
                    interrupted = true
                    if (savedReply || result.isBlank()) {
                        setReplyFeedback(tr("Reply stopped.", "已停止生成。"))
                    } else {
                        savePartialReply(stoppedReplySaved())
                    }
                }
                throw cancelled
            } catch (problem: ModelError) {
                interrupted = true
                if (problem.canSavePartialReply && !savedReply && result.isNotBlank()) {
                    val notice = when (problem.reason) {
                        "context_length" -> contextLengthError()
                        "reply_text_limit" -> localReplyLimitSaved()
                        "quota" -> quotaError(replySaved = true)
                        "rate" -> rateLimitError(replySaved = true)
                        else -> interruptedReplySaved()
                    }
                    val canChangeModel = problem.reason != "context_length" && problem.reason != "reply_text_limit"
                    savePartialReply(notice, canRepairConnection = canChangeModel)
                    replyRecoveryAllowed = savedReply && (canChangeModel || notice.isGenerationReplyError())
                    return@launch
                }
                val discarded = discardCheckpoint().isSuccess
                val message = when (problem.reason) {
                    "auth" -> tr("Check the API key and model access.", "请检查 API Key 和模型权限。")
                    "quota" -> quotaError()
                    "rate" -> rateLimitError()
                    "request_size" -> requestSizeError()
                    "context_length" -> contextLengthError()
                    "reply_size" -> replySizeError()
                    "generation_settings" -> generationRejectedError()
                    "output_limit" -> outputLimitError()
                    "image_input" -> imageInputError()
                    "gemini_blocked" -> tr("Gemini blocked this reply. Edit the message and try again.", "Gemini 拒绝生成这条回复。请修改消息再试。")
                    "endpoint" -> tr("Check the service address and model ID.", "请检查服务地址和模型 ID。")
                    "model_unavailable" -> modelUnavailableError()
                    "network" -> tr("Couldn’t reach the model service.", "无法连接模型服务。")
                    "stream_unsupported" -> streamUnsupportedError()
                    else -> tr("The reply didn’t finish. You can retry.", "回复未完成，可以重试。")
                }
                val canRepairConnection = when (problem.reason) {
                    "auth", "endpoint", "model_unavailable", "network", "image_input", "quota", "stream_unsupported" -> true
                    else -> false
                }
                replyRecoveryAllowed = discarded &&
                    (message.isGenerationReplyError() || canRepairConnection || problem.reason == "rate")
                setReplyFeedback(
                    message,
                    canRepairConnection = canRepairConnection,
                    retry = action.takeIf { discarded && round == null && !savedReply && problem.canRetryWithoutChanges },
                )
            } catch (_: ChatImageCapacityExceeded) {
                replySaveFailed = true
                setReplyFeedback(tr("This chat has reached its image storage limit. Remove an older image or start a new chat.", "此会话的图片已达存储上限。可删除一条旧图片消息，或新开会话。"))
            } catch (_: Exception) {
                replySaveFailed = true
                setReplyFeedback(tr("Couldn’t save the conversation.", "无法保存会话。"))
            } finally {
                withContext(NonCancellable) {
                    val loaded = withContext(Dispatchers.IO) { runCatching { storage.open(replyChatId) } }
                    val persisted = loaded.getOrDefault(session)
                    val roundToPause = round?.takeIf { !leavingCheckpointForRecovery && (recordedRound || interrupted) }
                    val unfinished = when {
                        !supersededRound -> previousRound
                        loaded.isFailure -> null
                        roundToPause != null -> UnfinishedReplyRound.fromSavedHistory(
                            roundToPause, firstReplyIndex, persisted.backup.turns.size, persisted.backup.turns.lastOrNull(),
                        )
                        resumingRound && !recordedRound -> previousRound
                        else -> continuedRound?.afterContinuing(persisted.backup.turns.size, persisted.backup.turns.lastOrNull())
                    }
                    if (loaded.isSuccess && supersededRound && (roundToPause != null || continuedRound != null)) {
                        val written = withContext(Dispatchers.IO) {
                            runCatching { storage.writeUnfinishedRound(replyChatId, unfinished?.encode()) }
                        }
                        if (written.isFailure) {
                            replySaveFailed = true
                            setReplyFeedback(tr("Couldn’t save the conversation.", "无法保存会话。"))
                        }
                    }
                    val sent = commitsDraft && persisted.backup.turns.size > turns.size
                    val replyChat = state.value.replyChat
                    // The existing positions still refer to the same turns after a reply is appended.
                    if (replyChat != null) {
                        val position = replyChat.readingPosition
                        val count = persisted.backup.turns.size
                        if (position != null && position.messageCount == replyChat.backup.turns.size && position.messageCount < count) {
                            writeReadingPosition(replyChatId, position.copy(messageCount = count))
                        }
                    }
                    val failure = replyFeedback
                    val retry = failure?.retryAction?.let { if (sent && it == ReplyAction.Send) ReplyAction.Retry else it }
                    val pendingReplyRecovery = if (replyRecoveryAllowed && loaded.isSuccess && failure != null &&
                        (failure.canRepairConnection || failure.message.isGenerationReplyError() || failure.message == rateLimitError())
                    ) {
                        when {
                            savedReply -> PendingReply(replyChatId, ReplyAction.Continue, null, resumingRound = false)
                            round != null -> pendingRoundResume(persisted, unfinished)
                            else -> PendingReply(replyChatId, if (sent) ReplyAction.Retry else action, null, resumingRound = false)
                        }?.copy(failedModel = connection?.id, failureMessage = failure.message, retryAction = retry)
                    } else null
                    state.update { current ->
                        val showingReplyChat = current.active?.summary?.id == replyChatId
                        val result = failure?.copy(pendingReplyRecovery = pendingReplyRecovery, retryAction = retry)
                        val switchingChats = current.busy && !addWithoutReply
                        val backgroundFeedback = if ((!showingReplyChat || switchingChats) && result != null) {
                            current.backgroundReplyFeedback + (replyChatId to result)
                        } else current.backgroundReplyFeedback
                        val updated = current.withReplyChat(persisted).copy(
                            busy = current.busy && !addWithoutReply,
                            partial = null,
                            thinking = false,
                            committingMessage = false,
                            replyChat = null,
                            replyingSpeaker = null,
                            feedback = if (showingReplyChat && result != null) result.message else current.feedback,
                            replyRetryAction = if (showingReplyChat) result?.retryAction else current.replyRetryAction,
                            pendingReplyRecovery = if (showingReplyChat) result?.pendingReplyRecovery else current.pendingReplyRecovery,
                            canRepairConnection = if (showingReplyChat && result != null) {
                                result.canRepairConnection
                            } else current.canRepairConnection,
                            backgroundReplyFeedback = backgroundFeedback,
                            unfinishedReplyRounds = unfinished?.let { current.unfinishedReplyRounds + (replyChatId to it) }
                                ?: current.unfinishedReplyRounds,
                            nextReplyCharacter = current.nextReplyCharacter.takeUnless {
                                savedReply && consumesTemporarySpeaker && it?.chatId == replyChatId
                            },
                        )
                        if (sent && current.committingMessage) updated.withDraft(replyChatId, null) else updated
                    }
                    refresh()
                }
            }
        }
        return true
    }

    fun stop() { request?.cancel(ReplyStopped()) }

    fun switchReply(direction: Int) {
        val session = state.value.active ?: return
        val index = session.backup.turns.lastIndex
        val current = session.backup.turns.getOrNull(index) ?: return
        val alternatives = session.backup.alternatives[index] ?: return
        val next = alternatives.getOrNull(alternatives.indexOf(current.content) + direction) ?: return
        chooseReplyVersion(index, next)
    }

    fun chooseReplyVersion(index: Int, content: String, allowEarlier: Boolean = false, onSaved: () -> Unit = {}): Job? {
        val session = state.value.active ?: return null
        if (!allowEarlier && index != session.backup.turns.lastIndex) return null
        if (content !in session.backup.alternatives[index].orEmpty()) return null
        return work(replyVersionSwitchError()) {
            val backup = session.backup.withReplyVersion(index, content)
            val saved = withContext(Dispatchers.IO) { storage.save(session, backup) }
            state.update { it.copy(active = saved) }
            refresh()
            onSaved()
        }
    }

    fun deleteReplyVersion(index: Int, content: String, onSaved: () -> Unit = {}): Job? {
        val session = state.value.active ?: return null
        if (index !in session.backup.turns.indices) return null
        return work(replyVersionDeleteError()) {
            val backup = session.backup.withoutReplyVersion(index, content)
            val saved = withContext(Dispatchers.IO) { storage.save(session, backup) }
            state.update { it.copy(active = saved, feedback = tr("Reply version deleted.", "已删除回复版本。")) }
            refresh()
            onSaved()
        }
    }

    fun setMessageBookmark(index: Int, bookmarked: Boolean) {
        val session = state.value.active ?: return
        val turn = session.backup.turns.getOrNull(index) ?: return
        if (turn.bookmarked == bookmarked) return
        work(messageBookmarkError()) {
            val turns = session.backup.turns.toMutableList().apply { set(index, turn.copy(bookmarked = bookmarked)) }
            val saved = withContext(Dispatchers.IO) { storage.save(session, session.backup.copy(turns = turns)) }
            state.update { it.copy(active = saved) }
            refresh()
        }
    }

    fun saveMessageChapter(index: Int, chapter: ChatChapter?, onSaved: () -> Unit): Job? {
        val session = state.value.active ?: return null
        val turn = session.backup.turns.getOrNull(index) ?: return null
        return work(chapterSaveError()) {
            val turns = session.backup.turns.toMutableList().apply { set(index, turn.copy(chapter = chapter)) }
            val saved = withContext(Dispatchers.IO) { storage.save(session, session.backup.copy(turns = turns)) }
            state.update { it.copy(active = saved) }
            refresh()
            onSaved()
        }
    }

    fun setMessageExcluded(index: Int, excluded: Boolean): Job? {
        val chatId = state.value.active?.summary?.id ?: return null
        return setMessagesExcluded(chatId, setOf(index), excluded)
    }

    fun setMessagesExcluded(chatId: UUID, indices: Set<Int>, excluded: Boolean, onSaved: () -> Unit = {}): Job? {
        val session = state.value.active?.takeIf { it.summary.id == chatId } ?: return null
        val turns = session.backup.turns
        if (indices.isEmpty() || indices.any { it !in turns.indices }) return null
        val changed = indices.filterTo(mutableSetOf()) { turns[it].excludedFromContext != excluded }
        if (changed.isEmpty()) return null

        return work(messageContextError()) {
            val adjusted = turns.mapIndexed { index, turn ->
                if (index in changed) turn.copy(excludedFromContext = excluded) else turn
            }
            val saved = withContext(Dispatchers.IO) { storage.save(session, session.backup.copy(turns = adjusted)) }
            state.update { it.copy(active = saved) }
            onSaved()
            refresh()
        }
    }

    fun deleteMessage(index: Int, onDeleted: () -> Unit = {}): Job? {
        val id = state.value.active?.summary?.id ?: return null
        return deleteMessages(id, setOf(index), onDeleted)
    }

    fun deleteMessages(chatId: UUID, indices: Set<Int>, onDeleted: () -> Unit = {}): Job? {
        val current = state.value
        val session = current.active?.takeIf { it.summary.id == chatId } ?: return null
        if (indices.isEmpty() || indices.any { it !in session.backup.turns.indices }) return null
        return work(deleteMessagesError()) {
            readingPositionWrite?.join()
            val backup = session.backup.withoutTurns(indices)
            val before = session.lastUserIndex
            val after = backup.turns.indexOfLast { it.role == "user" }
            val readingPosition = session.validReadingPosition?.let { position ->
                val index = position.messageKey.toInt()
                readingMessageAfterDeletion(index, position.messageCount, indices::contains)?.let { anchor ->
                    val key = anchor - indices.count { it < anchor }
                    val offset = if (anchor == index) position.scrollOffset else 0
                    ChatReadingPosition(key.toLong(), offset, backup.turns.size)
                }
            }
            val saved = withContext(NonCancellable + Dispatchers.IO) {
                if (after != before) {
                    drafts.commit(session.summary.id, ChatDraft(after, current.draft, beforeDeletion = before, images = current.draftImages))
                }
                val updated = storage.save(session, backup)
                if (readingPosition != session.readingPosition) {
                    runCatching { storage.writeReadingPosition(chatId, readingPosition) }
                }
                val originals = indices.flatMap { index ->
                    listOf(session.backup.turns[index].content) + session.backup.alternatives[index].orEmpty()
                }
                runCatching { storage.translations.remove(chatId.toString(), originals) }
                updated.copy(readingPosition = readingPosition)
            }
            val notice = if (indices.size == 1) tr("Message deleted.", "消息已删除。")
            else tr("Selected messages deleted.", "已删除所选消息。")
            state.update { it.copy(active = saved, feedback = notice) }
            onDeleted()
            refresh()
        }
    }

    fun selectReplyCharacter(chatId: UUID, path: Path, onSelected: () -> Unit) =
        selectReplyCharacter(chatId, onSelected) { storage.readCard(path) }

    fun selectReplyCharacter(chatId: UUID, character: LibraryCharacter<SessionSummary>, onSelected: () -> Unit) =
        selectReplyCharacter(chatId, onSelected) { readLibraryCardBytes(character) }

    fun selectSavedReplyCharacter(chatId: UUID, cardId: String, onSelected: () -> Unit = {}) =
        selectReplyCharacter(chatId, onSelected) { it.backup.replyCharacterCards.getValue(cardId) }

    private fun selectReplyCharacter(chatId: UUID, onSelected: () -> Unit, load: (DesktopSession) -> ByteArray) =
        work(replyCharacterError()) {
            val session = state.value.active?.takeIf { it.summary.id == chatId } ?: return@work
            val snapshot = withContext(Dispatchers.IO) { ReplyCharacterCard.from(load(session)) }
            val cards = session.backup.replyCharacterCards
            val existingSize = cards.values.sumOf { it.size.toLong() } - (cards[snapshot.id]?.size ?: 0)
            if (existingSize + snapshot.metadata.size > MAX_REPLY_CHARACTER_BYTES) {
                feedback(replyCharacterCapacityError())
                return@work
            }
            state.update { it.copy(nextReplyCharacter = NextReplyCharacter(chatId, snapshot)) }
            onSelected()
        }

    fun keepReplyCharacter() {
        val snapshot = state.value.temporaryReplySnapshot ?: return
        setPreferredReplyCharacter(snapshot)
    }

    fun saveReplyCharacterForChat() {
        val snapshot = state.value.nextReplySnapshot ?: return
        changeSavedReplyCharacters(tr("Speaker saved to this chat.", "已加入发言名单。")) {
            it.withSavedReplyCharacter(snapshot)
        }
    }

    fun saveHistoricalSpeakers(characters: List<LibraryCharacter<SessionSummary>>, onSaved: () -> Unit) =
        changeSavedReplyCharacters(tr("Speakers added to this chat.", "已将角色加入发言名单。"), onSaved) { backup ->
            characters.fold(backup) { next, character ->
                val bytes = readLibraryCardBytes(character)
                require(characterCardId(bytes) == character.contentId)
                next.withSavedReplyCharacter(ReplyCharacterCard.from(bytes))
            }
        }

    fun removeSavedReplyCharacter(cardId: String) {
        changeSavedReplyCharacters(tr("Speaker removed from the list.", "已从发言名单移除。")) {
            it.withoutSavedReplyCharacter(cardId)
        }
    }

    fun editSpeakerList(chatId: UUID, edit: SpeakerListEdit<SessionSummary>, onSaved: () -> Unit = {}) =
        work(speakerListSaveError()) {
            val chat = state.value.active?.takeIf { it.summary.id == chatId } ?: return@work
            val (update, revised) = try {
                withContext(Dispatchers.IO) {
                    val update = resolveSpeakerList(edit, chat.savedReplyCharacters, chat.preferredReplySnapshot, ::readLibraryCardBytes)
                    update to storage.save(chat, chat.backup.withSpeakerList(update))
                }
            } catch (_: SpeakerSettingsLimit) {
                feedback(speakerListCapacityError())
                return@work
            }
            state.update { current ->
                current.copy(
                    active = revised,
                    feedback = tr("Speaker list saved.", "已保存发言名单。"),
                    nextReplyCharacter = current.nextReplyCharacter?.takeIf {
                        it.keepAfterSpeakerListEdit(chatId, chat.savedReplyCharacters, chat.preferredReplySnapshot, update)
                    },
                )
            }
            refresh()
            onSaved()
        }

    private fun changeSavedReplyCharacters(
        notice: String,
        onSaved: () -> Unit = {},
        change: (ChatBackup) -> ChatBackup,
    ) = work(savedReplyCharacterError()) {
        val session = state.value.active ?: return@work
        val saved = withContext(Dispatchers.IO) { storage.save(session, change(session.backup)) }
        state.update { it.copy(active = saved, feedback = notice) }
        refresh()
        onSaved()
    }

    fun clearReplyCharacter() {
        val before = state.value
        if (before.busy || before.partial != null) return
        if (before.temporaryReplySnapshot != null) state.update { it.copy(nextReplyCharacter = null) }
        else if (before.usingPreferredSpeaker) setPreferredReplyCharacter(null)
    }

    private fun setPreferredReplyCharacter(snapshot: ReplyCharacterCard?) = work(
        tr("Couldn’t save this chat’s speaker.", "无法保存此会话的发言角色。"),
    ) {
        val session = state.value.active ?: return@work
        val saved = withContext(Dispatchers.IO) {
            storage.save(session, session.backup.withPreferredReplyCharacter(snapshot))
        }
        state.update {
            it.copy(
                active = saved,
                nextReplyCharacter = it.nextReplyCharacter.takeUnless { pending -> pending?.chatId == session.summary.id },
            )
        }
        refresh()
    }

    fun continueWithCard(chatId: UUID, path: Path) = continueWithCard(chatId) { storage.readCard(path) }

    fun continueWithCard(chatId: UUID, character: LibraryCharacter<SessionSummary>) = continueWithCard(chatId) {
        readLibraryCardBytes(character)
    }

    private fun continueWithCard(chatId: UUID, loadCard: () -> ByteArray) = work(continueCharacterError()) {
        val source = state.value.active?.takeIf { it.summary.id == chatId && it.backup.turns.isNotEmpty() } ?: return@work
        if (!drafts.flush()) return@work
        val continuation = withContext(Dispatchers.IO) {
            val bytes = loadCard()
            val card = CharacterCards.read(bytes)
            val title = cleanConversationTitle("${card.name} · ${sessionTitle(source.summary)}")
            val formerSpeaker = source.card?.name ?: tr("Assistant", "助手")
            val backup = source.backup.freezeAssistantSpeakers(formerSpeaker)
                .copy(originalCard = bytes, title = title)
                .withPreferredReplyCharacter(null)
            storeBranch(source, backup)
        }
        openNew(continuation)
    }

    fun branchFromMessage(
        index: Int,
        reply: String? = null,
        regenerate: Boolean = false,
        onBranched: () -> Unit = {},
    ) {
        val before = state.value
        val session = before.active ?: return
        val turns = session.backup.turns
        val message = turns.getOrNull(index) ?: return
        if (reply != null && (message.role != "assistant" || reply !in session.backup.alternatives[index].orEmpty())) return
        if (regenerate && (
                before.modelRecovery != null || index == turns.lastIndex ||
                    ChatPreviewAction.Regenerate !in chatPreviewActions(turns.subList(0, index + 1), "")
            )
        ) return
        val prefix = prefixBackup(session, index)
        var createdId: UUID? = null
        val job = createBranch(session, if (reply != null) prefix.withReplyVersion(reply) else prefix) {
            createdId = state.value.active?.summary?.id
            state.update { current ->
                current.copy(messageBranchNotice = createdId?.let { MessageBranchNotice(it, session.summary.id, index) })
            }
            onBranched()
        }
        if (regenerate) job?.invokeOnCompletion { cause ->
            if (cause == null && createdId != null && state.value.active?.summary?.id == createdId) send(ReplyAction.Regenerate)
        }
    }

    fun dismissMessageBranchNotice(id: UUID) = state.update {
        if (it.messageBranchNotice?.branchId == id) it.copy(messageBranchNotice = null) else it
    }

    private fun prefixBackup(session: DesktopSession, index: Int): ChatBackup {
        val sourceTitle = sessionTitle(session.summary)
        return session.backup.copy(
            turns = session.backup.turns.take(index + 1),
            alternatives = session.backup.alternatives.filterKeys { it <= index },
            alternativeSpeakers = session.backup.alternativeSpeakers.filterKeys { it <= index },
            alternativeCharacterIds = session.backup.alternativeCharacterIds.filterKeys { it <= index },
            title = cleanConversationTitle(tr("Branch · $sourceTitle", "分支 · $sourceTitle")),
        )
    }

    private fun createBranch(source: DesktopSession, backup: ChatBackup, onCreated: () -> Unit = {}): Job? =
        work(branchChatError()) {
            if (!drafts.flush()) return@work
            val created = withContext(Dispatchers.IO) { storeBranch(source, backup) }
            openNew(created)
            onCreated()
        }

    private fun storeBranch(source: DesktopSession, backup: ChatBackup): DesktopSession {
        val id = source.summary.id
        val siblings = state.value.sessions.filter { it.branchSourceId == id }.map(SessionSummary::title)
        val title = backup.title ?: source.card?.name ?: suggestedConversationTitle(backup.turns)
        return storage.create(
            backup.copy(title = distinctBranchTitle(title, siblings)),
            modelOverride = source.modelOverride,
            branchSourceId = id,
            group = source.summary.chatGroup,
        )
    }

    fun editMessage(
        index: Int,
        text: String,
        sendInNewChat: Boolean = false,
        saveInThisChat: Boolean = false,
        images: List<ChatImage>? = null,
        onSaved: () -> Unit = {},
    ): Job? {
        val session = state.value.active ?: return null
        val turn = session.backup.turns.getOrNull(index) ?: return null
        val edited = turn.withUserEdit(text, images, sendInNewChat) ?: return null
        if (!sendInNewChat && (saveInThisChat || index == session.backup.turns.lastIndex)) {
            return work(editMessageError()) {
                val turns = session.backup.turns.toMutableList().apply { set(index, edited) }
                val backup = session.backup.copy(turns = turns)
                val saved = withContext(Dispatchers.IO) { storage.save(session, backup) }
                state.update { it.copy(active = saved) }
                onSaved()
                refresh()
            }
        }

        var createdId: UUID? = null
        val job = work(branchChatError()) {
            check(drafts.flush())
            val prefix = prefixBackup(session, index)
            val backup = prefix.copy(
                title = prefix.title.takeUnless { sendInNewChat },
                turns = prefix.turns.dropLast(1) + edited,
            )
            val branch = withContext(Dispatchers.IO) { storeBranch(session, backup) }
            openNew(branch)
            createdId = branch.summary.id
            onSaved()
        }
        if (sendInNewChat) job?.invokeOnCompletion { cause ->
            if (cause == null && createdId != null && state.value.active?.summary?.id == createdId) send(ReplyAction.Retry)
        }
        return job
    }

    fun editReply(index: Int, content: String, saveInThisChat: Boolean = false, onSaved: () -> Unit = {}) {
        val session = state.value.active ?: return
        val turn = session.backup.turns.getOrNull(index) ?: return
        if (turn.role != "assistant" || content.isBlank() || content.length > ChatBackups.MAX_TURN_CHARS || content == turn.content) return
        if (index == session.backup.turns.lastIndex || saveInThisChat) {
            work(editMessageError()) {
                val backup = session.backup.withReplyVersion(index, content)
                val saved = withContext(Dispatchers.IO) { storage.save(session, backup) }
                state.update { it.copy(active = saved) }
                onSaved()
                refresh()
            }
        } else {
            createBranch(session, prefixBackup(session, index).withReplyVersion(content), onSaved)
        }
    }

    private suspend fun openNew(session: DesktopSession, draft: ChatDraft? = null) {
        val resumeId = recordOpenedChat(session.summary)
        state.update {
            it.copy(active = session, cardSelection = null, lastOpenedChatId = resumeId ?: it.lastOpenedChatId)
                .withDraft(session.summary.id, draft)
        }
        refresh()
    }

    private suspend fun recordOpenedChat(chat: SessionSummary): UUID? {
        if (chat.isArchived) return null
        if (state.value.lastOpenedChatId != chat.id) {
            withContext(Dispatchers.IO) { runCatching { storage.recordOpenedChat(chat.id) } }
        }
        return chat.id
    }

    private suspend fun refresh() {
        val sessions = withContext(Dispatchers.IO) { runCatching { storage.list() }.getOrNull() }
        if (sessions != null) state.update { it.copy(sessions = sessions) }
    }

    private fun feedback(message: String, canRepairConnection: Boolean = false) = state.update {
        it.copy(feedback = message, canRepairConnection = canRepairConnection, replyRetryAction = null)
    }

    fun dismissFileNotice() = state.update { it.copy(fileNotice = null) }

    private fun exportWork(success: String, operation: suspend () -> Unit): Job? {
        if (preparingToClose || !state.value.canModifyChats) return null
        state.update { it.copy(exporting = true, fileNotice = null) }
        val job = scope.launch {
            var notice: String? = null
            try {
                withContext(Dispatchers.IO) { operation() }
                notice = success
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                notice = tr("Couldn’t save the complete export.", "未能完整保存导出文件。")
            } finally {
                state.update { it.copy(exporting = false, fileNotice = notice) }
            }
        }
        backupJob = job
        return job
    }

    private fun work(error: String, navigation: Boolean = false, operation: suspend () -> Unit): Job? {
        val current = state.value
        val allowed = if (navigation) current.canSwitchChats else current.canModifyChats
        if (preparingToClose || !allowed) return null
        state.update { it.copy(busy = true, feedback = null, canRepairConnection = false, replyRetryAction = null, cardImport = null) }
        return scope.launch {
            try {
                operation()
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                feedback(error)
            } finally {
                state.update { it.copy(busy = false, cardImport = it.cardImport as? CardImportStatus.Complete) }
            }
        }
    }
}

internal fun adjustReplyRoundError() = tr("Couldn’t save the remaining speakers.", "无法保存剩余发言安排。")

internal fun messageBookmarkError() = tr("Couldn’t update this bookmark.", "无法更新这条收藏。")
internal fun chapterSaveError() = tr("Couldn’t save the chapter.", "无法保存章节。")

internal fun ambiguousSpeakerMention() =
    tr("Several characters use this name. Choose who replies.", "这个名字对应多位角色，请选择谁来回复。")

internal fun catalogModelSaveError() = tr("Couldn’t save the selected models.", "无法保存所选模型。")

internal fun newChatError() = tr("Couldn’t start a chat.", "无法新建会话。")

internal fun chatImportCardError() = tr(
    "Couldn’t load the card. Choose a PNG, JSON, or CHARX role card.",
    "无法读取角色卡。请选择 PNG、JSON 或 CHARX 角色卡。",
)

internal fun chatImportSpeakersError() = tr(
    "Couldn’t use this speaker list. Reopen the review to refresh the cards, or try fewer cards.",
    "无法使用该发言名单。请重新打开核对页刷新角色卡，或减少选择的角色卡。",
)

internal fun chatImportSaveError() =
    tr("Couldn’t save this chat. Check available storage and try again.", "无法保存这条会话。请检查可用空间后重试。")

internal fun chatImportWorldBookError() = tr(
    "Couldn’t attach this world book. Choose a valid world book JSON file up to 512 KB with a distinct name.",
    "无法添加这本世界书。请选择不超过 512 KB、名称不重复的有效世界书 JSON 文件。",
)

internal fun openingTemplateSaveError() = tr("Couldn’t save the opening template.", "无法保存开局模板。")

internal fun openingTemplateStartError() = tr("Couldn’t start a chat from this template.", "无法从此模板开聊。")

internal fun replyRoundOrderError() = tr("Couldn’t save the speaking order.", "无法保存发言顺序。")

internal fun chatGroupError() = tr("Couldn’t save the chat group.", "无法保存会话分组。")

internal fun groupChatError() = tr("Couldn’t start the group chat. Reopen setup to refresh the cards.", "无法新建群聊。请重新打开选角窗口以刷新角色卡。")
internal fun duplicateGroupSpeakersError() =
    tr("Two selected cards have the same character settings. Choose one copy.", "选中的两张角色卡设定相同，请只选其中一张。")
internal fun groupSpeakerCapacityError() =
    tr("These characters exceed the settings limit for one chat. Deselect some cards.", "所选角色的设定超过单个会话的容量，请减少选择。")

private fun replySizeError() =
    tr("The continuation is too long to save. Your original reply is still here.", "续写太长，无法保存。原回复仍保留。")

internal fun messageContextError() = tr("Couldn’t update message context.", "无法更新消息上下文。")
internal fun deleteMessagesError() = tr("Couldn’t delete the selected messages.", "无法删除所选消息。")

internal fun stoppedReplySaved() = tr("Reply stopped. Text saved.", "已停止，收到的回复已保存。")

internal fun recoveredReply() = tr("Recovered the reply that was in progress.", "已找回中断前保存的回复。")

internal fun outputLimitedReplySaved(roundStopped: Boolean = false) =
    if (roundStopped) tr(
        "The reply reached the output limit. Text saved. This round is paused.",
        "回复达到输出上限。已保存收到的内容，本轮发言已暂停。",
    ) else tr("The reply reached the output limit. Text saved.", "回复达到输出上限，已保存收到的内容。")

internal fun localReplyLimitSaved() =
    tr("The reply reached the app’s length limit. Text saved up to the limit.", "回复达到应用的长度上限，已保存上限以内的正文。")

internal fun quotaError(replySaved: Boolean = false) = if (replySaved) tr(
    "The service reported a balance or quota issue. Text saved.",
    "供应商报告余额或额度问题，已保存收到的回复。",
) else tr("Check your provider balance or quota.", "请检查供应商余额或额度。")

internal fun rateLimitError(replySaved: Boolean = false) = if (replySaved) tr(
    "The service is limiting requests. Text saved. Try again later.",
    "服务限制了请求频率，已保存收到的回复。请稍后重试。",
) else tr("Request limit reached. Try again later.", "请求频率受限，请稍后重试。")

internal fun interruptedReplySaved() =
    tr("Connection lost. Text saved.", "连接中断，已保存部分回复。")

internal fun sillyTavernHistoryImportError() = tr(
    "Couldn’t import this chat. Choose a SillyTavern JSONL file up to 8 MB.",
    "无法导入。请选择不超过 8 MB 的酒馆 JSONL 文件。",
)

internal fun replyCharacterCapacityError() = tr(
    "This chat has reached its saved character settings limit. Choose a character already used here or start a new chat.",
    "这个会话保存的角色设定已达到上限。可选择在这里发言过的角色，或开始新会话。",
)

internal fun replyCharacterError() = tr("Couldn’t open this character card.", "无法打开这张角色卡。")
internal fun savedReplyCharacterError() = tr("Couldn’t update this chat’s speaker list.", "无法更新此会话的发言名单。")
internal fun speakerListSaveError() = tr("Couldn’t save this speaker list.", "无法保存发言名单。")
internal fun speakerListCapacityError() =
    tr("These characters exceed the settings limit for one chat. Remove some new additions.", "所选角色的设定超过单个会话的容量，请减少新增角色。")

internal fun libraryCardImportError() = tr("Couldn’t import this card. Choose a PNG, JSON, or CHARX card.", "无法导入此角色卡。请选择 PNG、JSON 或 CHARX 角色卡。")
internal fun pasteCardError() = tr(
    "Copy character card JSON, then try again.",
    "请先复制角色卡 JSON，再试一次。",
)
internal fun cardDownloadError() = tr(
    "Couldn’t download the card. Check the link and try again.",
    "无法下载角色卡。请检查链接后重试。",
)
internal fun downloadedCardError() = tr(
    "Use a direct link to a PNG, JSON, or CHARX character card.",
    "请使用 PNG、JSON 或 CHARX 角色卡的直链。",
)
internal fun libraryCardExportError() = tr("Couldn’t export this character card.", "无法导出此角色卡。")
internal fun libraryPortraitError() = tr(
    "Couldn’t set the portrait. Choose a PNG or JPEG up to 12 MB.",
    "无法设置头像。请选择不超过 12 MB 的 PNG 或 JPEG。",
)
internal fun libraryPortraitSaved() = tr("Character portrait updated.", "角色头像已更新。")
internal fun libraryCardFavoriteError() = tr("Couldn’t update the character favorite.", "无法更新角色收藏。")

internal fun libraryCardSaveError() = tr("Couldn’t save the character.", "无法保存角色。")
internal fun libraryCardSaved() = tr("Character saved to the library.", "角色已保存到角色库。")
internal fun libraryCardExported() = tr("Character card exported.", "角色卡已导出。")

internal fun worldInfoLimited() =
    tr("Some entries use advanced rules or exceed the import limit.", "部分条目使用了高级规则或超出导入上限，已跳过。")

internal fun worldInfoSaveError() = tr("Couldn’t save the world info entry.", "无法保存世界书条目。")
internal fun embeddedWorldInfoSaveError() = tr("Couldn’t update the card’s world info.", "无法更新卡内世界书。")

internal fun memorySaveError() = tr("Couldn’t save the conversation memory.", "无法保存会话记忆。")

internal fun replyInstructionsSaveError() = tr("Couldn’t save reply instructions.", "无法保存回复要求。")
internal fun promptOverridesSaveError() = tr("Couldn’t save the scenario and prompts.", "无法保存场景与提示词。")
internal fun authorNoteSaveError() = tr("Couldn’t save the author’s note.", "无法保存作者备注。")

internal fun memoryDraftConnectionHint() = tr("Connect a model for this chat to draft memory.", "为此会话连接模型后即可起草。")

internal fun generationSaveError() = tr("Couldn’t save generation settings.", "无法保存生成设置。")

internal fun continueCharacterError() = tr(
    "Couldn’t continue with this character. Choose a PNG, JSON, or CHARX card.",
    "无法用此角色卡续聊。请选择 PNG、JSON 或 CHARX 角色卡。",
)

internal fun contextLengthError() = tr(
    "This request exceeds the model’s context window. Shorten the chat history or message, or lower the output token limit.",
    "请求超过模型的上下文上限。可缩短聊天历史或消息，或调低输出 Token 上限。",
)

internal fun modelUnavailableError() =
    tr("The selected model is unavailable for this connection.", "当前连接无法使用这个模型。")

internal fun streamUnsupportedError() =
    tr("The service rejected streaming. Try a complete reply.", "服务不接受流式请求，可以改用整段回复。")

internal fun imageInputError() = tr(
    "The model rejected the image request. Try a model that accepts images.",
    "模型拒绝了图片请求，请换用支持图片输入的模型。",
)

internal fun requestSizeError() = tr(
    "This request exceeds the service’s size limit. Choose a shorter chat history or shorten the message.",
    "请求超过服务的大小上限。可以缩短聊天历史范围，或缩短消息。",
)

internal fun generationRejectedError() = tr(
    "The model rejected the request. Check which generation settings it supports, or use model defaults.",
    "模型拒绝了请求。请检查它支持的生成参数，或使用模型默认值。",
)

internal fun outputLimitError() = tr(
    "The model reached the output limit before returning text. Increase the limit or use model defaults.",
    "模型达到输出上限时还未返回正文。请提高上限，或使用模型默认值。",
)

private fun String?.isGenerationReplyError() =
    this == contextLengthError() || this == requestSizeError() || this == generationRejectedError() || this == outputLimitError()

internal fun chatModelSaveError() = tr("Couldn’t save this chat’s model.", "无法保存此会话的模型。")

internal fun newChatGenerationSaveError() = tr("Couldn’t save new chat defaults.", "无法保存新会话默认设置。")

internal fun libraryRestoreError() = tr("Couldn’t restore the library backup. Check the file and try again.", "无法恢复整库备份。请检查文件后重试。")
internal fun quickPhrasesError() = tr("Couldn’t load or save quick phrases.", "无法读取或保存常用短语。")
internal fun savedWorldBookImportError() = tr(
    "Couldn’t import this world book. Check that the library has room and the World Info JSON is at most 512 KB.",
    "无法导入这本世界书。请确认资料库还有空间，且世界书 JSON 不超过 512 KB。",
)

internal fun savedWorldBooksError() = tr("Couldn’t update saved world books.", "无法更新已保存的世界书。")

internal fun archiveSelectedError() = tr("Couldn’t move the selected chats.", "无法移动所选会话。")
internal fun messageImageLimitError() =
    tr("You can attach up to $MAX_MESSAGE_IMAGES images per message.", "每条消息最多添加 $MAX_MESSAGE_IMAGES 张图片。")

internal fun editMessageError() = tr("Couldn’t save the edited message.", "无法保存编辑后的消息。")

internal fun replyVersionSwitchError() = tr("Couldn’t switch replies.", "无法切换回复。")
internal fun replyVersionDeleteError() = tr("Couldn’t delete this reply version.", "无法删除此回复版本。")
private fun startFreshError() = tr("Couldn’t start a chat with these settings.", "无法按当前设置新聊。")
internal fun branchChatError() = tr("Couldn’t create a branch from this message.", "无法从这条消息创建分支。")

internal fun userRoleSaveError() = tr("Couldn’t save your role.", "无法保存你的角色设定。")

internal fun characterCreateError() = tr("Couldn’t save the character. Try again.", "无法保存角色，请重试。")

internal fun characterEditError() = tr("Couldn’t save the character changes.", "无法保存角色改动。")

internal fun sessionTitle(session: SessionSummary) = session.title.ifBlank { tr("Free chat", "自由聊天") }

private val chinese = java.util.Locale.getDefault().language == "zh"
internal fun tr(english: String, chineseText: String) = if (chinese) chineseText else english

internal fun savedRolesError() = tr("Couldn’t load or save reusable roles.", "无法读取或保存常用身份。")

internal fun worldInfoMergeError() = tr(
    "Couldn’t merge world info. Use a valid book and keep the combined book within 128 entries and 512 KB.",
    "无法合并世界书。请确认世界书格式有效，且合并后不超过 128 条或 512 KB。",
)
internal fun worldInfoCopyError() = tr("Couldn’t copy this world info.", "无法复制这本世界书。")

internal fun localBackupError() = tr("Couldn’t access encrypted backups.", "无法访问加密备份。")
