package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.nicecard.tavern.ConnectionProfiles
import app.nicecard.tavern.ModelConnection

@Composable
fun SavedConnections(
    profiles: ConnectionProfiles,
    label: String,
    enabled: Boolean,
    connectionName: @Composable (ModelConnection) -> String,
    select: (ModelConnection) -> Unit,
) {
    if (profiles.entries.size < 2) return
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) { Text(label) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            for (profile in profiles.entries) {
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(connectionName(profile), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(profile.model, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    },
                    onClick = { open = false; select(profile) },
                )
            }
        }
    }
}
