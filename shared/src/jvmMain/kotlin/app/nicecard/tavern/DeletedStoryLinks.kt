package app.nicecard.tavern

import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.util.UUID
import org.json.JSONObject

/** Stores deleted branch IDs and their former parent IDs. */
class DeletedStoryLinks(root: Path) {
    private val file = root.resolve("deleted-story-links.json")

    fun load(): Map<String, String> = runCatching(::read).getOrDefault(emptyMap())

    fun record(id: String, source: String?) {
        if (source == null) return
        require(id != source && isCanonicalUuid(id) && isCanonicalUuid(source))
        val links = read()
        if (links[id] != source) writeAtomically(file, JSONObject(links + (id to source)).toString().encodeToByteArray())
    }

    private fun read(): Map<String, String> = try {
        Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS).use { input ->
            val json = JSONObject(input.readBounded(16 * 1024 * 1024).decodeToString(throwOnInvalidSequence = true))
            json.keys().asSequence().associateWith { id ->
                json.getString(id).also { source -> require(id != source && isCanonicalUuid(id) && isCanonicalUuid(source)) }
            }
        }
    } catch (_: NoSuchFileException) {
        emptyMap()
    }

    private fun isCanonicalUuid(value: String): Boolean = runCatching { UUID.fromString(value).toString() == value }.getOrDefault(false)
}
