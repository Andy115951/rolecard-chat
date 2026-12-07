package app.nicecard.tavern

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream

class CustomHistoryTest {
    @get:Rule val temporary = TemporaryFolder()
    @Test
    fun preservesCustomHistoryInStoredSettingsPresetsAndChatBackups() {
        val custom = HistoryLength.Custom(36_200)
        val settings = GenerationSettings(historyLength = custom)
        assertEquals("custom:36200", custom.storedId)
        assertEquals(settings, readGenerationSettings(settings.toJson()))
        assertEquals(HistoryLength.Short, HistoryLength.fromId("short"))
        assertEquals(HistoryLength.Standard, HistoryLength.fromId("standard"))
        assertEquals(HistoryLength.Extended, HistoryLength.fromId("extended"))
        assertEquals(HistoryLength.Standard, HistoryLength.fromId("custom:999"))
        assertEquals(HistoryLength.Standard, HistoryLength.fromId("custom:256001"))
        assertEquals(HistoryLength.Standard, HistoryLength.fromId("custom:invalid"))

        val source = ChatBackup(null, listOf(ChatTurn("user", "Where is the fictional garden?")), generationSettings = settings)
        val output = ByteArrayOutputStream()
        ChatBackups.write(output, source)
        assertEquals(settings, ChatBackups.read(output.toByteArray().inputStream()).generationSettings)
        val preset = GenerationPreset("Fictional garden", settings)
        val presetFile = temporary.root.toPath().resolve("presets.json")
        SavedGenerationPresets(presetFile).save(preset)
        assertEquals(listOf(preset), SavedGenerationPresets(presetFile).load())
    }

    @Test
    fun previewReportsTheActualTrimmedWindowAndKeepsTheLatestMessageWhole() {
        val limit = HistoryLength.Custom(1_000)
        val prompt = ChatPrompt(null, "", null, "", "", limit, "")
        val oldest = ChatTurn("user", "An old fictional note.")
        val excluded = ChatTurn("assistant", "A private fixture line.", excludedFromContext = true)
        val earlier = ChatTurn("assistant", "Fictional beginning " + "x".repeat(1_400) + " and a useful ending.")
        val latest = ChatTurn("user", "Tell me more.")
        val history = listOf(oldest, excluded, earlier, latest)
        val preview = prompt.preview(history, "", action = ChatPreviewAction.Retry)

        assertEquals(ChatHistoryWindow(1_000, 1, 1, shortenedOldest = true, latestExceedsLimit = false), preview.history)
        assertEquals(prompt.request(history), preview.messages)
        assertEquals(latest, preview.messages.last())
        assertTrue(preview.messages.first().content.endsWith(" and a useful ending."))
        assertFalse(preview.messages.first().content.contains("Fictional beginning"))

        val draft = "The fictional account starts here. " + "y".repeat(1_100) + " That is all."
        val added = prompt.preview(history, draft, action = ChatPreviewAction.Send)
        assertEquals(ChatHistoryWindow(1_000, 3, 1, shortenedOldest = false, latestExceedsLimit = true), added.history)
        assertEquals(listOf(ChatTurn("user", draft)), added.messages)
    }

    @Test
    fun regeneratingDoesNotCountTheReplyBeingReplacedAsAnOmittedMessage() {
        val prompt = ChatPrompt(null, "", null, "", "", HistoryLength.Custom(1_000), "")
        val pending = listOf(
            ChatTurn("user", "Where was the fictional statue?"),
            ChatTurn("assistant", "A reply to replace. " + "z".repeat(1_400)),
        )
        val regenerated = prompt.preview(pending, "", action = ChatPreviewAction.Regenerate)
        assertEquals(ChatHistoryWindow(1_000, 0, 0, shortenedOldest = false, latestExceedsLimit = false), regenerated.history)
        assertEquals(listOf(pending.first()), regenerated.messages)
    }
}
