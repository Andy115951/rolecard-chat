package app.nicecard.tavern.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp

internal enum class TavernSymbol { More, Filter, ChevronUp, ArrowUp, Stop }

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
            TavernSymbol.Filter -> {
                line(4, 6, 20, 6)
                line(7, 12, 17, 12)
                line(10, 18, 14, 18)
            }
            TavernSymbol.ChevronUp -> {
                line(6, 15, 12, 9)
                line(12, 9, 18, 15)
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
