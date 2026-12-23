package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.nicecard.tavern.ChatGeneration
import app.nicecard.tavern.LoreRole
import app.nicecard.tavern.LoreSecondaryRule
import app.nicecard.tavern.LoreSource
import app.nicecard.tavern.LoreSpeakerMode
import app.nicecard.tavern.WorldBookTrialEdit
import app.nicecard.tavern.LoreTrialEditTarget
import app.nicecard.tavern.WorldInfo
import app.nicecard.tavern.WorldInfoEntry
import app.nicecard.tavern.WorldInfoEntryDetails
import app.nicecard.tavern.WorldInfoSettings
import app.nicecard.tavern.WorldInfoSource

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
    val pages = LocalWorldBookPages.current
    var selectedAttachment by rememberSaveable {
        val first = attachedBooks.firstOrNull()?.name.takeIf { pages != null && primaryWorld == null && initialEntry == null }
        mutableStateOf(initialAttachment ?: first)
    }
    val listState = rememberLazyListState()
    var filter by rememberSaveable(selectedAttachment) { mutableStateOf(WorldEntryFilter.All) }
    var trialAttachment by rememberSaveable { mutableStateOf<String?>(null) }
    var trying by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(requestedEntry != null) }
    val activeName = if (pages != null && trying && editing) trialAttachment else selectedAttachment
    val attached = attachedBooks.firstOrNull { it.name == activeName }
    val attachedName = attached?.name
    val world = attached ?: primaryWorld
    val returnsToBookList = attachedName != null && attachedName != initialAttachment
    val back = { if (returnsToBookList) selectedAttachment = null else close() }
    var search by rememberSaveable(selectedAttachment) { mutableStateOf("") }
    var selectingEntries by rememberSaveable(selectedAttachment) { mutableStateOf(false) }
    var editingSettings by rememberSaveable { mutableStateOf(false) }
    var entryId by rememberSaveable { mutableStateOf(requestedEntry?.entryId) }
    var removing by rememberSaveable { mutableStateOf(false) }
    var choosingSource by rememberSaveable { mutableStateOf(false) }
    var choosingSavedBook by rememberSaveable { mutableStateOf(false) }
    var viewingEmbedded by rememberSaveable { mutableStateOf(false) }
    var embeddedTrialEntry by rememberSaveable { mutableStateOf<Int?>(null) }
    var rerunTrial by rememberSaveable { mutableStateOf(false) }
    val trialState = rememberWorldBookTrialState()
    if (initialEntry is LoreTrialEditTarget.Embedded) {
        if (embedded?.card?.embeddedLore?.any { it.index == initialEntry.index } == true) {
            EmbeddedWorldInfoDialog(embedded, labels, saving, trial = trial, initialTrialEntry = initialEntry.index, back = close)
        } else LaunchedEffect(Unit) { close() }
        return
    }
    if (trying && !editing && !viewingEmbedded) {
        WorldBookTrialDialog(trial, rerun = rerunTrial, trialState = trialState, openEntry = { target ->
            if (saving) null else when (target) {
                is LoreTrialEditTarget.Book -> {
                    val book = if (target.attachedName == null) primaryWorld
                    else attachedBooks.firstOrNull { it.name == target.attachedName }
                    if (book?.entries?.any { it.id == target.entryId } == true) {
                        {
                            rerunTrial = true
                            if (pages == null) selectedAttachment = target.attachedName else trialAttachment = target.attachedName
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
            trialState.value = WorldBookTrialState()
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
                if (pages == null || entryId == null) search = ""
                if (entryId == null) filter = WorldEntryFilter.All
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
    val filtered = remember(world, filter) {
        val entries = world?.entries.orEmpty()
        if (filter == WorldEntryFilter.All) entries else entries.filter(filter::matches)
    }
    if (selectingEntries && world != null) {
        WorldInfoBulkEntriesDialog(
            filtered, search, labels, saving, error,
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

    if (pages != null) {
        pages.Browse(
            WorldBrowser(
                labels, primaryWorld, attachedBooks, attachedName, filtered, listState,
                search, filter, saving, error ?: savedBooks.error,
                choose = { selectedAttachment = it; listState.requestScrollToItem(0) },
                changeSearch = { search = it; listState.requestScrollToItem(0) },
                changeFilter = { filter = it; listState.requestScrollToItem(0) },
                edit = { entryId = it; editing = true },
                manage = { selectingEntries = true },
                trial = { trying = true },
                sources = { choosingSource = true },
                library = { choosingSavedBook = true },
                embedded = if (embedded != null) ({ viewingEmbedded = true }) else null,
                hasCardEntries = !embedded?.card?.lore.isNullOrEmpty(),
                settings = { editingSettings = true },
                importFile = selectFile,
                export = { exportFile(attachedName) },
                remove = { removing = true },
                close = close,
            ),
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

internal fun WorldInfoEntry.displayTitle(): String = details.title.ifBlank {
    details.keywords.firstOrNull { it.isNotBlank() } ?: details.content.lineSequence().firstOrNull { it.isNotBlank() } ?: id
}
