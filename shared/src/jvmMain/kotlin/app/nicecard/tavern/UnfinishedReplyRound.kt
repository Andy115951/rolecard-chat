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
        return availableSpeakers(speakers).takeIf { it.size == remainingKeys.size }
    }

    fun availableSpeakers(speakers: List<ReplyRoundSpeaker>): List<ReplyRoundSpeaker> {
        val byKey = speakers.associateBy(ReplyRoundSpeaker::key)
        return remainingKeys.mapNotNull(byKey::get)
    }

    fun withRemainingOrder(
        messageCount: Int,
        lastTurn: ChatTurn?,
        speakers: List<ReplyRoundSpeaker>,
        orderedKeys: List<String>,
    ): UnfinishedReplyRound? {
        if (!matches(messageCount, lastTurn) || orderedKeys.isEmpty() || orderedKeys.distinct().size != orderedKeys.size) {
            return null
        }
        val availableKeys = availableSpeakers(speakers).mapTo(mutableSetOf(), ReplyRoundSpeaker::key)
        if (!availableKeys.containsAll(orderedKeys)) return null
        return UnfinishedReplyRound(historySize, anchor, orderedKeys.toList())
    }

    fun matches(messageCount: Int, lastTurn: ChatTurn?): Boolean =
        messageCount == historySize && lastTurn?.copy(bookmarked = false) == anchor

    fun encode(): String = record(1, historySize, anchor, remainingKeys).toString()

    // Continuing the last reply edits it in place without adding another participant.
    fun afterContinuing(messageCount: Int, lastTurn: ChatTurn?): UnfinishedReplyRound? =
        lastTurn?.takeIf { messageCount == historySize && it.role == "assistant" }?.let {
            UnfinishedReplyRound(historySize, it.copy(bookmarked = false), remainingKeys)
        }

    companion object {
        const val MAX_RECORD_BYTES = 4 * 1024 * 1024

        fun encodeRunning(
            round: List<ReplyRoundSpeaker>,
            originalSnapshot: ReplyCharacterCard?,
            messageCount: Int,
            lastTurn: ChatTurn,
        ): String = record(2, messageCount, lastTurn, round.map(ReplyRoundSpeaker::key))
            .put("speakers", JSONArray(round.map { requireNotNull(it.snapshot ?: originalSnapshot).id }))
            .toString()

        fun restore(
            record: String,
            messageCount: Int,
            turnAt: (Int) -> ChatTurn?,
            pauseRecoveredRound: (UnfinishedReplyRound?) -> Unit,
        ): UnfinishedReplyRound? {
            if (record.length > MAX_RECORD_BYTES) return null
            val json = runCatching { JSONObject(record) }.getOrNull() ?: return null
            val version = json.optInt("version")
            if (version !in 1..2) return null
            val restored = runCatching {
                val count = json.getInt("count")
                require(count in 1..messageCount)
                val keys = readReplyRoundOrder(json.getJSONArray("remaining"))
                require(keys.isNotEmpty() && keys.distinct().size == keys.size)
                val anchor = requireNotNull(turnAt(count - 1))
                require(json.getString("anchor") == anchor.fingerprint())
                val completed = messageCount - count
                if (version == 1) require(completed == 0) else {
                    val speakers = readReplyRoundOrder(json.getJSONArray("speakers"))
                    require(speakers.size == keys.size && completed <= keys.size)
                    // A reply saved by checkpoint recovery counts once, like any saved partial reply.
                    repeat(completed) { index ->
                        val reply = requireNotNull(turnAt(count + index))
                        require(reply.role == "assistant" && reply.replyCharacterId == speakers[index])
                    }
                }
                val lastTurn = if (completed == 0) anchor else turnAt(messageCount - 1)
                pending(messageCount, lastTurn, keys.drop(completed))
            }.getOrNull()
            if (version == 2) pauseRecoveredRound(restored)
            return restored
        }

        fun fromSavedHistory(
            round: List<ReplyRoundSpeaker>,
            firstReplyIndex: Int,
            messageCount: Int,
            lastTurn: ChatTurn?,
        ): UnfinishedReplyRound? {
            val completed = messageCount - firstReplyIndex
            if (completed !in round.indices) return null
            return pending(messageCount, lastTurn, round.drop(completed).map(ReplyRoundSpeaker::key))
        }

        private fun record(version: Int, count: Int, anchor: ChatTurn, keys: List<String>): JSONObject = JSONObject()
            .put("version", version)
            .put("count", count)
            .put("anchor", anchor.fingerprint())
            .put("remaining", JSONArray(keys))

        private fun pending(count: Int, lastTurn: ChatTurn?, keys: List<String>): UnfinishedReplyRound? =
            lastTurn?.takeIf { keys.isNotEmpty() }?.let { UnfinishedReplyRound(count, it.copy(bookmarked = false), keys) }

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
