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
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.LibraryItemInventory
import app.nicecard.tavern.LibraryItemKind
import app.nicecard.tavern.LibraryItemPosition
import app.nicecard.tavern.LibraryItemRestoreSelection
import kotlinx.coroutines.CancellationException

internal data class BackupLibraryItemLabels(
    val title: String,
    val search: String,
    val clear: String,
    val noMatches: String,
    val unnamed: String,
    val loading: String,
    val failure: String,
    val back: String,
    val action: @Composable (Int) -> String,
    val category: @Composable (LibraryItemKind) -> String,
    val exportAction: (@Composable (Int) -> String)? = null,
    val exportNotice: String? = null,
)

private val ItemSelectionSaver = listSaver<Set<LibraryItemPosition>, String>(
    save = { selected -> selected.map { "${it.kind.name}:${it.index}" } },
    restore = { saved ->
        saved.mapTo(mutableSetOf()) {
            LibraryItemPosition(LibraryItemKind.valueOf(it.substringBefore(':')), it.substringAfter(':').toInt())
        }
    },
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BackupLibraryItems(
    sourceId: String,
    labels: BackupLibraryItemLabels,
    load: suspend () -> LibraryItemInventory,
    restore: (LibraryItemRestoreSelection) -> Unit,
    close: () -> Unit,
    initialSelection: Set<LibraryItemPosition> = emptySet(),
    export: ((LibraryItemRestoreSelection) -> Unit)? = null,
) {
    var selected by rememberSaveable(sourceId, stateSaver = ItemSelectionSaver) { mutableStateOf(initialSelection) }
    var query by rememberSaveable(sourceId) { mutableStateOf("") }
    val result by produceState<Result<LibraryItemInventory>?>(null, sourceId) {
        value = try {
            Result.success(load())
        } catch (failure: Exception) {
            if (failure is CancellationException) throw failure
            Result.failure(failure)
        }
    }
    val inventory = result?.getOrNull()
    val filtered = remember(inventory, query, labels.unnamed) {
        val term = query.trim()
        inventory?.names.orEmpty().mapValues { (_, names) ->
            names.withIndex().filter { it.value.ifBlank { labels.unnamed }.contains(term, ignoreCase = true) }
                .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.value })
        }.filterValues { it.isNotEmpty() }
    }
    BasicAlertDialog(
        onDismissRequest = close,
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.9f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(
                Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(labels.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                when {
                    result == null -> {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text(labels.loading, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    }
                    inventory == null -> Text(
                        labels.failure,
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        color = MaterialTheme.colorScheme.error,
                    )
                    else -> {
                        ConversationSearchField(query, { query = it }, labels.search, labels.clear)
                        if (filtered.isEmpty()) {
                            Text(labels.noMatches, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                        } else LazyColumn(Modifier.weight(1f, fill = false).fillMaxWidth().heightIn(max = 380.dp)) {
                            for ((kind, names) in filtered) {
                                item(key = kind.name) {
                                    Text(
                                        labels.category(kind),
                                        Modifier.padding(top = 8.dp, bottom = 4.dp).semantics { heading() },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                items(names, key = { "${kind.name}-${it.index}" }) { name ->
                                    val position = LibraryItemPosition(kind, name.index)
                                    val checked = position in selected
                                    Row(
                                        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
                                            value = checked,
                                            role = Role.Checkbox,
                                            onValueChange = { select ->
                                                selected = if (select) selected + position else selected - position
                                            },
                                        ),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Checkbox(checked = checked, onCheckedChange = null)
                                        Text(name.value.ifBlank { labels.unnamed }, Modifier.padding(vertical = 8.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                if (inventory != null && export != null) labels.exportNotice?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                ) {
                    TextButton(onClick = close, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.back) }
                    if (inventory != null && export != null && labels.exportAction != null) TextButton(
                        onClick = { export(LibraryItemRestoreSelection(sourceId, selected, inventory.sourceHash)) },
                        enabled = selected.isNotEmpty(),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(labels.exportAction.invoke(selected.size)) }
                    if (inventory != null) Button(
                        onClick = { restore(LibraryItemRestoreSelection(sourceId, selected, inventory.sourceHash)) },
                        enabled = selected.isNotEmpty(),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(labels.action(selected.size)) }
                }
            }
        }
    }
}
