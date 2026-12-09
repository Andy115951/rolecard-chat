package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.nicecard.tavern.OpeningTemplateSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.util.UUID

internal data class OpeningTemplateLabels(
    val title: String,
    val empty: String,
    val close: String,
    val start: (String) -> String,
    val remove: String,
    val removeTitle: String,
    val removeMessage: String,
    val loadError: String,
    val removeError: String,
)

@Composable
internal fun OpeningTemplatesDialog(
    labels: OpeningTemplateLabels,
    busy: Boolean,
    launchError: String?,
    load: suspend () -> List<OpeningTemplateSummary>,
    remove: suspend (UUID) -> Unit,
    start: (UUID) -> Unit,
    close: () -> Unit,
) {
    var revision by remember { mutableIntStateOf(0) }
    var removing by remember { mutableStateOf(false) }
    var removeFailed by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<OpeningTemplateSummary?>(null) }
    val scope = rememberCoroutineScope()
    val loaded by produceState<Result<List<OpeningTemplateSummary>>?>(null, revision) {
        value = try {
            Result.success(load())
        } catch (failure: Exception) {
            if (failure is CancellationException) throw failure
            Result.failure(failure)
        }
    }
    val locked = busy || removing
    AlertDialog(
        onDismissRequest = { if (!locked) close() },
        title = { Text(labels.title) },
        text = {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 340.dp)) {
                if (locked || loaded == null) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                val error = when {
                    loaded?.isFailure == true -> labels.loadError
                    removeFailed -> labels.removeError
                    else -> launchError
                }
                if (error != null) item { Text(error, color = MaterialTheme.colorScheme.error) }
                val templates = loaded?.getOrNull()
                if (templates?.isEmpty() == true) item { Text(labels.empty) }
                items(templates.orEmpty(), key = { it.id.toString() }) { template ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            onClick = { removeFailed = false; start(template.id) },
                            enabled = !locked,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) { Text(labels.start(template.name), maxLines = 2, overflow = TextOverflow.Ellipsis) }
                        TextButton(
                            onClick = { pending = template },
                            enabled = !locked,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(labels.remove) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = close, enabled = !locked) { Text(labels.close) } },
    )
    pending?.let { template ->
        ConfirmRemovalDialog(
            itemName = template.name,
            heading = labels.removeTitle,
            message = labels.removeMessage,
            removeLabel = labels.remove,
            dismissLabel = labels.close,
            onDismiss = { pending = null },
            onRemove = {
                pending = null
                removing = true
                removeFailed = false
                scope.launch {
                    try {
                        remove(template.id)
                        revision++
                    } catch (failure: Exception) {
                        if (failure is CancellationException) throw failure
                        removeFailed = true
                    } finally {
                        removing = false
                    }
                }
            },
        )
    }
}
