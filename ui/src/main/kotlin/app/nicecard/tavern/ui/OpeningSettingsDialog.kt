package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.ConnectionProfiles
import app.nicecard.tavern.GenerationPreset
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
internal fun OpeningSettingsButton(
    initial: OpeningChatSettings,
    current: OpeningChatSettings,
    profiles: ConnectionProfiles,
    labels: OpeningSettingsLabels,
    enabled: Boolean,
    connectionName: @Composable (ModelConnection) -> String,
    loadPresets: suspend () -> List<GenerationPreset>,
    loadBooks: suspend () -> List<SavedWorldBook>,
    change: (OpeningChatSettings) -> Unit,
    trial: WorldBookTrialControls? = null,
) {
    var page by rememberSaveable { mutableStateOf<OpeningSettingsPage?>(null) }
    TextButton(
        onClick = { page = OpeningSettingsPage.Overview },
        enabled = enabled,
        modifier = Modifier.heightIn(min = 48.dp),
    ) { Text(labels.title) }
    fun apply(settings: OpeningChatSettings) {
        change(settings)
        page = OpeningSettingsPage.Overview
    }
    val back = { page = OpeningSettingsPage.Overview }
    when (page) {
        null -> Unit
        OpeningSettingsPage.Overview -> {
            val model = profiles.forChat(current.modelOverride)?.model
            AlertDialog(
                onDismissRequest = { page = null },
                modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.9f),
                properties = DialogProperties(usePlatformDefaultWidth = false),
                title = { Text(labels.title) },
                text = {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                        item {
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
                        item {
                            val detail = when (current.books.size) {
                                0 -> labels.noBook
                                1 -> current.books.single().name
                                else -> labels.selectedBooks(current.books.size)
                            }
                            SettingRow(labels.world, detail, enabled) {
                                page = OpeningSettingsPage.World
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { page = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.back) }
                },
                dismissButton = {
                    if (trial != null) TextButton(
                        onClick = { page = OpeningSettingsPage.Trial },
                        enabled = enabled,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(trial.labels.title) }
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
            OpeningWorldBookPicker(initial.books, current.books, labels, enabled, loadBooks, back) {
                apply(current.copy(books = it))
            }
        }
        OpeningSettingsPage.Trial -> if (trial != null) WorldBookTrialDialog(trial, onDismiss = back)
    }
}

@Composable
private fun OpeningWorldBookPicker(
    initial: List<OpeningWorldBook>,
    current: List<OpeningWorldBook>,
    labels: OpeningSettingsLabels,
    enabled: Boolean,
    load: suspend () -> List<SavedWorldBook>,
    back: () -> Unit,
    apply: (List<OpeningWorldBook>) -> Unit,
) {
    val result by loadOpeningChoices(load)
    var keys by rememberSaveable { mutableStateOf(current.map(OpeningWorldBook::key).toTypedArray()) }
    val available = (current + initial + result?.getOrNull().orEmpty().map { OpeningWorldBook.Saved(it) })
        .distinctBy(OpeningWorldBook::key)
    val byKey = available.associateBy(OpeningWorldBook::key)
    val selected = keys.mapNotNull { byKey[it] }
    val limit = MAX_ADDITIONAL_WORLD_BOOKS + 1
    val choices = available.map { book ->
        val checked = book.key in keys
        val canAdd = keys.size < limit && selected.none { it.name.equals(book.name, ignoreCase = true) }
        OpeningChoice(
            book.key,
            book.name,
            summary = when (book) {
                is OpeningWorldBook.Existing -> labels.originalBook
                is OpeningWorldBook.Saved -> labels.defaultBook.takeIf { book.book.defaultForNewChats }
            },
            selected = checked,
            available = checked || canAdd,
        ) {
            keys = if (checked) keys.filterNot { it == book.key }.toTypedArray() else keys + book.key
        }
    }
    OpeningChoiceDialog(
        labels.world, labels, enabled, choices, labels.emptyBooks, defaults = emptyList(), back = back,
        loading = result == null,
        failed = result?.isFailure == true,
        apply = { apply(selected) },
        applyEnabled = selected.size == keys.size,
        summary = when (keys.size) {
            0 -> labels.noBook
            limit -> labels.bookLimit(limit)
            else -> labels.selectedBooks(keys.size)
        },
    )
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
) {
    var search by rememberSaveable { mutableStateOf("") }
    val query = search.trim()
    val filtered = choices.filter {
        it.title.contains(query, ignoreCase = true) || it.summary?.contains(query, ignoreCase = true) == true
    }
    AlertDialog(
        onDismissRequest = back,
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
                TextButton(onClick = back, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.back) }
            } else {
                Button(onClick = apply, enabled = enabled && applyEnabled, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(labels.apply)
                }
            }
        },
        dismissButton = {
            if (apply != null) TextButton(onClick = back, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.cancel) }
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
