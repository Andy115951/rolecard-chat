package app.nicecard.tavern

import org.json.JSONArray
import org.json.JSONObject
import java.nio.ByteBuffer
import java.util.zip.CRC32
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

internal data class CharacterCard(
    val name: String,
    val greetings: List<String>,
    val description: String,
    val personality: String,
    val scenario: String,
    val examples: String,
    val systemPrompt: String,
    val postHistory: String,
    val lore: List<LoreEntry>,
    val scanDepth: Int,
    val hasUnsupportedFeatures: Boolean,
)

internal data class LoreEntry(
    val keywords: List<String>,
    val secondary: List<String>,
    val content: String,
    val alwaysOn: Boolean,
    val caseSensitive: Boolean,
    val order: Int,
    val afterCharacter: Boolean,
) {
    fun isActive(history: String): Boolean {
        if (alwaysOn) return true
        fun includes(key: String) = history.contains(key, ignoreCase = !caseSensitive)
        return keywords.any(::includes) && (secondary.isEmpty() || secondary.any(::includes))
    }
}

internal object CharacterCards {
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

internal data class ChatTurn(val role: String, val content: String)

private val nameMacro = Regex("""\{\{(char|user)\}\}""", RegexOption.IGNORE_CASE)

internal fun addNames(text: String, name: String): String =
    nameMacro.replace(text) { match ->
        if (match.groupValues[1].equals("char", true)) name else "User"
    }

internal fun chatContext(card: CharacterCard?, history: List<ChatTurn>): List<ChatTurn> {
    var remaining = 24_000
    val recent = history.asReversed().takeWhile { turn ->
        remaining -= turn.content.length
        remaining >= 0
    }.asReversed()
    if (card == null) return recent
    val scan = recent.takeLast(card.scanDepth).joinToString("\n") { it.content }
    val activeLore = card.lore.filter { it.isActive(scan) }
    fun lore(after: Boolean) = activeLore.filter { it.afterCharacter == after }
        .joinToString("\n") { it.content }.take(6_000)

    val statement = buildList {
        add(card.systemPrompt.ifBlank { "Roleplay as {{char}}. Stay in character and respond to the latest message." })
        add(lore(false))
        add("Character: {{char}}")
        if (card.description.isNotBlank()) add(card.description)
        if (card.personality.isNotBlank()) add("Personality: ${card.personality}")
        if (card.scenario.isNotBlank()) add("Scenario: ${card.scenario}")
        add(lore(true))
        if (card.examples.isNotBlank()) add("Example dialogue:\n${card.examples}")
        if (card.postHistory.isNotBlank()) add(card.postHistory)
    }.filter { it.isNotBlank() }.joinToString("\n\n")
    return listOf(ChatTurn("system", addNames(statement, card.name))) + recent
}
