package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.nicecard.tavern.ConnectionProfiles
import app.nicecard.tavern.ConnectionId
import app.nicecard.tavern.ModelConnection

@Composable
fun SavedConnections(
    profiles: ConnectionProfiles,
    label: String,
    enabled: Boolean,
    connectionName: @Composable (ModelConnection) -> String,
    select: (ModelConnection) -> Unit,
) {
    if (profiles.entries.isEmpty()) return
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(
            onClick = { open = true },
            enabled = enabled,
            modifier = Modifier.heightIn(min = 48.dp),
        ) { Text(label) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            for (profile in profiles.entries) {
                DropdownMenuItem(
                    text = { ModelMenuText(connectionName(profile), profile.model) },
                    enabled = enabled,
                    onClick = { open = false; select(profile) },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DefaultModelPicker(
    profiles: ConnectionProfiles,
    settings: String,
    current: String,
    defaultLabel: String,
    enabled: Boolean,
    connectionName: @Composable (ModelConnection) -> String,
    select: (ConnectionId) -> Unit,
    openSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val active = profiles.active
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        TextButton(
            onClick = { if (active == null) openSettings() else open = true },
            enabled = enabled,
            modifier = Modifier.heightIn(min = 48.dp),
            contentPadding = PaddingValues(horizontal = 8.dp),
        ) {
            if (active == null) {
                Text(settings, maxLines = 2, overflow = TextOverflow.Ellipsis)
            } else {
                Column(Modifier.weight(1f, fill = false).clearAndSetSemantics {
                    contentDescription = "$defaultLabel · ${active.model}"
                }) {
                    Text(
                        defaultLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                    )
                    Text(
                        active.model, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                ExposedDropdownMenuDefaults.TrailingIcon(expanded = open)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            for (profile in profiles.entries) {
                ModelChoice(
                    enabled = enabled,
                    selected = active?.id == profile.id,
                    currentLabel = current,
                    choose = { open = false; select(profile.id) },
                ) { ModelMenuText(connectionName(profile), profile.model) }
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(settings) },
                enabled = enabled,
                onClick = { open = false; openSettings() },
            )
        }
    }
}

internal data class ChatModelLabels(
    val settings: String,
    val settingsForChat: String,
    val followDefault: String,
    val current: String,
    val unavailable: String,
)

internal val CompactChatHeight = 480.dp

@Composable
internal fun ChatHeaderIdentity(
    title: String,
    titleStyle: TextStyle,
    compactHeight: Boolean,
    modifier: Modifier = Modifier,
    modelPicker: @Composable (Modifier) -> Unit,
) {
    if (compactHeight) {
        Row(
            modifier,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title, modifier = Modifier.weight(1.5f),
                style = titleStyle, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            modelPicker(Modifier.weight(1f, fill = false))
        }
    } else {
        Column(modifier) {
            Text(title, style = titleStyle, maxLines = 2, overflow = TextOverflow.Ellipsis)
            modelPicker(Modifier)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChatModelPicker(
    profiles: ConnectionProfiles,
    modelOverride: String?,
    labels: ChatModelLabels,
    enabled: Boolean,
    connectionName: @Composable (ModelConnection) -> String,
    select: (ConnectionId?) -> Unit,
    openSettings: () -> Unit,
    openChatSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val canChoose = profiles.entries.isNotEmpty() || modelOverride != null
    val connection = profiles.forChat(modelOverride)
    val label = connection?.model ?: if (modelOverride == null) labels.settings else labels.unavailable
    var open by remember { mutableStateOf(false) }

    @Composable
    fun Choice(id: ConnectionId?, isCurrent: Boolean, text: @Composable () -> Unit) {
        ModelChoice(enabled, isCurrent, labels.current, { open = false; select(id) }, text)
    }

    Box(modifier) {
        TextButton(
            onClick = { if (canChoose) open = true else openSettings() },
            enabled = enabled,
            modifier = Modifier.heightIn(min = 48.dp),
            contentPadding = PaddingValues(0.dp),
        ) {
            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            if (canChoose) ExposedDropdownMenuDefaults.TrailingIcon(expanded = open)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Choice(null, isCurrent = modelOverride == null) {
                ModelMenuText(labels.followDefault, profiles.active?.model)
            }
            for (profile in profiles.entries) {
                Choice(profile.id, isCurrent = profile.storageKey == modelOverride) {
                    ModelMenuText(connectionName(profile), profile.model)
                }
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(labels.settingsForChat) },
                enabled = enabled,
                onClick = { open = false; openChatSettings() },
            )
            DropdownMenuItem(
                text = { Text(labels.settings) },
                enabled = enabled,
                onClick = { open = false; openSettings() },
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
    val useDefault = defaultChoice != null && selectedKey == DEFAULT_RECOVERY_MODEL_KEY
    val selection = models.firstOrNull { it.storageKey == selectedKey }
    AlertDialog(
        onDismissRequest = { if (enabled) dismiss() },
        title = { Text(title) },
        text = {
            LazyColumn(
                Modifier.fillMaxWidth().heightIn(max = 280.dp).selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (message != null) item { Text(message, modifier = Modifier.padding(bottom = 8.dp)) }
                if (error != null) item { Text(error, color = MaterialTheme.colorScheme.error) }
                if (defaultChoice != null) {
                    item(key = DEFAULT_RECOVERY_MODEL_KEY) {
                        ModelRecoveryChoiceRow(defaultChoice.label, defaultChoice.model, useDefault, enabled) {
                            selectedKey = DEFAULT_RECOVERY_MODEL_KEY
                        }
                    }
                }
                items(models, key = { it.storageKey }) { profile ->
                    ModelRecoveryChoiceRow(profile.model, connectionName(profile), profile.id == selection?.id, enabled) {
                        selectedKey = profile.storageKey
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
    text: @Composable () -> Unit,
) {
    DropdownMenuItem(
        text = text,
        enabled = enabled,
        onClick = choose,
        trailingIcon = if (selected) {
            { Text(currentLabel, style = MaterialTheme.typography.labelMedium) }
        } else null,
        modifier = Modifier.semantics { this.selected = selected },
    )
}

@Composable
private fun ModelMenuText(title: String, model: String?) {
    Column {
        Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (model != null) {
            Text(model, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
