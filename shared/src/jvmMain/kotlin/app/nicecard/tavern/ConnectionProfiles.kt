package app.nicecard.tavern

import org.json.JSONArray
import org.json.JSONObject

class ConnectionProfiles(val entries: List<ModelConnection> = emptyList()) {
    val active: ModelConnection? get() = entries.firstOrNull()

    init {
        require(entries.distinctBy { it.id }.size == entries.size)
        require(entries.groupBy { it.address }.values.all { models ->
            models.all { it.apiKey == models.first().apiKey }
        })
    }

    fun forAddress(address: String): ModelConnection? = entries.firstOrNull { it.matchesAddress(address) }

    fun find(id: ConnectionId): ModelConnection? = entries.firstOrNull { it.id == id }

    fun forChat(modelOverride: String?): ModelConnection? =
        if (modelOverride == null) active else entries.firstOrNull { it.storageKey == modelOverride }

    fun forModel(address: String, model: String): ModelConnection? {
        val name = model.trim()
        return entries.firstOrNull { it.model == name && it.matchesAddress(address) }
    }

    fun forPreset(preset: ModelPreset): ModelConnection? =
        entries.firstOrNull { ModelPreset.forAddress(it.address.toString()) == preset }

    fun activate(profile: ModelConnection): ConnectionProfiles = save(profile, makeDefault = true)

    fun save(profile: ModelConnection, makeDefault: Boolean): ConnectionProfiles {
        val others = entries.filterNot { it.id == profile.id }.map { it.withSharedKeyFrom(profile) }
        val previousPosition = entries.indexOfFirst { it.id == profile.id }
        val position = when {
            makeDefault -> 0
            previousPosition >= 0 -> previousPosition
            else -> others.size
        }
        return ConnectionProfiles(others.toMutableList().apply { add(position, profile) })
    }

    fun addCatalogModels(
        address: String,
        apiKey: String,
        modelIds: List<String>,
        streamReplies: Boolean,
    ): ConnectionProfiles {
        val endpoint = requireNotNull(ModelEndpoint.parse(address, apiKey, forAddress(address)))
        val existing = entries.filter { it.address == endpoint.address }.mapTo(mutableSetOf(), ModelConnection::model)
        val additions = modelIds.map(String::trim).distinct().filterNot(existing::contains).map { id ->
            requireNotNull(ModelConnection.forEndpoint(endpoint, id, streamReplies))
        }
        val first = additions.firstOrNull() ?: return this
        return ConnectionProfiles(entries.map { it.withSharedKeyFrom(first) } + additions)
    }

    private fun ModelConnection.withSharedKeyFrom(profile: ModelConnection): ModelConnection =
        if (address == profile.address && apiKey != profile.apiKey) {
            ModelConnection(address, model, profile.apiKey, streamReplies)
        } else this

    fun select(id: ConnectionId): ConnectionProfiles = activate(requireNotNull(find(id)))

    fun remove(id: ConnectionId): ConnectionProfiles = ConnectionProfiles(entries.filterNot { it.id == id })

    fun encode(): ByteArray {
        val uniqueServices = entries.distinctBy { it.address }
        val legacy = uniqueServices.size == entries.size
        val profiles = JSONArray(entries.map { profile ->
            JSONObject().put("address", profile.address.toString()).put("model", profile.model).apply {
                if (legacy) put("key", profile.apiKey)
                if (!profile.streamReplies) put("streamReplies", false)
            }
        })
        val data = JSONObject().put("version", if (legacy) 1 else 2).put("profiles", profiles)
        if (!legacy) {
            data.put("keys", JSONObject(uniqueServices.associate { it.address.toString() to it.apiKey }))
        }
        return data.toString().encodeToByteArray()
    }

    companion object {
        fun decode(data: ByteArray): ConnectionProfiles {
            val root = JSONObject(data.decodeToString(throwOnInvalidSequence = true))
            fun parse(objectValue: JSONObject, keys: JSONObject? = null): ModelConnection = requireNotNull(ModelConnection.parse(
                objectValue.getString("address"), objectValue.getString("model"),
                keys?.getString(objectValue.getString("address")) ?: objectValue.getString("key"),
                streamReplies = objectValue.opt("streamReplies") != false,
            ))
            if (!root.has("version")) return ConnectionProfiles(listOf(parse(root)))
            val version = root.getInt("version")
            require(version in 1..2)
            val keys = if (version == 2) root.getJSONObject("keys") else null
            val profiles = root.getJSONArray("profiles")
            val connections = List(profiles.length()) { parse(profiles.getJSONObject(it), keys) }
            if (version == 1) require(connections.distinctBy { it.address }.size == connections.size)
            return ConnectionProfiles(connections)
        }
    }
}
