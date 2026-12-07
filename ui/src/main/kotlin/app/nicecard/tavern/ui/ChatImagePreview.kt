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
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.nicecard.tavern.ChatImage
import app.nicecard.tavern.MAX_CHAT_IMAGE_EDGE
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val imageDispatcher = Dispatchers.IO.limitedParallelism(2)

private const val MAX_THUMBNAIL_CACHE_BYTES = 12 * 1024 * 1024
private const val MAX_CACHED_THUMBNAILS = 32

internal val LocalChatThumbnailCache = staticCompositionLocalOf<ChatThumbnailCache?> { null }

internal data class ChatThumbnailKey(val image: ChatImage, val edge: Int)

internal class ChatThumbnailCache {
    private data class Entry(val bitmap: ImageBitmap, val bytes: Long)

    private val entries = LinkedHashMap<ChatThumbnailKey, Entry>(16, 0.75f, true)
    private var totalBytes = 0L

    @Synchronized
    operator fun get(key: ChatThumbnailKey): ImageBitmap? = entries[key]?.bitmap

    @Synchronized
    fun put(key: ChatThumbnailKey, bitmap: ImageBitmap) {
        val bytes = bitmap.width.toLong() * bitmap.height * 4 + key.image.base64.length * 2L
        if (bytes > MAX_THUMBNAIL_CACHE_BYTES) return
        totalBytes -= entries.put(key, Entry(bitmap, bytes))?.bytes ?: 0
        totalBytes += bytes
        while (entries.size > MAX_CACHED_THUMBNAILS || totalBytes > MAX_THUMBNAIL_CACHE_BYTES) {
            val oldest = entries.keys.first()
            totalBytes -= entries.remove(oldest)?.bytes ?: 0
        }
    }
}

// The decoders sample in powers of two. Leave room for the next larger sample so that
// a thumbnail does not have to be upscaled when its source has enough pixels.
internal fun chatThumbnailSampleLimit(displayEdge: Int): Int =
    displayEdge.coerceIn(1, MAX_CHAT_IMAGE_EDGE).let { minOf(it * 2 - 1, MAX_CHAT_IMAGE_EDGE) }

@Composable
internal fun ChatImagePreview(
    image: ChatImage,
    label: String,
    decode: (ChatImage, Int) -> ImageBitmap?,
    edge: Dp,
    modifier: Modifier = Modifier.size(edge),
    openLabel: String? = null,
    onOpen: (() -> Unit)? = null,
) {
    val pixels = with(LocalDensity.current) { edge.roundToPx() }.coerceIn(1, MAX_CHAT_IMAGE_EDGE)
    val preview = loadChatThumbnail(image, pixels, decode)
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
    decode: (ChatImage, Int) -> ImageBitmap?,
    openLabel: String,
    onOpen: (ChatImage) -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        images.forEachIndexed { index, image ->
            if (images.size == 1) {
                ChatImagePreview(
                    image, label(index), decode, edge = 260.dp,
                    modifier = Modifier.widthIn(max = 260.dp).fillMaxWidth().height(height),
                    openLabel = openLabel,
                ) { onOpen(image) }
            } else {
                ChatImagePreview(image, label(index), decode, edge = minOf(height, 112.dp), openLabel = openLabel) {
                    onOpen(image)
                }
            }
        }
    }
}

@Composable
internal fun loadChatThumbnail(
    image: ChatImage, displayEdge: Int, decode: (ChatImage, Int) -> ImageBitmap?,
): ChatImageLoad {
    val cache = LocalChatThumbnailCache.current
    val request = remember(image, displayEdge) { ChatThumbnailKey(image, displayEdge) }
    return key(cache, request) {
        val cached = remember { cache?.get(request) }
        if (cached != null) ChatImageLoad(cached, loading = false)
        else loadChatImage(image) {
            cache?.get(request) ?: decode(image, chatThumbnailSampleLimit(displayEdge))?.also {
                cache?.put(request, it)
            }
        }
    }
}

internal data class ChatImageLoad(val bitmap: ImageBitmap? = null, val loading: Boolean = true)

@Composable
internal fun loadChatImage(image: ChatImage, decode: (ChatImage) -> ImageBitmap?): ChatImageLoad = key(image) {
    val preview by produceState(ChatImageLoad()) {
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
    preview
}
