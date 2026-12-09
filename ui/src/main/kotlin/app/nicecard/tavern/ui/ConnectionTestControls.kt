package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
fun ConnectionTestControls(
    buttonLabel: String,
    hint: String,
    result: String?,
    failed: Boolean,
    enabled: Boolean,
    onTest: () -> Unit,
    testWithoutStreamingLabel: String,
    onTestWithoutStreaming: (() -> Unit)?,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedButton(onClick = onTest, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(buttonLabel)
        }
        Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        result?.let {
            val anchor = remember { BringIntoViewRequester() }
            Column(Modifier.bringIntoViewRequester(anchor)) {
                Text(
                    it,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                )
                if (onTestWithoutStreaming != null) TextButton(
                    onClick = onTestWithoutStreaming,
                    enabled = enabled,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(testWithoutStreamingLabel) }
            }
            LaunchedEffect(it) { anchor.bringIntoView() }
        }
    }
}
