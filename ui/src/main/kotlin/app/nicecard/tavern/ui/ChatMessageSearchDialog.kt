package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.ChatImage
import app.nicecard.tavern.ChatMessageMatch
import app.nicecard.tavern.MessageSearchMatch
import app.nicecard.tavern.findChatMessages
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

data class ChatMessageSearchLabels(
    val title: String,
    val field: String,
    val clear: String,
    val noMatches: String,
    val newestMatch: String,
    val close: String,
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
    val term = query.trim()
    if (term.isEmpty()) return emptyList()
    return key(term, messages) {
        val matches by produceState<List<ChatMessageMatch>?>(null) {
            value = withContext(Dispatchers.Default) { findChatMessages(messages, term) }
        }
        matches
    }
}

@Composable
fun ChatMessageSearchDialog(
    labels: ChatMessageSearchLabels,
    matches: List<ChatMessageMatch>?,
    speaker: (Int) -> String,
    query: String,
    changeQuery: (String) -> Unit,
    close: () -> Unit,
    select: (Int) -> Unit,
) {
    val newest = matches?.firstOrNull()
    var openWhenReady by remember(query) { mutableStateOf(false) }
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
    AlertDialog(
        onDismissRequest = close,
        title = { Text(labels.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val focus = remember { FocusRequester() }
                ConversationSearchField(
                    query, changeQuery, labels.field, labels.clear, Modifier.focusRequester(focus),
                    onSearch = ::openNewestMatch,
                )
                LaunchedEffect(Unit) { focus.requestFocus() }
                if (query.isNotBlank()) {
                    val results = matches
                    when {
                        results == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                        results.isEmpty() -> Text(
                            labels.noMatches, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                        else -> LazyColumn(Modifier.heightIn(max = 280.dp)) {
                            items(results, key = { it.messageIndex }) { match ->
                                MessageLocationItem(speaker(match.messageIndex), { select(match.messageIndex) }) {
                                    MessageSearchExcerpt(match, maxLines = 3)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = ::openNewestMatch,
                enabled = newest != null && query.isNotBlank(),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(labels.newestMatch) }
        },
        dismissButton = {
            TextButton(onClick = close, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.close) }
        },
    )
}

internal data class ChatSearchNavigationLabels(
    val edit: String,
    val older: String,
    val newer: String,
    val latest: String,
    val close: String,
)

internal data class ReadingPositionAction(val label: String, val restore: () -> Unit)

@Composable
internal fun ChatSearchNavigation(
    query: String,
    matches: List<ChatMessageMatch>?,
    selectedPosition: Int,
    canJumpToLatest: Boolean,
    showJumpToLatest: Boolean,
    readingPositionAction: ReadingPositionAction?,
    labels: ChatSearchNavigationLabels,
    edit: () -> Unit,
    jumpToLatest: () -> Unit,
    close: () -> Unit,
    select: (Int) -> Unit,
) {
    val older = matches?.getOrNull(selectedPosition + 1)
    val newer = matches?.getOrNull(selectedPosition - 1)
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = edit,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    .semantics { contentDescription = labels.edit },
            ) {
                Text(query, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (matches != null) {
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
            ChatSearchNavigationButton("×", labels.close, onClick = close)
        }
        readingPositionAction?.let { action ->
            TextButton(
                onClick = action.restore,
                modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp),
            ) { Text(action.label) }
        }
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
)

@Composable
internal fun BookmarkedMessagesDialog(
    title: String,
    empty: String,
    closeLabel: String,
    indices: List<Int>,
    speaker: (Int) -> String,
    content: (Int) -> String,
    image: (Int) -> ChatImage?,
    imageLabel: String,
    decodeImage: (ChatImage, Int) -> ImageBitmap?,
    close: () -> Unit,
    select: (Int) -> Unit,
    memoryLabels: BookmarkMemoryLabels,
    addToMemory: ((List<Int>) -> Unit)?,
) {
    var selecting by rememberSaveable { mutableStateOf(false) }
    var selection by rememberSaveable { mutableStateOf(arrayListOf<Int>()) }
    val back = {
        selecting = false
        selection = arrayListOf()
    }
    val choosing = selecting && addToMemory != null
    val eligible = if (choosing || addToMemory != null) indices.filter { content(it).isNotBlank() } else emptyList()
    val selected = remember(eligible, selection) { selection.toSet().intersect(eligible.toSet()) }
    val rows = if (choosing) eligible else indices
    AlertDialog(
        onDismissRequest = if (choosing) back else close,
        modifier = if (choosing) Modifier.widthIn(max = 540.dp).fillMaxWidth(0.9f) else Modifier,
        properties = DialogProperties(usePlatformDefaultWidth = !choosing),
        title = { Text(if (choosing) memoryLabels.title else title) },
        text = {
            if (rows.isEmpty()) Text(empty)
            else LazyColumn(
                Modifier.heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(if (choosing) 4.dp else 0.dp),
            ) {
                items(rows, key = { it }) { index ->
                    val message = content(index)
                    val name = speaker(index)
                    if (choosing) {
                        val checked = index in selected
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .toggleable(checked, role = Role.Checkbox, onValueChange = { value ->
                                    selection = ArrayList(if (value) selected + index else selected - index)
                                })
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked, onCheckedChange = null)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(name, style = MaterialTheme.typography.labelMedium)
                                BookmarkExcerpt(message)
                            }
                        }
                    } else {
                        MessageLocationItem(name, { select(index) }) {
                            val picture = image(index)
                            if (picture == null) {
                                BookmarkExcerpt(message)
                            } else {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    // The bookmark row navigates to the message, including when its image is tapped.
                                    ChatImagePreview(picture, imageLabel, decodeImage, edge = 64.dp)
                                    if (message.isNotBlank()) BookmarkExcerpt(message)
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
                enabled = selected.isNotEmpty(),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(memoryLabels.review(selected.size)) }
            else TextButton(onClick = close, modifier = Modifier.heightIn(min = 48.dp)) { Text(closeLabel) }
        },
        dismissButton = {
            if (choosing) TextButton(onClick = back, modifier = Modifier.heightIn(min = 48.dp)) { Text(memoryLabels.back) }
            else if (eligible.isNotEmpty()) TextButton(
                onClick = { selecting = true },
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(memoryLabels.add) }
        },
    )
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
private fun MessageLocationItem(speaker: String, select: () -> Unit, excerpt: @Composable () -> Unit) {
    DropdownMenuItem(
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(speaker, style = MaterialTheme.typography.labelMedium)
                excerpt()
            }
        },
        onClick = select,
        modifier = Modifier.heightIn(min = 48.dp),
    )
}

@Composable
internal fun MessageSearchExcerpt(match: MessageSearchMatch<*>, maxLines: Int = 2) {
    val colors = MaterialTheme.colorScheme
    Text(
        buildAnnotatedString {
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
    ids: List<I>,
    revision: Any? = null,
    search: suspend (List<I>, String) -> Map<I, MessageSearchMatch<M>>,
): Result<Map<I, MessageSearchMatch<M>>>? {
    if (term.isEmpty() || ids.isEmpty()) return Result.success(emptyMap())
    val candidates = remember(ids) { ids.toSet() }
    return key(term, candidates) {
        val result by produceState<Result<Map<I, MessageSearchMatch<M>>>?>(null, revision) {
            delay(200)
            value = try {
                Result.success(search(ids, term))
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                Result.failure(failure)
            }
        }
        result
    }
}
