package app.nicecard.tavern

import org.json.JSONArray
import org.json.JSONObject

class ConnectionProfiles(val entries: List<ModelConnection> = emptyList()) {
    val active: ModelConnection? get() = entries.firstOrNull()

    fun forAddress(address: String): ModelConnection? = entries.firstOrNull { it.matchesAddress(address) }

    fun forPreset(preset: ModelPreset): ModelConnection? =
        entries.firstOrNull { ModelPreset.forAddress(it.address.toString()) == preset }

    fun activate(profile: ModelConnection): ConnectionProfiles =
        ConnectionProfiles(listOf(profile) + entries.filterNot { it.address == profile.address })

    fun select(address: String): ConnectionProfiles = activate(requireNotNull(forAddress(address)))

    fun remove(address: String): ConnectionProfiles =
        ConnectionProfiles(entries.filterNot { it.matchesAddress(address) })

    fun encode(): ByteArray {
        val profiles = JSONArray()
        for (profile in entries) {
            profiles.put(JSONObject()
                .put("address", profile.address.toString())
                .put("model", profile.model)
                .put("key", profile.apiKey))
        }
        return JSONObject().put("version", 1).put("profiles", profiles).toString().encodeToByteArray()
    }

    companion object {
        fun decode(data: ByteArray): ConnectionProfiles {
            val root = JSONObject(data.decodeToString(throwOnInvalidSequence = true))
            fun parse(objectValue: JSONObject): ModelConnection = requireNotNull(ModelConnection.parse(
                objectValue.getString("address"), objectValue.getString("model"), objectValue.getString("key"),
            ))
            if (!root.has("version")) return ConnectionProfiles(listOf(parse(root)))
            require(root.getInt("version") == 1)
            val profiles = root.getJSONArray("profiles")
            val connections = List(profiles.length()) { parse(profiles.getJSONObject(it)) }
            require(connections.distinctBy { it.address }.size == connections.size)
            return ConnectionProfiles(connections)
        }
    }
}
