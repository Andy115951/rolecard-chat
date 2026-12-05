package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.MAX_CARD_LINK_LENGTH
import app.nicecard.tavern.parseCardLink
import kotlinx.coroutines.Job
import okhttp3.HttpUrl

internal data class CardLinkLabels(
    val title: String,
    val field: String,
    val hint: String,
    val invalid: String,
    val download: String,
    val downloading: String,
)

@Composable
internal fun CardLinkDialog(
    labels: CardLinkLabels,
    cancel: String,
    busy: Boolean,
    error: String?,
    download: (HttpUrl) -> Job?,
    close: () -> Unit,
    initialAddress: String = "",
) {
    var address by remember { mutableStateOf(initialAddress) }
    var submitted by remember { mutableStateOf<String?>(null) }
    var request by remember { mutableStateOf<Job?>(null) }
    val link = parseCardLink(address)
    val invalid = address.isNotBlank() && link == null
    val fieldError = if (invalid) labels.invalid else error?.takeIf { submitted == address }
    DisposableEffect(Unit) {
        onDispose { request?.cancel() }
    }

    AlertDialog(
        onDismissRequest = close,
        modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(0.92f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(labels.title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it.take(MAX_CARD_LINK_LENGTH + 1) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    label = { Text(labels.field) },
                    supportingText = {
                        Text(fieldError ?: labels.hint, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    },
                    isError = fieldError != null,
                    maxLines = 3,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                if (busy && request != null) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(labels.downloading, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    link?.let {
                        submitted = address
                        request = download(it)
                    }
                },
                enabled = !busy && link != null,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(labels.download) }
        },
        dismissButton = { TextButton(onClick = close, modifier = Modifier.heightIn(min = 48.dp)) { Text(cancel) } },
    )
}
