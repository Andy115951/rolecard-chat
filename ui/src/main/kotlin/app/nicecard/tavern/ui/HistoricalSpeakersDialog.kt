package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.LibraryCharacter
import app.nicecard.tavern.speakerCardsByName
import app.nicecard.tavern.speakerNameKey
import kotlin.coroutines.cancellation.CancellationException

internal data class HistoricalSpeakerControls<T : Any>(
    val names: List<String>,
    val title: String,
    val explanation: String,
    val chooseCard: String,
    val noMatch: String,
    val multipleMatches: String,
    val skip: String,
    val skipped: String,
    val add: (Int) -> String,
    val back: String,
    val save: (Map<String, LibraryCharacter<T>?>, () -> Unit) -> Unit,
    val initialAssignments: Map<String, String> = emptyMap(),
    val suggestUnassigned: Boolean = true,
)

@Composable
internal fun <T : Any> rememberSpeakerLibrary(revision: Int, load: suspend () -> List<LibraryCharacter<T>>) =
    produceState<Result<List<LibraryCharacter<T>>>?>(null, revision) {
        value = null
        value = try {
            Result.success(load())
        } catch (failure: Exception) {
            if (failure is CancellationException) throw failure
            Result.failure(failure)
        }
    }

@Composable
internal fun <T : Any> HistoricalSpeakersDialog(
    controls: HistoricalSpeakerControls<T>,
    cards: Result<List<LibraryCharacter<T>>>?,
    listLabels: CharacterListLabels,
    enabled: Boolean,
    error: String?,
    close: () -> Unit,
) {
    var assignments by rememberSaveable { mutableStateOf(HashMap(controls.initialAssignments)) }
    var choosingFor by rememberSaveable { mutableStateOf<String?>(null) }
    var search by rememberSaveable { mutableStateOf("") }
    val loaded = cards?.getOrNull()
    val byId = remember(loaded) { loaded.orEmpty().associateBy { it.contentId } }
    val suggestions = remember(loaded) { speakerCardsByName(loaded.orEmpty()) }
    val selected = remember(controls.names, assignments, suggestions, byId) {
        controls.names.associateWith { name ->
            val key = speakerNameKey(name)
            val assignment = assignments[key]
            if (assignment == null && controls.suggestUnassigned) suggestions[key]?.singleOrNull() else byId[assignment]
        }
    }
    val selectedCount = selected.values.filterNotNull().distinctBy { it.contentId }.size
    val roleName = choosingFor
    fun choose(contentId: String) {
        if (roleName == null) return
        assignments = HashMap(assignments).apply { put(speakerNameKey(roleName), contentId) }
        choosingFor = null
    }
    val dismiss = { if (roleName == null) close() else choosingFor = null }
    AlertDialog(
        onDismissRequest = { if (enabled) dismiss() },
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.9f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = {
            Text(roleName ?: controls.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!enabled || cards == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (cards?.isFailure == true) Text(listLabels.error, color = MaterialTheme.colorScheme.error)
                error?.let {
                    Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error)
                }
                if (roleName == null) {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 340.dp)) {
                        item { Text(controls.explanation, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        items(controls.names, key = ::speakerNameKey) { name ->
                            val assigned = selected[name]
                            val matched = suggestions[speakerNameKey(name)].orEmpty()
                            val detail = when {
                                assigned != null -> assigned.name
                                speakerNameKey(name) in assignments && assignments[speakerNameKey(name)].isNullOrEmpty() ->
                                    controls.skipped
                                matched.size > 1 -> controls.multipleMatches
                                else -> controls.noMatch
                            }
                            DropdownMenuItem(
                                text = { SpeakerMappingText(name, detail) },
                                onClick = { search = ""; choosingFor = name },
                                enabled = enabled && loaded != null,
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                } else {
                    val matches = suggestions[speakerNameKey(roleName)].orEmpty().mapTo(mutableSetOf()) { it.contentId }
                    val query = search.trim()
                    val choices = byId.values.filter { card ->
                        card.name.contains(query, ignoreCase = true) || card.speakerName.contains(query, ignoreCase = true) ||
                            card.tags.any { it.contains(query, ignoreCase = true) }
                    }.sortedBy { it.contentId !in matches }
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 340.dp)) {
                        item { Text(controls.chooseCard, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        if (byId.size > 1 || search.isNotEmpty()) item {
                            ConversationSearchField(search, { search = it }, listLabels.search, listLabels.clear)
                        }
                        if (loaded != null && choices.isEmpty()) item {
                            Text(if (query.isEmpty()) listLabels.empty else listLabels.noMatches)
                        }
                        items(choices, key = { it.contentId }) { card ->
                            val title = if (card.name == card.speakerName) card.name else "${card.name} · ${card.speakerName}"
                            DropdownMenuItem(
                                text = { SpeakerMappingText(title, card.descriptionPreview) },
                                onClick = { choose(card.contentId) },
                                enabled = enabled,
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (roleName == null) {
                TextButton(
                    onClick = { controls.save(selected, close) },
                    enabled = enabled && loaded != null && (selectedCount > 0 || controls.initialAssignments.isNotEmpty()),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(controls.add(selectedCount)) }
            } else TextButton(
                onClick = { choose("") }, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(controls.skip) }
        },
        dismissButton = {
            TextButton(onClick = dismiss, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) { Text(controls.back) }
        },
    )
}

@Composable
private fun SpeakerMappingText(title: String, detail: String) {
    Column {
        Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (detail.isNotBlank()) Text(
            detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
}
