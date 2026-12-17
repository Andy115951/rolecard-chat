package app.nicecard.tavern.ui

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.nicecard.tavern.ChatReadingPreferences
import app.nicecard.tavern.MessageBlock
import app.nicecard.tavern.MessageStyle
import app.nicecard.tavern.SavedMessageTranslation
import java.text.Bidi

data class MessageSpeechAction(val label: String, val perform: () -> Unit)

data class MessageLabels(
    val actions: String,
    val copy: String,
    val translate: String,
    val translatedTo: (String) -> String,
    val showOriginal: String,
    val quote: String,
    val bookmark: String,
    val removeBookmark: String,
    val bookmarked: String,
    val excludeFromContext: String,
    val includeInContext: String,
    val excludedFromContext: String,
    val addToMemory: String,
    val copyCode: String,
    val edit: String,
    val editReply: String,
    val branch: String,
    val regenerateInBranch: String,
    val replyVersions: String,
    val continueReply: String,
    val nextReply: String,
    val reuseSpeaker: String,
    val delete: String,
    val link: MessageLinkLabels,
    val addChapter: String,
    val editChapter: String,
    val searchSource: String,
)

@Composable
internal fun MessageBubble(
    speaker: String,
    content: String,
    own: Boolean,
    labels: MessageLabels,
    copy: ((String) -> Unit)? = null,
    edit: (() -> Unit)? = null,
    streaming: Boolean = false,
    searchResultLabel: String? = null,
    searchReveal: MessageSearchReveal? = null,
    branch: (() -> Unit)? = null,
    regenerateInBranch: (() -> Unit)? = null,
    replyVersions: (() -> Unit)? = null,
    replyVersionPosition: String? = null,
    continueReply: (() -> Unit)? = null,
    nextReply: (() -> Unit)? = null,
    reuseSpeaker: (() -> Unit)? = null,
    delete: (() -> Unit)? = null,
    addToMemory: (() -> Unit)? = null,
    quote: (() -> Unit)? = null,
    translate: (() -> Unit)? = null,
    bookmarked: Boolean = false,
    toggleBookmark: (() -> Unit)? = null,
    excludedFromContext: Boolean = false,
    toggleContextExclusion: (() -> Unit)? = null,
    attachment: (@Composable () -> Unit)? = null,
    speechAction: MessageSpeechAction? = null,
    chapterTitle: String? = null,
    openChapter: (() -> Unit)? = null,
    editChapter: (() -> Unit)? = null,
    translation: SavedMessageTranslation? = null,
    showOriginal: (() -> Unit)? = null,
    readingKey: Number? = null,
    showAvatar: Boolean = false,
    portrait: ImageBitmap? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val destination = remember(content) { mutableStateOf<String?>(null) }
    val chooseLink: (String) -> Unit = remember(destination) { { url -> destination.value = url } }
    val body = translation?.text ?: content
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (own) Alignment.End else Alignment.Start) {
        if (chapterTitle != null && openChapter != null) {
            TextButton(
                onClick = openChapter,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { heading() },
                contentPadding = PaddingValues(vertical = 8.dp),
            ) {
                Text(chapterTitle, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Text("›", Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.titleMedium)
            }
        } else if (chapterTitle != null) {
            Text(
                chapterTitle,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp).semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
                color = scheme.primary,
            )
        }
        Surface(
            modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth(if (own) 0.88f else 0.96f),
            shape = RoundedCornerShape(
                topStart = 20.dp, topEnd = 20.dp,
                bottomStart = if (own) 20.dp else 6.dp,
                bottomEnd = if (own) 6.dp else 20.dp,
            ),
            color = if (own) scheme.primaryContainer else scheme.surface,
            contentColor = if (own) scheme.onPrimaryContainer else scheme.onSurface,
            border = when {
                searchResultLabel != null -> BorderStroke(2.dp, scheme.primary)
                !own -> BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.6f))
                else -> null
            },
        ) {
            Column(Modifier.padding(start = 14.dp, end = 10.dp, top = 2.dp, bottom = 12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.heightIn(min = 30.dp),
                ) {
                    if (showAvatar) CharacterAvatar(speaker, portrait, 24.dp)
                    Text(
                        speaker,
                        modifier = Modifier.weight(1f).then(
                            if (searchResultLabel != null) Modifier.clearAndSetSemantics {
                                contentDescription = "$speaker · $searchResultLabel"
                            } else Modifier,
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (own) scheme.onPrimaryContainer else scheme.primary,
                    )
                    if (bookmarked) {
                        Text(
                            "★",
                            modifier = Modifier.padding(start = 4.dp).clearAndSetSemantics {
                                contentDescription = labels.bookmarked
                            },
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    if (replyVersionPosition != null) ReplyVersionPositionButton(
                        position = replyVersionPosition,
                        label = labels.replyVersions,
                        enabled = replyVersions != null,
                        onClick = { replyVersions?.invoke() },
                        modifier = Modifier.padding(start = 8.dp, end = 4.dp),
                    )
                    if (copy != null || edit != null || branch != null || continueReply != null ||
                        nextReply != null || reuseSpeaker != null || delete != null || replyVersions != null ||
                        addToMemory != null || quote != null || toggleBookmark != null || speechAction != null ||
                        toggleContextExclusion != null || translate != null || editChapter != null || regenerateInBranch != null
                    ) {
                        MessageActions(
                            labels, if (own) labels.edit else labels.editReply,
                            copy?.let { { it(content) } }, edit, branch, continueReply, nextReply, delete, addToMemory, quote,
                            bookmarkLabel = if (bookmarked) labels.removeBookmark else labels.bookmark,
                            toggleBookmark = toggleBookmark,
                            contextLabel = if (excludedFromContext) labels.includeInContext else labels.excludeFromContext,
                            toggleContextExclusion = toggleContextExclusion,
                            translate = translate,
                            reuseSpeaker = reuseSpeaker,
                            replyVersions = replyVersions,
                            regenerateInBranch = regenerateInBranch,
                            chapterLabel = if (chapterTitle == null) labels.addChapter else labels.editChapter,
                            editChapter = editChapter,
                            speechAction = speechAction,
                        )
                    }
                }
                if (excludedFromContext) {
                    Text(labels.excludedFromContext, style = MaterialTheme.typography.labelMedium)
                }
                if (translation != null && showOriginal != null) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            labels.translatedTo(translation.locale.translationLabel()),
                            style = MaterialTheme.typography.labelMedium,
                        )
                        TextButton(onClick = showOriginal, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(labels.showOriginal)
                        }
                    }
                }
                attachment?.invoke()
                if (streaming) {
                    StreamingMessageText(content)
                } else if (body.isNotEmpty()) {
                    SelectionContainer {
                        val reading = LocalReadingSettings.current?.preferences ?: ChatReadingPreferences()
                        if (own) {
                            val style = reading.style(MaterialTheme.typography.bodyLarge)
                            val match = remember(body, searchReveal) { searchReveal?.matchIn(body) }
                            if (match == null) Text(body, style = style)
                            else SearchResultText(AnnotatedString(body), match, requireNotNull(searchReveal), style)
                        } else {
                            FormattedReply(body, copy, labels.copyCode, chooseLink, reading, searchReveal, labels.searchSource, readingKey)
                        }
                    }
                }
            }
        }
    }
    destination.value?.let { url ->
        MessageLinkDialog(url, labels.link, close = { destination.value = null })
    }
}

private const val STREAMING_TEXT_SECTION_CHARS = 2_048
private const val STREAMING_WRAP_SECTION_CHARS = 4_096

@Composable
internal fun StreamingMessageText(content: String, modifier: Modifier = Modifier) {
    val reading = LocalReadingSettings.current?.preferences ?: ChatReadingPreferences()
    val style = reading.style(MaterialTheme.typography.bodyLarge)
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    var width by remember { mutableIntStateOf(0) }
    val layout = remember(width, density, direction, style) { StreamingTextSections() }
    var layoutRevision by remember(layout) { mutableIntStateOf(0) }
    val sections = remember(layout, content, layoutRevision) { layout.update(content) }
    Column(modifier.fillMaxWidth().onSizeChanged { width = it.width }) {
        sections.forEachIndexed { index, section ->
            if (index == sections.lastIndex && section.length >= STREAMING_WRAP_SECTION_CHARS && width > 0) {
                Text(section, style = style, onTextLayout = { measured ->
                    if (measured.layoutInput.constraints.maxWidth == width && layout.freezeWrappedPrefix(content, measured)) {
                        layoutRevision++
                    }
                })
            } else {
                Text(section, style = style)
            }
        }
    }
}

/** Preserve completed text sections while the live reply grows. */
internal class StreamingTextSections {
    private val completed = mutableListOf<String>()
    private var previous = ""
    private var tailStart = 0

    fun update(content: String): List<String> {
        val appending = content.startsWith(previous)
        if (!appending) {
            completed.clear()
            tailStart = 0
        }
        // The previous snapshot had no eligible break left. A split CRLF ends in the new text.
        val newTextStart = if (appending) previous.length else 0
        while (true) {
            val newline = content.indexOf('\n', maxOf(tailStart + STREAMING_TEXT_SECTION_CHARS, newTextStart))
            if (newline < 0) break
            val end = if (content[newline - 1] == '\r') newline - 1 else newline
            completed.add(content.substring(tailStart, end))
            tailStart = newline + 1
        }
        previous = content
        return if (tailStart == 0) listOf(content) else completed + content.substring(tailStart)
    }

    fun freezeWrappedPrefix(content: String, measured: TextLayoutResult): Boolean {
        val tail = measured.layoutInput.text.text
        val style = measured.layoutInput.style
        if (previous !== content || tail.length != content.length - tailStart ||
            tail.length < STREAMING_WRAP_SECTION_CHARS || '\n' in tail || measured.lineCount < 3 ||
            style.lineBreak !in listOf(LineBreak.Simple, LineBreak.Unspecified) ||
            style.hyphens == Hyphens.Auto || style.textAlign == TextAlign.Justify ||
            measured.getParagraphDirection(0) != ResolvedTextDirection.Ltr ||
            Bidi.requiresBidi(tail.toCharArray(), 0, tail.length)
        ) return false
        val line = minOf(
            measured.getLineForOffset(tail.length - STREAMING_TEXT_SECTION_CHARS),
            measured.lineCount - 2,
        )
        if (line <= 0) return false
        val next = measured.getLineStart(line)
        val end = measured.getLineEnd(line - 1, visibleEnd = true)
        // Keep consecutive, naturally wrapped lines. Discretionary hyphens and indented continuation lines
        // need the original paragraph so their position and rendered punctuation stay intact.
        if (end < STREAMING_TEXT_SECTION_CHARS || next !in 1 until tail.length ||
            tail[next].isWhitespace() || '\u00AD' in tail
        ) return false
        completed.add(tail.substring(0, end))
        tailStart += next
        return true
    }
}

@Composable
private fun MessageActions(
    labels: MessageLabels,
    editLabel: String,
    copy: (() -> Unit)?,
    edit: (() -> Unit)?,
    branch: (() -> Unit)?,
    continueReply: (() -> Unit)?,
    nextReply: (() -> Unit)?,
    delete: (() -> Unit)?,
    addToMemory: (() -> Unit)?,
    quote: (() -> Unit)?,
    bookmarkLabel: String,
    toggleBookmark: (() -> Unit)?,
    contextLabel: String,
    toggleContextExclusion: (() -> Unit)?,
    translate: (() -> Unit)?,
    reuseSpeaker: (() -> Unit)?,
    replyVersions: (() -> Unit)?,
    regenerateInBranch: (() -> Unit)?,
    speechAction: MessageSpeechAction?,
    chapterLabel: String,
    editChapter: (() -> Unit)?,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(
            onClick = { open = true },
            modifier = Modifier.size(40.dp).semantics { contentDescription = labels.actions },
        ) {
            TavernIcon(TavernSymbol.More)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (speechAction != null) DropdownMenuItem(
                text = { Text(speechAction.label) },
                onClick = { open = false; speechAction.perform() },
            )
            if (copy != null) DropdownMenuItem(
                text = { Text(labels.copy) },
                onClick = { open = false; copy() },
            )
            if (translate != null) DropdownMenuItem(
                text = { Text(labels.translate) },
                onClick = { open = false; translate() },
            )
            if (quote != null) DropdownMenuItem(
                text = { Text(labels.quote) },
                onClick = { open = false; quote() },
            )
            if (toggleBookmark != null) DropdownMenuItem(
                text = { Text(bookmarkLabel) },
                onClick = { open = false; toggleBookmark() },
            )
            if (editChapter != null) DropdownMenuItem(
                text = { Text(chapterLabel) },
                onClick = { open = false; editChapter() },
            )
            if (toggleContextExclusion != null) DropdownMenuItem(
                text = { Text(contextLabel) },
                onClick = { open = false; toggleContextExclusion() },
            )
            if (addToMemory != null) DropdownMenuItem(
                text = { Text(labels.addToMemory) },
                onClick = { open = false; addToMemory() },
            )
            if (edit != null) DropdownMenuItem(
                text = { Text(editLabel) },
                onClick = { open = false; edit() },
            )
            if (replyVersions != null) DropdownMenuItem(
                text = { Text(labels.replyVersions) },
                onClick = { open = false; replyVersions() },
            )
            if (continueReply != null) DropdownMenuItem(
                text = { Text(labels.continueReply) },
                onClick = {
                    open = false
                    continueReply()
                },
            )
            if (nextReply != null) DropdownMenuItem(
                text = { Text(labels.nextReply) },
                onClick = {
                    open = false
                    nextReply()
                },
            )
            if (reuseSpeaker != null) DropdownMenuItem(
                text = { Text(labels.reuseSpeaker) },
                onClick = {
                    open = false
                    reuseSpeaker()
                },
            )
            if (branch != null) DropdownMenuItem(
                text = { Text(labels.branch) },
                onClick = {
                    open = false
                    branch()
                },
            )
            if (regenerateInBranch != null) DropdownMenuItem(
                text = { Text(labels.regenerateInBranch) },
                onClick = {
                    open = false
                    regenerateInBranch()
                },
            )
            if (delete != null) {
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text(labels.delete, color = MaterialTheme.colorScheme.error) },
                    onClick = { open = false; delete() },
                )
            }
        }
    }
}

@Composable
internal fun FormattedReply(
    content: String,
    copy: ((String) -> Unit)? = null,
    copyLabel: String = "",
    chooseLink: ((String) -> Unit)? = null,
    reading: ChatReadingPreferences = ChatReadingPreferences(),
    searchReveal: MessageSearchReveal? = null,
    searchSource: String = "",
    readingKey: Number? = null,
) {
    val formatted = rememberRenderedMessage(content)
    val markdownReading = LocalChatMarkdownReading.current.takeIf { readingKey != null && searchReveal == null }
    val plain = remember(content, markdownReading) { markdownReading?.let { ReplyTextLayout() } }
    if (formatted == null) {
        Text(
            content, style = reading.style(MaterialTheme.typography.bodyLarge),
            modifier = plain?.track(Modifier) ?: Modifier,
            onTextLayout = plain?.onTextLayout,
        )
        return
    }
    val blocks = formatted.blocks
    val target = remember(blocks, content, searchReveal) {
        searchReveal?.let { locateMessageSearchHit(content, blocks, it.term) }
    }
    if (target != null && target.blockIndex == null && searchReveal != null) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(searchSource, style = MaterialTheme.typography.labelMedium)
            SearchResultText(
                AnnotatedString(content), target.range, searchReveal, reading.style(MaterialTheme.typography.bodyLarge),
            )
        }
        return
    }
    val readingAnchor = remember(content, formatted, plain, readingKey) {
        if (plain != null && readingKey != null) markdownReading?.capture(readingKey, plain) else null
    }
    val readingTarget = remember(content, formatted, readingAnchor) {
        readingAnchor?.let { formatted.readingTarget(content, it.sourceOffset) }
    }
    val anchorLayout = remember(readingAnchor, readingTarget, markdownReading) {
        if (readingAnchor != null && readingTarget != null && markdownReading != null) {
            ReplyTextLayout { markdownReading.measured(readingAnchor, readingTarget.textOffset, it) }
        } else null
    }
    if (readingAnchor != null && anchorLayout != null && markdownReading != null) {
        DisposableEffect(markdownReading, readingAnchor) {
            markdownReading.begin(readingAnchor)
            onDispose { markdownReading.finish(readingAnchor) }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((index, block) in blocks.withIndex()) {
            val match = target?.takeIf { it.blockIndex == index }?.range
            val measured = anchorLayout.takeIf { readingTarget?.blockIndex == index }
            val position = measured?.track(Modifier) ?: Modifier
            when (block) {
                is MessageBlock.Text -> StyledMessageText(block, chooseLink, reading, match, searchReveal, position, measured?.onTextLayout)
                is MessageBlock.CodeSnippet -> Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        if (copy != null) TextButton(
                            onClick = { copy(block.content) },
                            modifier = Modifier.align(Alignment.End),
                        ) { Text(copyLabel) }
                        val style = reading.style(MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace))
                        val code = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp)
                        if (match == null || searchReveal == null) {
                            Text(block.content, modifier = code.then(position), style = style, onTextLayout = measured?.onTextLayout)
                        } else SearchResultText(AnnotatedString(block.content), match, searchReveal, style, code)
                    }
                }
                MessageBlock.Divider -> HorizontalDivider()
            }
        }
    }
}

@Composable
private fun StyledMessageText(
    block: MessageBlock.Text,
    chooseLink: ((String) -> Unit)?,
    reading: ChatReadingPreferences,
    match: IntRange?,
    searchReveal: MessageSearchReveal?,
    modifier: Modifier,
    measureText: ((TextLayoutResult) -> Unit)?,
) {
    val scheme = MaterialTheme.colorScheme
    val text = remember(block, scheme, chooseLink) {
        val linkStyles = TextLinkStyles(
            style = SpanStyle(color = scheme.primary, textDecoration = TextDecoration.Underline),
            focusedStyle = SpanStyle(color = scheme.onSecondaryContainer, background = scheme.secondaryContainer),
        )
        buildAnnotatedString {
            append(block.content)
            for (span in block.spans) {
                val style = when (val style = span.style) {
                    MessageStyle.Strong -> SpanStyle(fontWeight = FontWeight.Bold)
                    MessageStyle.Emphasis -> SpanStyle(fontStyle = FontStyle.Italic)
                    MessageStyle.Code -> SpanStyle(fontFamily = FontFamily.Monospace, background = scheme.surfaceVariant)
                    is MessageStyle.Link -> {
                        if (chooseLink != null) addLink(
                            LinkAnnotation.Url(style.url, linkStyles) { chooseLink(style.url) },
                            span.start,
                            span.end,
                        )
                        continue
                    }
                }
                addStyle(style, span.start, span.end)
            }
        }
    }
    val style = if (block.heading) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge
    if (match == null || searchReveal == null) {
        Text(text, modifier = modifier, style = reading.style(style), onTextLayout = measureText ?: {})
    } else SearchResultText(text, match, searchReveal, reading.style(style))
}
