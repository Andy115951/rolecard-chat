package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.ConnectionProfiles
import app.nicecard.tavern.ConnectionId
import app.nicecard.tavern.ModelConnection

internal data class SavedModelSearchLabels(
    val title: String,
    val field: String,
    val clear: String,
    val noMatches: String,
    val close: String,
)

private const val SEARCHABLE_MODEL_COUNT = 5

private data class NamedModel(val connection: ModelConnection, val provider: String)

@Composable
private fun matchingSavedModels(
    models: List<ModelConnection>,
    query: String,
    connectionName: @Composable (ModelConnection) -> String,
): List<NamedModel> {
    val search = query.trim()
    return models.mapNotNull { profile ->
        val provider = connectionName(profile)
        if (profile.model.contains(search, ignoreCase = true) ||
            provider.contains(search, ignoreCase = true) ||
            profile.address.toString().contains(search, ignoreCase = true)
        ) NamedModel(profile, provider) else null
    }
}

@Composable
internal fun SavedModelMenu(
    open: Boolean,
    models: List<ModelConnection>,
    enabled: Boolean,
    searchLabels: SavedModelSearchLabels,
    connectionName: @Composable (ModelConnection) -> String,
    close: () -> Unit,
    select: (ModelConnection) -> Unit,
    currentLabel: String = "",
    selected: ConnectionId? = null,
    followDefault: (@Composable () -> Unit)? = null,
    settings: (@Composable () -> Unit)? = null,
    scopeTitle: String? = null,
    scopeDescription: String? = null,
    scopeAction: ConversationMenuAction? = null,
    sheet: ChatSettingsSheet? = null,
) {
    fun pick(profile: ModelConnection) {
        close()
        select(profile)
    }

    if (scopeTitle == null && models.size < SEARCHABLE_MODEL_COUNT) {
        DropdownMenu(expanded = open, onDismissRequest = close) {
            followDefault?.invoke()
            for (profile in models) {
                ModelChoice(enabled, profile.id == selected, currentLabel, { pick(profile) }) {
                    ModelMenuText(connectionName(profile), profile.model)
                }
            }
            if (settings != null) {
                HorizontalDivider()
                settings()
            }
        }
    } else if (open) {
        var query by rememberSaveable { mutableStateOf("") }
        val matches = matchingSavedModels(models, query, connectionName)
        if (sheet != null && scopeTitle != null) {
            sheet(scopeTitle, null, close) { dismissThen ->
                scopeDescription?.let {
                    Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(bottom = 12.dp))
                }
                if (models.size >= SEARCHABLE_MODEL_COUNT) {
                    ConversationSearchField(query, { query = it }, searchLabels.field, searchLabels.clear, enabled = enabled)
                }
                Column(Modifier.fillMaxWidth().selectableGroup()) {
                    followDefault?.invoke()
                    for ((profile, provider) in matches) {
                        ModelChoice(enabled, profile.id == selected, currentLabel, { dismissThen { pick(profile) } }) {
                            ModelMenuText(profile.model, provider, wrap = true)
                        }
                    }
                    if (matches.isEmpty() && models.isNotEmpty()) Text(searchLabels.noMatches)
                }
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                settings?.invoke()
                if (scopeAction != null) TextButton(
                    onClick = { dismissThen(scopeAction.select) },
                    enabled = enabled,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(scopeAction.title) }
            }
            return
        }
        AlertDialog(
            onDismissRequest = close,
            modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(0.92f),
            properties = DialogProperties(usePlatformDefaultWidth = false),
            title = { Text(scopeTitle ?: searchLabels.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (models.size >= SEARCHABLE_MODEL_COUNT) {
                        val focus = LocalFocusManager.current
                        ConversationSearchField(
                            query, { query = it }, searchLabels.field, searchLabels.clear,
                            enabled = enabled,
                            onSearch = { focus.clearFocus() },
                        )
                    }
                    if (scopeTitle == null) followDefault?.invoke()
                    key(query.trim()) {
                        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 324.dp).weight(1f, fill = false).selectableGroup()) {
                            if (scopeDescription != null) item {
                                Text(scopeDescription, modifier = Modifier.padding(bottom = 8.dp))
                            }
                            if (scopeTitle != null && followDefault != null) item { followDefault() }
                            if (matches.isEmpty() && models.isNotEmpty()) item {
                                Text(
                                    searchLabels.noMatches,
                                    modifier = Modifier.padding(vertical = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            items(matches, key = { it.connection.storageKey }) { (profile, provider) ->
                                ModelChoice(
                                    enabled, profile.id == selected, currentLabel, { pick(profile) },
                                    compactSelection = scopeTitle != null,
                                ) {
                                    ModelMenuText(profile.model, provider, wrap = scopeTitle != null)
                                }
                            }
                            if (scopeTitle != null && settings != null) item {
                                Column {
                                    HorizontalDivider()
                                    settings()
                                }
                            }
                        }
                    }
                    if (scopeTitle == null && settings != null) {
                        HorizontalDivider()
                        settings()
                    }
                }
            },
            dismissButton = if (scopeAction != null) {
                { TextButton(onClick = close, modifier = Modifier.heightIn(min = 48.dp)) { Text(searchLabels.close) } }
            } else null,
            confirmButton = {
                TextButton(
                    onClick = scopeAction?.select ?: close,
                    enabled = enabled || scopeAction == null,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(scopeAction?.title ?: searchLabels.close) }
            },
        )
    }
}

@Composable
internal fun SavedConnections(
    profiles: ConnectionProfiles,
    searchLabels: SavedModelSearchLabels,
    enabled: Boolean,
    connectionName: @Composable (ModelConnection) -> String,
    select: (ModelConnection) -> Unit,
) {
    if (profiles.entries.isEmpty()) return
    var open by rememberSaveable { mutableStateOf(false) }
    Box {
        TextButton(
            onClick = { open = true },
            enabled = enabled,
            modifier = Modifier.heightIn(min = 48.dp),
        ) { Text(searchLabels.title) }
        SavedModelMenu(open, profiles.entries, enabled, searchLabels, connectionName, { open = false }, select)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DefaultModelPicker(
    profiles: ConnectionProfiles,
    settings: String,
    current: String,
    defaultLabel: String,
    searchLabels: SavedModelSearchLabels,
    enabled: Boolean,
    connectionName: @Composable (ModelConnection) -> String,
    select: (ConnectionId) -> Unit,
    openSettings: () -> Unit,
    modifier: Modifier = Modifier,
    shortSettings: String = settings,
) {
    val active = profiles.active
    var open by rememberSaveable { mutableStateOf(false) }
    Box(modifier) {
        TextButton(
            onClick = { if (active == null) openSettings() else open = true },
            enabled = enabled,
            modifier = Modifier.heightIn(min = 48.dp),
            contentPadding = PaddingValues(horizontal = 8.dp),
        ) {
            if (active == null) {
                Text(
                    shortSettings,
                    Modifier.clearAndSetSemantics { contentDescription = settings },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Column(Modifier.weight(1f, fill = false).clearAndSetSemantics {
                    contentDescription = "$defaultLabel · ${active.model}"
                }) {
                    Text(
                        defaultLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        active.model, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                ExposedDropdownMenuDefaults.TrailingIcon(expanded = open)
            }
        }
        SavedModelMenu(
            open, profiles.entries, enabled, searchLabels, connectionName,
            close = { open = false },
            select = { select(it.id) },
            currentLabel = current,
            selected = active?.id,
            settings = {
                DropdownMenuItem(
                    text = { Text(settings) },
                    enabled = enabled,
                    onClick = { open = false; openSettings() },
                )
            },
        )
    }
}

internal data class ChatModelLabels(
    val settings: String,
    val shortSettings: String,
    val onlyThisChat: String,
    val setDefault: String,
    val defaultScope: String,
    val settingsForChat: String,
    val followDefault: String,
    val current: String,
    val unavailable: String,
)

internal data class ChatModelPreviewLabels(
    val heading: String,
    val unconfigured: String,
    val error: String?,
)

internal val CompactChatHeight = 480.dp

internal data class ChatHeaderBranchPicker(val label: String, val enabled: Boolean, val open: () -> Unit)

@Composable
internal fun ChatHeaderIdentity(
    title: String,
    titleStyle: TextStyle,
    compactHeight: Boolean,
    modifier: Modifier = Modifier,
    branchPicker: ChatHeaderBranchPicker? = null,
    modelPicker: @Composable (Modifier) -> Unit,
) {
    val chatTitle: @Composable (Modifier, Int) -> Unit = { titleModifier, lines ->
        if (branchPicker == null) {
            Text(title, modifier = titleModifier, style = titleStyle, maxLines = lines, overflow = TextOverflow.Ellipsis)
        } else {
            Row(
                titleModifier.heightIn(min = 48.dp).clip(MaterialTheme.shapes.small).clickable(
                    enabled = branchPicker.enabled, onClickLabel = branchPicker.label, role = Role.Button, onClick = branchPicker.open,
                ),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, Modifier.weight(1f, fill = false), style = titleStyle, maxLines = lines, overflow = TextOverflow.Ellipsis)
                Text("▾", Modifier.clearAndSetSemantics { }, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
    if (compactHeight) {
        Row(
            modifier,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            chatTitle(Modifier.weight(1.5f), 1)
            modelPicker(Modifier.weight(1f, fill = false))
        }
    } else {
        Column(modifier) {
            chatTitle(Modifier, 1)
            modelPicker(Modifier)
        }
    }
}

internal data class MobileChatIdentity(
    val title: String,
    val scopeTitle: String,
    val description: String,
    val sheet: ChatSettingsSheet,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChatModelPicker(
    profiles: ConnectionProfiles,
    modelOverride: String?,
    labels: ChatModelLabels,
    searchLabels: SavedModelSearchLabels,
    enabled: Boolean,
    connectionName: @Composable (ModelConnection) -> String,
    select: (ConnectionId?) -> Unit,
    openSettings: (() -> Unit)? = null,
    openChatSettings: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    preview: ChatModelPreviewLabels? = null,
    selectDefault: ((ConnectionId) -> Unit)? = null,
    identity: MobileChatIdentity? = null,
) {
    val canChoose = profiles.entries.isNotEmpty() || modelOverride != null && openSettings != null
    val connection = profiles.forChat(modelOverride)
    val label = connection?.model ?: if (modelOverride != null) labels.unavailable
    else preview?.unconfigured ?: labels.settings
    var open by rememberSaveable { mutableStateOf(false) }
    var choosingDefault by rememberSaveable { mutableStateOf(false) }

    Box(modifier) {
        if (identity != null) {
            Column(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(MaterialTheme.shapes.small)
                    .clickable(enabled = enabled, role = Role.Button, onClickLabel = identity.scopeTitle) {
                        if (canChoose) open = true else openSettings?.invoke()
                    }.padding(horizontal = 6.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(identity.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    fontFamily = FontFamily.Serif, fontSize = 18.sp, lineHeight = 24.sp)
                val short = connection?.model?.substringAfterLast('/')?.ifBlank { label }
                    ?: if (modelOverride == null) labels.shortSettings else label
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.clearAndSetSemantics { contentDescription = label },
                ) {
                    Text(short, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f, fill = false), fontSize = 13.sp, lineHeight = 18.sp)
                    TavernIcon(TavernSymbol.ChevronDown, 14.dp)
                }
            }
        } else Column {
            if (preview != null) Text(
                preview.heading, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall,
            )
            if (canChoose || openSettings != null) TextButton(
                onClick = { if (canChoose) open = true else openSettings?.invoke() },
                enabled = enabled,
                modifier = Modifier.heightIn(min = 48.dp),
                contentPadding = PaddingValues(0.dp),
            ) {
                if (preview == null) {
                    val shortName = connection?.model?.substringAfterLast('/')?.ifBlank { label }
                        ?: if (modelOverride == null) labels.shortSettings else label
                    BoxWithConstraints(Modifier.weight(1f, fill = false).clearAndSetSemantics {
                        contentDescription = label
                    }) {
                        val style = LocalTextStyle.current
                        val fits = !rememberTextMeasurer().measure(
                            shortName, style = style, maxLines = 1, softWrap = false,
                            constraints = constraints.copy(minWidth = 0, minHeight = 0),
                        ).hasVisualOverflow
                        Text(if (fits) shortName else labels.shortSettings, maxLines = 1)
                    }
                } else {
                    Text(label, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                }
                if (canChoose) ExposedDropdownMenuDefaults.TrailingIcon(expanded = open)
            } else Text(label, style = MaterialTheme.typography.bodyMedium)
            if (preview != null) {
                connection?.let { profile ->
                    Text(
                        connectionName(profile), maxLines = 2, overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
                    )
                }
                preview.error?.let {
                    Text(
                        it, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
        SavedModelMenu(
            open, profiles.entries, enabled, searchLabels, connectionName,
            close = { open = false },
            select = { select(it.id) },
            currentLabel = labels.current,
            selected = connection?.id.takeIf { modelOverride != null },
            scopeTitle = identity?.scopeTitle ?: labels.onlyThisChat.takeIf { selectDefault != null },
            scopeDescription = identity?.description,
            sheet = identity?.sheet,
            scopeAction = if (selectDefault != null && profiles.entries.isNotEmpty()) {
                ConversationMenuAction(labels.setDefault) { open = false; choosingDefault = true }
            } else null,
            followDefault = {
                ModelChoice(
                    enabled, modelOverride == null, labels.current, { open = false; select(null) },
                    compactSelection = selectDefault != null,
                ) {
                    ModelMenuText(labels.followDefault, profiles.active?.model.takeIf { selectDefault == null || identity != null })
                }
            },
            settings = if (openSettings != null || openChatSettings != null) {
                {
                    if (openChatSettings != null) DropdownMenuItem(
                        text = { Text(labels.settingsForChat) },
                        enabled = enabled,
                        onClick = { open = false; openChatSettings() },
                    )
                    if (openSettings != null) DropdownMenuItem(
                        text = { Text(labels.settings) },
                        enabled = enabled,
                        onClick = { open = false; openSettings() },
                    )
                }
            } else null,
        )
        if (selectDefault != null) {
            SavedModelMenu(
                choosingDefault, profiles.entries, enabled, searchLabels, connectionName,
                close = { choosingDefault = false },
                select = { selectDefault(it.id) },
                currentLabel = labels.current,
                selected = profiles.active?.id,
                scopeTitle = labels.setDefault,
                scopeDescription = labels.defaultScope,
                sheet = identity?.sheet,
            )
        }
    }
}

internal data class DefaultModelRecoveryChoice(val label: String, val model: String?, val select: () -> Unit)

private const val DEFAULT_RECOVERY_MODEL_KEY = "follow-default"

@Composable
internal fun ModelRecoveryDialog(
    models: List<ModelConnection>,
    title: String,
    searchLabels: SavedModelSearchLabels,
    message: String?,
    confirm: String,
    cancel: String,
    enabled: Boolean,
    error: String?,
    connectionName: @Composable (ModelConnection) -> String,
    dismiss: () -> Unit,
    sendWithModel: (ConnectionId) -> Unit,
    defaultChoice: DefaultModelRecoveryChoice? = null,
) {
    var selectedKey by rememberSaveable {
        mutableStateOf<String?>(DEFAULT_RECOVERY_MODEL_KEY.takeIf { defaultChoice != null && models.isEmpty() })
    }
    var query by rememberSaveable { mutableStateOf("") }
    val canSearch = models.size >= SEARCHABLE_MODEL_COUNT || query.isNotEmpty()
    val matches = matchingSavedModels(models, query, connectionName)
    val useDefault = defaultChoice != null && selectedKey == DEFAULT_RECOVERY_MODEL_KEY
    val selection = matches.firstOrNull { it.connection.storageKey == selectedKey }?.connection
    AlertDialog(
        onDismissRequest = { if (enabled) dismiss() },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val focus = LocalFocusManager.current
                if (canSearch) ConversationSearchField(
                    query, { query = it }, searchLabels.field, searchLabels.clear, enabled = enabled,
                    onSearch = { focus.clearFocus() },
                )
                key(query.trim()) {
                    LazyColumn(
                        Modifier.fillMaxWidth().heightIn(max = 280.dp).selectableGroup(),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (message != null) item { Text(message, modifier = Modifier.padding(bottom = 8.dp)) }
                        if (error != null) item { Text(error, color = MaterialTheme.colorScheme.error) }
                        if (defaultChoice != null) item(key = DEFAULT_RECOVERY_MODEL_KEY) {
                            ModelRecoveryChoiceRow(defaultChoice.label, defaultChoice.model, useDefault, enabled) {
                                selectedKey = DEFAULT_RECOVERY_MODEL_KEY
                            }
                        }
                        if (matches.isEmpty() && query.isNotBlank()) item {
                            Text(
                                searchLabels.noMatches,
                                modifier = Modifier.padding(vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        items(matches, key = { it.connection.storageKey }) { (profile, provider) ->
                            ModelRecoveryChoiceRow(profile.model, provider, profile.id == selection?.id, enabled) {
                                selectedKey = profile.storageKey
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = dismiss, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(cancel)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (useDefault) defaultChoice?.select() else selection?.let { sendWithModel(it.id) }
                },
                enabled = enabled && (useDefault || selection != null),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(confirm) }
        },
    )
}

@Composable
private fun ModelRecoveryChoiceRow(
    title: String,
    subtitle: String?,
    selected: Boolean,
    enabled: Boolean,
    choose: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = choose)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, enabled = enabled, onClick = null)
        ModelMenuText(title, subtitle)
    }
}

@Composable
private fun ModelChoice(
    enabled: Boolean,
    selected: Boolean,
    currentLabel: String,
    choose: () -> Unit,
    compactSelection: Boolean = false,
    text: @Composable () -> Unit,
) {
    if (LocalMobileSheet.current != null) {
        val colors = MaterialTheme.colorScheme
        Row(
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
                .then(if (selected) Modifier.background(colors.secondaryContainer) else Modifier)
                .selectable(selected, enabled, role = Role.RadioButton, onClick = choose)
                .heightIn(min = 66.dp).padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) { text() }
            if (selected) TavernIcon(TavernSymbol.Check, 18.dp)
        }
        return
    }
    DropdownMenuItem(
        text = text,
        enabled = enabled,
        onClick = choose,
        trailingIcon = if (!selected) null else if (compactSelection) {
            { RadioButton(selected = true, onClick = null, enabled = enabled, modifier = Modifier.size(20.dp)) }
        } else {
            { Text(currentLabel, style = MaterialTheme.typography.labelMedium) }
        },
        modifier = Modifier.semantics { this.selected = selected },
    )
}

@Composable
private fun ModelMenuText(title: String, model: String?, wrap: Boolean = false) {
    Column {
        Text(title, maxLines = if (wrap) Int.MAX_VALUE else 2, overflow = TextOverflow.Ellipsis)
        if (model != null) {
            Text(model, style = MaterialTheme.typography.bodySmall,
                maxLines = if (wrap) Int.MAX_VALUE else 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

data class ConnectionRemovalLabels(
    val action: String,
    val heading: String,
    val lastModelMessage: String,
    val noKeyMessage: String,
    val sharedKeyMessage: String,
    val remove: String,
    val cancel: String,
)

@Composable
fun RemoveSavedConnection(
    profiles: ConnectionProfiles,
    address: String,
    model: String,
    enabled: Boolean,
    labels: ConnectionRemovalLabels,
    connectionName: @Composable (ModelConnection) -> String,
    fallbackMessage: @Composable (String) -> String,
    remove: (ConnectionId) -> Unit,
) {
    val profile = profiles.forModel(address, model) ?: return
    var confirming by rememberSaveable(profile.address.toString(), profile.model) { mutableStateOf(false) }
    TextButton(
        onClick = { confirming = true },
        enabled = enabled,
        modifier = Modifier.heightIn(min = 48.dp),
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
    ) { Text(labels.action) }

    if (confirming) {
        val sharesKey = profiles.entries.any { it.address == profile.address && it.id != profile.id }
        val explanation = when {
            profile.apiKey.isEmpty() -> labels.noKeyMessage
            sharesKey -> labels.sharedKeyMessage
            else -> labels.lastModelMessage
        }
        val fallback = if (profiles.active?.id == profile.id) profiles.entries.getOrNull(1) else null
        val message = if (fallback == null) explanation else {
            val next = "${connectionName(fallback)} · ${fallback.model}"
            explanation + "\n\n" + fallbackMessage(next)
        }
        ConfirmRemovalDialog(
            itemName = "${connectionName(profile)} · ${profile.model}",
            heading = labels.heading,
            message = message,
            removeLabel = labels.remove,
            dismissLabel = labels.cancel,
            onDismiss = { confirming = false },
            onRemove = { confirming = false; remove(profile.id) },
        )
    }
}
