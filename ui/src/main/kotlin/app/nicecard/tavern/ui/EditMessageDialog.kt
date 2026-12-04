package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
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
) {
    var text by rememberSaveable(before) { mutableStateOf(before) }
    val edited = if (trimText) text.trim() else text
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(labels.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(labels.hint)
                MessageInput(
                    text, { text = it }, labels.field, labels.lengthWarning,
                    modifier = Modifier.fillMaxWidth(), maxLines = 5, maxLength = maxLength,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(edited) },
                enabled = text.length <= maxLength && edited.isNotBlank() && edited != before,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(labels.confirm) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.cancel) }
        },
    )
}
