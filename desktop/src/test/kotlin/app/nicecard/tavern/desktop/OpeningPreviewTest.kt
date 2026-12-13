package app.nicecard.tavern.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import app.nicecard.tavern.ui.OpeningChoiceRow
import app.nicecard.tavern.ui.OpeningPreviewLabels
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalComposeUiApi::class)
class OpeningPreviewTest {
    @Test
    fun choosingALongOpeningOnlyAddsTheReadFullButtonToItsExcerpt() {
        val opening = (1..60).joinToString("\n\n") { "Fictional lantern $it illuminates the harbor." }
        var selected by mutableStateOf(false)
        var height = 0
        val scene = ImageComposeScene(350, 600, coroutineContext = Dispatchers.Unconfined) {
            MaterialTheme {
                Box(Modifier.onSizeChanged { height = it.height }) {
                    OpeningChoiceRow("Opening 1", opening, selected, enabled = true,
                        previewLabels = OpeningPreviewLabels("Read full opening", "Back"), select = {})
                }
            }
        }
        try {
            repeat(4) { scene.render().close() }
            val excerptHeight = height
            assertTrue(excerptHeight in 48..160)

            selected = true
            repeat(4) { scene.render().close() }
            assertTrue("Selected opening added ${height - excerptHeight}px", height - excerptHeight in 48..64)
        } finally {
            scene.close()
        }
    }
}
