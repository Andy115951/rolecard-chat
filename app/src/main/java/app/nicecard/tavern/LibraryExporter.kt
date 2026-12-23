package app.nicecard.tavern

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import app.nicecard.tavern.ui.ChatboxExportLabels
import app.nicecard.tavern.ui.LibraryExportRequest
import app.nicecard.tavern.ui.packChatIds
import app.nicecard.tavern.ui.unpackChatIds

@Composable
internal fun chatboxExportLabels() = ChatboxExportLabels(
    title = stringResource(R.string.chatbox_export_title),
    summary = stringResource(R.string.chatbox_export_summary),
    versions = stringResource(R.string.chatbox_export_versions),
    mapping = stringResource(R.string.chatbox_export_mapping),
    excluded = stringResource(R.string.chatbox_export_excluded),
    warning = stringResource(R.string.chatbox_export_warning),
    next = { stringResource(R.string.chatbox_export_next, it) },
    selectedOutside = { stringResource(R.string.backup_selected_outside_results, it) },
    selectResults = stringResource(R.string.select_all_results),
    clearSelection = stringResource(R.string.clear_selection),
    save = { stringResource(R.string.chatbox_export_save, it) },
    cancel = stringResource(R.string.cancel),
)

// The document picker may recreate the activity. Restore the format and its exact selection together.
internal val libraryRequestSaver = listSaver<LibraryExportRequest?, Any>(
    save = { request ->
        if (request == null) emptyList() else listOf(
            request.includeDrafts, request.libraryItemsOnly, request.chatbox != null,
            request.chatbox?.includeVersions == true, request.chatbox?.includeExcluded == true,
            packChatIds(request.chatIds.orEmpty()),
        )
    },
    restore = { fields ->
        LibraryExportRequest(
            chatIds = unpackChatIds(fields[5]).takeIf { it.isNotEmpty() },
            includeDrafts = fields[0] as Boolean,
            libraryItemsOnly = fields[1] as Boolean,
            chatbox = if (fields[2] as Boolean) ChatboxExportOptions(fields[3] as Boolean, fields[4] as Boolean) else null,
        )
    },
)

@Composable
internal fun rememberLibraryExporter(tavern: TavernViewModel): (LibraryExportRequest) -> Unit {
    var pending by rememberSaveable(stateSaver = libraryRequestSaver) { mutableStateOf<LibraryExportRequest?>(null) }
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        val request = pending
        pending = null
        if (uri != null && request != null) {
            tavern.exportLibrary(uri, request.chatIds?.toSet(), request.includeDrafts, request.libraryItemsOnly, request.chatbox)
        }
    }
    return { request ->
        pending = request
        create.launch(request.filename)
    }
}
