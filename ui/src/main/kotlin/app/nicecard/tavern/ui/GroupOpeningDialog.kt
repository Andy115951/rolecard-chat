package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.GroupOpeningSelection
import app.nicecard.tavern.GroupOpeningSpeaker
import app.nicecard.tavern.LibraryCharacter
import app.nicecard.tavern.UserRole
import app.nicecard.tavern.cleanConversationTitle
import kotlinx.coroutines.CancellationException

internal data class GroupOpeningLabels(
    val choose: String,
    val chosen: (String) -> String,
    val withoutOpening: String,
    val groupOpening: @Composable (Int) -> String,
    val opening: @Composable (Int) -> String,
    val loading: String,
    val error: String,
    val empty: String,
    val apply: String,
    val cancel: String,
)

private val groupOpeningSaver = listSaver<GroupOpeningSelection?, Any>(
    save = { opening -> opening?.let { listOf(it.cardContentId, it.index) }.orEmpty() },
    restore = { fields ->
        if (fields.size == 2) GroupOpeningSelection(fields[0] as String, fields[1] as Int) else null
    },
)

@Composable
internal fun rememberGroupOpening(initial: GroupOpeningSelection? = null): MutableState<GroupOpeningSelection?> =
    rememberSaveable(stateSaver = groupOpeningSaver) { mutableStateOf(initial) }

@Composable
internal fun <T : Any> GroupOpeningDialog(
    initial: GroupOpeningSelection?,
    characters: List<LibraryCharacter<T>>,
    userRole: UserRole,
    labels: GroupOpeningLabels,
    load: suspend (List<LibraryCharacter<T>>, UserRole) -> List<GroupOpeningSpeaker>,
    apply: (GroupOpeningSelection?) -> Unit,
    close: () -> Unit,
) {
    var draft by rememberGroupOpening(initial)
    val result by produceState<Result<List<GroupOpeningSpeaker>>?>(null, characters, userRole) {
        value = null
        value = try {
            Result.success(load(characters, userRole))
        } catch (failure: Exception) {
            if (failure is CancellationException) throw failure
            Result.failure(failure)
        }
    }
    val speakers = result?.getOrNull().orEmpty()
    val canApply = draft == null || speakers.any { speaker -> speaker.openings.any { it.selection == draft } }
    AlertDialog(
        onDismissRequest = close,
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.92f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(labels.choose) },
        text = {
            LazyColumn(
                Modifier.fillMaxWidth().heightIn(max = 420.dp).selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                item { OpeningChoiceRow(labels.withoutOpening, null, draft == null, enabled = true) { draft = null } }
                when {
                    result == null -> item {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text(labels.loading, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    }
                    result?.isFailure == true -> item {
                        Text(labels.error, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error)
                    }
                    speakers.isEmpty() -> item { Text(labels.empty) }
                }
                for (speaker in speakers) {
                    item {
                        val name = cleanConversationTitle(speaker.name)
                        val alias = cleanConversationTitle(speaker.speakerName)
                        Text(
                            if (name == alias) name else "$alias · $name",
                            Modifier.semantics { heading() },
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                    itemsIndexed(speaker.openings, key = { _, opening -> opening.selection.cardContentId + ":" + opening.selection.index }) { index, opening ->
                        OpeningChoiceRow(
                            if (opening.groupOnly) labels.groupOpening(index + 1) else labels.opening(index + 1),
                            opening.text,
                            selected = draft == opening.selection,
                            enabled = true,
                        ) { draft = opening.selection }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { apply(draft) }, enabled = canApply, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(labels.apply)
            }
        },
        dismissButton = {
            TextButton(onClick = close, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.cancel) }
        },
    )
}
