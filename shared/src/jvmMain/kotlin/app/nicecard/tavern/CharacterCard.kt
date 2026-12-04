package app.nicecard.tavern

import org.json.JSONArray
import org.json.JSONObject
import java.nio.ByteBuffer
import java.util.zip.CRC32
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

object CharacterCards {
    const val MAX_FILE_BYTES = 12 * 1024 * 1024
    const val MAX_NAME_LENGTH = 100
    const val MAX_TEXT_LENGTH = 12_000
    private const val MAX_METADATA_BYTES = 512 * 1024
    private const val MAX_LORE_SCAN_DEPTH = 12
    private val pngSignature = byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10)
    private val supportedLoreExtensions = setOf(
        "case_sensitive", "match_whole_words", "scan_depth", "selectiveLogic",
        "exclude_recursion", "prevent_recursion",
    )
    private data class TextChunk(val start: Int, val payload: Int, val end: Int)

    fun isPng(bytes: ByteArray) =
        bytes.size >= pngSignature.size && pngSignature.indices.all { bytes[it] == pngSignature[it] }

    fun create(name: String, description: String, greeting: String): ByteArray {
        val title = name.lineSequence().joinToString(" ").trim()
        require(title.isNotEmpty() && name.length <= MAX_NAME_LENGTH)
        require(description.isNotBlank() && description.length <= MAX_TEXT_LENGTH)
        require(greeting.length <= MAX_TEXT_LENGTH)
        val data = JSONObject().apply {
            put("name", title)
            put("description", description)
            put("personality", "")
            put("scenario", "")
            put("first_mes", greeting.ifBlank { "" })
            put("mes_example", "")
            put("creator_notes", "")
            put("system_prompt", "")
            put("post_history_instructions", "")
            put("alternate_greetings", JSONArray())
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
    }

    fun read(bytes: ByteArray): CharacterCard {
        require(bytes.size <= MAX_FILE_BYTES)
        if (isPng(bytes)) return readPngCard(bytes)
        require(bytes.size <= MAX_METADATA_BYTES)
        return fromJson(bytes.decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF"))
    }

    private fun readPngCard(bytes: ByteArray): CharacterCard {
        val chunks = ByteBuffer.wrap(bytes).apply { position(pngSignature.size) }
        var v2: TextChunk? = null
        var v3: TextChunk? = null
        while (chunks.remaining() >= 12) {
            val length = chunks.int
            val type = chunks.int
            require(length >= 0 && length <= chunks.remaining() - 4)
            val start = chunks.position()
            val end = start + length
            if (type == 0x74455874) {
                when (cardKeyword(bytes, start, length)) {
                    "chara" -> {
                        require(v2 == null)
                        v2 = TextChunk(start, start + 6, end)
                    }
                    "ccv3" -> {
                        require(v3 == null)
                        v3 = TextChunk(start, start + 5, end)
                    }
                }
            }
            if (type == 0x49454E44) {
                require(length == 0)
                if (v3 != null) {
                    try {
                        return parseChunk(chunks, v3, requireV3 = true)
                    } catch (failure: Exception) {
                        if (v2 == null) throw failure
                    }
                }
                val fallback = parseChunk(chunks, requireNotNull(v2), requireV3 = false)
                return if (v3 == null) fallback else fallback.copy(hasUnsupportedFeatures = true)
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
    private fun parseChunk(chunks: ByteBuffer, chunk: TextChunk, requireV3: Boolean): CharacterCard {
        val bytes = chunks.array()
        require(chunk.end - chunk.payload <= (MAX_METADATA_BYTES + 2) / 3 * 4)
        val crc = CRC32().apply { update(bytes, chunk.start - 4, chunk.end - chunk.start + 4) }
        require(crc.value.toInt() == chunks.getInt(chunk.end))
        val encoded = bytes.decodeToString(chunk.payload, chunk.end, throwOnInvalidSequence = true)
        val decoded = Base64.decode(encoded)
        require(decoded.size <= MAX_METADATA_BYTES)
        return parseJson(decoded.decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF"), requireV3)
    }

    fun fromJson(metadata: String): CharacterCard = parseJson(metadata, requireV3 = false)

    private fun parseJson(metadata: String, requireV3: Boolean): CharacterCard {
        val root = JSONObject(metadata)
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
        var unsupported = (isV3 && v3Version != 3.0) ||
            data.optJSONObject("extensions")?.length()?.let { it > 0 } == true ||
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
                if ((position.isNotEmpty() && position !in listOf("before_char", "after_char")) ||
                    extensions?.keys()?.asSequence()?.any { it !in supportedLoreExtensions } == true ||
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
                        afterCharacter = position == "after_char",
                        scanDepth = extensions?.optInt("scan_depth", -1)?.takeIf { it >= 0 }?.coerceAtMost(MAX_LORE_SCAN_DEPTH),
                        matchWholeWords = extensions?.optBoolean("match_whole_words") == true,
                        secondaryRule = secondaryLoreRule(selectiveLogic),
                        excludeRecursion = extensions?.optBoolean("exclude_recursion") == true,
                        preventRecursion = extensions?.optBoolean("prevent_recursion") == true,
                    ),
                )
            }
        }.sortedBy { it.order }
        return CharacterCard(
            name = name,
            greetings = (listOf(data.text("first_mes")) + data.strings("alternate_greetings"))
                .filter { it.isNotBlank() }.distinct().take(20),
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
        )
    }

    private fun JSONObject.text(key: String): String = (opt(key) as? String).orEmpty().take(MAX_TEXT_LENGTH)

    private fun JSONObject.strings(key: String): List<String> =
        (optJSONArray(key) ?: JSONArray()).let { array ->
            (0 until minOf(array.length(), 64)).mapNotNull { index ->
                (array.opt(index) as? String)?.trim()?.take(MAX_TEXT_LENGTH)?.takeIf { it.isNotEmpty() }
            }
        }
}
