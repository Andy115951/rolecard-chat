package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
internal fun ConnectionActions(
    hint: String,
    testLabel: String,
    saveLabel: String,
    enabled: Boolean,
    onTest: () -> Unit,
    onSave: () -> Unit,
    dismiss: (@Composable () -> Unit)? = null,
) {
    val buttonPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            dismiss?.invoke()
            OutlinedButton(
                onClick = onTest,
                enabled = enabled,
                modifier = Modifier.heightIn(min = 48.dp),
                contentPadding = buttonPadding,
            ) {
                Text(testLabel)
            }
            Button(
                onClick = onSave,
                enabled = enabled,
                modifier = Modifier.heightIn(min = 48.dp),
                contentPadding = buttonPadding,
            ) {
                Text(saveLabel)
            }
        }
    }
}

@Composable
internal fun ConnectionTestResult(
    result: String?,
    failed: Boolean,
    enabled: Boolean,
    testWithoutStreamingLabel: String,
    onTestWithoutStreaming: (() -> Unit)?,
) {
    if (result == null) return
    val anchor = remember { BringIntoViewRequester() }
    Column(Modifier.bringIntoViewRequester(anchor)) {
        Text(
            result,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        )
        if (onTestWithoutStreaming != null) TextButton(
            onClick = onTestWithoutStreaming,
            enabled = enabled,
            modifier = Modifier.heightIn(min = 48.dp),
        ) { Text(testWithoutStreamingLabel) }
    }
    LaunchedEffect(result) { anchor.bringIntoView() }
}
