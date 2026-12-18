package app.nicecard.tavern

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageMarkdownTest {
    @Test
    fun rendersHeadingsNestedStylesAndCodeWithoutSyntaxMarkers() {
        val source = "# First map\n\n**Quiet *steps*** and `map.txt`.\n\n" +
            "```text\nturn left\n  check the lamp\n```"
        val blocks = MessageMarkdown.render(source)
        assertEquals(MessageBlock.Text("First map", heading = true), blocks.first())
        val paragraph = blocks[1] as MessageBlock.Text
        assertEquals("Quiet steps and map.txt.", paragraph.content)
        val spans = paragraph.spans.associate { it.style to paragraph.content.substring(it.start, it.end) }
        assertEquals("Quiet steps", spans[MessageStyle.Strong])
        assertEquals("steps", spans[MessageStyle.Emphasis])
        assertEquals("map.txt", spans[MessageStyle.Code])
        assertEquals(MessageBlock.CodeSnippet("turn left\n  check the lamp"), blocks.last())
    }

    @Test
    fun keepsReadableListQuoteAndAttachmentLabels() {
        val blocks = MessageMarkdown.render(
            "3. Open the atlas\n4. Ask for help\n\n> Keep the lamp lit\n\n" +
                "[Atlas](https://example.test/atlas) ![Lamp](https://example.test/lamp.png)",
        ).map { (it as MessageBlock.Text).content }
        assertEquals(listOf("3. Open the atlas", "4. Ask for help", "› Keep the lamp lit", "Atlas Lamp"), blocks)
    }

    @Test
    fun attachesWebDestinationsToOnlyTheirLabels() {
        val block = MessageMarkdown.render(
            "See [**Atlas**][map] and <http://example.test/guide>.\n\n" +
                "[map]: HTTPS://EXAMPLE.TEST/atlas?q=map%20room#north",
        ).single() as MessageBlock.Text
        val links = block.spans.mapNotNull { span ->
            (span.style as? MessageStyle.Link)?.let { block.content.substring(span.start, span.end) to it.url }
        }
        assertEquals(
            listOf(
                "Atlas" to "https://example.test/atlas?q=map%20room#north",
                "http://example.test/guide" to "http://example.test/guide",
            ),
            links,
        )
        assertTrue(block.spans.any { it.style == MessageStyle.Strong })
    }

    @Test
    fun leavesAttachmentsAndUnsupportedDestinationsAsText() {
        val block = MessageMarkdown.render(
            "[Run](javascript:noop) [File](file:///example) [Relative](/guide) [Mail](mailto:example@example.test) " +
                "[Login](https://example.test@example.org/) [Empty](https://) " +
                "![Lamp](https://example.test/lamp.png) `[Map](https://example.test/map)`",
        ).single() as MessageBlock.Text
        assertEquals("Run File Relative Mail Login Empty Lamp [Map](https://example.test/map)", block.content)
        assertEquals(listOf(MessageStyle.Code), block.spans.map { it.style })
    }

    @Test
    fun leavesHtmlLiteralAndPreservesAnOversizedImportAsPlainText() {
        val html = "<span>tag</span>"
        assertEquals(MessageBlock.Text(html), MessageMarkdown.render(html).single())
        val long = "*".repeat(128_001)
        assertEquals(listOf(MessageBlock.Text(long)), MessageMarkdown.render(long))
        assertTrue(MessageMarkdown.render("<img src=\"https://example.test/raw.png\">").single() is MessageBlock.Text)
    }
}
