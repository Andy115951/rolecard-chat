package app.nicecard.tavern

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

class GroupChatSetupError(val reason: Reason) : IllegalArgumentException() {
    enum class Reason { DuplicateSpeakers, SpeakerSettingsTooLarge }
}

suspend fun <T : Any> prepareGroupChat(
    characters: List<LibraryCharacter<T>>,
    generation: GenerationSettings,
    readCard: (LibraryCharacter<T>) -> ByteArray,
): ChatBackup {
    require(characters.size >= 2)
    val context = currentCoroutineContext()
    val speakers = linkedMapOf<String, ByteArray>()
    val names = mutableListOf<String>()
    var settingsSize = 0L
    for (character in characters) {
        context.ensureActive()
        val bytes = readCard(character)
        check(characterCardId(bytes) == character.contentId)
        val speaker = ReplyCharacterCard.from(bytes)
        if (speaker.id in speakers) throw GroupChatSetupError(GroupChatSetupError.Reason.DuplicateSpeakers)
        settingsSize += speaker.metadata.size
        if (settingsSize > MAX_REPLY_CHARACTER_BYTES) {
            throw GroupChatSetupError(GroupChatSetupError.Reason.SpeakerSettingsTooLarge)
        }
        speakers[speaker.id] = speaker.metadata
        names += speaker.card.chatName
    }
    return ChatBackup(
        originalCard = null,
        turns = emptyList(),
        title = cleanConversationTitle(names.joinToString(" · ")),
        generationSettings = generation,
        replyCharacterCards = speakers,
        preferredReplyCharacterId = speakers.keys.first(),
        savedReplyCharacterIds = speakers.keys.toSet(),
        replyRoundOrder = speakers.keys.toList(),
    )
}
