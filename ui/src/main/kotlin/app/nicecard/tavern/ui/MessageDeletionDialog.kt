package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

internal data class DeletableMessage(val id: Long, val speaker: String, val content: String, val hasImage: Boolean)

internal data class MessageDeletionLabels(
    val title: String,
    val search: String,
    val clearSearch: String,
    val noMatches: String,
    val selectResults: String,
    val clearSelection: String,
    val image: String,
    val review: @Composable (Int) -> String,
    val confirm: String,
    val consequence: @Composable (Int) -> String,
    val delete: String,
    val back: String,
    val close: String,
)

@Composable
internal fun MessageDeletionDialog(
    messages: List<DeletableMessage>,
    labels: MessageDeletionLabels,
    busy: Boolean,
    error: String?,
    delete: (Set<Long>) -> Unit,
    close: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var selectedIds by rememberSaveable { mutableStateOf(arrayListOf<Long>()) }
    var confirming by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val positions = remember(messages) { messages.indices.reversed() }
    val ids = remember(messages) { messages.mapTo(mutableSetOf(), DeletableMessage::id) }
    val selected = remember(ids, selectedIds) { selectedIds.toSet().intersect(ids) }
    LaunchedEffect(confirming, selected.isEmpty(), busy) {
        if (confirming && selected.isEmpty() && !busy) close()
    }
    val bodies = remember(messages) { messages.map(DeletableMessage::content) }
    val term = query.trim()
    val matches = rememberChatMessageMatches(bodies, term)
    val matchedContent = remember(matches) { matches?.associateBy { it.messageIndex }.orEmpty() }
    val visible = remember(messages, positions, term, matches, matchedContent) {
        when {
            term.isEmpty() -> positions.toList()
            matches == null -> emptyList()
            else -> positions.filter { it in matchedContent || messages[it].speaker.contains(term, ignoreCase = true) }
        }
    }
    val waitingForMatches = matches == null && term.isNotEmpty()
    val list = rememberLazyListState()
    val dismiss = {
        if (!busy) {
            if (confirming) confirming = false else close()
        }
    }
    AlertDialog(
        onDismissRequest = dismiss,
        modifier = Modifier.widthIn(max = 540.dp).fillMaxWidth(0.92f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(if (confirming) labels.confirm else labels.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (confirming) {
                    Text(labels.consequence(selected.size))
                    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    error?.let {
                        Text(
                            it,
                            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                } else {
                    ConversationSearchField(query, {
                        query = it
                        list.requestScrollToItem(0)
                    }, labels.search, labels.clearSearch)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = {
                                selectedIds = ArrayList(selected + visible.map { messages[it].id })
                            },
                            enabled = visible.isNotEmpty() && visible.any { messages[it].id !in selected },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(labels.selectResults) }
                        TextButton(
                            onClick = { selectedIds = arrayListOf() },
                            enabled = selected.isNotEmpty(),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(labels.clearSelection) }
                    }
                    if (waitingForMatches) LinearProgressIndicator(Modifier.fillMaxWidth())
                    else if (visible.isEmpty()) {
                        Text(labels.noMatches, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    } else LazyColumn(
                        Modifier.weight(1f, fill = false).heightIn(max = 360.dp),
                        state = list,
                    ) {
                        items(visible, key = { messages[it].id }) { index ->
                            val message = messages[index]
                            val checked = message.id in selected
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    .toggleable(checked, role = Role.Checkbox, onValueChange = { value ->
                                        selectedIds = ArrayList(if (value) selected + message.id else selected - message.id)
                                    })
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(checked, onCheckedChange = null)
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(message.speaker, style = MaterialTheme.typography.labelMedium)
                                    val match = matchedContent[index]
                                    if (message.hasImage) Text(labels.image, style = MaterialTheme.typography.bodySmall)
                                    if (match != null) MessageSearchExcerpt(match)
                                    else if (message.content.isNotBlank()) {
                                        val excerpt = message.content.take(240).trimEnd { it.isHighSurrogate() }
                                        Text(
                                            excerpt + if (excerpt.length < message.content.length) "…" else "",
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (confirming) delete(selected)
                    else {
                        focus.clearFocus()
                        confirming = true
                    }
                },
                enabled = selected.isNotEmpty() && !busy,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(
                    if (confirming) labels.delete else labels.review(selected.size),
                    color = if (confirming && selected.isNotEmpty() && !busy) MaterialTheme.colorScheme.error
                    else Color.Unspecified,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = dismiss, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (confirming) labels.back else labels.close)
            }
        },
    )
}
