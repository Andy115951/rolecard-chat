package app.nicecard.tavern.desktop

import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import app.nicecard.tavern.CharacterCards
import app.nicecard.tavern.ui.avatarSampleSize
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import javax.imageio.ImageIO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CardPortraitTest {
    @Test
    fun decodesASampledPortraitAndKeepsItsColors() {
        val source = BufferedImage(768, 512, BufferedImage.TYPE_INT_RGB)
        val ink = Color(36, 118, 171)
        val canvas = source.createGraphics()
        try {
            canvas.color = ink
            canvas.fillRect(0, 0, source.width, source.height)
        } finally {
            canvas.dispose()
        }
        val png = ByteArrayOutputStream().use { output ->
            check(ImageIO.write(source, "png", output))
            output.toByteArray()
        }

        val portrait = requireNotNull(decodeCardPortrait(png))
        assertEquals(192, portrait.width)
        assertEquals(128, portrait.height)
        assertEquals(ink.rgb, portrait.toPixelMap()[96, 64].toArgb())
        assertNull(decodeCardPortrait(png.copyOfRange(0, 24)))
        assertNull(decodeCardPortrait("{}".encodeToByteArray()))
    }

    @Test
    fun writesAnOrientedPngFromAJpegAndRejectsNonImages() {
        val image = BufferedImage(60, 24, BufferedImage.TYPE_INT_RGB)
        val jpeg = ByteArrayOutputStream().use { output ->
            check(ImageIO.write(image, "jpeg", output))
            output.toByteArray()
        }
        val exif = ByteBuffer.allocate(36).apply {
            putShort(0xFFE1.toShort()).putShort(34)
            put("Exif\u0000\u0000".encodeToByteArray())
            putShort(0x4D4D).putShort(42).putInt(8)
            putShort(1).putShort(0x0112).putShort(3).putInt(1).putShort(6).putShort(0).putInt(0)
        }.array()
        val input = jpeg.copyOfRange(0, 2) + exif + jpeg.copyOfRange(2, jpeg.size)
        val png = encodeSelectedPortrait(input)
        assertTrue(CharacterCards.isPng(png))
        val oriented = ImageIO.read(png.inputStream())
        assertEquals(24, oriented.width)
        assertEquals(60, oriented.height)
        assertThrows(IllegalArgumentException::class.java) {
            encodeSelectedPortrait("This is a fictional text file.".encodeToByteArray())
        }
    }

    @Test
    fun skipsInvalidAndExcessiveImageDimensions() {
        assertEquals(1, avatarSampleSize(128, 192))
        assertEquals(2, avatarSampleSize(500, 128))
        assertNull(avatarSampleSize(0, 128))
        assertNull(avatarSampleSize(20_000, 128))
        assertNull(avatarSampleSize(8_000, 8_000))
    }
}
