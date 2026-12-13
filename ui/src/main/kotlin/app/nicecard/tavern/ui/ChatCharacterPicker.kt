package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.LibraryCharacter
import app.nicecard.tavern.RecentReplySpeaker
import app.nicecard.tavern.ReplyCharacterCard
import app.nicecard.tavern.speakerNameKey

internal data class SavedReplyCharacterControls(
    val speakers: List<ReplyCharacterCard>,
    val heading: String,
    val removeDescription: (String) -> String,
    val confirmRemoval: String,
    val removeMessage: String,
    val removeLabel: String,
    val remove: (String) -> Unit,
)

@Composable
internal fun <T : Any> ChatCharacterPicker(
    title: String,
    hint: String,
    importLabel: String,
    closeLabel: String,
    listLabels: CharacterListLabels,
    enabled: Boolean,
    error: String?,
    revision: Int,
    load: suspend () -> List<LibraryCharacter<T>>,
    loadPortrait: (LibraryCharacter<T>) -> ImageBitmap?,
    sourceLabel: @Composable (T) -> String,
    choose: (LibraryCharacter<T>) -> Unit,
    importCard: () -> Unit,
    close: () -> Unit,
    recentSpeakers: List<RecentReplySpeaker>,
    recentHeading: String,
    libraryHeading: String,
    chooseSavedSpeaker: (String) -> Unit,
    savedSpeakers: SavedReplyCharacterControls? = null,
    restoreSpeakers: HistoricalSpeakerControls<T>? = null,
) {
    var search by rememberSaveable { mutableStateOf("") }
    var filters by rememberCharacterFilters()
    var removingSpeakerId by rememberSaveable { mutableStateOf<String?>(null) }
    var recovering by rememberSaveable { mutableStateOf(false) }
    val saved = remember(savedSpeakers?.speakers) { savedSpeakers?.speakers.orEmpty().sortedBy { it.card.chatName.lowercase() } }
    val sharedNames = remember(saved) {
        saved.groupBy { speakerNameKey(it.card.name) to speakerNameKey(it.card.chatName) }
            .values.filter { it.size > 1 }.flatten().mapTo(mutableSetOf(), ReplyCharacterCard::id)
    }
    val savedIds = remember(saved) { saved.mapTo(mutableSetOf()) { it.id } }
    val recent = remember(recentSpeakers, savedIds) { recentSpeakers.filterNot { it.id in savedIds } }
    val cards by rememberSpeakerLibrary(revision, load)
    val libraryCards = remember(cards, savedIds) {
        cards?.map { entries -> entries.filterNot { it.contentId in savedIds } }
    }
    if (recovering && restoreSpeakers != null) {
        HistoricalSpeakersDialog(restoreSpeakers, cards, listLabels, enabled, error) { recovering = false }
        return
    }
    val removing = saved.firstOrNull { it.id == removingSpeakerId }
    if (removing != null && savedSpeakers != null) {
        ConfirmRemovalDialog(
            itemName = removing.card.chatName,
            heading = savedSpeakers.confirmRemoval,
            message = savedSpeakers.removeMessage,
            removeLabel = savedSpeakers.removeLabel,
            dismissLabel = closeLabel,
            onDismiss = { removingSpeakerId = null },
            onRemove = { removingSpeakerId = null; savedSpeakers.remove(removing.id) },
        )
        return
    }
    val hasSpeakers = saved.isNotEmpty() || recent.isNotEmpty()
    AlertDialog(
        onDismissRequest = { if (enabled) close() },
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.9f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!hasSpeakers) Text(hint)
                if (restoreSpeakers?.names?.isNotEmpty() == true) TextButton(
                    onClick = { recovering = true }, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(restoreSpeakers.title) }
                if (!enabled) LinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let {
                    Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error)
                }
                CharacterCardList(
                    result = libraryCards,
                    labels = listLabels,
                    search = search,
                    onSearch = { search = it },
                    filters = filters,
                    onFilters = { filters = it },
                    enabled = enabled,
                    loadPortrait = loadPortrait,
                    sourceLabel = sourceLabel,
                    choose = choose,
                    libraryHeading = libraryHeading.takeIf { hasSpeakers },
                    additionalItems = if (!hasSpeakers) null else { query ->
                        val matchingSaved = saved.filter {
                            it.card.name.contains(query, ignoreCase = true) ||
                                it.card.chatName.contains(query, ignoreCase = true) ||
                                it.card.tags.any { tag -> tag.contains(query, ignoreCase = true) }
                        }
                        if (savedSpeakers != null && matchingSaved.isNotEmpty()) {
                            item { CharacterListHeading(savedSpeakers.heading) }
                            items(matchingSaved, key = { "saved-speaker:${it.id}" }) { speaker ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(speaker.card.chatName, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                val detail = when {
                                                    speaker.id in sharedNames -> speaker.card.description.ifBlank { speaker.card.scenario }
                                                    speaker.card.name != speaker.card.chatName -> speaker.card.name
                                                    else -> ""
                                                }
                                                if (detail.isNotBlank()) {
                                                    Text(
                                                        detail,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                        },
                                        enabled = enabled,
                                        onClick = { chooseSavedSpeaker(speaker.id) },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    )
                                    TextButton(
                                        onClick = { removingSpeakerId = speaker.id },
                                        enabled = enabled,
                                        modifier = Modifier.heightIn(min = 48.dp).semantics {
                                            contentDescription = savedSpeakers.removeDescription(speaker.card.chatName)
                                        },
                                    ) {
                                        Text(savedSpeakers.removeLabel)
                                    }
                                }
                            }
                        }
                        val matching = recent.filter { it.name.contains(query, ignoreCase = true) }
                        if (matching.isNotEmpty()) item { CharacterListHeading(recentHeading) }
                        items(matching, key = { "speaker:${it.id}" }) { speaker ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(speaker.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        if (speaker.sample.isNotBlank()) Text(
                                            speaker.sample,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                },
                                enabled = enabled,
                                onClick = { chooseSavedSpeaker(speaker.id) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                        matchingSaved.isNotEmpty() || matching.isNotEmpty()
                    },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = importCard, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(importLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = close, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(closeLabel)
            }
        },
    )
}

@Composable
internal fun ReplyCharacterBar(
    selectedLabel: String,
    optionsLabel: String,
    keepLabel: String?,
    keep: () -> Unit,
    saveSpeakerLabel: String?,
    saveSpeaker: () -> Unit,
    chooseLabel: String,
    choose: () -> Unit,
    manageLabel: String,
    manage: () -> Unit,
    clearLabel: String,
    clear: () -> Unit,
    replyLabel: String,
    reply: (() -> Unit)?,
    replyInOptions: Boolean,
    modifier: Modifier = Modifier,
) {
    var optionsOpen by remember { mutableStateOf(false) }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        TextButton(
            onClick = choose,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics {
                liveRegion = LiveRegionMode.Polite
                onClick(label = chooseLabel, action = null)
            },
            contentPadding = PaddingValues(horizontal = 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    selectedLabel,
                    modifier = Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text("⌄", Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.titleMedium)
            }
        }
        if (reply != null && !replyInOptions) TextButton(onClick = reply, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(replyLabel)
        }
        Box {
            TextButton(onClick = { optionsOpen = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(optionsLabel)
            }
            DropdownMenu(expanded = optionsOpen, onDismissRequest = { optionsOpen = false }) {
                if (reply != null && replyInOptions) DropdownMenuItem(
                    text = { Text(replyLabel) },
                    onClick = { optionsOpen = false; reply() },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
                if (keepLabel != null) DropdownMenuItem(
                    text = { Text(keepLabel) },
                    onClick = { optionsOpen = false; keep() },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
                if (saveSpeakerLabel != null) DropdownMenuItem(
                    text = { Text(saveSpeakerLabel) },
                    onClick = { optionsOpen = false; saveSpeaker() },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
                DropdownMenuItem(
                    text = { Text(chooseLabel) },
                    onClick = { optionsOpen = false; choose() },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
                DropdownMenuItem(
                    text = { Text(manageLabel) },
                    onClick = { optionsOpen = false; manage() },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
                DropdownMenuItem(
                    text = { Text(clearLabel) },
                    onClick = { optionsOpen = false; clear() },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
    }
}
