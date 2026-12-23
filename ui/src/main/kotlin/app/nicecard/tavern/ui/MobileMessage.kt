package app.nicecard.tavern.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val PlayerBubbleShape = RoundedCornerShape(18.dp, 18.dp, 5.dp, 18.dp)

/** Keep message text selectable while providing a named tap action on the player's bubble. */
@Composable
internal fun MobileMessage(
    own: Boolean,
    speaker: String,
    showOwnSpeaker: Boolean,
    showAvatar: Boolean,
    portrait: ImageBitmap?,
    separateSpeaker: Boolean,
    bookmarked: Boolean,
    searchResultLabel: String?,
    excluded: Boolean,
    labels: MessageLabels,
    position: String?,
    versions: (() -> Unit)?,
    openActions: (() -> Unit)?,
    actions: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val accent = colors.primary
    val marked = searchResultLabel != null
    if (separateSpeaker) HorizontalDivider(color = colors.outlineVariant)
    val highlight = if (marked) Modifier.drawBehind {
        val stroke = 3.dp.toPx()
        val x = if (layoutDirection == LayoutDirection.Ltr) stroke / 2 else size.width - stroke / 2
        drawLine(accent, Offset(x, 0f), Offset(x, size.height), stroke)
    }.semantics { stateDescription = searchResultLabel.orEmpty() } else Modifier
    if (own) {
        val tap = if (openActions == null) Modifier else Modifier.clickable(
            role = Role.Button, onClickLabel = labels.actions, onClick = openActions,
        )
        Surface(
            // Limit line length while leaving short messages at their natural width.
            modifier = Modifier.fillMaxWidth(0.91f).wrapContentWidth(Alignment.End),
            shape = PlayerBubbleShape,
            color = if (excluded) colors.surfaceContainer else colors.primaryContainer,
            contentColor = if (excluded) colors.onSurfaceVariant else colors.onPrimaryContainer,
        ) {
            Column(
                highlight.then(tap).heightIn(min = 48.dp).padding(horizontal = 15.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                if (bookmarked || showOwnSpeaker) Text(
                    listOfNotNull(speaker.takeIf { showOwnSpeaker }, labels.bookmarked.takeIf { bookmarked })
                        .joinToString(" · "),
                    color = colors.primary, style = MaterialTheme.typography.labelMedium,
                )
                content()
            }
        }
        actions()
    } else {
        val background = if (marked) Modifier.clip(MaterialTheme.shapes.small)
            .background(colors.secondaryContainer).then(highlight).padding(horizontal = 10.dp, vertical = 6.dp)
        else Modifier
        CompositionLocalProvider(LocalContentColor provides if (excluded) colors.onSurfaceVariant else colors.onBackground) {
            Column(Modifier.fillMaxWidth().then(background)) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    if (showAvatar) CharacterAvatar(speaker, portrait, 27.dp)
                    Text(
                        speaker, modifier = Modifier.weight(1f),
                        color = if (excluded) colors.onSurfaceVariant else colors.primary,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    if (bookmarked) Box(Modifier.semantics { contentDescription = labels.bookmarked }) {
                        TavernIcon(TavernSymbol.Bookmark, 16.dp)
                    }
                    if (position != null) ReplyVersionPositionButton(
                        position, labels.replyVersions, versions != null, { versions?.invoke() },
                        modifier = Modifier.fillMaxWidth(0.38f),
                    )
                    actions()
                }
                content()
            }
        }
    }
}
