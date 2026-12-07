package app.nicecard.tavern.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
