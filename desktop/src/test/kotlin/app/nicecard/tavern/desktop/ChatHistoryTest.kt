package app.nicecard.tavern.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.nicecard.tavern.ChatReadingPosition
import app.nicecard.tavern.ui.ChatHistory
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalComposeUiApi::class)
class ChatHistoryTest {
    @Test
    fun startingAReplyReturnsToLatestAndLaterUpdatesPreserveTheReadingPosition() {
        val list = LazyListState(firstVisibleItemIndex = 20)
        var partial by mutableStateOf<String?>(null)
        var messageCount by mutableStateOf(50)
        var savedPosition: ChatReadingPosition? = null
        val scene = ImageComposeScene(400, 600, coroutineContext = Dispatchers.Unconfined) {
            val count = messageCount
            MaterialTheme {
                ChatHistory(
                    state = list,
                    sendingOrReplying = partial != null,
                    messageCount = count,
                    recordReadingPosition = true,
                    saveReadingPosition = { savedPosition = it },
                    jumpLabel = "Jump to latest",
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    partial?.let { reply ->
                        item(key = "stream") { Text(reply) }
                    }
                    items(count, key = { count - it - 1 }) { reversedIndex ->
                        Text("Message ${count - reversedIndex}", Modifier.height(48.dp))
                    }
                }
            }
        }
        fun draw() {
            repeat(3) { scene.render().close() }
        }
        fun firstVisibleMessage() =
            list.layoutInfo.visibleItemsInfo.first { it.index == list.firstVisibleItemIndex }.key

        try {
            draw()
            assertEquals(20, list.firstVisibleItemIndex)
            partial = "A reply begins."
            draw()
            assertEquals(0, list.firstVisibleItemIndex)

            list.requestScrollToItem(18, 12)
            draw()
            val readingPosition = firstVisibleMessage()
            assertEquals(ChatReadingPosition((readingPosition as Int).toLong(), 12, messageCount), savedPosition)
            partial = "A reply begins.\nMore text arrives.\nThe streamed reply grows."
            draw()
            assertEquals(readingPosition, firstVisibleMessage())
            assertEquals(12, list.firstVisibleItemScrollOffset)

            messageCount++
            partial = null
            draw()
            assertEquals(readingPosition, firstVisibleMessage())
            assertEquals(12, list.firstVisibleItemScrollOffset)
            assertEquals(ChatReadingPosition((readingPosition as Int).toLong(), 12, messageCount), savedPosition)

            list.requestScrollToItem(0)
            partial = "Another reply begins."
            draw()
            assertFalse(list.canScrollBackward)
            messageCount++
            partial = null
            draw()
            assertFalse(list.canScrollBackward)
            assertNull(savedPosition)
        } finally {
            scene.close()
        }
    }
}
