package app.nicecard.tavern

import android.text.format.DateFormat
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.nicecard.tavern.ui.MessageSearchExcerpt
import app.nicecard.tavern.ui.ReadingPositionPreview
import app.nicecard.tavern.ui.TavernIcon
import app.nicecard.tavern.ui.TavernIconButton
import app.nicecard.tavern.ui.TavernSymbol
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

@Composable
internal fun MobileConversations(
    state: TavernState,
    tavern: TavernViewModel,
    list: LazyListState,
    chats: List<Conversation>,
    display: HomeDisplay,
    portraits: HomePortraits,
    showCover: Boolean,
    reading: Set<String>,
    readingOnly: Boolean,
    archivedOnly: Boolean,
    groupFilter: String?,
    matches: Map<String, MessageSearchMatch<Long>>,
    status: @Composable () -> Unit,
    templates: (@Composable () -> Unit)?,
    open: (Conversation) -> Unit,
    manage: (Conversation) -> Unit,
    modifier: Modifier,
) {
    val candidate = remember(chats, state.lastOpenedChatId, state.replyChat?.conversation?.id, showCover, display.cover) {
        homeCoverCandidate(chats, state.lastOpenedChatId, state.replyChat?.conversation?.id, showCover && display.cover)
    }
    val art = candidate?.let { portraits.chat(it, tavern.cardFile(it), cover = true) }
    val featured = candidate?.takeIf { art?.bitmap != null }
    val rows = remember(chats, featured?.id) { homeListWithoutCover(chats, featured?.id) }
    val previews = rememberHomePreviews(rows, list, display.summaries && !readingOnly, tavern::homePreviews)
    val locale = LocalConfiguration.current.locales[0]
    val context = LocalContext.current
    val clock = remember(locale, context) { DateFormat.getTimeFormat(context) }
    val today = LocalDate.now()
    val yesterday = stringResource(R.string.home_yesterday)
    val colors = MaterialTheme.colorScheme
    LazyColumn(
        modifier, state = list, contentPadding = PaddingValues(top = 10.dp, bottom = 12.dp),
    ) {
        item("status") { status() }
        if (featured != null && art?.bitmap != null) {
            item("cover:" + featured.id, contentType = "cover") {
                val chapter by produceState<String?>(null, featured.id, featured.updatedAt) {
                    value = optionalHomeData { tavern.latestChapterTitle(featured.id) }
                }
                val title = conversationTitle(featured)
                StoryCover(
                    title, art.bitmap,
                    listOfNotNull(art.character?.takeUnless { it == title }, chapter).joinToString("  ·  "),
                    chatMarkers(featured, state, reading, archivedOnly, groupFilter),
                    Modifier.rowAction(featured, title, state, open, manage),
                )
                Spacer(Modifier.height(8.dp))
            }
        }
        if (templates != null) item("templates") { templates() }
        items(rows, key = Conversation::id, contentType = { "conversation" }) { chat ->
            val title = conversationTitle(chat)
            val stamp = remember(chat.updatedAt, locale, today, yesterday) {
                val date = Instant.ofEpochMilli(chat.updatedAt).atZone(ZoneId.systemDefault()).toLocalDate()
                homeDateLabel(date, today, locale, clock.format(Date(chat.updatedAt)), yesterday)
            }
            val bitmap = portraits.chat(chat, tavern.cardFile(chat), cover = false)?.bitmap
            val match = matches[chat.id]
            val markers = chatMarkers(chat, state, reading, archivedOnly, groupFilter)
            Row(
                Modifier.rowAction(chat, title, state, open, manage).heightIn(min = 72.dp).padding(vertical = 11.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                HomeThumbnail(bitmap, chat.isPlain, title, group = chat.hasGroupLineup)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            stamp, Modifier.widthIn(max = 108.dp), style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (markers.isNotBlank()) Text(
                        markers, style = MaterialTheme.typography.labelMedium, color = colors.primary,
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                    when {
                        match != null -> MessageSearchExcerpt(match, emptyExcerpt = stringResource(R.string.bookmarked_picture_message))
                        readingOnly && display.summaries -> ReadingPositionPreview(
                            chat.updatedAt, null, stringResource(R.string.bookmarked_picture_message),
                        ) { tavern.readingPositionExcerpt(chat.id) }
                        display.summaries -> previews[chat.id]?.let { line ->
                            Text(
                                line.ifEmpty { stringResource(R.string.bookmarked_picture_message) },
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                if (match != null) TavernIconButton(
                    TavernSymbol.More, stringResource(R.string.conversation_actions, title),
                    { manage(chat) }, state.canModifyChats,
                )
            }
            HorizontalDivider(Modifier.padding(start = 60.dp), color = colors.outlineVariant)
        }
    }
}

@Composable
private fun Modifier.rowAction(
    chat: Conversation,
    title: String,
    state: TavernState,
    open: (Conversation) -> Unit,
    manage: (Conversation) -> Unit,
): Modifier {
    val actions = stringResource(R.string.conversation_actions, title)
    return fillMaxWidth().clip(RoundedCornerShape(14.dp)).combinedClickable(
        enabled = state.canSwitchChats,
        onClickLabel = stringResource(R.string.open_chat), role = Role.Button,
        onClick = { open(chat) },
        onLongClickLabel = actions,
        onLongClick = if (state.canModifyChats) ({ manage(chat) }) else null,
    )
}

@Composable
private fun chatMarkers(
    chat: Conversation,
    state: TavernState,
    reading: Set<String>,
    archivedOnly: Boolean,
    groupFilter: String?,
): String = listOfNotNull(
    if (chat.isPinned && !chat.isArchived) stringResource(R.string.home_pinned) else null,
    if (chat.isArchived && !archivedOnly) stringResource(R.string.home_archived) else null,
    if (chat.id == state.replyChat?.conversation?.id) stringResource(R.string.home_progress) else null,
    if (chat.id in state.draftChats) stringResource(R.string.chats_with_drafts) else null,
    if (chat.id in reading) stringResource(R.string.chat_has_reading_position) else null,
    chat.chatGroup?.takeIf { groupFilter == null },
).joinToString(" · ")

@Composable
private fun StoryCover(title: String, art: ImageBitmap, detail: String, markers: String, modifier: Modifier) {
    Box(
        Modifier.clip(RoundedCornerShape(18.dp)).then(modifier).heightIn(min = 124.dp)
            .background(Color(0xFF25191B)),
    ) {
        Image(art, contentDescription = null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        Box(
            Modifier.matchParentSize().background(
                Brush.horizontalGradient(
                    0f to Color(0xF01B1015), 0.68f to Color(0xC91B1015), 1f to Color(0x3D1B1015),
                ),
            ),
        )
        Column(
            Modifier.fillMaxWidth(0.79f).align(Alignment.CenterStart).padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CompositionLocalProvider(LocalContentColor provides Color(0xFFFFDFBA)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TavernIcon(TavernSymbol.Bookmark, 15.dp)
                    Text(stringResource(R.string.resume_recent_chat), style = MaterialTheme.typography.labelMedium)
                }
            }
            Text(
                title, color = Color.White, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold,
                fontSize = 23.sp, lineHeight = 30.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            if (detail.isNotBlank()) Text(
                detail, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = Color(0xFFFFF3E8), maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            if (markers.isNotBlank()) Text(
                markers, style = MaterialTheme.typography.labelMedium, color = Color(0xFFFFDFBA),
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun HomeThumbnail(bitmap: ImageBitmap?, plain: Boolean, title: String, group: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(colors.secondaryContainer).clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        when {
            bitmap != null -> Image(bitmap, contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            plain || group -> CompositionLocalProvider(LocalContentColor provides colors.onSecondaryContainer) {
                TavernIcon(if (group) TavernSymbol.Group else TavernSymbol.Message, 22.dp)
            }
            else -> Text(homeInitial(title), style = MaterialTheme.typography.titleLarge, color = colors.onSecondaryContainer)
        }
    }
}

@Composable
internal fun EmptyMobileHome(enabled: Boolean, importCard: () -> Unit, compact: Boolean) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().padding(top = if (compact) 10.dp else 72.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.size(64.dp).background(colors.secondaryContainer, RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.Center,
        ) {
            CompositionLocalProvider(LocalContentColor provides colors.onSecondaryContainer) {
                TavernIcon(TavernSymbol.Message, 28.dp)
            }
        }
        Text(stringResource(R.string.empty_title), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(
            stringResource(R.string.empty_hint), style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center, color = colors.onSurfaceVariant,
        )
        TextButton(onClick = importCard, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
            TavernIcon(TavernSymbol.Import, 18.dp)
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.import_card))
        }
    }
}
