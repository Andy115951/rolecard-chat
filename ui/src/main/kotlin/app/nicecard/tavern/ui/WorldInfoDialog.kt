package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.ChatGeneration
import app.nicecard.tavern.LoreKeyFormat
import app.nicecard.tavern.LorePosition
import app.nicecard.tavern.LoreRole
import app.nicecard.tavern.LoreSecondaryRule
import app.nicecard.tavern.LoreSource
import app.nicecard.tavern.LoreSpeakerFilter
import app.nicecard.tavern.LoreSpeakerMode
import app.nicecard.tavern.LoreTiming
import app.nicecard.tavern.WorldBookTrialEdit
import app.nicecard.tavern.LoreTrialEditTarget
import app.nicecard.tavern.WorldInfo
import app.nicecard.tavern.WorldInfoEntry
import app.nicecard.tavern.WorldInfoEntryDetails
import app.nicecard.tavern.WorldInfoEntryRules
import app.nicecard.tavern.WorldInfoSettings
import app.nicecard.tavern.WorldInfoSource
import app.nicecard.tavern.hasUnsupportedRegex
import app.nicecard.tavern.parseLoreGroups

internal data class WorldInfoLabels(
    val title: String,
    val prompt: String,
    val empty: String,
    val limited: String,
    val atLimit: String,
    val importFile: String,
    val replaceFile: String,
    val mergeFile: String,
    val exportFile: String,
    val remove: String,
    val confirmRemove: String,
    val removeMessage: String,
    val search: String,
    val clear: String,
    val noMatches: String,
    val close: String,
    val entry: WorldInfoEntryLabels,
    val bulk: WorldInfoBulkLabels,
    val book: WorldInfoSettingsLabels,
    val source: WorldInfoSourceLabels,
    val savedBooks: SavedWorldBookLabels,
    val attachedBooks: String,
    val detachBook: String,
    val confirmDetachBook: String,
    val detachBookMessage: String,
    val attachedBookScope: String,
    val backToBooks: String,
    val embedded: EmbeddedWorldInfoLabels,
)

internal data class WorldInfoSettingsLabels(
    val title: String,
    val scanDepth: String,
    val scanDepthHint: String,
    val invalidScanDepth: String,
    val recursive: String,
    val tokenBudget: String,
    val tokenBudgetHint: String,
    val invalidTokenBudget: String,
)

internal data class WorldInfoEntryLabels(
    val add: String,
    val edit: String,
    val title: String,
    val keywords: String,
    val keywordHint: String,
    val delimitedRegexHint: String,
    val rawRegexHint: String,
    val invalidRegex: String,
    val requiredKeyword: String,
    val invalidKeywords: String,
    val content: String,
    val lengthWarning: (Int) -> String,
    val enabled: String,
    val disabled: String,
    val alwaysOn: String,
    val save: String,
    val cancel: String,
    val remove: String,
    val confirmRemove: String,
    val removeMessage: String,
    val matching: WorldInfoMatchingLabels,
    val rules: WorldInfoRuleLabels,
)

internal data class WorldInfoMatchingLabels(
    val show: String,
    val hide: String,
    val wholeWords: String,
    val caseSensitive: String,
    val scanDepth: String,
    val scanDepthHint: String,
    val invalidScanDepth: String,
    val secondaryKeywords: String,
    val secondaryCondition: String,
    val condition: (LoreSecondaryRule) -> String,
)

internal enum class WorldInfoPlacement {
    Before, After, InChat, BeforeExamples, AfterExamples, BeforeAuthorNote, AfterAuthorNote, Outlet, Imported,
}

internal data class WorldInfoRuleLabels(
    val show: String,
    val hide: String,
    val position: String,
    val placement: (WorldInfoPlacement) -> String,
    val authorNoteHint: String,
    val outletName: String,
    val outletHint: String,
    val invalidOutlet: String,
    val depth: String,
    val depthHint: String,
    val invalidDepth: String,
    val messageRole: String,
    val role: (LoreRole) -> String,
    val matchSources: String,
    val source: (LoreSource) -> String,
    val actions: String,
    val anyAction: String,
    val action: (ChatGeneration) -> String,
    val requiredAction: String,
    val importedActions: String,
    val triggeredByOtherEntries: String,
    val triggersOtherEntries: String,
    val recursionDelayLevel: String,
    val recursionDelayHint: String,
    val invalidDelay: String,
    val recursionDelayExcluded: String,
    val activationDelay: String,
    val activationDelayHint: String,
    val inclusionGroups: String,
    val inclusionHint: String,
    val invalidInclusionGroups: String,
    val inclusionPriority: String,
    val scoreKeys: String,
    val groupWeight: String,
    val groupWeightHint: String,
    val insertionOrder: String,
    val insertionOrderHint: String,
    val invalidOrder: String,
    val useActivationChance: String,
    val activationChance: String,
    val activationChanceHint: String,
    val invalidActivationChance: String,
    val stickyMessages: String,
    val stickyHint: String,
    val cooldownMessages: String,
    val cooldownHint: String,
    val ignoreBudget: String,
    val speaker: WorldInfoSpeakerLabels,
)

internal data class WorldInfoSpeakerLabels(
    val title: String,
    val mode: (LoreSpeakerMode) -> String,
    val names: String,
    val tags: String,
    val includeHint: String,
    val excludeHint: String,
    val invalid: String,
    val importedHint: String,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LorePlacementMenu(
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
internal fun WorldInfoDialog(
    primaryWorld: WorldInfo?,
    labels: WorldInfoLabels,
    saving: Boolean,
    error: String?,
    selectFile: (Boolean) -> Unit,
    exportFile: (String?) -> Unit,
    saveEntry: (String?, WorldInfoEntryDetails, String?, () -> Unit) -> Unit,
    saveSettings: (WorldInfoSettings, String?, () -> Unit) -> Unit,
    setEntriesEnabled: (Set<String>, Boolean, String?, () -> Unit) -> Unit,
    removeEntry: (String, String?, () -> Unit) -> Unit,
    loadSources: suspend () -> List<WorldInfoSource>,
    copyWorldInfo: (String, Boolean, () -> Unit) -> Unit,
    copyError: String?,
    savedBooks: SavedWorldBookControls,
    attachedBooks: List<WorldInfo>,
    detachBook: (String, () -> Unit) -> Unit,
    remove: () -> Unit,
    close: () -> Unit,
    embedded: EmbeddedWorldInfoControls? = null,
    trial: WorldBookTrialControls,
    initialAttachment: String? = null,
    initialEntry: LoreTrialEditTarget? = null,
) {
    val requestedEntry = initialEntry as? LoreTrialEditTarget.Book
    var selectedAttachment by rememberSaveable { mutableStateOf(initialAttachment) }
    val attached = attachedBooks.firstOrNull { it.name == selectedAttachment }
    val attachedName = attached?.name
    val world = attached ?: primaryWorld
    val returnsToBookList = attachedName != null && attachedName != initialAttachment
    val back = { if (returnsToBookList) selectedAttachment = null else close() }
    var search by rememberSaveable(selectedAttachment) { mutableStateOf("") }
    var selectingEntries by rememberSaveable(selectedAttachment) { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(requestedEntry != null) }
    var editingSettings by rememberSaveable { mutableStateOf(false) }
    var entryId by rememberSaveable { mutableStateOf(requestedEntry?.entryId) }
    var removing by rememberSaveable { mutableStateOf(false) }
    var choosingSource by rememberSaveable { mutableStateOf(false) }
    var choosingSavedBook by rememberSaveable { mutableStateOf(false) }
    var viewingEmbedded by rememberSaveable { mutableStateOf(false) }
    var embeddedTrialEntry by rememberSaveable { mutableStateOf<Int?>(null) }
    var trying by rememberSaveable { mutableStateOf(false) }
    var rerunTrial by rememberSaveable { mutableStateOf(false) }
    val trialFilter = rememberWorldBookTrialFilter()
    if (initialEntry is LoreTrialEditTarget.Embedded) {
        if (embedded?.card?.embeddedLore?.any { it.index == initialEntry.index } == true) {
            EmbeddedWorldInfoDialog(embedded, labels, saving, trial = trial, initialTrialEntry = initialEntry.index, back = close)
        } else LaunchedEffect(Unit) { close() }
        return
    }
    if (trying && !editing && !viewingEmbedded) {
        WorldBookTrialDialog(trial, rerun = rerunTrial, filterState = trialFilter, openEntry = { target ->
            if (saving) null else when (target) {
                is LoreTrialEditTarget.Book -> {
                    val book = if (target.attachedName == null) primaryWorld
                    else attachedBooks.firstOrNull { it.name == target.attachedName }
                    if (book?.entries?.any { it.id == target.entryId } == true) {
                        {
                            rerunTrial = true
                            selectedAttachment = target.attachedName
                            entryId = target.entryId
                            editing = true
                        }
                    } else null
                }
                is LoreTrialEditTarget.Embedded -> if (embedded?.card?.embeddedLore?.any { it.index == target.index } == true) {
                    {
                        rerunTrial = true
                        embeddedTrialEntry = target.index
                        viewingEmbedded = true
                    }
                } else null
            }
        }) {
            trying = false
            rerunTrial = false
            trialFilter.value = WorldBookTrialFilter()
        }
        return
    }
    if (viewingEmbedded && embedded != null) {
        EmbeddedWorldInfoDialog(embedded, labels, saving, trial = trial, initialTrialEntry = embeddedTrialEntry) {
            viewingEmbedded = false
            embeddedTrialEntry = null
        }
        return
    }
    if (choosingSource) {
        WorldInfoSourcePicker(
            labels = labels.source,
            clear = labels.clear,
            cancel = labels.entry.cancel,
            replacing = world != null,
            saving = saving,
            error = copyError,
            load = loadSources,
            copy = { id, merge -> copyWorldInfo(id, merge) { choosingSource = false; search = "" } },
            close = { choosingSource = false },
        )
        return
    }
    if (choosingSavedBook) {
        SavedWorldBookDialog(
            primaryWorld, attachedBooks.map(WorldInfo::name), labels, savedBooks, saving,
            done = { choosingSavedBook = false; search = "" },
            close = { choosingSavedBook = false },
        )
        return
    }
    if (editingSettings && world != null) {
        WorldInfoSettingsDialog(
            world.settings, labels, saving, error,
            close = { editingSettings = false },
            save = { settings -> saveSettings(settings, attachedName) { editingSettings = false } },
            trial = trial,
            trialEdit = { WorldBookTrialEdit.Book.Settings(attachedName, it) },
        )
        return
    }
    if (editing) {
        val entry = world?.entries?.firstOrNull { it.id == entryId }
        if (requestedEntry != null && (entry == null || attachedName != requestedEntry.attachedName)) {
            LaunchedEffect(Unit) { close() }
            return
        }
        val finish = {
            if (requestedEntry != null) close()
            else {
                editing = false
                search = ""
            }
        }
        WorldInfoEntryDialog(
            entry, labels.entry, saving, error,
            onDismiss = { if (requestedEntry != null) close() else editing = false },
            onSave = { details -> saveEntry(entryId, details, attachedName, finish) },
            onRemove = { id -> removeEntry(id, attachedName, finish) },
            trial = trial,
            trialEdit = { details -> WorldBookTrialEdit.Book.Entry(attachedName, entryId, details) },
        )
        return
    }
    if (selectingEntries && world != null) {
        WorldInfoBulkEntriesDialog(
            world.entries, search, labels, saving, error,
            close = { selectingEntries = false },
            apply = { ids, enabled -> setEntriesEnabled(ids, enabled, attachedName) { selectingEntries = false } },
        )
        return
    }
    if (removing && world != null) {
        ConfirmRemovalDialog(
            itemName = world.name,
            heading = if (attached == null) labels.confirmRemove else labels.confirmDetachBook,
            message = if (attached == null) labels.removeMessage else labels.detachBookMessage,
            removeLabel = if (attached == null) labels.remove else labels.detachBook,
            dismissLabel = labels.entry.cancel,
            onDismiss = { removing = false },
            onRemove = {
                removing = false
                if (attachedName == null) remove() else detachBook(attachedName) { selectedAttachment = null }
            },
        )
        return
    }

    AlertDialog(
        onDismissRequest = { if (!saving) back() },
        title = { Text(attachedName ?: labels.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            LazyColumn(Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    if (attached == null && embedded != null) TextButton(
                        onClick = { viewingEmbedded = true },
                        enabled = !saving,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(labels.embedded.title) }
                    Text(if (attached == null) world?.name ?: labels.prompt else labels.attachedBookScope)
                    if (attached != null) savedBooks.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    if (world?.limited == true) Text(labels.limited, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (world?.canAddEntry == false) Text(labels.atLimit, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (world != null || attachedBooks.isNotEmpty() || embedded != null) {
                            TextButton(
                                onClick = { trying = true },
                                enabled = !saving,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) { Text(trial.labels.title) }
                        }
                        TextButton(
                            onClick = { entryId = null; editing = true },
                            enabled = !saving && world?.canAddEntry != false,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(labels.entry.add) }
                        if (attached == null) {
                            TextButton(
                                onClick = { choosingSource = true },
                                enabled = !saving,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) { Text(labels.source.copy) }
                            TextButton(
                                onClick = { choosingSavedBook = true },
                                enabled = !saving,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) { Text(labels.savedBooks.title) }
                        }
                        if (world != null) TextButton(
                            onClick = { editingSettings = true },
                            enabled = !saving,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(labels.book.title) }
                        if (attached != null) {
                            TextButton(
                                onClick = { exportFile(attached.name) },
                                enabled = !saving,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) { Text(labels.exportFile) }
                            TextButton(
                                onClick = { removing = true },
                                enabled = !saving,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) { Text(labels.detachBook) }
                        } else if (world != null) TextButton(
                            onClick = { selectFile(true) },
                            enabled = !saving,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(labels.mergeFile) }
                    }
                }
                if (attached == null && attachedBooks.isNotEmpty()) {
                    item { Text(labels.attachedBooks, style = MaterialTheme.typography.titleSmall) }
                    items(attachedBooks, key = { "attached:${it.name}" }) { book ->
                        DropdownMenuItem(
                            text = { Text(book.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                            onClick = { selectedAttachment = book.name },
                            enabled = !saving,
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
                worldInfoEntries(
                    world, search, { search = it }, labels, enabled = !saving, manage = { selectingEntries = true },
                ) { id ->
                    entryId = id
                    editing = true
                }
                if (attached == null && world != null) item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { exportFile(null) }, enabled = !saving, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(labels.exportFile)
                        }
                        TextButton(onClick = { removing = true }, enabled = !saving, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(labels.remove)
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (attached == null) TextButton(
                onClick = { selectFile(false) }, enabled = !saving, modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(if (world == null) labels.importFile else labels.replaceFile) }
        },
        dismissButton = {
            TextButton(onClick = back, enabled = !saving, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (returnsToBookList) labels.backToBooks else labels.close)
            }
        },
    )
}

internal fun LazyListScope.worldInfoEntries(
    world: WorldInfo?,
    search: String,
    changeSearch: (String) -> Unit,
    labels: WorldInfoLabels,
    enabled: Boolean,
    manage: () -> Unit,
    edit: (String) -> Unit,
) {
    val entries = world?.entries.orEmpty()
    val query = search.trim()
    val matching = entries.filter { it.matchesWorldEntrySearch(query) }
    if (entries.size > 1 || search.isNotEmpty()) item {
        ConversationSearchField(search, changeSearch, labels.search, labels.clear)
    }
    if (entries.size > 1) item {
        TextButton(onClick = manage, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(labels.bulk.manage)
        }
    }
    if (world != null && matching.isEmpty()) item {
        Text(if (entries.isEmpty()) labels.empty else labels.noMatches)
    }
    items(matching, key = { "entry:${it.id}" }) { entry ->
        DropdownMenuItem(
            text = {
                Column {
                    Text(entry.displayTitle(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val subtitle = when {
                        !entry.details.enabled -> labels.entry.disabled
                        entry.details.alwaysOn -> labels.entry.alwaysOn
                        else -> entry.details.keywords.joinToString(", ")
                    }
                    if (subtitle.isNotBlank()) Text(
                        subtitle, style = MaterialTheme.typography.bodySmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            },
            enabled = enabled,
            modifier = Modifier.heightIn(min = 48.dp),
            onClick = { edit(entry.id) },
        )
    }
}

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
    AlertDialog(
        onDismissRequest = { if (!saving) close() },
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.9f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(labels.book.title) },
        text = {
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
        },
        confirmButton = {
            TextButton(
                onClick = { updated?.let(save) },
                enabled = !saving && updated != null && updated != settings,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(labels.entry.save) }
        },
        dismissButton = {
            TextButton(onClick = close, enabled = !saving, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(labels.entry.cancel)
            }
        },
    )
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
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.9f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(if (entry == null) labels.add else labels.edit) },
        text = {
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
        },
        confirmButton = {
            TextButton(onClick = { onSave(updated) }, enabled = !saving && valid, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(labels.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.cancel) }
        },
    )
}

@Composable
private fun TrialEntryButton(title: String?, enabled: Boolean, open: () -> Unit) {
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

private class LoreSpeakerForm(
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
private fun rememberLoreSpeakerForm(entryId: String?, initial: LoreSpeakerFilter) = LoreSpeakerForm(
    initial,
    mode = rememberSaveable(entryId) { mutableStateOf(initial.mode) },
    names = rememberSaveable(entryId) { mutableStateOf(initial.names.joinToString("\n")) },
    tags = rememberSaveable(entryId) { mutableStateOf(initial.tags.joinToString("\n")) },
)

@Composable
private fun LoreSpeakerFields(form: LoreSpeakerForm, labels: WorldInfoSpeakerLabels, saving: Boolean) {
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

private class LoreSelectionForm(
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
private fun rememberLoreSelectionForm(entryId: String?, rules: WorldInfoEntryRules) = LoreSelectionForm(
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
private fun LoreSelectionFields(form: LoreSelectionForm, labels: WorldInfoRuleLabels, saving: Boolean) {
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
private fun LoreNumberField(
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
private fun WorldInfoToggle(label: String, checked: Boolean, interactive: Boolean, change: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .toggleable(value = checked, enabled = interactive, role = Role.Checkbox, onValueChange = change),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Checkbox(checked, onCheckedChange = null, enabled = interactive)
        Text(label)
    }
}

private fun String.toWorldInfoKeywords(format: LoreKeyFormat = LoreKeyFormat.Literal): List<String> =
    lineSequence().map { if (format == LoreKeyFormat.CardRegex) it else it.trim() }
        .filter(format::hasText).distinct().toList()

private fun List<String>.exceedsKeywordLimit(initial: List<String>?): Boolean =
    this != initial && (size > WorldInfo.MAX_ENTRY_KEYWORDS || any { it.length > WorldInfo.MAX_ENTRY_TEXT })

internal fun WorldInfoEntry.displayTitle(): String = details.title.ifBlank {
    details.keywords.firstOrNull { it.isNotBlank() } ?: details.content.lineSequence().firstOrNull { it.isNotBlank() } ?: id
}
