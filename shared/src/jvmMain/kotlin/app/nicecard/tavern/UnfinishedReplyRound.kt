package app.nicecard.tavern

class UnfinishedReplyRound private constructor(
    private val historySize: Int,
    private val anchor: ChatTurn,
    private val remainingKeys: List<String>,
) {
    fun remainingSpeakers(
        messageCount: Int,
        lastTurn: ChatTurn?,
        speakers: List<ReplyRoundSpeaker>,
    ): List<ReplyRoundSpeaker>? {
        if (!matches(messageCount, lastTurn)) return null
        val byKey = speakers.associateBy(ReplyRoundSpeaker::key)
        return remainingKeys.map { byKey[it] ?: return null }
    }

    fun matches(messageCount: Int, lastTurn: ChatTurn?): Boolean =
        messageCount == historySize && lastTurn?.copy(bookmarked = false) == anchor

    // Continuing the last reply edits it in place without adding another participant.
    fun afterContinuing(messageCount: Int, lastTurn: ChatTurn?): UnfinishedReplyRound? =
        lastTurn?.takeIf { messageCount == historySize && it.role == "assistant" }?.let {
            UnfinishedReplyRound(historySize, it.copy(bookmarked = false), remainingKeys)
        }

    companion object {
        fun fromSavedHistory(
            round: List<ReplyRoundSpeaker>,
            firstReplyIndex: Int,
            messageCount: Int,
            lastTurn: ChatTurn?,
        ): UnfinishedReplyRound? {
            val completed = messageCount - firstReplyIndex
            if (completed !in round.indices || lastTurn == null) return null
            return UnfinishedReplyRound(
                messageCount,
                lastTurn.copy(bookmarked = false),
                round.drop(completed).map(ReplyRoundSpeaker::key),
            )
        }
    }
}
