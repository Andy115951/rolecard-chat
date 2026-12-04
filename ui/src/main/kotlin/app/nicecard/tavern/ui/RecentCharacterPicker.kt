package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.nicecard.tavern.RecentCharacter

data class RecentCharacterLabels(
    val title: String,
    val loading: String,
    val search: String,
    val clear: String,
    val empty: String,
    val noMatches: String,
    val close: String,
)

@Composable
fun <T> RecentCharacterPicker(
    labels: RecentCharacterLabels,
    enabled: Boolean,
    load: suspend () -> List<RecentCharacter<T>>,
    sourceLabel: @Composable (T) -> String,
    select: (T) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    TextButton(onClick = { open = true }, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(labels.title)
    }
    if (!open) return

    val characters by produceState<List<RecentCharacter<T>>?>(null) { value = load() }
    var search by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(labels.title) },
        text = {
            val loaded = characters
            when {
                loaded == null -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(labels.loading, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
                loaded.isEmpty() -> Text(labels.empty)
                else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (loaded.size > 1) ConversationSearchField(search, { search = it }, labels.search, labels.clear)
                    val matching = loaded.filter { it.name.contains(search.trim(), ignoreCase = true) }
                    if (matching.isEmpty()) Text(labels.noMatches)
                    else LazyColumn(Modifier.fillMaxWidth().heightIn(max = 256.dp)) {
                        items(matching) { character ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(character.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            sourceLabel(character.source), style = MaterialTheme.typography.bodySmall,
                                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                },
                                onClick = { open = false; select(character.source) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { open = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.close) }
        },
    )
}
