package app.nicecard.tavern

import org.json.JSONException
import org.json.JSONObject

data class TokenUsage(val input: Long? = null, val output: Long? = null, val total: Long? = null) {
    internal fun plus(other: TokenUsage) = TokenUsage(
        sum(input, other.input), sum(output, other.output), sum(total, other.total),
    )

    internal fun withTotal() =
        if (total == null && input != null && output != null) copy(total = sum(input, output)) else this

    internal fun ifReported() = takeUnless { input == null && output == null && total == null }

    internal fun toJson() = JSONObject().put("input", input).put("output", output).put("total", total)
}

data class ReplyUsageRecord(val model: String, val tokens: TokenUsage?)

data class ChatTokenUsage(
    val completedRequests: Long = 0,
    val reportedRequests: Long = 0,
    val totals: TokenUsage = TokenUsage(),
    val latest: ReplyUsageRecord? = null,
) {
    fun record(reply: ReplyUsageRecord): ChatTokenUsage {
        val tokens = reply.tokens
        return ChatTokenUsage(
            completedRequests = completedRequests.increment(),
            reportedRequests = if (tokens == null) reportedRequests else reportedRequests.increment(),
            totals = if (tokens == null) totals else totals.plus(tokens),
            latest = reply,
        )
    }

    fun encode(): String = JSONObject()
        .put("completed", completedRequests)
        .put("reported", reportedRequests)
        .put("totals", totals.toJson())
        .put("latest", latest?.let { JSONObject().put("model", it.model).put("tokens", it.tokens?.toJson()) })
        .toString()

    companion object {
        fun decode(value: String?): ChatTokenUsage {
            if (value == null) return ChatTokenUsage()
            return try {
                val json = JSONObject(value)
                val completed = json.tokenCount("completed") ?: 0
                val reported = json.tokenCount("reported") ?: 0
                val latest = json.optJSONObject("latest")?.let { reply ->
                    (reply.opt("model") as? String)?.let { model ->
                        ReplyUsageRecord(model, reply.optJSONObject("tokens")?.storedTokens()?.ifReported())
                    }
                }
                ChatTokenUsage(completed, reported.coerceAtMost(completed), json.optJSONObject("totals").storedTokens(), latest)
            } catch (_: JSONException) {
                ChatTokenUsage()
            }
        }
    }
}

internal fun JSONObject.tokenCount(key: String): Long? = when (val count = opt(key)) {
    is Int -> count.toLong()
    is Long -> count
    else -> null
}?.takeIf { it >= 0 }

internal fun JSONObject.tokenCounts(keys: List<String>): Map<String, Long> =
    keys.mapNotNull { key -> tokenCount(key)?.let { key to it } }.toMap()

internal fun sumTokens(base: Long?, vararg supplements: Long?): Long? =
    base?.let { supplements.fold(it) { total, extra -> saturatingAdd(total, extra ?: 0) } }

private fun JSONObject?.storedTokens() = TokenUsage(this?.tokenCount("input"), this?.tokenCount("output"), this?.tokenCount("total"))

private fun Long.increment(): Long = saturatingAdd(this, 1)

private fun sum(first: Long?, second: Long?): Long? = when {
    first == null -> second
    second == null -> first
    else -> saturatingAdd(first, second)
}

private fun saturatingAdd(first: Long, second: Long): Long = first + minOf(second, Long.MAX_VALUE - first)
