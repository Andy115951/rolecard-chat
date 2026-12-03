package app.nicecard.tavern

import org.json.JSONArray
import org.json.JSONObject
import java.nio.ByteBuffer
import java.util.zip.CRC32
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

object CharacterCards {
    const val MAX_FILE_BYTES = 12 * 1024 * 1024
    private const val MAX_METADATA_BYTES = 512 * 1024
    private val pngSignature = byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10)

    fun isPng(bytes: ByteArray) =
        bytes.size >= pngSignature.size && pngSignature.indices.all { bytes[it] == pngSignature[it] }

    fun read(bytes: ByteArray): CharacterCard {
        require(bytes.size <= MAX_FILE_BYTES)
        val metadata = if (isPng(bytes)) readPngMetadata(bytes) else {
            require(bytes.size <= MAX_METADATA_BYTES)
            bytes.decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF")
        }
        return fromJson(metadata)
    }

    @OptIn(ExperimentalEncodingApi::class)
    private fun readPngMetadata(bytes: ByteArray): String {
        val chunks = ByteBuffer.wrap(bytes).apply { position(pngSignature.size) }
        var metadata: String? = null
        while (chunks.remaining() >= 12) {
            val length = chunks.int
            val type = chunks.int
            require(length >= 0 && length <= chunks.remaining() - 4)
            val start = chunks.position()
            val end = start + length
            if (type == 0x74455874 && length > 6 &&
                bytes[start] == 99.toByte() && bytes[start + 1] == 104.toByte() &&
                bytes[start + 2] == 97.toByte() && bytes[start + 3] == 114.toByte() &&
                bytes[start + 4] == 97.toByte() && bytes[start + 5] == 0.toByte()
            ) {
                require(metadata == null && length <= MAX_METADATA_BYTES * 4 / 3 + 10)
                val crc = CRC32().apply { update(bytes, start - 4, length + 4) }
                require(crc.value.toInt() == chunks.getInt(end))
                val encoded = bytes.decodeToString(start + 6, end, throwOnInvalidSequence = true)
                val decoded = Base64.decode(encoded)
                require(decoded.size <= MAX_METADATA_BYTES)
                metadata = decoded.decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF")
            }
            if (type == 0x49454E44) {
                require(length == 0)
                return requireNotNull(metadata)
            }
            chunks.position(end + 4)
        }
        error("Incomplete PNG")
    }

    fun fromJson(metadata: String): CharacterCard {
        val root = JSONObject(metadata)
        require(root.optString("spec") == "chara_card_v2" && root.optString("spec_version") == "2.0")
        val data = root.getJSONObject("data")
        val name = data.text("name").trim().take(100)
        require(name.isNotEmpty())
        val book = data.optJSONObject("character_book")
        val entries = book?.optJSONArray("entries")
        var unsupported = data.optJSONObject("extensions")?.length()?.let { it > 0 } == true ||
            book?.optBoolean("recursive_scanning") == true ||
            (entries?.length() ?: 0) > 128
        val lore = buildList {
            repeat(minOf(entries?.length() ?: 0, 128)) { index ->
                val item = entries?.optJSONObject(index) ?: return@repeat
                if (!item.optBoolean("enabled", true)) return@repeat
                val position = item.text("position")
                val secondary = if (item.optBoolean("selective")) item.strings("secondary_keys") else emptyList()
                if ((position.isNotEmpty() && position !in listOf("before_char", "after_char")) ||
                    (item.optJSONObject("extensions")?.length() ?: 0) > 0
                ) unsupported = true
                add(
                    LoreEntry(
                        keywords = item.strings("keys"),
                        secondary = secondary,
                        content = item.text("content"),
                        alwaysOn = item.optBoolean("constant"),
                        caseSensitive = item.optBoolean("case_sensitive"),
                        order = item.optInt("insertion_order"),
                        afterCharacter = position == "after_char",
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
            scanDepth = (book?.optInt("scan_depth", 4) ?: 4).coerceIn(1, 12),
            hasUnsupportedFeatures = unsupported,
        )
    }

    private fun JSONObject.text(key: String): String = (opt(key) as? String).orEmpty().take(12_000)

    private fun JSONObject.strings(key: String): List<String> =
        (optJSONArray(key) ?: JSONArray()).let { array ->
            (0 until minOf(array.length(), 64)).mapNotNull { index ->
                (array.opt(index) as? String)?.trim()?.take(12_000)?.takeIf { it.isNotEmpty() }
            }
        }
}
