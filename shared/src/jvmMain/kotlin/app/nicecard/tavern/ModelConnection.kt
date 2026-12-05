package app.nicecard.tavern

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.security.MessageDigest
import java.util.Base64
import java.util.concurrent.TimeUnit

data class ConnectionId(val address: HttpUrl, val model: String)

class ModelConnection(val address: HttpUrl, val model: String, val apiKey: String) {
    val id: ConnectionId get() = ConnectionId(address, model)
    val supportsDeepSeekThinking: Boolean
        get() = address.isHttps && address.host == "api.deepseek.com" && address.port == 443 &&
            (model == "deepseek-flash" || model == "deepseek-v4-pro")
    val storageKey: String by lazy {
        val digest = MessageDigest.getInstance("SHA-256").digest("$address\n$model".encodeToByteArray())
        Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }
    val chatUrl: HttpUrl
        get() {
            val segments = address.pathSegments.filter { it.isNotEmpty() }
            if (segments.takeLast(2) == listOf("chat", "completions")) return address
            val base = address.newBuilder()
            if (address.pathSegments.lastOrNull() == "") base.removePathSegment(address.pathSegments.lastIndex)
            return base.addPathSegments("chat/completions").build()
        }

    fun matchesAddress(input: String): Boolean = address == input.trim().toHttpUrlOrNull()

    companion object {
        fun parse(
            address: String,
            model: String,
            apiKey: String,
            saved: ModelConnection? = null,
        ): ModelConnection? {
            val name = model.trim()
            if (name.isEmpty() || name.length > MAX_MODEL_ID_LENGTH) return null
            val endpoint = ModelEndpoint.parse(address, apiKey, saved) ?: return null
            return ModelConnection(endpoint.address, name, endpoint.apiKey)
        }
    }
}

class ModelError(val reason: String, val canSavePartialReply: Boolean = false) : IOException()

sealed interface ReplyUpdate {
    data object Thinking : ReplyUpdate
    data class Text(val delta: String) : ReplyUpdate
}

enum class ConnectionTest {
    Checking, Passed, Invalid, AccessDenied, Quota, Endpoint, Rate, Network, Timeout, Reply,
}

class ModelClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .retryOnConnectionFailure(false)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build(),
) {
    suspend fun testConnection(config: ModelConnection): ConnectionTest = try {
        withTimeoutOrNull(25_000) {
            reply(config, listOf(ChatTurn("user", "Reply with OK."))).collect()
            ConnectionTest.Passed
        } ?: ConnectionTest.Timeout
    } catch (failure: ModelError) {
        when (failure.reason) {
            "auth" -> ConnectionTest.AccessDenied
            "quota" -> ConnectionTest.Quota
            "endpoint" -> ConnectionTest.Endpoint
            "rate" -> ConnectionTest.Rate
            "network" -> ConnectionTest.Network
            else -> ConnectionTest.Reply
        }
    }

    suspend fun listModels(endpoint: ModelEndpoint): ModelCatalog {
        val request = Request.Builder().url(endpoint.modelsUrl)
            .header("Authorization", "Bearer ${endpoint.apiKey}")
            .header("Accept", "application/json")
            .get()
            .build()
        return try {
            val ids = withTimeoutOrNull(25_000) {
                execute<List<String>>(request) { response, emit -> emit(readModels(response)) }.first()
            }
            when {
                ids == null -> ModelCatalog.Failure.Timeout
                ids.isEmpty() -> ModelCatalog.Failure.Empty
                else -> ModelCatalog.Listed(ids)
            }
        } catch (failure: ModelError) {
            when (failure.reason) {
                "auth" -> ModelCatalog.Failure.AccessDenied
                "endpoint" -> ModelCatalog.Failure.Unavailable
                "rate" -> ModelCatalog.Failure.Rate
                "network" -> ModelCatalog.Failure.Network
                else -> ModelCatalog.Failure.Response
            }
        }
    }

    fun reply(
        config: ModelConnection,
        turns: List<ChatTurn>,
        generation: GenerationSettings = GenerationSettings(),
    ): Flow<String> = replyUpdates(config, turns, generation).mapNotNull { (it as? ReplyUpdate.Text)?.delta }

    fun replyUpdates(
        config: ModelConnection,
        turns: List<ChatTurn>,
        generation: GenerationSettings = GenerationSettings(),
    ): Flow<ReplyUpdate> {
        val effective = if (config.supportsDeepSeekThinking) generation
        else generation.copy(deepSeekThinking = DeepSeekThinking.Default)
        val data = JSONObject().put("model", config.model).put("stream", true).put("messages", requestMessages(turns))
        effective.deepSeekThinking.storedId?.let { data.put("thinking", JSONObject().put("type", it)) }
        effective.temperature?.let { data.put("temperature", it) }
        effective.maxOutputTokens?.let { limit ->
            val key = if (config.address.host == "api.openai.com") "max_completion_tokens" else "max_tokens"
            data.put(key, limit)
        }
        val request = Request.Builder().url(config.chatUrl)
            .header("Authorization", "Bearer ${config.apiKey}")
            .header("Accept", "text/event-stream")
            .post(data.toString().toRequestBody("application/json".toMediaType())).build()
        return execute<ReplyUpdate>(request) { response, emit ->
            if (!effective.usesModelDefaults && (response.code == 400 || response.code == 422)) {
                throw ModelError("generation_settings")
            }
            readReply(response, emit)
        }.buffer(Channel.UNLIMITED)
    }

    private fun requestMessages(turns: List<ChatTurn>): JSONArray {
        val messages = JSONArray()
        var assistant: StringBuilder? = null
        fun put(role: String, content: String) {
            messages.put(JSONObject().put("role", role).put("content", content))
        }
        fun flushAssistant() {
            val pending = assistant ?: return
            put("assistant", pending.toString())
            assistant = null
        }
        // Keep consecutive replies distinct in storage while sending a single assistant turn to the model.
        for ((role, content) in turns) {
            if (role == "assistant") {
                val pending = assistant
                if (pending == null) assistant = StringBuilder(content)
                else pending.append("\n\n").append(content)
            } else {
                flushAssistant()
                put(role, content)
            }
        }
        flushAssistant()
        return messages
    }

    private fun <T> execute(request: Request, read: (Response, (T) -> Unit) -> Unit) = callbackFlow<T> {
        val call = client.newCall(request)
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                close(ModelError("network"))
            }

            override fun onResponse(call: Call, response: Response) {
                try {
                    response.use { read(it) { value -> trySend(value) } }
                    close()
                } catch (e: Exception) {
                    close(e as? ModelError ?: ModelError("stream"))
                }
            }
        })
        awaitClose { call.cancel() }
    }

    private fun readModels(response: Response): List<String> {
        if (response.code == 405) throw ModelError("endpoint")
        requireSuccess(response)
        val source = response.body?.source() ?: throw ModelError("empty")
        if (source.request(8 * 1024 * 1024 + 1L)) throw ModelError("model_list")
        val records = JSONObject(source.readUtf8()).getJSONArray("data")
        return buildSet {
            repeat(records.length()) { index ->
                val id = (records.optJSONObject(index)?.opt("id") as? String)?.trim() ?: return@repeat
                if (id.length in 1..MAX_MODEL_ID_LENGTH && id.none { it.code < 32 || it.code == 127 }) add(id)
            }
        }.sorted()
    }

    private fun requireSuccess(response: Response) {
        if (!response.isSuccessful) throw ModelError(
            when (response.code) {
                401, 403 -> "auth"
                402 -> "quota"
                404 -> "endpoint"
                413 -> "request_size"
                429 -> "rate"
                else -> "server"
            },
        )
    }

    private fun readReply(response: Response, emit: (ReplyUpdate) -> Unit) {
        requireSuccess(response)
        val body = response.body ?: throw ModelError("empty")
        if (body.contentType()?.subtype == "json") {
            val source = body.source()
            if (source.request(256 * 1024 + 1L)) throw ModelError("stream")
            val choice = checkedChoice(JSONObject(source.readUtf8()))
            val text = choice?.optJSONObject("message")?.opt("content") as? String
            if (text.isNullOrBlank()) throw ModelError(if (choice?.opt("finish_reason") == "length") "output_limit" else "empty")
            emit(ReplyUpdate.Text(text))
            return
        }
        val source = body.source()
        var hasOutput = false
        var reportedThinking = false
        var finished = false
        var hitOutputLimit = false
        var characters = 0
        val event = StringBuilder()
        val eventLimit = 256 * 1024
        fun handleEvent(): Boolean {
            val payload = event.toString()
            event.clear()
            if (payload == "[DONE]") return true
            if (payload.isBlank()) return false
            val choice = checkedChoice(JSONObject(payload)) ?: return false
            val delta = choice.optJSONObject("delta")
            val content = delta?.opt("content") as? String
            if (!hasOutput && !reportedThinking && content.isNullOrBlank() && delta?.hasReasoning() == true) {
                emit(ReplyUpdate.Thinking)
                reportedThinking = true
            }
            if (!content.isNullOrEmpty()) {
                characters += content.length
                if (characters > 128_000) throw ModelError("stream")
                emit(ReplyUpdate.Text(content))
                hasOutput = hasOutput || content.isNotBlank()
            }
            val finishReason = choice.opt("finish_reason")
            if (finishReason is String) {
                finished = true
                hitOutputLimit = finishReason == "length"
            }
            return false
        }
        try {
            while (!source.exhausted()) {
                val line = source.readUtf8LineStrict(eventLimit.toLong())
                if (line.startsWith("data:")) {
                    if (event.isNotEmpty()) event.append('\n')
                    event.append(line.removePrefix("data:").removePrefix(" "))
                    if (event.length > eventLimit) throw ModelError("stream")
                }
                if (line.isEmpty() && handleEvent()) {
                    finished = true
                    break
                }
            }
            if (event.isNotEmpty() && handleEvent()) finished = true
        } catch (failure: IOException) {
            if (failure is ModelError || source.buffer.size > eventLimit) throw failure
            if (!finished) throw ModelError("stream", canSavePartialReply = hasOutput)
        }
        if (!hasOutput) throw ModelError(if (hitOutputLimit) "output_limit" else "empty")
        if (!finished) throw ModelError("stream", canSavePartialReply = true)
    }

    private fun JSONObject.hasReasoning(): Boolean =
        !(opt("reasoning_content") as? String).isNullOrBlank() ||
            !(opt("reasoning") as? String).isNullOrBlank() ||
            (optJSONArray("reasoning_details")?.length() ?: 0) > 0

    private fun checkedChoice(json: JSONObject): JSONObject? {
        if (!json.isNull("error")) throw ModelError("server")
        val choice = json.optJSONArray("choices")?.optJSONObject(0) ?: return null
        when (choice.opt("finish_reason")) {
            "aborted", "insufficient_system_resource", "error" -> throw ModelError("stream")
        }
        return choice
    }
}
