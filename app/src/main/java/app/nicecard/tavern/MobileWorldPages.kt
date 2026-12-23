package app.nicecard.tavern

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.ui.TavernIconButton
import app.nicecard.tavern.ui.TavernSymbol
import app.nicecard.tavern.ui.WorldBookPages
import app.nicecard.tavern.ui.WorldBrowser
import app.nicecard.tavern.ui.WorldForm
import app.nicecard.tavern.ui.WorldTrialPage

internal object MobileWorldPages : WorldBookPages {
    @Composable
    override fun Browse(page: WorldBrowser) = MobileWorldBook(page)

    @Composable
    override fun Trial(page: WorldTrialPage) = MobileWorldTrial(page)

    @Composable
    override fun Form(page: WorldForm, content: @Composable () -> Unit) {
        var confirm by rememberSaveable { mutableStateOf(false) }
        fun back() {
            if (page.saving) return
            if (page.dirty) confirm = true else page.close()
        }
        WorldPage(
            title = page.title,
            back = ::back,
            busy = page.saving,
            actions = {
                TextButton(
                    onClick = page.save, enabled = !page.saving && page.valid,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(page.saveLabel) }
            },
        ) { content() }
        if (confirm) AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(stringResource(R.string.reader_world_discard)) },
            confirmButton = {
                TextButton(onClick = page.close) {
                    Text(stringResource(R.string.reader_world_discard_yes), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.reader_world_discard_no)) }
            },
        )
    }
}

@Composable
internal fun WorldPage(
    title: String,
    back: () -> Unit,
    busy: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
    footer: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Dialog(
        onDismissRequest = { if (!busy) back() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false, dismissOnClickOutside = false,
            dismissOnBackPress = !busy, decorFitsSystemWindows = false,
        ),
    ) {
        (LocalView.current.parent as? DialogWindowProvider)?.window?.let {
            ReaderSystemBars(it, MaterialTheme.colorScheme.background, dialog = true)
        }
        Surface(
            Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
        ) {
            BoxWithConstraints(
                Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding(),
                contentAlignment = Alignment.TopCenter,
            ) {
                val inset = if (maxWidth < 340.dp) 12.dp else 16.dp
                val compact = maxHeight < 300.dp
                val showFooter = maxHeight >= 176.dp
                val largeType = LocalDensity.current.fontScale >= 1.4f
                Column(Modifier.widthIn(max = 640.dp).fillMaxSize()) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 6.dp).heightIn(min = if (compact) 48.dp else 64.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TavernIconButton(TavernSymbol.Back, stringResource(R.string.back), back, !busy)
                        Text(
                            title, Modifier.weight(1f).padding(start = 4.dp).semantics { heading() },
                            maxLines = if (largeType && !compact) 2 else 1,
                            overflow = TextOverflow.Ellipsis,
                            style = if (largeType) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                        )
                        actions()
                    }
                    Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = inset)) { content() }
                    if (footer != null && showFooter) Row(
                        Modifier.fillMaxWidth().padding(horizontal = inset, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        content = footer,
                    )
                }
            }
        }
    }
}

@Composable
internal fun WorldPrimaryButton(
    enabled: Boolean,
    click: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Button(
        onClick = click, enabled = enabled, modifier = modifier.heightIn(min = 48.dp),
        shape = MaterialTheme.shapes.medium,
        contentPadding = if (LocalDensity.current.fontScale >= 1.4f) PaddingValues(8.dp) else ButtonDefaults.ContentPadding,
        content = content,
    )
}
