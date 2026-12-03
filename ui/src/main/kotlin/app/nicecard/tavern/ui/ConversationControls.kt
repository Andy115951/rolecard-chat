package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import app.nicecard.tavern.MAX_CONVERSATION_TITLE_LENGTH
import app.nicecard.tavern.cleanConversationTitle

@Composable
fun ConversationSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    label: String,
    clearLabel: String,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        label = { Text(label) },
        singleLine = true,
        modifier = modifier.fillMaxWidth(),
        trailingIcon = if (query.isEmpty()) null else {
            { TextButton(onClick = { onQueryChange("") }) { Text(clearLabel) } }
        },
    )
}

@Composable
fun RenameConversationDialog(
    initialTitle: String,
    heading: String,
    fieldLabel: String,
    saveLabel: String,
    dismissLabel: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var input by remember(initialTitle) { mutableStateOf(cleanConversationTitle(initialTitle)) }
    val title = cleanConversationTitle(input)
    val canSave = title.isNotEmpty() && title != initialTitle
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(heading) },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { if (it.length <= MAX_CONVERSATION_TITLE_LENGTH) input = it },
                label = { Text(fieldLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (canSave) onSave(title) }),
            )
        },
        confirmButton = { TextButton(onClick = { onSave(title) }, enabled = canSave) { Text(saveLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(dismissLabel) } },
    )
}
