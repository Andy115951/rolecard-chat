package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.nicecard.tavern.ChatboxExportOptions

internal data class LibraryExportRequest(
    val chatIds: List<String>? = null,
    val includeDrafts: Boolean = false,
    val libraryItemsOnly: Boolean = false,
    val chatbox: ChatboxExportOptions? = null,
) {
    init {
        require(chatIds == null || chatIds.isNotEmpty())
        require(chatbox == null || (chatIds != null && !libraryItemsOnly && !includeDrafts))
    }

    val filename: String get() = when {
        chatbox != null -> "rolecard-chatbox-v2.zip"
        libraryItemsOnly -> "nicecard-library-items.zip"
        chatIds != null -> "nicecard-selected-chats.zip"
        else -> "nicecard-library.zip"
    }
}

internal data class LibraryExportLabels(
    val title: String,
    val choose: String,
    val full: String,
    val itemsOnly: String?,
    val selected: @Composable (Int) -> String,
    val search: String,
    val clear: String,
    val noMatches: String,
    val archived: String,
    val cancel: String,
    val back: String,
    val includeDrafts: String?,
    val chatbox: ChatboxExportLabels,
)

@Composable
internal fun LibraryExportDialog(
    chats: List<ChatSelectionItem>,
    labels: LibraryExportLabels,
    export: (LibraryExportRequest) -> Unit,
    close: () -> Unit,
) {
    var choosingChats by rememberSaveable { mutableStateOf(false) }
    var choosingChatbox by rememberSaveable { mutableStateOf(false) }
    var pendingChatbox by rememberSaveable(stateSaver = chatIdListSaver) { mutableStateOf(emptyList<String>()) }
    var includeDrafts by rememberSaveable { mutableStateOf(false) }
    val exportDrafts = includeDrafts && labels.includeDrafts != null
    val pickerState = rememberSaveableStateHolder()

    if (!choosingChats && !choosingChatbox) {
        AlertDialog(
            onDismissRequest = close,
            title = { Text(labels.title) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    labels.includeDrafts?.let { ExportCheckbox(it, includeDrafts) { includeDrafts = it } }
                    TextButton(
                        onClick = { export(LibraryExportRequest(includeDrafts = exportDrafts)) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text(labels.full) }
                    TextButton(
                        onClick = { choosingChats = true },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text(labels.choose) }
                    labels.itemsOnly?.let { label ->
                        TextButton(
                            onClick = { export(LibraryExportRequest(libraryItemsOnly = true)) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) { Text(label) }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    TextButton(
                        onClick = { choosingChatbox = true },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text(labels.chatbox.title) }
                }
            },
            confirmButton = {
                TextButton(onClick = close, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.cancel) }
            },
        )
        return
    }

    pendingChatbox.takeIf { it.isNotEmpty() }?.let { ids ->
        ChatboxExportDialog(
            labels.chatbox, ids.size, close = { pendingChatbox = emptyList() }, sheet = LocalMobileSheet.current,
            export = { export(LibraryExportRequest(chatIds = ids, chatbox = it)) },
        )
    }
    pickerState.SaveableStateProvider(if (choosingChatbox) "chatbox" else "export") {
        ChatSelectionDialog(
            chats = chats,
            labels = ChatSelectionLabels(
                title = if (choosingChatbox) labels.chatbox.title else labels.choose,
                search = labels.search,
                clear = labels.clear,
                noMatches = labels.noMatches,
                archived = labels.archived,
                action = if (choosingChatbox) labels.chatbox.next else labels.selected,
                selectedOutsideResults = labels.chatbox.selectedOutside,
                selectResults = labels.chatbox.selectResults.takeIf { choosingChatbox },
                clearSelection = labels.chatbox.clearSelection.takeIf { choosingChatbox },
                close = labels.back,
            ),
            visible = pendingChatbox.isEmpty(),
            applySelection = {
                if (choosingChatbox) pendingChatbox = it
                else export(LibraryExportRequest(chatIds = it, includeDrafts = exportDrafts))
            },
            close = {
                choosingChats = false
                choosingChatbox = false
            },
        )
    }
}

@Composable
internal fun FileProgressLabel(label: String, modifier: Modifier = Modifier) {
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
        Text(
            label, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.labelMedium,
        )
    }
}
