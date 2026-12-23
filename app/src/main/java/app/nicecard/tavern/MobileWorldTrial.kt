package app.nicecard.tavern

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.nicecard.tavern.ui.ConversationSearchField
import app.nicecard.tavern.ui.TavernIcon
import app.nicecard.tavern.ui.TavernIconButton
import app.nicecard.tavern.ui.TavernSymbol
import app.nicecard.tavern.ui.WorldBookTrialLabels
import app.nicecard.tavern.ui.WorldTrialPage
import app.nicecard.tavern.ui.trialBookLabel

@Composable
internal fun MobileWorldTrial(page: WorldTrialPage) {
    val controls = page.controls
    val labels = controls.labels
    val colors = MaterialTheme.colorScheme
    val report = page.report
    val list = rememberLazyListState()
    val state = page.state
    var searching by rememberSaveable { mutableStateOf(state.query.isNotEmpty()) }
    val term = state.query.trim()
    val (included, skipped) = remember(report, term, labels) {
        report?.entries.orEmpty().filter {
            term.isEmpty() || it.title.ifBlank { labels.unnamed }.contains(term, ignoreCase = true) ||
                trialBookLabel(it, labels).contains(term, ignoreCase = true)
        }.partition { it.activation != null }
    }
    val unmatched = skipped.count { it.exclusion == LoreTrialExclusion.NoKeyword }
    val multipleBooks = remember(report) {
        report?.entries.orEmpty().map { it.fromCard to it.bookName }.distinct().size > 1
    }
    val showAll = state.showUnmatched || term.isNotEmpty() || unmatched < 6
    fun run(sample: String?) {
        page.changeState(state.copy(query = "", resultIndex = 0, resultOffset = 0))
        searching = false
        list.requestScrollToItem(0)
        page.run(sample)
    }
    fun edit(entry: LoreTrialEntry): (() -> Unit)? {
        val open = entry.editTarget?.let(page.open) ?: return null
        return {
            page.changeState(state.copy(resultIndex = list.firstVisibleItemIndex, resultOffset = list.firstVisibleItemScrollOffset))
            open()
        }
    }
    LaunchedEffect(report) {
        if (report != null && (state.resultIndex > 0 || state.resultOffset > 0)) {
            list.scrollToItem(state.resultIndex, state.resultOffset)
        }
    }
    WorldPage(
        title = labels.title, back = page.close,
        actions = {
            if (report != null && report.entries.size > 1) {
                TavernIconButton(TavernSymbol.Search, stringResource(R.string.reader_world_title_search), {
                    searching = !searching
                    if (!searching) page.changeState(state.copy(query = ""))
                    list.requestScrollToItem(0)
                })
            }
        },
        footer = {
            val focus = LocalFocusManager.current
            WorldPrimaryButton(
                enabled = !page.running && (report != null || controls.line.isNotBlank()),
                click = { focus.clearFocus(); if (report != null) page.close() else run(controls.line) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(when {
                    page.running -> labels.running
                    report == null -> labels.run
                    page.editing -> stringResource(R.string.reader_world_edit_back)
                    else -> stringResource(R.string.reader_world_back)
                })
            }
        },
    ) {
        val focus = LocalFocusManager.current
        LazyColumn(Modifier.fillMaxWidth(), state = list) {
            item(key = "sample") {
                Column(
                    Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    Text(labels.line, color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
                    Surface(
                        shape = MaterialTheme.shapes.medium, border = BorderStroke(1.dp, colors.outline),
                        color = colors.surface,
                    ) {
                        BasicTextField(
                            value = controls.line, onValueChange = page.changeLine,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp).semantics { contentDescription = labels.line }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                            cursorBrush = SolidColor(colors.primary), maxLines = 5, enabled = !page.running,
                        )
                    }
                    Text(
                        stringResource(R.string.reader_world_trial_local),
                        color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
                    )
                    controls.contextLabel?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    if (page.editing) Text(labels.useDraft, style = MaterialTheme.typography.bodySmall)
                    if (controls.chatDraft != null || report != null) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        controls.chatDraft?.let { draft ->
                            TextButton(
                                onClick = { focus.clearFocus(); run(null) },
                                enabled = !page.running && draft.run != null, modifier = Modifier.heightIn(min = 48.dp),
                            ) { Text(labels.testChatDraft) }
                            draft.unavailableReason?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        }
                        if (report != null && controls.line.isNotBlank()) TextButton(
                            onClick = { focus.clearFocus(); run(controls.line) }, modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(stringResource(R.string.reader_world_retry)) }
                    }
                    if (page.running) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (page.failed) Text(labels.error, color = colors.error, modifier = Modifier.semantics {
                        liveRegion = LiveRegionMode.Polite
                    })
                    if (report != null) {
                        if (state.fromChatDraft) Text(labels.chatDraftResult, style = MaterialTheme.typography.labelLarge)
                        report.speaker?.let { Text(labels.speaker(it), style = MaterialTheme.typography.bodySmall) }
                        if (searching) ConversationSearchField(
                            state.query, { page.changeState(state.copy(query = it)) }, labels.searchResults, labels.clearSearch,
                            onSearch = { focus.clearFocus() },
                        )
                        if (report.entries.isEmpty()) Text(labels.empty)
                        else if (included.isEmpty() && skipped.isEmpty()) Text(labels.noMatchingResults)
                    }
                }
            }
            if (report != null && (included.isNotEmpty() || skipped.isNotEmpty())) {
                item { ResultHeading(stringResource(R.string.reader_world_included, included.size)) }
                items(included) { entry -> TrialRow(entry, labels, multipleBooks, edit(entry)) }
                item { ResultHeading(stringResource(R.string.reader_world_excluded, skipped.size)) }
                if (unmatched >= 6 && term.isEmpty()) item {
                    TextButton(
                        onClick = { page.changeState(state.copy(showUnmatched = !state.showUnmatched)) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(if (showAll) labels.hideUnmatched else labels.showUnmatched(unmatched)) }
                }
                items(if (showAll) skipped else skipped.filterNot { it.exclusion == LoreTrialExclusion.NoKeyword }) { entry ->
                    TrialRow(entry, labels, multipleBooks, edit(entry))
                }
            }
        }
    }
}

@Composable
private fun ResultHeading(title: String) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Text(
        title, Modifier.padding(vertical = 14.dp).semantics { heading(); liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.titleSmall,
    )
}

@Composable
private fun TrialRow(entry: LoreTrialEntry, labels: WorldBookTrialLabels, showSource: Boolean, edit: (() -> Unit)?) {
    val colors = MaterialTheme.colorScheme
    val activation = entry.activation
    val active = if (colors.background.luminance() < 0.5f) Color(0xFF97D7BC) else Color(0xFF246B51)
    val key = entry.matchedKey
    val reason = when {
        activation == LoreActivation.Keyword && key != null ->
            stringResource(R.string.reader_world_hits, key)
        activation != null -> labels.activation(activation)
        else -> labels.exclusion(requireNotNull(entry.exclusion))
    }
    val tap = if (edit == null) Modifier else Modifier.clickable(role = Role.Button, onClickLabel = labels.editEntry, onClick = edit)
    Row(
        Modifier.fillMaxWidth().then(tap).heightIn(min = 56.dp).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        if (activation != null) CompositionLocalProvider(LocalContentColor provides active) {
            TavernIcon(TavernSymbol.Check, 18.dp)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(entry.title.ifBlank { labels.unnamed }, maxLines = 2, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleSmall)
            Text(
                if (showSource) trialBookLabel(entry, labels) + "  ·  " + reason else reason,
                color = if (activation != null) active else colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (edit != null) TavernIcon(TavernSymbol.ChevronNext, 16.dp)
    }
}
