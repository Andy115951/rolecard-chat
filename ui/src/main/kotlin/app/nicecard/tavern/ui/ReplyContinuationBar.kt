package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
internal fun ReplyContinuationBar(
    message: String,
    continueLabel: String,
    warning: Boolean,
    continueReply: (() -> Unit)?,
    switchModelLabel: String,
    switchModel: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = if (warning) colors.errorContainer else colors.surfaceVariant,
        contentColor = if (warning) colors.onErrorContainer else colors.onSurfaceVariant,
    ) {
        val notice: @Composable (Modifier) -> Unit = { modifier ->
            Text(
                message,
                modifier.padding(vertical = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        val padding = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
        if (switchModel == null) {
            BoxWithConstraints {
                val actionWidth = maxWidth * 0.45f
                Row(padding, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    notice(Modifier.weight(1f))
                    if (continueReply != null) TextButton(
                        onClick = continueReply,
                        modifier = Modifier.widthIn(max = actionWidth).heightIn(min = 48.dp),
                    ) { Text(continueLabel, textAlign = TextAlign.Center) }
                }
            }
        } else {
            Column(padding) {
                notice(Modifier.fillMaxWidth())
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                    if (continueReply != null) TextButton(
                        onClick = continueReply,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(continueLabel) }
                    TextButton(
                        onClick = switchModel,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(switchModelLabel) }
                }
            }
        }
    }
}
