package app.nicecard.tavern

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.json.JSONObject
import org.json.JSONTokener
import java.io.BufferedInputStream
import java.io.InputStream
import kotlin.coroutines.cancellation.CancellationException

enum class ChatImportIssue { ReadFailed, SaveFailed, LibraryBackup, ReviewedMatchChanged, SpeakerSettingsLimit }

data class ChatImportFailure(val filename: String?, val issue: ChatImportIssue)

data class ChatImportResult<ID>(val importedIds: Set<ID>, val failures: List<ChatImportFailure>) {
    val added: Int get() = importedIds.size
}

data class ChatImportCardMatch(val speakerKey: String, val cardId: String, val contentId: String, val name: String)

data class ChatImportGroupMatch(val speakerCount: Int, val cards: List<ChatImportCardMatch>)

data class ChatImportFile<T>(
    val source: T,
    val filename: String?,
    val matchedCard: ChatImportCardMatch? = null,
    val matchedGroup: ChatImportGroupMatch? = null,
) {
    val hasMatch: Boolean get() = matchedCard != null || matchedGroup?.cards?.isNotEmpty() == true
}

class ChatImportBatch<T>(val files: List<ChatImportFile<T>>, val character: ChatBackup?) {
    val cardName = character?.originalCard?.let { CharacterCards.read(it).name }
    val hasMatchedCards = files.any(ChatImportFile<T>::hasMatch)

    fun selected(indices: Set<Int>, useMatchedCards: Boolean = true): List<ChatImportFile<T>> =
        files.filterIndexed { index, _ -> index in indices }.map { file ->
            if (useMatchedCards) file else file.copy(matchedCard = null, matchedGroup = null)
        }
}

class ChatImportPreview(
    val filename: String?,
    val backup: ChatBackup,
    val canChooseCard: Boolean = false,
    val matchedSavedCard: Boolean = false,
    val groupSpeakers: List<String> = emptyList(),
    val groupAssignments: Map<String, String> = emptyMap(),
    val unresolvedWorldBookName: String? = null,
    val groupSpeakerSettingsLimited: Boolean = false,
) {
    val card = backup.originalCard?.let(CharacterCards::read)
    val title = backup.title ?: card?.name ?: suggestedConversationTitle(backup.turns)
    val recentMessages = ChatBackups.previewMessages(backup.turns)
    val worldBooks = listOfNotNull(backup.worldInfo?.name) + backup.additionalWorldBooks.map { it.name }

    fun withCard(bytes: ByteArray?): ChatImportPreview {
        check(canChooseCard)
        val updated = backup.copy(
            originalCard = bytes,
            preferredReplyCharacterId = if (groupSpeakers.isEmpty()) backup.preferredReplyCharacterId
            else backup.savedReplyCharacterIds.firstOrNull().takeIf { bytes == null },
        )
        return ChatImportPreview(
            filename, updated, canChooseCard = true, groupSpeakers = groupSpeakers, groupAssignments = groupAssignments,
            unresolvedWorldBookName = unresolvedWorldBookName, groupSpeakerSettingsLimited = groupSpeakerSettingsLimited,
        )
    }

    suspend fun <T : Any> withGroupSpeakers(
        selection: Map<String, LibraryCharacter<T>?>,
        readCard: (LibraryCharacter<T>) -> ByteArray,
    ): ChatImportPreview {
        require(groupSpeakers.isNotEmpty() && selection.keys == groupSpeakers.toSet())
        val cards = groupSpeakers.mapNotNull { name -> selection[name]?.let { name to it } }.toMap()
        val updated = backup.withImportedGroupSpeakers(cards, LibraryCharacter<T>::contentId, readCard)
        val assignments = groupSpeakers.associate { speakerNameKey(it) to selection[it]?.contentId.orEmpty() }
        return ChatImportPreview(filename, updated, canChooseCard, matchedSavedCard, groupSpeakers, assignments, unresolvedWorldBookName)
    }

    fun withWorldBook(worldBook: WorldInfo?): ChatImportPreview {
        check(unresolvedWorldBookName != null)
        require(worldBook == null || backup.additionalWorldBooks.none { it.name.equals(worldBook.name, ignoreCase = true) })
        return ChatImportPreview(
            filename, backup.copy(worldInfo = worldBook), canChooseCard, matchedSavedCard, groupSpeakers, groupAssignments,
            unresolvedWorldBookName, groupSpeakerSettingsLimited,
        )
    }
}

private suspend fun <T> ChatBackup.withImportedGroupSpeakers(
    selection: Map<String, T>,
    contentId: (T) -> String,
    readCard: (T) -> ByteArray,
): ChatBackup {
    val context = currentCoroutineContext()
    val snapshotIds = mutableMapOf<String, String>()
    val cardsByName = mutableMapOf<String, String>()
    val snapshots = linkedMapOf<String, ByteArray>()
    var snapshotBytes = 0L
    for ((name, card) in selection) {
        context.ensureActive()
        val sourceId = contentId(card)
        cardsByName[speakerNameKey(name)] = snapshotIds.getOrPut(sourceId) {
            val bytes = readCard(card)
            require(characterCardId(bytes) == sourceId)
            val snapshot = ReplyCharacterCard.from(bytes)
            if (snapshot.id !in snapshots) {
                snapshotBytes += snapshot.metadata.size
                if (snapshotBytes > MAX_REPLY_CHARACTER_BYTES) throw SpeakerSettingsLimit()
                snapshots[snapshot.id] = snapshot.metadata
            }
            snapshot.id
        }
    }
    fun replyId(name: String?) = name?.let { cardsByName[speakerNameKey(it)] }

    val restoredTurns = turns.map { turn ->
        if (turn.role == "assistant") turn.copy(replyCharacterId = replyId(turn.speakerName)) else turn
    }
    val versionIds = alternatives.keys.mapNotNull { index ->
        val current = restoredTurns[index].replyCharacterId
        val versions = versionsAt(index).map { replyId(it.speakerName) }
        if (versions.any { it != current }) index to versions else null
    }.toMap()
    return copy(
        turns = restoredTurns,
        replyCharacterCards = snapshots,
        alternativeCharacterIds = versionIds,
        preferredReplyCharacterId = snapshots.keys.firstOrNull().takeIf { originalCard == null },
        savedReplyCharacterIds = snapshots.keys.toSet(),
        replyRoundOrder = snapshots.keys.toList().takeIf { it.size > 1 }.orEmpty(),
    ).also(ChatBackups::validateImportedMessages)
}

internal data class ImportedSillyTavernChat(
    val backup: ChatBackup,
    val bookName: String?,
    val personaId: String?,
    val userName: String,
    val avatars: List<String?>,
    val skippedImages: Int,
    val soloSpeakerName: String?,
    val groupTranscript: Boolean,
) {
    val groupSpeakers: List<String>
        get() = if (groupTranscript) historicalSpeakerNames(backup.turns, emptyList()) else emptyList()

    val referencedWorldBookName: String? get() = bookName?.let(::cleanConversationTitle)?.takeIf(String::isNotBlank)

    fun unresolvedWorldBookName(imported: ChatBackup): String? = referencedWorldBookName?.takeIf { name ->
        imported.worldInfo == null && imported.additionalWorldBooks.none { it.name.equals(name, ignoreCase = true) }
    }

    fun groupSpeakerKeysWithSeveralAvatars(): Set<String> = backup.turns.asSequence().zip(avatars.asSequence())
        .mapNotNull { (turn, avatar) ->
            if (avatar == null) null else turn.speakerName?.let { speakerNameKey(it) to avatar }
        }
        .distinct()
        .groupingBy { it.first }.eachCount()
        .filterValues { it > 1 }.keys
}

object ChatImports {
    private const val MAX_JSONL_BYTES = 8 * 1024 * 1024

    fun read(
        source: InputStream,
        filename: String?,
        findWorldBook: (String) -> WorldInfo? = { null },
    ): ChatBackup = source.buffered().use { input ->
        if (isZip(input)) ChatBackups.read(input) else readSillyTavern(input, filename, findWorldBook = findWorldBook)
    }

    fun isZip(input: BufferedInputStream): Boolean {
        input.mark(4)
        val zip = input.read() == 0x50 && input.read() == 0x4B &&
            input.read() == 0x03 && input.read() == 0x04
        input.reset()
        return zip
    }

    fun readForCharacter(
        source: InputStream,
        filename: String?,
        character: ChatBackup,
        findWorldBook: (String) -> WorldInfo? = { null },
    ): ChatBackup = readSillyTavernRecord(source, filename, requireNotNull(character.originalCard))
        .standaloneChat(character, findWorldBook)

    fun previewSillyTavernForCharacter(
        source: InputStream,
        filename: String?,
        character: ChatBackup,
        findWorldBook: (String) -> WorldInfo?,
    ): ChatImportPreview {
        val chat = readSillyTavernRecord(source, filename, requireNotNull(character.originalCard))
        val backup = chat.standaloneChat(character, findWorldBook)
        return ChatImportPreview(filename, backup, unresolvedWorldBookName = chat.unresolvedWorldBookName(backup))
    }

    suspend fun previewSillyTavern(
        source: InputStream,
        filename: String?,
        findWorldBook: (String) -> WorldInfo?,
        savedCards: SavedCharacterCards,
    ): ChatImportPreview {
        val chat = readSillyTavernRecord(source, filename, preservePlayerNames = true, preserveAssistantNames = true)
        val card = chat.soloSpeakerName?.let { savedCards.findUniqueSpeakerCard(it) }
        val transcript = chat.standaloneChat(null, findWorldBook).copy(originalCard = card)
        val speakers = chat.groupSpeakers
        val matches = if (speakers.isEmpty()) emptyList() else {
            val bySpeaker = speakerCardsByName(savedCards.list<Unit>(emptyList()) { null })
            chat.matchGroupSpeakers(speakers, bySpeaker)
        }
        var groupSpeakerSettingsLimited = false
        val backup = try {
            transcript.withMatchedGroupSpeakers(matches, savedCards)
        } catch (_: ReviewedMatchChanged) {
            transcript
        } catch (_: SpeakerSettingsLimit) {
            groupSpeakerSettingsLimited = true
            transcript
        }
        val assignments = if (backup === transcript) emptyMap() else matches.associate { it.speakerKey to it.contentId }
        return ChatImportPreview(
            filename,
            backup,
            canChooseCard = true,
            matchedSavedCard = card != null,
            groupSpeakers = speakers,
            groupAssignments = assignments,
            unresolvedWorldBookName = chat.unresolvedWorldBookName(backup),
            groupSpeakerSettingsLimited = groupSpeakerSettingsLimited,
        )
    }

    private fun ImportedSillyTavernChat.standaloneChat(
        character: ChatBackup?,
        findWorldBook: (String) -> WorldInfo?,
    ): ChatBackup {
        val attachments = character?.additionalWorldBooks.orEmpty()
        val world = character?.worldInfo ?: referencedWorldBookName
            ?.takeIf { name -> attachments.none { it.name.equals(name, ignoreCase = true) } }
            ?.let(findWorldBook)
        return backup.copy(
            userName = character?.userName?.ifBlank { userName } ?: userName,
            worldInfo = world,
            additionalWorldBooks = attachments,
            userPersona = character?.userPersona.orEmpty(),
            replyInstructions = character?.replyInstructions.orEmpty(),
        )
    }

    suspend fun <T> reviewBatch(
        files: List<ChatImportFile<T>>,
        character: ChatBackup?,
        open: (T) -> InputStream,
        savedCards: SavedCharacterCards,
    ): ChatImportBatch<T> {
        if (character != null) return ChatImportBatch(files, character)
        val bySpeaker = speakerCardsByName(savedCards.list<Unit>(emptyList()) { null })
        if (bySpeaker.isEmpty()) return ChatImportBatch(files, null)
        val reviewed = files.map { file ->
            currentCoroutineContext().ensureActive()
            val chat = try {
                open(file.source).buffered().use { input ->
                    if (isZip(input)) null else readSillyTavernRecord(input, file.filename)
                }
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                null
            } ?: return@map file
            val speakers = chat.groupSpeakers
            file.copy(
                matchedCard = chat.soloSpeakerName?.let { bySpeaker.uniqueMatch(it) },
                matchedGroup = speakers.takeIf { it.isNotEmpty() }?.let {
                    ChatImportGroupMatch(it.size, chat.matchGroupSpeakers(it, bySpeaker))
                },
            )
        }
        return ChatImportBatch(reviewed, null)
    }

    private fun Map<String, List<LibraryCharacter<Unit>>>.uniqueMatch(speaker: String): ChatImportCardMatch? {
        val key = speakerNameKey(speaker)
        val card = this[key]?.singleOrNull() ?: return null
        return ChatImportCardMatch(key, card.id, card.contentId, card.name)
    }

    private fun ImportedSillyTavernChat.matchGroupSpeakers(
        speakers: List<String>,
        bySpeaker: Map<String, List<LibraryCharacter<Unit>>>,
    ): List<ChatImportCardMatch> {
        val ambiguous = groupSpeakerKeysWithSeveralAvatars()
        return speakers.filterNot { speakerNameKey(it) in ambiguous }.mapNotNull { bySpeaker.uniqueMatch(it) }
    }

    private suspend fun ChatBackup.withMatchedGroupSpeakers(
        matches: List<ChatImportCardMatch>,
        savedCards: SavedCharacterCards,
    ): ChatBackup {
        if (matches.isEmpty()) return this
        return withImportedGroupSpeakers(
            matches.associateBy(ChatImportCardMatch::speakerKey),
            ChatImportCardMatch::contentId,
        ) { it.readCard(savedCards) }
    }

    private class ReviewedMatchChanged : Exception()

    private fun ChatImportCardMatch.readCard(savedCards: SavedCharacterCards): ByteArray {
        val bytes = runCatching { savedCards.read(cardId) }.getOrNull()
        return bytes?.takeIf { characterCardId(it) == contentId } ?: throw ReviewedMatchChanged()
    }

    suspend fun <T, ID> importChats(
        files: List<ChatImportFile<T>>,
        character: ChatBackup?,
        open: (T) -> InputStream,
        findWorldBook: (String) -> WorldInfo? = { null },
        savedCards: SavedCharacterCards,
        save: suspend (ChatBackup) -> ID,
    ): ChatImportResult<ID> {
        val importedIds = mutableSetOf<ID>()
        val failures = mutableListOf<ChatImportFailure>()
        for (file in files) {
            currentCoroutineContext().ensureActive()
            val (source, name, matchedCard, matchedGroup) = file
            val backup = try {
                open(source).buffered().use { input ->
                    val zip = isZip(input)
                    when {
                        zip && file.hasMatch -> throw ReviewedMatchChanged()
                        zip && ChatLibrary.matches(input) -> null
                        character != null -> readForCharacter(input, name, character, findWorldBook)
                        zip -> ChatBackups.read(input)
                        else -> {
                            val chat = readSillyTavernRecord(
                                input, name, preservePlayerNames = true, preserveAssistantNames = true,
                            )
                            if (matchedCard != null && chat.soloSpeakerName?.let(::speakerNameKey) != matchedCard.speakerKey) {
                                throw ReviewedMatchChanged()
                            }
                            val card = matchedCard?.readCard(savedCards)
                            val transcript = chat.standaloneChat(null, findWorldBook).copy(originalCard = card)
                            if (matchedGroup == null || matchedGroup.cards.isEmpty()) transcript else {
                                val speakerKeys = chat.groupSpeakers.map(::speakerNameKey).toSet()
                                val ambiguous = chat.groupSpeakerKeysWithSeveralAvatars()
                                if (speakerKeys.size != matchedGroup.speakerCount ||
                                    matchedGroup.cards.any { it.speakerKey !in speakerKeys || it.speakerKey in ambiguous }
                                ) throw ReviewedMatchChanged()
                                transcript.withMatchedGroupSpeakers(matchedGroup.cards, savedCards)
                            }
                        }
                    }
                }
            } catch (_: ReviewedMatchChanged) {
                failures += ChatImportFailure(name, ChatImportIssue.ReviewedMatchChanged)
                continue
            } catch (_: SpeakerSettingsLimit) {
                failures += ChatImportFailure(name, ChatImportIssue.SpeakerSettingsLimit)
                continue
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                failures += ChatImportFailure(name, ChatImportIssue.ReadFailed)
                continue
            }
            if (backup == null) {
                failures += ChatImportFailure(name, ChatImportIssue.LibraryBackup)
                continue
            }
            try {
                importedIds.add(save(backup))
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                failures += ChatImportFailure(name, ChatImportIssue.SaveFailed)
            }
        }
        return ChatImportResult(importedIds, failures)
    }

    private data class ImportedMessage(
        val turn: ChatTurn,
        val sourceName: String?,
        val replies: List<ReplyVersion>,
        val avatar: String?,
    )

    fun readSillyTavern(
        source: InputStream,
        filename: String?,
        originalCard: ByteArray? = null,
        findWorldBook: (String) -> WorldInfo? = { null },
    ): ChatBackup = readSillyTavernRecord(source, filename, originalCard).standaloneChat(null, findWorldBook)

    internal fun readSillyTavernRecord(
        source: InputStream,
        filename: String?,
        originalCard: ByteArray? = null,
        preservePlayerNames: Boolean = false,
        preserveAssistantNames: Boolean = false,
        loadImage: ((url: String, imageOnly: Boolean) -> ChatImage?)? = null,
    ): ImportedSillyTavernChat = source.use {
        val text = it.readBounded(MAX_JSONL_BYTES).decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF")
        val messages = mutableListOf<ImportedMessage>()
        var firstLine = true
        var firstAssistantName: String? = null
        var groupTranscript = false
        var bookName: String? = null
        var personaId: String? = null
        var authorNote: AuthorNote? = null
        var promptOverrides = ChatPromptOverrides()
        var userName = ""
        var previousRecordSummary: String? = null
        var summary: String? = null
        var recordCount = 0
        var imageBytes = 0L
        var skippedImages = 0
        for (line in text.lineSequence()) {
            if (line.isBlank()) continue
            val parser = JSONTokener(line)
            val entry = parser.nextValue() as? JSONObject ?: error("Invalid JSONL record")
            require(parser.nextClean() == '\u0000')
            if (firstLine) {
                firstLine = false
                if (!entry.has("mes") && (entry.has("chat_metadata") ||
                        (entry.has("user_name") && entry.has("character_name")))
                ) {
                    val metadata = entry.optJSONObject("chat_metadata")
                    bookName = metadata?.opt("world_info") as? String
                    personaId = metadata?.opt("persona") as? String
                    authorNote = metadata?.readSillyTavernAuthorNote()
                    if (metadata != null) promptOverrides = metadata.readSillyTavernPromptOverrides()
                    userName = normalizedSpeaker(entry.opt("user_name"))?.takeUnless { it == "unused" }.orEmpty()
                    continue
                }
            }
            // SillyTavern restores the latest summary before the final message.
            summary = previousRecordSummary ?: summary
            previousRecordSummary = (entry.optJSONObject("extra")?.opt(SILLY_TAVERN_MEMORY_KEY) as? String)
                ?.trim()?.takeIf(String::isNotEmpty)
            recordCount++
            val excluded = entry.optBoolean("is_system")
            val name = normalizedSpeaker(entry.opt("name"))
            val user = entry.opt("is_user") as? Boolean
            val extra = entry.optJSONObject("extra")
            // SillyTavern also uses is_system for application notices and tool calls.
            if (excluded && user != true && (
                    user == null || name == null || name == "SillyTavern System" ||
                        name == "System" && extra == null ||
                        extra?.has("type") == true || extra?.has("tool_invocations") == true
                    )
            ) continue
            requireNotNull(user) { "Invalid message role" }
            val body = entry.get("mes") as? String ?: error("Invalid message text")
            require(body.length <= ChatBackups.MAX_TURN_CHARS)
            val imageOnly = body.isBlank()
            val references = if (loadImage != null) extra?.imageReferences().orEmpty() else emptyList()
            val images = buildList {
                for (url in references) {
                    if (size == MAX_MESSAGE_IMAGES || imageBytes >= MAX_CONVERSATION_IMAGE_BYTES) break
                    val image = loadImage?.invoke(url, imageOnly) ?: continue
                    if (imageBytes + image.size > MAX_CONVERSATION_IMAGE_BYTES) continue
                    add(image)
                    imageBytes += image.size
                }
            }
            skippedImages += references.size - images.size
            if (imageOnly && images.isEmpty()) continue
            require(messages.size < ChatBackups.MAX_TURNS)

            val avatar = if (user) null else (entry.opt("original_avatar") as? String)?.takeIf(String::isNotBlank)
            if (!user) {
                // Group records carry an original avatar. Older exports can have only the speaker names.
                val differentName = name != null && firstAssistantName?.equals(name, ignoreCase = true) == false
                groupTranscript = groupTranscript || avatar != null || differentName
                if (firstAssistantName == null) firstAssistantName = name
            }
            val speaker = entry.readSpeaker()
            val turn = ChatTurn(
                if (user) "user" else "assistant", if (imageOnly) "" else body, speaker,
                images = images, excludedFromContext = excluded,
            )
            val replies = if (user || imageOnly) emptyList() else readReplies(entry, ReplyVersion(body, speaker))
            messages += ImportedMessage(turn, name, replies, avatar)
        }
        require(messages.isNotEmpty())

        val alternatives = mutableMapOf<Int, List<String>>()
        val alternativeSpeakers = mutableMapOf<Int, List<String?>>()
        val turns = messages.mapIndexed { index, (turn, sourceName, replies) ->
            val preserveName = if (turn.role == "user") preservePlayerNames else preserveAssistantNames
            val defaultSpeaker = sourceName.takeIf { groupTranscript || preserveName }
            val speaker = turn.speakerName ?: defaultSpeaker
            if (replies.size > 1) {
                alternatives[index] = replies.map(ReplyVersion::content)
                val speakers = replies.map { it.speakerName ?: defaultSpeaker }
                if (speakers.any { it != speaker }) alternativeSpeakers[index] = speakers
            }
            turn.copy(speakerName = speaker)
        }
        val label = filename?.substringAfterLast('/')?.substringAfterLast('\\')
        val stem = if (label?.endsWith(".jsonl", ignoreCase = true) == true) label.dropLast(6) else label
        val title = stem?.let(::cleanConversationTitle)?.ifBlank { null }
        val memory = (if (recordCount == 1) previousRecordSummary else summary).orEmpty()
            .take(MAX_CONVERSATION_MEMORY_LENGTH).dropLastWhile(Char::isHighSurrogate).trimEnd()
        val backup = ChatBackup(
            originalCard, turns, alternatives, title, memory = memory, alternativeSpeakers = alternativeSpeakers,
            authorNote = authorNote,
            promptOverrides = promptOverrides,
        ).also(ChatBackups::validateImportedMessages)
        val player = userName.ifEmpty { messages.firstOrNull { it.turn.role == "user" }?.sourceName.orEmpty() }
        val soloSpeaker = firstAssistantName?.takeUnless {
            groupTranscript || speakerNameKey(it) in setOf("assistant", "助手", "unused")
        }
        ImportedSillyTavernChat(
            backup, bookName, personaId, player, messages.map(ImportedMessage::avatar), skippedImages, soloSpeaker, groupTranscript,
        )
    }

    private fun JSONObject.imageReferences(): List<String> = buildList {
        val media = optJSONArray("media")
        if (media != null) {
            fun imageAt(index: Int): String? {
                val item = media.optJSONObject(index) ?: return null
                return (item.opt("url") as? String)?.takeIf { it.isNotBlank() && item.opt("type") == "image" }
            }
            val selected = optInt("media_index", -1)
            imageAt(selected)?.let(::add)
            for (index in 0 until media.length()) {
                if (index != selected) imageAt(index)?.let(::add)
            }
        }
        (opt("image") as? String)?.takeIf(String::isNotBlank)?.let(::add)
        val previousImages = optJSONArray("image_swipes")
        if (previousImages != null) {
            for (index in 0 until previousImages.length()) {
                (previousImages.opt(index) as? String)?.takeIf(String::isNotBlank)?.let(::add)
            }
        }
    }.distinct()

    private fun readReplies(entry: JSONObject, selected: ReplyVersion): List<ReplyVersion> {
        val swipes = entry.optJSONArray("swipes") ?: return emptyList()
        val swipeInfo = entry.optJSONArray("swipe_info")
        val selectedIndex = entry.optInt("swipe_id", -1)
        val replies = buildList {
            repeat(swipes.length()) { index ->
                val reply = if (index == selectedIndex) selected.content else swipes.opt(index) as? String
                if (!reply.isNullOrBlank()) {
                    require(reply.length <= ChatBackups.MAX_TURN_CHARS)
                    val speaker = if (reply == selected.content) selected.speakerName else swipeInfo?.optJSONObject(index)?.readSpeaker()
                    add(ReplyVersion(reply, speaker))
                }
            }
            if (selected !in this) add(selected)
        }
        return replies.distinctBy { it.content }
    }

    private fun JSONObject.readSpeaker(): String? =
        normalizedSpeaker(optJSONObject("extra")?.opt(SILLY_TAVERN_SPEAKER_KEY))
}
