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
    writeAtomically(
        batch.resolve(RESTORED_CHAT_IDS), ids.joinToString("\n").encodeToByteArray(),
        newerThan = lastRestoreIndex(publishedBatches)?.timestamp,
    )
}

/** Import results refer only to chats that were already committed. */
fun recordImportedChatIds(root: Path, ids: Collection<String>, publishedBatches: Iterable<Path>) {
    if (ids.isNotEmpty()) stageRestoredChatIds(root, ids, publishedBatches + listOf(root))
}

fun readLastMigratedChatIds(publishedBatches: Iterable<Path>): Set<String> {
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
