package app.nicecard.tavern

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Dns
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okio.BufferedSource
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.InetAddress
import java.net.Proxy
import java.net.UnknownHostException
import java.security.MessageDigest
import java.util.Base64
import java.util.concurrent.TimeUnit

private const val FULL_REPLY_READ_TIMEOUT_MS = 180_000
private val imageRequestErrors = setOf(400, 415, 422)

data class ConnectionId(val address: HttpUrl, val model: String)

class ModelConnection(
    val address: HttpUrl,
    val model: String,
    val apiKey: String,
    val streamReplies: Boolean = true,
) {
    val id: ConnectionId get() = ConnectionId(address, model)
    internal val protocol: ModelProtocol get() = address.modelProtocol
    val usesClaudeMessages: Boolean get() = protocol == ModelProtocol.Claude
    val usesGeminiContent: Boolean get() = protocol == ModelProtocol.Gemini
    val supportsDeepSeekThinking: Boolean
        get() = address.isHttps && address.host == "api.deepseek.com" && address.port == 443 &&
            (model == "deepseek-flash" || model == "deepseek-v4-pro")
    val storageKey: String by lazy {
        val digest = MessageDigest.getInstance("SHA-256").digest("$address\n$model".encodeToByteArray())
        Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }
    val chatUrl: HttpUrl
        get() {
            when (protocol) {
                ModelProtocol.Claude -> return address.newBuilder().encodedPath("/v1/messages").build()
                ModelProtocol.Gemini -> {
                    val action = if (streamReplies) "streamGenerateContent" else "generateContent"
                    return address.newBuilder().encodedPath("/v1beta/models")
                        .addPathSegment("${bareGeminiModel(model)}:$action")
                        .apply { if (streamReplies) addQueryParameter("alt", "sse") }
                        .build()
                }
                ModelProtocol.OpenAI -> Unit
            }
            val segments = address.pathSegments.filter { it.isNotEmpty() }
            if (segments.takeLast(2) == listOf("chat", "completions")) return address
            val base = address.newBuilder()
            if (address.pathSegments.lastOrNull() == "") base.removePathSegment(address.pathSegments.lastIndex)
            return base.addPathSegments("chat/completions").build()
        }

    fun matchesAddress(input: String): Boolean = address == input.trim().toHttpUrlOrNull()

    companion object {
        fun inputError(
            address: String,
            model: String,
            apiKey: String,
            saved: ModelConnection? = null,
        ): ConnectionInputError? {
            val endpointError = ModelEndpoint.inputError(address, apiKey, saved)
            return if (endpointError == ConnectionInputError.Address) endpointError
            else modelError(model.trim(), address.trim().toHttpUrlOrNull()?.modelProtocol) ?: endpointError
        }

        fun parse(
            address: String,
            model: String,
            apiKey: String,
            saved: ModelConnection? = null,
            streamReplies: Boolean = true,
        ): ModelConnection? {
            val endpoint = ModelEndpoint.parse(address, apiKey, saved) ?: return null
            return forEndpoint(endpoint, model, streamReplies)
        }

        internal fun forEndpoint(endpoint: ModelEndpoint, model: String, streamReplies: Boolean): ModelConnection? {
            val name = model.trim()
            if (modelError(name, endpoint.protocol) != null) return null
            return ModelConnection(endpoint.address, name, endpoint.apiKey, streamReplies)
        }

        private fun modelError(name: String, protocol: ModelProtocol?): ConnectionInputError? = when {
            name.isEmpty() -> ConnectionInputError.ModelRequired
            name.length > MAX_MODEL_ID_LENGTH -> ConnectionInputError.ModelTooLong
            protocol == ModelProtocol.Gemini && !validGeminiModel(name) -> ConnectionInputError.ModelFormat
            else -> null
        }
    }
}

class ModelError(val reason: String, val canSavePartialReply: Boolean = false) : IOException() {
    val canRetryWithoutChanges: Boolean
        get() = when (reason) {
            "network", "rate", "server", "stream", "empty" -> true
            else -> false
        }
}

sealed interface ReplyUpdate {
    data object Thinking : ReplyUpdate
    data object OutputLimitReached : ReplyUpdate
    data class Text(val delta: String) : ReplyUpdate
    data class Usage(val tokens: TokenUsage) : ReplyUpdate
}

enum class ConnectionTest {
    Checking, Stopped, Passed, Invalid, AccessDenied, Quota, Endpoint, ModelUnavailable, Rate, Network, Timeout, Reply,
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
    // Local HTTP must connect directly to this device, even with a system proxy configured.
    private val localClient by lazy {
        client.newBuilder().proxy(Proxy.NO_PROXY)
            .followRedirects(false).followSslRedirects(false)
            .dns(object : Dns {
                override fun lookup(hostname: String): List<InetAddress> =
                    client.dns.lookup(hostname).filter(InetAddress::isLoopbackAddress)
                        .ifEmpty { throw UnknownHostException("Local model address is not on this device.") }
            })
            .build()
    }

    suspend fun testConnection(config: ModelConnection): ConnectionTest = try {
        withTimeoutOrNull(25_000) {
            val generation = if (config.protocol == ModelProtocol.OpenAI) GenerationSettings()
            else GenerationSettings(maxOutputTokens = 1024)
            reply(config, listOf(ChatTurn("user", "Reply with OK.")), generation).collect()
            ConnectionTest.Passed
        } ?: ConnectionTest.Timeout
    } catch (failure: ModelError) {
        when (failure.reason) {
            "auth" -> ConnectionTest.AccessDenied
            "quota" -> ConnectionTest.Quota
            "endpoint" -> ConnectionTest.Endpoint
            "model_unavailable" -> ConnectionTest.ModelUnavailable
            "rate" -> ConnectionTest.Rate
            "network" -> ConnectionTest.Network
            else -> ConnectionTest.Reply
        }
    }

    suspend fun listModels(endpoint: ModelEndpoint): ModelCatalog {
        return try {
            val ids = withTimeoutOrNull(25_000) { requestModelIds(endpoint) }
            when {
                ids == null -> ModelCatalog.Failure.Timeout
                ids.isEmpty() -> ModelCatalog.Failure.Empty
                else -> ModelCatalog.Listed(ids)
            }
        } catch (failure: ModelError) {
            when (failure.reason) {
                "auth" -> ModelCatalog.Failure.AccessDenied
                "quota" -> ModelCatalog.Failure.Quota
                "endpoint" -> ModelCatalog.Failure.Unavailable
                "rate" -> ModelCatalog.Failure.Rate
                "network" -> ModelCatalog.Failure.Network
                else -> ModelCatalog.Failure.Response
            }
        }
    }

    private suspend fun requestModelIds(endpoint: ModelEndpoint): List<String> {
        val protocol = endpoint.protocol
        val ids = mutableSetOf<String>()
        val seenCursors = mutableSetOf<String>()
        var after: String? = null
        do {
            val url = endpoint.modelsUrl.newBuilder().apply {
                when (protocol) {
                    ModelProtocol.Claude -> {
                        addQueryParameter("limit", "1000")
                        after?.let { addQueryParameter("after_id", it) }
                    }
                    ModelProtocol.Gemini -> {
                        addQueryParameter("pageSize", "1000")
                        after?.let { addQueryParameter("pageToken", it) }
                    }
                    ModelProtocol.OpenAI -> Unit
                }
            }.build()
            val request = Request.Builder().url(url)
                .authenticateModel(protocol, endpoint.apiKey)
                .header("Accept", "application/json")
                .get()
                .build()
            val page = execute<ModelPage>(request) { response, emit -> emit(readModels(response, protocol)) }.first()
            ids += page.ids
            after = page.after?.also { if (!seenCursors.add(it)) throw ModelError("model_list") }
        } while (after != null)
        return ids.sorted()
    }

    fun reply(
        config: ModelConnection,
        turns: List<ChatTurn>,
        generation: GenerationSettings = GenerationSettings(),
        rejectTruncation: Boolean = false,
    ): Flow<String> = requestReplyUpdates(config, turns, generation, rejectTruncation, collectUsage = false)
        .mapNotNull { (it as? ReplyUpdate.Text)?.delta }

    fun replyUpdates(
        config: ModelConnection,
        turns: List<ChatTurn>,
        generation: GenerationSettings = GenerationSettings(),
        remainingReplyChars: Int = MAX_MODEL_REPLY_CHARS,
    ): Flow<ReplyUpdate> {
        require(remainingReplyChars > 0)
        return requestReplyUpdates(
            config, turns, generation, rejectTruncation = false, collectUsage = true,
            keepReplyChars = minOf(remainingReplyChars, MAX_MODEL_REPLY_CHARS),
        )
    }

    private fun requestReplyUpdates(
        config: ModelConnection,
        turns: List<ChatTurn>,
        generation: GenerationSettings,
        rejectTruncation: Boolean,
        collectUsage: Boolean,
        keepReplyChars: Int? = null,
    ): Flow<ReplyUpdate> = flow {
        val protocol = config.protocol
        val effective = generation.copy(
            temperature = generation.temperature.takeIf { protocol == ModelProtocol.OpenAI },
            deepSeekThinking = generation.deepSeekThinking.takeIf { config.supportsDeepSeekThinking } ?: DeepSeekThinking.Default,
            advancedSampling = generation.advancedSampling.takeIf { protocol == ModelProtocol.OpenAI } ?: AdvancedSampling(),
        )
        // Serializing the history and inline images can be expensive on the UI thread.
        val (request, hasImages) = withContext(Dispatchers.Default) {
            val data = when (protocol) {
                ModelProtocol.Claude -> claudeRequest(config, turns, effective.maxOutputTokens)
                ModelProtocol.Gemini -> geminiRequest(turns, effective.maxOutputTokens)
                ModelProtocol.OpenAI -> JSONObject()
                    .put("model", config.model)
                    .put("stream", config.streamReplies)
                    .put("messages", requestMessages(turns))
                    .apply {
                        if (config.streamReplies && collectUsage && config.address.isHttps &&
                            config.address.host == "api.openai.com" && config.address.port == 443
                        ) {
                            put("stream_options", JSONObject().put("include_usage", true))
                        }
                        effective.deepSeekThinking.storedId?.let { put("thinking", JSONObject().put("type", it)) }
                        effective.temperature?.let { put("temperature", it) }
                        val sampling = effective.advancedSampling
                        put("top_p", sampling.topP)
                        put("frequency_penalty", sampling.frequencyPenalty)
                        put("presence_penalty", sampling.presencePenalty)
                        effective.maxOutputTokens?.let { limit ->
                            val key = if (config.address.host == "api.openai.com") "max_completion_tokens" else "max_tokens"
                            put(key, limit)
                        }
                    }
            }
            val prepared = Request.Builder().url(config.chatUrl)
                .authenticateModel(protocol, config.apiKey)
                .header("Accept", if (config.streamReplies) "text/event-stream" else "application/json")
                .post(data.toString().toRequestBody("application/json".toMediaType())).build()
            prepared to turns.any { it.images.isNotEmpty() }
        }
        currentCoroutineContext().ensureActive()
        val replies = execute<ReplyUpdate>(request, waitForFullReply = !config.streamReplies) { response, emit ->
            val requestError = response.takeIf {
                it.code in setOf(400, 413, 422, 501) || protocol == ModelProtocol.OpenAI && it.code == 404
            }?.readModelError()
            if (protocol == ModelProtocol.OpenAI && response.code in setOf(400, 404, 422) &&
                requestError?.isModelUnavailable() == true
            ) {
                throw ModelError("model_unavailable")
            }
            if (config.streamReplies && response.code != 413 && requestError?.rejectsStreaming() == true) {
                throw ModelError("stream_unsupported")
            }
            if (protocol == ModelProtocol.Gemini && !response.isSuccessful) {
                val failure = geminiHttpError(response, generationChanged = !effective.usesModelDefaults)
                if (hasImages && failure.reason == "server" && response.code in imageRequestErrors) throw ModelError("image_input")
                throw failure
            }
            if (response.code != 501 && requestError?.exceedsContextWindow(protocol) == true) {
                throw ModelError("context_length")
            }
            if (hasImages && effective.usesModelDefaults && response.code in imageRequestErrors) throw ModelError("image_input")
            if (!effective.usesModelDefaults && (response.code == 400 || response.code == 422)) {
                throw ModelError("generation_settings")
            }
            requireSuccess(response)
            val body = response.body ?: throw ModelError("empty")
            val subtype = body.contentType()?.subtype
            val json = subtype == "json" || subtype?.endsWith("+json") == true ||
                (!config.streamReplies && subtype != "event-stream")
            val source = body.source()
            val publish = limitReplyText(keepReplyChars, emit)
            when (protocol) {
                ModelProtocol.Claude -> readClaudeReply(source, json, rejectTruncation, collectUsage, publish)
                ModelProtocol.Gemini -> readGeminiReply(source, json, rejectTruncation, collectUsage, publish)
                ModelProtocol.OpenAI -> readReply(source, json, rejectTruncation, collectUsage, publish)
            }
        }.buffer(Channel.UNLIMITED)
        // Drain the callback channel before reporting its error so chat can save every received delta.
        emitAll(replies)
    }

    private fun requestMessages(turns: List<ChatTurn>): JSONArray =
        JSONArray(modelRequestTurns(turns).map { JSONObject().put("role", it.role).put("content", openAiContent(it)) })

    private fun openAiContent(turn: ChatTurn): Any {
        if (turn.images.isEmpty()) return turn.content
        return JSONArray().apply {
            for (image in turn.images) {
                val url = "data:${ChatImage.MIME_TYPE};base64,${image.base64}"
                put(JSONObject().put("type", "image_url").put("image_url", JSONObject().put("url", url)))
            }
            if (turn.content.isNotBlank()) put(JSONObject().put("type", "text").put("text", turn.content))
        }
    }

    private fun <T> execute(
        request: Request,
        waitForFullReply: Boolean = false,
        read: (Response, (T) -> Unit) -> Unit,
    ) = callbackFlow<T> {
        val local = !request.url.isHttps && request.url.isLocalModelAddress
        if (!request.url.isHttps && !local) {
            close(ModelError("network"))
            return@callbackFlow
        }
        val transport = if (local) localClient else client
        val replyClient = if (waitForFullReply && transport.readTimeoutMillis in 1 until FULL_REPLY_READ_TIMEOUT_MS) {
            transport.newBuilder().readTimeout(FULL_REPLY_READ_TIMEOUT_MS.toLong(), TimeUnit.MILLISECONDS).build()
        } else transport
        // Some local servers close after one response without advertising it.
        val prepared = if (local) request.newBuilder().header("Connection", "close").build() else request
        val call = replyClient.newCall(prepared)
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

    private data class ModelPage(val ids: Set<String>, val after: String?)

    private fun readModels(response: Response, protocol: ModelProtocol): ModelPage {
        if (response.code == 405) throw ModelError("endpoint")
        if (protocol == ModelProtocol.Gemini && !response.isSuccessful) throw geminiHttpError(response, generationChanged = false)
        requireSuccess(response)
        val source = response.body?.source() ?: throw ModelError("empty")
        if (source.request(8 * 1024 * 1024 + 1L)) throw ModelError("model_list")
        val document = JSONObject(source.readUtf8())
        val records = when (protocol) {
            ModelProtocol.Gemini -> if (document.has("models")) document.getJSONArray("models") else JSONArray()
            else -> document.getJSONArray("data")
        }
        val ids = buildSet {
            repeat(records.length()) { index ->
                val record = records.optJSONObject(index) ?: return@repeat
                val id = if (protocol == ModelProtocol.Gemini) geminiCatalogId(record)
                else (record.opt("id") as? String)?.trim()
                if (id == null) return@repeat
                if (id.length in 1..MAX_MODEL_ID_LENGTH && id.none { it.code < 32 || it.code == 127 }) add(id)
            }
        }
        val after = when (protocol) {
            ModelProtocol.OpenAI -> null
            ModelProtocol.Claude -> if (document.optBoolean("has_more")) {
                (document.opt("last_id") as? String)?.takeIf { it.length in 1..MAX_MODEL_ID_LENGTH }
                    ?: throw ModelError("model_list")
            } else null
            ModelProtocol.Gemini -> (document.opt("nextPageToken") as? String)?.takeIf { it.isNotBlank() }?.also {
                if (it.length > 4096) throw ModelError("model_list")
            }
        }
        return ModelPage(ids, after)
    }

    private fun requireSuccess(response: Response) {
        if (!response.isSuccessful) throw ModelError(
            when (response.code) {
                401, 403 -> "auth"
                402 -> response.readModelError()?.quotaOrRateLimit() ?: "quota"
                404 -> "endpoint"
                413 -> "request_size"
                429 -> response.readModelError()?.quotaOrRateLimit() ?: "rate"
                else -> "server"
            },
        )
    }

    private fun readReply(
        source: BufferedSource,
        json: Boolean,
        rejectTruncation: Boolean,
        collectUsage: Boolean,
        emit: (ReplyUpdate) -> Unit,
    ) {
        if (json) {
            val data = source.readModelDocument()
            val choice = checkedChoice(data)
            val text = choice?.optJSONObject("message")?.opt("content") as? String
            val hitOutputLimit = choice?.opt("finish_reason") == "length"
            if (hitOutputLimit && rejectTruncation) throw ModelError("output_limit")
            if (text.isNullOrBlank()) throw ModelError(if (hitOutputLimit) "output_limit" else "empty")
            emit(ReplyUpdate.Text(text))
            if (hitOutputLimit) emit(ReplyUpdate.OutputLimitReached)
            if (collectUsage) readOpenAiUsage(data)?.let { emit(ReplyUpdate.Usage(it)) }
            return
        }
        var hasOutput = false
        var reportedThinking = false
        var finished = false
        var hitOutputLimit = false
        var usage: TokenUsage? = null
        fun handleEvent(payload: String): Boolean {
            if (payload == "[DONE]") {
                finished = true
                return true
            }
            if (payload.isBlank()) return false
            val data = JSONObject(payload)
            val choice = checkedChoice(data, hasOutput)
            if (collectUsage) readOpenAiUsage(data)?.let { usage = it }
            if (choice == null) return false
            val delta = choice.optJSONObject("delta")
            val content = delta?.opt("content") as? String
            if (!hasOutput && !reportedThinking && content.isNullOrBlank() && delta?.hasReasoning() == true) {
                emit(ReplyUpdate.Thinking)
                reportedThinking = true
            }
            if (!content.isNullOrEmpty()) {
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
            readModelEvents(source, ::handleEvent)
        } catch (failure: IOException) {
            if (failure is ModelError || source.buffer.size > MAX_MODEL_EVENT_SIZE) throw failure
            if (!finished) throw ModelError("stream", canSavePartialReply = hasOutput)
        }
        if (hitOutputLimit && rejectTruncation) throw ModelError("output_limit")
        if (!hasOutput) throw ModelError(if (hitOutputLimit) "output_limit" else "empty")
        if (!finished) throw ModelError("stream", canSavePartialReply = true)
        if (hitOutputLimit) emit(ReplyUpdate.OutputLimitReached)
        usage?.let { emit(ReplyUpdate.Usage(it)) }
    }

    private fun readOpenAiUsage(data: JSONObject): TokenUsage? = data.optJSONObject("usage")?.let { usage ->
        TokenUsage(usage.tokenCount("prompt_tokens"), usage.tokenCount("completion_tokens"), usage.tokenCount("total_tokens"))
            .withTotal().ifReported()
    }

    private fun JSONObject.hasReasoning(): Boolean =
        !(opt("reasoning_content") as? String).isNullOrBlank() ||
            !(opt("reasoning") as? String).isNullOrBlank() ||
            (optJSONArray("reasoning_details")?.length() ?: 0) > 0

    private fun checkedChoice(json: JSONObject, hasOutput: Boolean = false): JSONObject? {
        val error = json.optJSONObject("error")
        if (error != null) {
            if (error.isModelUnavailable()) throw ModelError("model_unavailable", canSavePartialReply = hasOutput)
            if (error.exceedsContextWindow(ModelProtocol.OpenAI)) {
                throw ModelError("context_length", canSavePartialReply = hasOutput)
            }
            error.quotaOrRateLimit()?.let { throw ModelError(it, canSavePartialReply = hasOutput) }
        }
        if (!json.isNull("error")) throw ModelError("server")
        val choice = json.optJSONArray("choices")?.optJSONObject(0) ?: return null
        when (choice.opt("finish_reason")) {
            "aborted", "insufficient_system_resource", "error" -> throw ModelError("stream")
        }
        return choice
    }
}
