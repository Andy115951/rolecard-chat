package app.nicecard.tavern

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

class GroupChatSetupError(val reason: Reason) : IllegalArgumentException() {
    enum class Reason { DuplicateSpeakers, SpeakerSettingsTooLarge }
}

data class GroupOpeningSelection(val cardContentId: String, val index: Int)

data class GroupOpeningPreview(
    val selection: GroupOpeningSelection,
    val text: String,
    val groupOnly: Boolean,
)

data class GroupOpeningSpeaker(
    val name: String,
    val speakerName: String,
    val openings: List<GroupOpeningPreview>,
)

internal val CharacterCard.hasGroupOpenings: Boolean
    get() = groupOnlyGreetings.isNotEmpty() || greetings.isNotEmpty()

private fun CharacterCard.groupGreetings(): List<String> = (groupOnlyGreetings + greetings).distinct()

private fun CharacterCard.renderGroupOpening(
    greeting: String,
    userRole: UserRole,
    memberNames: List<String>,
    scenario: String = "",
): String = renderOpening(greeting, userRole.name, userRole.description, scenario, groupMembers = memberNames)

private fun groupOpeningPreviews(
    cardContentId: String,
    card: CharacterCard,
    userRole: UserRole,
    memberNames: List<String>,
    scenario: String = "",
): List<GroupOpeningPreview> = card.groupGreetings().mapIndexedNotNull { index, greeting ->
    val text = card.renderGroupOpening(greeting, userRole, memberNames, scenario)
    text.takeIf(String::isNotBlank)?.let {
        GroupOpeningPreview(GroupOpeningSelection(cardContentId, index), it, greeting in card.groupOnlyGreetings)
    }
}

private fun ChatBackup.templateGroupRoster(snapshots: List<ReplyCharacterCard>): List<ReplyCharacterCard> {
    if (originalCard != null || savedReplyCharacterIds.size < 2) return emptyList()
    val byId = snapshots.associateBy(ReplyCharacterCard::id)
    return (replyRoundOrder + savedReplyCharacterIds).distinct()
        .filter { it in savedReplyCharacterIds }.map(byId::getValue)
}

private fun List<ReplyCharacterCard>.groupNames() = map { cleanConversationTitle(it.card.chatName) }

internal fun ChatBackup.templateGroupOpenings(snapshots: List<ReplyCharacterCard>): List<GroupOpeningSpeaker> {
    val roster = templateGroupRoster(snapshots)
    val names = roster.groupNames()
    val role = UserRole(userName, userPersona)
    return roster.mapNotNull { speaker ->
        val card = speaker.card
        val previews = groupOpeningPreviews(speaker.id, card, role, names, promptOverrides.scenario)
        previews.takeIf { it.isNotEmpty() }?.let { GroupOpeningSpeaker(card.name, card.chatName, it) }
    }
}

fun ChatBackup.withTemplateGroupOpening(opening: GroupOpeningSelection?): ChatBackup {
    if (opening == null) return this
    val roster = templateGroupRoster(savedReplyCharacterIds.map { ReplyCharacterCard.from(replyCharacterCards.getValue(it)) })
    val speaker = roster.firstOrNull { it.id == opening.cardContentId } ?: return this
    val greeting = speaker.card.groupGreetings().getOrNull(opening.index) ?: return this
    val text = speaker.card.renderGroupOpening(
        greeting, UserRole(userName, userPersona), roster.groupNames(), promptOverrides.scenario,
    )
    if (text.isBlank()) return this
    return copy(turns = listOf(ChatTurn("assistant", text, normalizedSpeaker(speaker.card.chatName), replyCharacterId = speaker.id)))
}

suspend fun <T : Any> loadGroupOpeningPreviews(
    characters: List<LibraryCharacter<T>>,
    userRole: UserRole,
    readCard: (LibraryCharacter<T>) -> ByteArray,
): List<GroupOpeningSpeaker> {
    val context = currentCoroutineContext()
    val memberNames = characters.map { cleanConversationTitle(it.speakerName) }
    return characters.filter { it.hasGroupOpenings }.mapNotNull { character ->
        context.ensureActive()
        val bytes = readCard(character)
        check(characterCardId(bytes) == character.contentId)
        val card = ReplyCharacterCard.from(bytes).card
        val previews = groupOpeningPreviews(character.contentId, card, userRole, memberNames)
        if (previews.isEmpty()) null else GroupOpeningSpeaker(card.name, card.chatName, previews)
    }
}

suspend fun <T : Any> prepareGroupChat(
    characters: List<LibraryCharacter<T>>,
    generation: GenerationSettings,
    userRole: UserRole = UserRole(),
    opening: GroupOpeningSelection? = null,
    readCard: (LibraryCharacter<T>) -> ByteArray,
): ChatBackup {
    require(characters.size >= 2)
    val context = currentCoroutineContext()
    val speakers = linkedMapOf<String, ByteArray>()
    val names = mutableListOf<String>()
    var settingsSize = 0L
    var openingSpeaker: ReplyCharacterCard? = null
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
        names += cleanConversationTitle(speaker.card.chatName)
        if (opening?.cardContentId == character.contentId) openingSpeaker = speaker
    }
    val openingTurn = opening?.let {
        val speaker = checkNotNull(openingSpeaker)
        val greeting = speaker.card.groupGreetings()[it.index]
        val text = speaker.card.renderGroupOpening(greeting, userRole, names)
        check(text.isNotBlank())
        ChatTurn("assistant", text, normalizedSpeaker(speaker.card.chatName), replyCharacterId = speaker.id)
    }
    return ChatBackup(
        originalCard = null,
        turns = listOfNotNull(openingTurn),
        title = cleanConversationTitle(names.joinToString(" · ")),
        userName = userRole.name,
        userPersona = userRole.description,
        generationSettings = generation,
        replyCharacterCards = speakers,
        preferredReplyCharacterId = speakers.keys.first(),
        savedReplyCharacterIds = speakers.keys.toSet(),
        replyRoundOrder = speakers.keys.toList(),
    )
}
