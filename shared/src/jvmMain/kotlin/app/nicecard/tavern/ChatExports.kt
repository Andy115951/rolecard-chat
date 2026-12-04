package app.nicecard.tavern

import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStream

enum class ChatExportFormat { Backup, SillyTavern, OriginalCard }

object ChatExports {
    fun write(destination: OutputStream, backup: ChatBackup, format: ChatExportFormat) {
        when (format) {
            ChatExportFormat.Backup -> ChatBackups.write(destination, backup)
            ChatExportFormat.SillyTavern -> writeSillyTavern(destination, backup)
            ChatExportFormat.OriginalCard -> destination.write(requireNotNull(backup.originalCard))
        }
    }

    private fun writeSillyTavern(destination: OutputStream, backup: ChatBackup) {
        require(backup.turns.isNotEmpty())
        val characterName = backup.originalCard?.let { CharacterCards.read(it).chatName } ?: "Assistant"
        val userName = backup.userName.ifBlank { DEFAULT_USER_NAME }
        val header = JSONObject()
            .put("user_name", userName)
            .put("character_name", characterName)
            .put("chat_metadata", JSONObject())
        destination.bufferedWriter(Charsets.UTF_8).use { writer ->
            writer.append(header.toString()).append('\n')
            backup.turns.forEachIndexed { index, turn ->
                val isUser = turn.role == "user"
                val message = JSONObject()
                    .put("name", if (isUser) userName else characterName)
                    .put("is_user", isUser)
                    .put("is_system", false)
                    .put("mes", turn.content)
                    .put("extra", JSONObject())
                backup.alternatives[index]?.let { replies ->
                    message.put("swipes", JSONArray(replies))
                    message.put("swipe_id", replies.indexOf(turn.content))
                    message.put("swipe_info", JSONArray(replies.map { JSONObject().put("extra", JSONObject()) }))
                }
                writer.append(message.toString()).append('\n')
            }
        }
    }
}
