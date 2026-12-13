package app.nicecard.tavern

import org.json.JSONArray

data class NextReplyCharacter<T>(val chatId: T, val snapshot: ReplyCharacterCard)

class ReplyCharacterCard private constructor(val metadata: ByteArray, val card: CharacterCard) {
    val id: String = characterCardId(metadata)

    companion object {
        fun from(bytes: ByteArray): ReplyCharacterCard {
            val metadata = CharacterCards.promptMetadata(bytes)
            return ReplyCharacterCard(metadata, CharacterCards.read(metadata))
        }
    }
}

private const val ORIGINAL_ROUND_SPEAKER_KEY = "original-character"

data class ReplyRoundSpeaker(
    val card: CharacterCard,
    val snapshot: ReplyCharacterCard? = null,
    val displayName: String = cleanConversationTitle(card.chatName),
) {
    val key: String get() = snapshot?.id ?: ORIGINAL_ROUND_SPEAKER_KEY
    val name: String get() = cleanConversationTitle(card.chatName)
}

fun replyRoundOptions(card: CharacterCard?, savedSpeakers: List<ReplyCharacterCard>): List<ReplyRoundSpeaker> {
    val speakers = buildList {
        if (card != null) add(ReplyRoundSpeaker(card))
        for (snapshot in savedSpeakers) {
            if (snapshot.card != card) add(ReplyRoundSpeaker(snapshot.card, snapshot))
        }
    }
    val nicknames = speakers.groupingBy { speakerNameKey(it.name) }.eachCount()
    if (nicknames.size == speakers.size) return speakers

    val names = speakers.associate { speaker ->
        val fullName = cleanConversationTitle(speaker.card.name).ifBlank { speaker.name }
        speaker.key to if (nicknames.getValue(speakerNameKey(speaker.name)) > 1) fullName else speaker.name
    }
    val collisions = names.values.groupingBy(::speakerNameKey).eachCount()
    val occupied = collisions.keys.toMutableSet()
    // Assign suffixes by card key so reordering a round keeps the same labels.
    val displayNames = speakers.sortedBy(ReplyRoundSpeaker::key).associate { speaker ->
        val name = names.getValue(speaker.key)
        val label = if (collisions.getValue(speakerNameKey(name)) == 1) name else {
            generateSequence(1) { it + 1 }
                .map { numberedCopyName(name, " ($it)") }
                .first { occupied.add(speakerNameKey(it)) }
        }
        speaker.key to label
    }
    return speakers.map { it.copy(displayName = displayNames.getValue(it.key)) }
}

fun chooseReplyRound(speakers: List<ReplyRoundSpeaker>, keys: List<String>): List<ReplyRoundSpeaker>? {
    if (keys.size < 2 || keys.toSet().size != keys.size) return null
    val byKey = speakers.associateBy(ReplyRoundSpeaker::key)
    return keys.map { byKey[it] ?: return null }
}

data class ReplyRoundRequest(val action: ChatPreviewAction, val speakers: List<ReplyRoundSpeaker>)

fun replyRoundRequest(
    available: List<ReplyRoundSpeaker>,
    orderedKeys: List<String>,
    history: List<ChatTurn>,
    hasDraft: Boolean,
    keepDraft: Boolean,
): ReplyRoundRequest? {
    val speakers = chooseReplyRound(available, orderedKeys) ?: return null
    val action = if (hasDraft && !keepDraft) ChatPreviewAction.Send else {
        chatPreviewActions(history, "").firstOrNull { it == ChatPreviewAction.Next || it == ChatPreviewAction.Retry }
            ?: return null
    }
    return ReplyRoundRequest(action, speakers)
}

fun validReplyRoundOrder(order: List<String>, saved: Set<String>, hasOriginalCard: Boolean): List<String> =
    order.filter { it in saved || hasOriginalCard && it == ORIGINAL_ROUND_SPEAKER_KEY }
        .distinct().takeIf { it.size >= 2 }.orEmpty()

fun encodeReplyRoundOrder(order: List<String>): String? =
    order.takeIf { it.isNotEmpty() }?.let { JSONArray(it).toString() }

fun decodeReplyRoundOrder(value: String?): List<String> =
    value?.let { readReplyRoundOrder(JSONArray(it)) }.orEmpty()

internal fun readReplyRoundOrder(order: JSONArray): List<String> =
    List(order.length(), order::getString)

data class PreparedChatRequest(val messages: List<ChatTurn>, val loreActivations: List<LoreReplyActivation>)

class ChatPrompt(
    private val card: CharacterCard?,
    private val userName: String,
    private val worldInfo: LoreBook?,
    private val memory: String,
    private val userPersona: String,
    private val historyLength: HistoryLength,
    private val replyInstructions: String,
    private val worldInfoName: String? = null,
    private val authorNote: AuthorNote? = null,
    private val promptOverrides: ChatPromptOverrides = ChatPromptOverrides(),
    private val additionalWorldBooks: List<NamedLoreBook> = emptyList(),
) {
    fun request(
        history: List<ChatTurn>,
        generation: ChatGeneration = ChatGeneration.Normal,
        replyAs: CharacterCard? = null,
    ): List<ChatTurn> = request(history, generation, replyAs, onLoreIncluded = null)

    fun prepareRequest(
        history: List<ChatTurn>,
        generation: ChatGeneration,
        replyAs: CharacterCard? = null,
    ): PreparedChatRequest {
        val continuing = generation == ChatGeneration.Continue
        val previous = if (continuing) history.last().loreActivations else emptyList()
        val activated = linkedSetOf<String>()
        val messages = request(history, generation, replyAs, onLoreIncluded = null, onTimedLoreActivated = activated::add)
        val entries = (previous + activated.map { LoreReplyActivation(it, afterReply = continuing) }).associateBy { it.key }
        return PreparedChatRequest(messages, entries.values.toList().takeLast(MAX_REPLY_LORE_ACTIVATIONS))
    }

    private fun request(
        history: List<ChatTurn>,
        generation: ChatGeneration,
        replyAs: CharacterCard?,
        onLoreIncluded: ((IncludedLore) -> Unit)?,
        onTimedLoreActivated: ((String) -> Unit)? = null,
        onHistoryWindow: ((ChatHistoryWindow) -> Unit)? = null,
        onLoreBudgetSkipped: ((Int) -> Unit)? = null,
        onLoreTrial: ((List<LoreTrialEntry>) -> Unit)? = null,
    ): List<ChatTurn> {
        val earlier = if (generation == ChatGeneration.Regenerate) history.dropLast(1) else history
        val speaker = replyAs
        val currentCard = speaker ?: card
        val turns = if (speaker == null) earlier else earlier.map { turn ->
            if (turn.role == "assistant" && turn.speakerName == null) {
                turn.copy(speakerName = card?.name ?: "Assistant")
            } else turn
        }
        val lastIncluded = turns.lastOrNull(ChatTurn::includedInModelHistory)
        val replyAction = when {
            generation == ChatGeneration.Continue -> {
                val target = requireNotNull(lastIncluded)
                require(target == turns.lastOrNull() && target.role == "assistant")
                continueReplyPrompt(target)
            }
            lastIncluded?.role == "assistant" -> nextReplyPrompt(currentCard != null)
            else -> null
        }
        return chatContext(
            currentCard, turns, userName, worldInfo, memory,
            userPersona = userPersona,
            historyLength = historyLength,
            generation = generation,
            replyInstructions = replyInstructions,
            replyAction = replyAction,
            onLoreIncluded = onLoreIncluded,
            authorNote = authorNote,
            promptOverrides = promptOverrides,
            onHistoryWindow = onHistoryWindow,
            onTimedLoreActivated = onTimedLoreActivated,
            onLoreBudgetSkipped = onLoreBudgetSkipped,
            additionalWorldBooks = additionalWorldBooks,
            onLoreTrial = onLoreTrial,
            primaryLoreName = worldInfoName,
        ).withRecentRequestImages()
    }

    internal fun playerDraftRequest(history: List<ChatTurn>, draft: String): List<ChatTurn> =
        playerReplyDraftContext(history, draft, userName, card?.name.orEmpty(), userPersona, memory, historyLength)

    fun worldBookTrial(history: List<ChatTurn>, line: String, replyAs: CharacterCard? = null): WorldBookTrial {
        val sample = line.trim()
        require(sample.isNotEmpty() && sample.length <= MAX_WORLD_BOOK_TRIAL_LINE)
        return worldBookTrialForTurn(history, ChatTurn("user", sample), replyAs)
    }

    fun worldBookDraftTrial(
        history: List<ChatTurn>,
        draft: String,
        images: List<ChatImage>,
        replyAs: CharacterCard? = null,
    ): WorldBookTrial {
        require(draft.length <= MAX_CHAT_DRAFT_LENGTH && (draft.isNotBlank() || images.isNotEmpty()))
        return worldBookTrialForTurn(history, ChatTurn("user", draft.trim(), images = images), replyAs)
    }

    private fun worldBookTrialForTurn(history: List<ChatTurn>, draft: ChatTurn, replyAs: CharacterCard?): WorldBookTrial {
        lateinit var entries: List<LoreTrialEntry>
        request(
            history + draft, ChatGeneration.Normal, replyAs, onLoreIncluded = null,
            onLoreTrial = { entries = it },
        )
        return WorldBookTrial((replyAs ?: card)?.chatName, entries.withChatEditTargets(replyAs))
    }

    fun preview(
        history: List<ChatTurn>,
        draft: String,
        replyAs: CharacterCard? = null,
        action: ChatPreviewAction? = null,
        connection: ModelConnection? = null,
        draftImages: List<ChatImage> = emptyList(),
    ): ChatRequestPreview {
        val selected = action ?: chatPreviewActions(history, draft, draftImages).firstOrNull() ?: ChatPreviewAction.Retry
        val turns = if (selected == ChatPreviewAction.Send) {
            history + ChatTurn("user", draft.trim(), images = draftImages)
        } else history
        val currentCard = replyAs ?: card
        val hasLore = worldInfo != null || additionalWorldBooks.isNotEmpty() || currentCard?.let { it.embeddedLore.isNotEmpty() || it.lore.isNotEmpty() } == true
        val included = mutableListOf<IncludedLore>()
        lateinit var historyWindow: ChatHistoryWindow
        var skippedByLoreBudget = 0
        var loreDetails = emptyList<LoreTrialEntry>()
        val messages = request(
            turns, selected.generation, replyAs, included::add,
            onHistoryWindow = { historyWindow = it },
            onLoreBudgetSkipped = { skippedByLoreBudget = it },
            onLoreTrial = if (hasLore) ({ entries -> loreDetails = entries.withChatEditTargets(replyAs) }) else null,
        )
        val request = when (connection?.protocol) {
            ModelProtocol.Claude -> claudeRequestTurns(messages, connection.model)
            ModelProtocol.Gemini -> geminiRequestTurns(messages)
            else -> modelRequestTurns(messages)
        }
        return ChatRequestPreview(
            selected, request, historyWindow, included.takeIf { hasLore }, worldInfoName, skippedByLoreBudget,
            skippedLore = loreDetails.filter { it.exclusion != null },
            includedLoreDetails = loreDetails.filter { it.activation != null },
        )
    }
}

private fun List<LoreTrialEntry>.withChatEditTargets(replyAs: CharacterCard?): List<LoreTrialEntry> =
    // A guest or historical speaker's card snapshot is separate from the original card in this chat.
    if (replyAs == null) this else map { if (it.fromCard) it.copy(editTarget = null) else it }

fun ChatBackup.toChatPrompt(
    card: CharacterCard?,
    primary: WorldInfo? = worldInfo,
    attachments: List<WorldInfo> = additionalWorldBooks,
): ChatPrompt = ChatPrompt(
    card = card,
    userName = userName,
    worldInfo = primary?.lore,
    worldInfoName = primary?.name,
    memory = memory,
    userPersona = userPersona,
    historyLength = generationSettings.historyLength,
    replyInstructions = replyInstructions,
    authorNote = authorNote,
    promptOverrides = promptOverrides,
    additionalWorldBooks = attachments.forPromptAlongside(primary),
)

fun ChatBackup.openingWorldBookTrial(line: String, card: CharacterCard? = null): WorldBookTrial {
    val speakers = savedReplyCharacterIds.map { ReplyCharacterCard.from(replyCharacterCards.getValue(it)) }
    val speaker = SpeakerMentions(speakers).target(line)?.card
        ?: preferredReplyCharacterId?.let { ReplyCharacterCard.from(replyCharacterCards.getValue(it)).card }
    return toChatPrompt(card).worldBookTrial(turns, line, speaker)
}

enum class ChatPreviewAction(val generation: ChatGeneration = ChatGeneration.Normal) {
    Send,
    Retry,
    Next,
    Regenerate(ChatGeneration.Regenerate),
    Continue(ChatGeneration.Continue),
}

fun chatPreviewActions(
    history: List<ChatTurn>,
    draft: String,
    images: List<ChatImage> = emptyList(),
): List<ChatPreviewAction> = buildList {
    if (draft.isNotBlank() || images.isNotEmpty()) add(ChatPreviewAction.Send)
    val last = history.lastOrNull() ?: return@buildList
    when {
        !last.includedInModelHistory -> {
            if (history.any(ChatTurn::includedInModelHistory)) add(ChatPreviewAction.Next)
        }
        last.role == "user" -> add(ChatPreviewAction.Retry)
        last.role == "assistant" -> {
            add(ChatPreviewAction.Next)
            if ((0 until history.lastIndex).any { history[it].includedInModelHistory }) {
                add(ChatPreviewAction.Regenerate)
                if (canExtendReply(last.content)) add(ChatPreviewAction.Continue)
            }
        }
    }
}

data class ChatRequestPreview(
    val action: ChatPreviewAction,
    val messages: List<ChatTurn>,
    val history: ChatHistoryWindow,
    val worldInfo: List<IncludedLore>? = null,
    val worldInfoName: String? = null,
    val skippedByLoreBudget: Int = 0,
    val skippedLore: List<LoreTrialEntry> = emptyList(),
    val includedLoreDetails: List<LoreTrialEntry> = emptyList(),
)

data class RequestPreviewSource<Chat>(
    val chat: Chat?,
    val draft: String,
    val images: List<ChatImage>,
    val temporarySpeaker: ReplyCharacterCard?,
    val connection: ModelConnection?,
)

private fun List<ChatTurn>.withRecentRequestImages(): List<ChatTurn> {
    if (none { it.images.isNotEmpty() }) return this
    var remaining = MAX_REQUEST_IMAGES
    return asReversed().mapNotNull { turn ->
        if (turn.images.isEmpty()) return@mapNotNull turn
        val images = if (turn.role == "user") turn.images.takeLast(remaining) else emptyList()
        remaining -= images.size
        if (images.isEmpty() && turn.content.isBlank()) null else turn.copy(images = images)
    }.asReversed()
}

internal fun modelRequestTurns(turns: List<ChatTurn>): List<ChatTurn> = buildList {
    var assistant: StringBuilder? = null
    fun flushAssistant() {
        val pending = assistant ?: return
        add(ChatTurn("assistant", pending.toString()))
        assistant = null
    }
    // Keep consecutive replies distinct in storage while sending a single assistant turn to the model.
    for (turn in turns) {
        if (turn.role == "assistant") {
            val pending = assistant
            if (pending == null) assistant = StringBuilder(turn.content)
            else pending.append("\n\n").append(turn.content)
        } else {
            flushAssistant()
            add(turn)
        }
    }
    flushAssistant()
}
