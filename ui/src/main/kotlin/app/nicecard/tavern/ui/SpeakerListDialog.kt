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
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.LibraryCharacter
import app.nicecard.tavern.ReplyCharacterCard
import app.nicecard.tavern.SpeakerListChoice
import app.nicecard.tavern.SpeakerListEdit
import kotlinx.coroutines.CancellationException

internal data class SpeakerListLabels(
    val title: String,
    val defaultSpeaker: String,
    val originalSpeaker: String,
    val standaloneSpeaker: String,
    val add: String,
    val added: (Int) -> String,
    val remove: String,
    val removeSpeaker: (String) -> String,
    val save: String,
    val cancel: String,
    val back: String,
    val list: CharacterListLabels,
)

private data class SpeakerListRow(
    val choice: SpeakerListChoice?,
    val name: String,
    val details: String = "",
    val onRemove: (() -> Unit)? = null,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun <T : Any> SpeakerListDialog(
    savedSpeakers: List<ReplyCharacterCard>,
    preferred: ReplyCharacterCard?,
    labels: SpeakerListLabels,
    busy: Boolean,
    error: String?,
    revision: Int,
    load: suspend () -> List<LibraryCharacter<T>>,
    loadPortrait: (LibraryCharacter<T>) -> ImageBitmap?,
    sourceLabel: @Composable (T) -> String,
    save: (SpeakerListEdit<T>) -> Unit,
    close: () -> Unit,
) {
    var removedIds by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var addedIds by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    val initialDefault = preferred?.let { SpeakerListChoice.Stored(it.id) }
    var defaultKey by rememberSaveable { mutableStateOf(initialDefault?.key) }
    var showLibrary by rememberSaveable { mutableStateOf(false) }
    var search by rememberSaveable { mutableStateOf("") }
    var filters by rememberCharacterFilters()
    var submitted by rememberSaveable { mutableStateOf(false) }
    val kept = savedSpeakers.filterNot { it.id in removedIds }
    val keptIds = kept.mapTo(linkedSetOf(), ReplyCharacterCard::id)
    val needsLibrary = showLibrary || addedIds.isNotEmpty()
    val library by produceState<Result<List<LibraryCharacter<T>>>?>(null, needsLibrary, revision) {
        value = null
        if (needsLibrary) value = try {
            Result.success(load())
        } catch (failure: Exception) {
            if (failure is CancellationException) throw failure
            Result.failure(failure)
        }
    }
    val candidates = library?.map { cards -> cards.filterNot { it.contentId in keptIds } }
    val byContent = candidates?.getOrNull().orEmpty().associateBy(LibraryCharacter<T>::contentId)
    val newMembers = addedIds.mapNotNull(byContent::get)
    val rows = buildList {
        add(SpeakerListRow(null, labels.originalSpeaker))
        if (preferred != null && savedSpeakers.none { it.id == preferred.id }) {
            add(SpeakerListRow(initialDefault, preferred.card.chatName, labels.standaloneSpeaker))
        }
        for (speaker in kept) {
            val choice = SpeakerListChoice.Stored(speaker.id)
            add(SpeakerListRow(choice, speaker.card.chatName, speaker.card.description.trim().take(160)) {
                removedIds = ArrayList(removedIds + speaker.id)
                if (defaultKey == choice.key) defaultKey = null
                submitted = false
            })
        }
        for (card in newMembers) {
            val choice = SpeakerListChoice.Library(card.contentId)
            add(SpeakerListRow(choice, card.speakerName, card.descriptionPreview) {
                addedIds = ArrayList(addedIds - card.contentId)
                if (defaultKey == choice.key) defaultKey = null
                submitted = false
            })
        }
    }
    val newDefault = rows.firstOrNull { it.choice?.key == defaultKey }?.choice
    val changed = removedIds.isNotEmpty() || newMembers.isNotEmpty() || newDefault != initialDefault
    fun leaveLibrary() {
        showLibrary = false
        search = ""
    }
    BasicAlertDialog(
        onDismissRequest = { if (!busy) { if (showLibrary) leaveLibrary() else close() } },
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.92f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (showLibrary) labels.add else labels.title,
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                )
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                val message = error.takeIf { submitted } ?: labels.list.error.takeIf {
                    !showLibrary && addedIds.isNotEmpty() && library?.isFailure == true
                }
                message?.let {
                    Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error)
                }
                if (showLibrary) {
                    CharacterCardList(
                        result = candidates,
                        labels = labels.list,
                        search = search,
                        onSearch = { search = it },
                        filters = filters,
                        onFilters = { filters = it },
                        enabled = !busy,
                        loadPortrait = loadPortrait,
                        sourceLabel = sourceLabel,
                        choose = { card ->
                            addedIds = ArrayList(if (card.contentId in addedIds) addedIds - card.contentId else addedIds + card.contentId)
                            if (defaultKey == SpeakerListChoice.Library(card.contentId).key && card.contentId !in addedIds) {
                                defaultKey = null
                            }
                            submitted = false
                        },
                        modifier = Modifier.weight(1f, fill = false),
                        selectedContentIds = addedIds.toSet(),
                    )
                } else {
                    Text(labels.defaultSpeaker, style = MaterialTheme.typography.titleSmall)
                    LazyColumn(
                        Modifier.weight(1f, fill = false).fillMaxWidth().heightIn(max = 360.dp).selectableGroup(),
                    ) {
                        items(rows, key = { it.choice?.key ?: "original" }) { row ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                SpeakerDefaultChoice(
                                    row, row.choice == newDefault, !busy, Modifier.weight(1f),
                                    choose = { defaultKey = row.choice?.key; submitted = false },
                                )
                                row.onRemove?.let { remove ->
                                    TextButton(
                                        onClick = remove,
                                        enabled = !busy,
                                        modifier = Modifier.heightIn(min = 48.dp).semantics {
                                            contentDescription = labels.removeSpeaker(row.name)
                                        },
                                    ) { Text(labels.remove) }
                                }
                            }
                        }
                    }
                }
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                    if (showLibrary) {
                        Button(onClick = ::leaveLibrary, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(if (newMembers.isEmpty()) labels.back else labels.added(newMembers.size))
                        }
                    } else {
                        TextButton(onClick = close, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(labels.cancel)
                        }
                        TextButton(onClick = { showLibrary = true }, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(labels.add)
                        }
                        Button(
                            onClick = { submitted = true; save(SpeakerListEdit(keptIds, newMembers, newDefault)) },
                            enabled = !busy && changed && newMembers.size == addedIds.size,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(labels.save) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpeakerDefaultChoice(row: SpeakerListRow, chosen: Boolean, enabled: Boolean, modifier: Modifier, choose: () -> Unit) {
    Row(
        modifier.heightIn(min = 48.dp).selectable(chosen, enabled, role = Role.RadioButton, onClick = choose)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(chosen, onClick = null, enabled = enabled)
        Column {
            Text(row.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (row.details.isNotBlank()) Text(
                row.details,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
