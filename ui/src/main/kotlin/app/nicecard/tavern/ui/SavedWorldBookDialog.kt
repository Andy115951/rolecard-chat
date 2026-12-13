package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.WorldBookImportResult
import app.nicecard.tavern.WorldBookTrial
import app.nicecard.tavern.WorldBookTrialEdit
import app.nicecard.tavern.MAX_ADDITIONAL_WORLD_BOOKS
import app.nicecard.tavern.MAX_CONVERSATION_TITLE_LENGTH
import app.nicecard.tavern.SavedWorldBook
import app.nicecard.tavern.WorldInfo
import app.nicecard.tavern.cleanConversationTitle
import kotlinx.coroutines.CancellationException
import java.util.TreeSet

internal data class WorldBookImportLabels(
    val imported: @Composable (String) -> String,
    val alreadySaved: @Composable (String) -> String,
    val summary: @Composable (Int, Int, Int) -> String,
    val skippedFiles: @Composable (String) -> String,
    val libraryFull: String,
)

@Composable
internal fun WorldBookImportFeedback(
    result: WorldBookImportResult,
    labels: WorldBookImportLabels,
    limited: String,
) {
    val single = result.imported.singleOrNull()?.takeIf { result.skipped.isEmpty() }
    val added = result.imported.count { it.added }
    val names = result.skipped.asSequence().mapNotNull { it.filename }.take(3).joinToString()
    Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        Text(
            if (single != null) {
                if (single.added) labels.imported(single.book.name) else labels.alreadySaved(single.book.name)
            } else labels.summary(added, result.imported.size - added, result.skipped.size),
        )
        if (names.isNotEmpty()) Text(
            labels.skippedFiles(names),
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (result.skipped.any { it.libraryFull }) Text(labels.libraryFull, style = MaterialTheme.typography.bodySmall)
        if (result.imported.any { it.limited }) Text(limited, style = MaterialTheme.typography.bodySmall)
    }
}

internal data class SavedWorldBookLabels(
    val title: String,
    val search: String,
    val empty: String,
    val noMatches: String,
    val saveCurrent: String,
    val name: String,
    val saved: String,
    val importResult: WorldBookImportLabels,
    val replaceSaved: String,
    val editSaved: String,
    val editScope: String,
    val trialScope: String,
    val removeEntryMessage: String,
    val saveHint: String,
    val apply: String,
    val startChat: String,
    val attach: String,
    val batchAttach: String,
    val batchAttachAction: @Composable (Int) -> String,
    val batchAttachCapacity: @Composable (Int, Int) -> String,
    val refreshAttachment: String,
    val confirmRefreshAttachment: String,
    val refreshAttachmentMessage: String,
    val attachmentLimit: String,
    val defaultBook: String,
    val setDefault: String,
    val clearDefault: String,
    val defaultHint: String,
    val removeSaved: String,
    val confirmRemoval: String,
    val removalMessage: String,
    val unavailable: String,
)

internal data class SavedWorldBookControls(
    val load: suspend () -> List<SavedWorldBook>,
    val remove: (SavedWorldBook, () -> Unit) -> Unit,
    val edit: (SavedWorldBook, (WorldInfo) -> WorldInfo, (List<SavedWorldBook>) -> Unit) -> Unit,
    val trial: @Composable (String, (String) -> Unit, suspend (String, WorldBookTrialEdit?) -> WorldBookTrial) -> WorldBookTrialControls,
    val setDefault: (SavedWorldBook?, () -> Unit) -> Unit,
    val error: String?,
    val save: ((String, SavedWorldBook?, () -> Unit) -> Unit)? = null,
    val apply: ((SavedWorldBook, Boolean, () -> Unit) -> Unit)? = null,
    val attach: ((SavedWorldBook, () -> Unit) -> Unit)? = null,
    val attachMultiple: ((List<SavedWorldBook>, () -> Unit) -> Unit)? = null,
    val startChat: ((SavedWorldBook, () -> Unit) -> Unit)? = null,
    val importPicker: (@Composable ((WorldBookImportResult) -> Unit) -> (() -> Unit))? = null,
)

@Composable
internal fun SavedWorldBookDialog(
    world: WorldInfo?,
    attachedNames: List<String>,
    labels: WorldInfoLabels,
    controls: SavedWorldBookControls,
    busy: Boolean,
    done: () -> Unit,
    close: () -> Unit,
    closeLabel: String = labels.source.back,
) {
    val text = labels.savedBooks
    var revision by rememberSaveable { mutableIntStateOf(0) }
    var search by rememberSaveable { mutableStateOf("") }
    var selectedName by rememberSaveable { mutableStateOf<String?>(null) }
    var choosingMultiple by rememberSaveable { mutableStateOf(false) }
    var naming by rememberSaveable { mutableStateOf(false) }
    var editingBook by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var removing by rememberSaveable { mutableStateOf(false) }
    var refreshingAttachment by rememberSaveable { mutableStateOf(false) }
    var saved by rememberSaveable { mutableStateOf(false) }
    var importResult by remember { mutableStateOf<WorldBookImportResult?>(null) }
    val pickImport = controls.importPicker?.invoke { imported ->
        importResult = imported
        saved = false
        search = ""
        revision++
    }
    var result by remember { mutableStateOf<Result<List<SavedWorldBook>>?>(null) }
    LaunchedEffect(revision) {
        result = null
        result = try {
            Result.success(controls.load())
        } catch (failure: Exception) {
            if (failure is CancellationException) throw failure
            Result.failure(failure)
        }
    }
    val books = result?.getOrNull()
    val selected = books?.firstOrNull { it.name == selectedName }
    val slots = (MAX_ADDITIONAL_WORLD_BOOKS - attachedNames.size).coerceAtLeast(0)
    val attachable = remember(books, world?.name, attachedNames) {
        val usedNames = TreeSet(String.CASE_INSENSITIVE_ORDER)
        world?.let { usedNames.add(it.name) }
        usedNames.addAll(attachedNames)
        books.orEmpty().filter { it.name !in usedNames }
    }
    if (choosingMultiple && controls.attachMultiple != null && books != null) {
        AttachSavedWorldBooksDialog(
            books = attachable,
            slots = slots,
            labels = labels,
            busy = busy,
            error = controls.error,
            close = { choosingMultiple = false },
            attach = { controls.attachMultiple(it, done) },
        )
        return
    }
    if (editingBook && selected != null) {
        SavedWorldBookEditor(
            selected, labels, busy, controls,
            update = { edit, complete ->
                controls.edit(selected, edit) { updated ->
                    result = Result.success(updated)
                    complete()
                }
            },
            close = { editingBook = false },
        )
        return
    }
    if (removing && selected != null) {
        ConfirmRemovalDialog(
            itemName = selected.name, heading = text.confirmRemoval, message = text.removalMessage,
            removeLabel = text.removeSaved, dismissLabel = labels.entry.cancel,
            onDismiss = { removing = false },
            onRemove = {
                removing = false
                controls.remove(selected) { selectedName = null; revision++ }
            },
        )
        return
    }
    if (refreshingAttachment && selected != null && controls.attach != null) {
        ConfirmRemovalDialog(
            itemName = selected.name, heading = text.confirmRefreshAttachment, message = text.refreshAttachmentMessage,
            removeLabel = text.refreshAttachment, dismissLabel = labels.entry.cancel,
            onDismiss = { refreshingAttachment = false },
            onRemove = {
                refreshingAttachment = false
                controls.attach(selected, done)
            },
        )
        return
    }
    val dismiss = {
        when {
            naming -> naming = false
            selectedName != null -> selectedName = null
            else -> close()
        }
    }
    val cleanName = cleanConversationTitle(name)
    val previous = books?.firstOrNull { it.name.equals(cleanName, ignoreCase = true) }
    val namingBook = naming && world != null
    val query = search.trim()
    val matches = books.orEmpty().filter { it.name.contains(query, ignoreCase = true) }
    AlertDialog(
        onDismissRequest = { if (!busy) dismiss() },
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.9f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(if (namingBook) text.saveCurrent else selected?.name ?: text.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (result == null || busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                when {
                    result == null -> Unit
                    books == null -> Text(text.unavailable, color = MaterialTheme.colorScheme.error)
                    namingBook -> OutlinedTextField(
                        name, { if (it.length <= MAX_CONVERSATION_TITLE_LENGTH) name = it },
                        label = { Text(text.name) }, enabled = !busy, singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        supportingText = { Text(text.saveHint) },
                    )
                    selected != null -> Column(
                        Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()),
                    ) {
                        TextButton(
                            onClick = { editingBook = true }, enabled = !busy,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(text.editSaved) }
                        if (world != null) Text(labels.source.mergeDescription)
                        if (controls.attach != null && (world != null || attachedNames.isNotEmpty())) {
                            val attached = attachedNames.any { it.equals(selected.name, ignoreCase = true) }
                            val hasRoom = attached || attachedNames.size < MAX_ADDITIONAL_WORLD_BOOKS
                            TextButton(
                                onClick = {
                                    if (attached) refreshingAttachment = true else controls.attach(selected, done)
                                },
                                enabled = !busy && hasRoom,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) { Text(if (attached) text.refreshAttachment else text.attach) }
                            if (!hasRoom) Text(text.attachmentLimit, style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(
                            onClick = {
                                controls.setDefault(selected.takeUnless(SavedWorldBook::defaultForNewChats)) { revision++ }
                            },
                            enabled = !busy,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(if (selected.defaultForNewChats) text.clearDefault else text.setDefault) }
                        if (selected.defaultForNewChats) {
                            Text(text.defaultHint, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                        }
                        TextButton(
                            onClick = { removing = true }, enabled = !busy,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(text.removeSaved) }
                    }
                    else -> LazyColumn(
                        Modifier.fillMaxWidth().heightIn(max = 340.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (controls.attachMultiple != null && attachable.size > 1 && slots > 1) item {
                            TextButton(
                                onClick = { choosingMultiple = true },
                                enabled = !busy,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) { Text(text.batchAttach) }
                        }
                        if (books.isNotEmpty() || search.isNotEmpty()) item {
                            ConversationSearchField(search, { search = it }, text.search, labels.clear)
                        }
                        if (saved) item {
                            Text(text.saved, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                        }
                        if (!busy && controls.error == null) importResult?.let { result ->
                            item { WorldBookImportFeedback(result, text.importResult, labels.limited) }
                        }
                        when {
                            books.isEmpty() -> item { Text(text.empty) }
                            matches.isEmpty() -> item { Text(text.noMatches) }
                            else -> items(matches, key = { it.name }) { book ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(book.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            if (book.defaultForNewChats) {
                                                Text(text.defaultBook, style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    },
                                    onClick = { selectedName = book.name; saved = false },
                                    enabled = !busy,
                                    modifier = Modifier.heightIn(min = 48.dp),
                                )
                            }
                        }
                    }
                }
                controls.error?.let {
                    Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                when {
                    namingBook && controls.save != null -> TextButton(
                        onClick = {
                            controls.save(cleanName, previous) {
                                naming = false
                                saved = true
                                search = ""
                                revision++
                            }
                        },
                        enabled = cleanName.isNotEmpty() && books != null && !busy,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(if (previous == null) labels.entry.save else text.replaceSaved) }
                    selected != null && controls.startChat != null -> Button(
                        onClick = { controls.startChat(selected, done) },
                        enabled = !busy,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(text.startChat) }
                    selected != null && controls.apply != null -> {
                        TextButton(
                            onClick = { controls.apply(selected, false, done) },
                            enabled = !busy, modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(if (world == null) text.apply else labels.source.replace) }
                        if (world != null) TextButton(
                            onClick = { controls.apply(selected, true, done) },
                            enabled = !busy, modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(labels.source.merge) }
                    }
                    pickImport != null -> Button(
                        onClick = pickImport,
                        enabled = books != null && !busy,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(labels.importFile) }
                    world != null && books != null && controls.save != null -> TextButton(
                        onClick = { name = world.name; naming = true; saved = false },
                        enabled = !busy, modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(text.saveCurrent) }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = dismiss, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (namingBook || selected != null) labels.entry.cancel else closeLabel)
            }
        },
    )
}

@Composable
private fun AttachSavedWorldBooksDialog(
    books: List<SavedWorldBook>,
    slots: Int,
    labels: WorldInfoLabels,
    busy: Boolean,
    error: String?,
    close: () -> Unit,
    attach: (List<SavedWorldBook>) -> Unit,
) {
    val text = labels.savedBooks
    var search by rememberSaveable { mutableStateOf("") }
    var names by rememberSaveable { mutableStateOf(emptyArray<String>()) }
    val booksByName = remember(books) { books.associateBy(SavedWorldBook::name) }
    val term = search.trim()
    val matches = remember(books, term) { books.filter { it.name.contains(term, ignoreCase = true) } }
    AlertDialog(
        onDismissRequest = { if (!busy) close() },
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.9f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(text.batchAttach) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ConversationSearchField(search, { search = it }, text.search, labels.clear, enabled = !busy)
                Text(
                    text.batchAttachCapacity(names.size, (slots - names.size).coerceAtLeast(0)),
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (matches.isEmpty()) Text(text.noMatches, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                    items(matches, key = SavedWorldBook::name) { book ->
                        val checked = book.name in names
                        val enabled = !busy && (checked || names.size < slots)
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
                                value = checked,
                                enabled = enabled,
                                role = Role.Checkbox,
                                onValueChange = { selected ->
                                    names = if (selected) names + book.name else names.filterNot { it == book.name }.toTypedArray()
                                },
                            ),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = checked, enabled = enabled, onCheckedChange = null)
                            Text(book.name, Modifier.padding(vertical = 8.dp))
                        }
                    }
                }
                error?.let {
                    Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { attach(names.map(booksByName::getValue)) },
                enabled = !busy && names.isNotEmpty() && names.size <= slots && names.all(booksByName::containsKey),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(text.batchAttachAction(names.size)) }
        },
        dismissButton = {
            TextButton(onClick = close, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.source.back) }
        },
    )
}
