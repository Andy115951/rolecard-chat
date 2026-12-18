package app.nicecard.tavern

import org.junit.Assert.assertEquals
import org.junit.Test

class ChatTokenUsageTest {
    @Test
    fun recordsOnlyReportedFieldsAndKeepsTheLatestModelAcrossReloads() {
        val first = ReplyUsageRecord("fictional-model-a", TokenUsage(input = 20, output = 0, total = 20))
        val second = ReplyUsageRecord("fictional-model-b", TokenUsage(output = 12))
        val third = ReplyUsageRecord("fictional-model-b", null)

        val recorded = ChatTokenUsage.decode(null).record(first).record(second).record(third)
        val reloaded = ChatTokenUsage.decode(recorded.encode())
        assertEquals(ChatTokenUsage(3, 2, TokenUsage(20, 12, 20), third), reloaded)
        assertEquals(ChatTokenUsage(), ChatTokenUsage.decode("not a record"))
    }
}
