package app.nicecard.tavern.desktop

import app.nicecard.tavern.MAX_CHAT_IMAGE_EDGE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.awt.Color
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.awt.datatransfer.Transferable
import java.awt.datatransfer.UnsupportedFlavorException
import java.awt.image.BufferedImage
import javax.imageio.ImageIO

class ClipboardImageTest {
    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun resizesAndFlattensTheCopiedImage() {
        val image = BufferedImage(2400, 1200, BufferedImage.TYPE_INT_ARGB)
        val graphics = image.createGraphics()
        try {
            graphics.color = Color.BLUE
            graphics.fillRect(1200, 0, 1200, 1200)
        } finally {
            graphics.dispose()
        }

        val pasted = encodeClipboardChatImage(transfer(DataFlavor.imageFlavor, image))
        val stored = ImageIO.read(pasted.jpeg().inputStream())
        assertEquals(MAX_CHAT_IMAGE_EDGE, stored.width)
        assertEquals(MAX_CHAT_IMAGE_EDGE / 2, stored.height)
        val white = Color(stored.getRGB(stored.width / 4, stored.height / 2))
        val blue = Color(stored.getRGB(3 * stored.width / 4, stored.height / 2))
        assertTrue(white.red > 245 && white.green > 245 && white.blue > 245)
        assertTrue(blue.red < 12 && blue.green < 12 && blue.blue > 245)
    }

    @Test
    fun acceptsOneCopiedPngAndRejectsTextAndSeveralFiles() {
        val file = temporary.newFile("fictional-image.PNG")
        ImageIO.write(BufferedImage(12, 8, BufferedImage.TYPE_INT_RGB), "png", file)
        val pasted = encodeClipboardChatImage(transfer(DataFlavor.javaFileListFlavor, listOf(file)))
        assertEquals(readChatImage(file.toPath()), pasted)
        assertThrows(IllegalArgumentException::class.java) {
            encodeClipboardChatImage(transfer(DataFlavor.javaFileListFlavor, listOf(file, file)))
        }
        assertThrows(IllegalArgumentException::class.java) {
            encodeClipboardChatImage(StringSelection("Fictional captions stay in the text field."))
        }
    }

    @Test
    fun keyboardPasteLeavesTextAndCopiedFilesToTheirUsualActions() {
        val image = BufferedImage(12, 8, BufferedImage.TYPE_INT_RGB)
        assertTrue(transfer(DataFlavor.imageFlavor, image).hasKeyboardPasteImage())
        assertFalse(StringSelection("A fictional caption.").hasKeyboardPasteImage())
        assertFalse(transfer(DataFlavor.javaFileListFlavor, emptyList<Any>()).hasKeyboardPasteImage())
        assertFalse(transfer(mapOf(DataFlavor.imageFlavor to image, DataFlavor.stringFlavor to "A fictional caption."))
            .hasKeyboardPasteImage())
    }

    private fun transfer(flavor: DataFlavor, value: Any): Transferable = transfer(mapOf(flavor to value))

    private fun transfer(data: Map<DataFlavor, Any>): Transferable = object : Transferable {
        override fun getTransferDataFlavors() = data.keys.toTypedArray()

        override fun isDataFlavorSupported(requested: DataFlavor) = requested in data

        override fun getTransferData(requested: DataFlavor): Any = data[requested] ?: throw UnsupportedFlavorException(requested)
    }
}
