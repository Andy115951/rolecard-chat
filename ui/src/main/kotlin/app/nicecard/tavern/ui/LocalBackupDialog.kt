package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.LocalBackupResult
import app.nicecard.tavern.LocalBackupVersion
import app.nicecard.tavern.LocalBackups
import java.text.DateFormat
import java.util.Date

internal data class LocalBackupLabels(
    val title: String,
    val automatic: String,
    val summary: String,
    val history: String,
    val empty: String,
    val nothingToBackUp: String,
    val saving: String,
    val saved: String,
    val error: String,
    val backUpNow: String,
    val close: String,
)

@Composable
internal fun LocalBackupDialog(
    backups: LocalBackups,
    labels: LocalBackupLabels,
    canEdit: Boolean,
    error: String?,
    setEnabled: (Boolean) -> Unit,
    create: () -> Unit,
    preview: (LocalBackupVersion, String) -> Unit,
    close: () -> Unit,
) {
    val state by backups.state.collectAsState()
    val enabled = state.ready && canEdit && !state.writing
    val status = error ?: when {
        state.writing -> labels.saving
        state.result == LocalBackupResult.Saved -> labels.saved
        state.result == LocalBackupResult.Empty -> labels.nothingToBackUp
        state.result == LocalBackupResult.Failed -> labels.error
        else -> null
    }
    AlertDialog(
        onDismissRequest = close,
        modifier = Modifier.widthIn(max = 500.dp).fillMaxWidth(0.9f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(labels.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .toggleable(state.enabled, enabled = enabled, role = Role.Switch, onValueChange = setEnabled),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(labels.automatic, Modifier.weight(1f))
                    Switch(checked = state.enabled, onCheckedChange = null, enabled = enabled)
                }
                Text(labels.summary, style = MaterialTheme.typography.bodySmall)
                status?.let {
                    Text(
                        it,
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        color = if (error != null || state.result == LocalBackupResult.Failed) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                HorizontalDivider()
                Text(labels.history, style = MaterialTheme.typography.titleSmall)
                if (state.ready && state.versions.isEmpty()) Text(labels.empty)
                LazyColumn(Modifier.heightIn(max = 240.dp)) {
                    items(state.versions, key = { it.id }) { version ->
                        val date = DateFormat.getDateTimeInstance().format(Date(version.createdAt))
                        DropdownMenuItem(
                            text = { Text(date) },
                            onClick = { preview(version, date) },
                            enabled = enabled,
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = create, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(labels.backUpNow)
            }
        },
        dismissButton = {
            TextButton(onClick = close, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.close) }
        },
    )
}
