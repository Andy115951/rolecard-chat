package app.nicecard.tavern

import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.FileTime

internal fun writeAtomically(target: Path, bytes: ByteArray, newerThan: FileTime? = null) {
    Files.createDirectories(target.parent)
    val temporary = Files.createTempFile(target.parent, ".saving-", ".tmp")
    try {
        Files.write(temporary, bytes)
        if (newerThan != null && Files.getLastModifiedTime(temporary) <= newerThan) {
            // Preserve write order even when the device clock moves backwards.
            Files.setLastModifiedTime(temporary, FileTime.fromMillis(newerThan.toMillis() + 1))
        }
        try {
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING)
        }
    } finally {
        Files.deleteIfExists(temporary)
    }
}
