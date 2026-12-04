package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.nicecard.tavern.CharacterDetails
import app.nicecard.tavern.LibraryCharacter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal data class CharacterLibraryLabels(
    val title: String,
    val loading: String,
    val search: String,
    val clear: String,
    val empty: String,
    val noMatches: String,
    val close: String,
    val saved: String,
    val importCard: String,
    val exportCard: String,
    val saveCard: String,
    val cardActions: @Composable (String) -> String,
    val remove: String,
    val confirmRemove: String,
    val removeMessage: String,
    val cancel: String,
    val error: String,
)

@Composable
internal fun <T : Any> CharacterLibraryPicker(
    labels: CharacterLibraryLabels,
    creationLabels: CharacterLabels,
    enabled: Boolean,
    revision: Int,
    transferNotice: String?,
    transferError: String?,
    creationError: String?,
    load: suspend () -> List<LibraryCharacter<T>>,
    sourceLabel: @Composable (T) -> String,
    select: (LibraryCharacter<T>) -> Unit,
    importCard: () -> Unit,
    exportCard: (LibraryCharacter<T>) -> Unit,
    saveRecentCard: (LibraryCharacter<T>) -> Unit,
    createCard: (CharacterDetails, List<String>) -> Unit,
    remove: suspend (String) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { open = true }, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(labels.title)
    }
    if (!open) return

    var search by rememberSaveable { mutableStateOf("") }
    var creating by rememberSaveable { mutableStateOf(false) }
    var submittedAtRevision by rememberSaveable { mutableStateOf<Int?>(null) }
    if (creating) {
        LaunchedEffect(revision, submittedAtRevision) {
            if (submittedAtRevision?.let { revision > it } == true) {
                search = ""
                creating = false
            }
        }
        CharacterDialog(
            labels = creationLabels,
            saving = !enabled,
            error = creationError.takeIf { submittedAtRevision != null },
            onDismiss = { creating = false },
            onSave = { details, alternatives ->
                submittedAtRevision = revision
                createCard(details, alternatives.orEmpty())
            },
        )
        return
    }

    val scope = rememberCoroutineScope()
    var removals by remember { mutableIntStateOf(0) }
    var removing by remember { mutableStateOf(false) }
    var removalFailed by remember { mutableStateOf(false) }
    var pendingRemoval by remember { mutableStateOf<LibraryCharacter<T>?>(null) }
    val result by produceState<Result<List<LibraryCharacter<T>>>?>(null, revision, removals) {
        value = null
        value = try {
            Result.success(load())
        } catch (failure: Exception) {
            if (failure is CancellationException) throw failure
            Result.failure(failure)
        }
    }

    AlertDialog(
        onDismissRequest = { if (!removing) open = false },
        title = { Text(labels.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = {
                            submittedAtRevision = null
                            creating = true
                        },
                        enabled = enabled && !removing,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(creationLabels.title) }
                    TextButton(
                        onClick = { removalFailed = false; importCard() },
                        enabled = enabled && !removing,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(labels.importCard) }
                }
                val loaded = result?.getOrNull()
                when {
                    result == null -> {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text(labels.loading, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    }
                    loaded == null -> Text(labels.error, color = MaterialTheme.colorScheme.error)
                    loaded.isEmpty() -> Text(labels.empty)
                    else -> {
                        if (loaded.size > 1 || search.isNotBlank()) {
                            ConversationSearchField(search, { search = it }, labels.search, labels.clear)
                        }
                        val matching = loaded.filter { it.name.contains(search.trim(), ignoreCase = true) }
                        if (matching.isEmpty()) Text(labels.noMatches)
                        else LazyColumn(Modifier.fillMaxWidth().heightIn(max = 256.dp)) {
                            items(matching, key = { it.id }) { character ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(character.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                val subtitle = if (character.saved) labels.saved
                                                else character.source?.let { sourceLabel(it) }.orEmpty()
                                                Text(subtitle, style = MaterialTheme.typography.bodySmall, maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis)
                                            }
                                        },
                                        enabled = enabled && !removing,
                                        onClick = { open = false; select(character) },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    )
                                    CharacterFileMenu(
                                        title = labels.cardActions(character.name),
                                        labels = labels,
                                        enabled = enabled && !removing,
                                        export = { removalFailed = false; exportCard(character) },
                                        save = if (character.saved) null else ({
                                            removalFailed = false
                                            saveRecentCard(character)
                                        }),
                                        remove = if (character.saved) ({ pendingRemoval = character }) else null,
                                    )
                                }
                            }
                        }
                    }
                }
                val error = if (removalFailed) labels.error else transferError
                val feedback = error ?: transferNotice
                if (feedback != null) Text(
                    feedback,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { open = false }, enabled = !removing, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(labels.close)
            }
        },
    )

    pendingRemoval?.let { character ->
        ConfirmRemovalDialog(
            itemName = character.name,
            heading = labels.confirmRemove,
            message = labels.removeMessage,
            removeLabel = labels.remove,
            dismissLabel = labels.cancel,
            onDismiss = { pendingRemoval = null },
            onRemove = {
                pendingRemoval = null
                removalFailed = false
                removing = true
                scope.launch {
                    try {
                        remove(character.id)
                        removals++
                    } catch (failure: Exception) {
                        if (failure is CancellationException) throw failure
                        removalFailed = true
                    } finally {
                        removing = false
                    }
                }
            },
        )
    }
}

@Composable
private fun CharacterFileMenu(
    title: String,
    labels: CharacterLibraryLabels,
    enabled: Boolean,
    export: () -> Unit,
    save: (() -> Unit)?,
    remove: (() -> Unit)?,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(
            onClick = { open = true },
            enabled = enabled,
            modifier = Modifier.semantics { contentDescription = title },
        ) {
            Text("⋯", Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.headlineSmall)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (save != null) DropdownMenuItem(
                text = { Text(labels.saveCard) },
                enabled = enabled,
                onClick = { open = false; save() },
            )
            DropdownMenuItem(
                text = { Text(labels.exportCard) },
                enabled = enabled,
                onClick = { open = false; export() },
            )
            if (remove != null) DropdownMenuItem(
                text = { Text(labels.remove) },
                enabled = enabled,
                onClick = { open = false; remove() },
            )
        }
    }
}
