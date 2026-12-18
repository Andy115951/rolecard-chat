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
import org.commonmark.parser.IncludeSourceSpans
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

private val messageParser = Parser.builder().maxOpenBlockParsers(64).maxInlineNesting(64)
    .includeSourceSpans(IncludeSourceSpans.BLOCKS).build()

// Old imports can contain messages larger than a typical model reply.
internal fun parseMessageMarkdown(text: String): Node? =
    if (text.length <= 128_000) messageParser.parse(text) else null

object MessageMarkdown {
    fun render(text: String): List<MessageBlock> = renderWithSource(text).blocks

    fun renderWithSource(text: String): RenderedMessage {
        val blocks = mutableListOf<MessageBlock>()
        val sourceLines = mutableListOf<List<MessageSourceLine>>()
        parseMessageMarkdown(text)?.children()?.forEach { appendBlock(it, blocks, sourceLines) }
        return if (blocks.isNotEmpty()) RenderedMessage(blocks, sourceLines)
        else RenderedMessage(listOf(MessageBlock.Text(text)), listOf(emptyList()))
    }

    private fun appendBlock(
        node: Node,
        blocks: MutableList<MessageBlock>,
        sourceLines: MutableList<List<MessageSourceLine>>,
        prefix: String = "",
    ) {
        val block = when (node) {
            is Paragraph, is Heading -> {
                val text = StringBuilder(prefix)
                val spans = mutableListOf<MessageSpan>()
                for (child in node.children()) appendInline(child, text, spans)
                MessageBlock.Text(text.toString(), spans, node is Heading).takeIf { text.isNotEmpty() }
            }
            is FencedCodeBlock -> MessageBlock.CodeSnippet(node.literal.removeSuffix("\n"))
            is IndentedCodeBlock -> MessageBlock.CodeSnippet(node.literal.removeSuffix("\n"))
            is HtmlBlock -> MessageBlock.Text(prefix + node.literal)
            is ThematicBreak -> MessageBlock.Divider
            else -> null
        }
        if (block != null) {
            blocks.add(block)
            sourceLines.add(node.renderedSourceLines())
        } else if (node is BlockQuote) {
            for (child in node.children()) appendBlock(child, blocks, sourceLines, "$prefix› ")
        } else if (node is BulletList || node is OrderedList) {
            val start = (node as? OrderedList)?.markerStartNumber?.toLong() ?: 1L
            for ((index, item) in node.children().withIndex()) {
                val label = if (node is BulletList) "• " else "${start + index}. "
                for ((childIndex, child) in item.children().withIndex()) {
                    val lead = if (childIndex == 0) label else " ".repeat(label.length)
                    appendBlock(child, blocks, sourceLines, prefix + lead)
                }
            }
        }
    }

    private fun Node.renderedSourceLines(): List<MessageSourceLine> {
        val spans = sourceSpans
        val first = spans.firstOrNull() ?: return emptyList()
        // The opening fence is not displayed. Empty source lines may have no span.
        val firstLine = first.lineIndex + if (this is FencedCodeBlock) 1 else 0
        return spans.mapNotNull { span ->
            val line = span.lineIndex - firstLine
            if (line < 0) null else MessageSourceLine(span.inputIndex until span.inputIndex + span.length, line)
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

data class RenderedMessage(val blocks: List<MessageBlock>, val sourceLines: List<List<MessageSourceLine>>)

data class MessageSourceLine(val inputRange: IntRange, val renderedLine: Int)

internal fun messageWebUrl(destination: String): String? {
    if (!destination.startsWith("https://", ignoreCase = true) &&
        !destination.startsWith("http://", ignoreCase = true)
    ) return null
    if (destination.any { it.isWhitespace() || it.isISOControl() || it == '\\' }) return null
    val url = destination.toHttpUrlOrNull() ?: return null
    if (url.encodedUsername.isNotEmpty() || url.encodedPassword.isNotEmpty()) return null
    return url.toUri().toASCIIString()
}
