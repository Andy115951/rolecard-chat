package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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

internal data class LibraryExportLabels(
    val title: String,
    val choose: String,
    val full: String,
    val selected: @Composable (Int) -> String,
    val search: String,
    val clear: String,
    val noMatches: String,
    val archived: String,
    val cancel: String,
    val back: String,
    val includeDrafts: String?,
)

@Composable
internal fun LibraryExportDialog(
    chats: List<ChatSelectionItem>,
    labels: LibraryExportLabels,
    export: (List<String>?, Boolean) -> Unit,
    close: () -> Unit,
) {
    var choosingChats by rememberSaveable { mutableStateOf(false) }
    var includeDrafts by rememberSaveable { mutableStateOf(false) }
    val exportDrafts = includeDrafts && labels.includeDrafts != null
    val pickerState = rememberSaveableStateHolder()

    if (!choosingChats) {
        AlertDialog(
            onDismissRequest = close,
            title = { Text(labels.title) },
            text = {
                Column {
                    labels.includeDrafts?.let { ExportCheckbox(it, includeDrafts) { includeDrafts = it } }
                    TextButton(
                        onClick = { export(null, exportDrafts) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text(labels.full) }
                    TextButton(
                        onClick = { choosingChats = true },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text(labels.choose) }
                }
            },
            confirmButton = {
                TextButton(onClick = close, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.cancel) }
            },
        )
        return
    }

    pickerState.SaveableStateProvider("export") {
        ChatSelectionDialog(
            chats = chats,
            labels = ChatSelectionLabels(
                title = labels.choose,
                search = labels.search,
                clear = labels.clear,
                noMatches = labels.noMatches,
                archived = labels.archived,
                action = labels.selected,
                close = labels.back,
            ),
            applySelection = { export(it, exportDrafts) },
            close = { choosingChats = false },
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
