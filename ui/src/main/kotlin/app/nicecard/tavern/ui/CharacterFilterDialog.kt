package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.CharacterFilters

internal data class CharacterFilterLabels(
    val button: @Composable (Int) -> String,
    val title: String,
    val favoritesOnly: String,
    val searchTags: String,
    val allTags: String,
    val noTagsFound: String,
    val clearFilters: String,
    val apply: String,
    val cancel: String,
)

private val characterFiltersSaver = listSaver<CharacterFilters, Any>(
    save = { listOf(it.favoritesOnly) + it.tags },
    restore = { values -> CharacterFilters(values.first() as Boolean, values.drop(1).map { it as String }) },
)

@Composable
internal fun rememberCharacterFilters(initial: CharacterFilters = CharacterFilters()): MutableState<CharacterFilters> =
    rememberSaveable(stateSaver = characterFiltersSaver) { mutableStateOf(initial) }

@Composable
internal fun CharacterFilterDialog(
    initial: CharacterFilters,
    tags: List<String>,
    favoritesAvailable: Boolean,
    labels: CharacterFilterLabels,
    clearSearchLabel: String,
    close: () -> Unit,
    apply: (CharacterFilters) -> Unit,
) {
    var draft by rememberCharacterFilters(initial)
    var search by rememberSaveable { mutableStateOf("") }
    val matching = remember(tags, search) { tags.filter { it.contains(search.trim(), ignoreCase = true) } }
    AlertDialog(
        onDismissRequest = close,
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.92f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(labels.title) },
        text = {
            LazyColumn(
                Modifier.fillMaxWidth().heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (favoritesAvailable || initial.favoritesOnly) item {
                    CharacterFilterCheckbox(labels.favoritesOnly, draft.favoritesOnly) {
                        draft = draft.copy(favoritesOnly = it)
                    }
                }
                if (tags.isNotEmpty()) {
                    item { ConversationSearchField(search, { search = it }, labels.searchTags, clearSearchLabel) }
                    if (tags.size > 1) item { Text(labels.allTags, style = MaterialTheme.typography.bodySmall) }
                    if (matching.isEmpty()) item {
                        Text(labels.noTagsFound, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    }
                    items(matching, key = String::lowercase) { tag ->
                        CharacterFilterCheckbox(tag, draft.includesTag(tag)) {
                            draft = draft.withTag(tag, it)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { apply(draft) },
                modifier = Modifier.heightIn(min = 48.dp),
                enabled = draft != initial,
            ) { Text(labels.apply) }
        },
        dismissButton = {
            TextButton(onClick = close, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.cancel) }
        },
    )
}

@Composable
private fun CharacterFilterCheckbox(label: String, checked: Boolean, change: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = change),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Checkbox(checked, onCheckedChange = null)
        Text(label)
    }
}
