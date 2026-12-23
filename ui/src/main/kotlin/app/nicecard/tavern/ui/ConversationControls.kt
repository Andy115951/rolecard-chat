package app.nicecard.tavern.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.Alignment
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Badge
import androidx.compose.material3.Surface
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.MessageBranchNotice
import app.nicecard.tavern.ChatArchiveMove
import app.nicecard.tavern.ConversationSearchScope
import app.nicecard.tavern.MAX_CONVERSATION_TITLE_LENGTH
import app.nicecard.tavern.cleanConversationTitle
import kotlinx.coroutines.CancellationException

internal fun <Chat, Id : Any> chatToResume(
    chats: List<Chat>, lastOpened: Id?, id: (Chat) -> Id, archived: (Chat) -> Boolean, updatedAt: (Chat) -> Long,
): Chat? {
    val available = chats.asSequence().filterNot(archived)
    return lastOpened?.let { key -> available.firstOrNull { id(it) == key } } ?: available.maxByOrNull(updatedAt)
}

@Composable
internal fun ResumeChatShortcut(
    label: String, title: String, enabled: Boolean, open: () -> Unit, modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = open,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = MaterialTheme.shapes.small,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Text(title, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun ConversationSearchBar(
    query: String,
    changeQuery: (String) -> Unit,
    searchLabel: String,
    clearLabel: String,
    filterLabel: String,
    selectedCount: Int,
    showSearch: Boolean = true,
    compact: Boolean = false,
    filters: @Composable () -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.bodyMedium
    val reader = LocalMobileSheet.current != null
    val focus = LocalFocusManager.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val fieldHeight = if (compact) 38.dp else 48.dp
        Surface(
            shape = when {
                reader -> MaterialTheme.shapes.medium
                compact -> MaterialTheme.shapes.small
                else -> MaterialTheme.shapes.extraLarge
            },
            color = if (compact) colors.surface else colors.surfaceContainerLow,
            border = when {
                reader -> BorderStroke(1.dp, colors.outline)
                compact -> BorderStroke(1.dp, colors.outlineVariant)
                else -> null
            },
        ) {
            Row(Modifier.fillMaxWidth().padding(start = 10.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (showSearch) {
                    TavernIcon(TavernSymbol.Search, if (reader) 18.dp else 22.dp)
                    BasicTextField(
                        value = query,
                        onValueChange = changeQuery,
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp).semantics { contentDescription = searchLabel },
                        textStyle = style.copy(color = colors.onSurface),
                        singleLine = true,
                        keyboardOptions = if (reader) KeyboardOptions(imeAction = ImeAction.Search) else KeyboardOptions.Default,
                        keyboardActions = if (reader) KeyboardActions(onSearch = { focus.clearFocus() }) else KeyboardActions.Default,
                        cursorBrush = SolidColor(colors.primary),
                        decorationBox = { innerField ->
                            Box(Modifier.heightIn(min = fieldHeight), contentAlignment = Alignment.CenterStart) {
                                if (query.isEmpty()) Text(
                                    searchLabel, style = style, color = colors.onSurfaceVariant,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                                innerField()
                            }
                        },
                    )
                    if (query.isNotEmpty()) IconButton(
                        onClick = { changeQuery("") },
                        modifier = Modifier.size(fieldHeight).semantics { contentDescription = clearLabel },
                    ) { TavernIcon(TavernSymbol.Close) }
                } else {
                    Text(filterLabel, Modifier.weight(1f), style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconToggleButton(
                    checked = expanded,
                    onCheckedChange = { expanded = it },
                    modifier = Modifier.size(fieldHeight).semantics { contentDescription = filterLabel },
                ) {
                    BadgedBox(badge = { if (selectedCount > 0) Badge { Text(selectedCount.toString()) } }) {
                        TavernIcon(if (reader) TavernSymbol.Sliders else TavernSymbol.Filter)
                    }
                }
            }
        }
        if (expanded) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { filters() }
    }
}

@Composable
fun ConversationSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    label: String,
    clearLabel: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onSearch: (() -> Unit)? = null,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        enabled = enabled,
        label = { Text(label) },
        singleLine = true,
        modifier = modifier.fillMaxWidth(),
        keyboardOptions = if (onSearch == null) KeyboardOptions.Default else KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = if (onSearch == null) KeyboardActions.Default else KeyboardActions(onSearch = { onSearch() }),
        trailingIcon = if (query.isEmpty()) null else {
            { TextButton(onClick = { onQueryChange("") }, enabled = enabled) { Text(clearLabel) } }
        },
    )
}

@Composable
internal fun <Key : Any> rememberChatsWithReadingPositions(
    ids: Set<Key>,
    activeId: Key?,
    activeHasPosition: Boolean,
    load: suspend (Set<Key>) -> Set<Key>,
): Set<Key> {
    val saved by produceState(emptySet<Key>(), ids, activeId) {
        value = load(ids)
    }
    return remember(saved, activeId, activeHasPosition) {
        when {
            activeId == null -> saved
            activeHasPosition && activeId !in saved -> saved + activeId
            !activeHasPosition && activeId in saved -> saved - activeId
            else -> saved
        }
    }
}

@Composable
internal fun <Id : Any, MessageKey : Any> MessageBranchSnackbar(
    notice: MessageBranchNotice<Id, MessageKey>?,
    activeId: Id,
    sourceId: Id?,
    message: String,
    sourceAction: String,
    openSource: (MessageKey) -> Unit,
    dismiss: (Id) -> Unit,
) {
    notice ?: return
    val branchId = notice.branchId
    val actionLabel = sourceAction.takeIf { sourceId == notice.sourceId }
    val snackbar = remember { SnackbarHostState() }
    val latestOpenSource by rememberUpdatedState(openSource)
    DisposableEffect(branchId) {
        onDispose { dismiss(branchId) }
    }
    LaunchedEffect(branchId, activeId) {
        if (branchId == activeId) {
            val result = snackbar.showSnackbar(
                message = message,
                actionLabel = actionLabel,
                withDismissAction = actionLabel != null,
                duration = if (actionLabel == null) SnackbarDuration.Short else SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) latestOpenSource(notice.sourceMessageKey)
        }
        dismiss(branchId)
    }
    SnackbarHost(snackbar, Modifier.fillMaxWidth())
}

@Composable
internal fun ReadingPositionPreview(
    updatedAt: Long,
    activeMessageKey: Long?,
    pictureLabel: String,
    load: suspend () -> String?,
) {
    key(updatedAt, activeMessageKey) {
        val excerpt by produceState<String?>(null) {
            value = try {
                load()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
        }
        excerpt?.let { text ->
            Text(
                text.ifEmpty { pictureLabel },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun ConversationSearchScopePicker(
    scope: ConversationSearchScope,
    hasQuery: Boolean,
    label: String,
    name: @Composable (ConversationSearchScope) -> String,
    enabled: Boolean,
    choose: (ConversationSearchScope) -> Unit,
) {
    val focus = LocalFocusManager.current
    var open by remember { mutableStateOf(false) }
    val toggleBookmarks = !hasQuery && (scope == ConversationSearchScope.All || scope.bookmarkedOnly)
    val chipLabel = when {
        toggleBookmarks -> name(ConversationSearchScope.Bookmarks)
        scope == ConversationSearchScope.All -> label
        else -> name(scope)
    }
    Box {
        FilterChip(
            selected = scope != ConversationSearchScope.All,
            enabled = enabled,
            onClick = {
                focus.clearFocus()
                if (toggleBookmarks) choose(if (scope.bookmarkedOnly) ConversationSearchScope.All else ConversationSearchScope.Bookmarks)
                else open = true
            },
            label = { Text(chipLabel) },
            modifier = Modifier.heightIn(min = 48.dp).semantics {
                contentDescription = if (toggleBookmarks) chipLabel else label
            },
        )
        DropdownMenu(expanded = open && enabled, onDismissRequest = { open = false }) {
            for (option in ConversationSearchScope.entries) {
                DropdownMenuItem(
                    text = { Text(name(option)) },
                    leadingIcon = { RadioButton(selected = option == scope, onClick = null) },
                    onClick = {
                        open = false
                        choose(option)
                    },
                    modifier = Modifier.heightIn(min = 48.dp).semantics { selected = option == scope },
                )
            }
        }
    }
}

@Composable
internal fun <Id : Any> ArchiveMoveSnackbar(
    move: ChatArchiveMove<Id>,
    snackbar: SnackbarHostState,
    message: String,
    undoLabel: String,
    enabled: Boolean,
    undo: (ChatArchiveMove<Id>) -> Unit,
    dismiss: (ChatArchiveMove<Id>) -> Unit,
) {
    LaunchedEffect(move, message, undoLabel, enabled) {
        if (!enabled) return@LaunchedEffect
        val result = snackbar.showSnackbar(
            message = message,
            actionLabel = undoLabel,
            withDismissAction = true,
            duration = SnackbarDuration.Long,
        )
        if (result == SnackbarResult.ActionPerformed) undo(move) else dismiss(move)
    }
}

@Composable
fun EditChatLabelDialog(
    initialValue: String,
    heading: String,
    fieldLabel: String,
    saveLabel: String,
    dismissLabel: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    allowEmpty: Boolean = false,
    hint: String? = null,
    clearLabel: String? = null,
    saving: Boolean = false,
    error: String? = null,
    additionalContent: (@Composable () -> Unit)? = null,
) {
    var input by rememberSaveable(initialValue) { mutableStateOf(cleanConversationTitle(initialValue)) }
    val label = cleanConversationTitle(input)
    val canSave = !saving && (allowEmpty || label.isNotEmpty()) && label != initialValue
    val supporting = error ?: hint
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(heading) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { if (it.length <= MAX_CONVERSATION_TITLE_LENGTH) input = it },
                    label = { Text(fieldLabel) },
                    supportingText = if (supporting == null) null else { { Text(supporting) } },
                    isError = error != null,
                    enabled = !saving,
                    trailingIcon = if (clearLabel != null && input.isNotEmpty()) {
                        { TextButton(onClick = { input = "" }, enabled = !saving) { Text(clearLabel) } }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (canSave) onSave(label) }),
                )
                additionalContent?.invoke()
            }
        },
        confirmButton = { TextButton(onClick = { onSave(label) }, enabled = canSave) { Text(saveLabel) } },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text(dismissLabel) } },
    )
}

@Composable
fun ConfirmRemovalDialog(
    itemName: String,
    heading: String,
    message: String,
    removeLabel: String,
    dismissLabel: String,
    onDismiss: () -> Unit,
    onRemove: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.9f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(heading) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    itemName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(message)
            }
        },
        confirmButton = {
            TextButton(
                onClick = onRemove,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(removeLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text(dismissLabel) }
        },
    )
}
