package app.nicecard.tavern

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

enum class SpeechIssue { Empty, VoiceUnavailable, PlaybackFailed }

class SpeechFailure(val issue: SpeechIssue) : IllegalStateException()

data class ReplySpeechState<Key>(
    val message: Key? = null,
    val issue: SpeechIssue? = null,
    val paused: Boolean = false,
)

private const val REPLY_SPEECH_SEGMENT_LENGTH = 160

/** Serializes playback and resumes at the start of the first uncompleted segment. */
class ReplySpeech<Key : Any>(
    private val scope: CoroutineScope,
    private val speak: suspend (List<String>, Locale, onSpoken: (Int) -> Unit) -> Unit,
) {
    private class Playback(val segments: List<String>, val locale: Locale) {
        val completed = AtomicInteger()
    }

    private val mutable = MutableStateFlow(ReplySpeechState<Key>())
    val state = mutable.asStateFlow()
    private val output = Mutex()
    private var job: Job? = null
    private var operation: Any? = null
    private var source = ""
    private var playback: Playback? = null

    fun toggle(message: Key, text: String) {
        val current = state.value
        if (current.message == message && source == text) {
            if (current.paused) play(message, text) else stop()
        } else {
            playback = null
            play(message, text)
        }
    }

    fun pauseOrResume() {
        val current = state.value
        val message = current.message ?: return
        if (current.paused) {
            play(message, source)
        } else {
            operation = null
            job?.cancel()
            mutable.value = current.copy(paused = true)
        }
    }

    private fun play(message: Key, text: String) {
        val marker = Any()
        operation = marker
        job?.cancel()
        source = text
        mutable.value = ReplySpeechState(message = message)
        job = scope.launch {
            var issue: SpeechIssue? = null
            try {
                val prepared = playback ?: withContext(Dispatchers.Default) {
                    val plain = replySpeechText(text)
                    if (plain.isBlank()) throw SpeechFailure(SpeechIssue.Empty)
                    Playback(replySpeechChunks(plain, REPLY_SPEECH_SEGMENT_LENGTH), replySpeechLocale(plain, Locale.getDefault()))
                }
                if (operation !== marker) return@launch
                playback = prepared
                output.withLock {
                    val from = prepared.completed.get()
                    if (from < prepared.segments.size) {
                        speak(prepared.segments.subList(from, prepared.segments.size), prepared.locale) { completed ->
                            prepared.completed.updateAndGet { maxOf(it, from + completed) }
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: SpeechFailure) {
                issue = failure.issue
            } catch (_: Exception) {
                issue = SpeechIssue.PlaybackFailed
            } finally {
                if (operation === marker) {
                    source = ""
                    playback = null
                    operation = null
                    mutable.value = ReplySpeechState(issue = issue)
                }
            }
        }
    }

    fun stopIfChanged(lookup: (Key) -> String?) {
        val message = state.value.message ?: return
        if (lookup(message) != source) stop()
    }

    fun stop() {
        operation = null
        job?.cancel()
        source = ""
        playback = null
        mutable.value = ReplySpeechState()
    }
}

internal fun replySpeechText(text: String): String =
    MessageMarkdown.render(text).mapNotNull { block ->
        when (block) {
            is MessageBlock.Text -> block.content
            is MessageBlock.CodeSnippet -> block.content
            MessageBlock.Divider -> null
        }?.filterNot { it.isISOControl() && it != '\n' && it != '\t' }
            ?.takeIf(String::isNotBlank)
    }.joinToString("\n\n")

fun replySpeechChunks(text: String, limit: Int): List<String> = buildList {
    require(limit >= 2)
    var start = 0
    while (start < text.length) {
        var end = minOf(text.length, start + limit)
        if (end < text.length) {
            val search = end - 1 downTo start + limit / 2
            val lastNaturalBreak = search.firstOrNull { text[it] in ".!?;。！？；" }
                ?: search.firstOrNull { text[it].isWhitespace() }
            if (lastNaturalBreak != null) end = lastNaturalBreak + 1
            else if (text[end - 1].isHighSurrogate() && text[end].isLowSurrogate()) end--
        }
        val part = text.substring(start, end).trim()
        if (part.isNotEmpty()) add(part)
        start = end
    }
}

internal fun replySpeechLocale(text: String, system: Locale): Locale {
    val han = text.count { it in '\u3400'..'\u9fff' || it in '\uf900'..'\ufaff' }
    val latin = text.count { it in 'a'..'z' || it in 'A'..'Z' }
    val language = when {
        text.any { it in '\u3041'..'\u30fe' } -> "ja"
        text.any { it in '\u1100'..'\u11ff' || it in '\uac00'..'\ud7a3' } -> "ko"
        han > 0 && han * 3 >= latin -> if (system.language in setOf("ja", "ko")) system.language else "zh"
        han == 0 && latin > 0 && system.language in setOf("zh", "ja", "ko") -> "en"
        else -> system.language
    }
    if (language == system.language) return system
    return when (language) {
        "zh" -> Locale.SIMPLIFIED_CHINESE
        "ja" -> Locale.JAPAN
        "ko" -> Locale.KOREA
        "en" -> Locale.ENGLISH
        else -> system
    }
}
