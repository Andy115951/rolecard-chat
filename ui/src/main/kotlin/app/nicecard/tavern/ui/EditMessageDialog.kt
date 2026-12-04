package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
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

data class EditMessageLabels(
    val title: String,
    val hint: String,
    val field: String,
    val lengthWarning: String,
    val confirm: String,
    val cancel: String,
)

@Composable
fun EditMessageDialog(
    before: String,
    maxLength: Int,
    trimText: Boolean,
    labels: EditMessageLabels,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    allowEmpty: Boolean = false,
    saving: Boolean = false,
    error: String? = null,
) {
    var text by rememberSaveable(before) { mutableStateOf(before) }
    val edited = if (trimText) text.trim() else text
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(labels.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(labels.hint)
                MessageInput(
                    text, { text = it }, labels.field, labels.lengthWarning,
                    modifier = Modifier.fillMaxWidth(), maxLines = 5, enabled = !saving, maxLength = maxLength,
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(edited) },
                enabled = !saving && text.length <= maxLength && (allowEmpty || edited.isNotBlank()) && edited != before,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(labels.confirm) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.cancel) }
        },
    )
}
