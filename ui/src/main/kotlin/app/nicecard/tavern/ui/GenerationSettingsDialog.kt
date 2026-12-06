package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.DeepSeekThinking
import app.nicecard.tavern.GenerationSettings
import app.nicecard.tavern.HistoryLength

internal data class GenerationSettingsLabels(
    val title: String,
    val hint: String,
    val temperature: String,
    val temperatureHint: String,
    val invalidTemperature: String,
    val maxOutputTokens: String,
    val maxOutputTokensHint: String,
    val invalidMaxOutputTokens: String,
    val defaults: String,
    val historyLength: String,
    val historyLengthHint: String,
    val historyOption: @Composable (HistoryLength) -> String,
    val save: String,
    val cancel: String,
    val deepSeekThinking: DeepSeekThinkingLabels? = null,
    val fixedTemperatureHint: String? = null,
)

internal data class DeepSeekThinkingLabels(
    val title: String,
    val hint: String,
    val option: @Composable (DeepSeekThinking) -> String,
)

@Composable
internal fun GenerationSettingsDialog(
    initial: GenerationSettings,
    labels: GenerationSettingsLabels,
    presets: GenerationPresetControls,
    saving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (GenerationSettings) -> Unit,
) {
    var temperature by rememberSaveable(initial) { mutableStateOf(initial.temperature?.toString().orEmpty()) }
    var maxOutputTokens by rememberSaveable(initial) { mutableStateOf(initial.maxOutputTokens?.toString().orEmpty()) }
    var historyLength by rememberSaveable(initial) { mutableStateOf(initial.historyLength) }
    var deepSeekThinking by rememberSaveable(initial) { mutableStateOf(initial.deepSeekThinking) }
    val sampling = temperature.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it in 0.0..2.0 }
    val tokenLimit = maxOutputTokens.trim().toIntOrNull()?.takeIf { it > 0 }
    val invalidTemperature = temperature.isNotBlank() && sampling == null
    val editTemperature = labels.fixedTemperatureHint == null
    val invalidTokenLimit = maxOutputTokens.isNotBlank() && tokenLimit == null
    val updated = if (invalidTemperature || invalidTokenLimit) null
    else GenerationSettings(sampling, tokenLimit, historyLength, deepSeekThinking)
    var presetsOpen by rememberSaveable { mutableStateOf(false) }
    if (presetsOpen) {
        GenerationPresetsDialog(
            controls = presets,
            settings = updated,
            apply = { selected ->
                temperature = selected.temperature?.toString().orEmpty()
                maxOutputTokens = selected.maxOutputTokens?.toString().orEmpty()
                historyLength = selected.historyLength
                deepSeekThinking = selected.deepSeekThinking
                presetsOpen = false
            },
            close = { presetsOpen = false },
        )
        return
    }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.9f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(labels.title) },
        text = {
            val focus = LocalFocusManager.current
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(
                    onClick = { focus.clearFocus(); presetsOpen = true },
                    enabled = !saving,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(presets.labels.title) }
                labels.deepSeekThinking?.let {
                    DeepSeekThinkingMenu(deepSeekThinking, it, enabled = !saving, onSelect = { deepSeekThinking = it })
                }
                Text(labels.hint, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (editTemperature) OutlinedTextField(
                    temperature, { temperature = it }, Modifier.fillMaxWidth(), enabled = !saving,
                    label = { Text(labels.temperature) },
                    supportingText = { Text(if (invalidTemperature) labels.invalidTemperature else labels.temperatureHint) },
                    isError = invalidTemperature, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                ) else Text(requireNotNull(labels.fixedTemperatureHint), color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    maxOutputTokens, { maxOutputTokens = it }, Modifier.fillMaxWidth(), enabled = !saving,
                    label = { Text(labels.maxOutputTokens) },
                    supportingText = { Text(if (invalidTokenLimit) labels.invalidMaxOutputTokens else labels.maxOutputTokensHint) },
                    isError = invalidTokenLimit, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                val canResetThinking = labels.deepSeekThinking != null && deepSeekThinking != DeepSeekThinking.Default
                if ((editTemperature && temperature.isNotEmpty()) || maxOutputTokens.isNotEmpty() || canResetThinking) TextButton(
                    onClick = {
                        if (editTemperature) temperature = ""
                        maxOutputTokens = ""
                        if (canResetThinking) deepSeekThinking = DeepSeekThinking.Default
                    },
                    enabled = !saving,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(labels.defaults) }
                Column(Modifier.selectableGroup()) {
                    Text(labels.historyLength, style = MaterialTheme.typography.titleSmall)
                    Text(labels.historyLengthHint, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    for (length in HistoryLength.entries) {
                        val selected = historyLength == length
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(
                                selected = selected, enabled = !saving, role = Role.RadioButton,
                                onClick = { historyLength = length },
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = selected, onClick = null, enabled = !saving)
                            Text(labels.historyOption(length), Modifier.padding(start = 12.dp))
                        }
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { updated?.let(onSave) }, enabled = !saving && updated != null && updated != initial,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(labels.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.cancel) }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeepSeekThinkingMenu(
    selected: DeepSeekThinking,
    labels: DeepSeekThinkingLabels,
    enabled: Boolean,
    onSelect: (DeepSeekThinking) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = enabled && it }) {
        OutlinedTextField(
            value = labels.option(selected),
            onValueChange = {},
            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled).fillMaxWidth(),
            enabled = enabled,
            readOnly = true,
            label = { Text(labels.title) },
            supportingText = { Text(labels.hint) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            for (choice in DeepSeekThinking.entries) {
                DropdownMenuItem(
                    text = { Text(labels.option(choice)) },
                    onClick = {
                        expanded = false
                        onSelect(choice)
                    },
                )
            }
        }
    }
}
