package app.nicecard.tavern

import okhttp3.Response
import okio.BufferedSource
import org.json.JSONObject

internal const val MAX_MODEL_EVENT_SIZE = 256 * 1024
internal const val MAX_MODEL_REPLY_CHARS = 128_000
private const val MAX_MODEL_DOCUMENT_SIZE = 2L * 1024 * 1024
private const val MAX_MODEL_ERROR_SIZE = 256L * 1024

internal fun limitReplyText(keepChars: Int?, emit: (ReplyUpdate) -> Unit): (ReplyUpdate) -> Unit {
    var remaining = keepChars ?: MAX_MODEL_REPLY_CHARS
    return publish@{ update ->
        if (update !is ReplyUpdate.Text) {
            emit(update)
            return@publish
        }
        val delta = update.delta
        val overflow = delta.length > remaining
        if (overflow && keepChars == null) throw ModelError("stream")

        // The next UTF-16 unit might be in the next event. Never retain half a pair at the cutoff.
        val length = minOf(delta.length, remaining)
        val clippedAtPair = keepChars != null && length == remaining &&
            delta.getOrNull(length - 1)?.isHighSurrogate() == true
        val end = if (clippedAtPair) length - 1 else length
        if (end > 0) emit(if (end == delta.length) update else ReplyUpdate.Text(delta.substring(0, end)))
        if (overflow) throw ModelError("reply_text_limit", canSavePartialReply = true)
        remaining -= delta.length
    }
}

internal fun Response.readModelError(): JSONObject? = runCatching {
    val preview = peekBody(MAX_MODEL_ERROR_SIZE + 1)
    if (preview.contentLength() > MAX_MODEL_ERROR_SIZE) return@runCatching null
    JSONObject(preview.string()).optJSONObject("error")
}.getOrNull()

internal fun JSONObject.rejectsStreaming(): Boolean {
    if (opt("param") == "stream" || opt("code") in setOf("stream_not_supported", "streaming_not_supported")) return true
    val message = (opt("message") as? String)?.lowercase() ?: return false
    return listOf("streaming is not supported", "streaming not supported", "does not support streaming").any(message::contains)
}

internal fun JSONObject.isModelUnavailable(): Boolean = opt("code") == "model_not_found"

internal fun JSONObject.quotaOrRateLimit(): String? {
    if (optJSONObject("metadata")?.opt("reason") == "in_flight_budget_exhausted") return "rate"
    val code = opt("code")?.toString()
    return when (code) {
        "insufficient_quota", "credit_balance_exhausted", "organization_spend_limit_exceeded",
        "project_spend_limit_exceeded", "api_key_spend_limit_exceeded", "organization_usage_limit_exceeded" -> "quota"
        "rate_limit_exceeded", "slow_down" -> "rate"
        else -> when (opt("type")) {
            "insufficient_quota", "billing_error" -> "quota"
            "rate_limit_error" -> "rate"
            else -> when (code) {
                "402" -> "quota"
                "429" -> "rate"
                else -> null
            }
        }
    }
}

internal fun JSONObject.exceedsContextWindow(protocol: ModelProtocol): Boolean {
    val message = (opt("message") as? String).orEmpty()
    return when (protocol) {
        ModelProtocol.OpenAI -> opt("code") == "context_length_exceeded"
        ModelProtocol.Claude -> opt("type") == "invalid_request_error" &&
            message.startsWith("prompt is too long", ignoreCase = true)
        ModelProtocol.Gemini -> (opt("status") == "INVALID_ARGUMENT" || optInt("code") == 400) &&
            message.contains("input token count", ignoreCase = true) &&
            (message.contains("exceeds the maximum number of tokens", ignoreCase = true) ||
                message.contains("model only supports up to", ignoreCase = true))
    }
}

internal fun BufferedSource.readModelDocument(): JSONObject {
    if (request(MAX_MODEL_DOCUMENT_SIZE + 1)) throw ModelError("stream")
    return JSONObject(readUtf8())
}

internal fun readModelEvents(source: BufferedSource, handle: (String) -> Boolean) {
    val event = StringBuilder()
    while (!source.exhausted()) {
        val line = source.readUtf8LineStrict(MAX_MODEL_EVENT_SIZE.toLong())
        if (line.startsWith("data:")) {
            if (event.isNotEmpty()) event.append('\n')
            event.append(line.removePrefix("data:").removePrefix(" "))
            if (event.length > MAX_MODEL_EVENT_SIZE) throw ModelError("stream")
        }
        if (line.isEmpty() && event.isNotEmpty()) {
            if (handle(event.toString())) return
            event.clear()
        }
    }
    if (event.isNotEmpty()) handle(event.toString())
}
