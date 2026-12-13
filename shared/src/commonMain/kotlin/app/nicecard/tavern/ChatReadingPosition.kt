package app.nicecard.tavern

data class ChatReadingPosition(
    val messageKey: Long,
    val scrollOffset: Int,
    val messageCount: Int,
) {
    fun encode(): String = "$messageKey:$scrollOffset:$messageCount"

    companion object {
        fun decode(encoded: String): ChatReadingPosition? {
            val parts = encoded.split(':', limit = 3)
            if (parts.size != 3) return null
            val key = parts[0].toLongOrNull()?.takeIf { it >= 0 } ?: return null
            val offset = parts[1].toIntOrNull()?.takeIf { it >= 0 } ?: return null
            val count = parts[2].toIntOrNull()?.takeIf { it > 0 } ?: return null
            return ChatReadingPosition(key, offset, count)
        }
    }
}

fun readingMessageAfterDeletion(index: Int, messageCount: Int, isDeleted: (Int) -> Boolean): Int? {
    if (index !in 0 until messageCount) return null
    return (index downTo 0).firstOrNull { !isDeleted(it) }
        ?: (index + 1 until messageCount).firstOrNull { !isDeleted(it) }
}

class ChatOpeningMessage<Key>(
    val key: Key,
    val temporary: Boolean = false,
    val searchTerm: String? = null,
    val bookmarkedOnly: Boolean = false,
)

data class MessageBranchNotice<Id : Any, MessageKey : Any>(
    val branchId: Id,
    val sourceId: Id,
    val sourceMessageKey: MessageKey,
)
