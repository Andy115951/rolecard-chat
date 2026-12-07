package app.nicecard.tavern

const val MAX_CHAT_DRAFT_LENGTH = 24_000

fun chatDraftWithQuote(draft: String, speaker: String, content: String): String = buildString {
    append(draft)
    append("\n\n> [").append(cleanConversationTitle(speaker)).append("]\n>")
    content.trimEnd().lineSequence().forEach { line ->
        append("\n>")
        if (line.isNotEmpty()) append(' ').append(line)
    }
}

// A committed user turn advances this position, consuming the draft even if the
// app exits before the draft entry can be removed.
data class ChatDraft(
    val afterUserTurn: Int,
    val text: String,
    val beforeDeletion: Int? = null,
    val image: ChatImage? = null,
) {
    val isEmpty: Boolean get() = text.isEmpty() && image == null
    val hasContent: Boolean get() = text.isNotBlank() || image != null
    fun matches(position: Int): Boolean = position == afterUserTurn || position == beforeDeletion

    fun encode(): String {
        // A staged deletion can be interrupted on either side of the history write.
        val position = beforeDeletion?.let { "$afterUserTurn,$it" } ?: afterUserTurn.toString()
        return if (image == null) "$position\n$text" else "image:$position\n${image.base64}\n$text"
    }

    companion object {
        fun decode(value: String): ChatDraft? {
            val split = value.indexOf('\n')
            if (split < 0) return null
            val header = value.substring(0, split)
            val hasImage = header.startsWith("image:")
            val anchors = header.removePrefix("image:").split(',', limit = 2)
            val position = anchors[0].toIntOrNull() ?: return null
            val beforeDeletion = if (anchors.size == 2) anchors[1].toIntOrNull() ?: return null else null
            val imageEnd = if (hasImage) value.indexOf('\n', split + 1) else split
            if (imageEnd < 0) return null
            val image = if (hasImage) {
                runCatching { ChatImage.fromBase64(value.substring(split + 1, imageEnd)) }.getOrNull() ?: return null
            } else null
            val text = value.substring(imageEnd + 1)
            if (position < -1 || (beforeDeletion != null && beforeDeletion < -1) || text.length > MAX_CHAT_DRAFT_LENGTH) {
                return null
            }
            return ChatDraft(position, text, beforeDeletion, image)
        }
    }
}
