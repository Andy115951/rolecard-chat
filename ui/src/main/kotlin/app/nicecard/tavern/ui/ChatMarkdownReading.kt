package app.nicecard.tavern.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.IntSize
import app.nicecard.tavern.MessageBlock
import app.nicecard.tavern.RenderedMessage
import kotlin.math.abs
import kotlin.math.roundToInt

internal val LocalChatMarkdownReading = staticCompositionLocalOf<ChatMarkdownReading?> { null }

internal data class MarkdownReadingAnchor(
    val key: Number,
    val sourceOffset: Int,
    val lineTop: Float,
    val viewportSize: IntSize,
)

internal data class MarkdownReadingAdjustment(val anchor: MarkdownReadingAnchor, val delta: Int)

internal class ReplyTextLayout(private val positioned: ((ReplyTextLayout) -> Unit)? = null) {
    var text: TextLayoutResult? = null
        private set
    var coordinates: LayoutCoordinates? = null
        private set
    val onTextLayout: (TextLayoutResult) -> Unit = { text = it }

    fun track(modifier: Modifier): Modifier = modifier.onGloballyPositioned {
        coordinates = it
        positioned?.invoke(this)
    }
}

internal class ChatMarkdownReading(private val list: LazyListState) {
    var viewport: LayoutCoordinates? = null
    var restoringSavedPosition = list.firstVisibleItemIndex != 0 || list.firstVisibleItemScrollOffset != 0
    private var active: MarkdownReadingAnchor? = null
    var adjustment by mutableStateOf<MarkdownReadingAdjustment?>(null)
        private set

    fun capture(key: Number, plain: ReplyTextLayout): MarkdownReadingAnchor? {
        if (restoringSavedPosition || !isReading(key)) return null
        val text = plain.text ?: return null
        val viewport = viewport?.takeIf { it.isAttached } ?: return null
        val origin = plain.coordinates?.takeIf { it.isAttached }?.positionInRoot()?.y ?: return null
        val viewportTop = viewport.positionInRoot().y
        val localTop = (viewportTop - origin).coerceAtLeast(0f)
        if (localTop >= text.size.height || origin >= viewportTop + viewport.size.height) return null
        var line = text.getLineForVerticalPosition(localTop)
        val source = text.layoutInput.text.text
        while (line + 1 < text.lineCount && source.substring(text.getLineStart(line), text.getLineEnd(line)).isBlank()) line++
        return MarkdownReadingAnchor(key, text.getLineStart(line), origin + text.getLineTop(line) - viewportTop, viewport.size)
    }

    fun begin(anchor: MarkdownReadingAnchor) { active = anchor }

    fun isFormatting(key: Any): Boolean = active?.key == key

    fun finish(anchor: MarkdownReadingAnchor) {
        if (active !== anchor) return
        active = null
        adjustment = null
    }

    fun measured(anchor: MarkdownReadingAnchor, offset: Int, target: ReplyTextLayout) {
        if (active !== anchor || adjustment != null) return
        val viewport = viewport?.takeIf { it.isAttached && it.size == anchor.viewportSize }
        if (viewport == null || !isReading(anchor.key)) {
            finish(anchor)
            return
        }
        val coordinates = target.coordinates?.takeIf { it.isAttached } ?: return
        val text = target.text ?: return
        val line = text.getLineForOffset(offset)
        val top = coordinates.positionInRoot().y + text.getLineTop(line) - viewport.positionInRoot().y
        adjustment = MarkdownReadingAdjustment(anchor, (anchor.lineTop - top).roundToInt())
    }

    private fun isReading(key: Number): Boolean = list.canScrollBackward && !list.isScrollInProgress &&
        list.layoutInfo.visibleItemsInfo.any { it.index == list.firstVisibleItemIndex && it.key == key }
}

internal data class MarkdownReadingTarget(val blockIndex: Int, val textOffset: Int)

internal fun RenderedMessage.readingTarget(source: String, sourceOffset: Int): MarkdownReadingTarget? {
    for ((blockIndex, lines) in sourceLines.withIndex()) {
        val sourceLine = lines.firstOrNull { sourceOffset <= it.inputRange.last } ?: continue
        val text = when (val block = blocks[blockIndex]) {
            is MessageBlock.Text -> block.content
            is MessageBlock.CodeSnippet -> block.content
            MessageBlock.Divider -> continue
        }
        if (text.isEmpty()) continue
        var start = 0
        repeat(sourceLine.renderedLine) {
            val newline = text.indexOf('\n', start)
            if (newline >= 0) start = newline + 1
        }
        val end = text.indexOf('\n', start).takeIf { it >= 0 } ?: text.length
        val rawLine = sourceLine.inputRange
        val column = (sourceOffset - rawLine.first).coerceIn(0, rawLine.last + 1 - rawLine.first)
        val line = text.substring(start, end)
        val original = source.substring(rawLine.first, rawLine.last + 1)
        val embedded = line.indexOf(original)
        if (embedded >= 0) return MarkdownReadingTarget(blockIndex, start + embedded + column)

        // A marker or emphasis can change a line's columns. Match the nearby visible word on that source line.
        val word = VisibleWord.find(original, column) ?: VisibleWord.findAll(original).lastOrNull()
        val match = word?.let {
            Regex(Regex.escape(it.value)).findAll(line).minByOrNull { hit -> abs(hit.range.first - column) }
        }
        return MarkdownReadingTarget(blockIndex, start + (match?.range?.first ?: column.coerceAtMost(line.length)))
    }
    return null
}

private val VisibleWord = Regex("[\\p{L}\\p{N}_]+")
