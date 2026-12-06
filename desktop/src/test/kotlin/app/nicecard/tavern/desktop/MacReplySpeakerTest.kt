package app.nicecard.tavern.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class MacReplySpeakerTest {
    @Test
    fun stripsTheCommandDelimitersBeforePassingChatTextToSay() {
        val plain = plainMacSpeech("The narrator added [[slnc 200]] to the fictional script.")
        assertFalse(plain.contains("[["))
        assertFalse(plain.contains("]]"))
        assertEquals("The narrator added [ [slnc 200] ] to the fictional script.", plain)
    }
}
