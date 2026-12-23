package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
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
import app.nicecard.tavern.ChatboxExportOptions

internal data class ChatboxExportLabels(
    val title: String,
    val summary: String,
    val versions: String,
    val mapping: String,
    val excluded: String,
    val warning: String,
    val next: @Composable (Int) -> String,
    val selectedOutside: @Composable (Int) -> String,
    val selectResults: String,
    val clearSelection: String,
    val save: @Composable (Int) -> String,
    val cancel: String,
)

@Composable
internal fun ChatboxExportDialog(
    labels: ChatboxExportLabels,
    count: Int,
    close: () -> Unit,
    sheet: ChatSettingsSheet? = null,
    export: (ChatboxExportOptions) -> Unit,
) {
    var versions by rememberSaveable { mutableStateOf(true) }
    var excluded by rememberSaveable { mutableStateOf(false) }
    val submit = { export(ChatboxExportOptions(versions, excluded)) }
    val body: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(labels.summary, style = MaterialTheme.typography.bodyMedium)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ExportCheckbox(labels.versions, versions) { versions = it }
            if (versions) Text(
                labels.mapping,
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ExportCheckbox(labels.excluded, excluded) { excluded = it }
            if (excluded) Text(labels.warning, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
    if (sheet != null) {
        sheet(labels.title, null, close) { dismissThen ->
            body()
            Button(
                onClick = { dismissThen(submit) },
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 48.dp),
                shape = MaterialTheme.shapes.large,
            ) { Text(labels.save(count)) }
        }
    } else AlertDialog(
        onDismissRequest = close,
        title = { Text(labels.title) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { body() } },
        confirmButton = {
            TextButton(onClick = submit, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.save(count)) }
        },
        dismissButton = {
            TextButton(onClick = close, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.cancel) }
        },
    )
}
