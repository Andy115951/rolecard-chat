package app.nicecard.tavern.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.ChatImage

internal data class ChatImageViewerLabels(
    val title: String,
    val image: String,
    val close: String,
    val save: String,
    val saving: String,
    val zoomIn: String,
    val zoomOut: String,
    val fit: String,
    val loading: String,
    val unreadable: String,
)

@Composable
internal fun ChatImageViewer(
    image: ChatImage,
    decode: (ChatImage) -> ImageBitmap?,
    labels: ChatImageViewerLabels,
    close: () -> Unit,
    save: () -> Boolean,
    saving: Boolean,
    saveFeedback: String?,
) {
    var saveRequested by remember(image) { mutableStateOf(false) }
    Dialog(
        onDismissRequest = close,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val preview = loadChatImage(image, decode)
        ChatImageViewerContent(
            preview, labels, close,
            save = { if (save()) saveRequested = true },
            saving = saving,
            saveFeedback = saveFeedback.takeIf { saveRequested },
        )
    }
}

private const val MAX_ZOOM = 4f
private const val ZOOM_STEP = 1.5f

internal data class ImageViewTransform(val scale: Float = 1f, val offset: Offset = Offset.Zero) {
    fun adjust(
        viewport: Size,
        image: Size,
        zoom: Float = 1f,
        movement: Offset = Offset.Zero,
        pivot: Offset = Offset(viewport.width / 2, viewport.height / 2),
    ): ImageViewTransform {
        if (viewport.isEmpty() || image.isEmpty()) return this
        val center = Offset(viewport.width / 2, viewport.height / 2)
        val nextScale = (scale * zoom).coerceIn(1f, MAX_ZOOM)
        // Keep the point under the gesture in place as the image scales.
        val shifted = (offset + center - pivot) * (nextScale / scale) - center + pivot + movement
        val fit = minOf(viewport.width / image.width, viewport.height / image.height)
        val roomX = ((image.width * fit * nextScale - viewport.width) / 2).coerceAtLeast(0f)
        val roomY = ((image.height * fit * nextScale - viewport.height) / 2).coerceAtLeast(0f)
        val x = if (roomX == 0f) 0f else shifted.x.coerceIn(-roomX, roomX)
        val y = if (roomY == 0f) 0f else shifted.y.coerceIn(-roomY, roomY)
        return ImageViewTransform(nextScale, Offset(x, y))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChatImageViewerContent(
    preview: ChatImageLoad,
    labels: ChatImageViewerLabels,
    close: () -> Unit,
    save: () -> Unit,
    saving: Boolean,
    saveFeedback: String?,
) {
    val bitmap = preview.bitmap
    val imageSize = bitmap?.let { Size(it.width.toFloat(), it.height.toFloat()) } ?: Size.Zero
    val initialFocus = remember { FocusRequester() }
    var viewport by remember { mutableStateOf(Size.Zero) }
    var transform by remember(bitmap) { mutableStateOf(ImageViewTransform()) }

    fun zoom(factor: Float) {
        transform = transform.adjust(viewport, imageSize, zoom = factor)
    }

    LaunchedEffect(Unit) { initialFocus.requestFocus() }
    Surface(
        modifier = Modifier.fillMaxSize().padding(12.dp).onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown || bitmap == null) return@onPreviewKeyEvent false
            val step = minOf(viewport.width, viewport.height) / 8
            val movement = when (event.key) {
                Key.DirectionLeft -> Offset(step, 0f)
                Key.DirectionRight -> Offset(-step, 0f)
                Key.DirectionUp -> Offset(0f, step)
                Key.DirectionDown -> Offset(0f, -step)
                else -> Offset.Zero
            }
            when {
                event.key == Key.Equals || event.key == Key.NumPadAdd -> zoom(ZOOM_STEP)
                event.key == Key.Minus || event.key == Key.NumPadSubtract -> zoom(1f / ZOOM_STEP)
                event.key == Key.Zero -> transform = ImageViewTransform()
                movement != Offset.Zero && transform.scale > 1f -> {
                    val moved = transform.adjust(viewport, imageSize, movement = movement)
                    if (moved == transform) return@onPreviewKeyEvent false
                    transform = moved
                }
                else -> return@onPreviewKeyEvent false
            }
            true
        },
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(labels.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                TextButton(
                    onClick = save,
                    enabled = bitmap != null && !saving,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(if (saving) labels.saving else labels.save) }
                TextButton(onClick = close, modifier = Modifier.heightIn(min = 48.dp).focusRequester(initialFocus)) {
                    Text(labels.close)
                }
            }
            Box(
                Modifier.fillMaxWidth().weight(1f).clipToBounds().background(MaterialTheme.colorScheme.surfaceVariant)
                    .onSizeChanged {
                        viewport = Size(it.width.toFloat(), it.height.toFloat())
                        transform = transform.adjust(viewport, imageSize)
                    }
                    .pointerInput(bitmap) {
                        if (bitmap != null) detectTransformGestures { pivot, pan, zoom, _ ->
                            transform = transform.adjust(viewport, imageSize, zoom, pan, pivot)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (bitmap == null) {
                    Text(
                        if (preview.loading) labels.loading else labels.unreadable,
                        Modifier.padding(16.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    )
                } else {
                    Image(
                        bitmap,
                        labels.image,
                        Modifier.fillMaxSize().graphicsLayer {
                            scaleX = transform.scale
                            scaleY = transform.scale
                            translationX = transform.offset.x
                            translationY = transform.offset.y
                        },
                        contentScale = ContentScale.Fit,
                    )
                }
            }
            if (saveFeedback != null && !saving) {
                Text(
                    saveFeedback,
                    Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            FlowRow(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                TextButton(
                    onClick = { zoom(1f / ZOOM_STEP) },
                    enabled = bitmap != null && transform.scale > 1f,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(labels.zoomOut) }
                TextButton(
                    onClick = { transform = ImageViewTransform() },
                    enabled = bitmap != null && transform.scale > 1f,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(labels.fit) }
                TextButton(
                    onClick = { zoom(ZOOM_STEP) },
                    enabled = bitmap != null && transform.scale < MAX_ZOOM,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(labels.zoomIn) }
            }
        }
    }
}
