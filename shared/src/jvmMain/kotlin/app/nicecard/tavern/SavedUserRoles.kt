package app.nicecard.tavern

import org.json.JSONArray
import org.json.JSONObject
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.StandardCopyOption

data class UserRole(val name: String = "", val description: String = "") {
    val isBlank: Boolean get() = name.isBlank() && description.isBlank()
}

class SavedUserRoles(private val file: Path) {
    @Synchronized
    fun load(): List<UserRole> {
        if (!Files.exists(file, LinkOption.NOFOLLOW_LINKS)) return emptyList()
        require(Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS))
        val bytes = Files.newInputStream(file).use { it.readBounded(MAX_BYTES) }
        val root = JSONObject(bytes.decodeToString(throwOnInvalidSequence = true))
        require(root.get("version") == 1)
        val entries = root.getJSONArray("roles")
        return List(entries.length()) { index ->
            val entry = entries.getJSONObject(index)
            UserRole(entry.get("name") as String, entry.get("description") as String).validated()
        }.distinct()
    }

    @Synchronized
    fun save(role: UserRole, replacing: UserRole? = null): List<UserRole> {
        val entry = role.validated()
        val roles = load()
        if (replacing == null) return if (entry in roles) roles else write(listOf(entry) + roles)
        require(replacing in roles)
        if (entry == replacing) return roles
        require(entry !in roles)
        return write(roles.map { if (it == replacing) entry else it })
    }

    @Synchronized
    fun remove(role: UserRole): List<UserRole> {
        val roles = load()
        return if (role in roles) write(roles - role) else roles
    }

    private fun UserRole.validated(): UserRole {
        require(!isBlank && cleanConversationTitle(name) == name && description.length <= MAX_USER_PERSONA_LENGTH)
        return this
    }

    private fun write(roles: List<UserRole>): List<UserRole> {
        val entries = JSONArray(roles.map { JSONObject().put("name", it.name).put("description", it.description) })
        val bytes = JSONObject().put("version", 1).put("roles", entries).toString().encodeToByteArray()
        require(bytes.size <= MAX_BYTES)
        Files.createDirectories(file.parent)
        val temporary = Files.createTempFile(file.parent, ".roles-", ".tmp")
        try {
            Files.write(temporary, bytes)
            try {
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            Files.deleteIfExists(temporary)
        }
        return roles
    }

    private companion object {
        const val MAX_BYTES = 1024 * 1024
    }
}
