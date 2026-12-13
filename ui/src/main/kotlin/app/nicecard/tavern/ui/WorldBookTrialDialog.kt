package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.LoreActivation
import app.nicecard.tavern.LoreTrialEditTarget
import app.nicecard.tavern.LoreTrialEntry
import app.nicecard.tavern.LoreTrialExclusion
import app.nicecard.tavern.MAX_WORLD_BOOK_TRIAL_LINE
import app.nicecard.tavern.WorldBookTrial
import app.nicecard.tavern.WorldBookTrialEdit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class WorldBookTrialLabels(
    val title: String,
    val line: String,
    val run: String,
    val running: String,
    val useDraft: String,
    val error: String,
    val empty: String,
    val unnamed: String,
    val worldBook: String,
    val characterBook: String,
    val back: String,
    val editEntry: String,
    val speaker: (String) -> String,
    val tally: (Int, Int) -> String,
    val showUnmatched: (Int) -> String,
    val hideUnmatched: String,
    val activation: (LoreActivation) -> String,
    val exclusion: (LoreTrialExclusion) -> String,
)

internal data class WorldBookTrialControls(
    val labels: WorldBookTrialLabels,
    val line: String,
    val changeLine: (String) -> Unit,
    val run: suspend (String, WorldBookTrialEdit?) -> WorldBookTrial,
    val contextLabel: String? = null,
    val viewport: Modifier = Modifier,
    val properties: DialogProperties = DialogProperties(usePlatformDefaultWidth = false),
)

@Composable
internal fun WorldBookTrialDialog(
    controls: WorldBookTrialControls,
    edit: WorldBookTrialEdit? = null,
    rerun: Boolean = false,
    openEntry: (LoreTrialEditTarget) -> (() -> Unit)? = { null },
    onDismiss: () -> Unit,
) {
    val labels = controls.labels
    val scope = rememberCoroutineScope()
    var report by remember { mutableStateOf<WorldBookTrial?>(null) }
    var running by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var showUnmatched by remember { mutableStateOf(false) }
    suspend fun evaluate(line: String) {
        if (running) return
        report = null
        showUnmatched = false
        failed = false
        running = true
        try {
            report = withContext(Dispatchers.Default) { controls.run(line, edit) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failed = true
        } finally {
            running = false
        }
    }
    LaunchedEffect(rerun) {
        if (rerun && controls.line.isNotBlank()) evaluate(controls.line)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = controls.viewport.widthIn(max = 520.dp).fillMaxWidth(0.92f),
        properties = controls.properties,
        title = { Text(labels.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                controls.contextLabel?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                OutlinedTextField(
                    value = controls.line,
                    onValueChange = {
                        if (it.length <= MAX_WORLD_BOOK_TRIAL_LINE) {
                            controls.changeLine(it)
                            report = null
                            failed = false
                        }
                    },
                    label = { Text(labels.line) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !running,
                    maxLines = 3,
                )
                if (edit != null) Text(labels.useDraft, style = MaterialTheme.typography.bodySmall)
                if (failed) Text(
                    labels.error,
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = MaterialTheme.colorScheme.error,
                )
                report?.let { trial ->
                    val entries = trial.entries
                    val matches = entries.count { it.activation != null }
                    val unmatched = entries.count { it.exclusion == LoreTrialExclusion.NoKeyword }
                    val visible = remember(entries, showUnmatched) {
                        entries.filter { showUnmatched || it.exclusion != LoreTrialExclusion.NoKeyword }
                            .sortedBy { entry ->
                                when {
                                    entry.activation != null -> 0
                                    entry.exclusion == LoreTrialExclusion.NoKeyword -> 2
                                    else -> 1
                                }
                            }
                    }
                    trial.speaker?.let { Text(labels.speaker(it), style = MaterialTheme.typography.bodySmall) }
                    Text(
                        if (entries.isEmpty()) labels.empty else labels.tally(matches, entries.size),
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.titleSmall,
                    )
                    if (visible.isNotEmpty() || unmatched > 0) {
                        LazyColumn(Modifier.heightIn(max = 280.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(visible) { entry ->
                                WorldBookTrialRow(entry, labels, entry.editTarget?.let(openEntry))
                            }
                            if (unmatched > 0) item {
                                TextButton(
                                    onClick = { showUnmatched = !showUnmatched },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) { Text(if (showUnmatched) labels.hideUnmatched else labels.showUnmatched(unmatched)) }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            val focus = LocalFocusManager.current
            val keyboard = LocalSoftwareKeyboardController.current
            TextButton(
                modifier = Modifier.heightIn(min = 48.dp),
                enabled = !running && controls.line.isNotBlank(),
                onClick = {
                    val line = controls.line
                    keyboard?.hide()
                    focus.clearFocus()
                    scope.launch { evaluate(line) }
                },
            ) { Text(if (running) labels.running else labels.run) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.back) }
        },
    )
}

@Composable
private fun WorldBookTrialRow(entry: LoreTrialEntry, labels: WorldBookTrialLabels, edit: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(entry.title.ifBlank { labels.unnamed }, style = MaterialTheme.typography.titleSmall)
            val book = if (entry.fromCard) labels.characterBook else entry.bookName ?: labels.worldBook
            Text(book, style = MaterialTheme.typography.bodySmall)
            val activation = entry.activation
            Text(
                if (activation != null) labels.activation(activation) else labels.exclusion(requireNotNull(entry.exclusion)),
                style = MaterialTheme.typography.bodySmall,
                color = if (activation != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (edit != null) TextButton(
            onClick = edit,
            modifier = Modifier.heightIn(min = 48.dp).semantics {
                contentDescription = "${labels.editEntry} · ${entry.title.ifBlank { labels.unnamed }}"
            },
        ) { Text(labels.editEntry) }
    }
    HorizontalDivider()
}
