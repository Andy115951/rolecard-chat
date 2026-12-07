package app.nicecard.tavern

import org.json.JSONArray
import org.json.JSONObject

internal const val LORE_SPEAKER_FILTER_KEY = "nicecard_speaker_filter"

internal fun readLoreSpeakerFilter(primary: JSONObject, secondary: JSONObject? = null): LoreSpeakerFilter {
    val imported = LoreSpeakerFilter(LoreSpeakerMode.Imported)
    val holder = primary.takeIf { it.has(LORE_SPEAKER_FILTER_KEY) }
        ?: secondary?.takeIf { it.has(LORE_SPEAKER_FILTER_KEY) }
    if (holder == null) {
        return if (primary.legacySpeakerFilter() != null || secondary?.legacySpeakerFilter() != null) imported
        else LoreSpeakerFilter()
    }
    val filter = holder.optJSONObject(LORE_SPEAKER_FILTER_KEY) ?: return imported
    val mode = when (filter.opt("mode")) {
        "all" -> LoreSpeakerMode.All
        "only" -> LoreSpeakerMode.Only
        "except" -> LoreSpeakerMode.Except
        else -> return imported
    }
    val names = filter.terms("names") ?: return imported
    val tags = filter.terms("tags") ?: return imported
    return LoreSpeakerFilter(mode, names, tags).takeIf(LoreSpeakerFilter::valid) ?: imported
}

internal fun LoreSpeakerFilter.toJson(): JSONObject = JSONObject()
    .put("mode", when (mode) {
        LoreSpeakerMode.All -> "all"
        LoreSpeakerMode.Only -> "only"
        LoreSpeakerMode.Except -> "except"
        LoreSpeakerMode.Imported -> error("Imported rules keep their original representation")
    })
    .put("names", JSONArray(names))
    .put("tags", JSONArray(tags))

internal fun JSONObject.legacySpeakerFilter(): JSONObject? = sequenceOf("characterFilter", "character_filter")
    .mapNotNull(::optJSONObject)
    .firstOrNull { (it.optJSONArray("names")?.length() ?: 0) > 0 || (it.optJSONArray("tags")?.length() ?: 0) > 0 }

private fun JSONObject.terms(key: String): List<String>? {
    if (!has(key)) return emptyList()
    val array = optJSONArray(key) ?: return null
    if (array.length() > LoreSpeakerFilter.MAX_TERMS) return null
    return List(array.length()) { array.opt(it) as? String ?: return null }
}
