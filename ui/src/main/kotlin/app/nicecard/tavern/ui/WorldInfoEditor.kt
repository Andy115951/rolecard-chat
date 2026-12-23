package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.ChatGeneration
import app.nicecard.tavern.LoreKeyFormat
import app.nicecard.tavern.LorePosition
import app.nicecard.tavern.LoreRole
import app.nicecard.tavern.LoreSecondaryRule
import app.nicecard.tavern.LoreSource
import app.nicecard.tavern.WorldBookTrialEdit
import app.nicecard.tavern.WorldInfo
import app.nicecard.tavern.WorldInfoEntry
import app.nicecard.tavern.WorldInfoEntryDetails
import app.nicecard.tavern.WorldInfoEntryRules
import app.nicecard.tavern.WorldInfoSettings
import app.nicecard.tavern.hasUnsupportedRegex

@Composable
internal fun WorldInfoSettingsDialog(
    settings: WorldInfoSettings,
    labels: WorldInfoLabels,
    saving: Boolean,
    error: String?,
    close: () -> Unit,
    save: (WorldInfoSettings) -> Unit,
    trial: WorldBookTrialControls?,
    trialEdit: (WorldInfoSettings) -> WorldBookTrialEdit,
) {
    var depth by rememberSaveable(settings.scanDepth) { mutableStateOf(settings.scanDepth.toString()) }
    var recursive by rememberSaveable(settings.recursive) { mutableStateOf(settings.recursive) }
    val parsedDepth = depth.trim().toIntOrNull()?.takeIf { it in 0..WorldInfo.MAX_SCAN_DEPTH }
    val initialBudget = settings.tokenBudget.takeIf { it > 0 }?.toString().orEmpty()
    val budget = rememberSaveable(initialBudget) { mutableStateOf(initialBudget) }
    val parsedBudget = budget.value.trim().ifEmpty { "0" }.toIntOrNull()?.takeIf { it >= 0 }
    val updated = if (parsedDepth != null && parsedBudget != null) {
        WorldInfoSettings(parsedDepth, recursive, parsedBudget)
    } else null
    var trying by rememberSaveable { mutableStateOf(false) }
    if (trying && trial != null && updated != null) {
        WorldBookTrialDialog(trial, trialEdit(updated)) { trying = false }
        return
    }
    WorldFormContainer(
        WorldForm(
            labels.book.title, labels.entry.save, labels.entry.cancel, saving,
            dirty = updated != settings, valid = updated != null && updated != settings,
            close = close, save = { updated?.let(save) },
        ),
    ) {
        val focus = LocalFocusManager.current
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                depth, { depth = it }, Modifier.fillMaxWidth(), enabled = !saving, singleLine = true,
                label = { Text(labels.book.scanDepth) },
                supportingText = { Text(if (parsedDepth == null) labels.book.invalidScanDepth else labels.book.scanDepthHint) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                isError = parsedDepth == null,
            )
            WorldInfoToggle(labels.book.recursive, recursive, !saving) { recursive = it }
            LoreNumberField(
                budget, labels.book.tokenBudget, labels.book.tokenBudgetHint,
                parsedBudget == null, labels.book.invalidTokenBudget, saving,
            )
            TrialEntryButton(trial?.labels?.title, !saving && updated != null) {
                focus.clearFocus()
                trying = true
            }
            if (saving) LinearProgressIndicator(Modifier.fillMaxWidth())
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
internal fun WorldInfoEntryDialog(
    entry: WorldInfoEntry?,
    labels: WorldInfoEntryLabels,
    saving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (WorldInfoEntryDetails) -> Unit,
    onRemove: ((String) -> Unit)? = null,
    defaultKeyFormat: LoreKeyFormat = LoreKeyFormat.SillyTavern,
    trial: WorldBookTrialControls? = null,
    trialEdit: ((WorldInfoEntryDetails) -> WorldBookTrialEdit)? = null,
) {
    val initial = entry?.details
    val keyFormat = initial?.keyFormat ?: defaultKeyFormat
    val rawRegex = keyFormat == LoreKeyFormat.CardRegex
    val initialKeywords = initial?.keywords.orEmpty().joinToString("\n")
    var title by rememberSaveable(entry?.id) { mutableStateOf(initial?.title.orEmpty()) }
    var keywords by rememberSaveable(entry?.id) { mutableStateOf(initialKeywords) }
    var content by rememberSaveable(entry?.id) { mutableStateOf(initial?.content.orEmpty()) }
    var enabled by rememberSaveable(entry?.id) { mutableStateOf(initial?.enabled ?: true) }
    var alwaysOn by rememberSaveable(entry?.id) { mutableStateOf(initial?.alwaysOn ?: false) }
    var removing by rememberSaveable(entry?.id) { mutableStateOf(false) }
    var showRules by rememberSaveable(entry?.id) { mutableStateOf(false) }
    var showMatching by rememberSaveable(entry?.id) { mutableStateOf(false) }
    val rules = initial?.rules ?: WorldInfoEntryRules()
    val matching = rules.matching
    val initialSecondary = matching.secondaryKeywords.joinToString("\n")
    var secondary by rememberSaveable(entry?.id) { mutableStateOf(initialSecondary) }
    var secondaryRule by rememberSaveable(entry?.id) { mutableStateOf(matching.secondaryRule) }
    var scanDepth by rememberSaveable(entry?.id) { mutableStateOf(matching.scanDepth?.toString().orEmpty()) }
    var wholeWords by rememberSaveable(entry?.id) { mutableStateOf(matching.wholeWords) }
    var caseSensitive by rememberSaveable(entry?.id) { mutableStateOf(matching.caseSensitive) }
    var excludedFromRecursion by rememberSaveable(entry?.id) { mutableStateOf(rules.excludeRecursion) }
    var preventsRecursion by rememberSaveable(entry?.id) { mutableStateOf(rules.preventRecursion) }
    var recursionDelay by rememberSaveable(entry?.id) {
        mutableStateOf(rules.recursionDelayLevel.takeIf { it > 0 }?.toString().orEmpty())
    }
    var activationDelay by rememberSaveable(entry?.id) {
        mutableStateOf(rules.activationDelay.takeIf { it > 0 }?.toString().orEmpty())
    }
    var ignoresBudget by rememberSaveable(entry?.id) { mutableStateOf(rules.ignoreBudget) }
    val speaker = rememberLoreSpeakerForm(entry?.id, rules.speakerFilter)
    val selection = rememberLoreSelectionForm(entry?.id, rules)
    val initialDepth = rules.position as? LorePosition.InChat
    var placement by rememberSaveable(entry?.id) {
        mutableStateOf(when (rules.position) {
            LorePosition.BeforeCharacter -> WorldInfoPlacement.Before
            LorePosition.AfterCharacter -> WorldInfoPlacement.After
            is LorePosition.InChat -> WorldInfoPlacement.InChat
            LorePosition.BeforeExamples -> WorldInfoPlacement.BeforeExamples
            LorePosition.AfterExamples -> WorldInfoPlacement.AfterExamples
            LorePosition.BeforeAuthorNote -> WorldInfoPlacement.BeforeAuthorNote
            LorePosition.AfterAuthorNote -> WorldInfoPlacement.AfterAuthorNote
            is LorePosition.Outlet -> WorldInfoPlacement.Outlet
            null -> WorldInfoPlacement.Imported
        })
    }
    var outletName by rememberSaveable(entry?.id) {
        mutableStateOf((rules.position as? LorePosition.Outlet)?.name.orEmpty())
    }
    var depth by rememberSaveable(entry?.id) { mutableStateOf(initialDepth?.depth?.toString() ?: "4") }
    var role by rememberSaveable(entry?.id) { mutableStateOf(initialDepth?.role ?: LoreRole.System) }
    var sources by rememberSaveable(entry?.id) { mutableStateOf(rules.matchSources.toList()) }
    var anyAction by rememberSaveable(entry?.id) { mutableStateOf(rules.generationTriggers.isEmpty()) }
    var actionKeys by rememberSaveable(entry?.id) {
        mutableStateOf(rules.generationTriggers.toList().ifEmpty { ChatGeneration.entries.map { it.loreTrigger } })
    }
    val keys = if (keywords == initialKeywords) initial?.keywords.orEmpty()
    else keywords.toWorldInfoKeywords(keyFormat)
    val secondaryKeys = if (secondary == initialSecondary) matching.secondaryKeywords else secondary.toWorldInfoKeywords()
    val requestedTitle = if (title == initial?.title) title else title.trim()
    val depthValue = depth.toIntOrNull()
    val invalidDepth = placement == WorldInfoPlacement.InChat && (depthValue == null || depthValue !in 0..WorldInfo.MAX_INSERTION_DEPTH)
    val invalidActions = !anyAction && actionKeys.isEmpty()
    val scanDepthValue = scanDepth.trim().toIntOrNull()
    val invalidScanDepth = scanDepth.isNotBlank() && (scanDepthValue == null || scanDepthValue !in 0..WorldInfo.MAX_SCAN_DEPTH)
    val invalidSecondary = secondaryKeys.exceedsKeywordLimit(matching.secondaryKeywords)
    val invalidSecondaryRegex = remember(secondaryKeys, caseSensitive, keyFormat) {
        !invalidSecondary && secondaryKeys != matching.secondaryKeywords &&
            keyFormat.hasUnsupportedRegex(secondaryKeys, caseSensitive)
    }
    val recursionDelayLevel = recursionDelay.trim().toIntOrNull()
    val invalidRecursionDelay = recursionDelay.isNotBlank() && (recursionDelayLevel == null || recursionDelayLevel < 0)
    val activationDelayValue = activationDelay.trim().toIntOrNull()
    val invalidActivationDelay = activationDelay.isNotBlank() && (activationDelayValue == null || activationDelayValue < 0)
    val position = when (placement) {
        WorldInfoPlacement.Before -> LorePosition.BeforeCharacter
        WorldInfoPlacement.After -> LorePosition.AfterCharacter
        WorldInfoPlacement.InChat -> LorePosition.InChat(depthValue ?: -1, role)
        WorldInfoPlacement.BeforeExamples -> LorePosition.BeforeExamples
        WorldInfoPlacement.AfterExamples -> LorePosition.AfterExamples
        WorldInfoPlacement.BeforeAuthorNote -> LorePosition.BeforeAuthorNote
        WorldInfoPlacement.AfterAuthorNote -> LorePosition.AfterAuthorNote
        WorldInfoPlacement.Outlet -> LorePosition.Outlet(outletName.trim())
        WorldInfoPlacement.Imported -> null
    }
    val invalidOutlet = position is LorePosition.Outlet && !position.validName
    val currentRules = WorldInfoEntryRules(
        position,
        sources.toSet(),
        if (anyAction) emptySet() else actionKeys.toSet(),
        matching.copy(
            caseSensitive = caseSensitive,
            wholeWords = wholeWords,
            scanDepth = scanDepthValue,
            secondaryKeywords = secondaryKeys,
            secondaryRule = secondaryRule,
        ),
        excludeRecursion = excludedFromRecursion,
        preventRecursion = preventsRecursion,
        recursionDelayLevel = recursionDelayLevel ?: 0,
        activationDelay = activationDelayValue ?: 0,
        inclusion = selection.inclusion,
        insertionOrder = selection.order,
        chance = selection.chance,
        timing = selection.timing,
        ignoreBudget = ignoresBudget,
        speakerFilter = speaker.filter,
    )
    val updated = WorldInfoEntryDetails(requestedTitle, keys, content, enabled, alwaysOn, currentRules, keyFormat)
    val invalidKeywords = keys.exceedsKeywordLimit(initial?.keywords)
    val invalidPrimaryRegex = remember(keys, caseSensitive, keyFormat) {
        !invalidKeywords && keys != initial?.keywords && keyFormat.hasUnsupportedRegex(keys, caseSensitive)
    }
    val hasFieldErrors = listOf(
        invalidActions, invalidScanDepth, invalidRecursionDelay, invalidActivationDelay,
        invalidPrimaryRegex, invalidSecondaryRegex, selection.hasErrors,
    ).any { it }
    val validForTrial = !hasFieldErrors && updated.validFor(initial)
    val valid = updated != initial && validForTrial
    var trying by rememberSaveable(entry?.id) { mutableStateOf(false) }
    val missingKeywords = enabled && !alwaysOn && keys.none(keyFormat::hasText)
    val keywordHint = when (keyFormat) {
        LoreKeyFormat.Literal -> labels.keywordHint
        LoreKeyFormat.SillyTavern -> labels.delimitedRegexHint
        LoreKeyFormat.CardRegex -> labels.rawRegexHint
    }

    if (removing && entry != null && onRemove != null) {
        ConfirmRemovalDialog(
            itemName = entry.displayTitle(), heading = labels.confirmRemove, message = labels.removeMessage,
            removeLabel = labels.remove, dismissLabel = labels.cancel,
            onDismiss = { removing = false }, onRemove = { removing = false; onRemove(entry.id) },
        )
        return
    }
    if (trying && trial != null && trialEdit != null) {
        WorldBookTrialDialog(trial, trialEdit(updated)) { trying = false }
        return
    }
    val baseline = initial ?: WorldInfoEntryDetails("", emptyList(), "", enabled = true, alwaysOn = false, keyFormat = keyFormat)
    WorldFormContainer(
        WorldForm(
            if (entry == null) labels.add else labels.edit, labels.save, labels.cancel, saving,
            dirty = updated != baseline || hasFieldErrors || invalidKeywords || invalidSecondary,
            valid = valid, close = onDismiss, save = { onSave(updated) },
        ),
    ) {
        val focus = LocalFocusManager.current
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MessageInput(title, { title = it }, labels.title, labels.lengthWarning(WorldInfo.MAX_ENTRY_TITLE),
                Modifier.fillMaxWidth(), maxLines = 1, enabled = !saving, maxLength = WorldInfo.MAX_ENTRY_TITLE, singleLine = true)
            MessageInput(content, { content = it }, labels.content, labels.lengthWarning(WorldInfo.MAX_ENTRY_TEXT),
                Modifier.fillMaxWidth(), maxLines = 4, enabled = !saving, maxLength = WorldInfo.MAX_ENTRY_TEXT)
            OutlinedTextField(
                keywords, { keywords = it }, Modifier.fillMaxWidth(), enabled = !saving,
                label = { Text(labels.keywords) }, maxLines = 3, isError = invalidKeywords || invalidPrimaryRegex,
                supportingText = {
                    Text(when {
                        invalidKeywords -> labels.invalidKeywords
                        invalidPrimaryRegex -> labels.invalidRegex
                        missingKeywords && !rawRegex -> labels.requiredKeyword
                        else -> keywordHint
                    })
                },
            )
            if (!rawRegex) WorldInfoToggle(labels.alwaysOn, alwaysOn, !saving) { alwaysOn = it }
            WorldInfoToggle(labels.enabled, enabled, !saving) { enabled = it }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TrialEntryButton(trial?.labels?.title, !saving && validForTrial) {
                    focus.clearFocus()
                    trying = true
                }
                TextButton(
                    onClick = { focus.clearFocus(); showMatching = !showMatching },
                    enabled = !saving && (!showMatching || !invalidScanDepth && !invalidSecondary && !invalidSecondaryRegex),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(if (showMatching) labels.matching.hide else labels.matching.show) }
                TextButton(
                    onClick = { focus.clearFocus(); showRules = !showRules },
                    enabled = !saving && (!showRules || !invalidDepth && !invalidActions && !invalidRecursionDelay),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(if (showRules) labels.rules.hide else labels.rules.show) }
            }
            if (showMatching) {
                val matchLabels = labels.matching
                val anchor = remember { BringIntoViewRequester() }
                OutlinedTextField(
                    scanDepth, { scanDepth = it }, Modifier.fillMaxWidth().bringIntoViewRequester(anchor),
                    enabled = !saving, singleLine = true, label = { Text(matchLabels.scanDepth) },
                    supportingText = { Text(if (invalidScanDepth) matchLabels.invalidScanDepth else matchLabels.scanDepthHint) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), isError = invalidScanDepth,
                )
                LaunchedEffect(Unit) { anchor.bringIntoView() }
                if (!rawRegex) WorldInfoToggle(matchLabels.wholeWords, wholeWords, !saving) { wholeWords = it }
                WorldInfoToggle(matchLabels.caseSensitive, caseSensitive, !saving) { caseSensitive = it }
                if (!rawRegex) {
                    OutlinedTextField(
                        secondary, { secondary = it }, Modifier.fillMaxWidth(), enabled = !saving,
                        label = { Text(matchLabels.secondaryKeywords) }, maxLines = 3,
                        isError = invalidSecondary || invalidSecondaryRegex,
                        supportingText = {
                            Text(when {
                                invalidSecondary -> labels.invalidKeywords
                                invalidSecondaryRegex -> labels.invalidRegex
                                else -> keywordHint
                            })
                        },
                    )
                    if (secondaryKeys.isNotEmpty()) {
                        Text(matchLabels.secondaryCondition, style = MaterialTheme.typography.titleSmall)
                        OptionChips(
                            LoreSecondaryRule.entries, !saving, matchLabels.condition, { it == secondaryRule }, { secondaryRule = it },
                        )
                    }
                }
            }
            if (showRules) {
                val ruleLabels = labels.rules
                val anchor = remember { BringIntoViewRequester() }
                LorePlacementMenu(
                    selected = placement,
                    includeImported = rules.position == null,
                    labels = ruleLabels,
                    enabled = !saving,
                    modifier = Modifier.bringIntoViewRequester(anchor),
                    onSelect = { placement = it },
                )
                LaunchedEffect(Unit) { anchor.bringIntoView() }
                if (placement == WorldInfoPlacement.Outlet) {
                    OutlinedTextField(
                        outletName, { outletName = it }, Modifier.fillMaxWidth(), enabled = !saving, singleLine = true,
                        label = { Text(ruleLabels.outletName) },
                        supportingText = { Text(if (invalidOutlet && outletName.isNotEmpty()) ruleLabels.invalidOutlet else ruleLabels.outletHint) },
                        isError = invalidOutlet && outletName.isNotEmpty(),
                    )
                }
                if (placement == WorldInfoPlacement.InChat) {
                    OutlinedTextField(
                        depth, { depth = it }, Modifier.fillMaxWidth(), enabled = !saving, singleLine = true,
                        label = { Text(ruleLabels.depth) },
                        supportingText = { Text(if (invalidDepth) ruleLabels.invalidDepth else ruleLabels.depthHint) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), isError = invalidDepth,
                    )
                    Text(ruleLabels.messageRole, style = MaterialTheme.typography.titleSmall)
                    OptionChips(LoreRole.entries, !saving, ruleLabels.role, { it == role }, { role = it })
                }
                LoreSpeakerFields(speaker, ruleLabels.speaker, saving)
                OutlinedTextField(
                    activationDelay, { activationDelay = it }, Modifier.fillMaxWidth(),
                    enabled = !saving, singleLine = true, label = { Text(ruleLabels.activationDelay) },
                    supportingText = {
                        Text(if (invalidActivationDelay) ruleLabels.invalidDelay else ruleLabels.activationDelayHint)
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = invalidActivationDelay,
                )
                LoreSelectionFields(selection, ruleLabels, saving)
                WorldInfoToggle(ruleLabels.ignoreBudget, ignoresBudget, !saving) { ignoresBudget = it }
                Text(ruleLabels.matchSources, style = MaterialTheme.typography.titleSmall)
                OptionChips(LoreSource.entries, !saving, ruleLabels.source, { it in sources }) {
                    sources = if (it in sources) sources - it else sources + it
                }
                WorldInfoToggle(ruleLabels.triggeredByOtherEntries, !excludedFromRecursion, !saving) {
                    excludedFromRecursion = !it
                }
                WorldInfoToggle(ruleLabels.triggersOtherEntries, !preventsRecursion, !saving) {
                    preventsRecursion = !it
                }
                if (!excludedFromRecursion || recursionDelay.isNotBlank()) {
                    OutlinedTextField(
                        recursionDelay, { recursionDelay = it }, Modifier.fillMaxWidth(),
                        enabled = !saving, singleLine = true,
                        label = { Text(ruleLabels.recursionDelayLevel) },
                        supportingText = {
                            Text(when {
                                invalidRecursionDelay -> ruleLabels.invalidDelay
                                excludedFromRecursion && (recursionDelayLevel ?: 0) > 0 -> ruleLabels.recursionDelayExcluded
                                else -> ruleLabels.recursionDelayHint
                            })
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = invalidRecursionDelay,
                    )
                }
                Text(ruleLabels.actions, style = MaterialTheme.typography.titleSmall)
                WorldInfoToggle(ruleLabels.anyAction, anyAction, !saving) { anyAction = it }
                if (!anyAction) {
                    OptionChips(ChatGeneration.entries, !saving, ruleLabels.action, { it.loreTrigger in actionKeys }) {
                        val key = it.loreTrigger
                        actionKeys = if (key in actionKeys) actionKeys - key else actionKeys + key
                    }
                    if (invalidActions) Text(ruleLabels.requiredAction, color = MaterialTheme.colorScheme.error)
                    if (actionKeys.any { key -> ChatGeneration.entries.none { it.loreTrigger == key } }) {
                        Text(ruleLabels.importedActions, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (entry != null && onRemove != null) TextButton(
                onClick = { removing = true }, enabled = !saving, modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(labels.remove) }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun WorldFormContainer(page: WorldForm, content: @Composable () -> Unit) {
    val pages = LocalWorldBookPages.current
    if (pages != null) {
        pages.Form(page, content)
        return
    }
    AlertDialog(
        onDismissRequest = { if (!page.saving) page.close() },
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.9f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(page.title) },
        text = content,
        confirmButton = {
            TextButton(onClick = page.save, enabled = !page.saving && page.valid, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(page.saveLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = page.close, enabled = !page.saving, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(page.cancelLabel)
            }
        },
    )
}
