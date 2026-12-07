package app.nicecard.tavern

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.security.MessageDigest
import java.util.Base64

data class RecentCharacter<T>(
    val sources: List<T>,
    val name: String,
    val id: String,
    val format: CardFormat,
    val tags: List<String> = emptyList(),
    val speakerName: String = name,
    val descriptionPreview: String = "",
    val hasGroupOpenings: Boolean = false,
) {
    val source: T get() = sources.first()
}

fun characterCardId(bytes: ByteArray): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
    return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
}

// Sources arrive in activity order, so the first copy of a card supplies the list entry.
suspend fun <T> recentCharacters(sources: List<T>, readCard: (T) -> ByteArray?): List<RecentCharacter<T>> {
    val matches = mutableMapOf<String, MutableList<T>>()
    val characters = mutableListOf<RecentCharacter<T>>()
    val context = currentCoroutineContext()
    for (source in sources) {
        context.ensureActive()
        try {
            val bytes = readCard(source) ?: continue
            val id = characterCardId(bytes)
            val existing = matches[id]
            if (existing != null) {
                existing.add(source)
            } else {
                val card = CharacterCards.read(bytes)
                val group = mutableListOf(source)
                matches[id] = group
                characters.add(RecentCharacter(
                    group, card.name, id, CharacterCards.format(bytes), card.tags,
                    speakerName = card.chatName, descriptionPreview = card.descriptionPreview(),
                    hasGroupOpenings = card.hasGroupOpenings,
                ))
            }
        } catch (failure: Exception) {
            if (failure is CancellationException) throw failure
        }
    }
    return characters
}

internal fun CharacterCard.descriptionPreview(): String = description.trimStart().lineSequence().first().take(160)
