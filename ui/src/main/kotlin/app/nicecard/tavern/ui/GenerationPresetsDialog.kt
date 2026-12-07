package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.GenerationPreset
import app.nicecard.tavern.GenerationSettings
import app.nicecard.tavern.ImportedGenerationPreset
import app.nicecard.tavern.InvalidSillyTavernGenerationPreset
import app.nicecard.tavern.MAX_CONVERSATION_TITLE_LENGTH
import app.nicecard.tavern.cleanConversationTitle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal data class GenerationPresetLabels(
    val title: String,
    val add: String,
    val importFile: String,
    val invalidImport: String,
    val imported: @Composable (String) -> String,
    val alreadySaved: @Composable (String) -> String,
    val name: String,
    val nameLimit: String,
    val empty: String,
    val save: String,
    val replace: String,
    val error: String,
    val delete: String,
    val deleteNamed: @Composable (String) -> String,
    val confirmDelete: String,
    val deleteExplanation: String,
    val back: String,
    val cancel: String,
)

internal typealias ImportPreset = suspend () -> ImportedGenerationPreset

internal data class GenerationPresetControls(
    val labels: GenerationPresetLabels,
    val load: suspend () -> List<GenerationPreset>,
    val save: suspend (GenerationPreset, GenerationPreset?) -> List<GenerationPreset>,
    val remove: suspend (GenerationPreset) -> List<GenerationPreset>,
    val importPicker: @Composable ((ImportPreset) -> Unit) -> (() -> Unit),
)

@Composable
internal fun GenerationPresetsDialog(
    controls: GenerationPresetControls,
    settings: GenerationSettings?,
    apply: (GenerationSettings) -> Unit,
    close: () -> Unit,
) {
    val labels = controls.labels
    val scope = rememberCoroutineScope()
    val result by produceState<Result<List<GenerationPreset>>?>(null) {
        value = try {
            Result.success(controls.load())
        } catch (failure: Exception) {
            if (failure is CancellationException) throw failure
            Result.failure(failure)
        }
    }
    var latest by remember { mutableStateOf<List<GenerationPreset>?>(null) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var importedName by rememberSaveable { mutableStateOf<String?>(null) }
    var importedNew by rememberSaveable { mutableStateOf(false) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var removing by rememberSaveable { mutableStateOf<String?>(null) }
    val presets = latest ?: result?.getOrNull()

    fun update(onSaved: () -> Unit = {}, change: suspend () -> List<GenerationPreset>) {
        if (saving) return
        saving = true
        error = null
        importedName = null
        scope.launch {
            try {
                latest = change()
                onSaved()
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                error = if (failure is InvalidSillyTavernGenerationPreset) labels.invalidImport else labels.error
            } finally {
                saving = false
            }
        }
    }

    val pickImport = controls.importPicker { importSelected ->
        update {
            val imported = importSelected()
            importedName = imported.preset.name
            importedNew = imported.added
            imported.presets
        }
    }

    if (adding && presets != null && settings != null) {
        val clean = cleanConversationTitle(name)
        val prior = presets.firstOrNull { it.name.equals(clean, ignoreCase = true) }
        AlertDialog(
            onDismissRequest = { if (!saving) adding = false },
            modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth(0.9f),
            properties = DialogProperties(usePlatformDefaultWidth = false),
            title = { Text(labels.add) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MessageInput(
                        name, { name = it }, labels.name, labels.nameLimit, Modifier.fillMaxWidth(),
                        maxLines = 1, enabled = !saving, maxLength = MAX_CONVERSATION_TITLE_LENGTH, singleLine = true,
                    )
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val preset = GenerationPreset(clean, settings)
                        update(onSaved = { adding = false }) { controls.save(preset, prior) }
                    },
                    enabled = !saving && clean.isNotEmpty(),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(if (prior == null) labels.save else labels.replace) }
            },
            dismissButton = {
                TextButton(onClick = { adding = false }, enabled = !saving, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(labels.cancel)
                }
            },
        )
        return
    }

    val pendingRemove = presets?.firstOrNull { it.name == removing }
    if (pendingRemove != null) {
        ConfirmRemovalDialog(
            itemName = pendingRemove.name,
            heading = labels.confirmDelete,
            message = labels.deleteExplanation,
            removeLabel = labels.delete,
            dismissLabel = labels.cancel,
            onDismiss = { removing = null },
            onRemove = { removing = null; update { controls.remove(pendingRemove) } },
        )
        return
    }

    AlertDialog(
        onDismissRequest = { if (!saving) close() },
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.9f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(labels.title) },
        text = {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                if (result == null || saving) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                item {
                    TextButton(onClick = pickImport, enabled = !saving && presets != null, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(labels.importFile)
                    }
                }
                val failure = error ?: labels.error.takeIf { result?.isFailure == true }
                if (failure != null) item {
                    Text(failure, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error)
                }
                importedName?.let { imported ->
                    item {
                        Text(
                            if (importedNew) labels.imported(imported) else labels.alreadySaved(imported),
                            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (presets?.isEmpty() == true) item { Text(labels.empty) }
                items(presets.orEmpty(), key = GenerationPreset::name) { preset ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DropdownMenuItem(
                            text = { Text(preset.name) },
                            enabled = !saving,
                            onClick = { apply(preset.settings) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        )
                        val description = labels.deleteNamed(preset.name)
                        IconButton(
                            onClick = { error = null; removing = preset.name },
                            enabled = !saving,
                            modifier = Modifier.semantics { contentDescription = description },
                        ) {
                            Text("×", Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { name = ""; error = null; adding = true },
                enabled = !saving && settings != null && presets != null,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(labels.add) }
        },
        dismissButton = {
            TextButton(onClick = close, enabled = !saving, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(labels.back)
            }
        },
    )
}
