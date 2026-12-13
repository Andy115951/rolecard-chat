package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
internal fun ConnectionActions(
    testLabel: String,
    saveLabel: String,
    enabled: Boolean,
    testing: Boolean,
    onTest: () -> Unit,
    onStopTest: () -> Unit,
    onSave: (resumeAfterSave: Boolean) -> Unit,
    status: @Composable () -> Unit,
    dismiss: (@Composable () -> Unit)? = null,
    saveOnlyLabel: String? = null,
) {
    val buttonPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        status()
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            dismiss?.invoke()
            OutlinedButton(
                onClick = if (testing) onStopTest else onTest,
                enabled = enabled,
                modifier = Modifier.heightIn(min = 48.dp),
                contentPadding = buttonPadding,
            ) {
                Text(testLabel)
            }
            if (saveOnlyLabel != null) TextButton(
                onClick = { onSave(false) },
                enabled = enabled && !testing,
                modifier = Modifier.heightIn(min = 48.dp),
                contentPadding = buttonPadding,
            ) { Text(saveOnlyLabel) }
            Button(
                onClick = { onSave(true) },
                enabled = enabled && !testing,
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
    message: String,
    announce: Boolean,
    failed: Boolean,
    enabled: Boolean,
    testWithoutStreamingLabel: String,
    onTestWithoutStreaming: (() -> Unit)?,
) {
    Column {
        Text(
            message,
            modifier = if (announce) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier,
            style = MaterialTheme.typography.bodySmall,
            color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (onTestWithoutStreaming != null) TextButton(
            onClick = onTestWithoutStreaming,
            enabled = enabled,
            modifier = Modifier.heightIn(min = 48.dp),
        ) { Text(testWithoutStreamingLabel) }
    }
}
