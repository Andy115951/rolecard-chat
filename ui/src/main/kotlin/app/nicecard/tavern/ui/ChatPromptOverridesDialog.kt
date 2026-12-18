package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.ChatPromptOverrides

internal data class ChatPromptOverridesLabels(
    val title: String,
    val hint: String,
    val scenario: String,
    val examples: String,
    val systemPrompt: String,
    val lengthWarning: String,
    val save: String,
    val cancel: String,
)

@Composable
internal fun ChatPromptOverridesDialog(
    initial: ChatPromptOverrides,
    labels: ChatPromptOverridesLabels,
    saving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (ChatPromptOverrides) -> Unit,
) {
    var scenario by rememberSaveable { mutableStateOf(initial.scenario) }
    var examples by rememberSaveable { mutableStateOf(initial.examples) }
    var systemPrompt by rememberSaveable { mutableStateOf(initial.systemPrompt) }
    val updated = ChatPromptOverrides(scenario.ifBlank { "" }, examples.ifBlank { "" }, systemPrompt.ifBlank { "" })

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.9f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(labels.title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(labels.hint, style = MaterialTheme.typography.bodySmall)
                PromptOverrideInput(scenario, { scenario = it }, labels.scenario, labels.lengthWarning, !saving)
                PromptOverrideInput(examples, { examples = it }, labels.examples, labels.lengthWarning, !saving)
                PromptOverrideInput(systemPrompt, { systemPrompt = it }, labels.systemPrompt, labels.lengthWarning, !saving)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton({ onSave(updated) }, Modifier.heightIn(min = 48.dp), enabled = !saving && updated != initial) {
                Text(labels.save)
            }
        },
        dismissButton = {
            TextButton(onDismiss, Modifier.heightIn(min = 48.dp), enabled = !saving) { Text(labels.cancel) }
        },
    )
}

@Composable
private fun PromptOverrideInput(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    lengthWarning: String,
    enabled: Boolean,
) {
    MessageInput(
        value, onChange, label, lengthWarning, Modifier.fillMaxWidth(),
        maxLines = 5, enabled = enabled, maxLength = ChatPromptOverrides.MAX_FIELD_CHARS,
    )
}
