package app.nicecard.tavern

import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit

const val MAX_CARD_LINK_LENGTH = 8_192

fun parseCardLink(text: String): HttpUrl? {
    if (text.length > MAX_CARD_LINK_LENGTH) return null
    val address = text.trim()
    if (!address.startsWith("https://", ignoreCase = true) ||
        address.any { it.isWhitespace() || it.isISOControl() || it == '\\' }
    ) return null
    return address.toHttpUrlOrNull()?.takeIf(HttpUrl::isCardLink)
}

private fun HttpUrl.isCardLink(): Boolean = isHttps && username.isEmpty() && password.isEmpty()

class InvalidDownloadedCard : IOException()

class CardDownloadClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .callTimeout(30, TimeUnit.SECONDS)
        .followSslRedirects(false)
        .addNetworkInterceptor { chain ->
            if (!chain.request().url.isCardLink()) throw IOException("Invalid card link")
            chain.proceed(chain.request())
        }
        .build(),
) {
    suspend fun fetch(url: HttpUrl): Pair<ByteArray, CharacterCard> = suspendCancellableCoroutine { continuation ->
        require(url.isCardLink())
        val request = Request.Builder().url(url).header("Accept", "image/png, application/json, application/zip, */*;q=0.5").build()
        val call = client.newCall(request)
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                continuation.resumeWith(Result.failure(e))
            }

            override fun onResponse(call: Call, response: Response) {
                val result = runCatching { response.use(::readCard) }
                continuation.resumeWith(result)
            }
        })
    }

    private fun readCard(response: Response): Pair<ByteArray, CharacterCard> {
        if (!response.isSuccessful) throw IOException("Card download failed")
        val body = response.body ?: throw InvalidDownloadedCard()
        if (body.contentLength() > CharacterCards.MAX_FILE_BYTES) throw InvalidDownloadedCard()
        val bytes = try {
            body.byteStream().readBounded(CharacterCards.MAX_FILE_BYTES)
        } catch (_: IllegalArgumentException) {
            throw InvalidDownloadedCard()
        }
        val card = try {
            CharacterCards.read(bytes)
        } catch (_: Exception) {
            throw InvalidDownloadedCard()
        }
        return bytes to card
    }
}
