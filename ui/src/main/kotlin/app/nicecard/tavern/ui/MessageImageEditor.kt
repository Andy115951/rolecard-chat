package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.nicecard.tavern.ChatImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive

internal data class MessageImageEdit(
    val original: ChatImage?,
    val image: ChatImage?,
    val loading: Boolean,
    val failed: Boolean,
    val select: (String) -> Unit,
    val remove: () -> Unit,
)

@Composable
internal fun rememberMessageImageEdit(original: ChatImage?, load: suspend (String) -> ChatImage): MessageImageEdit {
    var removed by rememberSaveable(original) { mutableStateOf(false) }
    var acceptedSource by rememberSaveable(original) { mutableStateOf<String?>(null) }
    var pendingSource by rememberSaveable(original) { mutableStateOf<String?>(null) }
    var replacement by remember(original) { mutableStateOf<ChatImage?>(null) }
    var failed by remember(original) { mutableStateOf(false) }
    val source = pendingSource ?: acceptedSource.takeIf { replacement == null }
    LaunchedEffect(source) {
        if (source == null) return@LaunchedEffect
        failed = false
        try {
            val loaded = load(source)
            ensureActive()
            replacement = loaded
            acceptedSource = source
            removed = false
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            ensureActive()
            failed = true
            if (pendingSource == null) acceptedSource = null
        }
        pendingSource = null
    }
    return MessageImageEdit(
        original = original,
        image = if (removed) null else replacement ?: original,
        loading = source != null,
        failed = failed,
        select = { pendingSource = it },
        remove = {
            acceptedSource = null
            replacement = null
            removed = true
            failed = false
        },
    )
}

internal data class MessageImageEditLabels(
    val add: String,
    val replace: String,
    val remove: String,
    val image: String,
    val invalidFile: String,
    val emptyMessage: String,
)

internal fun MessageImageEdit.attachment(
    labels: MessageImageEditLabels,
    decode: (ChatImage) -> ImageBitmap?,
    choose: () -> Unit,
): EditMessageAttachment = EditMessageAttachment(
    hasImage = image != null,
    changed = image != original,
    loading = loading,
    emptyMessage = labels.emptyMessage,
    controls = { enabled ->
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            image?.let { ChatImagePreview(it, labels.image, decode, Modifier.size(64.dp)) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = choose, enabled = enabled && !loading, modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(if (image == null) labels.add else labels.replace) }
                if (image != null) TextButton(
                    onClick = remove, enabled = enabled && !loading, modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(labels.remove) }
            }
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (failed) Text(
                labels.invalidFile,
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    },
)
