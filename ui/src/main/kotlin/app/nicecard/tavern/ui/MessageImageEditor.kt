package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.nicecard.tavern.ChatImage
import app.nicecard.tavern.MAX_MESSAGE_IMAGES
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive

internal data class MessageImageEdit(
    val original: List<ChatImage>,
    val images: List<ChatImage>,
    val loading: Boolean,
    val failed: Boolean,
    val select: (String, Int?) -> Unit,
    val remove: (Int) -> Unit,
)

@Composable
internal fun rememberMessageImageEdit(original: List<ChatImage>, load: suspend (String) -> ChatImage): MessageImageEdit {
    val originals = remember(original) { original.mapIndexed { index, image -> "original:$index" to image }.toMap() }
    var slots by rememberSaveable(original) { mutableStateOf(ArrayList(originals.keys)) }
    // Save source references across activity recreation without adding image bytes to saved instance state.
    var pendingSource by rememberSaveable(original) { mutableStateOf<String?>(null) }
    var replacementIndex by rememberSaveable(original) { mutableStateOf<Int?>(null) }
    var loaded by remember(original) { mutableStateOf(originals) }
    var failed by remember(original) { mutableStateOf(false) }
    val unresolved = slots.filterNot(loaded::containsKey)
    LaunchedEffect(pendingSource, unresolved) {
        val source = pendingSource
        if (source == null && unresolved.isEmpty()) return@LaunchedEffect
        failed = false
        try {
            if (unresolved.isNotEmpty()) {
                val recovered = mutableMapOf<String, ChatImage>()
                for (missing in unresolved.distinct()) recovered[missing] = load(missing)
                ensureActive()
                loaded = loaded + recovered
            }
            if (source != null) {
                val image = loaded[source] ?: load(source)
                ensureActive()
                val revised = ArrayList(slots)
                val index = replacementIndex
                if (index == null) revised.add(source) else revised[index] = source
                slots = revised
                loaded = (loaded + (source to image)).filterKeys { it in revised || it in originals }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            ensureActive()
            failed = true
            if (slots.any { it !in loaded }) {
                slots = ArrayList(originals.keys)
                loaded = originals
            }
        }
        pendingSource = null
        replacementIndex = null
    }
    return MessageImageEdit(
        original = original,
        images = slots.mapNotNull(loaded::get),
        loading = pendingSource != null || unresolved.isNotEmpty(),
        failed = failed,
        select = { source, index ->
            if ((index == null && slots.size < MAX_MESSAGE_IMAGES) || (index != null && index in slots.indices)) {
                replacementIndex = index
                pendingSource = source
            }
        },
        remove = { index ->
            slots = ArrayList(slots).apply { removeAt(index) }
            loaded = loaded.filterKeys { it in slots || it in originals }
            failed = false
        },
    )
}

internal data class MessageImageEditLabels(
    val add: String,
    val replace: @Composable (Int) -> String,
    val remove: @Composable (Int) -> String,
    val image: @Composable (Int) -> String,
    val invalidFile: String,
    val emptyMessage: String,
)

internal fun MessageImageEdit.attachment(
    labels: MessageImageEditLabels,
    decode: (ChatImage) -> ImageBitmap?,
    choose: (Int?) -> Unit,
): EditMessageAttachment = EditMessageAttachment(
    hasImage = images.isNotEmpty(),
    changed = images != original,
    loading = loading,
    emptyMessage = labels.emptyMessage,
    controls = { enabled ->
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            images.forEachIndexed { index, image ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChatImagePreview(image, labels.image(index), decode, Modifier.size(64.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = { choose(index) }, enabled = enabled && !loading,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(labels.replace(index)) }
                        TextButton(
                            onClick = { remove(index) }, enabled = enabled && !loading,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(labels.remove(index)) }
                    }
                }
            }
            if (images.size < MAX_MESSAGE_IMAGES) TextButton(
                onClick = { choose(null) }, enabled = enabled && !loading, modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(labels.add) }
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
