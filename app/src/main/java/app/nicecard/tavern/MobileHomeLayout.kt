package app.nicecard.tavern

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.nicecard.tavern.ui.ChatFindShortcut
import app.nicecard.tavern.ui.RegisterChatFindShortcut
import app.nicecard.tavern.ui.TavernIcon
import app.nicecard.tavern.ui.TavernIconButton
import app.nicecard.tavern.ui.TavernSymbol

@Composable
internal fun MobileHomeLayout(
    characters: Boolean,
    changeTab: () -> Unit,
    find: ChatFindShortcut,
    snackbar: SnackbarHostState,
    query: String,
    changeQuery: (String) -> Unit,
    searchLabel: String,
    filterCount: Int,
    filter: () -> Unit,
    enabled: Boolean,
    import: () -> Unit,
    more: () -> Unit,
    footer: @Composable () -> Unit,
    content: @Composable (Modifier, compact: Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current
    var searching by rememberSaveable { mutableStateOf(query.isNotEmpty()) }
    var requestKeyboard by remember { mutableStateOf(false) }
    val startSearch = { searching = true; requestKeyboard = true }
    val endSearch = {
        focus.clearFocus()
        changeQuery("")
        searching = false
        requestKeyboard = false
    }
    BackHandler(enabled = searching, onBack = endSearch)
    RegisterChatFindShortcut(find, enabled = true, open = startSearch)

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val scale = LocalDensity.current.fontScale
        val availableHeight = maxHeight
        val narrow = maxWidth < 340.dp
        val compact = maxWidth >= 480.dp && availableHeight < 420.dp
        val small = maxWidth / scale < 310.dp || (compact && maxWidth / scale < 490.dp)
        val inset = if (narrow) 12.dp else 16.dp
        // Let the keyboard share a short landscape window with the results.
        val searchOnly = searching && availableHeight < 320.dp
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(start = if (searching) 4.dp else inset, end = 6.dp)
                    .heightIn(min = if (availableHeight < 420.dp) 48.dp else 60.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (searching) {
                    val requester = remember { FocusRequester() }
                    LaunchedEffect(requestKeyboard) {
                        if (requestKeyboard) {
                            requester.requestFocus()
                            requestKeyboard = false
                        }
                    }
                    TavernIconButton(TavernSymbol.Back, stringResource(R.string.home_hide_search), endSearch)
                    BasicTextField(
                        value = query,
                        onValueChange = changeQuery,
                        modifier = Modifier.weight(1f).focusRequester(requester)
                            .semantics { contentDescription = searchLabel },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onBackground),
                        cursorBrush = SolidColor(colors.primary),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                        decorationBox = { field ->
                            Box(
                                Modifier.fillMaxWidth().background(colors.surfaceContainer, RoundedCornerShape(14.dp))
                                    .heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 6.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (query.isEmpty()) Text(
                                    searchLabel, color = colors.onSurfaceVariant, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis, modifier = Modifier.clearAndSetSemantics {},
                                )
                                field()
                            }
                        },
                    )
                    if (query.isNotEmpty()) {
                        TavernIconButton(TavernSymbol.Close, stringResource(R.string.clear_search), { changeQuery("") })
                    }
                    if (searchOnly) TavernIconButton(
                        TavernSymbol.Sliders, stringResource(R.string.conversation_filters), { focus.clearFocus(); filter() },
                    )
                } else {
                    val importLabel = stringResource(if (characters) R.string.home_import_role else R.string.import_history)
                    if (compact) {
                        HomeTabs(
                            characters, changeTab, filterCount, filter, small, Modifier.weight(1f),
                        )
                    } else BasicText(
                        stringResource(R.string.home_brand), Modifier.weight(1f).semantics { heading() },
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = colors.onBackground, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 26.sp, stepSize = 1.sp),
                    )
                    TextButton(
                        onClick = import, enabled = enabled,
                        modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = importLabel },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                    ) {
                        if (!small) {
                            TavernIcon(TavernSymbol.Import, 18.dp)
                            Spacer(Modifier.width(5.dp))
                        }
                        Text(
                            if (small) stringResource(R.string.home_import_short) else importLabel,
                            Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelLarge,
                        )
                    }
                    TavernIconButton(TavernSymbol.Search, searchLabel, startSearch)
                    TavernIconButton(TavernSymbol.More, stringResource(
                        if (characters) R.string.home_card_actions else R.string.conversation_list_actions,
                    ), more, enabled)
                }
            }
            if (!searchOnly && (!compact || searching)) {
                HomeTabs(
                    characters, changeTab, filterCount, { focus.clearFocus(); filter() }, small,
                    Modifier.fillMaxWidth().padding(horizontal = inset - 4.dp),
                )
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                content(Modifier.fillMaxSize().padding(horizontal = inset), compact)
                SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
            }
            if (!searchOnly && !(searching && availableHeight < 530.dp)) {
                Column(Modifier.fillMaxWidth().padding(horizontal = inset)) {
                    HorizontalDivider(color = colors.outlineVariant)
                    Box(Modifier.fillMaxWidth().padding(vertical = if (availableHeight < 420.dp) 4.dp else 11.dp)) {
                        footer()
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeTabs(
    characters: Boolean,
    changeTab: () -> Unit,
    filterCount: Int,
    filter: () -> Unit,
    small: Boolean,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(if (small) 4.dp else 12.dp),
        ) {
            HomeTab(stringResource(R.string.home_chats), !characters, changeTab)
            HomeTab(stringResource(R.string.character_library), characters, changeTab)
        }
        val filterText = stringResource(R.string.conversation_filters)
        val filterLabel = if (filterCount == 0) filterText else
            stringResource(R.string.conversation_filters_active, filterCount)
        TextButton(
            onClick = filter,
            modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = filterLabel },
            contentPadding = PaddingValues(4.dp),
            colors = ButtonDefaults.textButtonColors(
                contentColor = if (filterCount > 0) colors.primary else colors.onSurfaceVariant,
            ),
        ) {
            TavernIcon(TavernSymbol.Sliders, 18.dp)
            if (!small || filterCount > 0) {
                Spacer(Modifier.width(5.dp))
                Text(
                    if (small) filterCount.toString() else filterLabel,
                    Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@Composable
private fun HomeTab(label: String, active: Boolean, select: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.widthIn(min = 48.dp).heightIn(min = 48.dp).clip(MaterialTheme.shapes.small)
            .selectable(selected = active, role = Role.Tab, onClick = { if (!active) select() })
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label, Modifier.padding(vertical = 9.dp),
            color = if (active) colors.primary else colors.onSurfaceVariant,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
        )
        if (active) Box(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp)
                .size(26.dp, 3.dp).background(colors.primary, RoundedCornerShape(2.dp)),
        )
    }
}

@Composable
internal fun HomeActionRow(
    title: String,
    icon: TavernSymbol? = null,
    detail: String? = null,
    enabled: Boolean = true,
    chevron: Boolean = false,
    destructive: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 52.dp).padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) CompositionLocalProvider(LocalContentColor provides colors.primary) { TavernIcon(icon, 20.dp) }
        Text(
            title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall,
            color = if (destructive) colors.error else colors.onSurface,
        )
        if (!detail.isNullOrBlank()) Text(
            detail, Modifier.widthIn(max = 132.dp), style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        if (chevron) CompositionLocalProvider(LocalContentColor provides colors.onSurfaceVariant) {
            TavernIcon(TavernSymbol.ChevronNext, 18.dp)
        }
    }
}

@Composable
internal fun HomeToggle(
    label: String,
    checked: Boolean,
    hint: String? = null,
    change: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).toggleable(checked, role = Role.Switch, onValueChange = change)
            .heightIn(min = 52.dp).padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.titleSmall)
            if (hint != null) Text(
                hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked, onCheckedChange = null)
    }
}
