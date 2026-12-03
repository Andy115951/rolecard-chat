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
import java.io.File

@Entity
internal data class Conversation(
    @PrimaryKey val id: String,
    val title: String,
    val isPng: Boolean,
    val updatedAt: Long,
    @ColumnInfo(defaultValue = "0") val isPlain: Boolean = false,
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

@Dao
internal interface TavernDao {
    @Query("SELECT * FROM Conversation ORDER BY updatedAt DESC, id")
    suspend fun conversations(): List<Conversation>

    @Query("SELECT * FROM Conversation WHERE id = :id")
    suspend fun conversation(id: String): Conversation?

    @Query("SELECT * FROM Message WHERE conversationId = :id ORDER BY id")
    suspend fun messages(id: String): List<Message>

    @Insert
    suspend fun insertConversation(conversation: Conversation)

    @Insert
    suspend fun insertMessage(message: Message)

    @Insert
    suspend fun insertMessages(messages: List<Message>)

    @Query("UPDATE Conversation SET updatedAt = :time WHERE id = :id")
    suspend fun touch(id: String, time: Long)
}

@Database(entities = [Conversation::class, Message::class], version = 2)
internal abstract class TavernDatabase : RoomDatabase() {
    abstract fun dao(): TavernDao

    companion object {
        @Volatile private var instance: TavernDatabase? = null
        private val addPlainConversations = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Conversation ADD COLUMN isPlain INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun get(context: Context): TavernDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, TavernDatabase::class.java, "nicecard.db")
                .addMigrations(addPlainConversations).build().also { instance = it }
        }
    }
}

internal class ChatStorage(private val context: Context) {
    private val db = TavernDatabase.get(context)
    val dao = db.dao()

    fun originalCard(conversation: Conversation): File = File(
        File(context.filesDir, "cards"),
        "${conversation.id}.${if (conversation.isPng) "png" else "json"}",
    )

    suspend fun create(
        conversation: Conversation,
        bytes: ByteArray? = null,
        turns: List<ChatTurn> = emptyList(),
    ) {
        require(conversation.isPlain == (bytes == null))
        val file = bytes?.let { originalCard(conversation) }
        try {
            if (file != null) {
                file.parentFile?.mkdirs()
                file.writeBytes(requireNotNull(bytes))
            }
            db.withTransaction {
                dao.insertConversation(conversation)
                dao.insertMessages(turns.map {
                    Message(conversationId = conversation.id, role = it.role, content = it.content)
                })
            }
        } catch (problem: Exception) {
            file?.delete()
            throw problem
        }
    }

    suspend fun append(id: String, turn: ChatTurn) = db.withTransaction {
        dao.insertMessage(Message(conversationId = id, role = turn.role, content = turn.content))
        dao.touch(id, System.currentTimeMillis())
    }
}
