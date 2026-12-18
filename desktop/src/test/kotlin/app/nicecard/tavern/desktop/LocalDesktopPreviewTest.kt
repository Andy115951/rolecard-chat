package app.nicecard.tavern.desktop

import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LocalDesktopPreviewTest {
    @get:Rule val folder = TemporaryFolder()

    @Test
    fun reusesThePreviewProfileAndPreventsTwoWriters() {
        val installed = folder.newFolder("installed").toPath()
        val root = folder.root.toPath().resolve("preview")
        val arguments = arrayOf("--local-preview", root.toString())
        val first = requireNotNull(LocalDesktopPreview.fromArguments(arguments, installed))
        val other = requireNotNull(LocalDesktopPreview.fromArguments(arguments, installed))
        val separate = requireNotNull(LocalDesktopPreview.fromArguments(
            arrayOf("--local-preview", folder.root.toPath().resolve("another-preview").toString()), installed,
        ))

        assertEquals(root.toRealPath().resolve("conversations"), first.library)
        assertEquals(first.keychainService, other.keychainService)
        assertNotEquals(DESKTOP_KEYCHAIN_SERVICE, first.keychainService)
        assertNotEquals(separate.keychainService, first.keychainService)
        assertNull(LocalDesktopPreview.fromArguments(emptyArray(), installed))
        assertTrue(first.run { assertFalse(other.run { error("The preview lock allowed a second writer.") }) })
        assertTrue(other.run {})
    }

    @Test
    fun rejectsPreviewPathsThatPointToTheInstalledLibrary() {
        val installed = folder.newFolder("installed").toPath()
        val child = installed.resolve("preview")
        assertThrows(IllegalArgumentException::class.java) {
            LocalDesktopPreview.fromArguments(arrayOf("--local-preview", child.toString()), installed)
        }
        assertFalse(Files.exists(child))

        val alias = Files.createSymbolicLink(folder.root.toPath().resolve("alias"), installed)
        assertThrows(IllegalArgumentException::class.java) {
            LocalDesktopPreview.fromArguments(arrayOf("--local-preview", alias.toString()), installed)
        }

        val preview = folder.newFolder("preview").toPath()
        Files.createSymbolicLink(preview.resolve("conversations"), installed)
        assertThrows(IllegalArgumentException::class.java) {
            LocalDesktopPreview.fromArguments(arrayOf("--local-preview", preview.toString()), installed)
        }
    }
}
