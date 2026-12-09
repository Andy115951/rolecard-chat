package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.nicecard.tavern.ModelCatalog

internal data class ModelCatalogLabels(
    val browse: String,
    val title: String,
    val loading: String,
    val search: String,
    val clearSearch: String,
    val noMatches: String,
    val close: String,
)

internal data class ModelCatalogBatch(
    val title: String,
    val start: String,
    val save: (Int) -> String,
    val alreadySaved: String,
    val savedIds: Set<String>,
    val notice: String?,
    val error: String?,
    val onSave: (List<String>) -> Unit,
)

@Composable
internal fun ModelCatalogPicker(
    labels: ModelCatalogLabels,
    enabled: Boolean,
    canOpen: () -> Boolean,
    load: suspend () -> ModelCatalog,
    failureText: @Composable (ModelCatalog.Failure) -> String,
    select: (String) -> Unit,
    batch: ModelCatalogBatch? = null,
) {
    var open by remember { mutableStateOf(false) }
    TextButton(
        onClick = { if (canOpen()) open = true },
        enabled = enabled,
        modifier = Modifier.heightIn(min = 48.dp),
    ) { Text(labels.browse) }
    if (!open) return

    val catalog by produceState<ModelCatalog?>(initialValue = null) { value = load() }
    var search by remember { mutableStateOf("") }
    var multiple by remember { mutableStateOf(false) }
    var checked by remember { mutableStateOf(emptySet<String>()) }
    var attemptedSave by remember { mutableStateOf(false) }
    val result = catalog
    val canStartBatch = batch != null && result is ModelCatalog.Listed && result.ids.any { it !in batch.savedIds }
    val saving = multiple && !enabled
    val selected = if (batch == null) emptyList() else checked.filterNot(batch.savedIds::contains)
    val close: () -> Unit = { if (!saving) open = false }
    val closeButton: @Composable () -> Unit = {
        TextButton(onClick = close, enabled = !saving, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.close) }
    }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(if (multiple && batch != null) batch.title else labels.title) },
        text = {
            when (result) {
                null -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(labels.loading, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
                is ModelCatalog.Failure -> Text(failureText(result), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                is ModelCatalog.Listed -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (saving) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (multiple && batch != null) {
                        batch.notice?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        batch.error?.takeIf { attemptedSave }?.let {
                            Text(
                                it,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                    ConversationSearchField(search, { search = it }, labels.search, labels.clearSearch, enabled = enabled)
                    val matching = remember(result, search) {
                        val query = search.trim()
                        result.ids.filter { it.contains(query, ignoreCase = true) }
                    }
                    if (matching.isEmpty()) Text(labels.noMatches)
                    else LazyColumn(Modifier.fillMaxWidth().heightIn(max = 256.dp).weight(1f, fill = false)) {
                        items(matching, key = { it }) { id ->
                            if (multiple && batch != null) {
                                val saved = id in batch.savedIds
                                Row(
                                    Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                        .toggleable(
                                            value = id in checked || saved,
                                            enabled = enabled && !saved,
                                            role = Role.Checkbox,
                                            onValueChange = { choose -> checked = if (choose) checked + id else checked - id },
                                        ).padding(horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Checkbox(checked = id in checked || saved, onCheckedChange = null, enabled = enabled && !saved)
                                    Text(id, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    if (saved) Text(batch.alreadySaved, style = MaterialTheme.typography.labelSmall)
                                }
                            } else DropdownMenuItem(
                                text = { Text(id, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                                enabled = enabled,
                                onClick = { open = false; select(id) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                }
            }
        },
        dismissButton = closeButton.takeIf { multiple || canStartBatch },
        confirmButton = {
            when {
                multiple && batch != null -> Button(
                    onClick = { attemptedSave = true; batch.onSave(selected) },
                    enabled = enabled && selected.isNotEmpty(),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(batch.save(selected.size)) }
                canStartBatch -> TextButton(
                    onClick = { multiple = true },
                    enabled = enabled,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(batch.start) }
                else -> closeButton()
            }
        },
    )
}
