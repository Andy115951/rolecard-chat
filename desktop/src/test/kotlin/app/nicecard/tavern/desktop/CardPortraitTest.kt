package app.nicecard.tavern.desktop

import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import app.nicecard.tavern.ui.avatarSampleSize
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
    fun skipsInvalidAndExcessiveImageDimensions() {
        assertEquals(1, avatarSampleSize(128, 192))
        assertEquals(2, avatarSampleSize(500, 128))
        assertNull(avatarSampleSize(0, 128))
        assertNull(avatarSampleSize(20_000, 128))
        assertNull(avatarSampleSize(8_000, 8_000))
    }
}
