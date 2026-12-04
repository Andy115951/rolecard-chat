package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import app.nicecard.tavern.WorldInfo

data class WorldInfoLabels(
    val title: String,
    val prompt: String,
    val limited: String,
    val importFile: String,
    val replaceFile: String,
    val remove: String,
    val close: String,
)

@Composable
fun WorldInfoDialog(
    world: WorldInfo?,
    labels: WorldInfoLabels,
    selectFile: () -> Unit,
    remove: () -> Unit,
    close: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = close,
        title = { Text(labels.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (world == null) Text(labels.prompt)
                else {
                    Text(world.name)
                    if (world.limited) Text(labels.limited)
                    TextButton(onClick = remove) { Text(labels.remove) }
                }
            }
        },
        confirmButton = { TextButton(onClick = selectFile) { Text(if (world == null) labels.importFile else labels.replaceFile) } },
        dismissButton = { TextButton(onClick = close) { Text(labels.close) } },
    )
}
