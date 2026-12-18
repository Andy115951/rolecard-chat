package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.ChatImportBatch

internal data class ChatImportBatchLabels(
    val title: String,
    val hint: String,
    val card: (String) -> String,
    val matchedCard: (String) -> String,
    val matchedGroup: (Int, Int) -> String,
    val useMatches: String,
    val unnamedFile: String,
    val confirm: (Int) -> String,
    val importing: String,
    val cancel: String,
)

@Composable
internal fun ChatImportBatchDialog(
    batch: ChatImportBatch<*>,
    labels: ChatImportBatchLabels,
    busy: Boolean,
    error: String?,
    dismiss: () -> Unit,
    confirm: (Set<Int>, Boolean) -> Unit,
) {
    var unchecked by rememberSaveable(batch) { mutableStateOf(IntArray(0)) }
    var useMatchedCards by rememberSaveable(batch) { mutableStateOf(true) }
    val excluded = remember(unchecked) { unchecked.toSet() }
    val count = batch.files.size - excluded.size
    AlertDialog(
        onDismissRequest = { if (!busy) dismiss() },
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.92f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(labels.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (busy) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(labels.importing, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                } else {
                    Text(labels.hint)
                }
                batch.cardName?.let { Text(labels.card(it), style = MaterialTheme.typography.bodySmall) }
                if (batch.hasMatchedCards) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
                            value = useMatchedCards,
                            enabled = !busy,
                            role = Role.Switch,
                            onValueChange = { useMatchedCards = it },
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(labels.useMatches, Modifier.weight(1f))
                        Switch(useMatchedCards, onCheckedChange = null, enabled = !busy)
                    }
                }
                error?.let {
                    Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error)
                }
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                    itemsIndexed(batch.files) { index, file ->
                        val checked = index !in excluded
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
                                value = checked,
                                enabled = !busy,
                                role = Role.Checkbox,
                                onValueChange = { selected ->
                                    unchecked = if (selected) unchecked.filterNot { it == index }.toIntArray()
                                    else unchecked + index
                                },
                            ),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked, onCheckedChange = null, enabled = !busy)
                            Column {
                                Text(file.filename?.takeIf(String::isNotBlank) ?: labels.unnamedFile)
                                if (useMatchedCards) {
                                    file.matchedCard?.let {
                                        Text(
                                            labels.matchedCard(it.name),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    file.matchedGroup?.let { group ->
                                        Text(
                                            labels.matchedGroup(group.cards.size, group.speakerCount),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        if (group.cards.isNotEmpty()) Text(
                                            group.cards.take(3).joinToString { it.name } +
                                                if (group.cards.size > 3) "…" else "",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { confirm(batch.files.indices.filterNot { it in excluded }.toSet(), useMatchedCards) },
                enabled = !busy && count > 0,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(labels.confirm(count)) }
        },
        dismissButton = {
            TextButton(onClick = dismiss, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.cancel) }
        },
    )
}
