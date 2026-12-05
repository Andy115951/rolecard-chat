package app.nicecard.tavern

import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.StandardCopyOption

data class UserRole(val name: String = "", val description: String = "") {
    val isBlank: Boolean get() = name.isBlank() && description.isBlank()
}

internal data class UserRoleSnapshot(val roles: List<UserRole>, val revision: Long = 0) {
    fun encode(): ByteArray {
        val entries = JSONArray(roles.map { role ->
            role.validate()
            JSONObject().put("name", role.name).put("description", role.description)
        })
        val root = JSONObject().put("version", 1).put("roles", entries)
        if (revision > 0) root.put("revision", revision)
        return root.toString().encodeToByteArray().also { require(it.size <= MAX_BYTES) }
    }

    companion object {
        const val MAX_BYTES = 1024 * 1024

        fun read(source: InputStream): UserRoleSnapshot {
            val root = JSONObject(source.readBounded(MAX_BYTES).decodeToString(throwOnInvalidSequence = true))
            require(root.get("version") == 1)
            val revision = if (root.has("revision")) {
                when (val raw = root.get("revision")) {
                    is Int -> raw.toLong()
                    is Long -> raw
                    else -> error("Invalid saved role revision")
                }.also { require(it >= 0) }
            } else 0
            val entries = root.getJSONArray("roles")
            val roles = List(entries.length()) { index ->
                val entry = entries.getJSONObject(index)
                UserRole(entry.get("name") as String, entry.get("description") as String).also { it.validate() }
            }.distinct()
            return UserRoleSnapshot(roles, revision)
        }
    }
}

private fun UserRole.validate() {
    require(!isBlank && cleanConversationTitle(name) == name && description.length <= MAX_USER_PERSONA_LENGTH)
}

class SavedUserRoles(private val file: Path, private val restoredFolders: () -> List<Path> = { emptyList() }) {
    @Synchronized
    fun load(): List<UserRole> {
        val importedFiles = importedFiles()
        val local = read(file) ?: UserRoleSnapshot(emptyList())
        val latest = latest(local, importedFiles)
        // Once the primary file contains the latest snapshot, older copies can be discarded.
        if (latest == local || runCatching { write(file, latest) }.isSuccess) discardSnapshots(importedFiles)
        return latest.roles
    }

    @Synchronized
    fun save(role: UserRole, replacing: UserRole? = null): List<UserRole> = update { roles ->
        role.validate()
        if (replacing == null) {
            if (role in roles) roles else listOf(role) + roles
        } else {
            require(replacing in roles && (role == replacing || role !in roles))
            roles.map { if (it == replacing) role else it }
        }
    }

    @Synchronized
    fun remove(role: UserRole): List<UserRole> = update { it - role }

    // The caller publishes this directory together with the imported chats and cards.
    @Synchronized
    fun stageRestore(roles: List<UserRole>, staging: () -> Path): Boolean {
        if (roles.isEmpty()) return false
        val current = latest(read(file) ?: UserRoleSnapshot(emptyList()), importedFiles())
        val merged = (current.roles + roles).distinct()
        if (merged == current.roles) return false
        write(staging().resolve(file.fileName), UserRoleSnapshot(merged, Math.incrementExact(current.revision)))
        return true
    }

    private fun update(transform: (List<UserRole>) -> List<UserRole>): List<UserRole> {
        val importedFiles = importedFiles()
        val current = latest(read(file) ?: UserRoleSnapshot(emptyList()), importedFiles)
        val roles = transform(current.roles)
        if (roles != current.roles) {
            write(file, UserRoleSnapshot(roles, Math.incrementExact(current.revision)))
            discardSnapshots(importedFiles)
        }
        return roles
    }

    private fun importedFiles(): List<Path> = restoredFolders().map { it.resolve(file.fileName) }
        .filter { Files.exists(it, LinkOption.NOFOLLOW_LINKS) }

    private fun latest(local: UserRoleSnapshot, importedFiles: List<Path>): UserRoleSnapshot =
        importedFiles.asSequence().mapNotNull(::read).maxByOrNull(UserRoleSnapshot::revision)
            ?.takeIf { it.revision > local.revision } ?: local

    private fun read(from: Path): UserRoleSnapshot? {
        if (!Files.exists(from, LinkOption.NOFOLLOW_LINKS)) return null
        require(Files.isRegularFile(from, LinkOption.NOFOLLOW_LINKS))
        return Files.newInputStream(from).use(UserRoleSnapshot::read)
    }

    private fun discardSnapshots(snapshots: List<Path>) {
        snapshots.forEach { runCatching { Files.deleteIfExists(it) } }
    }

    private fun write(target: Path, snapshot: UserRoleSnapshot) {
        val bytes = snapshot.encode()
        Files.createDirectories(target.parent)
        val temporary = Files.createTempFile(target.parent, ".roles-", ".tmp")
        try {
            Files.write(temporary, bytes)
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            Files.deleteIfExists(temporary)
        }
    }
}
