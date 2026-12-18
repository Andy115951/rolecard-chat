package app.nicecard.tavern.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.dp
import app.nicecard.tavern.ChatImage
import app.nicecard.tavern.ui.ChatHistory
import app.nicecard.tavern.ui.chatThumbnailSampleLimit
import app.nicecard.tavern.ui.loadChatThumbnail
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicInteger
import javax.imageio.ImageIO
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalComposeUiApi::class)
class ChatThumbnailTest {
    @Test
    fun historyReusesTheSmallerBitmapWhileTheViewerDecodesTheFullImage() = runBlocking {
        val source = BufferedImage(1536, 768, BufferedImage.TYPE_INT_RGB)
        val image = ChatImage.fromJpeg(ByteArrayOutputStream().apply { ImageIO.write(source, "jpeg", this) }.toByteArray())
        val list = LazyListState()
        val decodes = AtomicInteger()
        val visible = mutableListOf<ImageBitmap?>()
        val scene = ImageComposeScene(400, 600, coroutineContext = Dispatchers.Unconfined) {
            MaterialTheme {
                ChatHistory(
                    state = list, newestUserMessageIndex = 88, messageCount = 90, recordReadingPosition = false,
                    saveReadingPosition = {}, jumpLabel = "Jump to latest", verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(90, key = { 89 - it }) { index ->
                        if (index == 2) {
                            val preview = loadChatThumbnail(image, 260) { photo, edge ->
                                decodes.incrementAndGet()
                                decodeChatThumbnail(photo, edge)
                            }
                            SideEffect { visible.add(preview.bitmap) }
                        }
                        Text("Fictional message $index", Modifier.height(48.dp))
                    }
                }
            }
        }
        fun draw() = repeat(3) { scene.render().close() }

        try {
            val thumbnail = withTimeout(3_000) {
                draw()
                while (visible.lastOrNull() == null) {
                    delay(10)
                    draw()
                }
                requireNotNull(visible.last())
            }
            assertEquals(384, thumbnail.width)
            assertEquals(192, thumbnail.height)
            assertEquals(1, decodes.get())

            list.requestScrollToItem(55)
            draw()
            assertTrue(list.layoutInfo.visibleItemsInfo.none { it.key == 87 })
            visible.clear()

            list.requestScrollToItem(0)
            draw()
            assertSame(thumbnail, visible.first())
            assertEquals(1, decodes.get())

            val full = requireNotNull(decodeChatImage(image))
            assertEquals(1536, full.width)
            assertEquals(768, full.height)
            assertNull(decodeChatThumbnail(ChatImage.fromJpeg(byteArrayOf(-1, -40, -1, -39)), chatThumbnailSampleLimit(64)))
        } finally {
            scene.close()
        }
    }
}
