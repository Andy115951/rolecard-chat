package app.nicecard.tavern

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.time.Instant
import java.time.format.DateTimeParseException
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

internal object ChatboxBackup {
    private const val MAX_MANIFEST_BYTES = 8 * 1024 * 1024
    private const val MAX_SESSION_BYTES = 32 * 1024 * 1024
    private const val MAX_SESSION_ROWS = 50_000
    private const val MAX_CHATS = 10_000
    private const val MAX_TOTAL_TRANSCRIPT_BYTES = 128L * 1024 * 1024
    // Leave room in the RoleCard archive for JSON metadata beyond the messages.
    private const val MAX_CHAT_TRANSCRIPT_BYTES = 15 * 1024 * 1024
    private val sessionJson = Regex("""sessions/(?:[^/\\]+/)?[^/\\]+\.json""")
    private val sessionRows = Regex("""sessions/[^/\\]+\.jsonl""")

    suspend fun prepare(source: File, cache: File?): PreparedChatMigration? = ZipFile(source).use { zip ->
        val manifestEntry = zip.getEntry("manifest.json") ?: return null
        val manifest = try {
            JSONObject(zip.readText(manifestEntry, MAX_MANIFEST_BYTES))
        } catch (_: JSONException) {
            return null
        } catch (_: IOException) {
            return null
        } catch (_: IllegalArgumentException) {
            return null
        }
        if (manifest.optString("format") != "chatbox-backup") return null
        require(source.length() <= MAX_EXTERNAL_ARCHIVE_BYTES)
        val version = manifest.getInt("formatVersion")
        val entries = when (version) {
            2 -> manifest.optJSONArray("sessions").objects().map { it.getString("path") }.toList()
            3 -> {
                require(manifest.optString("layout") == "rows")
                zip.entries().asSequence().filter { !it.isDirectory && sessionRows.matches(it.name) }
                    .map(ZipEntry::getName).take(MAX_CHATS + 1).toList()
            }
            else -> error("Unsupported Chatbox backup version")
        }
        require(entries.isNotEmpty() && entries.size <= MAX_CHATS && entries.distinct().size == entries.size)
        val format = if (version == 2) sessionJson else sessionRows
        require(entries.all { path -> format.matches(path) && path.split('/').none { it == "." || it == ".." } })
        require(entries.sumOf { zip.getEntry(it)?.size?.coerceAtLeast(0) ?: 0 } <= MAX_EXTERNAL_ARCHIVE_BYTES)
        val context = currentCoroutineContext()
        val chats = mutableListOf<ImportedChat>()
        var transcriptBytes = 0L
        var skipped = 0
        for (path in entries) {
            context.ensureActive()
            val imported = decodeOrNull {
                val entry = requireNotNull(zip.getEntry(path))
                val text = zip.readText(entry, MAX_SESSION_BYTES)
                val updatedAt = entry.time.coerceAtLeast(0)
                if (version == 2) readV2(JSONObject(text), updatedAt)
                else readV3(text, updatedAt, context::ensureActive)
            }
            if (imported.isNullOrEmpty()) {
                skipped++
                continue
            }
            transcriptBytes += imported.sumOf { it.bytes }
            require(chats.size + imported.size <= MAX_CHATS && transcriptBytes <= MAX_TOTAL_TRANSCRIPT_BYTES)
            chats += imported
        }
        require(chats.isNotEmpty())
        val output = if (cache == null) Files.createTempFile("chatbox-import-", ".zip").toFile().apply { deleteOnExit() }
        else File.createTempFile("chatbox-import-", ".zip", cache)
        var finished = false
        try {
            output.outputStream().withArchiveLimit().use { destination ->
                ChatLibrary.write(destination, chats.map { it.record }) { position ->
                    context.ensureActive()
                    chats[position].backup
                }
            }
            val overview = output.inputStream().use(ChatLibrary::readOverview)
            PreparedChatMigration(output, overview, skipped, source = ChatMigrationSource.Chatbox).also { finished = true }
        } finally {
            if (!finished) output.delete()
        }
    }

    private fun readV2(session: JSONObject, updatedAt: Long): List<ImportedChat> = buildList {
        val title = session.optString("name").ifBlank { "Chatbox" }
        val messages = session.optJSONArray("messages").objects()
        addAll(makeChats(session, title, session.optString("threadName"), messages, updatedAt))
        for (thread in session.optJSONArray("threads").objects()) {
            addAll(makeChats(
                session, title, thread.optString("name"), thread.optJSONArray("messages").objects(),
                timestamp(thread.opt("createdAt")) ?: updatedAt,
            ))
        }
    }

    private data class Node(
        val threadId: String,
        val next: String?,
        val timestamp: Long?,
        val turn: ChatTurn?,
    )

    private fun readV3(text: String, updatedAt: Long, checkCancelled: () -> Unit): List<ImportedChat> {
        var session: JSONObject? = null
        val threads = mutableListOf<JSONObject>()
        val nodes = mutableMapOf<String, Node>()
        for ((index, line) in text.lineSequence().filter(String::isNotBlank).withIndex()) {
            require(index < MAX_SESSION_ROWS)
            checkCancelled()
            val row = JSONObject(line)
            when (row.optString("type")) {
                "session" -> {
                    require(session == null)
                    session = row.getJSONObject("session")
                }
                "thread" -> threads += row.getJSONObject("thread")
                "message" -> {
                    val node = row.getJSONObject("message")
                    val payload = node.optJSONObject("message")
                    val id = node.getString("messageId")
                    require(id.isNotEmpty() && id !in nodes)
                    nodes[id] = Node(
                        node.getString("threadId"),
                        (node.opt("activeChildId") as? String)?.takeIf(String::isNotEmpty),
                        timestamp(payload?.opt("timestamp")) ?: timestamp(node.opt("createdAt")),
                        payload?.takeUnless { node.optString("kind") == "summary" }?.let(::readTurn),
                    )
                }
            }
        }
        val owner = requireNotNull(session)
        val title = owner.optString("name").ifBlank { "Chatbox" }
        return buildList {
            val seenThreads = mutableSetOf<String>()
            for (thread in threads) {
                val threadId = thread.getString("threadId")
                require(seenThreads.add(threadId))
                val visited = mutableSetOf<String>()
                var next = (thread.opt("rootMessageId") as? String)?.takeIf(String::isNotEmpty)
                var lastTime = timestamp(thread.opt("createdAt"))
                val turns = buildList {
                    while (next != null) {
                        checkCancelled()
                        val id = requireNotNull(next)
                        val node = requireNotNull(nodes[id])
                        require(node.threadId == threadId && visited.add(id))
                        node.timestamp?.let { lastTime = maxOf(lastTime ?: it, it) }
                        node.turn?.let(::add)
                        next = node.next
                    }
                }
                val name = chatTitle(title, thread.optString("name"))
                addAll(splitTranscript(owner, name, turns.asSequence(), lastTime ?: updatedAt))
            }
        }
    }

    private fun makeChats(
        session: JSONObject, title: String, threadName: String, messages: Sequence<JSONObject>, updatedAt: Long,
    ): List<ImportedChat> {
        var lastTime: Long? = null
        val turns = messages.mapNotNull { message ->
            timestamp(message.opt("timestamp"))?.let { lastTime = maxOf(lastTime ?: it, it) }
            readTurn(message)
        }
        return splitTranscript(session, chatTitle(title, threadName), turns, updatedAt)
            .map { chat -> chat.copy(record = chat.record.copy(updatedAt = lastTime ?: updatedAt)) }
    }

    private fun chatTitle(session: String, thread: String): String =
        cleanConversationTitle(if (thread.isBlank() || thread == session) session else "$session · $thread")

    private fun splitTranscript(
        session: JSONObject, title: String, transcript: Sequence<ChatTurn>, updatedAt: Long,
    ): List<ImportedChat> = buildList {
        val record = LibraryChat(updatedAt, archived = timestamp(session.opt("archivedAt")) != null, pinned = session.optBoolean("starred"))
        var turns = mutableListOf<ChatTurn>()
        var bytes = 0L
        fun savePart() {
            if (turns.isEmpty()) return
            val part = size + 1
            val partTitle = if (part == 1) title else cleanConversationTitle("$part · $title")
            add(ImportedChat(ChatBackup(originalCard = null, turns = turns, title = partTitle), record, bytes))
            turns = mutableListOf()
            bytes = 0
        }
        for (turn in transcript) {
            val encodedBytes = JSONObject.quote(turn.content).encodeToByteArray().size + 100L
            if (turns.size == ChatBackups.MAX_TURNS || bytes + encodedBytes > MAX_CHAT_TRANSCRIPT_BYTES) savePart()
            turns += turn
            bytes += encodedBytes
        }
        savePart()
    }

    private fun readTurn(message: JSONObject): ChatTurn? {
        val role = message.optString("role")
        if (role != "user" && role != "assistant") return null
        val parts = message.optJSONArray("contentParts")
        val text = if (parts == null) message.opt("content") as? String else {
            parts.objects().filter { it.optString("type") == "text" }
                .mapNotNull { it.opt("text") as? String }.joinToString("\n\n")
        }
        return text?.takeIf(String::isNotBlank)?.let {
            require(it.length <= ChatBackups.MAX_TURN_CHARS)
            ChatTurn(role, it)
        }
    }

    private fun timestamp(value: Any?): Long? = when (value) {
        is Number -> value.toLong().takeIf { it > 0 }
        is String -> try {
            Instant.parse(value).toEpochMilli().takeIf { it > 0 }
        } catch (_: DateTimeParseException) {
            null
        }
        else -> null
    }

    private fun JSONArray?.objects(): Sequence<JSONObject> = if (this == null) emptySequence() else
        (0 until length()).asSequence().map(::getJSONObject)

    private fun ZipFile.readText(entry: ZipEntry, limit: Int): String {
        require(entry.size in 1L..limit.toLong())
        return getInputStream(entry).use { it.readBounded(limit) }.decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF")
    }

    private inline fun <T> decodeOrNull(decode: () -> T): T? = try {
        decode()
    } catch (_: JSONException) {
        null
    } catch (_: IOException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    private data class ImportedChat(val backup: ChatBackup, val record: LibraryChat, val bytes: Long)
}
