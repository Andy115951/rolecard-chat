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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.cleanConversationGroup
import app.nicecard.tavern.hasConversationGroupNameConflict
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
    val back: String,
    val moveChats: String,
    val moveSelected: @Composable (Int) -> String,
    val manage: String,
    val rename: String,
    val remove: String,
    val removePrompt: @Composable (String, Int) -> String,
    val nameInUse: String,
    val chatCount: @Composable (Int) -> String,
    val searchChats: String,
    val clearSearch: String,
    val noMatches: String,
    val archived: String,
)

@Composable
internal fun ChatGroupFilter(
    selected: String?,
    labels: ChatGroupLabels,
    enabled: Boolean,
    open: () -> Unit,
) {
    val focus = LocalFocusManager.current
    FilterChip(
        selected = selected != null,
        enabled = enabled,
        onClick = {
            focus.clearFocus()
            open()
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
}

private enum class ChatGroupPage { Filter, Manage, SelectChats }

@Composable
internal fun ChatGroupToolsDialog(
    chats: List<ChatSelectionItem>,
    groups: List<String>,
    selected: String?,
    labels: ChatGroupLabels,
    busy: Boolean,
    error: String?,
    select: (String?) -> Unit,
    move: (List<String>, String, () -> Unit) -> Unit,
    change: (String, String?, (String?) -> Unit) -> Unit,
    close: () -> Unit,
) {
    var page by rememberSaveable { mutableStateOf(ChatGroupPage.Filter) }
    var batchIds by rememberSaveable { mutableStateOf<ArrayList<String>?>(null) }
    var editingGroup by rememberSaveable { mutableStateOf<String?>(null) }
    val selections = rememberSaveableStateHolder()
    val groupCounts = remember(chats) { chats.groupingBy { it.group?.lowercase() }.eachCount() }
    when (page) {
        ChatGroupPage.Filter -> {
            fun choose(value: String?) {
                select(value)
                close()
            }
            AlertDialog(
                onDismissRequest = close,
                modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.92f),
                properties = DialogProperties(usePlatformDefaultWidth = false),
                title = { Text(labels.filter) },
                text = {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp).selectableGroup()) {
                        item { GroupChoice(labels.all, selected == null) { choose(null) } }
                        item { GroupChoice(labels.ungrouped, selected == "") { choose("") } }
                        items(groups, key = String::lowercase) { group ->
                            GroupChoice(group, selected != null && matchesConversationGroup(group, selected)) {
                                choose(group)
                            }
                        }
                    }
                },
                confirmButton = {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End)) {
                        TextButton(onClick = close, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.cancel) }
                        if (groups.isNotEmpty()) TextButton(
                            onClick = { page = ChatGroupPage.Manage },
                            enabled = !busy,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(labels.manage) }
                        TextButton(
                            onClick = { page = ChatGroupPage.SelectChats },
                            enabled = !busy && chats.isNotEmpty(),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(labels.moveChats) }
                    }
                },
            )
        }

        ChatGroupPage.Manage -> {
            val source = editingGroup
            if (source == null) {
                AlertDialog(
                    onDismissRequest = { page = ChatGroupPage.Filter },
                    modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.92f),
                    properties = DialogProperties(usePlatformDefaultWidth = false),
                    title = { Text(labels.manage) },
                    text = {
                        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                            items(groups, key = String::lowercase) { group ->
                                TextButton(
                                    onClick = { editingGroup = group },
                                    enabled = !busy,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                ) {
                                    Column(Modifier.fillMaxWidth()) {
                                        Text(group)
                                        Text(
                                            labels.chatCount(groupCounts[group.lowercase()] ?: 0),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = { page = ChatGroupPage.Filter },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(labels.back) }
                    },
                )
            } else key(source) {
                EditChatGroupDialog(
                    source = source,
                    count = groupCounts[source.lowercase()] ?: 0,
                    groups = groups,
                    labels = labels,
                    busy = busy,
                    error = error,
                    dismiss = { editingGroup = null },
                    change = { destination ->
                        change(source, destination) { updated ->
                            if (selected != null && matchesConversationGroup(source, selected)) select(updated)
                            editingGroup = null
                            if (updated == null && groups.size == 1) page = ChatGroupPage.Filter
                        }
                    },
                )
            }
        }

        ChatGroupPage.SelectChats -> {
            val ids = batchIds
            if (ids == null) {
                selections.SaveableStateProvider("selection") {
                    ChatSelectionDialog(
                        chats = chats,
                        labels = ChatSelectionLabels(
                            title = labels.moveChats,
                            search = labels.searchChats,
                            clear = labels.clearSearch,
                            noMatches = labels.noMatches,
                            archived = labels.archived,
                            action = labels.moveSelected,
                            close = labels.back,
                        ),
                        applySelection = { batchIds = ArrayList(it) },
                        close = {
                            selections.removeState("selection")
                            page = ChatGroupPage.Filter
                        },
                        busy = busy,
                    )
                }
            } else {
                MoveToChatGroupDialog(
                    initial = null,
                    groups = groups,
                    labels = labels,
                    busy = busy,
                    error = error,
                    dismiss = { batchIds = null },
                    move = { destination -> move(ids, destination, close) },
                    chatCount = ids.size,
                )
            }
        }
    }
}

@Composable
private fun EditChatGroupDialog(
    source: String,
    count: Int,
    groups: List<String>,
    labels: ChatGroupLabels,
    busy: Boolean,
    error: String?,
    dismiss: () -> Unit,
    change: (String?) -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(source) }
    var removing by rememberSaveable { mutableStateOf(false) }
    var submitted by rememberSaveable { mutableStateOf(false) }
    val name = cleanConversationGroup(text)
    val nameConflict = hasConversationGroupNameConflict(name, source, groups)
    val back = {
        if (removing) {
            removing = false
            submitted = false
        } else dismiss()
    }
    AlertDialog(
        onDismissRequest = { if (!busy) back() },
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.92f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(if (removing) labels.remove else labels.rename) },
        text = {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                if (removing) item {
                    Text(labels.removePrompt(source, count))
                } else {
                    item {
                        OutlinedTextField(
                            value = text,
                            onValueChange = { text = it.take(320) },
                            label = { Text(labels.field) },
                            supportingText = if (nameConflict) ({ Text(labels.nameInUse) }) else null,
                            singleLine = true,
                            isError = nameConflict,
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    item {
                        TextButton(
                            onClick = {
                                removing = true
                                submitted = false
                            },
                            enabled = !busy,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(labels.remove) }
                    }
                }
                if (submitted && error != null) item { ChatGroupError(error) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    submitted = true
                    change(name.takeUnless { removing })
                },
                enabled = !busy && (removing || (name.isNotEmpty() && name != source && !nameConflict)),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(
                    if (removing) labels.remove else labels.save,
                    color = if (removing && !busy) MaterialTheme.colorScheme.error else Color.Unspecified,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = back, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(labels.cancel)
            }
        },
    )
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
    chatCount: Int? = null,
) {
    var text by rememberSaveable { mutableStateOf(initial.orEmpty()) }
    var submitted by rememberSaveable { mutableStateOf(false) }
    var pickedUngrouped by rememberSaveable { mutableStateOf(false) }
    val destination = resolveConversationGroup(text, groups)
    val canMove = if (chatCount == null) destination?.lowercase() != initial?.lowercase()
        else destination != null || pickedUngrouped
    val focus = LocalFocusManager.current
    AlertDialog(
        onDismissRequest = { if (!busy) dismiss() },
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.92f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(if (chatCount == null) labels.move else labels.moveSelected(chatCount)) },
        text = {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp).selectableGroup()) {
                item {
                    OutlinedTextField(
                        value = text,
                        onValueChange = {
                            text = it.take(320)
                            pickedUngrouped = false
                        },
                        label = { Text(labels.field) },
                        singleLine = true,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (submitted && error != null) item { ChatGroupError(error) }
                if (initial != null || chatCount != null) item {
                    GroupChoice(
                        labels.ungrouped, destination == null && (chatCount == null || pickedUngrouped), enabled = !busy,
                    ) {
                        focus.clearFocus()
                        text = ""
                        pickedUngrouped = true
                    }
                }
                items(groups, key = String::lowercase) { group ->
                    GroupChoice(group, group == destination, enabled = !busy) {
                        focus.clearFocus()
                        text = group
                        pickedUngrouped = false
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
                enabled = !busy && canMove,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(labels.save) }
        },
        dismissButton = {
            TextButton(onClick = dismiss, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (chatCount == null) labels.cancel else labels.back)
            }
        },
    )
}

@Composable
private fun ChatGroupError(error: String) {
    Text(error, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error)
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
