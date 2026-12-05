package app.nicecard.tavern.desktop

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import app.nicecard.tavern.CharacterCards
import app.nicecard.tavern.ui.avatarSampleSize
import java.io.IOException
import javax.imageio.ImageIO
import javax.imageio.stream.MemoryCacheImageInputStream

internal fun decodeCardPortrait(bytes: ByteArray): ImageBitmap? {
    if (!CharacterCards.isPng(bytes)) return null
    val reader = ImageIO.getImageReadersByFormatName("PNG").asSequence().firstOrNull() ?: return null
    return try {
        MemoryCacheImageInputStream(bytes.inputStream()).use { input ->
            reader.setInput(input, true, true)
            val sample = avatarSampleSize(reader.getWidth(0), reader.getHeight(0)) ?: return null
            val params = reader.defaultReadParam.apply { setSourceSubsampling(sample, sample, 0, 0) }
            reader.read(0, params).toComposeImageBitmap()
        }
    } catch (_: IOException) {
        null
    } finally {
        reader.dispose()
    }
}
