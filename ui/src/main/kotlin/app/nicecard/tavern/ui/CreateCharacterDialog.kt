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
import app.nicecard.tavern.CharacterCards

data class CreateCharacterLabels(
    val title: String,
    val name: String,
    val description: String,
    val greeting: String,
    val lengthWarning: (Int) -> String,
    val confirm: String,
    val cancel: String,
)

@Composable
fun CreateCharacterDialog(
    labels: CreateCharacterLabels,
    saving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onCreate: (name: String, description: String, greeting: String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var greeting by rememberSaveable { mutableStateOf("") }
    val textLimit = CharacterCards.MAX_TEXT_LENGTH
    val nameLimit = CharacterCards.MAX_NAME_LENGTH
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
                MessageInput(
                    name, { name = it }, labels.name, labels.lengthWarning(nameLimit),
                    modifier = Modifier.fillMaxWidth(), maxLines = 1, enabled = !saving, maxLength = nameLimit, singleLine = true,
                )
                MessageInput(
                    description, { description = it }, labels.description, labels.lengthWarning(textLimit),
                    modifier = Modifier.fillMaxWidth(), maxLines = 4, enabled = !saving, maxLength = textLimit,
                )
                MessageInput(
                    greeting, { greeting = it }, labels.greeting, labels.lengthWarning(textLimit),
                    modifier = Modifier.fillMaxWidth(), maxLines = 3, enabled = !saving, maxLength = textLimit,
                )
                if (saving) LinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onCreate(name, description, greeting) },
                enabled = !saving && name.isNotBlank() && description.isNotBlank(),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(labels.confirm) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(labels.cancel)
            }
        },
    )
}
