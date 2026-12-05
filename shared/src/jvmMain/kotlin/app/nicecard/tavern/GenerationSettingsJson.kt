package app.nicecard.tavern

import org.json.JSONObject

fun GenerationSettings.toJson(): JSONObject = JSONObject()
    .put("temperature", temperature)
    .put("maxOutputTokens", maxOutputTokens)
    .put("historyLength", historyLength.storedId)
    .put("deepSeekThinking", deepSeekThinking.storedId)

fun readGenerationSettings(settings: JSONObject): GenerationSettings = GenerationSettings(
    temperature = settings.opt("temperature")?.let { (it as Number).toDouble() },
    maxOutputTokens = settings.opt("maxOutputTokens")?.let { it as Int },
    historyLength = HistoryLength.fromId(settings.opt("historyLength") as? String),
    deepSeekThinking = DeepSeekThinking.fromId(settings.opt("deepSeekThinking") as? String),
)
