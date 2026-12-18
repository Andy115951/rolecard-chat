package app.nicecard.tavern

import org.commonmark.node.AbstractVisitor
import org.commonmark.node.Code
import org.commonmark.node.HardLineBreak
import org.commonmark.node.Image
import org.commonmark.node.Link
import org.commonmark.node.Node
import org.commonmark.node.SoftLineBreak
import org.commonmark.node.Text
import org.commonmark.renderer.NodeRenderer
import org.commonmark.renderer.html.AttributeProvider
import org.commonmark.renderer.html.HtmlRenderer
import org.commonmark.renderer.html.HtmlWriter
import java.io.OutputStream

internal object ChatHtmlExport {
    private val markdown = HtmlRenderer.builder()
        .escapeHtml(true)
        .sanitizeUrls(true)
        .attributeProviderFactory {
            AttributeProvider { node, _, attributes ->
                if (node is Link) {
                    val url = messageWebUrl(node.destination)
                    if (url == null) attributes.remove("href")
                    else {
                        attributes["href"] = url
                        attributes["rel"] = "noreferrer"
                    }
                }
            }
        }
        .nodeRendererFactory { context ->
            // Markdown images display their descriptions. Embedded chat attachments are written separately.
            object : NodeRenderer {
                override fun getNodeTypes(): Set<Class<out Node>> = setOf(Image::class.java)

                override fun render(node: Node) {
                    node.accept(object : AbstractVisitor() {
                        override fun visit(text: Text) = context.writer.text(text.literal)
                        override fun visit(code: Code) = context.writer.text(code.literal)
                        override fun visit(lineBreak: SoftLineBreak) = context.writer.text(" ")
                        override fun visit(lineBreak: HardLineBreak) = context.writer.text(" ")
                    })
                }
            }
        }
        .build()

    fun write(destination: OutputStream, backup: ChatBackup, labels: TranscriptExportLabels) {
        require(backup.turns.isNotEmpty())
        val names = TranscriptNames(backup, labels)
        destination.bufferedWriter(Charsets.UTF_8).use { output ->
            val html = HtmlWriter(output)
            html.raw("<!doctype html>\n")
            html.tag("html", mapOf("lang" to labels.language))
            html.raw(HEAD)
            html.tag("title")
            html.text(names.title)
            html.raw("</title>\n</head>\n<body><main><h1>")
            html.text(names.title)
            html.raw("</h1>\n")

            for (turn in backup.turns) {
                val role = if (turn.role == "user") "player" else "reply"
                html.tag("article", mapOf("class" to role))
                html.raw("<header>")
                html.text(names.speaker(turn))
                html.raw("</header>\n")
                for (picture in turn.images) {
                    html.tag("img", mapOf(
                        "src" to "data:image/jpeg;base64,${picture.base64}",
                        "alt" to labels.image,
                        "loading" to "lazy",
                    ), true)
                }
                if (turn.content.isNotEmpty()) {
                    val document = parseMessageMarkdown(turn.content)
                    if (document == null) {
                        html.raw("<p class=\"literal\">")
                        html.text(turn.content)
                        html.raw("</p>\n")
                    } else {
                        markdown.render(document, output)
                    }
                }
                html.raw("</article>\n")
            }
            html.raw("</main></body></html>\n")
        }
    }

    private val HEAD = """
        <head>
        <meta charset="utf-8">
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <meta name="referrer" content="no-referrer">
        <meta http-equiv="Content-Security-Policy" content="default-src 'none'; img-src data:; style-src 'unsafe-inline'; base-uri 'none'; form-action 'none'">
        <style>
          :root { color-scheme: light dark; --background: #faf7f2; --ink: #252322;
                  --card: #fff; --player: #f5ebef; --edge: #d6cccd; --link: #784460; }
          @media (prefers-color-scheme: dark) {
            :root { --background: #1f1b20; --ink: #f3eaf0; --card: #2a242b;
                    --player: #3c2937; --edge: #634e5d; --link: #ffbdde; }
          }
          * { box-sizing: border-box; }
          body { margin: 0; background: var(--background); color: var(--ink);
                 font: 1rem/1.65 system-ui, sans-serif; overflow-wrap: anywhere; }
          main { max-width: 72ch; margin: 0 auto; padding: 1.5rem 1rem; }
          h1 { font-size: clamp(1.6rem, 4vw, 2.2rem); line-height: 1.2; }
          article { background: var(--card); border: 1px solid var(--edge);
                    border-radius: .75rem; padding: 1rem; margin: 1rem 0; }
          article.player { background: var(--player); }
          article header { font-weight: 700; margin-bottom: .55rem; }
          article > :last-child { margin-bottom: 0; }
          article img { display: block; max-width: 100%; height: auto; border-radius: .4rem; margin: .75rem 0; }
          a { color: var(--link); }
          blockquote { margin: .8rem 0; padding-inline-start: .8rem; border-inline-start: .2rem solid var(--edge); }
          pre { overflow: auto; padding: .75rem; border: 1px solid var(--edge); border-radius: .4rem; }
          code { font-family: ui-monospace, monospace; }
          pre code { overflow-wrap: normal; }
          .literal { white-space: pre-wrap; }
          @media print {
            :root { --background: #fff; --ink: #222; --card: #fff;
                    --player: #fff; --edge: #ccc; --link: #222; }
            main { max-width: none; }
            pre { white-space: pre-wrap; }
            img { break-inside: avoid; }
          }
        </style>
    """.trimIndent() + "\n"
}
