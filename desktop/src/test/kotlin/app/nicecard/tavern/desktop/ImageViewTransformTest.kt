package app.nicecard.tavern.desktop

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import app.nicecard.tavern.ui.ImageViewTransform
import org.junit.Assert.assertEquals
import org.junit.Test

class ImageViewTransformTest {
    private val viewport = Size(400f, 300f)

    @Test
    fun keepsThePointUnderThePinchAndRecentersWhenZoomingBackToFit() {
        val zoomed = ImageViewTransform().adjust(viewport, viewport, zoom = 2f, pivot = Offset(300f, 225f))
        assertEquals(2f, zoomed.scale, 0f)
        assertEquals(Offset(-100f, -75f), zoomed.offset)
        assertEquals(ImageViewTransform(), zoomed.adjust(viewport, viewport, zoom = 0.25f))
    }

    @Test
    fun clampsZoomAndKeepsLetterboxedAxesCentered() {
        val portrait = Size(100f, 400f)
        val moved = ImageViewTransform().adjust(viewport, portrait, zoom = 10f, movement = Offset(1_000f, -1_000f))
        assertEquals(4f, moved.scale, 0f)
        assertEquals(Offset(0f, -450f), moved.offset)
        assertEquals(Offset(0f, -300f), moved.adjust(Size(600f, 200f), portrait).offset)
    }
}
