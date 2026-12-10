package app.nicecard.tavern.desktop

import java.nio.channels.FileChannel
import java.nio.channels.OverlappingFileLockException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.security.MessageDigest
import java.util.HexFormat

internal class LocalDesktopPreview private constructor(
    private val directory: Path,
    val library: Path,
    val keychainService: String,
) {
    fun run(launch: () -> Unit): Boolean = FileChannel.open(
        directory.resolve("preview.lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS,
    ).use { channel ->
        val lock = try {
            channel.tryLock()
        } catch (_: OverlappingFileLockException) {
            null
        } ?: return@use false
        lock.use { launch() }
        true
    }

    companion object {
        fun fromArguments(arguments: Array<String>, installedLibrary: Path): LocalDesktopPreview? {
            val option = arguments.indexOf("--local-preview")
            val argument = if (option < 0) {
                val profileFile = System.getProperty("rolecard.localPreviewFile") ?: return null
                Files.readString(Path.of(profileFile))
            } else {
                arguments.getOrNull(option + 1)
            }
            require(!argument.isNullOrBlank()) { "Provide a path for --local-preview." }
            val requested = Path.of(argument).normalize()
            require(requested.isAbsolute) { "The local preview directory must be an absolute path." }

            val installed = installedLibrary.realLocation()
            val destination = requested.realLocation()
            val locationError = "Use a local preview directory separate from the installed app’s library."
            require(!destination.startsWith(installed) && !installed.startsWith(destination)) { locationError }
            val directory = Files.createDirectories(destination).toRealPath()
            val library = directory.resolve("conversations")
            require(!directory.startsWith(installed) && !installed.startsWith(directory) && !Files.isSymbolicLink(library)) {
                locationError
            }
            val digest = MessageDigest.getInstance("SHA-256").digest(directory.toString().encodeToByteArray())
            val keychainService = "$DESKTOP_KEYCHAIN_SERVICE.preview.${HexFormat.of().formatHex(digest)}"
            return LocalDesktopPreview(directory, library, keychainService)
        }

        private fun Path.realLocation(): Path = try {
            toRealPath()
        } catch (missing: NoSuchFileException) {
            val existingParent = parent ?: throw missing
            existingParent.realLocation().resolve(fileName)
        }
    }
}
