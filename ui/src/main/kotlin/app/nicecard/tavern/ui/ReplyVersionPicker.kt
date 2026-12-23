package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.ReplyVersion
import app.nicecard.tavern.StoryTextExcerpt
import app.nicecard.tavern.readingMessageExcerpt
import app.nicecard.tavern.textDifferenceExcerpts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun ReplyVersionPositionButton(
    position: String,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    visibleLabel: String? = null,
) {
    val mobile = LocalMobileSheet.current != null
    TextButton(
        contentPadding = if (mobile) PaddingValues(horizontal = 2.dp) else ButtonDefaults.TextButtonContentPadding,
        colors = if (mobile) ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
            else ButtonDefaults.textButtonColors(),
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp).semantics {
            contentDescription = label
            stateDescription = position
            liveRegion = LiveRegionMode.Polite
        },
    ) {
        Text(
            visibleLabel ?: position,
            Modifier.weight(1f, fill = false).clearAndSetSemantics {},
            style = if (visibleLabel == null) LocalTextStyle.current else MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center,
        )
        if (mobile) TavernIcon(TavernSymbol.ChevronDown, 16.dp)
    }
}

@Composable
private fun ReplyVersionPager(
    selected: Int,
    count: Int,
    enabled: Boolean,
    previous: String,
    next: String,
    position: String,
    versionsLabel: String,
    openVersions: () -> Unit,
    switchReply: (Int) -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TavernIconButton(TavernSymbol.ChevronPrevious, previous, { switchReply(-1) }, enabled && selected > 0)
        ReplyVersionPositionButton(
            position, versionsLabel, enabled, openVersions,
            modifier = Modifier.weight(1f, fill = false),
            visibleLabel = "$versionsLabel ${position.replace(' ', '\u00a0')}",
        )
        TavernIconButton(TavernSymbol.ChevronNext, next, { switchReply(1) }, enabled && selected < count - 1)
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
    val mobile = LocalMobileSheet.current != null
    val canSwitch = !mobile && count > 1 && selected in 0 until count
    if (!canSwitch && continueReply == null && regenerate == null) return
    Column(Modifier.padding(start = if (mobile) 0.dp else 4.dp)) {
        if (canSwitch) ReplyVersionPager(
            selected, count, enabled,
            previous = labels.previous,
            next = labels.next,
            position = labels.position,
            versionsLabel = labels.versions,
            openVersions = openVersions,
            switchReply = switchReply,
        )
        if (continueReply != null || regenerate != null) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                if (continueReply != null) ReplyActionButton(
                    if (mobile) TavernSymbol.Book else TavernSymbol.Continue, labels.continueReply, enabled, continueReply,
                )
                if (regenerate != null) ReplyActionButton(TavernSymbol.Refresh, labels.regenerate, enabled, regenerate)
            }
        }
    }
}

@Composable
private fun ReplyActionButton(icon: TavernSymbol, label: String, enabled: Boolean, action: () -> Unit) {
    TextButton(
        onClick = action,
        enabled = enabled,
        modifier = Modifier.heightIn(min = 48.dp),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
    ) {
        val mobile = LocalMobileSheet.current != null
        TavernIcon(icon, if (mobile) 17.dp else 22.dp)
        Spacer(Modifier.width(4.dp))
        Text(label, style = if (mobile) MaterialTheme.typography.labelLarge else MaterialTheme.typography.labelMedium)
    }
}

internal data class ReplyVersionsLabels(
    val title: String,
    val current: String,
    val previous: String,
    val next: String,
    val position: (Int, Int) -> String,
    val chooseVersion: String,
    val compare: String,
    val fullReply: String,
    val firstDifference: String,
    val previewed: String,
    val missingText: String,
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
    initialComparison: Boolean = false,
) {
    val original = replies.indexOfFirst { it.content == current }
    if (original < 0) return
    var preview by rememberSaveable(replies, original) {
        mutableIntStateOf(if (initialComparison && replies.size > 1) (if (original == 0) 1 else original - 1) else original)
    }
    var comparing by rememberSaveable(replies, original) { mutableStateOf(initialComparison) }
    var confirming by rememberSaveable(replies, original) { mutableStateOf(false) }
    var choosingVersion by rememberSaveable(replies, original) { mutableStateOf(false) }
    val selected = preview.coerceIn(replies.indices)
    val reply = replies[selected]
    val position = labels.position(selected + 1, replies.size)
    val showComparison = comparing && selected != original
    val replyScroll = rememberScrollState()
    val comparisonScroll = rememberScrollState()
    val scroll = if (showComparison) comparisonScroll else replyScroll
    LaunchedEffect(selected) {
        replyScroll.scrollTo(0)
        comparisonScroll.scrollTo(0)
    }
    fun previewVersion(index: Int) {
        preview = index
        if (index == original) comparing = false
    }
    if (choosingVersion) {
        ChatPickerDialog(
            title = labels.chooseVersion,
            chats = remember(replies.size) { replies.indices.toList() },
            enabled = !busy,
            empty = labels.missingText,
            describe = { index ->
                ChatPickerRow(
                    title = labels.position(index + 1, replies.size) + if (index == original) " · ${labels.current}" else "",
                    detail = readingMessageExcerpt(replies[index].content, hasImage = false),
                    current = index == selected,
                )
            },
            closeLabel = labels.close,
            close = { choosingVersion = false },
            open = { index ->
                previewVersion(index)
                choosingVersion = false
            },
        )
        return
    }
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
        modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth(0.9f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(labels.title) },
        text = {
            val controls: @Composable () -> Unit = {
                ReplyVersionPager(
                    selected, replies.size, !busy, labels.previous, labels.next,
                    position + if (selected == original) " · ${labels.current}" else "",
                    versionsLabel = labels.chooseVersion,
                    openVersions = { choosingVersion = true },
                    switchReply = { direction -> previewVersion((selected + direction).coerceIn(replies.indices)) },
                )
                if (selected != original) TextButton(
                    onClick = { comparing = !showComparison },
                    enabled = !busy,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(if (showComparison) labels.fullReply else labels.compare) }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
            val body: @Composable () -> Unit = {
                if (showComparison) {
                    ReplyDifference(
                        current = replies[original],
                        preview = reply,
                        currentTitle = "${labels.current} · ${labels.position(original + 1, replies.size)}",
                        previewTitle = "${labels.previewed} · $position",
                        title = labels.firstDifference,
                        missing = labels.missingText,
                    )
                } else {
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
            }
            BoxWithConstraints(Modifier.fillMaxWidth().heightIn(max = 400.dp)) {
                // Small landscape windows need to scroll the pager and the reply together.
                val scrollTogether = maxHeight < 248.dp
                Column(Modifier.then(if (scrollTogether) Modifier.verticalScroll(scroll) else Modifier)) {
                    controls()
                    if (scrollTogether) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { body() }
                    } else Column(
                        Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(scroll),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) { body() }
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

@Composable
private fun ReplyDifference(
    current: ReplyVersion,
    preview: ReplyVersion,
    currentTitle: String,
    previewTitle: String,
    title: String,
    missing: String,
) {
    Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall)
    key(current.content, preview.content) {
        val excerpts by produceState<Pair<StoryTextExcerpt, StoryTextExcerpt>?>(null) {
            value = withContext(Dispatchers.Default) { textDifferenceExcerpts(current.content, preview.content) }
        }
        val difference = excerpts
        if (difference == null) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        } else BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth >= 520.dp) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ComparedReply(currentTitle, current, difference.first, missing, Modifier.weight(1f))
                    ComparedReply(previewTitle, preview, difference.second, missing, Modifier.weight(1f))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ComparedReply(currentTitle, current, difference.first, missing)
                    ComparedReply(previewTitle, preview, difference.second, missing)
                }
            }
        }
    }
}

@Composable
private fun ComparedReply(
    title: String,
    reply: ReplyVersion,
    excerpt: StoryTextExcerpt,
    missing: String,
    modifier: Modifier = Modifier,
) {
    Surface(modifier.fillMaxWidth(), MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall)
            reply.speakerName?.let { Text(it, style = MaterialTheme.typography.labelMedium) }
            TextDifferenceExcerpt(excerpt, missing)
        }
    }
}
