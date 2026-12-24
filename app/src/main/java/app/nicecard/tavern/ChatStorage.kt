package app.nicecard.tavern

import android.content.Context
import android.content.SharedPreferences
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.UUID

internal data class ReadingMessageRow(val content: String, val hasImage: Boolean)

internal data class SearchMessageRow(val id: Long, val content: String, val role: String, val speakerName: String?)

internal data class ChatBookmarkRow(val conversationId: String, val id: Long, val content: String)

@Entity
internal data class Conversation(
    @PrimaryKey val id: String,
    val title: String,
    val isPng: Boolean,
    val updatedAt: Long,
    @ColumnInfo(defaultValue = "0") val isPlain: Boolean = false,
    @ColumnInfo(defaultValue = "0") val isArchived: Boolean = false,
    @ColumnInfo(defaultValue = "''") val userName: String = "",
    @ColumnInfo(defaultValue = "''") val memory: String = "",
    @ColumnInfo(defaultValue = "''") val userPersona: String = "",
    val modelOverride: String? = null,
    @ColumnInfo(defaultValue = "0") val isPinned: Boolean = false,
    val generationTemperature: Double? = null,
    val maxOutputTokens: Int? = null,
    val historyLength: String? = null,
    @ColumnInfo(defaultValue = "''") val replyInstructions: String = "",
    val deepSeekThinking: String? = null,
    val preferredReplyCharacterId: String? = null,
    val replyRoundOrder: String? = null,
    val authorNoteJson: String? = null,
    val promptOverridesJson: String? = null,
    val branchSourceId: String? = null,
    val chatGroup: String? = null,
    val tokenUsageJson: String? = null,
    val advancedSamplingJson: String? = null,
) {
    fun generationSettings() = GenerationSettings(
        temperature = generationTemperature,
        maxOutputTokens = maxOutputTokens,
        historyLength = HistoryLength.fromId(historyLength),
        deepSeekThinking = DeepSeekThinking.fromId(deepSeekThinking),
        advancedSampling = readAdvancedSampling(advancedSamplingJson?.let(::JSONObject)),
    )
}

@Entity(
    foreignKeys = [ForeignKey(
        entity = Conversation::class,
        parentColumns = ["id"],
        childColumns = ["conversationId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("conversationId")],
)
internal data class Message(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val conversationId: String,
    val role: String,
    val content: String,
    val speakerName: String? = null,
    @ColumnInfo(defaultValue = "0") val bookmarked: Boolean = false,
    val replyCharacterId: String? = null,
    val image: ChatImage? = null,
    @ColumnInfo(defaultValue = "0") val excludedFromContext: Boolean = false,
    val loreActivationsJson: String? = null,
    val extraImages: String? = null,
    val chapterJson: String? = null,
) {
    val images: List<ChatImage>
        get() = listOfNotNull(image) + extraImages?.let(::decodeChatImageList).orEmpty()

    val chapter: ChatChapter? get() = chapterJson?.let(::decodeChatChapter)

    fun toTurn() = ChatTurn(
        role, content, speakerName, bookmarked, replyCharacterId, images, excludedFromContext,
        loreActivations = decodeLoreReplyActivations(loreActivationsJson),
        chapter = chapter,
    )
}

internal fun List<ChatImage>.encodeExtraImages(): String? =
    encodeChatImageList(drop(1)).takeIf(String::isNotEmpty)

internal class MessageImageConverter {
    @TypeConverter fun encode(image: ChatImage?): String? = image?.base64
    @TypeConverter fun decode(value: String?): ChatImage? = value?.let(ChatImage::fromBase64)
}

@Entity(
    foreignKeys = [ForeignKey(
        entity = Message::class,
        parentColumns = ["id"],
        childColumns = ["messageId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("messageId")],
)
internal data class ReplyVariant(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val messageId: Long,
    val content: String,
    val speakerName: String? = null,
    val replyCharacterId: String? = null,
) {
    fun toVersion() = ReplyVersion(content, speakerName, replyCharacterId)
}

@Entity(
    primaryKeys = ["conversationId", "cardId"],
    foreignKeys = [ForeignKey(
        entity = Conversation::class, parentColumns = ["id"], childColumns = ["conversationId"], onDelete = ForeignKey.CASCADE,
    )],
)
internal data class StoredReplyCharacter(
    val conversationId: String,
    val cardId: String,
    val metadata: ByteArray,
    @ColumnInfo(defaultValue = "0") val savedForChat: Boolean = false,
)

@Entity(foreignKeys = [ForeignKey(
    entity = Conversation::class,
    parentColumns = ["id"],
    childColumns = ["conversationId"],
    onDelete = ForeignKey.CASCADE,
)])
internal data class ChatWorldInfo(
    @PrimaryKey val conversationId: String,
    val name: String,
    val bytes: ByteArray,
)

@Entity(
    primaryKeys = ["conversationId", "position"],
    foreignKeys = [ForeignKey(
        entity = Conversation::class, parentColumns = ["id"], childColumns = ["conversationId"], onDelete = ForeignKey.CASCADE,
    )],
)
internal data class AttachedWorldBook(
    val conversationId: String,
    val position: Int,
    val name: String,
    val bytes: ByteArray,
)

@Entity(foreignKeys = [ForeignKey(
    entity = Conversation::class,
    parentColumns = ["id"],
    childColumns = ["conversationId"],
    onDelete = ForeignKey.CASCADE,
)])
internal data class ReplyCheckpoint(
    @PrimaryKey val conversationId: String,
    val anchorMessageId: Long,
    val originalReply: String?,
    val content: String,
    val speakerName: String?,
    val replyCharacterMetadata: ByteArray?,
    val useCurrentSpeaker: Boolean,
    val loreActivationsJson: String? = null,
) {
    fun matches(anchor: Message?): Boolean = anchor != null &&
        anchor.conversationId == conversationId && anchor.id == anchorMessageId &&
        (originalReply == null || (anchor.role == "assistant" && anchor.content == originalReply))
}

@Entity
internal data class RestoredCardBatch(@PrimaryKey val id: String)

internal data class HomeMessagePreview(val conversationId: String, val excerpt: String, val hasImage: Boolean)

internal data class UntitledConversation(val id: String, val firstMessage: String?)

@Dao
internal interface TavernDao {
    @Query("SELECT * FROM Conversation ORDER BY updatedAt DESC, id")
    suspend fun conversations(): List<Conversation>

    @Query("SELECT * FROM Conversation WHERE id = :id")
    suspend fun conversation(id: String): Conversation?

    @Query("""
        SELECT Conversation.id, (
            SELECT substr(content, 1, 320) FROM Message
            WHERE conversationId = Conversation.id AND role = 'user' ORDER BY id LIMIT 1
        ) AS firstMessage
        FROM Conversation WHERE isPlain = 1 AND title = ''
    """)
    suspend fun untitledConversations(): List<UntitledConversation>

    @Query("UPDATE Conversation SET title = :title WHERE id = :id")
    suspend fun rename(id: String, title: String): Int

    @Query("UPDATE Conversation SET chatGroup = :group WHERE id = :id")
    suspend fun setGroup(id: String, group: String?): Int

    @Query("UPDATE Conversation SET tokenUsageJson = :usage WHERE id = :id")
    suspend fun setTokenUsage(id: String, usage: String)

    @Query("UPDATE Conversation SET userName = :userName, userPersona = :userPersona, updatedAt = :time WHERE id = :id")
    suspend fun setUserRole(id: String, userName: String, userPersona: String, time: Long): Int

    @Query("UPDATE Conversation SET modelOverride = :modelOverride WHERE id = :id")
    suspend fun setModelOverride(id: String, modelOverride: String?): Int

    @Query("UPDATE Conversation SET preferredReplyCharacterId = :cardId WHERE id = :id")
    suspend fun setPreferredReplyCharacter(id: String, cardId: String?): Int

    @Query("UPDATE Conversation SET replyRoundOrder = :order WHERE id = :id")
    suspend fun setReplyRoundOrder(id: String, order: String?): Int

    @Query("UPDATE Conversation SET memory = :memory, updatedAt = :time WHERE id = :id")
    suspend fun setMemory(id: String, memory: String, time: Long): Int

    @Query("UPDATE Conversation SET replyInstructions = :instructions, updatedAt = :time WHERE id = :id")
    suspend fun setReplyInstructions(id: String, instructions: String, time: Long): Int

    @Query("UPDATE Conversation SET authorNoteJson = :note, updatedAt = :time WHERE id = :id")
    suspend fun setAuthorNote(id: String, note: String?, time: Long): Int

    @Query("UPDATE Conversation SET promptOverridesJson = :overrides, updatedAt = :time WHERE id = :id")
    suspend fun setPromptOverrides(id: String, overrides: String?, time: Long): Int

    @Query(
        "UPDATE Conversation SET generationTemperature = :temperature, maxOutputTokens = :maxOutputTokens, " +
            "historyLength = :historyLength, deepSeekThinking = :deepSeekThinking, " +
            "advancedSamplingJson = :advancedSampling, updatedAt = :time WHERE id = :id",
    )
    suspend fun setGenerationSettings(
        id: String, temperature: Double?, maxOutputTokens: Int?, historyLength: String?, deepSeekThinking: String?,
        advancedSampling: String?, time: Long,
    ): Int

    @Query("UPDATE Conversation SET isArchived = :archived WHERE id = :id")
    suspend fun setArchived(id: String, archived: Boolean): Int

    @Query("UPDATE Conversation SET isPinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: String, pinned: Boolean): Int

    @Query("DELETE FROM Conversation WHERE id = :id AND isArchived = 1")
    suspend fun deleteArchived(id: String): Int

    @Query("UPDATE Conversation SET title = :title WHERE id = :id AND isPlain = 1 AND title = ''")
    suspend fun namePlainChat(id: String, title: String)

    // Seek to the last row of each visible chat via the existing conversationId index.
    // Never materialize an image, a reply variant or an entire long message on the home screen.
    @Query("""
        SELECT c.id AS conversationId, substr(m.content, 1, 240) AS excerpt,
               (m.image IS NOT NULL OR m.extraImages IS NOT NULL) AS hasImage
        FROM Conversation AS c JOIN Message AS m ON m.id = (
            SELECT id FROM Message WHERE conversationId = c.id ORDER BY id DESC LIMIT 1
        )
        WHERE c.id IN (:ids)
    """)
    suspend fun homePreviews(ids: List<String>): List<HomeMessagePreview>

    @Query("SELECT chapterJson FROM Message WHERE conversationId = :id AND chapterJson IS NOT NULL ORDER BY id DESC LIMIT 1")
    suspend fun latestChapter(id: String): String?

    @Query("SELECT * FROM Message WHERE conversationId = :id ORDER BY id")
    suspend fun messages(id: String): List<Message>

    @Query("""
        SELECT COUNT(*) - 1 FROM Message
        WHERE conversationId = :id AND id <= (
            SELECT MAX(id) FROM Message WHERE conversationId = :id AND role = 'user'
        )
    """)
    suspend fun lastUserTurnIndex(id: String): Int

    @Query("""
        SELECT id, content, role, speakerName FROM Message
        WHERE conversationId = :id AND id <= :atOrBefore AND (:bookmarkedOnly = 0 OR bookmarked = 1)
        ORDER BY id DESC LIMIT :count
    """)
    suspend fun messageSearchPage(id: String, atOrBefore: Long, count: Int, bookmarkedOnly: Boolean): List<SearchMessageRow>

    @Query("""
        SELECT Message.conversationId, Message.id, Message.content
        FROM Message
        JOIN (
            SELECT MAX(id) AS latestId FROM Message
            WHERE conversationId IN (:ids) AND bookmarked = 1 GROUP BY conversationId
        ) AS latest ON Message.id = latest.latestId
    """)
    suspend fun latestChatBookmarks(ids: List<String>): List<ChatBookmarkRow>

    @Query("SELECT * FROM ReplyVariant WHERE messageId IN (SELECT id FROM Message WHERE conversationId = :id) ORDER BY id")
    suspend fun variants(id: String): List<ReplyVariant>

    @Query("SELECT * FROM ReplyVariant WHERE messageId = :id ORDER BY id")
    suspend fun variantsForMessage(id: Long): List<ReplyVariant>

    @Query("SELECT * FROM Message WHERE conversationId = :id AND id = :messageId")
    suspend fun message(id: String, messageId: Long): Message?

    @Query("""
        SELECT content, image IS NOT NULL OR extraImages IS NOT NULL AS hasImage
        FROM Message WHERE conversationId = :id AND id = :messageId
    """)
    suspend fun readingMessage(id: String, messageId: Long): ReadingMessageRow?

    @Query("DELETE FROM ReplyVariant WHERE messageId = :messageId AND (content = :content OR :clearAll)")
    suspend fun deleteReplyVariant(messageId: Long, content: String, clearAll: Boolean): Int

    @Query("""
        WITH encodedImages AS (
            SELECT COALESCE(image, '') || replace(COALESCE(extraImages, ''), ',', '') AS data
            FROM Message WHERE conversationId = :id AND (image IS NOT NULL OR extraImages IS NOT NULL)
        )
        SELECT COALESCE(SUM(length(data) * 3 / 4 - (length(data) - length(replace(data, '=', '')))), 0)
        FROM encodedImages
    """)
    suspend fun imageBytes(id: String): Long

    @Query("SELECT * FROM Message WHERE conversationId = :id ORDER BY id DESC LIMIT 1")
    suspend fun latestMessage(id: String): Message?

    @Query("""
        UPDATE Message SET content = :content, speakerName = :speakerName, replyCharacterId = :cardId,
            loreActivationsJson = :loreActivations WHERE id = :messageId
    """)
    suspend fun selectReply(
        messageId: Long, content: String, speakerName: String?, cardId: String?, loreActivations: String? = null,
    )

    @Query("SELECT metadata FROM StoredReplyCharacter WHERE conversationId = :id AND cardId = :cardId")
    suspend fun replyCharacter(id: String, cardId: String): ByteArray?

    @Query("SELECT metadata FROM StoredReplyCharacter WHERE conversationId = :id AND savedForChat")
    suspend fun savedReplyCharacters(id: String): List<ByteArray>

    @Query("SELECT cardId FROM StoredReplyCharacter WHERE conversationId = :id AND savedForChat")
    suspend fun savedReplyCharacterIds(id: String): List<String>

    @Query("UPDATE StoredReplyCharacter SET savedForChat = :saved WHERE conversationId = :id AND cardId = :cardId")
    suspend fun setSavedReplyCharacter(id: String, cardId: String, saved: Boolean): Int

    @Query("UPDATE StoredReplyCharacter SET savedForChat = 0 WHERE conversationId = :id AND savedForChat")
    suspend fun clearSavedReplyCharacters(id: String)

    @Query("SELECT COALESCE(SUM(length(metadata)), 0) FROM StoredReplyCharacter WHERE conversationId = :id AND cardId != :cardId")
    suspend fun otherReplyCharacterBytes(id: String, cardId: String): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertReplyCharacter(character: StoredReplyCharacter)

    @Query("""
        DELETE FROM StoredReplyCharacter
        WHERE conversationId = :id
            AND savedForChat = 0
            AND cardId NOT IN (
                SELECT replyCharacterId FROM Message WHERE conversationId = :id AND replyCharacterId IS NOT NULL
                UNION
                SELECT ReplyVariant.replyCharacterId FROM ReplyVariant JOIN Message ON ReplyVariant.messageId = Message.id
                    WHERE Message.conversationId = :id AND ReplyVariant.replyCharacterId IS NOT NULL
                UNION
                SELECT preferredReplyCharacterId FROM Conversation WHERE id = :id AND preferredReplyCharacterId IS NOT NULL
            )
    """)
    suspend fun pruneReplyCharacters(id: String)

    @Query("""
        UPDATE Message SET content = :content, image = :image, extraImages = :extraImages
        WHERE conversationId = :id AND id = :messageId AND role = 'user'
    """)
    suspend fun updateUserMessage(id: String, messageId: Long, content: String, image: ChatImage?, extraImages: String?): Int

    @Query("UPDATE Message SET bookmarked = :bookmarked WHERE conversationId = :id AND id = :messageId")
    suspend fun setMessageBookmark(id: String, messageId: Long, bookmarked: Boolean): Int

    @Query("UPDATE Message SET chapterJson = :chapter WHERE conversationId = :id AND id = :messageId")
    suspend fun setMessageChapter(id: String, messageId: Long, chapter: String?): Int

    @Query("UPDATE Message SET excludedFromContext = :excluded WHERE conversationId = :id AND id IN (:messageIds)")
    suspend fun setMessagesExcluded(id: String, messageIds: List<Long>, excluded: Boolean): Int

    @Query("DELETE FROM Message WHERE conversationId = :id AND id IN (:messageIds)")
    suspend fun deleteMessages(id: String, messageIds: List<Long>): Int

    @Insert
    suspend fun insertVariants(variants: List<ReplyVariant>)

    @Insert
    suspend fun insertConversation(conversation: Conversation)

    @Insert
    suspend fun insertMessage(message: Message)

    @Insert
    suspend fun insertMessages(messages: List<Message>): List<Long>

    @Query("UPDATE Conversation SET updatedAt = :time WHERE id = :id")
    suspend fun touch(id: String, time: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveReplyCheckpoint(checkpoint: ReplyCheckpoint)

    @Query("SELECT * FROM ReplyCheckpoint WHERE conversationId = :id")
    suspend fun replyCheckpoint(id: String): ReplyCheckpoint?

    @Query("DELETE FROM ReplyCheckpoint WHERE conversationId = :id")
    suspend fun discardReplyCheckpoint(id: String)

    @Query("SELECT * FROM ChatWorldInfo WHERE conversationId = :id")
    suspend fun worldInfo(id: String): ChatWorldInfo?

    @Query("""
        SELECT Conversation.id AS conversationId, Conversation.title, ChatWorldInfo.name AS worldName,
            Conversation.isArchived AS archived
        FROM ChatWorldInfo JOIN Conversation ON Conversation.id = ChatWorldInfo.conversationId
        WHERE Conversation.id != :excluding
        ORDER BY Conversation.isArchived, Conversation.updatedAt DESC, Conversation.id
    """)
    suspend fun worldInfoSources(excluding: String): List<WorldInfoSource>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveWorldInfo(world: ChatWorldInfo)

    @Query("DELETE FROM ChatWorldInfo WHERE conversationId = :id")
    suspend fun removeWorldInfo(id: String)

    @Query("SELECT * FROM AttachedWorldBook WHERE conversationId = :id ORDER BY position")
    suspend fun additionalWorldBooks(id: String): List<AttachedWorldBook>

    @Query("SELECT * FROM AttachedWorldBook WHERE conversationId = :id AND name = :name LIMIT 1")
    suspend fun additionalWorldBook(id: String, name: String): AttachedWorldBook?

    @Insert
    suspend fun insertAdditionalWorldBooks(books: List<AttachedWorldBook>)

    @Query("DELETE FROM AttachedWorldBook WHERE conversationId = :id")
    suspend fun removeAdditionalWorldBooks(id: String)

    @Query("SELECT id FROM RestoredCardBatch")
    suspend fun restoredCardBatches(): List<String>

    @Insert
    suspend fun insertRestoredCardBatch(batch: RestoredCardBatch)
}

@Database(
    entities = [
        Conversation::class, Message::class, ReplyVariant::class, ChatWorldInfo::class,
        RestoredCardBatch::class, StoredReplyCharacter::class, ReplyCheckpoint::class, AttachedWorldBook::class,
    ],
    version = 34,
)
@TypeConverters(MessageImageConverter::class)
internal abstract class TavernDatabase : RoomDatabase() {
    abstract fun dao(): TavernDao

    companion object {
        @Volatile private var instance: TavernDatabase? = null
        private val addPlainConversations = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Conversation ADD COLUMN isPlain INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val addReplyVariants = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS ReplyVariant (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "messageId INTEGER NOT NULL, content TEXT NOT NULL, " +
                        "FOREIGN KEY(messageId) REFERENCES Message(id) ON UPDATE NO ACTION ON DELETE CASCADE)",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_ReplyVariant_messageId ON ReplyVariant(messageId)")
            }
        }

        private val addArchivedConversations = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Conversation ADD COLUMN isArchived INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val addUserNames = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Conversation ADD COLUMN userName TEXT NOT NULL DEFAULT ''")
            }
        }

        private val addWorldInfo = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS ChatWorldInfo (conversationId TEXT NOT NULL PRIMARY KEY, " +
                        "name TEXT NOT NULL, bytes BLOB NOT NULL, FOREIGN KEY(conversationId) " +
                        "REFERENCES Conversation(id) ON UPDATE NO ACTION ON DELETE CASCADE)",
                )
            }
        }

        private val addMemory = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Conversation ADD COLUMN memory TEXT NOT NULL DEFAULT ''")
            }
        }

        private val addUserPersona = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Conversation ADD COLUMN userPersona TEXT NOT NULL DEFAULT ''")
            }
        }

        private val addModelOverride = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Conversation ADD COLUMN modelOverride TEXT")
            }
        }

        private val addPinnedChat = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Conversation ADD COLUMN isPinned INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val addRestoredCardBatches = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE RestoredCardBatch (id TEXT NOT NULL PRIMARY KEY)")
            }
        }

        private val addGenerationSettings = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Conversation ADD COLUMN generationTemperature REAL")
                db.execSQL("ALTER TABLE Conversation ADD COLUMN maxOutputTokens INTEGER")
            }
        }

        private val addHistoryLength = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Conversation ADD COLUMN historyLength TEXT")
            }
        }

        private val addReplySpeakers = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Message ADD COLUMN speakerName TEXT")
                db.execSQL("ALTER TABLE ReplyVariant ADD COLUMN speakerName TEXT")
            }
        }

        private val addReplyInstructions = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Conversation ADD COLUMN replyInstructions TEXT NOT NULL DEFAULT ''")
            }
        }

        private val addDeepSeekThinking = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Conversation ADD COLUMN deepSeekThinking TEXT")
            }
        }

        private val addMessageBookmarks = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Message ADD COLUMN bookmarked INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val addReplyCharacters = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Message ADD COLUMN replyCharacterId TEXT")
                db.execSQL("ALTER TABLE ReplyVariant ADD COLUMN replyCharacterId TEXT")
                db.execSQL("""
                    CREATE TABLE StoredReplyCharacter (
                        conversationId TEXT NOT NULL, cardId TEXT NOT NULL, metadata BLOB NOT NULL,
                        PRIMARY KEY(conversationId, cardId),
                        FOREIGN KEY(conversationId) REFERENCES Conversation(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """.trimIndent())
            }
        }

        private val addPreferredReplyCharacter = object : Migration(18, 19) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Conversation ADD COLUMN preferredReplyCharacterId TEXT")
            }
        }

        private val addSavedReplyCharacters = object : Migration(19, 20) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE StoredReplyCharacter ADD COLUMN savedForChat INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val addReplyRoundOrder = object : Migration(20, 21) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Conversation ADD COLUMN replyRoundOrder TEXT")
            }
        }

        private val addMessageImages = object : Migration(21, 22) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Message ADD COLUMN image TEXT")
            }
        }

        private val addReplyCheckpoints = object : Migration(22, 23) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE ReplyCheckpoint (
                        conversationId TEXT NOT NULL PRIMARY KEY, anchorMessageId INTEGER NOT NULL,
                        originalReply TEXT, content TEXT NOT NULL, speakerName TEXT, replyCharacterMetadata BLOB,
                        useCurrentSpeaker INTEGER NOT NULL,
                        FOREIGN KEY(conversationId) REFERENCES Conversation(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """.trimIndent())
            }
        }

        private val addMessageExclusion = object : Migration(23, 24) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Message ADD COLUMN excludedFromContext INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val addAuthorNote = object : Migration(24, 25) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Conversation ADD COLUMN authorNoteJson TEXT")
            }
        }

        private val addPromptOverrides = object : Migration(25, 26) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Conversation ADD COLUMN promptOverridesJson TEXT")
            }
        }

        private val addBranchSource = object : Migration(26, 27) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Conversation ADD COLUMN branchSourceId TEXT")
            }
        }

        private val addChatGroup = object : Migration(27, 28) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Conversation ADD COLUMN chatGroup TEXT")
            }
        }

        private val addTokenUsage = object : Migration(28, 29) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Conversation ADD COLUMN tokenUsageJson TEXT")
            }
        }

        private val addLoreActivations = object : Migration(29, 30) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Message ADD COLUMN loreActivationsJson TEXT")
                db.execSQL("ALTER TABLE ReplyCheckpoint ADD COLUMN loreActivationsJson TEXT")
            }
        }

        private val addExtraImages = object : Migration(30, 31) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Message ADD COLUMN extraImages TEXT")
            }
        }

        private val addAdvancedSampling = object : Migration(31, 32) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Conversation ADD COLUMN advancedSamplingJson TEXT")
            }
        }

        private val addAttachedWorldBooks = object : Migration(32, 33) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS AttachedWorldBook (conversationId TEXT NOT NULL, position INTEGER NOT NULL, " +
                        "name TEXT NOT NULL, bytes BLOB NOT NULL, PRIMARY KEY(conversationId, position), " +
                        "FOREIGN KEY(conversationId) REFERENCES Conversation(id) ON UPDATE NO ACTION ON DELETE CASCADE)",
                )
            }
        }

        private val addChatChapters = object : Migration(33, 34) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Message ADD COLUMN chapterJson TEXT")
            }
        }

        fun get(context: Context): TavernDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, TavernDatabase::class.java, "nicecard.db")
                .addMigrations(
                    addPlainConversations, addReplyVariants, addArchivedConversations, addUserNames,
                    addWorldInfo, addMemory, addUserPersona, addModelOverride, addPinnedChat, addRestoredCardBatches,
                    addGenerationSettings, addHistoryLength, addReplySpeakers, addReplyInstructions, addDeepSeekThinking,
                    addMessageBookmarks, addReplyCharacters, addPreferredReplyCharacter,
                    addSavedReplyCharacters, addReplyRoundOrder, addMessageImages, addReplyCheckpoints, addMessageExclusion,
                    addAuthorNote, addPromptOverrides, addBranchSource, addChatGroup, addTokenUsage, addLoreActivations,
                    addExtraImages, addAdvancedSampling, addAttachedWorldBooks, addChatChapters,
                )
                .build().also { instance = it }
        }
    }
}

internal class ChatStorage(private val context: Context) {
    private val db = TavernDatabase.get(context)
    private val settings = context.getSharedPreferences("nicecard-settings", Context.MODE_PRIVATE)
    private val drafts = context.getSharedPreferences("nicecard-drafts", Context.MODE_PRIVATE)
    private val draftWriter = draftWriter(drafts)
    val draftWriteFailures: SharedFlow<Unit> get() = draftErrors
    private val readingPositions = context.getSharedPreferences("nicecard-reading-positions", Context.MODE_PRIVATE)
    private val unfinishedReplies = context.getSharedPreferences("nicecard-unfinished-replies", Context.MODE_PRIVATE)
    private val unfinishedRounds = context.getSharedPreferences("nicecard-unfinished-rounds", Context.MODE_PRIVATE)
    val translations = LocalMessageTranslations(context.cacheDir.toPath().resolve("recent-translations.json"))
    private val cards = File(context.filesDir, "cards")
    private val restoredCardRoot = context.filesDir.toPath().resolve("restored-character-cards")
    private val deletedStoryLinks = DeletedStoryLinks(context.filesDir.toPath())
    @Volatile private var restoredCardFolders = emptyList<Path>()
    val savedCharacters = SavedCharacterCards(context.filesDir.toPath().resolve("saved-characters")) { restoredCardFolders }
    val openingTemplates = SavedOpeningTemplates(context.filesDir.toPath().resolve("opening-templates")) { restoredCardFolders }
    val savedGenerationPresets = SavedGenerationPresets(context.filesDir.toPath().resolve("generation-presets.json")) { restoredCardFolders }
    val savedWorldBooks = SavedWorldBooks(context.filesDir.toPath().resolve("world-books.json")) { restoredCardFolders }
    val savedQuickPhrases = SavedQuickPhrases(context.filesDir.toPath().resolve("quick-phrases.json")) { restoredCardFolders }
    val savedUserRoles = SavedUserRoles(context.filesDir.toPath().resolve("user-roles.json")) { restoredCardFolders }
    val dao = db.dao()

    suspend fun findConversationMessages(ids: List<String>, term: String, bookmarkedOnly: Boolean = false): Map<String, MessageSearchMatch<Long>> {
        if (term.isEmpty() && !bookmarkedOnly) return emptyMap()
        if (term.isEmpty()) return buildMap {
            for (batch in ids.chunked(500)) {
                for (bookmark in dao.latestChatBookmarks(batch)) {
                    put(bookmark.conversationId, bookmarkPreview(bookmark.id, bookmark.content))
                }
            }
        }
        return buildMap {
            for (id in ids) {
                findConversationMessageMatches(id, term, limit = 1, bookmarkedOnly = bookmarkedOnly).firstOrNull()?.let { put(id, it.match) }
            }
        }
    }

    suspend fun findConversationMessageMatches(
        id: String, term: String, limit: Int = Int.MAX_VALUE, bookmarkedOnly: Boolean = false,
    ): List<ConversationMessageHit<Long>> {
        if (term.isEmpty() && !bookmarkedOnly) return emptyList()
        val context = currentCoroutineContext()
        val pageSize = 16
        return buildList {
            var atOrBefore = Long.MAX_VALUE
            while (true) {
                context.ensureActive()
                val page = dao.messageSearchPage(id, atOrBefore, count = pageSize, bookmarkedOnly = bookmarkedOnly)
                for (message in page) {
                    val match = if (term.isEmpty()) bookmarkPreview(message.id, message.content)
                    else matchChatMessage(message.id, message.content, term) ?: continue
                    add(ConversationMessageHit(match, message.role, message.speakerName))
                    if (size == limit) return@buildList
                }
                if (page.size < pageSize) break
                atOrBefore = page.last().id - 1
            }
        }
    }

    fun loadNewChatGeneration(): GenerationSettings =
        settings.getString("new-chat-generation", null)?.let { readGenerationSettings(JSONObject(it)) }
            ?: GenerationSettings()

    fun saveNewChatGeneration(generation: GenerationSettings) {
        check(settings.edit().putString("new-chat-generation", generation.toJson().toString()).commit())
    }

    fun lastOpenedChatId(): String? = settings.getString("last-opened-chat", null)

    fun recordOpenedChat(id: String) {
        settings.edit().putString("last-opened-chat", id).apply()
    }

    fun loadReadingPosition(id: String): ChatReadingPosition? =
        readingPositions.getString(id, null)?.let(ChatReadingPosition::decode)

    fun saveReadingPosition(id: String, position: ChatReadingPosition?) {
        readingPositions.edit().putString(id, position?.encode()).apply()
    }

    fun loadUnfinishedRound(id: String, messages: List<Message>): UnfinishedReplyRound? =
        unfinishedRounds.getString(id, null)?.let { record ->
            UnfinishedReplyRound.restore(record, messages.size, { messages.getOrNull(it)?.toTurn() }) { round ->
                runCatching { writeUnfinishedRound(id, round?.encode()) }
            }
        }

    fun writeUnfinishedRound(id: String, record: String?) {
        if (record == null && !unfinishedRounds.contains(id)) return
        check(unfinishedRounds.edit().putString(id, record).commit())
    }

    fun readDraft(id: String): ChatDraft? = draftWriter.readCurrent(id)

    fun loadDraft(id: String, afterUserTurn: Int): ChatDraft? = draftWriter.load(id, afterUserTurn)

    suspend fun chatsWithDrafts(conversations: List<Conversation>): Set<String> {
        val context = currentCoroutineContext()
        val idsWithDrafts = draftWriter.pendingIds() + drafts.all.keys
        return buildSet {
            for (conversation in conversations) {
                context.ensureActive()
                val id = conversation.id
                if (id !in idsWithDrafts) continue
                val draft = draftWriter.readCurrent(id) ?: continue
                if (draft.hasContent && draft.matches(dao.lastUserTurnIndex(id))) add(id)
            }
        }
    }

    fun queueDraft(id: String, draft: ChatDraft) = draftWriter.update(id, draft)

    suspend fun commitDraft(id: String, draft: ChatDraft) = draftWriter.commit(id, draft)

    fun flushDrafts() {
        draftScope.launch { draftWriter.flush() }
    }

    // Non-PNG cards share the legacy storage suffix. Their bytes determine the export format.
    fun originalCard(conversation: Conversation): File = File(
        cards,
        "${conversation.id}.${if (conversation.isPng) "png" else "json"}",
    )

    fun replaceCard(conversation: Conversation, bytes: ByteArray) {
        require(!conversation.isPlain && conversation.isPng == CharacterCards.isPng(bytes))
        val target = originalCard(conversation).toPath()
        val temporary = Files.createTempFile(target.parent, ".card-", ".tmp")
        try {
            Files.write(temporary, bytes)
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(temporary)
        }
    }

    suspend fun deleteArchived(id: String): Boolean = deletionLock.withLock {
        require(isConversationId(id))
        val conversation = requireNotNull(dao.conversation(id))
        check(conversation.isArchived)
        // Record cleanup before committing the database deletion so it can resume after a restart.
        draftWriter.discard(id) {
            deletedStoryLinks.record(id, conversation.branchSourceId)
            check(updatePendingDeletion(id, pending = true))
            check(dao.deleteArchived(id) == 1)
            cleanDeletedConversation(id)
        }
    }

    fun deletedStorySources(): Map<String, String> = deletedStoryLinks.load()

    suspend fun finishPendingDeletions() = deletionLock.withLock {
        val ids = drafts.getStringSet(PENDING_DELETIONS, emptySet()).orEmpty().toList()
        for (id in ids) {
            if (isConversationId(id) && dao.conversation(id) == null) {
                cleanDeletedConversation(id)
            } else updatePendingDeletion(id, pending = false)
        }
    }

    private fun cleanDeletedConversation(id: String): Boolean = runCatching {
        Files.deleteIfExists(File(cards, "$id.png").toPath())
        Files.deleteIfExists(File(cards, "$id.json").toPath())
        check(readingPositions.edit().remove(id).commit())
        writeUnfinishedRound(id, null)
        check(unfinishedReplies.edit().remove(id).commit())
        translations.remove(id)
        updatePendingDeletion(id, pending = false, removeDraft = true)
    }.getOrDefault(false)

    private fun updatePendingDeletion(id: String, pending: Boolean, removeDraft: Boolean = false): Boolean {
        val ids = drafts.getStringSet(PENDING_DELETIONS, emptySet()).orEmpty()
        val edit = drafts.edit().putStringSet(PENDING_DELETIONS, if (pending) ids + id else ids - id)
        if (removeDraft) edit.remove(id)
        return edit.commit()
    }

    private fun isConversationId(id: String): Boolean = runCatching { UUID.fromString(id).toString() == id }.getOrDefault(false)

    private companion object {
        const val PENDING_DELETIONS = "pending-deletions"
        val deletionLock = Mutex()
        val draftScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val draftErrors = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        var processDraftWriter: DraftAutosave<String>? = null

        @Synchronized
        fun draftWriter(prefs: SharedPreferences): DraftAutosave<String> =
            processDraftWriter ?: DraftAutosave<String>(
                scope = draftScope,
                read = { id -> prefs.getString(id, null)?.let(ChatDraft::decode) },
                write = { id, draft ->
                    val edit = prefs.edit()
                    if (draft.isEmpty) edit.remove(id) else edit.putString(id, draft.encode())
                    check(edit.commit())
                },
                intervalMs = 100,
                onError = { draftErrors.tryEmit(Unit) },
            ).also { processDraftWriter = it }
    }

    suspend fun create(
        backup: ChatBackup,
        card: CharacterCard?,
        updatedAt: Long = System.currentTimeMillis(),
        archived: Boolean = false,
        pinned: Boolean = false,
        modelOverride: String? = null,
        branchSourceId: String? = null,
        group: String? = null,
        id: String = UUID.randomUUID().toString(),
    ): Conversation {
        require(isConversationId(id))
        require(branchSourceId == null || branchSourceId != id && isConversationId(branchSourceId))
        val bytes = backup.originalCard
        val conversation = Conversation(
            id = id,
            title = backup.title ?: card?.name ?: suggestedConversationTitle(backup.turns),
            isPng = bytes?.let(CharacterCards::isPng) == true,
            updatedAt = updatedAt,
            isPlain = card == null,
            isArchived = archived,
            isPinned = pinned,
            userName = backup.userName,
            memory = backup.memory,
            userPersona = backup.userPersona,
            modelOverride = modelOverride,
            generationTemperature = backup.generationSettings.temperature,
            maxOutputTokens = backup.generationSettings.maxOutputTokens,
            historyLength = backup.generationSettings.historyLength.storedId,
            replyInstructions = backup.replyInstructions,
            deepSeekThinking = backup.generationSettings.deepSeekThinking.storedId,
            preferredReplyCharacterId = backup.preferredReplyCharacterId,
            replyRoundOrder = encodeReplyRoundOrder(backup.replyRoundOrder),
            authorNoteJson = encodeAuthorNote(backup.authorNote),
            promptOverridesJson = encodeChatPromptOverrides(backup.promptOverrides),
            branchSourceId = branchSourceId,
            chatGroup = group,
            advancedSamplingJson = backup.generationSettings.advancedSampling.toJson()?.toString(),
        )
        require(conversation.isPlain == (bytes == null))
        val file = bytes?.let { originalCard(conversation) }
        require(backup.turns.all { it.images.size <= MAX_MESSAGE_IMAGES })
        checkChatImageCapacity(backup.turns.sumOf { turn -> turn.images.sumOf(ChatImage::size).toLong() })
        var wroteReadingPosition = false
        try {
            if (file != null) {
                file.parentFile?.mkdirs()
                file.writeBytes(requireNotNull(bytes))
            }
            db.withTransaction {
                dao.insertConversation(conversation)
                backup.worldInfo?.let { setWorldInfo(conversation.id, it) }
                if (backup.additionalWorldBooks.isNotEmpty()) {
                    setAdditionalWorldBooks(conversation.id, backup.additionalWorldBooks)
                }
                for (id in backup.usedReplyCharacterIds()) {
                    dao.insertReplyCharacter(StoredReplyCharacter(
                        conversation.id, id, backup.replyCharacterCards.getValue(id), id in backup.savedReplyCharacterIds,
                    ))
                }
                val ids = dao.insertMessages(backup.turns.map {
                    Message(
                        conversationId = conversation.id, role = it.role, content = it.content,
                        speakerName = it.speakerName, bookmarked = it.bookmarked, replyCharacterId = it.replyCharacterId,
                        excludedFromContext = it.excludedFromContext,
                        image = it.images.firstOrNull(),
                        extraImages = it.images.encodeExtraImages(),
                        loreActivationsJson = encodeLoreReplyActivations(it.loreActivations),
                        chapterJson = it.chapter?.encode(),
                    )
                })
                if (backup.alternatives.isNotEmpty()) dao.insertVariants(backup.alternatives.keys.flatMap { index ->
                    backup.versionsAt(index).map { version ->
                        ReplyVariant(
                            messageId = ids[index], content = version.content, speakerName = version.speakerName,
                            replyCharacterId = version.replyCharacterId,
                        )
                    }
                })
                backup.draft?.let { commitDraft(conversation.id, it) }
                backup.restoredReadingPosition(ids::get)?.let { position ->
                    saveReadingPosition(conversation.id, position)
                    wroteReadingPosition = true
                }
            }
        } catch (problem: Exception) {
            if (backup.draft != null) withContext(NonCancellable) {
                runCatching { commitDraft(conversation.id, ChatDraft(-1, "")) }
            }
            if (wroteReadingPosition) saveReadingPosition(conversation.id, null)
            file?.delete()
            throw problem
        }
        return conversation
    }

    suspend fun loadRestoredCardBatches() {
        val committed = dao.restoredCardBatches().toSet()
        restoredCardFolders = committed.map(restoredCardRoot::resolve)
        if (Files.isDirectory(restoredCardRoot)) {
            Files.newDirectoryStream(restoredCardRoot, "import-*").use { folders ->
                folders.filter { Files.isDirectory(it, LinkOption.NOFOLLOW_LINKS) && it.fileName.toString() !in committed }
                    .forEach(::discardRestoredCardBatch)
            }
        }
    }

    fun lastMigratedChatIds(): Set<String> = readLastMigratedChatIds(restoredCardFolders + listOf(context.filesDir.toPath()))

    fun recordImportedChats(ids: Set<String>) {
        // This shortcut can be rebuilt by another import, so its write must not invalidate saved chats.
        runCatching { recordImportedChatIds(context.filesDir.toPath(), ids, restoredCardFolders) }
    }

    private fun discardRestoredCardBatch(folder: Path) {
        runCatching {
            Files.walk(folder).use { stream ->
                stream.sorted(Comparator.reverseOrder()).forEach { Files.deleteIfExists(it) }
            }
        }
    }

    suspend fun writeChatbox(output: OutputStream, chatIds: Set<String>, options: ChatboxExportOptions) {
        val chats = dao.conversations().filter { it.id in chatIds }
        require(chats.isNotEmpty() && chats.size == chatIds.size)
        val index = chats.map { LibraryChat(it.updatedAt, it.isArchived, it.isPinned) }
        ChatboxExport.write(output, index, options, context.getString(R.string.plain_chat)) { position ->
            val conversation = chats[position]
            db.withTransaction {
                val messages = dao.messages(conversation.id)
                val replies = if (options.includeVersions) variants(conversation.id) else emptyMap()
                val chat = ActiveChat(conversation, null, messages, replies)
                ChatBackup(
                    originalCard = readCardBytes(conversation), turns = messages.map(Message::toTurn),
                    alternatives = chat.backupAlternatives(), alternativeSpeakers = chat.backupAlternativeSpeakers(),
                    title = conversation.title, userName = conversation.userName,
                )
            }
        }
    }

    suspend fun writeLibrary(
        destination: OutputStream,
        chatIds: Set<String>? = null,
        includeDrafts: Boolean = false,
        libraryItemsOnly: Boolean = false,
    ): Boolean {
        require(!libraryItemsOnly || chatIds == null)
        restoredCardFolders = dao.restoredCardBatches().map(restoredCardRoot::resolve)
        val conversations = when {
            libraryItemsOnly -> emptyList()
            chatIds == null -> dao.conversations()
            else -> dao.conversations().filter { it.id in chatIds }
                .also { require(it.isNotEmpty() && it.size == chatIds.size) }
        }
        val positions = conversations.mapIndexed { index, conversation -> conversation.id to index }.toMap()
        val deletedSources = deletedStorySources()
        val index = conversations.map {
            val source = survivingStorySource(it.branchSourceId, deletedSources, positions::containsKey)
            LibraryChat(it.updatedAt, it.isArchived, it.isPinned, source?.let(positions::get), it.chatGroup)
        }
        val cards = if (chatIds == null) savedCharacters.ids() else emptyList()
        val roles = if (chatIds == null) savedUserRoles.load() else UserRoleLibrary()
        val presets = if (chatIds == null) savedGenerationPresets.load() else emptyList()
        val books = if (chatIds == null) savedWorldBooks.load() else emptyList()
        val phrases = if (chatIds == null) savedQuickPhrases.load() else emptyList()
        val templates = if (chatIds == null) openingTemplates.list() else emptyList()
        if (index.isEmpty() && cards.isEmpty() && roles.roles.isEmpty() &&
            presets.isEmpty() && books.isEmpty() && phrases.isEmpty() && templates.isEmpty()
        ) return false
        ChatLibrary.write(
            destination, index,
            savedCardCount = cards.size,
            cardAt = { savedCharacters.read(cards[it]) },
            userRoleLibrary = roles,
            generationPresets = presets,
            savedWorldBooks = books,
            quickPhrases = phrases,
            openingTemplateIds = templates.map { it.id },
            openingTemplateAt = { id ->
                currentCoroutineContext().ensureActive()
                openingTemplates.read(id)
            },
            favoriteCardPositions = cards.indices.filterTo(mutableSetOf()) { savedCharacters.isFavorite(cards[it]) },
        ) { position ->
            currentCoroutineContext().ensureActive()
            readBackupForExport(conversations[position].id, includeDrafts)
        }
        return true
    }

    fun readCardBytes(conversation: Conversation): ByteArray? =
        if (conversation.isPlain) null else originalCard(conversation).inputStream().use {
            it.readBounded(CharacterCards.MAX_FILE_BYTES)
        }

    suspend fun readChat(conversation: Conversation, card: CharacterCard?): ActiveChat =
        ActiveChat(
            conversation, card, dao.messages(conversation.id), variants(conversation.id),
            worldInfo(conversation.id),
            readingPosition = loadReadingPosition(conversation.id),
            preferredReplySnapshot = conversation.preferredReplyCharacterId?.let { id ->
                ReplyCharacterCard.from(requireNotNull(dao.replyCharacter(conversation.id, id)))
            },
            savedReplyCharacters = dao.savedReplyCharacters(conversation.id).map(ReplyCharacterCard::from),
            additionalWorldBooks = additionalWorldBooks(conversation.id),
            unfinishedReplyKey = unfinishedReplies.getString(conversation.id, null),
        )

    suspend fun readBackup(conversation: Conversation, originalCard: ByteArray? = readCardBytes(conversation)): ChatBackup =
        toBackup(readChat(conversation, null), originalCard)

    suspend fun readBackupForExport(id: String, includeDraft: Boolean): ChatBackup = db.withTransaction {
        val conversation = requireNotNull(dao.conversation(id))
        val chat = readChat(conversation, null)
        val readingIndex = chat.readingPosition?.let { position ->
            chat.messages.indexOfFirst { it.id == position.messageKey }.takeIf { it >= 0 }
        }
        val backup = toBackup(chat, readCardBytes(conversation)).copy(readingMessageIndex = readingIndex)
        if (includeDraft) backup.withDraftForExport(readDraft(id)) else backup
    }

    suspend fun toBackup(
        chat: ActiveChat,
        originalCard: ByteArray?,
        title: String? = chat.conversation.title,
        included: List<Message> = chat.messages,
    ): ChatBackup = with(chat) {
        val savedCards = savedReplyCharacters.associate { it.id to it.metadata }
        val backup = ChatBackup(
            originalCard, included.map(Message::toTurn), backupAlternatives(included), title,
            conversation.userName, worldInfo, conversation.memory, conversation.userPersona,
            conversation.generationSettings(), backupAlternativeSpeakers(included),
            replyInstructions = conversation.replyInstructions,
            alternativeCharacterIds = backupAlternativeCharacterIds(included),
            preferredReplyCharacterId = conversation.preferredReplyCharacterId,
            savedReplyCharacterIds = savedCards.keys,
            replyRoundOrder = validReplyRoundOrder(replyRoundOrder, savedCards.keys, originalCard != null),
            authorNote = authorNote,
            promptOverrides = promptOverrides,
            additionalWorldBooks = additionalWorldBooks,
        )
        val cards = backup.usedReplyCharacterIds().associateWith { id ->
            savedCards[id] ?: requireNotNull(dao.replyCharacter(conversation.id, id))
        }
        backup.copy(replyCharacterCards = cards)
    }

    suspend fun restoreLibrary(
        source: InputStream,
        overview: LibraryBackupOverview,
        task: LibraryRestoreTask? = null,
        verifySourceEnd: Boolean = false,
        selectedChats: Set<Int>? = null,
        expectedSourceHash: String? = null,
        libraryItemsOnly: Boolean = false,
        selectedItems: LibraryItemRestoreSelection? = null,
    ): Set<String> = withContext(NonCancellable) {
        val importedCards = mutableListOf<File>()
        val importedDrafts = mutableListOf<String>()
        val importedReadingPositions = mutableListOf<String>()
        val restoredIds = mutableMapOf<Int, String>()
        fun restoreId(position: Int) = restoredIds.getOrPut(position) { UUID.randomUUID().toString() }
        val staging = lazy {
            Files.createDirectories(restoredCardRoot)
            Files.createTempDirectory(restoredCardRoot, "import-")
        }
        val stagedCards = lazy { SavedCharacterCards(staging.value) }
        val restoreCard = savedCharacters.restoredCardWriter { stagedCards.value }
        val restoreTemplate = openingTemplates.restoredTemplateWriter { staging.value }
        try {
            db.withTransaction {
                val imported = ChatLibrary.read(
                    task?.checkedInput(source) ?: source,
                    restoreCard = { bytes, favorite ->
                        restoreCard(bytes, favorite)
                        task?.entryProcessed()
                    },
                    expectedOverview = overview,
                    verifySourceEnd = verifySourceEnd,
                    selectedChats = selectedChats,
                    expectedSourceHash = expectedSourceHash,
                    libraryItemsOnly = libraryItemsOnly,
                    selectedItems = selectedItems,
                    restoreTemplate = { id, template ->
                        restoreTemplate(id, template)
                        task?.entryProcessed()
                    },
                ) { position, record, backup ->
                    val card = backup.originalCard?.let(CharacterCards::read)
                    val conversation = create(
                        backup, card, updatedAt = record.updatedAt, archived = record.archived, pinned = record.pinned,
                        branchSourceId = record.branchSourceIndex?.let(::restoreId), group = record.group,
                        id = restoreId(position),
                    )
                    if (card != null) importedCards.add(originalCard(conversation))
                    if (backup.draft != null) importedDrafts.add(conversation.id)
                    if (backup.readingMessageIndex != null) importedReadingPositions.add(conversation.id)
                    task?.entryProcessed()
                }
                savedUserRoles.stageRestore(imported.userRoleLibrary) { staging.value }
                savedGenerationPresets.stageRestore(imported.generationPresets) { staging.value }
                savedWorldBooks.stageRestore(imported.savedWorldBooks) { staging.value }
                savedQuickPhrases.stageRestore(imported.quickPhrases) { staging.value }
                task?.beginSaving()
                if (restoredIds.isNotEmpty()) {
                    val indexFolders = restoredCardFolders + listOf(context.filesDir.toPath())
                    stageRestoredChatIds(staging.value, restoredIds.values, indexFolders)
                }
                // The DB transaction publishes the batch together with the imported conversations.
                if (staging.isInitialized()) dao.insertRestoredCardBatch(RestoredCardBatch(staging.value.fileName.toString()))
            }
        } catch (failure: Exception) {
            importedCards.forEach { it.delete() }
            importedDrafts.forEach { id -> runCatching { commitDraft(id, ChatDraft(-1, "")) } }
            if (importedReadingPositions.isNotEmpty()) {
                val edit = readingPositions.edit()
                importedReadingPositions.forEach { edit.remove(it) }
                edit.apply()
            }
            if (staging.isInitialized()) discardRestoredCardBatch(staging.value)
            throw failure
        }
        if (staging.isInitialized()) {
            // Append the batch directory as one path. Path itself iterates over its components.
            restoredCardFolders = restoredCardFolders + listOf(staging.value)
        }
        restoredIds.values.toSet()
    }

    suspend fun append(id: String, turn: ChatTurn, replyCharacter: ReplyCharacterCard? = null) = db.withTransaction {
        appendTurn(id, turn, replyCharacter)
    }

    private suspend fun appendTurn(id: String, turn: ChatTurn, replyCharacter: ReplyCharacterCard?) {
        require(turn.replyCharacterId == replyCharacter?.id)
        require(turn.images.size <= MAX_MESSAGE_IMAGES)
        if (turn.images.isNotEmpty()) {
            require(turn.role == "user")
            checkChatImageCapacity(dao.imageBytes(id) + turn.images.sumOf(ChatImage::size))
        }
        if (replyCharacter != null) {
            require(canStoreReplyCharacter(id, replyCharacter))
            dao.insertReplyCharacter(StoredReplyCharacter(id, replyCharacter.id, replyCharacter.metadata))
        }
        dao.insertMessage(Message(
            conversationId = id, role = turn.role, content = turn.content, speakerName = turn.speakerName,
            replyCharacterId = turn.replyCharacterId, image = turn.images.firstOrNull(), excludedFromContext = turn.excludedFromContext,
            extraImages = turn.images.encodeExtraImages(),
            loreActivationsJson = encodeLoreReplyActivations(turn.loreActivations),
        ))
        if (turn.role == "user") dao.namePlainChat(id, cleanConversationTitle(turn.content))
        dao.touch(id, System.currentTimeMillis())
    }

    suspend fun editUserMessage(
        id: String,
        messageId: Long,
        content: String,
        images: List<ChatImage>,
        updatedAt: Long,
        allowEarlier: Boolean,
    ) = db.withTransaction {
        val message = if (allowEarlier) dao.message(id, messageId) else dao.latestMessage(id)
        check(message?.id == messageId && message.role == "user")
        require(images.size <= MAX_MESSAGE_IMAGES)
        if (images.isNotEmpty() && images != message.images) {
            val existingBytes = message.images.sumOf(ChatImage::size)
            checkChatImageCapacity(dao.imageBytes(id) - existingBytes + images.sumOf(ChatImage::size))
        }
        check(dao.updateUserMessage(id, messageId, content, images.firstOrNull(), images.encodeExtraImages()) == 1)
        dao.touch(id, updatedAt)
    }

    suspend fun moveToGroup(ids: Set<String>, group: String?) = db.withTransaction {
        ids.forEach { id -> check(dao.setGroup(id, group) == 1) }
    }

    suspend fun archiveSelected(ids: List<String>, archived: Boolean) = db.withTransaction {
        ids.forEach { id -> check(dao.setArchived(id, archived) == 1) }
    }

    suspend fun setMessageBookmark(id: String, messageId: Long, bookmarked: Boolean, updatedAt: Long) = db.withTransaction {
        check(dao.setMessageBookmark(id, messageId, bookmarked) == 1)
        dao.touch(id, updatedAt)
    }

    suspend fun setMessagesExcluded(id: String, messageIds: Set<Long>, excluded: Boolean, updatedAt: Long) = db.withTransaction {
        require(messageIds.isNotEmpty())
        for (batch in messageIds.chunked(500)) {
            check(dao.setMessagesExcluded(id, batch, excluded) == batch.size)
        }
        dao.touch(id, updatedAt)
    }

    suspend fun deleteMessages(id: String, messageIds: Set<Long>, updatedAt: Long) = db.withTransaction {
        require(messageIds.isNotEmpty())
        // Leave room for the conversation ID on SQLite builds with a 999-parameter limit.
        for (batch in messageIds.chunked(500)) {
            check(dao.deleteMessages(id, batch) == batch.size)
        }
        dao.pruneReplyCharacters(id)
        dao.touch(id, updatedAt)
    }

    suspend fun setPreferredReplyCharacter(id: String, snapshot: ReplyCharacterCard?) = db.withTransaction {
        check(dao.setPreferredReplyCharacter(id, snapshot?.id) == 1)
        dao.pruneReplyCharacters(id)
        if (snapshot != null) {
            require(canStoreReplyCharacter(id, snapshot))
            dao.insertReplyCharacter(StoredReplyCharacter(id, snapshot.id, snapshot.metadata))
        }
    }

    suspend fun canStoreReplyCharacter(id: String, snapshot: ReplyCharacterCard): Boolean =
        dao.otherReplyCharacterBytes(id, snapshot.id) + snapshot.metadata.size <= MAX_REPLY_CHARACTER_BYTES

    suspend fun saveReplyCharacters(id: String, snapshots: List<ReplyCharacterCard>) = db.withTransaction {
        for (snapshot in snapshots.distinctBy { it.id }) {
            if (!canStoreReplyCharacter(id, snapshot)) throw SpeakerSettingsLimit()
            dao.insertReplyCharacter(StoredReplyCharacter(id, snapshot.id, snapshot.metadata, savedForChat = true))
            check(dao.setSavedReplyCharacter(id, snapshot.id, true) == 1)
        }
    }

    suspend fun replaceSpeakerList(id: String, update: SpeakerListUpdate): String? = db.withTransaction {
        dao.clearSavedReplyCharacters(id)
        check(dao.setPreferredReplyCharacter(id, update.preferred?.id) == 1)
        dao.pruneReplyCharacters(id)
        saveReplyCharacters(id, update.saved)
        update.preferred?.let { snapshot ->
            if (!canStoreReplyCharacter(id, snapshot)) throw SpeakerSettingsLimit()
            dao.insertReplyCharacter(StoredReplyCharacter(id, snapshot.id, snapshot.metadata))
        }
        pruneReplyRoundOrder(id)
    }

    suspend fun removeSavedReplyCharacter(id: String, cardId: String): Unit = db.withTransaction {
        check(dao.setSavedReplyCharacter(id, cardId, false) == 1)
        dao.pruneReplyCharacters(id)
        pruneReplyRoundOrder(id)
    }

    private suspend fun pruneReplyRoundOrder(id: String): String? {
        val conversation = requireNotNull(dao.conversation(id))
        val stored = conversation.replyRoundOrder ?: return null
        val order = validReplyRoundOrder(decodeReplyRoundOrder(stored), dao.savedReplyCharacterIds(id).toSet(), !conversation.isPlain)
        val revised = encodeReplyRoundOrder(order)
        if (revised != stored) check(dao.setReplyRoundOrder(id, revised) == 1)
        return revised
    }

    suspend fun fillMissingTitles() = db.withTransaction {
        for ((id, firstMessage) in dao.untitledConversations()) {
            val title = firstMessage?.let(::cleanConversationTitle).orEmpty()
            if (title.isNotEmpty()) dao.namePlainChat(id, title)
        }
    }

    suspend fun variants(id: String): Map<Long, List<ReplyVersion>> =
        dao.variants(id).groupBy({ it.messageId }, ReplyVariant::toVersion)

    suspend fun worldInfo(id: String, attachedName: String? = null): WorldInfo? =
        if (attachedName == null) dao.worldInfo(id)?.let { WorldInfo.read(it.bytes, it.name) }
        else dao.additionalWorldBook(id, attachedName)?.let { WorldInfo.read(it.bytes, it.name) }

    suspend fun setWorldInfo(id: String, world: WorldInfo?) {
        if (world == null) dao.removeWorldInfo(id)
        else dao.saveWorldInfo(ChatWorldInfo(id, world.name, world.original))
    }

    suspend fun additionalWorldBooks(id: String): List<WorldInfo> =
        dao.additionalWorldBooks(id).map { WorldInfo.read(it.bytes, it.name) }

    suspend fun setAdditionalWorldBooks(id: String, books: List<WorldInfo>) = db.withTransaction {
        require(books.size <= MAX_ADDITIONAL_WORLD_BOOKS)
        dao.removeAdditionalWorldBooks(id)
        if (books.isNotEmpty()) {
            dao.insertAdditionalWorldBooks(books.mapIndexed { position, world ->
                AttachedWorldBook(id, position, world.name, world.original)
            })
        }
    }

    suspend fun saveGeneratedReply(
        checkpoint: ReplyCheckpoint,
        usage: ReplyUsageRecord? = null,
        unfinished: Boolean = false,
    ) {
        val id = checkpoint.conversationId
        val key = db.withTransaction {
            val anchor = dao.latestMessage(id)
            check(checkpoint.matches(anchor))
            commitGeneratedReply(checkpoint, requireNotNull(anchor))
            if (usage != null) {
                val previous = ChatTokenUsage.decode(requireNotNull(dao.conversation(id)).tokenUsageJson)
                dao.setTokenUsage(id, previous.record(usage).encode())
            }
            if (unfinished) latestUnfinishedReplyKey(id) else null
        }
        storeUnfinishedReply(id, key)
    }

    suspend fun recoverReply(id: String): Boolean {
        val key = db.withTransaction {
            val checkpoint = dao.replyCheckpoint(id) ?: return@withTransaction null
            val anchor = dao.latestMessage(id)
            if (!checkpoint.matches(anchor)) {
                dao.discardReplyCheckpoint(id)
                return@withTransaction null
            }
            commitGeneratedReply(checkpoint, requireNotNull(anchor))
            latestUnfinishedReplyKey(id)
        } ?: return false
        storeUnfinishedReply(id, key)
        return true
    }

    private suspend fun latestUnfinishedReplyKey(id: String): String? =
        dao.latestMessage(id)?.let { it.toTurn().unfinishedReplyKey(it.id) }

    private fun storeUnfinishedReply(id: String, key: String?) {
        if (key != null || unfinishedReplies.contains(id)) {
            unfinishedReplies.edit().putString(id, key).commit()
        }
    }

    private suspend fun commitGeneratedReply(checkpoint: ReplyCheckpoint, anchor: Message) {
        require(checkpoint.content.isNotBlank() && checkpoint.content.length <= ChatBackups.MAX_TURN_CHARS)
        if (checkpoint.originalReply != null) {
            saveReplyVersion(anchor, checkpoint.content, checkpoint.useCurrentSpeaker, checkpoint.loreActivationsJson)
        } else {
            val snapshot = checkpoint.replyCharacterMetadata?.let(ReplyCharacterCard::from)
            appendTurn(
                checkpoint.conversationId,
                ChatTurn(
                    "assistant", checkpoint.content, checkpoint.speakerName, replyCharacterId = snapshot?.id,
                    loreActivations = decodeLoreReplyActivations(checkpoint.loreActivationsJson),
                ),
                snapshot,
            )
        }
        // The committed reply and checkpoint removal must reach disk together.
        dao.discardReplyCheckpoint(checkpoint.conversationId)
    }

    suspend fun editReply(id: String, messageId: Long, reply: String) = db.withTransaction {
        saveReplyVersion(requireNotNull(dao.message(id, messageId)), reply)
    }

    private suspend fun saveReplyVersion(
        message: Message, reply: String, useCurrentSpeaker: Boolean = false, loreActivations: String? = null,
    ) {
        check(message.role == "assistant")
        val messageId = message.id
        val existing = dao.variantsForMessage(messageId).map(ReplyVariant::toVersion)
        val current = ReplyVersion(message.content, message.speakerName, message.replyCharacterId)
        val replacement = if (useCurrentSpeaker) ReplyVersion(reply) else current.copy(content = reply)
        val replies = replyVersions(current, existing, replacement)
        if (replies.size > 1) {
            dao.insertVariants(replies.filterNot { it in existing }.map {
                ReplyVariant(
                    messageId = messageId, content = it.content, speakerName = it.speakerName,
                    replyCharacterId = it.replyCharacterId,
                )
            })
        }
        val selected = replies.first { it.content == reply }
        dao.selectReply(messageId, reply, selected.speakerName, selected.replyCharacterId, loreActivations)
        dao.touch(message.conversationId, System.currentTimeMillis())
    }

    suspend fun deleteReplyVersion(id: String, messageId: Long, content: String) = db.withTransaction {
        val message = requireNotNull(dao.message(id, messageId))
        require(message.role == "assistant" && message.content != content)
        val variants = dao.variantsForMessage(messageId)
        val remaining = variants.filterNot { it.content == content }
        require(remaining.size < variants.size && remaining.any { it.content == message.content })
        check(dao.deleteReplyVariant(messageId, content, clearAll = remaining.size == 1) > 0)
        dao.pruneReplyCharacters(id)
        dao.touch(id, System.currentTimeMillis())
    }

    suspend fun switchReply(id: String, messageId: Long, content: String, allowEarlier: Boolean) = db.withTransaction {
        val message = requireNotNull(if (allowEarlier) dao.message(id, messageId) else dao.latestMessage(id))
        check(message.id == messageId && message.role == "assistant")
        val variant = requireNotNull(dao.variantsForMessage(messageId).firstOrNull { it.content == content })
        dao.selectReply(messageId, content, variant.speakerName, variant.replyCharacterId)
        dao.touch(id, System.currentTimeMillis())
    }
}
