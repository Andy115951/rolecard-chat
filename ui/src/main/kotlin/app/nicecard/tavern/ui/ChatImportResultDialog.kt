package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.ChatImportIssue
import app.nicecard.tavern.ChatImportResult

internal data class ChatImportResultLabels(
    val title: String,
    val summary: String?,
    val fileIssue: (ChatImportIssue) -> String,
    val unnamedFile: String,
    val close: String,
    val openChat: String,
    val viewChats: String,
    val chatsTitle: String,
    val emptyChats: String,
    val back: String,
)

@Composable
internal fun <T> ChatImportResultDialog(
    result: ChatImportResult<*>,
    labels: ChatImportResultLabels,
    chats: List<T>,
    enabled: Boolean,
    describe: @Composable (T) -> ChatPickerRow,
    search: ChatPickerSearch<T>,
    open: (T) -> Unit,
    dismiss: () -> Unit,
) {
    var viewingChats by rememberSaveable { mutableStateOf(false) }
    val allImported = result.added > 1 && result.failures.isEmpty()
    if (allImported || viewingChats) {
        ChatPickerDialog(
            title = labels.chatsTitle,
            chats = chats,
            enabled = enabled,
            loading = !enabled && chats.isEmpty(),
            empty = labels.emptyChats,
            describe = describe,
            closeLabel = if (allImported) labels.close else labels.back,
            close = if (allImported) dismiss else ({ viewingChats = false }),
            open = open,
            search = search,
        )
        return
    }
    val singleImport = result.added == 1
    val onlyChat = chats.singleOrNull().takeIf { singleImport }
    val hasChatAction = chats.isNotEmpty() || (!enabled && result.added > 0)
    AlertDialog(
        onDismissRequest = dismiss,
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.9f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(labels.title) },
        text = {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                labels.summary?.let { summary -> item { Text(summary) } }
                if (onlyChat != null) {
                    item {
                        val chat = describe(onlyChat)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                chat.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            chat.detail?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                }
                items(result.failures) { failure ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            failure.filename?.takeIf(String::isNotBlank) ?: labels.unnamedFile,
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(labels.fileIssue(failure.issue), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            if (hasChatAction) Button(
                onClick = {
                    if (onlyChat != null) open(onlyChat) else viewingChats = true
                },
                enabled = enabled && chats.isNotEmpty(),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(if (singleImport) labels.openChat else labels.viewChats) }
            else TextButton(onClick = dismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.close) }
        },
        dismissButton = if (hasChatAction) ({
            TextButton(onClick = dismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.close) }
        }) else null,
    )
}
