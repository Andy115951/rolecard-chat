package app.nicecard.tavern

import okio.BufferedSource
import org.json.JSONObject

internal const val MAX_MODEL_EVENT_SIZE = 256 * 1024
internal const val MAX_MODEL_REPLY_CHARS = 128_000
private const val MAX_MODEL_DOCUMENT_SIZE = 2L * 1024 * 1024

internal fun BufferedSource.readModelDocument(): JSONObject {
    if (request(MAX_MODEL_DOCUMENT_SIZE + 1)) throw ModelError("stream")
    return JSONObject(readUtf8())
}

internal fun readModelEvents(source: BufferedSource, handle: (String) -> Boolean) {
    val event = StringBuilder()
    while (!source.exhausted()) {
        val line = source.readUtf8LineStrict(MAX_MODEL_EVENT_SIZE.toLong())
        if (line.startsWith("data:")) {
            if (event.isNotEmpty()) event.append('\n')
            event.append(line.removePrefix("data:").removePrefix(" "))
            if (event.length > MAX_MODEL_EVENT_SIZE) throw ModelError("stream")
        }
        if (line.isEmpty() && event.isNotEmpty()) {
            if (handle(event.toString())) return
            event.clear()
        }
    }
    if (event.isNotEmpty()) handle(event.toString())
}
