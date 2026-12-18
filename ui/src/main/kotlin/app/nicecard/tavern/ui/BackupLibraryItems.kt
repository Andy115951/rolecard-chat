package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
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
    val allTypes: String,
    val selectAllResults: String,
    val clearSelection: String,
    val selectedOutsideResults: @Composable (Int) -> String,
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
    var type by rememberSaveable(sourceId) { mutableStateOf<LibraryItemKind?>(null) }
    val listState = rememberLazyListState()
    val focus = LocalFocusManager.current
    val result by produceState<Result<LibraryItemInventory>?>(null, sourceId) {
        value = try {
            Result.success(load())
        } catch (failure: Exception) {
            if (failure is CancellationException) throw failure
            Result.failure(failure)
        }
    }
    val inventory = result?.getOrNull()
    val types = remember(inventory) { inventory?.names.orEmpty().filterValues { it.isNotEmpty() }.keys }
    val filtered = remember(inventory, query, type, labels.unnamed) {
        val term = query.trim()
        inventory?.names.orEmpty().filterKeys { type == null || it == type }.mapValues { (_, names) ->
            names.withIndex().filter { it.value.ifBlank { labels.unnamed }.contains(term, ignoreCase = true) }
                .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.value })
        }.filterValues { it.isNotEmpty() }
    }
    val visiblePositions = remember(filtered) {
        buildSet {
            for ((kind, names) in filtered) {
                for (name in names) add(LibraryItemPosition(kind, name.index))
            }
        }
    }
    val selectedOutside = selected.count { it !in visiblePositions }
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
                        ConversationSearchField(query, {
                            query = it
                            listState.requestScrollToItem(0)
                        }, labels.search, labels.clear)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (types.size > 1) LibraryItemTypeFilter(types, type, labels) {
                                type = it
                                listState.requestScrollToItem(0)
                            }
                            TextButton(
                                onClick = {
                                    focus.clearFocus()
                                    selected = selected + visiblePositions
                                },
                                enabled = !selected.containsAll(visiblePositions),
                            ) { Text(labels.selectAllResults) }
                            if (selected.isNotEmpty()) TextButton(
                                onClick = {
                                    focus.clearFocus()
                                    selected = emptySet()
                                },
                            ) { Text(labels.clearSelection) }
                        }
                        if (selectedOutside > 0) Text(
                            labels.selectedOutsideResults(selectedOutside),
                            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (filtered.isEmpty()) {
                            Text(labels.noMatches, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                        } else LazyColumn(
                            Modifier.weight(1f, fill = false).fillMaxWidth().heightIn(max = 380.dp),
                            state = listState,
                        ) {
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

@Composable
private fun LibraryItemTypeFilter(
    types: Set<LibraryItemKind>,
    current: LibraryItemKind?,
    labels: BackupLibraryItemLabels,
    onSelect: (LibraryItemKind?) -> Unit,
) {
    val focus = LocalFocusManager.current
    var open by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = current != null,
            onClick = {
                focus.clearFocus()
                open = true
            },
            label = { Text(current?.let { labels.category(it) } ?: labels.allTypes) },
            modifier = Modifier.heightIn(min = 48.dp),
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            for (type in listOf(null) + types) {
                DropdownMenuItem(
                    text = { Text(type?.let { labels.category(it) } ?: labels.allTypes) },
                    leadingIcon = { RadioButton(selected = type == current, onClick = null) },
                    onClick = {
                        open = false
                        onSelect(type)
                    },
                    modifier = Modifier.heightIn(min = 48.dp).semantics { selected = type == current },
                )
            }
        }
    }
}
