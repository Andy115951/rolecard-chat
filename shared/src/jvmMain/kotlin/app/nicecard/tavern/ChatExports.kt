package app.nicecard.tavern

import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStream

internal const val SILLY_TAVERN_SPEAKER_KEY = "nicecard_speaker_name"

enum class ChatExportFormat { Backup, SillyTavern, Markdown, OriginalCard }

data class MarkdownExportLabels(val title: String = "Chat", val user: String = "You", val assistant: String = "Assistant")

object ChatExports {
    fun write(
        destination: OutputStream,
        backup: ChatBackup,
        format: ChatExportFormat,
        markdownLabels: MarkdownExportLabels = MarkdownExportLabels(),
    ) {
        when (format) {
            ChatExportFormat.Backup -> ChatBackups.write(destination, backup)
            ChatExportFormat.SillyTavern -> writeSillyTavern(destination, backup)
            ChatExportFormat.Markdown -> writeMarkdown(destination, backup, markdownLabels)
            ChatExportFormat.OriginalCard -> destination.write(requireNotNull(backup.originalCard))
        }
    }

    fun markdownFilename(title: String): String {
        val name = cleanConversationTitle(title).map {
            if (it in "\\/:*?\"<>|" || it.isISOControl()) '_' else it
        }.joinToString("").trim('.', ' ')
        return name.ifBlank { "nicecard-conversation" } + ".md"
    }

    private fun writeMarkdown(destination: OutputStream, backup: ChatBackup, labels: MarkdownExportLabels) {
        require(backup.turns.isNotEmpty())
        val title = backup.title.orEmpty().ifBlank { labels.title }
        val assistant = backup.originalCard?.let { CharacterCards.read(it).name }.orEmpty().ifBlank { labels.assistant }
        val user = backup.userName.ifBlank { labels.user }
        destination.bufferedWriter(Charsets.UTF_8).use { writer ->
            writer.append("# ").append(title.markdownLabel()).appendLine()
            for (turn in backup.turns) {
                val speaker = turn.speakerName ?: if (turn.role == "user") user else assistant
                writer.appendLine().append("**").append(speaker.markdownLabel()).append("**").appendLine().appendLine()
                // Quoting each turn keeps an unclosed code fence inside its own message.
                for (line in turn.content.lineSequence()) {
                    writer.append('>')
                    if (line.isNotEmpty()) writer.append(' ').append(line)
                    writer.appendLine()
                }
            }
        }
    }

    private fun String.markdownLabel(): String = buildString {
        for (character in this@markdownLabel.lineSequence().joinToString(" ").trim()) {
            if (character in "\\*_[]`~<>&#") append('\\')
            append(character)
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
                    .put("extra", sillyTavernExtra(turn.speakerName))
                val replies = backup.versionsAt(index)
                if (replies.isNotEmpty()) {
                    message.put("swipes", JSONArray(replies.map { it.content }))
                    message.put("swipe_id", replies.indexOfFirst { it.content == turn.content })
                    message.put("swipe_info", JSONArray(replies.map { JSONObject().put("extra", sillyTavernExtra(it.speakerName)) }))
                }
                writer.append(message.toString()).append('\n')
            }
        }
    }

    private fun sillyTavernExtra(speakerName: String?): JSONObject =
        JSONObject().put(SILLY_TAVERN_SPEAKER_KEY, speakerName)
}
