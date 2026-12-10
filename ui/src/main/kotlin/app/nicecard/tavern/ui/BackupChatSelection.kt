package app.nicecard.tavern.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import app.nicecard.tavern.LibraryRestoreChoices
import app.nicecard.tavern.LibraryRestoreSelection
import kotlinx.coroutines.CancellationException

@Composable
internal fun BackupChatSelection(
    sourceId: String,
    labels: ChatSelectionLabels,
    untitled: String,
    pictureMessage: String,
    loading: String,
    failureMessage: String,
    load: suspend () -> LibraryRestoreChoices,
    restore: (LibraryRestoreSelection) -> Unit,
    close: () -> Unit,
) {
    val result by produceState<Result<LibraryRestoreChoices>?>(null, sourceId) {
        value = try {
            Result.success(load())
        } catch (failure: Exception) {
            if (failure is CancellationException) throw failure
            Result.failure(failure)
        }
    }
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
    ChatSelectionDialog(
        chats = chats,
        labels = labels,
        loading = loading.takeIf { result == null },
        error = failureMessage.takeIf { result?.isFailure == true },
        applySelection = { ids ->
            result?.getOrNull()?.let { choices ->
                restore(LibraryRestoreSelection(sourceId, ids.mapTo(mutableSetOf(), String::toInt), choices.sourceHash))
            }
        },
        close = close,
    )
}
