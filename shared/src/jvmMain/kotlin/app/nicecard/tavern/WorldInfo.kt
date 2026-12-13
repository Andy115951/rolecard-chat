package app.nicecard.tavern

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.ceil

data class WorldInfoEntryDetails(
    val title: String,
    val keywords: List<String>,
    val content: String,
    val enabled: Boolean,
    val alwaysOn: Boolean,
    val rules: WorldInfoEntryRules = WorldInfoEntryRules(),
    val keyFormat: LoreKeyFormat = LoreKeyFormat.Literal,
) {
    val canEnable: Boolean
        get() = content.isNotBlank() && (alwaysOn || keywords.any(keyFormat::hasText))

    fun validFor(previous: WorldInfoEntryDetails?): Boolean =
        (title == previous?.title || title.length <= WorldInfo.MAX_ENTRY_TITLE) &&
            (content == previous?.content || content.length <= WorldInfo.MAX_ENTRY_TEXT) &&
            keywords.validKeywords(previous?.keywords) &&
            content.isNotBlank() && (!enabled || canEnable) &&
            rules.validFor(previous?.rules)
}

private fun WorldInfoEntryRules.validFor(previous: WorldInfoEntryRules?): Boolean =
    (position != null || previous != null && previous.position == null) &&
        (position !is LorePosition.InChat || position.depth in 0..WorldInfo.MAX_INSERTION_DEPTH) &&
        (position !is LorePosition.Outlet || position.validName) &&
        recursionDelayLevel >= 0 && activationDelay >= 0 && matching.validFor(previous?.matching) &&
        chance.percent in 0.0..100.0 && inclusion.weight >= 0 && timing.sticky >= 0 && timing.cooldown >= 0 &&
        speakerFilter.valid && (speakerFilter.mode != LoreSpeakerMode.Imported || speakerFilter == previous?.speakerFilter) &&
        (inclusion.groups == previous?.inclusion?.groups || inclusion.groups.joinToString(", ").length <= WorldInfo.MAX_GROUP_TEXT)

private fun WorldInfoMatching.validFor(previous: WorldInfoMatching?): Boolean =
    (scanDepth == null || scanDepth in 0..WorldInfo.MAX_SCAN_DEPTH) &&
        secondaryKeywords.validKeywords(previous?.secondaryKeywords)

private fun List<String>.validKeywords(previous: List<String>?): Boolean =
    this == previous || size <= WorldInfo.MAX_ENTRY_KEYWORDS && all { it.length <= WorldInfo.MAX_ENTRY_TEXT }

fun EmbeddedLoreEntry.editableDetails(): WorldInfoEntryDetails =
    WorldInfoEntryDetails(title, keywords, content, enabled, alwaysOn, rules, keyFormat)

sealed interface EmbeddedLoreEdit {
    data class Add(val details: WorldInfoEntryDetails) : EmbeddedLoreEdit
    data class Update(val index: Int, val details: WorldInfoEntryDetails) : EmbeddedLoreEdit
    data class SetEnabled(val index: Int, val enabled: Boolean) : EmbeddedLoreEdit
    data class SetEntriesEnabled(val indices: Set<Int>, val enabled: Boolean) : EmbeddedLoreEdit
    data class Remove(val index: Int) : EmbeddedLoreEdit
    data class SetBookSettings(val settings: WorldInfoSettings) : EmbeddedLoreEdit
}

const val MAX_WORLD_BOOK_TRIAL_LINE = 2_000

data class WorldBookTrial(val speaker: String?, val entries: List<LoreTrialEntry>)

sealed interface WorldBookTrialEdit {
    sealed interface Book : WorldBookTrialEdit {
        val name: String?

        fun apply(book: WorldInfo): WorldInfo

        fun primary(world: WorldInfo?, defaultName: String): WorldInfo? =
            if (name == null) apply(world ?: WorldInfo.create(defaultName)) else world

        fun attachments(books: List<WorldInfo>): List<WorldInfo> =
            name?.let { books.editAdditionalWorldBook(it, ::apply) } ?: books

        data class Entry(
            override val name: String?,
            val id: String?,
            val details: WorldInfoEntryDetails,
        ) : Book {
            override fun apply(book: WorldInfo): WorldInfo = book.withEntry(id, details)
        }

        data class Settings(override val name: String?, val settings: WorldInfoSettings) : Book {
            override fun apply(book: WorldInfo): WorldInfo = book.withSettings(settings)
        }
    }

    data class Embedded(val edit: EmbeddedLoreEdit) : WorldBookTrialEdit
}

data class WorldInfoEntry(val id: String, val details: WorldInfoEntryDetails)

data class WorldInfoSettings(val scanDepth: Int, val recursive: Boolean, val tokenBudget: Int = 0)

data class WorldInfoSource(
    val conversationId: String,
    val title: String,
    val worldName: String,
    val archived: Boolean,
)

class WorldInfo private constructor(
    val name: String,
    val original: ByteArray,
    val lore: LoreBook,
    val limited: Boolean,
    val entries: List<WorldInfoEntry>,
    val canAddEntry: Boolean,
) {
    val settings: WorldInfoSettings get() = WorldInfoSettings(lore.scanDepth, lore.recursive, lore.tokenBudget)

    internal fun withResolvedSillyTavernSpeakers(speakers: SillyTavernAccountCharacters): WorldInfo {
        if (entries.none { it.details.rules.speakerFilter.mode == LoreSpeakerMode.Imported }) return this
        val root = document(original)
        val records = root.getJSONObject("entries")
        var changed = false
        for (entry in entries) {
            val record = records.getJSONObject(entry.id)
            if (record.has(LORE_SPEAKER_FILTER_KEY)) continue
            val resolved = record.legacySpeakerFilter()?.let(speakers::resolve) ?: continue
            record.put(LORE_SPEAKER_FILTER_KEY, resolved.toJson())
            changed = true
        }
        if (!changed) return this
        val bytes = root.toString().encodeToByteArray()
        return if (bytes.size <= MAX_FILE_BYTES) read(bytes, name) else this
    }

    fun withSettings(settings: WorldInfoSettings): WorldInfo {
        require(settings.scanDepth in 0..MAX_SCAN_DEPTH && settings.tokenBudget >= 0)
        if (settings == this.settings) return this

        val root = document(original)
        val saved = root.optJSONObject(BOOK_SETTINGS_KEY) ?: JSONObject().also { root.put(BOOK_SETTINGS_KEY, it) }
        saved.put("scan_depth", settings.scanDepth).put("recursive_scanning", settings.recursive)
        if (settings.tokenBudget != lore.tokenBudget) {
            saved.put("token_budget", settings.tokenBudget)
            if (root.has("token_budget")) root.put("token_budget", settings.tokenBudget)
            root.optJSONObject("originalData")?.put("token_budget", settings.tokenBudget)
        }
        return read(root.toString().encodeToByteArray(), name)
    }

    fun withEntry(id: String?, details: WorldInfoEntryDetails): WorldInfo {
        val root = document(original)
        val records = root.getJSONObject("entries")
        val mirror = root.originalEntries()
        val existing = id?.let(records::getJSONObject)
        val before = existing?.entryDetails()
        require(details.validFor(before))
        if (details == before) return this

        val entry: JSONObject
        val originalEntry: JSONObject?
        if (existing == null) {
            require(records.length() < MAX_ENTRIES)
            val nextId = nextEntryId(records, mirror)
            entry = JSONObject().put("uid", nextId).put("keysecondary", JSONArray()).put("selective", false)
                .put("order", 100).put("position", 0).put("displayIndex", nextId)
                .put("probability", 100).put("useProbability", true)
            records.put(nextId.toString(), entry)
            originalEntry = mirror?.let { copy ->
                JSONObject().put("id", nextId).put("insertion_order", 100).put("position", "before_char")
                    .put("extensions", JSONObject()).also { copy.put(it) }
            }
        } else {
            entry = existing
            originalEntry = mirror?.let { it.findOriginalIndex(requireNotNull(id), existing)?.let(it::getJSONObject) }
        }
        if (before?.title != details.title) {
            entry.put("comment", details.title).put("addMemo", details.title.isNotBlank())
            originalEntry?.put("comment", details.title)
        }
        if (before?.keywords != details.keywords) {
            entry.put("key", JSONArray(details.keywords))
            originalEntry?.put("keys", JSONArray(details.keywords))
        }
        if (before?.content != details.content) {
            entry.put("content", details.content)
            originalEntry?.put("content", details.content)
        }
        if (before?.enabled != details.enabled) {
            entry.put("disable", !details.enabled)
            originalEntry?.put("enabled", details.enabled)
        }
        if (before?.alwaysOn != details.alwaysOn) {
            entry.put("constant", details.alwaysOn)
            originalEntry?.put("constant", details.alwaysOn)
        }
        updateLoreRules(entry, originalEntry, before?.rules ?: WorldInfoEntryRules(), details.rules)
        return read(root.toString().encodeToByteArray(), name)
    }

    fun withEntriesEnabled(ids: Set<String>, enabled: Boolean): WorldInfo {
        val selected = entries.filter { it.id in ids }
        require(selected.size == ids.size)
        val changed = selected.filter { it.details.enabled != enabled }
        require(!enabled || changed.all { it.details.canEnable })
        if (changed.isEmpty()) return this

        val root = document(original)
        val records = root.getJSONObject("entries")
        val mirror = root.originalEntries()
        for (entry in changed) {
            val record = records.getJSONObject(entry.id)
            record.put("disable", !enabled)
            mirror?.entryFor(entry.id, record)?.put("enabled", enabled)
        }
        return read(root.toString().encodeToByteArray(), name)
    }

    fun withEntriesFrom(source: WorldInfo): WorldInfo {
        val root = document(original)
        val records = root.getJSONObject("entries")
        var mirror = root.originalEntries()
        val incoming = document(source.original)
        val incomingRecords = incoming.getJSONObject("entries")
        val incomingMirror = incoming.originalEntries()

        val knownEntries = records.keys().asSequence().map { key ->
            val record = records.getJSONObject(key)
            val originalEntry = mirror?.entryFor(key, record)
            record.mergeFields() to originalEntry?.mergeFields()
        }.toMutableSet()
        var changed = false
        for (key in incomingRecords.keys().asSequence().sorted()) {
            val record = incomingRecords.getJSONObject(key)
            val originalEntry = incomingMirror?.entryFor(key, record)
            if (!knownEntries.add(record.mergeFields() to originalEntry?.mergeFields())) continue

            require(records.length() < MAX_ENTRIES)
            val id = nextEntryId(records, mirror)
            record.put("uid", id)
            if (record.has("id")) record.put("id", id)
            records.put(id.toString(), record)
            if (originalEntry != null) {
                val output = mirror ?: JSONArray().also { entries ->
                    val originalBook = root.optJSONObject("originalData") ?: JSONObject()
                    originalBook.put("entries", entries)
                    root.put("originalData", originalBook)
                    mirror = entries
                }
                val copy = JSONObject(originalEntry.toString()).put("id", id)
                if (copy.has("uid")) copy.put("uid", id)
                output.put(copy)
            }
            changed = true
        }
        if (!changed) return this
        return read(root.toString().encodeToByteArray(), name)
    }

    fun withoutEntry(id: String): WorldInfo {
        val root = document(original)
        val records = root.getJSONObject("entries")
        val entry = records.getJSONObject(id)
        root.originalEntries()?.let { mirror -> mirror.findOriginalIndex(id, entry)?.let(mirror::remove) }
        records.remove(id)
        return read(root.toString().encodeToByteArray(), name)
    }

    companion object {
        const val MAX_FILE_BYTES = 512 * 1024
        const val MAX_ENTRY_TITLE = 100
        const val MAX_ENTRY_TEXT = 12_000
        const val MAX_GROUP_TEXT = 1_000
        const val MAX_ENTRY_KEYWORDS = 64
        const val MAX_INSERTION_DEPTH = 10_000
        const val MAX_SCAN_DEPTH = 12
        private const val MAX_ENTRIES = 128
        private const val BOOK_SETTINGS_KEY = "nicecard_settings"

        fun create(name: String): WorldInfo = read("""{"entries":{}}""".encodeToByteArray(), name)

        private fun document(bytes: ByteArray) = JSONObject(bytes.decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF"))

        private fun JSONObject.originalEntries() = optJSONObject("originalData")?.optJSONArray("entries")

        private fun nextEntryId(records: JSONObject, mirror: JSONArray?): Int {
            val occupied = records.keys().asSequence().toMutableSet()
            for (key in records.keys()) {
                val entry = records.getJSONObject(key)
                entry.opt("uid")?.toString()?.let(occupied::add)
                entry.opt("id")?.toString()?.let(occupied::add)
            }
            mirror?.let { copy ->
                repeat(copy.length()) { index ->
                    copy.optJSONObject(index)?.let { item ->
                        item.opt("id")?.toString()?.let(occupied::add)
                        item.opt("uid")?.toString()?.let(occupied::add)
                    }
                }
            }
            return (0..occupied.size).first { it.toString() !in occupied }
        }

        private fun JSONArray.findOriginalIndex(key: String, entry: JSONObject): Int? {
            val id = entry.opt("uid")?.toString() ?: key
            return (0 until length()).filter { index ->
                optJSONObject(index)?.let { it.opt("uid")?.toString() == id || it.opt("id")?.toString() == id } == true
            }.singleOrNull()
        }

        private fun JSONArray.entryFor(key: String, record: JSONObject): JSONObject? =
            findOriginalIndex(key, record)?.let(::getJSONObject)

        private fun JSONObject.mergeFields(): Map<String, Any?> =
            keys().asSequence().filterNot { it == "uid" || it == "id" || it == "displayIndex" }
                .associateWith { get(it).comparableJson() }

        private fun Any.comparableJson(): Any? = when (this) {
            is JSONObject -> keys().asSequence().associateWith { get(it).comparableJson() }
            is JSONArray -> List(length()) { get(it).comparableJson() }
            JSONObject.NULL -> null
            else -> this
        }

        private fun JSONObject.entryDetails(): WorldInfoEntryDetails {
            val keys = getJSONArray("key")
            val inclusion = readLoreInclusion(embedded = false)
            return WorldInfoEntryDetails(
                title = (opt("comment") as? String).orEmpty(),
                keywords = (0 until keys.length()).mapNotNull { keys.opt(it) as? String },
                content = get("content") as String,
                enabled = !optBoolean("disable"),
                alwaysOn = optBoolean("constant"),
                rules = WorldInfoEntryRules(
                    sillyTavernLorePosition(LorePosition.BeforeCharacter),
                    loreSources(standaloneLoreSources),
                    sillyTavernTriggers(),
                    WorldInfoMatching(
                        caseSensitive = optBoolean("caseSensitive"),
                        wholeWords = optBoolean("matchWholeWords"),
                        scanDepth = optInt("scanDepth", -1).takeIf { it >= 0 }?.coerceAtMost(MAX_SCAN_DEPTH),
                        secondaryKeywords = if (optBoolean("selective", true)) {
                            optJSONArray("keysecondary")?.stringValues().orEmpty()
                        } else emptyList(),
                        secondaryRule = secondaryLoreRule(optInt("selectiveLogic")),
                    ),
                    excludeRecursion = optBoolean("excludeRecursion"),
                    preventRecursion = optBoolean("preventRecursion"),
                    recursionDelayLevel = readRecursionDelay("delayUntilRecursion"),
                    activationDelay = readLoreActivationDelay(),
                    inclusion = inclusion,
                    insertionOrder = optInt("order", 100).takeIf { inclusion.groups.isNotEmpty() && !isNull("order") },
                    chance = readLoreActivationChance(),
                    timing = readLoreTiming(),
                    ignoreBudget = optBoolean("ignoreBudget"),
                    speakerFilter = readLoreSpeakerFilter(this),
                ),
                keyFormat = LoreKeyFormat.SillyTavern,
            )
        }

        fun read(bytes: ByteArray, name: String): WorldInfo {
            require(bytes.size in 1..MAX_FILE_BYTES)
            val root = document(bytes)
            val label = cleanConversationTitle(name).ifBlank { "World Info" }
            val entries = root.getJSONObject("entries")
            val originalBook = root.optJSONObject("originalData")
            val mirror = originalBook?.optJSONArray("entries")
            var limited = entries.length() > MAX_ENTRIES
            val editable = mutableListOf<WorldInfoEntry>()
            val lore = buildList {
                for (key in entries.keys().asSequence().sorted().take(MAX_ENTRIES)) {
                    val entry = entries.getJSONObject(key)
                    val details = entry.entryDetails()
                    editable.add(WorldInfoEntry(key, details))
                    val text = details.content
                    val primary = entry.getJSONArray("key").keywords()
                    if (!details.enabled || text.isBlank()) continue
                    val matching = details.rules.matching
                    val secondary = if (matching.secondaryKeywords.isNotEmpty()) {
                        entry.optJSONArray("keysecondary")?.keywords().orEmpty()
                    } else emptyList()
                    val position = details.rules.position
                    val triggers = details.rules.generationTriggers
                    if (entry.requiresAdvancedMatching() || position == null || details.rules.speakerFilter.mode == LoreSpeakerMode.Imported ||
                        details.keyFormat.hasUnsupportedRegex(primary + secondary, matching.caseSensitive) ||
                        text.lineSequence().any { it.trimStart().startsWith("@@") }
                    ) {
                        limited = true
                        continue
                    }
                    if (triggers.any { it !in supportedLoreTriggers }) limited = true
                    if (!details.alwaysOn && primary.isEmpty()) continue
                    add(LoreEntry(
                        keywords = primary,
                        secondary = secondary,
                        content = text.take(MAX_ENTRY_TEXT),
                        alwaysOn = details.alwaysOn,
                        caseSensitive = matching.caseSensitive,
                        order = entry.optInt("order", 100),
                        position = position,
                        scanDepth = matching.scanDepth,
                        matchWholeWords = matching.wholeWords,
                        secondaryRule = matching.secondaryRule,
                        excludeRecursion = details.rules.excludeRecursion,
                        preventRecursion = details.rules.preventRecursion,
                        matchSources = details.rules.matchSources,
                        generationTriggers = triggers,
                        title = details.title,
                        recursionDelayLevel = details.rules.recursionDelayLevel,
                        keyFormat = details.keyFormat,
                        activationDelay = details.rules.activationDelay,
                        inclusion = details.rules.inclusion,
                        activationPercent = details.rules.chance.effectivePercent,
                        timing = details.rules.timing,
                        ignoreBudget = details.rules.ignoreBudget,
                        speakerFilter = details.rules.speakerFilter,
                        budgetPriority = entry.readLoreInteger("priority")
                            ?: mirror?.entryFor(key, entry)?.readLoreInteger("priority"),
                        timingKey = if (details.rules.timing.isTimed) timedLoreKey("book:$label", key, entry) else null,
                        sourceEntryId = key,
                    ))
                }
            }.sortedBy { it.order }
            val saved = root.optJSONObject(BOOK_SETTINGS_KEY)
            val importedDepth = originalBook?.optInt("scan_depth", 4) ?: 4
            val importedRecursion = originalBook?.optBoolean("recursive_scanning") == true
            val depth = (saved?.optInt("scan_depth", importedDepth) ?: importedDepth).coerceIn(0, MAX_SCAN_DEPTH)
            val recursive = saved?.optBoolean("recursive_scanning", importedRecursion) ?: importedRecursion
            val budget = (saved?.readLoreInteger("token_budget")
                ?: root.readLoreInteger("token_budget")
                ?: originalBook?.readLoreInteger("token_budget") ?: 0).coerceAtLeast(0)
            return WorldInfo(
                label, bytes, LoreBook(lore, depth, recursive, budget), limited,
                editable, canAddEntry = entries.length() < MAX_ENTRIES,
            )
        }

        private fun JSONArray.keywords(): List<String> =
            (0 until minOf(MAX_ENTRY_KEYWORDS, length())).mapNotNull { index ->
                val key = (get(index) as String).trim()
                // Keep the closing delimiter when an imported expression is too long to match.
                if (LoreKeyFormat.SillyTavern.regexSource(key, caseSensitive = false) != null) key
                else key.take(MAX_ENTRY_TEXT).takeIf { it.isNotEmpty() }
            }.distinct()

        private fun JSONArray.stringValues(): List<String> = (0 until length()).mapNotNull { opt(it) as? String }

        private fun JSONObject.requiresAdvancedMatching(): Boolean =
            optBoolean("vectorized") || optInt("selectiveLogic") !in 0..3
    }
}

internal fun JSONObject.readLoreInteger(key: String): Int? =
    opt(key)?.toString()?.toDoubleOrNull()
        ?.takeIf { it in Int.MIN_VALUE.toDouble()..Int.MAX_VALUE.toDouble() && it % 1.0 == 0.0 }?.toInt()

internal fun JSONObject.readRecursionDelay(key: String): Int = when (val value = opt(key)) {
    true -> 1
    is Number, is String -> value.toString().toDoubleOrNull()
        ?.takeIf { it in 1.0..Int.MAX_VALUE.toDouble() && it % 1.0 == 0.0 }?.toInt() ?: 0
    else -> 0
}

internal fun JSONObject.readLoreActivationDelay(): Int =
    optDouble("delay", 0.0).takeIf { it > 0.0 }?.let { ceil(it).toInt() } ?: 0

internal fun JSONObject.readLoreActivationChance(): LoreActivationChance = LoreActivationChance(
    enabled = optBoolean("useProbability", true),
    percent = optDouble("probability", 100.0).takeIf(Double::isFinite)?.coerceIn(0.0, 100.0) ?: 100.0,
)

internal fun JSONObject.readLoreInclusion(embedded: Boolean): LoreInclusion = LoreInclusion(
    groups = parseLoreGroups((opt("group") as? String).orEmpty()),
    priority = optBoolean(if (embedded) "group_override" else "groupOverride"),
    weight = optInt(if (embedded) "group_weight" else "groupWeight", 100).coerceAtLeast(0),
    scoreKeys = optBoolean(if (embedded) "use_group_scoring" else "useGroupScoring"),
)

internal fun updateLoreRules(
    standalone: JSONObject?,
    embedded: JSONObject?,
    previous: WorldInfoEntryRules,
    updated: WorldInfoEntryRules,
) {
    if (previous == updated) return
    val extensions = embedded?.let { it.optJSONObject("extensions") ?: JSONObject().also { fields -> it.put("extensions", fields) } }
    if (updated.position != previous.position) {
        val position = when (updated.position) {
            LorePosition.BeforeCharacter -> 0
            LorePosition.AfterCharacter -> 1
            LorePosition.BeforeAuthorNote -> 2
            LorePosition.AfterAuthorNote -> 3
            is LorePosition.InChat -> 4
            LorePosition.BeforeExamples -> 5
            LorePosition.AfterExamples -> 6
            is LorePosition.Outlet -> 7
            null -> error("A new placement must be supported")
        }
        standalone?.put("position", position)
        embedded?.put("position", if (position == 0) "before_char" else "after_char")
        extensions?.put("position", position)
        val atDepth = updated.position as? LorePosition.InChat
        if (atDepth != null) {
            standalone?.put("depth", atDepth.depth)?.put("role", atDepth.role.ordinal)
            extensions?.put("depth", atDepth.depth)?.put("role", atDepth.role.ordinal)
        }
        val outlet = updated.position as? LorePosition.Outlet
        if (outlet != null) {
            standalone?.put("outletName", outlet.name)
            extensions?.put("outlet_name", outlet.name)
        }
    }
    standalone?.updateLoreSources(standaloneLoreSources, previous.matchSources, updated.matchSources)
    extensions?.updateLoreSources(embeddedLoreSources, previous.matchSources, updated.matchSources)
    if (updated.speakerFilter != previous.speakerFilter) {
        val filter = updated.speakerFilter.toJson()
        standalone?.put(LORE_SPEAKER_FILTER_KEY, filter)
        extensions?.put(LORE_SPEAKER_FILTER_KEY, filter)
    }
    if (updated.generationTriggers != previous.generationTriggers) {
        val triggers = JSONArray(updated.generationTriggers.toList())
        standalone?.put("triggers", triggers)
        extensions?.put("triggers", triggers)
    }
    if (updated.excludeRecursion != previous.excludeRecursion) {
        standalone?.put("excludeRecursion", updated.excludeRecursion)
        extensions?.put("exclude_recursion", updated.excludeRecursion)
    }
    if (updated.preventRecursion != previous.preventRecursion) {
        standalone?.put("preventRecursion", updated.preventRecursion)
        extensions?.put("prevent_recursion", updated.preventRecursion)
    }
    if (updated.recursionDelayLevel != previous.recursionDelayLevel) {
        standalone?.put("delayUntilRecursion", updated.recursionDelayLevel)
        extensions?.put("delay_until_recursion", updated.recursionDelayLevel)
    }
    if (updated.activationDelay != previous.activationDelay) {
        standalone?.put("delay", updated.activationDelay)
        extensions?.put("delay", updated.activationDelay)
    }
    if (updated.insertionOrder != null && updated.insertionOrder != previous.insertionOrder) {
        standalone?.put("order", updated.insertionOrder)
        embedded?.put("insertion_order", updated.insertionOrder)
    }
    if (updated.inclusion.groups != previous.inclusion.groups) {
        val group = updated.inclusion.groups.joinToString(", ")
        standalone?.put("group", group)
        extensions?.put("group", group)
    }
    if (updated.inclusion.priority != previous.inclusion.priority) {
        standalone?.put("groupOverride", updated.inclusion.priority)
        extensions?.put("group_override", updated.inclusion.priority)
    }
    if (updated.inclusion.weight != previous.inclusion.weight) {
        standalone?.put("groupWeight", updated.inclusion.weight)
        extensions?.put("group_weight", updated.inclusion.weight)
    }
    if (updated.inclusion.scoreKeys != previous.inclusion.scoreKeys) {
        standalone?.put("useGroupScoring", updated.inclusion.scoreKeys)
        extensions?.put("use_group_scoring", updated.inclusion.scoreKeys)
    }
    if (updated.chance.enabled != previous.chance.enabled) {
        standalone?.put("useProbability", updated.chance.enabled)
        extensions?.put("useProbability", updated.chance.enabled)
    }
    if (updated.chance.percent != previous.chance.percent) {
        standalone?.put("probability", updated.chance.percent)
        extensions?.put("probability", updated.chance.percent)
    }
    if (updated.timing.sticky != previous.timing.sticky) {
        standalone?.put("sticky", updated.timing.sticky)
        extensions?.put("sticky", updated.timing.sticky)
    }
    if (updated.timing.cooldown != previous.timing.cooldown) {
        standalone?.put("cooldown", updated.timing.cooldown)
        extensions?.put("cooldown", updated.timing.cooldown)
    }
    if (updated.ignoreBudget != previous.ignoreBudget) {
        standalone?.put("ignoreBudget", updated.ignoreBudget)
        extensions?.put("ignore_budget", updated.ignoreBudget)
    }
    updateLoreMatching(standalone, embedded, extensions, previous.matching, updated.matching)
}

private fun updateLoreMatching(
    standalone: JSONObject?,
    embedded: JSONObject?,
    extensions: JSONObject?,
    before: WorldInfoMatching,
    after: WorldInfoMatching,
) {
    if (after == before) return
    if (after.caseSensitive != before.caseSensitive) {
        standalone?.put("caseSensitive", after.caseSensitive)
        if (embedded?.has("case_sensitive") == true) embedded.put("case_sensitive", after.caseSensitive)
        extensions?.put("case_sensitive", after.caseSensitive)
    }
    if (after.wholeWords != before.wholeWords) {
        standalone?.put("matchWholeWords", after.wholeWords)
        extensions?.put("match_whole_words", after.wholeWords)
    }
    if (after.scanDepth != before.scanDepth) {
        val depth = after.scanDepth ?: JSONObject.NULL
        standalone?.put("scanDepth", depth)
        extensions?.put("scan_depth", depth)
    }
    val keywordsChanged = after.secondaryKeywords != before.secondaryKeywords
    if (keywordsChanged) {
        val keys = JSONArray(after.secondaryKeywords)
        val selective = after.secondaryKeywords.isNotEmpty()
        standalone?.put("keysecondary", keys)?.put("selective", selective)
        embedded?.put("secondary_keys", keys)?.put("selective", selective)
    }
    val originalCondition = standalone?.optInt("selectiveLogic") ?: extensions?.optInt("selectiveLogic") ?: 0
    if (after.secondaryRule != before.secondaryRule || keywordsChanged && originalCondition !in 0..3) {
        val code = after.secondaryRule.ordinal
        standalone?.put("selectiveLogic", code)
        embedded?.put("selectiveLogic", code)
        extensions?.put("selectiveLogic", code)
    }
}

private val standaloneLoreSources = mapOf(
    "matchPersonaDescription" to LoreSource.Persona,
    "matchCharacterDescription" to LoreSource.Description,
    "matchCharacterPersonality" to LoreSource.Personality,
    "matchCharacterDepthPrompt" to LoreSource.DepthNote,
    "matchScenario" to LoreSource.Scenario,
    "matchCreatorNotes" to LoreSource.CreatorNotes,
)

internal val embeddedLoreSources = mapOf(
    "match_persona_description" to LoreSource.Persona,
    "match_character_description" to LoreSource.Description,
    "match_character_personality" to LoreSource.Personality,
    "match_character_depth_prompt" to LoreSource.DepthNote,
    "match_scenario" to LoreSource.Scenario,
    "match_creator_notes" to LoreSource.CreatorNotes,
)

internal fun JSONObject.loreSources(fields: Map<String, LoreSource>): Set<LoreSource> =
    fields.entries.mapNotNullTo(mutableSetOf()) { (key, source) -> source.takeIf { optBoolean(key) } }

private fun JSONObject.updateLoreSources(fields: Map<String, LoreSource>, before: Set<LoreSource>, after: Set<LoreSource>) {
    for ((key, source) in fields) {
        val enabled = source in after
        if ((source in before) != enabled) put(key, enabled)
    }
}

internal val supportedLoreTriggers = ChatGeneration.entries.mapTo(mutableSetOf()) { it.loreTrigger }

internal fun JSONObject.sillyTavernTriggers(): Set<String> {
    val triggers = optJSONArray("triggers") ?: return emptySet()
    return buildSet { repeat(triggers.length()) { add(triggers.optString(it)) } }
}

internal fun JSONObject.sillyTavernLorePosition(
    fallback: LorePosition,
    outletKey: String = "outletName",
): LorePosition? {
    if (isNull("position")) return fallback
    return when (optInt("position", -1)) {
        0 -> LorePosition.BeforeCharacter
        1 -> LorePosition.AfterCharacter
        2 -> LorePosition.BeforeAuthorNote
        3 -> LorePosition.AfterAuthorNote
        4 -> {
            val depth = if (isNull("depth")) 4 else optInt("depth", -1)
            val role = if (isNull("role")) LoreRole.System else LoreRole.entries.getOrNull(optInt("role", -1))
            if (depth in 0..WorldInfo.MAX_INSERTION_DEPTH && role != null) LorePosition.InChat(depth, role) else null
        }
        5 -> LorePosition.BeforeExamples
        6 -> LorePosition.AfterExamples
        7 -> readLoreOutletName(outletKey)
        else -> null
    }
}

private fun JSONObject.readLoreOutletName(key: String): LorePosition.Outlet? =
    (opt(key) as? String)?.trim()?.let { LorePosition.Outlet(it) }?.takeIf { it.validName }

internal fun secondaryLoreRule(value: Int): LoreSecondaryRule = when (value) {
    1 -> LoreSecondaryRule.NotAll
    2 -> LoreSecondaryRule.None
    3 -> LoreSecondaryRule.All
    else -> LoreSecondaryRule.Any
}
