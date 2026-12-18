package app.nicecard.tavern.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import app.nicecard.tavern.SillyTavernExportOptions
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

internal enum class ChatOption {
    BookmarkedMessages, Chapters, DeleteMessages, MessageContext, StoryBranches, SelectReplyCharacter, ManageSpeakers, ContinueCharacter, NewCharacterChat, CardDetails, EditCharacter, Rename, TogglePin, SaveCharacter, MyRole, ReplyInstructions, PromptOverrides, AuthorNote, Memory, WorldInfo, Generation, TokenUsage, StartFresh, SaveOpeningTemplate, RequestPreview,
    ExportBackup, ExportMarkdown, ExportHtml, ExportSillyTavern, ExportSillyTavernGroup, ExportCard, ImportSillyTavern, ToggleArchive, Delete,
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
    )
}

internal data class ConversationMenuAction(val title: String, val select: () -> Unit)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NewChatActions(
    startLabel: String,
    optionsLabel: String,
    enabled: Boolean,
    start: () -> Unit,
    actions: List<ConversationMenuAction>,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Row(modifier, Arrangement.spacedBy(2.dp), Alignment.CenterVertically) {
        Button(
            onClick = start,
            enabled = enabled,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp, topEnd = 6.dp, bottomEnd = 6.dp),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
        ) { Text(startLabel) }
        Box {
            FilledTonalIconButton(
                onClick = { expanded = true },
                enabled = enabled,
                modifier = Modifier.size(48.dp).semantics { contentDescription = optionsLabel },
                shape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 24.dp, bottomEnd = 24.dp),
            ) { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) }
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
                modifier = Modifier.semantics { contentDescription = description },
            ) {
                Text("⋯", Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.headlineSmall)
            }
        }
        ConversationActionsDropdown(expanded, enabled, actions) { expanded = false }
    }
}

@Composable
private fun ConversationActionsDropdown(
    expanded: Boolean,
    enabled: Boolean,
    actions: List<ConversationMenuAction>,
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
) {
    var expanded by remember { mutableStateOf(false) }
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

    fun openGroup(next: ChatOptionGroup) {
        expanded = false
        focus.clearFocus()
        group = next
    }

    @Composable
    fun OptionItem(option: ChatOption, available: Boolean = true) {
        DropdownMenuItem(
            text = {
                Text(label(option), color = if (option == ChatOption.Delete) MaterialTheme.colorScheme.error else Color.Unspecified)
            },
            enabled = enabled && available,
            modifier = Modifier.heightIn(min = 48.dp),
            onClick = {
                expanded = false
                group = null
                val offersTavernOptions = (hasMemory || hasAuthorNote || hasPromptOverrides) &&
                    (option == ChatOption.ExportSillyTavern || option == ChatOption.ExportSillyTavernGroup)
                val offersDraft = option == ChatOption.ExportBackup && includeDraftLabel != null
                if (offersDraft || offersTavernOptions) {
                    focus.clearFocus()
                    pendingExport = option
                } else {
                    onSelect(option, SillyTavernExportOptions(), false)
                }
            },
        )
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        if (hasMessages) {
            IconButton(
                onClick = find,
                enabled = canFindMessages,
                modifier = Modifier.size(48.dp).semantics { contentDescription = findLabel },
            ) {
                val color = LocalContentColor.current
                Canvas(Modifier.size(24.dp)) {
                    val unit = size.width / 24f
                    val stroke = 2 * unit
                    drawCircle(color, radius = 6 * unit, center = Offset(10 * unit, 10 * unit), style = Stroke(stroke))
                    drawLine(
                        color, start = Offset(14.5f * unit, 14.5f * unit), end = Offset(20 * unit, 20 * unit),
                        strokeWidth = stroke, cap = StrokeCap.Round,
                    )
                }
            }
        }
        Box {
            IconButton(
                onClick = { expanded = true },
                enabled = enabled || reading != null || branchReturn != null,
                modifier = Modifier.size(48.dp).semantics { contentDescription = title },
            ) {
                Text("⋯", Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.headlineSmall)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                branchReturn?.let { action ->
                    DropdownMenuItem(
                        text = { Text(action.title) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        onClick = {
                            expanded = false
                            action.select()
                        },
                    )
                }
                if (reading != null) DropdownMenuItem(
                    text = { Text(reading.title) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    onClick = {
                        expanded = false
                        focus.clearFocus()
                        reading.open()
                    },
                )
                if (enabled) {
                    if (hasMessages) {
                        OptionItem(ChatOption.BookmarkedMessages)
                        OptionItem(ChatOption.Chapters)
                    }
                    for (section in ChatOptionGroup.entries) {
                        DropdownMenuItem(
                            text = { Text(groupTitle(section)) },
                            modifier = Modifier.heightIn(min = 48.dp),
                            onClick = { openGroup(section) },
                        )
                    }
                }
            }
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

    val activeGroup = group ?: return
    AlertDialog(
        onDismissRequest = { group = null },
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.9f).dialogEntrance(),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(groupTitle(activeGroup)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                when (activeGroup) {
                    ChatOptionGroup.Conversation -> {
                        OptionItem(ChatOption.Rename)
                        OptionItem(ChatOption.TogglePin)
                        if (hasBranches) OptionItem(ChatOption.StoryBranches)
                        OptionItem(ChatOption.StartFresh)
                        if (hasCharacter) OptionItem(ChatOption.NewCharacterChat)
                        OptionItem(ChatOption.SaveOpeningTemplate)
                        if (hasMessages) OptionItem(ChatOption.DeleteMessages)
                        OptionItem(ChatOption.ToggleArchive)
                        if (archived) OptionItem(ChatOption.Delete)
                    }
                    ChatOptionGroup.Characters -> {
                        OptionItem(ChatOption.MyRole)
                        OptionItem(ChatOption.WorldInfo)
                        OptionItem(ChatOption.Memory)
                        if (!hasSpeakerShortcut) OptionItem(ChatOption.SelectReplyCharacter)
                        OptionItem(ChatOption.ManageSpeakers)
                        if (hasMessages) OptionItem(ChatOption.ContinueCharacter)
                        if (hasCharacter) {
                            OptionItem(ChatOption.CardDetails)
                            OptionItem(ChatOption.EditCharacter)
                            OptionItem(ChatOption.SaveCharacter)
                        }
                    }
                    ChatOptionGroup.Advanced -> {
                        OptionItem(ChatOption.Generation)
                        OptionItem(ChatOption.RequestPreview, available = canPreviewRequest)
                        OptionItem(ChatOption.TokenUsage)
                        OptionItem(ChatOption.MessageContext, available = hasMessages)
                        OptionItem(ChatOption.ReplyInstructions)
                        OptionItem(ChatOption.PromptOverrides)
                        OptionItem(ChatOption.AuthorNote)
                    }
                    ChatOptionGroup.Files -> {
                        OptionItem(ChatOption.ExportBackup)
                        OptionItem(ChatOption.ExportMarkdown, available = hasMessages)
                        OptionItem(ChatOption.ExportHtml, available = hasMessages)
                        OptionItem(ChatOption.ExportSillyTavern, available = hasMessages)
                        if (hasNamedSpeakers) OptionItem(ChatOption.ExportSillyTavernGroup)
                        if (hasCharacter) {
                            OptionItem(ChatOption.ExportCard)
                            OptionItem(ChatOption.ImportSillyTavern)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { group = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text(close) }
        },
    )
}
