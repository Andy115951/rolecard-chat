package app.nicecard.tavern

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ChatBackup(
    val originalCard: ByteArray?,
    val turns: List<ChatTurn>,
    val alternatives: Map<Int, List<String>> = emptyMap(),
    val title: String? = null,
    val userName: String = "",
    val worldInfo: WorldInfo? = null,
    val memory: String = "",
    val userPersona: String = "",
    val generationSettings: GenerationSettings = GenerationSettings(),
    val alternativeSpeakers: Map<Int, List<String?>> = emptyMap(),
    val replyInstructions: String = "",
)

data class ReplyVersion(val content: String, val speakerName: String? = null)

internal fun normalizedSpeaker(value: Any?): String? =
    (value as? String)?.let(::cleanConversationTitle)?.ifBlank { null }

fun replyVersions(current: ReplyVersion, saved: List<ReplyVersion>, replacement: ReplyVersion): List<ReplyVersion> =
    (saved.ifEmpty { listOf(current) } + replacement).filter { it.content.isNotBlank() }.distinctBy { it.content }

fun ChatBackup.versionsAt(index: Int): List<ReplyVersion> {
    val names = alternativeSpeakers[index]
    return alternatives[index].orEmpty().mapIndexed { position, content ->
        ReplyVersion(content, if (names == null) turns[index].speakerName else names[position])
    }
}

fun ChatBackup.freezeAssistantSpeakers(currentName: String): ChatBackup {
    val name = cleanConversationTitle(currentName)
    require(name.isNotEmpty())
    val frozenTurns = turns.map { turn ->
        if (turn.role == "assistant" && turn.speakerName == null) turn.copy(speakerName = name) else turn
    }
    val frozenVariants = buildMap {
        for (index in alternatives.keys) {
            val names = versionsAt(index).map { it.speakerName ?: name }
            if (names.any { it != frozenTurns[index].speakerName }) put(index, names)
        }
    }
    return copy(turns = frozenTurns, alternativeSpeakers = frozenVariants)
}

fun ChatBackup.withReplyVersion(content: String, speakerName: String? = turns.last().speakerName): ChatBackup {
    val last = turns.last()
    require(last.role == "assistant")
    require(content.isNotBlank() && content.length <= ChatBackups.MAX_TURN_CHARS)
    val index = turns.lastIndex
    val versions = replyVersions(ReplyVersion(last.content, last.speakerName), versionsAt(index), ReplyVersion(content, speakerName))
    val selectedName = versions.first { it.content == content }.speakerName
    val names = versions.map { it.speakerName }
    return copy(
        turns = turns.dropLast(1) + last.copy(content = content, speakerName = selectedName),
        alternatives = if (versions.size > 1) alternatives + (index to versions.map { it.content }) else alternatives - index,
        alternativeSpeakers = if (names.any { it != selectedName }) alternativeSpeakers + (index to names)
        else alternativeSpeakers - index,
    )
}

fun ChatBackup.withoutTurn(index: Int): ChatBackup = copy(
    turns = turns.toMutableList().apply { removeAt(index) },
    alternatives = alternatives.withoutPosition(index),
    alternativeSpeakers = alternativeSpeakers.withoutPosition(index),
)

private fun <T> Map<Int, T>.withoutPosition(index: Int): Map<Int, T> = buildMap {
    for ((position, value) in this@withoutPosition) {
        if (position != index) put(if (position < index) position else position - 1, value)
    }
}

object ChatBackups {
    private const val FORMAT = "nicecard-conversation"
    private const val REPLY_VARIANTS_VERSION = 2
    private const val WORLD_INFO_VERSION = 3
    private const val MEMORY_VERSION = 4
    private const val USER_PERSONA_VERSION = 5
    private const val CARD_FREE_PERSONA_VERSION = 6
    private const val MANIFEST = "conversation.json"
    private const val PNG = "card.png"
    private const val JSON = "card.json"
    private const val WORLD_INFO = "world-info.json"
    private const val MAX_METADATA = 16 * 1024 * 1024
    internal const val MAX_TURNS = 20_000
    const val MAX_TURN_CHARS = 256 * 1024
    private val roles = setOf("user", "assistant")

    fun write(destination: OutputStream, backup: ChatBackup) {
        val card = backup.originalCard
        require(card == null || card.size <= CharacterCards.MAX_FILE_BYTES)
        val filename = cardFilename(card)
        val metadata = encodeManifest(backup, filename)
        ZipOutputStream(destination).use { zip ->
            zip.entry(MANIFEST, metadata)
            if (filename != null) zip.entry(filename, requireNotNull(card))
            backup.worldInfo?.let { zip.entry(WORLD_INFO, it.original) }
        }
    }

    fun readOriginalCard(file: File, pngOnly: Boolean = false): ByteArray? = ZipFile(file).use { zip ->
        val png = zip.getEntry(PNG)
        val json = zip.getEntry(JSON)
        require(png == null || json == null)
        val entry = (png ?: json.takeUnless { pngOnly }) ?: return@use null
        require(!entry.isDirectory && entry.size in 1L..CharacterCards.MAX_FILE_BYTES.toLong())
        zip.getInputStream(entry).use { it.readBounded(CharacterCards.MAX_FILE_BYTES) }.also {
            require(CharacterCards.isPng(it) == (png != null))
        }
    }

    suspend fun findMessage(file: File, term: String): ChatMessageMatch? {
        val messages = ZipFile(file).use { readMessages(it.manifest()) }
        val context = currentCoroutineContext()
        for (index in messages.length() - 1 downTo 0) {
            context.ensureActive()
            val turn = readTurn(messages.getJSONObject(index))
            matchChatMessage(index, turn.content, term)?.let { return it }
        }
        return null
    }

    fun worldInfoName(file: File): String? = ZipFile(file).use { zip ->
        if (zip.getEntry(WORLD_INFO) == null) null else zip.manifest().get("worldInfoName") as String
    }

    fun readWorldInfo(file: File): WorldInfo? = ZipFile(file).use { zip ->
        val entry = zip.getEntry(WORLD_INFO) ?: return null
        require(!entry.isDirectory && entry.size in 1L..WorldInfo.MAX_FILE_BYTES.toLong())
        val name = zip.manifest().get("worldInfoName") as String
        val bytes = zip.getInputStream(entry).use { it.readBounded(WorldInfo.MAX_FILE_BYTES) }
        WorldInfo.read(bytes, name)
    }

    internal fun validateImportedMessages(backup: ChatBackup) {
        encodeManifest(backup, cardFilename(backup.originalCard))
    }

    private fun cardFilename(card: ByteArray?): String? =
        card?.let { if (CharacterCards.isPng(it)) PNG else JSON }

    private fun encodeManifest(backup: ChatBackup, filename: String?): ByteArray {
        require(backup.memory.length <= MAX_CONVERSATION_MEMORY_LENGTH)
        require(backup.userPersona.length <= MAX_USER_PERSONA_LENGTH)
        require(backup.replyInstructions.length <= MAX_REPLY_INSTRUCTIONS_LENGTH)
        require(backup.turns.size <= MAX_TURNS)
        val turns = JSONArray()
        require(backup.alternatives.keys.all { it in backup.turns.indices })
        require(backup.alternativeSpeakers.keys.all { it in backup.alternatives })
        var contentLength = 0L
        backup.turns.forEachIndexed { index, turn ->
            require(turn.role in roles && turn.content.length <= MAX_TURN_CHARS)
            contentLength += turn.content.length
            require(contentLength <= MAX_METADATA)
            require(turn.speakerName == null || turn.role == "assistant" && turn.speakerName == normalizedSpeaker(turn.speakerName))
            val message = JSONObject().put("role", turn.role).put("content", turn.content)
                .put("speakerName", turn.speakerName)
            if (turn.bookmarked) message.put("bookmarked", true)
            backup.alternatives[index]?.let { replies ->
                validateAlternatives(turn, replies)
                contentLength += replies.sumOf { it.length.toLong() }
                require(contentLength <= MAX_METADATA)
                message.put("alternatives", JSONArray(replies))
                backup.alternativeSpeakers[index]?.let { names ->
                    require(names.size == replies.size && names[replies.indexOf(turn.content)] == turn.speakerName)
                    require(names.all { it == normalizedSpeaker(it) })
                    message.put("alternativeSpeakers", JSONArray(names.map { it ?: JSONObject.NULL }))
                }
            }
            turns.put(message)
        }
        val memory = backup.memory.takeIf(String::isNotBlank)
        val userPersona = backup.userPersona.takeIf(String::isNotBlank)
        val version = when {
            userPersona != null && filename == null -> CARD_FREE_PERSONA_VERSION
            userPersona != null -> USER_PERSONA_VERSION
            memory != null -> MEMORY_VERSION
            backup.worldInfo != null -> WORLD_INFO_VERSION
            else -> REPLY_VARIANTS_VERSION
        }
        val metadata = JSONObject()
            .put("format", FORMAT)
            .put("version", version)
            .put("card", filename ?: JSONObject.NULL)
            .put("messages", turns)
            .apply {
                backup.title?.let(::cleanConversationTitle)?.takeIf(String::isNotEmpty)?.let { put("title", it) }
                cleanConversationTitle(backup.userName).takeIf(String::isNotEmpty)?.let { put("userName", it) }
                backup.worldInfo?.let { put("worldInfoName", it.name) }
                memory?.let { put("memory", it) }
                userPersona?.let { put("userPersona", it) }
                backup.replyInstructions.takeIf(String::isNotBlank)?.let { put("replyInstructions", it) }
                val generation = backup.generationSettings
                if (generation != GenerationSettings()) {
                    put("generationSettings", JSONObject()
                        .put("temperature", generation.temperature)
                        .put("maxOutputTokens", generation.maxOutputTokens)
                        .put("historyLength", generation.historyLength.storedId)
                        .put("deepSeekThinking", generation.deepSeekThinking.storedId))
                }
            }
            .toString().encodeToByteArray()
        require(metadata.size <= MAX_METADATA)
        return metadata
    }

    fun read(source: InputStream): ChatBackup {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(source).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                require(!entry.isDirectory && entry.name !in entries)
                val limit = when (entry.name) {
                    MANIFEST -> MAX_METADATA
                    PNG, JSON -> {
                        require(PNG !in entries && JSON !in entries)
                        CharacterCards.MAX_FILE_BYTES
                    }
                    WORLD_INFO -> WorldInfo.MAX_FILE_BYTES
                    else -> error("Unexpected backup entry")
                }
                require(entry.size in -1L..limit.toLong())
                entries[entry.name] = zip.readBounded(limit)
                zip.closeEntry()
            }
        }

        val manifest = decodeManifest(entries.getValue(MANIFEST))
        val version = manifest.getInt("version")
        val worldInfo = if (version == WORLD_INFO_VERSION || (version >= MEMORY_VERSION && manifest.has("worldInfoName"))) {
            WorldInfo.read(entries.remove(WORLD_INFO) ?: error("Missing world info"), manifest.get("worldInfoName") as String)
        } else null
        val memory = if (version == MEMORY_VERSION || (version >= USER_PERSONA_VERSION && manifest.has("memory"))) {
            (manifest.get("memory") as String).also {
                require(it.isNotBlank() && it.length <= MAX_CONVERSATION_MEMORY_LENGTH)
            }
        } else ""
        val cardName = manifest.get("card")
        val card = when (cardName) {
            JSONObject.NULL -> {
                require(entries.size == 1)
                null
            }
            PNG, JSON -> {
                require(entries.size == 2)
                val bytes = entries.getValue(cardName as String)
                require(CharacterCards.isPng(bytes) == (cardName == PNG))
                bytes
            }
            else -> error("Unknown card format")
        }
        val userPersona = if (version >= USER_PERSONA_VERSION) {
            require(version != USER_PERSONA_VERSION || card != null)
            (manifest.get("userPersona") as String).also {
                require(it.isNotBlank() && it.length <= MAX_USER_PERSONA_LENGTH)
            }
        } else ""
        val messages = readMessages(manifest)
        val alternatives = mutableMapOf<Int, List<String>>()
        val alternativeSpeakers = mutableMapOf<Int, List<String?>>()
        val turns = List(messages.length()) { index ->
            val message = messages.getJSONObject(index)
            val turn = readTurn(message)
            if (version >= REPLY_VARIANTS_VERSION && message.has("alternatives")) {
                val replies = message.getJSONArray("alternatives")
                require(replies.length() >= 2)
                val values = List(replies.length()) { replies.get(it) as String }
                validateAlternatives(turn, values)
                alternatives[index] = values
                if (message.has("alternativeSpeakers")) {
                    val names = message.getJSONArray("alternativeSpeakers")
                    require(names.length() == replies.length())
                    val speakers = List(names.length()) { normalizedSpeaker(names.opt(it)) }
                    require(speakers[values.indexOf(turn.content)] == turn.speakerName)
                    alternativeSpeakers[index] = speakers
                }
            }
            turn
        }
        val title = (manifest.opt("title") as? String)?.let(::cleanConversationTitle)?.ifBlank { null }
        val userName = (manifest.opt("userName") as? String)?.let(::cleanConversationTitle).orEmpty()
        val generation = if (manifest.has("generationSettings")) {
            val settings = manifest.getJSONObject("generationSettings")
            GenerationSettings(
                temperature = settings.opt("temperature")?.let { (it as Number).toDouble() },
                maxOutputTokens = settings.opt("maxOutputTokens")?.let { it as Int },
                historyLength = HistoryLength.fromId(settings.opt("historyLength") as? String),
                deepSeekThinking = DeepSeekThinking.fromId(settings.opt("deepSeekThinking") as? String),
            )
        } else GenerationSettings()
        val replyInstructions = if (manifest.has("replyInstructions")) {
            (manifest.get("replyInstructions") as String).also { require(it.length <= MAX_REPLY_INSTRUCTIONS_LENGTH) }
        } else ""
        return ChatBackup(
            card, turns, alternatives, title, userName, worldInfo, memory, userPersona, generation, alternativeSpeakers, replyInstructions,
        )
    }

    private fun ZipFile.manifest(): JSONObject {
        val entry = requireNotNull(getEntry(MANIFEST))
        require(entry.size in 1L..MAX_METADATA.toLong())
        return getInputStream(entry).use { decodeManifest(it.readBounded(MAX_METADATA)) }
    }

    private fun decodeManifest(bytes: ByteArray): JSONObject {
        val manifest = JSONObject(bytes.decodeToString(throwOnInvalidSequence = true))
        val version = manifest.get("version")
        require(manifest.get("format") == FORMAT && version is Int && version in 1..CARD_FREE_PERSONA_VERSION)
        return manifest
    }

    private fun readMessages(manifest: JSONObject): JSONArray =
        manifest.getJSONArray("messages").also { require(it.length() <= MAX_TURNS) }

    private fun readTurn(message: JSONObject): ChatTurn {
        val role = message.getString("role")
        val content = message.get("content") as String
        require(role in roles && content.length <= MAX_TURN_CHARS)
        val speakerName = if (role == "assistant") normalizedSpeaker(message.opt("speakerName")) else null
        return ChatTurn(role, content, speakerName, bookmarked = message.opt("bookmarked") == true)
    }

    private fun validateAlternatives(turn: ChatTurn, replies: List<String>) {
        require(turn.role == "assistant" && replies.size >= 2 && turn.content in replies)
        require(replies.all { it.isNotBlank() && it.length <= MAX_TURN_CHARS } && replies.distinct().size == replies.size)
    }

    private fun ZipOutputStream.entry(name: String, bytes: ByteArray) {
        putNextEntry(ZipEntry(name))
        write(bytes)
        closeEntry()
    }
}

fun InputStream.readBounded(limit: Int): ByteArray {
    val result = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val count = read(buffer)
        if (count == -1) return result.toByteArray()
        require(count <= limit - result.size())
        result.write(buffer, 0, count)
    }
}
