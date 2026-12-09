package app.nicecard.tavern

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import app.nicecard.tavern.ui.style
import org.junit.Assert.assertEquals
import org.junit.Test

class ChatReadingPreferencesTest {
    @Test
    fun eachReadingPreferenceRoundTripsAndUnknownValuesFallBackIndependently() {
        for (size in ChatTextSize.entries) {
            for (spacing in ChatLineSpacing.entries) {
                val saved = ChatReadingPreferences(size, spacing)
                assertEquals(saved, ChatReadingPreferences.decode(saved.encode()))
            }
        }
        assertEquals(ChatReadingPreferences(), ChatReadingPreferences.decode(null))
        assertEquals(ChatReadingPreferences(spacing = ChatLineSpacing.Roomy), ChatReadingPreferences.decode("Unknown:Roomy"))
        assertEquals(ChatReadingPreferences(size = ChatTextSize.Large), ChatReadingPreferences.decode("Large:Unknown"))
    }

    @Test
    fun readingPreferencesScaleTextAndSpacingWithoutChangingFormatting() {
        val base = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontFamily = FontFamily.Monospace)
        assertEquals(base, ChatReadingPreferences().style(base))

        val larger = ChatReadingPreferences(ChatTextSize.ExtraLarge, ChatLineSpacing.Roomy).style(base)
        assertEquals(20f, larger.fontSize.value, 0.01f)
        assertEquals(36f, larger.lineHeight.value, 0.01f)
        assertEquals(FontFamily.Monospace, larger.fontFamily)

        val spaced = ChatReadingPreferences(spacing = ChatLineSpacing.Roomy).style(base)
        assertEquals(base.fontSize, spaced.fontSize)
        assertEquals(28.8f, spaced.lineHeight.value, 0.01f)
    }
}
