package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.MAX_CONVERSATION_TITLE_LENGTH
import app.nicecard.tavern.MAX_USER_PERSONA_LENGTH
import app.nicecard.tavern.UserRole
import app.nicecard.tavern.cleanConversationTitle

internal data class UserRoleLabels(
    val title: String,
    val hint: String,
    val name: String,
    val description: String,
    val lengthWarning: (Int) -> String,
    val clearName: String,
    val save: String,
    val cancel: String,
    val savedRoles: String,
    val saveRole: String,
    val removeRole: String,
    val confirmRemove: String,
    val removeExplanation: String,
    val duplicateRole: String,
)

internal val userRoleSaver = listSaver<UserRole?, String>(
    save = { role -> role?.let { listOf(it.name, it.description) }.orEmpty() },
    restore = { fields -> if (fields.size == 2) UserRole(fields[0], fields[1]) else null },
)

@Composable
internal fun UserRoleDialog(
    currentRole: UserRole,
    labels: UserRoleLabels,
    savedRoles: List<UserRole>,
    saving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onRemoveRole: ((UserRole) -> Unit)? = null,
    onSave: (UserRole) -> Unit,
    editingPreset: Boolean = false,
    onSaveRole: ((UserRole) -> Unit)? = null,
    defaultAction: Pair<String, () -> Unit>? = null,
) {
    var name by rememberSaveable(currentRole.name) { mutableStateOf(currentRole.name) }
    var description by rememberSaveable(currentRole.description) { mutableStateOf(currentRole.description) }
    val role = UserRole(cleanConversationTitle(name), description.trim())
    val changed = role != currentRole
    val duplicate = editingPreset && changed && role in savedRoles
    val canSave = changed && !saving && !duplicate && (!editingPreset || !role.isBlank)
    val removable = (if (editingPreset) currentRole else role).takeIf { onRemoveRole != null && it in savedRoles }
    var confirmingRemoval by rememberSaveable { mutableStateOf(false) }
    if (confirmingRemoval && removable != null) {
        ConfirmRemovalDialog(
            itemName = removable.displayName,
            heading = labels.confirmRemove,
            message = labels.removeExplanation,
            removeLabel = labels.removeRole,
            dismissLabel = labels.cancel,
            onDismiss = { confirmingRemoval = false },
            onRemove = {
                confirmingRemoval = false
                onRemoveRole?.invoke(removable)
            },
        )
        return
    }
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.9f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(labels.title) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(labels.hint, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!editingPreset && savedRoles.isNotEmpty()) {
                    UserRoleMenu(labels.savedRoles, savedRoles, !saving) {
                        name = it.name
                        description = it.description
                    }
                }
                MessageInput(
                    name, { name = it }, labels.name, labels.lengthWarning(MAX_CONVERSATION_TITLE_LENGTH),
                    modifier = Modifier.fillMaxWidth(), maxLines = 1, enabled = !saving,
                    maxLength = MAX_CONVERSATION_TITLE_LENGTH, singleLine = true,
                    trailingIcon = if (name.isNotEmpty()) {
                        {
                            TextButton(onClick = { name = "" }, enabled = !saving, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text(labels.clearName)
                            }
                        }
                    } else null,
                )
                MessageInput(
                    description, { description = it }, labels.description, labels.lengthWarning(MAX_USER_PERSONA_LENGTH),
                    modifier = Modifier.fillMaxWidth(), maxLines = 5, enabled = !saving, maxLength = MAX_USER_PERSONA_LENGTH,
                )
                defaultAction?.let { (label, action) ->
                    TextButton(
                        onClick = action,
                        enabled = !saving && !changed,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(label) }
                }
                if (removable != null || (!editingPreset && !role.isBlank && onSaveRole != null)) {
                    TextButton(
                        onClick = { if (removable != null) confirmingRemoval = true else onSaveRole?.invoke(role) },
                        enabled = !saving,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(if (removable != null) labels.removeRole else labels.saveRole) }
                }
                if (saving) LinearProgressIndicator(Modifier.fillMaxWidth())
                (if (duplicate) labels.duplicateRole else error)?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(role) },
                enabled = canSave,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(labels.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(labels.cancel)
            }
        },
    )
}

internal val UserRole.displayName: String get() = name.ifBlank { "User" }

@Composable
internal fun OpeningRolePicker(
    savedRoles: List<UserRole>,
    initialRole: UserRole,
    currentRole: UserRole,
    label: String,
    editLabel: String,
    labels: UserRoleLabels,
    enabled: Boolean,
    select: (UserRole) -> Unit,
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    val options = (listOf(initialRole, UserRole()) + savedRoles).distinct()
    if (savedRoles.isEmpty()) {
        TextButton(onClick = { editing = true }, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    } else {
        UserRoleMenu(label, options, enabled, edit = editLabel to { editing = true }, select = select)
    }
    if (editing) {
        UserRoleDialog(
            currentRole = currentRole,
            labels = labels,
            savedRoles = options.filterNot { it == currentRole || (savedRoles.isEmpty() && it.isBlank) },
            saving = !enabled,
            error = null,
            onDismiss = { editing = false },
            onSave = { role ->
                editing = false
                select(role)
            },
        )
    }
}

@Composable
private fun UserRoleMenu(
    label: String,
    roles: List<UserRole>,
    enabled: Boolean,
    edit: Pair<String, () -> Unit>? = null,
    select: (UserRole) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { expanded = true }, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            edit?.let { (editLabel, onEdit) ->
                DropdownMenuItem(
                    enabled = enabled,
                    text = { Text(editLabel) },
                    onClick = {
                        expanded = false
                        onEdit()
                    },
                )
            }
            roles.forEach { role ->
                DropdownMenuItem(
                    enabled = enabled,
                    text = { UserRoleSummary(role) },
                    onClick = {
                        expanded = false
                        select(role)
                    },
                )
            }
        }
    }
}

@Composable
internal fun UserRoleSummary(role: UserRole) {
    Column {
        Text(role.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (role.description.isNotBlank()) Text(
            role.description,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
