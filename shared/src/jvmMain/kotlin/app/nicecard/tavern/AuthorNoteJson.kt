package app.nicecard.tavern

import org.json.JSONObject

fun encodeAuthorNote(note: AuthorNote?): String? = note?.toJson()?.toString()

fun decodeAuthorNote(value: String?): AuthorNote? = value?.let { readAuthorNote(JSONObject(it)) }

internal fun AuthorNote.toJson(): JSONObject = JSONObject()
    .put("content", content)
    .put("position", position.name)
    .put("interval", interval)
    .put("depth", depth)
    .put("role", role.wireRole)

internal fun readAuthorNote(json: JSONObject): AuthorNote = AuthorNote(
    content = json.get("content") as String,
    position = AuthorNotePosition.valueOf(json.get("position") as String),
    interval = json.get("interval") as Int,
    depth = json.get("depth") as Int,
    role = LoreRole.entries.first { it.wireRole == json.get("role") },
)

internal fun JSONObject.readSillyTavernAuthorNote(): AuthorNote? {
    val content = (opt("note_prompt") as? String)?.trim()?.take(AuthorNote.MAX_CONTENT)
        ?.dropLastWhile(Char::isHighSurrogate)?.trimEnd()?.takeIf(String::isNotBlank) ?: return null
    val positionCode = optInt("note_position", 1)
    val position = when (positionCode) {
        0 -> AuthorNotePosition.AfterScenario
        2 -> AuthorNotePosition.BeforePrompt
        else -> AuthorNotePosition.InChat
    }
    val interval = optInt("note_interval", 1).coerceIn(0, AuthorNote.MAX_INTERVAL)
    return AuthorNote(
        content = content,
        position = position,
        interval = if (positionCode in 0..2) interval else 0,
        depth = optInt("note_depth", CharacterNote.DEFAULT_DEPTH).coerceIn(0, CharacterNote.MAX_DEPTH),
        role = LoreRole.entries.getOrNull(optInt("note_role", 0)) ?: LoreRole.System,
    )
}

internal fun AuthorNote.toSillyTavernMetadata(): JSONObject = JSONObject()
    .put("note_prompt", content)
    .put("note_interval", interval)
    .put("note_depth", depth)
    .put("note_role", role.ordinal)
    .put("note_position", when (position) {
        AuthorNotePosition.AfterScenario -> 0
        AuthorNotePosition.InChat -> 1
        AuthorNotePosition.BeforePrompt -> 2
    })
