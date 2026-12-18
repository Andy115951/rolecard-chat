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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.CharacterDetails
import app.nicecard.tavern.CharacterFilters
import app.nicecard.tavern.GroupOpeningSelection
import app.nicecard.tavern.GroupOpeningSpeaker
import app.nicecard.tavern.LibraryCharacter
import app.nicecard.tavern.UserRole
import app.nicecard.tavern.cleanConversationTitle
import kotlinx.coroutines.CancellationException

internal data class NewGroupChatLabels(
    val title: String,
    val instructions: String,
    val defaultSpeaker: (String) -> String,
    val speakingOrder: String,
    val speakingOrderHint: String,
    val moveEarlier: (String) -> String,
    val moveLater: (String) -> String,
    val applyOrder: String,
    val create: (Int) -> String,
    val cancel: String,
    val list: CharacterListLabels,
    val openings: GroupOpeningLabels,
)

internal data class GroupCharacterActions(
    val importLabel: String,
    val importPicker: @Composable (onPicked: () -> Unit) -> (() -> Unit),
    val importNotice: String?,
    val importError: String?,
    val creationLabels: CharacterLabels,
    val createdLabel: String,
    val creationError: String?,
    val create: (CharacterDetails, List<String>) -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun <T : Any> NewGroupChatDialog(
    labels: NewGroupChatLabels,
    busy: Boolean,
    error: String?,
    revision: Int,
    load: suspend () -> List<LibraryCharacter<T>>,
    userRole: UserRole,
    loadOpenings: suspend (List<LibraryCharacter<T>>, UserRole) -> List<GroupOpeningSpeaker>,
    loadPortrait: (LibraryCharacter<T>) -> ImageBitmap?,
    sourceLabel: @Composable (T) -> String,
    characterActions: GroupCharacterActions,
    openingSettings: @Composable (List<LibraryCharacter<T>>, GroupOpeningSelection?) -> Unit,
    create: (List<LibraryCharacter<T>>, GroupOpeningSelection?) -> Unit,
    close: () -> Unit,
) {
    var search by rememberSaveable { mutableStateOf("") }
    var filters by rememberCharacterFilters()
    val charactersScroll = rememberLazyListState()
    var selectedIds by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var orderDraft by rememberSaveable { mutableStateOf<ArrayList<String>?>(null) }
    var submitted by rememberSaveable { mutableStateOf(false) }
    var choosingOpening by rememberSaveable { mutableStateOf(false) }
    var opening by rememberGroupOpening()
    var creatingCharacter by rememberSaveable { mutableStateOf(false) }
    var creationRevision by rememberSaveable { mutableStateOf<Int?>(null) }
    var createdCharacter by rememberSaveable { mutableStateOf(false) }
    var importingHere by rememberSaveable { mutableStateOf(false) }
    if (creatingCharacter) {
        LaunchedEffect(revision, creationRevision) {
            if (creationRevision?.let { revision > it } == true) {
                search = ""
                filters = CharacterFilters()
                importingHere = false
                createdCharacter = true
                creatingCharacter = false
            }
        }
        CharacterDialog(
            labels = characterActions.creationLabels,
            saving = busy,
            error = characterActions.creationError.takeIf { creationRevision != null },
            onDismiss = { creatingCharacter = false },
            onSave = { details, greetings ->
                creationRevision = revision
                characterActions.create(details, greetings.orEmpty())
            },
        )
        return
    }
    val focus = LocalFocusManager.current
    val importCards = characterActions.importPicker {
        createdCharacter = false
        importingHere = true
    }
    val cards by produceState<Result<List<LibraryCharacter<T>>>?>(null, revision) {
        value = null
        value = try {
            Result.success(load())
        } catch (failure: Exception) {
            if (failure is CancellationException) throw failure
            Result.failure(failure)
        }
    }
    val loaded = cards?.getOrNull()
    val byContent = loaded.orEmpty().associateBy(LibraryCharacter<T>::contentId)
    val selected = selectedIds.mapNotNull(byContent::get)
    val validIds = selected.map(LibraryCharacter<T>::contentId)
    val opener = selected.firstOrNull { it.contentId == opening?.cardContentId }
    val canChooseOpening = selected.size >= 2 && selected.any { it.hasGroupOpenings }
    orderDraft?.let { draft ->
        val roster = draft.mapNotNull(byContent::get)
        GroupSpeakingOrderDialog(
            labels = labels,
            roster = roster,
            loading = cards == null,
            enabled = !busy && roster.size >= 2,
            move = { from, to ->
                orderDraft = ArrayList(roster.map(LibraryCharacter<T>::contentId)).apply {
                    add(to, removeAt(from))
                }
            },
            apply = {
                selectedIds = ArrayList(roster.map(LibraryCharacter<T>::contentId))
                submitted = false
                orderDraft = null
            },
            close = { orderDraft = null },
        )
        return
    }
    BasicAlertDialog(
        onDismissRequest = { if (!busy) close() },
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.92f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        labels.title,
                        Modifier.weight(1f).semantics { heading() },
                        style = MaterialTheme.typography.titleLarge,
                    )
                    openingSettings(selected, opening.takeIf { opener != null })
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (submitted && error != null) Text(
                    error,
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
                CharacterCardList(
                    result = cards,
                    labels = labels.list,
                    search = search,
                    onSearch = { search = it },
                    filters = filters,
                    onFilters = { filters = it },
                    enabled = !busy,
                    loadPortrait = loadPortrait,
                    sourceLabel = sourceLabel,
                    choose = { character ->
                        val id = character.contentId
                        selectedIds = ArrayList(if (id in validIds) validIds - id else validIds + id)
                        if (id in validIds && id == opening?.cardContentId) opening = null
                        submitted = false
                    },
                    modifier = Modifier.weight(1f, fill = false),
                    selectedContentIds = validIds.toSet(),
                    listState = charactersScroll,
                    header = {
                        Column(Modifier.padding(bottom = 8.dp)) {
                            Text(labels.instructions, style = MaterialTheme.typography.bodyMedium)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(
                                    onClick = { focus.clearFocus(); importCards() },
                                    enabled = !busy,
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) { Text(characterActions.importLabel) }
                                TextButton(
                                    onClick = {
                                        focus.clearFocus()
                                        creationRevision = null
                                        creatingCharacter = true
                                    },
                                    enabled = !busy,
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) { Text(characterActions.creationLabels.title) }
                            }
                            val importError = characterActions.importError.takeIf { importingHere }
                            val notice = if (createdCharacter) characterActions.createdLabel
                                else (importError ?: characterActions.importNotice).takeIf { importingHere }
                            if (notice != null) Text(
                                notice,
                                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                color = if (importError == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    },
                )
                selected.firstOrNull()?.let { first ->
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            labels.defaultSpeaker(cleanConversationTitle(first.speakerName)),
                            Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (selected.size >= 2) TextButton(
                            onClick = { orderDraft = ArrayList(validIds) },
                            enabled = !busy,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(labels.speakingOrder) }
                    }
                }
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                    if (canChooseOpening) TextButton(
                        onClick = {
                            focus.clearFocus()
                            choosingOpening = true
                        },
                        enabled = !busy,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(
                            opener?.let { labels.openings.chosen(cleanConversationTitle(it.speakerName)) } ?: labels.openings.choose,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TextButton(onClick = close, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(labels.cancel)
                    }
                    Button(
                        onClick = {
                            submitted = true
                            create(selected, opening.takeIf { opener != null })
                        },
                        enabled = !busy && selected.size >= 2,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(labels.create(selected.size)) }
                }
            }
        }
    }
    if (choosingOpening && canChooseOpening) key(selected, userRole) {
        GroupOpeningDialog(
            initial = opening.takeIf { opener != null },
            labels = labels.openings,
            load = { loadOpenings(selected, userRole) },
            apply = {
                opening = it
                submitted = false
                choosingOpening = false
            },
            close = { choosingOpening = false },
        )
    }
}

@Composable
private fun <T : Any> GroupSpeakingOrderDialog(
    labels: NewGroupChatLabels,
    roster: List<LibraryCharacter<T>>,
    loading: Boolean,
    enabled: Boolean,
    move: (Int, Int) -> Unit,
    apply: () -> Unit,
    close: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = close,
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.92f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(labels.speakingOrder) },
        text = {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                else if (roster.size < 2) item { Text(labels.list.error) }
                else item { Text(labels.speakingOrderHint, Modifier.padding(bottom = 8.dp)) }
                itemsIndexed(roster, key = { _, character -> character.contentId }) { index, character ->
                    val speaker = cleanConversationTitle(character.speakerName)
                    val actionName = if (character.name == character.speakerName) speaker else "${character.name} ($speaker)"
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${index + 1}. $speaker", maxLines = 2, overflow = TextOverflow.Ellipsis)
                            if (character.name != character.speakerName) Text(
                                character.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        MoveSpeakerButton("↑", labels.moveEarlier(actionName), enabled && index > 0) { move(index, index - 1) }
                        MoveSpeakerButton("↓", labels.moveLater(actionName), enabled && index < roster.lastIndex) { move(index, index + 1) }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = apply, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.applyOrder) }
        },
        dismissButton = {
            TextButton(onClick = close, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.cancel) }
        },
    )
}
