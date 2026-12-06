package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
    optionsLabel: String,
    addWithoutReplyLabel: String,
    addWithoutReply: () -> Unit,
    draftReplyLabel: String,
    draftReply: (() -> Unit)?,
    modifier: Modifier = Modifier,
    committingMessage: Boolean = false,
    inputModifier: Modifier = Modifier,
    maxVisibleLines: Int = 4,
    replyRoundLabel: String = "",
    replyRound: (() -> Unit)? = null,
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
            maxLines = maxVisibleLines,
            enabled = !working && !committingMessage,
        )
        val canSubmit = !working && !committingMessage && draft.isNotBlank()
        SendOptions(
            label = optionsLabel,
            addWithoutReplyLabel = addWithoutReplyLabel,
            enabled = !working && !committingMessage && !generating && (canSubmit || draftReply != null || replyRound != null),
            addWithoutReply = addWithoutReply.takeIf { canSubmit },
            draftReplyLabel = draftReplyLabel,
            draftReply = draftReply,
            replyRoundLabel = replyRoundLabel,
            replyRound = replyRound,
        )
        Button(
            onClick = onAction,
            enabled = generating || canSubmit,
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text(actionLabel)
        }
    }
}

@Composable
private fun SendOptions(
    label: String,
    addWithoutReplyLabel: String,
    enabled: Boolean,
    addWithoutReply: (() -> Unit)?,
    draftReplyLabel: String,
    draftReply: (() -> Unit)?,
    replyRoundLabel: String,
    replyRound: (() -> Unit)?,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(
            onClick = { expanded = true },
            enabled = enabled,
            modifier = Modifier.size(48.dp).semantics { contentDescription = label },
        ) {
            Text("⋯", Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.headlineSmall)
        }
        DropdownMenu(expanded = expanded && enabled, onDismissRequest = { expanded = false }) {
            @Composable
            fun Option(text: String, action: () -> Unit) {
                DropdownMenuItem(
                    text = { Text(text) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    onClick = {
                        expanded = false
                        action()
                    },
                )
            }
            if (replyRound != null) Option(replyRoundLabel, replyRound)
            if (draftReply != null) Option(draftReplyLabel, draftReply)
            if (addWithoutReply != null) Option(addWithoutReplyLabel, addWithoutReply)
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
