package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.ReplyRoundSpeaker

internal data class ReplyRoundLabels(
    val title: String,
    val instructions: String,
    val sendDraftAndStart: String?,
    val keepDraft: String?,
    val preview: String,
    val originalCharacter: String,
    val confirm: (Int) -> String,
    val cancel: String,
    val clear: String,
    val save: String,
    val removeSaved: String,
    val noMessage: String,
    val search: String,
    val clearSearch: String,
    val noMatches: String,
    val selectedOutsideResults: (Int) -> String,
    val moveEarlier: (String) -> String,
    val moveLater: (String) -> String,
)

internal data class PausedReplyRoundLabels(
    val remaining: (String) -> String,
    val unavailable: String,
    val resume: String,
    val switchModel: String,
    val adjust: String,
    val adjustInstructions: String,
    val end: String,
    val endTitle: String,
    val endMessage: String,
    val cancel: String,
)

@Composable
internal fun PausedReplyRound(
    speakers: List<ReplyRoundSpeaker>?,
    availableSpeakers: List<ReplyRoundSpeaker>,
    labels: PausedReplyRoundLabels,
    orderLabels: ReplyRoundLabels,
    enabled: Boolean,
    busy: Boolean,
    editError: String?,
    resume: () -> Unit,
    switchModel: (() -> Unit)?,
    adjust: (List<String>) -> Unit,
    end: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focus = LocalFocusManager.current
    var confirmingEnd by rememberSaveable { mutableStateOf(false) }
    var adjusting by remember { mutableStateOf(false) }
    Column(modifier.fillMaxWidth()) {
        Text(
            speakers?.joinToString(" → ", transform = ReplyRoundSpeaker::displayName)?.let(labels.remaining) ?: labels.unavailable,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (speakers != null) FilledTonalButton(
                onClick = resume,
                enabled = enabled,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(labels.resume) }
            if (speakers != null && switchModel != null) TextButton(
                onClick = switchModel,
                enabled = enabled,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(labels.switchModel) }
            if (availableSpeakers.size > 1 || speakers == null && availableSpeakers.isNotEmpty()) {
                TextButton(
                    onClick = {
                        focus.clearFocus()
                        adjusting = true
                    },
                    enabled = enabled,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(labels.adjust) }
            }
            TextButton(
                onClick = { confirmingEnd = true },
                enabled = enabled,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(labels.end) }
        }
    }
    if (confirmingEnd) AlertDialog(
        onDismissRequest = { confirmingEnd = false },
        title = { Text(labels.endTitle) },
        text = { Text(labels.endMessage) },
        confirmButton = {
            Button(
                onClick = { confirmingEnd = false; end() },
                enabled = enabled,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(labels.end) }
        },
        dismissButton = {
            TextButton(onClick = { confirmingEnd = false }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(labels.cancel)
            }
        },
    )
    if (adjusting) ReplyRoundDialog(
        speakers = availableSpeakers,
        initialOrder = availableSpeakers.map(ReplyRoundSpeaker::key),
        canStart = enabled,
        busy = busy,
        error = editError,
        labels = orderLabels.copy(
            title = labels.adjust,
            instructions = labels.adjustInstructions,
            keepDraft = null,
            sendDraftAndStart = null,
            confirm = { orderLabels.save },
        ),
        onDismiss = { adjusting = false },
        onSave = null,
        onConfirm = { keys, _ -> adjust(keys) },
        minimumSpeakers = 1,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReplyRoundDialog(
    speakers: List<ReplyRoundSpeaker>,
    initialOrder: List<String>,
    canStart: Boolean,
    busy: Boolean,
    error: String?,
    labels: ReplyRoundLabels,
    onDismiss: () -> Unit,
    onSave: ((List<String>) -> Unit)?,
    onConfirm: ((List<String>, Boolean) -> Unit)? = null,
    minimumSpeakers: Int = 2,
    visible: Boolean = true,
    onPreview: ((List<String>, Boolean) -> Unit)? = null,
) {
    val available = remember(speakers) { speakers.associateBy(ReplyRoundSpeaker::key) }
    val saved = initialOrder.filter { it in available }.takeIf { it.size >= minimumSpeakers }.orEmpty()
    var selectedKeys by rememberSaveable { mutableStateOf(ArrayList(saved)) }
    var keepDraft by rememberSaveable { mutableStateOf(false) }
    var search by rememberSaveable { mutableStateOf("") }
    val showSearch = speakers.size >= 5 || search.isNotEmpty()
    val term = search.trim()
    val matching = remember(speakers, term) {
        speakers.filter { speaker ->
            speaker.displayName.contains(term, ignoreCase = true) ||
                speaker.name.contains(term, ignoreCase = true) ||
                speaker.card.name.contains(term, ignoreCase = true) ||
                speaker.card.tags.any { it.contains(term, ignoreCase = true) }
        }
    }
    val selected = selectedKeys.filter { it in available }
    val matchingKeys = matching.mapTo(mutableSetOf(), ReplyRoundSpeaker::key)
    val visibleSelected = selected.filter { it in matchingKeys }
    val displayed = visibleSelected.map(available::getValue) + matching.filter { it.key !in selected }
    val selectedOutsideResults = selected.size - visibleSelected.size
    val canReorder = !busy && selectedOutsideResults == 0
    val listState = key(term) { rememberLazyListState() }
    val canSave = selected != saved && (selected.isEmpty() || selected.size >= minimumSpeakers)
    if (!visible) return
    val canSubmit = !busy && canStart && selected.size >= minimumSpeakers
    fun move(from: Int, to: Int) {
        selectedKeys = ArrayList(selected).apply { add(to, removeAt(from)) }
    }

    BasicAlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.92f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(labels.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                if (showSearch) ConversationSearchField(
                    search, { search = it }, labels.search, labels.clearSearch, enabled = !busy,
                )
                LazyColumn(
                    Modifier.weight(1f, fill = false).fillMaxWidth().heightIn(max = 360.dp),
                    state = listState,
                ) {
                    item {
                        Text(labels.instructions, style = MaterialTheme.typography.bodyMedium)
                        if (!canStart && onSave != null) Text(
                            labels.noMessage,
                            Modifier.padding(top = 4.dp),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    labels.keepDraft?.let { label ->
                        item {
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    .toggleable(keepDraft, enabled = !busy, role = Role.Checkbox, onValueChange = { keepDraft = it })
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Checkbox(keepDraft, onCheckedChange = null, enabled = !busy)
                                Text(label)
                            }
                        }
                    }
                    if (selectedOutsideResults > 0) item {
                        Text(
                            labels.selectedOutsideResults(selectedOutsideResults),
                            Modifier.padding(vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    items(displayed, key = ReplyRoundSpeaker::key) { speaker ->
                        val index = selected.indexOf(speaker.key)
                        val checked = index >= 0
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Row(
                                Modifier.weight(1f).heightIn(min = 48.dp)
                                    .toggleable(checked, enabled = !busy, role = Role.Checkbox, onValueChange = { checkedNow ->
                                        selectedKeys = ArrayList(if (checkedNow) selected + speaker.key else selected - speaker.key)
                                    })
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Checkbox(checked, onCheckedChange = null, enabled = !busy)
                                Column {
                                    Text(
                                        if (checked) "${index + 1}. ${speaker.displayName}" else speaker.displayName,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val alternateName =
                                        if (speaker.displayName == speaker.name) speaker.card.name else speaker.name
                                    val detail = listOfNotNull(
                                        labels.originalCharacter.takeIf { speaker.snapshot == null },
                                        alternateName.takeIf { it != speaker.displayName },
                                        speaker.card.description.trim().lineSequence().firstOrNull()
                                            ?.take(160)?.takeIf(String::isNotBlank),
                                    ).joinToString(" · ")
                                    if (detail.isNotEmpty()) Text(
                                        detail,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (checked) {
                                MoveSpeakerButton("↑", labels.moveEarlier(speaker.displayName), canReorder && index > 0) {
                                    move(index, index - 1)
                                }
                                MoveSpeakerButton("↓", labels.moveLater(speaker.displayName), canReorder && index < selected.lastIndex) {
                                    move(index, index + 1)
                                }
                            }
                        }
                    }
                    if (term.isNotEmpty() && matching.isEmpty()) item {
                        Text(
                            labels.noMatches,
                            Modifier.padding(vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (selected.isNotEmpty()) item {
                        TextButton(
                            onClick = { selectedKeys = arrayListOf() },
                            enabled = !busy,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(labels.clear) }
                    }
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                    TextButton(onClick = onDismiss, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(labels.cancel)
                    }
                    if (onSave != null) TextButton(
                        onClick = { onSave(selected) },
                        enabled = !busy && canSave,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(if (selected.isEmpty() && saved.isNotEmpty()) labels.removeSaved else labels.save) }
                    if (onPreview != null) TextButton(
                        onClick = { onPreview(selected, keepDraft) },
                        enabled = canSubmit,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(labels.preview) }
                    if (onConfirm != null) Button(
                        onClick = { onConfirm(selected, keepDraft) },
                        enabled = canSubmit,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(labels.sendDraftAndStart.takeUnless { keepDraft } ?: labels.confirm(selected.size)) }
                }
            }
        }
    }
}

@Composable
internal fun MoveSpeakerButton(arrow: String, label: String, enabled: Boolean, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(48.dp).semantics { contentDescription = label },
    ) {
        Text(arrow, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.titleMedium)
    }
}
