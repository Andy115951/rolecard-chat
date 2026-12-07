package app.nicecard.tavern

import org.json.JSONArray
import org.json.JSONObject
import java.util.TreeMap

internal data class SillyTavernAccountCharacter(val filename: String, val name: String, val nickname: String) {
    val stem: String get() = filename.substringBeforeLast('.')
    val labels: List<String> get() = listOf(name, nickname).distinct()
}

internal class SillyTavernAccountCharacters(private val cards: List<SillyTavernAccountCharacter>, settings: JSONObject?) {
    private val stems = cards.mapTo(hashSetOf(), SillyTavernAccountCharacter::stem)
    private val cardsByLabel = TreeMap<String, MutableSet<String>>(String.CASE_INSENSITIVE_ORDER).apply {
        for (card in cards) for (label in card.labels) getOrPut(label) { linkedSetOf() }.add(card.filename)
    }
    private val assignments = settings?.optJSONObject("tag_map")?.readAssignments()
    private val completeAssignments = assignments != null && assignments.values.none { it == null }
    private val definitions = settings?.optJSONArray("tags")?.let { tags ->
        (0 until tags.length()).mapNotNull(tags::optJSONObject)
    }.orEmpty()
    private val tagIds = definitions.mapNotNull { it.opt("id") as? String }.toSet() +
        assignments?.values.orEmpty().filterNotNull().flatten()
    private val tagNames = definitions.mapNotNull { entry ->
        val id = (entry.opt("id") as? String)?.takeIf(String::isNotBlank) ?: return@mapNotNull null
        val name = (entry.opt("name") as? String)?.trim()
            ?.takeIf { it.isNotEmpty() && it.none(Char::isISOControl) } ?: return@mapNotNull null
        id to name
    }.groupBy({ it.first }, { it.second }).mapNotNull { (id, names) ->
        names.distinctBy(String::lowercase).singleOrNull()?.let { id to it }
    }.toMap()

    fun assignedTagNames(filename: String): List<String> = assignments?.get(filename).orEmpty().mapNotNull(tagNames::get)

    fun resolve(filter: JSONObject): LoreSpeakerFilter? {
        val names = filter.stringSet("names") ?: return null
        val tags = filter.stringSet("tags") ?: return null
        val excludes = when (filter.opt("isExclude")) {
            null, JSONObject.NULL, false -> false
            true -> true
            else -> return null
        }
        if (!stems.containsAll(names) || tags.isNotEmpty() && (!completeAssignments || !tagIds.containsAll(tags))) return null

        // SillyTavern evaluates the filename and the tag checks independently. The tag check
        // applies when an assignment array exists, including an empty array.
        val selected = cards.filter { card ->
            val matchesName = card.stem in names
            val matchesTags = assignments?.get(card.filename)?.any { it in tags }
            if (excludes) matchesName || matchesTags == true
            else (names.isEmpty() || matchesName) && (tags.isEmpty() || matchesTags != false)
        }
        val filenames = selected.mapTo(hashSetOf(), SillyTavernAccountCharacter::filename)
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

    private fun JSONObject.readAssignments(): Map<String, Set<String>?> = buildMap {
        for (card in cards) {
            if (!has(card.filename)) continue
            put(card.filename, optJSONArray(card.filename)?.strings())
        }
    }

    private fun JSONObject.stringSet(key: String): Set<String>? =
        if (isNull(key)) emptySet() else optJSONArray(key)?.strings()

    private fun JSONArray.strings(): Set<String>? = buildSet {
        for (index in 0 until length()) add(opt(index) as? String ?: return null)
    }
}
