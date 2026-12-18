package app.nicecard.tavern.desktop

import app.nicecard.tavern.SpeechFailure
import app.nicecard.tavern.SpeechIssue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.future.await
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import java.util.Locale

internal class MacReplySpeaker {
    private data class Voice(val name: String, val locale: Locale)

    suspend fun speak(segments: List<String>, locale: Locale, onSpoken: (Int) -> Unit) = withContext(Dispatchers.IO) {
        val voice = installedVoices()
            .filter { it.locale.language == locale.language }
            .minWithOrNull(
                compareBy<Voice> { locale.country.isNotEmpty() && it.locale.country != locale.country }
                    .thenBy { it.name.substringBefore(" (") !in standardVoices },
            ) ?: throw SpeechFailure(SpeechIssue.VoiceUnavailable)
        for ((index, segment) in segments.withIndex()) {
            currentCoroutineContext().ensureActive()
            speakSegment(segment, voice.name)
            onSpoken(index + 1)
        }
    }

    private suspend fun speakSegment(text: String, voice: String) {
        val process = ProcessBuilder("/usr/bin/say", "-v", voice, "-f", "-")
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start()
        val stopOnExit = Thread { if (process.isAlive) process.destroyForcibly() }
        try {
            Runtime.getRuntime().addShutdownHook(stopOnExit)
            coroutineScope {
                launch {
                    process.outputStream.bufferedWriter(Charsets.UTF_8).use { it.write(plainMacSpeech(text)) }
                }
                try {
                    if (process.onExit().await().exitValue() != 0) throw SpeechFailure(SpeechIssue.PlaybackFailed)
                } finally {
                    if (process.isAlive) process.destroyForcibly()
                }
            }
        } finally {
            if (process.isAlive) {
                process.destroyForcibly()
                withContext(NonCancellable) { process.onExit().await() }
            }
            runCatching { Runtime.getRuntime().removeShutdownHook(stopOnExit) }
        }
    }

    private suspend fun installedVoices(): List<Voice> {
        val catalogue = ProcessBuilder("/usr/bin/say", "-v", "?")
            .redirectError(ProcessBuilder.Redirect.DISCARD).start()
        return try {
            runInterruptible {
                val entries = catalogue.inputStream.bufferedReader(Charsets.UTF_8).useLines { lines ->
                    lines.mapNotNull { line ->
                        val match = voiceLine.find(line) ?: return@mapNotNull null
                        val locale = Locale.forLanguageTag(match.groupValues[2].replace('_', '-'))
                        Voice(match.groupValues[1].trim(), locale)
                    }.toList()
                }
                if (catalogue.waitFor() == 0) entries else emptyList()
            }
        } finally {
            if (catalogue.isAlive) catalogue.destroyForcibly()
        }
    }

    private companion object {
        val voiceLine = Regex("""^\s*(.+?)\s+([A-Za-z]{2,3}(?:_[A-Za-z0-9]+)*)\s+#""")
        val standardVoices = setOf("Samantha", "Daniel", "Tingting", "Meijia", "Sinji", "Kyoko", "Yuna")
    }
}

// macOS accepts embedded speech commands. Chat text should reach the reader as literal prose.
internal fun plainMacSpeech(text: String): String = text.replace("[[", "[ [").replace("]]", "] ]")
