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
import androidx.compose.material3.Button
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
import app.nicecard.tavern.AdvancedSampling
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
    val customHistory: String,
    val historyCharacters: String,
    val historyCharactersRange: String,
    val save: String,
    val saveAndRetry: String,
    val cancel: String,
    val advancedSampling: AdvancedSamplingLabels,
    val deepSeekThinking: DeepSeekThinkingLabels? = null,
    val fixedTemperatureHint: String? = null,
)

internal data class AdvancedSamplingLabels(
    val show: String,
    val hide: String,
    val hint: String,
    val topP: String,
    val topPHint: String,
    val topPRange: String,
    val frequencyPenalty: String,
    val frequencyHint: String,
    val presencePenalty: String,
    val presenceHint: String,
    val penaltyRange: String,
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
    showHistoryFirst: Boolean = false,
    onSaveAndRetry: ((GenerationSettings) -> Unit)? = null,
) {
    var temperature by rememberSaveable(initial) { mutableStateOf(initial.temperature?.toString().orEmpty()) }
    var maxOutputTokens by rememberSaveable(initial) { mutableStateOf(initial.maxOutputTokens?.toString().orEmpty()) }
    var historyPresetId by rememberSaveable(initial) { mutableStateOf(initial.historyLength.storedId) }
    var customHistory by rememberSaveable(initial) { mutableStateOf(initial.historyLength is HistoryLength.Custom) }
    var historyCharacters by rememberSaveable(initial) {
        mutableStateOf((initial.historyLength as? HistoryLength.Custom)?.characters?.toString().orEmpty())
    }
    var deepSeekThinking by rememberSaveable(initial) { mutableStateOf(initial.deepSeekThinking) }
    var topP by rememberSaveable(initial) { mutableStateOf(initial.advancedSampling.topP?.toString().orEmpty()) }
    var frequency by rememberSaveable(initial) { mutableStateOf(initial.advancedSampling.frequencyPenalty?.toString().orEmpty()) }
    var presence by rememberSaveable(initial) { mutableStateOf(initial.advancedSampling.presencePenalty?.toString().orEmpty()) }
    var samplingOpen by rememberSaveable(initial) { mutableStateOf(!initial.advancedSampling.isEmpty) }
    val sampling = temperature.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it in 0.0..2.0 }
    val topPValue = topP.decimalIn(AdvancedSampling.TOP_P_RANGE)
    val frequencyValue = frequency.decimalIn(AdvancedSampling.PENALTY_RANGE)
    val presenceValue = presence.decimalIn(AdvancedSampling.PENALTY_RANGE)
    val invalidTopP = topP.isNotBlank() && topPValue == null
    val invalidFrequency = frequency.isNotBlank() && frequencyValue == null
    val invalidPresence = presence.isNotBlank() && presenceValue == null
    val invalidSampling = invalidTopP || invalidFrequency || invalidPresence
    val tokenLimit = maxOutputTokens.trim().toIntOrNull()?.takeIf { it > 0 }
    val invalidTemperature = temperature.isNotBlank() && sampling == null
    val editTemperature = labels.fixedTemperatureHint == null
    val invalidTokenLimit = maxOutputTokens.isNotBlank() && tokenLimit == null
    val length = if (customHistory) {
        historyCharacters.trim().toIntOrNull()?.let { HistoryLength.customOrNull(it) }
    } else HistoryLength.fromId(historyPresetId)
    val updated = if (invalidTemperature || invalidTokenLimit || invalidSampling || length == null) null
    else GenerationSettings(sampling, tokenLimit, length, deepSeekThinking, AdvancedSampling(topPValue, frequencyValue, presenceValue))
    var presetsOpen by rememberSaveable { mutableStateOf(false) }
    if (presetsOpen) {
        GenerationPresetsDialog(
            controls = presets,
            settings = updated,
            apply = { selected ->
                temperature = selected.temperature?.toString().orEmpty()
                maxOutputTokens = selected.maxOutputTokens?.toString().orEmpty()
                val selectedLength = selected.historyLength
                customHistory = selectedLength is HistoryLength.Custom
                historyPresetId = selectedLength.storedId
                historyCharacters = if (customHistory) selectedLength.characters.toString() else ""
                deepSeekThinking = selected.deepSeekThinking
                topP = selected.advancedSampling.topP?.toString().orEmpty()
                frequency = selected.advancedSampling.frequencyPenalty?.toString().orEmpty()
                presence = selected.advancedSampling.presencePenalty?.toString().orEmpty()
                samplingOpen = !selected.advancedSampling.isEmpty
                presetsOpen = false
            },
            close = { presetsOpen = false },
        )
        return
    }

    val historyControls: @Composable () -> Unit = {
        Column(Modifier.selectableGroup()) {
            Text(labels.historyLength, style = MaterialTheme.typography.titleSmall)
            Text(labels.historyLengthHint, color = MaterialTheme.colorScheme.onSurfaceVariant)
            for (preset in HistoryLength.presets) {
                HistoryLengthChoice(labels.historyOption(preset), !customHistory && length == preset, enabled = !saving) {
                    historyPresetId = preset.storedId
                    customHistory = false
                }
            }
            HistoryLengthChoice(labels.customHistory, customHistory, enabled = !saving) {
                if (historyCharacters.isEmpty()) historyCharacters = HistoryLength.fromId(historyPresetId).characters.toString()
                customHistory = true
            }
        }
        if (customHistory) OutlinedTextField(
            value = historyCharacters,
            onValueChange = { historyCharacters = it },
            modifier = Modifier.fillMaxWidth(),
            enabled = !saving,
            label = { Text(labels.historyCharacters) },
            supportingText = { Text(labels.historyCharactersRange) },
            isError = length == null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
    }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.9f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(labels.title) },
        text = {
            val focus = LocalFocusManager.current
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (showHistoryFirst) historyControls()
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
                if (editTemperature) {
                    val advanced = labels.advancedSampling
                    TextButton(
                        onClick = { focus.clearFocus(); samplingOpen = !samplingOpen },
                        enabled = !saving && !invalidSampling,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(if (samplingOpen) advanced.hide else advanced.show) }
                    if (samplingOpen) {
                        Text(advanced.hint, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        SamplingField(topP, { topP = it }, advanced.topP, advanced.topPHint, advanced.topPRange,
                            invalidTopP, !saving, KeyboardType.Decimal)
                        // A text keyboard makes the minus sign available on Android.
                        SamplingField(frequency, { frequency = it }, advanced.frequencyPenalty, advanced.frequencyHint,
                            advanced.penaltyRange, invalidFrequency, !saving, KeyboardType.Text)
                        SamplingField(presence, { presence = it }, advanced.presencePenalty, advanced.presenceHint,
                            advanced.penaltyRange, invalidPresence, !saving, KeyboardType.Text)
                    }
                }
                val canResetThinking = labels.deepSeekThinking != null && deepSeekThinking != DeepSeekThinking.Default
                val canResetSampling = editTemperature && (topP.isNotEmpty() || frequency.isNotEmpty() || presence.isNotEmpty())
                if ((editTemperature && temperature.isNotEmpty()) || maxOutputTokens.isNotEmpty() || canResetThinking || canResetSampling) TextButton(
                    onClick = {
                        if (editTemperature) temperature = ""
                        maxOutputTokens = ""
                        if (canResetThinking) deepSeekThinking = DeepSeekThinking.Default
                        if (canResetSampling) {
                            topP = ""
                            frequency = ""
                            presence = ""
                        }
                    },
                    enabled = !saving,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(labels.defaults) }
                if (!showHistoryFirst) historyControls()
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            val canSave = !saving && updated != null && updated != initial
            TextButton(
                onClick = { updated?.let(onSave) }, enabled = canSave,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(labels.save) }
            if (onSaveAndRetry != null) Button(
                onClick = { updated?.let(onSaveAndRetry) }, enabled = canSave,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(labels.saveAndRetry) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.cancel) }
        },
    )
}

private fun String.decimalIn(range: ClosedFloatingPointRange<Double>): Double? =
    trim().replace(',', '.').replace('−', '-').toDoubleOrNull()?.takeIf { it in range }

@Composable
private fun SamplingField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    hint: String,
    range: String,
    invalid: Boolean,
    enabled: Boolean,
    keyboard: KeyboardType,
) {
    OutlinedTextField(
        value, onChange, Modifier.fillMaxWidth(), enabled = enabled,
        label = { Text(label) }, supportingText = { Text(if (invalid) range else hint) },
        isError = invalid, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard, autoCorrectEnabled = false),
    )
}

@Composable
private fun HistoryLengthChoice(label: String, selected: Boolean, enabled: Boolean, select: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(
            selected = selected, enabled = enabled, role = Role.RadioButton, onClick = select,
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled)
        Text(label, Modifier.padding(start = 12.dp))
    }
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
