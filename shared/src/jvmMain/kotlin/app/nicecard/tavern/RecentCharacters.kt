package app.nicecard.tavern

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.security.MessageDigest
import java.util.Base64

data class RecentCharacter<T>(
    val source: T,
    val name: String,
    val id: String,
    val isPng: Boolean,
    val tags: List<String> = emptyList(),
)

fun characterCardId(bytes: ByteArray): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
    return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
}

// Sources arrive in activity order, so the first copy of a card supplies the list entry.
suspend fun <T> recentCharacters(sources: List<T>, readCard: (T) -> ByteArray?): List<RecentCharacter<T>> {
    val seen = mutableSetOf<String>()
    return sources.mapNotNull { source ->
        currentCoroutineContext().ensureActive()
        try {
            val bytes = readCard(source) ?: return@mapNotNull null
            val id = characterCardId(bytes)
            if (!seen.add(id)) return@mapNotNull null
            val card = CharacterCards.read(bytes)
            RecentCharacter(source, card.name, id, CharacterCards.isPng(bytes), card.tags)
        } catch (failure: Exception) {
            if (failure is CancellationException) throw failure
            null
        }
    }
}
