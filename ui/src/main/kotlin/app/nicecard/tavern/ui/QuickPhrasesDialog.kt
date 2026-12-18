package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.MAX_CHAT_DRAFT_LENGTH
import app.nicecard.tavern.MAX_CONVERSATION_TITLE_LENGTH
import app.nicecard.tavern.QuickPhrase
import app.nicecard.tavern.appendQuickPhrase
import app.nicecard.tavern.cleanConversationTitle
import app.nicecard.tavern.quickPhraseName

internal data class QuickPhraseLabels(
    val title: String,
    val create: String,
    val saveDraft: String,
    val edit: String,
    val editTitle: String,
    val editNamed: (String) -> String,
    val empty: String,
    val appendHint: String,
    val insertHint: String,
    val appendAtEnd: String,
    val search: String,
    val clear: String,
    val noMatches: String,
    val name: String,
    val text: String,
    val duplicate: String,
    val tooLong: String,
    val draftFull: String,
    val save: String,
    val remove: String,
    val confirmRemove: String,
    val removeMessage: String,
    val close: String,
    val cancel: String,
)

@Composable
internal fun QuickPhrasesDialog(
    phrases: List<QuickPhrase>,
    draft: TextFieldValue,
    labels: QuickPhraseLabels,
    working: Boolean,
    error: String?,
    close: () -> Unit,
    insert: (TextFieldValue) -> Unit,
    save: (QuickPhrase, QuickPhrase?, () -> Unit) -> Unit,
    remove: (QuickPhrase, () -> Unit) -> Unit,
) {
    var editorOpen by rememberSaveable { mutableStateOf(false) }
    var originalName by rememberSaveable { mutableStateOf<String?>(null) }
    var name by rememberSaveable { mutableStateOf("") }
    var text by rememberSaveable { mutableStateOf("") }
    var deleting by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var draftFull by rememberSaveable { mutableStateOf(false) }
    var appendAtEnd by rememberSaveable { mutableStateOf(false) }
    val canInsertAtCursor = draft.selection != TextRange(draft.text.length)
    val append = appendAtEnd || !canInsertAtCursor
    fun openEditor(phrase: QuickPhrase?) {
        originalName = phrase?.name
        text = phrase?.text ?: draft.text
        name = phrase?.name.orEmpty()
        editorOpen = true
    }
    if (editorOpen) {
        val original = originalName?.let { key -> phrases.firstOrNull { it.name == key } }
        if (deleting && original != null) {
            ConfirmRemovalDialog(
                itemName = original.name,
                heading = labels.confirmRemove,
                message = labels.removeMessage,
                removeLabel = labels.remove,
                dismissLabel = labels.cancel,
                onDismiss = { deleting = false },
                onRemove = {
                    deleting = false
                    remove(original) { editorOpen = false }
                },
            )
            return
        }
        val displayName = cleanConversationTitle(name).ifEmpty { quickPhraseName(text) }
        val duplicate = phrases.any { it != original && it.name.equals(displayName, ignoreCase = true) }
        AlertDialog(
            onDismissRequest = { if (!working) editorOpen = false },
            modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.9f),
            properties = DialogProperties(usePlatformDefaultWidth = false),
            title = { Text(if (original == null) labels.create else labels.editTitle) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= MAX_CONVERSATION_TITLE_LENGTH) name = it },
                        singleLine = true,
                        enabled = !working,
                        label = { Text(labels.name) },
                        isError = duplicate,
                        supportingText = if (duplicate) {
                            { Text(labels.duplicate, Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
                        } else null,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    MessageInput(text, { text = it }, labels.text, labels.tooLong, Modifier.fillMaxWidth(), maxLines = 6, enabled = !working)
                    if (original != null) {
                        TextButton(
                            onClick = { deleting = true },
                            enabled = !working,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(labels.remove) }
                    }
                    error?.let { PhraseError(it) }
                }
            },
            confirmButton = {
                Button(
                    onClick = { save(QuickPhrase(displayName, text), original) { editorOpen = false } },
                    enabled = !working && text.isNotBlank() && displayName.isNotEmpty() && !duplicate &&
                        (displayName != original?.name || text != original?.text),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(labels.save) }
            },
            dismissButton = {
                TextButton(onClick = { editorOpen = false }, enabled = !working, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(labels.cancel)
                }
            },
        )
        return
    }

    val matching = remember(phrases, query) {
        val term = query.trim()
        phrases.filter { it.name.contains(term, ignoreCase = true) || it.text.contains(term, ignoreCase = true) }
    }
    AlertDialog(
        onDismissRequest = { if (!working) close() },
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.9f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(labels.title) },
        text = {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    val hint = when {
                        phrases.isEmpty() -> labels.empty
                        append -> labels.appendHint
                        else -> labels.insertHint
                    }
                    Text(hint, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (canInsertAtCursor && phrases.isNotEmpty()) FilterChip(
                        selected = appendAtEnd,
                        onClick = {
                            appendAtEnd = !appendAtEnd
                            draftFull = false
                        },
                        label = { Text(labels.appendAtEnd) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
                if (phrases.size > 4 || query.isNotEmpty()) {
                    item { ConversationSearchField(query, { query = it; draftFull = false }, labels.search, labels.clear) }
                }
                if (matching.isEmpty() && phrases.isNotEmpty()) item { Text(labels.noMatches) }
                if (draftFull) item { PhraseError(labels.draftFull) }
                error?.let { item { PhraseError(it) } }
                items(matching, key = QuickPhrase::name) { phrase ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(phrase.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        phrase.text, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            },
                            onClick = {
                                val updated = if (append) {
                                    appendQuickPhrase(draft.text, phrase)?.let { TextFieldValue(it, TextRange(it.length)) }
                                } else insertAtSelection(draft, phrase)
                                if (updated == null) draftFull = true else insert(updated)
                            },
                            enabled = !working,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        )
                        val spokenEdit = labels.editNamed(phrase.name)
                        TextButton(
                            onClick = { openEditor(phrase) },
                            enabled = !working,
                            modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = spokenEdit },
                        ) { Text(labels.edit) }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { openEditor(null) }, enabled = !working, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (draft.text.isBlank()) labels.create else labels.saveDraft)
            }
        },
        dismissButton = {
            TextButton(onClick = close, enabled = !working, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.close) }
        },
    )
}

private fun insertAtSelection(draft: TextFieldValue, phrase: QuickPhrase): TextFieldValue? {
    val start = draft.selection.min
    val end = draft.selection.max
    if (draft.text.length - (end - start) + phrase.text.length > MAX_CHAT_DRAFT_LENGTH) return null
    val text = draft.text.replaceRange(start, end, phrase.text)
    return TextFieldValue(text, TextRange(start + phrase.text.length))
}

@Composable
private fun PhraseError(text: String) {
    Text(text, color = MaterialTheme.colorScheme.error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
}
