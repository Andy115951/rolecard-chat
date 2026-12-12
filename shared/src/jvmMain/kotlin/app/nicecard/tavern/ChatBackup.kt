package app.nicecard.tavern

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.io.encoding.Base64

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
    val replyCharacterCards: Map<String, ByteArray> = emptyMap(),
    val alternativeCharacterIds: Map<Int, List<String?>> = emptyMap(),
    val preferredReplyCharacterId: String? = null,
    val savedReplyCharacterIds: Set<String> = emptySet(),
    val replyRoundOrder: List<String> = emptyList(),
    val authorNote: AuthorNote? = null,
    val promptOverrides: ChatPromptOverrides = ChatPromptOverrides(),
    val additionalWorldBooks: List<WorldInfo> = emptyList(),
    val draft: ChatDraft? = null,
    val readingMessageIndex: Int? = null,
)

fun ChatBackup.restoredReadingPosition(keyAt: (Int) -> Long): ChatReadingPosition? =
    readingMessageIndex?.let { index ->
        require(index in turns.indices)
        ChatReadingPosition(keyAt(index), scrollOffset = 0, messageCount = turns.size)
    }

fun ChatBackup.withDraftForExport(current: ChatDraft?): ChatBackup {
    val anchor = turns.indexOfLast { it.role == "user" }
    val draft = current?.takeIf { it.hasContent && it.matches(anchor) }
        ?.copy(afterUserTurn = anchor, beforeDeletion = null)
    return copy(draft = draft)
}

fun ChatBackup.freshSetup(): ChatBackup = ChatBackup(
    originalCard = originalCard,
    turns = emptyList(),
    userName = userName,
    userPersona = userPersona,
    worldInfo = worldInfo,
    generationSettings = generationSettings,
    replyInstructions = replyInstructions,
    preferredReplyCharacterId = preferredReplyCharacterId,
    savedReplyCharacterIds = savedReplyCharacterIds,
    replyRoundOrder = replyRoundOrder,
    promptOverrides = promptOverrides,
    additionalWorldBooks = additionalWorldBooks,
    replyCharacterCards = replyCharacterCards.filterKeys { it == preferredReplyCharacterId || it in savedReplyCharacterIds },
)

const val MAX_ADDITIONAL_WORLD_BOOKS = 8

fun List<WorldInfo>.withAdditionalWorldBook(book: WorldInfo): List<WorldInfo> {
    val sameName = indexOfFirst { it.name.equals(book.name, ignoreCase = true) }
    if (sameName >= 0) return toMutableList().apply { set(sameName, book) }
    require(size < MAX_ADDITIONAL_WORLD_BOOKS)
    return this + book
}

fun List<WorldInfo>.editAdditionalWorldBook(name: String, edit: (WorldInfo) -> WorldInfo): List<WorldInfo> {
    val index = indexOfFirst { it.name == name }
    require(index >= 0)
    return toMutableList().apply { set(index, edit(get(index))) }
}

fun List<WorldInfo>.forPromptAlongside(primary: WorldInfo?): List<NamedLoreBook> =
    filterNot { primary != null && primary.original.contentEquals(it.original) }.map { NamedLoreBook(it.name, it.lore) }

fun ChatBackup.withUserRole(role: UserRole?): ChatBackup =
    if (role == null) this else copy(userName = role.name, userPersona = role.description)

fun ChatBackup.withOpening(card: CharacterCard, greeting: Int?, role: UserRole): ChatBackup {
    val opening = greeting?.let(card.greetings::getOrNull)
        ?.let { card.renderOpening(it, role.name, role.description, promptOverrides.scenario) }
        ?.takeIf(String::isNotBlank)
    return withUserRole(role).copy(turns = opening?.let { listOf(ChatTurn("assistant", it)) }.orEmpty())
}

fun ChatBackup.withOpeningSettings(settings: OpeningChatSettings?, defaultBook: SavedWorldBook?): ChatBackup =
    settings?.applyTo(this) ?: defaultBook?.let { copy(worldInfo = it.open()) } ?: this

fun freeChatSetup(
    generation: GenerationSettings,
    role: UserRole?,
    defaultBook: SavedWorldBook?,
    settings: OpeningChatSettings?,
): ChatBackup = ChatBackup(null, emptyList(), generationSettings = generation)
    .withUserRole(role)
    .withOpeningSettings(settings, defaultBook)

sealed interface OpeningWorldBook {
    val name: String
    val key: String
    fun open(): WorldInfo

    data class Existing(val book: WorldInfo, val primary: Boolean) : OpeningWorldBook {
        override val name: String get() = book.name
        override val key: String get() = if (primary) "original-primary" else "original:$name"
        override fun open(): WorldInfo = book
    }

    data class Saved(val book: SavedWorldBook) : OpeningWorldBook {
        override val name: String get() = book.name
        override val key: String get() = "saved:$name"
        override fun open(): WorldInfo = book.open()
    }
}

fun ChatBackup?.openingWorldBooks(defaultBook: SavedWorldBook?): List<OpeningWorldBook> = buildList {
    if (this@openingWorldBooks == null) {
        defaultBook?.let { add(OpeningWorldBook.Saved(it)) }
    } else {
        worldInfo?.let { add(OpeningWorldBook.Existing(it, primary = true)) }
        additionalWorldBooks.forEach { add(OpeningWorldBook.Existing(it, primary = false)) }
    }
}

data class OpeningChatSettings(
    val modelOverride: String?,
    val generation: GenerationSettings,
    val books: List<OpeningWorldBook>,
    val presetName: String? = null,
) {
    fun applyTo(backup: ChatBackup): ChatBackup {
        val primary = books.firstOrNull { it is OpeningWorldBook.Existing && it.primary }
            ?: books.firstOrNull { it is OpeningWorldBook.Saved }
        val additional = books.filterNot { it === primary }
        require(additional.size <= MAX_ADDITIONAL_WORLD_BOOKS)
        return backup.copy(
            generationSettings = generation,
            worldInfo = primary?.open(),
            additionalWorldBooks = additional.map(OpeningWorldBook::open),
        )
    }
}

fun ChatTurn.withUserEdit(text: String, editedImages: List<ChatImage>?, sendInNewChat: Boolean): ChatTurn? {
    if (role != "user") return null
    val revisedText = if (text == content) content else text.trim()
    val revisedImages = editedImages ?: images
    if (revisedImages.size > MAX_MESSAGE_IMAGES || revisedText.isBlank() && revisedImages.isEmpty()) return null
    if (revisedText != content && revisedText.length > MAX_CHAT_DRAFT_LENGTH) return null
    if (revisedText == content && revisedImages == images) return null

    return copy(
        content = revisedText,
        images = revisedImages,
        bookmarked = bookmarked && !sendInNewChat,
        excludedFromContext = excludedFromContext && !sendInNewChat,
    )
}

data class ReplyVersion(val content: String, val speakerName: String? = null, val replyCharacterId: String? = null)

const val MAX_REPLY_CHARACTER_BYTES = 8 * 1024 * 1024

private val replyCharacterIdPattern = Regex("[A-Za-z0-9_-]{43}")

fun ChatBackup.usedReplyCharacterIds(): Set<String> = buildSet {
    turns.mapNotNullTo(this, ChatTurn::replyCharacterId)
    alternativeCharacterIds.values.forEach { ids -> ids.filterNotNullTo(this) }
    preferredReplyCharacterId?.let(::add)
    addAll(savedReplyCharacterIds)
}

fun ChatBackup.withReferencedReplyCards(): ChatBackup {
    val ids = usedReplyCharacterIds()
    return copy(
        replyCharacterCards = replyCharacterCards.filterKeys { it in ids },
        replyRoundOrder = validReplyRoundOrder(replyRoundOrder, savedReplyCharacterIds, originalCard != null),
    )
}

fun ChatBackup.withPreferredReplyCharacter(snapshot: ReplyCharacterCard?): ChatBackup = copy(
    preferredReplyCharacterId = snapshot?.id,
    replyCharacterCards = if (snapshot == null) replyCharacterCards
    else replyCharacterCards + (snapshot.id to snapshot.metadata),
).withReferencedReplyCards()

fun ChatBackup.withSavedReplyCharacter(snapshot: ReplyCharacterCard): ChatBackup = copy(
    savedReplyCharacterIds = savedReplyCharacterIds + snapshot.id,
    replyCharacterCards = replyCharacterCards + (snapshot.id to snapshot.metadata),
)

fun ChatBackup.withoutSavedReplyCharacter(id: String): ChatBackup =
    copy(savedReplyCharacterIds = savedReplyCharacterIds - id).withReferencedReplyCards()

internal fun normalizedSpeaker(value: Any?): String? =
    (value as? String)?.let(::cleanConversationTitle)?.ifBlank { null }

fun replyVersions(current: ReplyVersion, saved: List<ReplyVersion>, replacement: ReplyVersion): List<ReplyVersion> =
    (saved.ifEmpty { listOf(current) } + replacement).filter { it.content.isNotBlank() }.distinctBy { it.content }

fun ChatBackup.versionsAt(index: Int): List<ReplyVersion> {
    val turn = turns[index]
    val names = alternativeSpeakers[index]
    val ids = alternativeCharacterIds[index]
    return alternatives[index].orEmpty().mapIndexed { position, content ->
        ReplyVersion(
            content,
            if (names == null) turn.speakerName else names[position],
            if (ids == null) turn.replyCharacterId else ids[position],
        )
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

fun ChatBackup.withReplyVersion(
    content: String,
    speakerName: String? = turns.last().speakerName,
    replyCharacterId: String? = turns.last().replyCharacterId,
    loreActivations: List<LoreReplyActivation>? = null,
): ChatBackup = withReplyVersion(turns.lastIndex, content, speakerName, replyCharacterId, loreActivations)

fun ChatBackup.withReplyVersion(
    index: Int,
    content: String,
    speakerName: String? = turns[index].speakerName,
    replyCharacterId: String? = turns[index].replyCharacterId,
    loreActivations: List<LoreReplyActivation>? = null,
): ChatBackup {
    val turn = turns[index]
    require(turn.role == "assistant")
    require(content.isNotBlank() && content.length <= ChatBackups.MAX_TURN_CHARS)
    val current = ReplyVersion(turn.content, turn.speakerName, turn.replyCharacterId)
    val versions = replyVersions(current, versionsAt(index), ReplyVersion(content, speakerName, replyCharacterId))
    val selected = versions.first { it.content == content }
    val storedActivations = loreActivations ?: turn.loreActivations.takeIf { content == turn.content }.orEmpty()
    val updated = turn.copy(
        content = content, speakerName = selected.speakerName, replyCharacterId = selected.replyCharacterId,
        loreActivations = storedActivations,
    )
    val revisedTurns = turns.toMutableList().apply { set(index, updated) }
    return copy(turns = revisedTurns).withVersions(index, updated, versions)
}

fun ChatBackup.withoutReplyVersion(index: Int, content: String): ChatBackup {
    val turn = turns[index]
    require(turn.role == "assistant" && turn.content != content)
    val versions = versionsAt(index)
    val remaining = versions.filterNot { it.content == content }
    require(remaining.size < versions.size && remaining.any { it.content == turn.content })
    return withVersions(index, turn, remaining).withReferencedReplyCards()
}

private fun ChatBackup.withVersions(index: Int, selected: ChatTurn, versions: List<ReplyVersion>): ChatBackup {
    val multiple = versions.size > 1
    val names = versions.map(ReplyVersion::speakerName)
    val ids = versions.map(ReplyVersion::replyCharacterId)
    return copy(
        alternatives = if (multiple) alternatives + (index to versions.map { it.content }) else alternatives - index,
        alternativeSpeakers = if (multiple && names.any { it != selected.speakerName }) alternativeSpeakers + (index to names)
        else alternativeSpeakers - index,
        alternativeCharacterIds = if (multiple && ids.any { it != selected.replyCharacterId }) alternativeCharacterIds + (index to ids)
        else alternativeCharacterIds - index,
    )
}

fun ChatBackup.withoutTurn(index: Int): ChatBackup = withoutTurns(setOf(index))

fun ChatBackup.withoutTurns(indices: Set<Int>): ChatBackup {
    if (indices.isEmpty()) return this
    if (indices.any { it !in turns.indices }) throw IndexOutOfBoundsException("Message index outside the conversation")
    val newPositions = IntArray(turns.size) { -1 }
    val remaining = buildList {
        for ((index, turn) in turns.withIndex()) {
            if (index in indices) continue
            newPositions[index] = size
            add(turn)
        }
    }
    return copy(
        turns = remaining,
        alternatives = alternatives.reindex(newPositions),
        alternativeSpeakers = alternativeSpeakers.reindex(newPositions),
        alternativeCharacterIds = alternativeCharacterIds.reindex(newPositions),
        readingMessageIndex = readingMessageIndex?.let { newPositions[it].takeIf { position -> position >= 0 } },
    ).withReferencedReplyCards()
}

private fun <T> Map<Int, T>.reindex(newPositions: IntArray): Map<Int, T> = buildMap {
    for ((position, value) in this@reindex) {
        val revised = newPositions[position]
        if (revised >= 0) put(revised, value)
    }
}

data class ChatBackupPreview(
    val title: String,
    val messageCount: Int,
    val lastMessageExcerpt: String?,
    val lastMessageHasImage: Boolean,
    internal val manifestHash: String,
)

data class BackupMessagePreview(
    val role: String,
    val speaker: String?,
    val excerpt: String,
    val hasImage: Boolean,
)

object ChatBackups {
    private const val FORMAT = "nicecard-conversation"
    private const val REPLY_VARIANTS_VERSION = 2
    private const val WORLD_INFO_VERSION = 3
    private const val MEMORY_VERSION = 4
    private const val USER_PERSONA_VERSION = 5
    private const val CARD_FREE_PERSONA_VERSION = 6
    private const val CHARX_VERSION = 7
    private const val REPLY_CHARACTER_VERSION = 8
    private const val PREFERRED_REPLY_CHARACTER_VERSION = 9
    private const val SAVED_REPLY_CHARACTERS_VERSION = 10
    private const val MESSAGE_IMAGES_VERSION = 11
    private const val EXCLUDED_MESSAGES_VERSION = 12
    private const val ASSISTANT_IMAGES_VERSION = 13
    private const val AUTHOR_NOTE_VERSION = 14
    private const val PROMPT_OVERRIDES_VERSION = 15
    private const val LORE_TIMING_VERSION = 16
    private const val MULTIPLE_IMAGES_VERSION = 17
    private const val ADDITIONAL_WORLD_BOOKS_VERSION = 18
    private const val DRAFT_VERSION = 19
    private const val CHAPTER_VERSION = 20
    private const val DRAFT = "draft.txt"
    private const val IMAGES_PREFIX = "images/"
    private const val REPLY_CARDS_PREFIX = "reply-cards/"
    private const val MANIFEST = "conversation.json"
    private const val TEMPLATE_OPENING = "templateDefaultOpening"
    private const val PNG = "card.png"
    private const val JSON = "card.json"
    private const val CHARX = "card.charx"
    private val cardEntries = setOf(PNG, JSON, CHARX)
    private const val WORLD_INFO = "world-info.json"
    private const val ADDITIONAL_WORLD_BOOKS = "world-books/"

    private fun additionalWorldBookEntry(index: Int) = "$ADDITIONAL_WORLD_BOOKS$index.json"
    private val additionalWorldBookEntries = (0 until MAX_ADDITIONAL_WORLD_BOOKS).map(::additionalWorldBookEntry).toSet()
    private const val MAX_METADATA = 16 * 1024 * 1024
    internal const val MAX_TURNS = 20_000
    const val MAX_TURN_CHARS = 256 * 1024
    private val roles = setOf("user", "assistant")
    private const val LIBRARY_PREVIEW_MESSAGES = 20
    private const val LIBRARY_PREVIEW_MESSAGE_CHARS = 720

    fun write(destination: OutputStream, backup: ChatBackup) = writeTemplateSetup(destination, backup, null)

    internal fun writeTemplateSetup(destination: OutputStream, backup: ChatBackup, opening: OpeningTemplateGreeting?) {
        val card = backup.originalCard
        require(card == null || card.size <= CharacterCards.MAX_FILE_BYTES)
        val filename = cardFilename(card)
        val replyCards = backup.withReferencedReplyCards().replyCharacterCards
        require(replyCards.keys == backup.usedReplyCharacterIds())
        validateReplyCards(replyCards)
        val metadata = encodeManifest(backup, filename, opening)
        ZipOutputStream(destination).use { zip ->
            zip.entry(MANIFEST, metadata)
            backup.draft?.let { zip.entry(DRAFT, it.encode().encodeToByteArray(throwOnInvalidSequence = true)) }
            if (filename != null) zip.entry(filename, requireNotNull(card))
            backup.worldInfo?.let { zip.entry(WORLD_INFO, it.original) }
            backup.additionalWorldBooks.forEachIndexed { index, book ->
                zip.entry(additionalWorldBookEntry(index), book.original)
            }
            for ((id, bytes) in replyCards.toSortedMap()) zip.entry("$REPLY_CARDS_PREFIX$id.json", bytes)
            backup.turns.forEachIndexed { index, turn ->
                turn.images.forEachIndexed { position, image -> zip.entry(imageEntry(index, position), image.jpeg()) }
            }
        }
    }

    internal fun readLibraryPreview(source: InputStream): ChatBackupPreview {
        val bytes = readLibraryManifest(source)
        val manifest = decodeManifest(bytes)
        val messages = readMessages(manifest)
        val last = messages.optJSONObject(messages.length() - 1)
        val text = (last?.opt("content") as? String)?.trim()?.takeIf(String::isNotEmpty)
        return ChatBackupPreview(
            title = cleanConversationTitle((manifest.opt("title") as? String).orEmpty()),
            messageCount = messages.length(),
            lastMessageExcerpt = text?.let(::chatMessageExcerpt),
            lastMessageHasImage = last?.opt("image") == true,
            manifestHash = libraryManifestHash(bytes),
        )
    }

    internal fun readLibraryConversation(source: InputStream, preview: ChatBackupPreview): List<BackupMessagePreview> {
        val bytes = readLibraryManifest(source)
        if (libraryManifestHash(bytes) != preview.manifestHash) throw LibraryRestoreSourceChanged()
        val messages = readMessages(decodeManifest(bytes))
        val start = (messages.length() - LIBRARY_PREVIEW_MESSAGES).coerceAtLeast(0)
        return (start until messages.length()).map { index ->
            val message = messages.getJSONObject(index)
            previewMessage(readTurn(message), hasImage = message.opt("image") == true)
        }
    }

    internal fun previewMessages(turns: List<ChatTurn>): List<BackupMessagePreview> =
        turns.takeLast(LIBRARY_PREVIEW_MESSAGES).map { previewMessage(it, hasImage = it.images.isNotEmpty()) }

    private fun previewMessage(turn: ChatTurn, hasImage: Boolean) = BackupMessagePreview(
        role = turn.role,
        speaker = turn.speakerName,
        excerpt = chatMessageExcerpt(turn.content.trim(), LIBRARY_PREVIEW_MESSAGE_CHARS),
        hasImage = hasImage,
    )

    private fun readLibraryManifest(source: InputStream): ByteArray =
        ZipInputStream(source).use { zip ->
            val entry = requireNotNull(zip.nextEntry)
            require(entry.name == MANIFEST && entry.size in -1L..MAX_METADATA.toLong())
            zip.readBounded(MAX_METADATA)
        }

    private fun libraryManifestHash(bytes: ByteArray): String =
        Base64.encode(MessageDigest.getInstance("SHA-256").digest(bytes))

    fun readOriginalCard(file: File, portraitOnly: Boolean = false): ByteArray? = ZipFile(file).use { zip ->
        val cards = cardEntries.mapNotNull(zip::getEntry)
        require(cards.size <= 1)
        val entry = cards.singleOrNull()?.takeUnless { portraitOnly && it.name == JSON } ?: return@use null
        require(!entry.isDirectory && entry.size in 1L..CharacterCards.MAX_FILE_BYTES.toLong())
        zip.getInputStream(entry).use { it.readBounded(CharacterCards.MAX_FILE_BYTES) }.also {
            require(cardFilename(it) == entry.name)
        }
    }

    suspend fun findMessage(file: File, term: String, bookmarkedOnly: Boolean = false): ChatMessageMatch? =
        findMessages(file, term, limit = 1, bookmarkedOnly = bookmarkedOnly).firstOrNull()?.match

    suspend fun findMessages(
        file: File, term: String, limit: Int = Int.MAX_VALUE, bookmarkedOnly: Boolean = false,
    ): List<ConversationMessageHit<Int>> {
        if (term.isEmpty() && !bookmarkedOnly) return emptyList()
        val messages = ZipFile(file).use { readMessages(it.manifest()) }
        val context = currentCoroutineContext()
        return buildList {
            for (index in messages.length() - 1 downTo 0) {
                context.ensureActive()
                val entry = messages.getJSONObject(index)
                if (bookmarkedOnly && !entry.optBoolean("bookmarked")) continue
                val turn = readTurn(entry)
                val match = if (term.isEmpty()) bookmarkPreview(index, turn.content)
                else matchChatMessage(index, turn.content, term) ?: continue
                add(ConversationMessageHit(match, turn.role, turn.speakerName))
                if (size == limit) break
            }
        }
    }

    fun readReadingExcerpt(file: File, position: ChatReadingPosition): String? = ZipFile(file).use { zip ->
        val messages = readMessages(zip.manifest())
        if (position.messageCount != messages.length() || position.messageKey !in 0L until messages.length().toLong()) {
            return@use null
        }
        val message = messages.getJSONObject(position.messageKey.toInt())
        readingMessageExcerpt(message.getString("content"), message.opt("image") == true)
    }

    /** Reads the draft anchor without loading card bytes or attachments. */
    fun lastUserTurnIndex(file: File): Int = ZipFile(file).use { zip ->
        val messages = readMessages(zip.manifest())
        (messages.length() - 1 downTo 0).firstOrNull { messages.getJSONObject(it).getString("role") == "user" } ?: -1
    }

    fun worldInfoName(file: File): String? = ZipFile(file).use { zip ->
        if (zip.getEntry(WORLD_INFO) == null) null else zip.manifest().get("worldInfoName") as String
    }

    fun readWorldInfo(file: File, attachedName: String? = null): WorldInfo? = ZipFile(file).use { zip ->
        val entryName = if (attachedName == null) WORLD_INFO else {
            val index = zip.manifest().additionalWorldBookNames().indexOf(attachedName)
            if (index < 0) return null
            additionalWorldBookEntry(index)
        }
        val entry = zip.getEntry(entryName) ?: return null
        require(!entry.isDirectory && entry.size in 1L..WorldInfo.MAX_FILE_BYTES.toLong())
        val name = attachedName ?: zip.manifest().get("worldInfoName") as String
        val bytes = zip.getInputStream(entry).use { it.readBounded(WorldInfo.MAX_FILE_BYTES) }
        WorldInfo.read(bytes, name)
    }

    internal fun validateImportedMessages(backup: ChatBackup) {
        encodeManifest(backup, cardFilename(backup.originalCard))
    }

    private fun cardFilename(card: ByteArray?): String? =
        card?.let { "card.${CharacterCards.format(it).extension}" }

    private fun encodeManifest(
        backup: ChatBackup, filename: String?, templateOpening: OpeningTemplateGreeting? = null,
    ): ByteArray {
        require(backup.memory.length <= MAX_CONVERSATION_MEMORY_LENGTH)
        require(backup.userPersona.length <= MAX_USER_PERSONA_LENGTH)
        require(backup.replyInstructions.length <= MAX_REPLY_INSTRUCTIONS_LENGTH)
        require(backup.turns.size <= MAX_TURNS)
        require(backup.readingMessageIndex == null || backup.readingMessageIndex in backup.turns.indices)
        val turns = JSONArray()
        require(backup.alternatives.keys.all { it in backup.turns.indices })
        require(backup.alternativeSpeakers.keys.all { it in backup.alternatives })
        require(backup.alternativeCharacterIds.keys.all { it in backup.alternatives })
        val replyCharacterIds = backup.usedReplyCharacterIds()
        require(replyCharacterIds.all(replyCharacterIdPattern::matches))
        var contentLength = 0L
        var imageBytes = 0L
        var hasLoreTiming = false
        backup.turns.forEachIndexed { index, turn ->
            require(turn.role in roles && turn.content.length <= MAX_TURN_CHARS)
            contentLength += turn.content.length
            require(contentLength <= MAX_METADATA)
            require(turn.speakerName == normalizedSpeaker(turn.speakerName))
            val message = JSONObject().put("role", turn.role).put("content", turn.content)
                .put("speakerName", turn.speakerName)
            require(turn.replyCharacterId == null || turn.role == "assistant" && turn.speakerName != null)
            message.put("replyCharacterId", turn.replyCharacterId)
            if (turn.bookmarked) message.put("bookmarked", true)
            turn.chapter?.let { message.put("chapter", it.toJson()) }
            if (turn.excludedFromContext) message.put("excludedFromContext", true)
            if (turn.loreActivations.isNotEmpty()) {
                require(turn.role == "assistant")
                message.put("loreActivations", turn.loreActivations.toLoreTimingJson())
                hasLoreTiming = true
            }
            if (turn.images.isNotEmpty()) {
                require(turn.images.size <= MAX_MESSAGE_IMAGES)
                imageBytes += turn.images.sumOf(ChatImage::size)
                checkChatImageCapacity(imageBytes)
                message.put("image", true)
                if (turn.images.size > 1) message.put("imageCount", turn.images.size)
            }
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
                backup.alternativeCharacterIds[index]?.let { ids ->
                    require(ids.size == replies.size && ids[replies.indexOf(turn.content)] == turn.replyCharacterId)
                    require(backup.versionsAt(index).all { it.replyCharacterId == null || it.speakerName != null })
                    message.put("alternativeCharacterIds", JSONArray(ids.map { it ?: JSONObject.NULL }))
                }
            }
            turns.put(message)
        }
        val memory = backup.memory.takeIf(String::isNotBlank)
        val userPersona = backup.userPersona.takeIf(String::isNotBlank)
        backup.draft?.let { requireDraft(it, backup.turns) }
        val version = when {
            backup.turns.any { it.chapter != null } -> CHAPTER_VERSION
            backup.draft != null -> DRAFT_VERSION
            backup.additionalWorldBooks.isNotEmpty() -> ADDITIONAL_WORLD_BOOKS_VERSION
            backup.turns.any { it.images.size > 1 } -> MULTIPLE_IMAGES_VERSION
            hasLoreTiming -> LORE_TIMING_VERSION
            !backup.promptOverrides.isEmpty -> PROMPT_OVERRIDES_VERSION
            backup.authorNote != null -> AUTHOR_NOTE_VERSION
            backup.turns.any { it.role == "assistant" && it.images.isNotEmpty() } -> ASSISTANT_IMAGES_VERSION
            backup.turns.any(ChatTurn::excludedFromContext) -> EXCLUDED_MESSAGES_VERSION
            imageBytes > 0 -> MESSAGE_IMAGES_VERSION
            backup.savedReplyCharacterIds.isNotEmpty() -> SAVED_REPLY_CHARACTERS_VERSION
            backup.preferredReplyCharacterId != null -> PREFERRED_REPLY_CHARACTER_VERSION
            replyCharacterIds.isNotEmpty() -> REPLY_CHARACTER_VERSION
            filename == CHARX -> CHARX_VERSION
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
                templateOpening?.let {
                    val selection = it.selection
                    put(TEMPLATE_OPENING, if (selection == null) JSONObject.NULL else JSONObject()
                        .put("speaker", selection.cardContentId).put("index", selection.index))
                }
                backup.preferredReplyCharacterId?.let { put("preferredReplyCharacterId", it) }
                if (backup.savedReplyCharacterIds.isNotEmpty()) {
                    put("savedReplyCharacterIds", JSONArray(backup.savedReplyCharacterIds.sorted()))
                }
                if (backup.replyRoundOrder.isNotEmpty()) {
                    require(backup.replyRoundOrder == validReplyRoundOrder(backup.replyRoundOrder, backup.savedReplyCharacterIds, filename != null))
                    put("replyRoundOrder", JSONArray(backup.replyRoundOrder))
                }
                backup.title?.let(::cleanConversationTitle)?.takeIf(String::isNotEmpty)?.let { put("title", it) }
                // The ordinal is optional metadata that older readers can ignore.
                backup.readingMessageIndex?.let { put("readingMessageIndex", it) }
                cleanConversationTitle(backup.userName).takeIf(String::isNotEmpty)?.let { put("userName", it) }
                backup.worldInfo?.let { put("worldInfoName", it.name) }
                if (backup.additionalWorldBooks.isNotEmpty()) {
                    require(backup.additionalWorldBooks.size <= MAX_ADDITIONAL_WORLD_BOOKS)
                    val names = backup.additionalWorldBooks.map(WorldInfo::name)
                    require(names.distinctBy(String::lowercase).size == names.size)
                    put("additionalWorldBookNames", JSONArray(names))
                }
                memory?.let { put("memory", it) }
                userPersona?.let { put("userPersona", it) }
                backup.replyInstructions.takeIf(String::isNotBlank)?.let { put("replyInstructions", it) }
                backup.authorNote?.let { put("authorNote", it.toJson()) }
                if (!backup.promptOverrides.isEmpty) {
                    put("promptOverrides", JSONObject().withPromptOverrides(backup.promptOverrides))
                }
                val generation = backup.generationSettings
                if (generation != GenerationSettings()) {
                    put("generationSettings", generation.toJson())
                }
            }
            .toString().encodeToByteArray()
        require(metadata.size <= MAX_METADATA)
        return metadata
    }

    fun read(source: InputStream): ChatBackup = read(source) {}

    internal fun readTemplateSetup(source: InputStream): Pair<ChatBackup, OpeningTemplateGreeting?> {
        var opening: OpeningTemplateGreeting? = null
        val setup = read(source) { manifest ->
            if (manifest.has(TEMPLATE_OPENING) && manifest.isNull(TEMPLATE_OPENING)) {
                opening = OpeningTemplateGreeting(null)
            } else manifest.optJSONObject(TEMPLATE_OPENING)?.let { saved ->
                val speaker = (saved.opt("speaker") as? String)?.takeIf(replyCharacterIdPattern::matches)
                val index = (saved.opt("index") as? Int)?.takeIf { it >= 0 }
                if (speaker != null && index != null) {
                    opening = OpeningTemplateGreeting(GroupOpeningSelection(speaker, index))
                }
            }
        }
        return setup to opening
    }

    private fun read(source: InputStream, readTemplateOpening: (JSONObject) -> Unit): ChatBackup {
        val entries = mutableMapOf<String, ByteArray>()
        val replyCards = mutableMapOf<String, ByteArray>()
        var replyCardBytes = 0
        var imageBytes = 0L
        val images = mutableMapOf<Pair<Int, Int>, ChatImage>()
        ZipInputStream(source).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                require(!entry.isDirectory && entry.name !in entries)
                if (entry.name.startsWith(REPLY_CARDS_PREFIX)) {
                    val id = entry.name.removePrefix(REPLY_CARDS_PREFIX).removeSuffix(".json")
                    require(entry.name == "$REPLY_CARDS_PREFIX$id.json" && replyCharacterIdPattern.matches(id) && id !in replyCards)
                    val limit = minOf(CharacterCards.MAX_METADATA_BYTES, MAX_REPLY_CHARACTER_BYTES - replyCardBytes)
                    require(entry.size in -1L..limit.toLong())
                    val bytes = zip.readBounded(limit)
                    validateReplyCard(id, bytes)
                    replyCardBytes += bytes.size
                    replyCards[id] = bytes
                    zip.closeEntry()
                    continue
                }
                if (entry.name.startsWith(IMAGES_PREFIX)) {
                    val parts = entry.name.removePrefix(IMAGES_PREFIX).removeSuffix(".jpg").split('-', limit = 2)
                    val index = requireNotNull(parts.first().toIntOrNull())
                    val position = parts.getOrNull(1)?.let { requireNotNull(it.toIntOrNull()) } ?: 0
                    val key = index to position
                    require(index in 0 until MAX_TURNS && position in 0 until MAX_MESSAGE_IMAGES &&
                        entry.name == imageEntry(index, position) && key !in images)
                    val available = minOf(MAX_CHAT_IMAGE_BYTES.toLong(), MAX_CONVERSATION_IMAGE_BYTES - imageBytes).toInt()
                    require(entry.size in -1L..available.toLong())
                    val image = ChatImage.fromJpeg(zip.readBounded(available))
                    imageBytes += image.size
                    images[key] = image
                    zip.closeEntry()
                    continue
                }
                val limit = when (entry.name) {
                    MANIFEST -> MAX_METADATA
                    DRAFT -> MAX_ENCODED_CHAT_DRAFT_BYTES
                    in cardEntries -> {
                        require(cardEntries.none(entries::containsKey))
                        CharacterCards.MAX_FILE_BYTES
                    }
                    WORLD_INFO, in additionalWorldBookEntries -> WorldInfo.MAX_FILE_BYTES
                    else -> error("Unexpected backup entry")
                }
                require(entry.size in -1L..limit.toLong())
                entries[entry.name] = zip.readBounded(limit)
                zip.closeEntry()
            }
        }

        val manifest = decodeManifest(entries.getValue(MANIFEST))
        readTemplateOpening(manifest)
        val version = manifest.getInt("version")
        val draftBytes = entries.remove(DRAFT)
        val worldInfo = if (version == WORLD_INFO_VERSION || (version >= MEMORY_VERSION && manifest.has("worldInfoName"))) {
            WorldInfo.read(entries.remove(WORLD_INFO) ?: error("Missing world info"), manifest.get("worldInfoName") as String)
        } else null
        val additionalWorldBooks = manifest.additionalWorldBookNames().mapIndexed { index, name ->
            val bytes = entries.remove(additionalWorldBookEntry(index)) ?: error("Missing world book")
            WorldInfo.read(bytes, name)
        }
        val memory = if (version == MEMORY_VERSION || (version >= USER_PERSONA_VERSION && manifest.has("memory"))) {
            (manifest.get("memory") as String).also {
                require(it.isNotBlank() && it.length <= MAX_CONVERSATION_MEMORY_LENGTH)
            }
        } else ""
        val cardName = manifest.get("card")
        if (version < REPLY_CHARACTER_VERSION) require((version == CHARX_VERSION) == (cardName == CHARX))
        val card = when (cardName) {
            JSONObject.NULL -> {
                require(entries.size == 1)
                null
            }
            in cardEntries -> {
                require(entries.size == 2)
                val bytes = entries.getValue(cardName as String)
                require(cardFilename(bytes) == cardName)
                if (cardName == CHARX) CharacterCards.read(bytes)
                bytes
            }
            else -> error("Unknown card format")
        }
        val hasPersona = version in USER_PERSONA_VERSION..CARD_FREE_PERSONA_VERSION ||
            (version >= CHARX_VERSION && manifest.has("userPersona"))
        val userPersona = if (hasPersona) {
            require(version != USER_PERSONA_VERSION || card != null)
            (manifest.get("userPersona") as String).also {
                require(it.isNotBlank() && it.length <= MAX_USER_PERSONA_LENGTH)
            }
        } else ""
        val messages = readMessages(manifest)
        if (version < EXCLUDED_MESSAGES_VERSION) require(images.isNotEmpty() == (version == MESSAGE_IMAGES_VERSION))
        val alternatives = mutableMapOf<Int, List<String>>()
        val alternativeSpeakers = mutableMapOf<Int, List<String?>>()
        val alternativeCharacterIds = mutableMapOf<Int, List<String?>>()
        val turns = List(messages.length()) { index ->
            val message = messages.getJSONObject(index)
            require(!message.has("loreActivations") || version >= LORE_TIMING_VERSION)
            require(!message.has("chapter") || version >= CHAPTER_VERSION)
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
                if (message.has("alternativeCharacterIds")) {
                    val ids = message.getJSONArray("alternativeCharacterIds")
                    require(ids.length() == values.size)
                    val characters = List(ids.length()) { position ->
                        if (ids.isNull(position)) null else ids.get(position) as String
                    }
                    require(characters[values.indexOf(turn.content)] == turn.replyCharacterId)
                    require(characters.withIndex().all { (position, id) ->
                        id == null || (if (index in alternativeSpeakers) alternativeSpeakers.getValue(index)[position] else turn.speakerName) != null
                    })
                    alternativeCharacterIds[index] = characters
                }
            }
            val count = if (message.has("imageCount")) {
                require(version >= MULTIPLE_IMAGES_VERSION && message.opt("image") == true)
                (message.get("imageCount") as Int).also { require(it in 2..MAX_MESSAGE_IMAGES) }
            } else if (message.opt("image") == true) 1 else 0
            if (count > 0) require(turn.role == "user" || version >= ASSISTANT_IMAGES_VERSION)
            turn.copy(images = List(count) { position -> requireNotNull(images.remove(index to position)) })
        }
        require(images.isEmpty())
        require(turns.any { it.chapter != null } == (version == CHAPTER_VERSION))
        if (version <= MULTIPLE_IMAGES_VERSION) {
            require(turns.any { it.images.size > 1 } == (version == MULTIPLE_IMAGES_VERSION))
        }
        if (version < ASSISTANT_IMAGES_VERSION) {
            require(turns.any(ChatTurn::excludedFromContext) == (version == EXCLUDED_MESSAGES_VERSION))
        }
        if (version <= ASSISTANT_IMAGES_VERSION) {
            require(turns.any { it.role == "assistant" && it.images.isNotEmpty() } == (version == ASSISTANT_IMAGES_VERSION))
        }
        val title = (manifest.opt("title") as? String)?.let(::cleanConversationTitle)?.ifBlank { null }
        val userName = (manifest.opt("userName") as? String)?.let(::cleanConversationTitle).orEmpty()
        val generation = if (manifest.has("generationSettings")) {
            readGenerationSettings(manifest.getJSONObject("generationSettings"))
        } else GenerationSettings()
        val replyInstructions = if (manifest.has("replyInstructions")) {
            (manifest.get("replyInstructions") as String).also { require(it.length <= MAX_REPLY_INSTRUCTIONS_LENGTH) }
        } else ""
        val authorNote = if (version == AUTHOR_NOTE_VERSION || version > AUTHOR_NOTE_VERSION && manifest.has("authorNote")) {
            readAuthorNote(manifest.getJSONObject("authorNote"))
        } else {
            require(!manifest.has("authorNote"))
            null
        }
        val promptOverrides = if (version == PROMPT_OVERRIDES_VERSION ||
            version >= LORE_TIMING_VERSION && manifest.has("promptOverrides")
        ) {
            manifest.getJSONObject("promptOverrides").readChatPromptOverrides().also { require(!it.isEmpty) }
        } else {
            require(!manifest.has("promptOverrides"))
            ChatPromptOverrides()
        }
        val preferredReplyCharacterId = when (version) {
            PREFERRED_REPLY_CHARACTER_VERSION -> manifest.get("preferredReplyCharacterId") as String
            in SAVED_REPLY_CHARACTERS_VERSION..CHAPTER_VERSION ->
                if (manifest.has("preferredReplyCharacterId")) manifest.get("preferredReplyCharacterId") as String else null
            else -> {
                require(!manifest.has("preferredReplyCharacterId"))
                null
            }
        }
        val savedReplyCharacterIds = if (version == SAVED_REPLY_CHARACTERS_VERSION ||
            version >= MESSAGE_IMAGES_VERSION && manifest.has("savedReplyCharacterIds")
        ) {
            val saved = manifest.getJSONArray("savedReplyCharacterIds")
            require(saved.length() in 1..replyCards.size)
            buildSet {
                repeat(saved.length()) { require(add(saved.get(it) as String)) }
            }
        } else {
            require(!manifest.has("savedReplyCharacterIds"))
            emptySet()
        }
        val replyRoundOrder = if (manifest.has("replyRoundOrder")) {
            val order = manifest.getJSONArray("replyRoundOrder")
            require(version >= SAVED_REPLY_CHARACTERS_VERSION)
            require(order.length() in 2..(savedReplyCharacterIds.size + if (card == null) 0 else 1))
            readReplyRoundOrder(order).also {
                require(it == validReplyRoundOrder(it, savedReplyCharacterIds, card != null))
            }
        } else emptyList()
        val draft = if (version == DRAFT_VERSION || version == CHAPTER_VERSION && draftBytes != null) {
            requireNotNull(ChatDraft.decode(requireNotNull(draftBytes).decodeToString(throwOnInvalidSequence = true)))
                .also { requireDraft(it, turns) }
        } else {
            require(draftBytes == null)
            null
        }
        val backup = ChatBackup(
            card, turns, alternatives, title, userName, worldInfo, memory, userPersona, generation, alternativeSpeakers,
            replyInstructions, replyCards, alternativeCharacterIds, preferredReplyCharacterId, savedReplyCharacterIds, replyRoundOrder,
            authorNote = authorNote,
            promptOverrides = promptOverrides,
            additionalWorldBooks = additionalWorldBooks,
            draft = draft,
            readingMessageIndex = (manifest.opt("readingMessageIndex") as? Int)?.takeIf { it in turns.indices },
        )
        if (version < MESSAGE_IMAGES_VERSION) {
            require((version >= REPLY_CHARACTER_VERSION) == replyCards.isNotEmpty())
        }
        require(replyCards.keys == backup.usedReplyCharacterIds())
        return backup
    }

    private fun requireDraft(draft: ChatDraft, turns: List<ChatTurn>) {
        require(draft.hasContent && draft.beforeDeletion == null &&
            draft.afterUserTurn == turns.indexOfLast { it.role == "user" } &&
            draft.text.length <= MAX_CHAT_DRAFT_LENGTH && draft.images.size <= MAX_MESSAGE_IMAGES)
    }

    private fun JSONObject.additionalWorldBookNames(): List<String> {
        val version = getInt("version")
        if (version < ADDITIONAL_WORLD_BOOKS_VERSION) {
            require(!has("additionalWorldBookNames"))
            return emptyList()
        }
        if (version > ADDITIONAL_WORLD_BOOKS_VERSION && !has("additionalWorldBookNames")) return emptyList()
        val names = getJSONArray("additionalWorldBookNames")
        require(names.length() in 1..MAX_ADDITIONAL_WORLD_BOOKS)
        val seen = mutableSetOf<String>()
        return List(names.length()) { index ->
            (names.get(index) as String).also { name ->
                require(name.isNotEmpty() && name == cleanConversationTitle(name) && seen.add(name.lowercase()))
            }
        }
    }

    private fun ZipFile.manifest(): JSONObject {
        val entry = requireNotNull(getEntry(MANIFEST))
        require(entry.size in 1L..MAX_METADATA.toLong())
        return getInputStream(entry).use { decodeManifest(it.readBounded(MAX_METADATA)) }
    }

    private fun decodeManifest(bytes: ByteArray): JSONObject {
        val manifest = JSONObject(bytes.decodeToString(throwOnInvalidSequence = true))
        val version = manifest.get("version")
        require(manifest.get("format") == FORMAT && version is Int && version in 1..CHAPTER_VERSION)
        return manifest
    }

    private fun readMessages(manifest: JSONObject): JSONArray =
        manifest.getJSONArray("messages").also { require(it.length() <= MAX_TURNS) }

    private fun readTurn(message: JSONObject): ChatTurn {
        val role = message.getString("role")
        val content = message.get("content") as String
        require(role in roles && content.length <= MAX_TURN_CHARS)
        val speakerName = normalizedSpeaker(message.opt("speakerName"))
        val id = if (message.isNull("replyCharacterId")) null else message.get("replyCharacterId") as String
        require(id == null || role == "assistant" && speakerName != null && replyCharacterIdPattern.matches(id))
        val loreActivations = if (message.has("loreActivations")) {
            require(role == "assistant")
            message.getJSONArray("loreActivations").readLoreReplyActivations().also { require(it.isNotEmpty()) }
        } else emptyList()
        return ChatTurn(
            role, content, speakerName,
            bookmarked = message.opt("bookmarked") == true,
            replyCharacterId = id,
            excludedFromContext = message.opt("excludedFromContext") == true,
            loreActivations = loreActivations,
            chapter = if (message.has("chapter")) message.getJSONObject("chapter").readChatChapter() else null,
        )
    }

    private fun validateReplyCards(cards: Map<String, ByteArray>) {
        require(cards.values.sumOf { it.size.toLong() } <= MAX_REPLY_CHARACTER_BYTES)
        cards.forEach { (id, bytes) -> validateReplyCard(id, bytes) }
    }

    private fun validateReplyCard(id: String, bytes: ByteArray) {
        require(bytes.size in 1..CharacterCards.MAX_METADATA_BYTES && id == characterCardId(bytes))
        require(CharacterCards.format(bytes) == CardFormat.Json)
        CharacterCards.read(bytes)
    }

    private fun validateAlternatives(turn: ChatTurn, replies: List<String>) {
        require(turn.role == "assistant" && replies.size >= 2 && turn.content in replies)
        require(replies.all { it.isNotBlank() && it.length <= MAX_TURN_CHARS } && replies.distinct().size == replies.size)
    }

    private fun imageEntry(index: Int, position: Int): String =
        if (position == 0) "$IMAGES_PREFIX$index.jpg" else "$IMAGES_PREFIX$index-$position.jpg"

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
