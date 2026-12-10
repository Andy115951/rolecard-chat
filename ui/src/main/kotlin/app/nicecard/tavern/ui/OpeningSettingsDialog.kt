package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.ConnectionProfiles
import app.nicecard.tavern.GenerationPreset
import app.nicecard.tavern.WorldBookImportResult
import app.nicecard.tavern.MAX_ADDITIONAL_WORLD_BOOKS
import app.nicecard.tavern.ModelConnection
import app.nicecard.tavern.OpeningChatSettings
import app.nicecard.tavern.OpeningWorldBook
import app.nicecard.tavern.SavedWorldBook
import kotlinx.coroutines.CancellationException

internal data class OpeningSettingsLabels(
    val title: String,
    val model: String,
    val automaticModel: String,
    val missingModel: String,
    val emptyModels: String,
    val presets: String,
    val initialGeneration: String,
    val emptyPresets: String,
    val world: String,
    val noBook: String,
    val originalBook: String,
    val defaultBook: String,
    val emptyBooks: String,
    val selectedBooks: (Int) -> String,
    val bookLimit: (Int) -> String,
    val search: String,
    val clear: String,
    val noMatches: String,
    val loadError: String,
    val back: String,
    val apply: String,
    val cancel: String,
)

internal data class OpeningBookImporter(
    val label: String,
    val labels: WorldBookImportLabels,
    val limited: String,
    val error: String?,
    val picker: @Composable ((WorldBookImportResult) -> Unit) -> (() -> Unit),
)

internal data class OpeningSettingsEdit(
    val initial: OpeningChatSettings,
    val current: OpeningChatSettings,
    val showModel: Boolean,
    val enabled: Boolean,
    val change: (OpeningChatSettings) -> Unit,
)

internal data class OpeningSettingsLaunch(
    val title: String,
    val startLabel: String,
    val error: String?,
    val close: () -> Unit,
    val start: (OpeningChatSettings) -> Unit,
)

private enum class OpeningSettingsPage { Overview, Model, Preset, World, Trial }

private data class OpeningChoice(
    val key: String,
    val title: String,
    val summary: String? = null,
    val selected: Boolean,
    val available: Boolean = true,
    val choose: () -> Unit,
)

@Composable
internal fun OpeningSettings(
    initial: OpeningChatSettings,
    current: OpeningChatSettings,
    profiles: ConnectionProfiles,
    labels: OpeningSettingsLabels,
    enabled: Boolean,
    connectionName: @Composable (ModelConnection) -> String,
    loadPresets: suspend () -> List<GenerationPreset>,
    loadBooks: suspend () -> List<SavedWorldBook>,
    bookImporter: OpeningBookImporter,
    worldBooksShortcut: Boolean,
    change: (OpeningChatSettings) -> Unit,
    showModel: Boolean = true,
    trial: (@Composable (OpeningChatSettings) -> WorldBookTrialControls)? = null,
    launch: OpeningSettingsLaunch? = null,
) {
    var page by rememberSaveable { mutableStateOf(OpeningSettingsPage.Overview.takeIf { launch != null }) }
    var startingChat by rememberSaveable { mutableStateOf(false) }
    val bookDetail = when (current.books.size) {
        0 -> labels.noBook
        1 -> current.books.single().name
        else -> labels.selectedBooks(current.books.size)
    }
    if (launch == null) {
        if (worldBooksShortcut) {
            SettingRow(labels.world, bookDetail, enabled) { page = OpeningSettingsPage.World }
        }
        TextButton(
            onClick = { page = OpeningSettingsPage.Overview },
            enabled = enabled,
            modifier = Modifier.heightIn(min = 48.dp),
        ) { Text(labels.title) }
    }
    fun apply(settings: OpeningChatSettings) {
        change(settings)
        page = OpeningSettingsPage.Overview
    }
    val back = { page = OpeningSettingsPage.Overview }
    when (page) {
        null -> Unit
        OpeningSettingsPage.Overview -> {
            val model = profiles.forChat(current.modelOverride)?.model
            val trialLabel = trial?.invoke(current)?.labels?.title
            val dismiss: () -> Unit = {
                if (launch == null) page = null
                else if (enabled) launch.close()
            }
            AlertDialog(
                onDismissRequest = dismiss,
                modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.9f),
                properties = DialogProperties(usePlatformDefaultWidth = false),
                title = { Text(launch?.title ?: labels.title) },
                text = {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                        if (launch != null && !enabled) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                        val error = launch?.error.takeIf { startingChat }
                        if (error != null) item {
                            Text(
                                error,
                                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        if (showModel) item {
                            SettingRow(
                                labels.model,
                                if (current.modelOverride == null) labels.automaticModel else model ?: labels.missingModel,
                                enabled,
                            ) { page = OpeningSettingsPage.Model }
                        }
                        item {
                            SettingRow(labels.presets, current.presetName ?: labels.initialGeneration, enabled) {
                                page = OpeningSettingsPage.Preset
                            }
                        }
                        if (!worldBooksShortcut) item {
                            SettingRow(labels.world, bookDetail, enabled) {
                                page = OpeningSettingsPage.World
                            }
                        }
                        if (launch != null && trialLabel != null && current.books.isNotEmpty()) item {
                            TextButton(
                                onClick = { page = OpeningSettingsPage.Trial },
                                enabled = enabled,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) { Text(trialLabel) }
                        }
                    }
                },
                confirmButton = {
                    if (launch == null) TextButton(onClick = dismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(labels.back)
                    } else Button(
                        onClick = { startingChat = true; launch.start(current) },
                        enabled = enabled && (current.modelOverride == null || model != null),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(launch.startLabel) }
                },
                dismissButton = {
                    if (launch != null) TextButton(
                        onClick = dismiss, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(labels.cancel) }
                    else if (trialLabel != null) TextButton(
                        onClick = { page = OpeningSettingsPage.Trial },
                        enabled = enabled,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(trialLabel) }
                },
            )
        }
        OpeningSettingsPage.Model -> {
            val choices = mutableListOf<OpeningChoice>()
            for (profile in profiles.entries) {
                choices += OpeningChoice(
                    profile.storageKey, profile.model, connectionName(profile),
                    selected = profile.storageKey == current.modelOverride,
                ) { apply(current.copy(modelOverride = profile.storageKey)) }
            }
            OpeningChoiceDialog(labels.model, labels, enabled, choices, labels.emptyModels, back = back,
                defaults = listOf(
                    OpeningChoice("default", labels.automaticModel, profiles.active?.model, current.modelOverride == null) {
                        apply(current.copy(modelOverride = null))
                    },
                ))
        }
        OpeningSettingsPage.Preset -> {
            val result by loadOpeningChoices(loadPresets)
            val choices = result?.getOrNull().orEmpty().map { preset ->
                OpeningChoice(preset.name, preset.name, selected = preset.name == current.presetName) {
                    apply(current.copy(generation = preset.settings, presetName = preset.name))
                }
            }
            OpeningChoiceDialog(labels.presets, labels, enabled, choices, labels.emptyPresets,
                loading = result == null, failed = result?.isFailure == true, back = back,
                defaults = listOf(OpeningChoice("initial", labels.initialGeneration, selected = current.presetName == null) {
                    apply(current.copy(generation = initial.generation, presetName = null))
                }),
            )
        }
        OpeningSettingsPage.World -> {
            val finish = { page = OpeningSettingsPage.Overview.takeUnless { worldBooksShortcut } }
            OpeningWorldBookPicker(initial.books, current, labels, enabled, loadBooks, bookImporter, trial, finish) {
                change(it)
                finish()
            }
        }
        OpeningSettingsPage.Trial -> if (trial != null) WorldBookTrialDialog(trial(current), onDismiss = back)
    }
}

@Composable
private fun OpeningWorldBookPicker(
    initial: List<OpeningWorldBook>,
    current: OpeningChatSettings,
    labels: OpeningSettingsLabels,
    enabled: Boolean,
    load: suspend () -> List<SavedWorldBook>,
    importer: OpeningBookImporter,
    trial: (@Composable (OpeningChatSettings) -> WorldBookTrialControls)?,
    back: () -> Unit,
    apply: (OpeningChatSettings) -> Unit,
) {
    val result by loadOpeningChoices(load)
    var keys by rememberSaveable { mutableStateOf(current.books.map(OpeningWorldBook::key).toTypedArray()) }
    var imported by remember { mutableStateOf<WorldBookImportResult?>(null) }
    var searchRevision by rememberSaveable { mutableIntStateOf(0) }
    var testing by rememberSaveable { mutableStateOf(false) }
    val pickerState = rememberSaveableStateHolder()
    val saved = imported?.books ?: result?.getOrNull().orEmpty()
    val available = (current.books + initial + saved.map { OpeningWorldBook.Saved(it) })
        .distinctBy(OpeningWorldBook::key)
    val byKey = available.associateBy(OpeningWorldBook::key)
    val selected = keys.mapNotNull { byKey[it] }
    val limit = MAX_ADDITIONAL_WORLD_BOOKS + 1
    fun canSelect(book: OpeningWorldBook) =
        keys.size < limit && selected.none { it.name.equals(book.name, ignoreCase = true) }

    val pickImport = importer.picker { result ->
        val selection = selected.toMutableList()
        for (entry in result.imported) {
            if (selection.size == limit) break
            if (selection.none { it.name.equals(entry.book.name, ignoreCase = true) }) {
                selection += OpeningWorldBook.Saved(entry.book)
            }
        }
        keys = selection.map(OpeningWorldBook::key).toTypedArray()
        imported = result
        searchRevision++
    }
    val choices = available.map { book ->
        val checked = book.key in keys
        OpeningChoice(
            book.key,
            book.name,
            summary = when (book) {
                is OpeningWorldBook.Existing -> labels.originalBook
                is OpeningWorldBook.Saved -> labels.defaultBook.takeIf { book.book.defaultForNewChats }
            },
            selected = checked,
            available = checked || canSelect(book),
        ) {
            keys = if (checked) keys.filterNot { it == book.key }.toTypedArray() else keys + book.key
        }
    }
    val selection = current.copy(books = selected)
    val selectionReady = selected.size == keys.size
    val trialControls = trial?.invoke(selection)
    if (testing && trialControls != null && selectionReady) {
        WorldBookTrialDialog(trialControls, onDismiss = { testing = false })
        return
    }
    pickerState.SaveableStateProvider("world-books") {
        OpeningChoiceDialog(
            labels.world, labels, enabled, choices, labels.emptyBooks, defaults = emptyList(), back = back,
            loading = !enabled || (result == null && imported == null),
            failed = result?.isFailure == true && imported == null,
            apply = { apply(selection) },
            applyEnabled = selectionReady,
            summary = when (keys.size) {
                0 -> labels.noBook
                limit -> labels.bookLimit(limit)
                else -> labels.selectedBooks(keys.size)
            },
            searchRevision = searchRevision,
            header = {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = pickImport,
                        enabled = enabled && selectionReady,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(importer.label) }
                    if (trialControls != null) TextButton(
                        onClick = { testing = true },
                        enabled = enabled && selectionReady,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(trialControls.labels.title) }
                }
                val error = importer.error
                if (error != null) {
                    Text(error, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error)
                } else if (enabled) imported?.let {
                    WorldBookImportFeedback(it, importer.labels, importer.limited)
                }
            },
        )
    }
}

@Composable
private fun SettingRow(title: String, detail: String, enabled: Boolean, choose: () -> Unit) {
    DropdownMenuItem(
        text = { ChoiceText(title, detail) },
        onClick = choose,
        enabled = enabled,
        modifier = Modifier.heightIn(min = 48.dp),
    )
}

@Composable
private fun <T> loadOpeningChoices(load: suspend () -> List<T>): State<Result<List<T>>?> =
    produceState<Result<List<T>>?>(null) {
        value = try {
            Result.success(load())
        } catch (failure: Exception) {
            if (failure is CancellationException) throw failure
            Result.failure(failure)
        }
    }

@Composable
private fun OpeningChoiceDialog(
    title: String,
    labels: OpeningSettingsLabels,
    enabled: Boolean,
    choices: List<OpeningChoice>,
    empty: String,
    defaults: List<OpeningChoice>,
    back: () -> Unit,
    loading: Boolean = false,
    failed: Boolean = false,
    apply: (() -> Unit)? = null,
    applyEnabled: Boolean = true,
    summary: String? = null,
    searchRevision: Int = 0,
    header: (@Composable () -> Unit)? = null,
) {
    var search by rememberSaveable(searchRevision) { mutableStateOf("") }
    val query = search.trim()
    val filtered = choices.filter {
        it.title.contains(query, ignoreCase = true) || it.summary?.contains(query, ignoreCase = true) == true
    }
    AlertDialog(
        onDismissRequest = { if (enabled) back() },
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.9f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                summary?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                LazyColumn(
                    Modifier.fillMaxWidth().heightIn(max = 340.dp)
                        .then(if (apply == null) Modifier.selectableGroup() else Modifier),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (header != null) item { Column { header() } }
                    if (choices.size > 1 || search.isNotEmpty()) item {
                        ConversationSearchField(search, { search = it }, labels.search, labels.clear)
                    }
                    items(defaults, key = { "default:${it.key}" }) { ChoiceRow(it, enabled, multiple = false) }
                    if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                    if (failed) item { Text(labels.loadError, color = MaterialTheme.colorScheme.error) }
                    when {
                        choices.isEmpty() && !loading && !failed -> item { Text(empty, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        choices.isNotEmpty() && filtered.isEmpty() -> item { Text(labels.noMatches) }
                        else -> items(filtered, key = { "choice:${it.key}" }) { ChoiceRow(it, enabled, multiple = apply != null) }
                    }
                }
            }
        },
        confirmButton = {
            if (apply == null) {
                TextButton(onClick = back, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.back) }
            } else {
                Button(onClick = apply, enabled = enabled && applyEnabled, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(labels.apply)
                }
            }
        },
        dismissButton = {
            if (apply != null) TextButton(onClick = back, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(labels.cancel)
            }
        },
    )
}

@Composable
private fun ChoiceRow(choice: OpeningChoice, enabled: Boolean, multiple: Boolean) {
    val available = enabled && choice.available
    val selection = if (multiple) {
        Modifier.toggleable(choice.selected, enabled = available, role = Role.Checkbox) { choice.choose() }
    } else {
        Modifier.selectable(choice.selected, enabled = available, role = Role.RadioButton, onClick = choice.choose)
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).then(selection)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (multiple) Checkbox(checked = choice.selected, enabled = available, onCheckedChange = null)
        else RadioButton(selected = choice.selected, enabled = available, onClick = null)
        ChoiceText(choice.title, choice.summary)
    }
}

@Composable
private fun ChoiceText(title: String, detail: String?) {
    Column {
        Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis)
        detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis) }
    }
}
