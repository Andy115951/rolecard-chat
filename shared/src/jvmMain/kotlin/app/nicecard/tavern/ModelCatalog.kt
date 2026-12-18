package app.nicecard.tavern

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

internal const val MAX_MODEL_ID_LENGTH = 160

private val localModelHosts = setOf("127.0.0.1", "::1", "localhost")

internal val HttpUrl.isLocalModelAddress: Boolean
    get() = scheme == "http" && host in localModelHosts

enum class ConnectionField { Address, Model, ApiKey }

enum class ConnectionInputError(val field: ConnectionField) {
    Address(ConnectionField.Address),
    ModelRequired(ConnectionField.Model),
    ModelTooLong(ConnectionField.Model),
    ModelFormat(ConnectionField.Model),
    KeyRequired(ConnectionField.ApiKey),
    KeyFormat(ConnectionField.ApiKey),
}

class ModelEndpoint(val address: HttpUrl, val apiKey: String) {
    internal val protocol: ModelProtocol get() = address.modelProtocol
    val modelsUrl: HttpUrl
        get() {
            when (protocol) {
                ModelProtocol.Claude -> return address.newBuilder().encodedPath("/v1/models").build()
                ModelProtocol.Gemini -> return address.newBuilder().encodedPath("/v1beta/models").build()
                ModelProtocol.OpenAI -> Unit
            }
            val segments = address.pathSegments.dropLastWhile(String::isEmpty)
            val prefix = if (segments.takeLast(2) == listOf("chat", "completions")) segments.dropLast(2) else segments
            val base = address.newBuilder()
            for (index in address.pathSegments.lastIndex downTo prefix.size) base.removePathSegment(index)
            return base.addPathSegment("models").build()
        }

    companion object {
        fun isLocalAddress(address: String): Boolean = validatedAddress(address)?.isLocalModelAddress == true

        fun sameAddress(first: String, second: String): Boolean {
            val parsed = validatedAddress(first) ?: return false
            return parsed == validatedAddress(second)
        }

        fun inputError(address: String, apiKey: String, saved: ModelConnection? = null): ConnectionInputError? {
            val url = validatedAddress(address) ?: return ConnectionInputError.Address
            return keyError(url, effectiveKey(url, apiKey, saved))
        }

        fun parse(address: String, apiKey: String, saved: ModelConnection? = null): ModelEndpoint? {
            val url = validatedAddress(address) ?: return null
            val key = effectiveKey(url, apiKey, saved)
            if (keyError(url, key) != null) return null
            return ModelEndpoint(url, key)
        }

        private fun validatedAddress(address: String): HttpUrl? = address.trim().toHttpUrlOrNull()?.takeIf {
            (it.isHttps || it.isLocalModelAddress) && it.username.isEmpty() && it.password.isEmpty() &&
                it.query == null && it.fragment == null
        }

        private fun effectiveKey(url: HttpUrl, apiKey: String, saved: ModelConnection?): String =
            apiKey.trim().ifEmpty { saved?.takeIf { it.address == url }?.apiKey.orEmpty() }

        private fun keyError(url: HttpUrl, key: String): ConnectionInputError? = when {
            key.isEmpty() && !url.isLocalModelAddress -> ConnectionInputError.KeyRequired
            key.length > 2048 || key.any { it.code !in 33..126 } -> ConnectionInputError.KeyFormat
            else -> null
        }
    }
}

sealed interface ModelCatalog {
    data class Listed(val ids: List<String>) : ModelCatalog
    enum class Failure : ModelCatalog { Invalid, AccessDenied, Unavailable, Quota, Rate, Network, Timeout, Empty, Response }
}
