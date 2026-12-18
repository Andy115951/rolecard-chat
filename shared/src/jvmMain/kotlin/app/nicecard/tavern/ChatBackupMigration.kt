package app.nicecard.tavern

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.InputStream
import java.io.OutputStream

enum class ChatMigrationSource { SillyTavern, Chatbox }

data class PreparedChatMigration(
    val file: File,
    val overview: LibraryBackupOverview,
    val skippedFiles: Int,
    val importedImages: Int = 0,
    val skippedImages: Int = 0,
    val source: ChatMigrationSource = ChatMigrationSource.SillyTavern,
)

internal const val MAX_EXTERNAL_ARCHIVE_BYTES = 1024L * 1024 * 1024

object ChatBackupMigration {
    suspend fun prepare(
        source: InputStream,
        cache: File,
        encodeImage: ((ByteArray) -> ChatImage)? = null,
    ): PreparedChatMigration? = withArchiveSnapshot(source, cache) { prepare(it, cache, encodeImage) }

    suspend fun prepare(
        source: File,
        cache: File? = null,
        encodeImage: ((ByteArray) -> ChatImage)? = null,
    ): PreparedChatMigration? =
        ChatboxBackup.prepare(source, cache) ?: SillyTavernBackup.prepare(source, cache, encodeImage)
}

/** A document provider stream needs a private temporary copy for random access. */
internal suspend fun <T> withArchiveSnapshot(source: InputStream, cache: File, open: suspend (File) -> T): T {
    val snapshot = File.createTempFile("chat-import-source-", ".zip", cache)
    try {
        val context = currentCoroutineContext()
        snapshot.outputStream().withArchiveLimit().use { output ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                context.ensureActive()
                val count = source.read(buffer)
                if (count == -1) break
                output.write(buffer, 0, count)
            }
        }
        return open(snapshot)
    } finally {
        snapshot.delete()
    }
}

internal fun OutputStream.withArchiveLimit(): OutputStream = object : OutputStream() {
    private var remaining = MAX_EXTERNAL_ARCHIVE_BYTES

    override fun write(value: Int) {
        require(remaining > 0)
        remaining--
        this@withArchiveLimit.write(value)
    }

    override fun write(bytes: ByteArray, offset: Int, length: Int) {
        require(length <= remaining)
        remaining -= length
        this@withArchiveLimit.write(bytes, offset, length)
    }

    override fun flush() = this@withArchiveLimit.flush()
    override fun close() = this@withArchiveLimit.close()
}
