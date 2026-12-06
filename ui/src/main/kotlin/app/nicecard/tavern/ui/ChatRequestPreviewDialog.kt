package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.ChatPreviewAction
import app.nicecard.tavern.ChatRequestPreview
import app.nicecard.tavern.LoreActivation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class ChatRequestPreviewLabels(
    val title: String,
    val action: @Composable (ChatPreviewAction) -> String,
    val role: @Composable (String) -> String,
    val worldInfo: @Composable (count: Int, expanded: Boolean) -> String,
    val noWorldInfo: String,
    val cardWorldInfo: String,
    val attachedWorldInfo: String,
    val untitledEntry: String,
    val activation: @Composable (LoreActivation) -> String,
    val close: String,
)

@Composable
internal fun ChatRequestPreviewDialog(
    labels: ChatRequestPreviewLabels,
    load: () -> ChatRequestPreview,
    close: () -> Unit,
) {
    var worldInfoExpanded by remember { mutableStateOf(false) }
    val preview by produceState<ChatRequestPreview?>(null) {
        value = withContext(Dispatchers.Default) { load() }
    }
    AlertDialog(
        onDismissRequest = close,
        modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(0.92f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(labels.title) },
        text = {
            val data = preview
            if (data == null) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            } else {
                LazyColumn(Modifier.heightIn(max = 480.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    item { Text(labels.action(data.action), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    val entries = data.worldInfo
                    if (entries != null) {
                        if (entries.isEmpty()) {
                            item { Text(labels.noWorldInfo, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        } else {
                            item {
                                TextButton(
                                    onClick = { worldInfoExpanded = !worldInfoExpanded },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text(labels.worldInfo(entries.size, worldInfoExpanded))
                                }
                            }
                            if (worldInfoExpanded) {
                                items(entries) { entry ->
                                    val source = if (entry.fromCard) labels.cardWorldInfo
                                    else data.worldInfoName ?: labels.attachedWorldInfo
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            entry.title.ifBlank { labels.untitledEntry },
                                            style = MaterialTheme.typography.titleSmall,
                                        )
                                        Text(
                                            "$source · ${labels.activation(entry.activation)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    items(data.messages) { message ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                labels.role(message.role), Modifier.semantics { heading() },
                                style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
                            )
                            SelectionContainer { Text(message.content, style = MaterialTheme.typography.bodyMedium) }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = close, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.close) }
        },
    )
}
