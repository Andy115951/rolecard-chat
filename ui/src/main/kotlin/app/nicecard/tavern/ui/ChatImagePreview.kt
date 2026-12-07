package app.nicecard.tavern.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.nicecard.tavern.ChatImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val imageDispatcher = Dispatchers.IO.limitedParallelism(2)

@Composable
internal fun ChatImagePreview(
    image: ChatImage,
    label: String,
    decode: (ChatImage) -> ImageBitmap?,
    modifier: Modifier,
    openLabel: String? = null,
    onOpen: (() -> Unit)? = null,
) {
    val preview = loadChatImage(image, decode)
    val interaction = if (onOpen == null) Modifier
    else Modifier.clickable(role = Role.Button, onClickLabel = openLabel, onClick = onOpen)
    Box(
        modifier.clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceVariant).then(interaction),
        contentAlignment = Alignment.Center,
    ) {
        val picture = preview.bitmap
        if (picture == null) Text(label, style = MaterialTheme.typography.labelMedium)
        else Image(picture, label, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
    }
}

@Composable
internal fun MessageImagePreviews(
    images: List<ChatImage>,
    height: Dp,
    label: @Composable (Int) -> String,
    decode: (ChatImage) -> ImageBitmap?,
    openLabel: String,
    onOpen: (ChatImage) -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        images.forEachIndexed { index, image ->
            val modifier = if (images.size == 1) Modifier.widthIn(max = 260.dp).fillMaxWidth().height(height)
            else Modifier.size(minOf(height, 112.dp))
            ChatImagePreview(image, label(index), decode, modifier, openLabel) { onOpen(image) }
        }
    }
}

internal data class ChatImageLoad(val bitmap: ImageBitmap? = null, val loading: Boolean = true)

@Composable
internal fun loadChatImage(image: ChatImage, decode: (ChatImage) -> ImageBitmap?): ChatImageLoad {
    val preview by produceState(ChatImageLoad(), image) {
        value = ChatImageLoad()
        val bitmap = withContext(imageDispatcher) {
            try {
                decode(image)
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                null
            }
        }
        value = ChatImageLoad(bitmap, loading = false)
    }
    return preview
}
