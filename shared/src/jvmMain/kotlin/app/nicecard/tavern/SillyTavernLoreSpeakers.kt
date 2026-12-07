package app.nicecard.tavern

import org.json.JSONArray
import org.json.JSONObject
import java.util.TreeMap

internal data class SillyTavernLoreSpeaker(val filename: String, val name: String, val nickname: String) {
    val stem: String get() = filename.substringBeforeLast('.')
    val labels: List<String> get() = listOf(name, nickname).distinct()
}

internal class SillyTavernLoreSpeakers(private val cards: List<SillyTavernLoreSpeaker>, settings: JSONObject?) {
    private val stems = cards.mapTo(hashSetOf(), SillyTavernLoreSpeaker::stem)
    private val cardsByLabel = TreeMap<String, MutableSet<String>>(String.CASE_INSENSITIVE_ORDER).apply {
        for (card in cards) for (label in card.labels) getOrPut(label) { linkedSetOf() }.add(card.filename)
    }
    private val assignments = settings?.optJSONObject("tag_map")?.readAssignments()
    private val tagIds = buildSet {
        val tags = settings?.optJSONArray("tags")
        if (tags != null) for (index in 0 until tags.length()) {
            (tags.optJSONObject(index)?.opt("id") as? String)?.let(::add)
        }
        assignments?.values?.forEach(::addAll)
    }

    fun resolve(filter: JSONObject): LoreSpeakerFilter? {
        val names = filter.stringSet("names") ?: return null
        val tags = filter.stringSet("tags") ?: return null
        val excludes = when (filter.opt("isExclude")) {
            null, JSONObject.NULL, false -> false
            true -> true
            else -> return null
        }
        if (!stems.containsAll(names) || tags.isNotEmpty() && (assignments == null || !tagIds.containsAll(tags))) return null

        // SillyTavern evaluates the filename and the tag checks independently. The tag check
        // applies when an assignment array exists, including an empty array.
        val selected = cards.filter { card ->
            val matchesName = card.stem in names
            val matchesTags = assignments?.get(card.filename)?.any { it in tags }
            if (excludes) matchesName || matchesTags == true
            else (names.isEmpty() || matchesName) && (tags.isEmpty() || matchesTags != false)
        }
        val filenames = selected.mapTo(hashSetOf(), SillyTavernLoreSpeaker::filename)
        val covered = hashSetOf<String>()
        val labels = mutableListOf<String>()
        for (card in selected) {
            if (card.filename in covered) continue
            val label = card.labels.filter { candidate ->
                candidate.isNotBlank() && candidate.length <= LoreSpeakerFilter.MAX_TERM_CHARS &&
                    candidate == candidate.trim() && candidate.none(Char::isISOControl) &&
                    filenames.containsAll(cardsByLabel.getValue(candidate))
            }.maxByOrNull { cardsByLabel.getValue(it).size } ?: return null
            labels.add(label)
            covered.addAll(cardsByLabel.getValue(label))
        }
        val mode = if (excludes) LoreSpeakerMode.Except else LoreSpeakerMode.Only
        return LoreSpeakerFilter(mode, names = labels).takeIf(LoreSpeakerFilter::valid)
    }

    private fun JSONObject.readAssignments(): Map<String, Set<String>>? = buildMap {
        for (card in cards) {
            if (!has(card.filename)) continue
            val tags = optJSONArray(card.filename)?.strings() ?: return null
            put(card.filename, tags)
        }
    }

    private fun JSONObject.stringSet(key: String): Set<String>? =
        if (isNull(key)) emptySet() else optJSONArray(key)?.strings()

    private fun JSONArray.strings(): Set<String>? = buildSet {
        for (index in 0 until length()) add(opt(index) as? String ?: return null)
    }
}
