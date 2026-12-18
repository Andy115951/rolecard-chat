package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.ChatImportPreview
import app.nicecard.tavern.cleanConversationTitle

internal data class ChatImportPreviewLabels(
    val title: String,
    val unnamed: String,
    val messages: (Int) -> String,
    val recent: (Int, Int) -> String,
    val card: (String) -> String,
    val matchedCard: (String) -> String,
    val chooseCard: String,
    val changeCard: String,
    val clearCard: String,
    val reviewSpeakers: String,
    val assignedSpeakers: (Int, Int) -> String,
    val speakerSettingsLimited: String,
    val worldBook: (String) -> String,
    val missingWorldBook: (String) -> String,
    val chooseWorldBook: String,
    val changeWorldBook: String,
    val clearWorldBook: String,
    val worldBookLimited: String,
    val hasDraft: String,
    val empty: String,
    val player: String,
    val assistant: String,
    val picture: String,
    val confirm: String,
    val cancel: String,
)

@Composable
internal fun ChatImportPreviewDialog(
    preview: ChatImportPreview,
    labels: ChatImportPreviewLabels,
    saving: Boolean,
    error: String?,
    close: () -> Unit,
    confirm: () -> Unit,
    chooseCard: () -> Unit,
    clearCard: () -> Unit,
    chooseWorldBook: () -> Unit,
    clearWorldBook: () -> Unit,
    reviewSpeakers: () -> Unit,
) {
    val title = preview.title.orEmpty().ifBlank { labels.unnamed }
    val filename = preview.filename?.let(::cleanConversationTitle)?.takeIf { it.isNotBlank() && it != title }
    val count = preview.backup.turns.size
    AlertDialog(
        onDismissRequest = { if (!saving) close() },
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.92f).dialogEntrance(),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(labels.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (saving) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (error != null) Text(
                    error, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = MaterialTheme.colorScheme.error,
                )
                LazyColumn(
                    Modifier.fillMaxWidth().heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                title, Modifier.semantics { heading() },
                                style = MaterialTheme.typography.titleMedium, maxLines = 3, overflow = TextOverflow.Ellipsis,
                            )
                            if (filename != null) Text(
                                filename, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2, overflow = TextOverflow.Ellipsis,
                            )
                            Text(labels.messages(count))
                            preview.card?.let { card ->
                                Text(if (preview.matchedSavedCard) labels.matchedCard(card.name) else labels.card(card.name))
                            }
                            if (preview.groupSpeakers.isNotEmpty()) {
                                val assigned = preview.groupAssignments.values.count(String::isNotEmpty)
                                Text(labels.assignedSpeakers(assigned, preview.groupSpeakers.size))
                                if (preview.groupSpeakerSettingsLimited) {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = MaterialTheme.shapes.small,
                                        color = MaterialTheme.colorScheme.tertiaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                    ) {
                                        Text(
                                            labels.speakerSettingsLimited,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    }
                                }
                                TextButton(
                                    onClick = reviewSpeakers, enabled = !saving, modifier = Modifier.heightIn(min = 48.dp),
                                ) { Text(labels.reviewSpeakers) }
                            }
                            if (preview.canChooseCard) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(
                                        onClick = chooseCard, enabled = !saving, modifier = Modifier.heightIn(min = 48.dp),
                                    ) { Text(if (preview.card == null) labels.chooseCard else labels.changeCard) }
                                    if (preview.card != null) TextButton(
                                        onClick = clearCard, enabled = !saving, modifier = Modifier.heightIn(min = 48.dp),
                                    ) { Text(labels.clearCard) }
                                }
                            }
                            preview.worldBooks.forEach { Text(labels.worldBook(it)) }
                            preview.unresolvedWorldBookName?.let { name ->
                                val attached = preview.backup.worldInfo
                                if (attached == null) Text(labels.missingWorldBook(name))
                                if (attached?.limited == true) Text(
                                    labels.worldBookLimited,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(
                                        onClick = chooseWorldBook, enabled = !saving, modifier = Modifier.heightIn(min = 48.dp),
                                    ) { Text(if (attached == null) labels.chooseWorldBook else labels.changeWorldBook) }
                                    if (attached != null) TextButton(
                                        onClick = clearWorldBook, enabled = !saving, modifier = Modifier.heightIn(min = 48.dp),
                                    ) { Text(labels.clearWorldBook) }
                                }
                            }
                            if (preview.backup.draft != null) Text(labels.hasDraft)
                        }
                    }
                    item {
                        HorizontalDivider()
                        Text(
                            if (count == 0) labels.empty else labels.recent(preview.recentMessages.size, count),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    items(preview.recentMessages) { message ->
                        BackupMessagePreviewRow(message, labels.player, labels.assistant, labels.picture)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = confirm, enabled = !saving, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.confirm) }
        },
        dismissButton = {
            TextButton(onClick = close, enabled = !saving, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.cancel) }
        },
    )
}
