package app.nicecard.tavern

import java.security.MessageDigest
import java.util.Base64

/** Identifies the selected reply without storing another copy of its text. */
fun ChatTurn.unfinishedReplyKey(messageKey: Long): String? {
    if (role != "assistant" || content.isBlank()) return null
    val digest = MessageDigest.getInstance("SHA-256")
    for (part in listOf(content, speakerName.orEmpty(), replyCharacterId.orEmpty())) {
        digest.update("${part.length}:".encodeToByteArray())
        digest.update(part.encodeToByteArray())
    }
    return "$messageKey:${Base64.getEncoder().encodeToString(digest.digest())}"
}
