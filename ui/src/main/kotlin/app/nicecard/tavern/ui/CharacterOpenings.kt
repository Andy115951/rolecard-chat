package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.CharacterCard
import app.nicecard.tavern.ChatReadingPreferences
import app.nicecard.tavern.UserRole
import app.nicecard.tavern.renderOpening

data class OpeningPreviewLabels(val readFull: String, val back: String)

private const val OPENING_EXCERPT_CHARS = 800

@Composable
fun CharacterOpenings(
    card: CharacterCard,
    selected: Int?,
    enabled: Boolean,
    openingLabel: @Composable (Int) -> String,
    withoutOpeningLabel: String,
    select: (Int?) -> Unit,
    previewLabels: OpeningPreviewLabels,
    userRole: UserRole = UserRole(),
    scenarioOverride: String = "",
) {
    val openings = remember(card, userRole, scenarioOverride) {
        card.greetings.map { card.renderOpening(it, userRole.name, userRole.description, scenarioOverride) }
    }
    if (openings.isNotEmpty()) {
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            OpeningChoiceRow(withoutOpeningLabel, null, selected == null, enabled) { select(null) }
            openings.forEachIndexed { index, opening ->
                OpeningChoiceRow(openingLabel(index + 1), opening, selected == index, enabled, previewLabels) { select(index) }
            }
        }
    }
}

@Composable
internal fun OpeningChoiceRow(
    label: String,
    preview: String?,
    selected: Boolean,
    enabled: Boolean,
    previewLabels: OpeningPreviewLabels? = null,
    select: () -> Unit,
) {
    val excerpt = remember(preview) {
        if (preview == null || preview.length <= OPENING_EXCERPT_CHARS) preview else {
            val limit = if (preview[OPENING_EXCERPT_CHARS - 1].isHighSurrogate()) OPENING_EXCERPT_CHARS - 1
            else OPENING_EXCERPT_CHARS
            preview.substring(0, limit).trimEnd() + "…"
        }
    }
    var clipped by remember(excerpt) { mutableStateOf(false) }
    var readingFull by rememberSaveable(preview) { mutableStateOf(false) }
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = select)
                .padding(vertical = if (excerpt == null) 0.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RadioButton(selected, onClick = null, enabled = enabled)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(label, style = MaterialTheme.typography.labelLarge)
                if (excerpt != null) Text(
                    excerpt, maxLines = 3, overflow = TextOverflow.Ellipsis,
                    onTextLayout = { clipped = it.hasVisualOverflow },
                )
            }
        }
        if (selected && previewLabels != null && (clipped || excerpt != preview)) {
            TextButton(
                onClick = { readingFull = true }, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(previewLabels.readFull) }
        }
    }
    if (selected && readingFull && preview != null && previewLabels != null) {
        val back = { readingFull = false }
        AlertDialog(
            onDismissRequest = back,
            modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(0.92f),
            properties = DialogProperties(usePlatformDefaultWidth = false),
            title = { Text(label) },
            text = {
                Column(Modifier.fillMaxWidth().heightIn(max = 440.dp).verticalScroll(rememberScrollState())) {
                    val reading = LocalReadingSettings.current?.preferences ?: ChatReadingPreferences()
                    SelectionContainer { FormattedReply(preview, reading = reading) }
                }
            },
            confirmButton = {
                TextButton(onClick = back, modifier = Modifier.heightIn(min = 48.dp)) { Text(previewLabels.back) }
            },
        )
    }
}
