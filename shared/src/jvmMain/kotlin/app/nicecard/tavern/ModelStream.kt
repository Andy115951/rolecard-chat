package app.nicecard.tavern

import okio.BufferedSource

internal const val MAX_MODEL_EVENT_SIZE = 256 * 1024
internal const val MAX_MODEL_REPLY_CHARS = 128_000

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
