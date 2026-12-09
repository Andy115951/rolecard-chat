package app.nicecard.tavern.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import app.nicecard.tavern.LibraryRestoreChat
import kotlinx.coroutines.CancellationException

@Composable
internal fun BackupChatSelection(
    versionId: String,
    labels: ChatSelectionLabels,
    untitled: String,
    loading: String,
    failureMessage: String,
    load: suspend () -> List<LibraryRestoreChat>,
    restore: (Set<Int>) -> Unit,
    close: () -> Unit,
) {
    val result by produceState<Result<List<LibraryRestoreChat>>?>(null, versionId) {
        value = try {
            Result.success(load())
        } catch (failure: Exception) {
            if (failure is CancellationException) throw failure
            Result.failure(failure)
        }
    }
    val chats = remember(result, untitled) {
        result?.getOrNull().orEmpty().map { chat ->
            ChatSelectionItem(
                id = chat.position.toString(),
                title = chat.title.ifBlank { untitled },
                updatedAt = chat.record.updatedAt,
                archived = chat.record.archived,
                group = chat.record.group,
            )
        }
    }
    ChatSelectionDialog(
        chats = chats,
        labels = labels,
        loading = loading.takeIf { result == null },
        error = failureMessage.takeIf { result?.isFailure == true },
        applySelection = { ids -> restore(ids.mapTo(mutableSetOf(), String::toInt)) },
        close = close,
    )
}
