package app.nicecard.tavern

import org.json.JSONArray
import org.json.JSONObject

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

    fun encode(): String = JSONObject()
        .put("version", 1)
        .put("count", historySize)
        .put("anchor", anchor.fingerprint())
        .put("remaining", JSONArray(remainingKeys))
        .toString()

    // Continuing the last reply edits it in place without adding another participant.
    fun afterContinuing(messageCount: Int, lastTurn: ChatTurn?): UnfinishedReplyRound? =
        lastTurn?.takeIf { messageCount == historySize && it.role == "assistant" }?.let {
            UnfinishedReplyRound(historySize, it.copy(bookmarked = false), remainingKeys)
        }

    companion object {
        const val MAX_RECORD_BYTES = 4 * 1024 * 1024

        fun decode(record: String, messageCount: Int, lastTurn: () -> ChatTurn?): UnfinishedReplyRound? = runCatching {
            require(record.length <= MAX_RECORD_BYTES)
            val json = JSONObject(record)
            require(json.getInt("version") == 1 && messageCount > 0 && json.getInt("count") == messageCount)
            val keys = readReplyRoundOrder(json.getJSONArray("remaining"))
            require(keys.isNotEmpty() && keys.distinct().size == keys.size)
            val anchor = requireNotNull(lastTurn()).copy(bookmarked = false)
            require(json.getString("anchor") == anchor.fingerprint())
            UnfinishedReplyRound(messageCount, anchor, keys)
        }.getOrNull()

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

        // A local marker can identify the saved turn without duplicating any message text or images.
        private fun ChatTurn.fingerprint(): String = characterCardId(
            JSONArray()
                .put(role)
                .put(content)
                .put(speakerName ?: JSONObject.NULL)
                .put(replyCharacterId ?: JSONObject.NULL)
                .put(excludedFromContext)
                .put(JSONArray(images.map { characterCardId(it.base64.encodeToByteArray()) }))
                .put(encodeLoreReplyActivations(loreActivations) ?: JSONObject.NULL)
                .toString()
                .encodeToByteArray(),
        )
    }
}
