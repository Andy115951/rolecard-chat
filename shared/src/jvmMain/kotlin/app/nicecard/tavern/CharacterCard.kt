package app.nicecard.tavern

import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.File
import java.nio.ByteBuffer
import java.util.zip.CRC32
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

object CharacterCards {
    const val MAX_FILE_BYTES = 12 * 1024 * 1024
    const val MAX_PORTRAIT_EDGE = 768
    const val MAX_PORTRAIT_BYTES = 4 * 1024 * 1024
    const val MAX_NAME_LENGTH = 100
    const val MAX_TEXT_LENGTH = 12_000
    const val MAX_ALTERNATE_GREETINGS = 19
    private const val MAX_GREETINGS = MAX_ALTERNATE_GREETINGS + 1
    internal const val MAX_METADATA_BYTES = 512 * 1024
    private const val MAX_LORE_SCAN_DEPTH = 12
    private const val MAX_EMBEDDED_LORE_ENTRIES = 128
    private const val PNG_TEXT = 0x74455874
    private const val PNG_END = 0x49454E44
    private val pngAssetPrefix = "chara-ext-asset_:".encodeToByteArray()
    private val pngSignature = byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10)
    private val supportedLoreExtensions = setOf(
        "case_sensitive", "match_whole_words", "scan_depth", "selectiveLogic",
        "exclude_recursion", "prevent_recursion", "delay_until_recursion", "delay", "position", "depth", "role", "outlet_name", "triggers",
        "group", "group_override", "group_weight", "use_group_scoring", "useProbability", "probability", "sticky", "cooldown", "ignore_budget",
        LORE_SPEAKER_FILTER_KEY, "characterFilter", "character_filter",
    ) + embeddedLoreSources.keys
    private data class TextChunk(val start: Int, val payload: Int, val end: Int, val requireV3: Boolean)
    private data class PngLayout(val cards: List<TextChunk>, val assets: List<IntRange>, val endOffset: Int)
    private data class PngCard(val chunk: TextChunk, val metadata: String, val card: CharacterCard)

    fun isPng(bytes: ByteArray) =
        bytes.size >= pngSignature.size && pngSignature.indices.all { bytes[it] == pngSignature[it] }

    fun format(bytes: ByteArray): CardFormat = when {
        isPng(bytes) -> CardFormat.Png
        Charx.hasSignature(bytes) -> CardFormat.Charx
        else -> CardFormat.Json
    }

    fun format(file: File): CardFormat {
        val header = ByteArray(pngSignature.size)
        DataInputStream(file.inputStream()).use { it.readFully(header) }
        return format(header)
    }

    fun portrait(bytes: ByteArray): ByteArray? = when (format(bytes)) {
        CardFormat.Png -> bytes
        CardFormat.Charx -> Charx.portrait(bytes, MAX_METADATA_BYTES)
        CardFormat.Json -> null
    }

    fun parseTags(text: String): List<String> = text.lineSequence().normalizedTags()

    fun create(
        name: String,
        description: String,
        greeting: String,
        alternateGreetings: List<String> = emptyList(),
    ): ByteArray = create(CharacterDetails(name, description, greeting), alternateGreetings)

    fun create(details: CharacterDetails, alternateGreetings: List<String> = emptyList()): ByteArray {
        val validated = details.validated()
        val alternatives = alternateGreetings.validatedGreetings(MAX_ALTERNATE_GREETINGS)
        require(validated.description.isNotBlank())
        val data = JSONObject().apply {
            put("name", validated.name)
            put("description", validated.description)
            put("personality", validated.personality.orEmpty())
            put("scenario", validated.scenario.orEmpty())
            put("first_mes", validated.opening)
            put("mes_example", validated.examples.orEmpty())
            put("creator_notes", "")
            put("system_prompt", validated.systemPrompt.orEmpty())
            put("post_history_instructions", validated.postHistory.orEmpty())
            put("alternate_greetings", JSONArray(alternatives))
            put("tags", JSONArray(validated.tags.orEmpty()))
            put("creator", "")
            put("character_version", "")
            put("extensions", JSONObject())
            validated.note?.takeIf { it.content.isNotBlank() }?.let { writeCharacterNote(it) }
        }
        return JSONObject()
            .put("spec", "chara_card_v2")
            .put("spec_version", "2.0")
            .put("data", data)
            .toString(2)
            .encodeToByteArray()
            .also { require(it.size <= MAX_METADATA_BYTES) }
    }

    fun edit(bytes: ByteArray, details: CharacterDetails, alternateGreetings: List<String>? = null): ByteArray {
        val card = read(bytes)
        val before = card.details
        val after = details.validated()
        val alternatives = alternateGreetings
            ?.validatedGreetings(maxOf(MAX_ALTERNATE_GREETINGS, card.alternateGreetings.size))
            ?.takeUnless { it == card.alternateGreetings }
        val changes = buildMap {
            if (after.name != before.name.singleLineName()) put("name", after.name)
            if (after.description != before.description) put("description", after.description)
            if (after.opening != before.opening.ifBlank { "" }) put("first_mes", after.opening)
            if (after.personality != null && after.personality != before.personality) put("personality", after.personality)
            if (after.scenario != null && after.scenario != before.scenario) put("scenario", after.scenario)
            if (after.examples != null && after.examples != before.examples) put("mes_example", after.examples)
            if (after.systemPrompt != null && after.systemPrompt != card.systemPrompt) put("system_prompt", after.systemPrompt)
            if (after.postHistory != null && after.postHistory != card.postHistory) put("post_history_instructions", after.postHistory)
        }
        val changedNote = after.note?.takeIf { it != before.note && (it.content.isNotBlank() || before.note != null) }
        val changedTags = after.tags?.takeUnless { it == card.tags }
        if (changes.isEmpty() && alternatives == null && changedNote == null && changedTags == null) return bytes
        fun update(metadata: String): ByteArray {
            val root = readCardDocument(metadata).upgradeLegacyCard()
            val data = root.getJSONObject("data")
            changes.forEach { (key, value) ->
                if (root.has(key) && root.opt(key) == data.opt(key)) root.put(key, value)
                data.put(key, value)
            }
            changedNote?.let { data.writeCharacterNote(it) }
            changedTags?.let { tags ->
                root.writeCardTags(data, JSONArray(tags))
            }
            if (alternatives != null) {
                val key = "alternate_greetings"
                val previous = data.optJSONArray(key)
                val edited = JSONArray(alternatives)
                if (previous != null) {
                    val editable = previous.editableGreetingIndices().toSet()
                    // Leave imported entries outside the editor's limits in the card.
                    for (index in 0 until previous.length()) {
                        if (index !in editable) edited.put(previous.get(index))
                    }
                    if (root.optJSONArray(key)?.toString() == previous.toString()) root.put(key, edited)
                }
                data.put(key, edited)
            }
            return root.toString().encodeToByteArray().also { require(it.size <= MAX_METADATA_BYTES) }
        }
        val updated = when (format(bytes)) {
            CardFormat.Png -> updatePng(bytes) { metadata, _ -> update(metadata) }
            CardFormat.Charx -> Charx.replaceMetadata(bytes, update(decodeMetadata(Charx.metadata(bytes, MAX_METADATA_BYTES))))
            CardFormat.Json -> update(decodeMetadata(bytes))
        }
        require(updated.size <= MAX_FILE_BYTES)
        return updated
    }

    internal fun withAdditionalTags(bytes: ByteArray, tags: List<String>): ByteArray {
        val incoming = tags.asSequence().normalizedTags()
        if (incoming.isEmpty()) return bytes
        fun update(metadata: String): ByteArray? {
            val root = readCardDocument(metadata)
            val data = root.optJSONObject("data") ?: root
            val original = data.opt("tags")
            val existing = when (original) {
                is JSONArray -> original
                is String -> if (data === root) JSONArray(original.split(',').map(String::trim).filter(String::isNotEmpty)) else return null
                null, JSONObject.NULL -> JSONArray()
                else -> return null
            }
            val names = (0 until existing.length()).asSequence().mapNotNull { existing.opt(it) as? String }
                .map { it.trim().lowercase() }.toHashSet()
            val additions = incoming.filter { names.add(it.lowercase()) }
            if (additions.isEmpty()) return null
            val edited = JSONArray(existing.toString())
            additions.forEach { edited.put(it) }
            root.writeCardTags(data, edited)
            return root.toString().encodeToByteArray().also { require(it.size <= MAX_METADATA_BYTES) }
        }
        val updated = when (format(bytes)) {
            CardFormat.Png -> updatePng(bytes) { metadata, _ -> update(metadata) }
            CardFormat.Charx -> update(decodeMetadata(Charx.metadata(bytes, MAX_METADATA_BYTES)))
                ?.let { Charx.replaceMetadata(bytes, it) } ?: bytes
            CardFormat.Json -> update(decodeMetadata(bytes)) ?: bytes
        }
        require(updated.size <= MAX_FILE_BYTES)
        return updated
    }

    private fun JSONObject.writeCardTags(data: JSONObject, tags: JSONArray) {
        val original = data.optJSONArray("tags")
        if (original != null && optJSONArray("tags")?.toString() == original.toString()) put("tags", tags)
        data.put("tags", tags)
    }

    fun withPortrait(bytes: ByteArray, portrait: ByteArray): ByteArray {
        require(portrait.size <= MAX_PORTRAIT_BYTES && isPng(portrait))
        val target = pngLayout(portrait)
        require(target.cards.isEmpty() && target.assets.isEmpty() && target.endOffset + 12 == portrait.size)
        read(bytes)
        val format = format(bytes)
        if (format == CardFormat.Charx) return Charx.replacePortrait(bytes, portrait, MAX_METADATA_BYTES)
        val output = ByteArrayOutputStream(portrait.size)
        output.write(portrait, 0, target.endOffset)
        when (format) {
            CardFormat.Png -> {
                val original = pngLayout(bytes)
                val ranges = original.cards.map { (it.start - 8) until (it.end + 4) } + original.assets
                for (range in ranges.sortedBy { it.first }) {
                    output.write(bytes, range.first, range.last - range.first + 1)
                }
            }
            CardFormat.Json -> {
                val metadata = decodeMetadata(bytes)
                val keyword = if (JSONObject(metadata).isV3Card()) "ccv3" else "chara"
                output.writePngCardChunk((keyword + '\u0000').encodeToByteArray(), metadata.encodeToByteArray())
            }
            CardFormat.Charx -> error("CHARX portraits are stored in the archive.")
        }
        output.write(portrait, target.endOffset, 12)
        return output.toByteArray().also { require(it.size <= MAX_FILE_BYTES) }
    }

    fun applyLoreEdit(bytes: ByteArray, edit: EmbeddedLoreEdit): ByteArray = when (edit) {
        is EmbeddedLoreEdit.Add -> addEmbeddedLore(bytes, edit.details)
        is EmbeddedLoreEdit.Update -> editEmbeddedLore(bytes, edit.index, edit.details)
        is EmbeddedLoreEdit.SetEnabled -> setEmbeddedLoreEnabled(bytes, edit.index, edit.enabled)
        is EmbeddedLoreEdit.SetEntriesEnabled -> setEmbeddedLoreEntriesEnabled(bytes, edit.indices, edit.enabled)
        is EmbeddedLoreEdit.Remove -> removeEmbeddedLore(bytes, edit.index)
        is EmbeddedLoreEdit.SetBookSettings -> editEmbeddedBookSettings(bytes, edit.settings)
    }

    private fun editEmbeddedBookSettings(bytes: ByteArray, settings: WorldInfoSettings): ByteArray =
        rewriteEmbeddedLore(bytes) { root, card, alternate ->
            require(card.canEditEmbeddedLoreSettings && settings.scanDepth in 0..MAX_LORE_SCAN_DEPTH && settings.tokenBudget >= 0)
            val changeDepth = settings.scanDepth != card.scanDepth
            val changeRecursion = settings.recursive != card.recursiveLore
            val changeBudget = settings.tokenBudget != card.loreTokenBudget
            if (!changeDepth && !changeRecursion && !changeBudget) return@rewriteEmbeddedLore false

            fun update(document: JSONObject) {
                val book = document.getOrCreateEmbeddedBook()
                if (changeDepth) book.put("scan_depth", settings.scanDepth)
                if (changeRecursion) book.put("recursive_scanning", settings.recursive)
                if (changeBudget) book.put("token_budget", settings.tokenBudget)
            }
            update(root)
            alternate?.takeIf { it.isSameCharacterAs(root) && it.canEditEmbeddedBookSettings() }?.let(::update)
            true
        }

    fun setEmbeddedLoreEnabled(bytes: ByteArray, index: Int, enabled: Boolean): ByteArray =
        updateEmbeddedLore(bytes, index) { entry ->
            if (entry.enabled == enabled) emptyMap() else mapOf("enabled" to enabled)
        }

    private fun setEmbeddedLoreEntriesEnabled(bytes: ByteArray, indices: Set<Int>, enabled: Boolean): ByteArray =
        rewriteEmbeddedLore(bytes) { root, card, alternate ->
            val selected = card.embeddedLore.filter { it.index in indices }
            require(selected.size == indices.size)
            val changed = selected.filter { it.enabled != enabled }
            require(!enabled || changed.all { it.editableDetails().canEnable })
            if (changed.isEmpty()) return@rewriteEmbeddedLore false

            val entries = requireNotNull(root.embeddedEntries())
            val mirror = alternate?.embeddedEntries()
            val update = mapOf("enabled" to enabled)
            for (entry in changed) {
                entries.getJSONObject(entry.index).applyEmbeddedChanges(update)
                val mirrorIndex = entries.mirroredEntryIndex(entry.index, mirror)
                if (mirrorIndex != null) requireNotNull(mirror).getJSONObject(mirrorIndex).applyEmbeddedChanges(update)
            }
            true
        }

    fun editEmbeddedLore(bytes: ByteArray, index: Int, details: WorldInfoEntryDetails): ByteArray =
        updateEmbeddedLore(bytes, index, details.rules) { entry ->
            val before = entry.editableDetails()
            require(details.validFor(before))
            buildMap {
                if (details.title != before.title) put("name", details.title)
                if (details.keywords != before.keywords) put("keys", JSONArray(details.keywords))
                if (details.content != before.content) put("content", details.content)
                if (details.enabled != before.enabled) put("enabled", details.enabled)
                if (details.alwaysOn != before.alwaysOn) put("constant", details.alwaysOn)
            }
        }

    fun addEmbeddedLore(bytes: ByteArray, details: WorldInfoEntryDetails): ByteArray {
        require(details.validFor(null))
        return rewriteEmbeddedLore(bytes) { root, card, alternate ->
            require(card.canAddEmbeddedLore)
            val mirror = alternate?.takeIf { it.isSameCharacterAs(root) && it.canAppendEmbeddedEntry() }
            val entries = root.getOrCreateEmbeddedEntries()
            val mirroredEntries = mirror?.getOrCreateEmbeddedEntries()
            val existing = entries.embeddedObjects() + mirroredEntries?.embeddedObjects().orEmpty()
            val usedIds = existing.mapNotNullTo(mutableSetOf()) { it.embeddedEntryId() }
            // Keep authored IDs outside the indices used as fallback IDs by importers.
            val id = generateSequence(MAX_EMBEDDED_LORE_ENTRIES) { it + 1 }.first { it.toString() !in usedIds }
            val order = existing.maxOfOrNull { it.optInt("insertion_order") }?.coerceAtLeast(100) ?: 100
            fun newEntry() = JSONObject()
                .put("id", id)
                .put("name", details.title)
                .put("comment", details.title)
                .put("keys", JSONArray(details.keywords))
                .put("content", details.content)
                .put("enabled", details.enabled)
                .put("constant", details.alwaysOn)
                .put("insertion_order", order)
                .put("position", "before_char")
                .put("extensions", JSONObject())
                .apply { updateLoreRules(standalone = null, embedded = this, WorldInfoEntryRules(), details.rules) }
            entries.put(newEntry().apply { if (root.isV3Card()) put("use_regex", false) })
            mirroredEntries?.put(newEntry().apply { if (mirror?.isV3Card() == true) put("use_regex", false) })
            true
        }
    }

    fun removeEmbeddedLore(bytes: ByteArray, index: Int): ByteArray =
        rewriteEmbeddedLore(bytes) { root, card, alternate ->
            require(card.embeddedLore.any { it.index == index })
            val entries = requireNotNull(root.embeddedEntries())
            val mirror = alternate?.embeddedEntries()
            val mirrorIndex = entries.mirroredEntryIndex(index, mirror)
            entries.remove(index)
            if (mirrorIndex != null) mirror?.remove(mirrorIndex)
            true
        }

    private fun updateEmbeddedLore(
        bytes: ByteArray,
        index: Int,
        rules: WorldInfoEntryRules? = null,
        changesFor: (EmbeddedLoreEntry) -> Map<String, Any>,
    ): ByteArray = rewriteEmbeddedLore(bytes) { root, card, alternate ->
        val entry = card.embeddedLore.first { it.index == index }
        val changes = changesFor(entry)
        val updatedRules = rules ?: entry.rules
        if (changes.isEmpty() && updatedRules == entry.rules) return@rewriteEmbeddedLore false

        val entries = requireNotNull(root.embeddedEntries())
        val mirror = alternate?.embeddedEntries()
        val mirrorIndex = entries.mirroredEntryIndex(index, mirror)
        fun update(item: JSONObject, fields: Map<String, Any> = changes) {
            item.applyEmbeddedChanges(fields)
            updateLoreRules(standalone = null, embedded = item, entry.rules, updatedRules)
        }
        update(entries.getJSONObject(index))
        if (mirrorIndex != null) {
            val item = requireNotNull(mirror).getJSONObject(mirrorIndex)
            val mirrorUsesRegex = alternate?.isV3Card() == true && item.optBoolean("use_regex")
            val keysUseRegex = entry.keyFormat == LoreKeyFormat.CardRegex
            // Keep the other card format's own keywords when it uses a different matching mode.
            update(item, if (keysUseRegex == mirrorUsesRegex) changes else changes - "keys")
        }
        true
    }

    private fun rewriteEmbeddedLore(
        bytes: ByteArray,
        edit: (root: JSONObject, card: CharacterCard, alternate: JSONObject?) -> Boolean,
    ): ByteArray {
        require(bytes.size <= MAX_FILE_BYTES)
        val format = format(bytes)
        val png = if (format == CardFormat.Png) readPrimaryPngCard(bytes) else null
        val metadata = when (format) {
            CardFormat.Png -> requireNotNull(png).metadata
            CardFormat.Charx -> decodeMetadata(Charx.metadata(bytes, MAX_METADATA_BYTES))
            CardFormat.Json -> decodeMetadata(bytes.also { require(it.size <= MAX_METADATA_BYTES) })
        }
        val root = readCardDocument(metadata).upgradeLegacyCard()
        val card = png?.card ?: parseJson(root, requireV3 = format == CardFormat.Charx)
        val alternate = png?.let {
            findPngCards(bytes).firstOrNull { chunk -> chunk != png.chunk }?.let { chunk ->
                try {
                    readCardDocument(chunkMetadata(bytes, chunk)).also { parseJson(it, chunk.requireV3) }
                } catch (_: Exception) {
                    null
                }
            }
        }
        val previousAlternate = alternate?.toString()
        if (!edit(root, card, alternate)) return bytes

        val changed = root.encodedMetadata()
        val updated = when (format) {
            CardFormat.Json -> changed
            CardFormat.Charx -> Charx.replaceMetadata(bytes, changed)
            CardFormat.Png -> {
                val changedAlternate = alternate?.takeIf { it.toString() != previousAlternate }?.encodedMetadata()
                updatePng(bytes) { _, chunk -> if (chunk == png?.chunk) changed else changedAlternate }
            }
        }
        require(updated.size <= MAX_FILE_BYTES)
        return updated
    }

    private fun JSONObject.applyEmbeddedChanges(changes: Map<String, Any>) {
        changes.forEach { (field, value) ->
            if (field == "name") {
                if (has("name")) put("name", value)
                put("comment", value)
            } else if (field != "enabled" || optBoolean("enabled", true) != value) {
                put(field, value)
            }
        }
    }

    private fun JSONObject.encodedMetadata(): ByteArray =
        toString().encodeToByteArray().also { require(it.size <= MAX_METADATA_BYTES) }

    private fun JSONObject.embeddedEntries() =
        getJSONObject("data").optJSONObject("character_book")?.optJSONArray("entries")

    private fun JSONObject.isV3Card() = optString("spec") == "chara_card_v3"

    private fun JSONObject.isSameCharacterAs(other: JSONObject): Boolean =
        getJSONObject("data").text("name").trim() == other.getJSONObject("data").text("name").trim()

    private fun JSONObject.canEditEmbeddedBookSettings(): Boolean {
        val data = getJSONObject("data")
        return data.isNull("character_book") || data.optJSONObject("character_book") != null
    }

    private fun JSONObject.canAppendEmbeddedEntry(): Boolean {
        val data = getJSONObject("data")
        val book = data.optJSONObject("character_book") ?: return data.isNull("character_book")
        val entries = book.optJSONArray("entries") ?: return book.isNull("entries")
        return entries.length() < MAX_EMBEDDED_LORE_ENTRIES
    }

    private fun JSONObject.getOrCreateEmbeddedBook(): JSONObject {
        val data = getJSONObject("data")
        return data.optJSONObject("character_book") ?: JSONObject()
            .put("entries", JSONArray()).put("extensions", JSONObject())
            .also { data.put("character_book", it) }
    }

    private fun JSONObject.getOrCreateEmbeddedEntries(): JSONArray {
        val book = getOrCreateEmbeddedBook()
        if (book.isNull("extensions")) book.put("extensions", JSONObject())
        return book.optJSONArray("entries") ?: JSONArray().also { book.put("entries", it) }
    }

    private fun JSONArray.embeddedObjects(): List<JSONObject> = (0 until length()).mapNotNull(::optJSONObject)

    private fun JSONArray.mirroredEntryIndex(index: Int, mirror: JSONArray?): Int? {
        if (mirror == null) return null
        val source = getJSONObject(index)
        if (matchingEmbeddedEntryIndices(source).singleOrNull() != index) return null
        return mirror.matchingEmbeddedEntryIndices(source).singleOrNull()
    }

    private fun JSONArray.matchingEmbeddedEntryIndices(source: JSONObject): List<Int> {
        val sourceId = source.embeddedEntryId()
        val content = source.opt("content")
        val keys = source.optJSONArray("keys")?.toString().orEmpty()
        val secondary = source.optJSONArray("secondary_keys")?.toString() ?: "[]"
        val matches = (0 until length()).filter { index ->
            val entry = optJSONObject(index) ?: return@filter false
            val id = entry.embeddedEntryId()
            (id == null || sourceId == null || id == sourceId) &&
                entry.opt("content") == content && entry.optJSONArray("keys")?.toString().orEmpty() == keys &&
                (entry.optJSONArray("secondary_keys")?.toString() ?: "[]") == secondary &&
                entry.optBoolean("selective") == source.optBoolean("selective") &&
                entry.optBoolean("constant") == source.optBoolean("constant")
        }
        if (sourceId == null) return matches
        return matches.filter { getJSONObject(it).embeddedEntryId() == sourceId }.ifEmpty { matches }
    }

    private fun JSONObject.embeddedEntryId(): String? =
        opt("id").takeIf { it is Number || it is String }?.toString()

    private fun CharacterDetails.validated(): CharacterDetails {
        val title = name.singleLineName()
        require(title.isNotEmpty() && name.length <= MAX_NAME_LENGTH)
        require(listOfNotNull(description, opening, personality, scenario, examples, systemPrompt, postHistory)
            .all { it.length <= MAX_TEXT_LENGTH })
        require(note == null || note.content.length <= MAX_TEXT_LENGTH && note.depth in 0..CharacterNote.MAX_DEPTH)
        return copy(name = title, opening = opening.ifBlank { "" }, tags = tags?.asSequence()?.normalizedTags())
    }

    private fun Sequence<String>.normalizedTags(): List<String> =
        map(String::trim).filter(String::isNotEmpty).distinctBy(String::lowercase).toList()

    private fun JSONObject.writeCharacterNote(note: CharacterNote) {
        val extensions = optJSONObject("extensions") ?: JSONObject().also { put("extensions", it) }
        val field = extensions.optJSONObject("depth_prompt") ?: JSONObject().also { extensions.put("depth_prompt", it) }
        field.put("prompt", note.content).put("depth", note.depth).put("role", note.role.wireRole)
    }

    private fun String.singleLineName() = lineSequence().joinToString(" ").trim()

    private fun List<String>.validatedGreetings(limit: Int) = filter { it.isNotBlank() }.also { greetings ->
        require(greetings.size <= limit && greetings.all { it.length <= MAX_TEXT_LENGTH })
    }

    private fun JSONArray.editableGreetingIndices(): List<Int> = (0 until minOf(length(), 64)).filter { index ->
        val greeting = opt(index) as? String
        greeting != null && greeting.isNotBlank() && greeting.length <= MAX_TEXT_LENGTH
    }.take(MAX_GREETINGS)

    fun read(bytes: ByteArray): CharacterCard {
        require(bytes.size <= MAX_FILE_BYTES)
        return when (format(bytes)) {
            CardFormat.Png -> readPngCard(bytes)
            CardFormat.Charx -> parseJson(decodeMetadata(Charx.metadata(bytes, MAX_METADATA_BYTES)), requireV3 = true)
            CardFormat.Json -> fromJson(decodeMetadata(bytes.also { require(it.size <= MAX_METADATA_BYTES) }))
        }
    }

    internal fun promptMetadata(bytes: ByteArray): ByteArray {
        require(bytes.size <= MAX_FILE_BYTES)
        return when (format(bytes)) {
            CardFormat.Png -> readPrimaryPngCard(bytes).metadata.encodeToByteArray()
            CardFormat.Charx -> Charx.metadata(bytes, MAX_METADATA_BYTES).also { parseJson(decodeMetadata(it), requireV3 = true) }
            CardFormat.Json -> bytes.also { require(it.size <= MAX_METADATA_BYTES) }
        }
    }

    fun readPastedJson(text: CharSequence): Pair<ByteArray, CharacterCard> {
        require(text.length <= MAX_METADATA_BYTES)
        val copied = text.trim().toString().removePrefix("\uFEFF").trimStart()
        val json = if (copied.startsWith("```")) {
            val firstLineEnd = copied.indexOf('\n')
            require(firstLineEnd >= 3 && copied.endsWith("\n```") && firstLineEnd < copied.length - 4)
            val language = copied.substring(3, firstLineEnd).trim()
            require(language.isEmpty() || language.equals("json", ignoreCase = true))
            copied.substring(firstLineEnd + 1, copied.length - 3).trim()
        } else copied
        val bytes = json.encodeToByteArray(throwOnInvalidSequence = true)
        require(bytes.size <= MAX_METADATA_BYTES)
        return bytes to parseJson(json, requireV3 = false)
    }

    private fun readPngCard(bytes: ByteArray): CharacterCard = readPrimaryPngCard(bytes).card

    private fun readPrimaryPngCard(bytes: ByteArray): PngCard {
        val chunks = findPngCards(bytes)
        val first = chunks.first()
        try {
            val metadata = chunkMetadata(bytes, first)
            return PngCard(first, metadata, parseJson(metadata, first.requireV3))
        } catch (failure: Exception) {
            if (chunks.size < 2) throw failure
            val fallback = chunks[1]
            val metadata = chunkMetadata(bytes, fallback)
            return PngCard(fallback, metadata, parseJson(metadata, requireV3 = false).copy(hasUnsupportedFeatures = true))
        }
    }

    private fun findPngCards(bytes: ByteArray): List<TextChunk> =
        pngLayout(bytes).cards.also { require(it.isNotEmpty()) }

    private fun pngLayout(bytes: ByteArray): PngLayout {
        val chunks = ByteBuffer.wrap(bytes).apply { position(pngSignature.size) }
        val assets = mutableListOf<IntRange>()
        var v2: TextChunk? = null
        var v3: TextChunk? = null
        while (chunks.remaining() >= 12) {
            val length = chunks.int
            val type = chunks.int
            require(length >= 0 && length <= chunks.remaining() - 4)
            val start = chunks.position()
            val end = start + length
            if (type == PNG_TEXT) {
                when (cardKeyword(bytes, start, length)) {
                    "chara" -> {
                        require(v2 == null)
                        v2 = TextChunk(start, start + 6, end, requireV3 = false)
                    }
                    "ccv3" -> {
                        require(v3 == null)
                        v3 = TextChunk(start, start + 5, end, requireV3 = true)
                    }
                    else -> if (length > pngAssetPrefix.size &&
                        pngAssetPrefix.indices.all { bytes[start + it] == pngAssetPrefix[it] }
                    ) {
                        assets += (start - 8) until (end + 4)
                    }
                }
            }
            if (type == PNG_END) {
                require(length == 0)
                return PngLayout(listOfNotNull(v3, v2), assets, start - 8)
            }
            chunks.position(end + 4)
        }
        error("Incomplete PNG")
    }

    private fun cardKeyword(bytes: ByteArray, start: Int, length: Int): String? {
        val nameLength = when {
            length > 4 && bytes[start + 4] == 0.toByte() -> 4
            length > 5 && bytes[start + 5] == 0.toByte() -> 5
            else -> return null
        }
        return bytes.decodeToString(start, start + nameLength).lowercase()
    }

    @OptIn(ExperimentalEncodingApi::class)
    private fun chunkMetadata(bytes: ByteArray, chunk: TextChunk): String {
        require(chunk.end - chunk.payload <= (MAX_METADATA_BYTES + 2) / 3 * 4)
        val crc = CRC32().apply { update(bytes, chunk.start - 4, chunk.end - chunk.start + 4) }
        require(crc.value.toInt() == ByteBuffer.wrap(bytes).getInt(chunk.end))
        val encoded = bytes.decodeToString(chunk.payload, chunk.end, throwOnInvalidSequence = true)
        val decoded = Base64.decode(encoded)
        require(decoded.size <= MAX_METADATA_BYTES)
        return decodeMetadata(decoded)
    }

    private fun decodeMetadata(bytes: ByteArray) = bytes.decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF")

    @OptIn(ExperimentalEncodingApi::class)
    private fun updatePng(bytes: ByteArray, update: (String, TextChunk) -> ByteArray?): ByteArray {
        val output = ByteArrayOutputStream(bytes.size)
        var start = 0
        for (chunk in findPngCards(bytes).sortedBy { it.start }) {
            val metadata = try {
                chunkMetadata(bytes, chunk).also { parseJson(it, chunk.requireV3) }
            } catch (_: Exception) {
                // The other representation is valid. Keep this unreadable chunk as supplied.
                continue
            }
            val updated = update(metadata, chunk) ?: continue
            output.write(bytes, start, chunk.start - 8 - start)
            output.writePngCardChunk(bytes.copyOfRange(chunk.start, chunk.payload), updated)
            start = chunk.end + 4
        }
        output.write(bytes, start, bytes.size - start)
        return output.toByteArray()
    }

    @OptIn(ExperimentalEncodingApi::class)
    private fun ByteArrayOutputStream.writePngCardChunk(keyword: ByteArray, metadata: ByteArray) {
        val encoded = Base64.encodeToByteArray(metadata)
        val header = ByteBuffer.allocate(8).putInt(keyword.size + encoded.size).putInt(PNG_TEXT).array()
        val crc = CRC32().apply {
            update(header, 4, 4)
            update(keyword)
            update(encoded)
        }
        write(header)
        write(keyword)
        write(encoded)
        write(ByteBuffer.allocate(4).putInt(crc.value.toInt()).array())
    }

    fun fromJson(metadata: String): CharacterCard = parseJson(metadata, requireV3 = false)

    private fun parseJson(metadata: String, requireV3: Boolean): CharacterCard =
        parseJson(readCardDocument(metadata), requireV3)

    private fun readCardDocument(metadata: String): JSONObject {
        require('\u0000' !in metadata)
        val parser = JSONTokener(metadata)
        val document = parser.nextValue() as? JSONObject ?: throw IllegalArgumentException("Character card must be an object")
        require(parser.nextClean() == '\u0000')
        return document
    }

    private fun parseJson(document: JSONObject, requireV3: Boolean): CharacterCard {
        val root = if (requireV3) document else document.upgradeLegacyCard()
        val spec = root.optString("spec")
        val version = root.optString("spec_version")
        val isV3 = spec == "chara_card_v3"
        val v3Version = if (isV3) version.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 } else null
        require(if (isV3) v3Version != null else !requireV3 && spec == "chara_card_v2" && version == "2.0")
        val data = root.getJSONObject("data")
        val name = data.text("name").trim().take(MAX_NAME_LENGTH)
        require(name.isNotEmpty())
        val book = data.optJSONObject("character_book")
        val entries = book?.optJSONArray("entries")
        val cardExtensions = data.optJSONObject("extensions")
        var unsupported = (isV3 && v3Version != 3.0) ||
            cardExtensions?.keys()?.asSequence()?.any { it != "depth_prompt" } == true ||
            (entries?.length() ?: 0) > MAX_EMBEDDED_LORE_ENTRIES
        val embeddedLore = mutableListOf<EmbeddedLoreEntry>()
        val lore = buildList {
            repeat(minOf(entries?.length() ?: 0, MAX_EMBEDDED_LORE_ENTRIES)) { index ->
                val item = entries?.optJSONObject(index) ?: return@repeat
                val enabled = item.optBoolean("enabled", true)
                val rawRegex = isV3 && item.optBoolean("use_regex")
                val keyFormat = if (rawRegex) LoreKeyFormat.CardRegex else LoreKeyFormat.Literal
                val keywords = item.strings("keys", trim = !rawRegex)
                val extensions = item.optJSONObject("extensions")
                val selectiveLogic = extensions?.optInt("selectiveLogic", 0) ?: 0
                val matching = WorldInfoMatching(
                    caseSensitive = (extensions?.opt("case_sensitive") as? Boolean) ?: item.optBoolean("case_sensitive"),
                    wholeWords = !rawRegex && extensions?.optBoolean("match_whole_words") == true,
                    scanDepth = extensions?.optInt("scan_depth", -1)?.takeIf { it >= 0 }?.coerceAtMost(MAX_LORE_SCAN_DEPTH),
                    secondaryKeywords = if (!rawRegex && item.optBoolean("selective")) item.strings("secondary_keys") else emptyList(),
                    secondaryRule = secondaryLoreRule(selectiveLogic),
                )
                val content = item.text("content")
                val unsupportedText = isV3 && (
                    keyFormat.hasUnsupportedRegex(keywords, matching.caseSensitive) ||
                        content.lineSequence().any { it.trimStart().startsWith("@@") }
                )
                val alwaysOn = !rawRegex && item.optBoolean("constant")
                val title = item.text("name").ifBlank { item.text("comment") }.take(MAX_NAME_LENGTH)
                val position = item.text("position")
                val knownPosition = position.isEmpty() || position == "before_char" || position == "after_char"
                val fallback = if (position == "after_char") LorePosition.AfterCharacter else LorePosition.BeforeCharacter
                val placement = if (extensions != null && !extensions.isNull("position")) {
                    extensions.sillyTavernLorePosition(fallback, outletKey = "outlet_name")
                } else fallback.takeIf { knownPosition }
                val inclusion = extensions?.readLoreInclusion(embedded = true) ?: LoreInclusion()
                val order = item.optInt("insertion_order")
                val rules = WorldInfoEntryRules(
                    position = placement,
                    matchSources = extensions?.loreSources(embeddedLoreSources).orEmpty(),
                    generationTriggers = extensions?.sillyTavernTriggers().orEmpty(),
                    matching = matching,
                    excludeRecursion = extensions?.optBoolean("exclude_recursion") == true,
                    preventRecursion = extensions?.optBoolean("prevent_recursion") == true,
                    recursionDelayLevel = extensions?.readRecursionDelay("delay_until_recursion") ?: 0,
                    activationDelay = extensions?.readLoreActivationDelay() ?: 0,
                    inclusion = inclusion,
                    insertionOrder = order.takeIf { inclusion.groups.isNotEmpty() && !item.isNull("insertion_order") },
                    chance = extensions?.readLoreActivationChance() ?: LoreActivationChance(),
                    timing = extensions?.readLoreTiming() ?: LoreTiming(),
                    ignoreBudget = extensions?.optBoolean("ignore_budget") == true,
                    speakerFilter = readLoreSpeakerFilter(extensions ?: item, item.takeIf { extensions != null }),
                )
                val skipped = unsupportedText || rules.speakerFilter.mode == LoreSpeakerMode.Imported ||
                    placement == null && extensions?.optInt("position") == 7
                embeddedLore += EmbeddedLoreEntry(
                    index, title,
                    keywords, content, enabled, alwaysOn, skipped, rules, keyFormat,
                )
                if (!enabled) return@repeat
                if (skipped) {
                    unsupported = true
                    return@repeat
                }
                if (!knownPosition || placement == null ||
                    extensions?.keys()?.asSequence()?.any { it !in supportedLoreExtensions } == true ||
                    rules.generationTriggers.any { it !in supportedLoreTriggers } ||
                    (matching.secondaryKeywords.isNotEmpty() && selectiveLogic !in 0..3)
                ) unsupported = true
                add(
                    LoreEntry(
                        keywords = keywords,
                        secondary = matching.secondaryKeywords,
                        content = content,
                        alwaysOn = alwaysOn,
                        caseSensitive = matching.caseSensitive,
                        order = order,
                        position = rules.position ?: fallback,
                        scanDepth = matching.scanDepth,
                        matchWholeWords = matching.wholeWords,
                        secondaryRule = matching.secondaryRule,
                        excludeRecursion = rules.excludeRecursion,
                        preventRecursion = rules.preventRecursion,
                        matchSources = rules.matchSources,
                        generationTriggers = rules.generationTriggers,
                        title = title,
                        recursionDelayLevel = rules.recursionDelayLevel,
                        keyFormat = keyFormat,
                        activationDelay = rules.activationDelay,
                        inclusion = rules.inclusion,
                        activationPercent = rules.chance.effectivePercent,
                        timing = rules.timing,
                        ignoreBudget = rules.ignoreBudget,
                        speakerFilter = rules.speakerFilter,
                        sourceEntryId = index.toString(),
                        budgetPriority = item.readLoreInteger("priority"),
                        timingKey = if (rules.timing.isTimed) {
                            timedLoreKey("card:$name:${data.text("creator")}", item.embeddedEntryId() ?: index.toString(), item)
                        } else null,
                    ),
                )
            }
        }.sortedBy { it.order }
        val opening = data.text("first_mes")
        return CharacterCard(
            name = name,
            greetings = (listOf(opening) + data.strings("alternate_greetings"))
                .filter { it.isNotBlank() }.distinct().take(MAX_GREETINGS),
            description = data.text("description"),
            personality = data.text("personality"),
            scenario = data.text("scenario"),
            examples = data.text("mes_example"),
            systemPrompt = data.text("system_prompt"),
            postHistory = data.text("post_history_instructions"),
            lore = lore,
            scanDepth = (book?.optInt("scan_depth", 4) ?: 4).coerceIn(0, MAX_LORE_SCAN_DEPTH),
            hasUnsupportedFeatures = unsupported,
            chatName = if (isV3) data.text("nickname").trim().take(MAX_NAME_LENGTH).ifBlank { name } else name,
            recursiveLore = book?.optBoolean("recursive_scanning") == true,
            loreTokenBudget = book?.readLoreInteger("token_budget")?.coerceAtLeast(0) ?: 0,
            opening = opening,
            alternateGreetings = data.optJSONArray("alternate_greetings")?.let { array ->
                array.editableGreetingIndices().map(array::getString)
            }.orEmpty(),
            tags = data.optJSONArray("tags")?.let { array ->
                (0 until array.length()).asSequence().mapNotNull { array.opt(it) as? String }.normalizedTags()
            }.orEmpty(),
            creator = cleanConversationTitle(data.text("creator")),
            characterVersion = cleanConversationTitle(data.text("character_version")),
            creatorNotes = data.text("creator_notes"),
            note = cardExtensions?.optJSONObject("depth_prompt")?.readCharacterNote(),
            localizedCreatorNotes = if (isV3) data.localizedNotes() else emptyMap(),
            embeddedLore = embeddedLore,
            canAddEmbeddedLore = root.canAppendEmbeddedEntry(),
            canEditEmbeddedLoreSettings = root.canEditEmbeddedBookSettings(),
            groupOnlyGreetings = if (isV3) data.strings("group_only_greetings").distinct().take(MAX_GREETINGS) else emptyList(),
        )
    }

    private fun JSONObject.readCharacterNote(): CharacterNote? {
        val content = text("prompt").takeIf(String::isNotBlank) ?: return null
        val depth = optInt("depth", CharacterNote.DEFAULT_DEPTH).coerceIn(0, CharacterNote.MAX_DEPTH)
        val role = when (val value = opt("role")) {
            is String -> LoreRole.entries.find { it.wireRole == value }
            is Number -> LoreRole.entries.find { it.ordinal.toDouble() == value.toDouble() }
            else -> null
        } ?: LoreRole.System
        return CharacterNote(content, depth, role)
    }

    private fun JSONObject.localizedNotes(): Map<String, String> {
        val notes = optJSONObject("creator_notes_multilingual") ?: return emptyMap()
        return buildMap {
            for (key in notes.keys().asSequence().sorted()) {
                val language = key.lowercase()
                if (language.length != 2 || language.any { it !in 'a'..'z' }) continue
                val text = notes.text(key)
                if (text.isNotBlank()) putIfAbsent(language, text)
            }
        }
    }

    private fun JSONObject.text(key: String): String = (opt(key) as? String).orEmpty().take(MAX_TEXT_LENGTH)

    private fun JSONObject.strings(key: String, trim: Boolean = true): List<String> =
        (optJSONArray(key) ?: JSONArray()).let { array ->
            (0 until minOf(array.length(), 64)).mapNotNull { index ->
                val value = array.opt(index) as? String ?: return@mapNotNull null
                (if (trim) value.trim() else value).take(MAX_TEXT_LENGTH).takeIf { it.isNotEmpty() }
            }
        }
}
