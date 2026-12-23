package app.nicecard.tavern

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.nicecard.tavern.ui.ChatSettingsSheet
import app.nicecard.tavern.ui.ChatSettingsSummary
import app.nicecard.tavern.ui.TavernIcon
import app.nicecard.tavern.ui.TavernSymbol

internal val mobileChatSheet: ChatSettingsSheet = { title, back, dismiss, content ->
    ChatSettingsBottomSheet(title, back, dismiss, content = content)
}

internal fun enabledBooks(primary: WorldInfo?, attached: List<WorldInfo>): Int {
    val standalone = if (primary?.lore?.entries.isNullOrEmpty()) 0 else 1
    return standalone + attached.forPromptAlongside(primary).count { it.lore.entries.isNotEmpty() }
}

@Composable
internal fun chatSettingsSummary(chat: ActiveChat, speaker: String?): ChatSettingsSummary {
    val conversation = chat.conversation
    val books = remember(chat.worldInfo, chat.additionalWorldBooks) {
        enabledBooks(chat.worldInfo, chat.additionalWorldBooks)
    }
    val hasEmbedded = !chat.card?.lore.isNullOrEmpty()
    val generation = remember(conversation) { conversation.generationSettings() }
    return ChatSettingsSummary(
        worldBooks = when {
            books == 0 && hasEmbedded -> stringResource(R.string.reader_world_card)
            books == 0 -> stringResource(R.string.reader_world_none)
            books == 1 && !hasEmbedded -> stringResource(R.string.reader_world_one)
            else -> stringResource(R.string.reader_world_many, books + if (hasEmbedded) 1 else 0)
        },
        memory = stringResource(if (conversation.memory.isBlank()) R.string.reader_memory_empty else R.string.reader_memory_set),
        role = conversation.userName.ifBlank { stringResource(R.string.reader_myself) },
        generation = stringResource(
            if (generation.usesModelDefaults && generation.historyLength == HistoryLength.Standard) R.string.reader_defaults
            else R.string.reader_custom,
        ),
        favorites = stringResource(R.string.reader_favorites),
        speaker = speaker,
    )
}

@Composable
internal fun MobileEmptyChat(enabled: Boolean, selectCharacter: (() -> Unit)?) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(shape = MaterialTheme.shapes.large, color = colors.secondaryContainer, contentColor = colors.primary) {
            androidx.compose.foundation.layout.Box(Modifier.padding(18.dp)) { TavernIcon(TavernSymbol.Message, 26.dp) }
        }
        Text(stringResource(R.string.reader_first_title), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(
            stringResource(if (selectCharacter != null) R.string.reader_first_hint else R.string.first_message_hint),
            color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
        )
        if (selectCharacter != null) TextButton(
            onClick = selectCharacter, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp),
        ) {
            TavernIcon(TavernSymbol.Person, 18.dp)
            Text(stringResource(R.string.reader_first_role), Modifier.padding(start = 6.dp))
        }
    }
}
