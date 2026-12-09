package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.ChatChapter
import app.nicecard.tavern.MAX_CHAPTER_NOTE_LENGTH
import app.nicecard.tavern.MAX_CONVERSATION_TITLE_LENGTH
import app.nicecard.tavern.cleanConversationTitle

internal data class ChapterLabels(
    val chapters: String,
    val add: String,
    val edit: String,
    val title: String,
    val writeRecap: String,
    val events: String,
    val relationships: String,
    val openThreads: String,
    val empty: String,
    val addToMemory: String,
    val remove: String,
    val confirmRemove: String,
    val save: String,
    val close: String,
    val cancel: String,
) {
    fun notes(chapter: ChatChapter) = listOf(
        events to chapter.events,
        relationships to chapter.relationships,
        openThreads to chapter.openThreads,
    ).filter { (_, value) -> value.isNotBlank() }
}

@Composable
internal fun ChapterEditorDialog(
    before: ChatChapter?,
    labels: ChapterLabels,
    saving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (ChatChapter?) -> Unit,
    viewport: Modifier = Modifier,
    properties: DialogProperties = DialogProperties(usePlatformDefaultWidth = false),
) {
    var title by rememberSaveable { mutableStateOf(before?.title.orEmpty()) }
    var events by rememberSaveable { mutableStateOf(before?.events.orEmpty()) }
    var relationships by rememberSaveable { mutableStateOf(before?.relationships.orEmpty()) }
    var openThreads by rememberSaveable { mutableStateOf(before?.openThreads.orEmpty()) }
    var writingRecap by rememberSaveable { mutableStateOf(before?.hasNotes == true) }
    var removing by rememberSaveable { mutableStateOf(false) }
    val cleanedTitle = cleanConversationTitle(title)
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        modifier = viewport.widthIn(max = 480.dp).fillMaxWidth(0.9f),
        properties = properties,
        title = { Text(if (before == null) labels.add else labels.edit) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= MAX_CONVERSATION_TITLE_LENGTH) title = it },
                    label = { Text(labels.title) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    enabled = !saving,
                )
                if (writingRecap) {
                    ChapterNoteField(events, { events = it }, labels.events, !saving)
                    ChapterNoteField(relationships, { relationships = it }, labels.relationships, !saving)
                    ChapterNoteField(openThreads, { openThreads = it }, labels.openThreads, !saving)
                } else {
                    TextButton(onClick = { writingRecap = true }, enabled = !saving) { Text(labels.writeRecap) }
                }
                if (before != null) {
                    TextButton(onClick = { removing = true }, enabled = !saving) {
                        Text(labels.remove, color = MaterialTheme.colorScheme.error)
                    }
                }
                if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(
                enabled = cleanedTitle.isNotEmpty() && !saving,
                modifier = Modifier.heightIn(min = 48.dp),
                onClick = {
                    onSave(ChatChapter(cleanedTitle, events.trim(), relationships.trim(), openThreads.trim()))
                },
            ) { Text(labels.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(labels.cancel)
            }
        },
    )
    if (removing && before != null) {
        ConfirmRemovalDialog(
            itemName = before.title,
            heading = labels.remove,
            message = labels.confirmRemove,
            removeLabel = labels.remove,
            dismissLabel = labels.cancel,
            onDismiss = { removing = false },
            onRemove = {
                removing = false
                onSave(null)
            },
        )
    }
}

@Composable
private fun ChapterNoteField(value: String, update: (String) -> Unit, label: String, enabled: Boolean) {
    OutlinedTextField(
        value = value,
        onValueChange = { if (it.length <= MAX_CHAPTER_NOTE_LENGTH) update(it) },
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        minLines = 2,
        maxLines = 4,
    )
}

@Composable
internal fun ChaptersDialog(
    chapters: List<Pair<Int, ChatChapter>>,
    labels: ChapterLabels,
    interactive: Boolean,
    onDismiss: () -> Unit,
    onJump: (Int) -> Unit,
    onEdit: (Int) -> Unit,
    onAddToMemory: (ChatChapter, String) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(labels.chapters) },
        text = {
            if (chapters.isEmpty()) Text(labels.empty)
            else LazyColumn(Modifier.heightIn(max = 384.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(chapters, key = { (index, _) -> index }) { (index, chapter) ->
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val notes = labels.notes(chapter)
                        TextButton(onClick = { onJump(index) }) {
                            Text(chapter.title, style = MaterialTheme.typography.titleMedium)
                        }
                        for ((label, value) in notes) {
                            Column {
                                Text(label, style = MaterialTheme.typography.labelMedium)
                                Text(value, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        if (interactive) FlowRow {
                            TextButton(onClick = { onEdit(index) }) { Text(labels.edit) }
                            if (notes.isNotEmpty()) TextButton(onClick = {
                                val recap = notes.joinToString("\n\n") { (label, value) -> "$label\n$value" }
                                onAddToMemory(chapter, recap)
                            }) { Text(labels.addToMemory) }
                        }
                        if (index != chapters.last().first) HorizontalDivider()
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(labels.close) } },
    )
}
