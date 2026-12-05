package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.nicecard.tavern.ModelCatalog

data class ModelCatalogLabels(
    val browse: String,
    val title: String,
    val loading: String,
    val search: String,
    val noMatches: String,
    val close: String,
)

@Composable
fun ModelCatalogPicker(
    labels: ModelCatalogLabels,
    enabled: Boolean,
    canOpen: () -> Boolean,
    load: suspend () -> ModelCatalog,
    failureText: @Composable (ModelCatalog.Failure) -> String,
    select: (String) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    TextButton(
        onClick = { if (canOpen()) open = true },
        enabled = enabled,
        modifier = Modifier.heightIn(min = 48.dp),
    ) {
        Text(labels.browse)
    }
    if (!open) return

    val catalog by produceState<ModelCatalog?>(initialValue = null) { value = load() }
    var search by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(labels.title) },
        text = {
            when (val result = catalog) {
                null -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(labels.loading, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
                is ModelCatalog.Failure -> Text(failureText(result), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                is ModelCatalog.Listed -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(labels.search) },
                        singleLine = true,
                    )
                    val matching = remember(result, search) { result.ids.filter { it.contains(search.trim(), ignoreCase = true) } }
                    if (matching.isEmpty()) Text(labels.noMatches)
                    else LazyColumn(Modifier.fillMaxWidth().heightIn(max = 256.dp)) {
                        items(matching, key = { it }) { id ->
                            DropdownMenuItem(
                                text = { Text(id, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                                onClick = { open = false; select(id) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { open = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.close) }
        },
    )
}
