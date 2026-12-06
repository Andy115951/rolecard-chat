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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.ReplyRoundSpeaker

internal data class ReplyRoundLabels(
    val title: String,
    val instructions: String,
    val draftWillSend: String?,
    val originalCharacter: String,
    val confirm: (Int) -> String,
    val cancel: String,
    val clear: String,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReplyRoundDialog(
    speakers: List<ReplyRoundSpeaker>,
    initialOrder: List<String>,
    labels: ReplyRoundLabels,
    onDismiss: () -> Unit,
    onConfirm: (List<String>) -> Unit,
) {
    val available = remember(speakers) { speakers.mapTo(hashSetOf(), ReplyRoundSpeaker::key) }
    var selectedKeys by rememberSaveable {
        val remembered = initialOrder.filter { it in available }.takeIf { it.size >= 2 }.orEmpty()
        mutableStateOf(ArrayList(remembered))
    }
    val selected = selectedKeys.filter { it in available }
    BasicAlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.92f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(labels.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                LazyColumn(Modifier.weight(1f, fill = false).fillMaxWidth().heightIn(max = 360.dp)) {
                    item {
                        Text(labels.instructions, style = MaterialTheme.typography.bodyMedium)
                        labels.draftWillSend?.let {
                            Text(it, Modifier.padding(top = 4.dp, bottom = 4.dp), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    items(speakers, key = ReplyRoundSpeaker::key) { speaker ->
                        val order = selected.indexOf(speaker.key) + 1
                        val checked = order > 0
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .toggleable(checked, role = Role.Checkbox, onValueChange = { value ->
                                    selectedKeys = ArrayList(if (value) selected + speaker.key else selected - speaker.key)
                                })
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Checkbox(checked, onCheckedChange = null)
                            Column {
                                Text(
                                    if (checked) "$order. ${speaker.name}" else speaker.name,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val detail = listOfNotNull(
                                    labels.originalCharacter.takeIf { speaker.snapshot == null },
                                    speaker.card.name.takeIf { it != speaker.card.chatName },
                                    speaker.card.description.trim().lineSequence().firstOrNull()?.take(160)?.takeIf(String::isNotBlank),
                                ).joinToString(" · ")
                                if (detail.isNotEmpty()) Text(
                                    detail,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                    if (selected.isNotEmpty()) TextButton(
                        onClick = { selectedKeys = arrayListOf() },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(labels.clear) }
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(labels.cancel)
                    }
                    Button(
                        onClick = { onConfirm(selected) },
                        enabled = selected.size >= 2,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(labels.confirm(selected.size)) }
                }
            }
        }
    }
}
