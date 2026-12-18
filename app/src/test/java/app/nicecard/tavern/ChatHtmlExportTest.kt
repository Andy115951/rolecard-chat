package app.nicecard.tavern

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class ChatHtmlExportTest {
    @Test
    fun exportsSelectedTurnsAndEmbedsPlayerAndCharacterPictures() {
        val picture = requireNotNull(javaClass.getResourceAsStream("/fictional-color-card.jpg"))
            .use { ChatImage.fromJpeg(it.readBytes()) }
        val selected = "**Selected reply**\n\n> 星图 🌙\n\n1. First step\n2. Second step"
        val backup = ChatBackup(
            originalCard = null,
            turns = listOf(
                ChatTurn("user", "Look at this.", images = listOf(picture)),
                ChatTurn("assistant", selected, "Arden & Iona"),
                ChatTurn("assistant", "", images = listOf(picture)),
            ),
            alternatives = mapOf(1 to listOf(selected, "The unused reply")),
            title = "Fictional <Atlas>",
            userName = "Mira",
            memory = "A fictional memory note",
        )
        val html = export(backup, TranscriptExportLabels(image = "已添加的图片", language = "zh-CN"))
        assertTrue("<html lang=\"zh-CN\">" in html)
        assertTrue("<title>Fictional &lt;Atlas&gt;</title>" in html)
        assertTrue("<header>Mira</header>" in html)
        assertTrue("<header>Arden &amp; Iona</header>" in html)
        assertTrue("<strong>Selected reply</strong>" in html)
        assertTrue("<blockquote>" in html && "星图 🌙" in html)
        assertTrue("<ol>" in html && "<li>Second step</li>" in html)
        assertEquals(2, Regex("<img ").findAll(html).count())
        assertEquals(2, Regex("alt=\"已添加的图片\"").findAll(html).count())
        assertEquals(2, html.split("data:image/jpeg;base64," + picture.base64).size - 1)
        assertFalse("The unused reply" in html)
        assertFalse("A fictional memory note" in html)
        assertEquals("Moon _ Star.html", ChatExports.htmlFilename("Moon / Star"))
    }

    @Test
    fun exportsUntrustedMarkupAsTextAndNeverLoadsMarkdownImages() {
        val backup = ChatBackup(
            null,
            listOf(
                ChatTurn("user", "![Foreign *map*](https://example.invalid/outside.png)\n\n" +
                    "[web](https://example.invalid/) [relative](local.html) [internal](file:///map.jpg)\n\n" +
                    "<script>exhibit</script>\n\n~~~txt\nA fictional code sample"),
                ChatTurn("assistant", "Then I answered.", speakerName = "<Archivist>"),
            ),
        )
        val html = export(backup)
        assertTrue("default-src 'none'; img-src data:" in html)
        assertTrue("Foreign map" in html)
        assertFalse("outside.png" in html)
        assertTrue("href=\"https://example.invalid/\"" in html)
        assertFalse("href=\"local.html\"" in html)
        assertFalse("file:///map.jpg" in html)
        assertTrue("&lt;script&gt;exhibit&lt;/script&gt;" in html)
        assertFalse("<script>" in html)
        val codeEnd = html.indexOf("</code></pre>")
        val nextTurn = html.indexOf("<header>&lt;Archivist&gt;</header>")
        assertTrue(codeEnd >= 0 && nextTurn > codeEnd)
        assertTrue("Then I answered." in html)
    }

    private fun export(backup: ChatBackup, labels: TranscriptExportLabels = TranscriptExportLabels()): String {
        val output = ByteArrayOutputStream()
        ChatExports.write(output, backup, ChatExportFormat.Html, labels)
        return output.toString(Charsets.UTF_8.name())
    }
}
