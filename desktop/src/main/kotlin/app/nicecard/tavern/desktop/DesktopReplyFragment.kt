package app.nicecard.tavern.desktop

import app.nicecard.tavern.ChatBackup
import app.nicecard.tavern.ChatBackups
import app.nicecard.tavern.ChatTurn
import app.nicecard.tavern.LoreReplyActivation
import app.nicecard.tavern.ReplyCharacterCard
import app.nicecard.tavern.readLoreReplyActivations
import app.nicecard.tavern.toLoreTimingJson
import app.nicecard.tavern.withReplyVersion
import org.json.JSONObject
import java.util.Base64

internal data class DesktopReplyFragment(
    val content: String,
    val replacesReply: Boolean,
    val speakerName: String?,
    val snapshot: ReplyCharacterCard?,
    val loreActivations: List<LoreReplyActivation> = emptyList(),
) {
    init {
        require(content.isNotBlank() && content.length <= ChatBackups.MAX_TURN_CHARS)
    }

    fun applyTo(backup: ChatBackup): ChatBackup {
        if (replacesReply) return backup.withReplyVersion(content, speakerName, backup.turns.last().replyCharacterId, loreActivations)
        val turn = ChatTurn("assistant", content, speakerName, replyCharacterId = snapshot?.id, loreActivations = loreActivations)
        val cards = backup.replyCharacterCards
        return backup.copy(
            turns = backup.turns + turn,
            replyCharacterCards = if (snapshot == null) cards else cards + (snapshot.id to snapshot.metadata),
        )
    }

    fun encode(archiveHash: String): ByteArray = JSONObject()
        .put("version", 1)
        .put("archiveHash", archiveHash)
        .put("content", content)
        .put("replacesReply", replacesReply)
        .put("speakerName", speakerName)
        .put("loreActivations", loreActivations.takeIf { it.isNotEmpty() }?.toLoreTimingJson())
        .put("card", snapshot?.metadata?.let(Base64.getEncoder()::encodeToString))
        .toString().encodeToByteArray()

    companion object {
        fun read(document: JSONObject): DesktopReplyFragment {
            require(document.getInt("version") == 1)
            return DesktopReplyFragment(
                document.get("content") as String,
                document.getBoolean("replacesReply"),
                document.opt("speakerName") as? String,
                (document.opt("card") as? String)?.let { ReplyCharacterCard.from(Base64.getDecoder().decode(it)) },
                document.optJSONArray("loreActivations")?.readLoreReplyActivations().orEmpty(),
            )
        }
    }
}
