package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun ChatComposer(
    draft: String,
    changeDraft: (String) -> Unit,
    generating: Boolean,
    working: Boolean,
    fieldLabel: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    committingMessage: Boolean = false,
) {
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = draft,
            onValueChange = changeDraft,
            label = { Text(fieldLabel) },
            modifier = Modifier.weight(1f),
            maxLines = 4,
            enabled = !working && !committingMessage,
        )
        Button(
            onClick = onAction,
            enabled = generating || (!working && draft.isNotBlank()),
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text(actionLabel)
        }
    }
}
