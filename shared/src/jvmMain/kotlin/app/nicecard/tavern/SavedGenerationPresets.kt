package app.nicecard.tavern

import org.json.JSONObject
import java.io.InputStream
import java.nio.file.Path
import java.util.TreeSet

data class GenerationPreset(val name: String, val settings: GenerationSettings) {
    init {
        require(name.isNotBlank() && cleanConversationTitle(name) == name)
    }
}

data class ImportedGenerationPreset(val preset: GenerationPreset, val added: Boolean, val presets: List<GenerationPreset>)

internal fun encodeGenerationPresets(snapshot: SavedListSnapshot<GenerationPreset>): ByteArray =
    snapshot.encode("presets", toJson = GenerationPreset::toJson)

internal fun GenerationPreset.toJson(): JSONObject = JSONObject().put("name", name).put("settings", settings.toJson())

internal fun readGenerationPresets(source: InputStream): SavedListSnapshot<GenerationPreset> {
    val snapshot = readSavedList(source, "presets") { entry ->
        GenerationPreset(entry.get("name") as String, readGenerationSettings(entry.getJSONObject("settings")))
    }
    val names = TreeSet(String.CASE_INSENSITIVE_ORDER)
    require(snapshot.entries.all { names.add(it.name) })
    return snapshot
}

class SavedGenerationPresets(file: Path, restoredFolders: () -> List<Path> = { emptyList() }) {
    private val store = SavedListStore(file, restoredFolders, ::readGenerationPresets, ::encodeGenerationPresets)

    fun load(): List<GenerationPreset> = store.load()

    fun save(preset: GenerationPreset, replacing: GenerationPreset? = null): List<GenerationPreset> = store.update { presets ->
        val previous = presets.firstOrNull { it.name.equals(preset.name, ignoreCase = true) }
        require(previous == replacing)
        if (previous == preset) presets else listOf(preset) + presets.filterNot { it == previous }
    }

    fun remove(preset: GenerationPreset): List<GenerationPreset> = store.update { presets ->
        require(preset in presets)
        presets - preset
    }

    fun importSillyTavern(source: InputStream, filename: String?): ImportedGenerationPreset {
        val imported = readSillyTavernGenerationPreset(source, filename)
        var resolved = imported
        var added = false
        val presets = store.update { current ->
            val merged = mergeGenerationPresets(current, listOf(imported)) { _, saved -> resolved = saved }
            added = merged.size > current.size
            if (added) listOf(resolved) + current else current
        }
        return ImportedGenerationPreset(resolved, added, presets)
    }

    fun stageRestore(presets: List<GenerationPreset>, staging: () -> Path): Boolean =
        presets.isNotEmpty() && store.stageRestore(staging) { mergeGenerationPresets(it, presets) }
}

internal fun mergeGenerationPresets(
    local: List<GenerationPreset>,
    imported: List<GenerationPreset>,
    onResolved: (GenerationPreset, GenerationPreset) -> Unit = { _, _ -> },
): List<GenerationPreset> =
    mergeNamedCopies(local, imported, GenerationPreset::name, GenerationPreset::settings, onResolved) { preset, name ->
        preset.copy(name = name)
    }
