package app.nicecard.tavern

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.URLDecoder
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import kotlin.coroutines.cancellation.CancellationException

data class PreparedSillyTavernBackup(
    val file: File,
    val overview: LibraryBackupOverview,
    val skippedFiles: Int,
    val importedImages: Int = 0,
    val skippedImages: Int = 0,
)

object SillyTavernBackup {
    private const val MAX_ARCHIVE_BYTES = 1024L * 1024 * 1024
    private const val MAX_FILES = 10_000
    private const val MAX_GROUP_BYTES = 1024 * 1024
    private const val MAX_SETTINGS_BYTES = 8 * 1024 * 1024

    /** A document provider can return a stream without random access. Keep the source copy private and temporary. */
    suspend fun prepare(
        source: InputStream,
        cache: File,
        encodeImage: ((ByteArray) -> ChatImage)? = null,
    ): PreparedSillyTavernBackup? {
        val snapshot = File.createTempFile("silly-tavern-source-", ".zip", cache)
        try {
            val context = currentCoroutineContext()
            snapshot.outputStream().withArchiveLimit().use { output ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    context.ensureActive()
                    val count = source.read(buffer)
                    if (count == -1) break
                    output.write(buffer, 0, count)
                }
            }
            return prepare(snapshot, cache, encodeImage)
        } finally {
            snapshot.delete()
        }
    }

    suspend fun prepare(
        source: File,
        cache: File? = null,
        encodeImage: ((ByteArray) -> ChatImage)? = null,
    ): PreparedSillyTavernBackup? {
        val context = currentCoroutineContext()
        return ZipFile(source).use { zip ->
            // NiceCard backups can have their index after another entry.
            if (zip.getEntry("conversation.json") != null || zip.getEntry("library.json") != null) return null
            val candidates = zip.entries().asSequence().filter { !it.isDirectory }
                .mapNotNull { entry -> classify(entry)?.let { it to entry } }.take(MAX_FILES + 1).toList()
            if (candidates.none { it.first != Kind.Group }) return null
            val sourceBytes = candidates.sumOf { it.second.size.coerceAtLeast(0) }
            require(candidates.size <= MAX_FILES && sourceBytes <= MAX_ARCHIVE_BYTES)
            val images = encodeImage?.let { ArchiveImages(zip, MAX_ARCHIVE_BYTES - sourceBytes, it, context::ensureActive) }
            var importedImages = 0
            var skippedImages = 0
            require(candidates.map { it.second.name }.toSet().size == candidates.size)
            val byKind = candidates.groupBy({ it.first }, { it.second })
            var skipped = 0
            fun <T : Any> read(entry: ZipEntry, decode: (ZipEntry) -> T): T? {
                context.ensureActive()
                return try {
                    decode(entry)
                } catch (problem: Exception) {
                    if (problem is CancellationException) throw problem
                    skipped++
                    null
                }
            }
            fun cardBytes(entry: ZipEntry) = zip.read(entry, CharacterCards.MAX_FILE_BYTES)

            val settingsFile = byKind[Kind.Settings]?.singleOrNull()
            val settings = settingsFile?.let { entry ->
                read(entry) {
                    JSONObject(zip.read(it, MAX_SETTINGS_BYTES).decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF"))
                }
            }
            val personas = if (settingsFile != null && settings != null) read(settingsFile) { readPersonas(settings) } else null
            if (personas?.incomplete == true) skipped++
            val savedRoles = personas?.byId?.values.orEmpty().map(Persona::role).distinct()
            val userRoleLibrary = UserRoleLibrary(savedRoles, personas?.defaultRole)

            val archivedSpeakers = linkedMapOf<ZipEntry, SillyTavernAccountCharacter>()
            for (entry in byKind[Kind.Card].orEmpty()) {
                val card = read(entry) { CharacterCards.read(cardBytes(it)) } ?: continue
                archivedSpeakers[entry] = SillyTavernAccountCharacter(entry.filename, card.name, card.chatName)
            }
            val cardFiles = archivedSpeakers.keys.toList()
            val accountCharacters = SillyTavernAccountCharacters(archivedSpeakers.values.toList(), settings)
            fun importedCardBytes(entry: ZipEntry): ByteArray {
                val raw = cardBytes(entry)
                val tags = accountCharacters.assignedTagNames(entry.filename)
                if (tags.isEmpty()) return raw
                return try {
                    CharacterCards.withAdditionalTags(raw, tags)
                } catch (problem: Exception) {
                    if (problem is CancellationException) throw problem
                    // Keep a valid card even when its metadata has no room for the account tags.
                    raw
                }
            }
            val cardsByName = cardFiles.associateBy { it.filename }
            val soloCards = cardFiles.groupBy { it.stem }.mapValues { (_, matches) ->
                matches.singleOrNull() ?: matches.singleOrNull { it.filename.endsWith(".png", ignoreCase = true) }
            }
            val booksByName = linkedMapOf<String, WorldInfo>()
            val savedBooks = ArrayList<SavedWorldBook>()
            var bookBytes = 0L
            for (entry in byKind[Kind.Book].orEmpty()) {
                if (savedBooks.size >= MAX_SAVED_WORLD_BOOKS) {
                    skipped++
                    continue
                }
                val world = read(entry) {
                    WorldInfo.read(zip.read(it, WorldInfo.MAX_FILE_BYTES), entry.stem).withResolvedSillyTavernSpeakers(accountCharacters)
                } ?: continue
                val document = world.original.decodeToString(throwOnInvalidSequence = true)
                // The library format stores the book as a JSON string. Allow space for its title and record keys.
                val encodedSize = JSONObject.quote(document).encodeToByteArray().size + 1024
                if (bookBytes + encodedSize > MAX_SAVED_WORLD_BOOK_BYTES) {
                    skipped++
                    continue
                }
                bookBytes += encodedSize
                booksByName[entry.stem] = world
                savedBooks.add(SavedWorldBook(world.name, document))
            }
            val uniqueBooks = mergeNamedCopies(emptyList(), savedBooks, SavedWorldBook::name, SavedWorldBook::document) { book, name ->
                book.copy(name = name)
            }

            val phrases = mutableListOf<QuickPhrase>()
            var phraseBytes = 64
            for (entry in byKind[Kind.QuickReplies].orEmpty()) {
                val imported = read(entry) { quickPhrases(zip.read(it, MAX_SAVED_LIST_BYTES)) } ?: continue
                var exceedsBudget = false
                for (phrase in imported) {
                    // Allow space for the record and a possible numbered suffix on import.
                    val size = JSONObject.quote(phrase.name).encodeToByteArray().size +
                        JSONObject.quote(phrase.text).encodeToByteArray().size + 48
                    if (phraseBytes + size > MAX_SAVED_LIST_BYTES) {
                        exceedsBudget = true
                        continue
                    }
                    phraseBytes += size
                    phrases.add(phrase)
                }
                if (exceedsBudget) skipped++
            }
            val uniquePhrases = mergeQuickPhrases(emptyList(), phrases)

            val presets = mutableListOf<GenerationPreset>()
            var presetBytes = 64
            for (entry in byKind[Kind.GenerationPreset].orEmpty()) {
                val preset = read(entry) {
                    require(it.size in 1L..MAX_SILLY_TAVERN_PRESET_BYTES.toLong())
                    zip.getInputStream(it).use { source -> readSillyTavernGenerationPreset(source, it.filename) }
                } ?: continue
                // Allow room for a numbered name when the archive contains conflicting names.
                val size = preset.toJson().toString().encodeToByteArray().size + 32
                if (presetBytes + size > MAX_SAVED_LIST_BYTES) {
                    skipped++
                    continue
                }
                presetBytes += size
                presets.add(preset)
            }
            val uniquePresets = mergeGenerationPresets(emptyList(), presets)

            val groupsByChat = mutableMapOf<String, MutableList<Group>>()
            for (entry in byKind[Kind.Group].orEmpty()) {
                val group = read(entry) { group(zip.read(it, MAX_GROUP_BYTES)) } ?: continue
                for (chat in group.chats) groupsByChat.getOrPut(chat) { mutableListOf() }.add(group)
            }
            val chats = (byKind[Kind.SoloChat].orEmpty() + byKind[Kind.GroupChat].orEmpty()).sortedBy { it.name }
            fun readChat(entry: ZipEntry, validate: Boolean): ImportedSillyTavernChat = zip.getInputStream(entry).use {
                ChatImports.readSillyTavernRecord(
                    it, entry.filename, preservePlayerNames = true,
                    loadImage = images?.let { source -> { url, imageOnly ->
                        // Text makes the record importable without decoding its pictures twice.
                        if (!validate || imageOnly) source.read(url) else null
                    } },
                )
            }
            val chatFiles = chats.filter { entry -> read(entry) { readChat(it, validate = true) } != null }
            require(chatFiles.isNotEmpty() || cardFiles.isNotEmpty() || uniqueBooks.isNotEmpty() ||
                uniquePhrases.isNotEmpty() || savedRoles.isNotEmpty() || uniquePresets.isNotEmpty())

            val output = if (cache == null) Files.createTempFile("silly-tavern-import-", ".zip").toFile().apply {
                deleteOnExit()
            } else File.createTempFile("silly-tavern-import-", ".zip", cache)
            var finished = false
            try {
                output.outputStream().withArchiveLimit().use { destination ->
                    ChatLibrary.write(
                        destination, chatFiles.map { LibraryChat(it.time.coerceAtLeast(0), archived = false) },
                        savedCardCount = cardFiles.size,
                        cardAt = { index -> context.ensureActive(); importedCardBytes(cardFiles[index]) },
                        userRoleLibrary = userRoleLibrary,
                        generationPresets = uniquePresets,
                        savedWorldBooks = uniqueBooks,
                        quickPhrases = uniquePhrases,
                    ) { index ->
                        context.ensureActive()
                        val entry = chatFiles[index]
                        val imported = readChat(entry, validate = false)
                        importedImages += imported.backup.turns.sumOf { it.images.size }
                        skippedImages += imported.skippedImages
                        val group = groupsByChat[entry.stem]?.singleOrNull()
                            .takeIf { entry.name.startsWith("group chats/") }
                        val card = if (entry.name.startsWith("chats/")) {
                            soloCards[entry.name.substringAfter('/').substringBefore('/')]?.let(::importedCardBytes)
                        } else null
                        val members = if (entry.name.startsWith("group chats/")) {
                            group?.members ?: imported.avatars.filterNotNull().distinct()
                        } else emptyList()
                        val snapshots = linkedMapOf<String, ByteArray>()
                        val snapshotIds = mutableMapOf<String, String>()
                        var snapshotBytes = 0L
                        for (name in members) {
                            context.ensureActive()
                            val member = cardsByName[name] ?: continue
                            val snapshot = try {
                                ReplyCharacterCard.from(importedCardBytes(member))
                            } catch (problem: IllegalArgumentException) {
                                continue
                            }
                            if (snapshot.id !in snapshots) {
                                val nextSize = snapshotBytes + snapshot.metadata.size
                                if (nextSize > MAX_REPLY_CHARACTER_BYTES) continue
                                snapshotBytes = nextSize
                                snapshots[snapshot.id] = snapshot.metadata
                            }
                            snapshotIds[name] = snapshot.id
                        }
                        val chat = imported.backup
                        val title = group?.name?.let { cleanConversationTitle(listOfNotNull(it, chat.title).joinToString(" · ")) }
                            ?: chat.title
                        val turns = chat.turns.mapIndexed { index, turn ->
                            val snapshotId = imported.avatars[index]?.let(snapshotIds::get)
                            if (snapshotId == null) turn else turn.copy(replyCharacterId = snapshotId)
                        }
                        val persona = imported.personaId?.let { personas?.byId?.get(it) }
                        chat.copy(
                            originalCard = card,
                            turns = turns,
                            title = title,
                            userName = persona?.role?.name ?: imported.userName,
                            userPersona = persona?.takeIf { it.useDescriptionInChat }?.role?.description.orEmpty(),
                            worldInfo = imported.bookName?.let(booksByName::get),
                            replyCharacterCards = snapshots,
                            preferredReplyCharacterId = snapshots.keys.firstOrNull(),
                            savedReplyCharacterIds = snapshots.keys,
                            replyRoundOrder = snapshots.keys.toList().takeIf { it.size > 1 }.orEmpty(),
                        )
                    }
                }
                val overview = output.inputStream().use(ChatLibrary::readOverview)
                finished = true
                PreparedSillyTavernBackup(output, overview, skipped, importedImages, skippedImages)
            } finally {
                if (!finished) output.delete()
            }
        }
    }

    private class ArchiveImages(
        private val archive: ZipFile,
        private var remaining: Long,
        private val encode: (ByteArray) -> ChatImage,
        private val ensureActive: () -> Unit,
    ) {
        private val admitted = hashSetOf<String>()
        private val cache: MutableMap<String, ChatImage?> = object : LinkedHashMap<String, ChatImage?>(32, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ChatImage?>): Boolean = size > 32
        }

        fun read(url: String): ChatImage? {
            ensureActive()
            val path = imagePath(url) ?: return null
            if (cache.containsKey(path)) return cache[path]
            val image = try {
                val entry = archive.getEntry(path)?.takeIf { it.name == path && !it.isDirectory }
                if (entry == null || entry.size !in 1L..MAX_CHAT_IMAGE_SOURCE_BYTES.toLong()) null
                else if (path !in admitted && entry.size > remaining) null
                else {
                    if (admitted.add(path)) remaining -= entry.size
                    val bytes = archive.read(entry, entry.size.toInt())
                    require(bytes.size.toLong() == entry.size)
                    encode(bytes)
                }
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                null
            }
            cache[path] = image
            return image
        }
    }

    private fun imagePath(url: String): String? {
        if (url.length !in 1..4096 || '?' in url || '#' in url) return null
        val path = try {
            URLDecoder.decode(url.removePrefix("/").replace("+", "%2B"), Charsets.UTF_8.name())
        } catch (_: IllegalArgumentException) {
            return null
        }
        if (!path.startsWith("user/images/") && !path.startsWith("images/")) return null
        if (path.split('/').any { it.isEmpty() || it == "." || it == ".." || '\\' in it || it.any(Char::isISOControl) }) return null
        return path.takeIf { it.substringAfterLast('.').lowercase() in setOf("png", "jpeg", "jpg") }
    }

    private enum class Kind { Card, SoloChat, GroupChat, Book, Group, QuickReplies, GenerationPreset, Settings }

    private data class Group(val name: String?, val members: List<String>, val chats: List<String>)

    private data class Persona(val role: UserRole, val useDescriptionInChat: Boolean)
    private data class Personas(val byId: Map<String, Persona>, val incomplete: Boolean, val defaultRole: UserRole? = null)

    private fun readPersonas(settings: JSONObject): Personas {
        val powerUser = settings.optJSONObject("power_user") ?: return Personas(emptyMap(), incomplete = false)
        val names = powerUser.optJSONObject("personas") ?: return Personas(emptyMap(), incomplete = false)
        val descriptions = powerUser.optJSONObject("persona_descriptions")
        val byId = linkedMapOf<String, Persona>()
        val savedRoles = hashSetOf<UserRole>()
        var incomplete = false
        var remainingBytes = MAX_SAVED_LIST_BYTES - 64
        for (id in names.keys()) {
            val name = normalizedSpeaker(names.opt(id)) ?: continue
            val descriptor = descriptions?.optJSONObject(id)
            val description = (descriptor?.opt("description") as? String).orEmpty().trim()
            // Allow space for the record keys and separator in the saved-role list.
            val recordBytes = JSONObject.quote(name).encodeToByteArray().size +
                JSONObject.quote(description).encodeToByteArray().size + 32
            val role = UserRole(name, description)
            if (description.length > MAX_USER_PERSONA_LENGTH || (role !in savedRoles && recordBytes > remainingBytes)) {
                incomplete = true
                continue
            }
            if (savedRoles.add(role)) remainingBytes -= recordBytes
            // SillyTavern 0 is the standard prompt location, and 1 is its deprecated equivalent.
            val position = descriptor?.optInt("position", if (descriptor.has("position")) -1 else 0) ?: 0
            byId[id] = Persona(role, useDescriptionInChat = position == 0 || position == 1)
        }
        val defaultRole = (powerUser.opt("default_persona") as? String)?.let(byId::get)
            ?.takeIf { it.useDescriptionInChat || it.role.description.isBlank() }?.role
        return Personas(byId, incomplete, defaultRole)
    }

    private fun quickPhrases(bytes: ByteArray): List<QuickPhrase> {
        val set = JSONObject(bytes.decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF"))
        require(set.get("version") == 2)
        val entries = set.getJSONArray("qrList")
        return (0 until entries.length()).mapNotNull { index ->
            val entry = entries.optJSONObject(index) ?: return@mapNotNull null
            val text = entry.opt("message") as? String ?: return@mapNotNull null
            if (text.isBlank() || text.length > MAX_CHAT_DRAFT_LENGTH || text.trimStart().startsWith('/')) return@mapNotNull null
            val name = cleanConversationTitle((entry.opt("label") as? String).orEmpty()).ifEmpty { quickPhraseName(text) }
            if (name.isBlank()) null else QuickPhrase(name, text)
        }
    }

    private fun group(bytes: ByteArray): Group {
        val data = JSONObject(bytes.decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF"))
        return Group(
            (data.opt("name") as? String)?.let(::cleanConversationTitle)?.takeIf(String::isNotBlank),
            data.optJSONArray("members").strings(),
            (data.optJSONArray("chats").strings() + listOfNotNull(data.opt("chat_id") as? String)).distinct(),
        )
    }

    private fun JSONArray?.strings(): List<String> =
        if (this == null) emptyList() else (0 until length()).mapNotNull { opt(it) as? String }

    private fun classify(entry: ZipEntry): Kind? {
        val path = entry.name.split('/')
        if (path.any { it.isEmpty() || it == "." || it == ".." || '\\' in it || it.any(Char::isISOControl) }) return null
        val extension = path.last().substringAfterLast('.', "").lowercase()
        return when {
            entry.name == "settings.json" -> Kind.Settings
            path.size == 2 && path[0] == "characters" && extension in setOf("png", "json", "charx") -> Kind.Card
            path.size == 3 && path[0] == "chats" && extension == "jsonl" -> Kind.SoloChat
            path.size == 2 && path[0] == "group chats" && extension == "jsonl" -> Kind.GroupChat
            path.size == 2 && path[0] == "worlds" && extension == "json" -> Kind.Book
            path.size == 2 && path[0] == "groups" && extension == "json" -> Kind.Group
            path.size == 2 && path[0] == "QuickReplies" && extension == "json" -> Kind.QuickReplies
            path.size == 2 && path[0] == "OpenAI Settings" && extension == "json" -> Kind.GenerationPreset
            else -> null
        }
    }

    private val ZipEntry.filename: String get() = name.substringAfterLast('/')
    private val ZipEntry.stem: String get() = filename.substringBeforeLast('.')
    private fun ZipFile.read(entry: ZipEntry, limit: Int): ByteArray {
        require(entry.size in 1L..limit.toLong())
        return getInputStream(entry).use { it.readBounded(limit) }
    }

    private fun OutputStream.withArchiveLimit(): OutputStream = object : OutputStream() {
        private var remaining = MAX_ARCHIVE_BYTES

        override fun write(value: Int) {
            require(remaining > 0)
            remaining--
            this@withArchiveLimit.write(value)
        }

        override fun write(bytes: ByteArray, offset: Int, length: Int) {
            require(length <= remaining)
            remaining -= length
            this@withArchiveLimit.write(bytes, offset, length)
        }

        override fun flush() = this@withArchiveLimit.flush()
        override fun close() = this@withArchiveLimit.close()
    }
}
