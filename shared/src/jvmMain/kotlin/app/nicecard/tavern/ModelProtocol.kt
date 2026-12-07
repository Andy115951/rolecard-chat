package app.nicecard.tavern

import okhttp3.HttpUrl
import okhttp3.Request

internal enum class ModelProtocol { OpenAI, Claude, Gemini }

internal val HttpUrl.modelProtocol: ModelProtocol
    get() {
        if (!isHttps || port != 443) return ModelProtocol.OpenAI
        val path = encodedPath.trimEnd('/')
        return when {
            host == "api.anthropic.com" && path in setOf("", "/v1", "/v1/messages") -> ModelProtocol.Claude
            host == "generativelanguage.googleapis.com" && path in setOf("", "/v1beta") -> ModelProtocol.Gemini
            else -> ModelProtocol.OpenAI
        }
    }

internal fun Request.Builder.authenticateModel(protocol: ModelProtocol, key: String): Request.Builder =
    when (protocol) {
        ModelProtocol.Claude -> header("x-api-key", key).header("anthropic-version", CLAUDE_API_VERSION)
        ModelProtocol.Gemini -> header("x-goog-api-key", key)
        ModelProtocol.OpenAI -> if (key.isEmpty()) this else header("Authorization", "Bearer $key")
    }
