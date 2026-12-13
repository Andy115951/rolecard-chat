package app.nicecard.tavern.ui

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.ChatPreviewAction
import app.nicecard.tavern.ChatImage
import app.nicecard.tavern.ChatRequestPreview
import app.nicecard.tavern.ChatTurn
import app.nicecard.tavern.RequestPreviewSource
import app.nicecard.tavern.LoreActivation
import app.nicecard.tavern.LoreTrialEditTarget
import app.nicecard.tavern.LoreTrialEntry
import app.nicecard.tavern.LoreTrialExclusion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class ChatRequestPreviewLabels(
    val title: String,
    val action: @Composable (ChatPreviewAction) -> String,
    val role: @Composable (String) -> String,
    val messageSearch: RequestMessageSearchLabels,
    val worldInfo: @Composable (count: Int, expanded: Boolean) -> String,
    val noWorldInfo: String,
    val skippedByLoreBudget: @Composable (Int) -> String,
    val skippedLore: RequestLoreExclusionLabels,
    val cardWorldInfo: String,
    val attachedWorldInfo: String,
    val editWorldInfo: String,
    val editEntry: String,
    val untitledEntry: String,
    val activation: @Composable (LoreActivation) -> String,
    val historyLimit: @Composable (Int) -> String,
    val omittedHistory: @Composable (Int) -> String,
    val excludedHistory: @Composable (Int) -> String,
    val shortenedHistory: String,
    val oversizedLatest: String,
    val adjustHistory: String,
    val manageContext: String,
    val unavailable: String,
    val close: String,
    val send: String,
    val keepsDraft: String,
)

internal data class RequestMessageSearchLabels(
    val field: String,
    val clear: String,
    val noMatches: String,
    val showFullMessage: String,
    val showExcerpt: String,
)

internal data class RequestLoreExclusionLabels(
    val open: @Composable (Int) -> String,
    val title: String,
    val search: String,
    val clear: String,
    val empty: String,
    val noMatches: String,
    val back: String,
    val reason: (LoreTrialExclusion) -> String,
)

internal data class RequestDraftEditor(
    val labels: DraftEditorLabels,
    val enabled: Boolean,
    val save: (String) -> Unit,
    val viewport: Modifier = Modifier,
    val properties: DialogProperties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
)

@Composable
internal fun <Chat> ChatRequestPreviewDialog(
    labels: ChatRequestPreviewLabels,
    actions: List<ChatPreviewAction>,
    visible: Boolean,
    source: RequestPreviewSource<Chat>,
    load: suspend (ChatPreviewAction) -> ChatRequestPreview,
    close: () -> Unit,
    submit: ((ChatPreviewAction, RequestPreviewSource<Chat>) -> Unit)?,
    draftEditor: RequestDraftEditor,
    modelPicker: @Composable () -> Unit,
    adjustHistory: () -> Unit,
    manageContext: (() -> Unit)?,
    openWorldInfo: ((String?) -> Unit)?,
    openLoreEntry: ((LoreTrialEditTarget) -> Unit)?,
    imagePreview: @Composable (ChatImage) -> Unit,
    viewport: Modifier = Modifier,
    properties: DialogProperties = DialogProperties(usePlatformDefaultWidth = false),
) {
    if (actions.isEmpty()) return
    var selection by rememberSaveable { mutableStateOf(actions.first()) }
    val selected = selection.takeIf { it in actions } ?: actions.first()
    val listState = key(selected) { rememberLazyListState() }
    var worldInfoExpanded by rememberSaveable(selected) { mutableStateOf(false) }
    var skippedOpen by rememberSaveable(selected) { mutableStateOf(false) }
    var skippedQuery by rememberSaveable(selected) { mutableStateOf("") }
    val skippedList = key(selected) { rememberLazyListState() }
    var editingDraft by rememberSaveable { mutableStateOf(false) }
    var messageQuery by rememberSaveable { mutableStateOf("") }
    if (!visible) return
    val revision = remember(source) { Any() }
    val preview by key(selected, revision) {
        // Drop the previous result when any input to the request changes.
        produceState<Result<ChatRequestPreview>?>(null) {
            value = try {
                Result.success(withContext(Dispatchers.Default) { load(selected) })
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Result.failure(error)
            }
        }
    }
    val data = preview?.getOrNull()
    if (editingDraft) {
        DraftEditorDialog(
            draft = source.draft,
            labels = draftEditor.labels,
            viewport = draftEditor.viewport,
            properties = draftEditor.properties,
            enabled = draftEditor.enabled,
            hasAttachments = source.images.isNotEmpty(),
            dismiss = { editingDraft = false },
            save = { edited ->
                draftEditor.save(edited.text)
                editingDraft = false
            },
            send = null,
        )
        return
    }
    if (skippedOpen && data != null) {
        RequestLoreExclusionsDialog(
            entries = data.skippedLore,
            mainBook = data.worldInfoName,
            labels = labels,
            query = skippedQuery,
            changeQuery = { skippedQuery = it },
            listState = skippedList,
            viewport = viewport,
            properties = properties,
            openBook = openWorldInfo?.let { open ->
                { bookName ->
                    skippedOpen = false
                    open(bookName)
                }
            },
            openEntry = openLoreEntry,
            back = { skippedOpen = false },
        )
        return
    }
    val term = messageQuery.trim()
    val matches = if (term.isNotEmpty() && data != null) {
        val messages = remember(data.messages) { data.messages.map(ChatTurn::content) }
        rememberChatMessageMatches(messages, term)
    } else null
    val search = labels.messageSearch
    val keepsDraft = selected != ChatPreviewAction.Send && (source.draft.isNotBlank() || source.images.isNotEmpty())
    RequestPreviewFrame(
        title = labels.title,
        viewport = viewport,
        properties = properties,
        close = close,
        actions = {
            TextButton(onClick = close, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.close) }
            if (submit != null) Button(
                onClick = { submit(selected, source) },
                enabled = data?.action == selected,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(if (selected == ChatPreviewAction.Send) labels.send else labels.action(selected))
            }
        },
        content = {
            val focus = LocalFocusManager.current
            key(selected) {
                LazyColumn(
                    Modifier.heightIn(max = 480.dp),
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            modelPicker()
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PreviewActionPicker(actions, selected, labels.action) { selection = it }
                                if (selected == ChatPreviewAction.Send && draftEditor.enabled) {
                                    TextButton(
                                        onClick = { editingDraft = true },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) { Text(draftEditor.labels.title) }
                                }
                            }
                            if (keepsDraft) Text(
                                labels.keepsDraft,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    if (data == null) {
                        item {
                            if (preview == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                            else Text(labels.unavailable, color = MaterialTheme.colorScheme.error)
                        }
                        return@LazyColumn
                    }
                    item(key = "message-search") {
                        ConversationSearchField(
                            messageQuery,
                            {
                                messageQuery = it
                                listState.requestScrollToItem(1)
                            },
                            search.field,
                            search.clear,
                            modifier = Modifier.onFocusChanged {
                                if (it.isFocused) listState.requestScrollToItem(1)
                            },
                            onSearch = { focus.clearFocus() },
                        )
                    }
                    if (term.isNotEmpty()) {
                        when {
                            matches == null -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                            matches.isEmpty() -> item {
                                Text(search.noMatches, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                            }
                            else -> items(matches.asReversed(), key = { "match-${it.messageIndex}" }) { match ->
                                val message = data.messages[match.messageIndex]
                                var expanded by rememberSaveable(term, message.content) { mutableStateOf(false) }
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    PreparedRequestRole(labels.role(message.role))
                                    if (!expanded) MessageSearchExcerpt(match, maxLines = 5)
                                    TextButton(
                                        onClick = {
                                            focus.clearFocus()
                                            expanded = !expanded
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) { Text(if (expanded) search.showExcerpt else search.showFullMessage) }
                                    if (expanded) PreparedRequestContent(message, imagePreview)
                                }
                            }
                        }
                        return@LazyColumn
                    }
                    item {
                        val history = data.history
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(labels.historyLimit(history.characterLimit), style = MaterialTheme.typography.titleSmall)
                            if (history.omittedByLimit > 0) Text(labels.omittedHistory(history.omittedByLimit))
                            if (history.shortenedOldest) Text(labels.shortenedHistory)
                            if (history.latestExceedsLimit) Text(labels.oversizedLatest)
                            if (history.excludedByUser > 0) Text(labels.excludedHistory(history.excludedByUser))
                            if (history.omittedByLimit > 0 || history.shortenedOldest || history.latestExceedsLimit) {
                                TextButton(onClick = adjustHistory, modifier = Modifier.heightIn(min = 48.dp)) {
                                    Text(labels.adjustHistory)
                                }
                            }
                            if (manageContext != null || openWorldInfo != null) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (manageContext != null) TextButton(
                                        onClick = manageContext,
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) { Text(labels.manageContext) }
                                    if (openWorldInfo != null) TextButton(
                                        onClick = { openWorldInfo(null) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) { Text(labels.editWorldInfo) }
                                }
                            }
                        }
                    }
                    if (data.skippedByLoreBudget > 0) {
                        item { Text(labels.skippedByLoreBudget(data.skippedByLoreBudget)) }
                    }
                    val entries = data.includedLoreDetails
                    if (data.worldInfo != null) {
                        if (entries.isEmpty()) {
                            item { Text(labels.noWorldInfo, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        } else {
                            item {
                                TextButton(
                                    onClick = { worldInfoExpanded = !worldInfoExpanded },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text(labels.worldInfo(entries.size, worldInfoExpanded))
                                }
                            }
                            if (worldInfoExpanded) {
                                items(entries) { entry ->
                                    val source = if (entry.fromCard) labels.cardWorldInfo
                                    else entry.bookName ?: data.worldInfoName ?: labels.attachedWorldInfo
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            entry.title.ifBlank { labels.untitledEntry },
                                            style = MaterialTheme.typography.titleSmall,
                                        )
                                        Text(
                                            "$source · ${labels.activation(requireNotNull(entry.activation))}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        if (openLoreEntry != null) EditPreviewLoreEntry(entry, labels, openLoreEntry)
                                    }
                                }
                            }
                        }
                    }
                    if (data.skippedLore.isNotEmpty()) item {
                        TextButton(
                            onClick = { skippedOpen = true },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(labels.skippedLore.open(data.skippedLore.size)) }
                    }
                    items(data.messages) { message ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            PreparedRequestRole(labels.role(message.role))
                            PreparedRequestContent(message, imagePreview)
                        }
                    }
                }
            }
        },
    )
}

@Composable
private fun RequestPreviewFrame(
    title: String,
    viewport: Modifier,
    properties: DialogProperties,
    close: () -> Unit,
    actions: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val dismiss by rememberUpdatedState(close)
    Dialog(onDismissRequest = close, properties = properties) {
        BoxWithConstraints(viewport, contentAlignment = Alignment.Center) {
            val compact = maxHeight < 280.dp
            if (properties.dismissOnClickOutside) {
                Spacer(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { dismiss() } })
            }
            Surface(
                modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(0.92f)
                    .semantics { paneTitle = title },
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = MaterialTheme.shapes.extraLarge,
            ) {
                Column(
                    Modifier.padding(horizontal = if (compact) 12.dp else 24.dp, vertical = if (compact) 4.dp else 16.dp),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp),
                ) {
                    if (!compact) Text(
                        title, Modifier.semantics { heading() },
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Box(Modifier.weight(1f, fill = false).fillMaxWidth()) {
                        ProvideTextStyle(MaterialTheme.typography.bodyMedium, content)
                    }
                    FlowRow(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    ) { actions() }
                }
            }
        }
    }
}

@Composable
private fun PreparedRequestRole(role: String) {
    Text(
        role, Modifier.semantics { heading() },
        style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun PreparedRequestContent(message: ChatTurn, imagePreview: @Composable (ChatImage) -> Unit) {
    message.images.forEach { imagePreview(it) }
    if (message.content.isNotEmpty()) {
        SelectionContainer { Text(message.content, style = MaterialTheme.typography.bodyMedium) }
    }
}

@Composable
private fun RequestLoreExclusionsDialog(
    entries: List<LoreTrialEntry>,
    mainBook: String?,
    labels: ChatRequestPreviewLabels,
    query: String,
    changeQuery: (String) -> Unit,
    listState: LazyListState,
    viewport: Modifier,
    properties: DialogProperties,
    openBook: ((String?) -> Unit)?,
    openEntry: ((LoreTrialEditTarget) -> Unit)?,
    back: () -> Unit,
) {
    val text = labels.skippedLore
    fun source(entry: LoreTrialEntry) =
        if (entry.fromCard) labels.cardWorldInfo else entry.bookName ?: mainBook ?: labels.attachedWorldInfo
    val term = query.trim()
    val ordered = remember(entries) { entries.sortedBy { it.exclusion == LoreTrialExclusion.NoKeyword } }
    val matches = remember(ordered, term, mainBook, labels.untitledEntry, labels.cardWorldInfo, labels.attachedWorldInfo) {
        ordered.filter { entry ->
            entry.title.ifBlank { labels.untitledEntry }.contains(term, ignoreCase = true) ||
                source(entry).contains(term, ignoreCase = true)
        }
    }
    RequestPreviewFrame(
        title = text.title,
        viewport = viewport,
        properties = properties,
        close = back,
        actions = {
            TextButton(onClick = back, modifier = Modifier.heightIn(min = 48.dp)) { Text(text.back) }
        },
        content = {
            val focus = LocalFocusManager.current
            LazyColumn(
                Modifier.fillMaxWidth().heightIn(max = 420.dp),
                state = listState,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "skipped-search") {
                    ConversationSearchField(
                        query, {
                            changeQuery(it)
                            listState.requestScrollToItem(0)
                        }, text.search, text.clear,
                        modifier = Modifier.onFocusChanged {
                            if (it.isFocused) listState.requestScrollToItem(0)
                        },
                        onSearch = { focus.clearFocus() },
                    )
                }
                if (matches.isEmpty()) item { Text(if (entries.isEmpty()) text.empty else text.noMatches) }
                else items(matches) { entry ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(entry.title.ifBlank { labels.untitledEntry }, style = MaterialTheme.typography.titleSmall)
                        val reason = text.reason(requireNotNull(entry.exclusion))
                        if (!entry.fromCard && openBook != null) {
                            Text(reason, style = MaterialTheme.typography.bodyMedium)
                            TextButton(
                                onClick = { openBook(entry.bookName) },
                                modifier = Modifier.heightIn(min = 48.dp),
                                contentPadding = PaddingValues(horizontal = 0.dp),
                            ) { Text(source(entry), maxLines = 2, overflow = TextOverflow.Ellipsis) }
                        } else Text(
                            "${source(entry)} · $reason",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (openEntry != null) EditPreviewLoreEntry(entry, labels, openEntry)
                    }
                }
            }
        },
    )
}

@Composable
private fun EditPreviewLoreEntry(entry: LoreTrialEntry, labels: ChatRequestPreviewLabels, open: (LoreTrialEditTarget) -> Unit) {
    val target = entry.editTarget ?: return
    val title = entry.title.ifBlank { labels.untitledEntry }
    TextButton(
        onClick = { open(target) },
        modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "${labels.editEntry} · $title" },
        contentPadding = PaddingValues(horizontal = 0.dp),
    ) { Text(labels.editEntry) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PreviewActionPicker(
    actions: List<ChatPreviewAction>,
    selected: ChatPreviewAction,
    label: @Composable (ChatPreviewAction) -> String,
    select: (ChatPreviewAction) -> Unit,
) {
    if (actions.size == 1) {
        Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
            Text(label(selected), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(label(selected), modifier = Modifier.weight(1f, fill = false))
            ExposedDropdownMenuDefaults.TrailingIcon(expanded = open)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            actions.forEach { action ->
                DropdownMenuItem(
                    text = { Text(label(action)) },
                    onClick = {
                        open = false
                        select(action)
                    },
                )
            }
        }
    }
}
