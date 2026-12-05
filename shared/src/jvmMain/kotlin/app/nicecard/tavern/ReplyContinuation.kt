package app.nicecard.tavern

import kotlinx.coroutines.CancellationException

class ReplyStopped : CancellationException()

fun continueReplyPrompt(previous: ChatTurn): ChatTurn {
    val instruction = if (previous.historicalSpeakerPrefix().isEmpty()) {
        "Continue your last reply from where it ended."
    } else {
        "Continue the last reply from where it ended in the marked speaker's voice. Omit the speaker label."
    }
    return ChatTurn(
        "user",
        "$instruction Output only the new text. Include any leading space, punctuation, or newline needed to join it.",
    )
}

fun canExtendReply(text: String): Boolean = text.length < ChatBackups.MAX_TURN_CHARS

fun extendReply(text: String, continuation: String): String {
    if (text.length + continuation.length > ChatBackups.MAX_TURN_CHARS) throw ModelError("reply_size")
    return text + continuation
}
