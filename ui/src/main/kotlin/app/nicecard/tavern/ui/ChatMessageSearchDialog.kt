package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.BookmarkSearchResult
import app.nicecard.tavern.BookmarkedMessage
import app.nicecard.tavern.ChatImage
import app.nicecard.tavern.ChatMessageMatch
import app.nicecard.tavern.ConversationMessageHit
import app.nicecard.tavern.ConversationSearchScope
import app.nicecard.tavern.MAX_MEMORY_SOURCE_LENGTH
import app.nicecard.tavern.MessageSearchMatch
import app.nicecard.tavern.SearchableChatMessage
import app.nicecard.tavern.findBookmarkedMessages
import app.nicecard.tavern.findChatMessages
import app.nicecard.tavern.memoryDraftSourceLength
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

data class ChatMessageSearchLabels(
    val title: String,
    val field: String,
    val speakerField: String,
    val bySpeaker: String,
    val bookmarkedOnly: String,
    val picture: String,
    val clear: String,
    val noMatches: String,
    val newestMatch: String,
    val close: String,
)

data class MessageBookmarkActions(
    val addLabel: String,
    val removeLabel: String,
    val enabled: Boolean,
    val error: String?,
    val isBookmarked: (Int) -> Boolean?,
    val change: (Int, Boolean) -> Unit,
)

internal class ChatFindShortcut {
    var open: (() -> Unit)? = null

    fun invoke(): Boolean {
        val openChatSearch = open ?: return false
        openChatSearch()
        return true
    }
}

@Composable
internal fun RegisterChatFindShortcut(shortcut: ChatFindShortcut, enabled: Boolean, open: () -> Unit) {
    val latestOpen by rememberUpdatedState(open)
    DisposableEffect(shortcut, enabled) {
        if (enabled) shortcut.open = { latestOpen() }
        onDispose {
            if (enabled) shortcut.open = null
        }
    }
}

@Composable
internal fun rememberChatMessageMatches(messages: List<String>, query: String): List<ChatMessageMatch>? {
    if (query.isBlank()) return emptyList()
    val searchable = remember(messages) { messages.map { SearchableChatMessage(it) } }
    return rememberChatMessageMatches(searchable, query, bookmarkedOnly = false, bySpeaker = false)
}

@Composable
internal fun rememberChatMessageMatches(
    messages: List<SearchableChatMessage>,
    query: String,
    bookmarkedOnly: Boolean,
    bySpeaker: Boolean,
): List<ChatMessageMatch>? {
    val term = query.trim()
    if (term.isEmpty()) return emptyList()
    // Bookmark edits leave the unfiltered search results in place.
    val searchableText = remember(messages) {
        messages.map { if (it.bookmarked) it.copy(bookmarked = false) else it }
    }
    val request = remember(term, searchableText, bookmarkedOnly, bySpeaker) { Any() }
    val input = if (bookmarkedOnly) messages else searchableText
    return key(request) {
        val matches by produceState<List<ChatMessageMatch>?>(null, input) {
            value = withContext(Dispatchers.Default) { findChatMessages(input, term, bookmarkedOnly, bySpeaker) }
        }
        val found = matches
        if (!bookmarkedOnly || found == null) found
        else remember(found, messages) { found.filter { messages[it.messageIndex].bookmarked } }
    }
}

@Composable
fun ChatMessageSearchDialog(
    labels: ChatMessageSearchLabels,
    matches: List<ChatMessageMatch>?,
    speaker: (Int) -> String,
    query: String,
    changeQuery: (String) -> Unit,
    bookmarkedOnly: Boolean,
    changeBookmarkFilter: (Boolean) -> Unit,
    bySpeaker: Boolean,
    changeSpeakerFilter: (Boolean) -> Unit,
    close: () -> Unit,
    select: (Int) -> Unit,
    viewport: Modifier = Modifier,
    properties: DialogProperties = DialogProperties(usePlatformDefaultWidth = false),
    bookmarks: MessageBookmarkActions? = null,
) {
    val newest = matches?.firstOrNull()
    var openWhenReady by remember(query, bookmarkedOnly, bySpeaker) { mutableStateOf(false) }
    fun openNewestMatch() {
        if (query.isBlank()) return
        if (newest != null) select(newest.messageIndex)
        else if (matches == null) openWhenReady = true
    }
    LaunchedEffect(openWhenReady, matches) {
        if (openWhenReady && matches != null) {
            openWhenReady = false
            openNewestMatch()
        }
    }
    val focus = remember { FocusRequester() }
    var requestedFocus by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = close, properties = properties) {
        BoxWithConstraints(viewport, contentAlignment = Alignment.Center) {
            val compact = maxHeight < 300.dp
            Surface(
                Modifier.widthIn(max = 480.dp).fillMaxWidth(0.92f)
                    .semantics { paneTitle = labels.title },
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = MaterialTheme.shapes.extraLarge,
            ) {
                Column(
                    Modifier.padding(horizontal = if (compact) 12.dp else 24.dp, vertical = if (compact) 4.dp else 16.dp),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp),
                ) {
                    if (!compact) Text(
                        labels.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall,
                    )
                    LazyColumn(
                        Modifier.weight(1f, fill = false).heightIn(max = 408.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        item(key = "query") {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                ConversationSearchField(
                                    query, changeQuery, if (bySpeaker) labels.speakerField else labels.field,
                                    labels.clear, Modifier.focusRequester(focus), onSearch = ::openNewestMatch,
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = bySpeaker,
                                        onClick = { changeSpeakerFilter(!bySpeaker) },
                                        label = { Text(labels.bySpeaker) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    )
                                    FilterChip(
                                        selected = bookmarkedOnly,
                                        onClick = { changeBookmarkFilter(!bookmarkedOnly) },
                                        label = { Text(labels.bookmarkedOnly) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    )
                                }
                            }
                            BookmarkActionError(bookmarks?.error)
                            LaunchedEffect(Unit) {
                                if (!requestedFocus) {
                                    requestedFocus = true
                                    focus.requestFocus()
                                }
                            }
                        }
                        if (query.isNotBlank()) when {
                            matches == null -> item(key = "loading") {
                                LinearProgressIndicator(Modifier.fillMaxWidth())
                            }
                            matches.isEmpty() -> item(key = "empty") {
                                Text(labels.noMatches, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                            }
                            else -> items(matches, key = { it.messageIndex }) { match ->
                                val index = match.messageIndex
                                MessageLocationItem(
                                    speaker(index), { select(index) },
                                    bookmarkActions = bookmarks,
                                    index = index,
                                ) {
                                    if (bySpeaker && match.before.isBlank()) Text(labels.picture)
                                    else MessageSearchExcerpt(match, maxLines = 3)
                                }
                            }
                        }
                    }
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                        TextButton(onClick = close, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.close) }
                        TextButton(
                            onClick = ::openNewestMatch,
                            enabled = newest != null && query.isNotBlank(),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(labels.newestMatch) }
                    }
                }
            }
        }
    }
}

internal data class ChatSearchNavigationLabels(
    val edit: String,
    val bySpeaker: String,
    val bookmarkedOnly: String,
    val older: String,
    val newer: String,
    val latest: String,
)

internal data class ReadingPositionAction(val label: String, val enabled: Boolean = true, val restore: () -> Unit)

@Composable
internal fun ChatSearchNavigation(
    query: String,
    bookmarkedOnly: Boolean,
    bySpeaker: Boolean,
    matches: List<ChatMessageMatch>?,
    selectedPosition: Int,
    canJumpToLatest: Boolean,
    showJumpToLatest: Boolean,
    readingLocationActions: ReadingLocationActions,
    labels: ChatSearchNavigationLabels,
    edit: () -> Unit,
    jumpToLatest: () -> Unit,
    select: (Int) -> Unit,
) {
    val older = matches?.getOrNull(selectedPosition + 1)
    val newer = matches?.getOrNull(selectedPosition - 1)
    val scopeLabel = listOfNotNull(labels.bySpeaker.takeIf { bySpeaker }, labels.bookmarkedOnly.takeIf { bookmarkedOnly })
        .joinToString(" · ")
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = edit,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    .semantics {
                        contentDescription = labels.edit
                        if (scopeLabel.isNotEmpty()) stateDescription = scopeLabel
                    },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
            ) {
                Column {
                    Text(query, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (scopeLabel.isNotEmpty()) Text(
                        scopeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (matches != null && selectedPosition in matches.indices) {
                Text(
                    "${selectedPosition + 1} / ${matches.size}",
                    Modifier.padding(horizontal = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                )
            }
            ChatSearchNavigationButton("↑", labels.older, enabled = older != null) {
                older?.let { select(it.messageIndex) }
            }
            ChatSearchNavigationButton("↓", labels.newer, enabled = newer != null) {
                newer?.let { select(it.messageIndex) }
            }
            if (showJumpToLatest) ChatSearchNavigationButton("⤓", labels.latest, enabled = canJumpToLatest, onClick = jumpToLatest)
        }
        ReadingLocationBar(readingLocationActions, Modifier.fillMaxWidth().padding(bottom = 4.dp))
    }
}

@Composable
private fun ChatSearchNavigationButton(glyph: String, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
    ) {
        Text(glyph, Modifier.clearAndSetSemantics { contentDescription = label }, style = MaterialTheme.typography.titleLarge)
    }
}

internal data class BookmarkMemoryLabels(
    val title: String,
    val add: String,
    val review: @Composable (Int) -> String,
    val back: String,
    val selectResults: String,
    val clearSelection: String,
    val selectedOutsideResults: @Composable (Int) -> String,
    val previewLimit: String,
)

internal data class BookmarkSearchLabels(val field: String, val clear: String, val noMatches: String)

@Composable
internal fun BookmarkedMessagesDialog(
    title: String,
    empty: String,
    closeLabel: String,
    bookmarks: List<BookmarkedMessage>,
    searchLabels: BookmarkSearchLabels,
    imageLabel: String,
    decodeImage: (ChatImage, Int) -> ImageBitmap?,
    close: () -> Unit,
    select: (Int, String?) -> Unit,
    memoryLabels: BookmarkMemoryLabels,
    addToMemory: ((List<Int>) -> Unit)?,
    visible: Boolean,
    memorySaveRevision: Int,
    existingMemory: String,
    bookmarkActions: MessageBookmarkActions,
) {
    var choosing by rememberSaveable(memorySaveRevision) { mutableStateOf(false) }
    var selection by rememberSaveable(memorySaveRevision) { mutableStateOf(arrayListOf<Int>()) }
    var query by rememberSaveable { mutableStateOf("") }
    val term = query.trim()
    val back = {
        choosing = false
        selection = arrayListOf()
    }
    val canSelect = addToMemory != null
    val eligible = remember(bookmarks) { bookmarks.filter { it.content.isNotBlank() } }
    val selected = remember(eligible, selection) { selection.intersect(eligible.map { it.index }) }
    val candidates = if (choosing) eligible else bookmarks
    val results = if (term.isEmpty()) {
        remember(candidates) { candidates.map { BookmarkSearchResult(it) } }
    } else key(term, choosing) {
        val matches by produceState<List<BookmarkSearchResult>?>(null, candidates) {
            value = withContext(Dispatchers.Default) { findBookmarkedMessages(candidates, term) }
        }
        remember(matches, candidates) {
            val remaining = candidates.associateBy(BookmarkedMessage::index)
            matches?.filter { remaining[it.message.index] == it.message }
        }
    }
    val listState = key(choosing, term) { rememberLazyListState() }
    if (!visible) return

    val resultIndices = remember(results) { results?.map { it.message.index } }
    val outsideResults = remember(resultIndices, selected) {
        resultIndices?.let { selected.size - it.count(selected::contains) } ?: 0
    }
    val exceedsPreviewLimit = remember(eligible, selected, existingMemory) {
        if (selected.isEmpty()) false
        else {
            val messages = eligible.filter { it.index in selected }.map { it.speaker to it.content }
            memoryDraftSourceLength(existingMemory, messages) > MAX_MEMORY_SOURCE_LENGTH
        }
    }
    AlertDialog(
        onDismissRequest = if (choosing) back else close,
        modifier = Modifier.widthIn(max = 540.dp).fillMaxWidth(0.9f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(if (choosing) memoryLabels.title else title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (bookmarks.size > 1 || term.isNotEmpty()) {
                    ConversationSearchField(query, { query = it }, searchLabels.field, searchLabels.clear)
                }
                BookmarkActionError(bookmarkActions.error)
                if (choosing) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = { selection = ArrayList(selected + resultIndices.orEmpty()) },
                            enabled = canSelect && resultIndices?.any { it !in selected } == true,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(memoryLabels.selectResults) }
                        TextButton(
                            onClick = { selection = arrayListOf() },
                            enabled = canSelect && selected.isNotEmpty(),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(memoryLabels.clearSelection) }
                    }
                    if (outsideResults > 0) Text(
                        memoryLabels.selectedOutsideResults(outsideResults),
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (exceedsPreviewLimit) Text(
                        memoryLabels.previewLimit,
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                when {
                    candidates.isEmpty() -> Text(empty)
                    results == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                    results.isEmpty() -> Text(
                        searchLabels.noMatches, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    else -> LazyColumn(
                        Modifier.weight(1f, fill = false).fillMaxWidth().heightIn(max = 360.dp),
                        state = listState,
                        verticalArrangement = Arrangement.spacedBy(if (choosing) 4.dp else 0.dp),
                    ) {
                        items(results, key = { it.message.index }) { result ->
                            val index = result.message.index
                            if (choosing) {
                                BookmarkMemoryChoice(result, index in selected, canSelect) { checked ->
                                    selection = ArrayList(if (checked) selected + index else selected - index)
                                }
                            } else {
                                BookmarkLocation(result, imageLabel, decodeImage, bookmarkActions) {
                                    select(index, term.takeIf { result.excerpt != null })
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (choosing) TextButton(
                onClick = { addToMemory?.invoke(selected.sorted()) },
                enabled = canSelect && selected.isNotEmpty() && !exceedsPreviewLimit,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(memoryLabels.review(selected.size)) }
            else TextButton(onClick = close, modifier = Modifier.heightIn(min = 48.dp)) { Text(closeLabel) }
        },
        dismissButton = {
            if (choosing) TextButton(onClick = back, modifier = Modifier.heightIn(min = 48.dp)) { Text(memoryLabels.back) }
            else if (addToMemory != null && eligible.isNotEmpty()) TextButton(
                onClick = { choosing = true },
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(memoryLabels.add) }
        },
    )
}

@Composable
private fun BookmarkMemoryChoice(
    result: BookmarkSearchResult,
    checked: Boolean,
    enabled: Boolean,
    toggle: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .toggleable(checked, enabled = enabled, role = Role.Checkbox, onValueChange = toggle)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked, onCheckedChange = null, enabled = enabled)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(result.message.speaker, style = MaterialTheme.typography.labelMedium)
            BookmarkResultExcerpt(result)
        }
    }
}

@Composable
private fun BookmarkLocation(
    result: BookmarkSearchResult,
    imageLabel: String,
    decodeImage: (ChatImage, Int) -> ImageBitmap?,
    bookmarkActions: MessageBookmarkActions,
    select: () -> Unit,
) {
    val message = result.message
    MessageLocationItem(message.speaker, select, bookmarkActions, message.index) {
        val picture = message.image
        if (picture == null) {
            BookmarkResultExcerpt(result)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                ChatImagePreview(picture, imageLabel, decodeImage, edge = 64.dp)
                if (message.content.isNotBlank()) BookmarkResultExcerpt(result)
            }
        }
    }
}

@Composable
private fun BookmarkResultExcerpt(result: BookmarkSearchResult) {
    val excerpt = result.excerpt
    if (excerpt == null) BookmarkExcerpt(result.message.content)
    else MessageSearchExcerpt(excerpt, maxLines = 3)
}

@Composable
private fun BookmarkExcerpt(message: String) {
    val excerpt = message.take(240).trimEnd { it.isHighSurrogate() }
    Text(
        excerpt + if (excerpt.length < message.length) "…" else "",
        style = MaterialTheme.typography.bodyMedium,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
internal fun <Key : Any> ConversationSearchMatchesDialog(
    title: String,
    conversation: String,
    noMatches: String,
    error: String,
    closeLabel: String,
    emptyExcerpt: String,
    load: suspend () -> List<ConversationMessageHit<Key>>,
    speaker: (ConversationMessageHit<Key>) -> String,
    select: (Key) -> Unit,
    close: () -> Unit,
) {
    val result by produceState<Result<List<ConversationMessageHit<Key>>>?>(null) {
        value = try {
            Result.success(load())
        } catch (failure: Exception) {
            if (failure is CancellationException) throw failure
            Result.failure(failure)
        }
    }
    val matches = result?.getOrNull()
    AlertDialog(
        onDismissRequest = close,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(conversation, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                when {
                    result == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                    matches == null -> Text(error, color = MaterialTheme.colorScheme.error)
                    matches.isEmpty() -> Text(noMatches, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    else -> LazyColumn(Modifier.heightIn(max = 320.dp)) {
                        items(matches, key = { it.match.messageIndex }) { hit ->
                            MessageLocationItem(speaker(hit), { select(hit.match.messageIndex) }) {
                                MessageSearchExcerpt(hit.match, maxLines = 3, emptyExcerpt = emptyExcerpt)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = close, modifier = Modifier.heightIn(min = 48.dp)) { Text(closeLabel) }
        },
    )
}

@Composable
private fun MessageLocationItem(
    speaker: String,
    select: () -> Unit,
    bookmarkActions: MessageBookmarkActions? = null,
    index: Int? = null,
    excerpt: @Composable () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        DropdownMenuItem(
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(speaker, style = MaterialTheme.typography.labelMedium)
                    excerpt()
                }
            },
            onClick = select,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        )
        if (bookmarkActions != null && index != null) {
            val bookmarked = bookmarkActions.isBookmarked(index)
            if (bookmarked != null) {
                val label = if (bookmarked) bookmarkActions.removeLabel else bookmarkActions.addLabel
                IconButton(
                    onClick = { bookmarkActions.change(index, !bookmarked) },
                    enabled = bookmarkActions.enabled,
                    modifier = Modifier.size(48.dp).semantics { contentDescription = label },
                ) {
                    Text(
                        if (bookmarked) "★" else "☆",
                        Modifier.clearAndSetSemantics {},
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun BookmarkActionError(error: String?) {
    if (error != null) Text(
        error,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
internal fun MessageSearchExcerpt(match: MessageSearchMatch<*>, maxLines: Int = 2, emptyExcerpt: String = "") {
    val colors = MaterialTheme.colorScheme
    Text(
        buildAnnotatedString {
            if (match.before.isBlank() && match.matchedText.isBlank() && match.after.isBlank()) append(emptyExcerpt)
            append(match.before)
            withStyle(SpanStyle(color = colors.onTertiaryContainer, background = colors.tertiaryContainer)) {
                append(match.matchedText)
            }
            append(match.after)
        },
        style = MaterialTheme.typography.bodyMedium,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
internal fun <I, M> conversationMessageMatches(
    term: String,
    scope: ConversationSearchScope,
    ids: List<I>,
    revision: Any? = null,
    search: suspend (List<I>, String, Boolean) -> Map<I, MessageSearchMatch<M>>,
): Result<Map<I, MessageSearchMatch<M>>>? {
    val query = scope.messageQuery(term)
    if (ids.isEmpty() || (query.isEmpty() && !scope.bookmarkedOnly)) return Result.success(emptyMap())
    val candidates = remember(ids) { ids.toSet() }
    return key(query, scope, candidates) {
        val result by produceState<Result<Map<I, MessageSearchMatch<M>>>?>(null, revision) {
            if (query.isNotEmpty()) delay(200)
            value = try {
                Result.success(search(ids, query, scope.bookmarkedOnly))
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                Result.failure(failure)
            }
        }
        result
    }
}
