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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import java.text.DateFormat

internal data class LibraryExportChat(val id: String, val title: String, val updatedAt: Long, val archived: Boolean)

internal data class LibraryExportLabels(
    val title: String,
    val choose: String,
    val full: String,
    val selected: @Composable (Int) -> String,
    val search: String,
    val clear: String,
    val noMatches: String,
    val archived: String,
    val cancel: String,
    val back: String,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LibraryExportDialog(
    chats: List<LibraryExportChat>,
    labels: LibraryExportLabels,
    export: (List<String>?) -> Unit,
    close: () -> Unit,
) {
    var choosingChats by rememberSaveable { mutableStateOf(false) }
    var selectedIds by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var query by rememberSaveable { mutableStateOf("") }

    if (!choosingChats) {
        AlertDialog(
            onDismissRequest = close,
            title = { Text(labels.title) },
            text = {
                Column {
                    TextButton(
                        onClick = { export(null) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text(labels.full) }
                    TextButton(
                        onClick = { choosingChats = true },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text(labels.choose) }
                }
            },
            confirmButton = {
                TextButton(onClick = close, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.cancel) }
            },
        )
        return
    }

    val term = query.trim()
    val visibleChats = remember(chats, term) { chats.filter { it.title.contains(term, ignoreCase = true) } }
    val selected = remember(chats, selectedIds) { selectedIds.toSet().intersect(chats.map { it.id }.toSet()) }
    val dates = remember(labels.title) { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
    BasicAlertDialog(
        onDismissRequest = { choosingChats = false },
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.92f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    labels.choose,
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                )
                LazyColumn(
                    modifier = Modifier.weight(1f, fill = false).fillMaxWidth().heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    item {
                        ConversationSearchField(query, { query = it }, labels.search, labels.clear)
                    }
                    if (visibleChats.isEmpty()) item { Text(labels.noMatches) }
                    items(visibleChats, key = { it.id }) { chat ->
                        val checked = chat.id in selected
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .toggleable(checked, role = Role.Checkbox, onValueChange = { value ->
                                    selectedIds = ArrayList(if (value) selected + chat.id else selected - chat.id)
                                })
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Checkbox(checked = checked, onCheckedChange = null)
                            Column {
                                Text(chat.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                val date = dates.format(chat.updatedAt)
                                Text(
                                    if (chat.archived) "$date · ${labels.archived}" else date,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                ) {
                    TextButton(onClick = { choosingChats = false }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(labels.back)
                    }
                    TextButton(
                        onClick = { export(selected.toList()) },
                        enabled = selected.isNotEmpty(),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(labels.selected(selected.size)) }
                }
            }
        }
    }
}
