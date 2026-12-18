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
import androidx.compose.material3.FilterChip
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

internal data class SelectableMessage(
    val id: Long,
    val speaker: String,
    val content: String,
    val hasImage: Boolean,
    val excludedFromContext: Boolean,
)

internal data class MessageSelectionLabels(
    val search: String,
    val clearSearch: String,
    val noMatches: String,
    val selectResults: String,
    val clearSelection: String,
    val image: String,
    val back: String,
    val close: String,
)

internal sealed interface MessageSelectionAction {
    val title: String

    data class Delete(
        override val title: String,
        val review: @Composable (Int) -> String,
        val confirm: String,
        val consequence: @Composable (Int) -> String,
        val deleteLabel: String,
        val delete: (Set<Long>) -> Unit,
    ) : MessageSelectionAction

    data class Context(
        override val title: String,
        val hint: String,
        val onlyExcluded: String,
        val excluded: String,
        val excludeSelected: @Composable (Int) -> String,
        val includeSelected: @Composable (Int) -> String,
        val update: (Set<Long>, Boolean, () -> Unit) -> Unit,
    ) : MessageSelectionAction
}

@Composable
internal fun MessageSelectionDialog(
    messages: List<SelectableMessage>,
    labels: MessageSelectionLabels,
    action: MessageSelectionAction,
    busy: Boolean,
    error: String?,
    close: () -> Unit,
) {
    val deletion = action as? MessageSelectionAction.Delete
    val context = action as? MessageSelectionAction.Context
    var query by rememberSaveable { mutableStateOf("") }
    var selectedIds by rememberSaveable { mutableStateOf(arrayListOf<Long>()) }
    var confirming by rememberSaveable { mutableStateOf(false) }
    var onlyExcluded by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val positions = remember(messages, onlyExcluded) {
        messages.indices.reversed().filter { !onlyExcluded || messages[it].excludedFromContext }
    }
    val ids = remember(messages) { messages.mapTo(mutableSetOf(), SelectableMessage::id) }
    val selected = remember(ids, selectedIds) { selectedIds.toSet().intersect(ids) }
    LaunchedEffect(confirming, selected.isEmpty(), busy) {
        if (confirming && selected.isEmpty() && !busy) close()
    }
    val bodies = remember(messages) { messages.map(SelectableMessage::content) }
    val term = query.trim()
    val matches = rememberChatMessageMatches(bodies, term)
    val matchedContent = remember(matches) { matches?.associateBy { it.messageIndex }.orEmpty() }
    val visible = remember(messages, positions, term, matches, matchedContent) {
        when {
            term.isEmpty() -> positions
            matches == null -> emptyList()
            else -> positions.filter { it in matchedContent || messages[it].speaker.contains(term, ignoreCase = true) }
        }
    }
    val waitingForMatches = matches == null && term.isNotEmpty()
    val list = rememberLazyListState()
    val excluded = remember(messages) {
        messages.asSequence().filter(SelectableMessage::excludedFromContext).map(SelectableMessage::id).toSet()
    }
    val dismiss = {
        if (!busy) {
            if (confirming) confirming = false else close()
        }
    }
    AlertDialog(
        onDismissRequest = dismiss,
        modifier = Modifier.widthIn(max = 540.dp).fillMaxWidth(0.92f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(deletion?.confirm?.takeIf { confirming } ?: action.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (confirming && deletion != null) {
                    Text(deletion.consequence(selected.size))
                } else {
                    context?.let { Text(it.hint) }
                    ConversationSearchField(query, {
                        query = it
                        list.requestScrollToItem(0)
                    }, labels.search, labels.clearSearch, enabled = !busy)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        context?.let {
                            FilterChip(
                                selected = onlyExcluded,
                                onClick = {
                                    onlyExcluded = !onlyExcluded
                                    list.requestScrollToItem(0)
                                },
                                label = { Text(it.onlyExcluded) },
                                enabled = !busy,
                            )
                        }
                        TextButton(
                            onClick = {
                                selectedIds = ArrayList(selected + visible.map { messages[it].id })
                            },
                            enabled = !busy && visible.any { messages[it].id !in selected },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(labels.selectResults) }
                        TextButton(
                            onClick = { selectedIds = arrayListOf() },
                            enabled = !busy && selected.isNotEmpty(),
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
                                    .toggleable(checked, enabled = !busy, role = Role.Checkbox, onValueChange = { value ->
                                        selectedIds = ArrayList(if (value) selected + message.id else selected - message.id)
                                    })
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(checked, onCheckedChange = null)
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(message.speaker, style = MaterialTheme.typography.labelMedium)
                                    if (context != null && message.excludedFromContext) {
                                        Text(context.excluded, style = MaterialTheme.typography.labelSmall)
                                    }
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
                if (busy && !waitingForMatches) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (confirming || context != null) error?.let {
                    Text(
                        it,
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            when (action) {
                is MessageSelectionAction.Delete -> TextButton(
                    onClick = {
                        if (confirming) action.delete(selected)
                        else {
                            focus.clearFocus()
                            confirming = true
                        }
                    },
                    enabled = selected.isNotEmpty() && !busy,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        if (confirming) action.deleteLabel else action.review(selected.size),
                        color = if (confirming && selected.isNotEmpty() && !busy) MaterialTheme.colorScheme.error
                        else Color.Unspecified,
                    )
                }
                is MessageSelectionAction.Context -> {
                    val toExclude = selected - excluded
                    val toInclude = selected.intersect(excluded)
                    val saved = { selectedIds = arrayListOf<Long>() }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                        TextButton(
                            onClick = {
                                focus.clearFocus()
                                action.update(toExclude, true, saved)
                            },
                            enabled = toExclude.isNotEmpty() && !busy,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(action.excludeSelected(toExclude.size)) }
                        TextButton(
                            onClick = {
                                focus.clearFocus()
                                action.update(toInclude, false, saved)
                            },
                            enabled = toInclude.isNotEmpty() && !busy,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(action.includeSelected(toInclude.size)) }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = dismiss, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (confirming) labels.back else labels.close)
            }
        },
    )
}
