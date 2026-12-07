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
import androidx.compose.material3.AlertDialog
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
import app.nicecard.tavern.ModelConnection
import app.nicecard.tavern.OpeningChatSettings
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
    val search: String,
    val clear: String,
    val noMatches: String,
    val loadError: String,
    val back: String,
)

private enum class OpeningSettingsPage { Overview, Model, Preset, World }

private data class OpeningChoice(
    val key: String,
    val title: String,
    val summary: String? = null,
    val selected: Boolean,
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
                            SettingRow(labels.world, current.savedBook?.name ?: current.world?.name ?: labels.noBook, enabled) {
                                page = OpeningSettingsPage.World
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { page = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.back) }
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
            val result by loadOpeningChoices(loadBooks)
            val defaults = buildList {
                add(OpeningChoice("none", labels.noBook, selected = current.savedBook == null && current.world == null) {
                    apply(current.copy(world = null, savedBook = null))
                })
                initial.world?.let { book ->
                    add(OpeningChoice("original", labels.originalBook, book.name, selected = current.world === book) {
                        apply(current.copy(world = book, savedBook = null))
                    })
                }
            }
            val choices = result?.getOrNull().orEmpty().map { book ->
                OpeningChoice(
                    book.name, book.name, summary = labels.defaultBook.takeIf { book.defaultForNewChats },
                    selected = book == current.savedBook,
                ) {
                    apply(current.copy(world = null, savedBook = book))
                }
            }
            OpeningChoiceDialog(labels.world, labels, enabled, choices, labels.emptyBooks,
                loading = result == null, failed = result?.isFailure == true, defaults = defaults, back = back,
            )
        }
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
            LazyColumn(
                Modifier.fillMaxWidth().heightIn(max = 340.dp).selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (choices.size > 1 || search.isNotEmpty()) item {
                    ConversationSearchField(search, { search = it }, labels.search, labels.clear)
                }
                items(defaults, key = { "default:${it.key}" }) { ChoiceRow(it, enabled) }
                when {
                    loading -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                    failed -> item { Text(labels.loadError, color = MaterialTheme.colorScheme.error) }
                    choices.isEmpty() -> item { Text(empty, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    filtered.isEmpty() -> item { Text(labels.noMatches) }
                    else -> items(filtered, key = { "choice:${it.key}" }) { ChoiceRow(it, enabled) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = back, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.back) }
        },
    )
}

@Composable
private fun ChoiceRow(choice: OpeningChoice, enabled: Boolean) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .selectable(choice.selected, enabled = enabled, role = Role.RadioButton, onClick = choice.choose)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = choice.selected, enabled = enabled, onClick = null)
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
