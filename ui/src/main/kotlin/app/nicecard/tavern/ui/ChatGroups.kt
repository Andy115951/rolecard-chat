package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.matchesConversationGroup
import app.nicecard.tavern.resolveConversationGroup

internal data class ChatGroupLabels(
    val filter: String,
    val all: String,
    val ungrouped: String,
    val move: String,
    val field: String,
    val entry: (String) -> String,
    val save: String,
    val cancel: String,
)

@Composable
internal fun ChatGroupFilter(
    groups: List<String>,
    selected: String?,
    labels: ChatGroupLabels,
    enabled: Boolean,
    select: (String?) -> Unit,
) {
    if (groups.isEmpty() && selected == null) return
    var choosing by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    FilterChip(
        selected = selected != null,
        enabled = enabled,
        onClick = {
            focus.clearFocus()
            choosing = true
        },
        label = {
            Text(
                when {
                    selected == null -> labels.filter
                    selected.isEmpty() -> labels.ungrouped
                    else -> labels.entry(selected)
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        modifier = Modifier.heightIn(min = 48.dp),
    )
    if (choosing) {
        fun choose(value: String?) {
            select(value)
            choosing = false
        }
        AlertDialog(
            onDismissRequest = { choosing = false },
            modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.92f),
            properties = DialogProperties(usePlatformDefaultWidth = false),
            title = { Text(labels.filter) },
            text = {
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp).selectableGroup()) {
                    item { GroupChoice(labels.all, selected == null) { choose(null) } }
                    item { GroupChoice(labels.ungrouped, selected == "") { choose("") } }
                    items(groups, key = String::lowercase) { group ->
                        GroupChoice(group, selected != null && matchesConversationGroup(group, selected)) { choose(group) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { choosing = false }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(labels.cancel)
                }
            },
        )
    }
}

@Composable
internal fun MoveToChatGroupDialog(
    initial: String?,
    groups: List<String>,
    labels: ChatGroupLabels,
    busy: Boolean,
    error: String?,
    dismiss: () -> Unit,
    move: (String) -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(initial.orEmpty()) }
    var submitted by rememberSaveable { mutableStateOf(false) }
    val destination = resolveConversationGroup(text, groups)
    val focus = LocalFocusManager.current
    AlertDialog(
        onDismissRequest = { if (!busy) dismiss() },
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.92f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(labels.move) },
        text = {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp).selectableGroup()) {
                item {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it.take(320) },
                        label = { Text(labels.field) },
                        singleLine = true,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (submitted && error != null) item {
                    Text(error, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error)
                }
                if (initial != null) item {
                    GroupChoice(labels.ungrouped, destination == null, enabled = !busy) { text = "" }
                }
                items(groups, key = String::lowercase) { group ->
                    GroupChoice(group, group == destination, enabled = !busy) {
                        focus.clearFocus()
                        text = group
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    submitted = true
                    move(destination.orEmpty())
                },
                enabled = !busy && destination?.lowercase() != initial?.lowercase(),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(labels.save) }
        },
        dismissButton = {
            TextButton(onClick = dismiss, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(labels.cancel)
            }
        },
    )
}

@Composable
private fun GroupChoice(label: String, selected: Boolean, enabled: Boolean = true, choose: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = choose),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled)
        Text(label)
    }
}
