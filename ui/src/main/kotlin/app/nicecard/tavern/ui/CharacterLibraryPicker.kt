package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.CardFormat
import app.nicecard.tavern.CharacterCard
import app.nicecard.tavern.CharacterDetails
import app.nicecard.tavern.CharacterFilters
import app.nicecard.tavern.characterFilterTags
import app.nicecard.tavern.filterCharacters
import app.nicecard.tavern.EmbeddedLoreEdit
import app.nicecard.tavern.LibraryCharacter
import app.nicecard.tavern.SavedCharacterEditor
import app.nicecard.tavern.cleanConversationTitle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import okhttp3.HttpUrl

internal data class CharacterListLabels(
    val loading: String,
    val search: String,
    val clear: String,
    val empty: String,
    val noMatches: String,
    val saved: String,
    val favorited: String,
    val error: String,
    val filters: CharacterFilterLabels,
)

internal data class CharacterLibraryLabels(
    val title: String,
    val list: CharacterListLabels,
    val close: String,
    val importCard: String,
    val importFiles: String,
    val pasteCard: String,
    val cardLink: CardLinkLabels,
    val importHistory: String,
    val chatHistory: String,
    val resumeChat: String,
    val resumeChatWith: (String) -> String,
    val setUpChat: String,
    val chatsWith: (String) -> String,
    val noChats: String,
    val importing: String,
    val addedCards: String,
    val viewAddedCards: String,
    val backToAllCards: String,
    val savedRoles: String,
    val exportCard: String,
    val saveCard: String,
    val addFavorite: String,
    val removeFavorite: String,
    val setPortrait: String,
    val worldInfo: String,
    val worldInfoScope: String,
    val worldInfoSaveError: String,
    val cardActions: @Composable (String) -> String,
    val remove: String,
    val confirmRemove: String,
    val removeMessage: String,
    val cancel: String,
)

// The full-page library uses the same transfer, editing and history actions as the desktop picker.
internal class CharacterLibraryPage<T : Any>(
    val labels: CharacterLibraryLabels,
    val result: Result<List<LibraryCharacter<T>>>?,
    val enabled: Boolean,
    val search: String,
    val changeSearch: (String) -> Unit,
    val filters: CharacterFilters,
    val changeFilters: (CharacterFilters) -> Unit,
    val showingAdded: Boolean,
    val showAdded: (() -> Unit)?,
    val showAll: () -> Unit,
    val notice: String?,
    val error: String?,
    val create: () -> Unit,
    val importFiles: () -> Unit,
    val paste: () -> Unit,
    val importLink: () -> Unit,
    val roles: () -> Unit,
    val details: (LibraryCharacter<T>) -> Unit,
    val actions: (LibraryCharacter<T>) -> CharacterFileActions,
)

internal class CharacterFileActions(
    val resume: ConversationMenuAction?,
    val start: ConversationMenuAction,
    val setup: ConversationMenuAction,
    val history: ConversationMenuAction?,
    val details: ConversationMenuAction,
    val favorite: ConversationMenuAction?,
    val manage: List<ConversationMenuAction>,
    val transfer: List<ConversationMenuAction>,
    val remove: ConversationMenuAction?,
)

@Composable
internal fun <T : Any> CharacterLibraryPicker(
    labels: CharacterLibraryLabels,
    creationLabels: CharacterLabels,
    editLabels: CharacterLabels,
    infoLabels: CharacterCardInfoLabels,
    language: String,
    enabled: Boolean,
    revision: Int,
    importing: Boolean,
    addedCardIds: Set<String>,
    transferNotice: String?,
    transferError: String?,
    linkError: String?,
    creationError: String?,
    editError: String?,
    load: suspend () -> List<LibraryCharacter<T>>,
    loadCard: suspend (LibraryCharacter<T>) -> CharacterCard,
    loadPortrait: (LibraryCharacter<T>) -> ImageBitmap?,
    loadEditor: suspend (String) -> SavedCharacterEditor,
    editLore: suspend (String, String, EmbeddedLoreEdit) -> SavedCharacterEditor,
    worldLabels: @Composable () -> WorldInfoLabels,
    sourceLabel: @Composable (T) -> String,
    describeChat: @Composable (T) -> ChatPickerRow,
    historySearch: ChatPickerSearch<T>,
    openChat: (T) -> Unit,
    select: (LibraryCharacter<T>) -> Unit,
    setUpChat: (LibraryCharacter<T>) -> Unit,
    importCard: () -> Unit,
    pasteCard: (onPreview: () -> Unit) -> Unit,
    downloadCard: (HttpUrl, onPreview: () -> Unit) -> Job?,
    importHistory: (LibraryCharacter<T>, onOpened: () -> Unit) -> Unit,
    exportCard: (LibraryCharacter<T>) -> Unit,
    saveRecentCard: (LibraryCharacter<T>) -> Unit,
    setFavorite: (String, Boolean) -> Unit,
    setPortrait: (LibraryCharacter<T>) -> Unit,
    createCard: (CharacterDetails, List<String>) -> Unit,
    editCard: (String, String, CharacterDetails, List<String>?) -> Unit,
    remove: suspend (String) -> Unit,
    manageRoles: @Composable (onBack: () -> Unit) -> Unit,
    close: () -> Unit,
    page: (@Composable (CharacterLibraryPage<T>) -> Unit)? = null,
    historyViewport: Modifier = Modifier,
    historyDialogProperties: DialogProperties = DialogProperties(usePlatformDefaultWidth = false),
) {

    var search by rememberSaveable { mutableStateOf("") }
    var filters by rememberCharacterFilters()
    var addedViewIds by rememberSaveable { mutableStateOf<ArrayList<String>?>(null) }
    var addedSearch by rememberSaveable { mutableStateOf("") }
    var addedFilters by rememberCharacterFilters()
    val libraryScroll = rememberLazyListState()
    val addedScroll = key(addedViewIds) { rememberLazyListState() }
    var importMenuOpen by remember { mutableStateOf(false) }
    var linkingCard by remember { mutableStateOf(false) }
    var chatHistoryKey by rememberSaveable { mutableStateOf<String?>(null) }
    var viewingKey by rememberSaveable { mutableStateOf<String?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }
    var managingRoles by rememberSaveable { mutableStateOf(false) }
    var worldInfoId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var submittedAtRevision by rememberSaveable { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()
    var removals by remember { mutableIntStateOf(0) }
    var removing by remember { mutableStateOf(false) }
    var removalFailed by remember { mutableStateOf(false) }
    var pendingRemoval by remember { mutableStateOf<LibraryCharacter<T>?>(null) }
    val result by produceState<Result<List<LibraryCharacter<T>>>?>(null, revision, removals) {
        // Keep the visible grid and its scroll position while a favorite or portrait is updated.
        if (page == null) value = null
        value = try {
            Result.success(load())
        } catch (failure: Exception) {
            if (failure is CancellationException) throw failure
            Result.failure(failure)
        }
    }

    val shownAddedIds = remember(addedViewIds) { addedViewIds?.toSet() }
    val showingAdded = shownAddedIds != null
    val displayedCards = remember(result, shownAddedIds) {
        if (shownAddedIds == null) result else result?.map { cards ->
            cards.filter { it.saved && it.id in shownAddedIds }
        }
    }
    val hasAddedCards = remember(result, addedCardIds) {
        result?.getOrNull()?.any { it.saved && it.id in addedCardIds } == true
    }
    val dismissLibrary = { if (showingAdded) addedViewIds = null else close() }
    fun fileActions(character: LibraryCharacter<T>): CharacterFileActions {
        val saved = character.saved
        val favoriteLabel = if (character.favorite) labels.removeFavorite else labels.addFavorite
        return CharacterFileActions(
            resume = character.source?.let { source ->
                ConversationMenuAction(labels.resumeChat) { close(); openChat(source) }
            },
            start = ConversationMenuAction(infoLabels.startChat) { close(); select(character) },
            setup = ConversationMenuAction(labels.setUpChat) { close(); setUpChat(character) },
            history = if (character.sources.isEmpty()) null else ConversationMenuAction(labels.chatHistory) {
                chatHistoryKey = character.libraryKey
            },
            details = ConversationMenuAction(infoLabels.action) { viewingKey = character.libraryKey },
            favorite = if (!saved) null else ConversationMenuAction(favoriteLabel) {
                setFavorite(character.id, !character.favorite)
            },
            manage = if (saved) listOf(
                ConversationMenuAction(editLabels.title) {
                    submittedAtRevision = null
                    editingId = character.id
                },
                ConversationMenuAction(labels.worldInfo) { worldInfoId = character.id },
                ConversationMenuAction(labels.setPortrait) { setPortrait(character) },
            ) else listOf(
                ConversationMenuAction(labels.saveCard) {
                    removalFailed = false
                    saveRecentCard(character)
                },
            ),
            transfer = listOf(
                ConversationMenuAction(labels.importHistory) {
                    removalFailed = false
                    importHistory(character, close)
                },
                ConversationMenuAction(labels.exportCard) { removalFailed = false; exportCard(character) },
            ),
            remove = if (!saved) null else ConversationMenuAction(labels.remove) { pendingRemoval = character },
        )
    }
    if (page != null) {
        page(
            CharacterLibraryPage(
                labels = labels,
                result = displayedCards,
                enabled = enabled && !removing,
                search = if (showingAdded) addedSearch else search,
                changeSearch = { if (showingAdded) addedSearch = it else search = it },
                filters = if (showingAdded) addedFilters else filters,
                changeFilters = { if (showingAdded) addedFilters = it else filters = it },
                showingAdded = showingAdded,
                showAdded = if (showingAdded || !hasAddedCards) null else ({
                    addedSearch = ""
                    addedFilters = CharacterFilters()
                    addedViewIds = ArrayList(addedCardIds)
                }),
                showAll = { addedViewIds = null },
                notice = if (importing) labels.importing else transferNotice.takeUnless { showingAdded },
                error = if (removalFailed) labels.list.error else transferError,
                create = { submittedAtRevision = null; creating = true },
                importFiles = { removalFailed = false; importCard() },
                paste = { removalFailed = false; pasteCard(close) },
                importLink = { linkingCard = true },
                roles = { managingRoles = true },
                details = { viewingKey = it.libraryKey },
                actions = ::fileActions,
            ),
        )
    }
    if (linkingCard) {
        CardLinkDialog(
            labels = labels.cardLink,
            cancel = labels.cancel,
            busy = !enabled,
            error = linkError,
            download = { link -> downloadCard(link) { linkingCard = false; close() } },
            close = { linkingCard = false },
        )
        return
    }
    if (managingRoles) {
        manageRoles { managingRoles = false }
        return
    }
    val worldId = worldInfoId
    if (worldId != null) {
        key(worldId) {
            SavedCardWorldInfoDialog(
                labels = worldLabels(),
                scopeDescription = labels.worldInfoScope,
                loadError = labels.list.error,
                saveError = labels.worldInfoSaveError,
                load = { loadEditor(worldId) },
                edit = { contentId, change -> editLore(worldId, contentId, change) },
                close = { worldInfoId = null },
            )
        }
        return
    }

    val savedId = editingId
    if (creating || savedId != null) {
        val closeEditor = {
            creating = false
            editingId = null
        }
        LaunchedEffect(revision, submittedAtRevision) {
            if (submittedAtRevision?.let { revision > it } == true) {
                search = ""
                closeEditor()
            }
        }
        val editor = if (savedId == null) null else {
            val result by produceState<Result<SavedCharacterEditor>?>(null, savedId) {
                value = try {
                    Result.success(loadEditor(savedId))
                } catch (failure: Exception) {
                    if (failure is CancellationException) throw failure
                    Result.failure(failure)
                }
            }
            result?.getOrNull() ?: run {
                AlertDialog(
                    onDismissRequest = closeEditor,
                    title = { Text(editLabels.title) },
                    text = {
                        if (result == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                        else Text(labels.list.error, color = MaterialTheme.colorScheme.error)
                    },
                    confirmButton = {
                        TextButton(onClick = closeEditor, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.cancel) }
                    },
                )
                return
            }
        }
        CharacterDialog(
            labels = if (editor == null) creationLabels else editLabels,
            saving = !enabled,
            error = (if (editor == null) creationError else editError).takeIf { submittedAtRevision != null },
            onDismiss = closeEditor,
            initial = editor?.card?.details,
            initialAlternateGreetings = editor?.card?.alternateGreetings.orEmpty(),
            onSave = { details, alternatives ->
                submittedAtRevision = revision
                if (savedId == null || editor == null) createCard(details, alternatives.orEmpty())
                else editCard(savedId, editor.contentId, details, alternatives)
            },
        )
        return
    }

    val historyKey = chatHistoryKey
    if (historyKey != null) {
        val character = result?.getOrNull()?.firstOrNull { it.libraryKey == historyKey }
        ChatPickerDialog(
            title = character?.let { labels.chatsWith(it.name) } ?: labels.chatHistory,
            chats = character?.sources.orEmpty(),
            enabled = enabled,
            loading = result == null,
            empty = labels.noChats,
            error = labels.list.error.takeIf { result?.isFailure == true },
            describe = describeChat,
            search = historySearch.takeIf { character != null && character.sources.size > 1 },
            viewport = historyViewport,
            properties = historyDialogProperties,
            closeLabel = labels.close,
            close = { chatHistoryKey = null },
            open = { chat ->
                chatHistoryKey = null
                close()
                openChat(chat)
            },
        )
        return
    }

    val cardKey = viewingKey
    if (cardKey != null) {
        val character = result?.getOrNull()?.firstOrNull { it.libraryKey == cardKey }
        val details by key(character) {
            produceState<Result<CharacterCard>?>(null) {
                if (character != null) value = try {
                    Result.success(loadCard(character))
                } catch (failure: Exception) {
                    if (failure is CancellationException) throw failure
                    Result.failure(failure)
                }
            }
        }
        CharacterCardInfoDialog(
            title = character?.name ?: infoLabels.action,
            card = details?.getOrNull(),
            language = language,
            labels = infoLabels,
            loading = result == null || (character != null && details == null),
            avatar = {
                if (character != null) {
                    CharacterAvatar(character.name, imageKey = character.takeIf { it.format != CardFormat.Json }, size = 52.dp) {
                        loadPortrait(character)
                    }
                }
            },
            startChat = if (character != null && details?.isSuccess == true && enabled) ({
                viewingKey = null
                close()
                select(character)
            }) else null,
            close = { viewingKey = null },
        )
        return
    }

    if (page == null) AlertDialog(
        onDismissRequest = { if (!removing) dismissLibrary() },
        modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(0.92f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(if (showingAdded) labels.addedCards else labels.title) },
        text = {
            val focus = LocalFocusManager.current
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CharacterCardList(
                    result = displayedCards,
                    labels = if (showingAdded) labels.list.copy(empty = labels.list.noMatches) else labels.list,
                    search = if (showingAdded) addedSearch else search,
                    onSearch = { if (showingAdded) addedSearch = it else search = it },
                    filters = if (showingAdded) addedFilters else filters,
                    onFilters = { if (showingAdded) addedFilters = it else filters = it },
                    enabled = enabled && !removing,
                    loadPortrait = loadPortrait,
                    sourceLabel = sourceLabel,
                    choose = { character -> close(); select(character) },
                    listState = if (showingAdded) addedScroll else libraryScroll,
                    modifier = Modifier.weight(1f, fill = false),
                    header = if (showingAdded) null else ({
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(
                                    onClick = {
                                        submittedAtRevision = null
                                        creating = true
                                    },
                                    enabled = enabled && !removing,
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) { Text(creationLabels.title) }
                                Box {
                                    TextButton(
                                        onClick = { importMenuOpen = true },
                                        enabled = enabled && !removing,
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) { Text(labels.importCard) }
                                    DropdownMenu(expanded = importMenuOpen, onDismissRequest = { importMenuOpen = false }) {
                                        DropdownMenuItem(
                                            text = { Text(labels.importFiles) },
                                            onClick = { importMenuOpen = false; removalFailed = false; importCard() },
                                        )
                                        DropdownMenuItem(
                                            text = { Text(labels.pasteCard) },
                                            onClick = { importMenuOpen = false; removalFailed = false; pasteCard(close) },
                                        )
                                        DropdownMenuItem(
                                            text = { Text(labels.cardLink.title) },
                                            onClick = { importMenuOpen = false; linkingCard = true },
                                        )
                                    }
                                }
                                TextButton(
                                    onClick = { managingRoles = true },
                                    enabled = enabled && !removing,
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) { Text(labels.savedRoles) }
                            }
                            if (importing) {
                                LinearProgressIndicator(Modifier.fillMaxWidth())
                                Text(labels.importing, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                            }
                        }
                    }),
                ) { character ->
                    character.source?.let { recent ->
                        TextButton(
                            onClick = { close(); openChat(recent) },
                            enabled = enabled && !removing,
                            modifier = Modifier.heightIn(min = 48.dp).semantics {
                                contentDescription = labels.resumeChatWith(character.name)
                            },
                        ) { Text(labels.resumeChat, Modifier.clearAndSetSemantics {}) }
                    }
                    CharacterFileMenu(labels.cardActions(character.name), enabled && !removing, fileActions(character))
                }
                val error = if (removalFailed) labels.list.error else transferError
                val feedback = error ?: transferNotice.takeUnless { showingAdded }
                if (feedback != null) Text(
                    feedback,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!showingAdded && hasAddedCards) TextButton(
                    onClick = {
                        focus.clearFocus()
                        addedSearch = ""
                        addedFilters = CharacterFilters()
                        addedViewIds = ArrayList(addedCardIds)
                    },
                    enabled = enabled && !removing,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(labels.viewAddedCards) }
            }
        },
        confirmButton = {
            TextButton(onClick = dismissLibrary, enabled = !removing, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (showingAdded) labels.backToAllCards else labels.close)
            }
        },
    )

    pendingRemoval?.let { character ->
        ConfirmRemovalDialog(
            itemName = character.name,
            heading = labels.confirmRemove,
            message = labels.removeMessage,
            removeLabel = labels.remove,
            dismissLabel = labels.cancel,
            onDismiss = { pendingRemoval = null },
            onRemove = {
                pendingRemoval = null
                removalFailed = false
                removing = true
                scope.launch {
                    try {
                        remove(character.id)
                        removals++
                    } catch (failure: Exception) {
                        if (failure is CancellationException) throw failure
                        removalFailed = true
                    } finally {
                        removing = false
                    }
                }
            },
        )
    }
}

@Composable
internal fun <T : Any> CharacterCardList(
    result: Result<List<LibraryCharacter<T>>>?,
    labels: CharacterListLabels,
    search: String,
    onSearch: (String) -> Unit,
    filters: CharacterFilters,
    onFilters: (CharacterFilters) -> Unit,
    enabled: Boolean,
    loadPortrait: (LibraryCharacter<T>) -> ImageBitmap?,
    sourceLabel: @Composable (T) -> String,
    choose: (LibraryCharacter<T>) -> Unit,
    additionalItems: (LazyListScope.(String) -> Boolean)? = null,
    libraryHeading: String? = null,
    modifier: Modifier = Modifier,
    header: (@Composable () -> Unit)? = null,
    selectedContentIds: Set<String>? = null,
    listState: LazyListState = rememberLazyListState(),
    actions: (@Composable (LibraryCharacter<T>) -> Unit)? = null,
) {
    val loaded = result?.getOrNull()
    val query = search.trim()
    val showSearch = additionalItems != null || search.isNotBlank() ||
        loaded != null && (loaded.size > 1 || loaded.any { it.tags.isNotEmpty() })
    val matching = remember(loaded, query, filters) { filterCharacters(loaded.orEmpty(), query, filters) }
    val tags = remember(loaded, filters.tags) {
        characterFilterTags(loaded.orEmpty().asSequence().flatMap { it.tags.asSequence() } + filters.tags)
    }
    val hasFavorites = remember(loaded) { loaded.orEmpty().any { it.favorite } }
    val hasFilters = filters.count > 0
    val showFilterButton = hasFilters || hasFavorites || tags.isNotEmpty()
    var selectingFilters by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    if (selectingFilters) {
        CharacterFilterDialog(
            initial = filters,
            tags = tags,
            favoritesAvailable = hasFavorites,
            labels = labels.filters,
            clearSearchLabel = labels.clear,
            close = { selectingFilters = false },
            apply = { updated ->
                onFilters(updated)
                selectingFilters = false
            },
        )
    }
    val listHeight = if (additionalItems == null && header == null) 256.dp else 336.dp
    LazyColumn(modifier.fillMaxWidth().heightIn(max = listHeight), state = listState) {
        if (header != null) item { header() }
        if (showSearch || showFilterButton) item {
            Column(Modifier.padding(bottom = 8.dp)) {
                if (showSearch) ConversationSearchField(search, onSearch, labels.search, labels.clear)
                if (showFilterButton) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = { focus.clearFocus(); selectingFilters = true },
                            enabled = enabled && loaded != null,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(labels.filters.button(filters.count)) }
                        if (hasFilters) TextButton(
                            onClick = { onFilters(CharacterFilters()) },
                            enabled = enabled,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(labels.filters.clearFilters) }
                    }
                }
            }
        }
        val hasAdditionalMatches = additionalItems?.invoke(this, query) == true
        if (libraryHeading != null && (matching.isNotEmpty() || loaded == null || hasFilters)) {
            item { CharacterListHeading(libraryHeading) }
        }
        when {
            result == null -> item {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(labels.loading, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
            loaded == null -> item { Text(labels.error, color = MaterialTheme.colorScheme.error) }
            hasAdditionalMatches && !hasFilters -> Unit
            loaded.isEmpty() && query.isBlank() && !hasFilters -> item { Text(labels.empty) }
            matching.isEmpty() -> item {
                Text(labels.noMatches, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
        }
        items(matching, key = { it.libraryKey }) { character ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                val checked = selectedContentIds?.contains(character.contentId)
                DropdownMenuItem(
                    leadingIcon = {
                        CharacterAvatar(
                            character.name,
                            imageKey = character.takeIf { it.format != CardFormat.Json },
                            size = 36.dp,
                        ) { loadPortrait(character) }
                    },
                    text = {
                        Column {
                            val distinctNickname = character.speakerName != character.name
                            val nicknameMatches = query.isNotEmpty() && character.speakerName.contains(query, ignoreCase = true)
                            val name = if (distinctNickname && (checked != null || nicknameMatches)) {
                                "${character.speakerName} · ${character.name}"
                            } else character.name
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (character.favorite) Text(
                                    "★",
                                    modifier = Modifier.clearAndSetSemantics { contentDescription = labels.favorited },
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(name, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            val subtitle = when {
                                checked != null && character.descriptionPreview.isNotBlank() -> character.descriptionPreview
                                character.saved -> labels.saved
                                else -> character.source?.let { sourceLabel(it) }.orEmpty()
                            }
                            Text(subtitle, style = MaterialTheme.typography.bodySmall, maxLines = 2,
                                overflow = TextOverflow.Ellipsis)
                            if (character.tags.isNotEmpty()) {
                                val shownTags = character.tags.sortedByDescending {
                                    filters.includesTag(it) || query.isNotEmpty() && it.contains(query, ignoreCase = true)
                                }
                                Text(
                                    shownTags.take(3).joinToString(" · ") { cleanConversationTitle(it) },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    },
                    enabled = enabled,
                    onClick = { choose(character) },
                    trailingIcon = checked?.let { { Checkbox(it, onCheckedChange = null, enabled = enabled) } },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics {
                        if (checked != null) selected = checked
                    },
                )
                actions?.invoke(character)
            }
        }
    }
}

@Composable
internal fun CharacterListHeading(title: String) {
    Text(
        title,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp).semantics { heading() },
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface,
    )
}

internal val LibraryCharacter<*>.libraryKey: String
    get() = if (saved) "saved:$id" else "recent:$id"

@Composable
private fun CharacterFileMenu(title: String, enabled: Boolean, actions: CharacterFileActions) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(
            onClick = { open = true },
            enabled = enabled,
            modifier = Modifier.semantics { contentDescription = title },
        ) {
            Text("⋯", Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.headlineSmall)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            val items = with(actions) {
                listOfNotNull(setup, favorite, history, details) + manage + transfer + listOfNotNull(remove)
            }
            items.forEach { action ->
                DropdownMenuItem(
                    text = { Text(action.title) },
                    enabled = enabled,
                    onClick = { open = false; action.select() },
                )
            }
        }
    }
}
