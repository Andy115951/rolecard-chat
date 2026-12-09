package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.ReplyVersion

@Composable
private fun ReplyVersionPager(
    selected: Int,
    count: Int,
    enabled: Boolean,
    previous: String,
    next: String,
    position: String,
    versionsLabel: String = "",
    openVersions: (() -> Unit)? = null,
    switchReply: (Int) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(
            onClick = { switchReply(-1) },
            enabled = enabled && selected > 0,
            modifier = Modifier.heightIn(min = 48.dp),
        ) { Text(previous) }
        if (openVersions == null) {
            Text(
                position,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else FilledTonalButton(
            onClick = openVersions,
            enabled = enabled,
            modifier = Modifier.heightIn(min = 48.dp).semantics {
                contentDescription = versionsLabel
                stateDescription = position
                liveRegion = LiveRegionMode.Polite
            },
        ) {
            Text(position, Modifier.clearAndSetSemantics {})
        }
        TextButton(
            onClick = { switchReply(1) },
            enabled = enabled && selected < count - 1,
            modifier = Modifier.heightIn(min = 48.dp),
        ) { Text(next) }
    }
}

internal data class LatestReplyActionsLabels(
    val continueReply: String,
    val regenerate: String,
    val previous: String,
    val next: String,
    val versions: String,
    val position: String,
)

@Composable
internal fun LatestReplyActions(
    selected: Int,
    count: Int,
    labels: LatestReplyActionsLabels,
    enabled: Boolean,
    continueReply: (() -> Unit)?,
    regenerate: (() -> Unit)?,
    switchReply: (Int) -> Unit,
    openVersions: () -> Unit,
) {
    val canSwitch = count > 1 && selected in 0 until count
    if (!canSwitch && continueReply == null && regenerate == null) return
    FlowRow(
        Modifier.padding(start = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (continueReply != null) TextButton(
            onClick = continueReply,
            enabled = enabled,
            modifier = Modifier.heightIn(min = 48.dp),
        ) { Text(labels.continueReply) }
        if (regenerate != null) TextButton(
            onClick = regenerate,
            enabled = enabled,
            modifier = Modifier.heightIn(min = 48.dp),
        ) { Text(labels.regenerate) }
        if (canSwitch) ReplyVersionPager(
            selected, count, enabled,
            previous = labels.previous,
            next = labels.next,
            position = labels.position,
            versionsLabel = labels.versions,
            openVersions = openVersions,
            switchReply = switchReply,
        )
    }
}

internal data class ReplyVersionsLabels(
    val title: String,
    val current: String,
    val previous: String,
    val next: String,
    val position: (Int, Int) -> String,
    val action: String,
    val close: String,
)

internal data class ReplyVersionDeleteLabels(
    val action: String,
    val confirm: String,
    val message: String,
    val cancel: String,
)

@Composable
internal fun ReplyVersionsDialog(
    replies: List<ReplyVersion>,
    current: String,
    labels: ReplyVersionsLabels,
    busy: Boolean,
    error: String?,
    allowCurrent: Boolean,
    close: () -> Unit,
    choose: (String) -> Unit,
    branchAction: MessageTextAction? = null,
    deleteLabels: ReplyVersionDeleteLabels? = null,
    delete: ((String) -> Unit)? = null,
) {
    val original = replies.indexOfFirst { it.content == current }
    if (original < 0) return
    var preview by rememberSaveable(replies, original) { mutableIntStateOf(original) }
    var confirming by rememberSaveable(replies, original) { mutableStateOf(false) }
    val selected = preview.coerceIn(replies.indices)
    val reply = replies[selected]
    val position = labels.position(selected + 1, replies.size)
    if (confirming && selected != original && deleteLabels != null && delete != null) {
        ConfirmRemovalDialog(
            itemName = position,
            heading = deleteLabels.confirm,
            message = deleteLabels.message,
            removeLabel = deleteLabels.action,
            dismissLabel = deleteLabels.cancel,
            onDismiss = { confirming = false },
            onRemove = { confirming = false; delete(reply.content) },
        )
        return
    }
    AlertDialog(
        onDismissRequest = { if (!busy) close() },
        modifier = Modifier.widthIn(max = 540.dp).fillMaxWidth(0.9f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(labels.title) },
        text = {
            val scroll = rememberScrollState()
            LaunchedEffect(selected) { scroll.scrollTo(0) }
            Column(
                Modifier.fillMaxWidth().heightIn(max = 400.dp).verticalScroll(scroll),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ReplyVersionPager(
                    selected, replies.size, !busy, labels.previous, labels.next,
                    position + if (selected == original) " · ${labels.current}" else "",
                ) { direction -> preview = (preview + direction).coerceIn(replies.indices) }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                reply.speakerName?.let { Text(it, style = MaterialTheme.typography.titleSmall) }
                SelectionContainer { Text(reply.content, style = MaterialTheme.typography.bodyMedium) }
                if (selected != original && deleteLabels != null && delete != null) {
                    TextButton(
                        onClick = { confirming = true },
                        enabled = !busy,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(deleteLabels.action) }
                }
            }
        },
        confirmButton = {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                if (branchAction != null) TextButton(
                    onClick = { branchAction.invoke(reply.content) },
                    enabled = !busy,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(branchAction.label) }
                TextButton(
                    onClick = { choose(reply.content) },
                    enabled = !busy && (allowCurrent || selected != original),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(labels.action) }
            }
        },
        dismissButton = {
            TextButton(onClick = close, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(labels.close)
            }
        },
    )
}
