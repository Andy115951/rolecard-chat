package app.nicecard.tavern.ui

import androidx.compose.runtime.saveable.Saver
import java.util.UUID

// A library can contain 10,000 chats. Parceling every UUID as a string twice
// (the picker and its confirmation) can exceed Android's saved-state budget.
internal val chatIdListSaver = Saver<List<String>, Any>(
    save = { ids -> packChatIds(ids) },
    restore = { state -> unpackChatIds(state) },
)

internal fun packChatIds(ids: List<String>): Any {
    val words = LongArray(ids.size * 2)
    for ((index, id) in ids.withIndex()) {
        // Other pickers also use opaque IDs. Never normalize or drop those IDs.
        if (id.length != 36) return ArrayList(ids)
        val uuid = runCatching { UUID.fromString(id) }.getOrNull()
        if (uuid == null || uuid.toString() != id) return ArrayList(ids)
        words[index * 2] = uuid.mostSignificantBits
        words[index * 2 + 1] = uuid.leastSignificantBits
    }
    return words
}

internal fun unpackChatIds(state: Any): List<String> {
    if (state is List<*>) return state.map { it as String }
    require(state is LongArray && state.size % 2 == 0)
    return List(state.size / 2) { index -> UUID(state[index * 2], state[index * 2 + 1]).toString() }
}
