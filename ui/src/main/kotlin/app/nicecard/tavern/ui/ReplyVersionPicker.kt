package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

@Composable
internal fun ReplyVersionPager(
    selected: Int,
    count: Int,
    enabled: Boolean,
    previous: String,
    next: String,
    position: String,
    switchReply: (Int) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(
            onClick = { switchReply(-1) },
            enabled = enabled && selected > 0,
            modifier = Modifier.heightIn(min = 48.dp),
        ) { Text(previous) }
        Text(
            position,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(
            onClick = { switchReply(1) },
            enabled = enabled && selected < count - 1,
            modifier = Modifier.heightIn(min = 48.dp),
        ) { Text(next) }
    }
}

internal data class BranchReplyLabels(
    val title: String,
    val current: String,
    val previous: String,
    val next: String,
    val position: (Int, Int) -> String,
    val create: String,
    val cancel: String,
)

@Composable
internal fun BranchReplyDialog(
    replies: List<String>,
    current: String,
    labels: BranchReplyLabels,
    creating: Boolean,
    error: String?,
    close: () -> Unit,
    create: (String) -> Unit,
) {
    val original = replies.indexOf(current)
    var preview by rememberSaveable(replies, original) { mutableIntStateOf(original) }
    val selected = preview.coerceIn(replies.indices)
    AlertDialog(
        onDismissRequest = { if (!creating) close() },
        modifier = Modifier.widthIn(max = 540.dp).fillMaxWidth(0.9f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(labels.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ReplyVersionPager(
                    selected, replies.size, !creating, labels.previous, labels.next,
                    labels.position(selected + 1, replies.size) +
                        if (selected == original) " · ${labels.current}" else "",
                ) { direction -> preview = (preview + direction).coerceIn(replies.indices) }
                key(selected) {
                    Text(
                        replies[selected],
                        Modifier.fillMaxWidth().heightIn(max = 240.dp).verticalScroll(rememberScrollState()),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (creating) LinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { create(replies[selected]) },
                enabled = !creating,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(labels.create) }
        },
        dismissButton = {
            TextButton(onClick = close, enabled = !creating, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(labels.cancel)
            }
        },
    )
}
