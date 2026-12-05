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
)

@Composable
internal fun UserRoleDialog(
    currentName: String,
    currentDescription: String,
    labels: UserRoleLabels,
    savedRoles: List<UserRole>,
    saving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSaveRole: (UserRole) -> Unit,
    onRemoveRole: (UserRole) -> Unit,
    onSave: (name: String, description: String) -> Unit,
) {
    var name by rememberSaveable(currentName) { mutableStateOf(currentName) }
    var description by rememberSaveable(currentDescription) { mutableStateOf(currentDescription) }
    val roleName = cleanConversationTitle(name)
    val persona = description.trim()
    val role = UserRole(roleName, persona)
    val changed = roleName != currentName || persona != currentDescription
    var confirmingRemoval by rememberSaveable { mutableStateOf(false) }
    if (confirmingRemoval) {
        ConfirmRemovalDialog(
            itemName = role.displayName,
            heading = labels.confirmRemove,
            message = labels.removeExplanation,
            removeLabel = labels.removeRole,
            dismissLabel = labels.cancel,
            onDismiss = { confirmingRemoval = false },
            onRemove = {
                confirmingRemoval = false
                onRemoveRole(role)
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
                if (savedRoles.isNotEmpty()) {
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
                if (!role.isBlank) {
                    val isSaved = role in savedRoles
                    TextButton(
                        onClick = { if (isSaved) confirmingRemoval = true else onSaveRole(role) },
                        enabled = !saving,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(if (isSaved) labels.removeRole else labels.saveRole) }
                }
                if (saving) LinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(roleName, persona) },
                enabled = changed && !saving,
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
    label: String,
    enabled: Boolean,
    select: (UserRole) -> Unit,
) {
    if (savedRoles.isEmpty()) return
    val options = (listOf(initialRole, UserRole()) + savedRoles).distinct()
    UserRoleMenu(label, options, enabled, select)
}

@Composable
private fun UserRoleMenu(label: String, roles: List<UserRole>, enabled: Boolean, select: (UserRole) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { expanded = true }, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            roles.forEach { role ->
                DropdownMenuItem(
                    enabled = enabled,
                    text = {
                        Column {
                            Text(role.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (role.description.isNotBlank()) Text(
                                role.description,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    onClick = {
                        expanded = false
                        select(role)
                    },
                )
            }
        }
    }
}
