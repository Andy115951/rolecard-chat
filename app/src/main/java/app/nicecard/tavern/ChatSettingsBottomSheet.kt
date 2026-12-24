package app.nicecard.tavern

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.style.TextOverflow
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
    busy: Boolean = false,
    scrollContent: Boolean = true,
    content: @Composable (dismissThen: (() -> Unit) -> Unit) -> Unit,
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val rootScroll = rememberScrollState()
    var closing by remember { mutableStateOf(false) }
    val locked = closing || busy
    val dismissThen: (() -> Unit) -> Unit = { action ->
        if (!locked) {
            closing = true
            scope.launch {
                sheet.hide()
                action()
            }
        }
    }
    ModalBottomSheet(
        onDismissRequest = { if (!locked) dismiss() },
        sheetState = sheet,
        sheetGesturesEnabled = !locked,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        dragHandle = {
            Box(
                Modifier.padding(top = 11.dp, bottom = 8.dp).size(34.dp, 4.dp)
                    .background(MaterialTheme.colorScheme.outline, CircleShape),
            )
        },
        properties = ModalBottomSheetProperties(
            shouldDismissOnBackPress = back == null && !locked,
            shouldDismissOnClickOutside = !locked,
        ),
    ) {
        if (back != null) BackHandler(enabled = !locked, onBack = back)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val inset = if (maxWidth < 340.dp) 12.dp else 16.dp
            Column(
                Modifier.fillMaxWidth().heightIn(max = maxHeight * 0.92f).padding(horizontal = inset),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (back != null) TavernIconButton(TavernSymbol.Back, stringResource(R.string.back), back, !locked)
                    Text(
                        title,
                        Modifier.weight(1f).semantics { heading() },
                        style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                    TavernIconButton(TavernSymbol.Close, stringResource(R.string.close_models), { dismissThen(dismiss) }, !locked)
                }
                key(title) {
                    val scroll = if (back == null) rootScroll else rememberScrollState()
                    Column(
                        Modifier.fillMaxWidth().weight(1f, fill = false)
                            .then(if (scrollContent) Modifier.verticalScroll(scroll) else Modifier)
                            .padding(top = 8.dp, bottom = 12.dp),
                    ) {
                        content(dismissThen)
                    }
                }
            }
        }
    }
}
