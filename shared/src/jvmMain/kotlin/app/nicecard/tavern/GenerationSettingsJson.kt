package app.nicecard.tavern

import org.json.JSONObject

fun GenerationSettings.toJson(): JSONObject = JSONObject()
    .put("temperature", temperature)
    .put("maxOutputTokens", maxOutputTokens)
    .put("historyLength", historyLength.storedId)
    .put("deepSeekThinking", deepSeekThinking.storedId)
    .put("advancedSampling", advancedSampling.toJson())

fun readGenerationSettings(settings: JSONObject): GenerationSettings = GenerationSettings(
    temperature = settings.opt("temperature")?.let { (it as Number).toDouble() },
    maxOutputTokens = settings.opt("maxOutputTokens")?.let { it as Int },
    historyLength = HistoryLength.fromId(settings.opt("historyLength") as? String),
    deepSeekThinking = DeepSeekThinking.fromId(settings.opt("deepSeekThinking") as? String),
    advancedSampling = readAdvancedSampling(settings.opt("advancedSampling")?.let { it as JSONObject }),
)

fun AdvancedSampling.toJson(): JSONObject? = if (isEmpty) null else JSONObject()
    .put("topP", topP)
    .put("frequencyPenalty", frequencyPenalty)
    .put("presencePenalty", presencePenalty)

fun readAdvancedSampling(settings: JSONObject?): AdvancedSampling = AdvancedSampling(
    topP = settings?.opt("topP")?.let { (it as Number).toDouble() },
    frequencyPenalty = settings?.opt("frequencyPenalty")?.let { (it as Number).toDouble() },
    presencePenalty = settings?.opt("presencePenalty")?.let { (it as Number).toDouble() },
)
