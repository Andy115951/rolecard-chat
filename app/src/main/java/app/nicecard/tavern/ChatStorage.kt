package app.nicecard.tavern

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.util.UUID

@Entity
internal data class Conversation(
    @PrimaryKey val id: String,
    val title: String,
    val isPng: Boolean,
    val updatedAt: Long,
    @ColumnInfo(defaultValue = "0") val isPlain: Boolean = false,
    @ColumnInfo(defaultValue = "0") val isArchived: Boolean = false,
)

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
)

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
)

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

    @Query("UPDATE Conversation SET isArchived = :archived WHERE id = :id")
    suspend fun setArchived(id: String, archived: Boolean): Int

    @Query("UPDATE Conversation SET title = :title WHERE id = :id AND isPlain = 1 AND title = ''")
    suspend fun namePlainChat(id: String, title: String)

    @Query("SELECT * FROM Message WHERE conversationId = :id ORDER BY id")
    suspend fun messages(id: String): List<Message>

    @Query("SELECT * FROM ReplyVariant WHERE messageId IN (SELECT id FROM Message WHERE conversationId = :id) ORDER BY id")
    suspend fun variants(id: String): List<ReplyVariant>

    @Query("SELECT content FROM ReplyVariant WHERE messageId = :id ORDER BY id")
    suspend fun variantsForMessage(id: Long): List<String>

    @Query("SELECT * FROM Message WHERE conversationId = :id ORDER BY id DESC LIMIT 1")
    suspend fun latestMessage(id: String): Message?

    @Query("UPDATE Message SET content = :content WHERE id = :messageId")
    suspend fun selectReply(messageId: Long, content: String)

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
}

@Database(entities = [Conversation::class, Message::class, ReplyVariant::class], version = 4)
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

        fun get(context: Context): TavernDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, TavernDatabase::class.java, "nicecard.db")
                .addMigrations(addPlainConversations, addReplyVariants, addArchivedConversations)
                .build().also { instance = it }
        }
    }
}

internal class ChatStorage(private val context: Context) {
    private val db = TavernDatabase.get(context)
    private val drafts = context.getSharedPreferences("nicecard-drafts", Context.MODE_PRIVATE)
    val dao = db.dao()

    fun loadDraft(id: String, afterUserTurn: Int): String =
        drafts.getString(id, null)?.let(ChatDraft::decode)
            ?.takeIf { it.afterUserTurn == afterUserTurn }?.text.orEmpty()

    fun saveDraft(id: String, draft: ChatDraft) {
        val edit = drafts.edit()
        if (draft.text.isEmpty()) edit.remove(id) else edit.putString(id, draft.encode())
        edit.apply()
    }

    fun originalCard(conversation: Conversation): File = File(
        File(context.filesDir, "cards"),
        "${conversation.id}.${if (conversation.isPng) "png" else "json"}",
    )

    suspend fun create(
        backup: ChatBackup,
        card: CharacterCard?,
        updatedAt: Long = System.currentTimeMillis(),
        archived: Boolean = false,
    ): Conversation {
        val bytes = backup.originalCard
        val conversation = Conversation(
            id = UUID.randomUUID().toString(),
            title = backup.title ?: card?.name ?: suggestedConversationTitle(backup.turns),
            isPng = bytes?.let(CharacterCards::isPng) == true,
            updatedAt = updatedAt,
            isPlain = card == null,
            isArchived = archived,
        )
        require(conversation.isPlain == (bytes == null))
        val file = bytes?.let { originalCard(conversation) }
        try {
            if (file != null) {
                file.parentFile?.mkdirs()
                file.writeBytes(requireNotNull(bytes))
            }
            db.withTransaction {
                dao.insertConversation(conversation)
                val ids = dao.insertMessages(backup.turns.map {
                    Message(conversationId = conversation.id, role = it.role, content = it.content)
                })
                if (backup.alternatives.isNotEmpty()) dao.insertVariants(backup.alternatives.flatMap { (index, replies) ->
                    replies.map { ReplyVariant(messageId = ids[index], content = it) }
                })
            }
        } catch (problem: Exception) {
            file?.delete()
            throw problem
        }
        return conversation
    }

    suspend fun restoreLibrary(source: InputStream) = withContext(NonCancellable) {
        val importedCards = mutableListOf<File>()
        try {
            db.withTransaction {
                ChatLibrary.read(source) { record, backup ->
                    val card = backup.originalCard?.let(CharacterCards::read)
                    val conversation = create(backup, card, record.updatedAt, record.archived)
                    if (card != null) importedCards.add(originalCard(conversation))
                }
            }
        } catch (failure: Exception) {
            importedCards.forEach { it.delete() }
            throw failure
        }
    }

    suspend fun append(id: String, turn: ChatTurn) = db.withTransaction {
        dao.insertMessage(Message(conversationId = id, role = turn.role, content = turn.content))
        if (turn.role == "user") dao.namePlainChat(id, cleanConversationTitle(turn.content))
        dao.touch(id, System.currentTimeMillis())
    }

    suspend fun fillMissingTitles() = db.withTransaction {
        for ((id, firstMessage) in dao.untitledConversations()) {
            val title = firstMessage?.let(::cleanConversationTitle).orEmpty()
            if (title.isNotEmpty()) dao.namePlainChat(id, title)
        }
    }

    suspend fun variants(id: String): Map<Long, List<String>> =
        dao.variants(id).groupBy({ it.messageId }, { it.content })

    suspend fun regenerate(id: String, messageId: Long, reply: String) = db.withTransaction {
        val last = requireNotNull(dao.latestMessage(id))
        check(last.id == messageId && last.role == "assistant")
        val existing = dao.variantsForMessage(messageId)
        val replies = (existing.ifEmpty { listOf(last.content) } + reply).distinct()
        if (replies.size > 1) {
            dao.insertVariants(replies.filterNot { it in existing }.map {
                ReplyVariant(messageId = messageId, content = it)
            })
        }
        dao.selectReply(messageId, reply)
        dao.touch(id, System.currentTimeMillis())
    }

    suspend fun switchReply(id: String, messageId: Long, content: String) = db.withTransaction {
        val last = requireNotNull(dao.latestMessage(id))
        check(last.id == messageId && last.role == "assistant")
        check(content in dao.variantsForMessage(messageId))
        dao.selectReply(messageId, content)
        dao.touch(id, System.currentTimeMillis())
    }
}
