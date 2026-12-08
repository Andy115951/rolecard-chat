package app.nicecard.tavern.desktop

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import app.nicecard.tavern.CharacterCards
import app.nicecard.tavern.ChatImage
import app.nicecard.tavern.MAX_CHAT_IMAGE_BYTES
import app.nicecard.tavern.MAX_CHAT_IMAGE_EDGE
import app.nicecard.tavern.MAX_CHAT_IMAGE_SOURCE_BYTES
import app.nicecard.tavern.readBounded
import app.nicecard.tavern.ui.avatarSampleSize
import org.jetbrains.skia.Codec
import org.jetbrains.skia.Data
import org.jetbrains.skia.EncodedOrigin
import java.awt.Color
import java.awt.Image
import java.awt.RenderingHints
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import java.awt.geom.AffineTransform
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam
import javax.imageio.stream.MemoryCacheImageInputStream
import javax.imageio.stream.MemoryCacheImageOutputStream
import javax.swing.ImageIcon
import kotlin.math.roundToInt

internal fun decodeCardPortrait(bytes: ByteArray): ImageBitmap? {
    val portrait = CharacterCards.portrait(bytes) ?: return null
    return decodePhoto(portrait, 256)
}

internal fun decodeChatImage(image: ChatImage): ImageBitmap? = decodeChatThumbnail(image, MAX_CHAT_IMAGE_EDGE)

internal fun decodeChatThumbnail(image: ChatImage, edge: Int): ImageBitmap? = decodePhoto(image.jpeg(), edge)

private fun decodePhoto(bytes: ByteArray, edge: Int): ImageBitmap? {
    return try {
        MemoryCacheImageInputStream(bytes.inputStream()).use { input ->
            val reader = ImageIO.getImageReaders(input).asSequence().firstOrNull() ?: return null
            try {
                reader.setInput(input, true, true)
                val sample = avatarSampleSize(reader.getWidth(0), reader.getHeight(0), edge) ?: return null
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

internal fun encodeSelectedPortrait(bytes: ByteArray): ByteArray {
    val photo = orientedPhoto(bytes, CharacterCards.MAX_PORTRAIT_EDGE)
    val output = ByteArrayOutputStream()
    check(ImageIO.write(photo, "png", output))
    return output.toByteArray().also { require(it.size <= CharacterCards.MAX_PORTRAIT_BYTES) }
}

internal fun readChatImage(file: Path): ChatImage =
    encodeSelectedChatImage(Files.newInputStream(file).use { it.readBounded(MAX_CHAT_IMAGE_SOURCE_BYTES) })

internal fun encodeSelectedChatImage(bytes: ByteArray): ChatImage {
    val photo = orientedPhoto(bytes, MAX_CHAT_IMAGE_EDGE)
    return encodeChatImage(photo, photo.width, photo.height)
}

internal fun Transferable.hasKeyboardPasteImage(): Boolean =
    isDataFlavorSupported(DataFlavor.imageFlavor) && !isDataFlavorSupported(DataFlavor.stringFlavor)

internal fun encodeClipboardChatImage(clipboard: Transferable?): ChatImage {
    requireNotNull(clipboard)
    if (clipboard.isDataFlavorSupported(DataFlavor.imageFlavor)) {
        val image = clipboard.getTransferData(DataFlavor.imageFlavor) as Image
        val loaded = ImageIcon(image)
        return encodeChatImage(image, loaded.iconWidth, loaded.iconHeight)
    }

    require(clipboard.isDataFlavorSupported(DataFlavor.javaFileListFlavor))
    val files = clipboard.getTransferData(DataFlavor.javaFileListFlavor) as? List<*>
    val file = requireNotNull(files?.singleOrNull() as? File)
    require(file.isFile && (file.extension.equals("png", true) ||
        file.extension.equals("jpg", true) || file.extension.equals("jpeg", true)))
    return readChatImage(file.toPath())
}

private fun encodeChatImage(photo: Image, width: Int, height: Int): ChatImage {
    require(avatarSampleSize(width, height, MAX_CHAT_IMAGE_EDGE) != null)
    val scale = minOf(1.0, MAX_CHAT_IMAGE_EDGE.toDouble() / maxOf(width, height))
    val flattened = BufferedImage(
        (width * scale).roundToInt().coerceAtLeast(1),
        (height * scale).roundToInt().coerceAtLeast(1),
        BufferedImage.TYPE_INT_RGB,
    )
    val graphics = flattened.createGraphics()
    try {
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
        check(graphics.drawImage(photo, 0, 0, flattened.width, flattened.height, Color.WHITE, null))
    } finally {
        graphics.dispose()
    }
    val writer = ImageIO.getImageWritersByFormatName("jpeg").next()
    try {
        val settings = writer.defaultWriteParam.apply { compressionMode = ImageWriteParam.MODE_EXPLICIT }
        val output = ByteArrayOutputStream()
        for (quality in listOf(.88f, .76f, .62f, .47f)) {
            output.reset()
            settings.compressionQuality = quality
            MemoryCacheImageOutputStream(output).use { stream ->
                writer.output = stream
                writer.write(null, IIOImage(flattened, null, null), settings)
            }
            if (output.size() <= MAX_CHAT_IMAGE_BYTES) return ChatImage.fromJpeg(output.toByteArray())
        }
        throw IllegalArgumentException("Image is too large after resizing")
    } finally {
        writer.dispose()
    }
}

private fun orientedPhoto(bytes: ByteArray, edge: Int): BufferedImage =
    MemoryCacheImageInputStream(bytes.inputStream()).use { input ->
    val reader = requireNotNull(ImageIO.getImageReaders(input).asSequence().firstOrNull())
    try {
        val jpeg = reader.formatName.equals("jpeg", ignoreCase = true)
        require(jpeg || reader.formatName.equals("png", ignoreCase = true))
        reader.setInput(input, true, true)
        val sample = requireNotNull(avatarSampleSize(reader.getWidth(0), reader.getHeight(0), edge))
        val params = reader.defaultReadParam.apply { setSourceSubsampling(sample, sample, 0, 0) }
        val image = reader.read(0, params)
        val origin = if (jpeg) Data.makeFromBytes(bytes).use { data ->
            Codec.makeFromData(data).use { it.encodedOrigin }
        } else EncodedOrigin.TOP_LEFT
        image.forPortrait(origin)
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
