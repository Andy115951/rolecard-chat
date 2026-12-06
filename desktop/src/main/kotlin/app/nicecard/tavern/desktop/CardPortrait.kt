package app.nicecard.tavern.desktop

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import app.nicecard.tavern.CharacterCards
import app.nicecard.tavern.ui.avatarSampleSize
import java.io.IOException
import javax.imageio.ImageIO
import javax.imageio.stream.MemoryCacheImageInputStream

internal fun decodeCardPortrait(bytes: ByteArray): ImageBitmap? {
    val portrait = CharacterCards.portrait(bytes) ?: return null
    return try {
        MemoryCacheImageInputStream(portrait.inputStream()).use { input ->
            val reader = ImageIO.getImageReaders(input).asSequence().firstOrNull() ?: return null
            try {
                reader.setInput(input, true, true)
                val sample = avatarSampleSize(reader.getWidth(0), reader.getHeight(0)) ?: return null
                val params = reader.defaultReadParam.apply { setSourceSubsampling(sample, sample, 0, 0) }
                reader.read(0, params).toComposeImageBitmap()
            } finally {
                reader.dispose()
            }
        }
    } catch (_: IOException) {
        null
    }
}
