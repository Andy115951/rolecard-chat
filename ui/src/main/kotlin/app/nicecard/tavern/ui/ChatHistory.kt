package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import app.nicecard.tavern.ChatReadingPosition
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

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
) {
    val text = replyText.value
    if (text.isBlank()) PendingReply(pendingLabel)
    else MessageBubble(speaker, text, own = false, labels = labels, streaming = true)
}

internal fun LazyListState.captureReadingPosition(messageCount: Int): ChatReadingPosition? {
    if (!canScrollBackward || messageCount == 0) return null
    val key = (firstVisibleItem()?.key as? Number)?.toLong() ?: return null
    return ChatReadingPosition(key, firstVisibleItemScrollOffset, messageCount)
}

private fun LazyListState.firstVisibleItem() =
    layoutInfo.visibleItemsInfo.firstOrNull { it.index == firstVisibleItemIndex }

@Composable
internal fun ChatHistory(
    state: LazyListState,
    newestUserMessageIndex: Int,
    messageCount: Int,
    recordReadingPosition: Boolean,
    saveReadingPosition: (ChatReadingPosition?) -> Unit,
    jumpLabel: String,
    verticalArrangement: Arrangement.Vertical,
    modifier: Modifier = Modifier,
    showJumpToLatest: Boolean = true,
    searchingMessages: Boolean = false,
    latestReplyKey: Number? = null,
    content: LazyListScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val markdown = remember(state) { ChatMarkdownCache() }
    val thumbnails = remember(state) { ChatThumbnailCache() }
    val currentMessageCount by rememberUpdatedState(messageCount)
    val currentReplyKey by rememberUpdatedState(latestReplyKey)
    val savePosition by rememberUpdatedState(saveReadingPosition)
    LaunchedEffect(state, recordReadingPosition, searchingMessages) {
        if (!recordReadingPosition || searchingMessages) return@LaunchedEffect
        snapshotFlow {
            if (state.isScrollInProgress) return@snapshotFlow null
            val first = state.firstVisibleItem() ?: return@snapshotFlow null
            val messageKey = (first.key as? Number)?.toLong()?.takeIf { state.canScrollBackward }
            Triple(messageKey, state.firstVisibleItemScrollOffset, currentMessageCount)
        }.filterNotNull().map { (key, offset, count) ->
            // The newest edge and the temporary streaming row use string keys.
            key?.takeIf { count > 0 }?.let { ChatReadingPosition(it, offset, count) }
        }.distinctUntilChanged().collect { savePosition(it) }
    }
    LaunchedEffect(state) {
        var previous: ReplyReadingFrame? = null
        snapshotFlow {
            if (state.isScrollInProgress || !state.canScrollBackward) return@snapshotFlow null
            val layout = state.layoutInfo
            val row = state.firstVisibleItem() ?: return@snapshotFlow null
            val savedKey = currentReplyKey
            if (row.key != StreamingReplyKey && row.key != savedKey) return@snapshotFlow null
            ReplyReadingFrame(row.key, row.index, row.size, state.firstVisibleItemScrollOffset, layout.viewportSize.width, savedKey)
        }.collect { frame ->
            val before = previous
            previous = frame
            if (before == null || frame == null || state.isScrollInProgress) return@collect
            val sameReply = before.key == frame.key || before.key == StreamingReplyKey && frame.key == frame.savedKey
            if (!sameReply || before.width != frame.width || before.offset != frame.offset || before.height == frame.height) {
                return@collect
            }
            // Reverse layout measures from the bottom. Keep the same point relative to the top of the reply.
            val adjusted = (frame.offset + frame.height - before.height).coerceAtLeast(0)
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
        if (sentNewMessage) state.requestScrollToItem(0)
    }
    Box(modifier) {
        CompositionLocalProvider(
            LocalChatMarkdownCache provides markdown,
            LocalChatThumbnailCache provides thumbnails,
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = state,
                reverseLayout = true,
                verticalArrangement = verticalArrangement,
            ) {
                // Keep the newest edge anchored as the streaming row is replaced by a saved reply.
                item(key = "latest-edge") { Spacer(Modifier.height(4.dp)) }
                content()
            }
        }
        if (showJumpToLatest && state.canScrollBackward) {
            FilledTonalButton(
                onClick = { scope.launch { state.scrollToItem(0) } },
                modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp).heightIn(min = 48.dp),
            ) {
                Text(jumpLabel)
            }
        }
    }
}

internal const val StreamingReplyKey = "stream"

private data class ReplyReadingFrame(
    val key: Any,
    val index: Int,
    val height: Int,
    val offset: Int,
    val width: Int,
    val savedKey: Number?,
)
