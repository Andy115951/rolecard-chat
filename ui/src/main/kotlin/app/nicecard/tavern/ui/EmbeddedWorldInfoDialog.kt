package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.CharacterCard
import app.nicecard.tavern.EmbeddedLoreEdit
import app.nicecard.tavern.EmbeddedLoreEntry
import app.nicecard.tavern.LoreKeyFormat
import app.nicecard.tavern.SavedCharacterEditor
import app.nicecard.tavern.WorldBookTrialEdit
import app.nicecard.tavern.LoreTrialEditTarget
import app.nicecard.tavern.WorldInfoEntry
import app.nicecard.tavern.WorldInfoSettings
import app.nicecard.tavern.editableDetails
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal data class EmbeddedWorldInfoLabels(
    val title: String,
    val scope: String,
    val cannotAdd: String,
    val removeMessage: String,
    val untitled: (Int) -> String,
    val limited: String,
    val enable: String,
    val disable: String,
)

internal data class EmbeddedWorldInfoControls(
    val card: CharacterCard,
    val error: String?,
    val edit: (EmbeddedLoreEdit, () -> Unit) -> Unit,
)

@Composable
internal fun SavedCardWorldInfoDialog(
    labels: WorldInfoLabels,
    scopeDescription: String,
    loadError: String,
    saveError: String,
    load: suspend () -> SavedCharacterEditor,
    edit: suspend (String, EmbeddedLoreEdit) -> SavedCharacterEditor,
    close: () -> Unit,
) {
    val loaded by produceState<Result<SavedCharacterEditor>?>(null) {
        value = try {
            Result.success(load())
        } catch (failure: Exception) {
            if (failure is CancellationException) throw failure
            Result.failure(failure)
        }
    }
    var latest by remember { mutableStateOf<SavedCharacterEditor?>(null) }
    val editor = latest ?: loaded?.getOrNull()
    if (editor == null) {
        AlertDialog(
            onDismissRequest = close,
            title = { Text(labels.embedded.title) },
            text = {
                if (loaded == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                else Text(loadError, color = MaterialTheme.colorScheme.error)
            },
            confirmButton = {
                TextButton(onClick = close, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.source.back) }
            },
        )
        return
    }

    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    EmbeddedWorldInfoDialog(
        controls = EmbeddedWorldInfoControls(
            card = editor.card,
            error = saveError.takeIf { failed },
            edit = { change, onSaved ->
                if (!saving) {
                    saving = true
                    failed = false
                    scope.launch {
                        try {
                            latest = edit(editor.contentId, change)
                            onSaved()
                        } catch (failure: Exception) {
                            if (failure is CancellationException) throw failure
                            failed = true
                        } finally {
                            saving = false
                        }
                    }
                }
            },
        ),
        labels = labels.copy(embedded = labels.embedded.copy(scope = scopeDescription)),
        saving = saving,
        back = close,
    )
}

@Composable
internal fun EmbeddedWorldInfoDialog(
    controls: EmbeddedWorldInfoControls,
    labels: WorldInfoLabels,
    saving: Boolean,
    trial: WorldBookTrialControls? = null,
    initialTrialEntry: Int? = null,
    back: () -> Unit,
) {
    var search by rememberSaveable { mutableStateOf("") }
    var selectedIndex by rememberSaveable { mutableStateOf(initialTrialEntry) }
    var selectingEntries by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(initialTrialEntry != null) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var trying by rememberSaveable { mutableStateOf(false) }
    var rerunTrial by rememberSaveable { mutableStateOf(false) }
    val trialFilter = rememberWorldBookTrialFilter()
    val embedded = labels.embedded
    val card = controls.card
    val entries = card.embeddedLore
    if (trying && !editing && trial != null) {
        WorldBookTrialDialog(trial, rerun = rerunTrial, filterState = trialFilter, openEntry = { target ->
            if (!saving && target is LoreTrialEditTarget.Embedded && entries.any { it.index == target.index }) {
                {
                    rerunTrial = true
                    selectedIndex = target.index
                    editing = true
                }
            } else null
        }) {
            trying = false
            rerunTrial = false
            trialFilter.value = WorldBookTrialFilter()
            selectedIndex = null
        }
        return
    }
    val selected = entries.firstOrNull { it.index == selectedIndex }
    if (settingsOpen && card.canEditEmbeddedLoreSettings) {
        WorldInfoSettingsDialog(
            settings = WorldInfoSettings(card.scanDepth, card.recursiveLore, card.loreTokenBudget),
            labels = labels,
            saving = saving,
            error = controls.error,
            close = { settingsOpen = false },
            save = { controls.edit(EmbeddedLoreEdit.SetBookSettings(it)) { settingsOpen = false } },
            trial = trial,
            trialEdit = { WorldBookTrialEdit.Embedded(EmbeddedLoreEdit.SetBookSettings(it)) },
        )
        return
    }
    if (editing) {
        val finish = { if (initialTrialEntry != null) back() else editing = false }
        WorldInfoEntryDialog(
            entry = selected?.let { WorldInfoEntry(it.index.toString(), it.editableDetails()) },
            labels = labels.entry.copy(removeMessage = embedded.removeMessage),
            defaultKeyFormat = LoreKeyFormat.Literal,
            saving = saving,
            error = controls.error,
            onDismiss = finish,
            trial = trial,
            trialEdit = { details ->
                val edit = if (selected == null) EmbeddedLoreEdit.Add(details)
                else EmbeddedLoreEdit.Update(selected.index, details)
                WorldBookTrialEdit.Embedded(edit)
            },
            onSave = { details ->
                val change = if (selected == null) EmbeddedLoreEdit.Add(details)
                else EmbeddedLoreEdit.Update(selected.index, details)
                controls.edit(change) {
                    if (selected == null) search = ""
                    finish()
                }
            },
            onRemove = selected?.let { entry ->
                {
                    controls.edit(EmbeddedLoreEdit.Remove(entry.index)) {
                        selectedIndex = null
                        finish()
                    }
                }
            },
        )
        return
    }
    if (selectingEntries) {
        val editable = remember(entries, embedded) {
            entries.map { WorldInfoEntry(it.index.toString(), it.editableDetails().copy(title = it.displayTitle(embedded))) }
        }
        WorldInfoBulkEntriesDialog(
            editable, search, labels, saving, controls.error,
            close = { selectingEntries = false },
            apply = { ids, enabled ->
                controls.edit(EmbeddedLoreEdit.SetEntriesEnabled(ids.mapTo(mutableSetOf(), String::toInt), enabled)) {
                    selectingEntries = false
                }
            },
        )
        return
    }
    val dismiss = { if (selected != null) selectedIndex = null else back() }
    AlertDialog(
        onDismissRequest = { if (!saving) dismiss() },
        modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(0.92f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(selected?.displayTitle(embedded) ?: embedded.title) },
        text = {
            if (selected == null) {
                val query = search.trim()
                val matching = entries.filter { entry ->
                    entry.displayTitle(embedded).contains(query, ignoreCase = true) ||
                        entry.content.contains(query, ignoreCase = true) ||
                        entry.keywords.any { it.contains(query, ignoreCase = true) } ||
                        entry.secondaryKeywords.any { it.contains(query, ignoreCase = true) }
                }
                LazyColumn(Modifier.heightIn(max = 440.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { Text(embedded.scope, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    if (trial != null) item {
                        TextButton(
                            onClick = { trying = true },
                            enabled = !saving,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(trial.labels.title) }
                    }
                    if (card.canEditEmbeddedLoreSettings) item {
                        TextButton(
                            onClick = { settingsOpen = true },
                            enabled = !saving,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(labels.book.title) }
                    }
                    if (!card.canAddEmbeddedLore) item {
                        Text(embedded.cannotAdd, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (entries.size > 1 || search.isNotEmpty()) item {
                        ConversationSearchField(search, { search = it }, labels.search, labels.clear)
                    }
                    if (entries.size > 1) item {
                        TextButton(
                            onClick = { selectingEntries = true },
                            enabled = !saving,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(labels.bulk.manage) }
                    }
                    if (matching.isEmpty()) item {
                        Text(if (entries.isEmpty()) labels.empty else labels.noMatches)
                    }
                    items(matching, key = { it.index }) { entry ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(entry.displayTitle(embedded), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    val subtitle = when {
                                        !entry.enabled -> labels.entry.disabled
                                        entry.skipped -> embedded.limited
                                        entry.alwaysOn -> labels.entry.alwaysOn
                                        else -> entry.keywords.joinToString(", ")
                                    }
                                    if (subtitle.isNotBlank()) Text(
                                        subtitle, style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            },
                            onClick = { selectedIndex = entry.index },
                            enabled = !saving,
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
            } else {
                SelectionContainer {
                    Column(
                        Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TextButton(
                            onClick = { editing = true },
                            enabled = !saving,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(labels.entry.edit) }
                        Text(if (selected.enabled) labels.entry.enabled else labels.entry.disabled)
                        if (selected.skipped) Text(embedded.limited, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (selected.alwaysOn) Text(labels.entry.alwaysOn)
                        if (selected.keywords.isNotEmpty()) {
                            Text(labels.entry.keywords, style = MaterialTheme.typography.titleSmall)
                            Text(selected.keywords.joinToString(", "))
                        }
                        if (selected.secondaryKeywords.isNotEmpty()) {
                            Text(labels.entry.matching.secondaryKeywords, style = MaterialTheme.typography.titleSmall)
                            Text(selected.secondaryKeywords.joinToString(", "))
                        }
                        Text(selected.content)
                        controls.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        },
        confirmButton = {
            when {
                selected != null -> TextButton(
                    onClick = { controls.edit(EmbeddedLoreEdit.SetEnabled(selected.index, !selected.enabled)) {} },
                    enabled = !saving,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(if (selected.enabled) embedded.disable else embedded.enable) }
                card.canAddEmbeddedLore -> TextButton(
                    onClick = { editing = true },
                    enabled = !saving,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(labels.entry.add) }
                else -> TextButton(onClick = back, enabled = !saving, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(labels.source.back)
                }
            }
        },
        dismissButton = if (selected == null && !card.canAddEmbeddedLore) null else {
            {
                TextButton(onClick = dismiss, enabled = !saving, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(labels.source.back)
                }
            }
        },
    )
}

private fun EmbeddedLoreEntry.displayTitle(labels: EmbeddedWorldInfoLabels): String = title.ifBlank {
    keywords.firstOrNull { it.isNotBlank() } ?: labels.untitled(index + 1)
}
