package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.nicecard.tavern.ChatTokenUsage
import app.nicecard.tavern.TokenUsage
import java.text.NumberFormat

internal data class ChatTokenUsageLabels(
    val title: String,
    val empty: String,
    val latest: String,
    val unreported: String,
    val totals: String,
    val coverage: (String, String) -> String,
    val input: String,
    val output: String,
    val total: String,
    val close: String,
)

@Composable
internal fun ChatTokenUsageDialog(usage: ChatTokenUsage, labels: ChatTokenUsageLabels, onDismiss: () -> Unit) {
    val numberFormat = remember { NumberFormat.getIntegerInstance() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(labels.title) },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (usage.completedRequests == 0L) {
                    Text(labels.empty)
                } else {
                    usage.latest?.let { latest ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            UsageHeading(labels.latest)
                            Text(latest.model)
                            val tokens = latest.tokens
                            if (tokens == null) Text(labels.unreported)
                            else UsageCounts(tokens, labels, numberFormat)
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        UsageHeading(labels.totals)
                        Text(labels.coverage(numberFormat.format(usage.reportedRequests), numberFormat.format(usage.completedRequests)))
                        UsageCounts(usage.totals, labels, numberFormat)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(labels.close) } },
    )
}

@Composable
private fun UsageHeading(title: String) {
    Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
}

@Composable
private fun UsageCounts(tokens: TokenUsage, labels: ChatTokenUsageLabels, numberFormat: NumberFormat) {
    tokens.input?.let { Text("${labels.input} · ${numberFormat.format(it)}") }
    tokens.output?.let { Text("${labels.output} · ${numberFormat.format(it)}") }
    tokens.total?.let { Text("${labels.total} · ${numberFormat.format(it)}") }
}
