package app.nicecard.tavern

import org.json.JSONObject
import org.json.JSONTokener
import java.io.InputStream

object ChatImports {
    private const val MAX_JSONL_BYTES = 8 * 1024 * 1024

    fun read(source: InputStream, filename: String?): ChatBackup = source.buffered().use { input ->
        input.mark(4)
        val zip = input.read() == 0x50 && input.read() == 0x4B &&
            input.read() == 0x03 && input.read() == 0x04
        input.reset()
        if (zip) ChatBackups.read(input) else readSillyTavern(input, filename)
    }

    fun readSillyTavern(source: InputStream, filename: String?, originalCard: ByteArray? = null): ChatBackup = source.use {
        val text = it.readBounded(MAX_JSONL_BYTES).decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF")
        val turns = mutableListOf<ChatTurn>()
        val alternatives = mutableMapOf<Int, List<String>>()
        var firstLine = true
        var assistantName: String? = null
        for (line in text.lineSequence()) {
            if (line.isBlank()) continue
            val parser = JSONTokener(line)
            val entry = parser.nextValue() as? JSONObject ?: error("Invalid JSONL record")
            require(parser.nextClean() == '\u0000')
            if (firstLine) {
                firstLine = false
                if (!entry.has("mes") && (entry.has("chat_metadata") ||
                        (entry.has("user_name") && entry.has("character_name")))
                ) continue
            }
            if (entry.optBoolean("is_system")) continue

            val user = entry.get("is_user") as? Boolean ?: error("Invalid message role")
            val body = entry.get("mes") as? String ?: error("Invalid message text")
            require(body.length <= ChatBackups.MAX_TURN_CHARS)
            if (body.isBlank()) continue
            require(turns.size < ChatBackups.MAX_TURNS)
            if (!user) {
                val name = (entry.opt("name") as? String)?.trim()?.ifBlank { null }
                if (name != null) {
                    require(assistantName == null || assistantName.equals(name, ignoreCase = true))
                    assistantName = name
                }
                val swipes = choices(entry, body)
                if (swipes.size > 1) alternatives[turns.size] = swipes
            }
            turns += ChatTurn(if (user) "user" else "assistant", body)
        }
        require(turns.isNotEmpty())
        val label = filename?.substringAfterLast('/')?.substringAfterLast('\\')
        val stem = if (label?.endsWith(".jsonl", ignoreCase = true) == true) label.dropLast(6) else label
        val title = stem?.let(::cleanConversationTitle)?.ifBlank { null }
        ChatBackup(originalCard, turns, alternatives, title).also(ChatBackups::validateImportedMessages)
    }

    private fun choices(entry: JSONObject, selected: String): List<String> {
        val swipes = entry.optJSONArray("swipes") ?: return emptyList()
        val selectedIndex = entry.optInt("swipe_id", -1)
        val replies = buildList {
            repeat(swipes.length()) { index ->
                val reply = if (index == selectedIndex) selected else swipes.opt(index) as? String
                if (!reply.isNullOrBlank()) {
                    require(reply.length <= ChatBackups.MAX_TURN_CHARS)
                    add(reply)
                }
            }
            if (selected !in this) add(selected)
        }
        return replies.distinct()
    }
}
