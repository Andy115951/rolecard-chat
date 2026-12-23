package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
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
    val testChatDraft: String,
    val chatDraftResult: String,
    val error: String,
    val empty: String,
    val unnamed: String,
    val worldBook: String,
    val characterBook: String,
    val back: String,
    val editEntry: String,
    val searchResults: String,
    val clearSearch: String,
    val noMatchingResults: String,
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
    val chatDraft: WorldBookDraftTrial? = null,
)

internal data class WorldBookDraftTrial(
    val run: (suspend (WorldBookTrialEdit?) -> WorldBookTrial)?,
    val unavailableReason: String? = null,
)

internal data class WorldBookTrialState(
    val query: String = "",
    val showUnmatched: Boolean = false,
    val fromChatDraft: Boolean = false,
    val resultIndex: Int = 0,
    val resultOffset: Int = 0,
)

private val worldBookTrialStateSaver = listSaver<WorldBookTrialState, Any>(
    save = { listOf(it.query, it.showUnmatched, it.fromChatDraft, it.resultIndex, it.resultOffset) },
    restore = {
        WorldBookTrialState(
            it[0] as String, it[1] as Boolean, it.getOrNull(2) == true,
            it.getOrNull(3) as? Int ?: 0, it.getOrNull(4) as? Int ?: 0,
        )
    },
)

@Composable
internal fun rememberWorldBookTrialState(): MutableState<WorldBookTrialState> =
    rememberSaveable(stateSaver = worldBookTrialStateSaver) { mutableStateOf(WorldBookTrialState()) }

@Composable
internal fun WorldBookTrialDialog(
    controls: WorldBookTrialControls,
    edit: WorldBookTrialEdit? = null,
    rerun: Boolean = false,
    trialState: MutableState<WorldBookTrialState> = rememberWorldBookTrialState(),
    openEntry: (LoreTrialEditTarget) -> (() -> Unit)? = { null },
    onDismiss: () -> Unit,
) {
    val labels = controls.labels
    val scope = rememberCoroutineScope()
    var report by remember { mutableStateOf<WorldBookTrial?>(null) }
    var running by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var state by trialState
    val resultsScroll = rememberLazyListState()
    suspend fun evaluate(sample: String?) {
        val draftTrial = controls.chatDraft?.run
        if (running || sample == null && draftTrial == null) return
        state = state.copy(fromChatDraft = sample == null)
        report = null
        failed = false
        running = true
        try {
            report = withContext(Dispatchers.Default) {
                if (sample != null) controls.run(sample, edit) else requireNotNull(draftTrial)(edit)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failed = true
        } finally {
            running = false
        }
    }
    LaunchedEffect(rerun) {
        if (rerun) {
            if (state.fromChatDraft) evaluate(null)
            else if (controls.line.isNotBlank()) evaluate(controls.line)
        }
    }
    val pages = LocalWorldBookPages.current
    if (pages != null) {
        pages.Trial(
            WorldTrialPage(
                controls, edit != null, state, { state = it }, report, running, failed,
                changeLine = { line ->
                    if (line.length <= MAX_WORLD_BOOK_TRIAL_LINE && !running) {
                        controls.changeLine(line)
                        report = null
                        failed = false
                    }
                },
                run = { sample -> scope.launch { evaluate(sample) } },
                open = openEntry, close = onDismiss,
            ),
        )
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = controls.viewport.widthIn(max = 520.dp).fillMaxWidth(0.92f),
        properties = controls.properties,
        title = { Text(labels.title) },
        text = {
            val focus = LocalFocusManager.current
            val keyboard = LocalSoftwareKeyboardController.current
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                controls.chatDraft?.let { draft ->
                    TextButton(
                        onClick = {
                            keyboard?.hide()
                            focus.clearFocus()
                            scope.launch { evaluate(null) }
                        },
                        enabled = !running && draft.run != null,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(if (running && state.fromChatDraft) labels.running else labels.testChatDraft) }
                    draft.unavailableReason?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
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
                    val term = state.query.trim()
                    val ordered = remember(entries) {
                        entries.sortedBy { entry ->
                            when {
                                entry.activation != null -> 0
                                entry.exclusion == LoreTrialExclusion.NoKeyword -> 2
                                else -> 1
                            }
                        }
                    }
                    val visible = remember(ordered, term, state.showUnmatched, labels) {
                        if (term.isNotEmpty()) ordered.filter { entry ->
                            entry.title.ifBlank { labels.unnamed }.contains(term, ignoreCase = true) ||
                                trialBookLabel(entry, labels).contains(term, ignoreCase = true)
                        } else if (state.showUnmatched) ordered
                        else ordered.filter { it.exclusion != LoreTrialExclusion.NoKeyword }
                    }
                    if (state.fromChatDraft) Text(labels.chatDraftResult, style = MaterialTheme.typography.bodySmall)
                    trial.speaker?.let { Text(labels.speaker(it), style = MaterialTheme.typography.bodySmall) }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            if (entries.isEmpty()) labels.empty else labels.tally(matches, entries.size),
                            Modifier.align(Alignment.CenterVertically).semantics { liveRegion = LiveRegionMode.Polite },
                            style = MaterialTheme.typography.titleSmall,
                        )
                        if (unmatched > 0 && term.isEmpty()) TextButton(
                            onClick = {
                                state = state.copy(showUnmatched = !state.showUnmatched)
                                resultsScroll.requestScrollToItem(0)
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(if (state.showUnmatched) labels.hideUnmatched else labels.showUnmatched(unmatched)) }
                    }
                    if (entries.size > 1 || state.query.isNotEmpty()) ConversationSearchField(
                        query = state.query,
                        onQueryChange = {
                            state = state.copy(query = it)
                            resultsScroll.requestScrollToItem(0)
                        },
                        label = labels.searchResults,
                        clearLabel = labels.clearSearch,
                        onSearch = { focus.clearFocus() },
                    )
                    if (entries.isNotEmpty() && visible.isEmpty() && term.isNotEmpty()) Text(
                        labels.noMatchingResults,
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    if (visible.isNotEmpty()) LazyColumn(
                        Modifier.weight(1f, fill = false).fillMaxWidth().heightIn(max = 280.dp),
                        state = resultsScroll,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(visible) { entry ->
                            WorldBookTrialRow(entry, labels, entry.editTarget?.let(openEntry))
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
            ) { Text(if (running && !state.fromChatDraft) labels.running else labels.run) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.back) }
        },
    )
}

internal fun trialBookLabel(entry: LoreTrialEntry, labels: WorldBookTrialLabels): String =
    if (entry.fromCard) labels.characterBook else entry.bookName ?: labels.worldBook

@Composable
private fun WorldBookTrialRow(entry: LoreTrialEntry, labels: WorldBookTrialLabels, edit: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(entry.title.ifBlank { labels.unnamed }, style = MaterialTheme.typography.titleSmall)
            Text(trialBookLabel(entry, labels), style = MaterialTheme.typography.bodySmall)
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
