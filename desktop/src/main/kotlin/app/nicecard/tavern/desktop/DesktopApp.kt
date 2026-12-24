package app.nicecard.tavern.desktop

import app.nicecard.tavern.ChatMigrationSource
import app.nicecard.tavern.ui.JumpToLatestButton
import app.nicecard.tavern.ui.TavernIconButton
import app.nicecard.tavern.ui.TavernSymbol
import app.nicecard.tavern.ui.rememberCharacterPortrait
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import app.nicecard.tavern.BookmarkedMessage
import app.nicecard.tavern.CardFormat
import app.nicecard.tavern.AuthorNote
import app.nicecard.tavern.AuthorNotePosition
import app.nicecard.tavern.ChatPromptOverrides
import app.nicecard.tavern.storyBranches
import app.nicecard.tavern.CLAUDE_DEFAULT_MAX_OUTPUT_TOKENS
import app.nicecard.tavern.CharacterCards
import app.nicecard.tavern.renderDescription
import app.nicecard.tavern.CardImportStatus
import app.nicecard.tavern.ChatBackups
import app.nicecard.tavern.ChatChapter
import app.nicecard.tavern.ChatExportFormat
import app.nicecard.tavern.ChatExports
import app.nicecard.tavern.ChatGeneration
import app.nicecard.tavern.ChatImage
import app.nicecard.tavern.ReplySpeech
import app.nicecard.tavern.SpeechIssue
import app.nicecard.tavern.ChatPreviewAction
import app.nicecard.tavern.ChatReadingPosition
import app.nicecard.tavern.SearchableChatMessage
import app.nicecard.tavern.ChatTurn
import app.nicecard.tavern.SavedMessageTranslation
import app.nicecard.tavern.versionsAt
import app.nicecard.tavern.canUseForChapterRecap
import app.nicecard.tavern.chapterEndIndex
import app.nicecard.tavern.chapterTurns
import app.nicecard.tavern.chatPreviewActions
import app.nicecard.tavern.LoreActivation
import app.nicecard.tavern.ConnectionInputError
import app.nicecard.tavern.ConnectionTest
import app.nicecard.tavern.HistoryLength
import app.nicecard.tavern.WorldBookImportResult
import app.nicecard.tavern.DeepSeekThinking
import app.nicecard.tavern.CharacterNote
import app.nicecard.tavern.LoreRole
import app.nicecard.tavern.LoreSecondaryRule
import app.nicecard.tavern.LoreSource
import app.nicecard.tavern.LoreSpeakerFilter
import app.nicecard.tavern.LoreSpeakerMode
import app.nicecard.tavern.MAX_CHAT_DRAFT_LENGTH
import app.nicecard.tavern.MAX_CONVERSATION_MEMORY_LENGTH
import app.nicecard.tavern.MAX_MEMORY_SOURCE_LENGTH
import app.nicecard.tavern.MAX_CONVERSATION_TITLE_LENGTH
import app.nicecard.tavern.MAX_REPLY_INSTRUCTIONS_LENGTH
import app.nicecard.tavern.ModelCatalog
import app.nicecard.tavern.ModelPreset
import app.nicecard.tavern.ModelConnection
import app.nicecard.tavern.OpeningChatSettings
import app.nicecard.tavern.OpeningTemplateSummary
import app.nicecard.tavern.openingWorldBooks
import app.nicecard.tavern.ModelEndpoint
import app.nicecard.tavern.UserRole
import app.nicecard.tavern.SillyTavernExportOptions
import app.nicecard.tavern.WorldInfo
import app.nicecard.tavern.cleanConversationTitle
import app.nicecard.tavern.conversationGroupNames
import app.nicecard.tavern.conversationSearchCandidates
import app.nicecard.tavern.ConversationSearchScope
import app.nicecard.tavern.matchesConversationGroup
import app.nicecard.tavern.chatDraftWithQuote
import app.nicecard.tavern.memoryDraftWithMessages
import app.nicecard.tavern.recentReplySpeakers
import app.nicecard.tavern.historicalSpeakerNames
import app.nicecard.tavern.LibraryCharacter
import app.nicecard.tavern.ui.CharacterOpenings
import app.nicecard.tavern.ui.AuthorNoteDialog
import app.nicecard.tavern.ui.AuthorNoteLabels
import app.nicecard.tavern.ui.ChatPromptOverridesDialog
import app.nicecard.tavern.ui.ChatPromptOverridesLabels
import app.nicecard.tavern.ui.ArchiveMoveSnackbar
import app.nicecard.tavern.ui.ChatComposer
import app.nicecard.tavern.ui.DraftEditorLabels
import app.nicecard.tavern.ui.SpeakerMentionControls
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
import app.nicecard.tavern.ReplyRoundSpeaker
import app.nicecard.tavern.chooseReplyRound
import app.nicecard.tavern.replyRoundRequest
import app.nicecard.tavern.ui.ReplyRoundDialog
import app.nicecard.tavern.ui.ReplyRoundLabels
import app.nicecard.tavern.ui.PausedReplyRound
import app.nicecard.tavern.ui.PausedReplyRoundLabels
import app.nicecard.tavern.ui.SavedReplyRoundAction
import app.nicecard.tavern.replyRoundOptions
import app.nicecard.tavern.ui.ChatHeaderActions
import app.nicecard.tavern.ui.ChatImportShortcut
import app.nicecard.tavern.ui.ChatHeaderIdentity
import app.nicecard.tavern.ui.ConversationSearchBar
import app.nicecard.tavern.ui.TavernShapes
import app.nicecard.tavern.ui.tavernColorScheme
import app.nicecard.tavern.ui.ChatHeaderBranchPicker
import app.nicecard.tavern.ui.ChatHistory
import app.nicecard.tavern.ui.BackgroundReplyButton
import app.nicecard.tavern.ui.CompactChatHeight
import app.nicecard.tavern.ui.StreamingReply
import app.nicecard.tavern.ui.StreamingReplyKey
import app.nicecard.tavern.ui.rememberChatDisplayState
import app.nicecard.tavern.ChatImportIssue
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
import app.nicecard.tavern.ui.ChatboxExportLabels
import app.nicecard.tavern.ui.LibraryExportDialog
import app.nicecard.tavern.ui.BackgroundLibraryRestore
import app.nicecard.tavern.ui.BackupChatPreviewLabels
import app.nicecard.tavern.ui.BackupChatSelection
import app.nicecard.tavern.ui.BackupLibraryItemLabels
import app.nicecard.tavern.ui.BackupLibraryItems
import app.nicecard.tavern.ui.BackupVersionExport
import app.nicecard.tavern.LibraryBackupOverview
import app.nicecard.tavern.LibraryExportSubset
import app.nicecard.tavern.LibraryItemKind
import app.nicecard.tavern.ui.FileProgressLabel
import app.nicecard.tavern.ui.LibraryExportLabels
import app.nicecard.tavern.ui.LibraryExportRequest
import app.nicecard.tavern.ui.LibraryRestoreDialog
import app.nicecard.tavern.ui.LocalBackupDialog
import app.nicecard.tavern.ui.LocalBackupLabels
import app.nicecard.tavern.LOCAL_BACKUP_RETENTION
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
import app.nicecard.tavern.ui.ReadingSettingsHost
import app.nicecard.tavern.ui.LocalTavernReduceMotion
import app.nicecard.tavern.ui.dialogEntrance
import app.nicecard.tavern.ui.screenEntrance
import app.nicecard.tavern.ui.ReadingSettingsLabels
import app.nicecard.tavern.ui.captureReadingPosition
import app.nicecard.tavern.ui.keepReadingAfterDeletingMessages
import app.nicecard.tavern.ui.RegisterChatFindShortcut
import app.nicecard.tavern.ui.MessageSearchExcerpt
import app.nicecard.tavern.ui.conversationMessageMatches
import app.nicecard.tavern.ui.ChatMessageSearchLabels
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
import app.nicecard.tavern.WorldBookTrial
import app.nicecard.tavern.ui.WorldInfoDialog
import app.nicecard.tavern.ui.WorldInfoBulkLabels
import app.nicecard.tavern.LoreTrialEditTarget
import app.nicecard.tavern.LoreTrialExclusion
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.awt.Frame
import java.awt.KeyboardFocusManager
import java.awt.Window
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.io.File
import java.nio.file.Path
import java.text.DateFormat
import java.util.UUID
import java.text.NumberFormat
import javax.swing.JFileChooser
import javax.swing.JOptionPane
import javax.swing.filechooser.FileNameExtensionFilter

fun main(args: Array<String>) {
    // Reuse the installed library under the previous application name.
    val installedLibrary = Path.of(
        System.getProperty("user.home"), "Library", "Application Support", "NiceCard Tavern", "conversations",
    )
    val preview = LocalDesktopPreview.fromArguments(args, installedLibrary)
    if (preview == null) {
        launchTavern(installedLibrary, DESKTOP_KEYCHAIN_SERVICE)
    } else if (!preview.run { launchTavern(preview.library, preview.keychainService, localPreview = true) }) {
        System.err.println("This local preview is already running.")
    }
}

private fun launchTavern(library: Path, keychainService: String, localPreview: Boolean = false) = application {
    val scope = rememberCoroutineScope()
    val storage = remember { DesktopStorage(library, keychainService) }
    val reading = remember(storage) { storage.loadReadingPreferences() }
    val tavern = remember(storage) { DesktopTavern(scope, storage, MacConnectionStore(keychainService)) }
    LaunchedEffect(tavern) {
        while (true) {
            tavern.checkLocalBackups()
            delay(15 * 60 * 1000L)
        }
    }
    DisposableEffect(tavern) {
        val desktop = if (Desktop.isDesktopSupported()) Desktop.getDesktop() else null
        val quitEvents = desktop?.takeIf { it.isSupported(Desktop.Action.APP_QUIT_HANDLER) }
        quitEvents?.setQuitHandler { _, response ->
            scope.launch {
                if (tavern.prepareToClose()) response.performQuit() else response.cancelQuit()
            }
        }
        onDispose { quitEvents?.setQuitHandler(null) }
    }
    val findShortcut = remember { ChatFindShortcut() }
    Window(
        onCloseRequest = { scope.launch { if (tavern.prepareToClose()) exitApplication() } },
        title = if (localPreview) tr("RoleCard Tavern · Local Preview", "罗卡 · 本地预览")
            else tr("RoleCard Tavern", "罗卡"),
        state = rememberWindowState(width = 1040.dp, height = 720.dp),
        onPreviewKeyEvent = { event ->
            event.type == KeyEventType.KeyDown && event.key == Key.F &&
                (event.isMetaPressed xor event.isCtrlPressed) && !event.isShiftPressed && !event.isAltPressed &&
                findShortcut.invoke()
        },
    ) {
        val display = rememberChatDisplayState(
            tavern.state.collectAsState(),
            screenState = { it.copy(partial = it.partial?.let { "" }) },
            replyText = { if (it.replyingHere) it.partial.orEmpty() else "" },
        )
        val state by display.screen
        val palette = tavernColorScheme()
        MaterialTheme(colorScheme = palette, shapes = TavernShapes) {
            Surface(Modifier.fillMaxSize(), color = palette.background, contentColor = palette.onSurface) {
                ReadingSettingsHost(
                    initial = reading,
                    labels = ReadingSettingsLabels(
                        title = tr("Reading settings", "阅读设置"),
                        size = tr("Message text size", "消息字号"),
                        defaultSize = tr("Default", "默认"),
                        large = tr("Large", "大"),
                        extraLarge = tr("Extra large", "特大"),
                        spacing = tr("Line spacing", "行距"),
                        standard = tr("Standard", "标准"),
                        roomy = tr("Roomy", "宽松"),
                        preview = tr("Preview", "预览"),
                        sample = tr(
                            "Rain tapped on the window. The lighthouse was still lit, so the traveler decided to wait until the tide fell before walking back along the pier.",
                            "雨敲打着窗户，灯塔依然亮着。旅人决定等潮水退去，再沿着码头往回走。",
                        ),
                        save = tr("Save", "保存"),
                        cancel = tr("Cancel", "取消"),
                        saveError = tr("Couldn’t save reading settings. Try again.", "无法保存阅读设置，请重试。"),
                    ),
                    save = { preferences ->
                        withContext(Dispatchers.IO) { storage.saveReadingPreferences(preferences) }
                    },
                ) {
                    CompositionLocalProvider(LocalTavernReduceMotion provides rememberMacReduceMotion(window)) {
                        TavernWindow(tavern, state, display.replyText, findShortcut)
                    }
                }
            }
        }
    }
}

@Composable
private fun RenameChatDialog(title: String, dismiss: () -> Unit, save: (String) -> Unit) {
    EditChatLabelDialog(
        initialValue = title,
        heading = tr("Rename chat", "重命名会话"),
        fieldLabel = tr("Chat title", "会话标题"),
        saveLabel = tr("Save", "保存"),
        dismissLabel = tr("Cancel", "取消"),
        onDismiss = dismiss,
        onSave = save,
    )
}

@Composable
private fun LibraryRestoreStatus(state: DesktopState, tavern: DesktopTavern) {
    val preview = state.libraryRestore ?: return
    if (!state.libraryRestoreHidden) return
    BackgroundLibraryRestore(
        label = when {
            state.libraryRestoreFailed -> tr("Review failed restore", "查看恢复失败原因")
            !state.restoringLibrary -> tr("Retry backup restore", "重试备份恢复")
            preview.migration == null -> tr("Restoring backup…", "正在恢复备份…")
            else -> tr("Importing backup…", "正在导入备份…")
        },
        restoring = state.restoringLibrary,
        open = { tavern.showLibraryRestore(true) },
    )
}

@Composable
private fun TavernWindow(
    tavern: DesktopTavern,
    state: DesktopState,
    replyText: State<String>,
    findShortcut: ChatFindShortcut,
) {
    var characterLibraryOpen by remember { mutableStateOf(false) }
    var savedWorldBooksOpen by remember { mutableStateOf(false) }
    var newGroupOpen by remember { mutableStateOf(false) }
    var freeSetupOpen by remember { mutableStateOf(false) }
    val closeGroup = {
        newGroupOpen = false
        tavern.chooseGroupOpeningSettings(null)
    }
    var libraryExportOpen by remember { mutableStateOf(false) }
    var localBackupsOpen by remember { mutableStateOf(false) }
    var batchArchiveDestination by remember { mutableStateOf<Boolean?>(null) }
    var batchArchiveError by remember { mutableStateOf<String?>(null) }
    var showList by remember { mutableStateOf(true) }
    var renameId by remember { mutableStateOf<UUID?>(null) }
    var moveToGroupId by remember { mutableStateOf<UUID?>(null) }
    var groupToolsOpen by remember { mutableStateOf(false) }
    var groupFilter by remember { mutableStateOf<String?>(null) }
    val groups = remember(state.sessions) { conversationGroupNames(state.sessions.map(SessionSummary::chatGroup)) }
    val selectedGroup = groupFilter?.takeIf { it.isEmpty() || groups.any { group -> matchesConversationGroup(group, it) } }
    LaunchedEffect(groupFilter, selectedGroup) {
        if (groupFilter != selectedGroup) groupFilter = selectedGroup
    }
    val groupLabels = chatGroupLabels()
    var search by remember { mutableStateOf("") }
    var searchScope by remember { mutableStateOf(ConversationSearchScope.All) }
    var archivedOnly by remember { mutableStateOf(false) }
    var draftsOnly by remember { mutableStateOf(false) }
    var readingOnly by remember { mutableStateOf(false) }
    val readingIds = remember(state.sessions) { state.sessions.mapTo(mutableSetOf(), SessionSummary::id) }
    val readingChats = rememberChatsWithReadingPositions(
        readingIds, state.active?.summary?.id, state.active?.validReadingPosition != null, tavern::chatsWithReadingPositions,
    )
    var matchesChatId by remember { mutableStateOf<UUID?>(null) }
    val term = search.trim()
    val searching = term.isNotEmpty() || searchScope.bookmarkedOnly
    val scopedChats = remember(state.sessions, archivedOnly, searching, selectedGroup) {
        conversationSearchCandidates(
            state.sessions, archivedOnly, searching, SessionSummary::isArchived, SessionSummary::isPinned,
        ).filter { matchesConversationGroup(it.chatGroup, selectedGroup) }
    }
    val conversations = remember(scopedChats, draftsOnly, state.draftChats, readingOnly, readingChats) {
        if (!draftsOnly && !readingOnly) scopedChats
        else scopedChats.filter { (!draftsOnly || it.id in state.draftChats) && (!readingOnly || it.id in readingChats) }
    }
    val ids = remember(conversations) { conversations.map { it.id } }
    val results = conversationMessageMatches(term, searchScope, ids, conversations, tavern::findConversationMessages)
    val messageMatches = results?.getOrNull().orEmpty()
    val matching = remember(conversations, messageMatches, term, searchScope) {
        conversations.filter { searchScope.matches(sessionTitle(it), term, it.id in messageMatches) }
    }
    val filtering = searching || selectedGroup != null || draftsOnly || readingOnly
    val conversationList = key(term, searchScope, archivedOnly, selectedGroup, draftsOnly, readingOnly) { rememberLazyListState() }
    var showCreateCharacter by remember { mutableStateOf(false) }
    var recentMigratedChatsOpen by remember { mutableStateOf(false) }
    val recentMigratedChats = remember(state.sessions, state.lastMigratedChatIds) {
        state.sessions.filter { it.id in state.lastMigratedChatIds }
    }
    val latestMigratedChats by rememberUpdatedState(recentMigratedChats)
    val recentMigratedChatsTitle = tr("Recent imports and restores", "最近导入与恢复")
    val openChatLabel = tr("Open chat", "打开会话")
    val viewChatsLabel = tr("View chats", "查看会话")
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(state.fileNotice) {
        state.fileNotice?.let {
            snackbar.showSnackbar(it)
            tavern.dismissFileNotice()
        }
    }
    LaunchedEffect(state.libraryRestoreNotice, state.lastMigratedChatIds) {
        state.libraryRestoreNotice?.let { notice ->
            val label = when {
                notice.libraryItemsOnly && notice.fromSillyTavern -> tr("Library items imported.", "资料已导入。")
                notice.libraryItemsOnly -> tr("Library items restored.", "资料已恢复。")
                notice.source == ChatMigrationSource.Chatbox -> tr("Chatbox chats imported.", "已导入 Chatbox 会话。")
                notice.fromSillyTavern -> tr("SillyTavern backup imported.", "已导入酒馆备份。")
                else -> tr("Backup restored.", "备份已恢复。")
            }
            val hasChats = notice.addsChats && recentMigratedChats.isNotEmpty()
            val onlyChatId = recentMigratedChats.singleOrNull()?.id?.takeIf { state.lastMigratedChatIds.size == 1 }
            val action = snackbar.showSnackbar(
                message = label,
                actionLabel = (if (onlyChatId != null) openChatLabel else viewChatsLabel).takeIf { hasChats },
                withDismissAction = hasChats,
                duration = if (hasChats) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            if (action == SnackbarResult.ActionPerformed) {
                if (onlyChatId != null && latestMigratedChats.any { it.id == onlyChatId } && tavern.open(onlyChatId) != null) {
                    characterLibraryOpen = false
                } else recentMigratedChatsOpen = true
            }
            tavern.dismissLibraryRestoreNotice()
        }
    }
    state.archiveMove?.let { move ->
        ArchiveMoveSnackbar(
            move = move,
            snackbar = snackbar,
            message = when {
                move.archived && move.chatIds.size == 1 -> tr("Chat archived.", "会话已归档。")
                move.archived -> tr("Chats archived.", "选中的会话已归档。")
                move.chatIds.size == 1 -> tr("Chat restored to the list.", "会话已移回列表。")
                else -> tr("Chats moved to the list.", "选中的会话已移回列表。")
            },
            undoLabel = tr("Undo", "撤销"),
            enabled = state.canModifyChats,
            undo = { tavern.undoArchiveMove(it) },
            dismiss = tavern::dismissArchiveMove,
        )
    }
    val libraryInputError = state.feedback in listOf(pasteCardError(), cardDownloadError(), downloadedCardError())
    val scope = rememberCoroutineScope()
    val copy: (String) -> Unit = { text ->
        val success = runCatching {
            Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
        }.isSuccess
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(
                if (success) tr("Copied to clipboard.", "已复制到剪贴板。")
                else tr("Couldn’t copy to the clipboard.", "无法复制到剪贴板。"),
            )
        }
    }
    fun exportLibrary(request: LibraryExportRequest) {
        libraryExportOpen = false
        saveLibraryExport(tavern, request)
    }
    val interactive = state.canModifyChats
    val active = state.active
    val resumeChat = remember(state.sessions, state.lastOpenedChatId) {
        chatToResume(state.sessions, state.lastOpenedChatId, SessionSummary::id, SessionSummary::isArchived, SessionSummary::updatedAt)
    }.takeUnless { filtering || archivedOnly }
    val resume: @Composable (Modifier) -> Unit = { modifier ->
        if (resumeChat != null) ResumeChatShortcut(
            tr("Continue chat", "继续聊天"), sessionTitle(resumeChat), state.canSwitchChats,
            open = {
                if (active?.summary?.id == resumeChat.id) showList = false else tavern.open(resumeChat.id)
            },
            modifier = modifier,
        )
    }
    val replyContinuationStatus = state.feedback?.takeIf {
        active != null && it in listOf(
            stoppedReplySaved(), interruptedReplySaved(), recoveredReply(), rateLimitError(replySaved = true),
            outputLimitedReplySaved(), outputLimitedReplySaved(roundStopped = true),
        )
    }
    val conversationFeedback = state.feedback?.takeUnless { it == replyContinuationStatus }
    LaunchedEffect(active?.summary?.id) {
        if (active != null) {
            showList = false
            showCreateCharacter = false
        }
        if (archivedOnly && active?.summary?.isArchived == false) {
            archivedOnly = false
            search = ""
        }
    }
    fun showNewChat() {
        showList = false
        if (archivedOnly) search = ""
        archivedOnly = false
    }
    val startChat: () -> Unit = { showNewChat(); tavern.newChat() }
    var templatesOpen by remember { mutableStateOf(false) }
    var templateShortcut by remember { mutableStateOf<OpeningTemplateSummary?>(null) }
    val emptyHome = state.sessions.isEmpty()
    val hasLibraryItems = state.hasSavedCharacters || state.savedUserRoles.isNotEmpty() ||
        state.hasSavedGenerationPresets || state.hasSavedWorldBooks || state.savedQuickPhrases.isNotEmpty() ||
        state.hasSavedOpeningTemplates
    val importCard = ConversationMenuAction(tr("Import character card", "导入角色卡")) {
        chooseFile(tr("Import character card", "导入角色卡"), characterCardFilter())?.let {
            showNewChat()
            tavern.importCard(it)
        }
    }
    val importHistory: () -> Unit = {
        val files = choosePaths(
            tr("Import chats", "导入聊天"),
            FileNameExtensionFilter(tr("Chat files (ZIP, JSONL)", "聊天文件（ZIP、JSONL）"), "zip", "jsonl"),
            multiple = true,
        )
        tavern.importConversations(files, reviewBeforeImport = true) {
            search = ""
            showNewChat()
        }
    }
    val openingActions = buildList {
        add(ConversationMenuAction(tr("Set up free chat", "设置自由聊天")) {
            tavern.chooseFreeOpeningSettings(null)
            freeSetupOpen = true
        })
        add(importCard)
        add(ConversationMenuAction(tr("New group chat", "新建群聊")) {
            tavern.chooseGroupOpeningSettings(null)
            newGroupOpen = true
        })
        add(ConversationMenuAction(tr("Create character", "创建角色")) { showCreateCharacter = true })
        if (state.hasSavedOpeningTemplates) {
            add(ConversationMenuAction(tr("Start from a template", "从模板开聊")) { templatesOpen = true })
        }
    }
    var aboutOpen by remember { mutableStateOf(false) }
    val version = remember {
        val name = System.getProperty("rolecard.version") ?: return@remember null
        val build = System.getProperty("rolecard.build") ?: return@remember null
        AppVersion(name, build)
    }
    val about = version?.let { AboutAction(tr("About RoleCard Tavern", "关于罗卡"), it) { aboutOpen = true } }
    if (aboutOpen && about != null) {
        AlertDialog(
            onDismissRequest = { aboutOpen = false },
            modifier = Modifier.dialogEntrance(),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            title = { Text(about.title) },
            text = { VersionDetails(about.version, tr("Version", "版本号"), tr("Build", "构建号")) },
            confirmButton = {
                TextButton(onClick = {
                    aboutOpen = false
                    copy("RoleCard Tavern · macOS ${about.version.name} (build ${about.version.build})")
                }) { Text(tr("Copy version info", "复制版本信息")) }
            },
            dismissButton = { TextButton(onClick = { aboutOpen = false }) { Text(tr("Close", "关闭")) } },
        )
    }
    val listActions = buildList {
        if (recentMigratedChats.isNotEmpty()) add(ConversationMenuAction(recentMigratedChatsTitle) { recentMigratedChatsOpen = true })
        add(ConversationMenuAction(tr("Saved world books", "已保存的世界书")) { savedWorldBooksOpen = true })
        if (!emptyHome || hasLibraryItems) {
            add(ConversationMenuAction(tr("Export library backup", "导出资料库备份")) {
                if (emptyHome) exportLibrary(LibraryExportRequest(libraryItemsOnly = true)) else libraryExportOpen = true
            })
        }
        add(ConversationMenuAction(tr("Encrypted backups", "加密备份")) { localBackupsOpen = true })
        if (results?.isSuccess == true && matching.any { it.isArchived == archivedOnly }) {
            val title = if (archivedOnly) tr("Move chats to list", "批量移回") else tr("Archive chats", "批量归档")
            add(ConversationMenuAction(title) {
                batchArchiveError = null
                batchArchiveDestination = !archivedOnly
            })
        }
    }
    val firstConnection = remember(state.configuring) {
        state.configuring && state.profiles.entries.isEmpty()
    }
    if (firstConnection) {
        ConnectionSettings(tavern, state, firstConnection = true)
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 720.dp
        val compactChatHeight = maxHeight < CompactChatHeight
        Row(Modifier.fillMaxSize()) {
            if (wide || showList || active == null) {
                Column(
                    (if (wide) Modifier.width(280.dp) else Modifier.weight(1f).screenEntrance(Unit))
                        .fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            tr("RoleCard Tavern", "罗卡"),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Serif),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        NewChatActions(
                            startLabel = tr("New chat", "开始聊天"),
                            optionsLabel = tr("New chat options", "开聊选项"),
                            enabled = interactive,
                            start = startChat,
                            actions = openingActions,
                            compact = true,
                        )
                        ConversationOverflowMenu(
                            description = tr("More chat actions", "更多会话操作"),
                            enabled = interactive,
                            actions = listActions,
                            about = about,
                            actionModifier = Modifier.size(36.dp),
                        )
                    }
                    if (!wide) state.replyChat?.let { chat ->
                        BackgroundReplyButton(
                            backgroundReplyLabel(chat), state.canSwitchChats,
                            { showList = false; tavern.open(chat.summary.id) },
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            tr("Chats", "会话"),
                            Modifier.weight(1f).padding(start = 8.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(
                            onClick = { characterLibraryOpen = true },
                            enabled = interactive,
                            modifier = Modifier.heightIn(min = 36.dp),
                        ) { Text(tr("Characters", "角色库")) }
                        if (characterLibraryOpen) CharacterLibraryPicker(
                            labels = CharacterLibraryLabels(
                                title = tr("Characters", "角色库"),
                                list = characterListLabels(),
                                close = tr("Close", "关闭"),
                                importCard = tr("Import cards", "导入卡片"),
                                importFiles = tr("Import from files", "从文件导入"),
                                pasteCard = tr("Paste card JSON", "粘贴角色卡 JSON"),
                                cardLink = CardLinkLabels(
                                    title = tr("Import from link", "从链接导入"),
                                    field = tr("HTTPS link", "HTTPS 链接"),
                                    hint = tr("Use a direct link to a PNG, JSON, or CHARX card.", "请使用 PNG、JSON 或 CHARX 角色卡的直链。"),
                                    invalid = tr("Enter a complete HTTPS link.", "请输入完整的 HTTPS 链接。"),
                                    download = tr("Download and preview", "下载并预览"),
                                    downloading = tr("Downloading card…", "正在下载角色卡…"),
                                ),
                                importHistory = tr("Import SillyTavern chat", "导入酒馆聊天"),
                                chatHistory = tr("Chat history", "会话记录"),
                                resumeChat = tr("Resume", "续聊"),
                                resumeChatWith = { name -> tr("Resume chat with $name", "继续与「$name」的会话") },
                                setUpChat = tr("Set up new chat", "设置后开聊"),
                                chatsWith = { tr("Chats with $it", "与${it}的会话") },
                                noChats = tr("No chats use this card yet.", "还没有使用这张卡片的会话。"),
                                importing = tr("Importing cards…", "正在导入卡片…"),
                                addedCards = tr("Added character cards", "本次新增的角色卡"),
                                viewAddedCards = tr("View added cards", "查看本次新增"),
                                backToAllCards = tr("Back to all cards", "返回全部角色卡"),
                                savedRoles = tr("Saved roles", "常用身份"),
                                exportCard = tr("Export character card", "导出角色卡"),
                                saveCard = tr("Save character to library", "保存角色到角色库"),
                                addFavorite = tr("Favorite character", "收藏角色"),
                                removeFavorite = tr("Remove from favorites", "取消收藏"),
                                setPortrait = tr("Set portrait", "设置头像"),
                                worldInfo = tr("Card world info", "卡内世界书"),
                                worldInfoScope = tr(
                                    "Changes apply to this saved card and new chats started with it.",
                                    "改动会保存到这张角色卡，并用于以它开启的新会话。",
                                ),
                                worldInfoSaveError = embeddedWorldInfoSaveError(),
                                cardActions = { name -> tr("Card actions for $name", "$name 的卡片操作") },
                                remove = tr("Remove", "移除"),
                                confirmRemove = tr("Remove this saved character?", "移除已保存的角色？"),
                                removeMessage = tr("This removes the saved card from the library. Existing chats keep their own cards.",
                                    "这会从角色库移除已保存的角色卡。已有会话保留各自的角色卡。"),
                                cancel = tr("Cancel", "取消"),
                            ),
                            creationLabels = characterLabels(editing = false).copy(confirm = tr("Save", "保存")),
                            editLabels = characterLabels(editing = true).copy(hint = tr(
                                "Save changes to the library card. New chats started from it use these settings.",
                                "改动保存到角色库。从这张卡开启的新会话会使用新设定。",
                            )),
                            enabled = interactive,
                            revision = state.characterLibraryRevision,
                            importing = state.cardImport == CardImportStatus.Importing,
                            addedCardIds = state.lastAddedCharacterIds,
                            transferNotice = (state.cardImport as? CardImportStatus.Complete)?.let {
                                tr(
                                    "Added ${it.added} · Duplicates ${it.duplicates} · Failed ${it.failed}",
                                    "新增 ${it.added} 张 · 重复 ${it.duplicates} 张 · 失败 ${it.failed} 张",
                                )
                            } ?: state.feedback?.takeIf {
                                it == libraryCardSaved() || it == libraryCardExported() || it == libraryPortraitSaved()
                            },
                            transferError = state.feedback?.takeIf {
                                it == libraryCardImportError() || it == libraryCardExportError() ||
                                    it == libraryCardSaveError() || it == libraryPortraitError() ||
                                    it == sillyTavernHistoryImportError() || it == pasteCardError() ||
                                    it == libraryCardFavoriteError()
                            },
                            linkError = state.feedback?.takeIf { it == cardDownloadError() || it == downloadedCardError() },
                            creationError = state.feedback?.takeIf { it == characterCreateError() },
                            editError = state.feedback?.takeIf { it == characterEditError() },
                            infoLabels = characterCardInfoLabels(),
                            language = java.util.Locale.getDefault().language,
                            load = tavern::listCharacters,
                            loadCard = tavern::loadLibraryCard,
                            loadPortrait = { character -> tavern.readLibraryPortrait(character)?.let(::decodeCardPortrait) },
                            loadEditor = tavern::loadLibraryCharacterEditor,
                            editLore = tavern::editLibraryLore,
                            worldLabels = { worldInfoLabels() },
                            sourceLabel = { librarySourceLabel(it) },
                            describeChat = { libraryChatSummary(it) },
                            historySearch = ChatPickerSearch(
                                label = tr("Search chat titles", "搜索会话标题"),
                                clear = tr("Clear", "清除"),
                                noMatches = tr("No matching chats. Try another word or phrase.", "没有匹配的会话，可以换个关键词。"),
                                title = ::sessionTitle,
                                itemKey = { it.id.toString() },
                            ),
                            openChat = {
                                showList = false
                                tavern.open(it.id)
                            },
                            select = { tavern.newChatWithCharacter(it) },
                            setUpChat = { tavern.newChatWithCharacter(it, showSetup = true) },
                            importCard = {
                                tavern.importLibraryCards(
                                    choosePaths(tr("Import character cards", "导入角色卡"), characterCardFilter(), multiple = true),
                                )
                            },
                            pasteCard = { onPreview ->
                                val text = runCatching {
                                    Toolkit.getDefaultToolkit().systemClipboard.getData(DataFlavor.stringFlavor) as? String
                                }.getOrNull()
                                tavern.pasteCard(text, onPreview)
                            },
                            downloadCard = tavern::downloadCard,
                            importHistory = { character, onOpened ->
                                val files = choosePaths(
                                    tr("Import SillyTavern chat", "导入酒馆聊天"), sillyTavernHistoryFilter(), multiple = true,
                                )
                                tavern.importLibraryHistories(files, character, reviewBeforeImport = true) {
                                    onOpened()
                                    showNewChat()
                                }
                            },
                            exportCard = { character ->
                                val extension = character.format.extension
                                val filter = FileNameExtensionFilter(tr("Character card", "角色卡"), extension)
                                chooseFile(tr("Export character card", "导出角色卡"), filter, "nicecard-character.$extension")
                                    ?.let { tavern.exportLibraryCard(it, character) }
                            },
                            saveRecentCard = tavern::saveRecentLibraryCharacter,
                            setFavorite = tavern::setLibraryCharacterFavorite,
                            setPortrait = { character ->
                                chooseFile(
                                    tr("Set portrait", "设置头像"),
                                    FileNameExtensionFilter(tr("Images (PNG, JPEG)", "图片（PNG、JPEG）"), "png", "jpg", "jpeg"),
                                )?.let { tavern.setLibraryPortrait(character, it) }
                            },
                            createCard = tavern::saveNewLibraryCharacter,
                            editCard = tavern::editSavedLibraryCharacter,
                            remove = tavern::removeSavedCharacter,
                            manageRoles = { close ->
                                SavedRolesDialog(
                                    labels = SavedRolesLabels(
                                        create = tr("New role", "新建身份"),
                                        edit = tr("Edit role", "编辑身份"),
                                        empty = tr("Save a name and description to reuse in character chats.", "保存称呼和描述，开始角色会话时可以直接选用。"),
                                        close = tr("Back", "返回"),
                                        defaultRole = tr("Default for new chats", "新会话默认身份"),
                                        setDefault = tr("Set as default for new chats", "设为新会话默认"),
                                        clearDefault = tr("Clear default", "取消默认身份"),
                                    ),
                                    editorLabels = userRoleLabels(editingPreset = true),
                                    library = state.userRoleLibrary,
                                    saving = state.busy,
                                    error = state.feedback?.takeIf { it == savedRolesError() },
                                    close = close,
                                    save = tavern::saveUserRole,
                                    remove = tavern::removeUserRole,
                                    setDefault = tavern::setDefaultUserRole,
                                )
                            },
                            close = { characterLibraryOpen = false },
                        )
                    }
                    if (emptyHome) {
                        OutlinedButton(
                            onClick = importCard.select,
                            enabled = interactive,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) { Text(importCard.title) }
                    }
                    ChatImportShortcut(
                        label = tr("Import chats", "导入聊天"),
                        supportedSources = tr("Chatbox, SillyTavern, RoleCard backups", "Chatbox、SillyTavern、罗卡备份"),
                        enabled = interactive,
                        open = importHistory,
                    )
                    if (!wide && resumeChat != null &&
                        resumeChat.id != matching.firstOrNull()?.id && resumeChat.id != state.replyChat?.summary?.id
                    ) resume(Modifier)
                    if (!filtering && !archivedOnly) OpeningTemplateShortcuts(
                        templates = state.openingTemplates,
                        label = tr("Pinned templates", "置顶模板"),
                        enabled = interactive && templateShortcut == null,
                        select = { templateShortcut = it },
                    )
                    LibraryRestoreStatus(state, tavern)
                    if (state.exporting) FileProgressLabel(tr("Exporting…", "正在导出…"))
                    if (!wide && state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    HorizontalDivider()
                    if (state.sessions.isNotEmpty()) {
                        val filters = listOf(searchScope != ConversationSearchScope.All, selectedGroup != null, archivedOnly, draftsOnly, readingOnly).count { it }
                        ConversationSearchBar(
                            query = search,
                            changeQuery = { search = it },
                            searchLabel = tr("Search chats and messages", "搜索会话和消息"),
                            clearLabel = tr("Clear", "清除"),
                            filterLabel = if (filters == 0) tr("Filters", "筛选") else tr("Filters ($filters)", "筛选（$filters）"),
                            selectedCount = filters,
                            showSearch = !archivedOnly || state.sessions.any { it.isArchived },
                            compact = true,
                        ) {
                            ConversationSearchScopePicker(
                                scope = searchScope,
                                hasQuery = term.isNotEmpty(),
                                label = tr("Search in", "搜索范围"),
                                name = {
                                    when (it) {
                                        ConversationSearchScope.All -> tr("Titles and messages", "标题和正文")
                                        ConversationSearchScope.Titles -> tr("Chat titles", "会话标题")
                                        ConversationSearchScope.Messages -> tr("Message text", "消息正文")
                                        ConversationSearchScope.Bookmarks -> tr("Bookmarked messages", "收藏消息")
                                    }
                                },
                                enabled = state.canSwitchChats,
                                choose = { searchScope = it },
                            )
                            ChatGroupFilter(
                                selectedGroup, groupLabels, interactive,
                            ) { groupToolsOpen = true }
                            if (archivedOnly || state.sessions.any { it.isArchived }) FilterChip(
                                selected = archivedOnly,
                                onClick = { archivedOnly = !archivedOnly; search = "" },
                                label = { Text(tr("Archived", "已归档")) },
                                enabled = state.canSwitchChats,
                            )
                            if (draftsOnly || scopedChats.any { it.id in state.draftChats }) FilterChip(
                                selected = draftsOnly,
                                onClick = { draftsOnly = !draftsOnly },
                                label = { Text(tr("Has draft", "有草稿")) },
                                enabled = state.canSwitchChats,
                            )
                            if (readingOnly || scopedChats.any { it.id in readingChats }) FilterChip(
                                selected = readingOnly,
                                onClick = { readingOnly = !readingOnly },
                                label = { Text(tr("Resume reading", "继续阅读")) },
                                enabled = state.canSwitchChats,
                            )
                        }
                    }
                    LazyColumn(
                        Modifier.weight(1f),
                        state = conversationList,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        if (results == null) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                        if (results?.isFailure == true) item {
                            Text(tr("Couldn’t search messages.", "无法搜索消息。"), color = MaterialTheme.colorScheme.error)
                        }
                        if (state.sessions.isNotEmpty() && matching.isEmpty() && results?.isSuccess == true) item {
                            val message = when {
                                readingOnly && conversations.isEmpty() ->
                                    tr("No chats with saved reading positions in this view.", "当前没有保存阅读位置的会话。")
                                draftsOnly && conversations.isEmpty() -> tr("No chats with drafts in this view.", "当前没有带草稿的会话。")
                                searchScope.bookmarkedOnly && term.isEmpty() ->
                                    tr("No bookmarked messages in this view.", "当前没有收藏消息。")
                                selectedGroup != null && !searching -> tr("No chats for this filter.", "当前分组筛选下没有会话。")
                                conversations.isNotEmpty() || selectedGroup != null ->
                                    tr("No matching chats. Try another word or phrase.", "没有匹配的会话，试试其他关键词。")
                                archivedOnly -> tr("No archived chats.", "还没有归档的会话。")
                                else -> tr("No chats in this list.", "会话列表为空。")
                            }
                            Text(
                                message,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        items(matching, key = { it.id }) { session ->
                            val messageMatch = messageMatches[session.id]
                            val title = sessionTitle(session)
                            DesktopConversationRow(
                                selected = session.id == active?.summary?.id,
                                enabled = state.canSwitchChats,
                                open = {
                                    if (session.id == active?.summary?.id) showList = false
                                    tavern.open(
                                        session.id, messageMatch?.messageIndex, term.takeIf { messageMatch != null },
                                        bookmarkedOnly = searchScope.bookmarkedOnly,
                                    )
                                },
                                actions = { actionModifier ->
                                    ConversationActionsMenu(
                                        description = tr("Chat actions for $title", "${title}的会话操作"),
                                        enabled = interactive,
                                        label = { chatOptionLabel(it, session) },
                                        onRename = { renameId = session.id },
                                        groupLabel = groupLabels.move,
                                        onMoveToGroup = { moveToGroupId = session.id },
                                        onTogglePin = { tavern.setPinned(!session.isPinned, session) },
                                        onToggleArchive = { tavern.setArchived(!session.isArchived, session) },
                                        matchingMessages = messageMatch?.let {
                                            val label = if (searchScope.bookmarkedOnly && term.isEmpty()) tr("Bookmarked messages", "已收藏的消息")
                                            else tr("View matching messages", "查看匹配消息")
                                            ConversationMenuAction(label) { matchesChatId = session.id }
                                        },
                                        actionModifier = actionModifier.size(36.dp),
                                    )
                                },
                            ) {
                                CharacterAvatar(title, imageKey = session.id, size = 30.dp) {
                                    tavern.readSessionPortrait(session.id)?.let(::decodeCardPortrait)
                                }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        title, style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    )
                                    if (session.id in state.draftChats) Text(
                                        tr("Has draft", "有草稿"),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    if (!readingOnly && session.id in readingChats) Text(
                                        tr("Reading position saved", "有阅读进度"),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    if (messageMatch != null) {
                                        MessageSearchExcerpt(messageMatch, emptyExcerpt = tr("Picture message", "图片消息"))
                                    } else if (readingOnly) {
                                        val position = active?.takeIf { it.summary.id == session.id }?.validReadingPosition
                                        ReadingPositionPreview(session.updatedAt, position?.messageKey, tr("Picture message", "图片消息")) {
                                            tavern.readingPositionExcerpt(session.id)
                                        }
                                    }
                                    if (selectedGroup == null) session.chatGroup?.let { group ->
                                        Text(
                                            groupLabels.entry(group),
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    val activity = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                                        .format(session.updatedAt)
                                    Text(
                                        when {
                                            session.isArchived && !archivedOnly -> tr("Archived · $activity", "已归档 · $activity")
                                            session.isPinned -> tr("Pinned · $activity", "已置顶 · $activity")
                                            else -> activity
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                    if (!wide && !state.configuring && !libraryInputError) conversationFeedback?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    DefaultModelPicker(
                        profiles = state.profiles,
                        settings = tr("Model connection", "模型连接"),
                        current = tr("Current", "当前"),
                        defaultLabel = tr("Default model", "默认模型"),
                        searchLabels = savedModelSearchLabels(),
                        enabled = interactive,
                        connectionName = { connectionName(it) },
                        select = tavern::selectDefaultModel,
                        openSettings = tavern::configure,
                    )
                }
            }
            if (wide) VerticalDivider()
            if (wide || (!showList && active != null)) {
                Box(
                    Modifier.weight(1f).fillMaxSize().screenEntrance(active?.summary?.id ?: Unit)
                        .padding(horizontal = 22.dp, vertical = if (compactChatHeight) 8.dp else 16.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Column(Modifier.widthIn(max = 800.dp).fillMaxSize()) {
                        if (active == null) {
                            val resumeInPane: (@Composable () -> Unit)? = if (resumeChat == null) null else {
                                { resume(Modifier.widthIn(max = 320.dp)) }
                            }
                            EmptyChat(emptyHome, startChat, interactive, resumeInPane)
                        } else {
                            key(active.summary.id) {
                                ChatPane(
                                    tavern, state, active, copy,
                                    replyText = replyText,
                                    findShortcut = findShortcut,
                                    back = if (wide) null else { { showList = true } },
                                    compactHeight = compactChatHeight,
                                    liveReplyContinuationStatus = replyContinuationStatus.takeUnless { state.configuring || libraryInputError },
                                )
                            }
                        }
                        if (!wide) LibraryRestoreStatus(state, tavern)
                        if (state.exporting && !wide) FileProgressLabel(tr("Exporting…", "正在导出…"))
                        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                        conversationFeedback?.takeUnless { state.configuring || libraryInputError }?.let {
                            Text(
                                it, Modifier.padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            if (active != null && interactive) {
                                val actions = chatPreviewActions(active.backup.turns, state.draft, state.draftImages)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (state.replyRetryAction?.previewAction in actions) TextButton(
                                        onClick = tavern::retryFailedReply,
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) { Text(tr("Retry reply", "重试回复")) }
                                    val changeModel = it == quotaError() || it == quotaError(replySaved = true) || it == imageInputError()
                                    val streamUnsupported = it == streamUnsupportedError()
                                    val canSwitchModel = state.hasAlternativeReplyModel &&
                                        (it == rateLimitError() || state.canRepairConnection && !changeModel && !streamUnsupported)
                                    if (canSwitchModel) TextButton(
                                        onClick = tavern::changeModelForReply,
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) { Text(tr("Switch model and retry", "换模型重试")) }
                                    if (state.canRepairConnection) {
                                        TextButton(
                                            onClick = if (changeModel) tavern::changeModelForReply else tavern::repairChatConnection,
                                            modifier = Modifier.heightIn(min = 48.dp),
                                        ) {
                                            Text(when {
                                                streamUnsupported -> tr("Use complete replies", "改用整段回复")
                                                it == modelUnavailableError() -> tr("Edit model ID", "修改模型 ID")
                                                changeModel -> tr("Change model connection", "更换模型连接")
                                                else -> tr("Fix model connection", "修复模型连接")
                                            })
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
    matchesChatId?.let { id ->
        conversations.firstOrNull { it.id == id && searching }?.let { session ->
            key(id, term, searchScope) {
                val you = tr("You", "你")
                val assistant = tr("Assistant", "助手")
                ConversationSearchMatchesDialog(
                    title = if (term.isEmpty()) tr("Bookmarked messages", "已收藏的消息") else tr("View matching messages", "查看匹配消息"),
                    conversation = sessionTitle(session),
                    noMatches = if (term.isEmpty()) tr("No bookmarked messages.", "还没有收藏消息。") else tr("No matching messages.", "没有匹配的消息。"),
                    emptyExcerpt = tr("Picture message", "图片消息"),
                    error = tr("Couldn’t search this chat.", "无法搜索此会话。"),
                    closeLabel = tr("Close", "关闭"),
                    load = { tavern.findConversationMessageMatches(id, term, searchScope.bookmarkedOnly) },
                    speaker = { it.speaker ?: if (it.role == "user") you else assistant },
                    select = { index ->
                        if (tavern.open(id, index, term, bookmarkedOnly = searchScope.bookmarkedOnly) != null) {
                            if (id == active?.summary?.id) showList = false
                            matchesChatId = null
                        }
                    },
                    close = { matchesChatId = null },
                )
            }
        }
    }
    val closeTemplates = {
        templatesOpen = false
        templateShortcut = null
    }
    if (templatesOpen || templateShortcut != null) OpeningTemplatesDialog(
        shortcut = templateShortcut,
        modelSearchLabels = savedModelSearchLabels(),
        labels = OpeningTemplateLabels(
            title = tr("Opening templates", "开局模板"),
            empty = tr("Save a template from a chat’s settings to see it here.", "在会话设置中保存开局模板后，可在这里使用。"),
            close = tr("Close", "关闭"),
            start = { name -> tr("Use $name", "使用「${name}」") },
            search = tr("Search templates", "搜索模板"),
            noMatches = tr("No templates match your search.", "没有匹配的开局模板。"),
            startChat = tr("Start chat", "开始聊天"),
            actions = { name -> tr("Actions for $name", "「${name}」的操作") },
            details = tr("View setup", "查看配置"),
            editSetup = tr("Edit setup", "编辑配置"),
            defaultOpening = tr("Default opening", "默认开场白"),
            setupSaved = tr("Opening template updated.", "开局模板已更新。"),
            setupSaveError = openingTemplateSaveError(),
            characters = tr("Characters", "角色"),
            freeChat = tr("Free chat", "自由聊天"),
            player = ::openingRoleLabel,
            editRole = tr("Edit role", "编辑身份"),
            books = tr("Attached world books", "已挂载的世界书"),
            presets = tr("Generation presets", "生成预设"),
            model = tr("Model", "模型"),
            followDefault = tr("Use default model", "跟随默认模型"),
            unavailableModel = tr("Model unavailable", "模型不可用"),
            chooseModel = tr("Choose model", "选择模型"),
            modelForChat = tr("Model for this chat", "本次会话的模型"),
            missingSavedModel = tr("The template’s model isn’t saved on this device.", "本机还没有保存模板里的模型。"),
            connectLater = tr("Connect a model later", "稍后连接模型"),
            pin = tr("Pin template", "置顶模板"),
            unpin = tr("Unpin template", "取消置顶模板"),
            pinned = tr("Pinned", "已置顶"),
            pinError = tr("Couldn’t update the template’s pin.", "无法更新模板的置顶状态。"),
            rename = tr("Rename template", "重命名模板"),
            name = tr("Template name", "模板名称"),
            renameError = tr("Couldn’t rename the opening template.", "无法重命名开局模板。"),
            save = tr("Save", "保存"),
            cancel = tr("Cancel", "取消"),
            detailsError = tr("Couldn’t load this template’s setup.", "无法读取此模板的配置。"),
            remove = tr("Remove", "移除"),
            removeTitle = tr("Remove template?", "移除模板？"),
            removeMessage = tr("Chats created from this template will still be available.", "用这个模板创建的会话可以继续使用。"),
            loadError = tr("Couldn’t load opening templates.", "无法读取开局模板。"),
            removeError = tr("Couldn’t remove the opening template.", "无法移除开局模板。"),
        ),
        groupOpeningLabels = groupOpeningLabels(),
        roundOrderLabels = conversationReplyRoundLabels(hasDraft = false, canKeepDraft = false).copy(
            title = tr("Speaking order", "发言顺序"),
            instructions = tr(
                "Choose at least two speakers for group rounds. Your other characters stay available.",
                "至少选择两位角色参与轮流发言。其他角色也会留在会话里。",
            ),
            save = tr("Apply", "应用"),
            removeSaved = tr("Apply", "应用"),
        ),
        roleLabels = openingRoleLabels(),
        savedRoles = state.savedUserRoles,
        busy = state.busy,
        launchError = state.feedback?.takeIf { it == openingTemplateStartError() },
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
                showNewChat()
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
                title = tr("Set up free chat", "设置自由聊天"),
                startLabel = tr("Start chat", "开始聊天"),
                error = state.feedback?.takeIf { it == newChatError() },
                close = closeFreeSetup,
                start = { settings ->
                    tavern.newChat(settings = settings) {
                        closeFreeSetup()
                        showNewChat()
                    }
                },
            ),
        ) { line, settings -> tavern.freeOpeningWorldBookTrial(state, settings, line) }
    }
    if (newGroupOpen) NewGroupChatDialog(
        labels = NewGroupChatLabels(
            title = tr("New group chat", "新建群聊"),
            instructions = tr("Choose at least two characters.", "请选择至少两位角色。"),
            defaultSpeaker = { tr("Default speaker · $it", "默认发言 · $it") },
            speakingOrder = tr("Speaking order", "发言顺序"),
            speakingOrderHint = tr(
                "The first character replies by default. Group rounds follow this order.",
                "排在第一位的角色默认发言。群聊按此顺序轮流回复。",
            ),
            moveEarlier = { tr("Move $it earlier", "将 $it 前移") },
            moveLater = { tr("Move $it later", "将 $it 后移") },
            applyOrder = tr("Apply", "应用"),
            create = { tr("Start group chat ($it)", "开始群聊（$it）") },
            cancel = tr("Cancel", "取消"),
            list = characterListLabels(),
            openings = groupOpeningLabels(),
        ),
        busy = !interactive,
        error = state.feedback?.takeIf { it in listOf(groupChatError(), duplicateGroupSpeakersError(), groupSpeakerCapacityError()) },
        revision = state.characterLibraryRevision,
        load = tavern::listCharacters,
        loadPortrait = { tavern.readLibraryPortrait(it)?.let(::decodeCardPortrait) },
        sourceLabel = { librarySourceLabel(it) },
        characterActions = GroupCharacterActions(
            importLabel = tr("Import cards", "导入卡片"),
            importPicker = { onPicked ->
                {
                    val cards = choosePaths(tr("Import character cards", "导入角色卡"), characterCardFilter(), multiple = true)
                    if (cards.isNotEmpty()) {
                        onPicked()
                        tavern.importLibraryCards(cards)
                    }
                }
            },
            importNotice = when (val result = state.cardImport) {
                CardImportStatus.Importing -> tr("Importing cards…", "正在导入卡片…")
                is CardImportStatus.Complete -> tr(
                    "Added ${result.added} · Duplicates ${result.duplicates} · Failed ${result.failed}",
                    "新增 ${result.added} 张 · 重复 ${result.duplicates} 张 · 失败 ${result.failed} 张",
                )
                null -> null
            },
            importError = state.feedback?.takeIf { it == libraryCardImportError() },
            creationLabels = characterLabels(editing = false).copy(confirm = tr("Save", "保存")),
            createdLabel = libraryCardSaved(),
            creationError = state.feedback?.takeIf { it == characterCreateError() },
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
            tavern.startGroupChat(cards, opening, state.groupOpeningSettings) {
                closeGroup()
                showNewChat()
            }
        },
        close = closeGroup,
    )
    batchArchiveDestination?.let { archived ->
        val eligible = if (results?.isSuccess == true) matching else emptyList()
        ChatSelectionDialog(
            chats = remember(eligible, archived) {
                eligible.filter { it.isArchived != archived }.map {
                    ChatSelectionItem(it.id.toString(), sessionTitle(it), it.updatedAt, it.isArchived, it.chatGroup)
                }
            },
            labels = ChatSelectionLabels(
                title = if (archived) tr("Archive chats", "批量归档") else tr("Move chats to list", "批量移回"),
                search = tr("Search chat titles", "搜索会话标题"),
                clear = tr("Clear", "清除"),
                noMatches = tr("No matching chats.", "没有匹配的会话。"),
                archived = tr("Archived", "已归档"),
                action = { count ->
                    if (archived) tr("Archive selected ($count)", "归档所选（$count）")
                    else tr("Move to chats ($count)", "移回所选（$count）")
                },
                close = tr("Cancel", "取消"),
                detail = tr("Showing chats from your current filters.", "仅显示符合当前筛选条件的会话。").takeIf { filtering },
                selectResults = tr("Select all results", "全选当前结果"),
            ),
            applySelection = { ids ->
                batchArchiveError = null
                tavern.archiveSelected(ids.map(UUID::fromString).toSet(), archived) { moved ->
                    if (moved == ids.size) batchArchiveDestination = null
                    else batchArchiveError = tr(
                        "Moved $moved of ${ids.size} chats. You can retry the remaining selection.",
                        "已移动 $moved 条，共 ${ids.size} 条。可以重试剩余的会话。",
                    )
                }
            },
            close = { batchArchiveDestination = null },
            busy = state.busy,
            error = if (results?.isFailure == true) tr("Couldn’t search messages.", "无法搜索消息。")
                else batchArchiveError ?: state.feedback?.takeIf { it == archiveSelectedError() },
            loading = if (results == null) tr("Searching chats…", "正在搜索会话…") else null,
        )
    }
    if (localBackupsOpen) LocalBackupDialog(
        backups = tavern.localBackups,
        labels = localBackupLabels(),
        canEdit = interactive,
        error = state.feedback?.takeIf { it == localBackupError() },
        setEnabled = { tavern.setLocalBackupsEnabled(it) },
        create = { tavern.createLocalBackup() },
        preview = { version, label -> tavern.previewLocalBackup(version, label) { localBackupsOpen = false } },
        close = { localBackupsOpen = false },
    )
    if (libraryExportOpen) {
        LibraryExportDialog(
            chats = remember(state.sessions) {
                state.sessions.map { ChatSelectionItem(it.id.toString(), it.title, it.updatedAt, it.isArchived) }
            },
            labels = LibraryExportLabels(
                chatbox = chatboxExportLabels(),
                title = tr("Export library backup", "导出资料库备份"),
                full = tr("Export entire library", "导出整个资料库"),
                itemsOnly = tr("Export library items only", "仅导出资料").takeIf { hasLibraryItems },
                choose = tr("Choose chats to export", "选择要导出的会话"),
                selected = { count -> tr("Export selected ($count)", "导出所选（$count）") },
                search = tr("Search chat titles", "搜索会话标题"),
                clear = tr("Clear", "清除"),
                noMatches = tr("No matching chats.", "没有匹配的会话。"),
                archived = tr("Archived", "已归档"),
                cancel = tr("Cancel", "取消"),
                back = tr("Back", "返回"),
                includeDrafts = tr("Include unsent drafts and images", "包含未发送的草稿和图片")
                    .takeIf { state.draftChats.isNotEmpty() },
            ),
            export = ::exportLibrary,
            close = { libraryExportOpen = false },
        )
    }
    if (savedWorldBooksOpen) SavedWorldBookDialog(
        world = null,
        attachedNames = emptyList(),
        labels = worldInfoLabels(),
        controls = SavedWorldBookControls(
            load = tavern::loadSavedWorldBooks,
            edit = tavern::editSavedWorldBook,
            trial = { line, change, run -> WorldBookTrialControls(worldBookTrialLabels(), line, change, run) },
            remove = { book, done -> tavern.removeWorldBook(book, done) },
            setDefault = { book, done -> tavern.setDefaultWorldBook(book, done) },
            startChat = { book, done ->
                tavern.newChat(book) {
                    showNewChat()
                    done()
                }
            },
            importPicker = { savedWorldBookImportPicker(tavern, it) },
            error = state.feedback?.takeIf {
                it == savedWorldBooksError() || it == newChatError() || it == savedWorldBookImportError()
            },
        ),
        busy = !state.canModifyChats,
        done = { savedWorldBooksOpen = false },
        close = { savedWorldBooksOpen = false },
        closeLabel = tr("Close", "关闭"),
    )
    if (recentMigratedChatsOpen) ChatPickerDialog(
        title = recentMigratedChatsTitle,
        chats = recentMigratedChats,
        enabled = state.canSwitchChats,
        empty = tr("No chats from the latest import or restore are left.", "最近导入或恢复的会话均已移除。"),
        describe = { libraryChatSummary(it) },
        closeLabel = tr("Close", "关闭"),
        close = { recentMigratedChatsOpen = false },
        open = { chat ->
            if (tavern.open(chat.id) != null) recentMigratedChatsOpen = false
        },
        search = ChatPickerSearch(
            label = tr("Search by title", "按标题查找"),
            clear = tr("Clear", "清除"),
            noMatches = tr("No matching chats. Try another word or phrase.", "没有匹配的会话，试试其他关键词。"),
            title = ::sessionTitle,
            itemKey = { it.id.toString() },
        ),
    )
    state.libraryRestore?.takeUnless { state.libraryRestoreHidden }?.let { preview ->
        val sourceId = preview.selectionSourceId
        val version = preview.localVersion
        val exportLabel = tr("Export this version as ZIP", "导出此版本为 ZIP")
        val subsetNotice = tr("Anyone with the ZIP can read the selected data it contains.", "拿到 ZIP 的人可以直接读取其中选中的内容。")
        fun exportVersion(subset: LibraryExportSubset? = null) {
            val source = version ?: return
            chooseFile(exportLabel, backupFileFilter(), source.portableFilename(subset))?.let { path ->
                tavern.exportLocalBackup(path, sourceId, subset)
            }
        }
        val isMigration = preview.migration != null
        val chooseTitle = if (isMigration) tr("Choose chats to import", "选择要导入的会话")
        else tr("Choose chats to restore", "选择要恢复的会话")
        val selectedAction: (Int) -> String = { count ->
            if (isMigration) tr("Import selected ($count)", "导入所选（$count）")
            else tr("Restore selected ($count)", "恢复所选（$count）")
        }
        var choosingChats by remember(sourceId) { mutableStateOf(false) }
        var viewingItems by remember(sourceId) { mutableStateOf(false) }
        var libraryItemsOnly by remember(sourceId) { mutableStateOf(preview.libraryItemsOnly) }
        val itemSelection = preview.itemSelection
        val itemsOnly = itemSelection != null || if (state.restoringLibrary) preview.libraryItemsOnly else libraryItemsOnly
        if (choosingChats) BackupChatSelection(
            sourceId = sourceId,
            labels = ChatSelectionLabels(
                title = chooseTitle,
                search = tr("Search chat titles", "搜索会话标题"),
                clear = tr("Clear", "清除"),
                noMatches = tr("No matching chats. Try another word or phrase.", "没有匹配的会话，试试其他关键词。"),
                archived = tr("Archived", "已归档"),
                action = { selectedAction(it) },
                close = tr("Back", "返回"),
                detail = if (version != null) subsetNotice else if (isMigration) tr(
                    "Selected chats carry their linked cards, world books, and speakers. Use the backup preview to import standalone library items.",
                    "所选会话会带上关联的角色卡、世界书和发言角色。独立资料库条目可在备份预览中导入。",
                ) else tr(
                    "Use the backup preview to restore standalone character cards, world books, and other library items.",
                    "独立的角色卡、世界书和其他资料库条目可在备份预览中恢复。",
                ),
                selectResults = tr("Select all results", "全选当前结果"),
                clearSelection = tr("Clear selection", "清空选择"),
                searchTitlesOrGroups = tr("Search chat titles or groups", "搜索会话标题或分组"),
                onlyArchived = tr("Only archived", "仅看已归档"),
                selectedOutsideResults = { count -> tr("$count selected outside these results", "另有 $count 条已选会话在当前结果之外") },
                messageCount = { count ->
                    val number = NumberFormat.getIntegerInstance().format(count)
                    tr(if (count == 1) "$number message" else "$number messages", "$number 条消息")
                },
                preview = tr("Preview", "预览"),
                previewDescription = { title -> tr("Preview $title", "预览 $title") },
                alternateAction = if (version != null) ({ count -> tr("Export ZIP ($count)", "导出 ZIP（$count）") }) else null,
            ),
            previewLabels = BackupChatPreviewLabels(
                loading = tr("Reading backup chats…", "正在读取备份中的会话…"),
                failure = tr("Couldn’t preview this chat. Go back and reopen the backup if it changed.", "无法预览这条会话。如果备份已更改，请返回并重新打开备份。"),
                empty = tr("This chat has no messages.", "这条会话没有消息。"),
                omitted = { shown, total -> tr("Latest $shown of $total messages", "显示最近 $shown 条消息，共 $total 条") },
                player = tr("You", "你"),
                assistant = tr("Assistant", "助手"),
                back = tr("Back", "返回"),
            ),
            untitled = tr("New chat", "新会话"),
            pictureMessage = tr("Picture message", "图片消息"),
            loading = tr("Reading backup chats…", "正在读取备份中的会话…"),
            failureMessage = tr("Couldn’t read the chats in this backup.", "无法读取这份备份中的会话。"),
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
                title = tr("View library items", "查看资料"),
                search = tr("Search library items", "搜索资料"),
                clear = tr("Clear", "清除"),
                noMatches = tr("No library items match.", "没有匹配的资料。"),
                allTypes = tr("All types", "全部类型"),
                selectAllResults = tr("Select all results", "全选当前结果"),
                clearSelection = tr("Clear selection", "清空选择"),
                selectedOutsideResults = { count ->
                    tr("Items selected outside these results: $count", "另有 $count 项已选资料在当前结果之外")
                },
                unnamed = tr("Unnamed item", "未命名资料"),
                loading = tr("Reading library items…", "正在读取备份中的资料…"),
                failure = tr("Couldn’t read the library items in this backup.", "无法读取这份备份中的资料。"),
                back = tr("Back", "返回"),
                action = { count -> selectedAction(count) },
                exportAction = if (version != null) ({ count -> tr("Export ZIP ($count)", "导出 ZIP（$count）") }) else null,
                exportNotice = subsetNotice,
                category = { kind ->
                    when (kind) {
                        LibraryItemKind.CharacterCard -> tr("Saved character cards", "已保存的角色卡")
                        LibraryItemKind.WorldBook -> tr("Saved world books", "已保存的世界书")
                        LibraryItemKind.OpeningTemplate -> tr("Opening templates", "开局模板")
                        LibraryItemKind.UserRole -> tr("Saved roles", "常用身份")
                        LibraryItemKind.GenerationPreset -> tr("Generation presets", "生成预设")
                        LibraryItemKind.QuickPhrase -> tr("Quick phrases", "常用短语")
                    }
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
            filename = preview.label ?: preview.path?.fileName?.toString(),
            overview = when {
                itemSelection != null -> itemSelection.overview()
                itemsOnly -> preview.overview.withoutChats()
                preview.selection != null -> LibraryBackupOverview(preview.selection.positions.size, 0, 0, false)
                else -> preview.overview
            },
            labels = LibraryRestoreLabels(
                title = when (preview.migration?.source) {
                    ChatMigrationSource.Chatbox -> tr("Import Chatbox chats", "导入 Chatbox 会话")
                    ChatMigrationSource.SillyTavern -> tr("Import SillyTavern backup", "导入酒馆备份")
                    null -> tr("Restore library backup", "恢复整库备份")
                },
                chats = tr("Chats", "会话"),
                archived = tr("Archived chats", "已归档会话"),
                cards = tr("Saved character cards", "已保存的角色卡"),
                rolesIncluded = tr("Includes reusable roles", "包含常用身份"),
                generationPresets = tr("Generation presets", "生成预设"),
                presetMerge = tr("Presets with the same name and different settings get numbered names.", "同名不同参数会编号保留。"),
                savedWorldBooks = tr("Saved world books", "已保存的世界书"),
                quickPhrases = tr("Quick phrases", "常用短语"),
                openingTemplates = tr("Opening templates", "开局模板"),
                bookMerge = tr("Books with the same name and different contents get numbered names.", "同名但内容不同的世界书会编号保留。"),
                chatCopies = tr("Chats will be added as new copies.", "会话会作为新副本添加。"),
                restoring = if (preview.migration == null) tr("Restoring backup…", "正在恢复备份…")
                else tr("Importing backup…", "正在导入备份…"),
                restoreProgress = { processed, total -> tr("Processed $processed of $total items", "已处理 $processed / $total 项") },
                cancelling = tr("Cancelling…", "正在取消…"),
                saving = tr("Saving to your library…", "正在写入资料库…"),
                cancelled = tr("Cancelled. You can try again.", "已取消，可以重试。"),
                restore = when {
                    itemSelection != null -> selectedAction(itemSelection.positions.size)
                    itemsOnly && isMigration -> tr("Import library items", "导入资料")
                    itemsOnly -> tr("Restore library items", "恢复资料")
                    preview.selection != null -> selectedAction(preview.selection.positions.size)
                    isMigration -> tr("Import", "导入")
                    else -> tr("Restore", "恢复")
                },
                chooseChats = chooseTitle,
                viewItems = tr("View library items", "查看资料"),
                onlyLibraryItems = if (isMigration) tr("Only import library items", "仅导入资料")
                    else tr("Only restore library items", "仅恢复资料"),
                skippedFiles = tr("Skipped files", "跳过的文件"),
                images = tr("Chat images", "聊天图片"),
                skippedImages = tr("Skipped chat images", "跳过的聊天图片"),
                runInBackground = tr("Run in background", "在后台恢复"),
                cancel = if (version != null) tr("Back to backup history", "返回备份历史") else tr("Cancel", "取消"),
            ),
            restoring = state.restoringLibrary,
            canConfirm = state.canModifyChats,
            task = state.libraryRestoreTask,
            background = { tavern.showLibraryRestore(false) },
            error = if (state.libraryRestoreFailed) libraryRestoreError() else null,
            cancel = {
                tavern.dismissLibraryRestore()
                if (version != null) localBackupsOpen = true
            },
            skippedFiles = preview.migration?.skippedFiles?.takeIf { !itemsOnly && preview.selectedChats == null } ?: 0,
            importedImages = preview.migration?.importedImages?.takeIf { !itemsOnly && preview.selectedChats == null } ?: 0,
            skippedImages = preview.migration?.skippedImages?.takeIf { !itemsOnly && preview.selectedChats == null } ?: 0,
            sourceNote = if (itemsOnly || preview.overview.chatCount == 0) null else when (preview.migration?.source) {
                ChatMigrationSource.Chatbox -> tr(
                    "Imports visible conversation text on each thread’s active branch. Attachments, alternate branches, tool results, reasoning, and settings stay in the source backup.",
                    "导入各线程当前分支的聊天正文。附件、其他分支、工具结果、思考过程和设置保留在源备份中。",
                )
                ChatMigrationSource.SillyTavern -> tr(
                    "Use RoleCard Tavern’s model settings to connect to a provider.",
                    "请在罗卡的模型连接中配置供应商。",
                )
                null -> null
            },
            exportVersion = version?.let {
                BackupVersionExport(
                    label = exportLabel,
                    details = tr(
                        "The ZIP holds the full version, including saved chats and drafts. Anyone with the file can read it.",
                        "ZIP 包含此版本的全部资料，包括已保存的会话和草稿。拿到文件的人可以直接读取。",
                    ),
                    chooseDestination = { exportVersion() },
                )
            },
            confirm = { tavern.confirmLibraryRestore(libraryItemsOnly = itemsOnly) },
            chooseChats = if (!itemsOnly && preview.overview.chatCount > 0) ({ choosingChats = true }) else null,
            viewItems = if (preview.selectedChats == null && preview.overview.hasLibraryItems) ({ viewingItems = true }) else null,
            libraryItemsOnly = itemsOnly,
            changeLibraryItemsOnly = if (itemSelection == null && preview.selectedChats == null && preview.overview.chatCount > 0 &&
                preview.overview.hasLibraryItems
            ) ({ libraryItemsOnly = it }) else null,
        )
    }
    PendingChatImportDialog(state, tavern)
    state.chatImportBatch?.let { batch ->
        ChatImportBatchDialog(
            batch = batch,
            labels = ChatImportBatchLabels(
                title = tr("Review chat files", "核对聊天文件"),
                hint = tr("Choose the files to import as new chats.", "选择要导入为新会话的文件。"),
                card = { tr("Character · $it", "角色 · $it") },
                matchedCard = { tr("Matched saved card · $it", "已匹配角色卡 · $it") },
                matchedGroup = { count, total -> tr("Matched group speakers · $count of $total", "已匹配群聊角色 · $count / $total") },
                useMatches = tr("Use matched role cards", "使用匹配的角色卡"),
                unnamedFile = tr("Unnamed file", "未命名文件"),
                confirm = { tr("Import selected ($it)", "导入所选（$it）") },
                importing = tr("Importing selected chats…", "正在导入所选会话…"),
                cancel = tr("Cancel", "取消"),
            ),
            busy = state.busy,
            error = state.feedback?.takeIf { it == chatImportSaveError() },
            dismiss = { tavern.dismissChatImportBatch(batch) },
            confirm = { selection, useMatches -> tavern.confirmChatImportBatch(batch, selection, useMatches) },
        )
    }
    state.chatImportResult?.let { result ->
        LaunchedEffect(result) {
            if (result.added > 0 && (active == null || showList)) {
                search = ""
                archivedOnly = false
            }
        }
        val chats = remember(state.sessions, result) { state.sessions.filter { it.id in result.importedIds } }
        ChatImportResultDialog(
            result,
            ChatImportResultLabels(
                title = tr("Chat import results", "聊天导入结果"),
                summary = if (result.failures.isEmpty()) null else tr(
                    "Imported ${result.added} · Skipped ${result.failures.size}",
                    "已导入 ${result.added} 个 · 已跳过 ${result.failures.size} 个",
                ),
                fileIssue = {
                    when (it) {
                        ChatImportIssue.ReadFailed -> tr("Check the file format and try again.", "请检查文件格式后重试。")
                        ChatImportIssue.SaveFailed -> tr(
                            "Couldn’t save this chat. Check available storage and try again.", "保存失败。请检查可用空间后重试。",
                        )
                        ChatImportIssue.LibraryBackup -> tr(
                            "Open this library backup on its own to review and restore it.", "请单独打开此整库备份，预览并确认恢复。",
                        )
                        ChatImportIssue.SpeakerSettingsLimit -> tr(
                            "The speaker settings are too large. Review this chat on its own to choose fewer cards.",
                            "发言角色的设定超出大小限制。请单独核对这条会话，并减少所选角色卡。",
                        )
                        ChatImportIssue.ReviewedMatchChanged -> tr(
                            "This chat or its matched card changed. Reopen the import to review it again.",
                            "聊天文件或匹配的角色卡已变化，请重新打开导入预览。",
                        )
                    }
                },
                unnamedFile = tr("Unnamed file", "未命名文件"),
                close = tr("Close", "关闭"),
                openChat = openChatLabel,
                viewChats = viewChatsLabel,
                chatsTitle = tr("Imported chats", "本次导入的会话"),
                emptyChats = tr("No imported chats are left.", "这些导入的会话均已移除。"),
                back = tr("Back", "返回"),
            ),
            chats = chats,
            enabled = state.canSwitchChats,
            describe = { libraryChatSummary(it) },
            search = ChatPickerSearch(
                label = tr("Search by title", "按标题查找"),
                clear = tr("Clear", "清除"),
                noMatches = tr("No matching chats. Try another word or phrase.", "没有匹配的会话，试试其他关键词。"),
                title = ::sessionTitle,
                itemKey = { it.id.toString() },
            ),
            open = {
                if (tavern.open(it.id) != null) {
                    characterLibraryOpen = false
                    tavern.dismissChatImportResult()
                }
            },
            dismiss = tavern::dismissChatImportResult,
        )
    }
    if (groupToolsOpen) ChatGroupToolsDialog(
        chats = remember(state.sessions) {
            state.sessions.map {
                ChatSelectionItem(it.id.toString(), sessionTitle(it), it.updatedAt, it.isArchived, it.chatGroup)
            }
        },
        groups = groups,
        selected = selectedGroup,
        labels = groupLabels,
        busy = state.busy,
        error = state.feedback?.takeIf { it == chatGroupError() },
        select = { groupFilter = it },
        move = { ids, value, done -> tavern.moveToGroup(ids.map(UUID::fromString).toSet(), value, done) },
        change = { source, value, done -> tavern.changeGroup(source, value, done) },
        close = { groupToolsOpen = false },
    )
    state.sessions.firstOrNull { it.id == moveToGroupId }?.let { session ->
        MoveToChatGroupDialog(
            initial = session.chatGroup,
            groups = groups,
            labels = groupLabels,
            busy = state.busy,
            error = state.feedback?.takeIf { it == chatGroupError() },
            dismiss = { moveToGroupId = null },
            move = { value -> tavern.moveToGroup(setOf(session.id), value) { moveToGroupId = null } },
        )
    }
    state.sessions.firstOrNull { it.id == renameId }?.let { session ->
        RenameChatDialog(
            title = session.title,
            dismiss = { renameId = null },
            save = { title ->
                renameId = null
                tavern.renameConversation(title, session)
            },
        )
    }
    if (state.configuring) ConnectionSettings(tavern, state, firstConnection = false)
    state.modelRecovery?.takeIf { it.chatId == state.active?.summary?.id }?.let { pending ->
        key(pending.chatId) {
            ModelRecoveryDialog(
                models = state.profiles.entries.filterNot { it.id == pending.failedModel },
                title = tr("Choose another model", "选择其他模型"),
                searchLabels = savedModelSearchLabels(),
                message = if (pending.resumingRound) tr(
                    "Choose a saved model for the remaining speakers. It will be used for this chat.",
                    "选择一个已保存的模型，让剩下的角色继续发言。模型设置只应用于当前会话。",
                ) else when (pending.failureMessage) {
                    interruptedReplySaved(), rateLimitError(replySaved = true) -> tr(
                        "Choose a saved model to finish this reply. It will be used for this chat.",
                        "选择一个已保存的模型接着写。这项更改只影响当前会话。",
                    )
                    quotaError(), quotaError(replySaved = true) -> tr(
                        "The provider reported a balance or quota issue. Pick a saved model to continue this reply.",
                        "供应商报告余额或额度问题。请选择一个已保存的模型继续回复。",
                    )
                    imageInputError() -> tr(
                        "Choose a saved model that accepts images to retry the reply.",
                        "选择一个支持图片的已保存模型，重新生成这次回复。",
                    )
                    null -> tr(
                        "This chat’s model was removed. Pick a saved model to use for this chat.",
                        "此会话的模型已被移除。请选择一个已保存的模型供当前会话使用。",
                    )
                    else -> tr(
                        "Choose a saved model to retry the reply. It will be used for this chat.",
                        "选择一个已保存的模型重试回复。这项更改只影响当前会话。",
                    )
                },
                confirm = tr("Use and continue", "使用并继续"),
                cancel = tr("Cancel", "取消"),
                enabled = state.canModifyChats,
                error = state.feedback?.takeIf { it == chatModelSaveError() },
                connectionName = { connectionName(it) },
                dismiss = tavern::cancelModelRecovery,
                sendWithModel = tavern::sendWithModel,
            )
        }
    }
    if (showCreateCharacter) {
        CharacterDialog(
            labels = characterLabels(editing = false),
            saving = state.busy,
            error = state.feedback?.takeIf { it == characterCreateError() || state.cardSelection != null },
            onDismiss = { showCreateCharacter = false },
            choosingFrom = state.cardSelection?.card,
            openingRole = state.cardSelection?.openingRole ?: UserRole(),
            openingOptions = { greeting ->
                state.cardSelection?.let { selection ->
                    OpeningRolePicker(
                        savedRoles = state.savedUserRoles,
                        initialRole = selection.initialRole,
                        currentRole = selection.openingRole,
                        editLabel = tr("Edit for this chat", "为本次会话编辑"),
                        labels = openingRoleLabels(),
                        label = openingRoleLabel(selection.openingRole),
                        enabled = !state.busy,
                        select = tavern::chooseOpeningRole,
                    )
                    NewChatOpeningSettings(tavern, state, selection) { line, settings ->
                        tavern.characterOpeningWorldBookTrial(state, selection.copy(openingSettings = settings), greeting, line)
                    }
                }
            },
            onBackToEdit = tavern::dismissCardSelection,
            onStartChat = tavern::confirmCard,
            onSave = { details, alternatives ->
                tavern.createCharacter(details, alternatives.orEmpty())
            },
        )
    } else {
        state.cardSelection?.let { selection ->
            CardDialog(
                selection, state.busy, state.feedback, state.savedUserRoles,
                tavern::chooseOpeningRole, tavern::dismissCardSelection, tavern::confirmCard, { tavern.saveImportedCard() },
            ) { greeting ->
                NewChatOpeningSettings(tavern, state, selection) { line, settings ->
                    tavern.characterOpeningWorldBookTrial(state, selection.copy(openingSettings = settings), greeting, line)
                }
            }
        }
    }
}

private fun chatGroupLabels() = ChatGroupLabels(
    filter = tr("Chat groups", "会话分组"),
    all = tr("All groups", "全部分组"),
    ungrouped = tr("No group", "未分组"),
    move = tr("Move to group", "移至分组"),
    field = tr("Group name", "分组名称"),
    entry = { tr("Group · $it", "分组 · $it") },
    save = tr("Save", "保存"),
    cancel = tr("Cancel", "取消"),
    back = tr("Back", "返回"),
    moveChats = tr("Move chats to group", "批量移至分组"),
    moveSelected = { tr("Move selected ($it)", "移动所选（$it）") },
    manage = tr("Manage groups", "管理分组"),
    rename = tr("Rename group", "修改分组名称"),
    remove = tr("Remove group", "移除分组"),
    removePrompt = { name, count ->
        val chats = if (count == 1) "1 chat" else "$count chats"
        tr(
            "Remove “$name” and move $chats to No group? The chats will remain in your library.",
            "移除「$name」，将 $count 条会话移至「未分组」？聊天内容仍会保留。",
        )
    },
    nameInUse = tr("That group name is already in use.", "已有同名分组。"),
    chatCount = { count -> tr(if (count == 1) "1 chat" else "$count chats", "$count 条会话") },
    searchChats = tr("Search chat titles", "搜索会话标题"),
    clearSearch = tr("Clear", "清除"),
    noMatches = tr("No matching chats.", "没有匹配的会话。"),
    archived = tr("Archived", "已归档"),
)

private fun characterListLabels() = CharacterListLabels(
    loading = tr("Loading characters…", "正在加载角色…"),
    search = tr("Search names and tags", "搜索名字和标签"),
    clear = tr("Clear", "清除"),
    empty = tr("Create a character or import a card to see it here.", "创建角色或导入角色卡后，可在这里找到该角色。"),
    noMatches = tr("No characters match your search.", "没有匹配的角色。"),
    saved = tr("Saved to library", "已保存到角色库"),
    favorited = tr("Favorited character", "已收藏的角色"),
    error = tr("Couldn’t update the character library.", "无法更新角色库。"),
    filters = CharacterFilterLabels(
        button = { count -> if (count == 0) tr("Filter cards", "筛选卡片") else tr("Filter cards ($count)", "筛选卡片（$count）") },
        title = tr("Filter library cards", "筛选角色库"),
        favoritesOnly = tr("Favorites only", "仅收藏"),
        searchTags = tr("Search tags", "搜索标签"),
        allTags = tr("Cards must have all the selected tags.", "卡片需包含所有选中的标签。"),
        noTagsFound = tr("No matching tags.", "没有匹配的标签。"),
        clearFilters = tr("Clear filters", "清除筛选"),
        apply = tr("Apply", "应用"),
        cancel = tr("Cancel", "取消"),
    ),
)

private fun libraryChatSummary(recent: SessionSummary): ChatPickerRow {
    val activity = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(recent.updatedAt)
    val detail = if (recent.isArchived) tr("Archived · $activity", "已归档 · $activity") else activity
    return ChatPickerRow(sessionTitle(recent), detail)
}

private fun librarySourceLabel(recent: SessionSummary): String {
    val summary = libraryChatSummary(recent)
    return "${summary.title} · ${summary.detail}"
}

private fun loreRoleLabel(role: LoreRole): String = when (role) {
    LoreRole.System -> tr("System", "系统")
    LoreRole.User -> tr("User", "用户")
    LoreRole.Assistant -> tr("Assistant", "助手")
}

private fun characterCardInfoLabels() = CharacterCardInfoLabels(
    action = tr("Card details", "查看角色卡"),
    creator = { tr("Creator: $it", "作者：$it") },
    version = { tr("Version: $it", "版本：$it") },
    notes = tr("Creator notes", "作者备注"),
    description = tr("Description", "角色设定"),
    tags = tr("Tags", "标签"),
    personality = tr("Personality", "角色性格"),
    scenario = tr("Scenario", "场景"),
    examples = tr("Example dialogue", "示例对话"),
    systemPrompt = tr("Character system prompt", "角色系统提示词"),
    postHistory = tr("Card reply instructions", "角色卡回复指令"),
    characterNote = tr("Character note", "角色备注"),
    notePlacement = {
        val role = loreRoleLabel(it.role)
        tr("Depth ${it.depth} · $role", "深度 ${it.depth} · $role")
    },
    empty = tr("No additional details.", "暂无其他详情。"),
    unavailable = tr("Couldn’t open this character card.", "无法打开这张角色卡。"),
    startChat = tr("Start chat", "开始聊天"),
    close = tr("Close", "关闭"),
)

private fun characterLabels(editing: Boolean) = CharacterLabels(
    title = if (editing) tr("Edit character", "编辑角色") else tr("Create character", "创建角色"),
    name = tr("Character name", "角色名字"),
    description = tr("Character description", "角色设定"),
    greeting = tr("Opening message (optional)", "开场白（可选）"),
    extraSettings = { expanded ->
        if (expanded) tr("Hide character settings", "收起角色设定")
        else tr("More character settings", "更多角色设定")
    },
    tags = tr("Tags", "标签"),
    tagsHint = tr("Enter one tag per line.", "每行填写一个标签。"),
    personality = tr("Personality", "角色性格"),
    scenario = tr("Scenario", "场景"),
    examples = tr("Example dialogue", "示例对话"),
    systemPrompt = tr("Character system prompt", "角色系统提示词"),
    systemPromptHint = tr(
        "Leave blank to use the default. Include {{original}} to keep the default in a custom prompt.",
        "留空使用默认提示词。在自定义提示词中填写 {{original}} 可带入默认内容。",
    ),
    postHistory = tr("Card reply instructions", "角色卡回复指令"),
    note = CharacterNoteLabels(
        content = tr("Character note", "角色备注"),
        depth = tr("Insertion depth", "插入深度"),
        depthHint = tr("0 goes after the latest message. 1 goes before it.", "0 在最新消息之后，1 在它之前。"),
        invalidDepth = tr(
            "Enter a whole number from 0 to ${CharacterNote.MAX_DEPTH}.",
            "请输入 0 到 ${CharacterNote.MAX_DEPTH} 之间的整数。",
        ),
        messageRole = tr("Message role", "消息角色"),
        role = ::loreRoleLabel,
    ),
    alternateOpenings = { count, expanded ->
        if (expanded) tr("Hide alternate openings ($count)", "收起候选开场白（$count）")
        else tr("Alternate openings ($count)", "候选开场白（$count）")
    },
    alternateOpening = { tr("Alternate opening $it", "候选开场白 $it") },
    addOpening = tr("Add alternate opening", "添加候选开场白"),
    removeOpening = { tr("Remove alternate opening $it", "移除候选开场白 $it") },
    chooseOpening = tr("Choose an opening", "选择开场白"),
    openingOption = { tr("Opening $it", "开场白 $it") },
    withoutOpening = tr("I’ll write the first message", "由我先开口"),
    openingPreview = openingPreviewLabels(),
    startChat = tr("Start chat", "开始聊天"),
    back = tr("Back", "返回"),
    lengthWarning = { tr("Use up to $it characters.", "请输入不超过 $it 个字符。") },
    confirm = if (editing) tr("Save", "保存") else tr("Create and chat", "创建并聊天"),
    cancel = tr("Cancel", "取消"),
    hint = if (editing) tr(
        "Save changes to this chat’s card. The opening is used when you start a new chat with it.",
        "改动保存在当前会话的角色卡中。用这张卡新聊时可以使用新的开场白。",
    ) else null,
)

private fun historicalSpeakerControls(
    names: List<String>,
    save: (Map<String, LibraryCharacter<SessionSummary>?>, () -> Unit) -> Unit,
) = HistoricalSpeakerControls(
    names = names,
    title = tr("Recover speakers from history", "从历史找回发言角色"),
    explanation = tr("Review the cards to add to this chat’s speaker list.", "核对要加入发言名单的角色卡。"),
    chooseCard = tr("Choose a card for this speaker.", "为这位发言人选择角色卡。"),
    noMatch = tr("Choose a card", "选择角色卡"),
    multipleMatches = tr("Multiple cards match", "找到多张匹配的卡"),
    skip = tr("Skip this speaker", "跳过这位发言人"),
    skipped = tr("Skipped", "已跳过"),
    add = { tr("Add to speaker list ($it)", "加入发言名单（$it）") },
    back = tr("Back", "返回"),
    save = save,
)

@Composable
private fun PendingChatImportDialog(state: DesktopState, tavern: DesktopTavern) {
    val pending = state.pendingChatImport ?: return
    var choosingCard by remember { mutableStateOf(false) }
    var reviewingSpeakers by remember { mutableStateOf(false) }
    val reviewSpeakersLabel = tr("Review group speakers", "核对群聊发言角色")
    if (reviewingSpeakers) {
        val cards by rememberSpeakerLibrary(state.characterLibraryRevision, tavern::listCharacters)
        val controls = historicalSpeakerControls(pending.preview.groupSpeakers) { selection, done ->
            tavern.selectChatImportSpeakers(pending, selection, done)
        }.copy(
            title = reviewSpeakersLabel,
            explanation = tr(
                "Choose which saved cards to use for these speakers when you continue the chat.",
                "为这些发言人选择续聊时要用的已保存角色卡。",
            ),
            add = { count ->
                if (count == 0) tr("Clear speaker list", "清空发言名单")
                else tr("Use speaker list ($count)", "使用发言名单（$count）")
            },
            initialAssignments = pending.preview.groupAssignments,
            suggestUnassigned = false,
        )
        HistoricalSpeakersDialog(
            controls, cards, characterListLabels(), !state.busy,
            error = state.feedback?.takeIf { it == chatImportSpeakersError() },
            close = { reviewingSpeakers = false },
        )
        return
    }
    val cardFileLabel = tr("Choose card file", "选择角色卡文件")
    val chooseCardLabel = tr("Choose a role card", "选择角色卡")
    val worldBookFileLabel = tr("Choose world book file", "选择世界书文件")
    if (choosingCard) {
        ChatCharacterPicker(
            title = chooseCardLabel,
            hint = tr("Choose who will reply after you import this chat.", "选择导入后要用来续聊的角色。"),
            importLabel = cardFileLabel,
            closeLabel = tr("Back", "返回"),
            listLabels = characterListLabels(),
            enabled = !state.busy,
            error = state.feedback?.takeIf { it == chatImportCardError() },
            revision = state.characterLibraryRevision,
            load = tavern::listCharacters,
            loadPortrait = { tavern.readLibraryPortrait(it)?.let(::decodeCardPortrait) },
            sourceLabel = { librarySourceLabel(it) },
            choose = { tavern.selectChatImportCard(pending, it) { choosingCard = false } },
            importCard = {
                chooseFile(cardFileLabel, characterCardFilter())?.let {
                    tavern.selectChatImportCard(pending, it) { choosingCard = false }
                }
            },
            close = { choosingCard = false },
            recentSpeakers = emptyList(),
            recentHeading = "",
            libraryHeading = tr("Characters", "角色库"),
            chooseSavedSpeaker = {},
        )
        return
    }
    ChatImportPreviewDialog(
        preview = pending.preview,
        labels = ChatImportPreviewLabels(
            title = tr("Review chat import", "预览聊天导入"),
            unnamed = tr("Free chat", "自由聊天"),
            messages = { count -> tr("Messages · $count", "$count 条消息") },
            recent = { shown, total -> tr("Latest $shown of $total messages", "显示最近 $shown 条消息，共 $total 条") },
            card = { tr("Character · $it", "角色 · $it") },
            matchedCard = { tr("Matched saved card · $it", "已匹配角色卡 · $it") },
            chooseCard = chooseCardLabel,
            changeCard = tr("Change card", "更换角色卡"),
            clearCard = tr("Remove card", "移除角色卡"),
            reviewSpeakers = reviewSpeakersLabel,
            assignedSpeakers = { assigned, total ->
                tr("Speakers with a role card · $assigned of $total", "$total 位发言人中已有 $assigned 位关联角色卡")
            },
            speakerSettingsLimited = tr(
                "These role cards are too large to attach together. Choose fewer cards, or import just the chat history.",
                "这些角色卡的设定合计超过上限。可以少选几张卡，也可以先导入聊天记录。",
            ),
            worldBook = { tr("World book · $it", "世界书 · $it") },
            missingWorldBook = { tr("Linked world book missing · $it", "关联世界书缺失 · $it") },
            chooseWorldBook = worldBookFileLabel,
            changeWorldBook = tr("Change world book file", "更换世界书文件"),
            clearWorldBook = tr("Remove world book", "移除世界书"),
            worldBookLimited = worldInfoLimited(),
            hasDraft = tr("Includes an unsent draft", "包含未发送的草稿"),
            empty = tr("This chat has no messages.", "这条会话没有消息。"),
            player = tr("You", "你"),
            assistant = pending.preview.card?.name ?: tr("Assistant", "助手"),
            picture = tr("Picture message", "图片消息"),
            confirm = tr("Import as new chat", "导入为新会话"),
            cancel = tr("Cancel", "取消"),
        ),
        saving = state.busy,
        error = state.feedback?.takeIf { it == chatImportSaveError() || it == chatImportWorldBookError() },
        close = { tavern.dismissChatImport(pending) },
        confirm = { tavern.confirmChatImport(pending) },
        chooseCard = { choosingCard = true },
        clearCard = { tavern.clearChatImportCard(pending) },
        chooseWorldBook = {
            val filter = FileNameExtensionFilter(tr("World info (JSON)", "世界书（JSON）"), "json")
            chooseFile(worldBookFileLabel, filter)?.let { tavern.selectChatImportWorldBook(pending, it) }
        },
        clearWorldBook = { tavern.selectChatImportWorldBook(pending, null) },
        reviewSpeakers = { reviewingSpeakers = true },
    )
}

@Composable
private fun EmptyChat(emptyHome: Boolean, startChat: () -> Unit, enabled: Boolean, resume: (@Composable () -> Unit)?) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(tr("What’s on your mind?", "聊点什么？"), style = MaterialTheme.typography.headlineMedium.copy(fontFamily = FontFamily.Serif))
        if (resume != null) resume() else Text(
            if (emptyHome) tr("You can chat without a character card.", "没有角色卡也可以直接聊天。")
            else tr("Start a chat, or choose a conversation from the sidebar.", "开始聊天，或在侧栏打开最近会话。"),
        )
        if (!emptyHome) Button(onClick = startChat, enabled = enabled) { Text(tr("New chat", "开始聊天")) }
    }
}

private fun backgroundReplyLabel(chat: DesktopSession): String {
    val title = sessionTitle(chat.summary)
    return tr("Replying in $title", "正在「${title}」中回复")
}

@Composable
private fun ChatMessageTranslationDialog(
    chatId: UUID,
    message: String,
    connected: Boolean,
    inlineTranslation: SavedMessageTranslation?,
    tavern: DesktopTavern,
    copy: (String) -> Unit,
    readInChat: (SavedMessageTranslation) -> Unit,
    dismiss: () -> Unit,
) {
    MessageTranslationDialog(
        original = message,
        preferredLocale = java.util.Locale.getDefault(),
        labels = MessageTranslationLabels(
            title = tr("Translate message", "翻译消息"),
            hint = tr("Sends only this message’s text to the chat’s model.", "只将这条消息的文字发送给本会话使用的模型。"),
            target = tr("Translate to", "译成"),
            translate = tr("Translate", "翻译"),
            translateAgain = tr("Translate again", "重新翻译"),
            stop = tr("Stop", "停止"),
            pending = tr("Translating…", "正在翻译…"),
            showOriginal = tr("Show original", "查看原文"),
            showTranslation = tr("Show translation", "查看译文"),
            readInChat = tr("Read in chat", "在聊天中查看"),
            copy = tr("Copy translation", "复制译文"),
            connect = tr("Model connection", "模型连接"),
            connectionNeeded = tr("Connect a model for this chat to translate messages.", "为此会话连接模型后即可翻译消息。"),
            close = tr("Close", "关闭"),
            error = { reason ->
                when (reason) {
                    "translation_connection" -> tr("Connect a model for this chat to translate messages.", "为此会话连接模型后即可翻译消息。")
                    "translation_timeout" -> tr("Translation took too long. Try again.", "翻译超时，请重试。")
                    "output_limit" -> tr("The model cut off the translation. Try a model with a longer output limit.", "模型截断了译文，请尝试输出上限更高的模型。")
                    "auth" -> tr("Check the API key and model access.", "请检查 API Key 和模型权限。")
                    "quota" -> quotaError()
                    "rate" -> rateLimitError()
                    "network" -> tr("Couldn’t reach the model service.", "无法连接模型服务。")
                    "endpoint" -> tr("Check the service address and model ID.", "请检查服务地址和模型 ID。")
                    "model_unavailable" -> modelUnavailableError()
                    "request_size" -> requestSizeError()
                    "context_length" -> tr("This message exceeds the model’s context window. Choose a model that accepts longer messages.", "这条消息超过模型的上下文上限。请选择能处理更长消息的模型。")
                    else -> tr("Couldn’t translate this message. Try again.", "无法翻译这条消息，请重试。")
                }
            },
        ),
        connected = connected,
        inlineTranslation = inlineTranslation,
        loadSaved = { tavern.savedMessageTranslations(chatId, message) },
        request = { text, language -> tavern.translateChatMessage(chatId, text, language) },
        configure = { dismiss(); tavern.configureForChat() },
        copy = { text -> copy(text); dismiss() },
        readInChat = readInChat,
        dismiss = dismiss,
    )
}

@Composable
private fun ColumnScope.ChatPane(
    tavern: DesktopTavern,
    state: DesktopState,
    active: DesktopSession,
    copy: (String) -> Unit,
    replyText: State<String>,
    findShortcut: ChatFindShortcut,
    back: (() -> Unit)?,
    compactHeight: Boolean,
    liveReplyContinuationStatus: String?,
) {
    val draftEditorLabels = DraftEditorLabels(
        expand = tr("Expand draft", "展开草稿"),
        title = tr("Edit draft", "编辑草稿"),
        field = tr("Message", "消息"),
        lengthWarning = messageLengthWarning(),
        save = tr("Save draft", "保存草稿"),
        send = tr("Send", "发送"),
        cancel = tr("Cancel", "取消"),
        discardTitle = tr("Discard draft changes?", "放弃草稿改动？"),
        discardMessage = tr("The draft you had before opening the editor will be kept.", "展开编辑器之前的草稿会保留。"),
        discard = tr("Discard changes", "放弃改动"),
        keepEditing = tr("Keep editing", "继续编辑"),
        attachmentCount = state.draftImages.size.takeIf { it > 0 }?.let {
            tr(if (it == 1) "1 attachment" else "$it attachments", "$it 个附件")
        },
    )
    val turns = active.backup.turns
    val chapters = remember(turns) {
        turns.mapIndexedNotNull { index, turn -> turn.chapter?.let { index to it } }
    }
    val previewActions = chatPreviewActions(turns, state.draft, state.draftImages)
    val replyRoundLabels = conversationReplyRoundLabels(
        hasDraft = state.hasDraft,
        canKeepDraft = state.hasDraft && (ChatPreviewAction.Next in previewActions || ChatPreviewAction.Retry in previewActions),
    )
    val reviewableActions = previewActions.filterNot(state::needsSpeakerChoice)
    val mentions = active.speakerMentions.takeIf { state.temporaryReplySnapshot == null }
    val draftMention = mentions?.target(state.draft)
    val waitingForReply = ChatPreviewAction.Retry in previewActions
    val canContinueReply = ChatPreviewAction.Continue in previewActions && state.modelRecovery == null
    val firstModelMessage = remember(turns) { turns.indexOfFirst { it.includedInModelHistory } }
    val hasModelHistory = firstModelMessage >= 0
    val interactive = state.canModifyChats
    val replyContinuationStatus = liveReplyContinuationStatus ?: tr("This reply is unfinished.", "这条回复尚未写完。").takeIf {
        state.feedback == null && interactive && canContinueReply && active.hasUnfinishedReply
    }
    var edit by remember(active.summary.id) { mutableStateOf<Int?>(null) }
    var deletingMessages by remember(active.summary.id) { mutableStateOf(false) }
    var managingMessageContext by remember(active.summary.id) { mutableStateOf(false) }
    var deletingMessage by remember(active.summary.id) { mutableStateOf<Int?>(null) }
    var showBranches by remember(active.summary.id) { mutableStateOf(false) }
    val branchQuery = remember(active.summary.id) { mutableStateOf("") }
    var compareBranchId by remember(active.summary.id) { mutableStateOf<UUID?>(null) }
    val branches = remember(active.summary, state.sessions, state.deletedStorySources) {
        storyBranches(active.summary, state.sessions, SessionSummary::id, SessionSummary::branchSourceId, state.deletedStorySources)
    }
    var branchingMessage by remember(active.summary.id) { mutableStateOf<Int?>(null) }
    var managingReplyVersions by remember(active.summary.id) { mutableStateOf(false) }
    var renaming by remember(active.summary.id) { mutableStateOf(false) }
    var savingTemplate by remember(active.summary.id) { mutableStateOf(false) }
    var editingRole by remember(active.summary.id) { mutableStateOf(false) }
    var continueCharacter by remember(active.summary.id) { mutableStateOf(false) }
    var selectReplyCharacter by remember(active.summary.id) { mutableStateOf(false) }
    var speakerListOpen by remember(active.summary.id) { mutableStateOf(false) }
    var replyRoundOpen by remember(active.summary.id) { mutableStateOf(false) }
    var roundPreviewKeys by remember(active.summary.id) { mutableStateOf(arrayListOf<String>()) }
    var roundPreviewKeepsDraft by remember(active.summary.id) { mutableStateOf(false) }
    val roundSpeakers = remember(active.card, active.savedReplyCharacters) {
        replyRoundOptions(active.card, active.savedReplyCharacters)
    }
    val pausedRound = state.unfinishedReplyRounds[active.summary.id]?.takeIf {
        it.matches(turns.size, turns.lastOrNull())
    }
    val savedRound = remember(roundSpeakers, active.backup.replyRoundOrder) {
        chooseReplyRound(roundSpeakers, active.backup.replyRoundOrder)
    }
    var showCardDetails by remember(active.summary.id) { mutableStateOf(false) }
    var editingCharacter by remember(active.summary.id) { mutableStateOf(false) }
    var worldInfoOpen by remember(active.summary.id) { mutableStateOf(false) }
    var worldInfoAttachment by remember(active.summary.id) { mutableStateOf<String?>(null) }
    var worldInfoEntry by remember(active.summary.id) { mutableStateOf<LoreTrialEditTarget?>(null) }
    var worldTrialLine by remember(active.summary.id) { mutableStateOf("") }
    var exportingChatbox by remember(active.summary.id) { mutableStateOf(false) }
    var memoryOpen by remember(active.summary.id) { mutableStateOf(false) }
    var memoryMessageIndices by remember(active.summary.id) { mutableStateOf(emptyList<Int>()) }
    var chapterMemoryDraft by remember(active.summary.id) { mutableStateOf<String?>(null) }
    var chapterMemorySaveRevision by remember(active.summary.id) { mutableStateOf(0) }
    var chaptersOpen by remember(active.summary.id) { mutableStateOf(false) }
    var chapterDirectoryStart by remember(active.summary.id) { mutableIntStateOf(0) }
    var expandChapterDetails by remember(active.summary.id) { mutableStateOf(false) }
    var chapterMessageIndex by remember(active.summary.id) { mutableStateOf<Int?>(null) }
    val chapterLabels = chapterLabels()
    var messageToTranslate by remember(active.summary.id) { mutableStateOf<MessageTranslationTarget<Int>?>(null) }
    var inlineTranslation by remember(active.summary.id) { mutableStateOf<InlineMessageTranslation<Int>?>(null) }
    var quoteMessageIndex by remember(active.summary.id) { mutableStateOf<Int?>(null) }
    var replyInstructionsOpen by remember(active.summary.id) { mutableStateOf(false) }
    var authorNoteOpen by remember(active.summary.id) { mutableStateOf(false) }
    var promptOverridesOpen by remember(active.summary.id) { mutableStateOf(false) }
    var generationHistoryFirst by remember(active.summary.id) { mutableStateOf<Boolean?>(null) }
    var tokenUsageOpen by remember(active.summary.id) { mutableStateOf(false) }
    var requestPreviewOpen by remember(active.summary.id) { mutableStateOf(false) }
    LaunchedEffect(reviewableActions.isEmpty()) {
        if (reviewableActions.isEmpty()) requestPreviewOpen = false
    }
    var confirmingDeletion by remember(active.summary.id) { mutableStateOf(false) }
    var bookmarksOpen by remember(active.summary.id) { mutableStateOf(false) }
    var bookmarkMemorySaveRevision by remember(active.summary.id) { mutableStateOf(0) }
    var searching by remember(active.summary.id) { mutableStateOf(false) }
    var searchQuery by remember(active.summary.id) { mutableStateOf("") }
    var activeSearch by remember(active.summary.id) { mutableStateOf("") }
    var activeSearchBookmarkedOnly by remember(active.summary.id) { mutableStateOf(false) }
    var searchBookmarkedOnly by remember(active.summary.id) { mutableStateOf(false) }
    var activeSearchBySpeaker by remember(active.summary.id) { mutableStateOf(false) }
    var searchBySpeaker by remember(active.summary.id) { mutableStateOf(false) }
    var lookupStartedAtLatest by remember(active.summary.id) { mutableStateOf(false) }
    var browsingReadingLocations by remember(active.summary.id) { mutableStateOf(false) }
    var readingBeforeLookup by remember(active.summary.id) { mutableStateOf<Pair<ChatReadingPosition, ChatTurn>?>(null) }
    var highlightedMessage by remember(active.summary.id) { mutableStateOf<Int?>(null) }
    var searchReveal by remember(active.summary.id) { mutableStateOf<MessageSearchReveal?>(null) }
    val generating = state.replyingHere
    val bottomItems = if (generating) 2 else 1
    val messageList = key(active.summary.id) {
        val initial = remember {
            val saved = active.validReadingPosition
            val index = active.openingMessage?.key ?: saved?.messageKey?.toInt()
            if (index == null || index !in turns.indices) 0 to 0
            else (turns.lastIndex - index + bottomItems) to (saved?.scrollOffset?.takeIf { active.openingMessage == null } ?: 0)
        }
        rememberLazyListState(initial.first, initial.second)
    }
    LaunchedEffect(active.summary.id, active.openingMessage) {
        val opening = active.openingMessage ?: return@LaunchedEffect
        val index = opening.key
        if (index in turns.indices) {
            messageList.scrollToItem(turns.lastIndex - index + bottomItems)
            val term = opening.searchTerm?.trim()?.takeIf { it.isNotEmpty() }
            readingBeforeLookup = active.validReadingPosition?.takeIf { opening.temporary }?.let { position ->
                turns.getOrNull(position.messageKey.toInt())?.let { turn -> position to turn }
            }
            activeSearch = term.orEmpty()
            activeSearchBookmarkedOnly = opening.bookmarkedOnly
            activeSearchBySpeaker = false
            browsingReadingLocations = opening.temporary && term == null
            lookupStartedAtLatest = opening.temporary && readingBeforeLookup == null
            highlightedMessage = index
            searchReveal = term?.let(::MessageSearchReveal)
        }
        tavern.clearOpeningMessage(active.summary.id, opening)
    }
    val focus = LocalFocusManager.current
    fun openStoryBranches() {
        focus.clearFocus()
        branchQuery.value = ""
        compareBranchId = null
        showBranches = true
    }
    val activeBranch = branches.firstOrNull { it.isCurrent }
    val branchReturn = activeBranch?.availableSource?.takeIf { state.canSwitchChats }?.let { source ->
        ConversationMenuAction(
            if (activeBranch.source != null) tr("Back to source chat", "回到原会话")
            else tr("Back to earlier chat", "回到上级会话"),
        ) {
            focus.clearFocus()
            tavern.open(source.id)
        }
    }
    fun openWorldInfo(bookName: String? = null, entry: LoreTrialEditTarget? = null) {
        focus.clearFocus()
        worldInfoAttachment = (entry as? LoreTrialEditTarget.Book)?.attachedName ?: bookName
        worldInfoEntry = entry
        worldInfoOpen = true
    }
    fun openChapterDirectory(messageIndex: Int, expandChapter: Boolean = false) {
        focus.clearFocus()
        chapterDirectoryStart = messageIndex
        expandChapterDetails = expandChapter
        chaptersOpen = true
    }
    val generateNextReply: (() -> Unit)? = if (
        interactive && ChatPreviewAction.Next in previewActions && pausedRound == null && state.modelRecovery == null
    ) ({
        focus.clearFocus()
        tavern.send(ReplyAction.Next)
    }) else null
    val composerFocus = remember { FocusRequester() }
    fun openReplyVersions(index: Int) {
        focus.clearFocus()
        managingReplyVersions = true
        branchingMessage = index
    }
    var focusDraft by remember { mutableStateOf(false) }
    var playerDraftOpen by remember(active.summary.id) { mutableStateOf(false) }
    var viewedImage by remember(active.summary.id) { mutableStateOf<ChatImage?>(null) }
    val openImageLabel = tr("View image", "查看图片")
    LaunchedEffect(focusDraft) {
        if (focusDraft) {
            composerFocus.requestFocus()
            focusDraft = false
        }
    }
    val saveQuotedDraft: (String) -> Unit = { draft ->
        tavern.draft(draft)
        quoteMessageIndex = null
        focusDraft = true
    }
    val scope = rememberCoroutineScope()
    val speaker = remember(active.summary.id) { MacReplySpeaker() }
    val speech = remember(scope, speaker) { ReplySpeech<Int>(scope, speaker::speak) }
    val speechState by speech.state.collectAsState()
    val speechLabels = MessageSpeechLabels(
        read = tr("Read aloud", "朗读"),
        readTranslation = tr("Read translation aloud", "朗读译文"),
        resume = tr("Resume reading", "继续朗读"),
        stop = tr("Stop reading", "停止朗读"),
    )
    fun visibleTranslationFor(index: Int, turn: ChatTurn): SavedMessageTranslation? =
        inlineTranslation?.forMessage(index, turn.content)?.takeUnless { highlightedMessage == index && searchReveal != null }
    DisposableEffect(speech) { onDispose { speech.stop() } }
    LaunchedEffect(speech, turns, inlineTranslation, highlightedMessage, searchReveal) {
        speech.stopIfChanged { index ->
            turns.getOrNull(index)?.let { turn ->
                replySpeechSource(turn.content, turn.role == "user", visibleTranslationFor(index, turn))
            }
        }
    }
    var pendingReveal by remember(active.summary.id) { mutableStateOf<Pair<Int, MessageSearchReveal?>?>(null) }
    fun revealMessage(index: Int, term: String? = null) {
        if (index !in turns.indices) return
        highlightedMessage = index
        searchReveal = null
        pendingReveal = index to term?.let(::MessageSearchReveal)
    }
    LaunchedEffect(messageList, pendingReveal, turns.size, generating) {
        val (index, reveal) = pendingReveal ?: return@LaunchedEffect
        if (index in turns.indices) {
            messageList.scrollToItem(turns.lastIndex - index + bottomItems)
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
        highlightedMessage = null
        readingBeforeLookup = null
        searchReveal = null
        pendingReveal = null
    }
    val returnPosition = remember(readingBeforeLookup, turns) {
        readingBeforeLookup?.let { (position, turn) ->
            position.takeIf {
                turns.size >= position.messageCount && turns.getOrNull(position.messageKey.toInt()) == turn
            }
        }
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
        lookupStartedAtLatest -> ReadingPositionAction(tr("Back to latest", "回到最新消息")) {
            returnFromLookup(0)
        }
        returnPosition != null -> ReadingPositionAction(tr("Back to reading position", "回到原阅读位置")) {
            returnFromLookup(turns.lastIndex - returnPosition.messageKey.toInt() + bottomItems, returnPosition.scrollOffset)
        }
        else -> null
    }
    fun saveVisibleReadingPosition(): ChatReadingPosition? {
        val position = messageList.captureReadingPosition(turns.size)
        if (!messageList.canScrollBackward || position != null) {
            tavern.rememberReadingPosition(active.summary.id, position)
        }
        return position
    }
    fun rememberLookupOrigin(): ChatReadingPosition? {
        lookupStartedAtLatest = !messageList.canScrollBackward
        val position = saveVisibleReadingPosition()
        readingBeforeLookup = position?.let {
            turns.getOrNull(it.messageKey.toInt())?.let { turn -> it to turn }
        }
        return position
    }
    fun openReadingLocation(index: Int, term: String? = null) {
        if (index !in turns.indices) return
        if (returnToReading == null || (activeSearch.isEmpty() && !browsingReadingLocations)) rememberLookupOrigin()
        browsingReadingLocations = true
        activeSearch = ""
        activeSearchBookmarkedOnly = false
        activeSearchBySpeaker = false
        revealMessage(index, term)
    }
    val readingLocationActions = ReadingLocationActions(
        returnToReading,
        ReadingPositionAction(tr("Keep reading here", "在这里接着读"), enabled = pendingReveal == null) {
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
    val canFindMessages = turns.isNotEmpty() && !state.busy && !state.committingMessage
    RegisterChatFindShortcut(findShortcut, enabled = canFindMessages && !state.configuring && !searching, open = ::openChatSearch)
    val assistant = active.card?.name ?: tr("Assistant", "助手")
    val user = active.backup.userName.ifBlank { tr("You", "你") }
    val searchTerm = if (searching) searchQuery else activeSearch
    val searchableMessages = if (searchTerm.isNotBlank()) remember(turns, user, assistant) {
        turns.map { message ->
            SearchableChatMessage(message.content, message.speakerName ?: if (message.role == "user") user else assistant, message.bookmarked)
        }
    } else emptyList()
    val searchMatches = rememberChatMessageMatches(
        searchableMessages, searchTerm,
        bookmarkedOnly = if (searching) searchBookmarkedOnly else activeSearchBookmarkedOnly,
        bySpeaker = if (searching) searchBySpeaker else activeSearchBySpeaker,
    )
    val messageLabels = MessageLabels(
        tr("Message actions", "消息操作"),
        tr("Copy message", "复制消息"),
        tr("Translate message", "翻译消息"),
        { tr("Translation · $it", "译文 · $it") },
        tr("Show original", "查看原文"),
        tr("Quote message", "引用消息"),
        tr("Bookmark message", "收藏消息"),
        tr("Remove bookmark", "取消收藏"),
        tr("Bookmarked", "已收藏"),
        tr("Exclude from model context", "不发给模型"),
        tr("Include in model context", "重新纳入上下文"),
        tr("Excluded from model context", "模型不可见"),
        tr("Add to memory", "加入会话记忆"),
        tr("Copy code", "复制代码"),
        tr("Edit message", "编辑消息"),
        tr("Edit reply", "编辑回复"),
        tr("Branch from here", "从这里分支"),
        tr("Regenerate in new branch", "新建分支并重新生成"),
        tr("Reply versions", "回复版本"),
        tr("Extend this reply", "续写这条回复"),
        tr("Generate next reply", "生成下一条回复"),
        tr("Use as next speaker", "让此角色下次发言"),
        tr("Delete message", "删除消息"),
        MessageLinkLabels(
            tr("Open external link?", "打开外部链接？"),
            tr("Open link", "打开链接"),
            tr("Cancel", "取消"),
            tr("Couldn’t open this link.", "无法打开这个链接。"),
        ),
        addChapter = chapterLabels.add,
        editChapter = chapterLabels.edit,
        searchSource = tr("Match in Markdown source", "匹配 Markdown 原文"),
    )
    val portraitBytes = remember(active.backup.originalCard) {
        active.backup.originalCard?.takeIf { CharacterCards.format(it) != CardFormat.Json }
    }
    val messagePortrait = rememberCharacterPortrait(portraitBytes) { portraitBytes?.let(::decodeCardPortrait) }
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (back != null) TavernIconButton(TavernSymbol.Back, tr("Back to chats", "返回会话列表"), back)
        if (active.card != null) {
            CharacterAvatar(assistant, messagePortrait, 44.dp)
        }
        ChatHeaderIdentity(
            title = sessionTitle(active.summary),
            titleStyle = MaterialTheme.typography.headlineSmall,
            compactHeight = compactHeight,
            modifier = Modifier.weight(1f),
            branchPicker = if (branches.isNotEmpty()) {
                ChatHeaderBranchPicker(tr("Story branches", "剧情分支"), state.canSwitchChats, ::openStoryBranches)
            } else null,
        ) { pickerModifier ->
            key(active.summary.id) {
                ChatModelPicker(
                    profiles = state.profiles,
                    modelOverride = state.modelOverride,
                    labels = chatModelLabels(),
                    searchLabels = savedModelSearchLabels(),
                    enabled = interactive,
                    connectionName = { connectionName(it) },
                    select = tavern::selectChatModel,
                    selectDefault = tavern::selectDefaultModel,
                    openSettings = tavern::configure,
                    openChatSettings = tavern::configureForChat,
                    modifier = pickerModifier,
                )
            }
        }
        key(active.summary.id) {
            ChatHeaderActions(
                title = tr("Chat settings", "会话设置"),
                findLabel = tr("Find in chat", "查找消息"),
                conversationTitle = tr("Manage chat", "会话管理"),
                charactersTitle = tr("Characters and speakers", "角色与发言"),
                advancedTitle = tr("Model and prompts", "模型与提示词"),
                filesTitle = tr("Import and export", "导入与导出"),
                close = tr("Close", "关闭"),
                enabled = interactive,
                canFindMessages = canFindMessages,
                find = ::openChatSearch,
                hasCharacter = active.card != null,
                hasMessages = turns.isNotEmpty(),
                hasBranches = branches.isNotEmpty(),
                branchReturn = branchReturn,
                hasSpeakerShortcut = state.nextSpeaker != null || active.backup.savedReplyCharacterIds.isNotEmpty(),
                hasNamedSpeakers = remember(turns, active.backup.alternativeSpeakers) {
                    turns.any { it.speakerName != null } ||
                        active.backup.alternativeSpeakers.values.any { names -> names.any { it != null } }
                },
                hasMemory = active.backup.memory.isNotBlank(),
                includeMemoryLabel = tr("Include conversation memory", "包含会话记忆"),
                includeDraftLabel = tr("Include unsent drafts and images", "包含未发送的草稿和图片").takeIf { state.hasDraft },
                hasAuthorNote = active.backup.authorNote != null,
                hasPromptOverrides = !active.backup.promptOverrides.isEmpty,
                includeAuthorNoteLabel = tr("Include author’s note", "包含作者备注"),
                includePromptOverridesLabel = tr("Include scenario and prompts", "包含场景与提示词"),
                exportLabel = tr("Continue to save", "继续保存"),
                cancelLabel = tr("Cancel", "取消"),
                canPreviewRequest = reviewableActions.isNotEmpty(),
                archived = active.summary.isArchived,
                label = { chatOptionLabel(it, active.summary) },
                onSelect = { option, options, includeDraft ->
                    when (option) {
                        ChatOption.StoryBranches -> openStoryBranches()
                        ChatOption.BookmarkedMessages -> { focus.clearFocus(); bookmarksOpen = true }
                        ChatOption.Chapters -> openChapterDirectory(
                            messageList.readingMessageIndex(turns.size, bottomItems),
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
                        ChatOption.TogglePin -> tavern.setPinned(!active.summary.isPinned)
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
                        ChatOption.WorldInfo -> openWorldInfo()
                        ChatOption.ToggleArchive -> tavern.setArchived(!active.summary.isArchived)
                        ChatOption.Delete -> confirmingDeletion = true
                        ChatOption.ExportChatbox -> exportingChatbox = true
                        ChatOption.ExportBackup, ChatOption.ExportMarkdown, ChatOption.ExportHtml, ChatOption.ExportSillyTavern,
                        ChatOption.ExportSillyTavernGroup,
                        ChatOption.ExportCard, ChatOption.ImportSillyTavern -> transferChat(option, tavern, active, options, includeDraft)
                    }
                },
            )
        }
    }
    HorizontalDivider()
    MessageBranchSnackbar(
        notice = state.messageBranchNotice,
        activeId = active.summary.id,
        sourceId = activeBranch?.source?.id,
        message = tr("Story branch created.", "已创建剧情分支。"),
        sourceAction = tr("Jump to source message", "定位原会话消息"),
        openSource = { key ->
            activeBranch?.source?.let { source ->
                focus.clearFocus()
                tavern.open(source.id, revealMessageIndex = key)
            }
        },
        dismiss = tavern::dismissMessageBranchNotice,
    )
    state.replyChat?.takeUnless { generating }?.let { chat ->
        BackgroundReplyButton(
            backgroundReplyLabel(chat), state.canSwitchChats,
            { focus.clearFocus(); tavern.open(chat.summary.id) },
        )
    }
    if (activeSearch.isNotEmpty()) {
        val selectedPosition = remember(searchMatches, highlightedMessage) {
            searchMatches?.indexOfFirst { it.messageIndex == highlightedMessage } ?: -1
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
            labels = ChatSearchNavigationLabels(
                bySpeaker = tr("By speaker", "按发言人"),
                bookmarkedOnly = tr("Bookmarks only", "仅搜收藏"),
                edit = tr("Edit chat search", "修改搜索"),
                older = tr("Older match", "较早的匹配"),
                newer = tr("Newer match", "较新的匹配"),
                latest = tr("Jump to latest", "回到最新消息"),
            ),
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
        chapters, messageList, turns.size, bottomItems, chapterLabels, ::openChapterDirectory,
    )
    ChatHistory(
        state = messageList,
        latestReplyKey = turns.lastIndex.takeIf { turns.lastOrNull()?.role == "assistant" },
        newestUserMessageIndex = remember(turns) { turns.indexOfLast { it.role == "user" } },
        messageCount = turns.size,
        recordReadingPosition = !state.busy,
        pauseReadingPosition = searching || activeSearch.isNotEmpty() || browsingReadingLocations ||
            active.openingMessage?.temporary == true,
        readingLocationActions = readingLocationActions.takeIf { browsingReadingLocations && activeSearch.isEmpty() },
        onNewUserMessage = {
            if (browsingReadingLocations || activeSearch.isNotEmpty()) {
                closeChatSearch()
                tavern.rememberReadingPosition(active.summary.id, null)
            }
        },
        saveReadingPosition = { tavern.rememberReadingPosition(active.summary.id, it) },
        jumpLabel = null,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = if (compactHeight) 4.dp else 12.dp),
    ) {
        if (generating) {
            item(key = StreamingReplyKey) {
                StreamingReply(
                    replyText,
                    speaker = state.replyingSpeaker ?: assistant,
                    pendingLabel = if (state.thinking) tr("Model is thinking…", "模型正在思考…")
                        else tr("Waiting for a reply…", "正在等待回复…"),
                    labels = messageLabels,
                )
            }
        }
        itemsIndexed(turns.asReversed(), key = { reversed, _ -> turns.lastIndex - reversed }) { reversed, turn ->
            val index = turns.lastIndex - reversed
            val own = turn.role == "user"
            val translation = visibleTranslationFor(index, turn)
            val speaker = turn.speakerName ?: if (own) user else assistant
            val replies = active.backup.alternatives[index].orEmpty()
            val selectedReply = replies.indexOf(turn.content)
            val hasReplyVersions = replies.size > 1 && selectedReply >= 0
            MessageBubble(
                speaker,
                turn.content, own, messageLabels, copy = copy.takeIf { turn.content.isNotBlank() },
                showAvatar = !own && (active.card != null || turn.replyCharacterId != null),
                portrait = messagePortrait.takeIf { speaker == assistant && turn.replyCharacterId == null },
                chapterTitle = turn.chapter?.title,
                openChapter = turn.chapter?.let { { openChapterDirectory(index, expandChapter = true) } },
                editChapter = if (interactive) ({
                    focus.clearFocus()
                    chapterMessageIndex = index
                }) else null,
                speechAction = speech.messageAction(
                    index, replySpeechSource(turn.content, own, translation), speechState, speechLabels,
                ),
                attachment = turn.images.takeIf { it.isNotEmpty() }?.let { images ->
                    {
                        MessageImagePreviews(
                            images, if (compactHeight) 104.dp else 168.dp,
                            label = { index -> tr("Attached image ${index + 1}", "已添加的图片 ${index + 1}") },
                            decode = ::decodeChatThumbnail, openLabel = openImageLabel,
                            onOpen = { focus.clearFocus(); viewedImage = it },
                        )
                    }
                },
                edit = if (interactive) ({
                    focus.clearFocus()
                    edit = index
                }) else null,
                searchResultLabel = if (highlightedMessage == index) tr("Selected message", "已定位的消息") else null,
                searchReveal = searchReveal.takeIf { highlightedMessage == index },
                branch = if (interactive) ({
                    focus.clearFocus()
                    managingReplyVersions = false
                    if (hasReplyVersions) branchingMessage = index
                    else tavern.branchFromMessage(index)
                }) else null,
                regenerateInBranch = if (
                    interactive && state.modelRecovery == null && !own && index < turns.lastIndex &&
                    hasModelHistory && index > firstModelMessage && turn.includedInModelHistory
                ) ({
                    focus.clearFocus()
                    tavern.branchFromMessage(index, regenerate = true)
                }) else null,
                replyVersions = if (interactive && hasReplyVersions) ({ openReplyVersions(index) }) else null,
                replyVersionPosition = if (hasReplyVersions && index != turns.lastIndex) {
                    "${selectedReply + 1} / ${replies.size}"
                } else null,
                continueReply = if (interactive && index == turns.lastIndex && ChatPreviewAction.Continue in previewActions) ({
                    focus.clearFocus()
                    tavern.send(ReplyAction.Continue)
                }) else null,
                nextReply = generateNextReply.takeIf { index == turns.lastIndex },
                reuseSpeaker = turn.replyCharacterId?.takeIf { interactive }?.let { cardId ->
                    {
                        focus.clearFocus()
                        tavern.selectSavedReplyCharacter(active.summary.id, cardId)
                    }
                },
                delete = if (interactive) ({
                    focus.clearFocus()
                    deletingMessage = index
                }) else null,
                addToMemory = if (interactive && turn.content.isNotBlank()) ({
                    focus.clearFocus()
                    memoryMessageIndices = listOf(index)
                    memoryOpen = true
                }) else null,
                excludedFromContext = turn.excludedFromContext,
                translation = translation,
                showOriginal = { inlineTranslation = null },
                readingKey = index,
                translate = if (interactive && turn.content.isNotBlank()) ({
                    focus.clearFocus()
                    messageToTranslate = MessageTranslationTarget(index, turn.content)
                }) else null,
                toggleContextExclusion = if (interactive) ({
                    tavern.setMessageExcluded(index, !turn.excludedFromContext)
                }) else null,
                bookmarked = turn.bookmarked,
                toggleBookmark = if (interactive && (turn.bookmarked || turn.content.isNotBlank() || turn.images.isNotEmpty())) ({
                    tavern.setMessageBookmark(index, !turn.bookmarked)
                }) else null,
                quote = if (interactive && !state.committingMessage && turn.content.isNotBlank()) ({
                    val draft = chatDraftWithQuote(tavern.state.value.draft, speaker, turn.content)
                    if (draft.length <= MAX_CHAT_DRAFT_LENGTH) saveQuotedDraft(draft)
                    else {
                        focus.clearFocus()
                        quoteMessageIndex = index
                    }
                }) else null,
            )
        }
    }
    if (interactive && turns.lastOrNull()?.role == "assistant") {
        val replies = active.backup.alternatives[turns.lastIndex].orEmpty()
        val selected = replies.indexOf(turns.last().content)
        val canGenerate = state.modelRecovery == null
        LatestReplyActions(
            selected = selected,
            count = replies.size,
            labels = LatestReplyActionsLabels(
                continueReply = tr("Extend this reply", "续写这条回复"),
                regenerate = tr("Regenerate reply", "重新生成回复"),
                previous = tr("Previous version", "上一版本"),
                next = tr("Next version", "下一版本"),
                versions = tr("Reply versions", "回复版本"),
                position = "${selected + 1} / ${replies.size}",
            ),
            enabled = interactive,
            continueReply = if (canContinueReply && replyContinuationStatus == null) ({
                focus.clearFocus()
                tavern.send(ReplyAction.Continue)
            }) else null,
            regenerate = if (canGenerate && ChatPreviewAction.Regenerate in previewActions) ({
                focus.clearFocus()
                tavern.send(ReplyAction.Regenerate)
            }) else null,
            switchReply = tavern::switchReply,
            openVersions = { openReplyVersions(turns.lastIndex) },
        )
    } else if (interactive && pausedRound == null && waitingForReply && state.nextSpeaker == null &&
        state.replyRetryAction != ReplyAction.Retry
    ) {
        TextButton(
            onClick = { focus.clearFocus(); tavern.send(ReplyAction.Retry) },
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text(if (!state.hasDraft) tr("Generate reply", "生成回复") else tr("Reply to last message", "回复上一条消息"))
        }
    }
    if (replyContinuationStatus != null) ReplyContinuationBar(
        message = replyContinuationStatus,
        continueLabel = tr("Extend this reply", "续写这条回复"),
        warning = replyContinuationStatus == interruptedReplySaved() || replyContinuationStatus == rateLimitError(replySaved = true),
        continueReply = if (interactive && canContinueReply) ({
            focus.clearFocus()
            tavern.send(ReplyAction.Continue)
        }) else null,
        switchModelLabel = tr("Switch model and continue", "换模型继续"),
        switchModel = if (interactive && canContinueReply && state.canContinueWithAnotherModel) ({
            focus.clearFocus()
            tavern.changeModelForReply()
        }) else null,
        modifier = Modifier.padding(vertical = 4.dp),
    )
    if (pausedRound != null) {
        key(active.summary.id, pausedRound) {
            PausedReplyRound(
                speakers = pausedRound.remainingSpeakers(turns.size, turns.lastOrNull(), roundSpeakers),
                availableSpeakers = pausedRound.availableSpeakers(roundSpeakers),
                labels = PausedReplyRoundLabels(
                    remaining = { tr("Still to reply · $it", "接下来由 $it 发言") },
                    unavailable = tr("A character scheduled for this round is unavailable.", "本轮有角色不可用。"),
                    resume = tr("Resume round", "继续本轮发言"),
                    switchModel = tr("Switch model and resume", "换模型继续本轮"),
                    adjust = tr("Adjust remaining speakers", "调整剩余发言"),
                    adjustInstructions = tr(
                        "Reorder or skip characters. Keep at least one to continue this round.",
                        "可以调整顺序或跳过角色。要继续本轮，请至少保留一位。",
                    ),
                    end = tr("End round", "结束本轮"),
                    endTitle = tr("End this round?", "结束本轮发言？"),
                    endMessage = tr("Skip the remaining turns and keep the replies already written.", "跳过剩余发言，保留已经写好的回复。"),
                    cancel = tr("Cancel", "取消"),
                ),
                orderLabels = replyRoundLabels,
                enabled = interactive && state.modelRecovery == null,
                busy = state.busy,
                editError = state.feedback?.takeIf { it == adjustReplyRoundError() },
                resume = { focus.clearFocus(); tavern.resumeReplyRound(active.summary.id) },
                switchModel = if (state.profiles.entries.any { it.id != state.connection?.id }) ({
                    focus.clearFocus()
                    tavern.switchModelForReplyRound(active.summary.id)
                }) else null,
                adjust = { tavern.adjustReplyRound(active.summary.id, pausedRound, it) },
                end = { tavern.endReplyRound(active.summary.id, pausedRound) },
            )
        }
    }
    if (interactive) state.nextSpeaker?.let { speaker ->
        val speakerName = roundSpeakers.firstOrNull { it.key == state.nextReplySnapshot?.id }?.displayName
            ?: speaker.chatName
        ReplyCharacterBar(
            selectedLabel = when {
                draftMention != null -> tr("Default speaker · $speakerName", "默认发言 · $speakerName")
                state.usingPreferredSpeaker -> tr("Current speaker · $speakerName", "当前发言 · $speakerName")
                else -> tr("Next reply · $speakerName", "下一位发言 · $speakerName")
            },
            optionsLabel = tr("Options", "发言设置"),
            keepLabel = if (state.usingPreferredSpeaker) null else tr("Keep this speaker", "保持此角色发言"),
            keep = tavern::keepReplyCharacter,
            saveSpeakerLabel = tr("Save to speaker list", "加入发言名单").takeUnless {
                state.nextReplySnapshot?.id?.let(active.backup.savedReplyCharacterIds::contains) == true
            },
            saveSpeaker = tavern::saveReplyCharacterForChat,
            chooseLabel = tr("Choose next speaker", "选择下一位发言角色"),
            choose = { focus.clearFocus(); selectReplyCharacter = true },
            manageLabel = tr("Manage speakers", "管理发言名单"),
            manage = { focus.clearFocus(); speakerListOpen = true },
            clearLabel = if (state.usingPreferredSpeaker) tr("Restore default speaker", "恢复默认发言")
            else tr("Clear", "取消指定"),
            clear = tavern::clearReplyCharacter,
            replyLabel = when {
                !state.hasDraft -> tr("Reply now", "立即回复")
                waitingForReply -> tr("Reply to last message", "回复上一条消息")
                else -> tr("Generate next reply", "生成下一条回复")
            },
            replyInOptions = state.hasDraft,
            reply = if (waitingForReply) ({
                focus.clearFocus()
                tavern.send(ReplyAction.Retry)
            }) else generateNextReply,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    if (interactive && state.nextSpeaker == null && active.backup.savedReplyCharacterIds.isNotEmpty()) {
        TextButton(
            onClick = { focus.clearFocus(); selectReplyCharacter = true },
            modifier = Modifier.heightIn(min = 48.dp),
        ) { Text(tr("Choose next speaker", "选择下一位发言角色")) }
    }
    ReplySpeechBar(
        state = speechState,
        reading = if (speechState.translationLocale != null) tr("Reading translation", "正在朗读译文")
        else tr("Reading reply", "正在朗读"),
        paused = tr("Reading paused", "朗读已暂停"),
        pauseLabel = tr("Pause", "暂停"),
        resumeLabel = tr("Resume", "继续"),
        pauseOrResume = speech::pauseOrResume,
        stopLabel = tr("Stop", "停止"),
        dismissLabel = tr("Close", "关闭"),
        error = when (speechState.issue) {
            SpeechIssue.Empty -> tr("This message has no text to read.", "这条消息没有可朗读的文字。")
            SpeechIssue.VoiceUnavailable -> speechState.translationLocale?.translationLabel()?.let { language ->
                tr("Install a system voice for $language to read the translation.", "请先在系统设置中安装 $language 语音，再朗读译文。")
            } ?: tr(
                "Install a system voice for the reply’s language to read it aloud.",
                "请先在系统设置中安装这条回复所用语言的声音。",
            )
            SpeechIssue.PlaybackFailed -> tr("Couldn’t read this message. Check the system speech settings.", "无法朗读这条消息。请检查系统朗读设置。")
            null -> null
        },
        stop = speech::stop,
    )
    if (activeSearch.isEmpty() && !browsingReadingLocations && messageList.canScrollBackward) {
        JumpToLatestButton(
            label = if (generating) tr("View live reply", "查看实时回复") else tr("Jump to latest", "回到最新消息"),
            jump = {
                if (generating && rememberLookupOrigin() != null) browsingReadingLocations = true
                messageList.requestScrollToItem(0)
            },
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 4.dp),
        )
    }
    key(active.summary.id) {
        ChatComposer(
            state.draft,
            tavern::draft,
            generating = generating,
            working = state.busy,
            actionsEnabled = !state.writingBackup && !state.addingDraftImagesHere && (state.partial == null || generating),
            fieldLabel = tr("Message", "消息"),
            lengthWarning = messageLengthWarning(),
            actionLabel = if (generating) tr("Stop", "停止") else tr("Send", "发送"),
            onAction = { if (generating) tavern.stop() else tavern.send() },
            optionsLabel = tr("Send options", "发送选项"),
            addWithoutReplyLabel = tr("Add without reply", "仅记入会话"),
            addWithoutReply = { focus.clearFocus(); tavern.send(ReplyAction.AddWithoutReply) },
            previewRequestLabel = tr("Request preview", "请求预览"),
            previewRequest = if (reviewableActions.isEmpty()) null else ({ focus.clearFocus(); requestPreviewOpen = true }),
            generateNextReplyLabel = tr("Generate next reply", "生成下一条回复"),
            generateNextReply = generateNextReply,
            draftEditorLabels = draftEditorLabels,
            draftReplyLabel = tr("Draft my reply", "帮我起草回复"),
            draftReply = if (!hasModelHistory) null else {
                { focus.clearFocus(); playerDraftOpen = true }
            },
            replyRoundLabel = tr("Let several characters reply", "让多位角色回复"),
            replyRound = if (roundSpeakers.size >= 2) {
                { focus.clearFocus(); replyRoundOpen = true }
            } else null,
            savedReplyRound = savedRound?.takeIf { previewActions.isNotEmpty() }?.let { speakers ->
                SavedReplyRoundAction(
                    label = if (state.hasDraft) tr("Send and reply in saved order", "发送并按已保存顺序回复")
                    else tr("Reply in saved order", "按已保存顺序回复"),
                    speakers = speakers.joinToString(" → ", transform = ReplyRoundSpeaker::displayName),
                    start = {
                        focus.clearFocus()
                        tavern.replyRound(active.summary.id, speakers.map(ReplyRoundSpeaker::key))
                    },
                )
            },
            modifier = Modifier.fillMaxWidth(),
            committingMessage = state.committingMessage,
            inputModifier = Modifier.focusRequester(composerFocus),
            mentions = mentions?.let {
                SpeakerMentionControls(
                    speakers = it,
                    mentionLabel = tr("Address a speaker", "点名角色"),
                    suggestionLabel = tr("Choose who replies", "选择回复角色"),
                    ambiguousLabel = ambiguousSpeakerMention(),
                    manualSelectionLabel = tr("Choose next speaker", "选择下一位发言角色"),
                    nextSpeakerLabel = { name -> tr("$name will answer this message", "这条消息由 $name 回复") },
                    chooseSpeaker = { focus.clearFocus(); selectReplyCharacter = true },
                    focusInput = { composerFocus.requestFocus() },
                )
            },
            maxVisibleLines = if (compactHeight) 2 else 4,
            outlinedCard = true,
            quickPhrasesLabel = tr("Quick phrases", "常用短语"),
            quickPhrases = { draft, close, insert ->
                ConversationQuickPhrases(state, tavern, draft, close, insert)
            },
            image = DraftImageControls(
                selected = state.draftImages,
                chooseLabel = tr("Add images", "添加图片"),
                pasteLabel = tr("Paste image", "粘贴图片"),
                removeLabel = { index -> tr("Remove image ${index + 1}", "移除第 ${index + 1} 张图片") },
                limitLabel = messageImageLimitError(),
                choose = {
                    focus.clearFocus()
                    val filter = FileNameExtensionFilter(tr("Images (PNG, JPEG)", "图片（PNG、JPEG）"), "png", "jpg", "jpeg")
                    tavern.attachDraftImages(active.summary.id, choosePaths(tr("Choose images", "选择图片"), filter, multiple = true))
                },
                paste = { tavern.pasteDraftImage(active.summary.id) },
                pasteFromKeyboard = { tavern.pasteDraftImageFromKeyboard(active.summary.id) },
                addEnabled = state.pendingDraftImages == null,
                progressLabel = if (state.addingDraftImagesHere) tr("Adding images…", "正在添加图片…") else null,
                remove = { index -> tavern.removeDraftImage(active.summary.id, index) },
                preview = { index, image ->
                    ChatImagePreview(
                        image, tr("Attached image ${index + 1}", "已添加的图片 ${index + 1}"), ::decodeChatThumbnail,
                        edge = if (compactHeight) 48.dp else 56.dp, openLabel = openImageLabel,
                        onOpen = { focus.clearFocus(); viewedImage = image },
                    )
                },
            ),
        )
    }
    val reachedOutputLimit = state.feedback == outputLimitedReplySaved() || state.feedback == outputLimitedReplySaved(roundStopped = true)
    if (interactive && pausedRound == null && state.feedback == localReplyLimitSaved() && ChatPreviewAction.Next in previewActions) {
        val canContinue = ChatPreviewAction.Continue in previewActions
        TextButton(
            onClick = { focus.clearFocus(); tavern.send(if (canContinue) ReplyAction.Continue else ReplyAction.Next) },
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text(if (canContinue) tr("Extend this reply", "续写这条回复") else tr("Generate next reply", "生成下一条回复"))
        }
    }
    val requestTooLarge = state.feedback == requestSizeError() || state.feedback == contextLengthError()
    if (interactive && (requestTooLarge || state.feedback in listOf(generationRejectedError(), outputLimitError()) ||
            reachedOutputLimit && ChatPreviewAction.Continue !in previewActions)
    ) {
        TextButton(onClick = { focus.clearFocus(); generationHistoryFirst = requestTooLarge }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(if (requestTooLarge) tr("Adjust chat history", "调整聊天历史") else tr("Generation settings", "生成设置"))
        }
    }
    if (speakerListOpen) SpeakerListDialog(
        savedSpeakers = active.savedReplyCharacters,
        preferred = active.preferredReplySnapshot,
        labels = SpeakerListLabels(
            title = tr("Manage speakers", "管理发言名单"),
            defaultSpeaker = tr("Default speaker", "默认发言"),
            originalSpeaker = (active.card?.chatName ?: assistant).let { tr("Use $it", "使用 $it") },
            standaloneSpeaker = tr("Default only", "仅作默认发言角色"),
            add = tr("Add characters", "添加角色"),
            added = { tr("Back to list ($it added)", "返回名单（新增 $it 位）") },
            remove = tr("Remove", "移除"),
            removeSpeaker = { tr("Remove $it from the speaker list", "从发言名单移除 $it") },
            save = tr("Save", "保存"),
            cancel = tr("Cancel", "取消"),
            back = tr("Back", "返回"),
            list = characterListLabels().copy(empty = tr("No other cards to add. Import or create more in Characters.", "暂无可添加的角色卡。可以在角色库导入或创建更多角色。")),
        ),
        busy = !interactive,
        error = state.feedback?.takeIf { it == speakerListSaveError() || it == speakerListCapacityError() },
        revision = state.characterLibraryRevision,
        load = tavern::listCharacters,
        loadPortrait = { tavern.readLibraryPortrait(it)?.let(::decodeCardPortrait) },
        sourceLabel = { librarySourceLabel(it) },
        save = { edit -> tavern.editSpeakerList(active.summary.id, edit) { speakerListOpen = false } },
        close = { speakerListOpen = false },
    )
    val roundRequest = if (replyRoundOpen && roundPreviewKeys.isNotEmpty()) {
        replyRoundRequest(roundSpeakers, roundPreviewKeys, turns, state.hasDraft, roundPreviewKeepsDraft)
    } else null
    if (replyRoundOpen) ReplyRoundDialog(
        speakers = roundSpeakers,
        visible = roundRequest == null,
        initialOrder = active.backup.replyRoundOrder,
        canStart = previewActions.isNotEmpty(),
        busy = !interactive,
        error = state.feedback?.takeIf { it == replyRoundOrderError() },
        labels = replyRoundLabels,
        onDismiss = {
            roundPreviewKeys = arrayListOf()
            replyRoundOpen = false
        },
        onSave = { keys -> tavern.saveReplyRoundOrder(active.summary.id, keys) {
            roundPreviewKeys = arrayListOf()
            replyRoundOpen = false
        } },
        onConfirm = { keys, keepDraft ->
            roundPreviewKeys = arrayListOf()
            replyRoundOpen = false
            tavern.replyRound(active.summary.id, keys, keepDraft = keepDraft)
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
            title = tr("Draft my reply", "帮我起草回复"),
            hint = tr("Use draft puts the text in the composer for you to send.", "点「用作草稿」后，文字会放进输入框，等你发送。"),
            field = tr("Message", "消息"),
            lengthWarning = messageLengthWarning(),
            confirm = tr("Use draft", "用作草稿"),
            cancel = tr("Cancel", "取消"),
        ),
        onDismiss = { playerDraftOpen = false },
        onSave = { draft ->
            tavern.draft(draft)
            playerDraftOpen = false
            focusDraft = true
        },
        saving = !interactive,
        suggestion = EditMessageSuggestion(
            action = tr("Generate draft", "生成草稿"),
            stop = tr("Stop drafting", "停止起草"),
            pending = tr("Drafting your reply…", "正在起草你的回复…"),
            ready = tr("Draft ready. You can edit it here.", "草稿已生成，可以继续修改。"),
            hint = if (state.connection == null) tr(
                "Connect a model for this chat to generate a draft.", "为此会话连接模型后即可生成草稿。",
            ) else tr(
                "Uses this chat’s model, recent messages, memory, your role and the draft above.",
                "使用本会话的模型、近期消息、会话记忆、你的角色设定和上方草稿。",
            ),
            enabled = state.connection != null,
            request = { draft -> tavern.draftPlayerReply(active.summary.id, draft) },
            errorText = { reason ->
                when (reason) {
                    "reply_draft_connection" -> tr("Connect a model for this chat to generate a draft.", "为此会话连接模型后即可生成草稿。")
                    "reply_draft_size" -> tr("The draft was too long. Try again.", "生成的草稿过长，请重试。")
                    "reply_draft_timeout" -> tr("Drafting took too long. Try again.", "起草超时，请重试。")
                    "auth" -> tr("Check the API key and model access.", "请检查 API Key 和模型权限。")
                    "quota" -> quotaError()
                    "rate" -> rateLimitError()
                    "network" -> tr("Couldn’t reach the model service.", "无法连接模型服务。")
                    "endpoint" -> tr("Check the service address and model ID.", "请检查服务地址和模型 ID。")
                    "model_unavailable" -> modelUnavailableError()
                    "request_size" -> requestSizeError()
                    "context_length" -> contextLengthError()
                    else -> tr("Couldn’t draft a reply. Try again.", "无法起草回复，请重试。")
                }
            },
        ),
    )
    messageToTranslate?.takeIf { target -> turns.getOrNull(target.key)?.content == target.original }?.let { target ->
        ChatMessageTranslationDialog(
            chatId = active.summary.id,
            message = target.original,
            connected = state.connection != null,
            inlineTranslation = inlineTranslation?.forMessage(target.key, target.original),
            tavern = tavern,
            copy = copy,
            readInChat = { result ->
                inlineTranslation = InlineMessageTranslation(target, result)
                if (highlightedMessage == target.key) searchReveal = null
                messageToTranslate = null
            },
            dismiss = { messageToTranslate = null },
        )
    }
    quoteMessageIndex?.let { turns.getOrNull(it) }?.let { turn ->
        val speaker = turn.speakerName ?: if (turn.role == "user") user else assistant
        EditMessageDialog(
            before = state.draft,
            initialText = chatDraftWithQuote(state.draft, speaker, turn.content),
            maxLength = MAX_CHAT_DRAFT_LENGTH,
            trimText = false,
            labels = EditMessageLabels(
                title = tr("Shorten quoted draft", "缩减引用草稿"),
                hint = tr("Shorten the quote or your reply, then save it to the chat draft.", "缩短引用或回复内容，然后保存到聊天草稿。"),
                field = tr("Message", "消息"),
                lengthWarning = messageLengthWarning(),
                confirm = tr("Save", "保存"),
                cancel = tr("Cancel", "取消"),
            ),
            saving = !interactive || state.committingMessage,
            scrollable = true,
            onDismiss = { quoteMessageIndex = null },
            onSave = saveQuotedDraft,
        )
    }
    edit?.let { index ->
        turns.getOrNull(index)?.let { turn ->
            val own = turn.role == "user"
            val latest = index == turns.lastIndex
            val close = { edit = null }
            val limit = if (own) MAX_CHAT_DRAFT_LENGTH else ChatBackups.MAX_TURN_CHARS
            val imageEdit = if (own) rememberMessageImageEdit(turn.images) { source ->
                tavern.loadChatImage(Path.of(source))
            } else null
            val images = imageEdit?.images
            EditMessageDialog(
                before = turn.content,
                maxLength = limit,
                trimText = own,
                labels = EditMessageLabels(
                    title = if (own) tr("Edit message", "编辑消息") else tr("Edit reply", "编辑回复"),
                    hint = when {
                        own && latest -> tr("Save the change in this chat and generate a reply when you’re ready.", "在当前会话保存改动，准备好后再生成回复。")
                        own -> tr(
                            "Saving in this chat keeps later messages. A new branch ends at the edited message.",
                            "保存在当前会话会保留后续消息。新分支会从编辑后的消息接着聊。",
                        )
                        latest -> tr("Save your changes as another version of this reply.", "将改动保存为这条回复的另一个版本。")
                        else -> tr(
                            "Saving in this chat adds a reply version and keeps later messages. A new branch ends at the edited reply.",
                            "保存在当前会话会新增一个回复版本，并保留后续消息。新分支会从编辑后的回复接着聊。",
                        )
                    },
                    field = if (own) tr("Message", "消息") else tr("Reply", "回复"),
                    lengthWarning = if (own) messageLengthWarning()
                    else tr("An edited reply can be up to $limit characters.", "编辑后的回复最多 $limit 个字符。"),
                    confirm = when {
                        own && latest -> tr("Save", "保存")
                        latest -> tr("Save version", "保存版本")
                        else -> tr("Save to new branch", "保存到新分支")
                    },
                    cancel = tr("Cancel", "取消"),
                ),
                onDismiss = close,
                onSave = { text ->
                    if (own) tavern.editMessage(index, text, images = images, onSaved = close)
                    else tavern.editReply(index, text, onSaved = close)
                },
                saving = !interactive || state.committingMessage,
                error = state.feedback?.takeIf { it == editMessageError() || it == branchChatError() },
                alternateAction = if (own) MessageTextAction(tr("Send in new chat", "发到新会话")) { text ->
                    tavern.editMessage(index, text, sendInNewChat = true, images = images, onSaved = close)
                } else null,
                secondarySave = if (!latest) MessageTextAction(tr("Save in this chat", "保存在当前会话")) { text ->
                    if (own) tavern.editMessage(index, text, saveInThisChat = true, images = images, onSaved = close)
                    else tavern.editReply(index, text, saveInThisChat = true, onSaved = close)
                } else null,
                attachment = imageEdit?.attachment(
                    MessageImageEditLabels(
                        add = tr("Add image", "添加图片"),
                        replace = { index -> tr("Replace image ${index + 1}", "替换第 ${index + 1} 张图片") },
                        remove = { index -> tr("Remove image ${index + 1}", "移除第 ${index + 1} 张图片") },
                        image = { index -> tr("Attached image ${index + 1}", "已添加的图片 ${index + 1}") },
                        invalidFile = tr("Choose a readable PNG or JPEG up to 20 MB.", "请选择不超过 20 MB 的 PNG 或 JPEG 图片。"),
                        emptyMessage = tr("Enter a message or add an image.", "请输入消息或添加图片。"),
                    ),
                    ::decodeChatThumbnail,
                ) { index ->
                    focus.clearFocus()
                    val filter = FileNameExtensionFilter(tr("Images (PNG, JPEG)", "图片（PNG、JPEG）"), "png", "jpg", "jpeg")
                    chooseFile(tr("Choose an image", "选择图片"), filter)?.let { imageEdit.select(it.toString(), index) }
                },
            )
        }
    }
    val searchBookmarkActions = MessageBookmarkActions(
        addLabel = tr("Bookmark message", "收藏消息"),
        removeLabel = tr("Remove bookmark", "取消收藏"),
        enabled = interactive,
        error = state.feedback?.takeIf { it == messageBookmarkError() },
        isBookmarked = { index ->
            turns.getOrNull(index)?.takeIf { it.bookmarked || it.content.isNotBlank() || it.images.isNotEmpty() }?.bookmarked
        },
        change = tavern::setMessageBookmark,
    )
    if (searching) ChatMessageSearchDialog(
        bookmarks = searchBookmarkActions,
        labels = ChatMessageSearchLabels(
            title = tr("Find in chat", "查找消息"),
            bookmarkedOnly = tr("Bookmarks only", "仅搜收藏"),
            field = tr("Search messages", "关键词"),
            speakerField = tr("Speaker name", "发言人名称"),
            bySpeaker = tr("By speaker", "按发言人"),
            picture = tr("Picture message", "图片消息"),
            clear = tr("Clear", "清除"),
            noMatches = tr("No messages match. Try another word or phrase.", "没有匹配的消息。试试其他词句。"),
            newestMatch = tr("Jump to newest match", "跳到最新匹配"),
            close = tr("Close", "关闭"),
        ),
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
    if (showBranches && comparison == null) ChatPickerDialog(
        title = tr("Story branches", "剧情分支"),
        chats = branches,
        enabled = state.canSwitchChats,
        empty = tr("No related chats available.", "没有可打开的相关会话。"),
        describe = { branch ->
            val summary = libraryChatSummary(branch.chat)
            val detail = listOfNotNull(
                if (branch.isMainline) tr("Main story", "主线") else null,
                if (branch.isCurrent) tr("Current chat", "当前会话") else null,
                summary.detail,
                branch.source?.let { tr("From ${sessionTitle(it)}", "源自「${sessionTitle(it)}」") }
                    ?: branch.availableSource?.let { tr("Earlier chat · ${sessionTitle(it)}", "上级会话 · ${sessionTitle(it)}") },
            ).joinToString(" · ")
            summary.copy(detail = detail, current = branch.isCurrent)
        },
        closeLabel = tr("Close", "关闭"),
        close = { showBranches = false },
        open = { branch ->
            if (tavern.open(branch.chat.id) != null) showBranches = false
        },
        search = ChatPickerSearch(
            label = tr("Search branches", "搜索分支"),
            clear = tr("Clear", "清除"),
            noMatches = tr("No matching branches. Try another title.", "没有匹配的分支，请换个标题试试。"),
            title = { sessionTitle(it.chat) },
            itemKey = { it.chat.id },
            query = branchQuery,
        ),
        trailingAction = { branch ->
            if (!branch.isCurrent) {
                val actionLabel = tr("Compare with ${sessionTitle(branch.chat)}", "对照「${sessionTitle(branch.chat)}」")
                TextButton(
                    onClick = { compareBranchId = branch.chat.id },
                    enabled = interactive,
                    modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = actionLabel },
                ) { Text(tr("Compare", "对照")) }
            }
        },
    )
    if (showBranches && comparison != null) StoryComparisonDialog(
        currentTitle = sessionTitle(active.summary),
        otherTitle = sessionTitle(comparison.chat),
        labels = StoryComparisonLabels(
            title = tr("Compare branches", "对照剧情分支"),
            shared = { tr(if (it == 1) "The first message matches" else "$it shared opening messages", "开头有 $it 条相同消息") },
            same = tr("Both branches have the same messages.", "两条分支的消息目前相同。"),
            end = tr("This branch ends here.", "这条分支到这里结束。"),
            missingText = tr("[No text here]", "〔此处无文字〕"),
            openCurrent = tr("Jump in current", "在当前会话定位"),
            openOther = tr("Open other here", "打开另一条到这里"),
            back = tr("Back", "返回"),
            loading = tr("Comparing messages…", "正在对照消息…"),
            failed = tr("Couldn’t compare these chats.", "无法对照这两条会话。"),
        ),
        enabled = interactive,
        load = { tavern.compareStoryBranch(active, comparison.chat.id) },
        close = { compareBranchId = null },
        openCurrent = { index ->
            compareBranchId = null
            showBranches = false
            if (index != null) openReadingLocation(index) else closeChatSearch()
        },
        openOther = { index ->
            compareBranchId = null
            showBranches = false
            tavern.open(comparison.chat.id, revealMessageIndex = index)
        },
        imagePreviews = { images ->
            MessageImagePreviews(
                images, height = 88.dp,
                label = { index -> tr("Attached image ${index + 1}", "已添加的图片 ${index + 1}") },
                decode = ::decodeChatThumbnail,
                openLabel = openImageLabel,
                onOpen = { viewedImage = it },
            )
        },
    )
    fun reviewChapterMemory(sources: List<Pair<String, String>>) {
        chapterMemoryDraft = memoryDraftWithMessages(active.backup.memory, sources)
        memoryOpen = true
    }
    if (chaptersOpen) ChaptersDialog(
        chapters = chapters,
        labels = chapterLabels,
        interactive = interactive,
        visible = chapterMessageIndex == null && !memoryOpen,
        existingMemory = active.backup.memory,
        memorySaveRevision = chapterMemorySaveRevision,
        initialMessage = chapterDirectoryStart,
        expandInitialChapter = expandChapterDetails,
        branchError = state.feedback?.takeIf { it == branchChatError() },
        onDismiss = { chaptersOpen = false },
        onJump = { index ->
            chaptersOpen = false
            openReadingLocation(index)
        },
        onEdit = { index -> chapterMessageIndex = index },
        onAddToMemory = ::reviewChapterMemory,
        onBranchFromEnd = { index ->
            tavern.branchFromMessage(turns.chapterEndIndex(index)) { chaptersOpen = false }
        },
    )
    chapterMessageIndex?.let { anchor ->
        turns.getOrNull(anchor)?.let { turn ->
            val chapter = remember(turns, anchor) { turns.chapterTurns(anchor) }
            val canDraft = remember(chapter) { chapter.any(ChatTurn::canUseForChapterRecap) }
            key(anchor) {
                ChapterEditorDialog(
                    before = turn.chapter,
                    draftAction = if (canDraft) ChapterRecapDraftAction(
                        enabled = state.connection != null,
                        request = { tavern.draftChapterRecap(active.summary.id, chapter) },
                        errorText = ::chapterRecapDraftError,
                    ) else null,
                    labels = chapterLabels,
                    saving = state.busy,
                    error = state.feedback?.takeIf { it == chapterSaveError() },
                    onDismiss = { chapterMessageIndex = null },
                    onSave = { chapter -> tavern.saveMessageChapter(anchor, chapter) { chapterMessageIndex = null } },
                    onSaveAndReviewMemory = { chapter ->
                        tavern.saveMessageChapter(anchor, chapter) {
                            chapterMessageIndex = null
                            reviewChapterMemory(listOf(chapterLabels.memorySource(chapter)))
                        }
                    },
                )
            }
        }
    }
    if (bookmarksOpen) ConversationBookmarksDialog(
        active, user, assistant, searchBookmarkActions,
        visible = !memoryOpen,
        memorySaveRevision = bookmarkMemorySaveRevision,
        close = { bookmarksOpen = false },
        select = { index, term ->
            bookmarksOpen = false
            openReadingLocation(index, term)
        },
        addToMemory = if (interactive) ({ indices ->
            memoryMessageIndices = indices
            memoryOpen = true
        }) else null,
    )
    if (continueCharacter || selectReplyCharacter) ChatCharacterPicker(
        title = if (selectReplyCharacter) tr("Choose next speaker", "选择下一位发言角色")
        else tr("Continue with a character card", "用角色卡续聊"),
        hint = if (selectReplyCharacter) tr(
            "Choose a character to write the next reply in this chat.", "选择在当前会话中写下一条回复的角色。",
        ) else tr("Choose a card to continue this history in a new branch.", "选择一张角色卡，在新分支中接着聊。"),
        importLabel = tr("Choose card file", "选择角色卡文件"),
        closeLabel = tr("Cancel", "取消"),
        listLabels = characterListLabels().copy(empty = tr("The character library is empty.", "角色库里还没有卡片。")),
        enabled = interactive,
        error = state.feedback?.takeIf {
            if (selectReplyCharacter) it == replyCharacterError() || it == replyCharacterCapacityError() ||
                it == savedReplyCharacterError()
            else it == continueCharacterError()
        },
        revision = state.characterLibraryRevision,
        load = tavern::listCharacters,
        loadPortrait = { tavern.readLibraryPortrait(it)?.let(::decodeCardPortrait) },
        sourceLabel = { librarySourceLabel(it) },
        choose = {
            if (selectReplyCharacter) {
                tavern.selectReplyCharacter(active.summary.id, it) { selectReplyCharacter = false }
            } else tavern.continueWithCard(active.summary.id, it)
        },
        importCard = {
            chooseFile(tr("Choose card file", "选择角色卡文件"), characterCardFilter())?.let {
                if (selectReplyCharacter) {
                    tavern.selectReplyCharacter(active.summary.id, it) { selectReplyCharacter = false }
                } else tavern.continueWithCard(active.summary.id, it)
            }
        },
        close = { continueCharacter = false; selectReplyCharacter = false },
        recentSpeakers = if (selectReplyCharacter) remember(turns) {
            recentReplySpeakers(turns.asReversed().asSequence())
        } else emptyList(),
        recentHeading = tr("Spoke in this chat", "本会话发言过的角色"),
        libraryHeading = tr("Characters", "角色库"),
        chooseSavedSpeaker = { cardId ->
            tavern.selectSavedReplyCharacter(active.summary.id, cardId) { selectReplyCharacter = false }
        },
        savedSpeakers = if (selectReplyCharacter) SavedReplyCharacterControls(
            speakers = active.savedReplyCharacters,
            heading = tr("Saved speakers", "发言名单"),
            removeDescription = { tr("Remove $it from the speaker list", "从发言名单移除 $it") },
            confirmRemoval = tr("Remove this saved speaker?", "从发言名单移除此角色？"),
            removeMessage = tr("Past replies and the current speaker stay in this chat.", "已有回复和当前发言设置会保留。"),
            removeLabel = tr("Remove", "移除"),
            remove = tavern::removeSavedReplyCharacter,
        ) else null,
        restoreSpeakers = if (selectReplyCharacter) historicalSpeakerControls(
            names = remember(turns, active.card, active.savedReplyCharacters) {
                historicalSpeakerNames(turns.asReversed(), listOfNotNull(active.card) + active.savedReplyCharacters.map { it.card })
            },
            save = { selections, done -> tavern.saveHistoricalSpeakers(selections.values.filterNotNull().distinctBy { it.contentId }, done) },
        ) else null,
    )

    if (showCardDetails && active.card != null) CharacterCardInfoDialog(
        title = active.card.name,
        card = active.card,
        language = java.util.Locale.getDefault().language,
        labels = characterCardInfoLabels(),
        avatar = { CharacterAvatar(assistant, imageKey = portraitBytes) { portraitBytes?.let(::decodeCardPortrait) } },
        close = { showCardDetails = false },
    )

    if (editingCharacter && active.card != null) CharacterDialog(
        labels = characterLabels(editing = true),
        initial = active.card.details,
        initialAlternateGreetings = active.card.alternateGreetings,
        saving = state.busy,
        error = state.feedback?.takeIf { it == characterEditError() },
        onDismiss = { editingCharacter = false },
        onSave = { details, alternatives -> tavern.editCharacter(details, alternatives) { editingCharacter = false } },
    )
    if (requestPreviewOpen || roundRequest != null) ChatRequestPreviewDialog(
        labels = ChatRequestPreviewLabels(
            title = if (roundRequest != null) tr("First request in this round", "本轮首条请求") else
                tr("Request preview", "请求预览"),
            action = { action ->
                when (action) {
                    ChatPreviewAction.Send -> tr("Send draft", "发送草稿")
                    ChatPreviewAction.Retry -> tr("Reply to last message", "回复上一条消息")
                    ChatPreviewAction.Next -> tr("Generate next reply", "生成下一条回复")
                    ChatPreviewAction.Regenerate -> tr("Regenerate reply", "重新生成回复")
                    ChatPreviewAction.Continue -> tr("Extend this reply", "续写这条回复")
                }
            },
            role = { role ->
                when (role) {
                    "system" -> tr("System", "系统")
                    "user" -> tr("User", "用户")
                    "assistant" -> tr("Assistant", "助手")
                    else -> role
                }
            },
            messageSearch = RequestMessageSearchLabels(
                field = tr("Search request text", "搜索请求正文"),
                clear = tr("Clear", "清除"),
                noMatches = tr("No request messages match.", "本次请求中没有匹配的消息。"),
                showFullMessage = tr("Show full message", "查看完整消息"),
                showExcerpt = tr("Show excerpt", "查看命中片段"),
            ),
            worldInfo = { count, expanded ->
                if (expanded) tr("Hide included world info ($count)", "收起带入的世界书条目（$count）")
                else tr("Show included world info ($count)", "查看带入的世界书条目（$count）")
            },
            noWorldInfo = tr("No world info entries in this request", "本次请求未带入世界书条目"),
            skippedByLoreBudget = { tr("World info entries skipped by token budget · $it", "因 Token 预算跳过的世界书条目 · $it 条") },
            skippedLore = RequestLoreExclusionLabels(
                open = { tr("Show skipped world info ($it)", "查看未带入条目（$it）") },
                title = tr("Skipped world info", "未带入的世界书条目"),
                search = tr("Search entries or books", "搜索条目或世界书"),
                clear = tr("Clear", "清除"),
                empty = tr("No world info entries were skipped.", "本次请求没有跳过世界书条目。"),
                noMatches = tr("No skipped entries match.", "没有匹配的未带入条目。"),
                back = tr("Back", "返回"),
                reason = LoreTrialExclusion::label,
            ),
            cardWorldInfo = tr("Card world info", "卡内世界书"),
            attachedWorldInfo = tr("World info", "世界书"),
            editWorldInfo = tr("World info", "世界书"),
            editEntry = tr("Edit entry", "编辑条目"),
            untitledEntry = tr("Untitled entry", "未命名条目"),
            activation = { activation ->
                when (activation) {
                    LoreActivation.Always -> tr("Always active", "始终生效")
                    LoreActivation.Keyword -> tr("Keyword match", "关键词命中")
                    LoreActivation.Recursive -> tr("Triggered by other entries", "由其他条目触发")
                    LoreActivation.Sticky -> tr("Still active", "持续生效")
                }
            },
            historyLimit = {
                val count = NumberFormat.getIntegerInstance().format(it)
                tr("History limit · $count characters", "历史上限 · $count 字符")
            },
            omittedHistory = { tr("Older messages omitted by length · $it", "因长度上限省略的旧消息 · $it 条") },
            excludedHistory = { tr("Messages you excluded · $it", "你手动排除的消息 · $it 条") },
            shortenedHistory = tr("The earliest included message was shortened.", "最早保留的消息已截去开头。"),
            oversizedLatest = tr("The latest message exceeds the limit and is kept in full.", "最近一条消息超出上限，仍完整保留。"),
            adjustHistory = tr("Generation settings", "生成设置"),
            manageContext = tr("Manage message context", "管理消息上下文"),
            unavailable = tr("Couldn’t prepare this request preview.", "无法准备此请求预览。"),
            close = if (roundRequest != null) tr("Back", "返回") else tr("Close", "关闭"),
            send = tr("Send", "发送"),
            roundOrder = roundRequest?.let { request ->
                val speakers = request.speakers.joinToString(" → ") { it.displayName }
                tr("Speaking order · $speakers", "发言顺序 · $speakers")
            },
            roundNote = if (roundRequest != null) tr("Later speakers also see the replies already written in this round.", "后续角色也会看到本轮已经生成的回复。") else null,
            submitLabel = when (roundRequest?.action) {
                null -> null
                ChatPreviewAction.Send -> tr("Send draft and start", "发送草稿并开始")
                else -> replyRoundLabels.confirm(roundRequest.speakers.size)
            },
            keepsDraft = tr("Your unsent draft stays in the composer.", "未发送的草稿会留在输入框里。"),
        ),
        actions = roundRequest?.let { listOf(it.action) } ?: reviewableActions,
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
            save = tavern::draft,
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
                    heading = tr("Model for this chat", "此会话使用的模型"),
                    unconfigured = tr("No model selected", "尚未选择模型"),
                    error = state.feedback?.takeIf { it == chatModelSaveError() },
                ),
            )
        },
        adjustHistory = { generationHistoryFirst = true },
        manageContext = if (turns.isEmpty()) null else ({ managingMessageContext = true }),
        openWorldInfo = if (interactive) ({ openWorldInfo(it) }) else null,
        openLoreEntry = if (interactive) ({ openWorldInfo(entry = it) }) else null,
        imagePreview = { image ->
            ChatImagePreview(image, tr("Attached image", "已添加的图片"), ::decodeChatThumbnail, edge = 88.dp,
                openLabel = openImageLabel, onOpen = { viewedImage = image })
        },
    )
    viewedImage?.let { image ->
        ChatImageViewer(
            image, ::decodeChatImage,
            ChatImageViewerLabels(
                title = tr("Image preview", "图片预览"),
                image = tr("Attached image", "已添加的图片"),
                close = tr("Close", "关闭"),
                zoomIn = tr("Zoom in", "放大"),
                zoomOut = tr("Zoom out", "缩小"),
                fit = tr("Fit", "适应窗口"),
                loading = tr("Loading image…", "正在打开图片…"),
                unreadable = tr("Couldn’t open the image.", "无法打开图片。"),
                save = tr("Save image", "保存图片"),
                saving = tr("Saving…", "正在保存…"),
            ),
            close = { viewedImage = null },
            save = {
                chooseFile(
                    tr("Save image", "保存图片"),
                    FileNameExtensionFilter("JPEG", "jpg", "jpeg"),
                    "nicecard-image.jpg",
                )?.let { tavern.exportChatImage(it, image) } != null
            },
            saving = state.imageSaving,
            saveFeedback = state.feedback?.takeIf { it == imageSavedText() || it == imageSaveFailedText() },
        )
    }
    if (generationHistoryFirst != null) GenerationSettingsDialog(
        initial = active.backup.generationSettings,
        labels = generationSettingsLabels(
            forNewChats = false,
            connection = state.connection,
        ),
        presets = generationPresetControls(tavern),
        saving = state.busy,
        error = state.feedback?.takeIf { it == generationSaveError() },
        showHistoryFirst = generationHistoryFirst == true,
        onDismiss = { generationHistoryFirst = null },
        onSave = { settings -> tavern.changeGenerationSettings(settings) { generationHistoryFirst = null } },
        onSaveAndRetry = if (!requestPreviewOpen && state.generationReplyRecovery?.action?.previewAction in previewActions) ({ settings ->
            tavern.changeGenerationSettings(settings, retryFailedReply = true) { generationHistoryFirst = null }
        }) else null,
    )
    if (tokenUsageOpen) ChatTokenUsageDialog(
        usage = active.tokenUsage,
        labels = ChatTokenUsageLabels(
            title = tr("Token usage", "Token 用量"),
            empty = tr("No completed reply requests have been recorded.", "还没有记录到完成的回复请求。"),
            latest = tr("Latest completed reply", "最近一次完成的回复"),
            unreported = tr("The provider didn’t return usage for this reply.", "供应商没有返回这次回复的用量。"),
            totals = tr("Reported totals for this chat", "本会话已报告的用量合计"),
            coverage = { reported, completed ->
                tr("$reported of $completed completed requests reported usage.", "$completed 次完成的请求中，$reported 次返回了用量。")
            },
            input = tr("Input tokens", "输入 Token"),
            output = tr("Output tokens", "输出 Token"),
            total = tr("Total tokens", "总 Token"),
            close = tr("Close", "关闭"),
        ),
        onDismiss = { tokenUsageOpen = false },
    )
    if (promptOverridesOpen) ChatPromptOverridesDialog(
        initial = active.backup.promptOverrides,
        labels = ChatPromptOverridesLabels(
            title = tr("Scenario and prompts", "场景与提示词"),
            hint = tr(
                "These settings apply to this chat. Leave a field blank to use the character card’s setting, if available.",
                "只影响当前会话。如有角色卡，留空会沿用卡片设定。",
            ),
            scenario = tr("Scenario", "场景"),
            examples = tr("Example dialogue", "示例对话"),
            systemPrompt = tr("Main system prompt", "主提示词"),
            lengthWarning = tr(
                "Use up to ${ChatPromptOverrides.MAX_FIELD_CHARS} characters.",
                "请输入不超过 ${ChatPromptOverrides.MAX_FIELD_CHARS} 个字符。",
            ),
            save = tr("Save", "保存"),
            cancel = tr("Cancel", "取消"),
        ),
        saving = state.busy,
        error = state.feedback?.takeIf { it == promptOverridesSaveError() },
        onDismiss = { promptOverridesOpen = false },
        onSave = { overrides -> tavern.changePromptOverrides(overrides) { promptOverridesOpen = false } },
    )
    if (exportingChatbox) ChatboxExportDialog(chatboxExportLabels(), 1, close = { exportingChatbox = false }) { options ->
        exportingChatbox = false
        saveLibraryExport(tavern, LibraryExportRequest(chatIds = listOf(active.summary.id.toString()), chatbox = options))
    }
    if (authorNoteOpen) AuthorNoteDialog(
        initial = active.backup.authorNote,
        labels = authorNoteLabels(),
        saving = state.busy,
        error = state.feedback?.takeIf { it == authorNoteSaveError() },
        onDismiss = { authorNoteOpen = false },
        onSave = { note -> tavern.changeAuthorNote(note) { authorNoteOpen = false } },
    )
    if (replyInstructionsOpen) EditMessageDialog(
        before = active.backup.replyInstructions,
        maxLength = MAX_REPLY_INSTRUCTIONS_LENGTH,
        trimText = true,
        labels = EditMessageLabels(
            title = tr("Reply instructions", "回复要求"),
            hint = tr(
                "Set the language, tone, or format for replies in this chat. Save an empty field to clear the instructions.",
                "设置此会话的回复语言、语气或格式。留空并保存即可清除。",
            ),
            field = tr("How to reply", "回复方式"),
            lengthWarning = tr("Use up to $MAX_REPLY_INSTRUCTIONS_LENGTH characters.", "请输入不超过 $MAX_REPLY_INSTRUCTIONS_LENGTH 个字符。"),
            confirm = tr("Save", "保存"),
            cancel = tr("Cancel", "取消"),
        ),
        onDismiss = { replyInstructionsOpen = false },
        onSave = { text -> tavern.changeReplyInstructions(text) { replyInstructionsOpen = false } },
        allowEmpty = true,
        saving = state.busy,
        error = state.feedback?.takeIf { it == replyInstructionsSaveError() },
        scrollable = true,
    )
    val memoryTurns = remember(turns, memoryMessageIndices) { memoryMessageIndices.mapNotNull(turns::getOrNull) }
    val notesOnly = memoryMessageIndices.isNotEmpty() || chapterMemoryDraft != null
    val closeMemory = {
        memoryOpen = false
        memoryMessageIndices = emptyList()
        chapterMemoryDraft = null
    }
    if (memoryOpen) EditMessageDialog(
        before = active.backup.memory,
        initialText = chapterMemoryDraft ?: remember(active.backup.memory, memoryTurns, user, assistant) {
            if (memoryTurns.isEmpty()) active.backup.memory else memoryDraftWithMessages(
                active.backup.memory,
                memoryTurns.map { turn ->
                    val speaker = turn.speakerName ?: if (turn.role == "user") user else assistant
                    speaker to turn.content
                },
            )
        },
        maxLength = MAX_CONVERSATION_MEMORY_LENGTH,
        maxInputLength = if (notesOnly) MAX_MEMORY_SOURCE_LENGTH else MAX_CONVERSATION_MEMORY_LENGTH,
        inputLengthWarning = if (notesOnly) tr(
            "Shorten the text to $MAX_MEMORY_SOURCE_LENGTH characters to draft memory.",
            "请将文字缩短至 $MAX_MEMORY_SOURCE_LENGTH 字符以内后再整理。",
        ) else tr(
            "Memory can contain up to $MAX_CONVERSATION_MEMORY_LENGTH characters.",
            "会话记忆最多 $MAX_CONVERSATION_MEMORY_LENGTH 个字符。",
        ),
        trimText = true,
        labels = EditMessageLabels(
            title = tr("Conversation memory", "会话记忆"),
            hint = if (chapterMemoryDraft != null) tr(
                "Review the recap and your existing notes before saving.",
                "检查剧情回顾和原有笔记后再保存。",
            ) else if (!notesOnly) tr(
                "Saved notes guide future replies. To clear them, empty the field and save.",
                "保存的笔记用于后续回复。留空并保存即可清除。",
            ) else tr(
                "Review the added messages and your existing notes before saving.",
                "检查加入的消息和原有笔记后再保存。",
            ),
            field = tr("Memory notes", "记忆笔记"),
            lengthWarning = tr(
                "Memory can contain up to $MAX_CONVERSATION_MEMORY_LENGTH characters.",
                "会话记忆最多 $MAX_CONVERSATION_MEMORY_LENGTH 个字符。",
            ),
            confirm = tr("Save", "保存"),
            cancel = tr("Cancel", "取消"),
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
        saving = state.busy,
        error = state.feedback?.takeIf { it == memorySaveError() },
        scrollable = true,
        suggestion = if (!hasModelHistory && !notesOnly) null else EditMessageSuggestion(
            action = if (notesOnly) tr("Condense into memory", "整理为记忆") else tr("Draft from chat", "根据对话起草"),
            stop = tr("Stop drafting", "停止起草"),
            pending = tr("Drafting memory…", "正在起草会话记忆…"),
            ready = tr("Draft ready. Review it before saving.", "草稿已生成，可修改后保存。"),
            hint = when {
                state.connection == null -> memoryDraftConnectionHint()
                notesOnly -> tr(
                    "Sends only the text above to this chat’s model.",
                    "仅将上方文字发送给本会话的模型。",
                )
                else -> tr(
                    "Uses this chat’s model, recent messages, and the notes above.",
                    "使用本会话的模型、近期消息和上方笔记。",
                )
            },
            enabled = state.connection != null,
            requiresText = notesOnly,
            undo = tr("Restore text before drafting", "恢复起草前的文字"),
            request = { notes -> tavern.draftMemory(active.summary.id, notes, notesOnly = notesOnly) },
            errorText = { reason ->
                when (reason) {
                    "memory_connection" -> memoryDraftConnectionHint()
                    "memory_size" -> tr("The draft was too long. Try again.", "生成的草稿过长，请重试。")
                    "memory_timeout" -> tr("Drafting took too long. Try again.", "起草超时，请重试。")
                    "auth" -> tr("Check the API key and model access.", "请检查 API Key 和模型权限。")
                    "quota" -> quotaError()
                    "rate" -> rateLimitError()
                    "network" -> tr("Couldn’t reach the model service.", "无法连接模型服务。")
                    "endpoint" -> tr("Check the service address and model ID.", "请检查服务地址和模型 ID。")
                    "model_unavailable" -> modelUnavailableError()
                    "request_size" -> requestSizeError()
                    "context_length" -> contextLengthError()
                    else -> tr("Couldn’t draft memory. Try again.", "无法起草会话记忆，请重试。")
                }
            },
        ),
    )
    if (worldInfoOpen) WorldInfoDialog(
        initialAttachment = worldInfoAttachment,
        initialEntry = worldInfoEntry,
        trial = WorldBookTrialControls(
            labels = worldBookTrialLabels(),
            line = worldTrialLine,
            changeLine = { worldTrialLine = it },
            run = { line, edit -> tavern.worldBookTrial(state, line, edit) },
            chatDraft = if (state.hasDraft) {
                if (state.needsSpeakerChoice(ChatPreviewAction.Send)) WorldBookDraftTrial(
                    run = null, unavailableReason = ambiguousSpeakerMention(),
                ) else WorldBookDraftTrial(run = { edit -> tavern.worldBookTrial(state, null, edit) })
            } else null,
        ),
        primaryWorld = active.backup.worldInfo,
        labels = worldInfoLabels(),
        saving = state.busy,
        error = state.feedback?.takeIf { it == worldInfoSaveError() },
        selectFile = { merge ->
            worldInfoOpen = false
            chooseFile(
                if (merge) tr("Merge world info JSON", "从 JSON 合并条目") else tr("Import world info", "导入世界书"),
                FileNameExtensionFilter(tr("World info (JSON)", "世界书（JSON）"), "json"),
            )?.let { tavern.importWorldInfo(active.summary.id, it, merge) }
        },
        exportFile = { attachedName ->
            worldInfoOpen = false
            chooseFile(
                tr("Export world info", "导出世界书"),
                FileNameExtensionFilter(tr("World info (JSON)", "世界书（JSON）"), "json"),
                "nicecard-world-info.json",
            )?.let { tavern.exportWorldInfo(it, active.summary.id, attachedName) }
        },
        saveEntry = tavern::saveWorldInfoEntry,
        saveSettings = tavern::saveWorldInfoSettings,
        setEntriesEnabled = tavern::setWorldInfoEntriesEnabled,
        removeEntry = tavern::removeWorldInfoEntry,
        loadSources = { tavern.worldInfoSources(active.summary.id) },
        copyWorldInfo = tavern::copyWorldInfo,
        copyError = state.feedback?.takeIf { it == worldInfoCopyError() || it == worldInfoMergeError() },
        savedBooks = SavedWorldBookControls(
            load = tavern::loadSavedWorldBooks,
            edit = tavern::editSavedWorldBook,
            trial = { line, change, run -> WorldBookTrialControls(worldBookTrialLabels(), line, change, run) },
            save = tavern::saveWorldBook,
            remove = { book, done -> tavern.removeWorldBook(book, done) },
            setDefault = { book, done -> tavern.setDefaultWorldBook(book, done) },
            apply = tavern::applyWorldBook,
            attach = tavern::attachWorldBook,
            attachMultiple = tavern::attachWorldBooks,
            error = state.feedback?.takeIf { it == savedWorldBooksError() || it == worldInfoMergeError() },
        ),
        attachedBooks = active.backup.additionalWorldBooks,
        detachBook = tavern::detachWorldBook,
        remove = { worldInfoOpen = false; tavern.removeWorldInfo() },
        close = { worldInfoOpen = false },
        embedded = active.card?.let { card ->
            EmbeddedWorldInfoControls(
                card = card,
                error = state.feedback?.takeIf { it == embeddedWorldInfoSaveError() },
                edit = tavern::editEmbeddedLore,
            )
        },
    )
    if (savingTemplate) SaveOpeningTemplateDialog(
        labels = SaveOpeningTemplateLabels(
            title = tr("Save as opening template", "保存为开局模板"),
            name = tr("Template name", "模板名称"),
            hint = tr("Reuse this chat’s setup when starting another story.", "保存这套会话设置，下次开聊时复用。"),
            save = tr("Save", "保存"),
            cancel = tr("Cancel", "取消"),
            back = tr("Back", "返回"),
            chooseExisting = tr("Update an existing template", "更新已有模板"),
            search = tr("Search templates", "搜索模板"),
            clearSearch = tr("Clear search", "清除搜索"),
            empty = tr("No opening templates to update.", "没有可更新的开局模板。"),
            noMatches = tr("No templates match your search.", "没有匹配的开局模板。"),
            loadError = tr("Couldn’t load opening templates.", "无法读取开局模板。"),
            confirm = tr("Replace this template’s setup?", "替换这个模板的开局设置？"),
            replace = tr("Replace setup", "替换设置"),
            replaceMessage = tr(
                "Future chats opened under this template name will use the current chat’s settings.",
                "以后用这个模板开聊时，会采用当前会话的设置。",
            ),
        ),
        hasTemplates = state.hasSavedOpeningTemplates,
        busy = state.busy,
        error = state.feedback?.takeIf { it == openingTemplateSaveError() },
        load = tavern::listOpeningTemplates,
        save = { name, close -> tavern.saveOpeningTemplate(name, close) },
        update = { id, close -> tavern.updateOpeningTemplate(id, close) },
        close = { savingTemplate = false },
    )
    if (renaming) RenameChatDialog(
        title = active.summary.title,
        dismiss = { renaming = false },
        save = { renaming = false; tavern.renameConversation(it) },
    )
    if (editingRole) UserRoleDialog(
        currentRole = UserRole(active.backup.userName, active.backup.userPersona),
        labels = userRoleLabels(),
        savedRoles = state.savedUserRoles,
        saving = state.busy,
        error = state.feedback?.takeIf { it == userRoleSaveError() || it == savedRolesError() },
        onDismiss = { editingRole = false },
        onSaveRole = { tavern.saveUserRole(it) },
        onRemoveRole = { tavern.removeUserRole(it) },
        onSave = { role -> tavern.changeUserRole(role.name, role.description) { editingRole = false } },
    )
    branchingMessage?.let { index ->
        val current = turns.getOrNull(index)?.content
        val replies = if (current == null) emptyList() else active.backup.versionsAt(index)
        if (current != null && replies.size > 1 && replies.any { it.content == current }) {
            val earlier = index != turns.lastIndex
            val close = { branchingMessage = null }
            ReplyVersionsDialog(
                replies = replies,
                current = current,
                labels = ReplyVersionsLabels(
                    title = if (managingReplyVersions) tr("Reply versions", "回复版本")
                    else tr("Choose a reply for the branch", "选择分支回复"),
                    current = tr("Current", "当前"),
                    previous = tr("Previous version", "上一版本"),
                    next = tr("Next version", "下一版本"),
                    position = { selected, count -> "$selected / $count" },
                    chooseVersion = tr("Choose a version to preview", "选择要预览的版本"),
                    compare = tr("Compare with current", "与当前版本对照"),
                    fullReply = tr("Show full reply", "查看完整回复"),
                    firstDifference = tr("First text difference", "第一处文字差异"),
                    previewed = tr("Previewed", "预览版本"),
                    missingText = tr("[No text here]", "〔此处无文字〕"),
                    action = when {
                        !managingReplyVersions -> tr("Create branch", "创建分支")
                        earlier -> tr("Use in this chat", "在当前会话使用")
                        else -> tr("Use this reply", "使用此回复")
                    },
                    close = if (managingReplyVersions) tr("Close", "关闭") else tr("Cancel", "取消"),
                ),
                busy = state.busy,
                error = state.feedback?.takeIf {
                    it == branchChatError() || it == replyVersionSwitchError() || it == replyVersionDeleteError()
                },
                allowCurrent = !managingReplyVersions,
                close = close,
                choose = {
                    if (managingReplyVersions) tavern.chooseReplyVersion(index, it, allowEarlier = earlier, onSaved = close)
                    else tavern.branchFromMessage(index, it)
                },
                branchAction = if (managingReplyVersions) MessageTextAction(tr("Create branch", "创建分支")) {
                    tavern.branchFromMessage(index, it)
                } else null,
                deleteLabels = if (managingReplyVersions) ReplyVersionDeleteLabels(
                    action = tr("Delete this version", "删除此版本"),
                    confirm = tr("Delete this reply version?", "删除这个回复版本？"),
                    message = tr("This version will be removed from the chat and future exports.", "此版本将从会话及今后导出的文件中移除。"),
                    cancel = tr("Cancel", "取消"),
                ) else null,
                delete = if (managingReplyVersions) ({ content ->
                    tavern.deleteReplyVersion(index, content) { if (replies.size == 2) close() }
                }) else null,
            )
        }
    }
    fun moveAfterDeletion(indices: Set<Int>) {
        if (speech.state.value.message?.let { replying -> indices.any { it <= replying } } == true) speech.stop()
        highlightedMessage = highlightedMessage?.takeUnless { it in indices }?.let { index ->
            index - indices.count { it < index }
        }
        if (highlightedMessage == null) searchReveal = null
        if (readingBeforeLookup != null) {
            val revised = tavern.state.value.active
            readingBeforeLookup = revised?.validReadingPosition?.let { position ->
                position to revised.backup.turns[position.messageKey.toInt()]
            }
        }
        messageList.keepReadingAfterDeletingMessages(turns.size, indices)
    }
    if (deletingMessages || managingMessageContext) MessageSelectionDialog(
        messages = remember(turns, user, assistant) {
            turns.mapIndexed { index, turn ->
                SelectableMessage(
                    index.toLong(),
                    turn.speakerName ?: if (turn.role == "user") user else assistant,
                    turn.content,
                    hasImage = turn.images.isNotEmpty(),
                    excludedFromContext = turn.excludedFromContext,
                )
            }
        },
        labels = MessageSelectionLabels(
            search = tr("Search messages", "搜索消息"),
            clearSearch = tr("Clear", "清空"),
            noMatches = tr("No messages match. Try another word or phrase.", "没有匹配的消息，请换个词试试。"),
            selectResults = tr("Select all results", "全选当前结果"),
            clearSelection = tr("Clear selection", "清空选择"),
            image = tr("Attached image", "已添加的图片"),
            back = tr("Back", "返回"),
            close = tr("Close", "关闭"),
        ),
        action = if (managingMessageContext) MessageSelectionAction.Context(
            title = tr("Manage message context", "管理消息上下文"),
            hint = tr("Adjust what the model sees. Messages stay in this chat.", "调整发给模型的内容。消息仍保留在会话中。"),
            onlyExcluded = tr("Only excluded", "仅看已排除"),
            excluded = tr("Excluded from model context", "模型不可见"),
            excludeSelected = { count -> tr("Exclude ($count)", "不发给模型（$count）") },
            includeSelected = { count -> tr("Include ($count)", "重新纳入（$count）") },
            update = { keys, excluded, done ->
                tavern.setMessagesExcluded(active.summary.id, keys.mapTo(mutableSetOf(), Long::toInt), excluded, done)
            },
        ) else MessageSelectionAction.Delete(
            title = tr("Delete multiple messages", "批量删除消息"),
            review = { count -> tr("Delete selected ($count)", "删除所选（$count）") },
            confirm = tr("Delete the selected messages?", "删除所选消息？"),
            consequence = { count ->
                tr(
                    "This permanently deletes the selected messages ($count) and all their saved reply versions.",
                    "将永久删除 $count 条已选消息及其所有候选回复。",
                )
            },
            deleteLabel = tr("Delete permanently", "永久删除"),
            delete = { keys ->
                val indices = keys.mapTo(mutableSetOf(), Long::toInt)
                tavern.deleteMessages(active.summary.id, indices) {
                    deletingMessages = false
                    moveAfterDeletion(indices)
                }
            },
        ),
        busy = !interactive,
        error = state.feedback?.takeIf { it == if (managingMessageContext) messageContextError() else deleteMessagesError() },
        close = { deletingMessages = false; managingMessageContext = false },
    )
    deletingMessage?.let { index ->
        turns.getOrNull(index)?.let { turn ->
            ConfirmRemovalDialog(
                itemName = cleanConversationTitle(turn.content).ifBlank { if (turn.role == "user") user else assistant },
                heading = tr("Delete this message?", "删除这条消息？"),
                message = tr(
                    "This removes the message and any saved versions from this chat. You can’t undo this.",
                    "这条消息和它的所有候选回复都会从本会话删除。此操作无法撤销。",
                ),
                removeLabel = messageLabels.delete,
                dismissLabel = tr("Cancel", "取消"),
                onDismiss = { deletingMessage = null },
                onRemove = {
                    deletingMessage = null
                    tavern.deleteMessage(index) { moveAfterDeletion(setOf(index)) }
                },
            )
        }
    }
    if (confirmingDeletion && active.summary.isArchived) ConfirmRemovalDialog(
        itemName = sessionTitle(active.summary),
        heading = tr("Delete this chat permanently?", "永久删除此会话？"),
        message = tr(
            "You can’t undo this. The chat and its draft will be removed from this device.",
            "此操作无法撤销。会话和草稿将从此设备删除。",
        ),
        removeLabel = tr("Delete permanently", "永久删除"),
        dismissLabel = tr("Cancel", "取消"),
        onDismiss = { confirmingDeletion = false },
        onRemove = { confirmingDeletion = false; tavern.deleteArchivedChat(active.summary.id) },
    )
}

@Composable
private fun ConversationQuickPhrases(
    state: DesktopState,
    tavern: DesktopTavern,
    draft: TextFieldValue,
    close: () -> Unit,
    insert: (TextFieldValue) -> Unit,
) {
    QuickPhrasesDialog(
        phrases = state.savedQuickPhrases,
        draft = draft,
        labels = QuickPhraseLabels(
            title = tr("Quick phrases", "常用短语"),
            create = tr("New phrase", "新建短语"),
            saveDraft = tr("Save draft as phrase", "保存草稿为短语"),
            edit = tr("Edit", "编辑"),
            editTitle = tr("Edit phrase", "编辑短语"),
            editNamed = { name -> tr("Edit $name", "编辑 $name") },
            empty = tr("Save a phrase to reuse it in any chat.", "保存后可在任意会话中使用。"),
            appendHint = tr("Choose a phrase to add it to the end of your draft.", "选择短语后会追加到草稿末尾。"),
            insertHint = tr("Choose a phrase to insert at the cursor or replace selected text.", "选择短语可在光标处插入，或替换选中的文字。"),
            appendAtEnd = tr("Append at end", "追加到末尾"),
            search = tr("Search phrases", "搜索短语"),
            clear = tr("Clear", "清除"),
            noMatches = tr("No matching phrases.", "没有匹配的短语。"),
            name = tr("Name (optional)", "名称（可选）"),
            text = tr("Phrase", "短语内容"),
            duplicate = tr("A phrase with this name already exists.", "已有同名短语。"),
            tooLong = messageLengthWarning(),
            draftFull = tr("Shorten the draft before adding this phrase.", "请缩短草稿后再添加这条短语。"),
            save = tr("Save", "保存"),
            remove = tr("Remove", "移除"),
            confirmRemove = tr("Remove this phrase?", "移除这条短语？"),
            removeMessage = tr("This removes the phrase from the list.", "这条内容会从常用短语列表中移除。"),
            close = tr("Close", "关闭"),
            cancel = tr("Cancel", "取消"),
        ),
        working = state.busy,
        error = state.feedback?.takeIf { it == quickPhrasesError() },
        close = close,
        insert = insert,
        save = { phrase, previous, done -> tavern.saveQuickPhrase(phrase, previous, done) },
        remove = { phrase, done -> tavern.removeQuickPhrase(phrase, done) },
    )
}

@Composable
private fun generationPresetControls(tavern: DesktopTavern) = GenerationPresetControls(
    labels = GenerationPresetLabels(
        title = tr("Generation presets", "生成预设"),
        add = tr("Save as preset", "保存为预设"),
        importFile = tr("Import SillyTavern preset", "导入酒馆预设"),
        invalidImport = tr(
            "Choose a SillyTavern Chat Completion JSON with supported generation settings, up to 8 MB.",
            "请选择不超过 8 MB、含受支持生成参数的 SillyTavern 聊天补全 JSON。",
        ),
        imported = { tr("Imported $it", "已导入 $it") },
        alreadySaved = { tr("$it is already saved", "已保存过 $it") },
        name = tr("Preset name", "预设名称"),
        nameLimit = tr("Use up to $MAX_CONVERSATION_TITLE_LENGTH characters.", "最多输入 $MAX_CONVERSATION_TITLE_LENGTH 个字符。"),
        empty = tr("No saved generation presets.", "还没有保存的生成预设。"),
        save = tr("Save", "保存"),
        replace = tr("Replace preset", "替换预设"),
        error = tr("Couldn’t load or save generation presets.", "无法读取或保存生成预设。"),
        delete = tr("Delete preset", "删除预设"),
        deleteNamed = { name -> tr("Delete preset $name", "删除预设 $name") },
        confirmDelete = tr("Delete this preset?", "删除此预设？"),
        deleteExplanation = tr("This removes the preset from your saved list.", "此预设将从已保存列表中删除。"),
        back = tr("Back", "返回"),
        cancel = tr("Cancel", "取消"),
    ),
    load = tavern::loadGenerationPresets,
    save = tavern::saveGenerationPreset,
    remove = tavern::removeGenerationPreset,
    importPicker = { selected ->
        val title = tr("Import SillyTavern preset", "导入酒馆预设")
        val filter = FileNameExtensionFilter(tr("Generation preset (JSON)", "生成预设（JSON）"), "json")
        val launch: () -> Unit = {
            chooseFile(title, filter)?.let { path -> selected { tavern.importGenerationPreset(path) } }
        }
        launch
    },
)

private fun generationSettingsLabels(forNewChats: Boolean, connection: ModelConnection? = null) = GenerationSettingsLabels(
    title = if (forNewChats) tr("New chat defaults", "新会话默认设置") else tr("Generation settings", "生成设置"),
    hint = when {
        connection?.usesClaudeMessages == true -> {
            val tokens = NumberFormat.getIntegerInstance().format(CLAUDE_DEFAULT_MAX_OUTPUT_TOKENS)
            tr("Leave the output limit blank to use $tokens tokens.", "输出上限留空时使用 $tokens Token。")
        }
        connection?.usesGeminiContent == true -> tr(
            "Leave the output limit blank to use the model default.", "输出上限留空时使用模型默认值。",
        )
        forNewChats -> tr(
            "New free and character chats start with these settings. Leave fields blank to use the model defaults.",
            "新开的自由聊天和角色会话会带入这些设置。温度或输出上限留空时，使用模型默认值。",
        )
        else -> tr(
            "Leave temperature or output limit blank to use the model default.",
            "温度或输出上限留空时，使用模型默认值。",
        )
    },
    temperature = tr("Temperature", "温度"),
    temperatureHint = tr("Higher values can make replies more varied.", "值越高，回复通常越多变。"),
    fixedTemperatureHint = when {
        connection?.usesClaudeMessages == true -> tr("Claude uses its own sampling settings.", "Claude 使用自己的采样设置。")
        connection?.usesGeminiContent == true -> tr("Gemini uses its own sampling settings.", "Gemini 使用自己的采样设置。")
        else -> null
    },
    invalidTemperature = tr("Enter a number from 0 to 2.", "请输入 0 到 2 之间的数字。"),
    maxOutputTokens = tr("Maximum output tokens", "输出 Token 上限"),
    maxOutputTokensHint = tr("This limit can include reasoning tokens.", "这个上限可能包含推理 Token。"),
    invalidMaxOutputTokens = tr("Enter a positive whole number.", "请输入正整数。"),
    defaults = tr("Use model defaults", "使用模型默认值"),
    historyLength = tr("Chat history sent to the model", "发送给模型的聊天历史"),
    historyLengthHint = tr(
        "Longer history can use more input tokens. The latest message is always sent in full.",
        "历史越长，可能消耗更多输入 Token。最近一条消息始终发送全文。",
    ),
    historyOption = { length ->
        val title = when (length) {
            HistoryLength.Short -> tr("Short", "短")
            HistoryLength.Standard -> tr("Standard", "标准")
            HistoryLength.Extended -> tr("Extended", "长")
            is HistoryLength.Custom -> tr("Custom", "自定义")
        }
        val characters = NumberFormat.getIntegerInstance().format(length.characters)
        tr("$title · $characters chars", "$title · $characters 字符")
    },
    customHistory = tr("Custom", "自定义"),
    historyCharacters = tr("History character limit", "历史字符上限"),
    historyCharactersRange = NumberFormat.getIntegerInstance().let { format ->
        val min = format.format(HistoryLength.MIN_CUSTOM_CHARACTERS)
        val max = format.format(HistoryLength.MAX_CUSTOM_CHARACTERS)
        tr("Enter a whole number from $min to $max.", "请输入 $min 到 $max 之间的整数。")
    },
    save = tr("Save", "保存"),
    saveAndRetry = tr("Save and retry", "保存并重试"),
    cancel = tr("Cancel", "取消"),
    advancedSampling = AdvancedSamplingLabels(
        show = tr("Advanced sampling", "高级采样"),
        hide = tr("Hide advanced sampling", "收起高级采样"),
        hint = if (connection?.supportsDeepSeekThinking == true) tr(
            "Support depends on the DeepSeek model and thinking mode. Leave fields blank for model defaults.",
            "是否生效取决于 DeepSeek 型号和推理模式。留空时使用模型默认值。",
        ) else tr(
            "Support varies by model. Leave fields blank for model defaults.",
            "各模型的支持情况不同。留空时使用模型默认值。",
        ),
        topP = tr("Top P", "Top P"),
        topPHint = tr("Lower values narrow the choices of words or tokens.", "值越低，可选词元的范围越窄。"),
        topPRange = tr("Enter a number from 0 to 1.", "请输入 0 到 1 之间的数字。"),
        frequencyPenalty = tr("Frequency penalty", "词频惩罚"),
        frequencyHint = tr("Positive values discourage frequent repetition.", "正值会抑制反复出现的词元。"),
        presencePenalty = tr("Presence penalty", "存在惩罚"),
        presenceHint = tr("Positive values favor words or tokens the model hasn’t used yet.", "正值会鼓励模型使用尚未出现的词元。"),
        penaltyRange = tr("Enter a number from −2 to 2.", "请输入 −2 到 2 之间的数字。"),
    ),
    deepSeekThinking = if (connection?.supportsDeepSeekThinking == true) DeepSeekThinkingLabels(
        title = tr("DeepSeek thinking", "DeepSeek 推理模式"),
        hint = tr(
            "Thinking can take longer. DeepSeek applies the temperature setting when thinking is off.",
            "开启推理可能需要更长时间。关闭推理时，DeepSeek 才会使用温度设置。",
        ),
        option = { choice ->
            when (choice) {
                DeepSeekThinking.Default -> tr("Follow model default", "跟随模型默认设置")
                DeepSeekThinking.Enabled -> tr("Thinking on", "开启推理")
                DeepSeekThinking.Disabled -> tr("Thinking off", "关闭推理")
            }
        },
    ) else null,
)

@Composable
private fun ConnectionSettings(tavern: DesktopTavern, state: DesktopState, firstConnection: Boolean) {
    val saved = state.configurationProfile
    val forChat = state.configurationChatId != null
    var preset by remember { mutableStateOf(saved?.let { ModelPreset.forAddress(it.address.toString()) } ?: ModelPreset.DeepSeek) }
    var address by remember { mutableStateOf(saved?.address?.toString() ?: preset.address) }
    var model by remember { mutableStateOf(saved?.model ?: preset.model) }
    var key by remember { mutableStateOf("") }
    var selectedFirstProvider by remember { mutableStateOf(false) }
    var keyCleared by remember { mutableStateOf(false) }
    var streamingOverride by remember {
        mutableStateOf(false.takeIf { state.pending?.failureMessage == streamUnsupportedError() })
    }
    val streamReplies = streamingOverride ?: state.profiles.forModel(address, model)?.streamReplies ?: true
    var menu by remember { mutableStateOf(false) }
    var defaultsOpen by remember { mutableStateOf(false) }
    val checking = state.connectionTest == ConnectionTest.Checking
    var modelOptionsOpen by remember { mutableStateOf(false) }
    val modelUnavailable = state.connectionTest == ConnectionTest.ModelUnavailable
    LaunchedEffect(modelUnavailable) {
        if (modelUnavailable) modelOptionsOpen = true
    }
    val showModelOptions = modelOptionsOpen || modelUnavailable || state.profiles.entries.isNotEmpty() || preset.hasEditableAddress
    val validation = rememberConnectionFormValidation()
    val savedForAddress = state.profiles.forAddress(address)
    val existingKey = savedForAddress?.takeIf { it.apiKey.isNotEmpty() }
    val localAddress = ModelEndpoint.isLocalAddress(address)
    fun resetValidation() {
        validation.show(null)
        tavern.resetConnectionTest()
    }
    fun validateModel() = validation.show(ModelConnection.inputError(address, model, key, existingKey))
    fun chooseProvider(option: ModelPreset) {
        if (preset != option) {
            resetValidation()
            preset = option
            val existing = state.profiles.forPreset(option)
            address = existing?.address?.toString() ?: option.address
            model = existing?.model ?: option.model
            key = ""
            keyCleared = false
            streamingOverride = null
        }
        selectedFirstProvider = true
    }
    fun save(resumeAfterSave: Boolean) {
        if (!state.busy && !checking && validateModel()) tavern.saveConnection(address, model, key, streamReplies, resumeAfterSave)
    }
    val choosingProvider = firstConnection && !selectedFirstProvider
    val firstFieldFocus = remember { FocusRequester() }
    val backFromForm: () -> Unit = {
        if (!state.busy) {
            if (firstConnection && selectedFirstProvider) {
                resetValidation()
                selectedFirstProvider = false
            } else tavern.cancelConfiguration()
        }
    }
    val title = when {
        choosingProvider -> tr("Choose a provider", "选择模型供应商")
        forChat -> tr("Model connection for this chat", "此会话的模型连接")
        else -> tr("Model connection", "模型连接")
    }
    ConnectionSettingsLayout(
        firstConnection = firstConnection,
        title = title,
        dismiss = backFromForm,
        fields = fields@{
            if (choosingProvider) {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        tr("Choose a provider to use with an API key, or connect to a local server.", "选择供应商并使用 API Key，也可以连接本机服务。"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FirstConnectionProviders(
                        hostedLabel = tr("Hosted providers", "在线供应商"),
                        endpointLabel = tr("Your own endpoint", "自建服务"),
                        name = { providerName(it) },
                        choose = ::chooseProvider,
                    )
                }
                return@fields
            }
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    when {
                        state.pending?.action == ReplyAction.Send -> tr(
                            "Your message is still in the draft.",
                            "刚才的消息仍在草稿里。",
                        )
                        state.pending?.action == ReplyAction.Retry -> tr(
                            "Your message is saved. You can retry the reply now or later.",
                            "你的消息已保存，可以现在或稍后重试回复。",
                        )
                        forChat -> tr(
                            "Choose a model for the current chat. Models at the same address share an API key.",
                            "为当前会话选择模型。相同地址下的模型共用一份 API Key。",
                        )
                        else -> tr(
                            "Save connection sets the app’s default model. Requests go directly to the selected service.",
                            "点「保存连接」会将所选模型设为应用默认模型。请求会直接发给选定的服务。",
                        )
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (!firstConnection) Column {
                    FilledTonalButton(onClick = { menu = true }, enabled = !state.busy) { Text(providerName(preset)) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        ModelPreset.entries.forEach { option ->
                            DropdownMenuItem(text = { Text(providerName(option)) }, onClick = {
                                chooseProvider(option)
                                menu = false
                            })
                        }
                    }
                }
                SavedConnections(
                    profiles = state.profiles,
                    searchLabels = savedModelSearchLabels(),
                    enabled = !state.busy,
                    connectionName = { connectionName(it) },
                    select = { profile ->
                        resetValidation()
                        address = profile.address.toString()
                        preset = ModelPreset.forAddress(address)
                        model = profile.model
                        key = ""
                        keyCleared = false
                        streamingOverride = null
                    },
                )
                if (showModelOptions && !preset.hasEditableAddress) Text(address, style = MaterialTheme.typography.bodySmall)
                ConnectionFormFields(
                    address = address,
                    model = model,
                    apiKey = key,
                    customAddress = preset.hasEditableAddress,
                    showModel = showModelOptions,
                    enabled = !state.busy,
                    initialFocus = firstFieldFocus.takeIf { firstConnection },
                    validation = validation,
                    addressLabel = tr("Server address", "服务地址"),
                    addressPlaceholder = if (preset == ModelPreset.Local) ModelPreset.Local.address else "https://api.example.com/v1",
                    modelLabel = tr("Model ID", "模型 ID"),
                    keyLabel = if (localAddress) tr("API Key (optional)", "API Key（可选）") else "API Key",
                    keyHint = existingKey?.let {
                        if (key.isBlank()) tr(
                            "Models at this address share a key. Leave blank to keep it.",
                            "同一地址下的模型共用密钥。留空可继续使用已保存的密钥。",
                        ) else tr(
                            "Saving a new key updates all models at this address.",
                            "保存新密钥时，该地址下所有模型都会更新。",
                        )
                    } ?: if (keyCleared) tr("Enter the API key for the new address.", "请填写新地址使用的 API Key。") else null,
                    errorText = { it.message() },
                    changeAddress = {
                        if (key.isNotEmpty() && !ModelEndpoint.sameAddress(address, it)) {
                            key = ""
                            keyCleared = true
                        }
                        address = it
                        resetValidation()
                    },
                    changeModel = { model = it; resetValidation() },
                    changeKey = {
                        key = it
                        keyCleared = false
                        resetValidation()
                    },
                    sendAfterSaving = state.pending != null,
                    onDone = { save(resumeAfterSave = true) },
                    reportedModelError = if (modelUnavailable) {
                        tr("Check the model ID and its access permissions.", "请检查模型 ID 和访问权限。")
                    } else null,
                    keyPage = preset.keyPage?.takeIf { existingKey == null }?.let { url ->
                        ConnectionKeyPage(
                            url,
                            tr("Get an API key", "获取 API Key"),
                            tr("Couldn’t open the browser.", "无法打开浏览器。"),
                        )
                    },
                )
                RemoveSavedConnection(
                    profiles = state.profiles,
                    address = address,
                    model = model,
                    enabled = !state.busy && !checking,
                    labels = ConnectionRemovalLabels(
                        action = tr("Remove saved model", "移除已保存的模型"),
                        heading = tr("Remove this model?", "移除此模型？"),
                        lastModelMessage = tr(
                            "This is the last saved model at this address. Its API key will also be removed.",
                            "这是该地址下最后一个已保存的模型，API Key 也会随之移除。",
                        ),
                        noKeyMessage = tr("This model will be removed from saved connections.", "此模型将从已保存的连接中移除。"),
                        sharedKeyMessage = tr(
                            "Other models at this address will keep using the saved API key.",
                            "同一地址下的其他模型仍会使用已保存的 API Key。",
                        ),
                        remove = tr("Remove", "移除"),
                        cancel = tr("Cancel", "取消"),
                    ),
                    connectionName = { connectionName(it) },
                    fallbackMessage = { tr("The default model will switch to $it.", "默认模型将切换为 $it。") },
                    remove = tavern::removeConnection,
                )
                state.connectionNotice?.let { Text(it) }
                if (showModelOptions) {
                    ModelCatalogPicker(
                        labels = ModelCatalogLabels(
                            browse = tr("Find models", "查找模型"),
                            title = tr("Choose a model", "选择模型"),
                            loading = tr("Loading models from the service…", "正在从服务获取模型…"),
                            search = tr("Search model IDs", "搜索模型 ID"),
                            clearSearch = tr("Clear", "清除"),
                            noMatches = tr("No models match your search.", "没有匹配的模型。"),
                            close = tr("Close", "关闭"),
                        ),
                        enabled = !state.busy && !checking,
                        canOpen = { validation.show(ModelEndpoint.inputError(address, key, existingKey)) },
                        load = { tavern.listModels(address, key) },
                        failureText = { it.message() },
                        select = { model = it; resetValidation() },
                        batch = if (!forChat && state.pending == null) ModelCatalogBatch(
                            title = tr("Save multiple models", "保存多个模型"),
                            start = tr("Select multiple", "多选"),
                            save = { count -> tr("Save selected ($count)", "保存所选（$count）") },
                            alreadySaved = tr("Saved", "已保存"),
                            savedIds = state.profiles.entries.filter { it.matchesAddress(address) }.mapTo(mutableSetOf(), ModelConnection::model),
                            notice = when {
                                state.profiles.active == null -> tr("The first model you check becomes the default.", "第一个勾选的模型会设为默认。")
                                savedForAddress != null && key.isNotBlank() && key.trim() != savedForAddress.apiKey -> tr(
                                    "Saving also updates the API key for saved models at this address.",
                                    "保存时也会更新此地址下已保存模型使用的 API Key。",
                                )
                                else -> null
                            },
                            error = state.feedback?.takeIf { it == catalogModelSaveError() },
                            onSave = { ids -> tavern.saveCatalogModels(address, key, ids, streamReplies) },
                        ) else null,
                    )
                    ConnectionStreamingToggle(
                        checked = streamReplies,
                        enabled = !state.busy && !checking,
                        label = tr("Stream replies", "流式显示回复"),
                        hint = tr("Turn off to wait for the complete reply.", "关闭后，等模型生成完再显示整段回复。"),
                        change = { streamingOverride = it; resetValidation() },
                    )
                    if (!forChat && state.pending == null) TextButton(
                        onClick = { defaultsOpen = true },
                        enabled = !state.busy && !checking,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(tr("New chat defaults", "新会话默认设置")) }
                } else {
                    ConnectionModelOptions(
                        label = tr("Model options", "模型选项"),
                        model = model,
                        enabled = !state.busy,
                        onOpen = { modelOptionsOpen = true },
                    )
                }
                state.feedback?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        actions = actions@{
            if (choosingProvider) {
                return@actions
            }
            val pending = state.pending
            ConnectionActions(
                testLabel = if (checking) tr("Stop test", "停止测试") else tr("Test connection", "测试连接"),
                saveLabel = when {
                    pending?.round != null -> tr("Save and start replies", "保存并开始回复")
                    pending?.action == ReplyAction.Send && pending.failedModel == null -> tr("Save and send", "保存并发送")
                    pending != null -> tr("Save and continue", "保存并继续")
                    forChat -> tr("Save for this chat", "保存到此会话")
                    else -> tr("Save connection", "保存连接")
                },
                enabled = !state.busy,
                testing = checking,
                onTest = { if (validateModel()) tavern.testConnection(address, model, key, streamReplies) },
                onStopTest = tavern::stopConnectionTest,
                onSave = ::save,
                saveOnlyLabel = pending?.let { tr("Save only", "仅保存") },
                status = {
                    ConnectionTestResult(
                        message = when {
                            state.connectionTest == ConnectionTest.Passed && !streamReplies ->
                                tr("The model returned a complete reply with streaming off.", "已关闭流式，模型返回了完整回复。")
                            else -> state.connectionTest?.message() ?: tr(
                                "Sends a short test message and may use provider credits.",
                                "会发送一条短测试消息，可能消耗供应商额度。",
                            )
                        },
                        announce = state.connectionTest != null,
                        failed = when (state.connectionTest) {
                            null, ConnectionTest.Checking, ConnectionTest.Stopped, ConnectionTest.Passed -> false
                            else -> true
                        },
                        enabled = !state.busy && !checking,
                        testWithoutStreamingLabel = tr("Test without streaming", "关闭流式并测试"),
                        onTestWithoutStreaming = if (state.connectionTest == ConnectionTest.Reply && streamReplies) ({
                            if (validateModel()) {
                                streamingOverride = false
                                modelOptionsOpen = true
                                tavern.testConnection(address, model, key, streamReplies = false)
                            }
                        }) else null,
                    )
                },
                dismiss = {
                    if (!firstConnection) TextButton(
                        onClick = backFromForm,
                        enabled = !state.busy,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(tr("Cancel", "取消")) }
                },
            )
        },
    )
    if (defaultsOpen) GenerationSettingsDialog(
        initial = state.newChatGeneration,
        labels = generationSettingsLabels(forNewChats = true),
        presets = generationPresetControls(tavern),
        saving = state.busy,
        error = state.feedback?.takeIf { it == newChatGenerationSaveError() },
        onDismiss = { defaultsOpen = false },
        onSave = { settings -> tavern.changeNewChatGeneration(settings) { defaultsOpen = false } },
    )
}

@Composable
private fun ConnectionSettingsLayout(
    firstConnection: Boolean,
    title: String,
    dismiss: () -> Unit,
    fields: @Composable () -> Unit,
    actions: @Composable () -> Unit,
) {
    if (firstConnection) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier.widthIn(max = 560.dp).fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TavernIconButton(TavernSymbol.Back, tr("Back", "返回"), dismiss)
                    Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
                }
                Box(Modifier.weight(1f, fill = false).fillMaxWidth()) { fields() }
                Box(Modifier.align(Alignment.End)) { actions() }
            }
        }
    } else AlertDialog(
        onDismissRequest = dismiss,
        modifier = Modifier.dialogEntrance(),
        title = { Text(title) },
        text = fields,
        confirmButton = actions,
    )
}

private fun ConnectionInputError.message(): String = when (this) {
    ConnectionInputError.Address -> tr(
        "Use HTTPS or a local HTTP address on this device. Remove credentials, queries and fragments from the address.",
        "请输入 HTTPS 地址，或此设备上的本机 HTTP 地址。请移除地址里的凭据、查询参数和片段。",
    )
    ConnectionInputError.ModelRequired -> tr("Enter a model ID or choose one with Find models.", "请填写模型 ID，或点「查找模型」选择。")
    ConnectionInputError.ModelTooLong -> tr("The model ID is too long.", "模型 ID 太长了。")
    ConnectionInputError.ModelFormat -> tr("Enter a Gemini model ID, such as gemini-3.5-flash-lite.", "请输入 Gemini 模型 ID，例如 gemini-3.5-flash-lite。")
    ConnectionInputError.KeyRequired -> tr("Enter the API key for this service.", "请填写此服务的 API Key。")
    ConnectionInputError.KeyFormat -> tr("Check that you copied only the API key, without spaces.", "请只复制 API Key 本身，去掉其中的空格。")
}

private fun ModelCatalog.Failure.message(): String = when (this) {
    ModelCatalog.Failure.Invalid -> tr("Check the server address and its authentication settings.", "请检查服务地址及其认证设置。")
    ModelCatalog.Failure.AccessDenied -> ConnectionTest.AccessDenied.message()
    ModelCatalog.Failure.Unavailable -> tr(
        "This address doesn’t offer a model list. You can enter the model ID manually.",
        "这个地址没有提供模型列表，可以手动填写模型 ID。",
    )
    ModelCatalog.Failure.Quota -> quotaError()
    ModelCatalog.Failure.Rate -> rateLimitError()
    ModelCatalog.Failure.Network -> ConnectionTest.Network.message()
    ModelCatalog.Failure.Timeout -> tr(
        "The model list took too long to load. Try again or enter the model ID manually.",
        "获取模型列表超时。可以重试或手动填写模型 ID。",
    )
    ModelCatalog.Failure.Empty -> tr(
        "The service returned no model IDs. You can enter the model ID manually.",
        "服务没有返回模型 ID，可以手动填写。",
    )
    ModelCatalog.Failure.Response -> tr(
        "Couldn’t read the service’s model list. Try again or enter the model ID manually.",
        "无法读取服务的模型列表。可以重试或手动填写模型 ID。",
    )
}

private fun ConnectionTest.message(): String = when (this) {
    ConnectionTest.Checking -> tr("Testing…", "正在测试…")
    ConnectionTest.Stopped -> tr("Connection test stopped.", "已停止连接测试。")
    ConnectionTest.Passed -> tr("The model returned a reply.", "模型已返回回复。")
    ConnectionTest.Invalid -> tr("Check the server address, model ID and authentication.", "请检查服务地址、模型 ID 和认证设置。")
    ConnectionTest.AccessDenied -> tr("Check the API key and model access.", "请检查 API Key 和模型权限。")
    ConnectionTest.Quota -> quotaError()
    ConnectionTest.Endpoint -> tr("Check the service address and model ID.", "请检查服务地址和模型 ID。")
    ConnectionTest.ModelUnavailable -> modelUnavailableError()
    ConnectionTest.Rate -> rateLimitError()
    ConnectionTest.Network -> tr("Couldn’t reach the model service.", "无法连接模型服务，请检查网络和服务地址。")
    ConnectionTest.Timeout -> tr(
        "The model took too long to reply. Try again or choose another model.",
        "等待模型回复超时。可以重试或选择其他模型。",
    )
    ConnectionTest.Reply -> tr(
        "The service didn’t return a usable reply. Check the model ID or try again.",
        "服务没有返回可用的回复。请检查模型 ID 或重试。",
    )
}

private fun openingPreviewLabels() = OpeningPreviewLabels(
    readFull = tr("Read full opening", "查看完整开场白"),
    back = tr("Back", "返回"),
)

private fun groupOpeningLabels() = GroupOpeningLabels(
    choose = tr("Choose an opening", "选择开场白"),
    chosen = { tr("Opening · $it", "开场白 · $it") },
    withoutOpening = tr("I’ll write the first message", "由我先开口"),
    groupOpening = { tr("Group-only opening $it", "群聊专用开场白 $it") },
    opening = { tr("Opening $it", "开场白 $it") },
    preview = openingPreviewLabels(),
    loading = tr("Loading openings…", "正在加载开场白…"),
    error = tr("Couldn’t load group openings.", "无法加载群聊开场白。"),
    empty = tr("No openings are available for these characters.", "所选角色没有可用的开场白。"),
    apply = tr("Apply", "应用"),
    cancel = tr("Cancel", "取消"),
)

@Composable
private fun NewChatOpeningSettings(
    tavern: DesktopTavern,
    state: DesktopState,
    selection: CardSelection? = null,
    launch: OpeningSettingsLaunch? = null,
    edit: OpeningSettingsEdit? = null,
    runTrial: (suspend (String, OpeningChatSettings) -> WorldBookTrial)? = null,
) {
    var trialLine by remember { mutableStateOf("") }
    val worldLabels = remember { worldInfoLabels() }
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
            title = tr("Chat settings", "会话设置"),
            model = tr("Model", "模型"),
            automaticModel = tr("Use default model", "使用默认模型"),
            missingModel = tr("Model unavailable", "模型不可用"),
            emptyModels = tr("No saved models.", "还没有保存的模型。"),
            presets = tr("Generation presets", "生成预设"),
            initialGeneration = tr("Use starting settings", "沿用初始设置"),
            emptyPresets = tr("No saved generation presets.", "还没有保存的生成预设。"),
            world = tr("Saved world books", "已保存的世界书"),
            noBook = tr("No standalone books selected", "未选择独立世界书"),
            originalBook = tr("From this setup", "来自原有设置"),
            defaultBook = tr("Default for new chats", "新会话默认"),
            emptyBooks = tr("No saved world books yet.", "还没有保存的世界书。"),
            selectedBooks = { count ->
                tr(if (count == 1) "1 book selected" else "$count books selected", "已选 $count 本世界书")
            },
            bookLimit = { tr("$it books selected · Limit reached", "已选 $it 本世界书 · 已达上限") },
            search = tr("Search options", "搜索选项"),
            clear = tr("Clear", "清除"),
            noMatches = tr("No options match your search.", "没有匹配的选项。"),
            loadError = tr("Couldn’t load saved choices.", "无法读取已保存的选项。"),
            back = tr("Back", "返回"),
            apply = tr("Apply", "应用"),
            cancel = tr("Cancel", "取消"),
        ),
        enabled = (if (launch == null) !state.busy else state.canModifyChats) && edit?.enabled != false,
        connectionName = { connectionName(it) },
        loadPresets = tavern::loadGenerationPresets,
        loadBooks = tavern::loadSavedWorldBooks,
        bookImporter = OpeningBookImporter(
            label = worldLabels.importFile,
            labels = worldLabels.savedBooks.importResult,
            limited = worldLabels.limited,
            error = state.feedback?.takeIf { it == savedWorldBookImportError() },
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
            WorldBookTrialControls(worldBookTrialLabels(), trialLine, { trialLine = it }, { line, _ -> runTrial(line, settings) })
        },
    )
}

private fun worldBookImportLabels() = WorldBookImportLabels(
    imported = { tr("Saved as $it.", "已保存为「$it」。") },
    alreadySaved = { tr("Already saved as $it.", "这本书已保存为「$it」。") },
    summary = { added, existing, skipped ->
        tr("Added $added · Already saved $existing · Skipped $skipped", "新增 $added 本 · 已有 $existing 本 · 跳过 $skipped 份")
    },
    skippedFiles = { tr("Skipped files: $it", "跳过的文件：$it") },
    libraryFull = tr("Some books did not fit in the library.", "世界书库空间不足，部分文件未保存。"),
)

private fun savedWorldBookImportPicker(tavern: DesktopTavern, imported: (WorldBookImportResult) -> Unit): () -> Unit = {
    val files = choosePaths(
        tr("Import world info", "导入世界书"),
        FileNameExtensionFilter(tr("World info (JSON)", "世界书（JSON）"), "json"),
        multiple = true,
    )
    if (files.isNotEmpty()) tavern.importSavedWorldBooks(files, imported)
}

@Composable
private fun CardDialog(
    selection: CardSelection,
    busy: Boolean,
    feedback: String?,
    savedRoles: List<UserRole>,
    chooseRole: (UserRole) -> Unit,
    close: () -> Unit,
    confirm: (Int?) -> Unit,
    saveCard: () -> Unit,
    openingSettings: @Composable (Int?) -> Unit,
) {
    var selected by remember(selection.bytes) { mutableStateOf<Int?>(0) }
    var showingDetails by remember(selection.bytes) { mutableStateOf(false) }
    val previewScroll = rememberScrollState()
    val portrait = remember(selection.bytes) {
        selection.bytes.takeIf { CharacterCards.format(it) != CardFormat.Json }
    }
    val card = selection.card
    if (showingDetails) {
        CharacterCardInfoDialog(
            title = card.name,
            card = card,
            language = java.util.Locale.getDefault().language,
            labels = characterCardInfoLabels().copy(close = tr("Back", "返回")),
            avatar = { if (portrait != null) CharacterAvatar(card.name, imageKey = portrait) { decodeCardPortrait(portrait) } },
            close = { showingDetails = false },
        )
        return
    }

    AlertDialog(
        onDismissRequest = { if (!busy) close() },
        modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(0.92f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (portrait != null) CharacterAvatar(card.name, imageKey = portrait) { decodeCardPortrait(portrait) }
                Text(card.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        },
        text = {
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(previewScroll)) {
                if (selection.canSaveToLibrary) {
                    val description = remember(card, selection.openingRole) {
                        card.renderDescription(selection.openingRole.name, selection.openingRole.description)
                    }
                    if (description.isNotBlank()) {
                        Text(description, maxLines = 4, overflow = TextOverflow.Ellipsis)
                    }
                    ImportedCardActions(
                        detailsLabel = characterCardInfoLabels().action,
                        saveLabel = tr("Save character to library", "保存角色到角色库"),
                        savedLabel = libraryCardSaved(),
                        saved = selection.savedToLibrary,
                        enabled = !busy,
                        details = { showingDetails = true },
                        save = saveCard,
                    )
                    feedback?.takeIf { it == libraryCardSaveError() }?.let {
                        Text(
                            it,
                            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                if (card.hasUnsupportedFeatures) {
                    Text(tr("Some advanced card options aren’t applied. The original card is preserved.", "部分高级卡片设置暂未生效。原始角色卡会保留。"))
                }
                OpeningRolePicker(
                    savedRoles = savedRoles,
                    initialRole = selection.initialRole,
                    currentRole = selection.openingRole,
                    editLabel = tr("Edit for this chat", "为本次会话编辑"),
                    labels = openingRoleLabels(),
                    label = openingRoleLabel(selection.openingRole),
                    enabled = !busy,
                    select = chooseRole,
                )
                openingSettings(selected)
                CharacterOpenings(
                    card = card, selected = selected, enabled = !busy,
                    openingLabel = { tr("Opening $it", "开场白 $it") },
                    withoutOpeningLabel = tr("I’ll write the first message", "由我先开口"),
                    select = { selected = it },
                    previewLabels = openingPreviewLabels(),
                    userRole = selection.openingRole,
                    scenarioOverride = selection.setup?.promptOverrides?.scenario.orEmpty(),
                )
                feedback?.takeUnless { it == libraryCardSaveError() }?.let {
                    Text(it, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(onClick = { confirm(selected) }, enabled = !busy) { Text(tr("Start chat", "开始聊天")) }
        },
        dismissButton = {
            TextButton(onClick = close, enabled = !busy) {
                Text(if (selection.savedToLibrary) tr("Close", "关闭") else tr("Cancel", "取消"))
            }
        },
    )
}

private fun userRoleLabels(editingPreset: Boolean = false) = UserRoleLabels(
    title = tr("My role", "我的角色"),
    hint = if (editingPreset) tr("Leave the name blank to use User.", "称呼留空时使用 User。") else tr(
        "Your name and role description are sent to the model in this chat. Leave the name blank to use User.",
        "称呼和角色描述会随本会话发给模型。称呼留空时使用 User。",
    ),
    name = tr("Name (optional)", "称呼（可选）"),
    description = tr("Role description (optional)", "角色描述（可选）"),
    lengthWarning = { tr("Use up to $it characters.", "请输入不超过 $it 个字符。") },
    clearName = tr("Clear", "清除"),
    save = if (editingPreset) tr("Save", "保存") else tr("Apply to chat", "应用到会话"),
    cancel = tr("Cancel", "取消"),
    savedRoles = tr("Saved roles", "常用身份"),
    saveRole = tr("Save as reusable role", "保存为常用身份"),
    removeRole = tr("Remove saved role", "移除常用身份"),
    confirmRemove = tr("Remove this saved role?", "移除这个常用身份？"),
    removeExplanation = tr("Your existing chats keep their roles.", "已有会话会保留各自的角色设定。"),
    duplicateRole = tr("This role is already saved.", "这个身份已保存。"),
)

private fun openingRoleLabels() = userRoleLabels().copy(
    hint = tr("These details are saved in the new chat.", "设定会保存到新会话。"),
    save = tr("Apply", "应用"),
    savedRoles = tr("Choose a role", "选用身份"),
)

private fun openingRoleLabel(role: UserRole) = tr("My role · ${role.displayName}", "我的角色 · ${role.displayName}")

private fun messageLengthWarning() = tr(
    "A message can be up to $MAX_CHAT_DRAFT_LENGTH characters. Shorten it or send it in parts.",
    "每条消息最多 ${MAX_CHAT_DRAFT_LENGTH} 个字符，请缩短或分几条发送。",
)

private fun chatModelLabels() = ChatModelLabels(
    settings = tr("Model connection", "模型连接"),
    shortSettings = tr("Model", "模型"),
    onlyThisChat = tr("Only for this chat", "仅用于本会话"),
    setDefault = tr("Set as default model", "设为默认模型"),
    defaultScope = tr(
        "Applies to new chats and chats that follow the default.",
        "新会话和跟随默认模型的会话都会使用所选模型。",
    ),
    settingsForChat = tr("Model connection for this chat", "此会话的模型连接"),
    followDefault = tr("Use default model", "跟随默认模型"),
    current = tr("Current", "当前使用"),
    unavailable = tr("Model unavailable", "模型不可用"),
)

private fun savedModelSearchLabels() = SavedModelSearchLabels(
    title = tr("Saved models", "已保存的模型"),
    field = tr("Search saved models", "搜索已保存的模型"),
    clear = tr("Clear", "清除"),
    noMatches = tr("No matches. Try a model ID, provider, or address.", "没有匹配项。试试模型 ID、供应商名称或服务地址。"),
    close = tr("Close", "关闭"),
)

private fun connectionName(profile: ModelConnection): String {
    val address = profile.address.toString()
    val provider = ModelPreset.forAddress(address)
    return if (provider.hasEditableAddress) address else providerName(provider)
}

private fun providerName(provider: ModelPreset): String = when (provider) {
    ModelPreset.Anthropic -> "Claude (Anthropic)"
    ModelPreset.Gemini -> "Gemini (Google)"
    ModelPreset.Local -> tr("Local server", "本机服务")
    ModelPreset.Custom -> tr("Custom", "自定义")
    ModelPreset.SiliconFlow -> tr("SiliconFlow", "硅基流动")
    else -> provider.name
}

private fun characterCardFilter() =
    FileNameExtensionFilter(tr("Character cards (PNG, JSON, CHARX)", "角色卡（PNG、JSON、CHARX）"), "png", "json", "charx")

private fun chatboxExportLabels() = ChatboxExportLabels(
    title = tr("Export to Chatbox", "导出到 Chatbox"),
    summary = tr(
        "This unencrypted V2 ZIP adds new chats with their text and images. It leaves out drafts, cards, world books, memory and connection settings.",
        "V2 ZIP 未加密，包含聊天正文和图片。导入 Chatbox 后会新增会话，原记录保留。草稿、角色卡、世界书、记忆和连接设置不会导出。",
    ),
    versions = tr("Keep other reply versions", "保留其他回复版本"),
    mapping = tr("Other replies become branches. Alternate openings become history threads.", "其他回复会存为分支，候选开场白会存入历史话题。"),
    excluded = tr("Include messages excluded from context", "包含已排除出上下文的消息"),
    warning = tr("Chatbox treats these as ordinary messages and may send them to the model.", "Chatbox 会把它们当作普通消息，后续可能发送给模型。"),
    next = { tr("Next ($it)", "下一步（$it）") },
    selectedOutside = { tr("$it selected outside these results", "另有 $it 条已选会话在当前结果之外") },
    selectResults = tr("Select all results", "全选当前结果"),
    clearSelection = tr("Clear selection", "清空选择"),
    save = { tr("Export ZIP ($it)", "导出 ZIP（$it）") },
    cancel = tr("Cancel", "取消"),
)

private fun saveLibraryExport(tavern: DesktopTavern, request: LibraryExportRequest) {
    val options = request.chatbox
    val title = if (options != null) tr("Export to Chatbox", "导出到 Chatbox") else tr("Export library backup", "导出资料库备份")
    val path = chooseFile(title, backupFileFilter(), request.filename) ?: return
    val ids = request.chatIds?.map(UUID::fromString)?.toSet()
    if (options != null) tavern.exportChatbox(path, requireNotNull(ids), options)
    else tavern.exportLibrary(path, ids, request.includeDrafts, request.libraryItemsOnly)
}

private fun backupFileFilter() = FileNameExtensionFilter(tr("Chat backup (ZIP)", "聊天备份（ZIP）"), "zip")

@Composable
private fun ConversationBookmarksDialog(
    active: DesktopSession,
    user: String,
    assistant: String,
    bookmarkActions: MessageBookmarkActions,
    visible: Boolean,
    memorySaveRevision: Int,
    close: () -> Unit,
    select: (Int, String?) -> Unit,
    addToMemory: ((List<Int>) -> Unit)?,
) {
    val turns = active.backup.turns
    BookmarkedMessagesDialog(
        bookmarkActions = bookmarkActions,
        visible = visible,
        memorySaveRevision = memorySaveRevision,
        existingMemory = active.backup.memory,
        title = tr("Bookmarked messages", "已收藏的消息"),
        empty = tr("Bookmark a message from its actions menu to find it here.", "在消息操作中点「收藏消息」，就能在这里找到它。"),
        closeLabel = tr("Close", "关闭"),
        bookmarks = remember(turns, user, assistant) {
            turns.indices.reversed().mapNotNull { index ->
                val turn = turns[index]
                if (!turn.bookmarked) return@mapNotNull null
                val name = turn.speakerName ?: if (turn.role == "user") user else assistant
                BookmarkedMessage(index, name, turn.content, turn.images.firstOrNull())
            }
        },
        searchLabels = BookmarkSearchLabels(
            field = tr("Search bookmarks", "搜索收藏"),
            clear = tr("Clear search", "清除搜索"),
            noMatches = tr("No bookmarks match. Try a different word or speaker.", "没有匹配的收藏。试试其他关键词或发言人。"),
        ),
        imageLabel = tr("Attached image", "已添加的图片"),
        decodeImage = ::decodeChatThumbnail,
        close = close,
        select = select,
        memoryLabels = BookmarkMemoryLabels(
            title = tr("Add bookmarks to memory", "从收藏加入记忆"),
            add = tr("Add to memory", "加入会话记忆"),
            review = { count -> tr("Review notes ($count)", "预览记忆（$count）") },
            back = tr("Back", "返回"),
            selectResults = tr("Select all results", "全选当前结果"),
            clearSelection = tr("Clear selection", "清空选择"),
            selectedOutsideResults = { count -> tr("$count selected outside these results", "另有 $count 条已选消息在当前结果之外") },
            previewLimit = tr(
                "Choose fewer messages. The preview can contain up to $MAX_MEMORY_SOURCE_LENGTH characters, including existing memory.",
                "请减少勾选项。预览最多包含 $MAX_MEMORY_SOURCE_LENGTH 个字符，含已有记忆。",
            ),
        ),
        addToMemory = addToMemory,
    )
}

private fun conversationReplyRoundLabels(hasDraft: Boolean, canKeepDraft: Boolean) = ReplyRoundLabels(
    title = tr("Let several characters reply", "让多位角色回复"),
    instructions = tr(
        "Choose at least two characters. Starting a round sends one model request per character.",
        "至少选择两位角色。开始发言后，每位角色会请求模型一次。",
    ),
    sendDraftAndStart = if (hasDraft) tr("Send draft and start", "发送草稿并开始") else null,
    keepDraft = if (canKeepDraft) tr("Keep draft and reply to chat", "保留草稿并接着聊") else null,
    preview = tr("Preview first request", "预览首条请求"),
    originalCharacter = tr("Chat’s character", "会话原角色"),
    confirm = { tr("Start round ($it)", "开始发言（$it）") },
    cancel = tr("Cancel", "取消"),
    clear = tr("Clear selection", "清空选择"),
    save = tr("Save order", "保存顺序"),
    removeSaved = tr("Remove saved order", "移除已保存顺序"),
    noMessage = tr("Add a message before starting a round.", "写一条消息后即可开始发言。"),
    search = tr("Search names and tags", "搜索名字和标签"),
    clearSearch = tr("Clear", "清除"),
    noMatches = tr("No characters match your search.", "没有匹配的角色。"),
    selectedOutsideResults = { tr("Selected speakers outside these results · $it", "当前结果之外的已选角色 · $it") },
    moveEarlier = { tr("Move $it earlier", "将 $it 前移") },
    moveLater = { tr("Move $it later", "将 $it 后移") },
)

private fun chapterLabels() = ChapterLabels(
    chapters = tr("Chapters", "章节"),
    currentChapter = { chapter ->
        if (chapter.hasNotes) tr("Recap · ${chapter.title}", "剧情回顾 · ${chapter.title}")
        else tr("Chapter · ${chapter.title}", "章节 · ${chapter.title}")
    },
    add = tr("Add chapter", "添加章节"),
    edit = tr("Edit chapter", "编辑章节"),
    title = tr("Chapter title", "章节标题"),
    writeRecap = tr("Write recap", "写剧情回顾"),
    draftRecap = tr("Draft recap", "起草回顾"),
    draftRecapHint = tr("Uses this chat’s model and the text from this chapter. Long chapters use the most recent text.", "使用本会话的模型和本章文字。章节较长时会取最近的文字。"),
    draftRecapConnection = tr("Connect a model for this chat to draft a recap.", "为此会话连接模型后即可起草回顾。"),
    draftRecapStop = tr("Stop drafting", "停止起草"),
    draftRecapPending = tr("Drafting recap…", "正在起草剧情回顾…"),
    draftRecapReady = tr("Draft ready. Review it before saving.", "回顾草稿已生成，可修改后保存。"),
    draftRecapUndo = tr("Restore notes before drafting", "恢复起草前的回顾"),
    events = tr("What happened", "发生的事"),
    relationships = tr("Character relationships", "人物关系"),
    openThreads = tr("Unresolved threads", "未解线索"),
    empty = tr("Open a message’s actions and choose Add chapter.", "在消息操作中选择「添加章节」。"),
    search = tr("Search chapters and recaps", "搜索章节和回顾"),
    clearSearch = tr("Clear", "清除"),
    noMatches = tr("No chapters match. Try another word or phrase.", "没有匹配的章节，试试其他关键词。"),
    showRecap = tr("View recap", "查看回顾"),
    hideRecap = tr("Hide recap", "收起回顾"),
    showActions = tr("Chapter actions", "本章操作"),
    hideActions = tr("Hide actions", "收起操作"),
    branchFromEnd = tr("Branch from chapter end", "从本章结尾分支"),
    addToMemory = tr("Add recap to memory", "将回顾加入记忆"),
    selectRecaps = tr("Select recaps for memory", "选择多章回顾"),
    reviewMemory = { count -> tr("Review memory ($count)", "预览记忆（$count）") },
    selectedOutsideResults = { count ->
        tr("$count selected outside these results", "另有 $count 章已选回顾在当前结果之外")
    },
    memoryPreviewLimit = tr(
        "Choose fewer recaps. The preview can contain up to $MAX_MEMORY_SOURCE_LENGTH characters, including existing memory.",
        "请减少所选回顾。预览最多包含 $MAX_MEMORY_SOURCE_LENGTH 个字符，含已有记忆。",
    ),
    back = tr("Back", "返回"),
    saveAndReviewMemory = tr("Save chapter and review memory", "保存章节并预览记忆"),
    remove = tr("Remove chapter", "移除章节"),
    confirmRemove = tr("Remove this chapter and its recap?", "移除这个章节和它的回顾？"),
    save = tr("Save", "保存"),
    close = tr("Close", "关闭"),
    cancel = tr("Cancel", "取消"),
)

private fun chapterRecapDraftError(reason: String?): String = when (reason) {
    "chapter_recap_connection" -> tr("Connect a model for this chat to draft a recap.", "为此会话连接模型后即可起草回顾。")
    "chapter_recap_empty" -> tr("There’s no chapter text available to draft from.", "本章没有可用于起草的文字。")
    "chapter_recap_format" -> tr("The model returned an incomplete recap. Try again or write it yourself.", "模型返回的回顾不完整。可以重试或手写。")
    "chapter_recap_size", "output_limit" -> tr("The recap was too long. Try again or write it yourself.", "回顾草稿过长。可以重试或手写。")
    "chapter_recap_timeout" -> tr("Drafting took too long. Try again.", "起草超时，请重试。")
    "auth" -> tr("Check the API key and model access.", "请检查 API Key 和模型权限。")
    "quota" -> quotaError()
    "rate" -> rateLimitError()
    "network" -> tr("Couldn’t reach the model service.", "无法连接模型服务。")
    "endpoint" -> tr("Check the service address and model ID.", "请检查服务地址和模型 ID。")
    "model_unavailable" -> modelUnavailableError()
    "request_size", "context_length" -> tr("This chapter is too long for the model. Split the chapter or choose another model.", "本章文字超过模型限制。可以拆分章节或换一个模型。")
    else -> tr("Couldn’t draft a recap. Try again.", "无法起草剧情回顾，请重试。")
}

private fun chatOptionLabel(option: ChatOption, session: SessionSummary): String = when (option) {
    ChatOption.BookmarkedMessages -> tr("Bookmarked messages", "已收藏的消息")
    ChatOption.Chapters -> tr("Chapters", "章节")
    ChatOption.DeleteMessages -> tr("Delete multiple messages", "批量删除消息")
    ChatOption.MessageContext -> tr("Manage message context", "管理消息上下文")
    ChatOption.SelectReplyCharacter -> tr("Choose next speaker", "选择下一位发言角色")
    ChatOption.ManageSpeakers -> tr("Manage speakers", "管理发言名单")
    ChatOption.ContinueCharacter -> tr("Continue with a character card", "用角色卡续聊")
    ChatOption.NewCharacterChat -> tr("New chat with this character", "和此角色新聊")
    ChatOption.CardDetails -> tr("Card details", "查看角色卡")
    ChatOption.EditCharacter -> tr("Edit character", "编辑角色")
    ChatOption.Rename -> tr("Rename chat", "重命名会话")
    ChatOption.TogglePin -> if (session.isPinned) tr("Unpin chat", "取消置顶") else tr("Pin chat", "置顶会话")
    ChatOption.SaveCharacter -> tr("Save character to library", "保存角色到角色库")
    ChatOption.MyRole -> tr("My role", "我的角色")
    ChatOption.Memory -> tr("Conversation memory", "会话记忆")
    ChatOption.ReplyInstructions -> tr("Reply instructions", "回复要求")
    ChatOption.StoryBranches -> tr("Story branches", "剧情分支")
    ChatOption.AuthorNote -> tr("Author’s note", "作者备注")
    ChatOption.PromptOverrides -> tr("Scenario and prompts", "场景与提示词")
    ChatOption.Generation -> tr("Generation settings", "生成设置")
    ChatOption.TokenUsage -> tr("Token usage", "Token 用量")
    ChatOption.StartFresh -> tr("New chat with these settings", "按当前设置新聊")
    ChatOption.SaveOpeningTemplate -> tr("Save as opening template", "保存为开局模板")
    ChatOption.RequestPreview -> tr("Request preview", "请求预览")
    ChatOption.WorldInfo -> tr("World info", "世界书")
    ChatOption.ExportBackup -> tr("Export chat backup", "导出聊天备份")
    ChatOption.ExportChatbox -> tr("Export to Chatbox", "导出到 Chatbox")
    ChatOption.ExportSillyTavern -> tr("Export SillyTavern solo chat", "导出酒馆单聊")
    ChatOption.ExportSillyTavernGroup -> tr("Export SillyTavern group chat", "导出酒馆群聊")
    ChatOption.ExportMarkdown -> tr("Export Markdown", "导出 Markdown")
    ChatOption.ExportHtml -> tr("Export HTML (with images)", "导出 HTML（含图片）")
    ChatOption.ExportCard -> tr("Export character card", "导出角色卡")
    ChatOption.ImportSillyTavern -> tr("Import SillyTavern chat", "导入酒馆聊天")
    ChatOption.ToggleArchive -> if (session.isArchived) tr("Move to chats", "移回会话列表") else tr("Archive chat", "归档会话")
    ChatOption.Delete -> tr("Delete permanently", "永久删除")
}

private fun authorNoteLabels() = AuthorNoteLabels(
    title = tr("Author’s note", "作者备注"),
    hint = tr("This note applies to this chat. Clear the field and save to remove it.", "备注只用于此会话。清空正文并保存即可移除。"),
    content = tr("Note for this chat", "本会话的备注"),
    contentLimit = tr("Use up to ${AuthorNote.MAX_CONTENT} characters.", "请输入不超过 ${AuthorNote.MAX_CONTENT} 个字符。"),
    position = tr("Where to include the note", "插入位置"),
    positionName = {
        when (it) {
            AuthorNotePosition.BeforePrompt -> tr("Before main prompt", "主提示词之前")
            AuthorNotePosition.AfterScenario -> tr("After scenario", "场景之后")
            AuthorNotePosition.InChat -> tr("In chat history", "聊天记录内")
        }
    },
    interval = tr("Frequency in player messages", "触发间隔（玩家消息数）"),
    intervalHint = tr(
        "0 pauses the note. 1 includes it in every reply request.",
        "填 0 暂停备注，填 1 则每次请求回复都带入。",
    ),
    intervalError = tr(
        "Enter a whole number from 0 to ${AuthorNote.MAX_INTERVAL}.",
        "请输入 0 到 ${AuthorNote.MAX_INTERVAL} 之间的整数。",
    ),
    depth = tr("Depth", "插入深度"),
    depthHint = tr(
        "0 places the note after the latest message. 1 places it before that message.",
        "深度 0 放在最新消息之后，深度 1 放在它之前。",
    ),
    depthError = tr(
        "Enter a whole number from 0 to ${CharacterNote.MAX_DEPTH}.",
        "请输入 0 到 ${CharacterNote.MAX_DEPTH} 之间的整数。",
    ),
    role = tr("Message role", "消息角色"),
    roleName = ::loreRoleLabel,
    save = tr("Save", "保存"),
    cancel = tr("Cancel", "取消"),
)

private fun localBackupLabels() = LocalBackupLabels(
    title = tr("Encrypted backups", "加密备份"),
    automatic = tr("Automatic backup", "自动备份"),
    summary = tr(
        "Back up chats, cards, and world books daily while RoleCard Tavern is open. Keep the latest $LOCAL_BACKUP_RETENTION versions on this Mac.",
        "罗卡运行时每天备份会话、角色卡和世界书，在这台 Mac 上保留最近 $LOCAL_BACKUP_RETENTION 份。",
    ),
    history = tr("Backup history", "备份历史"),
    empty = tr("No backups yet.", "还没有备份。"),
    nothingToBackUp = tr("There’s nothing to back up yet.", "资料库还没有可备份的内容。"),
    saving = tr("Saving encrypted backup…", "正在保存加密备份…"),
    saved = tr("Encrypted backup saved.", "加密备份已保存。"),
    error = localBackupError(),
    backUpNow = tr("Back up now", "立即备份"),
    close = tr("Close", "关闭"),
)

private fun worldBookTrialLabels() = WorldBookTrialLabels(
    title = tr("Test world books", "世界书试跑"),
    line = tr("Sample message", "示例台词"),
    run = tr("Run test", "试跑"),
    running = tr("Testing…", "正在试跑…"),
    useDraft = tr("This test includes your current edits.", "试跑会使用当前编辑的内容。"),
    testChatDraft = tr("Test chat draft", "试跑当前草稿"),
    chatDraftResult = tr("Results for the current chat draft", "当前会话草稿的试跑结果"),
    error = tr("Couldn’t test the world books.", "无法试跑世界书。"),
    empty = tr("No entries are available for this test.", "没有可参与本次试跑的条目。"),
    unnamed = tr("Untitled entry", "未命名条目"),
    worldBook = tr("World info", "世界书"),
    characterBook = tr("Character world book", "角色世界书"),
    back = tr("Back", "返回"),
    hideUnmatched = tr("Hide unmatched keywords", "收起关键词未匹配的条目"),
    editEntry = tr("Edit entry", "编辑条目"),
    searchResults = tr("Search entries and books", "搜索条目名和世界书名"),
    clearSearch = tr("Clear", "清除"),
    noMatchingResults = tr("No matching results. Try another entry or world book name.", "没有匹配的结果，试试其他条目名或世界书名。"),
    speaker = { speak -> tr("Replying as $speak", "当前发言角色为 $speak") },
    tally = { matches, count -> tr("Included $matches of $count", "已加入 $matches / $count 条") },
    showUnmatched = { count -> tr("Show unmatched keywords ($count)", "展开关键词未匹配的条目（$count）") },
    activation = { activation -> when (activation) {
        LoreActivation.Always -> tr("Always active", "常驻生效")
        LoreActivation.Keyword -> tr("Keyword matched", "关键词匹配")
        LoreActivation.Recursive -> tr("Matched through another entry", "递归匹配")
        LoreActivation.Sticky -> tr("Still active from an earlier reply", "延续上一轮激活")
    } },
    exclusion = LoreTrialExclusion::label,
)

private fun LoreTrialExclusion.label(): String = when (this) {
    LoreTrialExclusion.Disabled -> tr("Disabled", "已停用")
    LoreTrialExclusion.NoKeyword -> tr("No keyword matched", "关键词未匹配")
    LoreTrialExclusion.Secondary -> tr("Secondary condition unmet", "次要关键词条件未满足")
    LoreTrialExclusion.MatcherUnavailable -> tr("Keyword pattern could not be evaluated", "无法检查关键词表达式")
    LoreTrialExclusion.ActivationDelay -> tr("Activation delay", "尚未达到激活轮次")
    LoreTrialExclusion.Speaker -> tr("Speaker filter", "当前发言角色不符合条件")
    LoreTrialExclusion.Generation -> tr("Reply action filter", "当前回复操作不符合条件")
    LoreTrialExclusion.AuthorNote -> tr("Author’s note is inactive", "作者注释当前未生效")
    LoreTrialExclusion.Cooldown -> tr("Cooling down", "仍在冷却期")
    LoreTrialExclusion.Recursion -> tr("Recursion condition unmet", "递归条件未满足")
    LoreTrialExclusion.Group -> tr("Another entry won the inclusion group", "同组的其他条目优先")
    LoreTrialExclusion.Chance -> tr("Activation chance did not pass", "未通过激活概率")
    LoreTrialExclusion.Budget -> tr("Blocked by the world book budget", "超出世界书预算")
    LoreTrialExclusion.Placement -> tr("No insertion space or outlet", "插入位置无剩余空间或没有匹配的出口")
}

private fun worldInfoLabels() = WorldInfoLabels(
    bulk = WorldInfoBulkLabels(
        manage = tr("Manage entries", "批量管理条目"),
        selectResults = tr("Select all results", "全选当前结果"),
        clearSelection = tr("Clear selection", "清空选择"),
        enable = { count -> tr("Enable ($count)", "启用（$count）") },
        disable = { count -> tr("Disable ($count)", "停用（$count）") },
        outsideResults = { count -> tr("$count selected outside these results", "另有 $count 条已选条目在当前结果之外") },
        cannotEnable = tr(
            "To enable these entries, add text and a keyword, or add text and set them to always active.",
            "部分条目还不能启用。请填写正文和关键词，或填写正文并设为始终生效。",
        ),
    ),
    savedBooks = SavedWorldBookLabels(
        title = tr("Saved world books", "已保存的世界书"),
        search = tr("Search saved books", "搜索已保存的世界书"),
        empty = tr("No saved world books yet.", "还没有保存的世界书。"),
        noMatches = tr("No saved books match your search.", "没有匹配的已保存世界书。"),
        saveCurrent = tr("Save this book", "保存当前世界书"),
        name = tr("Book name", "世界书名称"),
        saved = tr("World book saved.", "世界书已保存。"),
        importResult = worldBookImportLabels(),
        replaceSaved = tr("Replace saved copy", "替换已保存的副本"),
        editSaved = tr("Edit saved book", "编辑已保存的世界书"),
        editScope = tr("Edits update the saved book. Existing chats keep their copies.", "改动会更新资料库里的书。已有会话会保留各自的副本。"),
        trialScope = tr("This test uses this book and your sample message.", "试跑使用这本书和你输入的示例台词。"),
        removeEntryMessage = tr("This entry will be removed from the saved book.", "此条目将从已保存的世界书中移除。"),
        saveHint = tr("Save a copy for use in other chats.", "保存一份副本，供其他会话使用。"),
        apply = tr("Use in this chat", "用于此会话"),
        startChat = tr("Start chat with this book", "用这本世界书开聊"),
        attach = tr("Add as another book", "作为另一本添加"),
        batchAttach = tr("Add several books", "批量附加世界书"),
        batchAttachAction = { count -> tr("Add selected ($count)", "添加所选（$count）") },
        batchAttachCapacity = { count, slots -> tr("$count selected · $slots more allowed", "已选 $count 本 · 还可选 $slots 本") },
        refreshAttachment = tr("Update this chat’s copy", "更新此会话的副本"),
        confirmRefreshAttachment = tr("Replace this chat’s copy?", "替换此会话的副本？"),
        refreshAttachmentMessage = tr(
            "The saved book will replace this chat’s copy, including any edits made here.",
            "已保存的世界书会替换此会话的副本及对它的修改。",
        ),
        attachmentLimit = tr("This chat already has eight additional books.", "此会话已附加八本世界书。"),
        defaultBook = tr("Default for new chats", "新会话默认"),
        setDefault = tr("Set as default for new chats", "设为新会话默认"),
        clearDefault = tr("Clear default for new chats", "取消新会话默认"),
        defaultHint = tr("New chats start with a copy of this book.", "新会话会带入这本世界书的副本。"),
        removeSaved = tr("Remove saved copy", "移除已保存的副本"),
        confirmRemoval = tr("Remove this saved book?", "移除这本已保存的世界书？"),
        removalMessage = tr("Chats keep their own copies.", "已有会话会保留各自的副本。"),
        unavailable = savedWorldBooksError(),
    ),
    title = tr("World info", "世界书"),
    attachedBooks = tr("Additional books in this chat", "此会话附加的世界书"),
    detachBook = tr("Detach", "取消附加"),
    confirmDetachBook = tr("Detach this world book?", "取消附加这本世界书？"),
    detachBookMessage = tr("This removes this chat’s copy and any edits made here.", "此会话的世界书副本及对它的修改都会移除。"),
    attachedBookScope = tr("Changes apply to this chat’s copy.", "改动仅应用于此会话的副本。"),
    backToBooks = tr("Back to world info", "返回世界书"),
    embedded = EmbeddedWorldInfoLabels(
        title = tr("Card world info", "卡内世界书"),
        scope = tr("Changes apply to this chat’s copy of the character card.", "改动应用于当前会话的角色卡副本。"),
        cannotAdd = tr("This card can’t accept more entries.", "这张角色卡无法添加更多条目。"),
        removeMessage = tr("This removes the entry from this chat’s character card.", "这会从当前会话的角色卡移除此条目。"),
        untitled = { tr("Entry $it", "条目 $it") },
        limited = tr("Uses matching rules skipped by this app.", "含有应用会跳过的匹配规则。"),
        enable = tr("Enable entry", "启用条目"),
        disable = tr("Disable entry", "停用条目"),
    ),
    prompt = tr(
        "Add an entry or import a SillyTavern world info file. Matching entries guide model replies.",
        "可以添加条目或导入 SillyTavern 世界书。匹配到的条目会用于模型回复。",
    ),
    empty = tr("This world info has no entries yet.", "这本世界书还没有条目。"),
    limited = worldInfoLimited(),
    atLimit = tr("This book has reached the 128-entry limit for adding entries.", "这本世界书已达到 128 条的新增上限。"),
    importFile = tr("Import JSON", "导入 JSON"),
    replaceFile = tr("Replace JSON", "替换 JSON"),
    mergeFile = tr("Merge entries from JSON", "从 JSON 合并条目"),
    exportFile = tr("Export JSON", "导出 JSON"),
    remove = tr("Remove from chat", "从聊天移除"),
    confirmRemove = tr("Remove this world info?", "移除这本世界书？"),
    removeMessage = tr(
        "This removes the world info and its entries from the current conversation.",
        "这会从当前会话移除世界书及其中的条目。",
    ),
    search = tr("Search entries", "搜索条目"),
    clear = tr("Clear", "清除"),
    noMatches = tr("No entries match this search.", "没有匹配的条目。"),
    close = tr("Close", "关闭"),
    book = WorldInfoSettingsLabels(
        title = tr("Book settings", "整本设置"),
        scanDepth = tr("Default messages to scan", "默认扫描消息条数"),
        scanDepthHint = tr(
            "Used by entries without their own scan count. 0 skips chat messages.",
            "条目未指定扫描条数时使用此值。填 0 会跳过聊天消息。",
        ),
        invalidScanDepth = tr(
            "Enter a whole number from 0 to ${WorldInfo.MAX_SCAN_DEPTH}.",
            "请输入 0 到 ${WorldInfo.MAX_SCAN_DEPTH} 之间的整数。",
        ),
        recursive = tr("Let entries trigger other entries", "允许条目互相触发"),
        tokenBudget = tr("Estimated token budget", "Token 预算（估算）"),
        tokenBudgetHint = tr("Limits entries from this book per request. Leave blank or enter 0 for no limit.", "限制每次请求从本书带入的条目。留空或填 0 时不限制。"),
        invalidTokenBudget = tr("Enter a nonnegative whole number.", "请输入大于或等于 0 的整数。"),
    ),
    source = WorldInfoSourceLabels(
        copy = tr("Copy from chat", "从会话复制"),
        search = tr("Search source chats", "搜索来源会话"),
        empty = tr("Add world info to another chat to reuse it here.", "在另一段会话添加世界书后，就可以在这里选用。"),
        noMatches = tr("No matching chats. Try another word or phrase.", "没有匹配的会话，试试其他关键词。"),
        unavailable = tr("Couldn’t load world info from other chats.", "无法读取其他会话的世界书。"),
        archived = tr("Archived", "已归档"),
        back = tr("Back", "返回"),
        replace = tr("Replace book", "替换整本"),
        merge = tr("Merge entries", "合并条目"),
        chooseAction = tr("Copy world info", "复制世界书"),
        mergeDescription = tr("Merging keeps this chat’s existing entries and book settings.", "合并会保留当前世界书的条目和书籍设置。"),
    ),
    entry = WorldInfoEntryLabels(
        add = tr("Add entry", "添加条目"),
        edit = tr("Edit entry", "编辑条目"),
        title = tr("Entry title (optional)", "条目标题（可选）"),
        keywords = tr("Keywords", "关键词"),
        keywordHint = tr("Enter one keyword per line.", "每行输入一个关键词。"),
        delimitedRegexHint = tr(
            "Enter one keyword per line. For a pattern, use /pattern/ or /pattern/i to ignore case.",
            "每行输入一个关键词。正则写成 /表达式/，末尾加 i 可忽略大小写。",
        ),
        rawRegexHint = tr("Enter one regular expression per line.", "每行输入一个正则表达式。"),
        invalidRegex = tr(
            "Check the pattern. It may be invalid, unsupported, or too long.",
            "请检查正则表达式。语法可能有误、暂不支持或超出长度限制。",
        ),
        requiredKeyword = tr("Enter a keyword or turn on Always active.", "请输入关键词，或打开「始终生效」。"),
        invalidKeywords = tr("Use up to 64 keywords, each up to 12,000 characters.", "最多 64 个关键词，每个最多 12,000 个字符。"),
        content = tr("Entry content", "条目正文"),
        lengthWarning = { tr("Use up to $it characters.", "请输入不超过 $it 个字符。") },
        enabled = tr("Enabled", "启用"),
        disabled = tr("Disabled", "已停用"),
        alwaysOn = tr("Always active", "始终生效"),
        save = tr("Save", "保存"),
        cancel = tr("Cancel", "取消"),
        remove = tr("Remove entry", "移除条目"),
        confirmRemove = tr("Remove this entry?", "移除这条条目？"),
        removeMessage = tr("The entry will be removed from this conversation’s world info.", "这会从当前会话的世界书移除此条目。"),
        matching = WorldInfoMatchingLabels(
            show = tr("Matching rules", "匹配规则"),
            hide = tr("Hide matching rules", "收起匹配规则"),
            wholeWords = tr("Match whole words", "仅匹配完整单词"),
            caseSensitive = tr("Match case", "区分大小写"),
            scanDepth = tr("Messages to scan", "扫描消息条数"),
            scanDepthHint = tr("Blank uses the book’s default. 0 skips chat messages.", "留空沿用世界书默认值，0 跳过聊天消息。"),
            invalidScanDepth = tr("Enter a whole number from 0 to ${WorldInfo.MAX_SCAN_DEPTH}.", "请输入 0 到 ${WorldInfo.MAX_SCAN_DEPTH} 之间的整数。"),
            secondaryKeywords = tr("Secondary keywords", "次要关键词"),
            secondaryCondition = tr("After a primary keyword matches", "主关键词命中后"),
            condition = {
                when (it) {
                    LoreSecondaryRule.Any -> tr("Any present", "任一出现")
                    LoreSecondaryRule.NotAll -> tr("At least one absent", "至少一个缺失")
                    LoreSecondaryRule.None -> tr("None present", "全部缺失")
                    LoreSecondaryRule.All -> tr("All present", "全部出现")
                }
            },
        ),
        rules = WorldInfoRuleLabels(
            show = tr("Advanced rules", "更多规则"),
            hide = tr("Hide advanced rules", "收起更多规则"),
            position = tr("Insert entry", "插入位置"),
            placement = {
                when (it) {
                    WorldInfoPlacement.Before -> tr("Before character", "角色设定之前")
                    WorldInfoPlacement.After -> tr("After character", "角色设定之后")
                    WorldInfoPlacement.BeforeExamples -> tr("Before examples", "示例对话之前")
                    WorldInfoPlacement.AfterExamples -> tr("After examples", "示例对话之后")
                    WorldInfoPlacement.BeforeAuthorNote -> tr("Before author’s note", "作者备注之前")
                    WorldInfoPlacement.AfterAuthorNote -> tr("After author’s note", "作者备注之后")
                    WorldInfoPlacement.Outlet -> tr("Named outlet", "命名插槽")
                    WorldInfoPlacement.InChat -> tr("In chat", "聊天记录中")
                    WorldInfoPlacement.Imported -> tr("Keep imported position", "保留导入的位置")
                }
            },
            authorNoteHint = tr("Included when this chat’s author’s note is active.", "当前会话的作者备注生效时带入。"),
            outletName = tr("Outlet name", "插槽名称"),
            outletHint = tr("Use {{outlet::Name}} in the main prompt or reply instructions.", "在主提示词或回复要求中写入 {{outlet::名称}}。"),
            invalidOutlet = tr("Use up to 80 characters. Avoid braces and line breaks.", "请输入不超过 80 个字符的名称，避免使用花括号或换行。"),
            depth = tr("Insertion depth", "插入深度"),
            depthHint = tr("0 goes after the latest message. 1 goes before it.", "0 在最新消息之后，1 在它之前。"),
            invalidDepth = tr("Enter a whole number from 0 to ${WorldInfo.MAX_INSERTION_DEPTH}.", "请输入 0 到 ${WorldInfo.MAX_INSERTION_DEPTH} 之间的整数。"),
            messageRole = tr("Message role", "消息角色"),
            role = ::loreRoleLabel,
            matchSources = tr("Also match in", "额外匹配来源"),
            source = {
                when (it) {
                    LoreSource.Persona -> tr("Player description", "玩家身份描述")
                    LoreSource.Description -> tr("Character description", "角色设定")
                    LoreSource.Personality -> tr("Personality", "角色性格")
                    LoreSource.DepthNote -> tr("Character note", "角色备注")
                    LoreSource.Scenario -> tr("Scenario", "场景")
                    LoreSource.CreatorNotes -> tr("Creator notes", "作者备注")
                }
            },
            actions = tr("Trigger on", "触发操作"),
            anyAction = tr("Any chat action", "任意聊天操作"),
            action = {
                when (it) {
                    ChatGeneration.Normal -> tr("Send", "发送")
                    ChatGeneration.Continue -> tr("Extend this reply", "续写这条回复")
                    ChatGeneration.Regenerate -> tr("Regenerate reply", "重新生成回复")
                }
            },
            requiredAction = tr("Select an action or allow any chat action.", "请选择一项操作，或允许任意聊天操作。"),
            importedActions = tr("Other imported actions are kept for export.", "导入的其他操作会随世界书导出。"),
            triggeredByOtherEntries = tr("Can be triggered by other entries", "可被其他条目触发"),
            triggersOtherEntries = tr("Can trigger other entries", "可触发其他条目"),
            recursionDelayLevel = tr("Recursion delay level", "递归延迟级别"),
            activationDelay = tr("Minimum messages to activate", "触发所需消息数"),
            activationDelayHint = tr(
                "Counts the opening and messages eligible for context. Leave blank or enter 0 for no delay.",
                "开场白和可带入上下文的消息都会计数。留空或填 0 时不设延迟。",
            ),
            stickyMessages = tr("Keep active (messages)", "持续生效消息数"),
            stickyHint = tr("Keeps the entry active for this many messages after it triggers. Blank or 0 turns it off.", "条目触发后在指定数量的消息内持续生效。留空或填 0 时关闭。"),
            ignoreBudget = tr("Exempt from the book’s token budget", "此条目不占用本书的 Token 预算"),
            speaker = WorldInfoSpeakerLabels(
                title = tr("Replying character", "回复角色"),
                mode = { mode ->
                    when (mode) {
                        LoreSpeakerMode.All -> tr("All replies", "适用于所有回复")
                        LoreSpeakerMode.Only -> tr("Only matches", "仅匹配角色")
                        LoreSpeakerMode.Except -> tr("Exclude matches", "排除匹配角色")
                        LoreSpeakerMode.Imported -> tr("Needs review", "待检查")
                    }
                },
                names = tr("Character names", "角色名称"),
                tags = tr("Character card tags", "角色卡标签"),
                includeHint = tr(
                    "Enter one name or tag per line. If you fill both fields, the replying card must match both.",
                    "每行填写一个名称或标签。两项都有填写时，回复角色卡须同时匹配两项。",
                ),
                excludeHint = tr(
                    "Enter one name or tag per line. A match in either field skips the entry.",
                    "每行填写一个名称或标签。任一项匹配时跳过此条目。",
                ),
                invalid = tr(
                    "Enter at least one name or tag. Use up to ${LoreSpeakerFilter.MAX_TERMS} lines per field, ${LoreSpeakerFilter.MAX_TERM_CHARS} characters each.",
                    "请输入至少一个名称或标签。每项最多 ${LoreSpeakerFilter.MAX_TERMS} 行，每行最多 ${LoreSpeakerFilter.MAX_TERM_CHARS} 字符。",
                ),
                importedHint = tr(
                    "Choose a rule for this app to activate the entry. The imported filter uses SillyTavern’s character files or tag IDs.",
                    "请选择适用于罗卡的规则以启用此条目。原筛选使用酒馆的角色文件或标签 ID。",
                ),
            ),
            cooldownMessages = tr("Cooldown (messages)", "冷却消息数"),
            cooldownHint = tr("Blocks the entry for this many messages after it stops being active. Blank or 0 turns it off.", "条目生效结束后，在指定数量的消息内暂停触发。留空或填 0 时关闭。"),
            useActivationChance = tr("Use activation chance", "启用触发概率"),
            activationChance = tr("Activation chance (%)", "触发概率（%）"),
            activationChanceHint = tr("0 skips the entry. 100 includes it whenever it meets the other rules.", "填 0 时跳过条目，填 100 时只要满足其他规则就会带入。"),
            invalidActivationChance = tr("Enter a number from 0 to 100.", "请输入 0 到 100 之间的数字。"),
            inclusionGroups = tr("Inclusion groups", "互斥分组"),
            inclusionHint = tr("Separate group names with commas. Each group includes at most one matching entry.", "用英文逗号分隔组名。每组最多带入一条匹配的条目。"),
            invalidInclusionGroups = tr("Use up to 1,000 characters for the group names.", "组名合计最多 1,000 个字符。"),
            inclusionPriority = tr("Prioritize this entry", "优先选择此条目"),
            scoreKeys = tr("Prefer entries matching more keywords", "优先选择命中更多关键词的条目"),
            groupWeight = tr("Group weight", "分组权重"),
            groupWeightHint = tr("Higher weights have a better chance when no entry is prioritized.", "没有优先条目时，权重越高越容易选中。"),
            insertionOrder = tr("Insertion order", "插入顺序"),
            insertionOrderHint = tr("If several prioritized entries match, the highest order wins.", "多条优先条目同时匹配时，选择顺序值最高的条目。"),
            invalidOrder = tr("Enter a whole number within the supported range.", "请输入范围内的整数。"),
            recursionDelayHint = tr(
                "Leave blank or enter 0 for normal matching. With recursive scanning on, lower levels are checked first.",
                "留空或填 0 时正常匹配。启用递归扫描后，先检查较低级别。",
            ),
            invalidDelay = tr(
                "Enter a whole number from 0 to 2,147,483,647.",
                "请输入 0 到 2,147,483,647 之间的整数。",
            ),
            recursionDelayExcluded = tr(
                "Allow other entries to trigger this entry to use the delay level.",
                "允许其他条目触发此条目后，递归延迟级别才会生效。",
            ),
        ),
    ),
)

private fun transferChat(
    option: ChatOption,
    tavern: DesktopTavern,
    active: DesktopSession,
    options: SillyTavernExportOptions,
    includeDraft: Boolean,
) {
    val title = chatOptionLabel(option, active.summary)
    when (option) {
        ChatOption.ExportBackup -> chooseFile(title, backupFileFilter(), "nicecard-conversation.zip")
            ?.let { tavern.export(it, ChatExportFormat.Backup, includeDraft = includeDraft) }
        ChatOption.ExportSillyTavern -> chooseFile(title, sillyTavernHistoryFilter(), "nicecard-conversation.jsonl")
            ?.let { tavern.export(it, ChatExportFormat.SillyTavern, options) }
        ChatOption.ExportSillyTavernGroup -> chooseFile(title, sillyTavernHistoryFilter(), "nicecard-group-chat.jsonl")
            ?.let { tavern.export(it, ChatExportFormat.SillyTavernGroup, options) }
        ChatOption.ExportMarkdown -> chooseFile(
            title, FileNameExtensionFilter("Markdown", "md", "markdown"),
            ChatExports.markdownFilename(active.summary.title),
        )?.let { tavern.export(it, ChatExportFormat.Markdown) }
        ChatOption.ExportHtml -> chooseFile(
            title, FileNameExtensionFilter("HTML", "html", "htm"),
            ChatExports.htmlFilename(active.summary.title),
        )?.let { tavern.export(it, ChatExportFormat.Html) }
        ChatOption.ImportSillyTavern -> tavern.importConversations(
            choosePaths(title, sillyTavernHistoryFilter(), multiple = true), withCurrentCard = true, reviewBeforeImport = true,
        )
        ChatOption.ExportCard -> {
            val bytes = active.backup.originalCard ?: return
            val extension = CharacterCards.format(bytes).extension
            val filter = FileNameExtensionFilter(tr("Character card", "角色卡"), extension)
            chooseFile(title, filter, "nicecard-character.$extension")?.let { tavern.export(it, ChatExportFormat.OriginalCard) }
        }
        else -> error("Invalid chat transfer option")
    }
}

internal fun imageSavedText() = tr("Image saved.", "图片已保存。")
internal fun imageSaveFailedText() = tr("Couldn’t save the image.", "无法保存图片。")

private fun sillyTavernHistoryFilter() = FileNameExtensionFilter(tr("Chat history (JSONL)", "聊天记录（JSONL）"), "jsonl")

private fun chooseFile(title: String, filter: FileNameExtensionFilter, saveName: String? = null): Path? =
    choosePaths(title, filter, saveName).singleOrNull()

private fun choosePaths(
    title: String,
    filter: FileNameExtensionFilter,
    saveName: String? = null,
    multiple: Boolean = false,
): List<Path> {
    val focused = KeyboardFocusManager.getCurrentKeyboardFocusManager().activeWindow
    val owner = generateSequence(focused) { it.owner }.firstOrNull { it.isShowing && it.type != Window.Type.POPUP }
        ?: Frame.getFrames().firstOrNull { it.isShowing }
    val picker = object : JFileChooser() {
        override fun approveSelection() {
            if (dialogType == SAVE_DIALOG && selectedFile?.exists() == true) {
                val answer = JOptionPane.showConfirmDialog(
                    this, tr("Replace the existing file?", "替换已有的文件？"),
                    dialogTitle, JOptionPane.YES_NO_OPTION,
                )
                if (answer != JOptionPane.YES_OPTION) return
            }
            super.approveSelection()
        }
    }
    picker.dialogTitle = title
    picker.fileFilter = filter
    picker.isMultiSelectionEnabled = multiple
    val result = if (saveName == null) picker.showOpenDialog(owner) else {
        picker.selectedFile = File(picker.currentDirectory, saveName)
        picker.showSaveDialog(owner)
    }
    if (result != JFileChooser.APPROVE_OPTION) return emptyList()
    val selected = if (multiple) picker.selectedFiles.map(File::toPath) else emptyList()
    return selected.ifEmpty { listOfNotNull(picker.selectedFile?.toPath()) }
}
