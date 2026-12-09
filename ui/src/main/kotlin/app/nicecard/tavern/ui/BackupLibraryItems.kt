package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.BasicAlertDialog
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.LibraryItemInventory
import app.nicecard.tavern.LibraryItemKind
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
    val category: @Composable (LibraryItemKind) -> String,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BackupLibraryItems(
    sourceId: String,
    labels: BackupLibraryItemLabels,
    load: suspend () -> LibraryItemInventory,
    close: () -> Unit,
) {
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
                                    Text(name.value.ifBlank { labels.unnamed }, Modifier.padding(vertical = 6.dp))
                                }
                            }
                        }
                    }
                }
                TextButton(
                    onClick = close,
                    modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp),
                ) { Text(labels.back) }
            }
        }
    }
}
