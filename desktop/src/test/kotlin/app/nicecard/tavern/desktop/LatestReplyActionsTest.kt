package app.nicecard.tavern.desktop

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.platform.PlatformContext
import androidx.compose.ui.scene.CanvasLayersComposeScene
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsOwner
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import app.nicecard.tavern.ui.LatestReplyActions
import app.nicecard.tavern.ui.LatestReplyActionsLabels
import org.jetbrains.skia.Surface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(InternalComposeUiApi::class)
class LatestReplyActionsTest {
    @Test
    fun shortcutsStayReachableWithLargeTextAndOnlyRunTheirOwnActions() {
        lateinit var owner: SemanticsOwner
        val context = object : PlatformContext by PlatformContext.Empty {
            override val semanticsOwnerListener = object : PlatformContext.SemanticsOwnerListener {
                override fun onSemanticsOwnerAppended(semanticsOwner: SemanticsOwner) { owner = semanticsOwner }
                override fun onSemanticsOwnerRemoved(semanticsOwner: SemanticsOwner) = Unit
                override fun onSemanticsChange(semanticsOwner: SemanticsOwner) = Unit
                override fun onLayoutChange(semanticsOwner: SemanticsOwner, semanticsNodeId: Int) = Unit
            }
        }
        val labels = LatestReplyActionsLabels(
            "Extend this reply", "Regenerate reply", "Previous version", "Next version", "Reply versions", "1 / 3",
        )
        val clicks = mutableListOf<String>()
        var enabled by mutableStateOf(true)
        var dark by mutableStateOf(false)
        val scene = CanvasLayersComposeScene(density = Density(1f, 2f), size = IntSize(343, 240), platformContext = context)
        val surface = Surface.makeRasterN32Premul(640, 240)
        scene.setContent {
            MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme()) {
                LatestReplyActions(
                    selected = 0, count = 3, labels = labels, enabled = enabled,
                    continueReply = { clicks += "continue" }, regenerate = { clicks += "regenerate" },
                    switchReply = { clicks += "switch $it" }, openVersions = { clicks += "versions" },
                )
            }
        }
        fun button(label: String) = owner.getAllSemanticsNodes(mergingEnabled = true).single { node ->
            SemanticsActions.OnClick in node.config && (
                node.config.getOrNull(SemanticsProperties.ContentDescription)?.contains(label) == true ||
                    node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == label } == true
            )
        }
        fun tap(label: String) {
            val center = button(label).boundsInRoot.center
            scene.sendPointerEvent(PointerEventType.Press, center, type = PointerType.Touch)
            scene.sendPointerEvent(PointerEventType.Release, center, type = PointerType.Touch)
        }
        val names = listOf(labels.continueReply, labels.regenerate, labels.previous, labels.next, labels.versions)
        try {
            scene.render(surface.canvas.asComposeCanvas(), 0)
            for (name in names) {
                val bounds = button(name).boundsInRoot
                assertTrue(name, bounds.left >= 0 && bounds.right <= 343 && bounds.top >= 0 && bounds.bottom <= 240)
                assertTrue(name, bounds.width >= 48 && bounds.height >= 48)
            }
            assertEquals(labels.position, button(labels.versions).config[SemanticsProperties.StateDescription])
            val pagerBottom = listOf(labels.previous, labels.versions, labels.next).maxOf { button(it).boundsInRoot.bottom }
            assertTrue(button(labels.continueReply).boundsInRoot.top >= pagerBottom)
            assertTrue(button(labels.regenerate).boundsInRoot.top > button(labels.continueReply).boundsInRoot.bottom)
            assertTrue(SemanticsProperties.Disabled in button(labels.previous).config)
            tap(labels.previous)
            tap(labels.versions)
            tap(labels.continueReply)
            tap(labels.regenerate)
            tap(labels.next)
            assertEquals(listOf("versions", "continue", "regenerate", "switch 1"), clicks)

            dark = true
            enabled = false
            scene.size = IntSize(640, 240)
            scene.render(surface.canvas.asComposeCanvas(), 16_000_000L)
            assertTrue(names.all { SemanticsProperties.Disabled in button(it).config })
            assertEquals(button(labels.continueReply).boundsInRoot.top, button(labels.regenerate).boundsInRoot.top)
            tap(labels.versions)
            tap(labels.continueReply)
            assertEquals(4, clicks.size)
        } finally {
            scene.close()
            surface.close()
        }
    }
}
