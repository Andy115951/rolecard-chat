package app.nicecard.tavern.ui

import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import app.nicecard.tavern.MessageBlock

internal class MessageSearchReveal(val term: String) {
    var revealed = false

    fun matchIn(text: String): IntRange? = text.searchRange(term)
}

internal data class MessageSearchHit(val blockIndex: Int?, val range: IntRange)

internal fun locateMessageSearchHit(
    source: String,
    rendered: List<MessageBlock>,
    term: String,
): MessageSearchHit? {
    val rawMatch = source.searchRange(term) ?: return null
    var firstVisible: MessageSearchHit? = null
    var visibleMatches = 0
    for ((index, block) in rendered.withIndex()) {
        val text = when (block) {
            is MessageBlock.Text -> block.content
            is MessageBlock.CodeSnippet -> block.content
            MessageBlock.Divider -> continue
        }
        val match = text.searchRange(term) ?: continue
        if (firstVisible == null) firstVisible = MessageSearchHit(index, match)
        visibleMatches += text.searchCount(term, match.first)
    }
    // Source searches can match link destinations or punctuation that Markdown does not display.
    return firstVisible?.takeIf { visibleMatches == source.searchCount(term, rawMatch.first) }
        ?: MessageSearchHit(null, rawMatch)
}

private fun String.searchRange(term: String): IntRange? =
    term.takeIf(String::isNotEmpty)?.let {
        val offset = indexOf(it, ignoreCase = true)
        if (offset < 0) null else offset until offset + it.length
    }

private fun String.searchCount(term: String, first: Int): Int {
    var count = 1
    var offset = indexOf(term, first + term.length, ignoreCase = true)
    while (offset >= 0) {
        count++
        offset = indexOf(term, offset + term.length, ignoreCase = true)
    }
    return count
}

@Composable
internal fun SearchResultText(
    text: AnnotatedString,
    range: IntRange,
    search: MessageSearchReveal,
    style: TextStyle,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val highlighted = remember(text, range, colors) {
        AnnotatedString.Builder(text).apply {
            addStyle(SpanStyle(background = colors.tertiaryContainer, color = colors.onTertiaryContainer), range.first, range.last + 1)
        }.toAnnotatedString()
    }
    val requester = remember { BringIntoViewRequester() }
    var bounds by remember(search, range) { mutableStateOf<Rect?>(null) }
    val target = bounds
    LaunchedEffect(search, target) {
        if (target != null && !search.revealed) {
            requester.bringIntoView(target)
            search.revealed = true
        }
    }
    Text(
        highlighted,
        modifier = modifier.bringIntoViewRequester(requester),
        style = style,
        onTextLayout = { layout ->
            val line = layout.getLineForOffset(range.first)
            val first = layout.getBoundingBox(range.first)
            bounds = Rect(first.left, layout.getLineTop(line), first.right, layout.getLineBottom(line))
        },
    )
}
