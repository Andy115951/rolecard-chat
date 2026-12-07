package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.ModelError
import app.nicecard.tavern.MAX_CHAT_DRAFT_LENGTH
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

data class EditMessageLabels(
    val title: String,
    val hint: String,
    val field: String,
    val lengthWarning: String,
    val confirm: String,
    val cancel: String,
)

data class EditMessageSuggestion(
    val action: String,
    val stop: String,
    val pending: String,
    val ready: String,
    val hint: String,
    val enabled: Boolean,
    val request: suspend (String) -> String,
    val errorText: (String?) -> String,
    val requiresText: Boolean = false,
    val undo: String? = null,
)

data class MessageTextAction(val label: String, val invoke: (String) -> Unit)

data class EditMessageAttachment(
    val hasImage: Boolean,
    val changed: Boolean,
    val loading: Boolean,
    val emptyMessage: String,
    val controls: @Composable (Boolean) -> Unit,
)

@Composable
fun EditMessageDialog(
    before: String,
    maxLength: Int,
    trimText: Boolean,
    labels: EditMessageLabels,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    allowEmpty: Boolean = false,
    saving: Boolean = false,
    error: String? = null,
    suggestion: EditMessageSuggestion? = null,
    alternateAction: MessageTextAction? = null,
    secondarySave: MessageTextAction? = null,
    scrollable: Boolean = suggestion != null || alternateAction != null || secondarySave != null,
    initialText: String = before,
    maxInputLength: Int = maxLength,
    inputLengthWarning: String = labels.lengthWarning,
    attachment: EditMessageAttachment? = null,
) {
    // A pasted message can temporarily exceed the editor limit.
    val savedLength = maxOf(maxInputLength, MAX_CHAT_DRAFT_LENGTH)
    var text by rememberSaveable(
        before, initialText,
        stateSaver = Saver(
            save = { text -> text.takeIf { initialText == before || it.length <= savedLength } },
            restore = { it },
        ),
    ) { mutableStateOf(initialText) }
    val scope = rememberCoroutineScope()
    var request by remember { mutableStateOf<Job?>(null) }
    var suggestionError by remember { mutableStateOf<String?>(null) }
    var suggestionReady by remember { mutableStateOf(false) }
    var beforeSuggestion by rememberSaveable(before, initialText) { mutableStateOf<String?>(null) }
    val drafting = request != null
    val edited = if (trimText && (attachment == null || text != before)) text.trim() else text
    val unchangedText = attachment != null && text == before
    val validContent = allowEmpty || edited.isNotBlank() || attachment?.hasImage == true
    val validLength = text.length <= maxLength || unchangedText
    val canSave = !saving && !drafting && attachment?.loading != true && validContent && validLength &&
        (edited != before || attachment?.changed == true)
    val scroll = scrollable || attachment != null
    val maxDialogWidth = if (secondarySave == null) 480.dp else 600.dp
    val dialogWidth = if (scroll) Modifier.widthIn(max = maxDialogWidth).fillMaxWidth(0.9f) else Modifier
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        modifier = dialogWidth,
        properties = DialogProperties(usePlatformDefaultWidth = !scroll),
        title = { Text(labels.title) },
        text = {
            val modifier = if (scroll) Modifier.verticalScroll(rememberScrollState()) else Modifier
            Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!scroll && suggestion == null) Text(labels.hint)
                MessageInput(
                    text,
                    {
                        text = it
                        suggestionReady = false
                    },
                    labels.field,
                    inputLengthWarning,
                    modifier = Modifier.fillMaxWidth(), maxLines = 5, enabled = !saving && !drafting, maxLength = maxInputLength,
                )
                if (text.length in (maxLength + 1)..maxInputLength) {
                    Text(labels.lengthWarning, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                attachment?.let {
                    it.controls(!saving && !drafting)
                    if (!validContent && !it.loading) Text(
                        it.emptyMessage, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (suggestion != null) {
                    val focus = LocalFocusManager.current
                    Column {
                        TextButton(
                            onClick = {
                                val pending = request
                                if (pending != null) {
                                    request = null
                                    pending.cancel()
                                } else {
                                    suggestionError = null
                                    suggestionReady = false
                                    focus.clearFocus()
                                    val originalText = text
                                    val job = scope.launch(start = CoroutineStart.LAZY) {
                                        try {
                                            val replacement = suggestion.request(edited)
                                            ensureActive()
                                            if (suggestion.undo != null && replacement != originalText) beforeSuggestion = originalText
                                            text = replacement
                                            suggestionReady = true
                                        } catch (cancelled: CancellationException) {
                                            throw cancelled
                                        } catch (failure: Exception) {
                                            ensureActive()
                                            suggestionError = suggestion.errorText((failure as? ModelError)?.reason)
                                        } finally {
                                            if (request == coroutineContext[Job]) request = null
                                        }
                                    }
                                    request = job
                                    job.start()
                                }
                            },
                            enabled = drafting || (!saving && suggestion.enabled && text.length <= maxInputLength &&
                                (!suggestion.requiresText || edited.isNotBlank())),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(if (drafting) suggestion.stop else suggestion.action) }
                        val original = beforeSuggestion
                        val undo = suggestion.undo
                        if (original != null && undo != null) {
                            TextButton(
                                onClick = {
                                    text = original
                                    beforeSuggestion = null
                                    suggestionReady = false
                                    suggestionError = null
                                },
                                enabled = !drafting && !saving,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) { Text(undo) }
                        }
                        Text(
                            when {
                                drafting -> suggestion.pending
                                suggestionError != null -> suggestionError.orEmpty()
                                suggestionReady -> suggestion.ready
                                else -> suggestion.hint
                            },
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            color = if (suggestionError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                if (scroll || suggestion != null) Text(labels.hint, style = MaterialTheme.typography.bodySmall)
                if (alternateAction != null) TextButton(
                    onClick = { alternateAction.invoke(edited) },
                    enabled = canSave,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(alternateAction.label) }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                if (secondarySave != null) TextButton(
                    onClick = { secondarySave.invoke(edited) },
                    enabled = canSave,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(secondarySave.label) }
                TextButton(
                    onClick = { onSave(edited) },
                    enabled = canSave,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(labels.confirm) }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.cancel) }
        },
    )
}
