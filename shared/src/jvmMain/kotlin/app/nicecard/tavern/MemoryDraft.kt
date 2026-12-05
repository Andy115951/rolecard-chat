package app.nicecard.tavern

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

suspend fun ModelClient.draftMemory(
    connection: ModelConnection,
    history: List<ChatTurn>,
    notes: String,
    userName: String,
    assistantName: String,
    historyLength: HistoryLength,
): String {
    require(history.isNotEmpty() && notes.length <= MAX_CONVERSATION_MEMORY_LENGTH)
    val request = withContext(Dispatchers.Default) {
        memoryDraftContext(history, notes.trim(), userName, assistantName, historyLength)
    }
    return withTimeoutOrNull(60_000) {
        val result = StringBuilder()
        reply(connection, request).collect { result.append(it) }
        result.toString().trim().also {
            if (it.length > MAX_CONVERSATION_MEMORY_LENGTH) throw ModelError("memory_size")
        }
    } ?: throw ModelError("memory_timeout")
}
