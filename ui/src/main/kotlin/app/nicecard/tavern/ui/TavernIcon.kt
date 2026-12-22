package app.nicecard.tavern.ui

import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.IconButton
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp

internal enum class TavernSymbol { More, Settings, Filter, ArrowUp, Stop, Back, Search, Refresh, Continue, Close, Plus, ChevronDown, ChevronPrevious, ChevronNext, ArrowDown }

@Composable
internal fun TavernIcon(symbol: TavernSymbol) {
    val color = LocalContentColor.current
    Canvas(Modifier.size(22.dp)) {
        val unit = size.width / 24
        fun line(x1: Int, y1: Int, x2: Int, y2: Int) {
            drawLine(color, Offset(x1 * unit, y1 * unit), Offset(x2 * unit, y2 * unit),
                strokeWidth = 2 * unit, cap = StrokeCap.Round)
        }
        when (symbol) {
            TavernSymbol.More -> for (x in 5..19 step 7) {
                drawCircle(color, 1.55f * unit, Offset(x * unit, 12 * unit))
            }
            TavernSymbol.Settings -> {
                val center = Offset(12 * unit, 12 * unit)
                val outline = Stroke(2 * unit)
                drawCircle(color, 3 * unit, center, style = outline)
                drawCircle(color, 7 * unit, center, style = outline)
                for (angle in 0 until 360 step 45) {
                    rotate(angle.toFloat(), center) { line(12, 2, 12, 5) }
                }
            }
            TavernSymbol.Filter -> {
                line(4, 6, 20, 6)
                line(7, 12, 17, 12)
                line(10, 18, 14, 18)
            }
            TavernSymbol.Back -> {
                val start = if (layoutDirection == LayoutDirection.Rtl) 19 else 5
                val end = 24 - start
                line(start, 12, end, 12)
                line(start, 12, 12, 5)
                line(start, 12, 12, 19)
            }
            TavernSymbol.Search -> {
                drawCircle(color, 5.5f * unit, Offset(10 * unit, 10 * unit),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(2 * unit))
                line(14, 14, 20, 20)
            }
            TavernSymbol.Refresh -> {
                drawArc(color, 28f, 302f, false, Offset(5 * unit, 5 * unit),
                    Size(14 * unit, 14 * unit), style = androidx.compose.ui.graphics.drawscope.Stroke(2 * unit, cap = StrokeCap.Round))
                line(18, 3, 18, 8)
                line(18, 8, 13, 8)
            }
            TavernSymbol.Continue -> {
                line(6, 12, 18, 12)
                line(18, 12, 13, 7)
                line(18, 12, 13, 17)
            }
            TavernSymbol.Plus -> {
                line(5, 12, 19, 12)
                line(12, 5, 12, 19)
            }
            TavernSymbol.ChevronPrevious, TavernSymbol.ChevronNext -> {
                val isPrevious = symbol == TavernSymbol.ChevronPrevious
                val pointsLeft = isPrevious != (layoutDirection == LayoutDirection.Rtl)
                val tip = if (pointsLeft) 9 else 15
                val edge = 24 - tip
                line(edge, 6, tip, 12)
                line(tip, 12, edge, 18)
            }
            TavernSymbol.ChevronDown -> {
                line(6, 9, 12, 15)
                line(12, 15, 18, 9)
            }
            TavernSymbol.ArrowDown -> {
                line(12, 5, 12, 19)
                line(6, 13, 12, 19)
                line(12, 19, 18, 13)
            }
            TavernSymbol.Close -> {
                line(7, 7, 17, 17)
                line(17, 7, 7, 17)
            }
            TavernSymbol.ArrowUp -> {
                line(12, 19, 12, 5)
                line(6, 11, 12, 5)
                line(12, 5, 18, 11)
            }
            TavernSymbol.Stop -> drawRoundRect(
                color, topLeft = Offset(6 * unit, 6 * unit), size = Size(12 * unit, 12 * unit),
                cornerRadius = CornerRadius(2 * unit),
            )
        }
    }
}

@Composable
internal fun TavernIconButton(symbol: TavernSymbol, label: String, onClick: () -> Unit, enabled: Boolean = true) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(48.dp).semantics {
        contentDescription = label
    }) {
        TavernIcon(symbol)
    }
}
