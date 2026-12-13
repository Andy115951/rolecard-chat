package app.nicecard.tavern

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.FilterInputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.DigestInputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.io.encoding.Base64

data class LibraryChat(
    val updatedAt: Long,
    val archived: Boolean,
    val pinned: Boolean = false,
    val branchSourceIndex: Int? = null,
    val group: String? = null,
)

data class LibraryBackupOverview(
    val chatCount: Int,
    val archivedCount: Int,
    val savedCardCount: Int,
    val hasSavedRoles: Boolean,
    val generationPresetCount: Int = 0,
    val savedWorldBookCount: Int = 0,
    val quickPhraseCount: Int = 0,
    val openingTemplateCount: Int = 0,
) {
    val hasLibraryItems: Boolean
        get() = savedCardCount > 0 || hasSavedRoles || generationPresetCount > 0 ||
            savedWorldBookCount > 0 || quickPhraseCount > 0 || openingTemplateCount > 0

    fun withoutChats() = copy(chatCount = 0, archivedCount = 0)
}

data class LibraryRestoreChat(val position: Int, val record: LibraryChat, val preview: ChatBackupPreview)

data class LibraryRestoreChoices(val chats: List<LibraryRestoreChat>, val sourceHash: String)

data class LibraryRestoreSelection(val sourceId: String, val positions: Set<Int>, val sourceHash: String)

enum class LibraryItemKind { CharacterCard, WorldBook, OpeningTemplate, UserRole, GenerationPreset, QuickPhrase }

data class LibraryItemPosition(val kind: LibraryItemKind, val index: Int)

data class LibraryItemInventory(val names: Map<LibraryItemKind, List<String>>, val sourceHash: String) {
    fun contains(selection: LibraryItemRestoreSelection) = sourceHash == selection.sourceHash &&
        selection.positions.isNotEmpty() &&
        selection.positions.all { it.index in names[it.kind].orEmpty().indices }
}

data class LibraryItemRestoreSelection(val sourceId: String, val positions: Set<LibraryItemPosition>, val sourceHash: String) {
    fun overview(): LibraryBackupOverview {
        val counts = positions.groupingBy(LibraryItemPosition::kind).eachCount()
        return LibraryBackupOverview(
            chatCount = 0, archivedCount = 0,
            savedCardCount = counts[LibraryItemKind.CharacterCard] ?: 0,
            hasSavedRoles = LibraryItemKind.UserRole in counts,
            generationPresetCount = counts[LibraryItemKind.GenerationPreset] ?: 0,
            savedWorldBookCount = counts[LibraryItemKind.WorldBook] ?: 0,
            quickPhraseCount = counts[LibraryItemKind.QuickPhrase] ?: 0,
            openingTemplateCount = counts[LibraryItemKind.OpeningTemplate] ?: 0,
        )
    }
}

class LibraryRestoreSourceChanged : IllegalStateException("Backup changed after it was reviewed")

sealed interface LibraryExportSubset {
    val sourceHash: String

    data class Chats(val positions: Set<Int>, override val sourceHash: String) : LibraryExportSubset
    data class Items(val positions: Set<LibraryItemPosition>, override val sourceHash: String) : LibraryExportSubset
}

data class RestoredLibrary(
    val chatCount: Int,
    val userRoleLibrary: UserRoleLibrary,
    val generationPresets: List<GenerationPreset>,
    val savedWorldBooks: List<SavedWorldBook>,
    val quickPhrases: List<QuickPhrase>,
)

object ChatLibrary {
    private const val FORMAT = "nicecard-library"
    private const val BRANCHES_VERSION = 7
    private const val GROUPS_VERSION = 8
    private const val TEMPLATES_VERSION = 9
    private const val INDEX = "library.json"
    private const val SAVED_ROLES = "user-roles.json"
    private const val GENERATION_PRESETS = "generation-presets.json"
    private const val SAVED_WORLD_BOOKS = "world-books.json"
    private const val QUICK_PHRASES = "quick-phrases.json"
    private const val MAX_INDEX_BYTES = 4 * 1024 * 1024
    private const val MAX_CHATS = 10_000
    private const val MAX_SAVED_CARDS = 10_000
    private const val MAX_OPENING_TEMPLATES = 10_000
    private const val MAX_CHAT_ZIP_BYTES = 30 * 1024 * 1024 + MAX_REPLY_CHARACTER_BYTES +
        MAX_CONVERSATION_IMAGE_BYTES + MAX_ADDITIONAL_WORLD_BOOKS * WorldInfo.MAX_FILE_BYTES +
        MAX_ENCODED_CHAT_DRAFT_BYTES
    // Version and two length-prefixed UTF fields precede the nested ZIP.
    private const val MAX_TEMPLATE_BYTES = MAX_CHAT_ZIP_BYTES + 4 + 2 * (2 + 65_535)
    // Local ZIP header, filename and extra field.
    private const val ZIP_HEADER_BYTES = 30 + 2 * 65_535

    private data class Index(
        val chats: List<LibraryChat>,
        val savedCardCount: Int = 0,
        val favoriteCardPositions: Set<Int> = emptySet(),
        val hasSavedRoles: Boolean = false,
        val generationPresetCount: Int = 0,
        val savedWorldBookCount: Int = 0,
        val quickPhraseCount: Int = 0,
        val openingTemplates: List<UUID> = emptyList(),
    ) {
        fun overview() = LibraryBackupOverview(
            chats.size, chats.count { it.archived }, savedCardCount, hasSavedRoles, generationPresetCount, savedWorldBookCount,
            quickPhraseCount, openingTemplates.size,
        )
    }

    fun readOverview(source: InputStream): LibraryBackupOverview =
        ZipInputStream(source).use { readIndex(it).overview() }

    suspend fun readChatChoices(source: InputStream, expectedOverview: LibraryBackupOverview): List<LibraryRestoreChat> =
        ZipInputStream(source).use { zip ->
            val index = readIndex(zip)
            require(index.overview() == expectedOverview)
            val buffer = ByteArray(8192)
            val choices = index.chats.mapIndexed { position, chat ->
                val input = zip.openChat(position)
                val preview = ChatBackups.readLibraryPreview(input)
                input.drain(buffer)
                LibraryRestoreChat(position, chat, preview)
            }
            source.drain(buffer)
            choices
        }

    suspend fun readChatPreview(
        source: InputStream,
        expectedOverview: LibraryBackupOverview,
        chat: LibraryRestoreChat,
    ): List<BackupMessagePreview> = ZipInputStream(source).use { zip ->
        val index = readIndex(zip)
        if (index.overview() != expectedOverview || index.chats.getOrNull(chat.position) != chat.record) {
            throw LibraryRestoreSourceChanged()
        }
        val buffer = ByteArray(8192)
        repeat(chat.position) { position -> zip.openChat(position).drain(buffer) }
        currentCoroutineContext().ensureActive()
        ChatBackups.readLibraryConversation(zip.openChat(chat.position), chat.preview)
    }

    suspend fun readRestoreChoices(source: InputStream, expectedOverview: LibraryBackupOverview): LibraryRestoreChoices {
        val digest = MessageDigest.getInstance("SHA-256")
        val chats = readChatChoices(DigestInputStream(source, digest), expectedOverview)
        return LibraryRestoreChoices(chats, Base64.encode(digest.digest()))
    }

    suspend fun readItemInventory(source: InputStream, expectedOverview: LibraryBackupOverview): LibraryItemInventory {
        val digest = MessageDigest.getInstance("SHA-256")
        val cards = mutableListOf<String>()
        val templates = mutableListOf<String>()
        val context = currentCoroutineContext()
        val items = read(
            DigestInputStream(source, digest),
            expectedOverview = expectedOverview,
            libraryItemsOnly = true,
            restoreCard = { bytes, _ ->
                context.ensureActive()
                cards.add(CharacterCards.read(bytes).name)
            },
            restoreTemplate = { _, template ->
                context.ensureActive()
                templates.add(requireNotNull(template.setup.title))
            },
        ) { _, _, _ -> error("Library previews cannot read chats") }
        val names = mapOf(
            LibraryItemKind.CharacterCard to cards,
            LibraryItemKind.WorldBook to items.savedWorldBooks.map(SavedWorldBook::name),
            LibraryItemKind.OpeningTemplate to templates,
            LibraryItemKind.UserRole to items.userRoleLibrary.roles.map(UserRole::name),
            LibraryItemKind.GenerationPreset to items.generationPresets.map(GenerationPreset::name),
            LibraryItemKind.QuickPhrase to items.quickPhrases.map(QuickPhrase::name),
        ).filterValues { it.isNotEmpty() }
        return LibraryItemInventory(names, Base64.encode(digest.digest()))
    }

    fun matches(input: BufferedInputStream): Boolean {
        input.mark(ZIP_HEADER_BYTES)
        return try {
            ZipInputStream(object : FilterInputStream(input) {
                override fun close() = Unit
            }).use { it.nextEntry?.name == INDEX }
        } finally {
            input.reset()
        }
    }

    suspend fun write(
        destination: OutputStream,
        chats: List<LibraryChat>,
        savedCardCount: Int = 0,
        cardAt: suspend (Int) -> ByteArray = { error("Missing saved card") },
        userRoleLibrary: UserRoleLibrary = UserRoleLibrary(),
        generationPresets: List<GenerationPreset> = emptyList(),
        savedWorldBooks: List<SavedWorldBook> = emptyList(),
        quickPhrases: List<QuickPhrase> = emptyList(),
        favoriteCardPositions: Set<Int> = emptySet(),
        openingTemplateIds: List<UUID> = emptyList(),
        openingTemplateAt: suspend (UUID) -> OpeningTemplate = { error("Missing opening template") },
        backupAt: suspend (Int) -> ChatBackup,
    ) {
        ZipOutputStream(destination).use { zip ->
            require(chats.size <= MAX_CHATS && savedCardCount in 0..MAX_SAVED_CARDS)
            require(favoriteCardPositions.all { it in 0 until savedCardCount })
            require(openingTemplateIds.size <= MAX_OPENING_TEMPLATES && openingTemplateIds.toSet().size == openingTemplateIds.size)
            validateBranchLinks(chats)
            require(chats.isNotEmpty() || savedCardCount > 0 || userRoleLibrary.roles.isNotEmpty() ||
                generationPresets.isNotEmpty() || savedWorldBooks.isNotEmpty() || quickPhrases.isNotEmpty() || openingTemplateIds.isNotEmpty())
            val roleData = if (userRoleLibrary.roles.isEmpty()) null
            else encodeUserRoles(SavedListSnapshot(userRoleLibrary.entries()))
            val presetData = if (generationPresets.isEmpty()) null else encodeGenerationPresets(SavedListSnapshot(generationPresets))
            val bookData = if (savedWorldBooks.isEmpty()) null else encodeSavedWorldBooks(SavedListSnapshot(savedWorldBooks))
            val phraseData = if (quickPhrases.isEmpty()) null else encodeQuickPhrases(SavedListSnapshot(quickPhrases))
            zip.writeIndex(Index(
                chats, savedCardCount, favoriteCardPositions, roleData != null, generationPresets.size, savedWorldBooks.size,
                quickPhrases.size, openingTemplateIds,
            ))

            // Each conversation already uses the single-chat ZIP format and compression.
            zip.setLevel(Deflater.NO_COMPRESSION)
            val entryOutput = object : OutputStream() {
                override fun write(value: Int) = zip.write(value)
                override fun write(bytes: ByteArray, offset: Int, length: Int) = zip.write(bytes, offset, length)
            }
            for (position in chats.indices) {
                zip.putNextEntry(ZipEntry(chatEntry(position)))
                ChatBackups.write(entryOutput, backupAt(position))
                zip.closeEntry()
            }
            repeat(savedCardCount) { position ->
                val bytes = cardAt(position)
                require(bytes.size in 1..CharacterCards.MAX_FILE_BYTES)
                zip.putNextEntry(ZipEntry(cardEntry(position)))
                zip.write(bytes)
                zip.closeEntry()
            }
            if (roleData != null) {
                zip.putNextEntry(ZipEntry(SAVED_ROLES))
                zip.write(roleData)
                zip.closeEntry()
            }
            if (presetData != null) {
                zip.putNextEntry(ZipEntry(GENERATION_PRESETS))
                zip.write(presetData)
                zip.closeEntry()
            }
            if (bookData != null) {
                zip.setLevel(Deflater.DEFAULT_COMPRESSION)
                zip.putNextEntry(ZipEntry(SAVED_WORLD_BOOKS))
                zip.write(bookData)
                zip.closeEntry()
            }
            if (phraseData != null) {
                zip.setLevel(Deflater.DEFAULT_COMPRESSION)
                zip.putNextEntry(ZipEntry(QUICK_PHRASES))
                zip.write(phraseData)
                zip.closeEntry()
            }
            zip.setLevel(Deflater.NO_COMPRESSION)
            for (id in openingTemplateIds) {
                zip.putNextEntry(ZipEntry(templateEntry(id)))
                writeOpeningTemplate(DataOutputStream(entryOutput), openingTemplateAt(id))
                zip.closeEntry()
            }
        }
    }

    private fun ZipOutputStream.writeIndex(index: Index) = with(index) {
        val version = when {
            openingTemplates.isNotEmpty() -> TEMPLATES_VERSION
            chats.any { it.group != null } -> GROUPS_VERSION
            chats.any { it.branchSourceIndex != null } -> BRANCHES_VERSION
            quickPhraseCount > 0 -> 6
            savedWorldBookCount > 0 -> 5
            generationPresetCount > 0 -> 4
            hasSavedRoles -> 3
            savedCardCount > 0 -> 2
            else -> 1
        }
        val entries = JSONArray()
        chats.forEach { chat ->
            require(chat.updatedAt >= 0)
            val entry = JSONObject().put("updatedAt", chat.updatedAt).put("archived", chat.archived)
            if (chat.pinned) entry.put("pinned", true)
            chat.branchSourceIndex?.let { entry.put("branchSourceIndex", it) }
            chat.group?.let { group ->
                require(group.isNotEmpty() && group == cleanConversationGroup(group))
                entry.put("group", group)
            }
            entries.put(entry)
        }
        val json = JSONObject().put("format", FORMAT)
            .put("version", version)
            .put("chats", entries)
        if (savedCardCount > 0) json.put("savedCards", savedCardCount)
        if (favoriteCardPositions.isNotEmpty()) {
            json.put("favoriteCards", JSONArray(favoriteCardPositions.sorted()))
        }
        if (generationPresetCount > 0) json.put("generationPresets", generationPresetCount)
        if (savedWorldBookCount > 0) json.put("savedWorldBooks", savedWorldBookCount)
        if (quickPhraseCount > 0) json.put("quickPhrases", quickPhraseCount)
        if (openingTemplates.isNotEmpty()) json.put("openingTemplates", JSONArray(openingTemplates.map(UUID::toString)))
        if (version >= 4 && hasSavedRoles) json.put("savedRoles", true)
        val indexBytes = json.toString().encodeToByteArray(throwOnInvalidSequence = true)
        require(indexBytes.size <= MAX_INDEX_BYTES)
        putNextEntry(ZipEntry(INDEX))
        write(indexBytes)
        closeEntry()
    }

    internal suspend fun writeSelected(source: InputStream, destination: OutputStream, subset: LibraryExportSubset) {
        ZipInputStream(source).use { input ->
            val index = readIndex(input)
            ZipOutputStream(destination).use { output ->
                val buffer = ByteArray(8192)
                when (subset) {
                    is LibraryExportSubset.Chats -> {
                        val selected = subset.positions
                        require(selected.isNotEmpty() && selected.all { it in index.chats.indices })
                        val newPositions = selected.sorted().withIndex().associate { (new, old) -> old to new }
                        val chats = newPositions.keys.map { old ->
                            index.chats[old].let { chat ->
                                chat.copy(branchSourceIndex = chat.branchSourceIndex?.let(newPositions::get))
                            }
                        }
                        output.writeIndex(Index(chats))
                        output.setLevel(Deflater.NO_COMPRESSION)
                        for (position in 0..selected.max()) {
                            val entry = input.openChat(position)
                            val target = newPositions[position]
                            if (target == null) entry.drain(buffer)
                            else output.copyEntry(chatEntry(target), entry, buffer)
                        }
                    }
                    is LibraryExportSubset.Items -> exportSelectedItems(input, output, index, subset.positions, buffer)
                }
            }
        }
    }

    private suspend fun exportSelectedItems(
        input: ZipInputStream,
        output: ZipOutputStream,
        index: Index,
        selection: Set<LibraryItemPosition>,
        buffer: ByteArray,
    ) {
        require(selection.isNotEmpty())
        val positions = selection.groupBy(LibraryItemPosition::kind).mapValues { (_, items) ->
            items.mapTo(mutableSetOf(), LibraryItemPosition::index)
        }
        fun selected(kind: LibraryItemKind, count: Int): Set<Int> =
            positions[kind].orEmpty().also { require(it.all { position -> position in 0 until count }) }
        val cards = selected(LibraryItemKind.CharacterCard, index.savedCardCount)
        val templates = selected(LibraryItemKind.OpeningTemplate, index.openingTemplates.size)
        val roles = positions[LibraryItemKind.UserRole].orEmpty()
        require(roles.isEmpty() || index.hasSavedRoles && roles.all { it >= 0 })
        val presets = selected(LibraryItemKind.GenerationPreset, index.generationPresetCount)
        val books = selected(LibraryItemKind.WorldBook, index.savedWorldBookCount)
        val phrases = selected(LibraryItemKind.QuickPhrase, index.quickPhraseCount)
        output.writeIndex(Index(
            chats = emptyList(),
            savedCardCount = cards.size,
            favoriteCardPositions = cards.sorted().withIndex()
                .filter { it.value in index.favoriteCardPositions }.mapTo(mutableSetOf()) { it.index },
            hasSavedRoles = roles.isNotEmpty(),
            generationPresetCount = presets.size,
            savedWorldBookCount = books.size,
            quickPhraseCount = phrases.size,
            openingTemplates = index.openingTemplates.filterIndexed { position, _ -> position in templates },
        ))
        for (position in index.chats.indices) input.openChat(position).drain(buffer)
        output.setLevel(Deflater.NO_COMPRESSION)
        var cardOutputIndex = 0
        repeat(index.savedCardCount) { position ->
            val entry = input.openEntry(cardEntry(position), CharacterCards.MAX_FILE_BYTES)
            if (position in cards) output.copyEntry(cardEntry(cardOutputIndex++), entry, buffer)
            else entry.drain(buffer)
        }
        output.setLevel(Deflater.DEFAULT_COMPRESSION)
        if (index.hasSavedRoles) input.exportSelectedList(
            output, SAVED_ROLES, MAX_SAVED_LIST_BYTES, roles, buffer, ::readUserRoles, ::encodeUserRoles,
        )
        if (index.generationPresetCount > 0) input.exportSelectedList(
            output, GENERATION_PRESETS, MAX_SAVED_LIST_BYTES, presets, buffer, ::readGenerationPresets, ::encodeGenerationPresets,
        )
        if (index.savedWorldBookCount > 0) input.exportSelectedList(
            output, SAVED_WORLD_BOOKS, MAX_SAVED_WORLD_BOOK_BYTES, books, buffer, ::readSavedWorldBooks, ::encodeSavedWorldBooks,
        )
        if (index.quickPhraseCount > 0) input.exportSelectedList(
            output, QUICK_PHRASES, MAX_SAVED_LIST_BYTES, phrases, buffer, ::readQuickPhrases, ::encodeQuickPhrases,
        )
        output.setLevel(Deflater.NO_COMPRESSION)
        for ((position, id) in index.openingTemplates.withIndex()) {
            val name = templateEntry(id)
            val entry = input.openEntry(name, MAX_TEMPLATE_BYTES)
            if (position in templates) output.copyEntry(name, entry, buffer) else entry.drain(buffer)
        }
        require(input.nextEntry == null)
    }

    private suspend fun <T> ZipInputStream.exportSelectedList(
        output: ZipOutputStream,
        name: String,
        limit: Int,
        positions: Set<Int>,
        buffer: ByteArray,
        read: (InputStream) -> SavedListSnapshot<T>,
        encode: (SavedListSnapshot<T>) -> ByteArray,
    ) {
        val entry = openEntry(name, limit)
        if (positions.isEmpty()) {
            entry.drain(buffer)
            return
        }
        val original = read(entry).entries
        require(positions.all { it in original.indices })
        val filtered = original.filterIndexed { position, _ -> position in positions }
        entry.drain(buffer)
        output.putNextEntry(ZipEntry(name))
        output.write(encode(SavedListSnapshot(filtered)))
        output.closeEntry()
    }

    private suspend fun ZipOutputStream.copyEntry(name: String, input: InputStream, buffer: ByteArray) {
        putNextEntry(ZipEntry(name))
        val context = currentCoroutineContext()
        while (true) {
            context.ensureActive()
            val count = input.read(buffer)
            if (count < 0) break
            write(buffer, 0, count)
        }
        closeEntry()
    }

    // The caller publishes the imported data only after validation succeeds.
    suspend fun read(
        source: InputStream,
        restoreCard: suspend (ByteArray, Boolean) -> Unit = { _, _ -> error("Saved cards are unsupported") },
        expectedOverview: LibraryBackupOverview? = null,
        verifySourceEnd: Boolean = false,
        restoreTemplate: suspend (UUID, OpeningTemplate) -> Unit = { _, _ -> error("Opening templates are unsupported") },
        selectedChats: Set<Int>? = null,
        expectedSourceHash: String? = null,
        libraryItemsOnly: Boolean = false,
        selectedItems: LibraryItemRestoreSelection? = null,
        restore: suspend (Int, LibraryChat, ChatBackup) -> Unit,
    ): RestoredLibrary {
        require(!libraryItemsOnly || selectedChats == null)
        require(selectedItems == null || libraryItemsOnly && selectedItems.positions.isNotEmpty())
        val remaining = selectedItems?.positions?.toMutableSet()
        fun includes(kind: LibraryItemKind, position: Int) =
            remaining?.remove(LibraryItemPosition(kind, position)) ?: true
        val sourceHash = selectedItems?.sourceHash ?: expectedSourceHash
        val digest = sourceHash?.let { MessageDigest.getInstance("SHA-256") }
        val checkedSource = digest?.let { DigestInputStream(source, it) } ?: source
        return ZipInputStream(checkedSource).use { zip ->
            val index = readIndex(zip)
            val overview = index.overview()
            if (digest != null && expectedOverview != null && overview != expectedOverview) throw LibraryRestoreSourceChanged()
            require(expectedOverview == null || overview == expectedOverview)
            val lastSelected = selectedChats?.let { selection ->
                require(verifySourceEnd && selection.isNotEmpty() && selection.all { it in index.chats.indices })
                selection.max()
            }
            val buffer = ByteArray(8192)
            for (position in 0..(lastSelected ?: index.chats.lastIndex)) {
                val input = zip.openChat(position)
                val included = !libraryItemsOnly && (selectedChats == null || position in selectedChats)
                val backup = if (included) ChatBackups.read(input) else null
                // Finish the outer entry to enforce its limit and check its CRC.
                input.drain(buffer)
                if (backup != null) {
                    val chat = index.chats[position]
                    val record = if (selectedChats == null) chat else chat.copy(
                        branchSourceIndex = chat.branchSourceIndex?.takeIf { it in selectedChats },
                    )
                    restore(position, record, backup)
                }
            }
            if (selectedChats != null) {
                // Finish reading the source before allowing the caller to publish selected chats.
                checkedSource.drain(buffer)
                if (digest != null && Base64.encode(digest.digest()) != sourceHash) throw LibraryRestoreSourceChanged()
                return@use RestoredLibrary(selectedChats.size, UserRoleLibrary(), emptyList(), emptyList(), emptyList())
            }
            repeat(index.savedCardCount) { position ->
                val entry = requireNotNull(zip.nextEntry)
                require(entry.name == cardEntry(position) && entry.size in -1L..CharacterCards.MAX_FILE_BYTES.toLong())
                val bytes = zip.readBounded(CharacterCards.MAX_FILE_BYTES)
                CharacterCards.read(bytes)
                if (includes(LibraryItemKind.CharacterCard, position)) {
                    restoreCard(bytes, position in index.favoriteCardPositions)
                }
            }
            val roles = if (index.hasSavedRoles) {
                val entry = requireNotNull(zip.nextEntry)
                require(entry.name == SAVED_ROLES && entry.size in -1L..MAX_SAVED_LIST_BYTES.toLong())
                readUserRoles(zip).entries.roleLibrary().also { require(it.roles.isNotEmpty()) }
            } else UserRoleLibrary()
            val presets = if (index.generationPresetCount > 0) {
                val entry = requireNotNull(zip.nextEntry)
                require(entry.name == GENERATION_PRESETS && entry.size in -1L..MAX_SAVED_LIST_BYTES.toLong())
                readGenerationPresets(zip).entries.also { require(it.size == index.generationPresetCount) }
            } else emptyList()
            val books = if (index.savedWorldBookCount > 0) {
                val entry = requireNotNull(zip.nextEntry)
                require(entry.name == SAVED_WORLD_BOOKS && entry.size in -1L..MAX_SAVED_WORLD_BOOK_BYTES.toLong())
                readSavedWorldBooks(zip).entries.also { require(it.size == index.savedWorldBookCount) }
            } else emptyList()
            val phrases = if (index.quickPhraseCount > 0) {
                val entry = requireNotNull(zip.nextEntry)
                require(entry.name == QUICK_PHRASES && entry.size in -1L..MAX_SAVED_LIST_BYTES.toLong())
                readQuickPhrases(zip).entries.also { require(it.size == index.quickPhraseCount) }
            } else emptyList()
            for ((position, id) in index.openingTemplates.withIndex()) {
                val entry = requireNotNull(zip.nextEntry)
                require(entry.name == templateEntry(id) && entry.size in -1L..MAX_TEMPLATE_BYTES.toLong())
                val input = EntryInput(zip, MAX_TEMPLATE_BYTES)
                val template = readOpeningTemplate(DataInputStream(input))
                // Finish the enclosing entry before passing verified data to the caller.
                while (input.read(buffer) != -1) Unit
                if (includes(LibraryItemKind.OpeningTemplate, position)) restoreTemplate(id, template)
            }
            require(zip.nextEntry == null)
            // ZIP parsing can finish before the last encrypted segment has been read.
            if (verifySourceEnd || libraryItemsOnly || digest != null) checkedSource.drain(buffer)
            if (digest != null && Base64.encode(digest.digest()) != sourceHash) throw LibraryRestoreSourceChanged()
            val selectedRoles = roles.roles.filterIndexed { position, _ -> includes(LibraryItemKind.UserRole, position) }
            val result = RestoredLibrary(
                if (libraryItemsOnly) 0 else overview.chatCount,
                UserRoleLibrary(selectedRoles, roles.defaultRole?.takeIf { it in selectedRoles }),
                presets.filterIndexed { position, _ -> includes(LibraryItemKind.GenerationPreset, position) },
                books.filterIndexed { position, _ -> includes(LibraryItemKind.WorldBook, position) },
                phrases.filterIndexed { position, _ -> includes(LibraryItemKind.QuickPhrase, position) },
            )
            require(remaining.isNullOrEmpty())
            result
        }
    }

    private fun readIndex(zip: ZipInputStream): Index {
        require(zip.nextEntry?.name == INDEX)
        val index = JSONObject(zip.readBounded(MAX_INDEX_BYTES).decodeToString(throwOnInvalidSequence = true))
        require(index.get("format") == FORMAT)
        val version = index.get("version") as Int
        val savedCardCount = when (version) {
            1 -> 0
            2 -> (index.get("savedCards") as Int).also { require(it in 1..MAX_SAVED_CARDS) }
            in 3..TEMPLATES_VERSION -> if (index.has("savedCards")) {
                (index.get("savedCards") as Int).also { require(it in 1..MAX_SAVED_CARDS) }
            } else 0
            else -> error("Unsupported library backup version")
        }
        val favoriteCardPositions = if (index.has("favoriteCards")) {
            val positions = index.getJSONArray("favoriteCards")
            require(positions.length() <= savedCardCount)
            buildSet {
                repeat(positions.length()) {
                    val position = positions.get(it) as Int
                    require(position in 0 until savedCardCount && add(position))
                }
            }
        } else emptySet()
        val hasSavedRoles = version == 3 || (version >= 4 && index.has("savedRoles") &&
            (index.get("savedRoles") as Boolean))
        val presetCount = if (version == 4 || version >= 5 && index.has("generationPresets")) {
            (index.get("generationPresets") as Int).also { require(it > 0) }
        } else 0
        val bookCount = if (version == 5 || version > 5 && index.has("savedWorldBooks")) {
            (index.get("savedWorldBooks") as Int).also { require(it in 1..MAX_SAVED_WORLD_BOOKS) }
        } else 0
        val phraseCount = if (version == 6 || version > 6 && index.has("quickPhrases")) {
            (index.get("quickPhrases") as Int).also { require(it > 0) }
        } else 0
        val templates = if (version == TEMPLATES_VERSION) {
            val ids = index.getJSONArray("openingTemplates")
            require(ids.length() in 1..MAX_OPENING_TEMPLATES)
            buildSet {
                repeat(ids.length()) { position ->
                    val value = ids.get(position) as String
                    val id = UUID.fromString(value)
                    require(id.toString() == value && add(id))
                }
            }.toList()
        } else emptyList()
        val chats = index.getJSONArray("chats")
        require(chats.length() <= MAX_CHATS &&
            (chats.length() > 0 || savedCardCount > 0 || hasSavedRoles || presetCount > 0 || bookCount > 0 || phraseCount > 0 || templates.isNotEmpty()))
        val metadata = List(chats.length()) { position ->
            val chat = chats.getJSONObject(position)
            val timestamp = chat.getLong("updatedAt")
            require(timestamp >= 0)
            val pinned = if (chat.has("pinned")) chat.get("pinned") as Boolean else false
            val source = if (chat.has("branchSourceIndex")) {
                require(version >= BRANCHES_VERSION)
                chat.get("branchSourceIndex") as Int
            } else null
            val group = if (chat.has("group")) {
                require(version >= GROUPS_VERSION)
                (chat.get("group") as String).also {
                    require(it.isNotEmpty() && it == cleanConversationGroup(it))
                }
            } else null
            LibraryChat(timestamp, chat.get("archived") as Boolean, pinned, source, group)
        }
        if (version == BRANCHES_VERSION) require(metadata.any { it.branchSourceIndex != null })
        if (version == GROUPS_VERSION) require(metadata.any { it.group != null })
        validateBranchLinks(metadata)
        return Index(metadata, savedCardCount, favoriteCardPositions, hasSavedRoles, presetCount, bookCount, phraseCount, templates)
    }

    private fun validateBranchLinks(chats: List<LibraryChat>) {
        val checked = BooleanArray(chats.size)
        for (start in chats.indices) {
            if (checked[start]) continue
            val path = mutableSetOf<Int>()
            var current: Int? = start
            while (current != null) {
                require(current in chats.indices)
                if (checked[current]) break
                require(path.add(current)) { "Cyclic chat branches" }
                current = chats[current].branchSourceIndex
            }
            path.forEach { checked[it] = true }
        }
    }

    private fun ZipInputStream.openChat(position: Int): EntryInput {
        return openEntry(chatEntry(position), MAX_CHAT_ZIP_BYTES)
    }

    private fun ZipInputStream.openEntry(name: String, limit: Int): EntryInput {
        val entry = requireNotNull(nextEntry)
        require(entry.name == name && entry.size in -1L..limit.toLong())
        return EntryInput(this, limit)
    }

    private suspend fun InputStream.drain(buffer: ByteArray) {
        val context = currentCoroutineContext()
        do {
            context.ensureActive()
        } while (read(buffer) != -1)
    }

    private fun chatEntry(position: Int): String = "chats/" + (position + 1) + ".zip"
    private fun cardEntry(position: Int): String = "cards/" + (position + 1) + ".card"
    private fun templateEntry(id: UUID) = "opening-templates/$id.template"

    private class EntryInput(private val zip: ZipInputStream, private var remaining: Int) : InputStream() {

        override fun read(): Int = zip.read().also { if (it >= 0) consume(1) }

        override fun read(bytes: ByteArray, offset: Int, length: Int): Int =
            zip.read(bytes, offset, length).also { if (it > 0) consume(it) }

        private fun consume(size: Int) {
            require(size <= remaining)
            remaining -= size
        }
    }
}
