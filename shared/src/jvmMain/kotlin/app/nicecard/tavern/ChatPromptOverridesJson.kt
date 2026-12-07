package app.nicecard.tavern

import org.json.JSONObject

fun encodeChatPromptOverrides(value: ChatPromptOverrides): String? =
    value.takeUnless { it.isEmpty }?.let { JSONObject().withPromptOverrides(it).toString() }

fun decodeChatPromptOverrides(value: String?): ChatPromptOverrides =
    value?.let { JSONObject(it).readChatPromptOverrides() } ?: ChatPromptOverrides()

internal fun JSONObject.withPromptOverrides(value: ChatPromptOverrides): JSONObject = apply {
    if (value.scenario.isNotBlank()) put("scenario", value.scenario)
    if (value.examples.isNotBlank()) put("mes_example", value.examples)
    if (value.systemPrompt.isNotBlank()) put("system_prompt", value.systemPrompt)
}

internal fun JSONObject.readChatPromptOverrides(): ChatPromptOverrides =
    readPromptOverrides { key -> if (has(key)) get(key) as String else "" }

internal fun JSONObject.readSillyTavernPromptOverrides(): ChatPromptOverrides = readPromptOverrides { key ->
    (opt(key) as? String).orEmpty().take(ChatPromptOverrides.MAX_FIELD_CHARS)
        .dropLastWhile(Char::isHighSurrogate).ifBlank { "" }
}

private fun readPromptOverrides(read: (String) -> String) =
    ChatPromptOverrides(scenario = read("scenario"), examples = read("mes_example"), systemPrompt = read("system_prompt"))
