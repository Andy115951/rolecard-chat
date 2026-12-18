package app.nicecard.tavern

import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.util.TreeMap
import java.util.TreeSet

internal const val MAX_SAVED_LIST_BYTES = 1024 * 1024

internal data class SavedListSnapshot<T>(val entries: List<T>, val revision: Long = 0)

internal fun <T> SavedListSnapshot<T>.encode(
    key: String,
    maxBytes: Int = MAX_SAVED_LIST_BYTES,
    toJson: (T) -> JSONObject,
): ByteArray {
    val root = JSONObject().put("version", 1).put(key, JSONArray(entries.map(toJson)))
    if (revision > 0) root.put("revision", revision)
    return root.toString().encodeToByteArray().also { require(it.size <= maxBytes) }
}

internal fun <T> readSavedList(
    source: InputStream,
    key: String,
    maxBytes: Int = MAX_SAVED_LIST_BYTES,
    fromJson: (JSONObject) -> T,
): SavedListSnapshot<T> {
    val root = JSONObject(source.readBounded(maxBytes).decodeToString(throwOnInvalidSequence = true))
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

private val numberedCopy = Regex(" \\(([2-9]|[1-9][0-9]+)\\)$")

internal fun numberedCopyName(name: String, suffix: String): String =
    cleanConversationTitle(name.take(MAX_CONVERSATION_TITLE_LENGTH - suffix.length)) + suffix

internal fun <T, V> mergeNamedCopies(
    local: List<T>,
    imported: List<T>,
    nameOf: (T) -> String,
    valueOf: (T) -> V,
    onResolved: (imported: T, resolved: T) -> Unit = { _, _ -> },
    rename: (T, String) -> T,
): List<T> {
    val byName = TreeMap<String, T>(String.CASE_INSENSITIVE_ORDER)
    local.forEach { byName[nameOf(it)] = it }
    val byValue = local.groupByTo(mutableMapOf(), valueOf)
    val reservedNames = TreeSet(String.CASE_INSENSITIVE_ORDER)
    imported.mapTo(reservedNames, nameOf)

    return buildList {
        addAll(local)
        for (item in imported) {
            val name = nameOf(item)
            val value = valueOf(item)
            val prior = byName[name]
            val existingCopy = prior?.takeIf { valueOf(it) == value } ?: byValue[value].orEmpty().firstOrNull { saved ->
                val savedName = nameOf(saved)
                val suffix = numberedCopy.find(savedName)?.value
                savedName !in reservedNames && suffix != null &&
                    numberedCopyName(name, suffix).equals(savedName, ignoreCase = true)
            }
            if (existingCopy != null) {
                onResolved(item, existingCopy)
                continue
            }
            val restoredName = if (prior == null) name else generateSequence(2) { it + 1 }
                .map { numberedCopyName(name, " ($it)") }
                .first { it !in byName && it !in reservedNames }
            val restored = rename(item, restoredName)
            byName[restoredName] = restored
            byValue.getOrPut(value) { mutableListOf() }.add(restored)
            add(restored)
            onResolved(item, restored)
        }
    }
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
