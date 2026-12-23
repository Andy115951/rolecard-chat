package app.nicecard.tavern

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.nicecard.tavern.ui.TavernIconButton
import app.nicecard.tavern.ui.TavernSymbol
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChatSettingsBottomSheet(
    title: String,
    back: (() -> Unit)?,
    dismiss: () -> Unit,
    content: @Composable (dismissThen: (() -> Unit) -> Unit) -> Unit,
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val rootScroll = rememberScrollState()
    var closing by remember { mutableStateOf(false) }
    val dismissThen: (() -> Unit) -> Unit = { action ->
        if (!closing) {
            closing = true
            scope.launch {
                sheet.hide()
                action()
            }
        }
    }
    ModalBottomSheet(
        onDismissRequest = dismiss,
        sheetState = sheet,
        sheetGesturesEnabled = !closing,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        properties = ModalBottomSheetProperties(
            shouldDismissOnBackPress = back == null && !closing,
            shouldDismissOnClickOutside = !closing,
        ),
    ) {
        if (back != null) BackHandler(enabled = !closing, onBack = back)
        Column(
            Modifier.fillMaxWidth().fillMaxHeight(0.8f).padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (back != null) TavernIconButton(TavernSymbol.Back, stringResource(R.string.back), back, !closing)
                Text(
                    title,
                    Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                )
                TavernIconButton(TavernSymbol.Close, stringResource(R.string.close_models), { dismissThen(dismiss) }, !closing)
            }
            key(title) {
                val scroll = if (back == null) rootScroll else rememberScrollState()
                Column(
                    Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(scroll).padding(top = 8.dp),
                ) {
                    content(dismissThen)
                }
            }
        }
    }
}
