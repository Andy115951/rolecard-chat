package app.nicecard.tavern

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStream
import java.security.MessageDigest
import java.time.Instant
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.coroutines.CoroutineContext

data class ChatboxExportOptions(
    val includeVersions: Boolean = true,
    val includeExcluded: Boolean = false,
)

/** A conversations-only Chatbox V2 ZIP. Each export has its own identities, even after a round trip. */
object ChatboxExport {
    private const val MANIFEST_LIMIT = 32 * 1024 * 1024
    private const val SESSION_LIMIT = 128 * 1024 * 1024
    private const val ITEM_LIMIT = 50_000
    private const val ZIP_ENTRY_LIMIT = 65_534

    suspend fun write(
        destination: OutputStream,
        chats: List<LibraryChat>,
        options: ChatboxExportOptions,
        fallbackTitle: String,
        backupAt: suspend (Int) -> ChatBackup,
    ) {
        require(chats.size in 1..ITEM_LIMIT)
        val context = currentCoroutineContext()
        ZipOutputStream(destination.buffered().withArchiveLimit()).use { zip ->
            val archive = Archive(zip, context)
            for ((position, chat) in chats.withIndex()) {
                context.ensureActive()
                archive.add(chat, backupAt(position), options, fallbackTitle)
            }
            context.ensureActive()
            archive.finish()
        }
    }

    private class Archive(private val zip: ZipOutputStream, private val context: CoroutineContext) {
        private val exportedAt = Instant.now()
        // Retain compact UTF-8 descriptors, not a second object graph of every exported chat.
        private val sessions = mutableListOf<ByteArray>()
        private val resources = mutableListOf<ByteArray>()
        private var descriptorBytes = 0
        private var uncompressed = 0L

        private fun record(index: MutableList<ByteArray>, descriptor: JSONObject) {
            // Chatbox enforces a combined entry budget, including manifest.json.
            require(sessions.size + resources.size + 2 <= ZIP_ENTRY_LIMIT)
            val bytes = descriptor.toString().encodeToByteArray()
            descriptorBytes += bytes.size
            require(descriptorBytes <= MANIFEST_LIMIT)
            index.add(bytes)
        }

        fun add(chat: LibraryChat, backup: ChatBackup, options: ChatboxExportOptions, fallbackTitle: String) {
            val sessionId = newId()
            val time = chat.updatedAt.takeIf { it > 0 } ?: exportedAt.toEpochMilli()
            val title = backup.title.orEmpty().ifBlank { fallbackTitle }
            fun header() = JSONObject().put("id", sessionId).put("name", title).put("type", "chat")
                .put("starred", chat.pinned).apply { if (chat.archived) put("archivedAt", time) }

            val keys = linkedMapOf<ChatImage, String>()
            val session = entry("sessions/$sessionId/session.json", time, SESSION_LIMIT) {
                writeSession(header(), backup, time, options, keys)
            }
            val resourceIds = JSONArray()
            for ((image, key) in keys) {
                context.ensureActive()
                val index = resources.size
                require(index < ITEM_LIMIT)
                val id = "resource-" + (index + 1).toString().padStart(6, '0')
                val path = "resources/" + index.toString().padStart(6, '0') + ".jpg"
                val resource = entry(path, time, MAX_CHAT_IMAGE_BYTES) { write(image.jpeg()) }
                record(
                    resources,
                    resource.put("id", id).put("originalStorageKeys", JSONArray().put(key))
                        .put("sessionIds", JSONArray().put(sessionId)).put("scope", "session")
                        .put("encoding", "data-url-base64").put("mimeType", ChatImage.MIME_TYPE).put("kind", "image"),
                )
                resourceIds.put(id)
            }
            val meta = header().put("sortOrder", time).put("createdAt", time).put("hasPausedToolCall", false)
            record(sessions, session.put("id", sessionId).put("meta", meta).put("resourceIds", resourceIds))
        }

        private fun Entry.writeSession(
            header: JSONObject,
            backup: ChatBackup,
            time: Long,
            options: ChatboxExportOptions,
            keys: MutableMap<ChatImage, String>,
        ) {
            val character = backup.originalCard?.let { CharacterCards.read(it).name }
            val player = backup.userName.takeIf { it.isNotBlank() }
            fun message(role: String, text: String, speaker: String?, images: List<ChatImage> = emptyList()): JSONObject {
                require(role == "user" || role == "assistant")
                val parts = JSONArray()
                if (text.isNotEmpty() || images.isEmpty()) parts.put(JSONObject().put("type", "text").put("text", text))
                for (image in images) {
                    val key = keys.getOrPut(image) { "picture:" + newId() }
                    parts.put(JSONObject().put("type", "image").put("storageKey", key))
                }
                return JSONObject().put("id", newId()).put("role", role).put("contentParts", parts)
                    .put("name", speaker ?: if (role == "user") player else character)
            }

            // Keep only branch references while streaming the selected path. Message bodies can be large.
            val forks = linkedMapOf<String, Int>()
            val threads = JSONArray()
            var previous: String? = null
            text(header.put("settings", JSONObject()).toString().dropLast(1))
            text(",\"messages\":[")
            for ((index, turn) in backup.turns.withIndex()) {
                context.ensureActive()
                if (turn.excludedFromContext && !options.includeExcluded) continue
                if (options.includeVersions && backup.alternatives[index].orEmpty().size > 1) {
                    if (previous != null) {
                        forks[previous] = index
                    } else {
                        // Chatbox forks require a parent. Preserve alternate openings as history threads.
                        for ((number, reply) in backup.versionsAt(index).withIndex()) {
                            if (reply.content == turn.content) continue
                            val alternate = message("assistant", reply.content, reply.speakerName)
                            threads.put(
                                JSONObject().put("id", newId()).put("name", "#${number + 1}").put("createdAt", time)
                                    .put("messages", JSONArray().put(alternate)),
                            )
                        }
                    }
                }
                val active = message(turn.role, turn.content, turn.speakerName, turn.images)
                if (previous != null) text(",")
                text(active.toString())
                previous = active.getString("id")
            }
            text("]")
            if (threads.length() > 0) text(",\"threads\":$threads")
            if (forks.isNotEmpty()) {
                text(",\"messageForksHash\":{")
                for ((number, fork) in forks.entries.withIndex()) {
                    context.ensureActive()
                    val versions = backup.versionsAt(fork.value)
                    val current = versions.indexOfFirst { it.content == backup.turns[fork.value].content }
                    require(current >= 0)
                    if (number != 0) text(",")
                    text(JSONObject.quote(fork.key))
                    text(":{\"position\":$current,\"createdAt\":$time,\"lists\":[")
                    for ((position, reply) in versions.withIndex()) {
                        // The selected list is empty in V2. Its messages already appear in the main path.
                        val messages = JSONArray()
                        if (position != current) messages.put(message("assistant", reply.content, reply.speakerName))
                        if (position != 0) text(",")
                        text(JSONObject().put("id", newId()).put("messages", messages).toString())
                    }
                    text("]}")
                }
                text("}")
            }
            text("}")
        }

        private fun entry(path: String, modified: Long, limit: Int, content: Entry.() -> Unit): JSONObject {
            zip.putNextEntry(ZipEntry(path).apply { time = modified })
            val entry = Entry(limit)
            entry.content()
            zip.closeEntry()
            return entry.descriptor(path)
        }

        private inner class Entry(private val limit: Int) {
            private val digest = MessageDigest.getInstance("SHA-256")
            private var size = 0

            fun text(value: String) = write(value.encodeToByteArray())

            fun write(bytes: ByteArray) {
                require(bytes.size <= limit - size)
                size += bytes.size
                uncompressed += bytes.size
                require(uncompressed <= MAX_EXTERNAL_ARCHIVE_BYTES)
                zip.write(bytes)
                digest.update(bytes)
            }

            fun descriptors(items: List<ByteArray>) {
                text("[")
                for ((index, bytes) in items.withIndex()) {
                    context.ensureActive()
                    if (index > 0) text(",")
                    write(bytes)
                }
                text("]")
            }

            fun descriptor(path: String): JSONObject = JSONObject().put("path", path).put("size", size).put(
                "checksum", JSONObject().put("algorithm", "sha256").put("value", digest.digest().toHexString()),
            )
        }

        fun finish() {
            val stats = JSONObject().put("sessionCount", sessions.size).put("resourceCount", resources.size)
                .put("deduplicatedResourceCount", 0).put("warningCount", 0)
            val application = JSONObject().put("name", "Chatbox").put("version", "RoleCard Tavern").put("platform", "unknown")
            val manifest = JSONObject().put("format", "chatbox-backup").put("formatVersion", 2)
                .put("exportedAt", exportedAt.toString()).put("application", application)
                .put("exportItems", JSONArray().put("conversations")).put("data", JSONObject())
                .put("warnings", JSONArray()).put("stats", stats)
            entry("manifest.json", exportedAt.toEpochMilli(), MANIFEST_LIMIT) {
                text(manifest.toString().dropLast(1))
                text(",\"sessions\":")
                descriptors(sessions)
                text(",\"resources\":")
                descriptors(resources)
                text("}")
            }
        }
    }

    private fun newId(): String = UUID.randomUUID().toString()
}
