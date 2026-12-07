package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.UserRole
import app.nicecard.tavern.UserRoleLibrary

internal data class SavedRolesLabels(
    val create: String,
    val edit: String,
    val empty: String,
    val close: String,
    val defaultRole: String,
    val setDefault: String,
    val clearDefault: String,
)

private val roleSaver = listSaver<UserRole?, String>(
    save = { role -> role?.let { listOf(it.name, it.description) }.orEmpty() },
    restore = { fields -> if (fields.size == 2) UserRole(fields[0], fields[1]) else null },
)

@Composable
internal fun SavedRolesDialog(
    labels: SavedRolesLabels,
    editorLabels: UserRoleLabels,
    library: UserRoleLibrary,
    saving: Boolean,
    error: String?,
    close: () -> Unit,
    save: (UserRole, UserRole?, () -> Unit) -> Unit,
    remove: (UserRole, () -> Unit) -> Unit,
    setDefault: (UserRole?, () -> Unit) -> Unit,
) {
    val roles = library.roles
    var editing by rememberSaveable(stateSaver = roleSaver) { mutableStateOf<UserRole?>(null) }
    val original = editing
    if (original != null) {
        val closeEditor = { editing = null }
        UserRoleDialog(
            currentRole = original,
            labels = editorLabels.copy(title = if (original.isBlank) labels.create else labels.edit),
            savedRoles = roles,
            saving = saving,
            error = error,
            editingPreset = true,
            onDismiss = closeEditor,
            onSave = { save(it, original.takeUnless(UserRole::isBlank), closeEditor) },
            onRemoveRole = { remove(it, closeEditor) },
            defaultAction = original.takeIf { it in roles }?.let { role ->
                if (role == library.defaultRole) labels.clearDefault to { setDefault(null, closeEditor) }
                else labels.setDefault to { setDefault(role, closeEditor) }
            },
        )
        return
    }
    AlertDialog(
        onDismissRequest = { if (!saving) close() },
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.9f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(editorLabels.savedRoles) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (roles.isEmpty()) {
                    Text(labels.empty, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 240.dp)) {
                        items(roles) { role ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        UserRoleSummary(role)
                                        if (role == library.defaultRole) {
                                            Text(labels.defaultRole, style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                },
                                onClick = { editing = role },
                                enabled = !saving,
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { editing = UserRole() },
                enabled = !saving,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(labels.create) }
        },
        dismissButton = {
            TextButton(onClick = close, enabled = !saving, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.close) }
        },
    )
}
