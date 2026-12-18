package app.nicecard.tavern.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.structuralEqualityPolicy

internal data class ChatDisplayState<T>(val screen: State<T>, val replyText: State<String>)

/** Keep reply text updates local to the message that displays them. */
@Composable
internal fun <T> rememberChatDisplayState(
    source: State<T>,
    screenState: (T) -> T,
    replyText: (T) -> String,
): ChatDisplayState<T> = remember(source, screenState, replyText) {
    ChatDisplayState(
        screen = derivedStateOf(structuralEqualityPolicy()) { screenState(source.value) },
        replyText = derivedStateOf(structuralEqualityPolicy()) { replyText(source.value) },
    )
}
