package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.nicecard.tavern.MAX_CHAT_DRAFT_LENGTH

@Composable
fun ChatComposer(
    draft: String,
    changeDraft: (String) -> Unit,
    generating: Boolean,
    working: Boolean,
    fieldLabel: String,
    lengthWarning: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    committingMessage: Boolean = false,
    inputModifier: Modifier = Modifier,
) {
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MessageInput(
            value = draft,
            onValueChange = changeDraft,
            label = fieldLabel,
            lengthWarning = lengthWarning,
            modifier = Modifier.weight(1f).then(inputModifier),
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

@Composable
fun MessageInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    lengthWarning: String,
    modifier: Modifier = Modifier,
    maxLines: Int,
    enabled: Boolean = true,
    maxLength: Int = MAX_CHAT_DRAFT_LENGTH,
    singleLine: Boolean = false,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    var rejected by remember(value) { mutableStateOf(false) }
    val tooLong = rejected || value.length > maxLength
    OutlinedTextField(
        value = value,
        onValueChange = { updated ->
            rejected = updated.length > maxLength && updated.length >= value.length
            if (!rejected) onValueChange(updated)
        },
        modifier = modifier,
        label = { Text(label) },
        singleLine = singleLine,
        maxLines = maxLines,
        trailingIcon = trailingIcon,
        enabled = enabled,
        isError = tooLong,
        supportingText = if (tooLong) ({ Text(lengthWarning) }) else null,
    )
}
