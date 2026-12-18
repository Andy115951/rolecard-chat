package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.CharacterCard
import app.nicecard.tavern.CharacterNote

internal data class CharacterCardInfoLabels(
    val action: String,
    val creator: (String) -> String,
    val version: (String) -> String,
    val notes: String,
    val description: String,
    val tags: String,
    val personality: String,
    val scenario: String,
    val examples: String,
    val systemPrompt: String,
    val postHistory: String,
    val characterNote: String,
    val notePlacement: (CharacterNote) -> String,
    val empty: String,
    val unavailable: String,
    val startChat: String,
    val close: String,
)

@Composable
internal fun ImportedCardActions(
    detailsLabel: String,
    saveLabel: String,
    savedLabel: String,
    saved: Boolean,
    enabled: Boolean,
    details: () -> Unit,
    save: () -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = details, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(detailsLabel)
        }
        Box(
            modifier = Modifier.heightIn(min = 48.dp).semantics { liveRegion = LiveRegionMode.Polite },
            contentAlignment = Alignment.CenterStart,
        ) {
            if (saved) Text(savedLabel, color = MaterialTheme.colorScheme.onSurface)
            else TextButton(onClick = save, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(saveLabel)
            }
        }
    }
}

@Composable
internal fun CharacterCardInfoDialog(
    title: String,
    card: CharacterCard?,
    language: String,
    labels: CharacterCardInfoLabels,
    loading: Boolean = false,
    avatar: (@Composable () -> Unit)? = null,
    startChat: (() -> Unit)? = null,
    close: () -> Unit,
) {
    val closeButton: @Composable () -> Unit = {
        TextButton(onClick = close, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.close) }
    }
    AlertDialog(
        onDismissRequest = close,
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.9f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                avatar?.invoke()
                Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        },
        text = {
            when {
                loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
                card == null -> Text(labels.unavailable, color = MaterialTheme.colorScheme.error)
                else -> {
                    val notes = card.creatorNotesFor(language)
                    val settings = listOf(
                        labels.description to card.description,
                        labels.tags to card.tags.joinToString(" · "),
                        labels.personality to card.personality,
                        labels.scenario to card.scenario,
                        labels.examples to card.examples,
                        labels.systemPrompt to card.systemPrompt,
                        labels.postHistory to card.postHistory,
                    ).filter { (_, value) -> value.isNotBlank() }
                    SelectionContainer {
                        Column(
                            modifier = Modifier.verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            if (card.creator.isNotBlank() || card.characterVersion.isNotBlank()) {
                                Column {
                                    if (card.creator.isNotBlank()) {
                                        Text(labels.creator(card.creator), style = MaterialTheme.typography.bodySmall)
                                    }
                                    if (card.characterVersion.isNotBlank()) {
                                        Text(labels.version(card.characterVersion), style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                            if (notes.isNotBlank()) Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(labels.notes, style = MaterialTheme.typography.titleSmall)
                                FormattedReply(notes)
                            }
                            for ((heading, value) in settings) Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(heading, style = MaterialTheme.typography.titleSmall)
                                Text(value)
                            }
                            card.note?.let { note ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(labels.characterNote, style = MaterialTheme.typography.titleSmall)
                                    Text(labels.notePlacement(note), style = MaterialTheme.typography.bodySmall)
                                    Text(note.content)
                                }
                            }
                            if (notes.isBlank() && settings.isEmpty() && card.note == null &&
                                card.creator.isBlank() && card.characterVersion.isBlank()
                            ) Text(labels.empty)
                        }
                    }
                }
            }
        },
        dismissButton = closeButton.takeIf { startChat != null },
        confirmButton = {
            if (startChat == null) closeButton()
            else TextButton(onClick = startChat, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.startChat) }
        },
    )
}
