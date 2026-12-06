package app.nicecard.tavern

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

class ChatPrompt(
    private val card: CharacterCard?,
    private val userName: String,
    private val worldInfo: LoreBook?,
    private val memory: String,
    private val userPersona: String,
    private val historyLength: HistoryLength,
    private val replyInstructions: String,
    private val worldInfoName: String? = null,
) {
    fun request(
        history: List<ChatTurn>,
        generation: ChatGeneration = ChatGeneration.Normal,
        replyAs: CharacterCard? = null,
    ): List<ChatTurn> = request(history, generation, replyAs, onLoreIncluded = null)

    private fun request(
        history: List<ChatTurn>,
        generation: ChatGeneration,
        replyAs: CharacterCard?,
        onLoreIncluded: ((IncludedLore) -> Unit)?,
    ): List<ChatTurn> {
        val earlier = if (generation == ChatGeneration.Regenerate) history.dropLast(1) else history
        val speaker = replyAs
        val currentCard = speaker ?: card
        val turns = if (speaker == null) earlier else earlier.map { turn ->
            if (turn.role == "assistant" && turn.speakerName == null) {
                turn.copy(speakerName = card?.name ?: "Assistant")
            } else turn
        }
        val replyAction = when {
            generation == ChatGeneration.Continue -> continueReplyPrompt(turns.last())
            turns.lastOrNull()?.role == "assistant" -> nextReplyPrompt(currentCard != null)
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
        )
    }

    internal fun playerDraftRequest(history: List<ChatTurn>, draft: String): List<ChatTurn> =
        playerReplyDraftContext(history, draft, userName, card?.name.orEmpty(), userPersona, memory, historyLength)

    fun preview(history: List<ChatTurn>, draft: String, replyAs: CharacterCard? = null): ChatRequestPreview {
        val pending = draft.trim()
        val action = when {
            pending.isNotEmpty() -> ChatPreviewAction.Send
            history.lastOrNull()?.role == "assistant" -> ChatPreviewAction.Next
            else -> ChatPreviewAction.Retry
        }
        val turns = if (pending.isEmpty()) history else history + ChatTurn("user", pending)
        val currentCard = replyAs ?: card
        val hasLore = worldInfo != null || currentCard?.let { it.embeddedLore.isNotEmpty() || it.lore.isNotEmpty() } == true
        val included = mutableListOf<IncludedLore>()
        val messages = request(turns, ChatGeneration.Normal, replyAs, included::add)
        return ChatRequestPreview(action, modelRequestTurns(messages), included.takeIf { hasLore }, worldInfoName)
    }
}

enum class ChatPreviewAction { Send, Retry, Next }

data class ChatRequestPreview(
    val action: ChatPreviewAction,
    val messages: List<ChatTurn>,
    val worldInfo: List<IncludedLore>? = null,
    val worldInfoName: String? = null,
)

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
