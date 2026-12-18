package app.nicecard.tavern.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal val LocalTavernReduceMotion = compositionLocalOf { false }

@Composable
internal fun Modifier.screenEntrance(destination: Any): Modifier = entrance(destination, 5.dp, 140)

@Composable
internal fun Modifier.dialogEntrance(): Modifier = entrance(Unit, 3.dp, 110)

@Composable
private fun Modifier.entrance(destination: Any, distance: Dp, durationMillis: Int): Modifier {
    val reduced = LocalTavernReduceMotion.current
    val offset = remember(destination) { Animatable(if (reduced) 0f else 1f) }
    LaunchedEffect(offset, reduced) {
        if (reduced) {
            offset.snapTo(0f)
        } else if (offset.value != 0f) {
            offset.animateTo(0f, tween(durationMillis, easing = LinearOutSlowInEasing))
        }
    }
    // Read animation state in the layer, so messages, dialogs and input do not recompose per frame.
    return if (reduced) this else graphicsLayer { translationY = distance.toPx() * offset.value }
}
