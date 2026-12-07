package app.nicecard.tavern

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.commonmark.node.BlockQuote
import org.commonmark.node.BulletList
import org.commonmark.node.Code
import org.commonmark.node.Emphasis
import org.commonmark.node.FencedCodeBlock
import org.commonmark.node.HardLineBreak
import org.commonmark.node.Heading
import org.commonmark.node.HtmlBlock
import org.commonmark.node.HtmlInline
import org.commonmark.node.IndentedCodeBlock
import org.commonmark.node.Link
import org.commonmark.node.Node
import org.commonmark.node.OrderedList
import org.commonmark.node.Paragraph
import org.commonmark.node.SoftLineBreak
import org.commonmark.node.StrongEmphasis
import org.commonmark.node.ThematicBreak
import org.commonmark.parser.Parser
import org.commonmark.node.Text as MarkdownText

sealed interface MessageStyle {
    data object Strong : MessageStyle
    data object Emphasis : MessageStyle
    data object Code : MessageStyle
    data class Link(val url: String) : MessageStyle
}

data class MessageSpan(val start: Int, val end: Int, val style: MessageStyle)

sealed interface MessageBlock {
    data class Text(val content: String, val spans: List<MessageSpan> = emptyList(), val heading: Boolean = false) : MessageBlock
    data class CodeSnippet(val content: String) : MessageBlock
    data object Divider : MessageBlock
}

private val messageParser = Parser.builder().maxOpenBlockParsers(64).maxInlineNesting(64).build()

// Old imports can contain messages larger than a typical model reply.
internal fun parseMessageMarkdown(text: String): Node? =
    if (text.length <= 128_000) messageParser.parse(text) else null

object MessageMarkdown {
    fun render(text: String): List<MessageBlock> {
        val document = parseMessageMarkdown(text) ?: return listOf(MessageBlock.Text(text))
        val blocks = buildList {
            for (node in document.children()) appendBlock(node)
        }
        return blocks.ifEmpty { listOf(MessageBlock.Text(text)) }
    }

    private fun MutableList<MessageBlock>.appendBlock(node: Node, prefix: String = "") {
        when (node) {
            is Paragraph, is Heading -> {
                val text = StringBuilder(prefix)
                val spans = mutableListOf<MessageSpan>()
                for (child in node.children()) appendInline(child, text, spans)
                if (text.isNotEmpty()) add(MessageBlock.Text(text.toString(), spans, node is Heading))
            }
            is FencedCodeBlock -> add(MessageBlock.CodeSnippet(node.literal.removeSuffix("\n")))
            is IndentedCodeBlock -> add(MessageBlock.CodeSnippet(node.literal.removeSuffix("\n")))
            is HtmlBlock -> add(MessageBlock.Text(prefix + node.literal))
            is BlockQuote -> for (child in node.children()) appendBlock(child, "$prefix› ")
            is BulletList -> appendList(node, prefix) { "• " }
            is OrderedList -> appendList(node, prefix) { index -> "${(node.markerStartNumber ?: 1).toLong() + index}. " }
            is ThematicBreak -> add(MessageBlock.Divider)
        }
    }

    private fun MutableList<MessageBlock>.appendList(list: Node, prefix: String, marker: (Int) -> String) {
        for ((index, item) in list.children().withIndex()) {
            val label = marker(index)
            for ((childIndex, child) in item.children().withIndex()) {
                val lead = if (childIndex == 0) label else " ".repeat(label.length)
                appendBlock(child, prefix + lead)
            }
        }
    }

    private fun appendInline(node: Node, text: StringBuilder, spans: MutableList<MessageSpan>) {
        val start = text.length
        when (node) {
            is MarkdownText -> text.append(node.literal)
            is Code -> text.append(node.literal)
            is HtmlInline -> text.append(node.literal)
            is SoftLineBreak, is HardLineBreak -> text.append('\n')
            else -> for (child in node.children()) appendInline(child, text, spans)
        }
        val style = when (node) {
            is StrongEmphasis -> MessageStyle.Strong
            is Emphasis -> MessageStyle.Emphasis
            is Code -> MessageStyle.Code
            is Link -> messageWebUrl(node.destination)?.let { MessageStyle.Link(it) }
            else -> null
        }
        if (style != null && text.length > start) spans += MessageSpan(start, text.length, style)
    }

    private fun Node.children(): Sequence<Node> = generateSequence(firstChild) { it.next }
}

internal fun messageWebUrl(destination: String): String? {
    if (!destination.startsWith("https://", ignoreCase = true) &&
        !destination.startsWith("http://", ignoreCase = true)
    ) return null
    if (destination.any { it.isWhitespace() || it.isISOControl() || it == '\\' }) return null
    val url = destination.toHttpUrlOrNull() ?: return null
    if (url.encodedUsername.isNotEmpty() || url.encodedPassword.isNotEmpty()) return null
    return url.toUri().toASCIIString()
}
