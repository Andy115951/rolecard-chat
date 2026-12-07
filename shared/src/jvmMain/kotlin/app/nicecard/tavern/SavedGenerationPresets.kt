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

    fun stageRestore(presets: List<GenerationPreset>, staging: () -> Path): Boolean =
        presets.isNotEmpty() && store.stageRestore(staging) { mergeGenerationPresets(it, presets) }
}

internal fun mergeGenerationPresets(local: List<GenerationPreset>, imported: List<GenerationPreset>): List<GenerationPreset> =
    mergeNamedCopies(local, imported, GenerationPreset::name, GenerationPreset::settings) { preset, name ->
        preset.copy(name = name)
    }
