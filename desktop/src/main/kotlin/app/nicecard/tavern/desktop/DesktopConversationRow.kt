package app.nicecard.tavern.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
internal fun DesktopConversationRow(
    selected: Boolean,
    enabled: Boolean,
    open: () -> Unit,
    actions: @Composable (Modifier) -> Unit,
    content: @Composable RowScope.() -> Unit,
) {
    val hoverSource = remember { MutableInteractionSource() }
    val hovered by hoverSource.collectIsHoveredAsState()
    var bodyFocused by remember { mutableStateOf(false) }
    var actionsFocused by remember { mutableStateOf(false) }
    val ink = MaterialTheme.colorScheme.onSurface
    val showActions = selected || hovered || bodyFocused || actionsFocused
    val background = when {
        selected -> ink.copy(alpha = 0.085f)
        showActions -> ink.copy(alpha = 0.045f)
        else -> Color.Transparent
    }
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
            .background(background).hoverable(hoverSource),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f).heightIn(min = 52.dp)
                .onFocusChanged { bodyFocused = it.isFocused }
                .clickable(enabled = enabled, role = Role.Button, onClick = open)
                .semantics { this.selected = selected }
                .padding(start = 8.dp, top = 6.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
        // Preserve the action's location and keyboard access when it is visually hidden.
        actions(
            Modifier.onFocusChanged { actionsFocused = it.isFocused }
                .alpha(if (showActions) 1f else 0f),
        )
    }
}
