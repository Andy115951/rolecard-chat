package app.nicecard.tavern.desktop

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import app.nicecard.tavern.CharacterCards
import app.nicecard.tavern.ui.avatarSampleSize
import org.jetbrains.skia.Codec
import org.jetbrains.skia.Data
import org.jetbrains.skia.EncodedOrigin
import java.awt.geom.AffineTransform
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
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

internal fun encodeSelectedPortrait(bytes: ByteArray): ByteArray = MemoryCacheImageInputStream(bytes.inputStream()).use { input ->
    val reader = requireNotNull(ImageIO.getImageReaders(input).asSequence().firstOrNull())
    try {
        val jpeg = reader.formatName.equals("jpeg", ignoreCase = true)
        require(jpeg || reader.formatName.equals("png", ignoreCase = true))
        reader.setInput(input, true, true)
        val sample = requireNotNull(avatarSampleSize(reader.getWidth(0), reader.getHeight(0), CharacterCards.MAX_PORTRAIT_EDGE))
        val params = reader.defaultReadParam.apply { setSourceSubsampling(sample, sample, 0, 0) }
        val image = reader.read(0, params)
        val origin = if (jpeg) Data.makeFromBytes(bytes).use { data ->
            Codec.makeFromData(data).use { it.encodedOrigin }
        } else EncodedOrigin.TOP_LEFT
        val png = image.forPortrait(origin)
        val output = ByteArrayOutputStream()
        check(ImageIO.write(png, "png", output))
        output.toByteArray().also { require(it.size <= CharacterCards.MAX_PORTRAIT_BYTES) }
    } finally {
        reader.dispose()
    }
}

private fun BufferedImage.forPortrait(origin: EncodedOrigin): BufferedImage {
    val w = width.toDouble()
    val h = height.toDouble()
    val rotated = when (origin) {
        EncodedOrigin.LEFT_TOP, EncodedOrigin.RIGHT_TOP, EncodedOrigin.RIGHT_BOTTOM, EncodedOrigin.LEFT_BOTTOM -> true
        else -> false
    }
    val transform = when (origin) {
        EncodedOrigin.TOP_RIGHT -> AffineTransform(-1.0, 0.0, 0.0, 1.0, w, 0.0)
        EncodedOrigin.BOTTOM_RIGHT -> AffineTransform(-1.0, 0.0, 0.0, -1.0, w, h)
        EncodedOrigin.BOTTOM_LEFT -> AffineTransform(1.0, 0.0, 0.0, -1.0, 0.0, h)
        EncodedOrigin.LEFT_TOP -> AffineTransform(0.0, 1.0, 1.0, 0.0, 0.0, 0.0)
        EncodedOrigin.RIGHT_TOP -> AffineTransform(0.0, 1.0, -1.0, 0.0, h, 0.0)
        EncodedOrigin.RIGHT_BOTTOM -> AffineTransform(0.0, -1.0, -1.0, 0.0, h, w)
        EncodedOrigin.LEFT_BOTTOM -> AffineTransform(0.0, -1.0, 1.0, 0.0, 0.0, w)
        else -> AffineTransform()
    }
    val portrait = BufferedImage(
        if (rotated) height else width, if (rotated) width else height, BufferedImage.TYPE_INT_ARGB,
    )
    val graphics = portrait.createGraphics()
    try {
        graphics.drawImage(this, transform, null)
    } finally {
        graphics.dispose()
    }
    return portrait
}
