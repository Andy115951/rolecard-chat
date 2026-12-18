package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

data class MessageLinkLabels(val title: String, val open: String, val cancel: String, val error: String)

@Composable
internal fun MessageLinkDialog(url: String, labels: MessageLinkLabels, close: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    var failed by remember(url) { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = close,
        modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(0.92f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(labels.title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SelectionContainer {
                    Text(url, style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr))
                }
                if (failed) Text(
                    labels.error,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    failed = try {
                        uriHandler.openUri(url)
                        false
                    } catch (_: Exception) {
                        true
                    }
                    if (!failed) close()
                },
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(labels.open) }
        },
        dismissButton = {
            TextButton(onClick = close, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.cancel) }
        },
    )
}
