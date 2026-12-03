package app.nicecard.tavern

import android.app.Application
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

internal data class ActiveChat(
    val conversation: Conversation,
    val card: CharacterCard?,
    val messages: List<Message>,
)

internal data class CardImport(val bytes: ByteArray, val card: CharacterCard)

internal enum class SendAction { Send, Retry }

internal data class TavernState(
    val recent: List<Conversation> = emptyList(),
    val active: ActiveChat? = null,
    val imported: CardImport? = null,
    val showConnection: Boolean = false,
    val connection: ModelConnection? = null,
    val pendingSend: SendAction? = null,
    val draft: String = "",
    val streaming: Boolean = false,
    val partial: String = "",
    val working: Boolean = true,
    @param:StringRes val error: Int? = null,
)

internal class TavernViewModel(private val app: Application) : AndroidViewModel(app) {
    private val storage = ChatStorage(app)
    private val connections = ConnectionStore(app)
    private val modelClient = ModelClient()
    private val mutable = MutableStateFlow(TavernState())
    val ui = mutable.asStateFlow()
    private var reply: Job? = null

    init {
        viewModelScope.launch {
            try {
                val (recent, profile) = withContext(Dispatchers.IO) {
                    storage.dao.conversations() to connections.load()
                }
                mutable.update { it.copy(recent = recent, connection = profile) }
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                setError(R.string.error_storage)
            } finally {
                mutable.update { it.copy(working = false) }
            }
        }
    }

    fun imageFile(conversation: Conversation): File? =
        if (conversation.isPng) storage.originalCard(conversation) else null

    fun importCard(uri: Uri) = work(R.string.error_import) {
        val imported = withContext(Dispatchers.IO) {
            val bytes = app.contentResolver.openInputStream(uri)?.use { input ->
                val buffer = ByteArray(8192)
                val result = ByteArrayOutputStream()
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    require(result.size() + count <= CharacterCards.MAX_FILE_BYTES)
                    result.write(buffer, 0, count)
                }
                result.toByteArray()
            } ?: error("File inaccessible")
            CardImport(bytes, CharacterCards.read(bytes))
        }
        if (imported.card.greetings.size <= 1 && !imported.card.hasUnsupportedFeatures) {
            createChat(imported, 0)
        } else {
            mutable.update { it.copy(imported = imported) }
        }
    }

    fun confirmImport(greeting: Int) {
        val card = ui.value.imported ?: return
        work(R.string.error_storage) { createChat(card, greeting) }
    }

    private suspend fun createChat(imported: CardImport, greeting: Int) {
        val conversation = Conversation(
            id = UUID.randomUUID().toString(),
            title = imported.card.name,
            isPng = CharacterCards.isPng(imported.bytes),
            updatedAt = System.currentTimeMillis(),
        )
        val active = withContext(Dispatchers.IO) {
            val opening = imported.card.greetings.getOrNull(greeting).orEmpty()
            storage.create(conversation, imported.bytes, addNames(opening, imported.card.name))
            ActiveChat(conversation, imported.card, storage.dao.messages(conversation.id))
        }
        mutable.update { it.copy(active = active, imported = null, draft = "") }
        refreshRecent()
    }

    fun startPlainChat() {
        work(R.string.error_storage) {
            val conversation = Conversation(
                id = UUID.randomUUID().toString(),
                title = "",
                isPng = false,
                updatedAt = System.currentTimeMillis(),
                isPlain = true,
            )
            withContext(Dispatchers.IO) { storage.create(conversation) }
            mutable.update { it.copy(active = ActiveChat(conversation, null, emptyList()), draft = "") }
            refreshRecent()
        }
    }

    fun open(conversation: Conversation) = work(R.string.error_storage) {
        val active = withContext(Dispatchers.IO) {
            val card = if (conversation.isPlain) null
            else CharacterCards.read(storage.originalCard(conversation).readBytes())
            ActiveChat(conversation, card, storage.dao.messages(conversation.id))
        }
        mutable.update { it.copy(active = active, draft = "") }
    }

    fun home() {
        if (!ui.value.working && !ui.value.streaming) {
            mutable.update { it.copy(active = null, error = null, draft = "") }
        }
    }

    fun dismissImport() {
        if (!ui.value.working) mutable.update { it.copy(imported = null) }
    }

    fun setDraft(value: String) {
        if (value.length <= 8_000) mutable.update { it.copy(draft = value) }
    }

    fun showConnection() = mutable.update {
        it.copy(showConnection = true, error = null, pendingSend = null)
    }

    fun dismissConnection() {
        if (!ui.value.working) mutable.update { it.copy(showConnection = false, pendingSend = null, error = null) }
    }

    fun saveConnection(address: String, model: String, apiKey: String) {
        val previous = ui.value.connection
        val existingKey = previous?.takeIf { it.address == address.trim().toHttpUrlOrNull() }?.apiKey
        val profile = ModelConnection.parse(address, model, apiKey.ifBlank { existingKey.orEmpty() })
        if (profile == null) {
            setError(R.string.error_profile)
            return
        }
        val next = ui.value.pendingSend
        work(R.string.error_secure_storage) {
            withContext(Dispatchers.IO) { connections.save(profile) }
            mutable.update { it.copy(connection = profile, showConnection = false, pendingSend = null) }
        }?.invokeOnCompletion { cause ->
            if (cause == null && next != null && !ui.value.showConnection) send(next)
        }
    }

    fun stop() {
        reply?.cancel()
    }

    fun send(action: SendAction) {
        val state = ui.value
        val active = state.active ?: return
        if (state.working || state.streaming) return
        val draft = state.draft.trim()
        if (action == SendAction.Send && draft.isEmpty()) return
        if (action == SendAction.Retry && active.messages.lastOrNull()?.role != "user") return
        val connection = state.connection
        if (connection == null) {
            mutable.update { it.copy(showConnection = true, pendingSend = action, error = null) }
            return
        }

        mutable.update { it.copy(streaming = true, partial = "", error = null) }
        reply = viewModelScope.launch {
            val id = active.conversation.id
            try {
                var messages = active.messages
                if (action == SendAction.Send) {
                    withContext(NonCancellable + Dispatchers.IO) {
                        storage.append(id, ChatTurn("user", draft))
                        messages = storage.dao.messages(id)
                    }
                    mutable.update {
                        it.copy(draft = "", active = active.copy(messages = messages))
                    }
                }
                val turns = messages.map { ChatTurn(it.role, it.content) }
                val context = withContext(Dispatchers.Default) { chatContext(active.card, turns) }
                val response = StringBuilder()
                modelClient.reply(connection, context).collect { delta ->
                    response.append(delta)
                    mutable.update { it.copy(partial = response.toString()) }
                }
                withContext(NonCancellable + Dispatchers.IO) {
                    storage.append(id, ChatTurn("assistant", response.toString()))
                    messages = storage.dao.messages(id)
                }
                mutable.update { it.copy(active = active.copy(messages = messages), partial = "") }
            } catch (cancelled: CancellationException) {
                setError(R.string.reply_stopped)
                throw cancelled
            } catch (failure: ModelError) {
                setError(
                    when (failure.reason) {
                        "auth" -> R.string.error_auth
                        "endpoint" -> R.string.error_endpoint
                        "rate" -> R.string.error_rate
                        "empty" -> R.string.error_empty
                        "network" -> R.string.error_network
                        else -> R.string.error_reply
                    },
                )
            } catch (failure: Exception) {
                setError(R.string.error_storage)
            } finally {
                mutable.update { it.copy(streaming = false, partial = "") }
                viewModelScope.launch {
                    try {
                        refreshRecent()
                    } catch (failure: Exception) {
                        if (failure is CancellationException) throw failure
                    }
                }
            }
        }
    }

    private suspend fun refreshRecent() {
        val recent = withContext(Dispatchers.IO) { storage.dao.conversations() }
        mutable.update { it.copy(recent = recent) }
    }

    private fun setError(@StringRes message: Int) = mutable.update { it.copy(error = message) }

    private fun work(@StringRes error: Int, action: suspend () -> Unit): Job? {
        if (ui.value.working || ui.value.streaming) return null
        mutable.update { it.copy(working = true, error = null) }
        return viewModelScope.launch {
            try {
                action()
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                setError(error)
            } finally {
                mutable.update { it.copy(working = false) }
            }
        }
    }
}
