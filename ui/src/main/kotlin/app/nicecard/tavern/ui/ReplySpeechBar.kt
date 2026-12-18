package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.nicecard.tavern.ReplySpeech
import app.nicecard.tavern.ReplySpeechSource
import app.nicecard.tavern.ReplySpeechState
import app.nicecard.tavern.SavedMessageTranslation

internal fun replySpeechSource(text: String, own: Boolean, translation: SavedMessageTranslation?): ReplySpeechSource? =
    when {
        translation != null -> ReplySpeechSource(translation.text, translation.locale)
        !own && text.isNotBlank() -> ReplySpeechSource(text)
        else -> null
    }

internal data class MessageSpeechLabels(val read: String, val readTranslation: String, val resume: String, val stop: String)

internal fun <Key : Any> ReplySpeech<Key>.messageAction(
    key: Key,
    source: ReplySpeechSource?,
    state: ReplySpeechState<Key>,
    labels: MessageSpeechLabels,
): MessageSpeechAction? {
    if (source == null) return null
    val isReading = state.message == key && state.translationLocale == source.translationLocale
    val label = when {
        isReading && state.paused -> labels.resume
        isReading -> labels.stop
        source.translationLocale != null -> labels.readTranslation
        else -> labels.read
    }
    return MessageSpeechAction(label) { toggle(key, source) }
}

@Composable
internal fun ReplySpeechBar(
    state: ReplySpeechState<*>,
    reading: String,
    paused: String,
    pauseLabel: String,
    resumeLabel: String,
    stopLabel: String,
    dismissLabel: String,
    error: String?,
    pauseOrResume: () -> Unit,
    stop: () -> Unit,
) {
    val active = state.message != null
    val text = when {
        state.paused -> paused
        active -> reading
        else -> error ?: return
    }
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyMedium,
            color = if (active) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
        )
        if (active) TextButton(onClick = pauseOrResume, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(if (state.paused) resumeLabel else pauseLabel)
        }
        TextButton(onClick = stop, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(if (active) stopLabel else dismissLabel)
        }
    }
}
