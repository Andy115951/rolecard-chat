package app.nicecard.tavern

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.nicecard.tavern.ui.AboutAction
import app.nicecard.tavern.ui.CharacterLibraryPage
import app.nicecard.tavern.ui.ChatFindShortcut
import app.nicecard.tavern.ui.ConversationMenuAction
import app.nicecard.tavern.ui.ConversationSearchField
import app.nicecard.tavern.ui.TavernIcon
import app.nicecard.tavern.ui.TavernIconButton
import app.nicecard.tavern.ui.TavernSymbol
import app.nicecard.tavern.ui.displayName
import app.nicecard.tavern.ui.libraryKey
import app.nicecard.tavern.ui.rememberCharacterFilters
import kotlinx.coroutines.launch

private enum class LibraryPanel { Import, Filters, More }

@Composable
internal fun MobileCharacterLibrary(
    page: CharacterLibraryPage<Conversation>,
    state: TavernState,
    tavern: TavernViewModel,
    find: ChatFindShortcut,
    home: MobileHomeState,
    toChats: () -> Unit,
    group: () -> Unit,
    more: List<HomeAction>,
    about: AboutAction,
) {
    var panel by rememberSaveable { mutableStateOf<LibraryPanel?>(null) }
    val labels = page.labels
    val portraits = home.portraits
    val all = page.result?.getOrNull().orEmpty()
    val capable = page.enabled && state.canModifyChats
    val close = { panel = null }
    val recent = remember(state.conversations, state.lastOpenedChatId) {
        recentCharacterChat(state.conversations, state.lastOpenedChatId)
    }
    val added = page.showingAdded
    BackHandler { if (added) page.showAll() else toChats() }
    var chattedOnly by rememberSaveable(added) { mutableStateOf(false) }
    val filters = page.filters
    val count = filters.count + if (chattedOnly) 1 else 0
    val query = page.search.trim()
    val cards = remember(all, query, filters, chattedOnly) { gallerySelection(all, query, filters, chattedOnly) }
    val busy = page.result == null || state.working
    val error = page.error ?: labels.list.error.takeIf { page.result?.isFailure == true }
    val filtered = query.isNotEmpty() || count > 0 || added
    val reset = {
        if (count == 0) page.changeSearch("")
        page.changeFilters(CharacterFilters())
        chattedOnly = false
    }

    key(added) {
        val grid = rememberLazyGridState()
        val focus = LocalFocusManager.current
        val scope = rememberCoroutineScope()
        fun toStart() { scope.launch { grid.scrollToItem(0) } }
        MobileHomeLayout(
            characters = true,
            changeTab = toChats,
            find = find,
            snackbar = home.snackbar,
            query = page.search,
            changeQuery = { page.changeSearch(it); toStart() },
            searchLabel = labels.list.search,
            filterCount = count,
            filter = { panel = LibraryPanel.Filters },
            enabled = capable,
            import = { panel = LibraryPanel.Import },
            more = { panel = LibraryPanel.More },
            footer = {
                Button(
                    onClick = page.create,
                    enabled = capable,
                    shape = RoundedCornerShape(15.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    TavernIcon(TavernSymbol.Plus, 20.dp)
                    Spacer(Modifier.width(7.dp))
                    Text(stringResource(R.string.home_new_character))
                }
            },
        ) { modifier, compact ->
            BoxWithConstraints(modifier) {
                val effectiveWidth = maxWidth / LocalDensity.current.fontScale
                val single = effectiveWidth < if (compact) 420.dp else 224.dp
                val columns = when {
                    single -> 1
                    compact -> 2
                    effectiveWidth >= 760.dp -> 4
                    effectiveWidth >= 560.dp -> 3
                    else -> 2
                }
                val full: (LazyGridItemSpanScope.() -> GridItemSpan) = { GridItemSpan(maxLineSpan) }
                if (page.result == null) {
                    Column {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text(labels.list.loading, Modifier.padding(vertical = 14.dp))
                    }
                } else LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    state = grid,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 10.dp, bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (busy) item(span = full) { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                    if (added) item(span = full) {
                        HomeActionRow(labels.backToAllCards, TavernSymbol.Back, onClick = page.showAll)
                    }
                    if (error != null || page.notice != null || page.showAdded != null) item(span = full) {
                        Column(Modifier.fillMaxWidth()) {
                            val message = error ?: page.notice
                            if (message != null) Text(
                                message, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            page.showAdded?.let { show ->
                                TextButton(onClick = { focus.clearFocus(); show() }, enabled = capable) { Text(labels.viewAddedCards) }
                            }
                        }
                    }
                    if (cards.isEmpty() && error == null) item(span = full) {
                        Column(
                            Modifier.fillMaxWidth().padding(vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (!filtered) {
                                Box(
                                    Modifier.size(64.dp).background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(20.dp)),
                                    contentAlignment = Alignment.Center,
                                ) { TavernIcon(TavernSymbol.Person, 30.dp) }
                            }
                            Text(
                                if (filtered) labels.list.noMatches else labels.list.empty,
                                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
                            )
                            if (count > 0 || query.isNotEmpty()) {
                                TextButton(onClick = reset) {
                                    Text(stringResource(if (count == 0) R.string.clear_search else R.string.home_clear_filters))
                                }
                            }
                        }
                    }
                    items(cards, key = { it.libraryKey }, contentType = { "character" }) { card ->
                        val image = portraits.character(card) { tavern.readLibraryPortrait(card) }
                        CharacterPoster(card, image, page, capable, query, single, compact)
                    }
                    if (!filtered) {
                        if (recent != null) item(span = full) {
                            RecentStory(
                                recent, portraits.chat(recent, tavern.cardFile(recent), false)?.bitmap,
                                all.firstOrNull { it.sources.any { source -> source.id == recent.id } }?.name,
                                tavern, state.canSwitchChats,
                            )
                        }
                        item(span = full) {
                            Column {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                HomeActionRow(
                                    labels.savedRoles, TavernSymbol.Person, state.userRoleLibrary.defaultRole?.displayName,
                                    enabled = capable, chevron = true, onClick = page.roles,
                                )
                                HomeActionRow(
                                    stringResource(R.string.new_group_chat), TavernSymbol.Group,
                                    enabled = capable, chevron = true, onClick = group,
                                )
                            }
                        }
                    }
                }
            }
        }
        when (panel) {
            LibraryPanel.More -> HomeActionSheet(
                stringResource(R.string.home_card_actions),
                listOf(
                    HomeAction(labels.savedRoles, TavernSymbol.Person, select = page.roles),
                    HomeAction(stringResource(R.string.new_group_chat), TavernSymbol.Group, select = group),
                ) + more,
                close, about,
            )
            LibraryPanel.Import -> HomeActionSheet(
                stringResource(R.string.home_import_role),
                listOf(
                    HomeAction(labels.importFiles, TavernSymbol.Import, select = page.importFiles),
                    HomeAction(labels.pasteCard, TavernSymbol.Paste, select = page.paste),
                    HomeAction(labels.cardLink.title, TavernSymbol.Link, select = page.importLink),
                ),
                close, hint = stringResource(R.string.home_card_formats),
            )
            LibraryPanel.Filters -> GalleryFilters(page, chattedOnly, close) { selected, recentOnly ->
                chattedOnly = recentOnly
                page.changeFilters(selected)
                toStart()
                close()
            }
            null -> Unit
        }
    }
}

@Composable
private fun CharacterPoster(
    card: LibraryCharacter<Conversation>,
    bitmap: ImageBitmap?,
    page: CharacterLibraryPage<Conversation>,
    enabled: Boolean,
    query: String,
    single: Boolean,
    compact: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    val open = stringResource(R.string.home_role_card, card.name)
    val name = if (query.isNotBlank() && card.speakerName != card.name && card.speakerName.contains(query, true)) {
        card.speakerName + " · " + card.name
    } else card.name
    val selectedTags = card.tags.filter { page.filters.includesTag(it) || query.isNotBlank() && it.contains(query, true) }
    val detail = when {
        selectedTags.isNotEmpty() -> selectedTags.joinToString(" · ")
        card.descriptionPreview.isNotBlank() -> card.descriptionPreview
        card.tags.isNotEmpty() -> card.tags.take(3).joinToString(" · ")
        card.saved -> page.labels.list.saved
        else -> card.source?.let { conversationTitle(it) }.orEmpty()
    }
    val poster = Modifier.clip(shape).clickable(enabled, onClickLabel = open, role = Role.Button) { page.details(card) }
    if (compact) {
        Row(
            poster.fillMaxWidth().padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            HomeThumbnail(bitmap, false, card.name)
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (card.favorite) page.labels.list.favorited + " · " + detail else detail,
                    color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            CharacterActionsButton(card, page, enabled)
        }
        return
    }
    Column(poster) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(if (single) 1.45f else 0.79f).clip(shape)
                .background(colors.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            if (bitmap != null) {
                Image(bitmap, contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Box(
                    Modifier.matchParentSize()
                        .background(Brush.linearGradient(listOf(colors.secondaryContainer, colors.primaryContainer)))
                        .padding(10.dp).border(1.dp, colors.primary.copy(alpha = 0.18f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        homeInitial(card.name), Modifier.clearAndSetSemantics {},
                        color = colors.primary, fontFamily = FontFamily.Serif, fontSize = 44.sp, lineHeight = 52.sp,
                    )
                }
            }
            if (card.favorite) {
                val favorited = page.labels.list.favorited
                Box(
                    Modifier.align(Alignment.TopStart).padding(9.dp).size(28.dp)
                        .background(Color(0xBF211D20), RoundedCornerShape(9.dp))
                        .semantics { contentDescription = favorited },
                    contentAlignment = Alignment.Center,
                ) {
                    CompositionLocalProvider(LocalContentColor provides Color.White) { TavernIcon(TavernSymbol.Bookmark, 16.dp) }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                name, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge,
                fontSize = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            CharacterActionsButton(card, page, enabled)
        }
        Text(
            detail, Modifier.padding(bottom = 4.dp), color = colors.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CharacterActionsButton(
    card: LibraryCharacter<Conversation>,
    page: CharacterLibraryPage<Conversation>,
    enabled: Boolean,
) {
    var open by remember { mutableStateOf(false) }
    var managing by remember { mutableStateOf(false) }
    TavernIconButton(TavernSymbol.More, page.labels.cardActions(card.name), {
        managing = false
        open = true
    }, enabled)
    if (!open) return

    val actions = page.actions(card)
    val manage = stringResource(R.string.home_manage_card)
    val close = { open = false }
    ChatSettingsBottomSheet(
        title = if (managing) manage else card.name,
        back = if (managing) ({ managing = false }) else null, dismiss = close,
    ) { dismissThen ->
        @Composable
        fun Option(action: ConversationMenuAction, icon: TavernSymbol? = null, destructive: Boolean = false) {
            HomeActionRow(action.title, icon, enabled = enabled, destructive = destructive) {
                dismissThen { close(); action.select() }
            }
        }
        if (managing) {
            actions.manage.forEach { Option(it) }
            HorizontalDivider()
            actions.transfer.forEach { Option(it) }
            actions.remove?.let {
                HorizontalDivider()
                Option(it, destructive = true)
            }
        } else {
            actions.resume?.let { Option(it, TavernSymbol.Continue) }
            Option(actions.start, TavernSymbol.Plus)
            Option(actions.setup, TavernSymbol.Sliders)
            actions.history?.let { Option(it, TavernSymbol.Message) }
            HorizontalDivider()
            Option(actions.details, TavernSymbol.Person)
            actions.favorite?.let { Option(it, TavernSymbol.Bookmark) }
            HomeActionRow(manage, TavernSymbol.Settings, chevron = true) { managing = true }
        }
    }
}

@Composable
private fun RecentStory(chat: Conversation, bitmap: ImageBitmap?, name: String?, tavern: TavernViewModel, enabled: Boolean) {
    val colors = MaterialTheme.colorScheme
    val title = conversationTitle(chat)
    val chapter by produceState<String?>(null, chat.id, chat.updatedAt) {
        value = optionalHomeData { tavern.latestChapterTitle(chat.id) }
    }
    val source = if (chat.hasGroupLineup) stringResource(R.string.home_group_chat) else name?.takeUnless { it == title }
    val detail = listOfNotNull(source, chapter).joinToString("  ·  ")
    Column {
        HorizontalDivider(color = colors.outlineVariant)
        Text(
            stringResource(R.string.home_recent), Modifier.padding(top = 14.dp, bottom = 6.dp).semantics { heading() },
            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
        )
        Row(
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
                .clickable(enabled, role = Role.Button) { tavern.open(chat) }.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HomeThumbnail(bitmap, false, title, group = chat.hasGroupLineup)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (detail.isNotBlank()) Text(
                    detail, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            TavernIcon(TavernSymbol.ChevronNext, 18.dp)
        }
    }
}

@Composable
private fun GalleryFilters(
    page: CharacterLibraryPage<Conversation>,
    chattedOnly: Boolean,
    close: () -> Unit,
    apply: (CharacterFilters, Boolean) -> Unit,
) {
    val labels = page.labels.list.filters
    var recent by rememberSaveable { mutableStateOf(chattedOnly) }
    var filters by rememberCharacterFilters(page.filters)
    var search by rememberSaveable { mutableStateOf("") }
    val cards = page.result?.getOrNull().orEmpty()
    val tags = remember(cards, page.filters.tags) {
        characterFilterTags(cards.asSequence().flatMap { it.tags.asSequence() } + page.filters.tags)
    }
    val shown = remember(tags, search) { tags.filter { it.contains(search.trim(), ignoreCase = true) } }
    ChatSettingsBottomSheet(labels.title, null, close, scrollContent = false) { dismissThen ->
        Column(Modifier.fillMaxWidth()) {
            LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false)) {
                item { HomeToggle(stringResource(R.string.home_recent_only), recent) { recent = it } }
                item { HomeToggle(labels.favoritesOnly, filters.favoritesOnly) { filters = filters.copy(favoritesOnly = it) } }
                if (tags.isNotEmpty()) {
                    item { ConversationSearchField(search, { search = it }, labels.searchTags, page.labels.list.clear) }
                    if (tags.size > 1) item {
                        Text(labels.allTags, Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.bodySmall)
                    }
                    if (shown.isEmpty()) item { Text(labels.noTagsFound) }
                    items(shown) { tag ->
                        val chosen = filters.includesTag(tag)
                        Row(
                            Modifier.fillMaxWidth().toggleable(chosen, role = Role.Checkbox) {
                                filters = filters.withTag(tag, it)
                            }.heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(chosen, onCheckedChange = null)
                            Spacer(Modifier.width(10.dp))
                            Text(tag)
                        }
                    }
                }
            }
            FlowRow(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                TextButton(onClick = { filters = CharacterFilters(); recent = false; search = "" }) {
                    Text(labels.clearFilters)
                }
                Button(onClick = { dismissThen { apply(filters, recent) } }, shape = MaterialTheme.shapes.medium) {
                    Text(labels.apply)
                }
            }
        }
    }
}
