package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.nicecard.tavern.ConnectionProfiles
import app.nicecard.tavern.ConnectionId
import app.nicecard.tavern.ModelConnection

data class ConnectionMenuSettings(val label: String, val activeLabel: String, val open: () -> Unit)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedConnections(
    profiles: ConnectionProfiles,
    label: String,
    enabled: Boolean,
    connectionName: @Composable (ModelConnection) -> String,
    select: (ModelConnection) -> Unit,
    settings: ConnectionMenuSettings? = null,
) {
    val canSwitch = profiles.entries.size > 1 || (settings == null && profiles.entries.isNotEmpty())
    if (!canSwitch && settings == null) return
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(
            onClick = { if (canSwitch) open = true else settings?.open?.invoke() },
            enabled = enabled,
            modifier = Modifier.heightIn(min = 48.dp),
            contentPadding = if (settings == null) ButtonDefaults.TextButtonContentPadding else PaddingValues(0.dp),
        ) {
            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            if (settings != null && canSwitch) ExposedDropdownMenuDefaults.TrailingIcon(expanded = open)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            for (profile in profiles.entries) {
                val isActive = profile.id == profiles.active?.id
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(connectionName(profile), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(profile.model, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    },
                    onClick = { open = false; select(profile) },
                    trailingIcon = if (settings != null && isActive) {
                        { Text(settings.activeLabel, style = MaterialTheme.typography.labelMedium) }
                    } else null,
                    modifier = if (settings == null) Modifier else Modifier.semantics { selected = isActive },
                )
            }
            if (settings != null) {
                HorizontalDivider()
                DropdownMenuItem(text = { Text(settings.label) }, onClick = { open = false; settings.open() })
            }
        }
    }
}

data class ConnectionRemovalLabels(
    val action: String,
    val heading: String,
    val lastModelMessage: String,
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
        val explanation = if (sharesKey) labels.sharedKeyMessage else labels.lastModelMessage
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
