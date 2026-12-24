package app.nicecard.tavern

import android.util.LruCache
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.ImageBitmap
import app.nicecard.tavern.ui.chatToResume
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext

internal fun homeCoverCandidate(
    chats: List<Conversation>,
    lastOpenedId: String?,
    respondingId: String?,
    showCover: Boolean,
): Conversation? {
    if (!showCover) return null
    val candidate = chatToResume(chats, lastOpenedId, Conversation::id, Conversation::isArchived, Conversation::updatedAt)
        ?: return null
    if (candidate.isPlain || candidate.id == respondingId) return null
    if (chats.firstOrNull()?.isPinned == true && chats.first().id != candidate.id) return null
    return candidate
}

internal fun homeListWithoutCover(chats: List<Conversation>, coverId: String?): List<Conversation> =
    if (coverId == null) chats else chats.filterNot { it.id == coverId }

// Group chats have no primary card. The stored round order identifies the participants
// without opening every conversation or guessing from a user-editable title.
internal val Conversation.hasGroupLineup: Boolean
    get() = !replyRoundOrder.isNullOrEmpty()

internal fun recentCharacterChat(chats: List<Conversation>, lastOpenedId: String?): Conversation? =
    chatToResume(
        chats.filter { !it.isPlain || it.hasGroupLineup }, lastOpenedId,
        Conversation::id, Conversation::isArchived, Conversation::updatedAt,
    )

internal fun homeInitial(name: String): String {
    val title = name.trimStart()
    if (title.isEmpty()) return ""
    return title.substring(0, title.offsetByCodePoints(0, 1))
}

internal fun gallerySelection(
    cards: List<LibraryCharacter<Conversation>>,
    search: String,
    filters: CharacterFilters,
    chattedOnly: Boolean,
): List<LibraryCharacter<Conversation>> {
    val matches = filterCharacters(cards, search, filters)
    if (!chattedOnly) return matches
    return matches.filter { it.sources.isNotEmpty() }.sortedByDescending { it.source?.updatedAt }
}

internal fun homeDateLabel(
    date: LocalDate,
    today: LocalDate,
    locale: Locale,
    time: String,
    yesterday: String,
): String = when {
    date == today -> time
    date == today.minusDays(1) -> yesterday
    date < today && date > today.minusDays(7) -> date.format(DateTimeFormatter.ofPattern("EEE", locale))
    date.year == today.year -> date.format(DateTimeFormatter.ofPattern("M/d", locale))
    else -> date.format(DateTimeFormatter.ofPattern("yyyy/M/d", locale))
}

private const val PREVIEW_PAGE = 24

internal fun homePreviewIds(chats: List<Conversation>, page: Int): List<String> {
    val from = ((page - 1) * PREVIEW_PAGE).coerceIn(0, chats.size)
    val end = ((page + 2) * PREVIEW_PAGE).coerceIn(from, chats.size)
    return chats.subList(from, end).map { it.id }
}

@Composable
internal fun rememberHomePreviews(
    chats: List<Conversation>,
    list: LazyListState,
    enabled: Boolean,
    load: suspend (List<String>) -> Map<String, String>,
): Map<String, String> {
    if (!enabled || chats.isEmpty()) return emptyMap()
    val previews by produceState(emptyMap<String, String>(), list, chats) {
        snapshotFlow { list.firstVisibleItemIndex / PREVIEW_PAGE }.collectLatest { page ->
            value = optionalHomeData { load(homePreviewIds(chats, page)) }.orEmpty()
        }
    }
    return previews
}

// Decorative data may be unavailable for an imported chat. Navigation must still work.
internal suspend fun <T> optionalHomeData(load: suspend () -> T): T? = try {
    load()
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    null
}

internal data class HomeIllustration(val bitmap: ImageBitmap?, val character: String? = null)

internal class HomePortraits {
    private val decoder = Dispatchers.IO.limitedParallelism(2)
    // Keep only sampled bitmaps. The source cards and their metadata are never retained here.
    private val images = object : LruCache<String, HomeIllustration>(12 * 1024) {
        override fun sizeOf(key: String, value: HomeIllustration): Int =
            value.bitmap?.let { (it.width * it.height * 4 / 1024).coerceAtLeast(1) } ?: 16
    }

    @Composable
    private fun illustration(id: String, decode: () -> HomeIllustration): HomeIllustration? = key(id) {
        val art by produceState(images.get(id)) {
            if (value == null) {
                value = withContext(decoder) {
                    images.get(id) ?: (optionalHomeData { decode() } ?: HomeIllustration(null)).also { images.put(id, it) }
                }
            }
        }
        art
    }

    @Composable
    fun chat(chat: Conversation, file: File?, cover: Boolean): HomeIllustration? {
        if (file == null || chat.isPlain) return null
        return illustration("chat:" + chat.id + ":" + chat.updatedAt + ":" + cover) {
            if (!cover) {
                HomeIllustration(decodeCardPortrait(file, 192))
            } else if (CharacterCards.format(file) == CardFormat.Json) {
                HomeIllustration(null)
            } else {
                val bytes = file.inputStream().use { it.readBounded(CharacterCards.MAX_FILE_BYTES) }
                HomeIllustration(decodeCardPortrait(bytes, 1024), CharacterCards.read(bytes).name)
            }
        }
    }

    @Composable
    fun character(card: LibraryCharacter<Conversation>, load: () -> ByteArray?): ImageBitmap? {
        if (card.format == CardFormat.Json) return null
        return illustration("library:" + card.contentId) {
            HomeIllustration(load()?.let { decodeCardPortrait(it, 672) })
        }?.bitmap
    }
}
