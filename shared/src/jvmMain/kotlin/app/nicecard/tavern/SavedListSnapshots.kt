package app.nicecard.tavern

import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path

internal const val MAX_SAVED_LIST_BYTES = 1024 * 1024

internal data class SavedListSnapshot<T>(val entries: List<T>, val revision: Long = 0)

internal fun <T> SavedListSnapshot<T>.encode(key: String, toJson: (T) -> JSONObject): ByteArray {
    val root = JSONObject().put("version", 1).put(key, JSONArray(entries.map(toJson)))
    if (revision > 0) root.put("revision", revision)
    return root.toString().encodeToByteArray().also { require(it.size <= MAX_SAVED_LIST_BYTES) }
}

internal fun <T> readSavedList(
    source: InputStream,
    key: String,
    fromJson: (JSONObject) -> T,
): SavedListSnapshot<T> {
    val root = JSONObject(source.readBounded(MAX_SAVED_LIST_BYTES).decodeToString(throwOnInvalidSequence = true))
    require(root.get("version") == 1)
    val revision = if (root.has("revision")) {
        when (val raw = root.get("revision")) {
            is Int -> raw.toLong()
            is Long -> raw
            else -> error("Invalid saved list revision")
        }.also { require(it >= 0) }
    } else 0
    val entries = root.getJSONArray(key)
    return SavedListSnapshot(List(entries.length()) { fromJson(entries.getJSONObject(it)) }, revision)
}

internal class SavedListStore<T>(
    private val file: Path,
    private val restoredFolders: () -> List<Path>,
    private val decode: (InputStream) -> SavedListSnapshot<T>,
    private val encode: (SavedListSnapshot<T>) -> ByteArray,
) {
    @Synchronized
    fun load(): List<T> {
        val imported = importedFiles()
        val local = read(file) ?: SavedListSnapshot(emptyList())
        val current = latest(local, imported)
        // Older staged copies can be discarded once the primary file is current.
        if (current == local || runCatching { write(file, current) }.isSuccess) discard(imported)
        return current.entries
    }

    @Synchronized
    fun update(transform: (List<T>) -> List<T>): List<T> {
        val imported = importedFiles()
        val current = latest(read(file) ?: SavedListSnapshot(emptyList()), imported)
        val updated = transform(current.entries)
        if (updated != current.entries) {
            write(file, SavedListSnapshot(updated, Math.incrementExact(current.revision)))
            discard(imported)
        }
        return updated
    }

    // The caller publishes the snapshot alongside the rest of the import.
    @Synchronized
    fun stageRestore(staging: () -> Path, merge: (List<T>) -> List<T>): Boolean {
        val current = latest(read(file) ?: SavedListSnapshot(emptyList()), importedFiles())
        val merged = merge(current.entries)
        if (merged == current.entries) return false
        write(staging().resolve(file.fileName), SavedListSnapshot(merged, Math.incrementExact(current.revision)))
        return true
    }

    private fun importedFiles(): List<Path> = restoredFolders().map { it.resolve(file.fileName) }
        .filter { Files.exists(it, LinkOption.NOFOLLOW_LINKS) }

    private fun latest(local: SavedListSnapshot<T>, imported: List<Path>): SavedListSnapshot<T> =
        imported.asSequence().mapNotNull(::read).maxByOrNull { it.revision }
            ?.takeIf { it.revision > local.revision } ?: local

    private fun read(path: Path): SavedListSnapshot<T>? {
        if (!Files.exists(path, LinkOption.NOFOLLOW_LINKS)) return null
        require(Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS))
        return Files.newInputStream(path).use(decode)
    }

    private fun discard(imported: List<Path>) {
        imported.forEach { runCatching { Files.deleteIfExists(it) } }
    }

    private fun write(target: Path, snapshot: SavedListSnapshot<T>) =
        writeAtomically(target, encode(snapshot))
}
