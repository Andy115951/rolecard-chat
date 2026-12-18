package app.nicecard.tavern.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

internal data class ChatPickerRow(val title: String, val detail: String? = null, val current: Boolean = false)

internal data class ChatPickerSearch<T>(
    val label: String,
    val clear: String,
    val noMatches: String,
    val title: (T) -> String,
    val itemKey: (T) -> Any,
    val query: MutableState<String>? = null,
)

@Composable
internal fun <T> ChatPickerDialog(
    title: String,
    chats: List<T>,
    enabled: Boolean,
    loading: Boolean = false,
    empty: String,
    error: String? = null,
    describe: @Composable (T) -> ChatPickerRow,
    closeLabel: String,
    close: () -> Unit,
    open: (T) -> Unit,
    search: ChatPickerSearch<T>? = null,
    trailingAction: (@Composable (T) -> Unit)? = null,
    viewport: Modifier = Modifier,
    properties: DialogProperties = DialogProperties(usePlatformDefaultWidth = false),
) {
    val defaultQuery = rememberSaveable { mutableStateOf("") }
    var query by (search?.query ?: defaultQuery)
    val term = query.trim()
    val matching = remember(chats, term, search?.title) {
        if (search == null || term.isEmpty()) chats
        else chats.filter { search.title(it).contains(term, ignoreCase = true) }
    }
    val listState = rememberLazyListState()
    DialogWithActions(
        title = title,
        viewport = viewport,
        properties = properties,
        close = close,
        actions = {
            TextButton(onClick = close, modifier = Modifier.heightIn(min = 48.dp)) { Text(closeLabel) }
        },
        content = {
            val focus = LocalFocusManager.current
            LazyColumn(
                Modifier.fillMaxWidth().heightIn(max = 420.dp),
                state = listState,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (search != null && !loading && error == null && chats.isNotEmpty()) {
                    item(key = "chat-picker-search") {
                        ConversationSearchField(
                            query,
                            {
                                query = it
                                listState.requestScrollToItem(0)
                            },
                            search.label,
                            search.clear,
                            onSearch = { focus.clearFocus() },
                        )
                    }
                }
                when {
                    loading -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                    error != null -> item { Text(error, color = MaterialTheme.colorScheme.error) }
                    chats.isEmpty() -> item { Text(empty) }
                    matching.isEmpty() -> item { Text(requireNotNull(search).noMatches) }
                    else -> items(matching, key = search?.itemKey) { chat ->
                        val summary = describe(chat)
                        val colors = MaterialTheme.colorScheme
                        val currentStyle = if (summary.current) {
                            Modifier.background(colors.secondaryContainer, MaterialTheme.shapes.small)
                                .semantics { selected = true }
                        } else Modifier
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            DropdownMenuItem(
                                text = {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            summary.title,
                                            color = if (summary.current) colors.onSecondaryContainer
                                                else LocalContentColor.current,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (summary.detail != null) Text(
                                            summary.detail,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (summary.current) colors.onSecondaryContainer
                                                else colors.onSurfaceVariant,
                                        )
                                    }
                                },
                                enabled = enabled,
                                onClick = { if (summary.current) close() else open(chat) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).then(currentStyle),
                            )
                            trailingAction?.invoke(chat)
                        }
                    }
                }
            }
        },
    )
}
