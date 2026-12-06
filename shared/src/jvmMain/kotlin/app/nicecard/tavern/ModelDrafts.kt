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
    return collectMemoryDraft(connection, request)
}

suspend fun ModelClient.condenseMemory(connection: ModelConnection, notes: String): String {
    require(notes.isNotBlank() && notes.length <= MAX_MEMORY_SOURCE_LENGTH)
    return collectMemoryDraft(connection, memoryDraftRequest(notes.trim()))
}

private suspend fun ModelClient.collectMemoryDraft(connection: ModelConnection, request: List<ChatTurn>): String =
    collectDraft(connection, request, MAX_CONVERSATION_MEMORY_LENGTH, "memory_size", "memory_timeout")
        .ifBlank { throw ModelError("stream") }

suspend fun ModelClient.draftPlayerReply(
    connection: ModelConnection,
    prompt: ChatPrompt,
    history: List<ChatTurn>,
    draft: String,
): String {
    require(history.isNotEmpty() && draft.length <= MAX_CHAT_DRAFT_LENGTH)
    val request = withContext(Dispatchers.Default) { prompt.playerDraftRequest(history, draft.trim()) }
    return collectDraft(connection, request, MAX_CHAT_DRAFT_LENGTH, "reply_draft_size", "reply_draft_timeout")
}

private suspend fun ModelClient.collectDraft(
    connection: ModelConnection,
    request: List<ChatTurn>,
    maxLength: Int,
    sizeError: String,
    timeoutError: String,
): String = withTimeoutOrNull(60_000) {
    val result = StringBuilder()
    reply(connection, request).collect { result.append(it) }
    result.toString().trim().also {
        if (it.length > maxLength) throw ModelError(sizeError)
    }
} ?: throw ModelError(timeoutError)
