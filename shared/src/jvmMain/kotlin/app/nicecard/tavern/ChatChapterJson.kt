package app.nicecard.tavern

import org.json.JSONObject

internal fun ChatChapter.toJson(): JSONObject = JSONObject()
    .put("title", title)
    .put("events", events)
    .put("relationships", relationships)
    .put("openThreads", openThreads)

internal fun JSONObject.readChatChapter(): ChatChapter = ChatChapter(
    title = getString("title"),
    events = getString("events"),
    relationships = getString("relationships"),
    openThreads = getString("openThreads"),
)

fun ChatChapter.encode(): String = toJson().toString()

fun decodeChatChapter(value: String): ChatChapter = JSONObject(value).readChatChapter()
