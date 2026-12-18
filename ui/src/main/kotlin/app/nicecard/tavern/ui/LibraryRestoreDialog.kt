package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.LibraryBackupOverview
import app.nicecard.tavern.LibraryRestorePhase
import app.nicecard.tavern.LibraryRestoreTask
import app.nicecard.tavern.cleanConversationTitle
import java.text.NumberFormat

internal data class LibraryRestoreLabels(
    val title: String,
    val chats: String,
    val archived: String,
    val cards: String,
    val rolesIncluded: String,
    val generationPresets: String,
    val presetMerge: String,
    val savedWorldBooks: String,
    val quickPhrases: String,
    val openingTemplates: String,
    val bookMerge: String,
    val chatCopies: String,
    val restoring: String,
    val restoreProgress: (Int, Int) -> String,
    val cancelling: String,
    val saving: String,
    val cancelled: String,
    val restore: String,
    val runInBackground: String,
    val cancel: String,
    val chooseChats: String,
    val viewItems: String,
    val onlyLibraryItems: String,
    val skippedFiles: String,
    val images: String,
    val skippedImages: String,
)

internal data class BackupVersionExport(
    val label: String,
    val details: String,
    val chooseDestination: () -> Unit,
)

@Composable
internal fun LibraryRestoreDialog(
    filename: String?,
    overview: LibraryBackupOverview,
    labels: LibraryRestoreLabels,
    restoring: Boolean,
    canConfirm: Boolean,
    task: LibraryRestoreTask?,
    error: String?,
    cancel: () -> Unit,
    background: () -> Unit,
    confirm: () -> Unit,
    skippedFiles: Int = 0,
    importedImages: Int = 0,
    skippedImages: Int = 0,
    sourceNote: String? = null,
    chooseChats: (() -> Unit)? = null,
    libraryItemsOnly: Boolean = false,
    changeLibraryItemsOnly: ((Boolean) -> Unit)? = null,
    exportVersion: BackupVersionExport? = null,
    viewItems: (() -> Unit)? = null,
) {
    val progress = task?.progress?.collectAsState()?.value
    val phase = progress?.phase
    AlertDialog(
        onDismissRequest = { if (restoring) background() else cancel() },
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.9f),
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = !restoring),
        title = { Text(labels.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (restoring || phase == LibraryRestorePhase.Cancelled) {
                    val status = when (phase) {
                        LibraryRestorePhase.Cancelling -> labels.cancelling
                        LibraryRestorePhase.Saving -> labels.saving
                        LibraryRestorePhase.Cancelled -> labels.cancelled
                        else -> labels.restoring
                    }
                    Text(status, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    val total = task?.total ?: 0
                    if (phase == LibraryRestorePhase.Reading && total > 0) {
                        LinearProgressIndicator(
                            progress = { progress.processed.toFloat() / total },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(labels.restoreProgress(progress.processed, total))
                    } else if (restoring && phase != LibraryRestorePhase.Cancelled) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                }
                if (error != null) Text(
                    error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = MaterialTheme.colorScheme.error,
                )
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    filename?.let(::cleanConversationTitle)?.takeIf { it.isNotBlank() }?.let {
                        Text(it, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    if (!restoring && exportVersion != null) {
                        Column {
                            TextButton(
                                onClick = exportVersion.chooseDestination,
                                enabled = canConfirm,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) { Text(exportVersion.label) }
                            Text(
                                exportVersion.details,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (!restoring && changeLibraryItemsOnly != null) {
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
                                value = libraryItemsOnly,
                                enabled = canConfirm,
                                role = Role.Checkbox,
                                onValueChange = changeLibraryItemsOnly,
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Checkbox(checked = libraryItemsOnly, onCheckedChange = null, enabled = canConfirm)
                            Text(labels.onlyLibraryItems)
                        }
                    }
                    if (overview.chatCount > 0) RestoreCount(labels.chats, overview.chatCount)
                    if (!restoring && chooseChats != null) {
                        TextButton(
                            onClick = chooseChats,
                            enabled = canConfirm,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(labels.chooseChats) }
                    }
                    if (overview.archivedCount > 0) RestoreCount(labels.archived, overview.archivedCount)
                    if (!restoring && viewItems != null) {
                        TextButton(
                            onClick = viewItems,
                            enabled = canConfirm,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(labels.viewItems) }
                    }
                    if (overview.savedCardCount > 0) RestoreCount(labels.cards, overview.savedCardCount)
                    if (importedImages > 0) RestoreCount(labels.images, importedImages)
                    if (skippedImages > 0) RestoreCount(labels.skippedImages, skippedImages)
                    if (skippedFiles > 0) RestoreCount(labels.skippedFiles, skippedFiles)
                    if (overview.hasSavedRoles) Text(labels.rolesIncluded)
                    if (overview.generationPresetCount > 0) {
                        RestoreCount(labels.generationPresets, overview.generationPresetCount)
                        Text(labels.presetMerge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (overview.savedWorldBookCount > 0) {
                        RestoreCount(labels.savedWorldBooks, overview.savedWorldBookCount)
                        Text(labels.bookMerge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (overview.quickPhraseCount > 0) RestoreCount(labels.quickPhrases, overview.quickPhraseCount)
                    if (overview.openingTemplateCount > 0) RestoreCount(labels.openingTemplates, overview.openingTemplateCount)
                    if (overview.chatCount > 0) {
                        Text(labels.chatCopies, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (sourceNote != null) Text(sourceNote, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = if (restoring) background else confirm,
                enabled = restoring || canConfirm,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(if (restoring) labels.runInBackground else labels.restore) }
        },
        dismissButton = {
            TextButton(
                onClick = { if (restoring) task?.cancel() else cancel() },
                enabled = !restoring || phase == LibraryRestorePhase.Reading,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(labels.cancel) }
        },
    )
}

@Composable
private fun RestoreCount(label: String, count: Int) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(1f))
        Text(NumberFormat.getIntegerInstance().format(count))
    }
}

@Composable
internal fun BackgroundLibraryRestore(
    label: String,
    restoring: Boolean,
    open: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TextButton(onClick = open, modifier = modifier.heightIn(min = 48.dp)) {
        if (restoring) FileProgressLabel(label)
        else Text(label, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
}
