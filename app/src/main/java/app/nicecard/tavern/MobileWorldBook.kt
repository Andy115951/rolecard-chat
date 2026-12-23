package app.nicecard.tavern

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.nicecard.tavern.ui.ConversationSearchBar
import app.nicecard.tavern.ui.TavernIcon
import app.nicecard.tavern.ui.TavernIconButton
import app.nicecard.tavern.ui.TavernSymbol
import app.nicecard.tavern.ui.WorldBrowser
import app.nicecard.tavern.ui.WorldEntryFilter
import app.nicecard.tavern.ui.displayTitle
import app.nicecard.tavern.ui.matchesWorldEntrySearch

@Composable
internal fun MobileWorldBook(page: WorldBrowser) {
    val labels = page.labels
    val colors = MaterialTheme.colorScheme
    val book = page.book
    val enabled = !page.saving
    var selecting by rememberSaveable { mutableStateOf(false) }
    val term = page.search.trim()
    val matches = remember(page.entries, term) {
        if (term.isEmpty()) page.entries else page.entries.filter { it.matchesWorldEntrySearch(term) }
    }
    val largeType = LocalDensity.current.fontScale >= 1.4f
    val canTest = page.primary != null || page.attached.isNotEmpty() || page.hasCardEntries
    WorldPage(
        title = labels.title, back = page.close, busy = page.saving,
        actions = {
            val pickBook = stringResource(R.string.reader_world_pick)
            if (largeType) {
                TavernIconButton(TavernSymbol.Book, pickBook, { selecting = true }, enabled)
            } else TextButton(onClick = { selecting = true }, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(pickBook)
            }
            BookMenu(page)
        },
        footer = {
            TextButton(
                onClick = page.trial, enabled = enabled && canTest,
                modifier = Modifier.weight(if (largeType) 0.45f else 0.38f).heightIn(min = 48.dp),
                contentPadding = PaddingValues(8.dp),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.textButtonColors(containerColor = colors.surfaceContainer),
            ) { Text(stringResource(R.string.world_trial_run), textAlign = TextAlign.Center) }
            WorldPrimaryButton(
                enabled && book?.canAddEntry != false, { page.edit(null) }, Modifier.weight(if (largeType) 0.55f else 0.62f),
            ) {
                if (!largeType) TavernIcon(TavernSymbol.Plus, 18.dp)
                Text(labels.entry.add, Modifier.padding(start = if (largeType) 0.dp else 5.dp), textAlign = TextAlign.Center)
            }
        },
    ) {
        LazyColumn(state = page.listState, contentPadding = PaddingValues(bottom = 12.dp)) {
            if (page.saving) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            if (page.error != null) item { Text(page.error, color = colors.error) }
            if (book == null) {
                item { NoWorldBook(page) }
            } else {
                item(key = "book") { BookSummary(page, book) { selecting = true } }
                if (book.limited) item { Text(labels.limited, style = MaterialTheme.typography.bodySmall) }
                if (!book.canAddEntry) item { Text(labels.atLimit, style = MaterialTheme.typography.bodySmall) }
                if (book.entries.isNotEmpty()) {
                    item(key = "search") {
                        ConversationSearchBar(
                            page.search, page.changeSearch, if (largeType) labels.search else stringResource(R.string.reader_world_search),
                            labels.clear, stringResource(R.string.reader_world_filter),
                            selectedCount = if (page.filter == WorldEntryFilter.All) 0 else 1,
                        ) {
                            WorldEntryFilter.entries.forEach { filter ->
                                FilterChip(
                                    selected = page.filter == filter,
                                    onClick = { page.changeFilter(filter) },
                                    label = { Text(filterTitle(filter)) },
                                    enabled = enabled,
                                )
                            }
                        }
                    }
                }
                item(key = "entries") {
                    FlowRow(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.SpaceBetween,
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (page.filter == WorldEntryFilter.All) stringResource(R.string.reader_world_list)
                            else filterTitle(page.filter),
                            Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall,
                        )
                        if (book.entries.size > 1) TextButton(
                            onClick = page.manage, enabled = enabled && matches.isNotEmpty(),
                            modifier = Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 3.dp),
                        ) { Text(stringResource(R.string.reader_world_manage)) }
                    }
                }
                if (matches.isEmpty()) item {
                    Text(if (book.entries.isEmpty()) labels.empty else labels.noMatches, color = colors.onSurfaceVariant)
                    if (page.search.isNotEmpty() || page.filter != WorldEntryFilter.All) TextButton(
                        onClick = { page.changeSearch(""); page.changeFilter(WorldEntryFilter.All) },
                    ) { Text(stringResource(R.string.reader_world_filter_reset)) }
                }
                items(matches, key = { "entry:" + it.id }) { entry ->
                    val detail = entry.details
                    val separator = stringResource(R.string.reader_world_separator)
                    val subtitle = when {
                        !detail.enabled -> labels.entry.disabled
                        detail.alwaysOn -> labels.entry.alwaysOn
                        else -> stringResource(R.string.reader_world_keywords, detail.keywords.joinToString(separator))
                    }
                    BookRow(entry.displayTitle(), subtitle, enabled = enabled) { page.edit(entry.id) }
                    HorizontalDivider(color = colors.outlineVariant)
                }
            }
        }
    }
    if (selecting) BookPicker(page, close = { selecting = false })
}

@Composable
private fun filterTitle(filter: WorldEntryFilter) = stringResource(when (filter) {
    WorldEntryFilter.All -> R.string.reader_world_all
    WorldEntryFilter.Enabled -> R.string.reader_world_on
    WorldEntryFilter.Always -> R.string.world_entry_always
    WorldEntryFilter.Disabled -> R.string.world_entry_disabled
})

@Composable
private fun BookSummary(page: WorldBrowser, book: WorldInfo, select: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val count = remember(page.primary, page.attached, page.hasCardEntries) {
        enabledBooks(page.primary, page.attached) + if (page.hasCardEntries) 1 else 0
    }
    val status = when (count) {
        0 -> stringResource(R.string.reader_world_none)
        1 -> stringResource(R.string.reader_world_one)
        else -> stringResource(R.string.reader_world_many, count)
    }
    Surface(
        onClick = select, enabled = !page.saving,
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 14.dp),
        shape = MaterialTheme.shapes.large, color = colors.surfaceContainer,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(12.dp)) {
            val stack = LocalDensity.current.fontScale > 1.15f || maxWidth < 292.dp
            Row(
                Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BookIcon()
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(book.name, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.reader_world_count, book.entries.size), style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                    if (stack) Text(status, color = colors.primary, style = MaterialTheme.typography.labelMedium)
                }
                CompositionLocalProvider(LocalContentColor provides colors.primary) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        if (!stack) Text(status, style = MaterialTheme.typography.labelMedium)
                        TavernIcon(TavernSymbol.ChevronDown, 16.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun BookIcon() {
    Surface(
        Modifier.size(52.dp), shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.primary,
    ) {
        Box(contentAlignment = Alignment.Center) { TavernIcon(TavernSymbol.Book, 26.dp) }
    }
}

@Composable
private fun NoWorldBook(page: WorldBrowser) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().padding(top = 36.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BookIcon()
        val title = if (page.attached.isNotEmpty() || page.hasCardEntries) {
            R.string.reader_world_no_main
        } else R.string.reader_world_empty
        Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.reader_world_no_book), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        TextButton(onClick = { page.importFile(false) }, enabled = !page.saving) { Text(page.labels.importFile) }
        TextButton(onClick = page.library, enabled = !page.saving) { Text(page.labels.savedBooks.title) }
        if (page.embedded != null) TextButton(onClick = page.embedded, enabled = !page.saving) { Text(page.labels.embedded.title) }
    }
}

@Composable
private fun BookMenu(page: WorldBrowser) {
    var open by remember { mutableStateOf(false) }
    val labels = page.labels
    Box {
        TavernIconButton(TavernSymbol.More, stringResource(R.string.reader_world_menu), { open = true }, !page.saving)
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            @Composable
            fun Option(name: String, action: () -> Unit) {
                DropdownMenuItem(text = { Text(name) }, onClick = { open = false; action() })
            }
            if (page.book != null) Option(labels.book.title, page.settings)
            Option(labels.savedBooks.title, page.library)
            if (page.embedded != null) Option(labels.embedded.title, page.embedded)
            if (page.selected == null) {
                Option(labels.source.copy, page.sources)
                Option(if (page.primary == null) labels.importFile else labels.replaceFile) { page.importFile(false) }
                if (page.primary != null) Option(labels.mergeFile) { page.importFile(true) }
            }
            if (page.book != null) {
                Option(labels.exportFile, page.export)
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text(if (page.selected == null) labels.remove else labels.detachBook, color = MaterialTheme.colorScheme.error) },
                    onClick = { open = false; page.remove() },
                )
            }
        }
    }
}

@Composable
private fun BookPicker(page: WorldBrowser, close: () -> Unit) {
    ChatSettingsBottomSheet(stringResource(R.string.reader_world_switch), back = null, dismiss = close) { dismissThen ->
        @Composable
        fun Option(title: String, subtitle: String, current: Boolean, select: () -> Unit) {
            BookRow(title, subtitle, enabled = !page.saving, checked = current) {
                dismissThen { close(); select() }
            }
        }
        if (page.primary != null) {
            Option(page.primary.name, stringResource(R.string.reader_world_main), page.selected == null) { page.choose(null) }
        } else if (page.attached.isNotEmpty()) {
            Option(stringResource(R.string.reader_world_new), page.labels.entry.add, false) { page.choose(null) }
        }
        page.attached.forEach { book ->
            Option(book.name, stringResource(R.string.reader_world_attach), book.name == page.selected) { page.choose(book.name) }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        if (page.embedded != null) TextButton(onClick = { dismissThen { close(); page.embedded() } }) {
            Text(page.labels.embedded.title)
        }
        TextButton(onClick = { dismissThen { close(); page.library() } }) { Text(page.labels.savedBooks.title) }
        if (page.primary == null) TextButton(onClick = { dismissThen { close(); page.importFile(false) } }) {
            Text(page.labels.importFile)
        }
    }
}

@Composable
private fun BookRow(
    title: String,
    subtitle: String,
    enabled: Boolean,
    checked: Boolean? = null,
    click: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().heightIn(min = 62.dp)
            .then(if (checked == null) Modifier else Modifier.semantics { selected = checked })
            .clickable(enabled = enabled, role = Role.Button, onClick = click).padding(horizontal = 2.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        CompositionLocalProvider(LocalContentColor provides if (checked == true) colors.primary else colors.onSurfaceVariant) {
            if (checked == true) TavernIcon(TavernSymbol.Check, 18.dp)
            else if (checked == null) TavernIcon(TavernSymbol.ChevronNext, 16.dp)
        }
    }
}
