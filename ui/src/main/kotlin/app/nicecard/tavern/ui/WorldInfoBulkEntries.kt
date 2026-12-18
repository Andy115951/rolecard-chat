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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.WorldInfoEntry

internal data class WorldInfoBulkLabels(
    val manage: String,
    val selectResults: String,
    val clearSelection: String,
    val enable: (Int) -> String,
    val disable: (Int) -> String,
    val outsideResults: (Int) -> String,
    val cannotEnable: String,
)

internal fun WorldInfoEntry.matchesWorldEntrySearch(query: String): Boolean =
    displayTitle().contains(query, ignoreCase = true) || details.content.contains(query, ignoreCase = true) ||
        details.keywords.any { it.contains(query, ignoreCase = true) } ||
        details.rules.matching.secondaryKeywords.any { it.contains(query, ignoreCase = true) }

@Composable
internal fun WorldInfoBulkEntriesDialog(
    entries: List<WorldInfoEntry>,
    initialSearch: String,
    labels: WorldInfoLabels,
    saving: Boolean,
    error: String?,
    close: () -> Unit,
    apply: (Set<String>, Boolean) -> Unit,
) {
    var search by rememberSaveable { mutableStateOf(initialSearch) }
    var selectedIds by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    val term = search.trim()
    val matching = remember(entries, term) { entries.filter { it.matchesWorldEntrySearch(term) } }
    val selected = remember(entries, selectedIds) {
        val ids = selectedIds.toSet()
        entries.filter { it.id in ids }
    }
    val selection = selected.mapTo(mutableSetOf(), WorldInfoEntry::id)
    val enable = selected.filterNot { it.details.enabled }.mapTo(mutableSetOf(), WorldInfoEntry::id)
    val disable = selected.filter { it.details.enabled }.mapTo(mutableSetOf(), WorldInfoEntry::id)
    val cannotEnable = selected.any { !it.details.enabled && !it.details.canEnable }
    val outside = selection.size - matching.count { it.id in selection }
    val focus = LocalFocusManager.current
    val bulk = labels.bulk

    AlertDialog(
        onDismissRequest = { if (!saving) close() },
        modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(0.94f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(bulk.manage) },
        text = {
            LazyColumn(Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                item(key = "search") {
                    ConversationSearchField(search, { search = it }, labels.search, labels.clear)
                }
                item(key = "selection") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = { selectedIds = ArrayList(selection + matching.map(WorldInfoEntry::id)) },
                            enabled = !saving && matching.any { it.id !in selection },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(bulk.selectResults) }
                        TextButton(
                            onClick = { selectedIds = arrayListOf() },
                            enabled = !saving && selection.isNotEmpty(),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(bulk.clearSelection) }
                    }
                }
                if (matching.isEmpty()) item(key = "empty") {
                    Text(if (entries.isEmpty()) labels.empty else labels.noMatches)
                }
                items(matching, key = { "entry:${it.id}" }) { entry ->
                    val checked = entry.id in selection
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .toggleable(checked, enabled = !saving, role = Role.Checkbox) { value ->
                                selectedIds = ArrayList(if (value) selection + entry.id else selection - entry.id)
                            }.padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked, onCheckedChange = null, enabled = !saving)
                        Column {
                            Text(entry.displayTitle(), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                if (entry.details.enabled) labels.entry.enabled else labels.entry.disabled,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                if (saving) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (outside > 0) Text(
                    bulk.outsideResults(outside),
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodySmall,
                )
                val message = error ?: bulk.cannotEnable.takeIf { cannotEnable }
                if (message != null) Text(
                    message, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                    TextButton(onClick = close, enabled = !saving, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(labels.source.back)
                    }
                    TextButton(
                        onClick = { focus.clearFocus(); apply(enable, true) },
                        enabled = !saving && enable.isNotEmpty() && !cannotEnable,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(bulk.enable(enable.size)) }
                    TextButton(
                        onClick = { focus.clearFocus(); apply(disable, false) },
                        enabled = !saving && disable.isNotEmpty(),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(bulk.disable(disable.size)) }
                }
            }
        },
    )
}
