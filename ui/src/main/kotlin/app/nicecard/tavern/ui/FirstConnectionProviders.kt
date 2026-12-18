package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import app.nicecard.tavern.ModelPreset

@Composable
internal fun FirstConnectionProviders(
    hostedLabel: String,
    endpointLabel: String,
    name: @Composable (ModelPreset) -> String,
    choose: (ModelPreset) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 296.dp && LocalDensity.current.fontScale <= 1.25f) 2 else 1
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ProviderSectionTitle(hostedLabel)
            ProviderRows(ModelPreset.entries.filterNot(ModelPreset::hasEditableAddress), columns, name, choose)
            HorizontalDivider()
            ProviderSectionTitle(endpointLabel)
            ProviderRows(ModelPreset.entries.filter(ModelPreset::hasEditableAddress), columns, name, choose)
        }
    }
}

@Composable
private fun ProviderSectionTitle(title: String) {
    Text(
        title,
        modifier = Modifier.semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ProviderRows(
    providers: List<ModelPreset>,
    columns: Int,
    name: @Composable (ModelPreset) -> String,
    choose: (ModelPreset) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        providers.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (provider in row) {
                    OutlinedButton(
                        onClick = { choose(provider) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = MaterialTheme.shapes.medium,
                    ) { Text(name(provider), textAlign = TextAlign.Center) }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
