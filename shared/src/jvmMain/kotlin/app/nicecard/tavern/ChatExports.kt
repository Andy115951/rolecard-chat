package app.nicecard.tavern

import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStream

internal const val SILLY_TAVERN_SPEAKER_KEY = "nicecard_speaker_name"
internal const val SILLY_TAVERN_MEMORY_KEY = "memory"
private const val SILLY_TAVERN_GROUP_HEADER_NAME = "unused"

enum class ChatExportFormat { Backup, SillyTavern, SillyTavernGroup, Markdown, Html, OriginalCard }

data class SillyTavernExportOptions(
    val includeMemory: Boolean = false,
    val includeAuthorNote: Boolean = false,
    val includePromptOverrides: Boolean = false,
)

data class TranscriptExportLabels(
    val title: String = "Chat",
    val user: String = "You",
    val assistant: String = "Assistant",
    val image: String = "Image attached",
    val language: String = "en",
)

internal class TranscriptNames(backup: ChatBackup, labels: TranscriptExportLabels) {
    val title = backup.title.orEmpty().ifBlank { labels.title }
    private val assistant = backup.originalCard?.let { CharacterCards.read(it).name }.orEmpty().ifBlank { labels.assistant }
    private val user = backup.userName.ifBlank { labels.user }

    fun speaker(turn: ChatTurn): String = turn.speakerName ?: if (turn.role == "user") user else assistant
}

object ChatExports {
    fun write(
        destination: OutputStream,
        backup: ChatBackup,
        format: ChatExportFormat,
        labels: TranscriptExportLabels = TranscriptExportLabels(),
        includeSillyTavernMemory: Boolean = false,
        includeSillyTavernAuthorNote: Boolean = false,
        includeSillyTavernPromptOverrides: Boolean = false,
    ) {
        when (format) {
            ChatExportFormat.Backup -> ChatBackups.write(destination, backup)
            ChatExportFormat.SillyTavern, ChatExportFormat.SillyTavernGroup -> writeSillyTavern(
                destination, backup, group = format == ChatExportFormat.SillyTavernGroup, includeMemory = includeSillyTavernMemory,
                includeAuthorNote = includeSillyTavernAuthorNote,
                includePromptOverrides = includeSillyTavernPromptOverrides,
            )
            ChatExportFormat.Markdown -> writeMarkdown(destination, backup, labels)
            ChatExportFormat.Html -> ChatHtmlExport.write(destination, backup, labels)
            ChatExportFormat.OriginalCard -> destination.write(requireNotNull(backup.originalCard))
        }
    }

    fun markdownFilename(title: String): String = transcriptFilename(title, "md")

    fun htmlFilename(title: String): String = transcriptFilename(title, "html")

    private fun transcriptFilename(title: String, extension: String): String {
        val name = cleanConversationTitle(title).map {
            if (it in "\\/:*?\"<>|" || it.isISOControl()) '_' else it
        }.joinToString("").trim('.', ' ')
        return name.ifBlank { "nicecard-conversation" } + "." + extension
    }

    private fun writeMarkdown(destination: OutputStream, backup: ChatBackup, labels: TranscriptExportLabels) {
        require(backup.turns.isNotEmpty())
        val names = TranscriptNames(backup, labels)
        destination.bufferedWriter(Charsets.UTF_8).use { writer ->
            writer.append("# ").append(names.title.markdownLabel()).appendLine()
            for (turn in backup.turns) {
                val speaker = names.speaker(turn)
                writer.appendLine().append("**").append(speaker.markdownLabel()).append("**").appendLine().appendLine()
                if (turn.images.isNotEmpty()) writer.append("> [").append(labels.image).appendLine("]")
                if (turn.content.isEmpty() && turn.images.isNotEmpty()) continue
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

    private fun writeSillyTavern(
        destination: OutputStream,
        backup: ChatBackup,
        group: Boolean,
        includeMemory: Boolean,
        includeAuthorNote: Boolean,
        includePromptOverrides: Boolean,
    ) {
        require(backup.turns.isNotEmpty())
        val card = backup.originalCard?.let(CharacterCards::read)
        val characterName = (if (group) card?.name else card?.chatName) ?: "Assistant"
        val userName = backup.userName.ifBlank { DEFAULT_USER_NAME }
        val summary = backup.memory.takeIf { includeMemory && it.isNotBlank() }
        val summaryIndex = (backup.turns.lastIndex - 1).coerceAtLeast(0)
        // Group settings and card filenames are assigned by the destination tavern.
        val metadata = backup.authorNote?.takeIf { includeAuthorNote }?.toSillyTavernMetadata() ?: JSONObject()
        if (includePromptOverrides) metadata.withPromptOverrides(backup.promptOverrides)
        val header = JSONObject()
            .put("user_name", if (group) SILLY_TAVERN_GROUP_HEADER_NAME else userName)
            .put("character_name", if (group) SILLY_TAVERN_GROUP_HEADER_NAME else characterName)
            .put("chat_metadata", metadata)
        destination.bufferedWriter(Charsets.UTF_8).use { writer ->
            writer.append(header.toString()).append('\n')
            backup.turns.forEachIndexed { index, turn ->
                val isUser = turn.role == "user"
                val defaultName = if (isUser) userName else characterName
                val speaker = if (group) turn.speakerName ?: defaultName else turn.speakerName
                val messageSummary = summary.takeIf { index == summaryIndex }
                val message = JSONObject()
                    .put("name", if (group) speaker else defaultName)
                    .put("is_user", isUser)
                    .put("is_system", turn.excludedFromContext)
                    .put("mes", turn.content.ifEmpty { if (turn.images.isEmpty()) "" else "[Image attached]" })
                    .put("extra", sillyTavernExtra(speaker, messageSummary))
                val replies = backup.versionsAt(index)
                if (replies.isNotEmpty()) {
                    message.put("swipes", JSONArray(replies.map { it.content }))
                    message.put("swipe_id", replies.indexOfFirst { it.content == turn.content })
                    val swipeInfo = replies.map { reply ->
                        val name = if (group) reply.speakerName ?: defaultName else reply.speakerName
                        JSONObject().put("extra", sillyTavernExtra(name, messageSummary.takeIf { reply.content == turn.content }))
                    }
                    message.put("swipe_info", JSONArray(swipeInfo))
                }
                writer.append(message.toString()).append('\n')
            }
        }
    }

    private fun sillyTavernExtra(speakerName: String?, summary: String?): JSONObject =
        JSONObject().put(SILLY_TAVERN_SPEAKER_KEY, speakerName).put(SILLY_TAVERN_MEMORY_KEY, summary)
}
