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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
internal fun PendingReply(label: String) {
    Text(
        label,
        Modifier.padding(8.dp).semantics { liveRegion = LiveRegionMode.Polite },
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
internal fun ChatHistory(
    state: LazyListState,
    generating: Boolean,
    jumpLabel: String,
    verticalArrangement: Arrangement.Vertical,
    modifier: Modifier = Modifier,
    content: LazyListScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    LaunchedEffect(state, generating) {
        if (generating) state.scrollToItem(0)
    }
    Box(modifier) {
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
        if (state.canScrollBackward) {
            FilledTonalButton(
                onClick = { scope.launch { state.scrollToItem(0) } },
                modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp).heightIn(min = 48.dp),
            ) {
                Text(jumpLabel)
            }
        }
    }
}
