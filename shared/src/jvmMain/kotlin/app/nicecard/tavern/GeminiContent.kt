package app.nicecard.tavern

import okhttp3.Response
import okhttp3.ResponseBody
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

internal fun bareGeminiModel(model: String): String = model.removePrefix("models/")

internal fun validGeminiModel(model: String): Boolean = geminiModelPattern.matches(bareGeminiModel(model))

private val geminiModelPattern = Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,${MAX_MODEL_ID_LENGTH - 1}}")

internal fun geminiRequestTurns(turns: List<ChatTurn>): List<ChatTurn> {
    val system = turns.filter { it.role == "system" && it.content.isNotBlank() }
        .joinToString("\n\n", transform = ChatTurn::content)
    return buildList {
        if (system.isNotEmpty()) add(ChatTurn("system", system))
        var role = ""
        val text = StringBuilder()
        fun flush() {
            if (text.isNotEmpty()) add(ChatTurn(role, text.toString()))
            text.clear()
        }
        for (turn in turns) {
            if (turn.role == "system" || turn.content.isBlank() && turn.images.isEmpty()) continue
            if (role.isEmpty() && turn.role == "assistant") add(ChatTurn("user", "Begin the conversation."))
            if (turn.role != role) {
                flush()
                role = turn.role
            }
            if (turn.images.isNotEmpty()) {
                flush()
                add(turn)
            } else {
                if (text.isNotEmpty()) text.append("\n\n")
                text.append(turn.content)
            }
        }
        flush()
        // Recent Gemini models need a user turn after the last reply.
        if (lastOrNull()?.role != "user") add(ChatTurn("user", "Respond to the conversation."))
    }
}

internal fun geminiRequest(turns: List<ChatTurn>, maxOutputTokens: Int?): JSONObject {
    val context = geminiRequestTurns(turns)
    val system = context.firstOrNull()?.takeIf { it.role == "system" }
    val messages = if (system == null) context else context.drop(1)
    return JSONObject()
        .put("contents", geminiContents(messages))
        .apply {
            if (system != null) put("systemInstruction", JSONObject().put("parts", textParts(system.content)))
            if (maxOutputTokens != null) put("generationConfig", JSONObject().put("maxOutputTokens", maxOutputTokens))
        }
}

private fun geminiContents(turns: List<ChatTurn>): JSONArray = JSONArray().apply {
    var currentRole = ""
    var parts = JSONArray()
    for (turn in turns) {
        val role = if (turn.role == "assistant") "model" else "user"
        if (role != currentRole) {
            currentRole = role
            parts = JSONArray()
            put(JSONObject().put("role", role).put("parts", parts))
        }
        for (image in turn.images) {
            parts.put(JSONObject().put("inlineData", JSONObject().put("mimeType", ChatImage.MIME_TYPE).put("data", image.base64)))
        }
        if (turn.content.isNotBlank()) parts.put(JSONObject().put("text", turn.content))
    }
}

private fun textParts(text: String): JSONArray = JSONArray().put(JSONObject().put("text", text))

internal fun geminiCatalogId(record: JSONObject): String? {
    val resource = record.opt("name") as? String ?: return null
    if (!resource.startsWith("models/") || !validGeminiModel(resource)) return null
    val methods = record.optJSONArray("supportedGenerationMethods") ?: return null
    val canGenerate = (0 until methods.length()).any { methods.opt(it) in listOf("generateContent", "streamGenerateContent") }
    return bareGeminiModel(resource).takeIf { canGenerate }
}

internal fun geminiHttpError(response: Response, generationChanged: Boolean): ModelError {
    val details = runCatching {
        val source = response.body?.source() ?: return@runCatching null
        if (source.request(MAX_MODEL_EVENT_SIZE + 1L)) return@runCatching null
        JSONObject(source.readUtf8()).optJSONObject("error")
    }.getOrNull()
    return geminiError(details, response.code, generationChanged)
}

private fun geminiError(error: JSONObject?, code: Int, generationChanged: Boolean): ModelError {
    val details = error?.optJSONArray("details")
    val authProblem = (0 until (details?.length() ?: 0)).any { index ->
        (details?.optJSONObject(index)?.opt("reason") as? String)?.startsWith("API_KEY_") == true
    }
    val status = error?.opt("status")
    val reason = when {
        authProblem || code == 401 || code == 403 || status in setOf("UNAUTHENTICATED", "PERMISSION_DENIED") -> "auth"
        code == 402 -> "quota"
        code == 404 || code == 405 || status == "NOT_FOUND" -> "endpoint"
        code == 413 -> "request_size"
        code == 429 || status == "RESOURCE_EXHAUSTED" -> "rate"
        generationChanged && (code == 400 || code == 422) -> "generation_settings"
        else -> "server"
    }
    return ModelError(reason, canSavePartialReply = code in 500..599 || reason == "rate")
}

internal fun readGeminiReply(body: ResponseBody, rejectTruncation: Boolean, collectUsage: Boolean, emit: (ReplyUpdate) -> Unit) {
    val source = body.source()
    var textLength = 0
    var hasText = false
    var thinking = false
    var finish: String? = null
    var usage: TokenUsage? = null

    fun handle(chunk: JSONObject): Boolean {
        val reported = if (collectUsage) readGeminiUsage(chunk) else null
        if (reported != null) usage = reported
        // Once the reply is complete, any remaining events are only needed for usage.
        if (finish != null) return reported != null
        chunk.optJSONObject("error")?.let { throw geminiError(it, it.optInt("code"), generationChanged = false) }
        val feedback = chunk.optJSONObject("promptFeedback")?.opt("blockReason") as? String
        if (!feedback.isNullOrBlank() && feedback != "BLOCK_REASON_UNSPECIFIED") throw ModelError("gemini_blocked")
        val candidate = chunk.optJSONArray("candidates")?.optJSONObject(0) ?: return false
        val reason = candidate.opt("finishReason") as? String
        when (reason) {
            "SAFETY", "RECITATION", "BLOCKLIST", "PROHIBITED_CONTENT", "SPII", "IMAGE_SAFETY", "ESCALATION" ->
                throw ModelError("gemini_blocked")
            "MALFORMED_FUNCTION_CALL", "UNEXPECTED_TOOL_CALL", "TOO_MANY_TOOL_CALLS", "MISSING_THOUGHT_SIGNATURE",
            "MALFORMED_RESPONSE", "OTHER" -> throw ModelError("stream", canSavePartialReply = hasText)
        }
        val parts = candidate.optJSONObject("content")?.optJSONArray("parts")
        repeat(parts?.length() ?: 0) { index ->
            val part = parts?.optJSONObject(index) ?: return@repeat
            if (part.optBoolean("thought")) {
                if (!hasText && !thinking) {
                    thinking = true
                    emit(ReplyUpdate.Thinking)
                }
                return@repeat
            }
            val delta = part.opt("text") as? String ?: return@repeat
            if (delta.isEmpty()) return@repeat
            textLength += delta.length
            if (textLength > MAX_MODEL_REPLY_CHARS) throw ModelError("stream")
            hasText = hasText || delta.isNotBlank()
            emit(ReplyUpdate.Text(delta))
        }
        finish = reason?.takeUnless { it == "FINISH_REASON_UNSPECIFIED" }
        return finish != null && (!collectUsage || reported != null)
    }

    try {
        if (body.contentType()?.subtype == "json") {
            if (source.request(MAX_MODEL_EVENT_SIZE + 1L)) throw ModelError("stream")
            handle(JSONObject(source.readUtf8()))
        } else {
            readModelEvents(source) { payload ->
                payload == "[DONE]" || (payload.isNotBlank() && handle(JSONObject(payload)))
            }
        }
    } catch (_: JSONException) {
        if (finish == null) throw ModelError("stream", canSavePartialReply = hasText)
    } catch (failure: IOException) {
        if (finish == null) {
            if (failure is ModelError || source.buffer.size > MAX_MODEL_EVENT_SIZE) throw failure
            throw ModelError("stream", canSavePartialReply = hasText)
        }
    }
    if (finish == null) throw ModelError("stream", canSavePartialReply = hasText)
    val hitOutputLimit = finish == "MAX_TOKENS" || finish == "CONTINUATION"
    if (rejectTruncation && hitOutputLimit) throw ModelError("output_limit")
    if (!hasText) throw ModelError(if (hitOutputLimit) "output_limit" else "empty")
    if (hitOutputLimit) emit(ReplyUpdate.OutputLimitReached)
    usage?.let { emit(ReplyUpdate.Usage(it)) }
}

private fun readGeminiUsage(chunk: JSONObject): TokenUsage? = chunk.optJSONObject("usageMetadata")?.let { usage ->
    TokenUsage(
        input = sumTokens(usage.tokenCount("promptTokenCount"), usage.tokenCount("toolUsePromptTokenCount")),
        output = sumTokens(usage.tokenCount("candidatesTokenCount"), usage.tokenCount("thoughtsTokenCount")),
        total = usage.tokenCount("totalTokenCount"),
    ).withTotal().ifReported()
}
