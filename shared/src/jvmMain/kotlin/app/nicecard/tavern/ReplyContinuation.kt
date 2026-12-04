package app.nicecard.tavern

import kotlinx.coroutines.CancellationException

class ReplyStopped : CancellationException()

val continueReplyPrompt = ChatTurn(
    "user",
    "Continue your last reply from where it ended. Output only the new text. Include any leading space, punctuation, or newline needed to join it.",
)

fun canExtendReply(text: String): Boolean = text.length < ChatBackups.MAX_TURN_CHARS

fun extendReply(text: String, continuation: String): String {
    if (text.length + continuation.length > ChatBackups.MAX_TURN_CHARS) throw ModelError("reply_size")
    return text + continuation
}
