package app.nicecard.tavern

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

sealed interface SpeakerListChoice {
    val key: String

    data class Stored(val id: String) : SpeakerListChoice {
        override val key: String get() = "stored:$id"
    }

    data class Library(val contentId: String) : SpeakerListChoice {
        override val key: String get() = "library:$contentId"
    }
}

data class SpeakerListEdit<T : Any>(
    val keep: Set<String>,
    val add: List<LibraryCharacter<T>>,
    val default: SpeakerListChoice?,
)

data class SpeakerListUpdate(val saved: List<ReplyCharacterCard>, val preferred: ReplyCharacterCard?)

class SpeakerSettingsLimit : IllegalArgumentException()

suspend fun <T : Any> resolveSpeakerList(
    edit: SpeakerListEdit<T>,
    saved: List<ReplyCharacterCard>,
    preferred: ReplyCharacterCard?,
    readCard: (LibraryCharacter<T>) -> ByteArray,
): SpeakerListUpdate {
    val existing = saved.associateBy(ReplyCharacterCard::id)
    val context = currentCoroutineContext()
    val members = edit.keep.associateWith(existing::getValue).toMutableMap()
    var memberBytes = members.values.sumOf { it.metadata.size.toLong() }
    val added = mutableMapOf<String, ReplyCharacterCard>()
    for (character in edit.add) {
        context.ensureActive()
        val bytes = readCard(character)
        check(characterCardId(bytes) == character.contentId)
        val snapshot = ReplyCharacterCard.from(bytes)
        if (snapshot.id !in members) {
            memberBytes += snapshot.metadata.size
            if (memberBytes > MAX_REPLY_CHARACTER_BYTES) throw SpeakerSettingsLimit()
            members[snapshot.id] = snapshot
        }
        added[character.contentId] = members.getValue(snapshot.id)
    }
    val newDefault = when (val choice = edit.default) {
        null -> null
        is SpeakerListChoice.Stored -> preferred?.takeIf { it.id == choice.id && choice.id !in existing }
            ?: existing.getValue(choice.id).also { check(choice.id in edit.keep) }
        is SpeakerListChoice.Library -> added.getValue(choice.contentId)
    }
    return SpeakerListUpdate(members.values.toList(), newDefault)
}

fun ChatBackup.withSpeakerList(update: SpeakerListUpdate): ChatBackup {
    val snapshots = update.saved + listOfNotNull(update.preferred)
    val revised = copy(
        savedReplyCharacterIds = update.saved.mapTo(linkedSetOf(), ReplyCharacterCard::id),
        preferredReplyCharacterId = update.preferred?.id,
        replyCharacterCards = replyCharacterCards + snapshots.associate { it.id to it.metadata },
    ).withReferencedReplyCards()
    if (revised.replyCharacterCards.values.sumOf { it.size.toLong() } > MAX_REPLY_CHARACTER_BYTES) {
        throw SpeakerSettingsLimit()
    }
    return revised
}

fun <T> NextReplyCharacter<T>.keepAfterSpeakerListEdit(
    editing: T,
    previous: List<ReplyCharacterCard>,
    previousDefault: ReplyCharacterCard?,
    update: SpeakerListUpdate,
): Boolean {
    if (chatId != editing) return true
    if (previousDefault?.id != update.preferred?.id) return false
    val wasSaved = previous.any { it.id == snapshot.id }
    return !wasSaved || update.saved.any { it.id == snapshot.id }
}
