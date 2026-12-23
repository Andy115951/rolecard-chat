package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import app.nicecard.tavern.ChatReadingPosition
import app.nicecard.tavern.readingMessageAfterDeletion
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map

@Composable
internal fun BackgroundReplyButton(label: String, enabled: Boolean, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(onClick = onOpen, enabled = enabled, modifier = modifier.heightIn(min = 48.dp)) {
        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun PendingReply(label: String) {
    Text(
        label,
        Modifier.padding(8.dp).semantics { liveRegion = LiveRegionMode.Polite },
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
internal fun StreamingReply(
    replyText: State<String>,
    speaker: String,
    pendingLabel: String,
    labels: MessageLabels,
    showAvatar: Boolean = false,
    portrait: ImageBitmap? = null,
) {
    val text = replyText.value
    if (text.isBlank()) PendingReply(pendingLabel)
    else MessageBubble(
        speaker, text, own = false, labels = labels, streaming = true, showAvatar = showAvatar, portrait = portrait,
    )
}

internal fun LazyListState.captureReadingPosition(messageCount: Int): ChatReadingPosition? {
    if (!canScrollBackward || messageCount == 0) return null
    val key = (firstVisibleItem()?.key as? Number)?.toLong() ?: return null
    return ChatReadingPosition(key, firstVisibleItemScrollOffset, messageCount)
}

private fun LazyListState.firstVisibleItem() =
    layoutInfo.visibleItemsInfo.firstOrNull { it.index == firstVisibleItemIndex }

internal fun LazyListState.keepReadingAfterDeletingMessages(messageCount: Int, deleted: Set<Int>) {
    // Deletion is available on saved history, with the bottom spacer at row zero.
    val index = messageCount - firstVisibleItemIndex
    val anchor = readingMessageAfterDeletion(index, messageCount, deleted::contains)
    if (anchor == null) {
        requestScrollToItem(0)
        return
    }
    val newIndex = anchor - deleted.count { it < anchor }
    val offset = if (anchor == index) firstVisibleItemScrollOffset else 0
    requestScrollToItem(messageCount - deleted.size - newIndex, offset)
}

internal data class ReadingLocationActions(val returnTo: ReadingPositionAction?, val keepHere: ReadingPositionAction)

@Composable
internal fun ChatHistory(
    state: LazyListState,
    newestUserMessageIndex: Int,
    messageCount: Int,
    recordReadingPosition: Boolean,
    saveReadingPosition: (ChatReadingPosition?) -> Unit,
    jumpLabel: String?,
    verticalArrangement: Arrangement.Vertical,
    modifier: Modifier = Modifier,
    showJumpToLatest: Boolean = true,
    pauseReadingPosition: Boolean = false,
    readingLocationActions: ReadingLocationActions? = null,
    onNewUserMessage: () -> Unit = {},
    latestReplyKey: Number? = null,
    beforeJumpToLatest: () -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    val markdown = remember(state) { ChatMarkdownCache() }
    val markdownReading = remember(state) { ChatMarkdownReading(state) }
    val thumbnails = remember(state) { ChatThumbnailCache() }
    val currentMessageCount by rememberUpdatedState(messageCount)
    val currentReplyKey by rememberUpdatedState(latestReplyKey)
    val savePosition by rememberUpdatedState(saveReadingPosition)
    LaunchedEffect(state, recordReadingPosition, pauseReadingPosition) {
        if (!recordReadingPosition || pauseReadingPosition) return@LaunchedEffect
        snapshotFlow {
            if (state.isScrollInProgress) return@snapshotFlow null
            val first = state.firstVisibleItem() ?: return@snapshotFlow null
            val atLatest = !state.canScrollBackward
            val messageKey = (first.key as? Number)?.toLong()
            if (!atLatest && messageKey == null) return@snapshotFlow null
            Triple(messageKey.takeUnless { atLatest }, state.firstVisibleItemScrollOffset, currentMessageCount)
        }.filterNotNull().map { (key, offset, count) ->
            // Clear the saved position only at the newest edge. Temporary rows have no saved position.
            key?.takeIf { count > 0 }?.let { ChatReadingPosition(it, offset, count) }
        }.distinctUntilChanged().collect { savePosition(it) }
    }
    LaunchedEffect(state) {
        var previous: MessageReadingFrame? = null
        var finishedStream: MessageReadingFrame? = null
        var restoredFrame: MessageReadingFrame? = null
        snapshotFlow {
            if (state.isScrollInProgress || !state.canScrollBackward) return@snapshotFlow null
            val layout = state.layoutInfo
            val row = state.firstVisibleItem() ?: return@snapshotFlow null
            if (row.key != StreamingReplyKey && row.key !is Number) return@snapshotFlow null
            MessageReadingFrame(
                row.key, row.index, row.size, state.firstVisibleItemScrollOffset, layout.viewportSize.width,
                layout.totalItemsCount, currentReplyKey, markdownReading.adjustment,
            )
        }.collect { frame ->
            val before = finishedStream ?: previous
            previous = frame
            if (frame == null) {
                if (state.isScrollInProgress || !state.canScrollBackward) finishedStream = null
                return@collect
            }
            finishedStream = null
            frame.markdownAdjustment?.let { adjustment ->
                markdownReading.finish(adjustment.anchor)
                if (frame.key == adjustment.anchor.key && !state.isScrollInProgress) {
                    val offset = (frame.offset + adjustment.delta).coerceAtLeast(0)
                    if (offset != frame.offset) {
                        previous = frame.copy(offset = offset)
                        state.requestScrollToItem(frame.index, offset)
                    }
                    return@collect
                }
            }
            // The Markdown layout tracks the visible line through this reflow. Don't apply the row-height correction as well.
            if (markdownReading.isFormatting(frame.key)) return@collect
            if (markdownReading.restoringSavedPosition) {
                val restored = restoredFrame
                if (restored == null) restoredFrame = frame
                else if (frame.key != restored.key || frame.offset != restored.offset) markdownReading.restoringSavedPosition = false
            }
            if (before == null || state.isScrollInProgress || before.width != frame.width) return@collect
            // A saved offset is relative to the formatted row's bottom. Let the initial layout settle at that offset.
            if (markdownReading.restoringSavedPosition && frame.key != StreamingReplyKey) return@collect
            val nextStreamStarted = frame.savedKey != null && frame.itemCount == before.itemCount + 1
            if (before.key == StreamingReplyKey && frame.key == StreamingReplyKey && nextStreamStarted) {
                // In a group round, the next speaker takes the stream row as the previous one is saved just above it.
                finishedStream = before
                state.requestScrollToItem(frame.index + 1, before.offset)
                return@collect
            }
            val streamWasSaved = before.key == StreamingReplyKey && frame.key == frame.savedKey
            val sameMessage = before.key == frame.key || streamWasSaved
            val savingGroupReply = streamWasSaved && nextStreamStarted
            if (!sameMessage || before.offset != frame.offset && !savingGroupReply) return@collect
            // Reverse layout measures from the bottom. Keep the same point relative to the top of the message.
            val adjusted = (before.offset + frame.height - before.height).coerceAtLeast(0)
            if (adjusted != frame.offset) {
                previous = frame.copy(offset = adjusted)
                state.requestScrollToItem(frame.index, adjusted)
            }
        }
    }
    var previousUserMessageIndex by remember(state) { mutableIntStateOf(newestUserMessageIndex) }
    LaunchedEffect(state, newestUserMessageIndex) {
        val sentNewMessage = newestUserMessageIndex > previousUserMessageIndex
        previousUserMessageIndex = newestUserMessageIndex
        // A committed user message advances the chat. Streaming alone keeps the current reading position.
        if (sentNewMessage) {
            onNewUserMessage()
            state.requestScrollToItem(0)
        }
    }
    val mobile = LocalMobileSheet.current != null
    // The mobile shortcut consumes its own row. A tiny saved offset or resize must
    // not keep that row visible when the last reply would already fit without it.
    val jumpThreshold = with(LocalDensity.current) { 48.dp.roundToPx() }
    val awayFromLatest by remember(state, mobile, jumpThreshold) {
        derivedStateOf {
            state.canScrollBackward && (!mobile || state.firstVisibleItemIndex > 1 ||
                (state.firstVisibleItemIndex == 1 && state.firstVisibleItemScrollOffset >= jumpThreshold))
        }
    }
    val jump = jumpLabel?.takeIf { readingLocationActions == null && showJumpToLatest && awayFromLatest }
    val jumpToLatest: () -> Unit = {
        beforeJumpToLatest()
        state.requestScrollToItem(0)
    }
    Column(modifier) {
        if (readingLocationActions != null) {
            ReadingLocationBar(readingLocationActions, Modifier.fillMaxWidth().padding(bottom = 4.dp))
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            CompositionLocalProvider(
                LocalChatMarkdownCache provides markdown,
                LocalChatMarkdownReading provides markdownReading,
                LocalChatThumbnailCache provides thumbnails,
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().onGloballyPositioned { markdownReading.viewport = it },
                    state = state,
                    reverseLayout = true,
                    verticalArrangement = verticalArrangement,
                ) {
                    // Keep the newest edge anchored as the streaming row is replaced by a saved reply.
                    item(key = "latest-edge") { Spacer(Modifier.height(4.dp)) }
                    content()
                }
            }
            if (!mobile && jump != null) {
                JumpToLatestButton(jump, jumpToLatest, Modifier.align(Alignment.BottomCenter).padding(8.dp))
            }
        }
        if (mobile && jump != null) {
            JumpToLatestButton(jump, jumpToLatest, Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

@Composable
internal fun JumpToLatestButton(label: String, jump: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    OutlinedButton(
        onClick = jump,
        modifier = modifier.heightIn(min = 48.dp),
        border = BorderStroke(1.dp, colors.outlineVariant),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.surface, contentColor = colors.onSurface),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
    ) {
        TavernIcon(TavernSymbol.ArrowDown)
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
internal fun ReadingLocationBar(actions: ReadingLocationActions, modifier: Modifier = Modifier) {
    Surface(
        modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        FlowRow(
            Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            TextButton(
                onClick = actions.keepHere.restore, enabled = actions.keepHere.enabled, modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(actions.keepHere.label)
            }
            actions.returnTo?.let { action ->
                TextButton(
                    onClick = action.restore,
                    enabled = action.enabled,
                    modifier = Modifier.heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) { Text(action.label) }
            }
        }
    }
}

internal const val StreamingReplyKey = "stream"

private data class MessageReadingFrame(
    val key: Any,
    val index: Int,
    val height: Int,
    val offset: Int,
    val width: Int,
    val itemCount: Int,
    val savedKey: Number?,
    val markdownAdjustment: MarkdownReadingAdjustment?,
)
