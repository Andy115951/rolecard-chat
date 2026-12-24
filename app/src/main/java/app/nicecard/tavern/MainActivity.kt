package app.nicecard.tavern

import app.nicecard.tavern.ui.TavernIconButton
import app.nicecard.tavern.ui.TavernSymbol
import app.nicecard.tavern.ui.rememberCharacterPortrait
import android.app.Activity
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.BadParcelableException
import android.os.Bundle
import android.os.PersistableBundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nicecard.tavern.ui.ArchiveMoveSnackbar
import app.nicecard.tavern.ui.ChatComposer
import app.nicecard.tavern.ui.DraftEditorLabels
import app.nicecard.tavern.ui.SpeakerMentionControls
import app.nicecard.tavern.ui.AuthorNoteDialog
import app.nicecard.tavern.ui.AuthorNoteLabels
import app.nicecard.tavern.ui.ChatPromptOverridesDialog
import app.nicecard.tavern.ui.ChatPromptOverridesLabels
import app.nicecard.tavern.ui.ChatImagePreview
import app.nicecard.tavern.ui.MessageImagePreviews
import app.nicecard.tavern.ui.MessageBranchSnackbar
import app.nicecard.tavern.ui.ChatImageViewer
import app.nicecard.tavern.ui.ChatImageViewerLabels
import app.nicecard.tavern.ui.DraftImageControls
import app.nicecard.tavern.ui.QuickPhraseLabels
import app.nicecard.tavern.ui.QuickPhrasesDialog
import app.nicecard.tavern.ui.SpeakerListDialog
import app.nicecard.tavern.ui.SpeakerListLabels
import app.nicecard.tavern.ui.GroupOpeningLabels
import app.nicecard.tavern.ui.GroupCharacterActions
import app.nicecard.tavern.ui.NewGroupChatDialog
import app.nicecard.tavern.ui.NewGroupChatLabels
import app.nicecard.tavern.ui.ReplyRoundDialog
import app.nicecard.tavern.ui.ReplyRoundLabels
import app.nicecard.tavern.ui.PausedReplyRound
import app.nicecard.tavern.ui.PausedReplyRoundLabels
import app.nicecard.tavern.ui.SavedReplyRoundAction
import app.nicecard.tavern.ui.ChatHeaderActions
import app.nicecard.tavern.ui.ChatImportShortcut
import app.nicecard.tavern.ui.MobileChatIdentity
import app.nicecard.tavern.ui.ConversationSearchBar
import app.nicecard.tavern.ui.TavernShapes
import app.nicecard.tavern.ui.tavernColorScheme
import app.nicecard.tavern.ui.ChatHistory
import app.nicecard.tavern.ui.BackgroundReplyButton
import app.nicecard.tavern.ui.CompactChatHeight
import app.nicecard.tavern.ui.StreamingReply
import app.nicecard.tavern.ui.StreamingReplyKey
import app.nicecard.tavern.ui.rememberChatDisplayState
import app.nicecard.tavern.ui.ChatImportPreviewDialog
import app.nicecard.tavern.ui.ChatImportPreviewLabels
import app.nicecard.tavern.ui.ChatImportResultDialog
import app.nicecard.tavern.ui.ChatImportResultLabels
import app.nicecard.tavern.ui.ChatImportBatchDialog
import app.nicecard.tavern.ui.ChatImportBatchLabels
import app.nicecard.tavern.ui.ChatSelectionDialog
import app.nicecard.tavern.ui.MessageSelectionAction
import app.nicecard.tavern.ui.MessageSelectionDialog
import app.nicecard.tavern.ui.MessageSelectionLabels
import app.nicecard.tavern.ui.SelectableMessage
import app.nicecard.tavern.ui.ChatSelectionItem
import app.nicecard.tavern.ui.ChatSelectionLabels
import app.nicecard.tavern.ui.ChatboxExportDialog
import app.nicecard.tavern.ui.LibraryExportDialog
import app.nicecard.tavern.ui.BackgroundLibraryRestore
import app.nicecard.tavern.ui.BackupChatPreviewLabels
import app.nicecard.tavern.ui.BackupChatSelection
import app.nicecard.tavern.ui.BackupLibraryItemLabels
import app.nicecard.tavern.ui.BackupLibraryItems
import app.nicecard.tavern.ui.BackupVersionExport
import app.nicecard.tavern.ui.FileProgressLabel
import app.nicecard.tavern.ui.LibraryExportLabels
import app.nicecard.tavern.ui.LibraryExportRequest
import app.nicecard.tavern.ui.LibraryRestoreDialog
import app.nicecard.tavern.ui.LocalBackupDialog
import app.nicecard.tavern.ui.LocalBackupLabels
import app.nicecard.tavern.ui.LibraryRestoreLabels
import app.nicecard.tavern.ui.ChatOption
import app.nicecard.tavern.ui.ChatRequestPreviewDialog
import app.nicecard.tavern.ui.ChatRequestPreviewLabels
import app.nicecard.tavern.ui.RequestDraftEditor
import app.nicecard.tavern.ui.RequestLoreExclusionLabels
import app.nicecard.tavern.ui.RequestMessageSearchLabels
import app.nicecard.tavern.ui.DeepSeekThinkingLabels
import app.nicecard.tavern.ui.GenerationPresetControls
import app.nicecard.tavern.ui.GenerationPresetLabels
import app.nicecard.tavern.ui.ChatTokenUsageDialog
import app.nicecard.tavern.ui.ChatTokenUsageLabels
import app.nicecard.tavern.ui.AdvancedSamplingLabels
import app.nicecard.tavern.ui.GenerationSettingsDialog
import app.nicecard.tavern.ui.GenerationSettingsLabels
import app.nicecard.tavern.ui.UserRoleDialog
import app.nicecard.tavern.ui.UserRoleLabels
import app.nicecard.tavern.ui.OpeningBookImporter
import app.nicecard.tavern.ui.OpeningRolePicker
import app.nicecard.tavern.ui.OpeningPreviewLabels
import app.nicecard.tavern.ui.OpeningSettings
import app.nicecard.tavern.ui.OpeningSettingsLaunch
import app.nicecard.tavern.ui.OpeningSettingsEdit
import app.nicecard.tavern.ui.OpeningSettingsLabels
import app.nicecard.tavern.ui.SavedRolesDialog
import app.nicecard.tavern.ui.SavedRolesLabels
import app.nicecard.tavern.ui.displayName
import app.nicecard.tavern.ui.BookmarkMemoryLabels
import app.nicecard.tavern.ui.BookmarkedMessagesDialog
import app.nicecard.tavern.ui.MessageBookmarkActions
import app.nicecard.tavern.ui.BookmarkSearchLabels
import app.nicecard.tavern.ui.ChapterEditorDialog
import app.nicecard.tavern.ui.ChapterLabels
import app.nicecard.tavern.ui.ChapterRecapDraftAction
import app.nicecard.tavern.ui.CurrentChapterButton
import app.nicecard.tavern.ui.readingMessageIndex
import app.nicecard.tavern.ui.ChaptersDialog
import app.nicecard.tavern.ui.ChatMessageSearchDialog
import app.nicecard.tavern.ui.ChatFindShortcut
import app.nicecard.tavern.ui.ChatSearchNavigation
import app.nicecard.tavern.ui.ChatSearchNavigationLabels
import app.nicecard.tavern.ui.ReadingLocationActions
import app.nicecard.tavern.ui.ReadingPositionAction
import app.nicecard.tavern.ui.LocalTavernReduceMotion
import app.nicecard.tavern.ui.screenEntrance
import app.nicecard.tavern.ui.captureReadingPosition
import app.nicecard.tavern.ui.keepReadingAfterDeletingMessages
import app.nicecard.tavern.ui.RegisterChatFindShortcut
import app.nicecard.tavern.ui.MessageSearchExcerpt
import app.nicecard.tavern.ui.conversationMessageMatches
import app.nicecard.tavern.ui.ChatMessageSearchLabels
import app.nicecard.tavern.ui.CharacterOpenings
import app.nicecard.tavern.ui.ChatModelLabels
import app.nicecard.tavern.ui.ChatModelPicker
import app.nicecard.tavern.ui.ChatModelPreviewLabels
import app.nicecard.tavern.ui.ModelRecoveryDialog
import app.nicecard.tavern.ui.DefaultModelPicker
import app.nicecard.tavern.ui.ConnectionFormFields
import app.nicecard.tavern.ui.ConnectionKeyPage
import app.nicecard.tavern.ui.FirstConnectionProviders
import app.nicecard.tavern.ui.ConnectionModelOptions
import app.nicecard.tavern.ui.ConnectionStreamingToggle
import app.nicecard.tavern.ui.ConnectionActions
import app.nicecard.tavern.ui.ConnectionTestResult
import app.nicecard.tavern.ui.CharacterDialog
import app.nicecard.tavern.ui.CharacterAvatar
import app.nicecard.tavern.ui.CharacterCardInfoDialog
import app.nicecard.tavern.ui.CharacterCardInfoLabels
import app.nicecard.tavern.ui.ImportedCardActions
import app.nicecard.tavern.ui.CharacterLabels
import app.nicecard.tavern.ui.CharacterNoteLabels
import app.nicecard.tavern.ui.MessageBubble
import app.nicecard.tavern.ui.MessageSpeechLabels
import app.nicecard.tavern.ui.ReplySpeechBar
import app.nicecard.tavern.ui.messageAction
import app.nicecard.tavern.ui.replySpeechSource
import app.nicecard.tavern.ui.translationLabel
import app.nicecard.tavern.ui.ReplyContinuationBar
import app.nicecard.tavern.ui.ReplyVersionDeleteLabels
import app.nicecard.tavern.ui.ReplyVersionsDialog
import app.nicecard.tavern.ui.ReplyVersionsLabels
import app.nicecard.tavern.ui.LatestReplyActions
import app.nicecard.tavern.ui.LatestReplyActionsLabels
import app.nicecard.tavern.ui.MessageLabels
import app.nicecard.tavern.ui.MessageSearchReveal
import app.nicecard.tavern.ui.InlineMessageTranslation
import app.nicecard.tavern.ui.MessageTranslationDialog
import app.nicecard.tavern.ui.MessageTranslationLabels
import app.nicecard.tavern.ui.MessageTranslationTarget
import app.nicecard.tavern.ui.MessageLinkLabels
import app.nicecard.tavern.ui.MessageTextAction
import app.nicecard.tavern.ui.EditMessageDialog
import app.nicecard.tavern.ui.MessageImageEditLabels
import app.nicecard.tavern.ui.attachment
import app.nicecard.tavern.ui.rememberMessageImageEdit
import app.nicecard.tavern.ui.EditMessageLabels
import app.nicecard.tavern.ui.EditMessageSuggestion
import app.nicecard.tavern.ui.ModelCatalogBatch
import app.nicecard.tavern.ui.ModelCatalogLabels
import app.nicecard.tavern.ui.ModelCatalogPicker
import app.nicecard.tavern.ui.rememberConnectionFormValidation
import app.nicecard.tavern.ui.rememberChatMessageMatches
import app.nicecard.tavern.ui.ConversationActionsMenu
import app.nicecard.tavern.ui.ConversationMenuAction
import app.nicecard.tavern.ui.ConversationOverflowMenu
import app.nicecard.tavern.ui.AboutAction
import app.nicecard.tavern.ui.AppVersion
import app.nicecard.tavern.ui.VersionDetails
import app.nicecard.tavern.ui.NewChatActions
import app.nicecard.tavern.ui.ChatGroupFilter
import app.nicecard.tavern.ui.ChatGroupLabels
import app.nicecard.tavern.ui.ChatGroupToolsDialog
import app.nicecard.tavern.ui.MoveToChatGroupDialog
import app.nicecard.tavern.ui.ConversationSearchMatchesDialog
import app.nicecard.tavern.ui.ConversationSearchScopePicker
import app.nicecard.tavern.ui.ReadingPositionPreview
import app.nicecard.tavern.ui.rememberChatsWithReadingPositions
import app.nicecard.tavern.ui.ConfirmRemovalDialog
import app.nicecard.tavern.ui.ConnectionRemovalLabels
import app.nicecard.tavern.ui.RemoveSavedConnection
import app.nicecard.tavern.ui.CharacterLibraryLabels
import app.nicecard.tavern.ui.CardLinkDialog
import app.nicecard.tavern.ui.CardLinkLabels
import app.nicecard.tavern.ui.ChatPickerDialog
import app.nicecard.tavern.ui.ChatPickerRow
import app.nicecard.tavern.ui.ChatPickerSearch
import app.nicecard.tavern.ui.StoryComparisonDialog
import app.nicecard.tavern.ui.StoryComparisonLabels
import app.nicecard.tavern.ui.CharacterLibraryPicker
import app.nicecard.tavern.ui.CharacterListLabels
import app.nicecard.tavern.ui.CharacterFilterLabels
import app.nicecard.tavern.ui.ChatCharacterPicker
import app.nicecard.tavern.ui.ReplyCharacterBar
import app.nicecard.tavern.ui.SavedReplyCharacterControls
import app.nicecard.tavern.ui.HistoricalSpeakerControls
import app.nicecard.tavern.ui.HistoricalSpeakersDialog
import app.nicecard.tavern.ui.rememberSpeakerLibrary
import app.nicecard.tavern.ui.EditChatLabelDialog
import app.nicecard.tavern.ui.OpeningTemplateLabels
import app.nicecard.tavern.ui.OpeningTemplateShortcuts
import app.nicecard.tavern.ui.ResumeChatShortcut
import app.nicecard.tavern.ui.chatToResume
import app.nicecard.tavern.ui.OpeningTemplatesDialog
import app.nicecard.tavern.ui.SaveOpeningTemplateDialog
import app.nicecard.tavern.ui.SaveOpeningTemplateLabels
import app.nicecard.tavern.ui.SavedConnections
import app.nicecard.tavern.ui.SavedModelSearchLabels
import app.nicecard.tavern.ui.WorldBookDraftTrial
import app.nicecard.tavern.ui.WorldBookTrialControls
import app.nicecard.tavern.ui.WorldBookTrialLabels
import app.nicecard.tavern.ui.WorldInfoDialog
import app.nicecard.tavern.ui.WorldInfoBulkLabels
import app.nicecard.tavern.ui.SavedWorldBookControls
import app.nicecard.tavern.ui.SavedWorldBookDialog
import app.nicecard.tavern.ui.SavedWorldBookLabels
import app.nicecard.tavern.ui.WorldBookImportLabels
import app.nicecard.tavern.ui.EmbeddedWorldInfoControls
import app.nicecard.tavern.ui.EmbeddedWorldInfoLabels
import app.nicecard.tavern.ui.WorldInfoEntryLabels
import app.nicecard.tavern.ui.WorldInfoLabels
import app.nicecard.tavern.ui.WorldInfoMatchingLabels
import app.nicecard.tavern.ui.WorldInfoPlacement
import app.nicecard.tavern.ui.WorldInfoRuleLabels
import app.nicecard.tavern.ui.WorldInfoSpeakerLabels
import app.nicecard.tavern.ui.WorldInfoSettingsLabels
import app.nicecard.tavern.ui.WorldInfoSourceLabels
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat

private data class SharedDocument(val uri: Uri, val mimeType: String?)

class MainActivity : ComponentActivity() {
    private val tavern by viewModels<TavernViewModel>()
    private val findShortcut = ChatFindShortcut()
    private var pendingSharedDocument by mutableStateOf<SharedDocument?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            receiveShare(intent)
        } else {
            val uri = savedInstanceState.getString(PENDING_SHARED_URI)?.let(Uri::parse)
            val mimeType = savedInstanceState.getString(PENDING_SHARED_MIME)
            if (uri != null) pendingSharedDocument = SharedDocument(uri, mimeType)
        }
        val readingStore = getSharedPreferences("nicecard-reading", MODE_PRIVATE)
        val reading = ChatReadingPreferences.decode(readingStore.getString("preferences", null))
        enableEdgeToEdge()
        setContent {
            val display = rememberChatDisplayState(
                tavern.ui.collectAsStateWithLifecycle(),
                screenState = { it.copy(partial = "") },
                replyText = { if (it.replyingHere) it.partial else "" },
            )
            val state by display.screen
            MaterialTheme(colorScheme = tavernColorScheme(), shapes = TavernShapes) {
                MobileReadingSettings(reading, readingStore) { appearance ->
                    val inChat = state.active != null && !state.showConnection && !state.restoringOpenChat
                    val background = if (inChat) mobileReaderColors(appearance).background else MaterialTheme.colorScheme.background
                    ReaderSystemBars(window, background)
                    Surface(color = background) {
                        Column(
                            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(Modifier.widthIn(max = 640.dp).fillMaxSize()) {
                                CompositionLocalProvider(LocalTavernReduceMotion provides rememberAndroidReduceMotion()) {
                                    Tavern(state, display.replyText, tavern, findShortcut, pendingSharedDocument, appearance) {
                                        pendingSharedDocument = null
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0 &&
            event.keyCode == KeyEvent.KEYCODE_F && event.hasModifiers(KeyEvent.META_CTRL_ON) && findShortcut.invoke()
        ) return true
        return super.dispatchKeyEvent(event)
    }

    override fun onStop() {
        tavern.flushDrafts()
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receiveShare(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        pendingSharedDocument?.let {
            outState.putString(PENDING_SHARED_URI, it.uri.toString())
            outState.putString(PENDING_SHARED_MIME, it.mimeType)
        }
        super.onSaveInstanceState(outState)
    }

    private fun receiveShare(intent: Intent) {
        if (intent.action != Intent.ACTION_SEND && intent.action != Intent.ACTION_VIEW) return
        val mimeType = intent.type?.lowercase()
        val sharingText = intent.action == Intent.ACTION_SEND && mimeType == "text/plain"
        if (!sharingText && mimeType != null && !SharedDocumentTypes.accepts(mimeType)) return
        val uri = try {
            if (intent.action == Intent.ACTION_VIEW) {
                intent.data
            } else {
                val clip = intent.clipData
                if (clip != null && clip.itemCount != 1) null
                else IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java) ?: clip?.getItemAt(0)?.uri
            }
        } catch (_: BadParcelableException) {
            null
        }
        if (uri?.scheme == "content" && !uri.authority.isNullOrBlank()) {
            tavern.dismissSharedCardLink()
            pendingSharedDocument = SharedDocument(uri, if (sharingText) SharedDocumentTypes.BINARY else mimeType)
        } else if (sharingText) {
            val link = intent.readSharedCardLink()
            if (link != null) {
                pendingSharedDocument = null
                tavern.receiveSharedCardLink(link)
            } else {
                tavern.reportUnavailableSharedCardLink()
            }
        } else {
            tavern.reportUnavailableSharedDocument()
        }
    }

    private companion object {
        const val PENDING_SHARED_URI = "pending-shared-uri"
        const val PENDING_SHARED_MIME = "pending-shared-mime"
    }
}

private val LocalBackupSubsetSaver = listSaver<LibraryExportSubset?, String>(
    save = { subset ->
        when (subset) {
            is LibraryExportSubset.Chats -> listOf("chats", subset.sourceHash) + subset.positions.map(Int::toString)
            is LibraryExportSubset.Items -> listOf("items", subset.sourceHash) + subset.positions.map { "${it.kind}:${it.index}" }
            null -> emptyList()
        }
    },
    restore = { saved ->
        when (saved.firstOrNull()) {
            "chats" -> LibraryExportSubset.Chats(saved.drop(2).mapTo(mutableSetOf(), String::toInt), saved[1])
            "items" -> LibraryExportSubset.Items(saved.drop(2).mapTo(mutableSetOf()) {
                LibraryItemPosition(LibraryItemKind.valueOf(it.substringBefore(':')), it.substringAfter(':').toInt())
            }, saved[1])
            else -> null
        }
    },
)

@Composable
private fun Tavern(
    state: TavernState,
    replyText: State<String>,
    tavern: TavernViewModel,
    findShortcut: ChatFindShortcut,
    pendingShared: SharedDocument?,
    appearance: ReaderAppearance,
    consumeShared: () -> Unit,
) {
    val cardTypes = remember { characterCardMimeTypes() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) tavern.importCard(uri)
    }
    val libraryPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        tavern.importLibraryCards(uris)
    }
    var continuationSourceId by rememberSaveable { mutableStateOf<String?>(null) }
    val continuationPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val id = continuationSourceId
        continuationSourceId = null
        if (uri != null && id != null) tavern.continueWithCard(id, uri)
    }
    var replyCharacterSourceId by rememberSaveable { mutableStateOf<String?>(null) }
    val replyCharacterPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val id = replyCharacterSourceId
        replyCharacterSourceId = null
        if (uri != null && id != null) tavern.selectReplyCharacter(id, uri)
    }
    var historySourceId by rememberSaveable { mutableStateOf<String?>(null) }
    var historyLibraryId by rememberSaveable { mutableStateOf<String?>(null) }
    val historyPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val sourceId = historySourceId
        val libraryId = historyLibraryId
        historySourceId = null
        historyLibraryId = null
        tavern.importConversations(uris, sourceId, libraryId)
    }
    fun pickHistory(sourceId: String? = null, libraryId: String? = null) {
        historySourceId = sourceId
        historyLibraryId = libraryId
        // Document providers give .jsonl files several different MIME types.
        historyPicker.launch(arrayOf("*/*"))
    }
    var worldChatId by rememberSaveable { mutableStateOf<String?>(null) }
    var mergeWorldFile by rememberSaveable { mutableStateOf(false) }
    val worldPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val id = worldChatId
        val merge = mergeWorldFile
        worldChatId = null
        mergeWorldFile = false
        if (uri != null && id != null) tavern.importWorldInfo(id, uri, merge)
    }
    var worldExportId by rememberSaveable { mutableStateOf<String?>(null) }
    var worldExportAttachment by rememberSaveable { mutableStateOf<String?>(null) }
    val worldExporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val id = worldExportId
        val attachedName = worldExportAttachment
        worldExportId = null
        worldExportAttachment = null
        if (uri != null && id != null) tavern.exportWorldInfo(uri, id, attachedName)
    }
    val imageExporter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(ChatImage.MIME_TYPE),
        tavern::finishChatImageExport,
    )
    var exportId by rememberSaveable { mutableStateOf<String?>(null) }
    var exportFormat by rememberSaveable { mutableStateOf(ChatExportFormat.Backup) }
    var exportMemory by rememberSaveable { mutableStateOf(false) }
    var exportAuthorNote by rememberSaveable { mutableStateOf(false) }
    var exportPromptOverrides by rememberSaveable { mutableStateOf(false) }
    var exportDraft by rememberSaveable { mutableStateOf(false) }
    var search by rememberSaveable { mutableStateOf("") }
    var searchScope by rememberSaveable { mutableStateOf(ConversationSearchScope.All) }
    var archivedOnly by rememberSaveable { mutableStateOf(false) }
    var draftsOnly by rememberSaveable { mutableStateOf(false) }
    var readingOnly by rememberSaveable { mutableStateOf(false) }
    val readingIds = remember(state.conversations) { state.conversations.mapTo(mutableSetOf(), Conversation::id) }
    val readingChats = rememberChatsWithReadingPositions(
        readingIds, state.active?.conversation?.id, state.active?.readingPosition != null, tavern::chatsWithReadingPositions,
    )
    var groupFilter by rememberSaveable { mutableStateOf<String?>(null) }
    val groups = remember(state.conversations) { conversationGroupNames(state.conversations.map(Conversation::chatGroup)) }
    val selectedGroup = groupFilter?.takeIf { it.isEmpty() || groups.any { group -> matchesConversationGroup(group, it) } }
    LaunchedEffect(groupFilter, selectedGroup, state.conversations.isNotEmpty()) {
        if (state.conversations.isNotEmpty() && groupFilter != selectedGroup) groupFilter = selectedGroup
    }
    val term = search.trim()
    val searching = term.isNotEmpty() || searchScope.bookmarkedOnly
    val scopedChats = remember(state.conversations, archivedOnly, searching, selectedGroup) {
        conversationSearchCandidates(
            state.conversations, archivedOnly, searching, Conversation::isArchived, Conversation::isPinned,
        ).filter { matchesConversationGroup(it.chatGroup, selectedGroup) }
    }
    val conversations = remember(scopedChats, draftsOnly, state.draftChats, readingOnly, readingChats) {
        if (!draftsOnly && !readingOnly) scopedChats
        else scopedChats.filter { (!draftsOnly || it.id in state.draftChats) && (!readingOnly || it.id in readingChats) }
    }
    val ids = remember(conversations) { conversations.map { it.id } }
    val results = conversationMessageMatches(term, searchScope, ids, conversations, tavern::findConversationMessages)
    val conversationList = key(term, searchScope, archivedOnly, selectedGroup, draftsOnly, readingOnly) { rememberLazyListState() }
    var showCreateCharacter by rememberSaveable { mutableStateOf(false) }
    var recentMigratedChatsOpen by rememberSaveable { mutableStateOf(false) }
    var localBackupsOpen by rememberSaveable { mutableStateOf(false) }
    val recentMigratedChats = remember(state.conversations, state.lastMigratedChatIds) {
        state.conversations.filter { it.id in state.lastMigratedChatIds }
    }
    val latestMigratedChats by rememberUpdatedState(recentMigratedChats)
    val readyForShare = state.canModifyChats && !state.showConnection && state.modelRecovery == null &&
        state.imported == null && state.libraryRestore == null && state.chatImportPreview == null &&
        state.chatImportBatch == null && state.chatImportResult == null &&
        !showCreateCharacter && !recentMigratedChatsOpen && !localBackupsOpen
    LaunchedEffect(pendingShared, readyForShare, state.sharedCardLink) {
        if (pendingShared != null && readyForShare && state.sharedCardLink == null &&
            tavern.importSharedDocument(pendingShared.uri, pendingShared.mimeType) != null
        ) {
            consumeShared()
        }
    }
    fun showArchive(show: Boolean) {
        archivedOnly = show
        search = ""
    }
    val createDocument = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val id = exportId
        exportId = null
        val options = SillyTavernExportOptions(exportMemory, exportAuthorNote, exportPromptOverrides)
        exportMemory = false
        exportAuthorNote = false
        exportPromptOverrides = false
        val uri = result.data?.data
        if (result.resultCode == Activity.RESULT_OK && id != null && uri != null) {
            tavern.exportChat(uri, id, exportFormat, options, exportDraft)
        }
    }
    var libraryCardId by rememberSaveable { mutableStateOf<String?>(null) }
    var libraryCardSourceId by rememberSaveable { mutableStateOf<String?>(null) }
    val createLibraryCard = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val id = libraryCardId
        val sourceId = libraryCardSourceId
        libraryCardId = null
        libraryCardSourceId = null
        val uri = result.data?.data
        if (result.resultCode == Activity.RESULT_OK && id != null && uri != null) {
            tavern.exportLibraryCard(uri, id, sourceId)
        }
    }
    fun exportLibraryCard(character: LibraryCharacter<Conversation>) {
        libraryCardId = character.id
        libraryCardSourceId = character.source?.id?.takeUnless { character.saved }
        val (mime, filename) = cardExportTarget(character.format)
        createLibraryCard.launch(exportDocument(mime, filename))
    }
    val exportLibrary = rememberLibraryExporter(tavern)
    var backupExportSourceId by rememberSaveable { mutableStateOf<String?>(null) }
    var backupExportSubset by rememberSaveable(stateSaver = LocalBackupSubsetSaver) { mutableStateOf<LibraryExportSubset?>(null) }
    val createBackupVersion = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        val sourceId = backupExportSourceId
        val subset = backupExportSubset
        backupExportSourceId = null
        backupExportSubset = null
        if (uri != null && sourceId != null) tavern.exportLocalBackup(uri, sourceId, subset)
    }
    fun export(
        conversation: Conversation,
        format: ChatExportFormat,
        options: SillyTavernExportOptions,
        includeDraft: Boolean,
    ) {
        exportId = conversation.id
        exportFormat = format
        exportMemory = options.includeMemory
        exportAuthorNote = options.includeAuthorNote
        exportPromptOverrides = options.includePromptOverrides
        exportDraft = includeDraft
        val (mime, filename) = when (format) {
            ChatExportFormat.Backup -> "application/zip" to "nicecard-conversation.zip"
            ChatExportFormat.SillyTavern -> "application/octet-stream" to "nicecard-conversation.jsonl"
            ChatExportFormat.SillyTavernGroup -> "application/octet-stream" to "nicecard-group-chat.jsonl"
            ChatExportFormat.Markdown -> "text/markdown" to ChatExports.markdownFilename(conversation.title)
            ChatExportFormat.Html -> "text/html" to ChatExports.htmlFilename(conversation.title)
            ChatExportFormat.OriginalCard -> cardExportTarget(tavern.cardFormat(conversation))
        }
        createDocument.launch(exportDocument(mime, filename))
    }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val copyLabel = stringResource(R.string.app_name)
    val copied = stringResource(R.string.message_copied)
    val copyFailed = stringResource(R.string.copy_failed)
    val copyMessage: (String) -> Unit = { text ->
        val clip = ClipData.newPlainText(copyLabel, text)
        clip.description.extras = PersistableBundle().apply {
            putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
        }
        val success = runCatching {
            requireNotNull(context.getSystemService(ClipboardManager::class.java)).setPrimaryClip(clip)
        }.isSuccess
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(if (success) copied else copyFailed)
        }
    }
    val fileNotice = state.fileNotice?.let { stringResource(it) }
    LaunchedEffect(fileNotice) {
        if (fileNotice != null) {
            snackbar.showSnackbar(fileNotice)
            tavern.dismissFileNotice()
        }
    }
    val restoreNotice = state.libraryRestoreNotice
    val restoreLabel = restoreNotice?.let {
        stringResource(when {
            it.libraryItemsOnly && it.fromSillyTavern -> R.string.backup_library_items_imported
            it.libraryItemsOnly -> R.string.backup_library_items_restored
            it.source == ChatMigrationSource.Chatbox -> R.string.chatbox_archive_imported
            it.fromSillyTavern -> R.string.sillytavern_archive_imported
            else -> R.string.library_restored
        })
    }
    val viewChatsLabel = stringResource(R.string.library_restore_view_chats)
    val openChatLabel = stringResource(R.string.open_chat)
    LaunchedEffect(restoreNotice, state.lastMigratedChatIds) {
        if (restoreNotice != null && restoreLabel != null) {
            val hasChats = restoreNotice.addsChats && recentMigratedChats.isNotEmpty()
            val onlyChat = recentMigratedChats.singleOrNull()?.takeIf { state.lastMigratedChatIds.size == 1 }
            val action = snackbar.showSnackbar(
                message = restoreLabel,
                actionLabel = (if (onlyChat != null) openChatLabel else viewChatsLabel).takeIf { hasChats },
                withDismissAction = hasChats,
                duration = if (hasChats) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            if (action == SnackbarResult.ActionPerformed) {
                val chat = onlyChat?.let { entry -> latestMigratedChats.firstOrNull { it.id == entry.id } }
                if (chat == null || tavern.open(chat) == null) recentMigratedChatsOpen = true
            }
            tavern.dismissLibraryRestoreNotice()
        }
    }
    state.archiveMove?.let { move ->
        ArchiveMoveSnackbar(
            move = move,
            snackbar = snackbar,
            message = stringResource(when {
                move.archived && move.chatIds.size == 1 -> R.string.chat_archived
                move.archived -> R.string.selected_chats_archived
                move.chatIds.size == 1 -> R.string.chat_unarchived
                else -> R.string.selected_chats_restored
            }),
            undoLabel = stringResource(R.string.undo_archive_move),
            enabled = state.canModifyChats,
            undo = tavern::undoArchiveMove,
            dismiss = tavern::dismissArchiveMove,
        )
    }
    val notice = state.notice?.let { stringResource(it) }
    LaunchedEffect(notice) {
        if (notice != null) {
            snackbar.showSnackbar(notice)
            tavern.dismissNotice()
        }
    }
    val active = state.active
    LaunchedEffect(active?.conversation?.id) {
        if (active != null) showCreateCharacter = false
        if (archivedOnly && active?.conversation?.isArchived == false) showArchive(false)
    }
    BackHandler(enabled = state.showConnection || active != null || archivedOnly) {
        when {
            state.showConnection -> tavern.dismissConnection()
            active != null -> tavern.home()
            else -> showArchive(false)
        }
    }
    val destination = when {
        state.restoringOpenChat -> "restore"
        state.showConnection -> "modelConnection"
        else -> active?.conversation?.id ?: "home"
    }
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().screenEntrance(destination)) {
            when {
                state.restoringOpenChat -> LinearProgressIndicator(Modifier.fillMaxWidth())
                state.showConnection -> ConnectionScreen(state, tavern)
                active != null -> MobileReaderTheme(appearance) {
                    ConversationScreen(
                        state,
                        active,
                        tavern,
                        replyText = replyText,
                        findShortcut = findShortcut,
                        copy = copyMessage,
                        importHistory = { pickHistory(active.conversation.id) },
                        chooseContinuationCard = {
                            continuationSourceId = active.conversation.id
                            continuationPicker.launch(cardTypes)
                        },
                        chooseReplyCharacter = {
                            replyCharacterSourceId = active.conversation.id
                            replyCharacterPicker.launch(cardTypes)
                        },
                        selectWorldInfo = { merge ->
                            worldChatId = active.conversation.id
                            mergeWorldFile = merge
                            worldPicker.launch(arrayOf("*/*"))
                        },
                        exportWorldInfo = { attachedName ->
                            worldExportId = active.conversation.id
                            worldExportAttachment = attachedName
                            worldExporter.launch("nicecard-world-info.json")
                        },
                        saveImage = { image ->
                            tavern.prepareChatImageExport(image) { imageExporter.launch("nicecard-image.jpg") } != null
                        },
                        exportLibrary = exportLibrary,
                        export = { format, options, includeDraft -> export(active.conversation, format, options, includeDraft) },
                    )
                }
                else -> HomeScreen(
                    state,
                    archivedOnly,
                    { showArchive(!archivedOnly) },
                    search,
                    { search = it },
                    searchScope,
                    { searchScope = it },
                    selectedGroup,
                    { groupFilter = it },
                    draftsOnly,
                    { draftsOnly = it },
                    readingOnly,
                    { readingOnly = it },
                    readingChats,
                    { showCreateCharacter = true },
                    pickCard = { picker.launch(cardTypes) },
                    pickHistory = { pickHistory() },
                    copyVersion = copyMessage,
                    openRecentMigratedChats = ({ recentMigratedChatsOpen = true }).takeIf { recentMigratedChats.isNotEmpty() },
                    openLocalBackups = { localBackupsOpen = true },
                    exportLibrary = exportLibrary,
                    pickLibraryCard = { libraryPicker.launch(cardTypes) },
                    pickLibraryHistory = { character -> pickHistory(character.source?.id, character.id) },
                    exportLibraryCard = ::exportLibraryCard,
                    tavern = tavern,
                    groups = groups,
                    listState = conversationList,
                    scopedChats = scopedChats,
                    conversations = conversations,
                    results = results,
                )
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
    state.modelRecovery?.takeIf { it.chatId == active?.conversation?.id }?.let { pending ->
        key(pending.chatId) {
            ModelRecoveryDialog(
                models = state.profiles.entries.filterNot { it.id == pending.failedModel },
                title = stringResource(R.string.choose_replacement_model),
                searchLabels = savedModelSearchLabels(),
                message = if (pending.resumingRound) {
                    stringResource(R.string.choose_model_to_resume_round)
                } else stringResource(
                    when (pending.failureMessage) {
                        R.string.interrupted_reply_saved, R.string.partial_reply_rate -> R.string.choose_model_to_resume_reply
                        R.string.error_quota, R.string.partial_reply_quota -> R.string.choose_model_after_quota
                        R.string.error_image_input -> R.string.choose_model_after_image_error
                        R.string.error_auth, R.string.error_endpoint, R.string.error_model_unavailable,
                        R.string.error_network, R.string.error_rate ->
                            R.string.choose_model_to_retry_reply
                        else -> R.string.choose_replacement_model_message
                    },
                ),
                confirm = stringResource(R.string.use_model_and_continue),
                cancel = stringResource(R.string.cancel),
                enabled = state.canModifyChats,
                error = state.error?.takeIf { it == R.string.error_chat_model_save }?.let { stringResource(it) },
                connectionName = { connectionName(it) },
                dismiss = tavern::cancelModelRecovery,
                sendWithModel = tavern::sendWithModel,
            )
        }
    }
    val creatingCharacter = showCreateCharacter && active == null
    if (creatingCharacter) {
        CharacterDialog(
            labels = characterLabels(editing = false),
            saving = state.working,
            error = state.error?.takeIf { it == R.string.error_character_create || state.imported != null }
                ?.let { stringResource(it) },
            onDismiss = { showCreateCharacter = false },
            choosingFrom = state.imported?.card,
            openingRole = state.imported?.openingRole ?: UserRole(),
            openingOptions = { greeting ->
                state.imported?.let { selection ->
                    OpeningRolePicker(
                        savedRoles = state.savedUserRoles,
                        initialRole = selection.initialRole,
                        currentRole = selection.openingRole,
                        editLabel = stringResource(R.string.edit_opening_role),
                        labels = openingRoleLabels(),
                        label = stringResource(R.string.opening_user_role, selection.openingRole.displayName),
                        enabled = !state.working,
                        select = tavern::chooseOpeningRole,
                    )
                    NewChatOpeningSettings(tavern, state, selection) { line, settings ->
                        tavern.characterOpeningWorldBookTrial(state, selection.copy(openingSettings = settings), greeting, line)
                    }
                }
            },
            onBackToEdit = tavern::dismissImport,
            onStartChat = tavern::confirmImport,
            onSave = { details, alternatives ->
                tavern.createCharacter(details, alternatives.orEmpty())
            },
        )
    } else {
        state.imported?.let { selection ->
            ImportDialog(
                selection, state.working, state.error, state.savedUserRoles,
                tavern::chooseOpeningRole, tavern::dismissImport, tavern::confirmImport, tavern::saveImportedCard,
            ) { greeting ->
                NewChatOpeningSettings(tavern, state, selection) { line, settings ->
                    tavern.characterOpeningWorldBookTrial(state, selection.copy(openingSettings = settings), greeting, line)
                }
            }
        }
    }
    if (recentMigratedChatsOpen) {
        val fallbackTitle = stringResource(R.string.plain_chat)
        ChatPickerDialog(
            title = stringResource(R.string.library_restored_chats),
            chats = recentMigratedChats,
            enabled = state.canSwitchChats,
            empty = stringResource(R.string.library_restored_chats_empty),
            describe = { libraryChatSummary(it) },
            closeLabel = stringResource(R.string.close_models),
            close = { recentMigratedChatsOpen = false },
            open = { chat ->
                if (tavern.open(chat) != null) recentMigratedChatsOpen = false
            },
            search = ChatPickerSearch(
                label = stringResource(R.string.library_restored_chats_search),
                clear = stringResource(R.string.clear_search),
                noMatches = stringResource(R.string.no_matching_chats),
                title = { it.title.ifBlank { fallbackTitle } },
                itemKey = Conversation::id,
            ),
        )
    }
    if (localBackupsOpen) LocalBackupDialog(
        backups = tavern.localBackups,
        labels = localBackupLabels(),
        canEdit = state.canModifyChats,
        error = state.error?.takeIf { it == R.string.error_local_backup }?.let { stringResource(it) },
        setEnabled = { tavern.setLocalBackupsEnabled(it) },
        create = { tavern.createLocalBackup() },
        preview = { version, label -> tavern.previewLocalBackup(version, label) { localBackupsOpen = false } },
        close = { localBackupsOpen = false },
    )
    state.libraryRestore?.takeUnless { state.libraryRestoreHidden }?.let { preview ->
        val sourceId = preview.selectionSourceId
        val version = preview.localVersion
        fun exportVersion(subset: LibraryExportSubset? = null) {
            val source = version ?: return
            backupExportSourceId = sourceId
            backupExportSubset = subset
            createBackupVersion.launch(source.portableFilename(subset))
        }
        val isMigration = preview.migration != null
        val chooseTitle = stringResource(if (isMigration) R.string.backup_choose_import_chats else R.string.backup_choose_chats)
        val selectedAction = if (isMigration) R.string.backup_import_selected else R.string.backup_restore_selected
        var choosingChats by rememberSaveable(sourceId) { mutableStateOf(false) }
        var viewingItems by rememberSaveable(sourceId) { mutableStateOf(false) }
        var libraryItemsOnly by rememberSaveable(sourceId) { mutableStateOf(preview.libraryItemsOnly) }
        val itemSelection = preview.itemSelection
        val itemsOnly = itemSelection != null || if (state.restoringLibrary) preview.libraryItemsOnly else libraryItemsOnly
        if (choosingChats) BackupChatSelection(
            sourceId = sourceId,
            labels = ChatSelectionLabels(
                title = chooseTitle,
                search = stringResource(R.string.search_chat_titles),
                clear = stringResource(R.string.clear_search),
                noMatches = stringResource(R.string.no_matching_chats),
                archived = stringResource(R.string.view_archived),
                action = { count -> stringResource(selectedAction, count) },
                close = stringResource(R.string.back),
                detail = stringResource(when {
                    version != null -> R.string.local_backup_export_subset_notice
                    isMigration -> R.string.backup_import_selected_detail
                    else -> R.string.backup_restore_selected_detail
                }),
                selectResults = stringResource(R.string.select_all_results),
                clearSelection = stringResource(R.string.clear_selection),
                searchTitlesOrGroups = stringResource(R.string.search_chat_titles_or_groups),
                onlyArchived = stringResource(R.string.only_archived_chats),
                selectedOutsideResults = { count -> stringResource(R.string.backup_selected_outside_results, count) },
                messageCount = { count -> pluralStringResource(R.plurals.backup_chat_message_count, count, count) },
                preview = stringResource(R.string.backup_preview_chat),
                previewDescription = { title -> context.getString(R.string.backup_preview_chat_named, title) },
                alternateAction = if (version != null) ({ count -> stringResource(R.string.local_backup_export_selected, count) }) else null,
            ),
            previewLabels = BackupChatPreviewLabels(
                loading = stringResource(R.string.backup_loading_chats),
                failure = stringResource(R.string.backup_preview_chat_error),
                empty = stringResource(R.string.backup_preview_chat_empty),
                omitted = { shown, total -> stringResource(R.string.backup_preview_chat_recent, shown, total) },
                player = stringResource(R.string.you),
                assistant = stringResource(R.string.assistant),
                back = stringResource(R.string.back),
            ),
            untitled = stringResource(R.string.plain_chat),
            pictureMessage = stringResource(R.string.bookmarked_picture_message),
            loading = stringResource(R.string.backup_loading_chats),
            failureMessage = stringResource(R.string.backup_chat_list_error),
            load = { tavern.readLibraryRestoreChats(preview) },
            loadPreview = { chat -> tavern.readLibraryRestoreChatPreview(preview, chat) },
            restore = { selection ->
                choosingChats = false
                tavern.confirmLibraryRestore(selection)
            },
            close = { choosingChats = false },
            export = if (version != null) ({
                exportVersion(LibraryExportSubset.Chats(it.positions, it.sourceHash))
            }) else null,
        ) else if (viewingItems) BackupLibraryItems(
            sourceId = sourceId,
            labels = BackupLibraryItemLabels(
                title = stringResource(R.string.backup_view_library_items),
                search = stringResource(R.string.backup_search_library_items),
                clear = stringResource(R.string.clear_search),
                noMatches = stringResource(R.string.backup_no_matching_items),
                allTypes = stringResource(R.string.backup_all_item_types),
                selectAllResults = stringResource(R.string.select_all_results),
                clearSelection = stringResource(R.string.clear_selection),
                selectedOutsideResults = { count -> stringResource(R.string.backup_items_outside_results, count) },
                unnamed = stringResource(R.string.backup_unnamed_item),
                loading = stringResource(R.string.backup_loading_items),
                failure = stringResource(R.string.backup_item_list_error),
                back = stringResource(R.string.back),
                action = { count -> stringResource(selectedAction, count) },
                exportAction = if (version != null) ({ count -> stringResource(R.string.local_backup_export_selected, count) }) else null,
                exportNotice = stringResource(R.string.local_backup_export_subset_notice),
                category = { kind ->
                    stringResource(when (kind) {
                        LibraryItemKind.CharacterCard -> R.string.restore_library_cards
                        LibraryItemKind.WorldBook -> R.string.saved_world_books
                        LibraryItemKind.OpeningTemplate -> R.string.opening_templates
                        LibraryItemKind.UserRole -> R.string.saved_roles
                        LibraryItemKind.GenerationPreset -> R.string.generation_presets
                        LibraryItemKind.QuickPhrase -> R.string.quick_phrases
                    })
                },
            ),
            load = { tavern.readLibraryRestoreItems(preview) },
            restore = { selection ->
                viewingItems = false
                tavern.confirmLibraryRestore(itemSelection = selection)
            },
            close = { viewingItems = false },
            initialSelection = itemSelection?.positions.orEmpty(),
            export = if (version != null) ({
                exportVersion(LibraryExportSubset.Items(it.positions, it.sourceHash))
            }) else null,
        ) else LibraryRestoreDialog(
            filename = preview.filename,
            overview = when {
                itemSelection != null -> itemSelection.overview()
                itemsOnly -> preview.overview.withoutChats()
                preview.selection != null -> LibraryBackupOverview(preview.selection.positions.size, 0, 0, false)
                else -> preview.overview
            },
            labels = LibraryRestoreLabels(
                title = stringResource(when (preview.migration?.source) {
                    ChatMigrationSource.Chatbox -> R.string.import_chatbox_archive
                    ChatMigrationSource.SillyTavern -> R.string.import_sillytavern_archive
                    null -> R.string.restore_library_title
                }),
                chats = stringResource(R.string.view_chats),
                archived = stringResource(R.string.archived_chats),
                cards = stringResource(R.string.restore_library_cards),
                rolesIncluded = stringResource(R.string.restore_library_roles),
                generationPresets = stringResource(R.string.generation_presets),
                presetMerge = stringResource(R.string.restore_library_preset_merge),
                savedWorldBooks = stringResource(R.string.saved_world_books),
                quickPhrases = stringResource(R.string.quick_phrases),
                openingTemplates = stringResource(R.string.opening_templates),
                bookMerge = stringResource(R.string.restore_library_world_book_merge),
                skippedFiles = stringResource(R.string.sillytavern_archive_skipped),
                images = stringResource(R.string.sillytavern_archive_images),
                skippedImages = stringResource(R.string.sillytavern_archive_skipped_images),
                chatCopies = stringResource(R.string.restore_library_chat_copies),
                restoring = stringResource(if (preview.migration == null) R.string.restoring_library else R.string.sillytavern_archive_importing),
                restoreProgress = { processed, total -> context.getString(R.string.library_restore_progress, processed, total) },
                cancelling = stringResource(R.string.library_restore_cancelling),
                saving = stringResource(R.string.library_restore_saving),
                cancelled = stringResource(R.string.library_restore_cancelled),
                restore = when {
                    itemSelection != null -> stringResource(selectedAction, itemSelection.positions.size)
                    itemsOnly && isMigration -> stringResource(R.string.backup_import_library_items)
                    itemsOnly -> stringResource(R.string.backup_restore_library_items)
                    preview.selection != null -> stringResource(selectedAction, preview.selection.positions.size)
                    isMigration -> stringResource(R.string.import_sillytavern_archive_action)
                    else -> stringResource(R.string.restore_library_action)
                },
                chooseChats = chooseTitle,
                viewItems = stringResource(R.string.backup_view_library_items),
                onlyLibraryItems = stringResource(if (isMigration) R.string.backup_import_only_items else R.string.backup_restore_only_items),
                runInBackground = stringResource(R.string.library_restore_background),
                cancel = stringResource(if (version != null) R.string.back_to_backup_history else R.string.cancel),
            ),
            restoring = state.restoringLibrary,
            canConfirm = state.canModifyChats,
            task = state.libraryRestoreTask,
            background = { tavern.showLibraryRestore(false) },
            error = if (state.libraryRestoreFailed) stringResource(R.string.error_library_restore) else null,
            cancel = {
                tavern.dismissLibraryRestore()
                if (version != null) localBackupsOpen = true
            },
            confirm = { tavern.confirmLibraryRestore(libraryItemsOnly = itemsOnly) },
            chooseChats = if (!itemsOnly && preview.overview.chatCount > 0) ({ choosingChats = true }) else null,
            viewItems = if (preview.selectedChats == null && preview.overview.hasLibraryItems) ({ viewingItems = true }) else null,
            libraryItemsOnly = itemsOnly,
            changeLibraryItemsOnly = if (itemSelection == null && preview.selectedChats == null && preview.overview.chatCount > 0 &&
                preview.overview.hasLibraryItems
            ) ({ libraryItemsOnly = it }) else null,
            skippedFiles = preview.migration?.skippedFiles?.takeIf { !itemsOnly && preview.selectedChats == null } ?: 0,
            importedImages = preview.migration?.importedImages?.takeIf { !itemsOnly && preview.selectedChats == null } ?: 0,
            skippedImages = preview.migration?.skippedImages?.takeIf { !itemsOnly && preview.selectedChats == null } ?: 0,
            sourceNote = if (itemsOnly || preview.migration == null || preview.overview.chatCount == 0) null
            else stringResource(if (preview.migration.source == ChatMigrationSource.Chatbox) R.string.chatbox_archive_scope
                else R.string.sillytavern_archive_scope),
            exportVersion = version?.let {
                BackupVersionExport(
                    label = stringResource(R.string.local_backup_export_version),
                    details = stringResource(R.string.local_backup_export_details),
                    chooseDestination = { exportVersion() },
                )
            },
        )
    }
    PendingChatImportDialog(state, tavern)
    state.chatImportBatch?.let { batch ->
        ChatImportBatchDialog(
            batch = batch,
            labels = ChatImportBatchLabels(
                title = stringResource(R.string.chat_import_batch_title),
                hint = stringResource(R.string.chat_import_batch_hint),
                card = { context.getString(R.string.chat_import_preview_card, it) },
                matchedCard = { context.getString(R.string.chat_import_preview_matched_card, it) },
                matchedGroup = { count, total -> context.getString(R.string.chat_import_batch_matched_group, count, total) },
                useMatches = stringResource(R.string.chat_import_batch_use_matches),
                unnamedFile = stringResource(R.string.chat_import_unnamed_file),
                confirm = { context.getString(R.string.chat_import_batch_confirm, it) },
                importing = stringResource(R.string.chat_import_batch_importing),
                cancel = stringResource(R.string.cancel),
            ),
            busy = state.working,
            error = state.error?.takeIf { it == R.string.error_import_history }?.let { stringResource(it) },
            dismiss = { tavern.dismissChatImportBatch(batch) },
            confirm = { selection, useMatches -> tavern.confirmChatImportBatch(batch, selection, useMatches) },
        )
    }
    state.chatImportResult?.let { result ->
        LaunchedEffect(result) {
            if (state.active == null && result.added > 0) showArchive(false)
        }
        val chats = remember(state.conversations, result) { state.conversations.filter { it.id in result.importedIds } }
        val fallbackTitle = stringResource(R.string.plain_chat)
        ChatImportResultDialog(
            result,
            ChatImportResultLabels(
                title = stringResource(R.string.chat_import_result_title),
                summary = if (result.failures.isEmpty()) null
                else stringResource(R.string.chat_import_result_summary, result.added, result.failures.size),
                fileIssue = {
                    val label = when (it) {
                        ChatImportIssue.ReadFailed -> R.string.chat_import_file_read_failed
                        ChatImportIssue.SaveFailed -> R.string.chat_import_file_save_failed
                        ChatImportIssue.LibraryBackup -> R.string.chat_import_file_library
                        ChatImportIssue.ReviewedMatchChanged -> R.string.chat_import_file_match_changed
                        ChatImportIssue.SpeakerSettingsLimit -> R.string.chat_import_file_speaker_limit
                    }
                    context.getString(label)
                },
                unnamedFile = stringResource(R.string.chat_import_unnamed_file),
                close = stringResource(R.string.close_models),
                openChat = openChatLabel,
                viewChats = viewChatsLabel,
                chatsTitle = stringResource(R.string.chat_import_result_chats),
                emptyChats = stringResource(R.string.chat_import_result_empty),
                back = stringResource(R.string.back),
            ),
            chats = chats,
            enabled = state.canSwitchChats,
            describe = { libraryChatSummary(it) },
            search = ChatPickerSearch(
                label = stringResource(R.string.library_restored_chats_search),
                clear = stringResource(R.string.clear_search),
                noMatches = stringResource(R.string.no_matching_chats),
                title = { it.title.ifBlank { fallbackTitle } },
                itemKey = Conversation::id,
            ),
            open = { if (tavern.open(it) != null) tavern.dismissChatImportResult() },
            dismiss = tavern::dismissChatImportResult,
        )
    }
    state.sharedCardLink?.let { link ->
        key(link) {
            var showLink by remember { mutableStateOf(false) }
            LaunchedEffect(readyForShare) {
                if (readyForShare) showLink = true
            }
            if (showLink) {
                val close = { tavern.dismissSharedCardLink(link) }
                CardLinkDialog(
                    labels = cardLinkLabels(),
                    cancel = stringResource(R.string.cancel),
                    busy = state.working || state.streaming,
                    error = cardLinkError(state.error),
                    download = { tavern.downloadCard(it, close) },
                    close = close,
                    initialAddress = link.toString(),
                )
            }
        }
    }
}

@Composable
private fun historicalSpeakerControls(
    names: List<String>,
    save: (Map<String, LibraryCharacter<Conversation>?>, () -> Unit) -> Unit,
): HistoricalSpeakerControls<Conversation> {
    val resources = LocalContext.current.resources
    return HistoricalSpeakerControls(
        names = names,
        title = stringResource(R.string.historical_speakers_title),
        explanation = stringResource(R.string.historical_speakers_explanation),
        chooseCard = stringResource(R.string.historical_speakers_choose),
        noMatch = stringResource(R.string.historical_speakers_no_match),
        multipleMatches = stringResource(R.string.historical_speakers_multiple),
        skip = stringResource(R.string.historical_speakers_skip),
        skipped = stringResource(R.string.historical_speakers_skipped),
        add = { resources.getString(R.string.historical_speakers_add, it) },
        back = stringResource(R.string.back),
        save = save,
    )
}

@Composable
private fun PendingChatImportDialog(state: TavernState, tavern: TavernViewModel) {
    val preview = state.chatImportPreview ?: return
    val resources = LocalContext.current.resources
    var choosingCard by rememberSaveable { mutableStateOf(false) }
    var reviewingSpeakers by rememberSaveable { mutableStateOf(false) }
    val worldBookPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) tavern.selectChatImportWorldBook(preview, uri)
    }
    if (reviewingSpeakers) {
        val cards by rememberSpeakerLibrary(state.characterLibraryRevision, tavern::listCharacters)
        val controls = historicalSpeakerControls(preview.groupSpeakers) { selection, done ->
            tavern.selectChatImportSpeakers(preview, selection, done)
        }.copy(
            title = stringResource(R.string.chat_import_speakers_review),
            explanation = stringResource(R.string.chat_import_speakers_hint),
            add = { count ->
                if (count == 0) resources.getString(R.string.chat_import_speakers_clear)
                else resources.getString(R.string.chat_import_speakers_apply, count)
            },
            initialAssignments = preview.groupAssignments,
            suggestUnassigned = false,
        )
        HistoricalSpeakersDialog(
            controls, cards, characterListLabels(), !state.working,
            error = state.error?.takeIf { it == R.string.chat_import_speakers_error }?.let { stringResource(it) },
            close = { reviewingSpeakers = false },
        )
        return
    }
    if (choosingCard) {
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) tavern.selectChatImportCard(preview, uri) { choosingCard = false }
        }
        ChatCharacterPicker(
            title = stringResource(R.string.chat_import_preview_choose_card),
            hint = stringResource(R.string.chat_import_preview_card_hint),
            importLabel = stringResource(R.string.continue_character_file),
            closeLabel = stringResource(R.string.back),
            listLabels = characterListLabels().copy(empty = stringResource(R.string.continue_character_empty)),
            enabled = !state.working,
            error = state.error?.takeIf { it == R.string.chat_import_preview_card_error }?.let { stringResource(it) },
            revision = state.characterLibraryRevision,
            load = tavern::listCharacters,
            loadPortrait = { tavern.readLibraryPortrait(it)?.let(::decodeCardPortrait) },
            sourceLabel = { librarySourceLabel(it) },
            choose = { tavern.selectChatImportCard(preview, it) { choosingCard = false } },
            importCard = { picker.launch(characterCardMimeTypes()) },
            close = { choosingCard = false },
            recentSpeakers = emptyList(),
            recentHeading = "",
            libraryHeading = stringResource(R.string.character_library),
            chooseSavedSpeaker = {},
        )
        return
    }
    ChatImportPreviewDialog(
        preview = preview,
        labels = ChatImportPreviewLabels(
            title = stringResource(R.string.chat_import_preview_title),
            unnamed = stringResource(R.string.plain_chat),
            messages = { resources.getString(R.string.chat_import_preview_count, it) },
            recent = { shown, total -> resources.getString(R.string.backup_preview_chat_recent, shown, total) },
            card = { resources.getString(R.string.chat_import_preview_card, it) },
            matchedCard = { resources.getString(R.string.chat_import_preview_matched_card, it) },
            chooseCard = stringResource(R.string.chat_import_preview_choose_card),
            changeCard = stringResource(R.string.chat_import_preview_change_card),
            clearCard = stringResource(R.string.chat_import_preview_clear_card),
            reviewSpeakers = stringResource(R.string.chat_import_speakers_review),
            assignedSpeakers = { assigned, total -> resources.getString(R.string.chat_import_speakers_assigned, assigned, total) },
            speakerSettingsLimited = stringResource(R.string.chat_import_speakers_limit),
            worldBook = { resources.getString(R.string.chat_import_preview_world_book, it) },
            missingWorldBook = { resources.getString(R.string.chat_import_world_book_missing, it) },
            chooseWorldBook = stringResource(R.string.chat_import_world_book_choose),
            changeWorldBook = stringResource(R.string.chat_import_world_book_change),
            clearWorldBook = stringResource(R.string.chat_import_world_book_clear),
            worldBookLimited = stringResource(R.string.world_info_limited),
            hasDraft = stringResource(R.string.chat_import_preview_has_draft),
            empty = stringResource(R.string.backup_preview_chat_empty),
            player = stringResource(R.string.you),
            assistant = preview.card?.name ?: stringResource(R.string.assistant),
            picture = stringResource(R.string.bookmarked_picture_message),
            confirm = stringResource(R.string.chat_import_preview_confirm),
            cancel = stringResource(R.string.cancel),
        ),
        saving = state.working,
        error = state.error?.takeIf {
            it == R.string.chat_import_preview_save_error || it == R.string.chat_import_world_book_error
        }?.let { stringResource(it) },
        close = { tavern.dismissChatImport(preview) },
        confirm = { tavern.confirmChatImport(preview) },
        chooseCard = { choosingCard = true },
        clearCard = { tavern.clearChatImportCard(preview) },
        chooseWorldBook = { worldBookPicker.launch(arrayOf("*/*")) },
        clearWorldBook = { tavern.selectChatImportWorldBook(preview, null) },
        reviewSpeakers = { reviewingSpeakers = true },
    )
}

@Composable
private fun cardLinkLabels() = CardLinkLabels(
    title = stringResource(R.string.import_card_link),
    field = stringResource(R.string.card_link_field),
    hint = stringResource(R.string.card_link_hint),
    invalid = stringResource(R.string.card_link_invalid),
    download = stringResource(R.string.card_link_download),
    downloading = stringResource(R.string.card_link_downloading),
)

@Composable
private fun cardLinkError(error: Int?): String? = when (error) {
    R.string.error_download_card, R.string.error_downloaded_card -> stringResource(error)
    else -> null
}

private fun LoreRole.labelResource(): Int = when (this) {
    LoreRole.System -> R.string.world_rules_system
    LoreRole.User -> R.string.world_rules_user
    LoreRole.Assistant -> R.string.assistant
}

@Composable
private fun characterCardInfoLabels(): CharacterCardInfoLabels {
    val context = LocalContext.current
    return CharacterCardInfoLabels(
        action = stringResource(R.string.card_details),
        creator = { context.getString(R.string.card_details_creator, it) },
        version = { context.getString(R.string.card_details_version, it) },
        notes = stringResource(R.string.card_details_notes),
        description = stringResource(R.string.card_details_description),
        personality = stringResource(R.string.character_personality),
        scenario = stringResource(R.string.character_scenario),
        examples = stringResource(R.string.character_examples),
        tags = stringResource(R.string.character_tags),
        systemPrompt = stringResource(R.string.character_system_prompt),
        postHistory = stringResource(R.string.character_reply_instructions),
        characterNote = stringResource(R.string.character_note),
        notePlacement = { context.getString(R.string.character_note_placement, it.depth, context.getString(it.role.labelResource())) },
        empty = stringResource(R.string.card_details_empty),
        unavailable = stringResource(R.string.card_details_unavailable),
        startChat = stringResource(R.string.start_chat),
        close = stringResource(R.string.close_models),
    )
}

@Composable
private fun characterLabels(editing: Boolean): CharacterLabels {
    val context = LocalContext.current
    return CharacterLabels(
        title = stringResource(if (editing) R.string.edit_character else R.string.create_character),
        name = stringResource(R.string.character_name),
        description = stringResource(R.string.character_description),
        greeting = stringResource(R.string.character_opening_optional),
        extraSettings = { expanded ->
            val label = if (expanded) R.string.character_hide_settings else R.string.character_more_settings
            context.getString(label)
        },
        tags = stringResource(R.string.character_tags),
        tagsHint = stringResource(R.string.character_tags_hint),
        personality = stringResource(R.string.character_personality),
        scenario = stringResource(R.string.character_scenario),
        examples = stringResource(R.string.character_examples),
        systemPrompt = stringResource(R.string.character_system_prompt),
        systemPromptHint = stringResource(R.string.character_system_prompt_hint),
        postHistory = stringResource(R.string.character_reply_instructions),
        note = CharacterNoteLabels(
            content = stringResource(R.string.character_note),
            depth = stringResource(R.string.world_rules_depth),
            depthHint = stringResource(R.string.world_rules_depth_hint),
            invalidDepth = stringResource(R.string.world_rules_invalid_depth, CharacterNote.MAX_DEPTH),
            messageRole = stringResource(R.string.world_rules_role),
            role = { context.getString(it.labelResource()) },
        ),
        alternateOpenings = { count, expanded ->
            val label = if (expanded) R.string.character_hide_alternate_openings else R.string.character_alternate_openings
            context.getString(label, count)
        },
        alternateOpening = { context.getString(R.string.character_alternate_opening, it) },
        addOpening = stringResource(R.string.character_add_opening),
        removeOpening = { context.getString(R.string.character_remove_opening, it) },
        chooseOpening = stringResource(R.string.select_greeting),
        openingOption = { context.getString(R.string.greeting_option, it) },
        withoutOpening = stringResource(R.string.start_without_opening),
        openingPreview = openingPreviewLabels(),
        startChat = stringResource(R.string.start_chat),
        back = stringResource(R.string.back),
        lengthWarning = { context.getString(R.string.character_length_warning, it) },
        confirm = stringResource(if (editing) R.string.save_chat_title else R.string.create_and_chat),
        cancel = stringResource(R.string.cancel),
        hint = if (editing) stringResource(R.string.edit_character_hint) else null,
    )
}

@Composable
private fun LibraryRestoreStatus(state: TavernState, tavern: TavernViewModel) {
    val preview = state.libraryRestore ?: return
    if (!state.libraryRestoreHidden) return
    BackgroundLibraryRestore(
        label = stringResource(when {
            state.libraryRestoreFailed -> R.string.library_restore_review
            !state.restoringLibrary -> R.string.library_restore_retry
            preview.migration == null -> R.string.restoring_library
            else -> R.string.sillytavern_archive_importing
        }),
        restoring = state.restoringLibrary,
        open = { tavern.showLibraryRestore(true) },
        modifier = Modifier.padding(horizontal = 8.dp),
    )
}

@Composable
private fun HomeScreen(
    state: TavernState,
    archivedOnly: Boolean,
    toggleArchived: () -> Unit,
    search: String,
    changeSearch: (String) -> Unit,
    searchScope: ConversationSearchScope,
    changeSearchScope: (ConversationSearchScope) -> Unit,
    selectedGroup: String?,
    changeGroupFilter: (String?) -> Unit,
    draftsOnly: Boolean,
    changeDraftFilter: (Boolean) -> Unit,
    readingOnly: Boolean,
    changeReadingFilter: (Boolean) -> Unit,
    readingChats: Set<String>,
    createCharacter: () -> Unit,
    pickCard: () -> Unit,
    pickHistory: () -> Unit,
    copyVersion: (String) -> Unit,
    openRecentMigratedChats: (() -> Unit)?,
    openLocalBackups: () -> Unit,
    exportLibrary: (LibraryExportRequest) -> Unit,
    pickLibraryCard: () -> Unit,
    pickLibraryHistory: (LibraryCharacter<Conversation>) -> Unit,
    exportLibraryCard: (LibraryCharacter<Conversation>) -> Unit,
    tavern: TavernViewModel,
    groups: List<String>,
    listState: LazyListState,
    scopedChats: List<Conversation>,
    conversations: List<Conversation>,
    results: Result<Map<String, MessageSearchMatch<Long>>>?,
) {
    var renameId by rememberSaveable { mutableStateOf<String?>(null) }
    var matchesChatId by rememberSaveable { mutableStateOf<String?>(null) }
    var moveToGroupId by rememberSaveable { mutableStateOf<String?>(null) }
    var groupToolsOpen by rememberSaveable { mutableStateOf(false) }
    val groupLabels = chatGroupLabels()
    var characterLibraryOpen by rememberSaveable { mutableStateOf(false) }
    var savedWorldBooksOpen by rememberSaveable { mutableStateOf(false) }
    var newGroupOpen by rememberSaveable { mutableStateOf(false) }
    var freeSetupOpen by rememberSaveable { mutableStateOf(false) }
    var templatesOpen by rememberSaveable { mutableStateOf(false) }
    var templateShortcut by remember { mutableStateOf<OpeningTemplateSummary?>(null) }
    val showNewGroup = {
        tavern.chooseGroupOpeningSettings(null)
        newGroupOpen = true
    }
    val closeGroup = {
        newGroupOpen = false
        tavern.chooseGroupOpeningSettings(null)
    }
    var libraryExportOpen by rememberSaveable { mutableStateOf(false) }
    var batchArchiveDestination by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val interactive = state.canModifyChats
    val emptyHome = state.conversations.isEmpty()
    val configuration = LocalConfiguration.current
    val stackHomeActions = configuration.screenWidthDp < 600 && configuration.fontScale > 1.3f
    val hasLibraryItems = state.hasSavedCharacters || state.savedUserRoles.isNotEmpty() ||
        state.hasSavedGenerationPresets || state.hasSavedWorldBooks || state.savedQuickPhrases.isNotEmpty() ||
        state.hasSavedOpeningTemplates
    val fallback = stringResource(R.string.plain_chat)
    val term = search.trim()
    val searching = term.isNotEmpty() || searchScope.bookmarkedOnly
    val messageMatches = results?.getOrNull().orEmpty()
    val matching = remember(conversations, messageMatches, term, searchScope, fallback) {
        conversations.filter { searchScope.matches(it.title.ifBlank { fallback }, term, it.id in messageMatches) }
    }
    val filtering = searching || selectedGroup != null || draftsOnly || readingOnly
    val canBatchArchive = results?.isSuccess == true && matching.any { it.isArchived == archivedOnly }
    val resumeChat = remember(state.conversations, state.lastOpenedChatId) {
        chatToResume(state.conversations, state.lastOpenedChatId, Conversation::id, Conversation::isArchived, Conversation::updatedAt)
    }
    val openingActions = buildList {
        add(ConversationMenuAction(stringResource(R.string.set_up_free_chat)) {
            tavern.chooseFreeOpeningSettings(null)
            freeSetupOpen = true
        })
        add(ConversationMenuAction(stringResource(R.string.import_card), pickCard))
        add(ConversationMenuAction(stringResource(R.string.new_group_chat), showNewGroup))
        add(ConversationMenuAction(stringResource(R.string.create_character), createCharacter))
        if (state.hasSavedOpeningTemplates) {
            add(ConversationMenuAction(stringResource(R.string.start_from_opening_template)) { templatesOpen = true })
        }
    }
    var aboutOpen by rememberSaveable { mutableStateOf(false) }
    val about = AboutAction(
        stringResource(R.string.about_app),
        AppVersion(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE.toString()),
    ) { aboutOpen = true }
    if (aboutOpen) {
        ChatSettingsBottomSheet(about.title, back = null, dismiss = { aboutOpen = false }) { dismissThen ->
            VersionDetails(about.version, stringResource(R.string.app_version_name), "versionCode")
            Button(
                modifier = Modifier.padding(top = 14.dp).fillMaxWidth().heightIn(min = 48.dp),
                shape = MaterialTheme.shapes.medium,
                onClick = {
                    dismissThen {
                        aboutOpen = false
                        copyVersion("RoleCard Tavern · Android ${about.version.name} (versionCode ${about.version.build})")
                    }
                },
            ) { Text(stringResource(R.string.copy_version_info)) }
        }
    }
    val moreActions: @Composable () -> Unit = {
        ConversationOverflowMenu(
            description = stringResource(R.string.conversation_list_actions),
            enabled = interactive,
            showLabel = emptyHome,
            about = about,
            actions = buildList {
                openRecentMigratedChats?.let {
                    add(ConversationMenuAction(stringResource(R.string.library_restored_chats), it))
                }
                add(ConversationMenuAction(stringResource(R.string.saved_world_books)) { savedWorldBooksOpen = true })
                if (!emptyHome || hasLibraryItems) add(ConversationMenuAction(stringResource(R.string.export_library)) {
                    if (emptyHome) exportLibrary(LibraryExportRequest(libraryItemsOnly = true)) else libraryExportOpen = true
                })
                add(ConversationMenuAction(stringResource(R.string.local_backup_title), openLocalBackups))
                if (canBatchArchive) add(ConversationMenuAction(
                    stringResource(if (archivedOnly) R.string.restore_chats else R.string.archive_chats),
                ) { batchArchiveDestination = !archivedOnly })
            },
        )
    }
    val characters: @Composable () -> Unit = {
        TextButton(
            onClick = { characterLibraryOpen = true },
            enabled = interactive,
            modifier = Modifier.heightIn(min = 48.dp),
        ) { Text(stringResource(R.string.character_library)) }
    }
    val importChat: @Composable () -> Unit = {
        ChatImportShortcut(
            label = stringResource(R.string.import_history),
            supportedSources = stringResource(R.string.import_history_sources),
            enabled = interactive,
            open = pickHistory,
        )
    }
    val startChat: @Composable (Modifier) -> Unit = { modifier ->
        NewChatActions(
            startLabel = stringResource(R.string.new_chat),
            optionsLabel = stringResource(R.string.new_chat_options),
            enabled = interactive,
            start = tavern::startPlainChat,
            actions = openingActions,
            modifier = modifier,
        )
    }
    val showPinnedTemplates = !filtering && !archivedOnly && state.openingTemplates.any(OpeningTemplateSummary::pinned)
    val pinnedTemplates: @Composable () -> Unit = {
        OpeningTemplateShortcuts(
            templates = state.openingTemplates,
            label = stringResource(R.string.pinned_opening_templates),
            enabled = interactive && templateShortcut == null,
            select = { templateShortcut = it },
        )
    }
    val modelPicker: @Composable (Modifier) -> Unit = { modifier ->
        DefaultModelPicker(
            profiles = state.profiles,
            settings = stringResource(R.string.model_settings),
            current = stringResource(R.string.active_connection),
            defaultLabel = stringResource(R.string.app_default_model),
            shortSettings = stringResource(R.string.model_settings_short),
            searchLabels = savedModelSearchLabels(),
            enabled = interactive,
            connectionName = { connectionName(it) },
            select = tavern::selectDefaultModel,
            openSettings = tavern::showConnection,
            modifier = modifier,
        )
    }
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Serif),
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!stackHomeActions) modelPicker(Modifier.widthIn(max = 112.dp))
                if (!emptyHome) moreActions()
            }
            if (stackHomeActions) modelPicker(Modifier)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        LibraryRestoreStatus(state, tavern)
        if (state.exporting) FileProgressLabel(
            stringResource(R.string.export_in_progress), Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
        if (state.working) LinearProgressIndicator(Modifier.fillMaxWidth())
        state.replyChat?.let { chat ->
            BackgroundReplyButton(
                stringResource(R.string.background_reply, conversationTitle(chat.conversation)),
                state.canSwitchChats,
                { tavern.open(chat.conversation) },
                Modifier.padding(horizontal = 12.dp),
            )
        }
        state.error?.takeUnless {
            it == R.string.error_paste_card || it == R.string.error_download_card || it == R.string.error_downloaded_card
        }?.let {
            InlineError(it, Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
        }
        if (emptyHome) {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            ) {
                Image(painterResource(R.drawable.ic_nicecard), contentDescription = null, Modifier.size(72.dp))
                Text(
                    stringResource(R.string.empty_title),
                    style = MaterialTheme.typography.headlineMedium.copy(fontFamily = FontFamily.Serif),
                    textAlign = TextAlign.Center,
                )
                Text(
                    stringResource(R.string.empty_hint),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Column(
                    Modifier.widthIn(max = 320.dp).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    startChat(Modifier.fillMaxWidth())
                    OutlinedButton(
                        onClick = pickCard,
                        enabled = interactive,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text(stringResource(R.string.import_card)) }
                }
                importChat()
                characters()
                if (showPinnedTemplates) pinnedTemplates()
                moreActions()
            }
        } else {
            val compactHeight = configuration.screenHeightDp.dp < CompactChatHeight
            val actions: @Composable (Modifier) -> Unit = { modifier ->
                Column(modifier.fillMaxWidth()) {
                    if (stackHomeActions) {
                        startChat(Modifier.fillMaxWidth())
                        characters()
                    } else {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            startChat(Modifier.weight(1f))
                            characters()
                        }
                    }
                    importChat()
                }
            }
            if (!compactHeight) actions(Modifier.padding(horizontal = 24.dp).padding(top = 8.dp))
            LazyColumn(
                Modifier.weight(1f).padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp),
                state = listState,
            ) {
                if (compactHeight) item { actions(Modifier) }
                if (!filtering && !archivedOnly && resumeChat != null &&
                    resumeChat.id != matching.firstOrNull()?.id && resumeChat.id != state.replyChat?.conversation?.id
                ) {
                    item(key = "resume-chat") {
                        ResumeChatShortcut(
                            stringResource(R.string.resume_recent_chat), conversationTitle(resumeChat), state.canSwitchChats,
                            open = { tavern.open(resumeChat) },
                        )
                    }
                }
                if (showPinnedTemplates) {
                    item(key = "pinned-opening-templates") { pinnedTemplates() }
                }
                item(key = "search-and-filters") {
                    val filters = listOf(searchScope != ConversationSearchScope.All, selectedGroup != null, archivedOnly, draftsOnly, readingOnly).count { it }
                    ConversationSearchBar(
                        query = search,
                        changeQuery = changeSearch,
                        searchLabel = stringResource(R.string.search_chats),
                        clearLabel = stringResource(R.string.clear_search),
                        filterLabel = if (filters == 0) stringResource(R.string.conversation_filters)
                            else stringResource(R.string.conversation_filters_active, filters),
                        selectedCount = filters,
                    ) {
                        ConversationSearchScopePicker(
                            scope = searchScope,
                            hasQuery = term.isNotEmpty(),
                            label = stringResource(R.string.chat_search_scope),
                            name = {
                                stringResource(when (it) {
                                    ConversationSearchScope.All -> R.string.chat_search_scope_all
                                    ConversationSearchScope.Titles -> R.string.chat_search_scope_titles
                                    ConversationSearchScope.Messages -> R.string.chat_search_scope_messages
                                    ConversationSearchScope.Bookmarks -> R.string.chat_search_scope_bookmarks
                                })
                            },
                            enabled = state.canSwitchChats,
                            choose = changeSearchScope,
                        )
                        ChatGroupFilter(selectedGroup, groupLabels, interactive) { groupToolsOpen = true }
                        if (archivedOnly || state.conversations.any { it.isArchived }) FilterChip(
                            selected = archivedOnly,
                            onClick = toggleArchived,
                            label = { Text(stringResource(R.string.view_archived)) },
                            enabled = state.canSwitchChats,
                        )
                        if (draftsOnly || scopedChats.any { it.id in state.draftChats }) FilterChip(
                            selected = draftsOnly,
                            onClick = { changeDraftFilter(!draftsOnly) },
                            label = { Text(stringResource(R.string.chats_with_drafts)) },
                            enabled = state.canSwitchChats,
                        )
                        if (readingOnly || scopedChats.any { it.id in readingChats }) FilterChip(
                            selected = readingOnly,
                            onClick = { changeReadingFilter(!readingOnly) },
                            label = { Text(stringResource(R.string.chats_to_resume)) },
                            enabled = state.canSwitchChats,
                        )
                    }
                }
                if (results == null) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                if (results?.isFailure == true) item {
                    Text(stringResource(R.string.error_search_chats), color = MaterialTheme.colorScheme.error)
                }
                if (matching.isEmpty() && results?.isSuccess == true) item {
                    val emptyText = when {
                        readingOnly && conversations.isEmpty() -> R.string.no_chats_to_resume
                        draftsOnly && conversations.isEmpty() -> R.string.no_chats_with_drafts
                        searchScope.bookmarkedOnly && term.isEmpty() -> R.string.no_chats_with_bookmarks
                        selectedGroup != null && !searching -> R.string.no_chats_for_group
                        conversations.isNotEmpty() || selectedGroup != null -> R.string.no_matching_chats
                        archivedOnly -> R.string.no_archived_chats
                        else -> R.string.no_recent_chats
                    }
                    Text(
                        stringResource(emptyText),
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(matching, key = { it.id }) { recent ->
                    val messageMatch = messageMatches[recent.id]
                    val title = conversationTitle(recent)
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(end = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f)
                                    .clickable(
                                        enabled = state.canSwitchChats,
                                        role = Role.Button,
                                        onClick = {
                                            tavern.open(
                                                recent, messageMatch?.messageIndex, search.trim().takeIf { messageMatch != null },
                                                bookmarkedOnly = searchScope.bookmarkedOnly,
                                            )
                                        },
                                    )
                                    .padding(start = 16.dp, top = 16.dp, bottom = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Avatar(title, tavern.cardFile(recent))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    if (recent.id in state.draftChats) Text(
                                        stringResource(R.string.chats_with_drafts),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    if (!readingOnly && recent.id in readingChats) Text(
                                        stringResource(R.string.chat_has_reading_position),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    if (messageMatch != null) {
                                        MessageSearchExcerpt(messageMatch, emptyExcerpt = stringResource(R.string.bookmarked_picture_message))
                                    } else if (readingOnly) {
                                        val active = state.active?.takeIf { it.conversation.id == recent.id }
                                        ReadingPositionPreview(
                                            recent.updatedAt, active?.readingPosition?.messageKey,
                                            stringResource(R.string.bookmarked_picture_message),
                                        ) { tavern.readingPositionExcerpt(recent.id) }
                                    }
                                    if (selectedGroup == null) recent.chatGroup?.let { group ->
                                        Text(
                                            groupLabels.entry(group),
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    val activity = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(recent.updatedAt)
                                    Text(
                                        when {
                                            recent.isArchived && !archivedOnly -> stringResource(R.string.archived_activity, activity)
                                            recent.isPinned -> stringResource(R.string.pinned_activity, activity)
                                            else -> activity
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            ConversationActionsMenu(
                                description = stringResource(R.string.conversation_actions, title),
                                enabled = interactive,
                                label = { stringResource(chatOptionLabel(it, recent)) },
                                onRename = { renameId = recent.id },
                                groupLabel = groupLabels.move,
                                onMoveToGroup = { moveToGroupId = recent.id },
                                onTogglePin = { tavern.setPinned(!recent.isPinned, recent) },
                                onToggleArchive = { tavern.setArchived(!recent.isArchived, recent) },
                                matchingMessages = messageMatch?.let {
                                    val label = if (searchScope.bookmarkedOnly && term.isEmpty()) R.string.bookmarked_messages
                                    else R.string.view_conversation_matches
                                    ConversationMenuAction(stringResource(label)) { matchesChatId = recent.id }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
    matchesChatId?.let { id ->
        conversations.firstOrNull { it.id == id && searching }?.let { chat ->
            key(id, term, searchScope) {
                val player = chat.userName.ifBlank { stringResource(R.string.you) }
                val assistant = stringResource(R.string.assistant)
                ConversationSearchMatchesDialog(
                    title = stringResource(if (term.isEmpty()) R.string.bookmarked_messages else R.string.view_conversation_matches),
                    conversation = conversationTitle(chat),
                    noMatches = stringResource(if (term.isEmpty()) R.string.no_bookmarked_messages else R.string.no_matching_messages),
                    emptyExcerpt = stringResource(R.string.bookmarked_picture_message),
                    error = stringResource(R.string.error_search_chats),
                    closeLabel = stringResource(R.string.close_models),
                    load = { tavern.findConversationMessageMatches(id, term, searchScope.bookmarkedOnly) },
                    speaker = { it.speaker ?: if (it.role == "user") player else assistant },
                    select = { messageId ->
                        if (tavern.open(chat, messageId, term, bookmarkedOnly = searchScope.bookmarkedOnly) != null) matchesChatId = null
                    },
                    close = { matchesChatId = null },
                )
            }
        }
    }
    batchArchiveDestination?.let { archived ->
        val eligible = if (results?.isSuccess == true) matching else emptyList()
        ChatSelectionDialog(
            chats = remember(eligible, archived, fallback) {
                eligible.filter { it.isArchived != archived }.map {
                    ChatSelectionItem(it.id, it.title.ifBlank { fallback }, it.updatedAt, it.isArchived, it.chatGroup)
                }
            },
            labels = ChatSelectionLabels(
                title = stringResource(if (archived) R.string.archive_chats else R.string.restore_chats),
                search = stringResource(R.string.search_chat_titles),
                clear = stringResource(R.string.clear_search),
                noMatches = stringResource(R.string.no_matching_chats),
                archived = stringResource(R.string.view_archived),
                action = { count -> stringResource(if (archived) R.string.archive_selected else R.string.restore_selected, count) },
                close = stringResource(R.string.cancel),
                detail = stringResource(R.string.archive_filtered_chats).takeIf { filtering },
                selectResults = stringResource(R.string.select_all_results),
            ),
            applySelection = { ids -> tavern.archiveSelected(ids, archived) { batchArchiveDestination = null } },
            close = { batchArchiveDestination = null },
            busy = state.working,
            error = when {
                results?.isFailure == true -> stringResource(R.string.error_search_chats)
                state.error == R.string.error_move_selected_chats -> stringResource(R.string.error_move_selected_chats)
                else -> null
            },
            loading = if (results == null) stringResource(R.string.searching_chats) else null,
        )
    }
    if (libraryExportOpen) MobileReaderTheme(ReaderAppearance.System) {
        val fallback = stringResource(R.string.plain_chat)
        LibraryExportDialog(
            chats = remember(state.conversations, fallback) {
                state.conversations.map {
                    ChatSelectionItem(it.id, it.title.ifBlank { fallback }, it.updatedAt, it.isArchived)
                }
            },
            labels = LibraryExportLabels(
                chatbox = chatboxExportLabels(),
                title = stringResource(R.string.export_library),
                full = stringResource(R.string.export_full_library),
                itemsOnly = if (hasLibraryItems) stringResource(R.string.export_only_library_items) else null,
                choose = stringResource(R.string.choose_chats_to_export),
                selected = { count -> stringResource(R.string.export_selected_chats, count) },
                search = stringResource(R.string.search_chat_titles),
                clear = stringResource(R.string.clear_search),
                noMatches = stringResource(R.string.no_matching_chats),
                archived = stringResource(R.string.view_archived),
                cancel = stringResource(R.string.cancel),
                back = stringResource(R.string.back),
                includeDrafts = if (state.draftChats.isEmpty()) null else stringResource(R.string.include_unsent_drafts),
            ),
            export = { request ->
                libraryExportOpen = false
                exportLibrary(request)
            },
            close = { libraryExportOpen = false },
        )
    }
    val templateContext = LocalContext.current
    val closeTemplates = {
        templatesOpen = false
        templateShortcut = null
    }
    if (templatesOpen || templateShortcut != null) OpeningTemplatesDialog(
        shortcut = templateShortcut,
        modelSearchLabels = savedModelSearchLabels(),
        labels = OpeningTemplateLabels(
            title = stringResource(R.string.opening_templates),
            empty = stringResource(R.string.opening_templates_empty),
            close = stringResource(R.string.close_models),
            start = { name -> templateContext.getString(R.string.opening_template_start, name) },
            search = stringResource(R.string.opening_template_search),
            noMatches = stringResource(R.string.opening_template_no_matches),
            startChat = stringResource(R.string.start_chat),
            actions = { name -> templateContext.getString(R.string.opening_template_actions, name) },
            details = stringResource(R.string.opening_template_details),
            editSetup = stringResource(R.string.opening_template_edit_setup),
            defaultOpening = stringResource(R.string.opening_template_default_opening),
            setupSaved = stringResource(R.string.opening_template_updated),
            setupSaveError = stringResource(R.string.error_save_opening_template),
            characters = stringResource(R.string.opening_template_characters),
            freeChat = stringResource(R.string.plain_chat),
            player = { role -> templateContext.getString(R.string.opening_user_role, role.displayName) },
            editRole = stringResource(R.string.edit_opening_role),
            books = stringResource(R.string.opening_template_books),
            presets = stringResource(R.string.generation_presets),
            model = stringResource(R.string.opening_settings_model),
            followDefault = stringResource(R.string.follow_default_model),
            unavailableModel = stringResource(R.string.chat_model_unavailable),
            chooseModel = stringResource(R.string.opening_template_choose_model),
            modelForChat = stringResource(R.string.opening_template_model_for_chat),
            missingSavedModel = stringResource(R.string.opening_template_missing_saved_model),
            connectLater = stringResource(R.string.opening_template_connect_later),
            pin = stringResource(R.string.opening_template_pin),
            unpin = stringResource(R.string.opening_template_unpin),
            pinned = stringResource(R.string.opening_template_pinned),
            pinError = stringResource(R.string.error_pin_opening_template),
            rename = stringResource(R.string.opening_template_rename),
            name = stringResource(R.string.opening_template_name),
            renameError = stringResource(R.string.error_rename_opening_template),
            save = stringResource(R.string.save_chat_title),
            cancel = stringResource(R.string.cancel),
            detailsError = stringResource(R.string.error_opening_template_details),
            remove = stringResource(R.string.opening_template_remove_action),
            removeTitle = stringResource(R.string.opening_template_remove),
            removeMessage = stringResource(R.string.opening_template_remove_message),
            loadError = stringResource(R.string.error_opening_templates),
            removeError = stringResource(R.string.error_remove_opening_template),
        ),
        groupOpeningLabels = groupOpeningLabels(),
        roundOrderLabels = conversationReplyRoundLabels(hasDraft = false, canKeepDraft = false).copy(
            title = stringResource(R.string.group_speaking_order),
            instructions = stringResource(R.string.template_speaking_order_hint),
            save = stringResource(R.string.apply_opening_role),
            removeSaved = stringResource(R.string.apply_opening_role),
        ),
        roleLabels = openingRoleLabels(),
        savedRoles = state.savedUserRoles,
        busy = state.working,
        launchError = state.error?.takeIf { it == R.string.error_open_opening_template }?.let { stringResource(it) },
        profiles = state.profiles,
        load = tavern::listOpeningTemplates,
        details = tavern::readOpeningTemplateDetails,
        settingsOverride = state.templateOpeningSettings,
        changeSettings = tavern::chooseTemplateOpeningSettings,
        editSettings = { edit -> NewChatOpeningSettings(tavern, state, edit = edit) },
        saveSetup = tavern::editOpeningTemplateSetup,
        rename = tavern::renameOpeningTemplate,
        setPinned = tavern::setOpeningTemplatePinned,
        remove = tavern::removeOpeningTemplate,
        start = { id, choices, unavailable ->
            tavern.startFromOpeningTemplate(id, choices, unavailable) {
                tavern.chooseTemplateOpeningSettings(null)
                closeTemplates()
            }
        },
        connectionName = { connectionName(it) },
        close = closeTemplates,
    )
    if (freeSetupOpen) {
        val closeFreeSetup = {
            freeSetupOpen = false
            tavern.chooseFreeOpeningSettings(null)
        }
        NewChatOpeningSettings(
            tavern,
            state,
            launch = OpeningSettingsLaunch(
                title = stringResource(R.string.set_up_free_chat),
                startLabel = stringResource(R.string.start_chat),
                error = state.error?.takeIf { it == R.string.error_storage }?.let { stringResource(it) },
                close = closeFreeSetup,
                start = { settings -> tavern.startPlainChat(settings = settings, onOpened = closeFreeSetup) },
            ),
        ) { line, settings -> tavern.freeOpeningWorldBookTrial(state, settings, line) }
    }
    if (newGroupOpen) {
        val context = LocalContext.current
        NewGroupChatDialog(
            labels = NewGroupChatLabels(
                title = stringResource(R.string.new_group_chat),
                instructions = stringResource(R.string.new_group_instructions),
                defaultSpeaker = { context.getString(R.string.new_group_default_speaker, it) },
                speakingOrder = stringResource(R.string.group_speaking_order),
                speakingOrderHint = stringResource(R.string.group_speaking_order_hint),
                moveEarlier = { context.getString(R.string.reply_round_move_earlier, it) },
                moveLater = { context.getString(R.string.reply_round_move_later, it) },
                applyOrder = stringResource(R.string.apply_opening_role),
                create = { context.getString(R.string.start_group_chat, it) },
                cancel = stringResource(R.string.cancel),
                list = characterListLabels(),
                openings = groupOpeningLabels(),
            ),
            busy = state.working,
            error = state.error?.takeIf {
                it == R.string.error_group_chat || it == R.string.error_group_duplicate_speakers ||
                    it == R.string.error_group_speaker_capacity
            }?.let { stringResource(it) },
            revision = state.characterLibraryRevision,
            load = tavern::listCharacters,
            loadPortrait = { tavern.readLibraryPortrait(it)?.let(::decodeCardPortrait) },
            sourceLabel = { librarySourceLabel(it) },
            characterActions = GroupCharacterActions(
                importLabel = stringResource(R.string.import_library_card),
                importPicker = { onPicked ->
                    val cardTypes = remember { characterCardMimeTypes() }
                    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
                        if (uris.isNotEmpty()) {
                            onPicked()
                            tavern.importLibraryCards(uris)
                        }
                    }
                    val launch: () -> Unit = { picker.launch(cardTypes) }
                    launch
                },
                importNotice = when (val result = state.cardImport) {
                    CardImportStatus.Importing -> stringResource(R.string.importing_library_cards)
                    is CardImportStatus.Complete -> stringResource(
                        R.string.library_card_import_result, result.added, result.duplicates, result.failed,
                    )
                    null -> null
                },
                importError = state.error?.takeIf { it == R.string.error_import_library_card }?.let { stringResource(it) },
                creationLabels = characterLabels(editing = false).copy(confirm = stringResource(R.string.save_chat_title)),
                createdLabel = stringResource(R.string.character_saved),
                creationError = state.error?.takeIf { it == R.string.error_character_create }?.let { stringResource(it) },
                create = tavern::saveNewLibraryCharacter,
            ),
            userRole = state.userRoleLibrary.defaultRole ?: UserRole(),
            loadOpenings = tavern::previewGroupOpenings,
            openingSettings = { cards, opening ->
                NewChatOpeningSettings(tavern, state, runTrial = if (cards.size < 2) null else ({ line, settings ->
                    tavern.groupOpeningWorldBookTrial(state, cards, opening, line, settings)
                }))
            },
            create = { cards, opening ->
                tavern.startGroupChat(cards, opening, state.groupOpeningSettings, onOpened = closeGroup)
            },
            close = closeGroup,
        )
    }
    if (characterLibraryOpen) {
        CharacterLibraryAction(tavern, state, pickLibraryCard, pickLibraryHistory, exportLibraryCard) {
            characterLibraryOpen = false
        }
    }
    if (savedWorldBooksOpen) SavedWorldBookDialog(
        world = null,
        attachedNames = emptyList(),
        labels = worldInfoLabels(),
        controls = SavedWorldBookControls(
            load = tavern::loadSavedWorldBooks,
            edit = tavern::editSavedWorldBook,
            trial = { line, change, run -> worldBookTrialControls(line, change, run) },
            remove = { book, done -> tavern.removeWorldBook(book, done) },
            setDefault = { book, done -> tavern.setDefaultWorldBook(book, done) },
            startChat = { book, done -> tavern.startPlainChat(book, onOpened = done) },
            importPicker = { savedWorldBookImportPicker(tavern, it) },
            error = state.error?.takeIf {
                it == R.string.error_saved_world_books || it == R.string.error_storage ||
                    it == R.string.error_import_saved_world_book
            }?.let { stringResource(it) },
        ),
        busy = !state.canModifyChats,
        done = { savedWorldBooksOpen = false },
        close = { savedWorldBooksOpen = false },
        closeLabel = stringResource(R.string.close_models),
    )
    if (groupToolsOpen) {
        val fallback = stringResource(R.string.plain_chat)
        ChatGroupToolsDialog(
            chats = remember(state.conversations, fallback) {
                state.conversations.map {
                    ChatSelectionItem(it.id, it.title.ifBlank { fallback }, it.updatedAt, it.isArchived, it.chatGroup)
                }
            },
            groups = groups,
            selected = selectedGroup,
            labels = groupLabels,
            busy = state.working,
            error = state.error?.takeIf { it == R.string.error_chat_group }?.let { stringResource(it) },
            select = changeGroupFilter,
            move = { ids, value, done -> tavern.moveToGroup(ids.toSet(), value, done) },
            change = tavern::changeGroup,
            close = { groupToolsOpen = false },
        )
    }
    state.conversations.firstOrNull { it.id == moveToGroupId }?.let { conversation ->
        MoveToChatGroupDialog(
            initial = conversation.chatGroup,
            groups = groups,
            labels = groupLabels,
            busy = state.working,
            error = state.error?.takeIf { it == R.string.error_chat_group }?.let { stringResource(it) },
            dismiss = { moveToGroupId = null },
            move = { value -> tavern.moveToGroup(setOf(conversation.id), value) { moveToGroupId = null } },
        )
    }
    state.conversations.firstOrNull { it.id == renameId }?.let { conversation ->
        RenameChatDialog(
            title = conversation.title,
            dismiss = { renameId = null },
            save = { title ->
                renameId = null
                tavern.renameConversation(title, conversation)
            },
        )
    }
}

@Composable
private fun chatGroupLabels(): ChatGroupLabels {
    val context = LocalContext.current
    return ChatGroupLabels(
        filter = stringResource(R.string.chat_groups),
        all = stringResource(R.string.all_chat_groups),
        ungrouped = stringResource(R.string.ungrouped_chats),
        move = stringResource(R.string.move_to_chat_group),
        field = stringResource(R.string.chat_group_name),
        entry = { context.getString(R.string.chat_group_entry, it) },
        save = stringResource(R.string.save_chat_title),
        cancel = stringResource(R.string.cancel),
        back = stringResource(R.string.back),
        moveChats = stringResource(R.string.move_multiple_chats_to_group),
        moveSelected = { stringResource(R.string.move_selected_chats_to_group, it) },
        manage = stringResource(R.string.manage_chat_groups),
        rename = stringResource(R.string.rename_chat_group),
        remove = stringResource(R.string.remove_chat_group),
        removePrompt = { name, count -> pluralStringResource(R.plurals.remove_chat_group_prompt, count, name, count) },
        nameInUse = stringResource(R.string.chat_group_name_in_use),
        chatCount = { count -> pluralStringResource(R.plurals.chat_group_size, count, count) },
        searchChats = stringResource(R.string.search_chat_titles),
        clearSearch = stringResource(R.string.clear_search),
        noMatches = stringResource(R.string.no_matching_chats),
        archived = stringResource(R.string.view_archived),
    )
}

@Composable
private fun RenameChatDialog(title: String, dismiss: () -> Unit, save: (String) -> Unit) {
    EditChatLabelDialog(
        initialValue = title,
        heading = stringResource(R.string.rename_chat),
        fieldLabel = stringResource(R.string.chat_title),
        saveLabel = stringResource(R.string.save_chat_title),
        dismissLabel = stringResource(R.string.cancel),
        onDismiss = dismiss,
        onSave = save,
    )
}

private fun exportDocument(mime: String, filename: String) = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
    addCategory(Intent.CATEGORY_OPENABLE)
    type = mime
    putExtra(Intent.EXTRA_TITLE, filename)
}

private fun characterCardMimeTypes() = arrayOf(
    "image/png", "application/json", SharedDocumentTypes.CHARX,
    "application/zip", "application/x-zip-compressed", SharedDocumentTypes.BINARY, "text/plain",
)

private fun cardExportTarget(format: CardFormat): Pair<String, String> {
    val mime = when (format) {
        CardFormat.Png -> "image/png"
        CardFormat.Json -> "application/json"
        CardFormat.Charx -> SharedDocumentTypes.CHARX
    }
    return mime to "nicecard-character.${format.extension}"
}

@Composable
private fun userRoleLabels(editingPreset: Boolean = false): UserRoleLabels {
    val context = LocalContext.current
    return UserRoleLabels(
        title = stringResource(R.string.my_role),
        hint = stringResource(if (editingPreset) R.string.saved_role_hint else R.string.roleplay_hint),
        name = stringResource(R.string.roleplay_name),
        description = stringResource(R.string.roleplay_description),
        lengthWarning = { context.getString(R.string.character_length_warning, it) },
        clearName = stringResource(R.string.clear_search),
        save = stringResource(if (editingPreset) R.string.save_chat_title else R.string.apply_user_role),
        cancel = stringResource(R.string.cancel),
        savedRoles = stringResource(R.string.saved_roles),
        saveRole = stringResource(R.string.save_user_role),
        removeRole = stringResource(R.string.remove_saved_role),
        confirmRemove = stringResource(R.string.confirm_remove_saved_role),
        removeExplanation = stringResource(R.string.remove_saved_role_explanation),
        duplicateRole = stringResource(R.string.role_already_saved),
    )
}

@Composable
private fun openingRoleLabels() = userRoleLabels().copy(
    hint = stringResource(R.string.opening_role_hint),
    save = stringResource(R.string.apply_opening_role),
    savedRoles = stringResource(R.string.choose_opening_role),
)

@Composable
private fun characterListLabels() = CharacterListLabels(
    loading = stringResource(R.string.loading_character_library),
    search = stringResource(R.string.search_characters),
    clear = stringResource(R.string.clear_search),
    empty = stringResource(R.string.no_characters),
    noMatches = stringResource(R.string.no_matching_characters),
    saved = stringResource(R.string.saved_character),
    favorited = stringResource(R.string.character_favorited),
    error = stringResource(R.string.error_character_library),
    filters = CharacterFilterLabels(
        button = { count ->
            if (count == 0) stringResource(R.string.filter_characters)
            else stringResource(R.string.filter_character_count, count)
        },
        title = stringResource(R.string.filter_character_library),
        favoritesOnly = stringResource(R.string.filter_character_favorites),
        searchTags = stringResource(R.string.filter_character_search_tags),
        allTags = stringResource(R.string.filter_character_all_tags),
        noTagsFound = stringResource(R.string.filter_character_no_tags),
        clearFilters = stringResource(R.string.clear_character_filters),
        apply = stringResource(R.string.apply_opening_role),
        cancel = stringResource(R.string.cancel),
    ),
)

@Composable
private fun libraryChatSummary(recent: Conversation): ChatPickerRow {
    val activity = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(recent.updatedAt)
    val detail = if (recent.isArchived) "${stringResource(R.string.view_archived)} · $activity" else activity
    return ChatPickerRow(conversationTitle(recent), detail)
}

@Composable
private fun librarySourceLabel(recent: Conversation): String {
    val summary = libraryChatSummary(recent)
    return "${summary.title} · ${summary.detail}"
}

@Composable
private fun CharacterLibraryAction(
    tavern: TavernViewModel,
    state: TavernState,
    importCard: () -> Unit,
    importHistory: (LibraryCharacter<Conversation>) -> Unit,
    exportCard: (LibraryCharacter<Conversation>) -> Unit,
    close: () -> Unit,
) {
    val context = LocalContext.current
    var portraitCardId by rememberSaveable { mutableStateOf<String?>(null) }
    var portraitContentId by rememberSaveable { mutableStateOf<String?>(null) }
    val portraitPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val id = portraitCardId
        val contentId = portraitContentId
        portraitCardId = null
        portraitContentId = null
        if (uri != null && id != null && contentId != null) tavern.setLibraryPortrait(id, contentId, uri)
    }
    val fallbackTitle = stringResource(R.string.plain_chat)
    CharacterLibraryPicker(
        historyViewport = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding(),
        historyDialogProperties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        labels = CharacterLibraryLabels(
            title = stringResource(R.string.character_library),
            list = characterListLabels(),
            close = stringResource(R.string.close_models),
            importCard = stringResource(R.string.import_library_card),
            importFiles = stringResource(R.string.import_card_files),
            pasteCard = stringResource(R.string.paste_card),
            cardLink = cardLinkLabels(),
            importHistory = stringResource(R.string.import_sillytavern_history),
            chatHistory = stringResource(R.string.character_chat_history),
            resumeChat = stringResource(R.string.character_resume_chat),
            resumeChatWith = { context.getString(R.string.character_resume_chat_with, it) },
            setUpChat = stringResource(R.string.set_up_character_chat),
            chatsWith = { context.getString(R.string.character_chats_with, it) },
            noChats = stringResource(R.string.character_chats_empty),
            importing = stringResource(R.string.importing_library_cards),
            addedCards = stringResource(R.string.added_library_cards),
            viewAddedCards = stringResource(R.string.view_added_library_cards),
            backToAllCards = stringResource(R.string.back_to_all_library_cards),
            savedRoles = stringResource(R.string.saved_roles),
            exportCard = stringResource(R.string.export_card),
            saveCard = stringResource(R.string.save_character),
            addFavorite = stringResource(R.string.favorite_character),
            removeFavorite = stringResource(R.string.unfavorite_character),
            setPortrait = stringResource(R.string.set_character_portrait),
            worldInfo = stringResource(R.string.embedded_world_info),
            worldInfoScope = stringResource(R.string.library_world_info_scope),
            worldInfoSaveError = stringResource(R.string.error_embedded_world_info_save),
            cardActions = { name -> stringResource(R.string.library_card_actions, name) },
            remove = stringResource(R.string.remove),
            confirmRemove = stringResource(R.string.confirm_remove_saved_character),
            removeMessage = stringResource(R.string.remove_saved_character_message),
            cancel = stringResource(R.string.cancel),
        ),
        creationLabels = characterLabels(editing = false).copy(confirm = stringResource(R.string.save_chat_title)),
        editLabels = characterLabels(editing = true).copy(hint = stringResource(R.string.edit_saved_character_hint)),
        enabled = !state.working,
        revision = state.characterLibraryRevision,
        importing = state.cardImport == CardImportStatus.Importing,
        addedCardIds = state.lastAddedCharacterIds,
        transferNotice = (state.cardImport as? CardImportStatus.Complete)?.let {
            stringResource(R.string.library_card_import_result, it.added, it.duplicates, it.failed)
        } ?: state.notice?.takeIf {
            it == R.string.character_saved || it == R.string.card_exported || it == R.string.character_portrait_saved
        }
            ?.let { stringResource(it) },
        transferError = state.error?.takeIf {
            it == R.string.error_import_library_card || it == R.string.error_export_library_card ||
                it == R.string.error_save_character || it == R.string.error_character_portrait ||
                it == R.string.error_import_sillytavern_history || it == R.string.error_paste_card ||
                it == R.string.error_character_favorite
        }
            ?.let { stringResource(it) },
        linkError = cardLinkError(state.error),
        creationError = state.error?.takeIf { it == R.string.error_character_create }?.let { stringResource(it) },
        editError = state.error?.takeIf { it == R.string.error_character_edit }?.let { stringResource(it) },
        infoLabels = characterCardInfoLabels(),
        language = LocalConfiguration.current.locales[0]?.language.orEmpty(),
        load = tavern::listCharacters,
        loadCard = tavern::loadLibraryCard,
        loadPortrait = { character -> tavern.readLibraryPortrait(character)?.let(::decodeCardPortrait) },
        loadEditor = tavern::loadLibraryCharacterEditor,
        editLore = tavern::editLibraryLore,
        worldLabels = { worldInfoLabels() },
        sourceLabel = { librarySourceLabel(it) },
        describeChat = { libraryChatSummary(it) },
        historySearch = ChatPickerSearch(
            label = stringResource(R.string.search_chat_titles),
            clear = stringResource(R.string.clear_search),
            noMatches = stringResource(R.string.no_matching_chats),
            title = { it.title.ifBlank { fallbackTitle } },
            itemKey = Conversation::id,
        ),
        openChat = { tavern.open(it) },
        select = { tavern.newChatWithCharacter(it) },
        setUpChat = { tavern.newChatWithCharacter(it, showSetup = true) },
        importCard = importCard,
        pasteCard = { onPreview ->
            val text = runCatching {
                context.getSystemService(ClipboardManager::class.java)?.primaryClip
                    ?.takeIf { it.itemCount == 1 }?.getItemAt(0)?.text
            }.getOrNull()
            tavern.pasteCard(text, onPreview)
        },
        downloadCard = tavern::downloadCard,
        importHistory = { character, _ -> importHistory(character) },
        exportCard = exportCard,
        saveRecentCard = tavern::saveRecentLibraryCharacter,
        setFavorite = tavern::setLibraryCharacterFavorite,
        setPortrait = { character ->
            portraitCardId = character.id
            portraitContentId = character.contentId
            portraitPicker.launch(arrayOf("image/png", "image/jpeg"))
        },
        createCard = tavern::saveNewLibraryCharacter,
        editCard = tavern::editSavedLibraryCharacter,
        remove = tavern::removeSavedCharacter,
        manageRoles = { close ->
            SavedRolesDialog(
                labels = SavedRolesLabels(
                    create = stringResource(R.string.new_user_role),
                    edit = stringResource(R.string.edit_user_role),
                    empty = stringResource(R.string.saved_roles_empty),
                    close = stringResource(R.string.back),
                    defaultRole = stringResource(R.string.default_user_role),
                    setDefault = stringResource(R.string.set_default_user_role),
                    clearDefault = stringResource(R.string.clear_default_user_role),
                ),
                editorLabels = userRoleLabels(editingPreset = true),
                library = state.userRoleLibrary,
                saving = state.working,
                error = state.error?.takeIf { it == R.string.error_saved_roles }?.let { stringResource(it) },
                close = close,
                save = tavern::saveUserRole,
                remove = tavern::removeUserRole,
                setDefault = tavern::setDefaultUserRole,
            )
        },
        close = close,
    )
}

@Composable
private fun conversationTitle(conversation: Conversation): String =
    conversation.title.ifBlank { stringResource(R.string.plain_chat) }

@Composable
private fun Avatar(name: String, file: File?) {
    CharacterAvatar(name, imageKey = file) { file?.let(::decodeCardPortrait) }
}

@Composable
private fun chatMessageSearchLabels() = ChatMessageSearchLabels(
    title = stringResource(R.string.find_in_chat),
    field = stringResource(R.string.search_messages),
    speakerField = stringResource(R.string.search_speaker_name),
    bySpeaker = stringResource(R.string.search_by_speaker),
    bookmarkedOnly = stringResource(R.string.search_bookmarks_only),
    picture = stringResource(R.string.bookmarked_picture_message),
    clear = stringResource(R.string.clear_search),
    noMatches = stringResource(R.string.no_matching_messages),
    newestMatch = stringResource(R.string.jump_to_newest_match),
    close = stringResource(R.string.close_models),
)

@Composable
private fun chatSearchNavigationLabels() = ChatSearchNavigationLabels(
    edit = stringResource(R.string.edit_chat_search),
    bySpeaker = stringResource(R.string.search_by_speaker),
    bookmarkedOnly = stringResource(R.string.search_bookmarks_only),
    older = stringResource(R.string.older_search_match),
    newer = stringResource(R.string.newer_search_match),
    latest = stringResource(R.string.jump_to_latest),
)

@Composable
private fun ConversationHeader(
    state: TavernState,
    chat: ActiveChat,
    tavern: TavernViewModel,
    title: String,
    assistant: String,
    compactHeight: Boolean,
    portrait: ImageBitmap?,
    settingsOpen: MutableState<Boolean>,
    canFindMessages: Boolean,
    openBranches: (() -> Unit)?,
    branchReturn: ConversationMenuAction?,
    canPreviewRequest: Boolean,
    find: () -> Unit,
    onSelect: (ChatOption, SillyTavernExportOptions, Boolean) -> Unit,
) {
    val focus = LocalFocusManager.current
    val interactive = state.canModifyChats
    val width = LocalConfiguration.current.screenWidthDp
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 6.dp).heightIn(min = if (compactHeight) 48.dp else 64.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TavernIconButton(TavernSymbol.Back, stringResource(R.string.back), tavern::home, state.canSwitchChats)
        if (!chat.conversation.isPlain && !compactHeight && width >= if (openBranches == null) 340 else 388) {
            CharacterAvatar(assistant, portrait, 36.dp)
        }
        key(chat.conversation.id) {
            ChatModelPicker(
                profiles = state.profiles,
                modelOverride = state.modelOverride,
                labels = chatModelLabels(),
                searchLabels = savedModelSearchLabels(),
                enabled = interactive,
                connectionName = { connectionName(it) },
                select = tavern::selectChatModel,
                selectDefault = tavern::selectDefaultModel,
                openSettings = { focus.clearFocus(); tavern.showConnection() },
                openChatSettings = { focus.clearFocus(); tavern.showChatConnection() },
                modifier = Modifier.weight(1f),
                identity = MobileChatIdentity(
                    title, stringResource(R.string.reader_chat_model),
                    stringResource(R.string.reader_model_scope, title), mobileChatSheet,
                ),
            )
        }
        if (openBranches != null) {
            TavernIconButton(TavernSymbol.Layers, stringResource(R.string.story_branches), openBranches, state.canSwitchChats)
        }
        key(chat.conversation.id) {
            ChatHeaderActions(
                title = stringResource(R.string.chat_settings),
                findLabel = stringResource(R.string.find_in_chat),
                conversationTitle = stringResource(R.string.chat_menu_conversation),
                charactersTitle = stringResource(R.string.chat_menu_characters),
                advancedTitle = stringResource(R.string.chat_menu_advanced),
                filesTitle = stringResource(R.string.chat_import_export),
                close = stringResource(R.string.close_models),
                enabled = interactive,
                canFindMessages = canFindMessages,
                find = find,
                hasCharacter = chat.card != null,
                hasMessages = chat.messages.isNotEmpty(),
                hasBranches = openBranches != null,
                branchReturn = branchReturn,
                hasSpeakerShortcut = state.nextSpeaker != null || chat.savedReplyCharacters.isNotEmpty(),
                hasNamedSpeakers = remember(chat.messages, chat.replyVariants) {
                    chat.messages.any { it.speakerName != null } ||
                        chat.replyVariants.values.any { replies -> replies.any { it.speakerName != null } }
                },
                hasMemory = chat.conversation.memory.isNotBlank(),
                hasAuthorNote = chat.authorNote != null,
                hasPromptOverrides = !chat.promptOverrides.isEmpty,
                includeMemoryLabel = stringResource(R.string.sillytavern_export_memory),
                includeAuthorNoteLabel = stringResource(R.string.sillytavern_export_author_note),
                includePromptOverridesLabel = stringResource(R.string.sillytavern_export_prompt_overrides),
                includeDraftLabel = if (state.hasDraft) stringResource(R.string.include_unsent_drafts) else null,
                exportLabel = stringResource(R.string.sillytavern_export_continue),
                cancelLabel = stringResource(R.string.cancel),
                canPreviewRequest = canPreviewRequest,
                archived = chat.conversation.isArchived,
                label = { option -> stringResource(chatOptionLabel(option, chat.conversation)) },
                onSelect = onSelect,
                settingsSheet = mobileChatSheet,
                summary = chatSettingsSummary(chat, state.nextSpeaker?.chatName ?: assistant),
                expandedState = settingsOpen,
            )
        }
    }
}

@Composable
private fun ConversationBranchSnackbar(
    activeId: String,
    notice: MessageBranchNotice<String, Long>?,
    source: Conversation?,
    tavern: TavernViewModel,
) {
    if (notice == null) return
    val focus = LocalFocusManager.current
    MessageBranchSnackbar(
        notice = notice,
        activeId = activeId,
        sourceId = source?.id,
        message = stringResource(R.string.story_branch_created),
        sourceAction = stringResource(R.string.story_branch_jump_to_source),
        openSource = { key ->
            if (source?.id == notice.sourceId) {
                focus.clearFocus()
                tavern.open(source, revealMessageId = key)
            }
        },
        dismiss = tavern::dismissMessageBranchNotice,
    )
}

@Composable
private fun ConversationPausedReplyRound(
    chatId: String,
    round: UnfinishedReplyRound,
    remainingSpeakers: List<ReplyRoundSpeaker>?,
    availableSpeakers: List<ReplyRoundSpeaker>,
    enabled: Boolean,
    busy: Boolean,
    canSwitchModel: Boolean,
    error: Int?,
    tavern: TavernViewModel,
) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    key(chatId, round) {
        PausedReplyRound(
            speakers = remainingSpeakers,
            availableSpeakers = availableSpeakers,
            labels = PausedReplyRoundLabels(
                remaining = { context.getString(R.string.reply_round_remaining, it) },
                unavailable = stringResource(R.string.reply_round_unavailable),
                resume = stringResource(R.string.resume_reply_round),
                switchModel = stringResource(R.string.switch_model_and_resume_round),
                adjust = stringResource(R.string.adjust_reply_round),
                adjustInstructions = stringResource(R.string.adjust_reply_round_instructions),
                end = stringResource(R.string.end_reply_round),
                endTitle = stringResource(R.string.confirm_end_reply_round),
                endMessage = stringResource(R.string.confirm_end_reply_round_message),
                cancel = stringResource(R.string.cancel),
            ),
            orderLabels = conversationReplyRoundLabels(hasDraft = false, canKeepDraft = false),
            enabled = enabled,
            busy = busy,
            editError = error?.takeIf { it == R.string.error_adjust_reply_round }?.let { stringResource(it) },
            resume = { focus.clearFocus(); tavern.resumeReplyRound(chatId) },
            switchModel = if (canSwitchModel) ({
                focus.clearFocus()
                tavern.switchModelForReplyRound(chatId)
            }) else null,
            adjust = { tavern.adjustReplyRound(chatId, round, it) },
            end = { tavern.endReplyRound(chatId, round) },
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}

@Composable
private fun conversationReplyRoundLabels(hasDraft: Boolean, canKeepDraft: Boolean): ReplyRoundLabels {
    val context = LocalContext.current
    return ReplyRoundLabels(
        title = stringResource(R.string.reply_round),
        instructions = stringResource(R.string.reply_round_instructions),
        sendDraftAndStart = if (hasDraft) stringResource(R.string.reply_round_send_draft) else null,
        keepDraft = if (canKeepDraft) stringResource(R.string.reply_round_keep_draft) else null,
        preview = stringResource(R.string.preview_reply_round),
        originalCharacter = stringResource(R.string.reply_round_original_character),
        confirm = { context.getString(R.string.reply_round_start, it) },
        cancel = stringResource(R.string.cancel),
        clear = stringResource(R.string.reply_round_clear),
        save = stringResource(R.string.reply_round_save_order),
        removeSaved = stringResource(R.string.reply_round_remove_order),
        noMessage = stringResource(R.string.reply_round_no_message),
        search = stringResource(R.string.search_characters),
        clearSearch = stringResource(R.string.clear_search),
        noMatches = stringResource(R.string.no_matching_characters),
        selectedOutsideResults = { context.getString(R.string.reply_round_selected_outside_results, it) },
        moveEarlier = { context.getString(R.string.reply_round_move_earlier, it) },
        moveLater = { context.getString(R.string.reply_round_move_later, it) },
    )
}

@Composable
private fun ChatMessageTranslationDialog(
    chatId: String,
    message: String,
    connected: Boolean,
    inlineTranslation: SavedMessageTranslation?,
    tavern: TavernViewModel,
    copy: (String) -> Unit,
    readInChat: (SavedMessageTranslation) -> Unit,
    dismiss: () -> Unit,
) {
    val context = LocalContext.current
    MessageTranslationDialog(
        original = message,
        preferredLocale = LocalConfiguration.current.locales[0] ?: java.util.Locale.getDefault(),
        labels = MessageTranslationLabels(
            title = stringResource(R.string.translate_message),
            hint = stringResource(R.string.translate_message_hint),
            target = stringResource(R.string.translation_target),
            translate = stringResource(R.string.translate),
            translateAgain = stringResource(R.string.translate_again),
            stop = stringResource(R.string.stop),
            pending = stringResource(R.string.translating_message),
            showOriginal = stringResource(R.string.translation_show_original),
            showTranslation = stringResource(R.string.translation_show_result),
            readInChat = stringResource(R.string.translation_read_in_chat),
            copy = stringResource(R.string.copy_translation),
            connect = stringResource(R.string.model_settings),
            connectionNeeded = stringResource(R.string.translation_connection),
            close = stringResource(R.string.preview_close),
            error = { reason ->
                context.getString(
                    when (reason) {
                        "translation_connection" -> R.string.translation_connection
                        "translation_timeout" -> R.string.translation_timeout
                        "output_limit" -> R.string.translation_output_limit
                        "auth" -> R.string.error_auth
                        "quota" -> R.string.error_quota
                        "rate" -> R.string.error_rate
                        "network" -> R.string.error_network
                        "endpoint" -> R.string.error_endpoint
                        "model_unavailable" -> R.string.error_model_unavailable
                        "request_size" -> R.string.error_request_size
                        "context_length" -> R.string.translation_context_length
                        else -> R.string.translation_error
                    },
                )
            },
        ),
        connected = connected,
        inlineTranslation = inlineTranslation,
        loadSaved = { tavern.savedMessageTranslations(chatId, message) },
        request = { text, language -> tavern.translateChatMessage(chatId, text, language) },
        configure = { dismiss(); tavern.showChatConnection() },
        copy = { text -> copy(text); dismiss() },
        readInChat = readInChat,
        dismiss = dismiss,
    )
}

@Composable
private fun messageSpeechLabels() = MessageSpeechLabels(
    read = stringResource(R.string.read_reply),
    readTranslation = stringResource(R.string.read_translation),
    resume = stringResource(R.string.resume_reading_reply),
    stop = stringResource(R.string.stop_reading_reply),
)

@Composable
private fun ConversationScreen(
    state: TavernState,
    chat: ActiveChat,
    tavern: TavernViewModel,
    replyText: State<String>,
    findShortcut: ChatFindShortcut,
    copy: (String) -> Unit,
    importHistory: () -> Unit,
    chooseContinuationCard: () -> Unit,
    chooseReplyCharacter: () -> Unit,
    selectWorldInfo: (Boolean) -> Unit,
    exportWorldInfo: (String?) -> Unit,
    saveImage: (ChatImage) -> Boolean,
    exportLibrary: (LibraryExportRequest) -> Unit,
    export: (ChatExportFormat, SillyTavernExportOptions, Boolean) -> Unit,
) {
    var editingId by rememberSaveable(chat.conversation.id) { mutableStateOf<Long?>(null) }
    var deletingMessages by rememberSaveable(chat.conversation.id) { mutableStateOf(false) }
    var managingMessageContext by rememberSaveable(chat.conversation.id) { mutableStateOf(false) }
    var deletingMessageId by rememberSaveable(chat.conversation.id) { mutableStateOf<Long?>(null) }
    var branchingMessageId by rememberSaveable(chat.conversation.id) { mutableStateOf<Long?>(null) }
    var showBranches by rememberSaveable(chat.conversation.id) { mutableStateOf(false) }
    val branchQuery = rememberSaveable(chat.conversation.id) { mutableStateOf("") }
    var compareBranchId by rememberSaveable(chat.conversation.id) { mutableStateOf<String?>(null) }
    val branches = remember(chat.conversation, state.conversations, state.deletedStorySources) {
        storyBranches(chat.conversation, state.conversations, Conversation::id, Conversation::branchSourceId, state.deletedStorySources)
    }
    var managingReplyVersions by rememberSaveable(chat.conversation.id) { mutableStateOf(false) }
    var renaming by rememberSaveable(chat.conversation.id) { mutableStateOf(false) }
    var savingTemplate by rememberSaveable(chat.conversation.id) { mutableStateOf(false) }
    var editingRole by rememberSaveable(chat.conversation.id) { mutableStateOf(false) }
    var continueCharacter by rememberSaveable(chat.conversation.id) { mutableStateOf(false) }
    var selectReplyCharacter by rememberSaveable(chat.conversation.id) { mutableStateOf(false) }
    var speakerListOpen by rememberSaveable(chat.conversation.id) { mutableStateOf(false) }
    var replyRoundOpen by rememberSaveable(chat.conversation.id) { mutableStateOf(false) }
    var roundPreviewKeys by rememberSaveable(chat.conversation.id) { mutableStateOf(arrayListOf<String>()) }
    var roundPreviewKeepsDraft by rememberSaveable(chat.conversation.id) { mutableStateOf(false) }
    val roundSpeakers = remember(chat.card, chat.savedReplyCharacters) {
        replyRoundOptions(chat.card, chat.savedReplyCharacters)
    }
    var showCardDetails by rememberSaveable(chat.conversation.id) { mutableStateOf(false) }
    var editingCharacter by rememberSaveable(chat.conversation.id) { mutableStateOf(false) }
    val settingsOpen = rememberSaveable(chat.conversation.id) { mutableStateOf(false) }
    var worldFromSettings by rememberSaveable(chat.conversation.id) { mutableStateOf(false) }
    var worldInfoOpen by rememberSaveable(chat.conversation.id) { mutableStateOf(false) }
    var worldInfoAttachment by rememberSaveable(chat.conversation.id) { mutableStateOf<String?>(null) }
    var worldInfoEntryId by rememberSaveable(chat.conversation.id) { mutableStateOf<String?>(null) }
    var worldInfoEmbeddedIndex by rememberSaveable(chat.conversation.id) { mutableStateOf<Int?>(null) }
    var worldTrialLine by rememberSaveable(chat.conversation.id) { mutableStateOf("") }
    var exportingChatbox by rememberSaveable(chat.conversation.id) { mutableStateOf(false) }
    var memoryOpen by rememberSaveable(chat.conversation.id) { mutableStateOf(false) }
    var memoryMessageIds by rememberSaveable(chat.conversation.id) { mutableStateOf(arrayListOf<Long>()) }
    var chapterMemoryDraft by rememberSaveable(chat.conversation.id) { mutableStateOf<String?>(null) }
    var chapterMemorySaveRevision by rememberSaveable(chat.conversation.id) { mutableStateOf(0) }
    var chaptersOpen by rememberSaveable(chat.conversation.id) { mutableStateOf(false) }
    var chapterDirectoryStart by rememberSaveable(chat.conversation.id) { mutableIntStateOf(0) }
    var expandChapterDetails by rememberSaveable(chat.conversation.id) { mutableStateOf(false) }
    var chapterMessageId by rememberSaveable(chat.conversation.id) { mutableStateOf<Long?>(null) }
    val chapterLabels = chapterLabels()
    var messageToTranslate by remember(chat.conversation.id) { mutableStateOf<MessageTranslationTarget<Long>?>(null) }
    var inlineTranslation by remember(chat.conversation.id) { mutableStateOf<InlineMessageTranslation<Long>?>(null) }
    var quoteMessageId by rememberSaveable(chat.conversation.id) { mutableStateOf<Long?>(null) }
    var replyInstructionsOpen by rememberSaveable(chat.conversation.id) { mutableStateOf(false) }
    var authorNoteOpen by rememberSaveable(chat.conversation.id) { mutableStateOf(false) }
    var promptOverridesOpen by rememberSaveable(chat.conversation.id) { mutableStateOf(false) }
    var generationHistoryFirst by rememberSaveable(chat.conversation.id) { mutableStateOf<Boolean?>(null) }
    var tokenUsageOpen by rememberSaveable(chat.conversation.id) { mutableStateOf(false) }
    var requestPreviewOpen by rememberSaveable(chat.conversation.id) { mutableStateOf(false) }
    var confirmingDeletion by rememberSaveable(chat.conversation.id) { mutableStateOf(false) }
    var bookmarksOpen by rememberSaveable(chat.conversation.id) { mutableStateOf(false) }
    var bookmarkMemorySaveRevision by rememberSaveable(chat.conversation.id) { mutableStateOf(0) }
    var searching by rememberSaveable(chat.conversation.id) { mutableStateOf(false) }
    var searchQuery by rememberSaveable(chat.conversation.id) { mutableStateOf("") }
    var activeSearch by rememberSaveable(chat.conversation.id) { mutableStateOf("") }
    var activeSearchBookmarkedOnly by rememberSaveable(chat.conversation.id) { mutableStateOf(false) }
    var searchBookmarkedOnly by rememberSaveable(chat.conversation.id) { mutableStateOf(false) }
    var activeSearchBySpeaker by rememberSaveable(chat.conversation.id) { mutableStateOf(false) }
    var searchBySpeaker by rememberSaveable(chat.conversation.id) { mutableStateOf(false) }
    var lookupStartedAtLatest by rememberSaveable(chat.conversation.id) { mutableStateOf(false) }
    var browsingReadingLocations by rememberSaveable(chat.conversation.id) { mutableStateOf(false) }
    var readingBeforeLookup by rememberSaveable(chat.conversation.id) { mutableStateOf<String?>(null) }
    var highlightedMessageId by rememberSaveable(chat.conversation.id) { mutableStateOf<Long?>(null) }
    var searchReveal by remember(chat.conversation.id) { mutableStateOf<MessageSearchReveal?>(null) }
    val generating = state.replyingHere
    val bottomItems = if (generating) 2 else 1
    val messageList = key(chat.conversation.id) {
        val initial = remember {
            val saved = chat.readingPosition
            val messageId = chat.openingMessage?.key ?: saved?.messageKey
            val index = chat.messages.indexOfFirst { it.id == messageId }
            if (index < 0) 0 to 0
            else (chat.messages.lastIndex - index + bottomItems) to (saved?.scrollOffset?.takeIf { chat.openingMessage == null } ?: 0)
        }
        rememberLazyListState(initial.first, initial.second)
    }
    LaunchedEffect(chat.conversation.id, chat.openingMessage) {
        val opening = chat.openingMessage ?: return@LaunchedEffect
        val messageId = opening.key
        val index = chat.messages.indexOfFirst { it.id == messageId }
        if (index >= 0) {
            messageList.scrollToItem(chat.messages.lastIndex - index + bottomItems)
            val term = opening.searchTerm?.trim()?.takeIf { it.isNotEmpty() }
            readingBeforeLookup = chat.readingPosition?.takeIf { position ->
                opening.temporary && chat.messages.any { it.id == position.messageKey }
            }?.encode()
            activeSearch = term.orEmpty()
            activeSearchBookmarkedOnly = opening.bookmarkedOnly
            activeSearchBySpeaker = false
            browsingReadingLocations = opening.temporary && term == null
            lookupStartedAtLatest = opening.temporary && readingBeforeLookup == null
            highlightedMessageId = messageId
            searchReveal = term?.let(::MessageSearchReveal)
        }
        tavern.clearOpeningMessage(chat.conversation.id, opening)
    }
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val activeBranch = branches.firstOrNull { it.isCurrent }
    val branchReturn = activeBranch?.availableSource?.takeIf { state.canSwitchChats }?.let { source ->
        ConversationMenuAction(
            stringResource(if (activeBranch.source != null) R.string.story_branch_open_source else R.string.story_branch_open_ancestor),
        ) {
            focus.clearFocus()
            tavern.open(source)
        }
    }
    fun openStoryBranches() {
        focus.clearFocus()
        branchQuery.value = ""
        compareBranchId = null
        showBranches = true
    }
    fun openWorldInfo(bookName: String? = null, entry: LoreTrialEditTarget? = null, fromSettings: Boolean = false) {
        worldFromSettings = fromSettings
        focus.clearFocus()
        val bookEntry = entry as? LoreTrialEditTarget.Book
        worldInfoAttachment = bookEntry?.attachedName ?: bookName
        worldInfoEntryId = bookEntry?.entryId
        worldInfoEmbeddedIndex = (entry as? LoreTrialEditTarget.Embedded)?.index
        worldInfoOpen = true
    }
    fun openChapterDirectory(messageIndex: Int, expandChapter: Boolean = false) {
        focus.clearFocus()
        chapterDirectoryStart = messageIndex
        expandChapterDetails = expandChapter
        chaptersOpen = true
    }
    val composerFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var viewedImage by remember(chat.conversation.id) { mutableStateOf<ChatImage?>(null) }
    val openImageLabel = stringResource(R.string.open_chat_image)
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        tavern.attachDraftImages(chat.conversation.id, uris)
    }
    var focusDraft by remember { mutableStateOf(false) }
    var playerDraftOpen by rememberSaveable(chat.conversation.id) { mutableStateOf(false) }
    LaunchedEffect(focusDraft) {
        if (focusDraft) {
            composerFocus.requestFocus()
            focusDraft = false
        }
    }
    val saveQuotedDraft: (String) -> Unit = { draft ->
        tavern.setDraft(draft)
        quoteMessageId = null
        focusDraft = true
    }
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val speaker = remember(chat.conversation.id, context.applicationContext) { AndroidReplySpeaker(context) }
    val speech = remember(scope, speaker) { ReplySpeech<Long>(scope, speaker::speak) }
    val speechState by speech.state.collectAsStateWithLifecycle()
    val speechLabels = messageSpeechLabels()
    fun visibleTranslationFor(message: Message): SavedMessageTranslation? =
        inlineTranslation?.forMessage(message.id, message.content)
            ?.takeUnless { highlightedMessageId == message.id && searchReveal != null }
    DisposableEffect(lifecycle, speech, speaker) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) speech.stop()
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            speech.stop()
            speaker.close()
        }
    }
    LaunchedEffect(speech, chat.messages, inlineTranslation, highlightedMessageId, searchReveal) {
        speech.stopIfChanged { id ->
            chat.messages.firstOrNull { it.id == id }?.let { message ->
                replySpeechSource(message.content, message.role == "user", visibleTranslationFor(message))
            }
        }
    }
    var pendingReveal by remember(chat.conversation.id) { mutableStateOf<Pair<Long, MessageSearchReveal?>?>(null) }
    fun revealMessage(index: Int, term: String? = null) {
        val id = chat.messages.getOrNull(index)?.id ?: return
        highlightedMessageId = id
        searchReveal = null
        pendingReveal = id to term?.let(::MessageSearchReveal)
    }
    LaunchedEffect(messageList, pendingReveal, chat.messages.size, generating) {
        val (id, reveal) = pendingReveal ?: return@LaunchedEffect
        val index = chat.messages.indexOfFirst { it.id == id }
        if (index >= 0) {
            messageList.scrollToItem(chat.messages.lastIndex - index + bottomItems)
            searchReveal = reveal
        }
        pendingReveal = null
    }
    fun closeChatSearch() {
        browsingReadingLocations = false
        activeSearch = ""
        activeSearchBookmarkedOnly = false
        activeSearchBySpeaker = false
        lookupStartedAtLatest = false
        highlightedMessageId = null
        readingBeforeLookup = null
        searchReveal = null
        pendingReveal = null
    }
    val returnPosition = remember(readingBeforeLookup) { readingBeforeLookup?.let(ChatReadingPosition::decode) }
    val returnMessageIndex = remember(returnPosition, chat.messages) {
        returnPosition?.let { position -> chat.messages.indexOfFirst { it.id == position.messageKey } } ?: -1
    }
    fun returnFromLookup(index: Int, offset: Int = 0) {
        pendingReveal = null
        searchReveal = null
        scope.launch {
            messageList.scrollToItem(index, offset)
            closeChatSearch()
        }
    }
    val returnToReading = when {
        lookupStartedAtLatest -> ReadingPositionAction(stringResource(R.string.back_to_latest_after_search)) {
            returnFromLookup(0)
        }
        returnPosition != null && returnMessageIndex >= 0 -> ReadingPositionAction(stringResource(R.string.return_to_reading_position)) {
            returnFromLookup(chat.messages.lastIndex - returnMessageIndex + bottomItems, returnPosition.scrollOffset)
        }
        else -> null
    }
    fun saveVisibleReadingPosition(): ChatReadingPosition? {
        val position = messageList.captureReadingPosition(chat.messages.size)
        if (!messageList.canScrollBackward || position != null) {
            tavern.rememberReadingPosition(chat.conversation.id, position)
        }
        return position
    }
    fun rememberLookupOrigin(): ChatReadingPosition? {
        lookupStartedAtLatest = !messageList.canScrollBackward
        val position = saveVisibleReadingPosition()
        readingBeforeLookup = position?.encode()
        return position
    }
    fun openReadingLocation(index: Int, term: String? = null) {
        if (index !in chat.messages.indices) return
        if (returnToReading == null || (activeSearch.isEmpty() && !browsingReadingLocations)) rememberLookupOrigin()
        browsingReadingLocations = true
        activeSearch = ""
        activeSearchBookmarkedOnly = false
        activeSearchBySpeaker = false
        revealMessage(index, term)
    }
    val readingLocationActions = ReadingLocationActions(
        returnToReading,
        ReadingPositionAction(stringResource(R.string.keep_reading_here), enabled = pendingReveal == null) {
            saveVisibleReadingPosition()
            closeChatSearch()
        },
    )
    fun openChatSearch() {
        searchBookmarkedOnly = activeSearchBookmarkedOnly
        searchBySpeaker = activeSearchBySpeaker
        if (activeSearch.isNotEmpty()) searchQuery = activeSearch
        else if (!browsingReadingLocations || returnToReading == null) rememberLookupOrigin()
        focus.clearFocus()
        searching = true
    }
    val canFindMessages = chat.messages.isNotEmpty() && !state.working && !state.committingMessage
    RegisterChatFindShortcut(findShortcut, enabled = canFindMessages && !searching, open = ::openChatSearch)
    val assistant = chat.card?.name ?: stringResource(R.string.assistant)
    val portraitFile = tavern.cardFile(chat.conversation)
    val messagePortrait = rememberCharacterPortrait(portraitFile) { portraitFile?.let(::decodeCardPortrait) }
    val user = chat.conversation.userName.ifBlank { stringResource(R.string.you) }
    val searchTerm = if (searching) searchQuery else activeSearch
    val searchableMessages = if (searchTerm.isNotBlank()) remember(chat.messages, user, assistant) {
        chat.messages.map { message ->
            SearchableChatMessage(message.content, message.speakerName ?: if (message.role == "user") user else assistant, message.bookmarked)
        }
    } else emptyList()
    val searchMatches = rememberChatMessageMatches(
        searchableMessages, searchTerm,
        bookmarkedOnly = if (searching) searchBookmarkedOnly else activeSearchBookmarkedOnly,
        bySpeaker = if (searching) searchBySpeaker else activeSearchBySpeaker,
    )
    val draftEditorLabels = DraftEditorLabels(
        expand = stringResource(R.string.expand_chat_draft),
        title = stringResource(R.string.edit_chat_draft),
        field = stringResource(R.string.message_label),
        lengthWarning = stringResource(R.string.message_too_long, MAX_CHAT_DRAFT_LENGTH),
        save = stringResource(R.string.save_chat_draft),
        send = stringResource(R.string.send),
        cancel = stringResource(R.string.cancel),
        discardTitle = stringResource(R.string.discard_chat_draft_title),
        discardMessage = stringResource(R.string.discard_chat_draft_message),
        discard = stringResource(R.string.discard_chat_draft),
        keepEditing = stringResource(R.string.keep_editing_chat_draft),
        attachmentCount = state.draftImages.size.takeIf { it > 0 }?.let {
            pluralStringResource(R.plurals.chat_draft_attachment_count, it, it)
        },
    )
    val draftEditorViewport = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding()
    val draftEditorProperties = DialogProperties(
        usePlatformDefaultWidth = false,
        decorFitsSystemWindows = false,
        dismissOnClickOutside = false,
    )
    val turns = remember(chat.messages) { chat.messages.map(Message::toTurn) }
    val chapters = remember(turns) {
        turns.mapIndexedNotNull { index, turn -> turn.chapter?.let { index to it } }
    }
    val previewActions = chatPreviewActions(turns, state.draft, state.draftImages)
    val reviewableActions = previewActions.filterNot(state::needsSpeakerChoice)
    LaunchedEffect(reviewableActions.isEmpty()) {
        if (reviewableActions.isEmpty()) requestPreviewOpen = false
    }
    val pausedRound = state.unfinishedReplyRounds[chat.conversation.id]?.takeIf {
        it.matches(turns.size, turns.lastOrNull())
    }
    val savedRound = remember(roundSpeakers, chat.conversation.replyRoundOrder) {
        chooseReplyRound(roundSpeakers, chat.replyRoundOrder)
    }
    val mentions = chat.speakerMentions.takeIf { state.temporaryReplySnapshot == null }
    val draftMention = mentions?.target(state.draft)
    val latestReply = chat.latestReply.takeIf { ChatPreviewAction.Regenerate in previewActions }
    val waitingForReply = ChatPreviewAction.Retry in previewActions
    val canContinueReply = ChatPreviewAction.Continue in previewActions && state.modelRecovery == null
    val interactive = state.canModifyChats
    val replyContinuationStatus = when (val status = state.error) {
        null -> R.string.unfinished_reply_saved.takeIf { interactive && canContinueReply && chat.hasUnfinishedReply }
        R.string.partial_reply_saved, R.string.interrupted_reply_saved, R.string.recovered_reply,
        R.string.partial_reply_rate -> status
        R.string.output_limited_reply_saved, R.string.output_limited_round_stopped -> status.takeIf { canContinueReply }
        else -> null
    }
    fun openReplyVersions(id: Long) {
        focus.clearFocus()
        managingReplyVersions = true
        branchingMessageId = id
    }
    val firstModelMessage = remember(turns) { turns.indexOfFirst { it.includedInModelHistory } }
    val hasModelHistory = firstModelMessage >= 0
    val generateNextReply: (() -> Unit)? = if (
        interactive && ChatPreviewAction.Next in previewActions && pausedRound == null && state.modelRecovery == null
    ) ({
        focus.clearFocus()
        tavern.send(SendAction.Next)
    }) else null
    val title = conversationTitle(chat.conversation)
    val messageLabels = MessageLabels(
        stringResource(R.string.message_actions),
        stringResource(R.string.copy_message),
        stringResource(R.string.translate_message),
        { context.getString(R.string.message_translated_to, it) },
        stringResource(R.string.translation_show_original),
        stringResource(R.string.quote_message),
        stringResource(R.string.bookmark_message),
        stringResource(R.string.remove_message_bookmark),
        stringResource(R.string.message_bookmarked),
        stringResource(R.string.exclude_from_model_context),
        stringResource(R.string.include_in_model_context),
        stringResource(R.string.excluded_from_model_context),
        stringResource(R.string.add_message_to_memory),
        stringResource(R.string.copy_code),
        stringResource(R.string.edit_message),
        stringResource(R.string.edit_reply),
        stringResource(R.string.branch_from_message),
        stringResource(R.string.regenerate_in_branch),
        stringResource(R.string.reply_versions),
        stringResource(R.string.continue_reply),
        stringResource(R.string.generate_next_reply),
        stringResource(R.string.reuse_reply_character),
        stringResource(R.string.delete_message),
        MessageLinkLabels(
            stringResource(R.string.open_external_link),
            stringResource(R.string.open_link),
            stringResource(R.string.cancel),
            stringResource(R.string.error_open_link),
        ),
        addChapter = chapterLabels.add,
        editChapter = chapterLabels.edit,
        searchSource = stringResource(R.string.search_markdown_source),
    )
    val configuration = LocalConfiguration.current
    val compactHeight = configuration.screenHeightDp.dp < CompactChatHeight
    Column(Modifier.fillMaxSize()) {
        ConversationHeader(
            state = state,
            chat = chat,
            tavern = tavern,
            title = title,
            assistant = assistant,
            compactHeight = compactHeight,
            portrait = messagePortrait,
            settingsOpen = settingsOpen,
            canFindMessages = canFindMessages,
            openBranches = if (branches.isNotEmpty()) ::openStoryBranches else null,
            branchReturn = branchReturn,
            canPreviewRequest = reviewableActions.isNotEmpty(),
            find = ::openChatSearch,
            onSelect = { option, options, includeDraft ->
                when (option) {
                    ChatOption.StoryBranches -> openStoryBranches()
                    ChatOption.BookmarkedMessages -> { focus.clearFocus(); bookmarksOpen = true }
                    ChatOption.Chapters -> openChapterDirectory(
                        messageList.readingMessageIndex(chat.messages.size, bottomItems),
                    )
                    ChatOption.DeleteMessages -> { focus.clearFocus(); deletingMessages = true }
                    ChatOption.MessageContext -> { focus.clearFocus(); managingMessageContext = true }
                    ChatOption.SelectReplyCharacter -> { focus.clearFocus(); selectReplyCharacter = true }
                    ChatOption.ManageSpeakers -> { focus.clearFocus(); speakerListOpen = true }
                    ChatOption.ContinueCharacter -> { focus.clearFocus(); continueCharacter = true }
                    ChatOption.NewCharacterChat -> tavern.newChatWithCharacter()
                    ChatOption.CardDetails -> { focus.clearFocus(); showCardDetails = true }
                    ChatOption.EditCharacter -> { focus.clearFocus(); editingCharacter = true }
                    ChatOption.Rename -> renaming = true
                    ChatOption.TogglePin -> tavern.setPinned(!chat.conversation.isPinned)
                    ChatOption.SaveCharacter -> tavern.saveActiveCharacter()
                    ChatOption.MyRole -> editingRole = true
                    ChatOption.Memory -> memoryOpen = true
                    ChatOption.ReplyInstructions -> replyInstructionsOpen = true
                    ChatOption.AuthorNote -> { focus.clearFocus(); authorNoteOpen = true }
                    ChatOption.PromptOverrides -> { focus.clearFocus(); promptOverridesOpen = true }
                    ChatOption.Generation -> { focus.clearFocus(); generationHistoryFirst = false }
                    ChatOption.TokenUsage -> { focus.clearFocus(); tokenUsageOpen = true }
                    ChatOption.StartFresh -> { focus.clearFocus(); tavern.startFreshWithSettings() }
                    ChatOption.SaveOpeningTemplate -> { focus.clearFocus(); savingTemplate = true }
                    ChatOption.RequestPreview -> { focus.clearFocus(); requestPreviewOpen = true }
                    ChatOption.WorldInfo -> openWorldInfo(fromSettings = true)
                    ChatOption.ExportChatbox -> exportingChatbox = true
                    ChatOption.ExportBackup -> export(ChatExportFormat.Backup, options, includeDraft)
                    ChatOption.ExportSillyTavern -> export(ChatExportFormat.SillyTavern, options, false)
                    ChatOption.ExportSillyTavernGroup -> export(ChatExportFormat.SillyTavernGroup, options, false)
                    ChatOption.ExportMarkdown -> export(ChatExportFormat.Markdown, options, false)
                    ChatOption.ExportHtml -> export(ChatExportFormat.Html, options, false)
                    ChatOption.ExportCard -> export(ChatExportFormat.OriginalCard, options, false)
                    ChatOption.ImportSillyTavern -> importHistory()
                    ChatOption.ToggleArchive -> tavern.setArchived(!chat.conversation.isArchived)
                    ChatOption.Delete -> confirmingDeletion = true
                }
            },
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        ConversationBranchSnackbar(chat.conversation.id, state.messageBranchNotice, activeBranch?.source, tavern)
        LibraryRestoreStatus(state, tavern)
        if (state.exporting) FileProgressLabel(
            stringResource(R.string.export_in_progress), Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
        if (state.working) LinearProgressIndicator(Modifier.fillMaxWidth())
        state.replyChat?.takeUnless { generating }?.let { replyChat ->
            BackgroundReplyButton(
                stringResource(R.string.background_reply, conversationTitle(replyChat.conversation)),
                state.canSwitchChats,
                { focus.clearFocus(); tavern.open(replyChat.conversation) },
                Modifier.padding(horizontal = 12.dp),
            )
        }
        if (activeSearch.isNotEmpty()) {
            val selectedPosition = remember(searchMatches, chat.messages, highlightedMessageId) {
                searchMatches?.indexOfFirst {
                    highlightedMessageId != null && chat.messages.getOrNull(it.messageIndex)?.id == highlightedMessageId
                } ?: -1
            }
            ChatSearchNavigation(
                query = activeSearch,
                bookmarkedOnly = activeSearchBookmarkedOnly,
                bySpeaker = activeSearchBySpeaker,
                matches = searchMatches.takeUnless { searching },
                selectedPosition = selectedPosition,
                canJumpToLatest = messageList.canScrollBackward,
                showJumpToLatest = !lookupStartedAtLatest,
                readingLocationActions = readingLocationActions,
                labels = chatSearchNavigationLabels(),
                edit = ::openChatSearch,
                jumpToLatest = {
                    searchReveal = null
                    pendingReveal = null
                    scope.launch { messageList.scrollToItem(0) }
                },
                select = { index -> revealMessage(index, activeSearch.takeUnless { activeSearchBySpeaker }) },
            )
        }
        if (activeSearch.isEmpty()) CurrentChapterButton(
            chapters, messageList, chat.messages.size, bottomItems, chapterLabels, ::openChapterDirectory,
        )
        ChatHistory(
            state = messageList,
            showJumpToLatest = activeSearch.isEmpty(),
            latestReplyKey = chat.messages.lastOrNull()?.takeIf { it.role == "assistant" }?.id,
            newestUserMessageIndex = remember(chat.messages) { chat.messages.indexOfLast { it.role == "user" } },
            messageCount = chat.messages.size,
            recordReadingPosition = !state.working,
            pauseReadingPosition = searching || activeSearch.isNotEmpty() || browsingReadingLocations ||
                chat.openingMessage?.temporary == true,
            readingLocationActions = readingLocationActions.takeIf { browsingReadingLocations && activeSearch.isEmpty() },
            onNewUserMessage = {
                if (browsingReadingLocations || activeSearch.isNotEmpty()) {
                    closeChatSearch()
                    tavern.rememberReadingPosition(chat.conversation.id, null)
                }
            },
            saveReadingPosition = { tavern.rememberReadingPosition(chat.conversation.id, it) },
            jumpLabel = stringResource(if (generating) R.string.view_live_reply else R.string.jump_to_latest),
            beforeJumpToLatest = {
                if (generating && rememberLookupOrigin() != null) browsingReadingLocations = true
            },
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.Top),
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = if (configuration.screenWidthDp < 340) 12.dp else 18.dp),
        ) {
            if (generating) {
                item(key = StreamingReplyKey) {
                    StreamingReply(
                        replyText,
                        speaker = state.replyingSpeaker ?: assistant,
                        showAvatar = chat.card != null || state.replyingSpeaker != null,
                        portrait = messagePortrait.takeIf { (state.replyingSpeaker ?: assistant) == assistant },
                        pendingLabel = stringResource(if (state.thinking) R.string.model_thinking else R.string.waiting_reply),
                        labels = messageLabels,
                    )
                }
            }
            itemsIndexed(
                chat.messages.asReversed(),
                key = { _, message -> message.id },
                contentType = { _, message -> message.role },
            ) { reversed, message ->
                val index = chat.messages.lastIndex - reversed
                val own = message.role == "user"
                val translation = visibleTranslationFor(message)
                val speaker = message.speakerName ?: if (own) user else assistant
                val replies = chat.alternatives[message.id].orEmpty()
                val selectedReply = replies.indexOf(message.content)
                val hasReplyVersions = replies.size > 1 && selectedReply >= 0
                val isLatestReply = chat.lastAssistantMessage?.id == message.id
                Column {
                    MessageBubble(
                        speaker,
                        message.content,
                        own,
                        labels = messageLabels,
                        showAvatar = !own && (chat.card != null || message.replyCharacterId != null || message.speakerName != null),
                        showOwnSpeaker = own && message.speakerName != null && speaker != user,
                        separateSpeaker = !own && chat.messages.getOrNull(index - 1)?.let {
                            it.role == "assistant" && (it.speakerName ?: assistant) != speaker
                        } == true,
                        portrait = messagePortrait.takeIf { speaker == assistant && message.replyCharacterId == null },
                        chapterTitle = message.chapter?.title,
                        showChapter = chapters.size > 1 || activeSearch.isNotEmpty(),
                        openChapter = message.chapter?.let { { openChapterDirectory(index, expandChapter = true) } },
                        editChapter = if (interactive) ({
                            focus.clearFocus()
                            chapterMessageId = message.id
                        }) else null,
                        copy = copy.takeIf { message.content.isNotBlank() },
                        speechAction = speech.messageAction(
                            message.id, replySpeechSource(message.content, own, translation), speechState, speechLabels,
                        ),
                        attachment = message.images.takeIf { it.isNotEmpty() }?.let { images ->
                            {
                                MessageImagePreviews(
                                    images, if (compactHeight) 104.dp else 168.dp,
                                    label = { index -> stringResource(R.string.chat_image_position, index + 1) },
                                    decode = ::decodeChatThumbnail, openLabel = openImageLabel,
                                    onOpen = { focus.clearFocus(); viewedImage = it },
                                )
                            }
                        },
                        edit = if (interactive) ({
                            focus.clearFocus()
                            editingId = message.id
                        }) else null,
                        searchResultLabel = if (highlightedMessageId == message.id) stringResource(R.string.search_result) else null,
                        searchReveal = searchReveal.takeIf { highlightedMessageId == message.id },
                        branch = if (interactive) ({
                            focus.clearFocus()
                            managingReplyVersions = false
                            if (hasReplyVersions) branchingMessageId = message.id
                            else tavern.branchFromMessage(message.id)
                        }) else null,
                        regenerateInBranch = if (
                            interactive && state.modelRecovery == null && !own && index < turns.lastIndex &&
                            hasModelHistory && index > firstModelMessage && turns[index].includedInModelHistory
                        ) ({
                            focus.clearFocus()
                            tavern.branchFromMessage(message.id, regenerate = true)
                        }) else null,
                        replyVersions = if (interactive && hasReplyVersions) ({
                            openReplyVersions(message.id)
                        }) else null,
                        replyVersionPosition = if (hasReplyVersions) {
                            stringResource(R.string.reader_version, selectedReply + 1, replies.size)
                        } else null,
                        continueReply = if (interactive && latestReply?.id == message.id && ChatPreviewAction.Continue in previewActions) ({
                            focus.clearFocus()
                            tavern.send(SendAction.Continue)
                        }) else null,
                        nextReply = generateNextReply.takeIf { chat.messages.lastOrNull()?.id == message.id },
                        reuseSpeaker = message.replyCharacterId?.takeIf { interactive }?.let { cardId ->
                            {
                                focus.clearFocus()
                                tavern.selectSavedReplyCharacter(chat.conversation.id, cardId)
                            }
                        },
                        delete = if (interactive) ({
                            focus.clearFocus()
                            deletingMessageId = message.id
                        }) else null,
                        addToMemory = if (interactive && message.content.isNotBlank()) ({
                            focus.clearFocus()
                            memoryMessageIds = arrayListOf(message.id)
                            memoryOpen = true
                        }) else null,
                        excludedFromContext = message.excludedFromContext,
                        translation = translation,
                        showOriginal = { inlineTranslation = null },
                        readingKey = message.id,
                        translate = if (interactive && message.content.isNotBlank()) ({
                            focus.clearFocus()
                            messageToTranslate = MessageTranslationTarget(message.id, message.content)
                        }) else null,
                        toggleContextExclusion = if (interactive) ({
                            tavern.setMessageExcluded(message.id, !message.excludedFromContext)
                        }) else null,
                        bookmarked = message.bookmarked,
                        toggleBookmark = if (interactive && (message.bookmarked || message.content.isNotBlank() || message.image != null)) ({
                            tavern.setMessageBookmark(message.id, !message.bookmarked)
                        }) else null,
                        quote = if (interactive && !state.committingMessage && message.content.isNotBlank()) ({
                            val draft = chatDraftWithQuote(tavern.ui.value.draft, speaker, message.content)
                            if (draft.length <= MAX_CHAT_DRAFT_LENGTH) saveQuotedDraft(draft)
                            else {
                                focus.clearFocus()
                                quoteMessageId = message.id
                            }
                        }) else null,
                    )
                    if (isLatestReply && !generating) {
                        val canRegenerate = latestReply?.id == message.id && state.modelRecovery == null
                        LatestReplyActions(
                            selected = selectedReply,
                            count = replies.size,
                            labels = LatestReplyActionsLabels(
                                continueReply = stringResource(R.string.reader_extend),
                                regenerate = stringResource(R.string.reader_regenerate),
                                previous = stringResource(R.string.previous_reply_short),
                                next = stringResource(R.string.next_reply_short),
                                versions = stringResource(R.string.reply_versions),
                                position = stringResource(R.string.reply_position, selectedReply + 1, replies.size),
                            ),
                            enabled = interactive,
                            continueReply = if (canRegenerate && canContinueReply && replyContinuationStatus == null) ({
                                focus.clearFocus()
                                tavern.send(SendAction.Continue)
                            }) else null,
                            regenerate = if (canRegenerate) ({
                                focus.clearFocus()
                                tavern.send(SendAction.Regenerate)
                            }) else null,
                            switchReply = tavern::switchReply,
                            openVersions = { openReplyVersions(message.id) },
                        )
                    }
                }
            }
            if (chat.messages.isEmpty() && !generating) {
                item {
                    Box(Modifier.fillParentMaxHeight(0.87f)) {
                        MobileEmptyChat(
                            interactive,
                            if (chat.conversation.isPlain) ({ focus.clearFocus(); selectReplyCharacter = true }) else null,
                        )
                    }
                }
            }
            item { Box(Modifier.size(2.dp)) }
        }
        if (replyContinuationStatus != null) ReplyContinuationBar(
            message = stringResource(replyContinuationStatus),
            continueLabel = stringResource(R.string.continue_reply),
            warning = replyContinuationStatus == R.string.interrupted_reply_saved ||
                replyContinuationStatus == R.string.partial_reply_rate,
            continueReply = if (interactive && canContinueReply) ({
                focus.clearFocus()
                tavern.send(SendAction.Continue)
            }) else null,
            switchModelLabel = stringResource(R.string.switch_model_and_continue),
            switchModel = if (interactive && canContinueReply && state.canContinueWithAnotherModel) ({
                focus.clearFocus()
                tavern.changeModelForReply()
            }) else null,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = if (compactHeight) 4.dp else 8.dp),
        )
        state.error?.takeUnless { it == replyContinuationStatus }?.let { error ->
            val canRetry = state.replyRetryAction?.previewAction in previewActions
            val actionLabel = when (error) {
                R.string.error_auth, R.string.error_endpoint, R.string.error_network -> R.string.fix_model_connection
                R.string.error_model_unavailable -> R.string.edit_failed_model_id
                R.string.error_stream_unsupported -> R.string.use_complete_reply
                R.string.error_quota, R.string.partial_reply_quota, R.string.error_image_input -> R.string.change_model_connection
                R.string.error_request_size, R.string.error_context_length -> R.string.adjust_chat_history
                R.string.error_generation_rejected, R.string.error_output_limit -> R.string.generation_settings
                R.string.output_limited_reply_saved, R.string.output_limited_round_stopped -> R.string.generation_settings
                R.string.local_reply_limit_saved -> when {
                    pausedRound != null -> null
                    ChatPreviewAction.Continue in previewActions -> R.string.continue_reply
                    ChatPreviewAction.Next in previewActions -> R.string.generate_next_reply
                    else -> null
                }
                else -> null
            }
            val canSwitchModel = state.hasAlternativeReplyModel &&
                (actionLabel == R.string.fix_model_connection || error == R.string.error_model_unavailable || error == R.string.error_rate)
            InlineError(
                error, Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                inlineAction = actionLabel == R.string.continue_reply &&
                    configuration.screenWidthDp >= 600 && compactHeight,
                action = if ((actionLabel != null || canRetry || canSwitchModel) && interactive) ({
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (canRetry) TextButton(
                            onClick = { focus.clearFocus(); tavern.retryFailedReply() },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(stringResource(R.string.retry_reply)) }
                        if (canSwitchModel) TextButton(
                            onClick = { focus.clearFocus(); tavern.changeModelForReply() },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(stringResource(R.string.switch_model_and_retry)) }
                        if (actionLabel != null) TextButton(
                            onClick = {
                                focus.clearFocus()
                                when (actionLabel) {
                                    R.string.continue_reply -> tavern.send(SendAction.Continue)
                                    R.string.generate_next_reply -> tavern.send(SendAction.Next)
                                    R.string.adjust_chat_history -> generationHistoryFirst = true
                                    R.string.generation_settings -> generationHistoryFirst = false
                                    R.string.change_model_connection -> tavern.changeModelForReply()
                                    else -> tavern.repairChatConnection()
                                }
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(stringResource(actionLabel)) }
                    }
                }) else null,
            )
        }
        if (pausedRound != null) {
            ConversationPausedReplyRound(
                chatId = chat.conversation.id,
                round = pausedRound,
                remainingSpeakers = pausedRound.remainingSpeakers(turns.size, turns.lastOrNull(), roundSpeakers),
                availableSpeakers = pausedRound.availableSpeakers(roundSpeakers),
                enabled = interactive && state.modelRecovery == null,
                busy = state.working,
                canSwitchModel = state.profiles.entries.any { it.id != state.connection?.id },
                error = state.error,
                tavern = tavern,
            )
        } else if (!generating && waitingForReply && state.nextSpeaker == null && state.replyRetryAction != SendAction.Retry) {
            TextButton(
                onClick = { focus.clearFocus(); tavern.send(SendAction.Retry) },
                enabled = interactive,
                modifier = Modifier.padding(horizontal = 12.dp).heightIn(min = 48.dp),
            ) {
                Text(stringResource(if (!state.hasDraft) R.string.generate_reply else R.string.reply_to_last_message))
            }
        }
        if (interactive) state.nextSpeaker?.let { speaker ->
            val speakerName = roundSpeakers.firstOrNull { it.key == state.nextReplySnapshot?.id }?.displayName
                ?: speaker.chatName
            ReplyCharacterBar(
                selectedLabel = stringResource(
                    when {
                        draftMention != null -> R.string.default_mentioned_reply_character
                        state.usingPreferredSpeaker -> R.string.preferred_reply_character
                        else -> R.string.next_reply_character
                    },
                    speakerName,
                ),
                optionsLabel = stringResource(R.string.reply_character_options),
                keepLabel = if (state.usingPreferredSpeaker) null else stringResource(R.string.keep_reply_character),
                keep = tavern::keepReplyCharacter,
                saveSpeakerLabel = stringResource(R.string.save_reply_character).takeUnless {
                    chat.savedReplyCharacters.any { saved -> saved.id == state.nextReplySnapshot?.id }
                },
                saveSpeaker = tavern::saveReplyCharacterForChat,
                chooseLabel = stringResource(R.string.select_reply_character),
                choose = { focus.clearFocus(); selectReplyCharacter = true },
                manageLabel = stringResource(R.string.manage_speakers),
                manage = { focus.clearFocus(); speakerListOpen = true },
                clearLabel = stringResource(
                    if (state.usingPreferredSpeaker) R.string.restore_reply_character else R.string.clear_reply_character,
                ),
                clear = tavern::clearReplyCharacter,
                replyLabel = stringResource(when {
                    !state.hasDraft -> R.string.reply_now
                    waitingForReply -> R.string.reply_to_last_message
                    else -> R.string.generate_next_reply
                }),
                replyInOptions = state.hasDraft,
                reply = if (waitingForReply) ({
                    focus.clearFocus()
                    tavern.send(SendAction.Retry)
                }) else generateNextReply,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            )
        }
        if (interactive && state.nextSpeaker == null && chat.savedReplyCharacters.isNotEmpty()) {
            TextButton(
                onClick = { focus.clearFocus(); selectReplyCharacter = true },
                modifier = Modifier.padding(horizontal = 12.dp).heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.select_reply_character)) }
        }
        ReplySpeechBar(
            state = speechState,
            reading = stringResource(if (speechState.translationLocale != null) R.string.reading_translation else R.string.reading_reply),
            paused = stringResource(R.string.reading_reply_paused),
            pauseLabel = stringResource(R.string.speech_control_pause),
            resumeLabel = stringResource(R.string.speech_control_resume),
            pauseOrResume = speech::pauseOrResume,
            stopLabel = stringResource(R.string.speech_control_stop),
            dismissLabel = stringResource(R.string.preview_close),
            error = when (speechState.issue) {
                SpeechIssue.Empty -> stringResource(R.string.speech_empty)
                SpeechIssue.VoiceUnavailable -> speechState.translationLocale?.let {
                    stringResource(R.string.translation_voice_unavailable, it.translationLabel())
                } ?: stringResource(R.string.speech_voice_unavailable)
                SpeechIssue.PlaybackFailed -> stringResource(R.string.speech_playback_failed)
                null -> null
            },
            stop = speech::stop,
        )
        key(chat.conversation.id) {
            ChatComposer(
                state.draft,
                tavern::setDraft,
                generating = generating,
                working = state.working,
                actionsEnabled = !state.writingBackup && !state.addingDraftImagesHere && (!state.streaming || generating),
                outlinedCard = true,
                fieldLabel = stringResource(R.string.reader_chat_hint),
                lengthWarning = stringResource(R.string.message_too_long, MAX_CHAT_DRAFT_LENGTH),
                actionLabel = stringResource(if (generating) R.string.stop else R.string.send),
                onAction = { if (generating) tavern.stop() else tavern.send(SendAction.Send) },
                optionsLabel = stringResource(R.string.send_options),
                addWithoutReplyLabel = stringResource(R.string.add_without_reply),
                addWithoutReply = { focus.clearFocus(); tavern.send(SendAction.AddWithoutReply) },
                previewRequestLabel = stringResource(R.string.request_preview),
                previewRequest = if (reviewableActions.isEmpty()) null else ({ focus.clearFocus(); requestPreviewOpen = true }),
                generateNextReplyLabel = stringResource(R.string.generate_next_reply),
                generateNextReply = generateNextReply,
                draftEditorLabels = draftEditorLabels,
                draftReplyLabel = stringResource(R.string.draft_my_reply),
                draftReply = if (!hasModelHistory) null else {
                    { focus.clearFocus(); playerDraftOpen = true }
                },
                replyRoundLabel = stringResource(R.string.reply_round),
                replyRound = if (roundSpeakers.size >= 2) {
                    { focus.clearFocus(); replyRoundOpen = true }
                } else null,
                savedReplyRound = savedRound?.takeIf { previewActions.isNotEmpty() }?.let { speakers ->
                    SavedReplyRoundAction(
                        label = stringResource(
                            if (state.hasDraft) R.string.send_in_saved_order else R.string.reply_in_saved_order,
                        ),
                        speakers = speakers.joinToString(" → ", transform = ReplyRoundSpeaker::displayName),
                        start = {
                            focus.clearFocus()
                            tavern.replyRound(chat.conversation.id, speakers.map(ReplyRoundSpeaker::key))
                        },
                    )
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = if (compactHeight) 4.dp else 8.dp),
                committingMessage = state.committingMessage,
                inputModifier = Modifier.focusRequester(composerFocus),
                draftEditorViewport = draftEditorViewport,
                draftEditorProperties = draftEditorProperties,
                mentions = mentions?.let {
                    val context = LocalContext.current
                    SpeakerMentionControls(
                        speakers = it,
                        mentionLabel = stringResource(R.string.mention_speaker),
                        suggestionLabel = stringResource(R.string.mention_speaker_suggestions),
                        ambiguousLabel = stringResource(R.string.ambiguous_speaker_mention),
                        manualSelectionLabel = stringResource(R.string.select_reply_character),
                        nextSpeakerLabel = { name -> context.getString(R.string.mentioned_reply_character, name) },
                        chooseSpeaker = { focus.clearFocus(); selectReplyCharacter = true },
                        focusInput = { composerFocus.requestFocus(); keyboard?.show() },
                    )
                },
                maxVisibleLines = if (compactHeight) 2 else 4,
                quickPhrasesLabel = stringResource(R.string.quick_phrases),
                quickPhrases = { draft, close, insert ->
                    ConversationQuickPhrases(state, tavern, draft, close, insert)
                },
                image = DraftImageControls(
                    selected = state.draftImages,
                    chooseLabel = stringResource(R.string.add_chat_images),
                    pasteLabel = stringResource(R.string.paste_chat_image),
                    removeLabel = { index -> stringResource(R.string.remove_chat_image_position, index + 1) },
                    limitLabel = stringResource(R.string.error_too_many_message_images),
                    choose = { focus.clearFocus(); imagePicker.launch(arrayOf("image/jpeg", "image/png")) },
                    paste = { tavern.pasteDraftImage(chat.conversation.id) },
                    pasteFromKeyboard = { tavern.pasteDraftImageFromKeyboard(chat.conversation.id) },
                    addEnabled = state.pendingDraftImages == null,
                    progressLabel = if (state.addingDraftImagesHere) stringResource(R.string.adding_draft_images) else null,
                    remove = { index -> tavern.removeDraftImage(chat.conversation.id, index) },
                    preview = { index, image ->
                        ChatImagePreview(
                            image, stringResource(R.string.chat_image_position, index + 1), ::decodeChatThumbnail,
                            edge = if (compactHeight) 48.dp else 56.dp, openLabel = openImageLabel,
                            onOpen = { focus.clearFocus(); viewedImage = image },
                        )
                    },
                ),
            )
        }
    }
    if (speakerListOpen) SpeakerListDialog(
        savedSpeakers = chat.savedReplyCharacters,
        preferred = chat.preferredReplySnapshot,
        labels = SpeakerListLabels(
            title = stringResource(R.string.manage_speakers),
            defaultSpeaker = stringResource(R.string.speaker_list_default),
            originalSpeaker = stringResource(R.string.speaker_list_original, chat.card?.chatName ?: assistant),
            standaloneSpeaker = stringResource(R.string.speaker_list_standalone),
            add = stringResource(R.string.speaker_list_add),
            added = { context.getString(R.string.speaker_list_added, it) },
            remove = stringResource(R.string.remove),
            removeSpeaker = { context.getString(R.string.saved_reply_character_remove_description, it) },
            save = stringResource(R.string.save_chat_title),
            cancel = stringResource(R.string.cancel),
            back = stringResource(R.string.back),
            list = characterListLabels().copy(empty = stringResource(R.string.speaker_list_no_more_cards)),
        ),
        busy = !interactive,
        error = state.error?.takeIf { it == R.string.error_manage_speakers || it == R.string.error_manage_speakers_capacity }
            ?.let { stringResource(it) },
        revision = state.characterLibraryRevision,
        load = tavern::listCharacters,
        loadPortrait = { tavern.readLibraryPortrait(it)?.let(::decodeCardPortrait) },
        sourceLabel = { librarySourceLabel(it) },
        save = { edit -> tavern.editSpeakerList(chat.conversation.id, edit) { speakerListOpen = false } },
        close = { speakerListOpen = false },
    )
    val roundRequest = if (replyRoundOpen && roundPreviewKeys.isNotEmpty()) {
        replyRoundRequest(roundSpeakers, roundPreviewKeys, turns, state.hasDraft, roundPreviewKeepsDraft)
    } else null
    if (replyRoundOpen) ReplyRoundDialog(
        speakers = roundSpeakers,
        visible = roundRequest == null,
        initialOrder = chat.replyRoundOrder,
        canStart = previewActions.isNotEmpty(),
        busy = !interactive,
        error = state.error?.takeIf { it == R.string.error_reply_round_order }?.let { stringResource(it) },
        labels = conversationReplyRoundLabels(
            hasDraft = state.hasDraft,
            canKeepDraft = state.hasDraft &&
                (ChatPreviewAction.Next in previewActions || ChatPreviewAction.Retry in previewActions),
        ),
        onDismiss = {
            roundPreviewKeys = arrayListOf()
            replyRoundOpen = false
        },
        onSave = { keys -> tavern.saveReplyRoundOrder(chat.conversation.id, keys) {
            roundPreviewKeys = arrayListOf()
            replyRoundOpen = false
        } },
        onConfirm = { keys, keepDraft ->
            roundPreviewKeys = arrayListOf()
            replyRoundOpen = false
            tavern.replyRound(chat.conversation.id, keys, keepDraft = keepDraft)
        },
        onPreview = { keys, keepDraft ->
            roundPreviewKeys = ArrayList(keys)
            roundPreviewKeepsDraft = keepDraft
        },
    )
    if (playerDraftOpen) EditMessageDialog(
        before = state.draft,
        maxLength = MAX_CHAT_DRAFT_LENGTH,
        trimText = false,
        labels = EditMessageLabels(
            title = stringResource(R.string.draft_my_reply),
            hint = stringResource(R.string.player_draft_review),
            field = stringResource(R.string.message_label),
            lengthWarning = stringResource(R.string.message_too_long, MAX_CHAT_DRAFT_LENGTH),
            confirm = stringResource(R.string.use_player_draft),
            cancel = stringResource(R.string.cancel),
        ),
        onDismiss = { playerDraftOpen = false },
        onSave = { draft ->
            tavern.setDraft(draft)
            playerDraftOpen = false
            focusDraft = true
        },
        saving = !interactive,
        suggestion = EditMessageSuggestion(
            action = stringResource(R.string.generate_player_draft),
            stop = stringResource(R.string.memory_draft_stop),
            pending = stringResource(R.string.player_draft_pending),
            ready = stringResource(R.string.player_draft_ready),
            hint = stringResource(if (state.connection == null) R.string.player_draft_connection else R.string.player_draft_hint),
            enabled = state.connection != null,
            request = { draft -> tavern.draftPlayerReply(chat.conversation.id, draft) },
            errorText = { reason ->
                context.getString(
                    when (reason) {
                        "reply_draft_connection" -> R.string.player_draft_connection
                        "reply_draft_size" -> R.string.memory_draft_size
                        "reply_draft_timeout" -> R.string.memory_draft_timeout
                        "auth" -> R.string.error_auth
                        "quota" -> R.string.error_quota
                        "rate" -> R.string.error_rate
                        "network" -> R.string.error_network
                        "endpoint" -> R.string.error_endpoint
                        "model_unavailable" -> R.string.error_model_unavailable
                        "request_size" -> R.string.error_request_size
                        "context_length" -> R.string.error_context_length
                        else -> R.string.player_draft_error
                    },
                )
            },
        ),
    )
    messageToTranslate?.takeIf { target -> chat.messages.firstOrNull { it.id == target.key }?.content == target.original }?.let { target ->
        ChatMessageTranslationDialog(
            chatId = chat.conversation.id,
            message = target.original,
            connected = state.connection != null,
            inlineTranslation = inlineTranslation?.forMessage(target.key, target.original),
            tavern = tavern,
            copy = copy,
            readInChat = { result ->
                inlineTranslation = InlineMessageTranslation(target, result)
                if (highlightedMessageId == target.key) searchReveal = null
                messageToTranslate = null
            },
            dismiss = { messageToTranslate = null },
        )
    }
    quoteMessageId?.let { id -> chat.messages.firstOrNull { it.id == id } }?.let { message ->
        val speaker = message.speakerName ?: if (message.role == "user") user else assistant
        EditMessageDialog(
            before = state.draft,
            initialText = chatDraftWithQuote(state.draft, speaker, message.content),
            maxLength = MAX_CHAT_DRAFT_LENGTH,
            trimText = false,
            labels = EditMessageLabels(
                title = stringResource(R.string.quote_draft_title),
                hint = stringResource(R.string.quote_draft_hint),
                field = stringResource(R.string.message_label),
                lengthWarning = stringResource(R.string.message_too_long, MAX_CHAT_DRAFT_LENGTH),
                confirm = stringResource(R.string.save_chat_title),
                cancel = stringResource(R.string.cancel),
            ),
            saving = !interactive || state.committingMessage,
            scrollable = true,
            onDismiss = { quoteMessageId = null },
            onSave = saveQuotedDraft,
        )
    }
    val searchBookmarkActions = MessageBookmarkActions(
        addLabel = stringResource(R.string.bookmark_message),
        removeLabel = stringResource(R.string.remove_message_bookmark),
        enabled = interactive,
        error = state.error?.takeIf { it == R.string.error_message_bookmark }?.let { stringResource(it) },
        isBookmarked = { index ->
            chat.messages.getOrNull(index)
                ?.takeIf { it.bookmarked || it.content.isNotBlank() || it.image != null }
                ?.bookmarked
        },
        change = { index, bookmarked ->
            chat.messages.getOrNull(index)?.let { tavern.setMessageBookmark(it.id, bookmarked) }
        },
    )
    if (searching) ChatMessageSearchDialog(
        bookmarks = searchBookmarkActions,
        labels = chatMessageSearchLabels(),
        viewport = Modifier.windowInsetsPadding(WindowInsets.safeDrawing).imePadding(),
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        matches = searchMatches,
        speaker = { index -> searchableMessages[index].speaker },
        query = searchQuery,
        changeQuery = { searchQuery = it },
        bookmarkedOnly = searchBookmarkedOnly,
        changeBookmarkFilter = { searchBookmarkedOnly = it },
        bySpeaker = searchBySpeaker,
        changeSpeakerFilter = { searchBySpeaker = it },
        close = { searching = false },
        select = { index ->
            activeSearch = searchQuery.trim()
            activeSearchBookmarkedOnly = searchBookmarkedOnly
            activeSearchBySpeaker = searchBySpeaker
            searching = false
            revealMessage(index, activeSearch.takeUnless { activeSearchBySpeaker })
        },
    )
    val comparison = branches.firstOrNull { it.chat.id == compareBranchId }
    val fallbackBranchTitle = stringResource(R.string.plain_chat)
    if (showBranches && comparison == null) ChatPickerDialog(
        title = stringResource(R.string.story_branches),
        chats = branches,
        enabled = state.canSwitchChats,
        empty = stringResource(R.string.no_story_branches),
        describe = { branch ->
            val summary = libraryChatSummary(branch.chat)
            val detail = listOfNotNull(
                if (branch.isMainline) stringResource(R.string.story_branch_mainline) else null,
                if (branch.isCurrent) stringResource(R.string.story_branch_current) else null,
                summary.detail,
                branch.source?.let { stringResource(R.string.story_branch_from, conversationTitle(it)) }
                    ?: branch.availableSource?.let { stringResource(R.string.story_branch_ancestor, conversationTitle(it)) },
            ).joinToString(" · ")
            summary.copy(detail = detail, current = branch.isCurrent)
        },
        closeLabel = stringResource(R.string.close_models),
        close = { showBranches = false },
        open = { branch ->
            if (tavern.open(branch.chat) != null) showBranches = false
        },
        search = ChatPickerSearch(
            label = stringResource(R.string.story_search_branches),
            clear = stringResource(R.string.clear_search),
            noMatches = stringResource(R.string.story_no_matching_branches),
            title = { it.chat.title.ifBlank { fallbackBranchTitle } },
            itemKey = { it.chat.id },
            query = branchQuery,
        ),
        trailingAction = { branch ->
            if (!branch.isCurrent) {
                val actionLabel = stringResource(R.string.story_compare_with, conversationTitle(branch.chat))
                TextButton(
                    onClick = { compareBranchId = branch.chat.id },
                    enabled = interactive,
                    modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = actionLabel },
                ) { Text(stringResource(R.string.story_compare)) }
            }
        },
    )
    if (showBranches && comparison != null) {
        val resources = LocalContext.current.resources
        StoryComparisonDialog(
            currentTitle = title,
            otherTitle = conversationTitle(comparison.chat),
            labels = StoryComparisonLabels(
                title = stringResource(R.string.story_compare_title),
                shared = { resources.getQuantityString(R.plurals.story_compare_shared, it, it) },
                same = stringResource(R.string.story_compare_same),
                end = stringResource(R.string.story_compare_end),
                missingText = stringResource(R.string.story_compare_missing_text),
                openCurrent = stringResource(R.string.story_compare_open_current),
                openOther = stringResource(R.string.story_compare_open_other),
                back = stringResource(R.string.back),
                loading = stringResource(R.string.story_compare_loading),
                failed = stringResource(R.string.story_compare_failed),
            ),
            enabled = interactive,
            load = { tavern.compareStoryBranch(chat, comparison.chat.id) },
            close = { compareBranchId = null },
            openCurrent = { messageId ->
                compareBranchId = null
                showBranches = false
                if (messageId != null) openReadingLocation(chat.messages.indexOfFirst { it.id == messageId })
                else closeChatSearch()
            },
            openOther = { messageId ->
                compareBranchId = null
                showBranches = false
                tavern.open(comparison.chat, revealMessageId = messageId)
            },
            imagePreviews = { images ->
                MessageImagePreviews(
                    images, height = 88.dp,
                    label = { index -> stringResource(R.string.chat_image_position, index + 1) },
                    decode = ::decodeChatThumbnail,
                    openLabel = openImageLabel,
                    onOpen = { viewedImage = it },
                )
            },
        )
    }
    fun reviewChapterMemory(sources: List<Pair<String, String>>) {
        chapterMemoryDraft = memoryDraftWithMessages(chat.conversation.memory, sources)
        memoryOpen = true
    }
    if (chaptersOpen) ChaptersDialog(
        chapters = chapters,
        labels = chapterLabels,
        interactive = interactive,
        visible = chapterMessageId == null && !memoryOpen,
        existingMemory = chat.conversation.memory,
        memorySaveRevision = chapterMemorySaveRevision,
        initialMessage = chapterDirectoryStart,
        expandInitialChapter = expandChapterDetails,
        branchError = state.error?.takeIf { it == R.string.error_branch_chat }?.let { stringResource(it) },
        onDismiss = { chaptersOpen = false },
        onJump = { index ->
            chaptersOpen = false
            openReadingLocation(index)
        },
        onEdit = { index -> chapterMessageId = chat.messages[index].id },
        onAddToMemory = ::reviewChapterMemory,
        onBranchFromEnd = { index ->
            tavern.branchFromMessage(chat.messages[turns.chapterEndIndex(index)].id) { chaptersOpen = false }
        },
    )
    chapterMessageId?.let { anchor ->
        val index = chat.messages.indexOfFirst { it.id == anchor }
        if (index >= 0) {
            val chapter = remember(turns, index) { turns.chapterTurns(index) }
            val canDraft = remember(chapter) { chapter.any(ChatTurn::canUseForChapterRecap) }
            key(anchor) {
                ChapterEditorDialog(
                    before = chat.messages[index].chapter,
                    draftAction = if (canDraft) ChapterRecapDraftAction(
                        enabled = state.connection != null,
                        request = { tavern.draftChapterRecap(chat.conversation.id, chapter) },
                        errorText = { reason -> context.getString(chapterRecapDraftError(reason)) },
                    ) else null,
                    labels = chapterLabels,
                    saving = state.working,
                    error = state.error?.takeIf { it == R.string.error_chapter_save }?.let { stringResource(it) },
                    onDismiss = { chapterMessageId = null },
                    onSave = { chapter -> tavern.saveMessageChapter(anchor, chapter) { chapterMessageId = null } },
                    onSaveAndReviewMemory = { chapter ->
                        tavern.saveMessageChapter(anchor, chapter) {
                            chapterMessageId = null
                            reviewChapterMemory(listOf(chapterLabels.memorySource(chapter)))
                        }
                    },
                    viewport = Modifier.windowInsetsPadding(WindowInsets.safeDrawing).imePadding(),
                    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
                )
            }
        }
    }
    if (bookmarksOpen) ConversationBookmarksDialog(
        chat, user, assistant, searchBookmarkActions,
        visible = !memoryOpen,
        memorySaveRevision = bookmarkMemorySaveRevision,
        close = { bookmarksOpen = false },
        select = { index, term ->
            bookmarksOpen = false
            openReadingLocation(index, term)
        },
        addToMemory = if (interactive) ({ indices ->
            memoryMessageIds = ArrayList(indices.map { chat.messages[it].id })
            memoryOpen = true
        }) else null,
    )
    if (continueCharacter || selectReplyCharacter) ChatCharacterPicker(
        title = stringResource(if (selectReplyCharacter) R.string.select_reply_character else R.string.continue_character),
        hint = stringResource(if (selectReplyCharacter) R.string.select_reply_character_hint else R.string.continue_character_hint),
        importLabel = stringResource(R.string.continue_character_file),
        closeLabel = stringResource(R.string.cancel),
        listLabels = characterListLabels().copy(empty = stringResource(R.string.continue_character_empty)),
        enabled = interactive,
        error = state.error?.takeIf {
            if (selectReplyCharacter) it == R.string.error_reply_character || it == R.string.error_reply_character_capacity ||
                it == R.string.error_saved_reply_character
            else it == R.string.error_continue_character
        }?.let { stringResource(it) },
        revision = state.characterLibraryRevision,
        load = tavern::listCharacters,
        loadPortrait = { tavern.readLibraryPortrait(it)?.let(::decodeCardPortrait) },
        sourceLabel = { librarySourceLabel(it) },
        choose = {
            if (selectReplyCharacter) {
                tavern.selectReplyCharacter(chat.conversation.id, it) { selectReplyCharacter = false }
            } else tavern.continueWithCard(chat.conversation.id, it)
        },
        importCard = {
            if (selectReplyCharacter) {
                selectReplyCharacter = false
                chooseReplyCharacter()
            } else chooseContinuationCard()
        },
        close = { continueCharacter = false; selectReplyCharacter = false },
        recentSpeakers = if (selectReplyCharacter) remember(chat.messages) {
            recentReplySpeakers(chat.messages.asReversed().asSequence().map(Message::toTurn))
        } else emptyList(),
        recentHeading = stringResource(R.string.recent_reply_characters),
        libraryHeading = stringResource(R.string.character_library),
        chooseSavedSpeaker = { cardId ->
            tavern.selectSavedReplyCharacter(chat.conversation.id, cardId) { selectReplyCharacter = false }
        },
        savedSpeakers = if (selectReplyCharacter) SavedReplyCharacterControls(
            speakers = chat.savedReplyCharacters,
            heading = stringResource(R.string.saved_reply_characters),
            removeDescription = { context.getString(R.string.saved_reply_character_remove_description, it) },
            confirmRemoval = stringResource(R.string.saved_reply_character_confirm_remove),
            removeMessage = stringResource(R.string.saved_reply_character_remove_message),
            removeLabel = stringResource(R.string.remove),
            remove = tavern::removeSavedReplyCharacter,
        ) else null,
        restoreSpeakers = if (selectReplyCharacter) historicalSpeakerControls(
            names = remember(chat.messages, chat.card, chat.savedReplyCharacters) {
                historicalSpeakerNames(
                    chat.messages.asReversed().map(Message::toTurn),
                    listOfNotNull(chat.card) + chat.savedReplyCharacters.map { it.card },
                )
            },
            save = { selections, done -> tavern.saveHistoricalSpeakers(selections.values.filterNotNull().distinctBy { it.contentId }, done) },
        ) else null,
    )

    if (showCardDetails && chat.card != null) CharacterCardInfoDialog(
        title = chat.card.name,
        card = chat.card,
        language = LocalConfiguration.current.locales[0]?.language.orEmpty(),
        labels = characterCardInfoLabels(),
        avatar = { Avatar(chat.card.name, tavern.cardFile(chat.conversation)) },
        close = { showCardDetails = false },
    )

    if (editingCharacter && chat.card != null) CharacterDialog(
        labels = characterLabels(editing = true),
        initial = chat.card.details,
        initialAlternateGreetings = chat.card.alternateGreetings,
        saving = state.working,
        error = state.error?.takeIf { it == R.string.error_character_edit }?.let { stringResource(it) },
        onDismiss = { editingCharacter = false },
        onSave = { details, alternatives -> tavern.editCharacter(details, alternatives) { editingCharacter = false } },
    )
    if (requestPreviewOpen || roundRequest != null) ChatRequestPreviewDialog(
        labels = ChatRequestPreviewLabels(
            title = if (roundRequest != null) stringResource(R.string.round_request_preview_title) else
                stringResource(R.string.request_preview),
            action = { action ->
                stringResource(when (action) {
                    ChatPreviewAction.Send -> R.string.preview_send_draft
                    ChatPreviewAction.Retry -> R.string.reply_to_last_message
                    ChatPreviewAction.Next -> R.string.generate_next_reply
                    ChatPreviewAction.Regenerate -> R.string.regenerate
                    ChatPreviewAction.Continue -> R.string.continue_reply
                })
            },
            role = { role ->
                when (role) {
                    "system" -> stringResource(R.string.preview_role_system)
                    "user" -> stringResource(R.string.preview_role_user)
                    "assistant" -> stringResource(R.string.assistant)
                    else -> role
                }
            },
            messageSearch = RequestMessageSearchLabels(
                field = stringResource(R.string.preview_search_request_text),
                clear = stringResource(R.string.clear_search),
                noMatches = stringResource(R.string.preview_no_matching_request_messages),
                showFullMessage = stringResource(R.string.preview_show_full_message),
                showExcerpt = stringResource(R.string.preview_show_excerpt),
            ),
            worldInfo = { count, expanded ->
                stringResource(if (expanded) R.string.preview_hide_world_info else R.string.preview_world_info, count)
            },
            noWorldInfo = stringResource(R.string.preview_no_world_info),
            skippedByLoreBudget = { stringResource(R.string.preview_lore_budget_skipped, it) },
            skippedLore = RequestLoreExclusionLabels(
                open = { stringResource(R.string.preview_show_skipped_lore, it) },
                title = stringResource(R.string.preview_skipped_lore),
                search = stringResource(R.string.preview_search_skipped_lore),
                clear = stringResource(R.string.clear_search),
                empty = stringResource(R.string.preview_no_skipped_lore),
                noMatches = stringResource(R.string.preview_no_matching_skipped_lore),
                back = stringResource(R.string.back),
                reason = { context.getString(it.labelResource()) },
            ),
            cardWorldInfo = stringResource(R.string.embedded_world_info),
            attachedWorldInfo = stringResource(R.string.world_info),
            editWorldInfo = stringResource(R.string.world_info),
            editEntry = stringResource(R.string.world_entry_edit),
            untitledEntry = stringResource(R.string.preview_untitled_entry),
            activation = { activation ->
                stringResource(when (activation) {
                    LoreActivation.Always -> R.string.world_entry_always
                    LoreActivation.Keyword -> R.string.preview_world_keyword
                    LoreActivation.Recursive -> R.string.preview_world_recursive
                    LoreActivation.Sticky -> R.string.preview_world_sticky
                })
            },
            historyLimit = { stringResource(R.string.preview_history_limit, it) },
            omittedHistory = { stringResource(R.string.preview_history_omitted, it) },
            excludedHistory = { stringResource(R.string.preview_history_excluded, it) },
            shortenedHistory = stringResource(R.string.preview_history_shortened),
            oversizedLatest = stringResource(R.string.preview_history_latest),
            adjustHistory = stringResource(R.string.generation_settings),
            manageContext = stringResource(R.string.manage_message_context),
            unavailable = stringResource(R.string.preview_unavailable),
            close = if (roundRequest != null) stringResource(R.string.back) else stringResource(R.string.preview_close),
            send = stringResource(R.string.send),
            roundOrder = roundRequest?.let { request ->
                val speakers = request.speakers.joinToString(" → ") { it.displayName }
                stringResource(R.string.round_request_preview_order, speakers)
            },
            roundNote = if (roundRequest != null) stringResource(R.string.round_request_preview_note) else null,
            submitLabel = when (roundRequest?.action) {
                null -> null
                ChatPreviewAction.Send -> stringResource(R.string.reply_round_send_draft)
                else -> stringResource(R.string.reply_round_start, roundRequest.speakers.size)
            },
            keepsDraft = stringResource(R.string.preview_keeps_draft),
        ),
        actions = roundRequest?.let { listOf(it.action) } ?: reviewableActions,
        viewport = draftEditorViewport,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        visible = !managingMessageContext && generationHistoryFirst == null && !worldInfoOpen,
        source = state.requestPreviewSource,
        load = { tavern.requestPreview(state, it, firstSpeaker = roundRequest?.speakers?.first()) },
        close = {
            if (roundRequest != null) roundPreviewKeys = arrayListOf() else requestPreviewOpen = false
        },
        submit = if (!interactive || state.modelRecovery != null) null else ({ action, source ->
            if (roundRequest != null) {
                if (tavern.sendReplyRound(roundRequest, reviewed = source)) {
                    roundPreviewKeys = arrayListOf()
                    replyRoundOpen = false
                }
            } else if (tavern.sendPreviewedRequest(action, source)) {
                requestPreviewOpen = false
            }
        }),
        draftEditor = RequestDraftEditor(
            labels = draftEditorLabels,
            enabled = interactive,
            save = tavern::setDraft,
            viewport = draftEditorViewport,
            properties = draftEditorProperties,
        ),
        modelPicker = {
            ChatModelPicker(
                profiles = state.profiles,
                modelOverride = state.modelOverride,
                labels = chatModelLabels(),
                searchLabels = savedModelSearchLabels(),
                enabled = interactive && state.modelRecovery == null,
                connectionName = { connectionName(it) },
                select = tavern::selectChatModel,
                preview = ChatModelPreviewLabels(
                    heading = stringResource(R.string.request_preview_model),
                    unconfigured = stringResource(R.string.request_preview_no_model),
                    error = state.error?.takeIf { it == R.string.error_chat_model_save }?.let { stringResource(it) },
                ),
            )
        },
        adjustHistory = { generationHistoryFirst = true },
        manageContext = if (turns.isEmpty()) null else ({ managingMessageContext = true }),
        openWorldInfo = if (interactive) ({ openWorldInfo(it) }) else null,
        openLoreEntry = if (interactive) ({ openWorldInfo(entry = it) }) else null,
        imagePreview = { image ->
            ChatImagePreview(image, stringResource(R.string.chat_image), ::decodeChatThumbnail, edge = 88.dp,
                openLabel = openImageLabel, onOpen = { viewedImage = image })
        },
    )
    viewedImage?.let { image ->
        ChatImageViewer(
            image, ::decodeChatImage,
            ChatImageViewerLabels(
                title = stringResource(R.string.chat_image_viewer),
                image = stringResource(R.string.chat_image),
                close = stringResource(R.string.preview_close),
                zoomIn = stringResource(R.string.chat_image_zoom_in),
                zoomOut = stringResource(R.string.chat_image_zoom_out),
                fit = stringResource(R.string.chat_image_fit),
                loading = stringResource(R.string.chat_image_loading),
                unreadable = stringResource(R.string.chat_image_unreadable),
                save = stringResource(R.string.save_chat_image),
                saving = stringResource(R.string.saving_chat_image),
            ),
            close = { viewedImage = null },
            save = { saveImage(image) },
            saving = state.imageSaving,
            saveFeedback = state.notice
                ?.takeIf { it == R.string.chat_image_saved || it == R.string.error_chat_image_export }
                ?.let { stringResource(it) },
        )
    }
    if (generationHistoryFirst != null) GenerationSettingsDialog(
        initial = chat.conversation.generationSettings(),
        labels = generationSettingsLabels(
            forNewChats = false,
            connection = state.connection,
        ),
        presets = generationPresetControls(tavern),
        saving = state.working,
        error = state.error?.takeIf { it == R.string.error_generation_save }?.let { stringResource(it) },
        showHistoryFirst = generationHistoryFirst == true,
        onDismiss = { generationHistoryFirst = null },
        onSave = { settings -> tavern.changeGenerationSettings(settings) { generationHistoryFirst = null } },
        onSaveAndRetry = if (!requestPreviewOpen && state.generationReplyRecovery?.action?.previewAction in previewActions) ({ settings ->
            tavern.changeGenerationSettings(settings, retryFailedReply = true) { generationHistoryFirst = null }
        }) else null,
    )
    if (tokenUsageOpen) {
        val usage = remember(chat.conversation.tokenUsageJson) { ChatTokenUsage.decode(chat.conversation.tokenUsageJson) }
        val coverage = stringResource(R.string.token_usage_coverage)
        ChatTokenUsageDialog(
            usage = usage,
            labels = ChatTokenUsageLabels(
                title = stringResource(R.string.token_usage),
                empty = stringResource(R.string.token_usage_empty),
                latest = stringResource(R.string.token_usage_latest),
                unreported = stringResource(R.string.token_usage_unreported),
                totals = stringResource(R.string.token_usage_totals),
                coverage = { reported, completed -> coverage.format(reported, completed) },
                input = stringResource(R.string.token_usage_input),
                output = stringResource(R.string.token_usage_output),
                total = stringResource(R.string.token_usage_total),
                close = stringResource(R.string.token_usage_close),
            ),
            onDismiss = { tokenUsageOpen = false },
        )
    }
    if (promptOverridesOpen) ChatPromptOverridesDialog(
        initial = chat.promptOverrides,
        labels = ChatPromptOverridesLabels(
            title = stringResource(R.string.prompt_overrides),
            hint = stringResource(R.string.prompt_overrides_hint),
            scenario = stringResource(R.string.prompt_overrides_scenario),
            examples = stringResource(R.string.prompt_overrides_examples),
            systemPrompt = stringResource(R.string.prompt_overrides_system),
            lengthWarning = stringResource(R.string.reply_instructions_limit, ChatPromptOverrides.MAX_FIELD_CHARS),
            save = stringResource(R.string.save_chat_title),
            cancel = stringResource(R.string.cancel),
        ),
        saving = state.working,
        error = state.error?.takeIf { it == R.string.error_prompt_overrides_save }?.let { stringResource(it) },
        onDismiss = { promptOverridesOpen = false },
        onSave = { overrides -> tavern.changePromptOverrides(overrides) { promptOverridesOpen = false } },
    )
    if (exportingChatbox) ChatboxExportDialog(
        chatboxExportLabels(), count = 1, close = { exportingChatbox = false }, sheet = mobileChatSheet,
    ) { options ->
        exportingChatbox = false
        exportLibrary(LibraryExportRequest(chatIds = listOf(chat.conversation.id), chatbox = options))
    }
    if (authorNoteOpen) AuthorNoteDialog(
        initial = chat.authorNote,
        labels = authorNoteLabels(),
        saving = state.working,
        error = state.error?.takeIf { it == R.string.error_author_note_save }?.let { stringResource(it) },
        onDismiss = { authorNoteOpen = false },
        onSave = { note -> tavern.changeAuthorNote(note) { authorNoteOpen = false } },
    )
    if (replyInstructionsOpen) EditMessageDialog(
        before = chat.conversation.replyInstructions,
        maxLength = MAX_REPLY_INSTRUCTIONS_LENGTH,
        trimText = true,
        labels = EditMessageLabels(
            title = stringResource(R.string.reply_instructions),
            hint = stringResource(R.string.reply_instructions_hint),
            field = stringResource(R.string.reply_instructions_field),
            lengthWarning = stringResource(R.string.reply_instructions_limit, MAX_REPLY_INSTRUCTIONS_LENGTH),
            confirm = stringResource(R.string.save_chat_title),
            cancel = stringResource(R.string.cancel),
        ),
        onDismiss = { replyInstructionsOpen = false },
        onSave = { text -> tavern.changeReplyInstructions(text) { replyInstructionsOpen = false } },
        allowEmpty = true,
        saving = state.working,
        error = state.error?.takeIf { it == R.string.error_reply_instructions_save }?.let { stringResource(it) },
        scrollable = true,
    )
    val memoryMessages = remember(chat.messages, memoryMessageIds) {
        if (memoryMessageIds.isEmpty()) emptyList() else {
            val ids = memoryMessageIds.toSet()
            chat.messages.filter { it.id in ids }
        }
    }
    val notesOnly = memoryMessageIds.isNotEmpty() || chapterMemoryDraft != null
    val closeMemory = {
        memoryOpen = false
        memoryMessageIds = arrayListOf()
        chapterMemoryDraft = null
    }
    if (memoryOpen) EditMessageDialog(
        before = chat.conversation.memory,
        initialText = chapterMemoryDraft ?: remember(chat.conversation.memory, memoryMessages, user, assistant) {
            if (memoryMessages.isEmpty()) chat.conversation.memory else memoryDraftWithMessages(
                chat.conversation.memory,
                memoryMessages.map { message ->
                    val speaker = message.speakerName ?: if (message.role == "user") user else assistant
                    speaker to message.content
                },
            )
        },
        maxLength = MAX_CONVERSATION_MEMORY_LENGTH,
        maxInputLength = if (notesOnly) MAX_MEMORY_SOURCE_LENGTH else MAX_CONVERSATION_MEMORY_LENGTH,
        inputLengthWarning = if (notesOnly) stringResource(R.string.memory_source_limit, MAX_MEMORY_SOURCE_LENGTH)
            else stringResource(R.string.memory_limit, MAX_CONVERSATION_MEMORY_LENGTH),
        trimText = true,
        labels = EditMessageLabels(
            title = stringResource(R.string.conversation_memory),
            hint = stringResource(when {
                chapterMemoryDraft != null -> R.string.chapter_memory_hint
                notesOnly -> R.string.memory_add_message_hint
                else -> R.string.memory_hint
            }),
            field = stringResource(R.string.memory_notes),
            lengthWarning = stringResource(R.string.memory_limit, MAX_CONVERSATION_MEMORY_LENGTH),
            confirm = stringResource(R.string.save_chat_title),
            cancel = stringResource(R.string.cancel),
        ),
        onDismiss = closeMemory,
        onSave = { text ->
            tavern.changeMemory(text) {
                if (bookmarksOpen) bookmarkMemorySaveRevision++
                if (chaptersOpen && chapterMemoryDraft != null) chapterMemorySaveRevision++
                closeMemory()
            }
        },
        allowEmpty = true,
        saving = state.working,
        error = if (state.error == R.string.error_memory_save) stringResource(R.string.error_memory_save) else null,
        scrollable = true,
        suggestion = if (!hasModelHistory && !notesOnly) null else EditMessageSuggestion(
            action = stringResource(if (notesOnly) R.string.memory_condense else R.string.memory_draft),
            stop = stringResource(R.string.memory_draft_stop),
            pending = stringResource(R.string.memory_draft_pending),
            ready = stringResource(R.string.memory_draft_ready),
            hint = stringResource(when {
                state.connection == null -> R.string.memory_draft_connection
                notesOnly -> R.string.memory_condense_hint
                else -> R.string.memory_draft_hint
            }),
            enabled = state.connection != null,
            requiresText = notesOnly,
            undo = stringResource(R.string.memory_draft_undo),
            request = { notes -> tavern.draftMemory(chat.conversation.id, notes, notesOnly = notesOnly) },
            errorText = { reason ->
                context.getString(
                    when (reason) {
                        "memory_connection" -> R.string.memory_draft_connection
                        "memory_size" -> R.string.memory_draft_size
                        "memory_timeout" -> R.string.memory_draft_timeout
                        "auth" -> R.string.error_auth
                        "quota" -> R.string.error_quota
                        "rate" -> R.string.error_rate
                        "network" -> R.string.error_network
                        "endpoint" -> R.string.error_endpoint
                        "model_unavailable" -> R.string.error_model_unavailable
                        "request_size" -> R.string.error_request_size
                        "context_length" -> R.string.error_context_length
                        else -> R.string.memory_draft_error
                    },
                )
            },
        ),
    )
    if (worldInfoOpen) ConversationWorldBook(
        chat, state, tavern, worldInfoAttachment, worldInfoEntryId, worldInfoEmbeddedIndex, worldTrialLine,
        changeLine = { worldTrialLine = it },
        selectWorldInfo = { merge -> worldInfoOpen = false; selectWorldInfo(merge) },
        exportWorldInfo = { name -> worldInfoOpen = false; exportWorldInfo(name) },
        remove = { worldInfoOpen = false; tavern.removeWorldInfo() },
        close = {
            worldInfoOpen = false
            if (worldFromSettings) settingsOpen.value = true
        },
    )
    if (savingTemplate) SaveOpeningTemplateDialog(
        labels = SaveOpeningTemplateLabels(
            title = stringResource(R.string.save_opening_template),
            name = stringResource(R.string.opening_template_name),
            hint = stringResource(R.string.opening_template_hint),
            save = stringResource(R.string.reading_save),
            cancel = stringResource(R.string.cancel),
            back = stringResource(R.string.back),
            chooseExisting = stringResource(R.string.opening_template_choose_existing),
            search = stringResource(R.string.opening_template_search),
            clearSearch = stringResource(R.string.clear_search),
            empty = stringResource(R.string.opening_template_update_empty),
            noMatches = stringResource(R.string.opening_template_no_matches),
            loadError = stringResource(R.string.error_opening_templates),
            confirm = stringResource(R.string.opening_template_update_confirm),
            replace = stringResource(R.string.opening_template_update_apply),
            replaceMessage = stringResource(R.string.opening_template_update_message),
        ),
        hasTemplates = state.hasSavedOpeningTemplates,
        busy = state.working,
        error = if (state.error == R.string.error_save_opening_template) stringResource(R.string.error_save_opening_template) else null,
        load = tavern::listOpeningTemplates,
        save = { name, close -> tavern.saveOpeningTemplate(name, close) },
        update = { id, close -> tavern.updateOpeningTemplate(id, close) },
        close = { savingTemplate = false },
    )
    if (renaming) RenameChatDialog(
        title = chat.conversation.title,
        dismiss = { renaming = false },
        save = { renaming = false; tavern.renameConversation(it) },
    )
    if (editingRole) {
        UserRoleDialog(
            currentRole = UserRole(chat.conversation.userName, chat.conversation.userPersona),
            labels = userRoleLabels(),
            savedRoles = state.savedUserRoles,
            saving = state.working,
            error = state.error?.takeIf { it == R.string.error_roleplay_save || it == R.string.error_saved_roles }?.let { stringResource(it) },
            onDismiss = { editingRole = false },
            onSaveRole = { tavern.saveUserRole(it) },
            onRemoveRole = { tavern.removeUserRole(it) },
            onSave = { role -> tavern.changeUserRole(role.name, role.description) { editingRole = false } },
        )
    }
    fun moveAfterDeletion(ids: Set<Long>) {
        if (speech.state.value.message?.let(ids::contains) == true) speech.stop()
        if (highlightedMessageId?.let(ids::contains) == true) {
            highlightedMessageId = null
            searchReveal = null
        }
        if (readingBeforeLookup != null) {
            readingBeforeLookup = tavern.ui.value.active?.readingPosition?.encode()
        }
        val indices = chat.messages.indices.filterTo(mutableSetOf()) { chat.messages[it].id in ids }
        messageList.keepReadingAfterDeletingMessages(chat.messages.size, indices)
    }
    if (deletingMessages || managingMessageContext) MessageSelectionDialog(
        messages = remember(chat.messages, user, assistant) {
            chat.messages.map { message ->
                SelectableMessage(
                    message.id,
                    message.speakerName ?: if (message.role == "user") user else assistant,
                    message.content,
                    hasImage = message.image != null,
                    excludedFromContext = message.excludedFromContext,
                )
            }
        },
        labels = MessageSelectionLabels(
            search = stringResource(R.string.search_messages),
            clearSearch = stringResource(R.string.clear_search),
            noMatches = stringResource(R.string.no_matching_messages),
            selectResults = stringResource(R.string.select_all_results),
            clearSelection = stringResource(R.string.clear_selection),
            image = stringResource(R.string.chat_image),
            back = stringResource(R.string.back),
            close = stringResource(R.string.preview_close),
        ),
        action = if (managingMessageContext) MessageSelectionAction.Context(
            title = stringResource(R.string.manage_message_context),
            hint = stringResource(R.string.message_context_hint),
            onlyExcluded = stringResource(R.string.only_excluded_messages),
            excluded = stringResource(R.string.excluded_from_model_context),
            excludeSelected = { count -> stringResource(R.string.exclude_selected_from_context, count) },
            includeSelected = { count -> stringResource(R.string.include_selected_in_context, count) },
            update = { ids, excluded, done -> tavern.setMessagesExcluded(chat.conversation.id, ids, excluded, done) },
        ) else MessageSelectionAction.Delete(
            title = stringResource(R.string.delete_selected_messages),
            review = { count -> stringResource(R.string.review_message_deletion, count) },
            confirm = stringResource(R.string.confirm_delete_selected_messages),
            consequence = { count -> stringResource(R.string.delete_selected_messages_explanation, count) },
            deleteLabel = stringResource(R.string.delete_chat),
            delete = { ids ->
                tavern.deleteMessages(ids) {
                    deletingMessages = false
                    moveAfterDeletion(ids)
                }
            },
        ),
        busy = !interactive,
        error = state.error?.takeIf {
            if (managingMessageContext) it == R.string.error_message_context
            else it == R.string.error_delete_message || it == R.string.error_delete_selected_messages
        }?.let { stringResource(it) },
        close = { deletingMessages = false; managingMessageContext = false },
    )
    deletingMessageId?.let { id -> chat.messages.firstOrNull { it.id == id } }?.let { message ->
        ConfirmRemovalDialog(
            itemName = cleanConversationTitle(message.content).ifBlank { if (message.role == "user") user else assistant },
            heading = stringResource(R.string.confirm_delete_message),
            message = stringResource(R.string.delete_message_explanation),
            removeLabel = stringResource(R.string.delete_message),
            dismissLabel = stringResource(R.string.cancel),
            onDismiss = { deletingMessageId = null },
            onRemove = {
                deletingMessageId = null
                tavern.deleteMessage(message.id) { moveAfterDeletion(setOf(message.id)) }
            },
        )
    }
    if (confirmingDeletion && chat.conversation.isArchived) ConfirmRemovalDialog(
        itemName = title,
        heading = stringResource(R.string.confirm_delete_chat),
        message = stringResource(R.string.delete_chat_message),
        removeLabel = stringResource(R.string.delete_chat),
        dismissLabel = stringResource(R.string.cancel),
        onDismiss = { confirmingDeletion = false },
        onRemove = { confirmingDeletion = false; tavern.deleteArchivedChat(chat.conversation.id) },
    )
    branchingMessageId?.let { id ->
        ConversationReplyVersions(chat, state, tavern, id, managingReplyVersions) { branchingMessageId = null }
    }
    chat.messages.firstOrNull { it.id == editingId }?.let { message ->
        val own = message.role == "user"
        val latest = message.id == chat.messages.lastOrNull()?.id
        val close = { editingId = null }
        val limit = if (own) MAX_CHAT_DRAFT_LENGTH else ChatBackups.MAX_TURN_CHARS
        val imageEdit = if (own) rememberMessageImageEdit(message.images) { source ->
            tavern.loadChatImage(Uri.parse(source))
        } else null
        var imageToReplace by rememberSaveable(message.id) { mutableStateOf<Int?>(null) }
        val editImagePicker = if (imageEdit != null) rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let { imageEdit.select(it.toString(), imageToReplace) }
        } else null
        val images = imageEdit?.images
        EditMessageDialog(
            before = message.content,
            maxLength = limit,
            trimText = own,
            labels = EditMessageLabels(
                title = stringResource(if (own) R.string.edit_message else R.string.edit_reply),
                hint = stringResource(when {
                    own && latest -> R.string.edit_latest_message_hint
                    own -> R.string.edit_older_message_hint
                    latest -> R.string.edit_latest_reply_hint
                    else -> R.string.edit_older_reply_hint
                }),
                field = stringResource(if (own) R.string.message_label else R.string.reply_label),
                lengthWarning = stringResource(if (own) R.string.message_too_long else R.string.edited_reply_too_long, limit),
                confirm = stringResource(when {
                    own && latest -> R.string.save_chat_title
                    latest -> R.string.save_reply_version
                    else -> R.string.save_edited_branch
                }),
                cancel = stringResource(R.string.cancel),
            ),
            onDismiss = close,
            onSave = { text ->
                if (own) tavern.editMessage(message.id, text, images = images, onSaved = close)
                else tavern.editReply(message.id, text, onSaved = close)
            },
            saving = !interactive || state.committingMessage,
            error = state.error?.takeIf { it == R.string.error_edit_message || it == R.string.error_branch_chat }
                ?.let { stringResource(it) },
            alternateAction = if (own) MessageTextAction(stringResource(R.string.send_in_new_chat)) { text ->
                tavern.editMessage(message.id, text, sendInNewChat = true, images = images, onSaved = close)
            } else null,
            secondarySave = if (!latest) MessageTextAction(stringResource(R.string.save_edited_in_chat)) { text ->
                if (own) tavern.editMessage(message.id, text, saveInThisChat = true, images = images, onSaved = close)
                else tavern.editReply(message.id, text, saveInThisChat = true, onSaved = close)
            } else null,
            attachment = imageEdit?.attachment(
                MessageImageEditLabels(
                    add = stringResource(R.string.add_chat_image),
                    replace = { index -> stringResource(R.string.replace_chat_image_position, index + 1) },
                    remove = { index -> stringResource(R.string.remove_chat_image_position, index + 1) },
                    image = { index -> stringResource(R.string.chat_image_position, index + 1) },
                    invalidFile = stringResource(R.string.error_chat_image),
                    emptyMessage = stringResource(R.string.edited_message_needs_content),
                ),
                ::decodeChatThumbnail,
            ) { index ->
                focus.clearFocus()
                imageToReplace = index
                editImagePicker?.launch(arrayOf("image/jpeg", "image/png"))
            },
        )
    }
}

@Composable
private fun ConversationWorldBook(
    chat: ActiveChat,
    state: TavernState,
    tavern: TavernViewModel,
    worldInfoAttachment: String?,
    worldInfoEntryId: String?,
    worldInfoEmbeddedIndex: Int?,
    worldTrialLine: String,
    changeLine: (String) -> Unit,
    selectWorldInfo: (Boolean) -> Unit,
    exportWorldInfo: (String?) -> Unit,
    remove: () -> Unit,
    close: () -> Unit,
) {
    WorldInfoDialog(
        initialAttachment = worldInfoAttachment,
        initialEntry = worldInfoEntryId?.let { LoreTrialEditTarget.Book(worldInfoAttachment, it) }
            ?: worldInfoEmbeddedIndex?.let { LoreTrialEditTarget.Embedded(it) },
        trial = worldBookTrialControls(
            line = worldTrialLine,
            changeLine = changeLine,
            run = { line, edit -> tavern.worldBookTrial(state, line, edit) },
        ).copy(chatDraft = if (state.hasDraft) {
            if (state.needsSpeakerChoice(ChatPreviewAction.Send)) WorldBookDraftTrial(
                run = null, unavailableReason = stringResource(R.string.ambiguous_speaker_mention),
            ) else WorldBookDraftTrial(run = { edit -> tavern.worldBookTrial(state, null, edit) })
        } else null),
        primaryWorld = chat.worldInfo,
        labels = worldInfoLabels(),
        saving = state.working,
        error = state.error?.takeIf { it == R.string.error_world_info_save }?.let { stringResource(it) },
        selectFile = selectWorldInfo,
        exportFile = exportWorldInfo,
        saveEntry = tavern::saveWorldInfoEntry,
        saveSettings = tavern::saveWorldInfoSettings,
        setEntriesEnabled = tavern::setWorldInfoEntriesEnabled,
        removeEntry = tavern::removeWorldInfoEntry,
        loadSources = { tavern.worldInfoSources(chat.conversation.id) },
        copyWorldInfo = tavern::copyWorldInfo,
        copyError = state.error?.takeIf { it == R.string.error_world_info_copy || it == R.string.error_world_info_merge }
            ?.let { stringResource(it) },
        savedBooks = SavedWorldBookControls(
            load = tavern::loadSavedWorldBooks,
            edit = tavern::editSavedWorldBook,
            trial = { line, change, run -> worldBookTrialControls(line, change, run) },
            save = tavern::saveWorldBook,
            remove = { book, done -> tavern.removeWorldBook(book, done) },
            setDefault = { book, done -> tavern.setDefaultWorldBook(book, done) },
            apply = tavern::applyWorldBook,
            attach = tavern::attachWorldBook,
            attachMultiple = tavern::attachWorldBooks,
            error = state.error?.takeIf { it == R.string.error_saved_world_books || it == R.string.error_world_info_merge }
                ?.let { stringResource(it) },
        ),
        attachedBooks = chat.additionalWorldBooks,
        detachBook = tavern::detachWorldBook,
        remove = remove,
        close = close,
        embedded = chat.card?.let { card ->
            EmbeddedWorldInfoControls(
                card = card,
                error = state.error?.takeIf { it == R.string.error_embedded_world_info_save }?.let { stringResource(it) },
                edit = tavern::editEmbeddedLore,
            )
        },
    )
}

@Composable
private fun ConversationReplyVersions(
    chat: ActiveChat,
    state: TavernState,
    tavern: TavernViewModel,
    branchingMessageId: Long,
    managingReplyVersions: Boolean,
    close: () -> Unit,
) {
    chat.messages.firstOrNull { it.id == branchingMessageId }?.let { message ->
        val replies = chat.replyVariants[message.id].orEmpty()
        if (replies.size > 1 && replies.any { it.content == message.content }) {
            val context = LocalContext.current
            val earlier = chat.lastAssistantMessage?.id != message.id
            val action = when {
                !managingReplyVersions -> R.string.create_reply_branch
                earlier -> R.string.use_earlier_reply_version
                else -> R.string.use_reply_version
            }
            var details by rememberSaveable(message.id) { mutableStateOf<Boolean?>(null) }
            val error = state.error?.takeIf {
                it == R.string.error_branch_chat || it == R.string.error_delete_reply_version || it == R.string.error_storage
            }?.let { stringResource(it) }
            val choose: (String) -> Unit = {
                if (managingReplyVersions) tavern.chooseReplyVersion(message.id, it, allowEarlier = earlier, onSaved = close)
                else tavern.branchFromMessage(message.id, it)
            }
            if (managingReplyVersions && details == null) {
                MobileReplyVersions(replies, message.content, state.working, error, close, choose) { details = it }
            } else ReplyVersionsDialog(
                replies = replies,
                current = message.content,
                labels = ReplyVersionsLabels(
                    title = stringResource(if (managingReplyVersions) R.string.reply_versions else R.string.choose_branch_reply),
                    current = stringResource(R.string.current_reply_version),
                    previous = stringResource(R.string.previous_reply_short),
                    next = stringResource(R.string.next_reply_short),
                    position = { selected, count -> context.getString(R.string.reply_position, selected, count) },
                    chooseVersion = stringResource(R.string.choose_reply_version),
                    compare = stringResource(R.string.compare_current_reply),
                    fullReply = stringResource(R.string.show_full_reply_version),
                    firstDifference = stringResource(R.string.first_reply_difference),
                    previewed = stringResource(R.string.previewed_reply_version),
                    missingText = stringResource(R.string.story_compare_missing_text),
                    action = stringResource(action),
                    close = stringResource(if (managingReplyVersions) R.string.preview_close else R.string.cancel),
                ),
                busy = state.working,
                error = error,
                allowCurrent = !managingReplyVersions,
                initialComparison = details == true,
                close = { if (managingReplyVersions) details = null else close() },
                choose = choose,
                branchAction = if (managingReplyVersions) MessageTextAction(stringResource(R.string.create_reply_branch)) {
                    tavern.branchFromMessage(message.id, it)
                } else null,
                deleteLabels = if (managingReplyVersions) ReplyVersionDeleteLabels(
                    action = stringResource(R.string.delete_reply_version),
                    confirm = stringResource(R.string.confirm_delete_reply_version),
                    message = stringResource(R.string.delete_reply_version_explanation),
                    cancel = stringResource(R.string.cancel),
                ) else null,
                delete = if (managingReplyVersions) ({ content ->
                    tavern.deleteReplyVersion(message.id, content) { if (replies.size == 2) close() }
                }) else null,
            )
        }
    }
}

@Composable
private fun ConversationQuickPhrases(
    state: TavernState,
    tavern: TavernViewModel,
    draft: TextFieldValue,
    close: () -> Unit,
    insert: (TextFieldValue) -> Unit,
) {
    val context = LocalContext.current
    QuickPhrasesDialog(
        phrases = state.savedQuickPhrases,
        draft = draft,
        labels = QuickPhraseLabels(
            title = stringResource(R.string.quick_phrases),
            create = stringResource(R.string.new_quick_phrase),
            saveDraft = stringResource(R.string.save_draft_as_phrase),
            edit = stringResource(R.string.edit_quick_phrase),
            editTitle = stringResource(R.string.edit_quick_phrase_title),
            editNamed = { context.getString(R.string.edit_named_quick_phrase, it) },
            empty = stringResource(R.string.quick_phrases_empty),
            appendHint = stringResource(R.string.quick_phrases_append_hint),
            insertHint = stringResource(R.string.quick_phrases_insert_hint),
            appendAtEnd = stringResource(R.string.quick_phrases_append_at_end),
            search = stringResource(R.string.search_quick_phrases),
            clear = stringResource(R.string.clear_search),
            noMatches = stringResource(R.string.no_matching_quick_phrases),
            name = stringResource(R.string.quick_phrase_name),
            text = stringResource(R.string.quick_phrase_text),
            duplicate = stringResource(R.string.duplicate_quick_phrase),
            tooLong = stringResource(R.string.message_too_long, MAX_CHAT_DRAFT_LENGTH),
            draftFull = stringResource(R.string.quick_phrase_draft_full),
            save = stringResource(R.string.save_chat_title),
            remove = stringResource(R.string.remove),
            confirmRemove = stringResource(R.string.remove_quick_phrase),
            removeMessage = stringResource(R.string.remove_quick_phrase_message),
            close = stringResource(R.string.preview_close),
            cancel = stringResource(R.string.cancel),
        ),
        working = state.working,
        error = state.error?.takeIf { it == R.string.error_quick_phrases }?.let { stringResource(it) },
        close = close,
        insert = insert,
        save = { phrase, previous, done -> tavern.saveQuickPhrase(phrase, previous, done) },
        remove = { phrase, done -> tavern.removeQuickPhrase(phrase, done) },
    )
}

@Composable
private fun chatModelLabels() = ChatModelLabels(
    settings = stringResource(R.string.model_settings),
    shortSettings = stringResource(R.string.chat_model_short),
    onlyThisChat = stringResource(R.string.model_only_this_chat),
    setDefault = stringResource(R.string.model_set_default),
    defaultScope = stringResource(R.string.model_default_scope),
    settingsForChat = stringResource(R.string.chat_connection_settings),
    followDefault = stringResource(R.string.follow_default_model),
    current = stringResource(R.string.active_connection),
    unavailable = stringResource(R.string.chat_model_unavailable),
)

@Composable
private fun savedModelSearchLabels() = SavedModelSearchLabels(
    title = stringResource(R.string.saved_connections),
    field = stringResource(R.string.search_saved_models),
    clear = stringResource(R.string.clear_search),
    noMatches = stringResource(R.string.no_matching_saved_models),
    close = stringResource(R.string.close_models),
)

@Composable
private fun connectionName(profile: ModelConnection): String {
    val address = profile.address.toString()
    val preset = ModelPreset.forAddress(address)
    return if (preset.hasEditableAddress) address else stringResource(preset.label())
}

@Composable
private fun ConversationBookmarksDialog(
    chat: ActiveChat,
    user: String,
    assistant: String,
    bookmarkActions: MessageBookmarkActions,
    visible: Boolean,
    memorySaveRevision: Int,
    close: () -> Unit,
    select: (Int, String?) -> Unit,
    addToMemory: ((List<Int>) -> Unit)?,
) {
    BookmarkedMessagesDialog(
        bookmarkActions = bookmarkActions,
        visible = visible,
        memorySaveRevision = memorySaveRevision,
        existingMemory = chat.conversation.memory,
        title = stringResource(R.string.bookmarked_messages),
        empty = stringResource(R.string.no_bookmarked_messages),
        closeLabel = stringResource(R.string.close_models),
        bookmarks = remember(chat.messages, user, assistant) {
            chat.messages.indices.reversed().mapNotNull { index ->
                val message = chat.messages[index]
                if (!message.bookmarked) return@mapNotNull null
                val name = message.speakerName ?: if (message.role == "user") user else assistant
                BookmarkedMessage(index, name, message.content, message.image)
            }
        },
        searchLabels = BookmarkSearchLabels(
            field = stringResource(R.string.search_bookmarks),
            clear = stringResource(R.string.clear_search),
            noMatches = stringResource(R.string.no_matching_bookmarks),
        ),
        imageLabel = stringResource(R.string.chat_image),
        decodeImage = ::decodeChatThumbnail,
        close = close,
        select = select,
        memoryLabels = BookmarkMemoryLabels(
            title = stringResource(R.string.bookmarks_memory_title),
            add = stringResource(R.string.add_message_to_memory),
            review = { count -> stringResource(R.string.bookmarks_memory_review, count) },
            back = stringResource(R.string.back),
            selectResults = stringResource(R.string.select_all_results),
            clearSelection = stringResource(R.string.clear_selection),
            selectedOutsideResults = { count -> stringResource(R.string.bookmark_memory_selected_outside_results, count) },
            previewLimit = stringResource(R.string.bookmark_memory_preview_limit, MAX_MEMORY_SOURCE_LENGTH),
        ),
        addToMemory = addToMemory,
    )
}

@Composable
private fun chapterLabels(): ChapterLabels {
    val resources = LocalContext.current.resources
    return ChapterLabels(
        chapters = stringResource(R.string.chapters),
        currentChapter = { chapter ->
            val label = if (chapter.hasNotes) R.string.current_chapter_recap else R.string.current_chapter_title
            resources.getString(label, chapter.title)
        },
        add = stringResource(R.string.add_chapter),
        edit = stringResource(R.string.edit_chapter),
        title = stringResource(R.string.chapter_title),
        writeRecap = stringResource(R.string.write_chapter_recap),
        draftRecap = stringResource(R.string.draft_chapter_recap),
        draftRecapHint = stringResource(R.string.chapter_recap_draft_hint),
        draftRecapConnection = stringResource(R.string.chapter_recap_draft_connection),
        draftRecapStop = stringResource(R.string.memory_draft_stop),
        draftRecapPending = stringResource(R.string.chapter_recap_draft_pending),
        draftRecapReady = stringResource(R.string.chapter_recap_draft_ready),
        draftRecapUndo = stringResource(R.string.chapter_recap_draft_undo),
        events = stringResource(R.string.chapter_events),
        relationships = stringResource(R.string.chapter_relationships),
        openThreads = stringResource(R.string.chapter_open_threads),
        empty = stringResource(R.string.chapter_empty),
        search = stringResource(R.string.chapter_search),
        clearSearch = stringResource(R.string.clear_search),
        noMatches = stringResource(R.string.chapter_no_matches),
        showRecap = stringResource(R.string.chapter_show_recap),
        hideRecap = stringResource(R.string.chapter_hide_recap),
        showActions = stringResource(R.string.chapter_show_actions),
        hideActions = stringResource(R.string.chapter_hide_actions),
        branchFromEnd = stringResource(R.string.chapter_branch_from_end),
        addToMemory = stringResource(R.string.chapter_add_to_memory),
        selectRecaps = stringResource(R.string.chapter_select_recaps),
        reviewMemory = { count -> resources.getString(R.string.chapter_review_memory, count) },
        selectedOutsideResults = { count -> resources.getString(R.string.chapter_recaps_outside_results, count) },
        memoryPreviewLimit = stringResource(R.string.chapter_memory_preview_limit, MAX_MEMORY_SOURCE_LENGTH),
        back = stringResource(R.string.back),
        saveAndReviewMemory = stringResource(R.string.chapter_save_and_review_memory),
        remove = stringResource(R.string.remove_chapter),
        confirmRemove = stringResource(R.string.confirm_remove_chapter),
        save = stringResource(R.string.save_chat_title),
        close = stringResource(R.string.close_models),
        cancel = stringResource(R.string.cancel),
    )
}

private fun chapterRecapDraftError(reason: String?): Int = when (reason) {
    "chapter_recap_connection" -> R.string.chapter_recap_draft_connection
    "chapter_recap_empty" -> R.string.chapter_recap_draft_empty
    "chapter_recap_format" -> R.string.chapter_recap_draft_format
    "chapter_recap_size", "output_limit" -> R.string.chapter_recap_draft_size
    "chapter_recap_timeout" -> R.string.memory_draft_timeout
    "auth" -> R.string.error_auth
    "quota" -> R.string.error_quota
    "rate" -> R.string.error_rate
    "network" -> R.string.error_network
    "endpoint" -> R.string.error_endpoint
    "model_unavailable" -> R.string.error_model_unavailable
    "request_size", "context_length" -> R.string.chapter_recap_draft_context
    else -> R.string.chapter_recap_draft_error
}

private fun chatOptionLabel(option: ChatOption, conversation: Conversation): Int = when (option) {
    ChatOption.BookmarkedMessages -> R.string.bookmarked_messages
    ChatOption.Chapters -> R.string.chapters
    ChatOption.DeleteMessages -> R.string.delete_selected_messages
    ChatOption.MessageContext -> R.string.manage_message_context
    ChatOption.SelectReplyCharacter -> R.string.select_reply_character
    ChatOption.ManageSpeakers -> R.string.manage_speakers
    ChatOption.ContinueCharacter -> R.string.continue_character
    ChatOption.NewCharacterChat -> R.string.new_character_chat
    ChatOption.CardDetails -> R.string.card_details
    ChatOption.EditCharacter -> R.string.edit_character
    ChatOption.Rename -> R.string.rename_chat
    ChatOption.TogglePin -> if (conversation.isPinned) R.string.unpin_chat else R.string.pin_chat
    ChatOption.SaveCharacter -> R.string.save_character
    ChatOption.MyRole -> R.string.my_role
    ChatOption.Memory -> R.string.conversation_memory
    ChatOption.ReplyInstructions -> R.string.reply_instructions
    ChatOption.StoryBranches -> R.string.story_branches
    ChatOption.AuthorNote -> R.string.author_note
    ChatOption.PromptOverrides -> R.string.prompt_overrides
    ChatOption.Generation -> R.string.generation_settings
    ChatOption.TokenUsage -> R.string.token_usage
    ChatOption.StartFresh -> R.string.start_fresh_with_settings
    ChatOption.SaveOpeningTemplate -> R.string.save_opening_template
    ChatOption.RequestPreview -> R.string.request_preview
    ChatOption.WorldInfo -> R.string.world_info
    ChatOption.ExportBackup -> R.string.export_backup
    ChatOption.ExportChatbox -> R.string.chatbox_export_title
    ChatOption.ExportSillyTavern -> R.string.export_sillytavern_history
    ChatOption.ExportSillyTavernGroup -> R.string.export_sillytavern_group_history
    ChatOption.ExportMarkdown -> R.string.export_markdown
    ChatOption.ExportHtml -> R.string.export_chat_html
    ChatOption.ExportCard -> R.string.export_card
    ChatOption.ImportSillyTavern -> R.string.import_sillytavern_history
    ChatOption.ToggleArchive -> if (conversation.isArchived) R.string.unarchive_chat else R.string.archive_chat
    ChatOption.Delete -> R.string.delete_chat
}

@Composable
private fun authorNoteLabels(): AuthorNoteLabels {
    val context = LocalContext.current
    return AuthorNoteLabels(
        title = stringResource(R.string.author_note),
        hint = stringResource(R.string.author_note_hint),
        content = stringResource(R.string.author_note_content),
        contentLimit = stringResource(R.string.reply_instructions_limit, AuthorNote.MAX_CONTENT),
        position = stringResource(R.string.author_note_position),
        positionName = { position ->
            context.getString(when (position) {
                AuthorNotePosition.BeforePrompt -> R.string.author_note_before
                AuthorNotePosition.AfterScenario -> R.string.author_note_after
                AuthorNotePosition.InChat -> R.string.author_note_in_chat
            })
        },
        interval = stringResource(R.string.author_note_interval),
        intervalHint = stringResource(R.string.author_note_interval_hint),
        intervalError = stringResource(R.string.author_note_number_error, AuthorNote.MAX_INTERVAL),
        depth = stringResource(R.string.author_note_depth),
        depthHint = stringResource(R.string.author_note_depth_hint),
        depthError = stringResource(R.string.author_note_number_error, CharacterNote.MAX_DEPTH),
        role = stringResource(R.string.author_note_role),
        roleName = { context.getString(it.labelResource()) },
        save = stringResource(R.string.save_chat_title),
        cancel = stringResource(R.string.cancel),
    )
}

@Composable
private fun localBackupLabels() = LocalBackupLabels(
    title = stringResource(R.string.local_backup_title),
    automatic = stringResource(R.string.local_backup_automatic),
    summary = stringResource(R.string.local_backup_summary, LOCAL_BACKUP_RETENTION),
    history = stringResource(R.string.local_backup_history),
    empty = stringResource(R.string.local_backup_empty),
    nothingToBackUp = stringResource(R.string.local_backup_nothing),
    saving = stringResource(R.string.local_backup_saving),
    saved = stringResource(R.string.local_backup_saved),
    error = stringResource(R.string.error_local_backup),
    backUpNow = stringResource(R.string.local_backup_now),
    close = stringResource(R.string.close_models),
)

@Composable
private fun worldBookTrialLabels(): WorldBookTrialLabels {
    val context = LocalContext.current
    return WorldBookTrialLabels(
        title = stringResource(R.string.world_trial_title),
        line = stringResource(R.string.world_trial_line),
        run = stringResource(R.string.world_trial_run),
        running = stringResource(R.string.world_trial_running),
        useDraft = stringResource(R.string.world_trial_use_draft),
        testChatDraft = stringResource(R.string.world_trial_chat_draft),
        chatDraftResult = stringResource(R.string.world_trial_chat_draft_result),
        error = stringResource(R.string.world_trial_error),
        empty = stringResource(R.string.world_trial_empty),
        unnamed = stringResource(R.string.world_trial_unnamed),
        worldBook = stringResource(R.string.world_trial_world_book),
        characterBook = stringResource(R.string.world_trial_character_book),
        back = stringResource(R.string.world_trial_back),
        hideUnmatched = stringResource(R.string.world_trial_hide_unmatched),
        editEntry = stringResource(R.string.world_entry_edit),
        searchResults = stringResource(R.string.world_trial_search_results),
        clearSearch = stringResource(R.string.clear_search),
        noMatchingResults = stringResource(R.string.world_trial_no_matching_results),
        speaker = { speak -> context.getString(R.string.world_trial_speaker, speak) },
        tally = { matches, count -> context.getString(R.string.world_trial_tally, matches, count) },
        showUnmatched = { count -> context.getString(R.string.world_trial_show_unmatched, count) },
        activation = { activation -> when (activation) {
            LoreActivation.Always -> context.getString(R.string.world_trial_activation_always)
            LoreActivation.Keyword -> context.getString(R.string.world_trial_activation_keyword)
            LoreActivation.Recursive -> context.getString(R.string.world_trial_activation_recursive)
            LoreActivation.Sticky -> context.getString(R.string.world_trial_activation_sticky)
        } },
        exclusion = { context.getString(it.labelResource()) },
    )
}

private fun LoreTrialExclusion.labelResource(): Int = when (this) {
    LoreTrialExclusion.Disabled -> R.string.world_entry_disabled
    LoreTrialExclusion.NoKeyword -> R.string.world_trial_exclusion_no_keyword
    LoreTrialExclusion.Secondary -> R.string.world_trial_exclusion_secondary
    LoreTrialExclusion.MatcherUnavailable -> R.string.world_trial_exclusion_matcher_unavailable
    LoreTrialExclusion.ActivationDelay -> R.string.world_trial_exclusion_activation_delay
    LoreTrialExclusion.Speaker -> R.string.world_trial_exclusion_speaker
    LoreTrialExclusion.Generation -> R.string.world_trial_exclusion_generation
    LoreTrialExclusion.AuthorNote -> R.string.world_trial_exclusion_author_note
    LoreTrialExclusion.Cooldown -> R.string.world_trial_exclusion_cooldown
    LoreTrialExclusion.Recursion -> R.string.world_trial_exclusion_recursion
    LoreTrialExclusion.Group -> R.string.world_trial_exclusion_group
    LoreTrialExclusion.Chance -> R.string.world_trial_exclusion_chance
    LoreTrialExclusion.Budget -> R.string.world_trial_exclusion_budget
    LoreTrialExclusion.Placement -> R.string.world_trial_exclusion_placement
}

@Composable
private fun worldInfoLabels(): WorldInfoLabels {
    val context = LocalContext.current
    return WorldInfoLabels(
        bulk = WorldInfoBulkLabels(
            manage = stringResource(R.string.world_info_manage_entries),
            selectResults = stringResource(R.string.select_all_results),
            clearSelection = stringResource(R.string.clear_selection),
            enable = { count -> context.getString(R.string.world_info_bulk_enable, count) },
            disable = { count -> context.getString(R.string.world_info_bulk_disable, count) },
            outsideResults = { count -> context.getString(R.string.world_info_bulk_outside, count) },
            cannotEnable = stringResource(R.string.world_info_bulk_cannot_enable),
        ),
        savedBooks = SavedWorldBookLabels(
            title = stringResource(R.string.saved_world_books),
            search = stringResource(R.string.saved_world_book_search),
            empty = stringResource(R.string.saved_world_book_empty),
            noMatches = stringResource(R.string.saved_world_book_no_matches),
            saveCurrent = stringResource(R.string.saved_world_book_save_current),
            name = stringResource(R.string.saved_world_book_name),
            saved = stringResource(R.string.saved_world_book_saved),
            importResult = worldBookImportLabels(),
            replaceSaved = stringResource(R.string.saved_world_book_replace),
            editSaved = stringResource(R.string.saved_world_book_edit),
            editScope = stringResource(R.string.saved_world_book_edit_scope),
            trialScope = stringResource(R.string.saved_world_book_trial_scope),
            removeEntryMessage = stringResource(R.string.saved_world_book_remove_entry_message),
            saveHint = stringResource(R.string.saved_world_book_save_hint),
            apply = stringResource(R.string.saved_world_book_apply),
            startChat = stringResource(R.string.saved_world_book_start_chat),
            attach = stringResource(R.string.world_book_attach),
            batchAttach = stringResource(R.string.world_book_batch_attach),
            batchAttachAction = { count -> stringResource(R.string.world_book_batch_attach_action, count) },
            batchAttachCapacity = { count, slots -> stringResource(R.string.world_book_batch_attach_capacity, count, slots) },
            refreshAttachment = stringResource(R.string.world_book_refresh_attachment),
            confirmRefreshAttachment = stringResource(R.string.world_book_confirm_refresh_attachment),
            refreshAttachmentMessage = stringResource(R.string.world_book_refresh_attachment_message),
            attachmentLimit = stringResource(R.string.world_book_attachment_limit),
            defaultBook = stringResource(R.string.saved_world_book_default),
            setDefault = stringResource(R.string.saved_world_book_set_default),
            clearDefault = stringResource(R.string.saved_world_book_clear_default),
            defaultHint = stringResource(R.string.saved_world_book_default_hint),
            removeSaved = stringResource(R.string.saved_world_book_remove),
            confirmRemoval = stringResource(R.string.saved_world_book_confirm_remove),
            removalMessage = stringResource(R.string.saved_world_book_remove_message),
            unavailable = stringResource(R.string.error_saved_world_books),
        ),
        title = stringResource(R.string.world_info),
        attachedBooks = stringResource(R.string.world_books_attached),
        detachBook = stringResource(R.string.world_book_detach),
        confirmDetachBook = stringResource(R.string.world_book_confirm_detach),
        detachBookMessage = stringResource(R.string.world_book_detach_message),
        attachedBookScope = stringResource(R.string.world_book_attachment_scope),
        backToBooks = stringResource(R.string.world_book_back_to_list),
        embedded = EmbeddedWorldInfoLabels(
            title = stringResource(R.string.embedded_world_info),
            scope = stringResource(R.string.embedded_world_info_scope),
            cannotAdd = stringResource(R.string.embedded_world_info_cannot_add),
            removeMessage = stringResource(R.string.embedded_world_info_remove_message),
            untitled = { context.getString(R.string.embedded_world_info_entry, it) },
            limited = stringResource(R.string.embedded_world_info_limited),
            enable = stringResource(R.string.embedded_world_info_enable),
            disable = stringResource(R.string.embedded_world_info_disable),
        ),
        prompt = stringResource(R.string.world_info_prompt),
        empty = stringResource(R.string.world_info_empty),
        limited = stringResource(R.string.world_info_limited),
        atLimit = stringResource(R.string.world_info_at_limit),
        importFile = stringResource(R.string.world_info_import),
        replaceFile = stringResource(R.string.world_info_replace),
        mergeFile = stringResource(R.string.world_info_merge_json),
        exportFile = stringResource(R.string.world_info_export),
        remove = stringResource(R.string.world_info_remove),
        confirmRemove = stringResource(R.string.world_info_confirm_remove),
        removeMessage = stringResource(R.string.world_info_remove_message),
        search = stringResource(R.string.world_info_search),
        clear = stringResource(R.string.clear_search),
        noMatches = stringResource(R.string.world_info_no_matches),
        close = stringResource(R.string.close_models),
        book = WorldInfoSettingsLabels(
            title = stringResource(R.string.world_book_settings),
            scanDepth = stringResource(R.string.world_book_scan_depth),
            scanDepthHint = stringResource(R.string.world_book_scan_depth_hint),
            invalidScanDepth = stringResource(R.string.world_matching_invalid_scan, WorldInfo.MAX_SCAN_DEPTH),
            recursive = stringResource(R.string.world_book_recursive),
            tokenBudget = stringResource(R.string.world_book_token_budget),
            tokenBudgetHint = stringResource(R.string.world_book_token_budget_hint),
            invalidTokenBudget = stringResource(R.string.world_book_token_budget_invalid),
        ),
        source = WorldInfoSourceLabels(
            copy = stringResource(R.string.world_info_copy_from_chat),
            search = stringResource(R.string.world_info_search_source),
            empty = stringResource(R.string.world_info_source_empty),
            noMatches = stringResource(R.string.no_matching_chats),
            unavailable = stringResource(R.string.world_info_sources_unavailable),
            archived = stringResource(R.string.view_archived),
            back = stringResource(R.string.back),
            replace = stringResource(R.string.world_info_copy_replace),
            merge = stringResource(R.string.world_info_merge_entries),
            chooseAction = stringResource(R.string.world_info_copy_action),
            mergeDescription = stringResource(R.string.world_info_merge_description),
        ),
        entry = WorldInfoEntryLabels(
            add = stringResource(R.string.world_entry_add),
            edit = stringResource(R.string.world_entry_edit),
            title = stringResource(R.string.world_entry_title),
            keywords = stringResource(R.string.world_entry_keywords),
            keywordHint = stringResource(R.string.world_entry_keyword_hint),
            delimitedRegexHint = stringResource(R.string.world_entry_delimited_regex_hint),
            rawRegexHint = stringResource(R.string.world_entry_raw_regex_hint),
            invalidRegex = stringResource(R.string.world_entry_invalid_regex),
            requiredKeyword = stringResource(R.string.world_entry_keyword_required),
            invalidKeywords = stringResource(R.string.world_entry_keyword_invalid),
            content = stringResource(R.string.world_entry_content),
            lengthWarning = { context.getString(R.string.character_length_warning, it) },
            enabled = stringResource(R.string.world_entry_enabled),
            disabled = stringResource(R.string.world_entry_disabled),
            alwaysOn = stringResource(R.string.world_entry_always),
            save = stringResource(R.string.save_chat_title),
            cancel = stringResource(R.string.cancel),
            remove = stringResource(R.string.world_entry_remove),
            confirmRemove = stringResource(R.string.world_entry_confirm_remove),
            removeMessage = stringResource(R.string.world_entry_remove_message),
            matching = WorldInfoMatchingLabels(
                show = stringResource(R.string.world_matching_show),
                hide = stringResource(R.string.world_matching_hide),
                wholeWords = stringResource(R.string.world_matching_whole_words),
                caseSensitive = stringResource(R.string.world_matching_case),
                scanDepth = stringResource(R.string.world_matching_scan_depth),
                scanDepthHint = stringResource(R.string.world_matching_scan_hint),
                invalidScanDepth = stringResource(R.string.world_matching_invalid_scan, WorldInfo.MAX_SCAN_DEPTH),
                secondaryKeywords = stringResource(R.string.world_matching_secondary),
                secondaryCondition = stringResource(R.string.world_matching_condition),
                condition = { context.getString(when (it) {
                    LoreSecondaryRule.Any -> R.string.world_matching_any
                    LoreSecondaryRule.NotAll -> R.string.world_matching_not_all
                    LoreSecondaryRule.None -> R.string.world_matching_none
                    LoreSecondaryRule.All -> R.string.world_matching_all
                }) },
            ),
            rules = WorldInfoRuleLabels(
                show = stringResource(R.string.world_rules_show),
                hide = stringResource(R.string.world_rules_hide),
                position = stringResource(R.string.world_rules_position),
                placement = { context.getString(when (it) {
                    WorldInfoPlacement.Before -> R.string.world_rules_before
                    WorldInfoPlacement.After -> R.string.world_rules_after
                    WorldInfoPlacement.BeforeExamples -> R.string.world_rules_before_examples
                    WorldInfoPlacement.AfterExamples -> R.string.world_rules_after_examples
                    WorldInfoPlacement.BeforeAuthorNote -> R.string.world_rules_before_author_note
                    WorldInfoPlacement.AfterAuthorNote -> R.string.world_rules_after_author_note
                    WorldInfoPlacement.Outlet -> R.string.world_rules_outlet
                    WorldInfoPlacement.InChat -> R.string.world_rules_in_chat
                    WorldInfoPlacement.Imported -> R.string.world_rules_imported_position
                }) },
                authorNoteHint = stringResource(R.string.world_rules_author_note_hint),
                outletName = stringResource(R.string.world_rules_outlet_name),
                outletHint = stringResource(R.string.world_rules_outlet_hint),
                invalidOutlet = stringResource(R.string.world_rules_outlet_invalid),
                depth = stringResource(R.string.world_rules_depth),
                depthHint = stringResource(R.string.world_rules_depth_hint),
                invalidDepth = stringResource(R.string.world_rules_invalid_depth, WorldInfo.MAX_INSERTION_DEPTH),
                messageRole = stringResource(R.string.world_rules_role),
                role = { context.getString(it.labelResource()) },
                matchSources = stringResource(R.string.world_rules_sources),
                source = { context.getString(when (it) {
                    LoreSource.Persona -> R.string.world_rules_persona
                    LoreSource.Description -> R.string.character_description
                    LoreSource.Personality -> R.string.character_personality
                    LoreSource.DepthNote -> R.string.character_note
                    LoreSource.Scenario -> R.string.character_scenario
                    LoreSource.CreatorNotes -> R.string.world_rules_creator_notes
                }) },
                actions = stringResource(R.string.world_rules_actions),
                anyAction = stringResource(R.string.world_rules_any_action),
                action = { context.getString(when (it) {
                    ChatGeneration.Normal -> R.string.send
                    ChatGeneration.Continue -> R.string.continue_reply
                    ChatGeneration.Regenerate -> R.string.regenerate
                }) },
                requiredAction = stringResource(R.string.world_rules_required_action),
                importedActions = stringResource(R.string.world_rules_imported_actions),
                triggeredByOtherEntries = stringResource(R.string.world_rules_triggered_by_entries),
                triggersOtherEntries = stringResource(R.string.world_rules_triggers_entries),
                recursionDelayLevel = stringResource(R.string.world_rules_recursion_delay),
                activationDelay = stringResource(R.string.world_rules_activation_delay),
                activationDelayHint = stringResource(R.string.world_rules_activation_delay_hint),
                stickyMessages = stringResource(R.string.world_rules_sticky_messages),
                stickyHint = stringResource(R.string.world_rules_sticky_hint),
                cooldownMessages = stringResource(R.string.world_rules_cooldown_messages),
                cooldownHint = stringResource(R.string.world_rules_cooldown_hint),
                ignoreBudget = stringResource(R.string.world_rules_ignore_budget),
                speaker = worldInfoSpeakerLabels(),
                useActivationChance = stringResource(R.string.world_rules_use_chance),
                activationChance = stringResource(R.string.world_rules_chance),
                activationChanceHint = stringResource(R.string.world_rules_chance_hint),
                invalidActivationChance = stringResource(R.string.world_rules_chance_invalid),
                inclusionGroups = stringResource(R.string.world_rules_inclusion_groups),
                inclusionHint = stringResource(R.string.world_rules_inclusion_hint),
                invalidInclusionGroups = stringResource(R.string.world_rules_invalid_inclusion),
                inclusionPriority = stringResource(R.string.world_rules_inclusion_priority),
                scoreKeys = stringResource(R.string.world_rules_score_group_keys),
                groupWeight = stringResource(R.string.world_rules_group_weight),
                groupWeightHint = stringResource(R.string.world_rules_group_weight_hint),
                insertionOrder = stringResource(R.string.world_rules_insertion_order),
                insertionOrderHint = stringResource(R.string.world_rules_insertion_order_hint),
                invalidOrder = stringResource(R.string.world_rules_invalid_order),
                recursionDelayHint = stringResource(R.string.world_rules_recursion_delay_hint),
                invalidDelay = stringResource(R.string.world_rules_invalid_delay),
                recursionDelayExcluded = stringResource(R.string.world_rules_recursion_delay_excluded),
            ),
        ),
    )
}

@Composable
private fun worldInfoSpeakerLabels(): WorldInfoSpeakerLabels {
    val modes = mapOf(
        LoreSpeakerMode.All to stringResource(R.string.world_speakers_all),
        LoreSpeakerMode.Only to stringResource(R.string.world_speakers_only),
        LoreSpeakerMode.Except to stringResource(R.string.world_speakers_except),
        LoreSpeakerMode.Imported to stringResource(R.string.world_speakers_imported),
    )
    return WorldInfoSpeakerLabels(
        title = stringResource(R.string.world_speakers_title),
        mode = modes::getValue,
        names = stringResource(R.string.world_speakers_names),
        tags = stringResource(R.string.world_speakers_tags),
        includeHint = stringResource(R.string.world_speakers_include_hint),
        excludeHint = stringResource(R.string.world_speakers_exclude_hint),
        invalid = stringResource(
            R.string.world_speakers_invalid, LoreSpeakerFilter.MAX_TERMS, LoreSpeakerFilter.MAX_TERM_CHARS,
        ),
        importedHint = stringResource(R.string.world_speakers_imported_hint),
    )
}

@Composable
private fun generationPresetControls(tavern: TavernViewModel) = GenerationPresetControls(
    labels = GenerationPresetLabels(
        title = stringResource(R.string.generation_presets),
        add = stringResource(R.string.save_generation_preset),
        importFile = stringResource(R.string.import_generation_preset),
        invalidImport = stringResource(R.string.invalid_generation_preset_import),
        imported = { stringResource(R.string.generation_preset_imported, it) },
        alreadySaved = { stringResource(R.string.generation_preset_already_saved, it) },
        name = stringResource(R.string.generation_preset_name),
        nameLimit = stringResource(R.string.character_length_warning, MAX_CONVERSATION_TITLE_LENGTH),
        empty = stringResource(R.string.generation_presets_empty),
        save = stringResource(R.string.save_chat_title),
        replace = stringResource(R.string.replace_generation_preset),
        error = stringResource(R.string.generation_presets_error),
        delete = stringResource(R.string.delete_generation_preset),
        deleteNamed = { stringResource(R.string.delete_named_generation_preset, it) },
        confirmDelete = stringResource(R.string.confirm_delete_generation_preset),
        deleteExplanation = stringResource(R.string.generation_preset_delete_explanation),
        back = stringResource(R.string.back),
        cancel = stringResource(R.string.cancel),
    ),
    load = tavern::loadGenerationPresets,
    save = tavern::saveGenerationPreset,
    remove = tavern::removeGenerationPreset,
    importPicker = { selected ->
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) selected { tavern.importGenerationPreset(uri) }
        }
        val launch: () -> Unit = { picker.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }
        launch
    },
)

@Composable
private fun generationSettingsLabels(forNewChats: Boolean, connection: ModelConnection? = null) = GenerationSettingsLabels(
    title = stringResource(if (forNewChats) R.string.new_chat_generation else R.string.generation_settings),
    hint = when {
        connection?.usesClaudeMessages == true -> stringResource(R.string.generation_claude_hint, CLAUDE_DEFAULT_MAX_OUTPUT_TOKENS)
        connection?.usesGeminiContent == true -> stringResource(R.string.generation_output_default)
        forNewChats -> stringResource(R.string.new_chat_generation_hint)
        else -> stringResource(R.string.generation_hint)
    },
    temperature = stringResource(R.string.generation_temperature),
    temperatureHint = stringResource(R.string.generation_temperature_hint),
    fixedTemperatureHint = when {
        connection?.usesClaudeMessages == true -> stringResource(R.string.generation_claude_sampling)
        connection?.usesGeminiContent == true -> stringResource(R.string.generation_gemini_sampling)
        else -> null
    },
    invalidTemperature = stringResource(R.string.generation_invalid_temperature),
    maxOutputTokens = stringResource(R.string.generation_max_output_tokens),
    maxOutputTokensHint = stringResource(R.string.generation_max_output_hint),
    invalidMaxOutputTokens = stringResource(R.string.generation_invalid_output_limit),
    defaults = stringResource(R.string.generation_defaults),
    historyLength = stringResource(R.string.generation_history_length),
    historyLengthHint = stringResource(R.string.generation_history_hint),
    historyOption = { length ->
        val label = when (length) {
            HistoryLength.Short -> R.string.generation_history_short
            HistoryLength.Standard -> R.string.generation_history_standard
            HistoryLength.Extended -> R.string.generation_history_extended
            is HistoryLength.Custom -> R.string.generation_history_custom
        }
        stringResource(label, length.characters)
    },
    customHistory = stringResource(R.string.generation_history_custom),
    historyCharacters = stringResource(R.string.generation_history_characters),
    historyCharactersRange = stringResource(
        R.string.generation_history_characters_range, HistoryLength.MIN_CUSTOM_CHARACTERS, HistoryLength.MAX_CUSTOM_CHARACTERS,
    ),
    save = stringResource(R.string.save_chat_title),
    saveAndRetry = stringResource(R.string.save_and_retry_reply),
    cancel = stringResource(R.string.cancel),
    advancedSampling = AdvancedSamplingLabels(
        show = stringResource(R.string.generation_sampling_show),
        hide = stringResource(R.string.generation_sampling_hide),
        hint = stringResource(if (connection?.supportsDeepSeekThinking == true) R.string.generation_sampling_deepseek
            else R.string.generation_sampling_hint),
        topP = stringResource(R.string.generation_top_p),
        topPHint = stringResource(R.string.generation_top_p_hint),
        topPRange = stringResource(R.string.generation_top_p_range),
        frequencyPenalty = stringResource(R.string.generation_frequency_penalty),
        frequencyHint = stringResource(R.string.generation_frequency_hint),
        presencePenalty = stringResource(R.string.generation_presence_penalty),
        presenceHint = stringResource(R.string.generation_presence_hint),
        penaltyRange = stringResource(R.string.generation_penalty_range),
    ),
    deepSeekThinking = if (connection?.supportsDeepSeekThinking == true) DeepSeekThinkingLabels(
        title = stringResource(R.string.generation_deepseek_thinking),
        hint = stringResource(R.string.generation_deepseek_thinking_hint),
        option = { choice ->
            stringResource(when (choice) {
                DeepSeekThinking.Default -> R.string.generation_thinking_default
                DeepSeekThinking.Enabled -> R.string.generation_thinking_on
                DeepSeekThinking.Disabled -> R.string.generation_thinking_off
            })
        },
    ) else null,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConnectionScreen(state: TavernState, tavern: TavernViewModel) {
    val saved = state.configurationProfile
    val forChat = state.connectionChatId != null
    val firstProvider = saved?.let { ModelPreset.forAddress(it.address.toString()) } ?: ModelPreset.DeepSeek
    var provider by rememberSaveable { mutableStateOf(firstProvider) }
    var address by rememberSaveable { mutableStateOf(saved?.address?.toString() ?: firstProvider.address) }
    var model by rememberSaveable { mutableStateOf(saved?.model ?: firstProvider.model) }
    var apiKey by remember { mutableStateOf("") }
    var selectedFirstProvider by rememberSaveable { mutableStateOf(false) }
    var keyCleared by remember { mutableStateOf(false) }
    var streamingOverride by rememberSaveable {
        mutableStateOf(false.takeIf { state.pendingSend?.failureMessage == R.string.error_stream_unsupported })
    }
    val streamReplies = streamingOverride ?: state.profiles.forModel(address, model)?.streamReplies ?: true
    var menuOpen by remember { mutableStateOf(false) }
    var defaultsOpen by rememberSaveable { mutableStateOf(false) }
    val validation = rememberConnectionFormValidation()
    val savedForAddress = state.profiles.forAddress(address)
    val existingKey = savedForAddress?.takeIf { it.apiKey.isNotEmpty() }
    val resources = LocalContext.current.resources
    val localAddress = ModelEndpoint.isLocalAddress(address)
    fun resetValidation() {
        validation.show(null)
        tavern.resetConnectionTest()
    }
    fun validateModel() = validation.show(ModelConnection.inputError(address, model, apiKey, existingKey))
    val checking = state.connectionTest == ConnectionTest.Checking
    var modelOptionsOpen by rememberSaveable { mutableStateOf(false) }
    val modelUnavailable = state.connectionTest == ConnectionTest.ModelUnavailable
    LaunchedEffect(modelUnavailable) {
        if (modelUnavailable) modelOptionsOpen = true
    }
    val showModelOptions = modelOptionsOpen || modelUnavailable || state.profiles.entries.isNotEmpty() || provider.hasEditableAddress
    fun chooseProvider(option: ModelPreset) {
        if (provider != option) {
            resetValidation()
            provider = option
            val existing = state.profiles.forPreset(option)
            address = existing?.address?.toString() ?: option.address
            model = existing?.model ?: option.model
            apiKey = ""
            keyCleared = false
            streamingOverride = null
        }
        selectedFirstProvider = true
    }
    fun save(resumeAfterSave: Boolean) {
        if (!state.working && !checking && validateModel()) tavern.saveConnection(address, model, apiKey, streamReplies, resumeAfterSave)
    }
    val firstConnection = state.profiles.entries.isEmpty()
    val backFromForm: () -> Unit = {
        if (!state.working) {
            if (firstConnection) {
                validation.show(null)
                selectedFirstProvider = false
            } else tavern.dismissConnection()
        }
    }
    if (firstConnection && !selectedFirstProvider) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TavernIconButton(TavernSymbol.Back, stringResource(R.string.back), tavern::dismissConnection)
                Text(stringResource(R.string.choose_connection_provider),
                    style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FontFamily.Serif))
            }
            Text(stringResource(R.string.choose_connection_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
            FirstConnectionProviders(
                hostedLabel = stringResource(R.string.model_hosted_providers),
                endpointLabel = stringResource(R.string.model_own_endpoint),
                name = { stringResource(it.label()) },
                choose = ::chooseProvider,
            )
        }
        return
    }
    BackHandler(enabled = firstConnection, onBack = backFromForm)
    DisposableEffect(tavern) {
        onDispose(tavern::resetConnectionTest)
    }
    val keyboard = LocalSoftwareKeyboardController.current
    Column(
        Modifier.fillMaxSize().then(if (firstConnection) Modifier.screenEntrance(Unit) else Modifier)
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(if (showModelOptions) 16.dp else 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TavernIconButton(TavernSymbol.Back, stringResource(R.string.back), backFromForm, !state.working)
                Text(stringResource(if (forChat) R.string.chat_connection_settings else R.string.model_settings),
                    style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FontFamily.Serif))
            }
            Text(
                stringResource(when {
                    state.pendingSend?.action == SendAction.Send -> R.string.connection_pending_draft
                    state.pendingSend?.action == SendAction.Retry -> R.string.connection_pending_reply
                    forChat -> R.string.chat_connection_hint
                    else -> R.string.connection_hint
                }),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ExposedDropdownMenuBox(
                expanded = menuOpen,
                onExpandedChange = { menuOpen = it },
            ) {
                OutlinedTextField(
                    value = stringResource(provider.label()),
                    onValueChange = {},
                    modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = !state.working)
                        .fillMaxWidth(),
                    readOnly = true,
                    enabled = !state.working,
                    label = { Text(stringResource(R.string.model_provider)) },
                    singleLine = true,
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = menuOpen) },
                    supportingText = if (!showModelOptions || provider.hasEditableAddress) null else {
                        { Text(address, style = MaterialTheme.typography.bodySmall, maxLines = 2) }
                    },
                )
                ExposedDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    ModelPreset.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(stringResource(option.label())) },
                            onClick = {
                                menuOpen = false
                                chooseProvider(option)
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
            }
            SavedConnections(
                profiles = state.profiles,
                searchLabels = savedModelSearchLabels(),
                enabled = !state.working,
                connectionName = { connectionName(it) },
                select = { profile ->
                    resetValidation()
                    address = profile.address.toString()
                    provider = ModelPreset.forAddress(address)
                    model = profile.model
                    apiKey = ""
                    keyCleared = false
                    streamingOverride = null
                },
            )
            ConnectionFormFields(
                address = address,
                model = model,
                apiKey = apiKey,
                customAddress = provider.hasEditableAddress,
                showModel = showModelOptions,
                enabled = !state.working,
                validation = validation,
                addressLabel = stringResource(R.string.api_url),
                addressPlaceholder = if (provider == ModelPreset.Local) ModelPreset.Local.address else "https://api.example.com/v1",
                modelLabel = stringResource(R.string.model_id),
                keyLabel = stringResource(if (localAddress) R.string.local_api_key else R.string.api_key),
                keyHint = existingKey?.let {
                    stringResource(if (apiKey.isBlank()) R.string.saved_api_key else R.string.replace_api_key)
                } ?: if (keyCleared) stringResource(R.string.connection_key_cleared) else null,
                errorText = { stringResource(it.message()) },
                changeAddress = {
                    if (apiKey.isNotEmpty() && !ModelEndpoint.sameAddress(address, it)) {
                        apiKey = ""
                        keyCleared = true
                    }
                    address = it
                    resetValidation()
                },
                changeModel = { model = it; resetValidation() },
                changeKey = {
                    apiKey = it
                    keyCleared = false
                    resetValidation()
                },
                sendAfterSaving = state.pendingSend != null,
                onDone = { save(resumeAfterSave = true) },
                reportedModelError = if (modelUnavailable) stringResource(R.string.connection_model_unavailable) else null,
                keyPage = provider.keyPage?.takeIf { existingKey == null }?.let { url ->
                    ConnectionKeyPage(
                        url, stringResource(R.string.connection_get_key), stringResource(R.string.connection_open_key_page_error),
                    )
                },
            )
            RemoveSavedConnection(
                profiles = state.profiles,
                address = address,
                model = model,
                enabled = !state.working && !checking,
                labels = ConnectionRemovalLabels(
                    action = stringResource(R.string.remove_connection),
                    heading = stringResource(R.string.confirm_remove_connection),
                    lastModelMessage = stringResource(R.string.remove_connection_message),
                    noKeyMessage = stringResource(R.string.remove_model_no_key),
                    sharedKeyMessage = stringResource(R.string.remove_model_shared_key),
                    remove = stringResource(R.string.remove),
                    cancel = stringResource(R.string.cancel),
                ),
                connectionName = { connectionName(it) },
                fallbackMessage = { stringResource(R.string.remove_connection_fallback, it) },
                remove = tavern::removeConnection,
            )
            if (showModelOptions) {
                ModelCatalogPicker(
                    labels = ModelCatalogLabels(
                        browse = stringResource(R.string.find_models),
                        title = stringResource(R.string.choose_model),
                        loading = stringResource(R.string.loading_models),
                        search = stringResource(R.string.search_models),
                        clearSearch = stringResource(R.string.clear_search),
                        noMatches = stringResource(R.string.no_matching_models),
                        close = stringResource(R.string.close_models),
                    ),
                    enabled = !state.working && !checking,
                    canOpen = { validation.show(ModelEndpoint.inputError(address, apiKey, existingKey)) },
                    load = { tavern.listModels(address, apiKey) },
                    failureText = { stringResource(it.message()) },
                    select = { model = it; resetValidation() },
                    batch = if (!forChat && state.pendingSend == null) ModelCatalogBatch(
                        title = stringResource(R.string.catalog_save_multiple),
                        start = stringResource(R.string.catalog_select_multiple),
                        save = { count -> resources.getString(R.string.catalog_save_selected, count) },
                        alreadySaved = stringResource(R.string.catalog_model_already_saved),
                        savedIds = state.profiles.entries.filter { it.matchesAddress(address) }.mapTo(mutableSetOf(), ModelConnection::model),
                        notice = when {
                            state.profiles.active == null -> stringResource(R.string.catalog_first_is_default)
                            savedForAddress != null && apiKey.isNotBlank() && apiKey.trim() != savedForAddress.apiKey ->
                                stringResource(R.string.catalog_shared_key_update)
                            else -> null
                        },
                        error = state.error?.takeIf { it == R.string.error_secure_storage }?.let { stringResource(it) },
                        onSave = { ids -> tavern.saveCatalogModels(address, apiKey, ids, streamReplies) },
                    ) else null,
                )
                ConnectionStreamingToggle(
                    checked = streamReplies,
                    enabled = !state.working && !checking,
                    label = stringResource(R.string.connection_stream_replies),
                    hint = stringResource(R.string.connection_stream_replies_hint),
                    change = { streamingOverride = it; resetValidation() },
                )
                if (!forChat && state.pendingSend == null) TextButton(
                    onClick = { defaultsOpen = true },
                    enabled = !state.working && !checking,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.new_chat_generation)) }
            } else {
                ConnectionModelOptions(
                    label = stringResource(R.string.connection_model_options),
                    model = model,
                    enabled = !state.working,
                    onOpen = { modelOptionsOpen = true },
                )
            }
            state.error?.let { InlineError(it) }
        }
        val pending = state.pendingSend
        ConnectionActions(
            testLabel = stringResource(if (checking) R.string.stop_connection_test else R.string.test_connection),
            saveLabel = stringResource(when {
                pending?.round != null -> R.string.save_start_replies
                pending?.action == SendAction.Send && pending.failedModel == null -> R.string.save_send
                pending != null -> R.string.save_continue_reply
                forChat -> R.string.save_chat_connection
                else -> R.string.save
            }),
            enabled = !state.working,
            testing = checking,
            onTest = {
                if (validateModel()) {
                    keyboard?.hide()
                    tavern.testConnection(address, model, apiKey, streamReplies)
                }
            },
            onStopTest = tavern::stopConnectionTest,
            onSave = ::save,
            saveOnlyLabel = pending?.let { stringResource(R.string.connection_save_only) },
            status = {
                ConnectionTestResult(
                    message = when {
                        state.connectionTest == ConnectionTest.Passed && !streamReplies ->
                            stringResource(R.string.connection_test_full_reply_passed)
                        else -> stringResource(state.connectionTest?.message() ?: R.string.connection_test_hint)
                    },
                    announce = state.connectionTest != null,
                    failed = when (state.connectionTest) {
                        null, ConnectionTest.Checking, ConnectionTest.Stopped, ConnectionTest.Passed -> false
                        else -> true
                    },
                    enabled = !state.working && !checking,
                    testWithoutStreamingLabel = stringResource(R.string.test_without_streaming),
                    onTestWithoutStreaming = if (state.connectionTest == ConnectionTest.Reply && streamReplies) ({
                        if (validateModel()) {
                            streamingOverride = false
                            modelOptionsOpen = true
                            tavern.testConnection(address, model, apiKey, streamReplies = false)
                        }
                    }) else null,
                )
            },
        )
        if (state.working) LinearProgressIndicator(Modifier.fillMaxWidth())
    }
    if (defaultsOpen) GenerationSettingsDialog(
        initial = state.newChatGeneration,
        labels = generationSettingsLabels(forNewChats = true),
        presets = generationPresetControls(tavern),
        saving = state.working,
        error = state.error?.takeIf { it == R.string.error_save_new_chat_generation }?.let { stringResource(it) },
        onDismiss = { defaultsOpen = false },
        onSave = { settings -> tavern.changeNewChatGeneration(settings) { defaultsOpen = false } },
    )
}

private fun ConnectionInputError.message(): Int = when (this) {
    ConnectionInputError.Address -> R.string.connection_address_invalid
    ConnectionInputError.ModelRequired -> R.string.connection_model_required
    ConnectionInputError.ModelTooLong -> R.string.connection_model_too_long
    ConnectionInputError.ModelFormat -> R.string.connection_gemini_model_format
    ConnectionInputError.KeyRequired -> R.string.connection_key_required
    ConnectionInputError.KeyFormat -> R.string.connection_key_invalid
}

private fun ModelCatalog.Failure.message(): Int = when (this) {
    ModelCatalog.Failure.Invalid -> R.string.model_list_invalid
    ModelCatalog.Failure.AccessDenied -> R.string.error_auth
    ModelCatalog.Failure.Unavailable -> R.string.model_list_unavailable
    ModelCatalog.Failure.Quota -> R.string.error_quota
    ModelCatalog.Failure.Rate -> R.string.error_rate
    ModelCatalog.Failure.Network -> R.string.error_network
    ModelCatalog.Failure.Timeout -> R.string.model_list_timeout
    ModelCatalog.Failure.Empty -> R.string.model_list_empty
    ModelCatalog.Failure.Response -> R.string.model_list_response
}

private fun ConnectionTest.message(): Int = when (this) {
    ConnectionTest.Checking -> R.string.connection_testing
    ConnectionTest.Stopped -> R.string.connection_test_stopped
    ConnectionTest.Passed -> R.string.connection_test_passed
    ConnectionTest.Invalid -> R.string.error_profile
    ConnectionTest.AccessDenied -> R.string.error_auth
    ConnectionTest.Quota -> R.string.error_quota
    ConnectionTest.Endpoint -> R.string.error_endpoint
    ConnectionTest.ModelUnavailable -> R.string.error_model_unavailable
    ConnectionTest.Rate -> R.string.error_rate
    ConnectionTest.Network -> R.string.error_network
    ConnectionTest.Timeout -> R.string.connection_test_timeout
    ConnectionTest.Reply -> R.string.connection_test_reply
}

@Composable
private fun openingPreviewLabels() = OpeningPreviewLabels(
    readFull = stringResource(R.string.read_full_opening),
    back = stringResource(R.string.back),
)

@Composable
private fun groupOpeningLabels(): GroupOpeningLabels {
    val context = LocalContext.current
    return GroupOpeningLabels(
        choose = stringResource(R.string.select_greeting),
        chosen = { context.getString(R.string.group_opening_selected, it) },
        withoutOpening = stringResource(R.string.start_without_opening),
        groupOpening = { stringResource(R.string.group_opening_option, it) },
        opening = { stringResource(R.string.greeting_option, it) },
        preview = openingPreviewLabels(),
        loading = stringResource(R.string.loading_group_openings),
        error = stringResource(R.string.error_group_openings),
        empty = stringResource(R.string.no_group_openings),
        apply = stringResource(R.string.apply_opening_role),
        cancel = stringResource(R.string.cancel),
    )
}

@Composable
private fun NewChatOpeningSettings(
    tavern: TavernViewModel,
    state: TavernState,
    selection: CardImport? = null,
    launch: OpeningSettingsLaunch? = null,
    edit: OpeningSettingsEdit? = null,
    runTrial: (suspend (String, OpeningChatSettings) -> WorldBookTrial)? = null,
) {
    val resources = LocalContext.current.resources
    var trialLine by rememberSaveable { mutableStateOf("") }
    val initial = edit?.initial ?: OpeningChatSettings(
        modelOverride = selection?.modelOverride,
        generation = selection?.setup?.generationSettings ?: state.newChatGeneration,
        books = selection?.setup.openingWorldBooks(state.defaultWorldBook),
    )
    val selected = edit?.current ?: when {
        selection != null -> selection.openingSettings
        launch != null -> state.freeOpeningSettings
        else -> state.groupOpeningSettings
    }
    OpeningSettings(
        initial = initial,
        current = selected ?: initial,
        profiles = state.profiles,
        labels = OpeningSettingsLabels(
            title = stringResource(R.string.chat_settings),
            model = stringResource(R.string.opening_settings_model),
            automaticModel = stringResource(R.string.follow_default_model),
            missingModel = stringResource(R.string.chat_model_unavailable),
            emptyModels = stringResource(R.string.opening_settings_no_models),
            presets = stringResource(R.string.generation_presets),
            initialGeneration = stringResource(R.string.opening_settings_initial_generation),
            emptyPresets = stringResource(R.string.generation_presets_empty),
            world = stringResource(R.string.saved_world_books),
            noBook = stringResource(R.string.opening_settings_no_book),
            originalBook = stringResource(R.string.opening_settings_original_book),
            defaultBook = stringResource(R.string.saved_world_book_default),
            emptyBooks = stringResource(R.string.saved_world_book_empty),
            selectedBooks = { resources.getQuantityString(R.plurals.opening_settings_books_selected, it, it) },
            bookLimit = { resources.getString(R.string.opening_settings_book_limit, it) },
            search = stringResource(R.string.opening_settings_search),
            clear = stringResource(R.string.clear_search),
            noMatches = stringResource(R.string.opening_settings_no_matches),
            loadError = stringResource(R.string.opening_settings_error),
            back = stringResource(R.string.back),
            apply = stringResource(R.string.apply_opening_role),
            cancel = stringResource(R.string.cancel),
        ),
        enabled = (if (launch == null) !state.working else state.canModifyChats) && edit?.enabled != false,
        connectionName = { connectionName(it) },
        loadPresets = tavern::loadGenerationPresets,
        loadBooks = tavern::loadSavedWorldBooks,
        bookImporter = OpeningBookImporter(
            label = stringResource(R.string.world_info_import),
            labels = worldBookImportLabels(),
            limited = stringResource(R.string.world_info_limited),
            error = state.error?.takeIf { it == R.string.error_import_saved_world_book }?.let { stringResource(it) },
            picker = { savedWorldBookImportPicker(tavern, it) },
        ),
        worldBooksShortcut = selection != null,
        showModel = edit?.showModel ?: true,
        change = edit?.change ?: when {
            selection != null -> tavern::chooseOpeningSettings
            launch != null -> tavern::chooseFreeOpeningSettings
            else -> tavern::chooseGroupOpeningSettings
        },
        launch = launch,
        trial = if (runTrial == null) null else { settings ->
            worldBookTrialControls(trialLine, { trialLine = it }) { line, _ -> runTrial(line, settings) }
        },
    )
}

@Composable
private fun worldBookImportLabels() = WorldBookImportLabels(
    imported = { stringResource(R.string.saved_world_book_imported, it) },
    alreadySaved = { stringResource(R.string.saved_world_book_already_saved, it) },
    summary = { added, existing, skipped -> stringResource(R.string.saved_world_books_import_summary, added, existing, skipped) },
    skippedFiles = { stringResource(R.string.saved_world_books_import_skipped, it) },
    libraryFull = stringResource(R.string.saved_world_books_import_full),
)

@Composable
private fun savedWorldBookImportPicker(tavern: TavernViewModel, imported: (WorldBookImportResult) -> Unit): () -> Unit {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) tavern.importSavedWorldBooks(uris, imported)
    }
    return { picker.launch(arrayOf("*/*")) }
}

@Composable
private fun worldBookTrialControls(
    line: String,
    changeLine: (String) -> Unit,
    run: suspend (String, WorldBookTrialEdit?) -> WorldBookTrial,
) = WorldBookTrialControls(
    labels = worldBookTrialLabels(),
    line = line,
    changeLine = changeLine,
    run = run,
    viewport = Modifier.windowInsetsPadding(WindowInsets.safeDrawing).imePadding(),
    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
)

@Composable
private fun ImportDialog(
    imported: CardImport,
    working: Boolean,
    error: Int?,
    savedRoles: List<UserRole>,
    chooseRole: (UserRole) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (Int?) -> Unit,
    onSaveCard: () -> Unit,
    openingSettings: @Composable (Int?) -> Unit,
) {
    val card = imported.card
    val portrait = remember(imported.bytes) {
        imported.bytes.takeIf { CharacterCards.format(it) != CardFormat.Json }
    }
    var selected by rememberSaveable(imported.bytes) { mutableStateOf<Int?>(0) }
    var showingDetails by rememberSaveable(imported.bytes) { mutableStateOf(false) }
    val previewScroll = rememberScrollState()
    if (showingDetails) {
        CharacterCardInfoDialog(
            title = card.name,
            card = card,
            language = LocalConfiguration.current.locales[0]?.language.orEmpty(),
            labels = characterCardInfoLabels().copy(close = stringResource(R.string.back)),
            avatar = { CharacterAvatar(card.name, imageKey = portrait) { portrait?.let(::decodeCardPortrait) } },
            close = { showingDetails = false },
        )
        return
    }

    AlertDialog(
        onDismissRequest = { if (!working) onDismiss() },
        modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(0.92f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = {
            if (!imported.canSaveToLibrary) {
                Text(if (card.greetings.size > 1) stringResource(R.string.select_greeting) else card.name)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    CharacterAvatar(card.name, imageKey = portrait) { portrait?.let(::decodeCardPortrait) }
                    Text(card.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        },
        text = {
            Column(
                Modifier.heightIn(max = 360.dp).verticalScroll(previewScroll),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (imported.canSaveToLibrary) {
                    val description = remember(card, imported.openingRole) {
                        card.renderDescription(imported.openingRole.name, imported.openingRole.description)
                    }
                    if (description.isNotBlank()) {
                        Text(description, maxLines = 4, overflow = TextOverflow.Ellipsis)
                    }
                    ImportedCardActions(
                        detailsLabel = stringResource(R.string.card_details),
                        saveLabel = stringResource(R.string.save_character),
                        savedLabel = stringResource(R.string.character_saved),
                        saved = imported.savedToLibrary,
                        enabled = !working,
                        details = { showingDetails = true },
                        save = onSaveCard,
                    )
                    if (error == R.string.error_save_character) InlineError(error)
                }
                if (card.hasUnsupportedFeatures) Text(stringResource(R.string.card_partial))
                OpeningRolePicker(
                    savedRoles = savedRoles,
                    initialRole = imported.initialRole,
                    currentRole = imported.openingRole,
                    editLabel = stringResource(R.string.edit_opening_role),
                    labels = openingRoleLabels(),
                    label = stringResource(R.string.opening_user_role, imported.openingRole.displayName),
                    enabled = !working,
                    select = chooseRole,
                )
                openingSettings(selected)
                CharacterOpenings(
                    card = card, selected = selected, enabled = !working,
                    openingLabel = { stringResource(R.string.greeting_option, it) },
                    withoutOpeningLabel = stringResource(R.string.start_without_opening),
                    select = { selected = it },
                    previewLabels = openingPreviewLabels(),
                    userRole = imported.openingRole,
                    scenarioOverride = imported.setup?.promptOverrides?.scenario.orEmpty(),
                )
                error?.takeUnless { it == R.string.error_save_character }?.let { InlineError(it) }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(selected) }, enabled = !working, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.start_chat))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !working, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(if (imported.savedToLibrary) R.string.close_models else R.string.cancel))
            }
        },
    )
}

@Composable
private fun InlineError(
    message: Int,
    modifier: Modifier = Modifier,
    inlineAction: Boolean = false,
    action: (@Composable () -> Unit)? = null,
) {
    Surface(
        modifier = modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
    ) {
        if (inlineAction && action != null) {
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(stringResource(message), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                action()
            }
        } else {
            Column(Modifier.padding(12.dp)) {
                Text(stringResource(message), style = MaterialTheme.typography.bodyMedium)
                action?.invoke()
            }
        }
    }
}
