package app.nicecard.tavern

import org.json.JSONObject
import java.io.InputStream
import java.nio.file.Path

data class UserRole(val name: String = "", val description: String = "") {
    val isBlank: Boolean get() = name.isBlank() && description.isBlank()
}

data class UserRoleLibrary(val roles: List<UserRole> = emptyList(), val defaultRole: UserRole? = null) {
    init {
        require(defaultRole == null || defaultRole in roles)
    }
}

internal data class SavedUserRole(val role: UserRole, val useForNewChats: Boolean = false)

internal fun UserRoleLibrary.entries(): List<SavedUserRole> =
    roles.map { SavedUserRole(it, it == defaultRole) }

internal fun List<SavedUserRole>.roleLibrary(): UserRoleLibrary =
    UserRoleLibrary(map { it.role }.distinct(), firstOrNull { it.useForNewChats }?.role)

internal fun encodeUserRoles(snapshot: SavedListSnapshot<SavedUserRole>): ByteArray = snapshot.encode("roles") { entry ->
    val role = entry.role
    role.validate()
    JSONObject().put("name", role.name).put("description", role.description).apply {
        if (entry.useForNewChats) put("defaultForNewChats", true)
    }
}

internal fun readUserRoles(source: InputStream): SavedListSnapshot<SavedUserRole> {
    val snapshot = readSavedList(source, "roles") { entry ->
        val role = UserRole(entry.get("name") as String, entry.get("description") as String).also { it.validate() }
        val default = entry.has("defaultForNewChats") && (entry.get("defaultForNewChats") as Boolean)
        SavedUserRole(role, default)
    }
    val distinct = snapshot.entries.distinct()
    require(distinct.count { it.useForNewChats } <= 1)
    // Older backups could contain duplicates. Keep the default flag if only one copy has it.
    return snapshot.copy(entries = distinct.roleLibrary().entries())
}

private fun UserRole.validate() {
    require(!isBlank && cleanConversationTitle(name) == name && description.length <= MAX_USER_PERSONA_LENGTH)
}

class SavedUserRoles(file: Path, restoredFolders: () -> List<Path> = { emptyList() }) {
    private val store = SavedListStore(file, restoredFolders, ::readUserRoles, ::encodeUserRoles)

    fun load(): UserRoleLibrary = store.load().roleLibrary()

    fun save(role: UserRole, replacing: UserRole? = null): UserRoleLibrary = update { library ->
        role.validate()
        val roles = library.roles
        if (replacing == null) {
            if (role in roles) library else library.copy(roles = listOf(role) + roles)
        } else {
            require(replacing in roles && (role == replacing || role !in roles))
            UserRoleLibrary(
                roles.map { if (it == replacing) role else it },
                if (library.defaultRole == replacing) role else library.defaultRole,
            )
        }
    }

    fun remove(role: UserRole): UserRoleLibrary = update { library ->
        UserRoleLibrary(library.roles - role, library.defaultRole?.takeUnless { it == role })
    }

    fun setDefault(role: UserRole?): UserRoleLibrary = update { it.copy(defaultRole = role) }

    fun stageRestore(library: UserRoleLibrary, staging: () -> Path): Boolean =
        library.roles.isNotEmpty() && store.stageRestore(staging) { entries ->
            val local = entries.roleLibrary()
            UserRoleLibrary((local.roles + library.roles).distinct(), local.defaultRole ?: library.defaultRole).entries()
        }

    private fun update(transform: (UserRoleLibrary) -> UserRoleLibrary): UserRoleLibrary =
        store.update { transform(it.roleLibrary()).entries() }.roleLibrary()
}
