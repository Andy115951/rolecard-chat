package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.LibraryCharacter
import app.nicecard.tavern.RecentReplySpeaker
import kotlinx.coroutines.CancellationException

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
) {
    var search by rememberSaveable { mutableStateOf("") }
    val cards by produceState<Result<List<LibraryCharacter<T>>>?>(null, revision) {
        value = null
        value = try {
            Result.success(load())
        } catch (failure: Exception) {
            if (failure is CancellationException) throw failure
            Result.failure(failure)
        }
    }
    AlertDialog(
        onDismissRequest = { if (enabled) close() },
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.9f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (recentSpeakers.isEmpty()) Text(hint)
                if (!enabled) LinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let {
                    Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error)
                }
                CharacterCardList(
                    result = cards,
                    labels = listLabels,
                    search = search,
                    onSearch = { search = it },
                    enabled = enabled,
                    loadPortrait = loadPortrait,
                    sourceLabel = sourceLabel,
                    choose = choose,
                    libraryHeading = libraryHeading.takeIf { recentSpeakers.isNotEmpty() },
                    additionalItems = if (recentSpeakers.isEmpty()) null else { query ->
                        val matching = recentSpeakers.filter { it.name.contains(query, ignoreCase = true) }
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
                        matching.isNotEmpty()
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
    chooseLabel: String,
    choose: () -> Unit,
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
        Text(
            selectedLabel,
            modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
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
                DropdownMenuItem(
                    text = { Text(chooseLabel) },
                    onClick = { optionsOpen = false; choose() },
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
