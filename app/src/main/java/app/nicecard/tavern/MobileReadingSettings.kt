package app.nicecard.tavern

import android.content.SharedPreferences
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.nicecard.tavern.ui.LocalReadingSettings
import app.nicecard.tavern.ui.ReadingSettings
import app.nicecard.tavern.ui.TavernIcon
import app.nicecard.tavern.ui.TavernSymbol
import app.nicecard.tavern.ui.style
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun MobileReadingSettings(
    initial: ChatReadingPreferences,
    store: SharedPreferences,
    content: @Composable (ReaderAppearance) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    var appearance by remember {
        val saved = store.getString("appearance", null)
        mutableStateOf(ReaderAppearance.entries.firstOrNull { it.name == saved } ?: ReaderAppearance.System)
    }
    val title = stringResource(R.string.reading_settings)
    val settings = remember(initial, title) { ReadingSettings(initial, title) { open = true } }
    CompositionLocalProvider(LocalReadingSettings provides settings) { content(appearance) }
    if (!open) return
    var draft by rememberSaveable { mutableStateOf(settings.preferences.encode()) }
    var theme by rememberSaveable { mutableStateOf(appearance) }
    val prefs = ChatReadingPreferences.decode(draft)
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    MobileReaderTheme(theme) {
        ChatSettingsBottomSheet(title, back = null, dismiss = { if (!saving) open = false }, busy = saving) {
            Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.background) {
                Text(
                    stringResource(R.string.reading_sample), Modifier.padding(14.dp),
                    style = prefs.style(MaterialTheme.typography.bodyLarge),
                )
            }
            ReaderChoices(
                stringResource(R.string.reading_message_size),
                listOf(R.string.reading_default, R.string.reading_large, R.string.reading_extra_large),
                prefs.size.ordinal, !saving,
            ) { draft = prefs.copy(size = ChatTextSize.entries[it]).encode() }
            ReaderChoices(
                stringResource(R.string.reading_spacing),
                listOf(R.string.reading_standard, R.string.reading_roomy), prefs.spacing.ordinal, !saving,
            ) { draft = prefs.copy(spacing = ChatLineSpacing.entries[it]).encode() }
            ReaderChoices(
                stringResource(R.string.reader_appearance),
                listOf(R.string.reader_system, R.string.reader_light, R.string.reader_dark), theme.ordinal, !saving,
            ) { theme = ReaderAppearance.entries[it] }
            if (failed) Text(stringResource(R.string.reading_save_error), color = MaterialTheme.colorScheme.error)
            Button(
                enabled = !saving,
                onClick = {
                    saving = true
                    failed = false
                    scope.launch {
                        val saved = withContext(Dispatchers.IO) {
                            store.edit().putString("preferences", draft).putString("appearance", theme.name).commit()
                        }
                        saving = false
                        if (saved) {
                            settings.preferences = prefs
                            appearance = theme
                            open = false
                        } else failed = true
                    }
                },
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp).heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.reading_save)) }
        }
    }
}

@Composable
private fun ReaderChoices(title: String, names: List<Int>, current: Int, enabled: Boolean, choose: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        FlowRow(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            names.forEachIndexed { index, name ->
                val checked = current == index
                TextButton(
                    enabled = enabled,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics { selected = checked },
                    onClick = { choose(index) },
                    colors = ButtonDefaults.textButtonColors(
                        containerColor = if (checked) colors.secondaryContainer else colors.surfaceContainer,
                        contentColor = if (checked) colors.primary else colors.onSurface,
                    ),
                    shape = MaterialTheme.shapes.small,
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                ) {
                    if (checked) TavernIcon(TavernSymbol.Check, 16.dp)
                    Text(stringResource(name))
                }
            }
        }
    }
}
