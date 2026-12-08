package app.nicecard.tavern

import okio.BufferedSource
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

const val CLAUDE_DEFAULT_MAX_OUTPUT_TOKENS = 4096
internal const val CLAUDE_API_VERSION = "2026-10-21"

private val claudeModelsWithSystemTurns = setOf(
    "claude-haiku-5-5", "claude-sonnet-5-5", "claude-opus-5-5", "claude-opus-5", "claude-opus-4-8",
    "claude-fable-5", "claude-fable-5-1", "claude-fable-5-2", "claude-mythos-5", "claude-mythos-5-1", "claude-mythos-5-2",
)

internal fun claudeRequestTurns(turns: List<ChatTurn>, model: String): List<ChatTurn> {
    val context = modelRequestTurns(turns.filter { it.content.isNotBlank() || it.images.isNotEmpty() })
    val system = mutableListOf<String>()
    val messages = mutableListOf<ChatTurn>()
    val supportsSystemTurns = model in claudeModelsWithSystemTurns
    var index = 0
    while (index < context.size) {
        val turn = context[index++]
        if (turn.role != "system") {
            if (messages.isEmpty() && turn.role == "assistant") messages += ChatTurn("user", "Begin the conversation.")
            messages += turn
            continue
        }
        val section = buildList {
            add(turn.content)
            while (context.getOrNull(index)?.role == "system") add(context[index++].content)
        }
        val beforeAssistantOrEnd = context.getOrNull(index)?.role.let { it == null || it == "assistant" }
        if (supportsSystemTurns && messages.lastOrNull()?.role == "user" && beforeAssistantOrEnd) {
            messages += ChatTurn("system", section.joinToString("\n\n"))
        } else system += section
    }
    if (messages.lastOrNull()?.role.let { it == null || it == "assistant" }) {
        messages += ChatTurn("user", "Respond to the conversation.")
    }
    return if (system.isEmpty()) messages else listOf(ChatTurn("system", system.joinToString("\n\n"))) + messages
}

internal fun claudeRequest(config: ModelConnection, turns: List<ChatTurn>, maxOutputTokens: Int?): JSONObject {
    val context = claudeRequestTurns(turns, config.model)
    val system = context.firstOrNull()?.takeIf { it.role == "system" }
    val messages = if (system == null) context else context.drop(1)
    return JSONObject()
        .put("model", config.model)
        .put("stream", config.streamReplies)
        .put("max_tokens", maxOutputTokens ?: CLAUDE_DEFAULT_MAX_OUTPUT_TOKENS)
        .put("messages", JSONArray(messages.map { JSONObject().put("role", it.role).put("content", claudeContent(it)) }))
        .apply { if (system != null) put("system", system.content) }
}

private fun claudeContent(turn: ChatTurn): Any {
    if (turn.images.isEmpty()) return turn.content
    return JSONArray().apply {
        for (image in turn.images) {
            val source = JSONObject().put("type", "base64")
                .put("media_type", ChatImage.MIME_TYPE).put("data", image.base64)
            put(JSONObject().put("type", "image").put("source", source))
        }
        if (turn.content.isNotBlank()) put(JSONObject().put("type", "text").put("text", turn.content))
    }
}

private val claudeUsageKeys = listOf("input_tokens", "cache_creation_input_tokens", "cache_read_input_tokens", "output_tokens")

internal fun readClaudeReply(
    source: BufferedSource,
    json: Boolean,
    rejectTruncation: Boolean,
    collectUsage: Boolean,
    emit: (ReplyUpdate) -> Unit,
) {
    var textSize = 0
    var hasOutput = false
    var reportedThinking = false
    val usage = mutableMapOf<String, Long>()

    fun captureUsage(data: JSONObject?) {
        if (collectUsage) data?.optJSONObject("usage")?.let { usage.putAll(it.tokenCounts(claudeUsageKeys)) }
    }

    fun showText(value: Any?) {
        val text = value as? String ?: return
        if (text.isEmpty()) return
        textSize += text.length
        if (textSize > MAX_MODEL_REPLY_CHARS) throw ModelError("stream")
        hasOutput = hasOutput || text.isNotBlank()
        emit(ReplyUpdate.Text(text))
    }

    fun showThinking() {
        if (hasOutput || reportedThinking) return
        reportedThinking = true
        emit(ReplyUpdate.Thinking)
    }

    var stopReason: String? = null
    if (json) {
        val data = source.readModelDocument()
        if (data.opt("type") == "error") throw claudeStreamError(data, false)
        val blocks = data.getJSONArray("content")
        repeat(blocks.length()) { index ->
            val block = blocks.getJSONObject(index)
            if (block.opt("type") == "text") showText(block.opt("text"))
        }
        stopReason = data.opt("stop_reason") as? String
        captureUsage(data)
    } else {
        var stopped = false
        try {
            readModelEvents(source) { payload ->
                if (payload.isBlank()) return@readModelEvents false
                val data = JSONObject(payload)
                when (data.opt("type")) {
                    "message_start" -> captureUsage(data.optJSONObject("message"))
                    "content_block_start" -> data.optJSONObject("content_block")?.let { block ->
                        when (block.opt("type")) {
                            "text" -> showText(block.opt("text"))
                            "thinking", "redacted_thinking" -> showThinking()
                        }
                    }
                    "content_block_delta" -> data.optJSONObject("delta")?.let { delta ->
                        when (delta.opt("type")) {
                            "text_delta" -> showText(delta.opt("text"))
                            "thinking_delta" -> showThinking()
                        }
                    }
                    "message_delta" -> {
                        (data.optJSONObject("delta")?.opt("stop_reason") as? String)?.let { stopReason = it }
                        captureUsage(data)
                    }
                    "message_stop" -> stopped = true
                    "error" -> throw claudeStreamError(data, hasOutput)
                }
                stopped
            }
        } catch (_: JSONException) {
            throw ModelError("stream", canSavePartialReply = hasOutput)
        } catch (failure: IOException) {
            if (failure is ModelError || source.buffer.size > MAX_MODEL_EVENT_SIZE) throw failure
            throw ModelError("stream", canSavePartialReply = hasOutput)
        }
        if (!stopped) throw ModelError("stream", canSavePartialReply = hasOutput)
    }
    when (stopReason) {
        "model_context_window_exceeded" -> throw ModelError("context_length", canSavePartialReply = hasOutput)
        "pause_turn", "tool_use" -> throw ModelError("stream")
    }
    val hitOutputLimit = stopReason == "max_tokens"
    if (rejectTruncation && hitOutputLimit) throw ModelError("output_limit")
    if (!hasOutput) throw ModelError(if (hitOutputLimit) "output_limit" else "empty")
    if (hitOutputLimit) emit(ReplyUpdate.OutputLimitReached)
    TokenUsage(
        input = sumTokens(usage["input_tokens"], usage["cache_creation_input_tokens"], usage["cache_read_input_tokens"]),
        output = usage["output_tokens"],
    ).withTotal().ifReported()?.let { emit(ReplyUpdate.Usage(it)) }
}

private fun claudeStreamError(data: JSONObject, hasOutput: Boolean): ModelError {
    val error = data.optJSONObject("error")
    if (error?.exceedsContextWindow(ModelProtocol.Claude) == true) {
        return ModelError("context_length", canSavePartialReply = hasOutput)
    }
    return when (error?.opt("type")) {
        "authentication_error", "permission_error" -> ModelError("auth")
        "billing_error" -> ModelError("quota")
        "not_found_error" -> ModelError("endpoint")
        "request_too_large" -> ModelError("request_size")
        "rate_limit_error" -> ModelError("rate", canSavePartialReply = hasOutput)
        "api_error", "overloaded_error" -> ModelError("server", canSavePartialReply = hasOutput)
        else -> ModelError("server")
    }
}
