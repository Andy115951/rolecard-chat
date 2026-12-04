package app.nicecard.tavern

const val MAX_CHAT_DRAFT_LENGTH = 24_000

// A committed user turn advances this position, consuming the draft even if the
// app exits before the draft entry can be removed.
data class ChatDraft(val afterUserTurn: Int, val text: String) {
    fun encode(): String = "$afterUserTurn\n$text"

    companion object {
        fun decode(value: String): ChatDraft? {
            val split = value.indexOf('\n')
            if (split < 0) return null
            val position = value.substring(0, split).toIntOrNull() ?: return null
            val text = value.substring(split + 1)
            if (position < -1 || text.length > MAX_CHAT_DRAFT_LENGTH) return null
            return ChatDraft(position, text)
        }
    }
}
