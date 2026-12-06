package app.nicecard.tavern

import org.json.JSONObject
import java.io.InputStream
import java.nio.file.Path
import java.util.TreeMap
import java.util.TreeSet

data class GenerationPreset(val name: String, val settings: GenerationSettings) {
    init {
        require(name.isNotBlank() && cleanConversationTitle(name) == name)
    }
}

internal fun encodeGenerationPresets(snapshot: SavedListSnapshot<GenerationPreset>): ByteArray =
    snapshot.encode("presets") { preset ->
        JSONObject().put("name", preset.name).put("settings", preset.settings.toJson())
    }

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
        presets.isNotEmpty() && store.stageRestore(staging) { mergePresets(it, presets) }
}

private val numberedCopy = Regex(" \\(([2-9]|[1-9][0-9]+)\\)$")

private fun presetCopyName(name: String, suffix: String): String =
    cleanConversationTitle(name.take(MAX_CONVERSATION_TITLE_LENGTH - suffix.length)) + suffix

private fun mergePresets(local: List<GenerationPreset>, imported: List<GenerationPreset>): List<GenerationPreset> {
    val byName = TreeMap<String, GenerationPreset>(String.CASE_INSENSITIVE_ORDER)
    local.forEach { byName[it.name] = it }
    val bySettings = local.groupByTo(mutableMapOf(), GenerationPreset::settings)
    val reservedNames = TreeSet(String.CASE_INSENSITIVE_ORDER)
    imported.forEach { reservedNames.add(it.name) }

    return buildList {
        addAll(local)
        for (preset in imported) {
            val prior = byName[preset.name]
            val identical = prior?.settings == preset.settings || bySettings[preset.settings].orEmpty().any { saved ->
                val suffix = numberedCopy.find(saved.name)?.value
                saved.name !in reservedNames && suffix != null &&
                    presetCopyName(preset.name, suffix).equals(saved.name, ignoreCase = true)
            }
            if (identical) continue
            val name = if (prior == null) preset.name else generateSequence(2) { it + 1 }
                .map { presetCopyName(preset.name, " ($it)") }
                .first { it !in byName && it !in reservedNames }
            val restored = preset.copy(name = name)
            byName[name] = restored
            bySettings.getOrPut(preset.settings) { mutableListOf() }.add(restored)
            add(restored)
        }
    }
}
