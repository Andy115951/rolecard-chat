package app.nicecard.tavern

import org.json.JSONArray
import org.json.JSONObject

private val tavernTextFields = listOf("description", "personality", "scenario", "first_mes", "mes_example")
private val pygmalionAliases = mapOf(
    "name" to "char_name",
    "description" to "char_persona",
    "scenario" to "world_scenario",
    "first_mes" to "char_greeting",
    "mes_example" to "example_dialogue",
)
private val optionalTextFields = listOf("creator_notes", "system_prompt", "post_history_instructions", "creator", "character_version")

/** Normalize a parsed copy for the shared reader and editor. The caller retains the original file bytes. */
internal fun JSONObject.upgradeLegacyCard(): JSONObject {
    if (has("spec")) return this
    require(!has("data") && !has("spec_version")) { "Unrecognized character card" }
    val aliases = when {
        isLegacyCard("name", tavernTextFields) -> emptyMap()
        isLegacyCard("char_name", pygmalionAliases.values.filter { it != "char_name" }) -> pygmalionAliases
        else -> throw IllegalArgumentException("Unrecognized character card")
    }
    val data = JSONObject()
    for (field in listOf("name") + tavernTextFields + optionalTextFields) {
        val key = aliases[field] ?: field
        data.put(field, takeText(key).orEmpty())
    }
    if (data.getString("creator_notes").isBlank()) {
        takeText("creatorcomment")?.let { data.put("creator_notes", it) }
    }

    val tags = takeArrayOrText("tags") { text -> text.split(',').map(String::trim).filter(String::isNotEmpty) }
    val greetings = takeArrayOrText("alternate_greetings", ::listOf)
    val extensions = takeObject("extensions") ?: JSONObject()
    if (extensions.isNull("depth_prompt")) {
        val prompt = (opt("depth_prompt_prompt") as? String)?.takeIf(String::isNotBlank)
        if (prompt != null) {
            remove("depth_prompt_prompt")
            val note = JSONObject()
                .put("prompt", prompt)
                .put("depth", optInt("depth_prompt_depth", CharacterNote.DEFAULT_DEPTH))
                .put("role", opt("depth_prompt_role") ?: LoreRole.System.wireRole)
            extensions.put("depth_prompt", note)
        }
    }
    data.put("extensions", extensions)
        .put("tags", tags)
        .put("alternate_greetings", greetings)
    takeObject("character_book")?.let { data.put("character_book", it) }
    return put("spec", "chara_card_v2").put("spec_version", "2.0").put("data", data)
}

private fun JSONObject.isLegacyCard(nameField: String, profileFields: Collection<String>): Boolean =
    (opt(nameField) as? String)?.isNotBlank() == true && profileFields.any { opt(it) is String }

private fun JSONObject.takeText(key: String): String? =
    (opt(key) as? String)?.also { remove(key) }

private fun JSONObject.takeObject(key: String): JSONObject? =
    optJSONObject(key)?.also { remove(key) }

private fun JSONObject.takeArrayOrText(key: String, split: (String) -> List<String>): JSONArray =
    when (val value = opt(key)) {
        is JSONArray -> value.also { remove(key) }
        is String -> JSONArray(split(value)).also { remove(key) }
        else -> JSONArray()
    }
