package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.MAX_CHAT_DRAFT_LENGTH

data class DraftEditorLabels(
    val expand: String,
    val title: String,
    val field: String,
    val lengthWarning: String,
    val save: String,
    val send: String,
    val cancel: String,
    val discardTitle: String,
    val discardMessage: String,
    val discard: String,
    val keepEditing: String,
    val attachmentCount: String? = null,
)

@Composable
internal fun DraftEditorDialog(
    draft: String,
    labels: DraftEditorLabels,
    viewport: Modifier,
    properties: DialogProperties,
    enabled: Boolean,
    hasAttachments: Boolean,
    dismiss: () -> Unit,
    save: (TextFieldValue) -> Unit,
    send: ((String) -> Unit)?,
    initialSelection: TextRange? = null,
) {
    var input by rememberSaveable(draft, stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(draft, selection = initialSelection ?: TextRange(draft.length)))
    }
    val text = input.text
    var confirmingDiscard by rememberSaveable { mutableStateOf(false) }
    val changed = text != draft
    val valid = enabled && text.length <= MAX_CHAT_DRAFT_LENGTH
    val canSave = valid && (changed || (initialSelection != null && input.selection != initialSelection))
    val canSend = valid && send != null && (text.isNotBlank() || hasAttachments)
    val inputFocus = remember { FocusRequester() }
    val handledShortcuts = remember { mutableSetOf<Key>() }
    val submit: () -> Unit = { if (canSend && !confirmingDiscard) send?.invoke(text) }
    val requestDismiss: () -> Unit = {
        if (changed) confirmingDiscard = true else dismiss()
    }

    Dialog(onDismissRequest = requestDismiss, properties = properties) {
        BoxWithConstraints(viewport, contentAlignment = Alignment.Center) {
            val compact = maxHeight < 240.dp
            val attachments = labels.attachmentCount
            Surface(
                modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(0.94f)
                    .heightIn(max = 680.dp).fillMaxHeight(if (compact) 1f else 0.9f)
                    .semantics { if (compact) paneTitle = labels.title },
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.large,
            ) {
                Column(
                    Modifier.padding(horizontal = 16.dp, vertical = if (compact) 4.dp else 16.dp)
                        .chatComposerShortcuts(handledShortcuts, submit),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp),
                ) {
                    if (!compact) Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(labels.title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                        attachments?.let {
                            Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    MessageInput(
                        value = input,
                        onValueChange = { input = it },
                        label = if (compact && attachments != null) "${labels.field} · $attachments" else labels.field,
                        lengthWarning = labels.lengthWarning,
                        modifier = Modifier.weight(1f).fillMaxWidth().focusRequester(inputFocus),
                        maxLines = Int.MAX_VALUE,
                        enabled = enabled,
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    ) {
                        TextButton(onClick = requestDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(labels.cancel)
                        }
                        if (send == null) {
                            Button(
                                onClick = { save(input) },
                                enabled = canSave,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) { Text(labels.save) }
                        } else {
                            TextButton(
                                onClick = { save(input) },
                                enabled = canSave,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) { Text(labels.save) }
                            Button(
                                onClick = submit,
                                enabled = canSend,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) { Text(labels.send) }
                        }
                    }
                }
            }
            LaunchedEffect(confirmingDiscard) {
                handledShortcuts.clear()
                if (!confirmingDiscard) inputFocus.requestFocus()
            }
        }
        if (confirmingDiscard) {
            val keepEditing = { confirmingDiscard = false }
            AlertDialog(
                onDismissRequest = keepEditing,
                title = { Text(labels.discardTitle) },
                text = { Text(labels.discardMessage) },
                dismissButton = {
                    TextButton(onClick = keepEditing, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(labels.keepEditing)
                    }
                },
                confirmButton = {
                    TextButton(onClick = dismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(labels.discard, color = MaterialTheme.colorScheme.error)
                    }
                },
            )
        }
    }
}
