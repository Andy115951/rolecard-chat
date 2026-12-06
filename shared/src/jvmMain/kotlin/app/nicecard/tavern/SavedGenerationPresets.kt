package app.nicecard.tavern

import org.json.JSONArray
import org.json.JSONObject
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.util.TreeSet

data class GenerationPreset(val name: String, val settings: GenerationSettings) {
    init {
        require(name.isNotBlank() && cleanConversationTitle(name) == name)
    }
}

class SavedGenerationPresets(private val file: Path) {
    @Synchronized
    fun load(): List<GenerationPreset> {
        if (!Files.exists(file, LinkOption.NOFOLLOW_LINKS)) return emptyList()
        require(Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS))
        val root = Files.newInputStream(file).use {
            JSONObject(it.readBounded(MAX_BYTES).decodeToString(throwOnInvalidSequence = true))
        }
        require(root.get("version") == 1)
        val entries = root.getJSONArray("presets")
        val presets = List(entries.length()) { index ->
            val entry = entries.getJSONObject(index)
            GenerationPreset(entry.get("name") as String, readGenerationSettings(entry.getJSONObject("settings")))
        }
        val names = TreeSet(String.CASE_INSENSITIVE_ORDER)
        require(presets.all { names.add(it.name) })
        return presets
    }

    @Synchronized
    fun save(preset: GenerationPreset, replacing: GenerationPreset? = null): List<GenerationPreset> {
        val presets = load()
        val previous = presets.firstOrNull { it.name.equals(preset.name, ignoreCase = true) }
        require(previous == replacing)
        if (previous == preset) return presets
        return write(listOf(preset) + presets.filterNot { it == previous })
    }

    @Synchronized
    fun remove(preset: GenerationPreset): List<GenerationPreset> {
        val presets = load()
        require(preset in presets)
        return write(presets - preset)
    }

    private fun write(presets: List<GenerationPreset>): List<GenerationPreset> {
        val entries = JSONArray(presets.map { preset ->
            JSONObject().put("name", preset.name).put("settings", preset.settings.toJson())
        })
        val bytes = JSONObject().put("version", 1).put("presets", entries).toString().encodeToByteArray()
        require(bytes.size <= MAX_BYTES)
        writeAtomically(file, bytes)
        return presets
    }

    private companion object {
        const val MAX_BYTES = 1024 * 1024
    }
}
