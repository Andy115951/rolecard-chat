package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.MAX_CHAT_DRAFT_LENGTH

data class DraftEditorLabels(
    val expand: String,
    val title: String,
    val field: String,
    val lengthWarning: String,
    val save: String,
    val cancel: String,
)

@Composable
internal fun DraftEditorDialog(
    draft: String,
    labels: DraftEditorLabels,
    viewport: Modifier,
    properties: DialogProperties,
    enabled: Boolean,
    dismiss: () -> Unit,
    save: (String) -> Unit,
) {
    var text by rememberSaveable(draft) { mutableStateOf(draft) }
    val inputFocus = remember { FocusRequester() }
    Dialog(onDismissRequest = dismiss, properties = properties) {
        Box(viewport, contentAlignment = Alignment.Center) {
            Surface(
                modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(0.94f)
                    .heightIn(max = 680.dp).fillMaxHeight(0.9f),
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.large,
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(labels.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                    MessageInput(
                        value = text,
                        onValueChange = { text = it },
                        label = labels.field,
                        lengthWarning = labels.lengthWarning,
                        modifier = Modifier.weight(1f).fillMaxWidth().focusRequester(inputFocus),
                        maxLines = Int.MAX_VALUE,
                        enabled = enabled,
                        initialSelection = TextRange(draft.length),
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    ) {
                        TextButton(onClick = dismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(labels.cancel)
                        }
                        Button(
                            onClick = { save(text) },
                            enabled = enabled && text != draft && text.length <= MAX_CHAT_DRAFT_LENGTH,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(labels.save)
                        }
                    }
                }
            }
        }
        LaunchedEffect(Unit) { inputFocus.requestFocus() }
    }
}
