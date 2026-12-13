package app.nicecard.tavern

import com.google.crypto.tink.InsecureSecretKeyAccess
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.StreamingAead
import com.google.crypto.tink.TinkProtoKeysetFormat
import com.google.crypto.tink.streamingaead.PredefinedStreamingAeadParameters
import com.google.crypto.tink.streamingaead.StreamingAeadConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import java.nio.channels.Channels
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.security.DigestInputStream
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlin.io.encoding.Base64

const val LOCAL_BACKUP_RETENTION = 5
const val LOCAL_BACKUP_INTERVAL_MS = 24 * 60 * 60 * 1000L

data class LocalBackupVersion(val id: String, val createdAt: Long) {
    fun portableFilename(subset: LibraryExportSubset? = null): String {
        val time = Instant.ofEpochMilli(createdAt).atZone(ZoneId.systemDefault())
        val stamp = time.format(DateTimeFormatter.ofPattern("uuuu-MM-dd-HHmmss", Locale.ROOT))
        val suffix = when (subset) {
            is LibraryExportSubset.Chats -> "-chats"
            is LibraryExportSubset.Items -> "-items"
            null -> ""
        }
        return "rolecard-backup-$stamp$suffix.zip"
    }
}

enum class LocalBackupResult { Unchanged, Saved, Empty, Failed }

data class LocalBackupState(
    val enabled: Boolean = false,
    val versions: List<LocalBackupVersion> = emptyList(),
    val ready: Boolean = false,
    val writing: Boolean = false,
    val result: LocalBackupResult = LocalBackupResult.Unchanged,
)

private object BackupEncryption {
    private val configuration by lazy {
        StreamingAeadConfig.register()
        RegistryConfiguration.get()
    }

    fun newKey(): ByteArray {
        val config = configuration
        val handle = KeysetHandle.generateNew(PredefinedStreamingAeadParameters.AES128_GCM_HKDF_1MB, config)
        return TinkProtoKeysetFormat.serializeKeyset(handle, InsecureSecretKeyAccess.get(), config)
    }

    fun fromKey(bytes: ByteArray): StreamingAead = try {
        TinkProtoKeysetFormat.parseKeyset(bytes, InsecureSecretKeyAccess.get(), configuration)
            .getPrimitive(configuration, StreamingAead::class.java)
    } finally {
        bytes.fill(0)
    }
}

/** App-owned versions. The key provider must protect the key before returning a fresh copy. */
class LocalBackups(
    private val directory: Path,
    private val key: (create: (() -> ByteArray)?) -> ByteArray,
    private val now: () -> Long = System::currentTimeMillis,
    private val writeLibrary: suspend (OutputStream) -> Boolean,
) {
    private val operation = Mutex()
    private val enabledFile = directory.resolve("enabled")
    private val updates = MutableStateFlow(LocalBackupState())
    val state = updates.asStateFlow()

    suspend fun refresh() = withContext(Dispatchers.IO) {
        operation.withLock { updateState() }
    }

    suspend fun setEnabled(enabled: Boolean) = withContext(Dispatchers.IO) {
        operation.withLock {
            if (enabled) {
                Files.createDirectories(directory)
                if (!Files.exists(enabledFile)) Files.createFile(enabledFile)
            } else {
                Files.deleteIfExists(enabledFile)
            }
            updateState(LocalBackupResult.Unchanged)
        }
    }

    suspend fun create(force: Boolean = false): LocalBackupResult = withContext(Dispatchers.IO) {
        operation.withLock {
            val current = updateState()
            val timestamp = now().coerceAtLeast(0)
            val elapsed = current.versions.firstOrNull()?.let { timestamp - it.createdAt }
            if (!force && (!current.enabled || elapsed != null && elapsed in 0 until LOCAL_BACKUP_INTERVAL_MS)) {
                return@withLock LocalBackupResult.Unchanged
            }
            updates.value = current.copy(writing = true, result = LocalBackupResult.Unchanged)
            val result = try {
                discardAbandonedWrites(timestamp)
                val id = "$timestamp-${UUID.randomUUID()}"
                val version = LocalBackupVersion(id, timestamp)
                val generate = if (current.versions.isEmpty()) BackupEncryption::newKey else null
                val crypto = BackupEncryption.fromKey(key(generate))
                if (writeVersion(version, crypto)) {
                    versions().drop(LOCAL_BACKUP_RETENTION).forEach { Files.deleteIfExists(fileFor(it)) }
                    LocalBackupResult.Saved
                } else LocalBackupResult.Empty
            } catch (cancelled: CancellationException) {
                updateState()
                throw cancelled
            } catch (_: Exception) {
                LocalBackupResult.Failed
            }
            updateState(result)
            result
        }
    }

    fun open(version: LocalBackupVersion): InputStream {
        val crypto = BackupEncryption.fromKey(key(null))
        val input = Files.newInputStream(fileFor(version))
        return try {
            crypto.newDecryptingStream(input, associatedData(version))
        } catch (failure: Exception) {
            input.close()
            throw failure
        }
    }

    suspend fun exportPortableZip(version: LocalBackupVersion, write: suspend (InputStream) -> Unit) = withContext(Dispatchers.IO) {
        operation.withLock {
            verifyPortableSource(version)
            ensureActive()
            open(version).use { write(it) }
        }
    }

    suspend fun exportPortableSelection(
        version: LocalBackupVersion,
        subset: LibraryExportSubset,
        write: suspend (suspend (OutputStream) -> Unit) -> Unit,
    ) = withContext(Dispatchers.IO) {
        operation.withLock {
            verifyPortableSource(version, subset.sourceHash)
            ensureActive()
            write { destination -> open(version).use { ChatLibrary.writeSelected(it, destination, subset) } }
        }
    }

    private suspend fun verifyPortableSource(version: LocalBackupVersion, expectedHash: String? = null) {
        // Authenticate the entire historical version before opening the user's destination.
        val digest = expectedHash?.let { MessageDigest.getInstance("SHA-256") }
        val context = currentCoroutineContext()
        open(version).use { raw ->
            val source = digest?.let { DigestInputStream(raw, it) } ?: raw
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (source.read(buffer) != -1) context.ensureActive()
        }
        if (digest != null && Base64.encode(digest.digest()) != expectedHash) throw LibraryRestoreSourceChanged()
    }

    private suspend fun writeVersion(version: LocalBackupVersion, crypto: StreamingAead): Boolean {
        Files.createDirectories(directory)
        val staged = Files.createTempFile(directory, ".backup-", ".tmp")
        try {
            val written = FileChannel.open(staged, StandardOpenOption.WRITE).use { channel ->
                val destination = Channels.newOutputStream(channel)
                val sink = NonClosingOutput(destination)
                val saved = crypto.newEncryptingStream(sink, associatedData(version)).use { encrypted ->
                    writeLibrary(NonClosingOutput(encrypted))
                }
                if (saved) channel.force(true)
                saved
            }
            if (!written) return false
            currentCoroutineContext().ensureActive()
            Files.move(staged, fileFor(version), StandardCopyOption.ATOMIC_MOVE)
            return true
        } finally {
            Files.deleteIfExists(staged)
        }
    }

    private fun updateState(result: LocalBackupResult = updates.value.result): LocalBackupState =
        LocalBackupState(Files.isRegularFile(enabledFile), versions(), ready = true, result = result)
            .also { updates.value = it }

    private fun discardAbandonedWrites(timestamp: Long) {
        if (!Files.isDirectory(directory)) return
        Files.newDirectoryStream(directory, ".backup-*.tmp").use { entries ->
            entries.filter { Files.getLastModifiedTime(it).toMillis() < timestamp - LOCAL_BACKUP_INTERVAL_MS }
                .forEach { Files.deleteIfExists(it) }
        }
    }

    private fun versions(): List<LocalBackupVersion> {
        if (!Files.isDirectory(directory)) return emptyList()
        return Files.newDirectoryStream(directory, "*.rcbackup").use { entries ->
            entries.mapNotNull { path ->
                val id = path.fileName.toString().removeSuffix(".rcbackup")
                if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) return@mapNotNull null
                versionFromId(id)
            }.sortedWith(compareByDescending<LocalBackupVersion> { it.createdAt }.thenByDescending { it.id })
        }
    }

    private fun fileFor(version: LocalBackupVersion): Path {
        require(versionFromId(version.id) == version)
        return directory.resolve("${version.id}.rcbackup")
    }

    private fun associatedData(version: LocalBackupVersion) = "rolecard-local-backup-v1/${version.id}".encodeToByteArray()

    private fun versionFromId(id: String): LocalBackupVersion? {
        val match = VERSION_ID.matchEntire(id) ?: return null
        return match.groupValues[1].toLongOrNull()?.let { LocalBackupVersion(id, it) }
    }

    private class NonClosingOutput(private val destination: OutputStream) : OutputStream() {
        override fun write(value: Int) = destination.write(value)
        override fun write(bytes: ByteArray, offset: Int, length: Int) = destination.write(bytes, offset, length)
        override fun flush() = destination.flush()
    }

    private companion object {
        val VERSION_ID = Regex("""([0-9]{1,19})-[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}""")
    }
}
