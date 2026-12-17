package app.nicecard.tavern.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val MAX_IMAGE_EDGE = 16_384
private const val MAX_IMAGE_PIXELS = 40_000_000L
private const val MAX_AVATAR_EDGE = 256
private val portraitDispatcher = Dispatchers.IO.limitedParallelism(2)

internal fun avatarSampleSize(width: Int, height: Int, targetEdge: Int = MAX_AVATAR_EDGE): Int? {
    require(targetEdge > 0)
    if (width !in 1..MAX_IMAGE_EDGE || height !in 1..MAX_IMAGE_EDGE || width.toLong() * height > MAX_IMAGE_PIXELS) {
        return null
    }
    var sample = 1
    val edge = maxOf(width, height)
    // Android's bitmap decoder rounds a sample down to a power of two.
    while (edge > targetEdge * sample) sample *= 2
    return sample
}

@Composable
internal fun CharacterAvatar(
    name: String,
    imageKey: Any?,
    size: Dp = 44.dp,
    loadImage: () -> ImageBitmap?,
) {
    CharacterAvatar(name, rememberCharacterPortrait(imageKey, loadImage), size)
}

@Composable
internal fun rememberCharacterPortrait(imageKey: Any?, loadImage: () -> ImageBitmap?): ImageBitmap? {
    val bitmap by key(imageKey) {
        produceState<ImageBitmap?>(null) {
            if (imageKey != null) value = withContext(portraitDispatcher) {
                try {
                    loadImage()
                } catch (failure: Exception) {
                    if (failure is CancellationException) throw failure
                    null
                }
            }
        }
    }
    return bitmap
}

@Composable
internal fun CharacterAvatar(name: String, bitmap: ImageBitmap?, size: Dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer).clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        val image = bitmap
        if (image != null) {
            Image(image, contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            val initial = name.take(if (name.firstOrNull()?.isHighSurrogate() == true) 2 else 1)
            Text(initial, color = MaterialTheme.colorScheme.onPrimaryContainer,
                style = if (size < 32.dp) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleMedium)
        }
    }
}
