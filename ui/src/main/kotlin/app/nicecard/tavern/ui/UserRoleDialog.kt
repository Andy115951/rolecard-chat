package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.MAX_CONVERSATION_TITLE_LENGTH
import app.nicecard.tavern.MAX_USER_PERSONA_LENGTH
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
)

@Composable
internal fun UserRoleDialog(
    currentName: String,
    currentDescription: String,
    labels: UserRoleLabels,
    saving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (name: String, description: String) -> Unit,
) {
    var name by rememberSaveable(currentName) { mutableStateOf(currentName) }
    var description by rememberSaveable(currentDescription) { mutableStateOf(currentDescription) }
    val roleName = cleanConversationTitle(name)
    val persona = description.trim()
    val changed = roleName != currentName || persona != currentDescription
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
