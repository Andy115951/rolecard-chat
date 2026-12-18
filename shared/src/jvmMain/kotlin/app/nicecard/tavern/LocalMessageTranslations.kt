package app.nicecard.tavern

import org.json.JSONArray
import org.json.JSONObject
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.Base64
import java.util.Locale

data class SavedMessageTranslation(val locale: Locale, val text: String)

/** Recent results keyed by conversation, exact source text and language. Use on an I/O thread. */
class LocalMessageTranslations(private val file: Path) {
    @Synchronized
    fun find(chatId: String, original: String): List<SavedMessageTranslation> {
        val digest = sourceDigest(original)
        return read().filter { it.chatId == chatId && it.digest == digest }.map { it.translation }
    }

    @Synchronized
    fun save(chatId: String, original: String, locale: Locale, translated: String) {
        if (translated.isBlank() || translated.length > MAX_MODEL_REPLY_CHARS) return
        val digest = sourceDigest(original)
        val entry = Entry(chatId, digest, SavedMessageTranslation(locale, translated))
        val previous = read().filterNot { it.chatId == chatId && it.digest == digest && it.translation.locale == locale }
        var chars = 0
        val recent = (listOf(entry) + previous).take(MAX_RESULTS).takeWhile {
            chars += it.translation.text.length
            chars <= MAX_TEXT_CHARS
        }
        write(recent)
    }

    @Synchronized
    fun remove(chatId: String, originals: Collection<String>? = null) {
        val entries = read()
        if (entries.none { it.chatId == chatId }) return
        val digests = originals?.mapTo(mutableSetOf(), ::sourceDigest)
        val kept = entries.filterNot { it.chatId == chatId && (digests == null || it.digest in digests) }
        if (kept.size != entries.size) write(kept)
    }

    private fun read(): List<Entry> {
        if (!Files.isRegularFile(file)) return emptyList()
        return runCatching {
            val array = Files.newInputStream(file).use { JSONArray(it.readBounded(MAX_FILE_BYTES).decodeToString()) }
            List(array.length().coerceAtMost(MAX_RESULTS)) { index ->
                val item = array.getJSONObject(index)
                Entry(
                    item.getString("chat"),
                    item.getString("source"),
                    SavedMessageTranslation(Locale.forLanguageTag(item.getString("language")), item.getString("translation")),
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun write(entries: List<Entry>) {
        if (entries.isEmpty()) {
            Files.deleteIfExists(file)
            return
        }
        val encoded = JSONArray(entries.map { entry ->
            JSONObject()
                .put("chat", entry.chatId)
                .put("source", entry.digest)
                .put("language", entry.translation.locale.toLanguageTag())
                .put("translation", entry.translation.text)
        }).toString().encodeToByteArray()
        writeAtomically(file, encoded)
    }

    private fun sourceDigest(content: String): String =
        Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(content.encodeToByteArray()))

    private data class Entry(val chatId: String, val digest: String, val translation: SavedMessageTranslation)

    private companion object {
        const val MAX_RESULTS = 64
        const val MAX_TEXT_CHARS = 2 * MAX_MODEL_REPLY_CHARS
        const val MAX_FILE_BYTES = 2 * 1024 * 1024
    }
}
