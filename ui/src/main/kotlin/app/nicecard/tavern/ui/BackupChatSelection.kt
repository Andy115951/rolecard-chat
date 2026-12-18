package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.BackupMessagePreview
import app.nicecard.tavern.LibraryRestoreChat
import app.nicecard.tavern.LibraryRestoreChoices
import app.nicecard.tavern.LibraryRestoreSelection
import kotlinx.coroutines.CancellationException

internal data class BackupChatPreviewLabels(
    val loading: String,
    val failure: String,
    val empty: String,
    val omitted: @Composable (Int, Int) -> String,
    val player: String,
    val assistant: String,
    val back: String,
)

@Composable
internal fun BackupChatSelection(
    sourceId: String,
    labels: ChatSelectionLabels,
    previewLabels: BackupChatPreviewLabels,
    untitled: String,
    pictureMessage: String,
    loading: String,
    failureMessage: String,
    load: suspend () -> LibraryRestoreChoices,
    loadPreview: suspend (LibraryRestoreChat) -> List<BackupMessagePreview>,
    restore: (LibraryRestoreSelection) -> Unit,
    close: () -> Unit,
    export: ((LibraryRestoreSelection) -> Unit)? = null,
) {
    val result by produceState<Result<LibraryRestoreChoices>?>(null, sourceId) {
        value = try {
            Result.success(load())
        } catch (failure: Exception) {
            if (failure is CancellationException) throw failure
            Result.failure(failure)
        }
    }
    var previewPosition by rememberSaveable(sourceId) { mutableStateOf<Int?>(null) }
    val previewChat = result?.getOrNull()?.chats?.getOrNull(previewPosition ?: -1)
    val chats = remember(result, untitled, pictureMessage) {
        result?.getOrNull()?.chats.orEmpty().map { chat ->
            ChatSelectionItem(
                id = chat.position.toString(),
                title = chat.preview.title.ifBlank { untitled },
                updatedAt = chat.record.updatedAt,
                archived = chat.record.archived,
                group = chat.record.group,
                messageCount = chat.preview.messageCount,
                lastMessage = chat.preview.lastMessageExcerpt ?: pictureMessage.takeIf { chat.preview.lastMessageHasImage },
            )
        }
    }
    fun selectionFor(ids: List<String>): LibraryRestoreSelection? = result?.getOrNull()?.let { choices ->
        LibraryRestoreSelection(sourceId, ids.mapTo(mutableSetOf(), String::toInt), choices.sourceHash)
    }
    ChatSelectionDialog(
        chats = chats,
        labels = labels,
        visible = previewChat == null,
        openPreview = { previewPosition = it.id.toInt() },
        loading = loading.takeIf { result == null },
        error = failureMessage.takeIf { result?.isFailure == true },
        applySelection = { ids -> selectionFor(ids)?.let(restore) },
        applyAlternateSelection = export?.let { action -> { ids -> selectionFor(ids)?.let(action) } },
        close = close,
    )
    if (previewChat != null) BackupConversationPreview(
        chat = previewChat,
        title = previewChat.preview.title.ifBlank { untitled },
        pictureMessage = pictureMessage,
        labels = previewLabels,
        load = loadPreview,
        back = { previewPosition = null },
    )
}

@Composable
private fun BackupConversationPreview(
    chat: LibraryRestoreChat,
    title: String,
    pictureMessage: String,
    labels: BackupChatPreviewLabels,
    load: suspend (LibraryRestoreChat) -> List<BackupMessagePreview>,
    back: () -> Unit,
) {
    val result by produceState<Result<List<BackupMessagePreview>>?>(null, chat) {
        value = try {
            Result.success(load(chat))
        } catch (failure: Exception) {
            if (failure is CancellationException) throw failure
            Result.failure(failure)
        }
    }
    AlertDialog(
        onDismissRequest = back,
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.92f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            val loaded = result
            val messages = loaded?.getOrNull()
            if (loaded == null) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(labels.loading, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
            } else if (messages == null) {
                Text(labels.failure, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            } else if (messages.isEmpty()) {
                Text(labels.empty)
            } else {
                LazyColumn(
                    Modifier.fillMaxWidth().heightIn(max = 384.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (messages.size < chat.preview.messageCount) item {
                        Text(
                            labels.omitted(messages.size, chat.preview.messageCount),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    items(messages) { message ->
                        BackupMessagePreviewRow(message, labels.player, labels.assistant, pictureMessage)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = back, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.back) }
        },
    )
}

@Composable
internal fun BackupMessagePreviewRow(message: BackupMessagePreview, player: String, assistant: String, picture: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            message.speaker ?: if (message.role == "user") player else assistant,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        if (message.excerpt.isNotEmpty()) Text(message.excerpt, style = MaterialTheme.typography.bodyMedium)
        if (message.hasImage) Text(picture, style = MaterialTheme.typography.bodySmall)
    }
}
