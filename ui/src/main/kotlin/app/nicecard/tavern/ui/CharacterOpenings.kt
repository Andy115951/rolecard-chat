package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.nicecard.tavern.CharacterCard
import app.nicecard.tavern.UserRole
import app.nicecard.tavern.renderOpening

@Composable
fun CharacterOpenings(
    card: CharacterCard,
    selected: Int?,
    enabled: Boolean,
    openingLabel: @Composable (Int) -> String,
    withoutOpeningLabel: String,
    select: (Int?) -> Unit,
    userRole: UserRole = UserRole(),
    scenarioOverride: String = "",
) {
    val openings = remember(card, userRole, scenarioOverride) {
        card.greetings.map { card.renderOpening(it, userRole.name, userRole.description, scenarioOverride) }
    }
    if (openings.isNotEmpty()) {
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .selectable(selected == null, enabled = enabled, role = Role.RadioButton, onClick = { select(null) }),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                RadioButton(selected == null, onClick = null, enabled = enabled)
                Text(withoutOpeningLabel, style = MaterialTheme.typography.labelLarge)
            }
            openings.forEachIndexed { index, opening ->
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .selectable(selected == index, enabled = enabled, role = Role.RadioButton, onClick = { select(index) })
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    RadioButton(selected == index, onClick = null, enabled = enabled)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(openingLabel(index + 1), style = MaterialTheme.typography.labelLarge)
                        Text(
                            opening,
                            maxLines = if (selected == index) Int.MAX_VALUE else 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
