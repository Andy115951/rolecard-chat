package app.nicecard.tavern

import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.util.zip.CRC32
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

object CharacterCards {
    const val MAX_FILE_BYTES = 12 * 1024 * 1024
    const val MAX_NAME_LENGTH = 100
    const val MAX_TEXT_LENGTH = 12_000
    const val MAX_ALTERNATE_GREETINGS = 19
    private const val MAX_GREETINGS = MAX_ALTERNATE_GREETINGS + 1
    private const val MAX_METADATA_BYTES = 512 * 1024
    private const val MAX_LORE_SCAN_DEPTH = 12
    private const val PNG_TEXT = 0x74455874
    private val pngSignature = byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10)
    private val supportedLoreExtensions = setOf(
        "case_sensitive", "match_whole_words", "scan_depth", "selectiveLogic",
        "exclude_recursion", "prevent_recursion", "position", "depth", "role", "triggers",
    ) + embeddedLoreSources.keys
    private data class TextChunk(val start: Int, val payload: Int, val end: Int, val requireV3: Boolean)

    fun isPng(bytes: ByteArray) =
        bytes.size >= pngSignature.size && pngSignature.indices.all { bytes[it] == pngSignature[it] }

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
            put("system_prompt", "")
            put("post_history_instructions", "")
            put("alternate_greetings", JSONArray(alternatives))
            put("tags", JSONArray())
            put("creator", "")
            put("character_version", "")
            put("extensions", JSONObject())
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
        }
        if (changes.isEmpty() && alternatives == null) return bytes
        fun update(metadata: String): ByteArray {
            val root = JSONObject(metadata)
            val data = root.getJSONObject("data")
            changes.forEach { (key, value) ->
                if (root.has(key) && root.opt(key) == data.opt(key)) root.put(key, value)
                data.put(key, value)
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
        val updated = if (isPng(bytes)) updatePng(bytes, ::update) else update(decodeMetadata(bytes))
        require(updated.size <= MAX_FILE_BYTES)
        return updated
    }

    private fun CharacterDetails.validated(): CharacterDetails {
        val title = name.singleLineName()
        require(title.isNotEmpty() && name.length <= MAX_NAME_LENGTH)
        require(listOfNotNull(description, opening, personality, scenario, examples).all { it.length <= MAX_TEXT_LENGTH })
        return copy(name = title, opening = opening.ifBlank { "" })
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
        if (isPng(bytes)) return readPngCard(bytes)
        require(bytes.size <= MAX_METADATA_BYTES)
        return fromJson(decodeMetadata(bytes))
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
        require(bytes.size <= MAX_METADATA_BYTES && '\u0000' !in json)
        val parser = JSONTokener(json)
        val root = parser.nextValue() as JSONObject
        require(parser.nextClean() == '\u0000')
        return bytes to parseJson(root, requireV3 = false)
    }

    private fun readPngCard(bytes: ByteArray): CharacterCard {
        val chunks = findPngCards(bytes)
        val first = chunks.first()
        try {
            return parseJson(chunkMetadata(bytes, first), first.requireV3)
        } catch (failure: Exception) {
            if (chunks.size < 2) throw failure
            return parseJson(chunkMetadata(bytes, chunks[1]), requireV3 = false).copy(hasUnsupportedFeatures = true)
        }
    }

    private fun findPngCards(bytes: ByteArray): List<TextChunk> {
        val chunks = ByteBuffer.wrap(bytes).apply { position(pngSignature.size) }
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
                }
            }
            if (type == 0x49454E44) {
                require(length == 0)
                return listOfNotNull(v3, v2).also { require(it.isNotEmpty()) }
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
    private fun updatePng(bytes: ByteArray, update: (String) -> ByteArray): ByteArray {
        val output = ByteArrayOutputStream(bytes.size)
        var start = 0
        for (chunk in findPngCards(bytes).sortedBy { it.start }) {
            val metadata = try {
                chunkMetadata(bytes, chunk).also { parseJson(it, chunk.requireV3) }
            } catch (_: Exception) {
                // The other representation is valid. Keep this unreadable chunk as supplied.
                continue
            }
            val encoded = Base64.encodeToByteArray(update(metadata))
            val keywordSize = chunk.payload - chunk.start
            val header = ByteBuffer.allocate(8).putInt(keywordSize + encoded.size).putInt(PNG_TEXT).array()
            val crc = CRC32().apply {
                update(header, 4, 4)
                update(bytes, chunk.start, keywordSize)
                update(encoded)
            }
            output.write(bytes, start, chunk.start - 8 - start)
            output.write(header)
            output.write(bytes, chunk.start, keywordSize)
            output.write(encoded)
            output.write(ByteBuffer.allocate(4).putInt(crc.value.toInt()).array())
            start = chunk.end + 4
        }
        output.write(bytes, start, bytes.size - start)
        return output.toByteArray()
    }

    fun fromJson(metadata: String): CharacterCard = parseJson(metadata, requireV3 = false)

    private fun parseJson(metadata: String, requireV3: Boolean): CharacterCard = parseJson(JSONObject(metadata), requireV3)

    private fun parseJson(root: JSONObject, requireV3: Boolean): CharacterCard {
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
            cardExtensions?.length()?.let { it > 0 } == true ||
            (entries?.length() ?: 0) > 128
        val lore = buildList {
            repeat(minOf(entries?.length() ?: 0, 128)) { index ->
                val item = entries?.optJSONObject(index) ?: return@repeat
                if (!item.optBoolean("enabled", true)) return@repeat
                val content = item.text("content")
                if (isV3 && (item.optBoolean("use_regex") || content.lineSequence().any { it.trimStart().startsWith("@@") })) {
                    unsupported = true
                    return@repeat
                }
                val position = item.text("position")
                val secondary = if (item.optBoolean("selective")) item.strings("secondary_keys") else emptyList()
                val extensions = item.optJSONObject("extensions")
                val selectiveLogic = extensions?.optInt("selectiveLogic", 0) ?: 0
                val standardPosition = if (position == "after_char") LorePosition.AfterCharacter else LorePosition.BeforeCharacter
                val extendedPosition = extensions?.sillyTavernLorePosition(standardPosition)
                val triggers = extensions?.sillyTavernTriggers().orEmpty()
                if ((position.isNotEmpty() && position !in listOf("before_char", "after_char")) ||
                    (extensions != null && extendedPosition == null) ||
                    extensions?.keys()?.asSequence()?.any { it !in supportedLoreExtensions } == true ||
                    triggers.any { it !in supportedLoreTriggers } ||
                    (secondary.isNotEmpty() && selectiveLogic !in 0..3)
                ) unsupported = true
                add(
                    LoreEntry(
                        keywords = item.strings("keys"),
                        secondary = secondary,
                        content = content,
                        alwaysOn = item.optBoolean("constant"),
                        caseSensitive = (extensions?.opt("case_sensitive") as? Boolean) ?: item.optBoolean("case_sensitive"),
                        order = item.optInt("insertion_order"),
                        position = extendedPosition ?: standardPosition,
                        scanDepth = extensions?.optInt("scan_depth", -1)?.takeIf { it >= 0 }?.coerceAtMost(MAX_LORE_SCAN_DEPTH),
                        matchWholeWords = extensions?.optBoolean("match_whole_words") == true,
                        secondaryRule = secondaryLoreRule(selectiveLogic),
                        excludeRecursion = extensions?.optBoolean("exclude_recursion") == true,
                        preventRecursion = extensions?.optBoolean("prevent_recursion") == true,
                        matchSources = extensions?.loreSources(embeddedLoreSources).orEmpty(),
                        generationTriggers = triggers,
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
            opening = opening,
            alternateGreetings = data.optJSONArray("alternate_greetings")?.let { array ->
                array.editableGreetingIndices().map(array::getString)
            }.orEmpty(),
            tags = data.optJSONArray("tags")?.let { array ->
                (0 until array.length()).mapNotNull { index ->
                    (array.opt(index) as? String)?.trim()?.takeIf(String::isNotEmpty)
                }.distinctBy(String::lowercase)
            }.orEmpty(),
            creator = cleanConversationTitle(data.text("creator")),
            characterVersion = cleanConversationTitle(data.text("character_version")),
            creatorNotes = data.text("creator_notes"),
            depthNote = cardExtensions?.optJSONObject("depth_prompt")?.text("prompt").orEmpty(),
            localizedCreatorNotes = if (isV3) data.localizedNotes() else emptyMap(),
        )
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

    private fun JSONObject.strings(key: String): List<String> =
        (optJSONArray(key) ?: JSONArray()).let { array ->
            (0 until minOf(array.length(), 64)).mapNotNull { index ->
                (array.opt(index) as? String)?.trim()?.take(MAX_TEXT_LENGTH)?.takeIf { it.isNotEmpty() }
            }
        }
}
