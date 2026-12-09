package app.nicecard.tavern.desktop

import app.nicecard.tavern.ChatLineSpacing
import app.nicecard.tavern.ChatReadingPreferences
import app.nicecard.tavern.ChatTextSize
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DesktopReadingPreferencesTest {
    @get:Rule val folder = TemporaryFolder()

    @Test
    fun aNewStorageInstanceLoadsTheSavedReadingPreferences() {
        val root = folder.root.toPath().resolve("library")
        val initial = DesktopStorage(root)
        assertEquals(ChatReadingPreferences(), initial.loadReadingPreferences())

        val settings = ChatReadingPreferences(ChatTextSize.ExtraLarge, ChatLineSpacing.Roomy)
        initial.saveReadingPreferences(settings)
        assertEquals(settings, DesktopStorage(root).loadReadingPreferences())
    }
}
