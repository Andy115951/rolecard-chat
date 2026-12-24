package app.nicecard.tavern

import androidx.compose.runtime.saveable.SaverScope
import java.time.LocalDate
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class MobileHomeTest {
    private val story = Conversation("story", "Same fictional title", true, 10)
    private val newer = story.copy(id = "newer", updatedAt = 30)
    private val plain = story.copy(id = "plain", isPlain = true, isPng = false, updatedAt = 40)

    @Test
    fun promotesTheLastOpenedStoryOnlyOnceAndPreservesOtherChatsWithTheSameTitle() {
        val chats = listOf(plain, newer, story)
        val featured = homeCoverCandidate(chats, story.id, null, true)
        assertEquals(story, featured)
        assertEquals(listOf(plain, newer), homeListWithoutCover(chats, featured?.id))
        assertSame(chats, homeListWithoutCover(chats, null))
    }

    @Test
    fun searchHiddenCoversPlainChatsAndActiveRepliesUseTheOrdinaryList() {
        val chats = listOf(plain, story)
        assertNull(homeCoverCandidate(chats, story.id, null, false))
        assertNull(homeCoverCandidate(chats, plain.id, null, true))
        assertNull(homeCoverCandidate(chats, story.id, story.id, true))
        assertNull(homeCoverCandidate(chats, "no-longer-here", null, true))
        assertNull(homeCoverCandidate(emptyList(), null, null, true))
    }

    @Test
    fun neverReordersPinnedChatsOrPushesThemBelowAnUnpinnedCover() {
        val first = newer.copy(isPinned = true)
        val second = story.copy(isPinned = true)
        assertNull(homeCoverCandidate(listOf(first, story), story.id, null, true))
        assertNull(homeCoverCandidate(listOf(first, second), second.id, null, true))
        assertEquals(first, homeCoverCandidate(listOf(first, second), first.id, null, true))
    }

    @Test
    fun aGroupWithoutAPrimaryCardCanBeResumedButDoesNotInventACover() {
        val group = plain.copy(id = "group", replyRoundOrder = encodeReplyRoundOrder(listOf("sailor", "keeper")))
        val free = plain.copy(title = "Sailor · Keeper", updatedAt = 50L)
        assertEquals(group, recentCharacterChat(listOf(free, group, story), group.id))
        assertEquals(group, recentCharacterChat(listOf(free, group, story), free.id))
        assertNull(homeCoverCandidate(listOf(group, story), group.id, null, true))
        assertNull(recentCharacterChat(listOf(free, group.copy(isArchived = true)), group.id))
    }

    @Test
    fun recentlyChattedIgnoresPlainAndArchivedSessions() {
        val archived = newer.copy(isArchived = true)
        val chats = listOf(plain, story, archived)
        assertEquals(story, recentCharacterChat(chats, plain.id))
        assertEquals(story, recentCharacterChat(chats, archived.id))
        assertEquals(story, recentCharacterChat(listOf(newer, story), story.id))
        assertNull(recentCharacterChat(listOf(archived, plain), null))
    }

    @Test
    fun thumbnailsDoNotSplitASurrogatePair() {
        assertEquals("星", homeInitial("  星港"))
        assertEquals("🌒", homeInitial("🌒 Night"))
        assertEquals("", homeInitial(" "))
    }

    @Test
    fun gallerySearchCombinesNicknamesTagsFavoritesAndHistoryWithoutReorderingTheLibrary() {
        val first = LibraryCharacter(
            "a", "Beacon", listOf(story), true, CardFormat.Png, tags = listOf("Island", "Night"),
            speakerName = "Keeper", favorite = true,
        )
        val second = first.copy(id = "b", favorite = false, sources = listOf(newer))
        val third = first.copy(id = "c", sources = emptyList(), format = CardFormat.Json)
        val cards = listOf(first, third, second)
        assertEquals(cards, gallerySelection(cards, "", CharacterFilters(), false))
        assertEquals(listOf(second, first), gallerySelection(cards, "keeper", CharacterFilters(), true))
        val filters = CharacterFilters(favoritesOnly = true, tags = listOf("night", "Island"))
        assertEquals(listOf(first), gallerySelection(cards, "isl", filters, true))
        assertEquals(listOf(first, third), gallerySelection(cards, "keeper", filters, false))
        assertEquals(emptyList<Any>(), gallerySelection(cards, "unknown", filters, true))
    }

    @Test
    fun summaryReadsStayBoundedAndOverlapAcrossScrollBoundaries() {
        val chats = List(3200) { story.copy(id = it.toString()) }
        val start = homePreviewIds(chats, 0)
        val next = homePreviewIds(chats, 1)
        val middle = homePreviewIds(chats, 40)
        assertEquals((0..47).map(Int::toString), start)
        assertEquals(start, next.take(start.size))
        assertEquals(72, middle.size)
        assertEquals("3199", homePreviewIds(chats, 133).last())
        assertEquals(emptyList<String>(), homePreviewIds(emptyList(), 0))
    }

    @Test
    fun filterStateDistinguishesAllGroupsFromUngroupedAfterRecreation() {
        val scope = object : SaverScope {
            override fun canBeSaved(value: Any) = true
        }
        val original = HomeFilters()
        val draft = original.copy(ConversationSearchScope.Bookmarks, "", archived = true, drafts = true, reading = true)
        fun roundTrip(input: HomeFilters) = with(HomeFilters.Saver) { restore(checkNotNull(scope.save(input))) }
        assertEquals(0, original.count)
        assertEquals(5, draft.count)
        assertEquals(original, roundTrip(original))
        assertEquals(draft, roundTrip(draft))
        assertEquals("Island", roundTrip(draft.copy(group = "Island"))?.group)
    }

    @Test
    fun compactDatesUseCalendarDaysAcrossTheYearBoundary() {
        val today = LocalDate.of(2026, 1, 1)
        fun label(date: LocalDate) = homeDateLabel(date, today, Locale.US, "09:38", "Yesterday")
        assertEquals("09:38", label(today))
        assertEquals("Yesterday", label(today.minusDays(1)))
        assertEquals("Tue", label(today.minusDays(2)))
        assertEquals("2025/12/25", label(today.minusDays(7)))
    }
}
