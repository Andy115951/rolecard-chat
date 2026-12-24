package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.MutableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import app.nicecard.tavern.SillyTavernExportOptions
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

internal enum class ChatOption {
    BookmarkedMessages, Chapters, DeleteMessages, MessageContext, StoryBranches, SelectReplyCharacter, ManageSpeakers, ContinueCharacter, NewCharacterChat, CardDetails, EditCharacter, Rename, TogglePin, SaveCharacter, MyRole, ReplyInstructions, PromptOverrides, AuthorNote, Memory, WorldInfo, Generation, TokenUsage, StartFresh, SaveOpeningTemplate, RequestPreview,
    ExportBackup, ExportChatbox, ExportMarkdown, ExportHtml, ExportSillyTavern, ExportSillyTavernGroup, ExportCard, ImportSillyTavern, ToggleArchive, Delete,
}

@Composable
internal fun ConversationActionsMenu(
    description: String,
    enabled: Boolean,
    label: @Composable (ChatOption) -> String,
    onRename: () -> Unit,
    groupLabel: String,
    onMoveToGroup: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleArchive: () -> Unit,
    matchingMessages: ConversationMenuAction? = null,
    actionModifier: Modifier = Modifier,
) {
    ConversationOverflowMenu(
        description,
        enabled,
        buildList {
            matchingMessages?.let(::add)
            add(ConversationMenuAction(label(ChatOption.Rename), onRename))
            add(ConversationMenuAction(groupLabel, onMoveToGroup))
            add(ConversationMenuAction(label(ChatOption.TogglePin), onTogglePin))
            add(ConversationMenuAction(label(ChatOption.ToggleArchive), onToggleArchive))
        },
        actionModifier = actionModifier,
    )
}

internal data class ConversationMenuAction(val title: String, val select: () -> Unit)

@Composable
internal fun ChatImportShortcut(
    label: String,
    supportedSources: String,
    enabled: Boolean,
    open: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TextButton(
        onClick = open,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Text(label)
            Text(supportedSources, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NewChatActions(
    startLabel: String,
    optionsLabel: String,
    enabled: Boolean,
    start: () -> Unit,
    actions: List<ConversationMenuAction>,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    var expanded by remember { mutableStateOf(false) }
    Row(modifier, Arrangement.spacedBy(2.dp), Alignment.CenterVertically) {
        if (compact) {
            IconButton(
                onClick = start,
                enabled = enabled,
                modifier = Modifier.size(36.dp).semantics { contentDescription = startLabel },
            ) { TavernIcon(TavernSymbol.Plus) }
        } else Button(
            onClick = start,
            enabled = enabled,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp, topEnd = 6.dp, bottomEnd = 6.dp),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
        ) { Text(startLabel) }
        Box {
            IconButton(
                onClick = { expanded = true },
                enabled = enabled,
                modifier = Modifier.size(if (compact) 36.dp else 48.dp).semantics { contentDescription = optionsLabel },
            ) { TavernIcon(TavernSymbol.ChevronDown) }
            ConversationActionsDropdown(expanded, enabled, actions) { expanded = false }
        }
    }
}

@Composable
internal fun ConversationOverflowMenu(
    description: String,
    enabled: Boolean,
    actions: List<ConversationMenuAction>,
    showLabel: Boolean = false,
    actionModifier: Modifier = Modifier,
    about: AboutAction? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        if (showLabel) {
            TextButton(
                onClick = { expanded = true },
                enabled = enabled,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(description) }
        } else {
            IconButton(
                onClick = { expanded = true },
                enabled = enabled,
                modifier = actionModifier.semantics { contentDescription = description },
            ) {
                TavernIcon(TavernSymbol.More)
            }
        }
        ConversationActionsDropdown(expanded, enabled, actions, about) { expanded = false }
    }
}

@Composable
private fun ConversationActionsDropdown(
    expanded: Boolean,
    enabled: Boolean,
    actions: List<ConversationMenuAction>,
    about: AboutAction? = null,
    dismiss: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = dismiss) {
        actions.forEach { action ->
            DropdownMenuItem(
                text = { Text(action.title) },
                enabled = enabled,
                modifier = Modifier.heightIn(min = 48.dp),
                onClick = {
                    dismiss()
                    action.select()
                },
            )
        }
        if (about != null) {
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            DropdownMenuItem(
                text = {
                    Column(Modifier.padding(vertical = 4.dp)) {
                        Text(about.title)
                        Text(
                            about.version.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                trailingIcon = { TavernIcon(TavernSymbol.ChevronNext, 17.dp) },
                enabled = enabled,
                onClick = { dismiss(); about.open() },
            )
        }
    }
}

private enum class ChatOptionGroup { Conversation, Characters, Advanced, Files }

@Composable
internal fun ExportCheckbox(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onChange),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(label)
    }
}

internal typealias ChatSettingsSheet = @Composable (
    title: String,
    back: (() -> Unit)?,
    dismiss: () -> Unit,
    content: @Composable (dismissThen: (() -> Unit) -> Unit) -> Unit,
) -> Unit

private val chatSettingsShortcuts = listOf(ChatOption.WorldInfo, ChatOption.Memory, ChatOption.MyRole, ChatOption.Generation)

internal data class ChatSettingsSummary(
    val worldBooks: String,
    val memory: String,
    val role: String,
    val generation: String,
    val favorites: String,
    val speaker: String?,
)

@Composable
private fun ChatSettingsShortcuts(
    summary: ChatSettingsSummary,
    label: @Composable (ChatOption) -> String,
    select: (ChatOption) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 280.dp && LocalDensity.current.fontScale <= 1.3f) 2 else 1
        val inset = if (maxWidth < 316.dp) 8.dp else 12.dp
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (options in chatSettingsShortcuts.chunked(columns)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (option in options) {
                        val (symbol, status) = when (option) {
                            ChatOption.WorldInfo -> TavernSymbol.Book to summary.worldBooks
                            ChatOption.Memory -> TavernSymbol.Bookmark to summary.memory
                            ChatOption.MyRole -> TavernSymbol.Person to summary.role
                            ChatOption.Generation -> TavernSymbol.Sliders to summary.generation
                            else -> error("Unknown chat shortcut")
                        }
                        Surface(
                            onClick = { select(option) },
                            modifier = Modifier.weight(1f).heightIn(min = 72.dp),
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ) {
                            Row(
                                Modifier.padding(horizontal = inset, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.primary) { TavernIcon(symbol, 20.dp) }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(label(option), style = MaterialTheme.typography.titleSmall, fontSize = 15.sp)
                                    Text(
                                        status, style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadingShortcuts(actions: List<ConversationMenuAction>) {
    if (actions.isEmpty()) return
    BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        val stacked = LocalDensity.current.fontScale > 1.3f || maxWidth < 270.dp
        @Composable
        fun Shortcut(action: ConversationMenuAction, modifier: Modifier) {
            TextButton(
                onClick = action.select,
                modifier = modifier.heightIn(min = 48.dp),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
            ) { Text(action.title, fontSize = 13.sp) }
        }
        if (stacked) Column {
            actions.forEach { Shortcut(it, Modifier.fillMaxWidth()) }
        } else Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            actions.forEachIndexed { index, action ->
                if (index != 0) VerticalDivider(Modifier.height(16.dp))
                Shortcut(action, Modifier.weight(1f))
            }
        }
    }
}

@Composable
internal fun ChatHeaderActions(
    title: String,
    findLabel: String,
    conversationTitle: String,
    charactersTitle: String,
    advancedTitle: String,
    filesTitle: String,
    close: String,
    enabled: Boolean,
    canFindMessages: Boolean,
    hasCharacter: Boolean,
    hasMessages: Boolean,
    hasBranches: Boolean,
    branchReturn: ConversationMenuAction?,
    hasNamedSpeakers: Boolean,
    hasSpeakerShortcut: Boolean,
    hasMemory: Boolean,
    hasAuthorNote: Boolean,
    hasPromptOverrides: Boolean,
    includeMemoryLabel: String,
    includeAuthorNoteLabel: String,
    includePromptOverridesLabel: String,
    includeDraftLabel: String?,
    exportLabel: String,
    cancelLabel: String,
    canPreviewRequest: Boolean,
    archived: Boolean,
    find: () -> Unit,
    label: @Composable (ChatOption) -> String,
    onSelect: (ChatOption, SillyTavernExportOptions, Boolean) -> Unit,
    settingsSheet: ChatSettingsSheet? = null,
    summary: ChatSettingsSummary? = null,
    expandedState: MutableState<Boolean> = rememberSaveable { mutableStateOf(false) },
) {
    var expanded by expandedState
    var group by rememberSaveable { mutableStateOf<ChatOptionGroup?>(null) }
    var pendingExport by rememberSaveable { mutableStateOf<ChatOption?>(null) }
    val focus = LocalFocusManager.current
    val reading = LocalReadingSettings.current

    fun groupTitle(group: ChatOptionGroup) = when (group) {
        ChatOptionGroup.Conversation -> conversationTitle
        ChatOptionGroup.Characters -> charactersTitle
        ChatOptionGroup.Advanced -> advancedTitle
        ChatOptionGroup.Files -> filesTitle
    }

    fun dismissSettings() {
        expanded = false
        group = null
    }

    fun openGroup(next: ChatOptionGroup) {
        if (settingsSheet == null) expanded = false
        focus.clearFocus()
        group = next
    }

    fun selectOption(option: ChatOption) {
        dismissSettings()
        val offersTavernOptions = (hasMemory || hasAuthorNote || hasPromptOverrides) &&
            (option == ChatOption.ExportSillyTavern || option == ChatOption.ExportSillyTavernGroup)
        val offersDraft = option == ChatOption.ExportBackup && includeDraftLabel != null
        if (offersDraft || offersTavernOptions) {
            focus.clearFocus()
            pendingExport = option
        } else {
            onSelect(option, SillyTavernExportOptions(), false)
        }
    }

    @Composable
    fun OptionItem(option: ChatOption, available: Boolean = true, choose: (ChatOption) -> Unit) {
        val characterIcon = if (settingsSheet == null) null else when (option) {
            ChatOption.SelectReplyCharacter -> TavernSymbol.Person
            ChatOption.ManageSpeakers -> TavernSymbol.Layers
            ChatOption.ContinueCharacter -> TavernSymbol.Message
            ChatOption.CardDetails -> TavernSymbol.Book
            ChatOption.EditCharacter -> TavernSymbol.Sliders
            ChatOption.SaveCharacter -> TavernSymbol.Bookmark
            else -> null
        }
        DropdownMenuItem(
            leadingIcon = if (characterIcon != null) ({
                CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.primary) {
                    TavernIcon(characterIcon, 19.dp)
                }
            }) else null,
            text = {
                Text(label(option), color = if (option == ChatOption.Delete) MaterialTheme.colorScheme.error else Color.Unspecified)
            },
            trailingIcon = if (characterIcon != null) ({
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (option == ChatOption.SelectReplyCharacter && summary?.speaker != null) Text(
                        summary.speaker, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 70.dp),
                    )
                    TavernIcon(TavernSymbol.ChevronNext, 16.dp)
                }
            }) else null,
            contentPadding = if (settingsSheet != null) PaddingValues(horizontal = 4.dp) else PaddingValues(horizontal = 12.dp),
            enabled = enabled && available,
            modifier = Modifier.heightIn(min = 48.dp),
            onClick = { choose(option) },
        )
    }

    @Composable
    fun MainItems(inSheet: Boolean, dismissThen: (() -> Unit) -> Unit) {
        val choose: (ChatOption) -> Unit = { option -> dismissThen { selectOption(option) } }
        if (enabled) {
            if (inSheet && summary != null) ChatSettingsShortcuts(summary, label, choose) else {
                for (option in chatSettingsShortcuts) OptionItem(option, choose = choose)
            }
            if (!inSheet) HorizontalDivider()
        }
        branchReturn?.let { action ->
            DropdownMenuItem(
                text = { Text(action.title) },
                modifier = Modifier.heightIn(min = 48.dp),
                onClick = {
                    dismissThen {
                        dismissSettings()
                        action.select()
                    }
                },
            )
        }
        val read = {
            dismissThen {
                dismissSettings()
                focus.clearFocus()
                reading?.open()
            }
        }
        if (inSheet) {
            // Reading and navigation stay together, away from the configuration groups.
            val shortcuts = mutableListOf<ConversationMenuAction>()
            if (reading != null) shortcuts += ConversationMenuAction(reading.title, read)
            if (enabled && hasMessages) {
                shortcuts += ConversationMenuAction(summary?.favorites ?: label(ChatOption.BookmarkedMessages)) {
                    choose(ChatOption.BookmarkedMessages)
                }
                shortcuts += ConversationMenuAction(label(ChatOption.Chapters)) { choose(ChatOption.Chapters) }
            }
            ReadingShortcuts(shortcuts)
            if (enabled) HorizontalDivider(Modifier.padding(bottom = 6.dp))
        } else {
            if (reading != null) DropdownMenuItem(
                text = { Text(reading.title) }, modifier = Modifier.heightIn(min = 48.dp), onClick = read,
            )
            if (enabled && hasMessages) {
                OptionItem(ChatOption.BookmarkedMessages, choose = choose)
                OptionItem(ChatOption.Chapters, choose = choose)
            }
        }
        if (enabled) {
            for (section in ChatOptionGroup.entries) {
                DropdownMenuItem(
                    text = { Text(groupTitle(section), fontWeight = if (inSheet) FontWeight.Medium else null) },
                    trailingIcon = if (inSheet) ({ TavernIcon(TavernSymbol.ChevronNext, 17.dp) }) else null,
                    contentPadding = if (inSheet) PaddingValues(horizontal = 4.dp) else PaddingValues(horizontal = 12.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                    onClick = { openGroup(section) },
                )
            }
        }
    }

    @Composable
    fun GroupItems(activeGroup: ChatOptionGroup, choose: (ChatOption) -> Unit) {
        @Composable
        fun Item(option: ChatOption, available: Boolean = true) = OptionItem(option, available, choose)

        when (activeGroup) {
            ChatOptionGroup.Conversation -> {
                Item(ChatOption.Rename)
                Item(ChatOption.TogglePin)
                if (hasBranches) Item(ChatOption.StoryBranches)
                Item(ChatOption.StartFresh)
                if (hasCharacter) Item(ChatOption.NewCharacterChat)
                Item(ChatOption.SaveOpeningTemplate)
                if (hasMessages) Item(ChatOption.DeleteMessages)
                Item(ChatOption.ToggleArchive)
                if (archived) Item(ChatOption.Delete)
            }
            ChatOptionGroup.Characters -> {
                if (settingsSheet != null || !hasSpeakerShortcut) Item(ChatOption.SelectReplyCharacter)
                Item(ChatOption.ManageSpeakers)
                if (hasMessages) Item(ChatOption.ContinueCharacter)
                if (hasCharacter) {
                    Item(ChatOption.CardDetails)
                    Item(ChatOption.EditCharacter)
                    Item(ChatOption.SaveCharacter)
                }
            }
            ChatOptionGroup.Advanced -> {
                Item(ChatOption.RequestPreview, available = canPreviewRequest)
                Item(ChatOption.TokenUsage)
                Item(ChatOption.MessageContext, available = hasMessages)
                Item(ChatOption.ReplyInstructions)
                Item(ChatOption.PromptOverrides)
                Item(ChatOption.AuthorNote)
            }
            ChatOptionGroup.Files -> {
                Item(ChatOption.ExportBackup)
                Item(ChatOption.ExportChatbox, available = hasMessages)
                Item(ChatOption.ExportMarkdown, available = hasMessages)
                Item(ChatOption.ExportHtml, available = hasMessages)
                Item(ChatOption.ExportSillyTavern, available = hasMessages)
                if (hasNamedSpeakers) Item(ChatOption.ExportSillyTavernGroup)
                if (hasCharacter) {
                    Item(ChatOption.ExportCard)
                    Item(ChatOption.ImportSillyTavern)
                }
            }
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        if (hasMessages) {
            TavernIconButton(TavernSymbol.Search, findLabel, find, canFindMessages)
        }
        Box {
            TavernIconButton(
                symbol = TavernSymbol.Settings,
                label = title,
                enabled = enabled || reading != null || branchReturn != null,
                onClick = {
                    if (settingsSheet != null) focus.clearFocus()
                    expanded = true
                },
            )
            if (settingsSheet == null) {
                DropdownMenu(expanded = expanded, onDismissRequest = ::dismissSettings) {
                    MainItems(inSheet = false, dismissThen = { it() })
                }
            }
        }
    }

    val activeGroup = group
    if (settingsSheet != null && expanded) {
        settingsSheet(
            activeGroup?.let(::groupTitle) ?: title,
            if (activeGroup == null) null else ({ group = null }),
            ::dismissSettings,
        ) { dismissThen ->
            if (activeGroup == null) MainItems(inSheet = true, dismissThen = dismissThen)
            else GroupItems(activeGroup) { option -> dismissThen { selectOption(option) } }
        }
    }

    pendingExport?.let { option ->
        var includeMemory by rememberSaveable { mutableStateOf(false) }
        var includeNote by rememberSaveable { mutableStateOf(false) }
        var includeOverrides by rememberSaveable { mutableStateOf(false) }
        var includeDraft by rememberSaveable { mutableStateOf(false) }
        val backup = option == ChatOption.ExportBackup
        AlertDialog(
            onDismissRequest = { pendingExport = null },
            title = { Text(label(option)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (backup) {
                        includeDraftLabel?.let { ExportCheckbox(it, includeDraft) { includeDraft = it } }
                    } else {
                        if (hasMemory) ExportCheckbox(includeMemoryLabel, includeMemory) { includeMemory = it }
                        if (hasAuthorNote) ExportCheckbox(includeAuthorNoteLabel, includeNote) { includeNote = it }
                        if (hasPromptOverrides) {
                            ExportCheckbox(includePromptOverridesLabel, includeOverrides) { includeOverrides = it }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingExport = null
                    onSelect(
                        option,
                        SillyTavernExportOptions(
                            includeMemory = includeMemory && hasMemory,
                            includeAuthorNote = includeNote && hasAuthorNote,
                            includePromptOverrides = includeOverrides && hasPromptOverrides,
                        ),
                        backup && includeDraft && includeDraftLabel != null,
                    )
                }, modifier = Modifier.heightIn(min = 48.dp)) { Text(exportLabel) }
            },
            dismissButton = {
                TextButton(onClick = { pendingExport = null }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(cancelLabel)
                }
            },
        )
    }

    if (settingsSheet != null || activeGroup == null) return
    AlertDialog(
        onDismissRequest = ::dismissSettings,
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.9f).dialogEntrance(),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(groupTitle(activeGroup)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                GroupItems(activeGroup, ::selectOption)
            }
        },
        confirmButton = {
            TextButton(onClick = ::dismissSettings, modifier = Modifier.heightIn(min = 48.dp)) { Text(close) }
        },
    )
}
