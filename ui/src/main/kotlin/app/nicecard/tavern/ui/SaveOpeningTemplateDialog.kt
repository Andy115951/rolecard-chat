package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.OpeningTemplateSummary
import kotlinx.coroutines.CancellationException
import java.util.UUID

internal data class SaveOpeningTemplateLabels(
    val title: String,
    val name: String,
    val hint: String,
    val save: String,
    val cancel: String,
    val back: String,
    val chooseExisting: String,
    val search: String,
    val clearSearch: String,
    val empty: String,
    val noMatches: String,
    val loadError: String,
    val confirm: String,
    val replace: String,
    val replaceMessage: String,
)

@Composable
internal fun SaveOpeningTemplateDialog(
    labels: SaveOpeningTemplateLabels,
    hasTemplates: Boolean,
    busy: Boolean,
    error: String?,
    load: suspend () -> List<OpeningTemplateSummary>,
    save: (name: String, onSaved: () -> Unit) -> Unit,
    update: (id: UUID, onSaved: () -> Unit) -> Unit,
    close: () -> Unit,
) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    var selection by rememberSaveable { mutableStateOf<String?>(null) }
    var attempted by rememberSaveable { mutableStateOf(false) }
    val holder = rememberSaveableStateHolder()
    if (!choosing) {
        holder.SaveableStateProvider("newTemplate") {
            EditChatLabelDialog(
                initialValue = "",
                heading = labels.title,
                fieldLabel = labels.name,
                saveLabel = labels.save,
                dismissLabel = labels.cancel,
                hint = labels.hint,
                saving = busy,
                error = error.takeIf { attempted },
                onDismiss = close,
                onSave = { name -> attempted = true; save(name, close) },
                additionalContent = if (hasTemplates) {
                    {
                        TextButton(
                            onClick = { attempted = false; choosing = true },
                            modifier = Modifier.heightIn(min = 48.dp),
                            enabled = !busy,
                        ) { Text(labels.chooseExisting) }
                    }
                } else null,
            )
        }
        return
    }

    val templates by produceState<Result<List<OpeningTemplateSummary>>?>(null) {
        value = try {
            Result.success(load())
        } catch (failure: Exception) {
            if (failure is CancellationException) throw failure
            Result.failure(failure)
        }
    }
    val items = templates?.getOrNull().orEmpty()
    val target = items.firstOrNull { it.id.toString() == selection }
    if (target == null) {
        holder.SaveableStateProvider("pickTemplate") {
            ChatPickerDialog(
                title = labels.chooseExisting,
                chats = items,
                enabled = !busy,
                loading = templates == null,
                empty = labels.empty,
                error = labels.loadError.takeIf { templates?.isFailure == true },
                describe = { ChatPickerRow(it.name) },
                closeLabel = labels.back,
                close = { selection = null; choosing = false },
                open = { selection = it.id.toString() },
                search = ChatPickerSearch(labels.search, labels.clearSearch, labels.noMatches, { it.name }, { it.id.toString() }),
            )
        }
        return
    }

    val back = { attempted = false; selection = null }
    AlertDialog(
        onDismissRequest = { if (!busy) back() },
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.9f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(labels.confirm) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(target.name, style = MaterialTheme.typography.titleMedium)
                Text(labels.replaceMessage)
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (attempted && error != null) Text(
                    error,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { attempted = true; update(target.id, close) },
                enabled = !busy,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(labels.replace) }
        },
        dismissButton = {
            TextButton(onClick = back, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(labels.back)
            }
        },
    )
}
