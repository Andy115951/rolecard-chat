package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material3.TextButton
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
import app.nicecard.tavern.ChatImage
import app.nicecard.tavern.MAX_CHAT_DRAFT_LENGTH

data class DraftImageControls(
    val selected: ChatImage?,
    val chooseLabel: String,
    val pasteLabel: String,
    val removeLabel: String,
    val choose: () -> Unit,
    val paste: () -> Unit,
    val remove: () -> Unit,
    val preview: @Composable (ChatImage) -> Unit,
)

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
    image: DraftImageControls? = null,
    quickPhrasesLabel: String = "",
    quickPhrases: (() -> Unit)? = null,
) {
    val enabled = !working && !committingMessage
    val canSubmit = enabled && (draft.isNotBlank() || image?.selected != null)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        image?.selected?.let { selected ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                image.preview(selected)
                TextButton(
                    onClick = image.remove,
                    enabled = enabled && !generating,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(image.removeLabel) }
            }
        }
        Row(
            Modifier.fillMaxWidth(),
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
                enabled = enabled,
            )
            SendOptions(
                label = optionsLabel,
                addWithoutReplyLabel = addWithoutReplyLabel,
                enabled = enabled && !generating &&
                    (canSubmit || draftReply != null || replyRound != null || image != null || quickPhrases != null),
                addWithoutReply = addWithoutReply.takeIf { canSubmit },
                draftReplyLabel = draftReplyLabel,
                draftReply = draftReply,
                replyRoundLabel = replyRoundLabel,
                replyRound = replyRound,
                image = image,
                quickPhrasesLabel = quickPhrasesLabel,
                quickPhrases = quickPhrases,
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
    image: DraftImageControls?,
    quickPhrasesLabel: String,
    quickPhrases: (() -> Unit)?,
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
            if (image != null) {
                Option(image.chooseLabel, image.choose)
                Option(image.pasteLabel, image.paste)
            }
            if (quickPhrases != null) Option(quickPhrasesLabel, quickPhrases)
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
