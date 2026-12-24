package app.nicecard.tavern.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.nicecard.tavern.ChatReadingPosition
import app.nicecard.tavern.ConnectionProfiles
import app.nicecard.tavern.MessageBlock
import app.nicecard.tavern.MessageMarkdown
import app.nicecard.tavern.ModelConnection
import app.nicecard.tavern.RenderedMessage
import app.nicecard.tavern.ui.ChatComposer
import app.nicecard.tavern.ui.ChatHeaderIdentity
import app.nicecard.tavern.ui.ChatHistory
import app.nicecard.tavern.ui.ChatMarkdownCache
import app.nicecard.tavern.ui.ChatModelLabels
import app.nicecard.tavern.ui.SavedModelSearchLabels
import app.nicecard.tavern.ui.ChatModelPicker
import app.nicecard.tavern.ui.DraftEditorLabels
import app.nicecard.tavern.ui.StreamingMessageText
import app.nicecard.tavern.ui.StreamingReplyKey
import app.nicecard.tavern.ui.captureReadingPosition
import app.nicecard.tavern.ui.rememberChatDisplayState
import app.nicecard.tavern.ui.locateMessageSearchHit
import app.nicecard.tavern.ui.MarkdownReadingTarget
import app.nicecard.tavern.ui.readingTarget
import app.nicecard.tavern.ui.rememberRenderedMessage
import app.nicecard.tavern.ui.StreamingTextSections
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalComposeUiApi::class)
class ChatHistoryTest {
    @Test
    fun compactChatMakesRoomForHistoryAtLargeTextSizes() {
        var compact by mutableStateOf(false)
        var headerHeight = 0
        var historyHeight = 0
        val longModel = requireNotNull(ModelConnection.parse(
            "http://127.0.0.1:11434/v1",
            "fictional-lab/storytelling-model-with-a-deliberately-long-name",
            "",
        ))
        val scene = ImageComposeScene(
            640, 375, density = Density(1f, 2f), coroutineContext = Dispatchers.Unconfined,
        ) {
            MaterialTheme {
                Column(Modifier.fillMaxSize()) {
                    ChatHeaderIdentity(
                        title = "Fictional tower archive with a deliberately long title",
                        titleStyle = MaterialTheme.typography.headlineSmall,
                        compactHeight = compact,
                        modifier = Modifier.fillMaxWidth().onSizeChanged { headerHeight = it.height },
                    ) { pickerModifier ->
                        ChatModelPicker(
                            profiles = ConnectionProfiles(listOf(longModel)),
                            modelOverride = null,
                            labels = ChatModelLabels(
                                settings = "Model connection",
                                shortSettings = "Model",
                                onlyThisChat = "Only for this chat",
                                setDefault = "Set as default model",
                                defaultScope = "Applies to new chats and chats that follow the default.",
                                settingsForChat = "Chat model",
                                followDefault = "Use default",
                                current = "Current",
                                unavailable = "Unavailable",
                            ),
                            searchLabels = SavedModelSearchLabels("Saved models", "Search saved models", "Clear", "No matches", "Close"),
                            enabled = true, connectionName = { it.model }, select = {},
                            openSettings = {}, openChatSettings = {}, modifier = pickerModifier,
                        )
                    }
                    Box(Modifier.weight(1f).fillMaxWidth().onSizeChanged { historyHeight = it.height })
                    ChatComposer(
                        draft = "A fictional draft.\nA second line.\nA third line.\nA fourth line.",
                        changeDraft = {}, generating = false, working = false, fieldLabel = "Message",
                        lengthWarning = "Draft too long", actionLabel = "Send", onAction = {},
                        optionsLabel = "Send options", addWithoutReplyLabel = "Add without reply", addWithoutReply = {},
                        draftEditorLabels = DraftEditorLabels(
                            expand = "Expand draft", title = "Edit draft", field = "Message",
                            lengthWarning = "Draft too long", save = "Save draft", send = "Send", cancel = "Cancel",
                            discardTitle = "Discard draft changes?", discardMessage = "Your earlier draft will be kept.",
                            discard = "Discard changes", keepEditing = "Keep editing",
                        ),
                        draftReplyLabel = "Draft my reply", draftReply = null,
                        maxVisibleLines = if (compact) 2 else 4,
                    )
                }
            }
        }
        try {
            scene.render().close()
            val regularHeaderHeight = headerHeight
            val regularHistoryHeight = historyHeight
            compact = true
            repeat(3) { scene.render().close() }
            assertTrue("Title and model should fit in one short row", headerHeight < regularHeaderHeight)
            assertTrue("A compact chat should leave room for a message", historyHeight >= 96)
            assertTrue("Compacting the chat should reclaim history space", historyHeight > regularHistoryHeight)
        } finally {
            scene.close()
        }
    }

    @Test
    fun returningToARenderedReplyUsesItsFormattingImmediately() = runBlocking {
        val list = LazyListState()
        var reply by mutableStateOf("# The fictional atlas")
        val seen = mutableListOf<List<MessageBlock>>()
        val scene = ImageComposeScene(400, 600, coroutineContext = Dispatchers.Unconfined) {
            MaterialTheme {
                ChatHistory(
                    state = list, newestUserMessageIndex = 88, messageCount = 90, recordReadingPosition = false,
                    saveReadingPosition = {}, jumpLabel = "Jump to latest", verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(90, key = { 89 - it }) { index ->
                        if (index == 2) {
                            val blocks = rememberRenderedMessage(reply)?.blocks ?: listOf(MessageBlock.Text(reply))
                            Text((blocks.single() as MessageBlock.Text).content)
                            SideEffect { seen.add(blocks) }
                        } else Text("Fictional message $index", Modifier.height(48.dp))
                    }
                }
            }
        }
        fun draw() = repeat(3) { scene.render().close() }
        suspend fun awaitHeading(text: String): List<MessageBlock> = withTimeout(3_000) {
            val expected = listOf(MessageBlock.Text(text, heading = true))
            draw()
            while (seen.lastOrNull() != expected) {
                delay(10)
                draw()
            }
            seen.last()
        }

        try {
            val fullFormatting = awaitHeading("The fictional atlas")
            list.requestScrollToItem(55)
            draw()
            assertTrue(list.layoutInfo.visibleItemsInfo.none { it.key == 87 })
            seen.clear()

            list.requestScrollToItem(0)
            draw()
            assertSame(fullFormatting, seen.first())

            seen.clear()
            reply = "# An updated fictional atlas"
            awaitHeading("An updated fictional atlas")
            assertTrue(seen.none { it === fullFormatting })
        } finally {
            scene.close()
        }
    }

    @Test
    fun markdownCacheEvictsTheLeastRecentlySeenRepliesWhenTheTextBudgetIsFull() {
        val cache = ChatMarkdownCache()
        val source = (0..8).map { "Fictional message $it".padEnd(32 * 1024, 'a') }
        val blocks = RenderedMessage(listOf(MessageBlock.Text("Fictional formatted reply.")), listOf(emptyList()))
        source.take(8).forEach { cache.put(it, blocks) }
        assertSame(blocks, cache[source[0]])

        cache.put(source[8], blocks)
        assertNull(cache[source[1]])
        assertSame(blocks, cache[source[0]])
        assertSame(blocks, cache[source[8]])

        val oversized = source[8] + "a"
        cache.put(oversized, blocks)
        assertNull(cache[oversized])
    }

    @Test
    fun readingTargetFollowsSourceLinesThroughMarkdownFormatting() {
        val source = "# Harbor Log\r\n\r\nThe tide turns.\r\n\r\nThe tide turns.\r\n**Quiet** steps.\r\n\r\n" +
            "```text\r\nlantern on\r\n\r\n  lantern off\r\n```"
        val rendered = MessageMarkdown.renderWithSource(source)
        assertEquals(
            MarkdownReadingTarget(2, 4),
            rendered.readingTarget(source, source.lastIndexOf("tide")),
        )
        assertEquals(
            MarkdownReadingTarget(2, "The tide turns.\nQuiet ".length),
            rendered.readingTarget(source, source.indexOf("steps")),
        )
        assertEquals(
            MarkdownReadingTarget(3, "lantern on\n\n  ".length),
            rendered.readingTarget(source, source.indexOf("lantern off")),
        )
    }

    @Test
    fun streamedTextUpdatesOnlyTheReplyWhileDraftAndCompletionStillUpdateTheScreen() {
        data class Frame(val draft: String = "", val reply: String? = null)

        val frame = mutableStateOf(Frame(reply = ""))
        val list = LazyListState()
        val drafts = mutableListOf<String>()
        var renderedReply = ""
        val scene = ImageComposeScene(400, 600, coroutineContext = Dispatchers.Unconfined) {
            val display = rememberChatDisplayState(
                frame,
                screenState = { it.copy(reply = it.reply?.let { "" }) },
                replyText = { it.reply.orEmpty() },
            )
            val screen = display.screen.value
            SideEffect { drafts.add(screen.draft) }
            MaterialTheme {
                ChatHistory(
                    state = list,
                    newestUserMessageIndex = 39,
                    messageCount = 40,
                    recordReadingPosition = false,
                    saveReadingPosition = {},
                    jumpLabel = "Jump to latest",
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (screen.reply != null) item(key = StreamingReplyKey) {
                        val current = display.replyText.value
                        Text(current)
                        SideEffect { renderedReply = current }
                    }
                    items(40, key = { 39 - it }) { Text("Fictional message $it", Modifier.height(48.dp)) }
                }
            }
        }
        fun draw() = repeat(3) { scene.render().close() }

        try {
            draw()
            val initialCompositions = drafts.size
            var reply = ""
            repeat(20) {
                reply += "Note $it. "
                frame.value = frame.value.copy(reply = reply)
                draw()
                assertEquals(reply, renderedReply)
            }
            assertEquals(initialCompositions, drafts.size)

            frame.value = frame.value.copy(draft = "Fictional unsent draft")
            draw()
            assertEquals("Fictional unsent draft", drafts.last())

            frame.value = frame.value.copy(reply = null)
            draw()
            assertTrue(list.layoutInfo.visibleItemsInfo.none { it.key == StreamingReplyKey })
            assertEquals("Fictional unsent draft", drafts.last())
        } finally {
            scene.close()
        }
    }

    @Test
    fun locatesVisibleSearchTextAndKeepsHiddenMarkdownMatchesInSourceOrder() {
        val content = "Intro.\n\n## A **silver bell**\n\n" +
            "[Map](https://example.com/bridge)\n\nA bridge is nearby.\n\n" +
            "```text\nFictional coordinates\n```"
        val rendered = MessageMarkdown.render(content)
        val heading = requireNotNull(locateMessageSearchHit(content, rendered, "SILVER BELL"))
        assertEquals(1, heading.blockIndex)
        assertEquals("silver bell", (rendered[1] as MessageBlock.Text).content.substring(heading.range))

        val code = requireNotNull(locateMessageSearchHit(content, rendered, "coordinates"))
        assertEquals("coordinates", (rendered[requireNotNull(code.blockIndex)] as MessageBlock.CodeSnippet).content.substring(code.range))

        val hidden = requireNotNull(locateMessageSearchHit(content, rendered, "bridge"))
        assertNull(hidden.blockIndex)
        assertEquals(content.indexOf("bridge"), hidden.range.first)
        assertEquals("bridge", content.substring(hidden.range))
    }

    @Test
    fun breakingUpLongStreamLayoutsKeepsLineSpacingAndCompletedSections() {
        val body = "The fictional expedition follows the route shown beside the river. ".repeat(40)
        val reply = "$body\r\n\r\n$body\n\nA short final line.\n"
        val layout = StreamingTextSections()
        val beforeBreak = "$body\r"
        assertEquals(listOf(beforeBreak), layout.update(beforeBreak))
        val sections = layout.update(reply)
        assertTrue(sections.size > 1)
        assertEquals(reply.replace("\r\n", "\n"), sections.joinToString("\n").replace("\r\n", "\n"))
        val next = layout.update(reply + "More text.")
        assertEquals(sections.dropLast(1), next.dropLast(1))
        sections.dropLast(1).forEachIndexed { index, section -> assertSame(section, next[index]) }
        assertEquals(listOf(beforeBreak), layout.update(beforeBreak))
        val replacement = "Another fictional reply.".padEnd(reply.length + 10, 'x')
        assertEquals(listOf(replacement), layout.update(replacement))
        assertEquals(listOf(""), layout.update(""))

        val list = LazyListState()
        var sectioned by mutableStateOf(false)
        val scene = ImageComposeScene(375, 600, density = Density(1f, 1.5f), coroutineContext = Dispatchers.Unconfined) {
            MaterialTheme {
                LazyColumn(state = list) {
                    item {
                        if (sectioned) StreamingMessageText(reply)
                        else Text(reply, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
        try {
            repeat(3) { scene.render().close() }
            val originalHeight = list.layoutInfo.visibleItemsInfo.single().size
            sectioned = true
            repeat(3) { scene.render().close() }
            assertEquals(originalHeight, list.layoutInfo.visibleItemsInfo.single().size)
        } finally {
            scene.close()
        }
    }

    @Test
    fun longStreamingParagraphKeepsItsHeightWhenWrappedSectionsAreReused() {
        val reply = "The fictional crew follows the route across the silver bridge. ".repeat(116).trimEnd()
        val list = LazyListState()
        var measured: TextLayoutResult? = null
        var sectioned by mutableStateOf(false)
        var width by mutableStateOf(375.dp)
        val scene = ImageComposeScene(375, 600, density = Density(1f, 1.5f), coroutineContext = Dispatchers.Unconfined) {
            MaterialTheme {
                LazyColumn(state = list) {
                    item {
                        Box(Modifier.width(width)) {
                            if (sectioned) StreamingMessageText(reply)
                            else Text(reply, style = MaterialTheme.typography.bodyLarge, onTextLayout = { measured = it })
                        }
                    }
                }
            }
        }
        fun measureHeight(): Int {
            repeat(4) { scene.render().close() }
            return list.layoutInfo.visibleItemsInfo.single().size
        }
        try {
            val originalHeight = measureHeight()
            val sections = StreamingTextSections()
            sections.update(reply)
            assertTrue(sections.freezeWrappedPrefix(reply, requireNotNull(measured)))
            val frozen = sections.update(reply)
            assertTrue(frozen.size > 1)
            assertSame(frozen.first(), sections.update("$reply The story continues.").first())
            sectioned = true
            assertEquals(originalHeight, measureHeight())

            width = 285.dp
            val resizedHeight = measureHeight()
            sectioned = false
            assertEquals(measureHeight(), resizedHeight)
        } finally {
            scene.close()
        }
    }

    // Compose Desktop delivers global snapshot notifications on the Swing event thread.
    // Render on that thread as well so a state change cannot race the next layout or assertion.
    private fun runReadingScene(block: () -> Unit) = runBlocking(Dispatchers.Main.immediate) { block() }

    @Test
    fun replyHeightChangesKeepTheReadingPositionDuringStreamingAndInOlderReplies() = runReadingScene {
        val list = LazyListState(firstVisibleItemIndex = 1, firstVisibleItemScrollOffset = 650)
        var replyHeight by mutableStateOf(2_400)
        var streaming by mutableStateOf(true)
        var newerReply by mutableStateOf(false)
        val earlierPosition = ChatReadingPosition(0, 8, 1)
        var savedPosition: ChatReadingPosition? = earlierPosition
        val scene = ImageComposeScene(400, 600, coroutineContext = Dispatchers.Unconfined) {
            MaterialTheme {
                ChatHistory(
                    state = list, newestUserMessageIndex = 0, messageCount = 2 + (if (newerReply) 1 else 0) - (if (streaming) 1 else 0), recordReadingPosition = true,
                    saveReadingPosition = { savedPosition = it }, jumpLabel = "Jump to latest", verticalArrangement = Arrangement.spacedBy(12.dp),
                    latestReplyKey = (if (newerReply) 2 else 1).takeUnless { streaming },
                ) {
                    if (newerReply) item(key = 2) { Text("Newer fictional reply", Modifier.height(48.dp)) }
                    item(key = if (streaming) StreamingReplyKey else 1) { Box(Modifier.height(replyHeight.dp)) }
                    item(key = 0) { Text("Fictional question", Modifier.height(48.dp)) }
                }
            }
        }
        fun draw() = repeat(5) { scene.render().close() }
        fun distanceFromTop(): Int {
            val row = list.layoutInfo.visibleItemsInfo.single { it.index == list.firstVisibleItemIndex }
            assertEquals(if (streaming) StreamingReplyKey else 1, row.key)
            return row.size - list.firstVisibleItemScrollOffset
        }

        try {
            draw()
            val readingPoint = distanceFromTop()
            assertEquals(earlierPosition, savedPosition)
            replyHeight += 180
            draw()
            assertEquals(readingPoint, distanceFromTop())
            assertEquals(earlierPosition, savedPosition)

            streaming = false
            replyHeight -= 96
            draw()
            assertEquals(readingPoint, distanceFromTop())
            assertEquals(1L, savedPosition?.messageKey)
            replyHeight += 36
            draw()
            assertEquals(readingPoint, distanceFromTop())

            newerReply = true
            draw()
            val historicalReadingPoint = distanceFromTop()
            replyHeight -= 120
            draw()
            assertEquals(historicalReadingPoint, distanceFromTop())

            newerReply = false
            list.requestScrollToItem(0)
            streaming = true
            draw()
            replyHeight += 320
            draw()
            assertEquals(0, list.firstVisibleItemIndex)
            assertFalse(list.canScrollBackward)
            assertNull(savedPosition)
        } finally {
            scene.close()
        }
    }

    @Test
    fun theNextGroupSpeakerDoesNotPullTheReaderOutOfThePreviousReply() = runReadingScene {
        checkGroupReadingHandoff(nextSpeakerInitialHeight = 48)
        checkGroupReadingHandoff(nextSpeakerInitialHeight = 1_400)
    }

    private fun checkGroupReadingHandoff(nextSpeakerInitialHeight: Int) {
        val list = LazyListState(firstVisibleItemIndex = 1, firstVisibleItemScrollOffset = 650)
        var firstSpeakerSaved by mutableStateOf(false)
        var nextReplyHeight by mutableStateOf(nextSpeakerInitialHeight)
        var savedPosition: ChatReadingPosition? = null
        val scene = ImageComposeScene(400, 600, coroutineContext = Dispatchers.Unconfined) {
            MaterialTheme {
                ChatHistory(
                    state = list, newestUserMessageIndex = 0, messageCount = if (firstSpeakerSaved) 2 else 1,
                    recordReadingPosition = true, saveReadingPosition = { savedPosition = it }, jumpLabel = "Jump to latest",
                    verticalArrangement = Arrangement.spacedBy(12.dp), latestReplyKey = 1.takeIf { firstSpeakerSaved },
                ) {
                    item(key = StreamingReplyKey) {
                        Box(Modifier.height((if (firstSpeakerSaved) nextReplyHeight else 2_400).dp))
                    }
                    if (firstSpeakerSaved) item(key = 1) { Box(Modifier.height(2_460.dp)) }
                    item(key = 0) { Text("Fictional question", Modifier.height(48.dp)) }
                }
            }
        }
        fun draw() = repeat(8) { scene.render().close() }
        fun checkReadingPosition() {
            assertEquals(2, list.firstVisibleItemIndex)
            assertEquals(710, list.firstVisibleItemScrollOffset)
            assertEquals(ChatReadingPosition(1, 710, 2), savedPosition)
        }
        try {
            draw()
            firstSpeakerSaved = true
            draw()
            checkReadingPosition()

            nextReplyHeight = 2_800
            draw()
            checkReadingPosition()

            list.requestScrollToItem(0)
            draw()
            assertFalse(list.canScrollBackward)
            assertNull(savedPosition)
        } finally {
            scene.close()
        }
    }

    @Test
    fun restoringAnOlderReplyKeepsItsSavedOffsetUntilTheReaderMoves() = runReadingScene {
        val list = LazyListState(firstVisibleItemIndex = 2, firstVisibleItemScrollOffset = 650)
        var historicalHeight by mutableStateOf(2_400)
        val scene = ImageComposeScene(400, 600, coroutineContext = Dispatchers.Unconfined) {
            MaterialTheme {
                ChatHistory(
                    state = list, newestUserMessageIndex = 0, messageCount = 3, recordReadingPosition = false,
                    saveReadingPosition = {}, jumpLabel = "Jump to latest", verticalArrangement = Arrangement.spacedBy(12.dp),
                    latestReplyKey = 2,
                ) {
                    item(key = 2) { Text("Newer fictional reply", Modifier.height(48.dp)) }
                    item(key = 1) { Box(Modifier.height(historicalHeight.dp)) }
                    item(key = 0) { Text("Fictional question", Modifier.height(48.dp)) }
                }
            }
        }
        fun draw() = repeat(5) { scene.render().close() }

        try {
            draw()
            historicalHeight -= 160
            draw()
            assertEquals(2, list.firstVisibleItemIndex)
            assertEquals(650, list.firstVisibleItemScrollOffset)

            list.requestScrollToItem(2, 800)
            draw()
            historicalHeight += 120
            draw()
            assertEquals(2, list.firstVisibleItemIndex)
            assertEquals(920, list.firstVisibleItemScrollOffset)
        } finally {
            scene.close()
        }
    }

    @Test
    fun preservesReadingWhileRepliesGenerateAndFollowsNewlySentMessages() = runReadingScene {
        val list = LazyListState(firstVisibleItemIndex = 20)
        var partial by mutableStateOf<String?>(null)
        var messageCount by mutableStateOf(50)
        var newestUserMessageIndex by mutableStateOf(49)
        var pauseReadingPosition by mutableStateOf(false)
        var savedPosition: ChatReadingPosition? = null
        var committedUserMessages = 0
        val scene = ImageComposeScene(400, 600, coroutineContext = Dispatchers.Unconfined) {
            val count = messageCount
            MaterialTheme {
                ChatHistory(
                    state = list,
                    newestUserMessageIndex = newestUserMessageIndex,
                    messageCount = count,
                    recordReadingPosition = true,
                    pauseReadingPosition = pauseReadingPosition,
                    onNewUserMessage = { committedUserMessages++ },
                    saveReadingPosition = { savedPosition = it },
                    jumpLabel = "Jump to latest",
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    partial?.let { reply ->
                        item(key = StreamingReplyKey) { Text(reply) }
                    }
                    items(count, key = { count - it - 1 }) { reversedIndex ->
                        Text("Message ${count - reversedIndex}", Modifier.height(48.dp))
                    }
                }
            }
        }
        fun draw() {
            repeat(3) { scene.render().close() }
        }
        fun firstVisibleMessage() =
            list.layoutInfo.visibleItemsInfo.first { it.index == list.firstVisibleItemIndex }.key

        try {
            draw()
            assertEquals(20, list.firstVisibleItemIndex)
            val beforeReply = firstVisibleMessage()
            partial = "A reply begins."
            draw()
            assertEquals(beforeReply, firstVisibleMessage())

            list.requestScrollToItem(18, 12)
            draw()
            val readingPosition = firstVisibleMessage()
            assertEquals(ChatReadingPosition((readingPosition as Int).toLong(), 12, messageCount), savedPosition)
            partial = "A reply begins.\nMore text arrives.\nThe streamed reply grows."
            draw()
            assertEquals(readingPosition, firstVisibleMessage())
            assertEquals(12, list.firstVisibleItemScrollOffset)

            messageCount++
            partial = null
            draw()
            assertEquals(readingPosition, firstVisibleMessage())
            assertEquals(12, list.firstVisibleItemScrollOffset)
            assertEquals(ChatReadingPosition((readingPosition as Int).toLong(), 12, messageCount), savedPosition)

            list.requestScrollToItem(0)
            partial = "Another reply begins."
            draw()
            assertFalse(list.canScrollBackward)
            messageCount++
            partial = null
            draw()
            assertFalse(list.canScrollBackward)
            assertNull(savedPosition)
            assertNull(list.captureReadingPosition(messageCount))

            list.requestScrollToItem(18, 12)
            draw()
            val beforeSearch = requireNotNull(list.captureReadingPosition(messageCount))
            pauseReadingPosition = true
            draw()
            list.requestScrollToItem(32)
            draw()
            assertTrue((firstVisibleMessage() as Int).toLong() != beforeSearch.messageKey)
            assertEquals(beforeSearch, savedPosition)
            messageCount++
            draw()
            assertEquals(beforeSearch, savedPosition)

            list.requestScrollToItem(messageCount - beforeSearch.messageKey.toInt(), beforeSearch.scrollOffset)
            draw()
            pauseReadingPosition = false
            draw()
            assertEquals(beforeSearch.messageKey, (firstVisibleMessage() as Int).toLong())
            assertEquals(beforeSearch.scrollOffset, list.firstVisibleItemScrollOffset)
            assertEquals(beforeSearch.copy(messageCount = messageCount), savedPosition)

            pauseReadingPosition = true
            draw()
            list.requestScrollToItem(23)
            draw()
            val selected = requireNotNull(list.captureReadingPosition(messageCount))
            assertTrue(selected.messageKey != beforeSearch.messageKey)
            assertEquals(beforeSearch.messageKey, savedPosition?.messageKey)
            pauseReadingPosition = false
            draw()
            assertEquals(selected, savedPosition)

            assertEquals(0, committedUserMessages)

            // A fast response can be committed before the next render. The new user turn is still detected.
            newestUserMessageIndex = messageCount
            messageCount += 2
            draw()
            assertEquals(0, list.firstVisibleItemIndex)
            assertEquals(1, committedUserMessages)
            assertNull(savedPosition)
        } finally {
            scene.close()
        }
    }
}
