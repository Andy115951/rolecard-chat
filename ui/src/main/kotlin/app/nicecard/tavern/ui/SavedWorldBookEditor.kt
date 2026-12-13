package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.ChatBackup
import app.nicecard.tavern.SavedWorldBook
import app.nicecard.tavern.WorldBookTrialEdit
import app.nicecard.tavern.LoreTrialEditTarget
import app.nicecard.tavern.WorldInfo
import app.nicecard.tavern.openingWorldBookTrial
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun SavedWorldBookEditor(
    book: SavedWorldBook,
    labels: WorldInfoLabels,
    saving: Boolean,
    controls: SavedWorldBookControls,
    update: ((WorldInfo) -> WorldInfo, () -> Unit) -> Unit,
    close: () -> Unit,
) {
    var search by rememberSaveable(book.name) { mutableStateOf("") }
    var editing by rememberSaveable(book.name) { mutableStateOf(false) }
    var selectingEntries by rememberSaveable(book.name) { mutableStateOf(false) }
    var editingSettings by rememberSaveable(book.name) { mutableStateOf(false) }
    var entryId by rememberSaveable(book.name) { mutableStateOf<String?>(null) }
    var testing by rememberSaveable(book.name) { mutableStateOf(false) }
    var rerunTrial by rememberSaveable(book.name) { mutableStateOf(false) }
    val trialFilter = key(book.name) { rememberWorldBookTrialFilter() }
    var sample by rememberSaveable(book.name) { mutableStateOf("") }
    var saved by rememberSaveable(book.name) { mutableStateOf(false) }
    val loaded by key(book) {
        produceState<Result<WorldInfo>?>(null) {
            value = try {
                Result.success(withContext(Dispatchers.Default) { book.open() })
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                Result.failure(failure)
            }
        }
    }
    val world = loaded?.getOrNull()
    val error = controls.error ?: labels.savedBooks.unavailable.takeIf { loaded?.isFailure == true }
    val trial = controls.trial(sample, { sample = it }) { line, edit ->
        val savedBook = requireNotNull(world)
        val testedBook = (edit as? WorldBookTrialEdit.Book)?.apply(savedBook) ?: savedBook
        ChatBackup(null, emptyList(), worldInfo = testedBook).openingWorldBookTrial(line)
    }.copy(contextLabel = labels.savedBooks.trialScope)
    if (world != null) {
        if (selectingEntries) {
            WorldInfoBulkEntriesDialog(
                world.entries, search, labels, saving, error,
                close = { selectingEntries = false },
                apply = { ids, enabled ->
                    update({ it.withEntriesEnabled(ids, enabled) }) {
                        selectingEntries = false
                        saved = true
                    }
                },
            )
            return
        }
        if (testing && !editing) {
            WorldBookTrialDialog(trial, rerun = rerunTrial, filterState = trialFilter, openEntry = { target ->
                if (!saving && target is LoreTrialEditTarget.Book && target.attachedName == null &&
                    world.entries.any { it.id == target.entryId }
                ) {
                    {
                        rerunTrial = true
                        entryId = target.entryId
                        editing = true
                        saved = false
                    }
                } else null
            }) {
                testing = false
                rerunTrial = false
                trialFilter.value = WorldBookTrialFilter()
            }
            return
        }
        if (editingSettings) {
            WorldInfoSettingsDialog(
                world.settings, labels, saving, error,
                close = { editingSettings = false },
                save = { settings ->
                    update({ it.withSettings(settings) }) {
                        editingSettings = false
                        saved = true
                    }
                },
                trial = trial,
                trialEdit = { WorldBookTrialEdit.Book.Settings(null, it) },
            )
            return
        }
        if (editing) {
            val finish = { editing = false; saved = true }
            WorldInfoEntryDialog(
                world.entries.firstOrNull { it.id == entryId },
                labels.entry.copy(removeMessage = labels.savedBooks.removeEntryMessage),
                saving,
                error,
                onDismiss = { editing = false },
                onSave = { details -> update({ it.withEntry(entryId, details) }, finish) },
                onRemove = { id -> update({ it.withoutEntry(id) }, finish) },
                trial = trial,
                trialEdit = { details -> WorldBookTrialEdit.Book.Entry(null, entryId, details) },
            )
            return
        }
    }
    AlertDialog(
        onDismissRequest = { if (!saving) close() },
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.9f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(book.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            LazyColumn(Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item { Text(labels.savedBooks.editScope, style = MaterialTheme.typography.bodySmall) }
                if (loaded == null || saving) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                if (error != null) item {
                    Text(error, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error)
                } else if (saved && !saving && world != null) item {
                    Text(labels.savedBooks.saved, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
                if (world != null) {
                    if (world.limited) item { Text(labels.limited, style = MaterialTheme.typography.bodySmall) }
                    if (!world.canAddEntry) item { Text(labels.atLimit, style = MaterialTheme.typography.bodySmall) }
                    item {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                onClick = { entryId = null; editing = true; saved = false },
                                enabled = !saving && world.canAddEntry,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) { Text(labels.entry.add) }
                            TextButton(
                                onClick = { editingSettings = true; saved = false },
                                enabled = !saving,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) { Text(labels.book.title) }
                            TextButton(
                                onClick = { testing = true },
                                enabled = !saving,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) { Text(trial.labels.title) }
                        }
                    }
                    worldInfoEntries(
                        world, search, { search = it }, labels, enabled = !saving,
                        manage = { selectingEntries = true; saved = false },
                    ) { id ->
                        entryId = id
                        editing = true
                        saved = false
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = close, enabled = !saving, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(labels.source.back)
            }
        },
    )
}
