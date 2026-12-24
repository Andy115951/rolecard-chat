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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal enum class TavernSymbol { More, Settings, Filter, ArrowUp, Stop, Back, Search, Refresh, Continue, Close, Plus, ChevronDown, ChevronPrevious, ChevronNext, ArrowDown,
    Book, Bookmark, Person, Sliders, Check, Layers, Message, Import, Export, Group, Pin, Edit, Archive, Lock, Info, Paste, Link,
}

@Composable
internal fun TavernIcon(symbol: TavernSymbol, edge: Dp = 22.dp) {
    val color = LocalContentColor.current
    Canvas(Modifier.size(edge)) {
        val unit = size.width / 24
        fun line(x1: Int, y1: Int, x2: Int, y2: Int) {
            drawLine(color, Offset(x1 * unit, y1 * unit), Offset(x2 * unit, y2 * unit),
                strokeWidth = 2 * unit, cap = StrokeCap.Round)
        }
        when (symbol) {
            TavernSymbol.Book -> {
                for (side in listOf(-1, 1)) {
                    line(12, 6, 12 + side * 3, 4)
                    line(12 + side * 3, 4, 12 + side * 10, 4)
                    line(12 + side * 10, 4, 12 + side * 10, 18)
                    line(12 + side * 10, 18, 12 + side * 3, 18)
                    line(12 + side * 3, 18, 12, 20)
                }
                line(12, 6, 12, 20)
            }
            TavernSymbol.Bookmark -> {
                line(5, 4, 19, 4)
                line(5, 4, 5, 21)
                line(19, 4, 19, 21)
                line(5, 21, 12, 16)
                line(12, 16, 19, 21)
            }
            TavernSymbol.Person -> {
                drawCircle(color, 4 * unit, Offset(12 * unit, 7 * unit), style = Stroke(2 * unit))
                drawArc(color, 180f, 180f, false, Offset(4 * unit, 15 * unit), Size(16 * unit, 9 * unit),
                    style = Stroke(2 * unit, cap = StrokeCap.Round))
            }
            TavernSymbol.Sliders -> {
                for ((x, y) in listOf(5 to 15, 12 to 8, 19 to 13)) {
                    line(x, 3, x, y - 2)
                    line(x, y + 2, x, 21)
                    line(x - 2, y, x + 2, y)
                }
            }
            TavernSymbol.Check -> {
                line(4, 13, 9, 18)
                line(9, 18, 20, 6)
            }
            TavernSymbol.Layers -> {
                line(2, 8, 12, 3)
                line(12, 3, 22, 8)
                for (y in 8..16 step 4) {
                    line(2, y, 12, y + 5)
                    line(12, y + 5, 22, y)
                }
            }
            TavernSymbol.Group -> {
                drawCircle(color, 3.6f * unit, Offset(9 * unit, 7 * unit), style = Stroke(2 * unit))
                drawArc(color, 180f, 180f, false, Offset(2 * unit, 15 * unit), Size(14 * unit, 9 * unit),
                    style = Stroke(2 * unit, cap = StrokeCap.Round))
                drawArc(color, -70f, 140f, false, Offset(12 * unit, 4 * unit), Size(7 * unit, 7 * unit),
                    style = Stroke(2 * unit, cap = StrokeCap.Round))
                drawArc(color, -70f, 70f, false, Offset(11 * unit, 15 * unit), Size(11 * unit, 9 * unit),
                    style = Stroke(2 * unit, cap = StrokeCap.Round))
            }
            TavernSymbol.Edit -> {
                line(4, 16, 16, 4)
                line(16, 4, 20, 8)
                line(20, 8, 8, 20)
                line(8, 20, 3, 21)
                line(3, 21, 4, 16)
                line(13, 7, 17, 11)
            }
            TavernSymbol.Pin -> {
                line(7, 4, 17, 4)
                line(9, 4, 8, 11)
                line(15, 4, 16, 11)
                line(8, 11, 5, 15)
                line(16, 11, 19, 15)
                line(5, 15, 19, 15)
                line(12, 15, 12, 21)
            }
            TavernSymbol.Archive -> {
                drawRoundRect(color, Offset(3 * unit, 4 * unit), Size(18 * unit, 5 * unit),
                    CornerRadius(unit), style = Stroke(2 * unit))
                line(5, 9, 5, 20)
                line(19, 9, 19, 20)
                line(5, 20, 19, 20)
                line(10, 13, 14, 13)
            }
            TavernSymbol.Lock -> {
                drawRoundRect(color, Offset(4 * unit, 10 * unit), Size(16 * unit, 11 * unit),
                    CornerRadius(2 * unit), style = Stroke(2 * unit))
                drawArc(color, 180f, 180f, false, Offset(7 * unit, 3 * unit), Size(10 * unit, 12 * unit),
                    style = Stroke(2 * unit, cap = StrokeCap.Round))
                line(12, 15, 12, 17)
            }
            TavernSymbol.Info -> {
                drawCircle(color, 9 * unit, center, style = Stroke(2 * unit))
                drawCircle(color, 1.2f * unit, Offset(12 * unit, 8 * unit))
                line(12, 12, 12, 16)
            }
            TavernSymbol.Paste -> {
                drawRoundRect(color, Offset(5 * unit, 5 * unit), Size(14 * unit, 16 * unit),
                    CornerRadius(2 * unit), style = Stroke(2 * unit))
                drawRoundRect(color, Offset(8 * unit, 3 * unit), Size(8 * unit, 5 * unit), CornerRadius(unit))
                line(9, 13, 15, 13)
                line(9, 17, 13, 17)
            }
            TavernSymbol.Link -> rotate(-45f) {
                for (x in listOf(1, 14)) {
                    drawRoundRect(color, Offset(x * unit, 8 * unit), Size(9 * unit, 8 * unit),
                        CornerRadius(4 * unit), style = Stroke(2 * unit))
                }
                line(7, 12, 17, 12)
            }
            TavernSymbol.Import, TavernSymbol.Export -> {
                val down = symbol == TavernSymbol.Import
                val tip = if (down) 14 else 3
                val base = if (down) 9 else 8
                line(12, 3, 12, 14)
                line(7, base, 12, tip)
                line(17, base, 12, tip)
                line(3, 14, 3, 20)
                line(3, 20, 21, 20)
                line(21, 20, 21, 14)
            }
            TavernSymbol.Message -> {
                drawRoundRect(color, Offset(3 * unit, 4 * unit), Size(18 * unit, 14 * unit),
                    CornerRadius(3 * unit, 3 * unit), style = Stroke(2 * unit))
                line(5, 18, 4, 21)
                line(4, 21, 9, 18)
            }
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
