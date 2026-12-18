package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import app.nicecard.tavern.ChatLineSpacing
import app.nicecard.tavern.ChatReadingPreferences
import app.nicecard.tavern.ChatTextSize
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal data class ReadingSettingsLabels(
    val title: String,
    val size: String,
    val defaultSize: String,
    val large: String,
    val extraLarge: String,
    val spacing: String,
    val standard: String,
    val roomy: String,
    val preview: String,
    val sample: String,
    val save: String,
    val cancel: String,
    val saveError: String,
)

internal class ReadingSettings(initial: ChatReadingPreferences, val title: String, val open: () -> Unit) {
    var preferences by mutableStateOf(initial)
}

internal val LocalReadingSettings = staticCompositionLocalOf<ReadingSettings?> { null }

internal fun ChatReadingPreferences.style(base: TextStyle): TextStyle = base.copy(
    fontSize = base.fontSize * size.scale,
    lineHeight = base.lineHeight * (size.scale * spacing.scale),
)

@Composable
internal fun ReadingSettingsHost(
    initial: ChatReadingPreferences,
    labels: ReadingSettingsLabels,
    save: suspend (ChatReadingPreferences) -> Unit,
    content: @Composable () -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val settings = remember(initial, labels.title) { ReadingSettings(initial, labels.title) { open = true } }
    CompositionLocalProvider(LocalReadingSettings provides settings) {
        content()
    }
    if (open) {
        ReadingSettingsDialog(settings.preferences, labels, close = { open = false }) { preferences ->
            if (settings.preferences != preferences) save(preferences)
            settings.preferences = preferences
            open = false
        }
    }
}

@Composable
private fun ReadingSettingsDialog(
    initial: ChatReadingPreferences,
    labels: ReadingSettingsLabels,
    close: () -> Unit,
    save: suspend (ChatReadingPreferences) -> Unit,
) {
    var storedDraft by rememberSaveable { mutableStateOf(initial.encode()) }
    val draft = ChatReadingPreferences.decode(storedDraft)
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = { if (!saving) close() },
        title = { Text(labels.title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(labels.size, style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    modifier = Modifier.selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    for ((size, label) in listOf(
                        ChatTextSize.Default to labels.defaultSize,
                        ChatTextSize.Large to labels.large,
                        ChatTextSize.ExtraLarge to labels.extraLarge,
                    )) {
                        FilterChip(
                            selected = draft.size == size,
                            onClick = { storedDraft = draft.copy(size = size).encode() },
                            label = { Text(label) },
                            enabled = !saving,
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
                Text(labels.spacing, style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    modifier = Modifier.selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    for ((spacing, label) in listOf(
                        ChatLineSpacing.Standard to labels.standard,
                        ChatLineSpacing.Roomy to labels.roomy,
                    )) {
                        FilterChip(
                            selected = draft.spacing == spacing,
                            onClick = { storedDraft = draft.copy(spacing = spacing).encode() },
                            label = { Text(label) },
                            enabled = !saving,
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
                Text(labels.preview, style = MaterialTheme.typography.titleSmall)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Text(labels.sample, Modifier.padding(14.dp), style = draft.style(MaterialTheme.typography.bodyLarge))
                }
                if (failed) Text(labels.saveError, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    saving = true
                    failed = false
                    scope.launch {
                        try {
                            save(draft)
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Exception) {
                            failed = true
                        } finally {
                            saving = false
                        }
                    }
                },
                enabled = !saving,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(labels.save) }
        },
        dismissButton = {
            TextButton(onClick = close, enabled = !saving, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(labels.cancel)
            }
        },
    )
}
