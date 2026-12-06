package app.nicecard.tavern.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
) {
    val bitmap by produceState<ImageBitmap?>(null, image) {
        value = null
        value = withContext(imageDispatcher) {
            try {
                decode(image)
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                null
            }
        }
    }
    Box(
        modifier.clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        val picture = bitmap
        if (picture == null) Text(label, style = MaterialTheme.typography.labelMedium)
        else Image(picture, label, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
    }
}
