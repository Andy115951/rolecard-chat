package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.ChapterRecap
import app.nicecard.tavern.ChatChapter
import app.nicecard.tavern.ChatMessageMatch
import app.nicecard.tavern.MAX_CHAPTER_NOTE_LENGTH
import app.nicecard.tavern.MAX_CONVERSATION_TITLE_LENGTH
import app.nicecard.tavern.MAX_MEMORY_SOURCE_LENGTH
import app.nicecard.tavern.ModelError
import app.nicecard.tavern.cleanConversationTitle
import app.nicecard.tavern.matchChatMessage
import app.nicecard.tavern.memoryDraftSourceLength
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class ChapterLabels(
    val chapters: String,
    val currentChapter: (ChatChapter) -> String,
    val add: String,
    val edit: String,
    val title: String,
    val writeRecap: String,
    val draftRecap: String,
    val draftRecapHint: String,
    val draftRecapConnection: String,
    val draftRecapStop: String,
    val draftRecapPending: String,
    val draftRecapReady: String,
    val draftRecapUndo: String,
    val events: String,
    val relationships: String,
    val openThreads: String,
    val empty: String,
    val search: String,
    val clearSearch: String,
    val noMatches: String,
    val showRecap: String,
    val hideRecap: String,
    val showActions: String,
    val hideActions: String,
    val branchFromEnd: String,
    val addToMemory: String,
    val selectRecaps: String,
    val reviewMemory: (Int) -> String,
    val selectedOutsideResults: (Int) -> String,
    val memoryPreviewLimit: String,
    val back: String,
    val saveAndReviewMemory: String,
    val remove: String,
    val confirmRemove: String,
    val save: String,
    val close: String,
    val cancel: String,
) {
    fun notes(chapter: ChatChapter) = listOf(
        events to chapter.events,
        relationships to chapter.relationships,
        openThreads to chapter.openThreads,
    ).filter { (_, value) -> value.isNotBlank() }

    fun memorySource(chapter: ChatChapter): Pair<String, String> =
        chapter.title to notes(chapter).joinToString("\n\n") { (label, value) -> "$label\n$value" }
}

internal data class ChapterRecapDraftAction(
    val enabled: Boolean,
    val request: suspend () -> ChapterRecap,
    val errorText: (String?) -> String,
)

@Composable
internal fun ChapterEditorDialog(
    before: ChatChapter?,
    labels: ChapterLabels,
    saving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (ChatChapter?) -> Unit,
    onSaveAndReviewMemory: (ChatChapter) -> Unit,
    draftAction: ChapterRecapDraftAction? = null,
    viewport: Modifier = Modifier,
    properties: DialogProperties = DialogProperties(usePlatformDefaultWidth = false),
) {
    var title by rememberSaveable { mutableStateOf(before?.title.orEmpty()) }
    var events by rememberSaveable { mutableStateOf(before?.events.orEmpty()) }
    var relationships by rememberSaveable { mutableStateOf(before?.relationships.orEmpty()) }
    var openThreads by rememberSaveable { mutableStateOf(before?.openThreads.orEmpty()) }
    var writingRecap by rememberSaveable { mutableStateOf(before?.hasNotes == true) }
    var removing by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    var draftRequest by remember { mutableStateOf<Job?>(null) }
    var draftError by remember { mutableStateOf<String?>(null) }
    var previousRecap by rememberSaveable { mutableStateOf<ArrayList<String>?>(null) }
    val drafting = draftRequest != null
    val editable = !saving && !drafting
    val chapter = cleanConversationTitle(title).takeIf(String::isNotEmpty)?.let {
        ChatChapter(it, events.trim(), relationships.trim(), openThreads.trim())
    }
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        modifier = viewport.widthIn(max = 480.dp).fillMaxWidth(0.9f),
        properties = properties,
        title = { Text(if (before == null) labels.add else labels.edit) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= MAX_CONVERSATION_TITLE_LENGTH) title = it },
                    label = { Text(labels.title) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    enabled = editable,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!writingRecap) {
                        TextButton(onClick = { writingRecap = true }, enabled = editable) { Text(labels.writeRecap) }
                    }
                    if (draftAction != null) {
                        TextButton(
                            enabled = drafting || (editable && draftAction.enabled),
                            modifier = Modifier.heightIn(min = 48.dp),
                            onClick = {
                                val pending = draftRequest
                                if (pending != null) {
                                    draftRequest = null
                                    pending.cancel()
                                } else {
                                    focus.clearFocus()
                                    draftError = null
                                    val previous = arrayListOf(events, relationships, openThreads)
                                    val job = scope.launch(start = CoroutineStart.LAZY) {
                                        try {
                                            val recap = draftAction.request()
                                            ensureActive()
                                            previousRecap = previous
                                            events = recap.events
                                            relationships = recap.relationships
                                            openThreads = recap.openThreads
                                            writingRecap = true
                                        } catch (cancelled: CancellationException) {
                                            throw cancelled
                                        } catch (failure: Exception) {
                                            ensureActive()
                                            draftError = draftAction.errorText((failure as? ModelError)?.reason)
                                        } finally {
                                            if (draftRequest == coroutineContext[Job]) draftRequest = null
                                        }
                                    }
                                    draftRequest = job
                                    job.start()
                                }
                            },
                        ) { Text(if (drafting) labels.draftRecapStop else labels.draftRecap) }
                    }
                }
                if (draftAction != null) {
                    val previous = previousRecap
                    Text(
                        when {
                            drafting -> labels.draftRecapPending
                            draftError != null -> draftError.orEmpty()
                            previous != null -> labels.draftRecapReady
                            draftAction.enabled -> labels.draftRecapHint
                            else -> labels.draftRecapConnection
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (draftError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    if (previous != null) {
                        TextButton(
                            enabled = editable,
                            modifier = Modifier.heightIn(min = 48.dp),
                            onClick = {
                                events = previous[0]
                                relationships = previous[1]
                                openThreads = previous[2]
                                previousRecap = null
                                draftError = null
                            },
                        ) { Text(labels.draftRecapUndo) }
                    }
                }
                if (writingRecap) {
                    ChapterNoteField(events, { events = it }, labels.events, editable)
                    ChapterNoteField(relationships, { relationships = it }, labels.relationships, editable)
                    ChapterNoteField(openThreads, { openThreads = it }, labels.openThreads, editable)
                    if (chapter?.hasNotes == true) OutlinedButton(
                        onClick = { onSaveAndReviewMemory(chapter) },
                        enabled = editable,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(labels.saveAndReviewMemory) }
                }
                if (before != null) {
                    TextButton(onClick = { removing = true }, enabled = editable) {
                        Text(labels.remove, color = MaterialTheme.colorScheme.error)
                    }
                }
                if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(
                enabled = chapter != null && editable,
                modifier = Modifier.heightIn(min = 48.dp),
                onClick = { chapter?.let(onSave) },
            ) { Text(labels.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(labels.cancel)
            }
        },
    )
    if (removing && before != null) {
        ConfirmRemovalDialog(
            itemName = before.title,
            heading = labels.remove,
            message = labels.confirmRemove,
            removeLabel = labels.remove,
            dismissLabel = labels.cancel,
            onDismiss = { removing = false },
            onRemove = {
                removing = false
                onSave(null)
            },
        )
    }
}

@Composable
private fun ChapterNoteField(value: String, update: (String) -> Unit, label: String, enabled: Boolean) {
    OutlinedTextField(
        value = value,
        onValueChange = { if (it.length <= MAX_CHAPTER_NOTE_LENGTH) update(it) },
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        minLines = 2,
        maxLines = 4,
    )
}

private data class ChapterSearchResult(val index: Int, val chapter: ChatChapter, val excerpt: ChatMessageMatch?)

internal fun LazyListState.readingMessageIndex(messageCount: Int, bottomItems: Int): Int =
    messageCount - 1 - (firstVisibleItemIndex - bottomItems).coerceAtLeast(0)

private fun List<Pair<Int, ChatChapter>>.chapterIndexAt(messageIndex: Int): Int {
    val index = binarySearchBy(messageIndex) { it.first }
    return if (index >= 0) index else -index - 2
}

@Composable
internal fun CurrentChapterButton(
    chapters: List<Pair<Int, ChatChapter>>,
    messages: LazyListState,
    messageCount: Int,
    bottomItems: Int,
    labels: ChapterLabels,
    open: (Int, Boolean) -> Unit,
) {
    if (chapters.isEmpty()) return
    val current by remember(chapters, messages, messageCount, bottomItems) {
        derivedStateOf(structuralEqualityPolicy()) {
            chapters.getOrNull(chapters.chapterIndexAt(messages.readingMessageIndex(messageCount, bottomItems)))
        }
    }
    TextButton(
        onClick = { open(current?.first ?: -1, current != null) },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    ) {
        if (LocalMobileSheet.current != null) {
            HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                current?.second?.title ?: labels.chapters,
                Modifier.weight(2.4f, fill = false).padding(horizontal = 12.dp).semantics { heading() },
                maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.tertiary,
                style = MaterialTheme.typography.labelLarge,
            )
            HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
        } else Text(
            current?.second?.let(labels.currentChapter) ?: labels.chapters,
            modifier = Modifier.fillMaxWidth(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun ChaptersDialog(
    chapters: List<Pair<Int, ChatChapter>>,
    labels: ChapterLabels,
    interactive: Boolean,
    visible: Boolean,
    existingMemory: String,
    memorySaveRevision: Int,
    initialMessage: Int,
    expandInitialChapter: Boolean,
    branchError: String?,
    onDismiss: () -> Unit,
    onJump: (Int) -> Unit,
    onEdit: (Int) -> Unit,
    onAddToMemory: (List<Pair<String, String>>) -> Unit,
    onBranchFromEnd: (Int) -> Unit,
) {
    val initialChapter = chapters.chapterIndexAt(initialMessage).coerceAtLeast(0)
    var query by rememberSaveable { mutableStateOf("") }
    var expandedChapter by rememberSaveable {
        mutableStateOf(chapters.getOrNull(initialChapter)?.first.takeIf { expandInitialChapter })
    }
    var choosingRecaps by rememberSaveable(memorySaveRevision) { mutableStateOf(false) }
    var selection by rememberSaveable(memorySaveRevision) { mutableStateOf(arrayListOf<Int>()) }
    val eligible = remember(chapters) { chapters.filter { (_, chapter) -> chapter.hasNotes } }
    val browseState = rememberLazyListState(initialFirstVisibleItemIndex = initialChapter)
    val selectionState = rememberLazyListState()
    val listState = if (choosingRecaps) selectionState else browseState
    var lastResultHeight by remember(choosingRecaps) { mutableIntStateOf(0) }
    if (!visible) return

    val backToChapters = {
        choosingRecaps = false
        selection = arrayListOf()
    }
    val candidates = if (choosingRecaps) eligible else chapters
    val eligibleIds = remember(eligible) { eligible.mapTo(mutableSetOf()) { (index, _) -> index } }
    val selected = remember(eligibleIds, selection) { selection.toSet().intersect(eligibleIds) }
    val sources = remember(eligible, selected, labels.events, labels.relationships, labels.openThreads) {
        eligible.mapNotNull { (index, chapter) -> if (index in selected) labels.memorySource(chapter) else null }
    }
    val exceedsPreviewLimit = sources.isNotEmpty() && memoryDraftSourceLength(existingMemory, sources) > MAX_MEMORY_SOURCE_LENGTH

    val term = query.trim()
    val results = if (term.isEmpty() || candidates.isEmpty()) {
        remember(candidates) { candidates.map { (index, chapter) -> ChapterSearchResult(index, chapter, excerpt = null) } }
    } else key(term, candidates) {
        val matches by produceState<List<ChapterSearchResult>?>(null) {
            value = withContext(Dispatchers.Default) {
                candidates.mapNotNull { (index, chapter) ->
                    ensureActive()
                    val excerpt = matchChatMessage(index, chapter.events, term)
                        ?: matchChatMessage(index, chapter.relationships, term)
                        ?: matchChatMessage(index, chapter.openThreads, term)
                    if (excerpt != null || chapter.title.contains(term, ignoreCase = true)) {
                        ChapterSearchResult(index, chapter, excerpt)
                    } else null
                }
            }
        }
        matches
    }
    val outsideResults = results?.let { selected.size - it.count { result -> result.index in selected } } ?: 0
    AlertDialog(
        onDismissRequest = if (choosingRecaps) backToChapters else onDismiss,
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.92f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(if (choosingRecaps) labels.selectRecaps else labels.chapters) },
        text = {
            val focus = LocalFocusManager.current
            if (chapters.isEmpty()) Text(labels.empty)
            else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ConversationSearchField(
                    query, {
                        query = it
                        browseState.requestScrollToItem(0)
                        if (choosingRecaps) selectionState.requestScrollToItem(0)
                    }, labels.search, labels.clearSearch,
                )
                if (choosingRecaps && outsideResults > 0) Text(
                    labels.selectedOutsideResults(outsideResults),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                if (choosingRecaps && exceedsPreviewLimit) Text(
                    labels.memoryPreviewLimit,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                if (!choosingRecaps && branchError != null) Text(
                    branchError,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                if (results == null) {
                    val showProgress by produceState(false) {
                        delay(120)
                        value = true
                    }
                    val height = with(LocalDensity.current) { lastResultHeight.toDp() }
                    Box(Modifier.weight(1f, fill = false).fillMaxWidth().heightIn(min = height)) {
                        if (showProgress) LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                } else if (results.isEmpty()) {
                    Text(
                        labels.noMatches,
                        modifier = Modifier.onSizeChanged { lastResultHeight = it.height }
                            .semantics { liveRegion = LiveRegionMode.Polite },
                    )
                } else LazyColumn(
                    Modifier.weight(1f, fill = false).fillMaxWidth().heightIn(max = 384.dp)
                        .onSizeChanged { lastResultHeight = it.height },
                    state = listState,
                ) {
                    items(results, key = ChapterSearchResult::index) { (index, chapter, excerpt) ->
                        if (choosingRecaps) {
                            ChapterRecapChoice(chapter, excerpt, index in selected, interactive) { checked ->
                                selection = ArrayList(if (checked) selected + index else selected - index)
                            }
                            if (index != results.last().index) HorizontalDivider()
                            return@items
                        }
                        val expanded = expandedChapter == index
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                TextButton(
                                    onClick = { onJump(index) },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                                ) {
                                    Text(
                                        chapter.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                if (chapter.hasNotes || interactive || expanded) TextButton(
                                    onClick = {
                                        focus.clearFocus()
                                        expandedChapter = index.takeUnless { expanded }
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text(when {
                                        chapter.hasNotes && expanded -> labels.hideRecap
                                        chapter.hasNotes -> labels.showRecap
                                        expanded -> labels.hideActions
                                        else -> labels.showActions
                                    })
                                }
                            }
                            if (expanded) {
                                for ((label, value) in labels.notes(chapter)) {
                                    Column {
                                        Text(label, style = MaterialTheme.typography.labelMedium)
                                        Text(value, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                                if (interactive) FlowRow {
                                    TextButton(onClick = { onEdit(index) }, modifier = Modifier.heightIn(min = 48.dp)) {
                                        Text(labels.edit)
                                    }
                                    if (chapter.hasNotes) TextButton(
                                        onClick = { onAddToMemory(listOf(labels.memorySource(chapter))) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) { Text(labels.addToMemory) }
                                    TextButton(
                                        onClick = { focus.clearFocus(); onBranchFromEnd(index) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) { Text(labels.branchFromEnd) }
                                }
                            } else excerpt?.let { MessageSearchExcerpt(it) }
                            if (index != results.last().index) HorizontalDivider()
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (choosingRecaps) TextButton(
                onClick = { onAddToMemory(sources) },
                enabled = interactive && selected.isNotEmpty() && !exceedsPreviewLimit,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(labels.reviewMemory(selected.size)) }
            else TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.close) }
        },
        dismissButton = {
            if (choosingRecaps) TextButton(
                onClick = backToChapters,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(labels.back) }
            else if (interactive && eligible.size > 1) TextButton(
                onClick = {
                    choosingRecaps = true
                    selectionState.requestScrollToItem(0)
                },
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(labels.selectRecaps) }
        },
    )
}

@Composable
private fun ChapterRecapChoice(
    chapter: ChatChapter,
    excerpt: ChatMessageMatch?,
    checked: Boolean,
    enabled: Boolean,
    toggle: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .toggleable(checked, enabled = enabled, role = Role.Checkbox, onValueChange = toggle)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
        Column {
            Text(chapter.title, style = MaterialTheme.typography.titleMedium)
            excerpt?.let { MessageSearchExcerpt(it) }
        }
    }
}
