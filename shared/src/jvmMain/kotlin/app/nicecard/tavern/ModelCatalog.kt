package app.nicecard.tavern

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

internal const val MAX_MODEL_ID_LENGTH = 160

class ModelEndpoint(val address: HttpUrl, val apiKey: String) {
    val modelsUrl: HttpUrl
        get() {
            val segments = address.pathSegments.dropLastWhile(String::isEmpty)
            val prefix = if (segments.takeLast(2) == listOf("chat", "completions")) segments.dropLast(2) else segments
            val base = address.newBuilder()
            for (index in address.pathSegments.lastIndex downTo prefix.size) base.removePathSegment(index)
            return base.addPathSegment("models").build()
        }

    companion object {
        fun parse(address: String, apiKey: String, saved: ModelConnection? = null): ModelEndpoint? {
            val url = address.trim().toHttpUrlOrNull() ?: return null
            if (!url.isHttps || url.username.isNotEmpty() || url.password.isNotEmpty() ||
                url.query != null || url.fragment != null
            ) return null
            val key = apiKey.trim().ifEmpty { saved?.takeIf { it.address == url }?.apiKey.orEmpty() }
            if (key.isEmpty() || key.length > 2048 || key.any { it.code !in 33..126 }) return null
            return ModelEndpoint(url, key)
        }
    }
}

sealed interface ModelCatalog {
    data class Listed(val ids: List<String>) : ModelCatalog
    enum class Failure : ModelCatalog { Invalid, AccessDenied, Unavailable, Rate, Network, Timeout, Empty, Response }
}
