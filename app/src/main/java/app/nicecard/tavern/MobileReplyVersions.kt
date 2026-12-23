package app.nicecard.tavern

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.nicecard.tavern.ui.TavernIcon
import app.nicecard.tavern.ui.TavernSymbol

@Composable
internal fun MobileReplyVersions(
    replies: List<ReplyVersion>,
    current: String,
    busy: Boolean,
    error: String?,
    close: () -> Unit,
    choose: (String) -> Unit,
    viewDetails: (compare: Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    ChatSettingsBottomSheet(
        title = stringResource(R.string.reply_versions), back = null, dismiss = close,
        busy = busy, scrollContent = false,
    ) { dismissThen ->
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Text(
                    stringResource(R.string.reader_versions_info), color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (error != null) Text(error, color = colors.error)
            }
            itemsIndexed(replies) { index, reply ->
                val active = current == reply.content
                Surface(
                    modifier = Modifier.fillMaxWidth().semantics { selected = active },
                    shape = MaterialTheme.shapes.medium,
                    color = if (active) colors.secondaryContainer else colors.surfaceContainer,
                    enabled = !busy,
                    onClick = { if (active) dismissThen { viewDetails(false) } else choose(reply.content) },
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        FlowRow(
                            Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                listOfNotNull(stringResource(R.string.reader_version_name, index + 1), reply.speakerName)
                                    .joinToString(" · "),
                                style = MaterialTheme.typography.titleSmall,
                                color = if (active) colors.primary else colors.onSurface,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    stringResource(if (active) R.string.reader_version_active else R.string.reader_version_pick),
                                    color = colors.primary, style = MaterialTheme.typography.labelMedium,
                                )
                                if (active) TavernIcon(TavernSymbol.Check, 16.dp)
                            }
                        }
                        Text(
                            remember(reply.content) { readingMessageExcerpt(reply.content, hasImage = false) }.orEmpty(),
                            maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
            item {
                TextButton(
                    onClick = { dismissThen { viewDetails(true) } }, enabled = !busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    TavernIcon(TavernSymbol.Layers, 18.dp)
                    Text(stringResource(R.string.reader_version_compare), Modifier.padding(start = 6.dp))
                }
                TextButton(
                    onClick = { dismissThen { viewDetails(false) } }, enabled = !busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.reader_version_details), color = colors.onSurfaceVariant) }
            }
        }
    }
}
