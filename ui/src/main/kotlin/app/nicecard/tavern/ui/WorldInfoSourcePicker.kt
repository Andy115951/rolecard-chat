package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.WorldInfoSource
import kotlinx.coroutines.CancellationException

internal data class WorldInfoSourceLabels(
    val copy: String,
    val search: String,
    val empty: String,
    val noMatches: String,
    val unavailable: String,
    val archived: String,
    val back: String,
    val replace: String,
    val confirmReplace: String,
    val replaceMessage: String,
)

@Composable
internal fun WorldInfoSourcePicker(
    labels: WorldInfoSourceLabels,
    clear: String,
    cancel: String,
    replacing: Boolean,
    saving: Boolean,
    error: String?,
    load: suspend () -> List<WorldInfoSource>,
    copy: (String) -> Unit,
    close: () -> Unit,
) {
    var search by rememberSaveable { mutableStateOf("") }
    var pendingSource by remember { mutableStateOf<WorldInfoSource?>(null) }
    val result by produceState<Result<List<WorldInfoSource>>?>(null) {
        value = try {
            Result.success(load())
        } catch (failure: Exception) {
            if (failure is CancellationException) throw failure
            Result.failure(failure)
        }
    }
    pendingSource?.let { source ->
        ConfirmRemovalDialog(
            itemName = source.title,
            heading = labels.confirmReplace,
            message = labels.replaceMessage,
            removeLabel = labels.replace,
            dismissLabel = cancel,
            onDismiss = { pendingSource = null },
            onRemove = {
                pendingSource = null
                copy(source.conversationId)
            },
        )
        return
    }
    val sources = result?.getOrNull()
    val query = search.trim()
    val matches = sources.orEmpty().filter {
        it.title.contains(query, ignoreCase = true) || it.worldName.contains(query, ignoreCase = true)
    }

    AlertDialog(
        onDismissRequest = { if (!saving) close() },
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.9f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(labels.copy) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (sources.orEmpty().size > 1 || search.isNotEmpty()) {
                    ConversationSearchField(search, { search = it }, labels.search, clear)
                }
                if (result == null || saving) LinearProgressIndicator(Modifier.fillMaxWidth())
                when {
                    result == null -> Unit
                    sources == null -> Text(labels.unavailable, color = MaterialTheme.colorScheme.error)
                    sources.isEmpty() -> Text(labels.empty, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    matches.isEmpty() -> Text(labels.noMatches, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else -> LazyColumn(Modifier.fillMaxWidth().heightIn(max = 240.dp)) {
                        items(matches, key = { it.conversationId }) { source ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(source.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            if (source.archived) "${source.worldName} · ${labels.archived}" else source.worldName,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                },
                                enabled = !saving,
                                modifier = Modifier.heightIn(min = 48.dp),
                                onClick = {
                                    if (replacing) pendingSource = source else copy(source.conversationId)
                                },
                            )
                        }
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = close, enabled = !saving, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(labels.back)
            }
        },
    )
}
