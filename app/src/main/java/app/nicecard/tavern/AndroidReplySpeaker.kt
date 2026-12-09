package app.nicecard.tavern

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

internal class AndroidReplySpeaker(context: Context) : AutoCloseable {
    private val app = context.applicationContext
    private val audio = app.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()
    private var engine: TextToSpeech? = null
    private var ready: CompletableDeferred<Int>? = null

    suspend fun speak(segments: List<String>, locale: Locale, onSpoken: (Int) -> Unit) {
        val tts = initializedEngine()
        val voice = offlineVoice(tts, locale) ?: throw SpeechFailure(SpeechIssue.VoiceUnavailable)
        if (tts.setVoice(voice) != TextToSpeech.SUCCESS) throw SpeechFailure(SpeechIssue.VoiceUnavailable)
        if (tts.setAudioAttributes(attributes) != TextToSpeech.SUCCESS) throw SpeechFailure(SpeechIssue.PlaybackFailed)
        val prefix = UUID.randomUUID().toString() + "/"
        val completed = Channel<Unit>(Channel.UNLIMITED)
        val finished = AtomicBoolean()
        fun finish(error: SpeechFailure? = null) {
            if (finished.compareAndSet(false, true)) completed.close(error)
        }
        val audioManager = audio ?: throw SpeechFailure(SpeechIssue.PlaybackFailed)
        val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(attributes)
            .setWillPauseWhenDucked(true)
            .setOnAudioFocusChangeListener { change ->
                if (change < 0) finish()
            }
            .build()
        if (audioManager.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            throw SpeechFailure(SpeechIssue.PlaybackFailed)
        }
        try {
            val listener = object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String) = Unit

                override fun onDone(utteranceId: String) {
                    if (!utteranceId.startsWith(prefix) || finished.get()) return
                    val index = utteranceId.removePrefix(prefix).toIntOrNull() ?: return
                    onSpoken(index + 1)
                    if (index == segments.lastIndex) finish() else completed.trySend(Unit)
                }

                @Deprecated("Required by the platform listener")
                override fun onError(utteranceId: String) {
                    if (utteranceId.startsWith(prefix)) finish(SpeechFailure(SpeechIssue.PlaybackFailed))
                }

                override fun onError(utteranceId: String, errorCode: Int) {
                    if (!utteranceId.startsWith(prefix)) return
                    val issue = if (errorCode == TextToSpeech.ERROR_NOT_INSTALLED_YET) SpeechIssue.VoiceUnavailable
                    else SpeechIssue.PlaybackFailed
                    finish(SpeechFailure(issue))
                }

                override fun onStop(utteranceId: String, interrupted: Boolean) {
                    if (utteranceId.startsWith(prefix)) finish()
                }
            }
            if (tts.setOnUtteranceProgressListener(listener) != TextToSpeech.SUCCESS) {
                throw SpeechFailure(SpeechIssue.PlaybackFailed)
            }
            var next = 0
            suspend fun enqueue() {
                currentCoroutineContext().ensureActive()
                if (finished.get() || next == segments.size) return
                val index = next++
                val queue = if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
                if (tts.speak(segments[index], queue, null, prefix + index) != TextToSpeech.SUCCESS) {
                    throw SpeechFailure(SpeechIssue.PlaybackFailed)
                }
            }
            repeat(minOf(4, segments.size)) { enqueue() }
            for (segment in completed) enqueue()
        } finally {
            finished.set(true)
            completed.cancel()
            if (engine === tts) {
                tts.setOnUtteranceProgressListener(null)
                tts.stop()
            }
            audioManager.abandonAudioFocusRequest(focus)
        }
    }

    private suspend fun initializedEngine(): TextToSpeech {
        if (engine == null) {
            val initialized = CompletableDeferred<Int>()
            ready = initialized
            engine = TextToSpeech(app) { status -> initialized.complete(status) }
        }
        val current = requireNotNull(engine)
        if (withTimeoutOrNull(10_000) { requireNotNull(ready).await() } != TextToSpeech.SUCCESS) {
            close()
            throw SpeechFailure(SpeechIssue.VoiceUnavailable)
        }
        return current
    }

    private fun offlineVoice(tts: TextToSpeech, locale: Locale): Voice? {
        val preferred = tts.defaultVoice?.name
        return tts.voices.orEmpty().asSequence().filter { voice ->
            voice.locale.language == locale.language &&
                !voice.isNetworkConnectionRequired &&
                TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in voice.features.orEmpty()
        }.minWithOrNull(
            compareBy<Voice> { locale.country.isNotEmpty() && it.locale.country != locale.country }
                .thenBy { it.name != preferred }.thenByDescending { it.quality }.thenBy { it.latency },
        )
    }

    override fun close() {
        engine?.shutdown()
        engine = null
        ready = null
    }
}
