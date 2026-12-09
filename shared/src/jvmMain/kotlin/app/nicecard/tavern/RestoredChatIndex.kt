package app.nicecard.tavern

import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.attribute.FileTime
import java.util.UUID

private const val RESTORED_CHAT_IDS = "restored-chat-ids.txt"
private const val MAX_RESTORED_CHAT_INDEX_BYTES = 1_048_576

/** The lookup becomes visible when the restore batch is published. */
fun stageRestoredChatIds(batch: Path, ids: Collection<String>, publishedBatches: Iterable<Path>) {
    val index = batch.resolve(RESTORED_CHAT_IDS)
    Files.write(index, ids.joinToString("\n").encodeToByteArray())
    val previous = lastRestoreIndex(publishedBatches)?.timestamp ?: return
    if (Files.getLastModifiedTime(index) <= previous) {
        // Preserve restore order even when the device clock moves backwards.
        Files.setLastModifiedTime(index, FileTime.fromMillis(previous.toMillis() + 1))
    }
}

fun readLastRestoredChatIds(publishedBatches: Iterable<Path>): Set<String> {
    val index = lastRestoreIndex(publishedBatches)?.path ?: return emptySet()
    return runCatching {
        Files.newInputStream(index, LinkOption.NOFOLLOW_LINKS).use { source ->
            source.readBounded(MAX_RESTORED_CHAT_INDEX_BYTES).decodeToString(throwOnInvalidSequence = true)
                .lineSequence().filter { id ->
                    runCatching { UUID.fromString(id).toString() == id }.getOrDefault(false)
                }.toSet()
        }
    }.getOrDefault(emptySet())
}

private data class RestoreIndex(val path: Path, val timestamp: FileTime)

private fun lastRestoreIndex(publishedBatches: Iterable<Path>): RestoreIndex? =
    publishedBatches.asSequence().mapNotNull { batch ->
        val path = batch.resolve(RESTORED_CHAT_IDS)
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) return@mapNotNull null
        runCatching { RestoreIndex(path, Files.getLastModifiedTime(path, LinkOption.NOFOLLOW_LINKS)) }.getOrNull()
    }.maxWithOrNull(compareBy<RestoreIndex> { it.timestamp }.thenBy { it.path })
