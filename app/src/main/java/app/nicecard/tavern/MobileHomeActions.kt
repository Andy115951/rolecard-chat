package app.nicecard.tavern

import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import app.nicecard.tavern.ui.AboutAction
import app.nicecard.tavern.ui.ChatGroupLabels
import app.nicecard.tavern.ui.ChatGroupToolsDialog
import app.nicecard.tavern.ui.ChatSelectionItem
import app.nicecard.tavern.ui.ConversationMenuAction
import app.nicecard.tavern.ui.LocalMobileSheet
import app.nicecard.tavern.ui.SavedModelMenu
import app.nicecard.tavern.ui.SavedModelSearchLabels
import app.nicecard.tavern.ui.TavernIcon
import app.nicecard.tavern.ui.TavernIconButton
import app.nicecard.tavern.ui.TavernSymbol

internal class HomeDisplay(private val store: SharedPreferences) {
    var cover by mutableStateOf(store.getBoolean("storyCover", true))
        private set
    var summaries by mutableStateOf(store.getBoolean("summaries", true))
        private set

    fun showCover(value: Boolean) {
        cover = value
        store.edit { putBoolean("storyCover", value) }
    }

    fun showSummaries(value: Boolean) {
        summaries = value
        store.edit { putBoolean("summaries", value) }
    }
}

internal enum class HomePanel { More, Appearance, Start, Models, Import, Filter, ManageChat }

internal class HomeAction(
    val title: String,
    val icon: TavernSymbol,
    val detail: String? = null,
    val startsSection: Boolean = false,
    val select: () -> Unit,
)

@Composable
internal fun HomeActionSheet(
    title: String,
    actions: List<HomeAction>,
    close: () -> Unit,
    about: AboutAction? = null,
    hint: String? = null,
) {
    ChatSettingsBottomSheet(title, back = null, dismiss = close) { dismissThen ->
        if (hint != null) Text(
            hint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        actions.forEachIndexed { index, action ->
            if (action.startsSection && index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            HomeActionRow(action.title, action.icon, action.detail) {
                dismissThen { close(); action.select() }
            }
        }
        if (about != null) {
            HorizontalDivider()
            HomeActionRow(about.title, TavernSymbol.Info, detail = about.version.summary, chevron = true) {
                dismissThen { close(); about.open() }
            }
        }
    }
}

@Composable
internal fun HomeDisplaySheet(display: HomeDisplay, back: () -> Unit, close: () -> Unit) {
    ChatSettingsBottomSheet(stringResource(R.string.home_appearance), back, close) {
        HomeToggle(
            stringResource(R.string.home_summaries), display.summaries,
            stringResource(R.string.home_summary_hint), display::showSummaries,
        )
        HomeToggle(
            stringResource(R.string.home_story_cover), display.cover,
            stringResource(R.string.home_cover_hint), display::showCover,
        )
    }
}

@Composable
internal fun HomeImportSheet(close: () -> Unit, choose: () -> Unit) {
    ChatSettingsBottomSheet(stringResource(R.string.import_history), back = null, dismiss = close) { dismissThen ->
        val colors = MaterialTheme.colorScheme
        Text(
            stringResource(R.string.home_import_explanation), style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
        )
        for ((source, detail) in listOf(
            "Chatbox" to R.string.home_source_chatbox,
            "SillyTavern" to R.string.home_source_tavern,
            stringResource(R.string.home_source_rolecard) to R.string.home_source_rolecard_detail,
        )) {
            Text(source, Modifier.padding(top = 14.dp), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(detail), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
        Button(
            onClick = { dismissThen { close(); choose() } },
            modifier = Modifier.padding(top = 18.dp).fillMaxWidth().heightIn(min = 48.dp),
            shape = MaterialTheme.shapes.medium,
        ) {
            TavernIcon(TavernSymbol.Import, 18.dp)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.home_pick_files))
        }
    }
}

@Composable
internal fun DefaultHomeModelSheet(
    profiles: ConnectionProfiles,
    enabled: Boolean,
    search: SavedModelSearchLabels,
    provider: @Composable (ModelConnection) -> String,
    change: (ConnectionId) -> Unit,
    manage: () -> Unit,
    close: () -> Unit,
) {
    SavedModelMenu(
        open = true,
        models = profiles.entries,
        enabled = enabled,
        searchLabels = search,
        connectionName = provider,
        close = close,
        select = { change(it.id) },
        currentLabel = stringResource(R.string.active_connection),
        selected = profiles.active?.id,
        scopeTitle = stringResource(R.string.app_default_model),
        scopeDescription = stringResource(R.string.model_default_scope),
        scopeAction = ConversationMenuAction(stringResource(R.string.home_manage_models)) { close(); manage() },
        sheet = LocalMobileSheet.current,
    )
}

@Composable
internal fun ChatHomeFooter(
    model: String?,
    enabled: Boolean,
    chooseModel: () -> Unit,
    start: () -> Unit,
    options: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val modelLabel = stringResource(R.string.app_default_model)
    val modelName = model ?: stringResource(R.string.home_no_model)
    val optionsLabel = stringResource(R.string.new_chat_options)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val narrow = maxWidth / LocalDensity.current.fontScale < 280.dp
        val buttonWidth = (maxWidth * 0.50f).coerceIn(154.dp, 226.dp)
        val picker: @Composable (Modifier) -> Unit = { modifier ->
            Row(
                modifier.clip(MaterialTheme.shapes.small)
                    .clickable(enabled = enabled, role = Role.Button, onClick = chooseModel)
                    .heightIn(min = 48.dp).clearAndSetSemantics {
                        contentDescription = "$modelLabel · $modelName"
                        role = Role.Button
                        if (!enabled) disabled()
                        onClick { if (enabled) chooseModel(); enabled }
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f, fill = false)) {
                    Text(
                        modelLabel, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        modelName, style = MaterialTheme.typography.titleSmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(4.dp))
                TavernIcon(TavernSymbol.ChevronDown, 16.dp)
            }
        }
        val button: @Composable (Modifier) -> Unit = { modifier ->
            Surface(
                modifier, shape = RoundedCornerShape(15.dp),
                color = if (enabled) colors.primary else colors.onSurface.copy(alpha = 0.12f),
                contentColor = if (enabled) colors.onPrimary else colors.onSurfaceVariant,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier.weight(1f).clickable(enabled = enabled, role = Role.Button, onClick = start)
                            .heightIn(min = 48.dp).padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    ) {
                        TavernIcon(TavernSymbol.Plus, 20.dp)
                        Text(stringResource(R.string.new_chat), style = MaterialTheme.typography.labelLarge)
                    }
                    Box(Modifier.height(22.dp).width(1.dp).background(LocalContentColor.current.copy(alpha = 0.4f)))
                    TavernIconButton(TavernSymbol.ChevronDown, optionsLabel, options, enabled)
                }
            }
        }
        if (narrow) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                picker(Modifier.fillMaxWidth())
                button(Modifier.fillMaxWidth())
            }
        } else {
            Row(
                Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                picker(Modifier.weight(1f))
                button(Modifier.width(buttonWidth))
            }
        }
    }
}

@Composable
internal fun HomeChatFilters(
    initial: HomeFilters,
    state: TavernState,
    tavern: TavernViewModel,
    groups: List<String>,
    labels: ChatGroupLabels,
    readingChats: Set<String>,
    apply: (HomeFilters) -> Unit,
    close: () -> Unit,
) {
    var draft by rememberSaveable(stateSaver = HomeFilters.Saver) { mutableStateOf(initial) }
    var choosingGroup by rememberSaveable { mutableStateOf(false) }
    if (choosingGroup) {
        val fallback = stringResource(R.string.plain_chat)
        ChatGroupToolsDialog(
            chats = remember(state.conversations, fallback) {
                state.conversations.map {
                    ChatSelectionItem(it.id, it.title.ifBlank { fallback }, it.updatedAt, it.isArchived, it.chatGroup)
                }
            },
            groups = groups,
            selected = draft.group,
            labels = labels,
            busy = state.working,
            error = state.error?.takeIf { it == R.string.error_chat_group }?.let { stringResource(it) },
            select = { draft = draft.copy(group = it) },
            move = { ids, value, done -> tavern.moveToGroup(ids.toSet(), value, done) },
            change = tavern::changeGroup,
            close = { choosingGroup = false },
        )
        return
    }

    val archiveAvailable = initial.archived || state.conversations.any { it.isArchived }
    val draftsAvailable = initial.drafts || state.draftChats.isNotEmpty()
    val readingAvailable = initial.reading || readingChats.isNotEmpty()
    ChatSettingsBottomSheet(stringResource(R.string.conversation_filters), back = null, dismiss = close) { dismissThen ->
        val colors = MaterialTheme.colorScheme
        Text(stringResource(R.string.chat_search_scope), style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
        FlowRow(
            Modifier.fillMaxWidth().padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ConversationSearchScope.entries.forEach { value ->
                FilterChip(
                    selected = draft.scope == value, onClick = { draft = draft.copy(scope = value) },
                    label = { Text(stringResource(when (value) {
                        ConversationSearchScope.All -> R.string.chat_search_scope_all
                        ConversationSearchScope.Titles -> R.string.chat_search_scope_titles
                        ConversationSearchScope.Messages -> R.string.chat_search_scope_messages
                        ConversationSearchScope.Bookmarks -> R.string.chat_search_scope_bookmarks
                    })) },
                )
            }
        }
        HomeActionRow(
            labels.filter, TavernSymbol.Layers,
            when (val group = draft.group) { null -> labels.all; "" -> labels.ungrouped; else -> group },
            chevron = true,
        ) { dismissThen { choosingGroup = true } }
        if (archiveAvailable || draftsAvailable || readingAvailable) HorizontalDivider()
        if (archiveAvailable) HomeToggle(stringResource(R.string.view_archived), draft.archived) {
            draft = draft.copy(archived = it)
        }
        if (draftsAvailable) HomeToggle(stringResource(R.string.chats_with_drafts), draft.drafts) {
            draft = draft.copy(drafts = it)
        }
        if (readingAvailable) HomeToggle(stringResource(R.string.chats_to_resume), draft.reading) {
            draft = draft.copy(reading = it)
        }
        FlowRow(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        ) {
            TextButton(onClick = { draft = HomeFilters() }) { Text(stringResource(R.string.home_clear_filters)) }
            Button(onClick = { dismissThen { apply(draft); close() } }, shape = MaterialTheme.shapes.medium) {
                Text(stringResource(R.string.apply_opening_role))
            }
        }
    }
}
