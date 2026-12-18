package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.AuthorNote
import app.nicecard.tavern.AuthorNotePosition
import app.nicecard.tavern.CharacterNote
import app.nicecard.tavern.LoreRole

internal data class AuthorNoteLabels(
    val title: String,
    val hint: String,
    val content: String,
    val contentLimit: String,
    val position: String,
    val positionName: (AuthorNotePosition) -> String,
    val interval: String,
    val intervalHint: String,
    val intervalError: String,
    val depth: String,
    val depthHint: String,
    val depthError: String,
    val role: String,
    val roleName: (LoreRole) -> String,
    val save: String,
    val cancel: String,
)

@Composable
internal fun AuthorNoteDialog(
    initial: AuthorNote?,
    labels: AuthorNoteLabels,
    saving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (AuthorNote?) -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(initial?.content.orEmpty()) }
    var position by rememberSaveable { mutableStateOf(initial?.position ?: AuthorNotePosition.InChat) }
    var interval by rememberSaveable { mutableStateOf((initial?.interval ?: 1).toString()) }
    var depth by rememberSaveable { mutableStateOf((initial?.depth ?: CharacterNote.DEFAULT_DEPTH).toString()) }
    var role by rememberSaveable { mutableStateOf(initial?.role ?: LoreRole.System) }
    val inChat = position == AuthorNotePosition.InChat
    val intervalValue = interval.trim().toIntOrNull()?.takeIf { it in 0..AuthorNote.MAX_INTERVAL }
    val depthValue = depth.trim().toIntOrNull()?.takeIf { it in 0..CharacterNote.MAX_DEPTH }
    val content = text.trim()
    val updated = if (content.isNotEmpty() && content.length <= AuthorNote.MAX_CONTENT &&
        intervalValue != null && (depthValue != null || !inChat)
    ) AuthorNote(content, position, intervalValue, depthValue ?: CharacterNote.DEFAULT_DEPTH, role) else null
    val canSave = (content.isEmpty() || updated != null) && updated != initial

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.9f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(labels.title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(labels.hint, style = MaterialTheme.typography.bodySmall)
                MessageInput(
                    text, { text = it }, labels.content, labels.contentLimit,
                    Modifier.fillMaxWidth(), maxLines = 5, enabled = !saving, maxLength = AuthorNote.MAX_CONTENT,
                )
                Text(labels.position, style = MaterialTheme.typography.titleSmall)
                OptionChips(AuthorNotePosition.entries, !saving, labels.positionName, { it == position }) { position = it }
                if (inChat) {
                    OutlinedTextField(
                        depth, { depth = it }, Modifier.fillMaxWidth(), enabled = !saving, singleLine = true,
                        label = { Text(labels.depth) }, isError = depthValue == null,
                        supportingText = { Text(if (depthValue == null) labels.depthError else labels.depthHint) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    Text(labels.role, style = MaterialTheme.typography.titleSmall)
                    OptionChips(LoreRole.entries, !saving, labels.roleName, { it == role }) { role = it }
                }
                OutlinedTextField(
                    interval, { interval = it }, Modifier.fillMaxWidth(), enabled = !saving, singleLine = true,
                    label = { Text(labels.interval) }, isError = intervalValue == null,
                    supportingText = { Text(if (intervalValue == null) labels.intervalError else labels.intervalHint) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton({ onSave(updated) }, Modifier.heightIn(min = 48.dp), enabled = canSave && !saving) { Text(labels.save) }
        },
        dismissButton = {
            TextButton(onDismiss, Modifier.heightIn(min = 48.dp), enabled = !saving) { Text(labels.cancel) }
        },
    )
}
