package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.ChatPreviewAction
import app.nicecard.tavern.ChatImage
import app.nicecard.tavern.ChatRequestPreview
import app.nicecard.tavern.RequestPreviewSource
import app.nicecard.tavern.LoreActivation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class ChatRequestPreviewLabels(
    val title: String,
    val action: @Composable (ChatPreviewAction) -> String,
    val role: @Composable (String) -> String,
    val worldInfo: @Composable (count: Int, expanded: Boolean) -> String,
    val noWorldInfo: String,
    val skippedByLoreBudget: @Composable (Int) -> String,
    val cardWorldInfo: String,
    val attachedWorldInfo: String,
    val untitledEntry: String,
    val activation: @Composable (LoreActivation) -> String,
    val historyLimit: @Composable (Int) -> String,
    val omittedHistory: @Composable (Int) -> String,
    val excludedHistory: @Composable (Int) -> String,
    val shortenedHistory: String,
    val oversizedLatest: String,
    val adjustHistory: String,
    val manageContext: String,
    val unavailable: String,
    val close: String,
    val send: String,
    val keepsDraft: String,
)

@Composable
internal fun <Chat> ChatRequestPreviewDialog(
    labels: ChatRequestPreviewLabels,
    actions: List<ChatPreviewAction>,
    visible: Boolean,
    source: RequestPreviewSource<Chat>,
    load: suspend (ChatPreviewAction) -> ChatRequestPreview,
    close: () -> Unit,
    submit: ((ChatPreviewAction, RequestPreviewSource<Chat>) -> Unit)?,
    adjustHistory: () -> Unit,
    manageContext: (() -> Unit)?,
    imagePreview: @Composable (ChatImage) -> Unit,
) {
    if (actions.isEmpty()) return
    var selection by rememberSaveable { mutableStateOf(actions.first()) }
    if (!visible) return
    val selected = selection.takeIf { it in actions } ?: actions.first()
    val revision = remember(source) { Any() }
    val preview by key(selected, revision) {
        // Drop the previous result when any input to the request changes.
        produceState<Result<ChatRequestPreview>?>(null) {
            value = try {
                Result.success(withContext(Dispatchers.Default) { load(selected) })
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Result.failure(error)
            }
        }
    }
    val data = preview?.getOrNull()
    val keepsDraft = selected != ChatPreviewAction.Send && (source.draft.isNotBlank() || source.images.isNotEmpty())
    val closeButton: @Composable () -> Unit = {
        TextButton(onClick = close, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.close) }
    }
    AlertDialog(
        onDismissRequest = close,
        modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(0.92f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(labels.title) },
        text = {
            key(selected) {
                var worldInfoExpanded by remember { mutableStateOf(false) }
                LazyColumn(Modifier.heightIn(max = 480.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            PreviewActionPicker(actions, selected, labels.action) { selection = it }
                            if (keepsDraft) Text(
                                labels.keepsDraft,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    if (data == null) {
                        item {
                            if (preview == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                            else Text(labels.unavailable, color = MaterialTheme.colorScheme.error)
                        }
                        return@LazyColumn
                    }
                    item {
                        val history = data.history
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(labels.historyLimit(history.characterLimit), style = MaterialTheme.typography.titleSmall)
                            if (history.omittedByLimit > 0) Text(labels.omittedHistory(history.omittedByLimit))
                            if (history.shortenedOldest) Text(labels.shortenedHistory)
                            if (history.latestExceedsLimit) Text(labels.oversizedLatest)
                            if (history.excludedByUser > 0) Text(labels.excludedHistory(history.excludedByUser))
                            if (history.omittedByLimit > 0 || history.shortenedOldest || history.latestExceedsLimit) {
                                TextButton(onClick = adjustHistory, modifier = Modifier.heightIn(min = 48.dp)) {
                                    Text(labels.adjustHistory)
                                }
                            }
                            if (manageContext != null) {
                                TextButton(onClick = manageContext, modifier = Modifier.heightIn(min = 48.dp)) {
                                    Text(labels.manageContext)
                                }
                            }
                        }
                    }
                    if (data.skippedByLoreBudget > 0) {
                        item { Text(labels.skippedByLoreBudget(data.skippedByLoreBudget)) }
                    }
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
                                    else entry.bookName ?: data.worldInfoName ?: labels.attachedWorldInfo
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
                            message.images.forEach { imagePreview(it) }
                            if (message.content.isNotEmpty()) {
                                SelectionContainer { Text(message.content, style = MaterialTheme.typography.bodyMedium) }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (submit == null) closeButton()
            else Button(
                onClick = { submit(selected, source) },
                enabled = data?.action == selected,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(if (selected == ChatPreviewAction.Send) labels.send else labels.action(selected))
            }
        },
        dismissButton = closeButton.takeIf { submit != null },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PreviewActionPicker(
    actions: List<ChatPreviewAction>,
    selected: ChatPreviewAction,
    label: @Composable (ChatPreviewAction) -> String,
    select: (ChatPreviewAction) -> Unit,
) {
    if (actions.size == 1) {
        Text(label(selected), color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(label(selected), modifier = Modifier.weight(1f, fill = false))
            ExposedDropdownMenuDefaults.TrailingIcon(expanded = open)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            actions.forEach { action ->
                DropdownMenuItem(
                    text = { Text(label(action)) },
                    onClick = {
                        open = false
                        select(action)
                    },
                )
            }
        }
    }
}
