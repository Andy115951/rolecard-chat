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
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import java.text.DateFormat

internal data class ChatSelectionItem(
    val id: String,
    val title: String,
    val updatedAt: Long,
    val archived: Boolean,
    val group: String? = null,
    val messageCount: Int? = null,
    val lastMessage: String? = null,
)

internal data class ChatSelectionLabels(
    val title: String,
    val search: String,
    val clear: String,
    val noMatches: String,
    val archived: String,
    val action: @Composable (Int) -> String,
    val close: String,
    val detail: String? = null,
    val selectResults: String? = null,
    val clearSelection: String? = null,
    val searchTitlesOrGroups: String? = null,
    val onlyArchived: String? = null,
    val selectedOutsideResults: (@Composable (Int) -> String)? = null,
    val messageCount: (@Composable (Int) -> String)? = null,
    val preview: String? = null,
    val previewDescription: ((String) -> String)? = null,
    val alternateAction: (@Composable (Int) -> String)? = null,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChatSelectionDialog(
    chats: List<ChatSelectionItem>,
    labels: ChatSelectionLabels,
    applySelection: (List<String>) -> Unit,
    close: () -> Unit,
    busy: Boolean = false,
    error: String? = null,
    loading: String? = null,
    visible: Boolean = true,
    openPreview: ((ChatSelectionItem) -> Unit)? = null,
    applyAlternateSelection: ((List<String>) -> Unit)? = null,
) {
    var selectedIds by rememberSaveable(stateSaver = chatIdListSaver) { mutableStateOf(emptyList<String>()) }
    var query by rememberSaveable { mutableStateOf("") }
    var archivedOnly by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()
    if (!visible) return
    val term = query.trim()
    val searchTitlesOrGroups = remember(chats, labels.searchTitlesOrGroups) {
        labels.searchTitlesOrGroups?.takeIf { chats.any { it.group != null } }
    }
    val archiveFilter = remember(chats, labels.onlyArchived) {
        labels.onlyArchived?.takeIf { chats.any { it.archived } && chats.any { !it.archived } }
    }
    val filterArchived = archiveFilter != null && archivedOnly
    val searchGroups = searchTitlesOrGroups != null
    val visibleChats = remember(chats, term, filterArchived, searchGroups) {
        chats.filter { chat ->
            val matchingTitle = chat.title.contains(term, ignoreCase = true)
            val matchingGroup = searchGroups && chat.group?.contains(term, ignoreCase = true) == true
            (!filterArchived || chat.archived) && (matchingTitle || matchingGroup)
        }
    }
    val selected = remember(chats, selectedIds) { selectedIds.toSet().intersect(chats.map { it.id }.toSet()) }
    val selectedOutsideResults = remember(visibleChats, selected) {
        selected.size - visibleChats.count { it.id in selected }
    }
    val dates = remember(labels.title) { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
    BasicAlertDialog(
        onDismissRequest = { if (!busy) close() },
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.92f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val focus = LocalFocusManager.current
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    labels.title,
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                )
                if (busy || loading != null) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (loading != null) Text(loading, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                error?.let {
                    Text(
                        it,
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (loading == null && (error == null || chats.isNotEmpty())) LazyColumn(
                    modifier = Modifier.weight(1f, fill = false).fillMaxWidth().heightIn(max = 360.dp),
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    labels.detail?.let { detail ->
                        item { Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    item {
                        ConversationSearchField(
                            query, { query = it }, searchTitlesOrGroups ?: labels.search, labels.clear,
                            onSearch = if (LocalMobileSheet.current == null) null else ({ focus.clearFocus() }),
                        )
                    }
                    val selectResults = labels.selectResults?.takeIf { visibleChats.isNotEmpty() }
                    val clearSelection = labels.clearSelection
                    if (archiveFilter != null || selectResults != null || clearSelection != null) item {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (archiveFilter != null) FilterChip(
                                selected = archivedOnly,
                                onClick = { archivedOnly = !archivedOnly },
                                label = { Text(archiveFilter) },
                                enabled = !busy,
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                            if (selectResults != null) TextButton(
                                onClick = { selectedIds = ArrayList(selected + visibleChats.map { it.id }) },
                                enabled = !busy && visibleChats.any { it.id !in selected },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) { Text(selectResults) }
                            if (clearSelection != null) TextButton(
                                onClick = { selectedIds = emptyList() },
                                enabled = !busy && selected.isNotEmpty(),
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) { Text(clearSelection) }
                        }
                    }
                    labels.selectedOutsideResults?.takeIf { selectedOutsideResults > 0 }?.let { describe ->
                        item {
                            Text(
                                describe(selectedOutsideResults),
                                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (visibleChats.isEmpty()) item { Text(labels.noMatches) }
                    items(visibleChats, key = { it.id }) { chat ->
                        val checked = chat.id in selected
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Row(
                                Modifier.weight(1f).heightIn(min = 48.dp)
                                    .toggleable(checked, enabled = !busy, role = Role.Checkbox, onValueChange = { value ->
                                        selectedIds = ArrayList(if (value) selected + chat.id else selected - chat.id)
                                    })
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Checkbox(checked = checked, onCheckedChange = null, enabled = !busy)
                                Column {
                                    Text(chat.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    val date = dates.format(chat.updatedAt)
                                    val count = chat.messageCount?.let { labels.messageCount?.invoke(it) }
                                    Text(
                                        listOfNotNull(date, count, labels.archived.takeIf { chat.archived }, chat.group).joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    chat.lastMessage?.let { message ->
                                        Text(
                                            message,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            if (openPreview != null && labels.preview != null) {
                                val description = labels.previewDescription?.invoke(chat.title) ?: labels.preview
                                TextButton(
                                    onClick = {
                                        focus.clearFocus()
                                        openPreview(chat)
                                    },
                                    enabled = !busy,
                                    modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = description },
                                ) { Text(labels.preview) }
                            }
                        }
                    }
                }
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                ) {
                    TextButton(onClick = close, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(labels.close)
                    }
                    if (applyAlternateSelection != null && labels.alternateAction != null) TextButton(
                        onClick = { applyAlternateSelection(selected.toList()) },
                        enabled = !busy && loading == null && selected.isNotEmpty(),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(labels.alternateAction.invoke(selected.size)) }
                    TextButton(
                        onClick = { applySelection(selected.toList()) },
                        enabled = !busy && loading == null && selected.isNotEmpty(),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(labels.action(selected.size)) }
                }
            }
        }
    }
}
