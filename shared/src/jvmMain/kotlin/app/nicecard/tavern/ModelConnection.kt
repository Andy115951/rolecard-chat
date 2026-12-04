package app.nicecard.tavern

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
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
import java.util.concurrent.TimeUnit

class ModelConnection(val address: HttpUrl, val model: String, val apiKey: String) {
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
            val url = address.trim().toHttpUrlOrNull() ?: return null
            if (!url.isHttps || url.username.isNotEmpty() || url.password.isNotEmpty() ||
                url.query != null || url.fragment != null
            ) return null
            val name = model.trim()
            val key = apiKey.trim().ifEmpty { saved?.takeIf { it.address == url }?.apiKey.orEmpty() }
            if (name.isEmpty() || name.length > 160 || key.isEmpty() || key.length > 2048 ||
                key.any { it.code !in 33..126 }
            ) return null
            return ModelConnection(url, name, key)
        }
    }
}

class ModelError(val reason: String) : IOException()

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
        val appeared = withTimeoutOrNull(25_000) {
            reply(config, listOf(ChatTurn("user", "Reply with OK."))).first(String::isNotBlank)
        }
        if (appeared == null) ConnectionTest.Timeout else ConnectionTest.Passed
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

    fun reply(
        config: ModelConnection,
        turns: List<ChatTurn>,
    ) = callbackFlow {
        val messages = JSONArray()
        turns.forEach { messages.put(JSONObject().put("role", it.role).put("content", it.content)) }
        val data = JSONObject().put("model", config.model).put("stream", true).put("messages", messages)
        val request = Request.Builder().url(config.chatUrl)
            .header("Authorization", "Bearer ${config.apiKey}")
            .header("Accept", "text/event-stream")
            .post(data.toString().toRequestBody("application/json".toMediaType())).build()
        val call = client.newCall(request)
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                close(ModelError("network"))
            }

            override fun onResponse(call: Call, response: Response) {
                try {
                    response.use { readReply(it) { delta -> trySend(delta) } }
                    close()
                } catch (e: Exception) {
                    close(e as? ModelError ?: ModelError("stream"))
                }
            }
        })
        awaitClose { call.cancel() }
    }.buffer(Channel.UNLIMITED)

    private fun readReply(response: Response, emit: (String) -> Unit) {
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

        val body = response.body ?: throw ModelError("empty")
        if (body.contentType()?.subtype == "json") {
            val source = body.source()
            if (source.request(256 * 1024 + 1L)) throw ModelError("stream")
            val message = JSONObject(source.readUtf8())
                .optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
            val text = message?.opt("content") as? String ?: throw ModelError("empty")
            if (text.isBlank()) throw ModelError("empty")
            emit(text)
            return
        }
        val source = body.source()
        var hasOutput = false
        var finished = false
        var characters = 0
        val event = StringBuilder()
        fun handleEvent(): Boolean {
            val payload = event.toString()
            event.clear()
            if (payload == "[DONE]") return true
            if (payload.isBlank()) return false
            val json = JSONObject(payload)
            if (json.has("error")) throw ModelError("server")
            val choice = json.optJSONArray("choices")?.optJSONObject(0) ?: return false
            val content = choice.optJSONObject("delta")?.opt("content") as? String
            if (!content.isNullOrEmpty()) {
                characters += content.length
                if (characters > 128_000) throw ModelError("stream")
                emit(content)
                hasOutput = hasOutput || content.isNotBlank()
            }
            if (choice.opt("finish_reason") is String) finished = true
            return false
        }
        while (!source.exhausted()) {
            val line = source.readUtf8LineStrict(256 * 1024)
            if (line.startsWith("data:")) {
                if (event.isNotEmpty()) event.append('\n')
                event.append(line.removePrefix("data:").removePrefix(" "))
                if (event.length > 256 * 1024) throw ModelError("stream")
            }
            if (line.isEmpty() && handleEvent()) {
                finished = true
                break
            }
        }
        if (event.isNotEmpty() && handleEvent()) finished = true
        if (!hasOutput) throw ModelError("empty")
        if (!finished) throw ModelError("stream")
    }
}
