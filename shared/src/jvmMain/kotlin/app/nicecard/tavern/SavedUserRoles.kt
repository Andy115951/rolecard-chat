package app.nicecard.tavern

import org.json.JSONObject
import java.io.InputStream
import java.nio.file.Path

data class UserRole(val name: String = "", val description: String = "") {
    val isBlank: Boolean get() = name.isBlank() && description.isBlank()
}

internal fun encodeUserRoles(snapshot: SavedListSnapshot<UserRole>): ByteArray = snapshot.encode("roles") { role ->
    role.validate()
    JSONObject().put("name", role.name).put("description", role.description)
}

internal fun readUserRoles(source: InputStream): SavedListSnapshot<UserRole> {
    val snapshot = readSavedList(source, "roles") { entry ->
        UserRole(entry.get("name") as String, entry.get("description") as String).also { it.validate() }
    }
    return snapshot.copy(entries = snapshot.entries.distinct())
}

private fun UserRole.validate() {
    require(!isBlank && cleanConversationTitle(name) == name && description.length <= MAX_USER_PERSONA_LENGTH)
}

class SavedUserRoles(file: Path, restoredFolders: () -> List<Path> = { emptyList() }) {
    private val store = SavedListStore(file, restoredFolders, ::readUserRoles, ::encodeUserRoles)

    fun load(): List<UserRole> = store.load()

    fun save(role: UserRole, replacing: UserRole? = null): List<UserRole> = store.update { roles ->
        role.validate()
        if (replacing == null) {
            if (role in roles) roles else listOf(role) + roles
        } else {
            require(replacing in roles && (role == replacing || role !in roles))
            roles.map { if (it == replacing) role else it }
        }
    }

    fun remove(role: UserRole): List<UserRole> = store.update { it - role }

    fun stageRestore(roles: List<UserRole>, staging: () -> Path): Boolean =
        roles.isNotEmpty() && store.stageRestore(staging) { (it + roles).distinct() }
}
