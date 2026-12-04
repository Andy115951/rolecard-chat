package app.nicecard.tavern

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.FilterInputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class LibraryChat(val updatedAt: Long, val archived: Boolean, val pinned: Boolean = false)

object ChatLibrary {
    private const val FORMAT = "nicecard-library"
    private const val INDEX = "library.json"
    private const val MAX_INDEX_BYTES = 1024 * 1024
    private const val MAX_CHATS = 10_000
    private const val MAX_CHAT_ZIP_BYTES = 30 * 1024 * 1024
    // Local ZIP header, filename and extra field.
    private const val ZIP_HEADER_BYTES = 30 + 2 * 65_535

    fun matches(input: BufferedInputStream): Boolean {
        input.mark(ZIP_HEADER_BYTES)
        return try {
            ZipInputStream(object : FilterInputStream(input) {
                override fun close() = Unit
            }).use { it.nextEntry?.name == INDEX }
        } finally {
            input.reset()
        }
    }

    suspend fun write(destination: OutputStream, chats: List<LibraryChat>, backupAt: suspend (Int) -> ChatBackup) {
        ZipOutputStream(destination).use { zip ->
            require(chats.size in 1..MAX_CHATS)
            val entries = JSONArray()
            chats.forEach { chat ->
                require(chat.updatedAt >= 0)
                val entry = JSONObject().put("updatedAt", chat.updatedAt).put("archived", chat.archived)
                if (chat.pinned) entry.put("pinned", true)
                entries.put(entry)
            }
            val index = JSONObject().put("format", FORMAT).put("version", 1).put("chats", entries)
            zip.putNextEntry(ZipEntry(INDEX))
            zip.write(index.toString().encodeToByteArray())
            zip.closeEntry()

            // Each conversation already uses the single-chat ZIP format and compression.
            zip.setLevel(Deflater.NO_COMPRESSION)
            val entryOutput = object : OutputStream() {
                override fun write(value: Int) = zip.write(value)
                override fun write(bytes: ByteArray, offset: Int, length: Int) = zip.write(bytes, offset, length)
            }
            for (position in chats.indices) {
                zip.putNextEntry(ZipEntry(chatEntry(position)))
                ChatBackups.write(entryOutput, backupAt(position))
                zip.closeEntry()
            }
        }
    }

    // The caller commits the restored conversations only after this returns successfully.
    suspend fun read(source: InputStream, restore: suspend (LibraryChat, ChatBackup) -> Unit): Int =
        ZipInputStream(source).use { zip ->
            require(zip.nextEntry?.name == INDEX)
            val index = JSONObject(zip.readBounded(MAX_INDEX_BYTES).decodeToString(throwOnInvalidSequence = true))
            require(index.get("format") == FORMAT && index.get("version") == 1)
            val chats = index.getJSONArray("chats")
            require(chats.length() in 1..MAX_CHATS)
            val buffer = ByteArray(8192)
            repeat(chats.length()) { position ->
                val metadata = chats.getJSONObject(position)
                val timestamp = metadata.getLong("updatedAt")
                require(timestamp >= 0)
                val pinned = if (metadata.has("pinned")) metadata.get("pinned") as Boolean else false
                val chat = LibraryChat(timestamp, metadata.get("archived") as Boolean, pinned)
                val entry = requireNotNull(zip.nextEntry)
                require(entry.name == chatEntry(position) && entry.size in -1L..MAX_CHAT_ZIP_BYTES.toLong())
                val input = ChatEntryInput(zip)
                val backup = ChatBackups.read(input)
                // The inner ZIP reader can stop at its central directory. Read the
                // rest of the outer entry to enforce the limit and check its CRC.
                while (input.read(buffer) != -1) Unit
                restore(chat, backup)
            }
            require(zip.nextEntry == null)
            chats.length()
        }

    private fun chatEntry(position: Int): String = "chats/" + (position + 1) + ".zip"

    private class ChatEntryInput(private val zip: ZipInputStream) : InputStream() {
        private var remaining = MAX_CHAT_ZIP_BYTES

        override fun read(): Int = zip.read().also { if (it >= 0) consume(1) }

        override fun read(bytes: ByteArray, offset: Int, length: Int): Int =
            zip.read(bytes, offset, length).also { if (it > 0) consume(it) }

        private fun consume(size: Int) {
            require(size <= remaining)
            remaining -= size
        }
    }
}
