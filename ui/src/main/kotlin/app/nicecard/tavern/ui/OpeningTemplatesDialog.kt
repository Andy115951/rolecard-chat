package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.ConnectionProfiles
import app.nicecard.tavern.GroupOpeningSelection
import app.nicecard.tavern.ModelConnection
import app.nicecard.tavern.OpeningChatSettings
import app.nicecard.tavern.OpeningTemplateChoices
import app.nicecard.tavern.OpeningTemplateDetails
import app.nicecard.tavern.OpeningTemplateGreeting
import app.nicecard.tavern.OpeningTemplateLaunchModel
import app.nicecard.tavern.OpeningTemplateSummary
import app.nicecard.tavern.OpeningWorldBook
import app.nicecard.tavern.UserRole
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.UUID

internal data class OpeningTemplateLabels(
    val title: String,
    val empty: String,
    val search: String,
    val noMatches: String,
    val close: String,
    val start: (String) -> String,
    val startChat: String,
    val actions: (String) -> String,
    val details: String,
    val editSetup: String,
    val defaultOpening: String,
    val setupSaved: String,
    val setupSaveError: String,
    val characters: String,
    val freeChat: String,
    val player: (UserRole) -> String,
    val editRole: String,
    val books: String,
    val presets: String,
    val model: String,
    val followDefault: String,
    val unavailableModel: String,
    val chooseModel: String,
    val modelForChat: String,
    val missingSavedModel: String,
    val connectLater: String,
    val pin: String,
    val unpin: String,
    val pinned: String,
    val pinError: String,
    val rename: String,
    val name: String,
    val renameError: String,
    val save: String,
    val cancel: String,
    val remove: String,
    val removeTitle: String,
    val removeMessage: String,
    val loadError: String,
    val detailsError: String,
    val removeError: String,
)

private data class OpeningTemplateModelPrompt(
    val template: OpeningTemplateSummary,
    val unavailable: Boolean,
    val choices: OpeningTemplateChoices,
)

private val templateGreetingSaver = listSaver<OpeningTemplateGreeting?, Any>(
    save = { choice ->
        when (val selection = choice?.selection) {
            null -> if (choice == null) emptyList() else listOf(false)
            else -> listOf(selection.cardContentId, selection.index)
        }
    },
    restore = { fields ->
        when (fields.size) {
            2 -> OpeningTemplateGreeting(GroupOpeningSelection(fields[0] as String, fields[1] as Int))
            1 -> OpeningTemplateGreeting(null)
            else -> null
        }
    },
)

@Composable
internal fun OpeningTemplateShortcuts(
    templates: List<OpeningTemplateSummary>,
    label: String,
    enabled: Boolean,
    select: (OpeningTemplateSummary) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pinned = remember(templates) { templates.filter(OpeningTemplateSummary::pinned) }
    if (pinned.isEmpty()) return
    Column(modifier.fillMaxWidth()) {
        Text(
            label,
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(pinned, key = { it.id.toString() }) { template ->
                AssistChip(
                    onClick = { select(template) },
                    label = { Text(template.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    enabled = enabled,
                    modifier = Modifier.widthIn(max = 200.dp).heightIn(min = 48.dp),
                )
            }
        }
    }
}

@Composable
internal fun OpeningTemplatesDialog(
    labels: OpeningTemplateLabels,
    groupOpeningLabels: GroupOpeningLabels,
    roundOrderLabels: ReplyRoundLabels,
    roleLabels: UserRoleLabels,
    savedRoles: List<UserRole>,
    modelSearchLabels: SavedModelSearchLabels,
    busy: Boolean,
    launchError: String?,
    profiles: ConnectionProfiles,
    load: suspend () -> List<OpeningTemplateSummary>,
    details: suspend (UUID, UserRole?, List<String>?) -> OpeningTemplateDetails,
    settingsOverride: OpeningChatSettings?,
    changeSettings: (OpeningChatSettings?) -> Unit,
    editSettings: @Composable (OpeningSettingsEdit) -> Unit,
    saveSetup: suspend (UUID, UserRole?, OpeningChatSettings?, OpeningTemplateGreeting?, List<String>?) -> Unit,
    rename: suspend (UUID, String) -> String,
    setPinned: suspend (UUID, Boolean) -> Unit,
    remove: suspend (UUID) -> Unit,
    start: (id: UUID, choices: OpeningTemplateChoices, onModelUnavailable: () -> Unit) -> Job?,
    connectionName: @Composable (ModelConnection) -> String,
    close: () -> Unit,
    shortcut: OpeningTemplateSummary? = null,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var revision by remember { mutableIntStateOf(0) }
    var removing by remember { mutableStateOf(false) }
    var changingPin by remember { mutableStateOf(false) }
    var listError by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<OpeningTemplateSummary?>(null) }
    var previewId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingSetup by rememberSaveable { mutableStateOf(false) }
    var savingSetup by remember { mutableStateOf(false) }
    var setupSaveFailed by remember { mutableStateOf(false) }
    var setupSaved by remember { mutableStateOf(false) }
    var openingOverride by rememberSaveable(stateSaver = templateGreetingSaver) { mutableStateOf<OpeningTemplateGreeting?>(null) }
    var roundOrderOverride by rememberSaveable { mutableStateOf<ArrayList<String>?>(null) }
    var roleOverride by rememberSaveable(stateSaver = userRoleSaver) { mutableStateOf<UserRole?>(null) }
    var modelPrompt by remember { mutableStateOf<OpeningTemplateModelPrompt?>(null) }
    var renaming by remember { mutableStateOf<OpeningTemplateSummary?>(null) }
    var savingName by remember { mutableStateOf(false) }
    var renameError by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val loaded by produceState<Result<List<OpeningTemplateSummary>>?>(null, revision) {
        value = try {
            Result.success(load())
        } catch (failure: Exception) {
            if (failure is CancellationException) throw failure
            Result.failure(failure)
        }
    }
    val locked = busy || removing || changingPin || savingName || savingSetup
    fun openSetup(template: OpeningTemplateSummary, edit: Boolean) {
        openingOverride = null
        roundOrderOverride = null
        roleOverride = null
        changeSettings(null)
        setupSaved = false
        setupSaveFailed = false
        editingSetup = edit
        previewId = template.id.toString()
    }
    fun closeSetup() {
        changeSettings(null)
        previewId = null
    }
    fun saveEditedSetup(id: UUID, changes: OpeningTemplateChoices) {
        if (savingSetup) return
        savingSetup = true
        setupSaveFailed = false
        scope.launch {
            try {
                saveSetup(id, changes.roleOverride, changes.settings, changes.opening, changes.replyRoundOrder)
                setupSaved = true
                closeSetup()
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                setupSaveFailed = true
            } finally {
                savingSetup = false
            }
        }
    }
    fun startTemplate(
        template: OpeningTemplateSummary,
        choices: OpeningTemplateChoices = OpeningTemplateChoices(),
    ): Job? = start(template.id, choices) {
        modelPrompt = OpeningTemplateModelPrompt(template, unavailable = true, choices = choices)
    }
    var launchingShortcut by remember(shortcut?.id) { mutableStateOf(shortcut != null) }
    LaunchedEffect(shortcut?.id) {
        if (shortcut != null) {
            startTemplate(shortcut)?.join()
            launchingShortcut = false
        }
    }
    modelPrompt?.let { prompt ->
        key(prompt.template.id) {
            var attempted by remember { mutableStateOf(false) }
            fun open(modelOverride: String?) {
                attempted = true
                startTemplate(prompt.template, prompt.choices.copy(model = OpeningTemplateLaunchModel(modelOverride)))
            }
            ModelRecoveryDialog(
                models = profiles.entries,
                title = labels.modelForChat,
                searchLabels = modelSearchLabels,
                message = labels.missingSavedModel.takeIf { prompt.unavailable },
                confirm = labels.startChat,
                cancel = labels.cancel,
                enabled = !locked,
                error = launchError.takeIf { attempted },
                connectionName = connectionName,
                dismiss = {
                    modelPrompt = null
                    if (shortcut != null) close()
                },
                sendWithModel = { id -> profiles.find(id)?.let { open(it.storageKey) } },
                defaultChoice = DefaultModelRecoveryChoice(
                    label = if (profiles.active == null) labels.connectLater else labels.followDefault,
                    model = profiles.active?.model,
                    select = { open(null) },
                ),
            )
        }
        return
    }
    if (launchingShortcut) return
    loaded?.getOrNull()?.firstOrNull { it.id.toString() == previewId }?.let { template ->
        OpeningTemplatePreview(
            template = template,
            labels = labels,
            profiles = profiles,
            busy = locked,
            error = if (editingSetup) labels.setupSaveError.takeIf { setupSaveFailed } else launchError,
            load = details,
            groupOpeningLabels = groupOpeningLabels,
            roundOrderLabels = roundOrderLabels,
            roleLabels = roleLabels,
            savedRoles = savedRoles,
            roleOverride = roleOverride,
            applyRole = { roleOverride = it },
            settingsOverride = settingsOverride,
            changeSettings = changeSettings,
            editSettings = editSettings,
            openingOverride = openingOverride,
            applyOpening = { openingOverride = it },
            roundOrderOverride = roundOrderOverride,
            applyRoundOrder = { roundOrderOverride = it?.let(::ArrayList) },
            start = { choices -> startTemplate(template, choices) },
            chooseModel = { choices -> modelPrompt = OpeningTemplateModelPrompt(template, unavailable = false, choices = choices) },
            save = if (editingSetup) { changes -> saveEditedSetup(template.id, changes) } else null,
            close = ::closeSetup,
        )
        return
    }
    renaming?.let { template ->
        EditChatLabelDialog(
            initialValue = template.name,
            heading = labels.rename,
            fieldLabel = labels.name,
            saveLabel = labels.save,
            dismissLabel = labels.cancel,
            saving = savingName,
            error = renameError,
            onDismiss = { renaming = null },
            onSave = { name ->
                savingName = true
                renameError = null
                scope.launch {
                    try {
                        val finalName = rename(template.id, name)
                        if (!finalName.contains(query.trim(), ignoreCase = true)) query = ""
                        revision++
                        renaming = null
                    } catch (failure: Exception) {
                        if (failure is CancellationException) throw failure
                        renameError = labels.renameError
                    } finally {
                        savingName = false
                    }
                }
            },
        )
        return
    }
    AlertDialog(
        onDismissRequest = { if (!locked) close() },
        title = { Text(labels.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (locked || loaded == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                val error = when {
                    loaded?.isFailure == true -> labels.loadError
                    else -> listError ?: launchError
                }
                if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
                if (setupSaved) Text(labels.setupSaved, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                val templates = loaded?.getOrNull()
                if (templates?.isEmpty() == true) Text(labels.empty)
                if (templates != null && (templates.size > 4 || query.isNotEmpty())) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(labels.search) },
                        enabled = !locked,
                        singleLine = true,
                    )
                }
                val term = query.trim()
                val matches = templates.orEmpty().filter { it.name.contains(term, ignoreCase = true) }
                if (term.isNotEmpty() && templates?.isNotEmpty() == true && matches.isEmpty()) Text(labels.noMatches)
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 340.dp), state = listState) {
                    items(matches, key = { it.id.toString() }) { template ->
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(
                                onClick = { listError = null; startTemplate(template) },
                                enabled = !locked,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) {
                                Column(Modifier.fillMaxWidth()) {
                                    Text(labels.start(template.name), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    if (template.pinned) Text(
                                        labels.pinned,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            ConversationOverflowMenu(
                                description = labels.actions(template.name),
                                enabled = !locked,
                                actions = listOf(
                                    ConversationMenuAction(labels.details) { openSetup(template, edit = false) },
                                    ConversationMenuAction(labels.editSetup) { openSetup(template, edit = true) },
                                    ConversationMenuAction(if (template.pinned) labels.unpin else labels.pin) {
                                        changingPin = true
                                        listError = null
                                        scope.launch {
                                            try {
                                                setPinned(template.id, !template.pinned)
                                                revision++
                                            } catch (failure: Exception) {
                                                if (failure is CancellationException) throw failure
                                                listError = labels.pinError
                                            } finally {
                                                changingPin = false
                                            }
                                        }
                                    },
                                    ConversationMenuAction(labels.rename) {
                                        renameError = null
                                        renaming = template
                                    },
                                    ConversationMenuAction(labels.remove) { pending = template },
                                ),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = close, enabled = !locked) { Text(labels.close) } },
    )
    pending?.let { template ->
        ConfirmRemovalDialog(
            itemName = template.name,
            heading = labels.removeTitle,
            message = labels.removeMessage,
            removeLabel = labels.remove,
            dismissLabel = labels.close,
            onDismiss = { pending = null },
            onRemove = {
                pending = null
                removing = true
                listError = null
                scope.launch {
                    try {
                        remove(template.id)
                        revision++
                    } catch (failure: Exception) {
                        if (failure is CancellationException) throw failure
                        listError = labels.removeError
                    } finally {
                        removing = false
                    }
                }
            },
        )
    }
}

@Composable
private fun OpeningTemplatePreview(
    template: OpeningTemplateSummary,
    labels: OpeningTemplateLabels,
    profiles: ConnectionProfiles,
    busy: Boolean,
    error: String?,
    load: suspend (UUID, UserRole?, List<String>?) -> OpeningTemplateDetails,
    groupOpeningLabels: GroupOpeningLabels,
    roundOrderLabels: ReplyRoundLabels,
    roleLabels: UserRoleLabels,
    savedRoles: List<UserRole>,
    roleOverride: UserRole?,
    applyRole: (UserRole?) -> Unit,
    settingsOverride: OpeningChatSettings?,
    changeSettings: (OpeningChatSettings) -> Unit,
    editSettings: @Composable (OpeningSettingsEdit) -> Unit,
    openingOverride: OpeningTemplateGreeting?,
    applyOpening: (OpeningTemplateGreeting) -> Unit,
    roundOrderOverride: List<String>?,
    applyRoundOrder: (List<String>?) -> Unit,
    start: (OpeningTemplateChoices) -> Unit,
    chooseModel: (OpeningTemplateChoices) -> Unit,
    save: ((OpeningTemplateChoices) -> Unit)?,
    close: () -> Unit,
) {
    val editing = save != null
    val result by key(template.id, roleOverride, roundOrderOverride) {
        produceState<Result<OpeningTemplateDetails>?>(null) {
            value = try {
                Result.success(load(template.id, roleOverride, roundOrderOverride))
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                Result.failure(failure)
            }
        }
    }
    val info = result?.getOrNull()
    var startAttempted by remember(template.id) { mutableStateOf(false) }
    var choosingOpening by rememberSaveable(template.id.toString()) { mutableStateOf(false) }
    var choosingRoundOrder by rememberSaveable(template.id.toString()) { mutableStateOf(false) }
    val openings = info?.openings.orEmpty()
    val opening = openingOverride ?: info?.defaultOpening
    val selection = opening?.selection
    val openingSpeaker = openings.firstOrNull { speaker -> speaker.openings.any { it.selection == selection } }
    val selectedOpening = selection.takeIf { openingSpeaker != null }
    val choices = OpeningTemplateChoices(
        opening = openingOverride,
        roleOverride = roleOverride,
        settings = settingsOverride,
        replyRoundOrder = roundOrderOverride,
    )
    val changedGreeting = openingOverride?.takeUnless { it == info?.defaultOpening }
    val currentOrder = roundOrderOverride ?: info?.replyRoundOrder.orEmpty()
    if (choosingRoundOrder && info != null && info.roundSpeakers.size > 1) {
        ReplyRoundDialog(
            speakers = info.roundSpeakers,
            initialOrder = currentOrder,
            canStart = true,
            busy = busy,
            error = null,
            labels = roundOrderLabels,
            onDismiss = { choosingRoundOrder = false },
            onSave = {
                applyRoundOrder(it.takeUnless { order -> order == info.replyRoundOrder })
                choosingRoundOrder = false
            },
        )
        return
    }
    if (choosingOpening && openings.isNotEmpty()) {
        GroupOpeningDialog(
            initial = selectedOpening,
            labels = groupOpeningLabels,
            load = { openings },
            apply = {
                applyOpening(OpeningTemplateGreeting(it))
                choosingOpening = false
            },
            close = { choosingOpening = false },
        )
        return
    }
    AlertDialog(
        onDismissRequest = { if (!busy) close() },
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.9f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = {
            Text(
                if (editing) "${labels.editSetup} · ${template.name}" else template.name,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (busy || result == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                val message = if (result?.isFailure == true) labels.detailsError else error.takeIf { editing || startAttempted }
                if (message != null) Text(
                    message, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error,
                )
                if (info != null) {
                    val settings = settingsOverride ?: info.settings
                    val model = profiles.forChat(settings.modelOverride)?.model
                    val modelSelection = when {
                        settings.modelOverride == null -> listOfNotNull(labels.followDefault, model).joinToString(" · ")
                        else -> model ?: labels.unavailableModel
                    }
                    if (info.characters.isEmpty()) Text(labels.freeChat)
                    else TemplateDetail(labels.characters, info.characters)
                    if (info.roundSpeakers.size > 1) {
                        val names = info.roundSpeakers.associate { it.key to it.displayName }
                        val order = currentOrder.mapNotNull(names::get).joinToString(" → ")
                        TextButton(
                            onClick = { choosingRoundOrder = true },
                            enabled = !busy,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(listOfNotNull(roundOrderLabels.title, order.takeIf(String::isNotBlank)).joinToString(" · "))
                        }
                    }
                    if (openings.isNotEmpty()) {
                        TextButton(onClick = { choosingOpening = true }, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) {
                            val choice = when {
                                opening != null && selection == null -> groupOpeningLabels.withoutOpening
                                selectedOpening != null && info.solo -> groupOpeningLabels.opening(selectedOpening.index + 1)
                                else -> openingSpeaker?.speakerName
                            }
                            Text(when {
                                editing -> listOfNotNull(labels.defaultOpening, choice).joinToString(" · ")
                                choice == null -> groupOpeningLabels.choose
                                info.solo || selectedOpening == null -> choice
                                else -> groupOpeningLabels.chosen(choice)
                            })
                        }
                    }
                    val role = roleOverride ?: info.playerRole
                    OpeningRolePicker(
                        savedRoles = savedRoles,
                        initialRole = info.playerRole,
                        currentRole = role,
                        label = labels.player(role),
                        editLabel = labels.editRole,
                        labels = roleLabels,
                        enabled = !busy,
                        select = { applyRole(it.takeUnless { it == info.playerRole }) },
                    )
                    if (settings.books.isNotEmpty()) TemplateDetail(labels.books, settings.books.map(OpeningWorldBook::name))
                    settings.presetName?.let { TemplateDetail(labels.presets, listOf(it)) }
                    editSettings(OpeningSettingsEdit(info.settings, settings, showModel = editing, enabled = !busy, change = changeSettings))
                    TemplateDetail(labels.model, listOf(modelSelection))
                    if (!editing && profiles.entries.isNotEmpty()) {
                        TextButton(onClick = { chooseModel(choices) }, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(labels.chooseModel)
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (save != null) Button(
                onClick = { save(choices.copy(opening = changedGreeting)) },
                enabled = !busy && info != null && (roleOverride != null || changedGreeting != null ||
                    roundOrderOverride != null || settingsOverride?.let { it != info.settings } == true),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(labels.save) }
            else TextButton(
                onClick = { startAttempted = true; start(choices) },
                enabled = !busy && info != null,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(labels.startChat) }
        },
        dismissButton = {
            TextButton(onClick = close, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (editing) labels.cancel else labels.close)
            }
        },
    )
}

@Composable
private fun TemplateDetail(label: String, values: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        for (value in values) Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
