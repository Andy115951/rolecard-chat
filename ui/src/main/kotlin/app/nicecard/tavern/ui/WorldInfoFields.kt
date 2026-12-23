package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Switch
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.nicecard.tavern.LoreKeyFormat
import app.nicecard.tavern.LoreSpeakerFilter
import app.nicecard.tavern.LoreSpeakerMode
import app.nicecard.tavern.LoreTiming
import app.nicecard.tavern.WorldInfo
import app.nicecard.tavern.WorldInfoEntryRules
import app.nicecard.tavern.parseLoreGroups

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LorePlacementMenu(
    selected: WorldInfoPlacement,
    includeImported: Boolean,
    labels: WorldInfoRuleLabels,
    enabled: Boolean,
    modifier: Modifier,
    onSelect: (WorldInfoPlacement) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val attachesToNote = selected == WorldInfoPlacement.BeforeAuthorNote || selected == WorldInfoPlacement.AfterAuthorNote
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = enabled && it },
        modifier = modifier,
    ) {
        OutlinedTextField(
            value = labels.placement(selected),
            onValueChange = {},
            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled).fillMaxWidth(),
            enabled = enabled,
            readOnly = true,
            singleLine = true,
            label = { Text(labels.position) },
            supportingText = if (attachesToNote) ({ Text(labels.authorNoteHint) }) else null,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            for (choice in WorldInfoPlacement.entries) {
                if (choice == WorldInfoPlacement.Imported && !includeImported) continue
                DropdownMenuItem(
                    text = { Text(labels.placement(choice)) },
                    onClick = {
                        expanded = false
                        onSelect(choice)
                    },
                )
            }
        }
    }
}

@Composable
internal fun TrialEntryButton(title: String?, enabled: Boolean, open: () -> Unit) {
    if (title != null) TextButton(
        onClick = open,
        enabled = enabled,
        modifier = Modifier.heightIn(min = 48.dp),
    ) { Text(title) }
}

@Composable
internal fun <T> OptionChips(
    values: List<T>,
    enabled: Boolean,
    label: (T) -> String,
    selected: (T) -> Boolean,
    choose: (T) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (value in values) {
            FilterChip(
                selected = selected(value), onClick = { choose(value) }, label = { Text(label(value)) },
                enabled = enabled, modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }
}

internal class LoreSpeakerForm(
    initial: LoreSpeakerFilter,
    val mode: MutableState<LoreSpeakerMode>,
    val names: MutableState<String>,
    val tags: MutableState<String>,
) {
    val modes = LoreSpeakerMode.entries.filter { it != LoreSpeakerMode.Imported || initial.mode == LoreSpeakerMode.Imported }
    val restricted = mode.value == LoreSpeakerMode.Only || mode.value == LoreSpeakerMode.Except
    val filter = if (restricted) LoreSpeakerFilter(mode.value, names.value.terms(), tags.value.terms())
    else LoreSpeakerFilter(mode.value)

    private fun String.terms(): List<String> = lineSequence().map(String::trim)
        .filter(String::isNotEmpty).distinctBy(String::lowercase).toList()
}

@Composable
internal fun rememberLoreSpeakerForm(entryId: String?, initial: LoreSpeakerFilter) = LoreSpeakerForm(
    initial,
    mode = rememberSaveable(entryId) { mutableStateOf(initial.mode) },
    names = rememberSaveable(entryId) { mutableStateOf(initial.names.joinToString("\n")) },
    tags = rememberSaveable(entryId) { mutableStateOf(initial.tags.joinToString("\n")) },
)

@Composable
internal fun LoreSpeakerFields(form: LoreSpeakerForm, labels: WorldInfoSpeakerLabels, saving: Boolean) {
    Text(labels.title, style = MaterialTheme.typography.titleSmall)
    OptionChips(form.modes, !saving, labels.mode, { it == form.mode.value }, { form.mode.value = it })
    if (form.mode.value == LoreSpeakerMode.Imported) {
        Text(labels.importedHint, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (!form.restricted) return
    Text(
        if (form.mode.value == LoreSpeakerMode.Only) labels.includeHint else labels.excludeHint,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    OutlinedTextField(
        form.names.value, { form.names.value = it }, Modifier.fillMaxWidth(), enabled = !saving,
        label = { Text(labels.names) }, maxLines = 3,
    )
    OutlinedTextField(
        form.tags.value, { form.tags.value = it }, Modifier.fillMaxWidth(), enabled = !saving,
        label = { Text(labels.tags) }, maxLines = 3,
    )
    if (!form.filter.valid) Text(labels.invalid, color = MaterialTheme.colorScheme.error)
}

internal class LoreSelectionForm(
    private val initial: WorldInfoEntryRules,
    val names: MutableState<String>,
    val prioritized: MutableState<Boolean>,
    val scoring: MutableState<Boolean>,
    val weightText: MutableState<String>,
    val orderText: MutableState<String>,
    val chanceEnabled: MutableState<Boolean>,
    val percentText: MutableState<String>,
    val stickyText: MutableState<String>,
    val cooldownText: MutableState<String>,
) {
    private val groups = parseLoreGroups(names.value)
    private val weight = weightText.value.trim().toIntOrNull()
    private val typedOrder = orderText.value.trim().toIntOrNull()
    private val percent = percentText.value.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it in 0.0..100.0 }

    val hasGroups = groups.isNotEmpty()
    val invalidGroups = groups != initial.inclusion.groups && groups.joinToString(", ").length > WorldInfo.MAX_GROUP_TEXT
    val invalidWeight = hasGroups && !prioritized.value && (weight == null || weight < 0)
    val invalidOrder = hasGroups && orderText.value.isNotBlank() && typedOrder == null
    val invalidChance = chanceEnabled.value && percent == null
    val sticky = stickyText.value.trim().toIntOrNull()
    val cooldown = cooldownText.value.trim().toIntOrNull()
    val invalidSticky = stickyText.value.isNotBlank() && (sticky == null || sticky < 0)
    val invalidCooldown = cooldownText.value.isNotBlank() && (cooldown == null || cooldown < 0)
    val hasErrors = invalidGroups || invalidWeight || invalidOrder || invalidChance || invalidSticky || invalidCooldown
    val timing = LoreTiming(sticky ?: 0, cooldown ?: 0)
    val chance = initial.chance.copy(enabled = chanceEnabled.value, percent = percent ?: initial.chance.percent)
    val inclusion = initial.inclusion.copy(
        groups = groups,
        priority = prioritized.value,
        weight = weight?.takeIf { it >= 0 } ?: initial.inclusion.weight,
        scoreKeys = scoring.value,
    )
    val order = typedOrder ?: initial.insertionOrder
}

@Composable
internal fun rememberLoreSelectionForm(entryId: String?, rules: WorldInfoEntryRules) = LoreSelectionForm(
    initial = rules,
    names = rememberSaveable(entryId) { mutableStateOf(rules.inclusion.groups.joinToString(", ")) },
    prioritized = rememberSaveable(entryId) { mutableStateOf(rules.inclusion.priority) },
    scoring = rememberSaveable(entryId) { mutableStateOf(rules.inclusion.scoreKeys) },
    weightText = rememberSaveable(entryId) { mutableStateOf(rules.inclusion.weight.toString()) },
    orderText = rememberSaveable(entryId) { mutableStateOf(rules.insertionOrder?.toString().orEmpty()) },
    chanceEnabled = rememberSaveable(entryId) { mutableStateOf(rules.chance.enabled) },
    percentText = rememberSaveable(entryId) { mutableStateOf(rules.chance.percent.toString().removeSuffix(".0")) },
    stickyText = rememberSaveable(entryId) { mutableStateOf(rules.timing.sticky.takeIf { it > 0 }?.toString().orEmpty()) },
    cooldownText = rememberSaveable(entryId) { mutableStateOf(rules.timing.cooldown.takeIf { it > 0 }?.toString().orEmpty()) },
)

@Composable
internal fun LoreSelectionFields(form: LoreSelectionForm, labels: WorldInfoRuleLabels, saving: Boolean) {
    LoreNumberField(
        form.stickyText, labels.stickyMessages, labels.stickyHint, form.invalidSticky, labels.invalidDelay, saving,
    )
    LoreNumberField(
        form.cooldownText, labels.cooldownMessages, labels.cooldownHint, form.invalidCooldown, labels.invalidDelay, saving,
    )
    WorldInfoToggle(labels.useActivationChance, form.chanceEnabled.value, !saving) { form.chanceEnabled.value = it }
    if (form.chanceEnabled.value) {
        OutlinedTextField(
            form.percentText.value, { form.percentText.value = it }, Modifier.fillMaxWidth(),
            enabled = !saving, singleLine = true, label = { Text(labels.activationChance) },
            supportingText = { Text(if (form.invalidChance) labels.invalidActivationChance else labels.activationChanceHint) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            isError = form.invalidChance,
        )
    }
    OutlinedTextField(
        form.names.value, { form.names.value = it }, Modifier.fillMaxWidth(),
        enabled = !saving, singleLine = true, label = { Text(labels.inclusionGroups) },
        supportingText = { Text(if (form.invalidGroups) labels.invalidInclusionGroups else labels.inclusionHint) },
        isError = form.invalidGroups,
    )
    if (!form.hasGroups) return
    WorldInfoToggle(labels.inclusionPriority, form.prioritized.value, !saving) { form.prioritized.value = it }
    WorldInfoToggle(labels.scoreKeys, form.scoring.value, !saving) { form.scoring.value = it }
    if (!form.prioritized.value) {
        OutlinedTextField(
            form.weightText.value, { form.weightText.value = it }, Modifier.fillMaxWidth(),
            enabled = !saving, singleLine = true, label = { Text(labels.groupWeight) },
            supportingText = { Text(if (form.invalidWeight) labels.invalidDelay else labels.groupWeightHint) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            isError = form.invalidWeight,
        )
    }
    OutlinedTextField(
        form.orderText.value, { form.orderText.value = it }, Modifier.fillMaxWidth(),
        enabled = !saving, singleLine = true, label = { Text(labels.insertionOrder) },
        supportingText = { Text(if (form.invalidOrder) labels.invalidOrder else labels.insertionOrderHint) },
        isError = form.invalidOrder,
    )
}

@Composable
internal fun LoreNumberField(
    value: MutableState<String>, label: String, hint: String, invalid: Boolean, error: String, saving: Boolean,
) {
    OutlinedTextField(
        value.value, { value.value = it }, Modifier.fillMaxWidth(),
        enabled = !saving, singleLine = true, label = { Text(label) },
        supportingText = { Text(if (invalid) error else hint) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), isError = invalid,
    )
}

@Composable
internal fun WorldInfoToggle(label: String, checked: Boolean, interactive: Boolean, change: (Boolean) -> Unit) {
    val mobile = LocalWorldBookPages.current != null
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .toggleable(value = checked, enabled = interactive, role = if (mobile) Role.Switch else Role.Checkbox, onValueChange = change),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (mobile) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Switch(checked, onCheckedChange = null, enabled = interactive)
        } else {
            Checkbox(checked, onCheckedChange = null, enabled = interactive)
            Text(label)
        }
    }
}

internal fun String.toWorldInfoKeywords(format: LoreKeyFormat = LoreKeyFormat.Literal): List<String> =
    lineSequence().map { if (format == LoreKeyFormat.CardRegex) it else it.trim() }
        .filter(format::hasText).distinct().toList()

internal fun List<String>.exceedsKeywordLimit(initial: List<String>?): Boolean =
    this != initial && (size > WorldInfo.MAX_ENTRY_KEYWORDS || any { it.length > WorldInfo.MAX_ENTRY_TEXT })
