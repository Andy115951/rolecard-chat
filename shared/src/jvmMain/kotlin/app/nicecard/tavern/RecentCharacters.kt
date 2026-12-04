package app.nicecard.tavern

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.security.MessageDigest
import java.util.Base64

data class RecentCharacter<T>(val source: T, val name: String)

// Sources arrive in activity order, so the first copy of a card supplies the list entry.
suspend fun <T> recentCharacters(sources: List<T>, readCard: (T) -> ByteArray?): List<RecentCharacter<T>> {
    val seen = mutableSetOf<String>()
    val digest = MessageDigest.getInstance("SHA-256")
    val encoder = Base64.getEncoder()
    return sources.mapNotNull { source ->
        currentCoroutineContext().ensureActive()
        try {
            val bytes = readCard(source) ?: return@mapNotNull null
            if (!seen.add(encoder.encodeToString(digest.digest(bytes)))) return@mapNotNull null
            RecentCharacter(source, CharacterCards.read(bytes).name)
        } catch (failure: Exception) {
            if (failure is CancellationException) throw failure
            null
        }
    }
}
