package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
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
    val close: String,
)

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
    AlertDialog(
        onDismissRequest = close,
        title = { Text(labels.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val focus = remember { FocusRequester() }
                ConversationSearchField(query, changeQuery, labels.field, labels.clear, Modifier.focusRequester(focus))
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
        confirmButton = { TextButton(onClick = close) { Text(labels.close) } },
    )
}

internal data class ChatSearchNavigationLabels(
    val edit: String,
    val older: String,
    val newer: String,
    val latest: String,
    val close: String,
)

@Composable
internal fun ChatSearchNavigation(
    query: String,
    matches: List<ChatMessageMatch>?,
    selectedPosition: Int,
    canJumpToLatest: Boolean,
    labels: ChatSearchNavigationLabels,
    edit: () -> Unit,
    jumpToLatest: () -> Unit,
    close: () -> Unit,
    select: (Int) -> Unit,
) {
    val older = matches?.getOrNull(selectedPosition + 1)
    val newer = matches?.getOrNull(selectedPosition - 1)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp),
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
        ChatSearchNavigationButton("⤓", labels.latest, enabled = canJumpToLatest, onClick = jumpToLatest)
        ChatSearchNavigationButton("×", labels.close, onClick = close)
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

@Composable
fun BookmarkedMessagesDialog(
    title: String,
    empty: String,
    closeLabel: String,
    indices: List<Int>,
    speaker: (Int) -> String,
    content: (Int) -> String,
    close: () -> Unit,
    select: (Int) -> Unit,
) {
    AlertDialog(
        onDismissRequest = close,
        title = { Text(title) },
        text = {
            if (indices.isEmpty()) Text(empty)
            else LazyColumn(Modifier.heightIn(max = 360.dp)) {
                items(indices, key = { it }) { index ->
                    MessageLocationItem(speaker(index), { select(index) }) {
                        val message = content(index)
                        val excerpt = message.take(240).trimEnd { it.isHighSurrogate() }
                        Text(
                            excerpt + if (excerpt.length < message.length) "…" else "",
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = close) { Text(closeLabel) } },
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
    return key(term, ids, revision) {
        val result by produceState<Result<Map<I, MessageSearchMatch<M>>>?>(null) {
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
