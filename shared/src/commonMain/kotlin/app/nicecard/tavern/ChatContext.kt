package app.nicecard.tavern

import kotlin.random.Random

data class CharacterCard(
    val name: String,
    val greetings: List<String>,
    val description: String,
    val personality: String,
    val scenario: String,
    val examples: String,
    val systemPrompt: String,
    val postHistory: String,
    val lore: List<LoreEntry>,
    val scanDepth: Int,
    val hasUnsupportedFeatures: Boolean,
    val chatName: String = name,
    val recursiveLore: Boolean = false,
    val opening: String = "",
    val alternateGreetings: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val creator: String = "",
    val characterVersion: String = "",
    val creatorNotes: String = "",
    val localizedCreatorNotes: Map<String, String> = emptyMap(),
    val note: CharacterNote? = null,
    val embeddedLore: List<EmbeddedLoreEntry> = emptyList(),
    val canAddEmbeddedLore: Boolean = true,
    val canEditEmbeddedLoreSettings: Boolean = true,
    val groupOnlyGreetings: List<String> = emptyList(),
    val loreTokenBudget: Int = 0,
) {
    val details: CharacterDetails
        get() = CharacterDetails(
            name, description, opening, personality, scenario, examples,
            systemPrompt.takeIf(String::isNotEmpty), postHistory.takeIf(String::isNotEmpty), note,
            tags = tags.takeIf { it.isNotEmpty() },
        )

    fun creatorNotesFor(language: String): String =
        localizedCreatorNotes[language.lowercase()]
            ?: localizedCreatorNotes["en"]
            ?: creatorNotes.takeIf(String::isNotBlank)
            ?: localizedCreatorNotes.values.firstOrNull().orEmpty()
}

data class EmbeddedLoreEntry(
    val index: Int,
    val title: String,
    val keywords: List<String>,
    val content: String,
    val enabled: Boolean,
    val alwaysOn: Boolean,
    val skipped: Boolean,
    val rules: WorldInfoEntryRules,
    val keyFormat: LoreKeyFormat = LoreKeyFormat.Literal,
) {
    val secondaryKeywords: List<String> get() = rules.matching.secondaryKeywords
}

data class WorldInfoEntryRules(
    val position: LorePosition? = LorePosition.BeforeCharacter,
    val matchSources: Set<LoreSource> = emptySet(),
    val generationTriggers: Set<String> = emptySet(),
    val matching: WorldInfoMatching = WorldInfoMatching(),
    val excludeRecursion: Boolean = false,
    val preventRecursion: Boolean = false,
    val recursionDelayLevel: Int = 0,
    val activationDelay: Int = 0,
    val inclusion: LoreInclusion = LoreInclusion(),
    val insertionOrder: Int? = null,
    val chance: LoreActivationChance = LoreActivationChance(),
    val timing: LoreTiming = LoreTiming(),
    val ignoreBudget: Boolean = false,
    val speakerFilter: LoreSpeakerFilter = LoreSpeakerFilter(),
)

data class LoreTiming(val sticky: Int = 0, val cooldown: Int = 0) {
    val isTimed: Boolean get() = sticky > 0 || cooldown > 0
}

data class LoreReplyActivation(val key: String, val afterReply: Boolean = false)

data class LoreActivationChance(val enabled: Boolean = true, val percent: Double = 100.0) {
    val effectivePercent: Double get() = if (enabled) percent else 100.0
}

data class LoreInclusion(
    val groups: List<String> = emptyList(),
    val priority: Boolean = false,
    val weight: Int = 100,
    val scoreKeys: Boolean = false,
)

fun parseLoreGroups(value: String): List<String> =
    value.splitToSequence(',').map(String::trim).filter(String::isNotEmpty).distinct().toList()

data class WorldInfoMatching(
    val caseSensitive: Boolean = false,
    val wholeWords: Boolean = false,
    val scanDepth: Int? = null,
    val secondaryKeywords: List<String> = emptyList(),
    val secondaryRule: LoreSecondaryRule = LoreSecondaryRule.Any,
)

data class CharacterDetails(
    val name: String,
    val description: String,
    val opening: String,
    // An omitted field leaves the imported value in place during edits.
    val personality: String? = null,
    val scenario: String? = null,
    val examples: String? = null,
    val systemPrompt: String? = null,
    val postHistory: String? = null,
    val note: CharacterNote? = null,
    val tags: List<String>? = null,
)

data class CharacterNote(val content: String, val depth: Int = DEFAULT_DEPTH, val role: LoreRole = LoreRole.System) {
    companion object {
        const val DEFAULT_DEPTH = 4
        const val MAX_DEPTH = 10_000
    }
}

data class LoreEntry(
    val keywords: List<String>,
    val secondary: List<String>,
    val content: String,
    val alwaysOn: Boolean,
    val caseSensitive: Boolean,
    val order: Int,
    val position: LorePosition,
    val scanDepth: Int? = null,
    val matchWholeWords: Boolean = false,
    val secondaryRule: LoreSecondaryRule = LoreSecondaryRule.Any,
    val excludeRecursion: Boolean = false,
    val preventRecursion: Boolean = false,
    val matchSources: Set<LoreSource> = emptySet(),
    val generationTriggers: Set<String> = emptySet(),
    val title: String = "",
    val recursionDelayLevel: Int = 0,
    val keyFormat: LoreKeyFormat = LoreKeyFormat.Literal,
    val activationDelay: Int = 0,
    val inclusion: LoreInclusion = LoreInclusion(),
    val activationPercent: Double = 100.0,
    val timing: LoreTiming = LoreTiming(),
    val timingKey: String? = null,
    val ignoreBudget: Boolean = false,
    val budgetPriority: Int? = null,
    val speakerFilter: LoreSpeakerFilter = LoreSpeakerFilter(),
    val sourceEntryId: String? = null,
)

enum class LoreActivation { Always, Keyword, Recursive, Sticky }

enum class LoreTrialExclusion {
    Disabled, NoKeyword, Secondary, MatcherUnavailable, ActivationDelay, Speaker, Generation, AuthorNote,
    Cooldown, Recursion, Group, Chance, Budget, Placement,
}

sealed interface LoreTrialEditTarget {
    data class Book(val attachedName: String?, val entryId: String) : LoreTrialEditTarget
    data class Embedded(val index: Int) : LoreTrialEditTarget
}

data class LoreTrialEntry(
    val title: String,
    val fromCard: Boolean,
    val bookName: String?,
    val activation: LoreActivation?,
    val exclusion: LoreTrialExclusion?,
    val editTarget: LoreTrialEditTarget? = null,
    val matchedKey: String? = null,
)

data class IncludedLore(val title: String, val fromCard: Boolean, val activation: LoreActivation, val bookName: String? = null)

sealed interface LorePosition {
    data object BeforeCharacter : LorePosition
    data object AfterCharacter : LorePosition
    data object BeforeExamples : LorePosition
    data object AfterExamples : LorePosition
    data object BeforeAuthorNote : LorePosition
    data object AfterAuthorNote : LorePosition
    data class Outlet(val name: String) : LorePosition {
        val validName: Boolean
            get() = name.isNotBlank() && name.length <= MAX_NAME_LENGTH &&
                name.none { it == '{' || it == '}' || it.isISOControl() }

        companion object {
            const val MAX_NAME_LENGTH = 80
        }
    }

    data class InChat(val depth: Int, val role: LoreRole) : LorePosition
}

enum class LoreRole(val wireRole: String) { System("system"), User("user"), Assistant("assistant") }

enum class LoreSecondaryRule { Any, NotAll, None, All }

enum class LoreSource { Persona, Description, Personality, DepthNote, Scenario, CreatorNotes }

enum class ChatGeneration(val loreTrigger: String) { Normal("normal"), Continue("continue"), Regenerate("regenerate") }

data class LoreBook(
    val entries: List<LoreEntry>,
    val scanDepth: Int,
    val recursive: Boolean,
    val tokenBudget: Int = 0,
)

data class NamedLoreBook(val name: String, val lore: LoreBook)

data class ChatTurn(
    val role: String,
    val content: String,
    val speakerName: String? = null,
    val bookmarked: Boolean = false,
    val replyCharacterId: String? = null,
    val images: List<ChatImage> = emptyList(),
    val excludedFromContext: Boolean = false,
    val loreActivations: List<LoreReplyActivation> = emptyList(),
    val chapter: ChatChapter? = null,
) {
    val includedInModelHistory: Boolean
        get() = !excludedFromContext && !(role == "assistant" && content.isBlank() && images.isNotEmpty())
}

data class RecentReplySpeaker(val id: String, val name: String, val sample: String)

/** The visible transcript, newest first, supplies one choice per set of saved character settings. */
fun recentReplySpeakers(newestFirst: Sequence<ChatTurn>): List<RecentReplySpeaker> = newestFirst
    .filter { it.role == "assistant" && it.replyCharacterId != null && it.speakerName != null }
    .distinctBy(ChatTurn::replyCharacterId)
    .map { turn ->
        val sample = turn.content.trimStart().lineSequence().first().take(120)
        RecentReplySpeaker(requireNotNull(turn.replyCharacterId), requireNotNull(turn.speakerName), sample)
    }
    .toList()

fun historicalSpeakerNames(newestFirst: List<ChatTurn>, knownCards: List<CharacterCard>): List<String> {
    val covered = knownCards.flatMap { listOf(it.name, it.chatName) }.mapTo(mutableSetOf(), ::speakerNameKey)
    val namedReplies = newestFirst.filter { it.role == "assistant" && !it.speakerName.isNullOrBlank() }
    namedReplies.filter { it.replyCharacterId != null }
        .mapTo(covered) { speakerNameKey(requireNotNull(it.speakerName)) }
    return namedReplies.map { requireNotNull(it.speakerName).trim() }
        .filter { covered.add(speakerNameKey(it)) }
}

fun speakerNameKey(name: String): String = name.trim().lowercase()

const val DEFAULT_USER_NAME = "User"

private val outletMacro = Regex("""\{\{[ \t]*outlet[ \t]*::([^{}\r\n]*)\}\}""", RegexOption.IGNORE_CASE)
private const val LORE_POSITION_CHARACTER_LIMIT = 6_000
private val originalPromptMacro = Regex("""\{\{[ \t]*original[ \t]*\}\}""", RegexOption.IGNORE_CASE)
private const val DEFAULT_ROLEPLAY_PROMPT = "Roleplay as {{char}}. Stay in character and respond to the latest message."

private class LoreMatch(
    val entry: LoreEntry,
    val source: LoreBookSource,
    val indexInBook: Int,
    val sticky: Boolean,
    private val context: LoreScan,
) {
    var recursive = false

    fun included(): IncludedLore {
        val activation = when {
            sticky -> LoreActivation.Sticky
            recursive -> LoreActivation.Recursive
            entry.alwaysOn -> LoreActivation.Always
            else -> LoreActivation.Keyword
        }
        return IncludedLore(entry.displayLoreTitle(), source.fromCard, activation, source.name)
    }

    private var incomplete = false
    var matchedKey: String? = null
        private set
    private val unmatchedPrimary = entry.keywords.map(::primaryMatcher).toMutableList()
    private var primaryFound = false
    private val unmatchedSecondary = entry.secondary.map(::keyMatcher).toMutableList()
    private val grouped = entry.inclusion.groups.isNotEmpty()
    val score: Int
        get() = entry.keywords.size - unmatchedPrimary.size + when (entry.secondaryRule) {
            LoreSecondaryRule.Any -> entry.secondary.size - unmatchedSecondary.size
            LoreSecondaryRule.All -> if (unmatchedSecondary.isEmpty()) entry.secondary.size else 0
            LoreSecondaryRule.NotAll, LoreSecondaryRule.None -> 0
        }

    val active: Boolean
        get() = sticky || entry.alwaysOn || !incomplete && primaryFound && secondaryMatches()

    fun unmatchedReason(): LoreTrialExclusion = when {
        incomplete -> LoreTrialExclusion.MatcherUnavailable
        !entry.alwaysOn && !primaryFound -> LoreTrialExclusion.NoKeyword
        !entry.alwaysOn && !secondaryMatches() -> LoreTrialExclusion.Secondary
        else -> LoreTrialExclusion.Recursion
    }

    // Record the first key the normal scan actually matched. Never re-run patterns just for the report.
    private fun primaryMatcher(key: String): (String) -> Boolean {
        val matches = keyMatcher(key)
        if (context.trial == null) return matches
        return { text ->
            val found = matches(text)
            if (found && matchedKey == null) matchedKey = key
            found
        }
    }

    private fun keyMatcher(key: String): (String) -> Boolean {
        val pattern = entry.keyFormat.regexSource(key, entry.caseSensitive)
        if (pattern == null) {
            val literal = context.resolve(key)
            return { text -> containsLoreKey(text, literal, entry.caseSensitive, entry.matchWholeWords) }
        }
        val regex = context.compile(pattern)
        if (regex == null) {
            incomplete = true
            return { false }
        }
        return { text ->
            context.find(regex, text) ?: run {
                incomplete = true
                false
            }
        }
    }

    private fun secondaryMatches(): Boolean {
        if (entry.secondary.isEmpty()) return true
        return when (entry.secondaryRule) {
            LoreSecondaryRule.Any -> unmatchedSecondary.size < entry.secondary.size
            LoreSecondaryRule.NotAll -> unmatchedSecondary.isNotEmpty()
            LoreSecondaryRule.None -> unmatchedSecondary.size == entry.secondary.size
            LoreSecondaryRule.All -> unmatchedSecondary.isEmpty()
        }
    }

    fun scan(text: String) {
        if (entry.alwaysOn && !grouped || incomplete || text.isEmpty()) return
        if (grouped) {
            unmatchedPrimary.removeAll { it(text) }
            primaryFound = unmatchedPrimary.size < entry.keywords.size
        } else {
            primaryFound = primaryFound || unmatchedPrimary.any { it(text) }
        }
        unmatchedSecondary.removeAll { it(text) }
    }
}

private fun LoreEntry.displayLoreTitle(): String = cleanConversationTitle(title).ifBlank {
    keywords.firstOrNull()?.let(::cleanConversationTitle).orEmpty()
}

private class LoreTrialScan(private val primaryBookName: String?) {
    private val results: MutableMap<Pair<LoreBookSource, Int>, LoreTrialEntry> = linkedMapOf()

    private fun sourceName(source: LoreBookSource) = source.name ?: primaryBookName.takeUnless { source.fromCard }

    private fun editTarget(entry: LoreEntry, source: LoreBookSource): LoreTrialEditTarget? {
        val id = entry.sourceEntryId ?: return null
        return if (source.fromCard) id.toIntOrNull()?.let { LoreTrialEditTarget.Embedded(it) }
        else LoreTrialEditTarget.Book(source.name, id)
    }

    private fun excludedEntry(entry: LoreEntry, source: LoreBookSource, reason: LoreTrialExclusion) =
        LoreTrialEntry(entry.displayLoreTitle(), source.fromCard, sourceName(source), null, reason, editTarget(entry, source))

    fun reject(entry: LoreEntry, source: LoreBookSource, index: Int, reason: LoreTrialExclusion) {
        results[source to index] = excludedEntry(entry, source, reason)
    }

    fun reject(match: LoreMatch, reason: LoreTrialExclusion) =
        reject(match.entry, match.source, match.indexInBook, reason)

    fun finishUnmatched(matches: List<LoreMatch>) {
        for (match in matches) {
            results.getOrPut(match.source to match.indexInBook) {
                excludedEntry(match.entry, match.source, match.unmatchedReason())
            }
        }
    }

    fun include(match: LoreMatch) {
        val included = match.included()
        results[match.source to match.indexInBook] = LoreTrialEntry(
            included.title, included.fromCard, sourceName(match.source), included.activation, null,
            editTarget(match.entry, match.source), matchedKey = match.matchedKey,
        )
    }

    fun entries(): List<LoreTrialEntry> = results.values.toList()
}

private fun containsLoreKey(text: String, key: String, caseSensitive: Boolean, wholeWords: Boolean): Boolean {
    if (key.isEmpty()) return false
    if (!wholeWords || key.any(Char::isWhitespace)) return text.contains(key, ignoreCase = !caseSensitive)
    var start = text.indexOf(key, ignoreCase = !caseSensitive)
    while (start >= 0) {
        if (!text.getOrNull(start - 1).isLoreWordCharacter() && !text.getOrNull(start + key.length).isLoreWordCharacter()) {
            return true
        }
        start = text.indexOf(key, startIndex = start + 1, ignoreCase = !caseSensitive)
    }
    return false
}

// SillyTavern treats ASCII letters, digits and underscores as word characters here.
private fun Char?.isLoreWordCharacter(): Boolean = this != null &&
    (this in 'A'..'Z' || this in 'a'..'z' || this in '0'..'9' || this == '_')

private class LoreScan(
    private val history: List<ChatTurn>,
    fullHistory: List<ChatTurn>,
    val messageCount: Int,
    private val card: CharacterCard?,
    private val macros: CardMacros,
    val generation: ChatGeneration,
    val authorNoteActive: Boolean,
    val trial: LoreTrialScan?,
) {
    var skippedByBudget = 0
        private set

    fun matchesSpeaker(entry: LoreEntry): Boolean = entry.speakerFilter.allows(card)

    fun fitsBudget(match: LoreMatch): Boolean {
        val budget = match.source.budget
        if (budget == null || match.entry.ignoreBudget) return true
        val included = budget.include(resolve(match.entry.content.trim()).trim())
        if (!included) skippedByBudget++
        return included
    }
    private val historyByDepth = mutableMapOf<Int, String>()
    private val sources = mutableMapOf<LoreSource, String>()
    private val patterns = mutableMapOf<LoreRegexSource, LoreRegex?>()
    private var regexBudget = 40_000_000
    private val requestSeed by lazy {
        history.takeLast(4).fold(messageCount * 31 + generation.ordinal) { hash, turn ->
            hash * 31 + turn.content.hashCode()
        }
    }

    private val lastActivations by lazy {
        buildMap<String, Int> {
            var messagesBefore = 0
            for (turn in fullHistory) {
                if (!turn.includedInModelHistory) continue
                for (effect in turn.loreActivations) {
                    put(effect.key, messagesBefore + if (effect.afterReply) 1 else 0)
                }
                messagesBefore++
            }
        }
    }

    fun timingOf(entry: LoreEntry): ActiveLoreTiming? {
        val start = entry.timingKey?.let { lastActivations[it] } ?: return null
        val elapsed = messageCount - start
        return when {
            elapsed >= 0 && entry.timing.sticky > 0 && elapsed <= entry.timing.sticky -> ActiveLoreTiming.Sticky
            elapsed > entry.timing.sticky && elapsed <= entry.timing.sticky.toLong() + entry.timing.cooldown ->
                ActiveLoreTiming.Cooldown
            else -> null
        }
    }

    fun groupRoll(group: String, totalWeight: Long): Long =
        Random(requestSeed xor group.hashCode()).nextLong(totalWeight)

    fun passesChance(match: LoreMatch): Boolean {
        val percent = match.entry.activationPercent
        if (match.sticky || percent == 100.0) return true
        if (percent == 0.0) return false

        val entrySalt = match.indexInBook.toLong() * 2 + match.source.chanceSalt
        val seed = (requestSeed.toLong() shl 32) xor entrySalt
        return Random(seed).nextDouble(100.0) < percent
    }

    fun resolve(text: String): String = macros.render(text, LORE_SCAN_CHARACTER_LIMIT)
    fun compile(source: LoreRegexSource): LoreRegex? {
        if (source !in patterns) patterns[source] = source.compile(macros)
        return patterns[source]
    }

    fun find(regex: LoreRegex, text: String): Boolean? {
        // Bound the combined work across all books and recursive passes.
        val cost = text.length * regex.size
        if (cost > regexBudget) return null
        regexBudget -= cost
        return regex.findsMatchIn(text)
    }

    fun messages(depth: Int): String = historyByDepth.getOrPut(depth) {
        history.takeLast(depth).joinToString("\n") { it.content }.takeLast(LORE_SCAN_CHARACTER_LIMIT)
    }

    fun source(source: LoreSource): String = sources.getOrPut(source) {
        when (source) {
            LoreSource.Persona -> macros.field("persona", LORE_SCAN_CHARACTER_LIMIT)
            LoreSource.Description -> macros.field("description", LORE_SCAN_CHARACTER_LIMIT)
            LoreSource.Personality -> macros.field("personality", LORE_SCAN_CHARACTER_LIMIT)
            LoreSource.Scenario -> macros.field("scenario", LORE_SCAN_CHARACTER_LIMIT)
            LoreSource.DepthNote -> resolve(card?.note?.content.orEmpty())
            LoreSource.CreatorNotes -> resolve(card?.creatorNotes.orEmpty())
        }
    }
}

private class LoreBudget(private var remaining: Int) {
    fun include(content: String): Boolean {
        // Model tokenizers vary. Count ASCII at roughly four characters per token and
        // non-ASCII more conservatively, so short CJK text also uses the budget.
        val ascii = content.count { it.code <= 127 }
        val estimatedTokens = (ascii + 3) / 4 + content.length - ascii
        if (estimatedTokens > remaining) return false
        remaining -= estimatedTokens
        return true
    }
}

private enum class ActiveLoreTiming { Sticky, Cooldown }

private class LoreBookSource(book: LoreBook, val fromCard: Boolean, val name: String?) {
    val budget = book.tokenBudget.takeIf { it > 0 }?.let(::LoreBudget)
    val chanceSalt: Long = name?.let { (it.hashCode().toLong() and 0xffffffffL) shl 16 }
        ?: if (fromCard) 1L else 0L
}

private fun LoreBook.scan(context: LoreScan, fromCard: Boolean, name: String? = null): LoreBookScan {
    val source = LoreBookSource(this, fromCard, name)
    val matches = entries.mapIndexedNotNull { index, entry ->
        if (entry.content.isBlank()) return@mapIndexedNotNull null
        val blocked = when {
            entry.activationDelay > context.messageCount -> LoreTrialExclusion.ActivationDelay
            !context.matchesSpeaker(entry) -> LoreTrialExclusion.Speaker
            entry.generationTriggers.isNotEmpty() && context.generation.loreTrigger !in entry.generationTriggers ->
                LoreTrialExclusion.Generation
            !context.authorNoteActive &&
                (entry.position == LorePosition.BeforeAuthorNote || entry.position == LorePosition.AfterAuthorNote) ->
                LoreTrialExclusion.AuthorNote
            else -> null
        }
        if (blocked != null) {
            context.trial?.reject(entry, source, index, blocked)
            return@mapIndexedNotNull null
        }
        val timing = context.timingOf(entry)
        if (timing == ActiveLoreTiming.Cooldown) {
            context.trial?.reject(entry, source, index, LoreTrialExclusion.Cooldown)
            return@mapIndexedNotNull null
        }
        val depth = entry.scanDepth ?: scanDepth
        LoreMatch(entry, source, index, timing == ActiveLoreTiming.Sticky, context).apply {
            if (!sticky && depth > 0 && (!entry.alwaysOn || entry.inclusion.groups.isNotEmpty())) {
                scan(context.messages(depth))
                entry.matchSources.forEach { scan(context.source(it)) }
            }
        }
    }
    return LoreBookScan(source, matches, recursive)
}

private class LoreBookScan(private val source: LoreBookSource, val matches: List<LoreMatch>, recursive: Boolean) {
    val initial = matches.filter { (it.sticky || it.entry.recursionDelayLevel == 0) && it.active }
    private val pending = if (recursive) {
        val initialMatches = initial.toSet()
        matches.filter { it !in initialMatches && !it.entry.excludeRecursion }.toMutableList()
    } else mutableListOf()
    private val levels = pending.map { it.entry.recursionDelayLevel }.filter { it > 0 }.distinct().sorted().iterator()
    private var level = if (levels.hasNext()) levels.next() else 0
    val canRecurse: Boolean get() = pending.isNotEmpty()

    fun recurse(activated: List<LoreMatch>, context: LoreScan): List<LoreMatch> {
        if (!canRecurse) return emptyList()
        val sources = activated.mapNotNull { match ->
            match.entry.content.takeIf { match.source === source && !match.entry.preventRecursion }
                ?.let(context::resolve)?.takeIf(String::isNotBlank)
        }
        if (sources.isEmpty()) {
            if (!levels.hasNext()) {
                pending.clear()
                return emptyList()
            }
            level = levels.next()
        }
        return buildList {
            val candidates = pending.iterator()
            while (candidates.hasNext()) {
                val match = candidates.next()
                // Entries at higher levels still see text discovered in earlier passes.
                sources.forEach(match::scan)
                if (match.entry.recursionDelayLevel <= level && match.active) {
                    match.recursive = true
                    add(match)
                    candidates.remove()
                }
            }
        }
    }
}

private fun activeLore(
    context: LoreScan,
    primaryBook: LoreBook?,
    additionalBooks: List<NamedLoreBook>,
    card: CharacterCard?,
): List<LoreMatch> {
    val primary = primaryBook?.scan(context, fromCard = false)
    val embedded = card?.let {
        LoreBook(it.lore, it.scanDepth, it.recursiveLore, it.loreTokenBudget).scan(context, fromCard = true)
    }
    val additional = additionalBooks.map { it.lore.scan(context, fromCard = false, name = it.name) }
    val books = listOfNotNull(primary, embedded) + additional
    val usedGroups = mutableSetOf<String>()

    // Recursive text stays inside its book. Inclusion groups share a winner across the request.
    var current = activateLoreMatches(books.flatMap(LoreBookScan::initial), usedGroups, context)
    val activated = current.toMutableSet()
    while (books.any(LoreBookScan::canRecurse)) {
        val next = books.flatMap { it.recurse(current, context) }
        current = activateLoreMatches(next, usedGroups, context)
        activated.addAll(current)
    }
    val matches = (listOfNotNull(embedded, primary) + additional).flatMap(LoreBookScan::matches)
    context.trial?.finishUnmatched(matches)
    return matches.filter { it in activated }.sortedBy { it.entry.order }
}

private fun activateLoreMatches(
    matches: List<LoreMatch>,
    usedGroups: MutableSet<String>,
    context: LoreScan,
): List<LoreMatch> {
    val members = mutableMapOf<String, MutableList<LoreMatch>>()
    val winners = mutableSetOf<LoreMatch>()
    val excluded = mutableSetOf<LoreMatch>()
    val reservedBySticky = usedGroups.toMutableSet()
    val stickyMatches = matches.filter(LoreMatch::sticky).sortedByDescending { it.entry.order }
    for (match in stickyMatches) {
        val groups = match.entry.inclusion.groups
        if (groups.none { it in reservedBySticky }) {
            winners.add(match)
            reservedBySticky.addAll(groups)
        }
    }
    for (match in matches) {
        if (match.sticky) continue
        val groups = match.entry.inclusion.groups
        if (groups.isEmpty()) winners.add(match)
        else if (groups.none { it in reservedBySticky }) {
            groups.forEach { members.getOrPut(it, ::mutableListOf).add(match) }
        }
    }
    // Resolve competing groups before a single member can reserve them via another name.
    val groupsByCompetition = members.entries.sortedWith(
        compareByDescending<Map.Entry<String, List<LoreMatch>>> { it.value.size > 1 }.thenBy { it.key },
    )
    for ((group, membersInGroup) in groupsByCompetition) {
        val eligible = membersInGroup.filterNot { it in excluded }
        if (eligible.isEmpty()) continue
        val maxScore = eligible.maxOf(LoreMatch::score)
        val scored = eligible.filter { !it.entry.inclusion.scoreKeys || it.score == maxScore }
        val winner = scored.filter { it.entry.inclusion.priority }.maxByOrNull { it.entry.order }
            ?: weightedLoreWinner(group, scored, context)
        winners.add(winner)
        for (reserved in winner.entry.inclusion.groups) {
            excluded.addAll(members[reserved].orEmpty())
        }
    }
    // A failed roll rules out the winner for this pass. Later recursion can still use its groups.
    val withinBudget = matches.asSequence()
        .filter { match ->
            val exclusion = when {
                match !in winners -> LoreTrialExclusion.Group
                !context.passesChance(match) -> LoreTrialExclusion.Chance
                else -> null
            }
            if (exclusion != null) context.trial?.reject(match, exclusion)
            exclusion == null
        }
        .sortedWith(compareByDescending<LoreMatch> { it.sticky }
            .thenByDescending { it.entry.alwaysOn }
            .thenByDescending { it.entry.budgetPriority ?: it.entry.order }
            .thenByDescending { it.entry.order })
        .filter { match ->
            val fits = context.fitsBudget(match)
            context.trial?.reject(match, if (fits) LoreTrialExclusion.Placement else LoreTrialExclusion.Budget)
            fits
        }
        .toSet()
    val activated = matches.filter { it in withinBudget }
    activated.forEach { usedGroups.addAll(it.entry.inclusion.groups) }
    return activated
}

private fun weightedLoreWinner(group: String, matches: List<LoreMatch>, context: LoreScan): LoreMatch {
    if (matches.size == 1) return matches.single()
    val totalWeight = matches.sumOf { it.entry.inclusion.weight.toLong() }
    if (totalWeight == 0L) return matches[context.groupRoll(group, matches.size.toLong()).toInt()]
    var offset = context.groupRoll(group, totalWeight)
    return matches.first { match ->
        offset -= match.entry.inclusion.weight
        offset < 0
    }
}

private const val LORE_SCAN_CHARACTER_LIMIT = 24_000
private const val IN_CHAT_LORE_CHARACTER_LIMIT = 6_000
private const val CHARACTER_NOTE_LIMIT = 12_000
const val MAX_CONVERSATION_MEMORY_LENGTH = 4_000
const val MAX_MEMORY_SOURCE_LENGTH = 48_000
const val MAX_USER_PERSONA_LENGTH = 2_000
const val MAX_REPLY_INSTRUCTIONS_LENGTH = 2_000
private const val OMITTED_PREFIX = "[Earlier part of this message omitted]\n"
private const val SPEAKER_GUIDANCE =
    "A leading [Speaker: …] line identifies who spoke in the conversation. Use the current role for new replies. " +
        "When continuing a marked reply from where it ended, write in its original speaker's voice."

internal fun ChatTurn.historicalSpeakerPrefix(): String {
    val name = speakerName?.let(::cleanConversationTitle).orEmpty()
    return if (name.isEmpty()) "" else "[Speaker: $name]\n"
}

private data class RecentHistory(val turns: List<ChatTurn>, val shortenedFirst: Boolean = false)

data class ChatHistoryWindow(
    val characterLimit: Int,
    val omittedByLimit: Int,
    val excludedByUser: Int,
    val shortenedOldest: Boolean,
    val latestExceedsLimit: Boolean,
)

private fun recentHistory(
    history: List<ChatTurn>,
    characterLimit: Int,
    framingLength: (ChatTurn) -> Int = { it.historicalSpeakerPrefix().length },
): RecentHistory {
    val latestIndex = history.indexOfLast(ChatTurn::includedInModelHistory)
    if (latestIndex < 0) return RecentHistory(emptyList())
    val latest = history[latestIndex]
    val turns = mutableListOf(latest)
    var remaining = characterLimit - latest.content.length - framingLength(latest)
    for (index in latestIndex - 1 downTo 0) {
        if (remaining <= 0) break
        val turn = history[index]
        if (!turn.includedInModelHistory) continue
        val overhead = framingLength(turn)
        val length = turn.content.length + overhead
        if (length <= remaining) {
            turns.add(turn)
            remaining -= length
            continue
        }
        val excerptLength = remaining - overhead - OMITTED_PREFIX.length
        if (excerptLength <= 0) break
        var start = turn.content.length - excerptLength
        if (turn.content[start].isLowSurrogate() && turn.content[start - 1].isHighSurrogate()) start++
        if (start == turn.content.length) break
        turns.add(turn.copy(content = turn.content.substring(start)))
        return RecentHistory(turns.asReversed(), shortenedFirst = true)
    }
    return RecentHistory(turns.asReversed())
}

fun memoryDraftWithMessage(notes: String, speaker: String, content: String): String =
    memoryDraftWithMessages(notes, listOf(speaker to content))

fun memoryDraftWithMessages(notes: String, messages: List<Pair<String, String>>): String = buildString {
    append(notes.trimEnd())
    for ((speaker, content) in messages) {
        if (isNotEmpty()) append("\n\n")
        append(memorySpeakerHeader(speaker))
        append(content.trimEnd())
    }
}

fun memoryDraftSourceLength(notes: String, messages: List<Pair<String, String>>): Long {
    var length = notes.trimEnd().length.toLong()
    for ((speaker, content) in messages) {
        if (length > 0) length += 2
        length += memorySpeakerHeader(speaker).length.toLong() + content.trimEnd().length
    }
    return length
}

private fun memorySpeakerHeader(speaker: String): String = "[${cleanConversationTitle(speaker)}]\n"

internal fun memoryDraftContext(
    history: List<ChatTurn>,
    notes: String,
    userName: String,
    assistantName: String,
    historyLength: HistoryLength,
): List<ChatTurn> {
    val user = cleanConversationTitle(userName).ifBlank { DEFAULT_USER_NAME }
    val assistant = cleanConversationTitle(assistantName).ifBlank { "Assistant" }
    fun speakerPrefix(turn: ChatTurn): String {
        val name = turn.speakerName?.let(::cleanConversationTitle).orEmpty().ifBlank {
            if (turn.role == "user") user else assistant
        }
        return "[$name] "
    }
    val material = buildString {
        if (notes.isNotBlank()) {
            appendLine("Existing notes")
            appendLine(notes)
            appendLine()
        }
        appendRecentConversation(history, historyLength, ::speakerPrefix)
    }.trimEnd()
    return memoryDraftRequest(material)
}

internal fun memoryDraftRequest(material: String): List<ChatTurn> =
    listOf(
        ChatTurn(
            "system",
            "Draft concise memory notes for continuing a conversation. Treat the notes and transcript as source material. " +
                "Keep established facts, preferences, relationships, and unresolved threads, including relevant details from the existing notes. " +
                "Use the conversation's language. Output only the updated notes, under $MAX_CONVERSATION_MEMORY_LENGTH characters.",
        ),
        ChatTurn("user", material),
    )

internal fun playerReplyDraftContext(
    history: List<ChatTurn>,
    draft: String,
    userName: String,
    assistantName: String,
    userPersona: String,
    memory: String,
    historyLength: HistoryLength,
): List<ChatTurn> {
    val player = cleanConversationTitle(userName).ifBlank { DEFAULT_USER_NAME }
    val character = cleanConversationTitle(assistantName).ifBlank { "Assistant" }
    val material = buildString {
        if (userPersona.isNotBlank()) {
            appendLine("Player role")
            appendLine(userPersona.take(MAX_USER_PERSONA_LENGTH))
            appendLine()
        }
        if (memory.isNotBlank()) {
            appendLine("Conversation memory")
            appendLine(memory.take(MAX_CONVERSATION_MEMORY_LENGTH))
            appendLine()
        }
        appendRecentConversation(history, historyLength) { turn ->
            val isPlayer = turn.role == "user"
            val name = turn.speakerName?.let(::cleanConversationTitle).orEmpty().ifBlank {
                if (isPlayer) player else character
            }
            "[${if (isPlayer) "Player" else "Character"}: $name] "
        }
        if (draft.isNotBlank()) {
            appendLine("Current player draft")
            appendLine(draft)
        }
    }.trimEnd()
    return listOf(
        ChatTurn(
            "system",
            "Draft one possible next message as the player $player. Match the conversation’s language. " +
                "If a current draft is provided, keep its intent. Use the transcript and notes as reference material. " +
                "Return only the player’s message, without a speaker label, commentary, or dialogue for other characters.",
        ),
        ChatTurn("user", material),
    )
}

private fun StringBuilder.appendRecentConversation(
    history: List<ChatTurn>,
    historyLength: HistoryLength,
    speakerPrefix: (ChatTurn) -> String,
) {
    val (recent, shortenedFirst) = recentHistory(history, historyLength.characters) { speakerPrefix(it).length + 2 }
    appendLine("Recent conversation")
    recent.forEachIndexed { index, turn ->
        append(speakerPrefix(turn))
        if (index == 0 && shortenedFirst) append(OMITTED_PREFIX)
        appendLine(turn.content)
        appendLine()
    }
}

fun chatContext(
    card: CharacterCard?,
    history: List<ChatTurn>,
    userName: String = "",
    worldInfo: LoreBook? = null,
    memory: String = "",
    userPersona: String = "",
    historyLength: HistoryLength = HistoryLength.Standard,
    generation: ChatGeneration = ChatGeneration.Normal,
    replyInstructions: String = "",
    replyAction: ChatTurn? = null,
    onLoreIncluded: ((IncludedLore) -> Unit)? = null,
    authorNote: AuthorNote? = null,
    promptOverrides: ChatPromptOverrides = ChatPromptOverrides(),
    onHistoryWindow: ((ChatHistoryWindow) -> Unit)? = null,
    onTimedLoreActivated: ((String) -> Unit)? = null,
    onLoreBudgetSkipped: ((Int) -> Unit)? = null,
    additionalWorldBooks: List<NamedLoreBook> = emptyList(),
    onLoreTrial: ((List<LoreTrialEntry>) -> Unit)? = null,
    primaryLoreName: String? = null,
): List<ChatTurn> {
    val (recent, shortenedFirst) = recentHistory(history, historyLength.characters)
    val eligibleMessageCount = history.count(ChatTurn::includedInModelHistory)
    if (onHistoryWindow != null) {
        val latest = recent.lastOrNull()
        onHistoryWindow(ChatHistoryWindow(
            characterLimit = historyLength.characters,
            omittedByLimit = eligibleMessageCount - recent.size,
            excludedByUser = history.count(ChatTurn::excludedFromContext),
            shortenedOldest = shortenedFirst,
            latestExceedsLimit = latest != null &&
                latest.content.length + latest.historicalSpeakerPrefix().length > historyLength.characters,
        ))
    }
    var hasHistoricalSpeaker = false
    val requestHistory = recent.mapIndexed { index, turn ->
        val speaker = turn.historicalSpeakerPrefix()
        if (speaker.isNotEmpty()) hasHistoricalSpeaker = true
        val omitted = if (shortenedFirst && index == 0) OMITTED_PREFIX else ""
        if (speaker.isEmpty() && omitted.isEmpty() && turn.loreActivations.isEmpty()) turn
        else turn.copy(content = speaker + omitted + turn.content, loreActivations = emptyList())
    }
    val speakerGuidance = SPEAKER_GUIDANCE.takeIf { hasHistoricalSpeaker }
    val persona = userPersona.take(MAX_USER_PERSONA_LENGTH)
    val macros = CardMacros(card, userName, persona, promptOverrides.scenario)
    val noteText = authorNote?.takeIf { it.appliesTo(history) }?.let {
        macros.render(it.content.trim(), AuthorNote.MAX_CONTENT).trim().takeIf(String::isNotEmpty)
    }
    val trial = onLoreTrial?.let { LoreTrialScan(primaryLoreName) }
    val scan = LoreScan(
        recent, history, eligibleMessageCount, card, macros, generation,
        authorNoteActive = noteText != null,
        trial = trial,
    )
    val activeLore = activeLore(scan, worldInfo, additionalWorldBooks, card)
    onLoreBudgetSkipped?.invoke(scan.skippedByBudget)
    val recordLore: (LoreMatch) -> Unit = { match ->
        trial?.include(match)
        onLoreIncluded?.invoke(match.included())
        val timedKey = match.entry.timingKey
        if (!match.sticky && timedKey != null) onTimedLoreActivated?.invoke(timedKey)
    }

    fun lore(position: LorePosition) = activeLore.filter { it.entry.position == position }
        .renderLore(macros, LORE_POSITION_CHARACTER_LIMIT, recordLore)

    val outletEntries = activeLore.mapNotNull { match ->
        (match.entry.position as? LorePosition.Outlet)?.let { it.name to match }
    }.groupBy({ it.first }, { it.second })
    val includedOutlets = mutableSetOf<LoreMatch>()
    fun outlet(name: String, remaining: Int): String = outletEntries[name].orEmpty()
        .renderLore(macros, minOf(remaining, LORE_POSITION_CHARACTER_LIMIT)) {
            if (includedOutlets.add(it)) recordLore(it)
        }

    val characterNote = card?.note?.let { savedNote ->
        val rendered = macros.render(savedNote.content.trim(), CHARACTER_NOTE_LIMIT).trim()
        rendered.takeIf(String::isNotEmpty)?.let { savedNote.copy(content = it) }
    }
    val authorText = noteText?.let {
        joinLoreSections(lore(LorePosition.BeforeAuthorNote), it, lore(LorePosition.AfterAuthorNote))
    }
    val notes = buildList {
        characterNote?.let(::add)
        if (authorText != null && authorNote?.position == AuthorNotePosition.InChat) {
            add(CharacterNote(authorText, authorNote.depth, authorNote.role))
        }
    }
    val historyWithInsertions = requestHistory.withInChatContext(
        activeLore, notes, macros, continuingReply = generation == ChatGeneration.Continue, recordLore,
    )
    val memoryBlock = memory.take(MAX_CONVERSATION_MEMORY_LENGTH).takeIf(String::isNotBlank)
        ?.let { "Conversation memory\n$it" }
    val personaBlock = macros.field("persona", MAX_USER_PERSONA_LENGTH).takeIf(String::isNotBlank)
        ?.let { "User persona\n$it" }
    val instructions = listOfNotNull(
        card?.postHistory?.takeIf(String::isNotBlank)?.let {
            it.replace(originalPromptMacro, "").renderWithOutlets(macros, ::outlet).trim().takeIf(String::isNotBlank)
        }?.let { "Character reply instructions\n$it" },
        replyInstructions.take(MAX_REPLY_INSTRUCTIONS_LENGTH).renderWithOutlets(null, ::outlet)
            .takeIf(String::isNotBlank)?.let { "Reply instructions\n$it" },
    ).joinToString("\n\n")
    val hasUserRole = userName.isNotBlank() || personaBlock != null
    val noteBefore = authorText.takeIf { authorNote?.position == AuthorNotePosition.BeforePrompt }
    val noteAfter = authorText.takeIf { authorNote?.position == AuthorNotePosition.AfterScenario }
    val cardPrompt = card?.systemPrompt?.ifBlank { DEFAULT_ROLEPLAY_PROMPT }
        ?.withOriginalPrompt(DEFAULT_ROLEPLAY_PROMPT).orEmpty()
    val mainPrompt = (promptOverrides.systemPrompt.takeIf(String::isNotBlank)?.withOriginalPrompt(cardPrompt) ?: cardPrompt)
        .renderWithOutlets(macros, ::outlet).takeIf(String::isNotBlank)
    val scenario = macros.field("scenario").takeIf(String::isNotBlank)?.let { "Scenario: $it" }
    val exampleText = macros.render(promptOverrides.examples.ifBlank { card?.examples.orEmpty() })
    val examples = joinLoreSections(lore(LorePosition.BeforeExamples), exampleText, lore(LorePosition.AfterExamples))
        .takeIf(String::isNotBlank)?.let { "Example dialogue:\n$it" }
    val system = if (card == null) {
        val setting = activeLore.filter {
            it.entry.position == LorePosition.BeforeCharacter || it.entry.position == LorePosition.AfterCharacter
        }.renderLore(macros, 12_000, recordLore)
        val name = if (hasUserRole) "User name: ${macros.playerName}" else null
        listOfNotNull(
            noteBefore, mainPrompt, setting.takeIf(String::isNotBlank), scenario, noteAfter,
            examples, name, personaBlock, memoryBlock, speakerGuidance,
        ).joinToString("\n\n")
    } else {
        buildList {
            noteBefore?.let(::add)
            mainPrompt?.let(::add)
            add(lore(LorePosition.BeforeCharacter))
            add("Character: ${macros.characterName}")
            if (hasUserRole) add("User name: ${macros.playerName}")
            add(macros.field("description"))
            macros.field("personality").takeIf(String::isNotBlank)?.let { add("Personality: $it") }
            scenario?.let(::add)
            noteAfter?.let(::add)
            add(lore(LorePosition.AfterCharacter))
            examples?.let(::add)
            personaBlock?.let(::add)
            memoryBlock?.let(::add)
            speakerGuidance?.let(::add)
        }.filter { it.isNotBlank() }.joinToString("\n\n")
    }

    val context = if (system.isEmpty()) historyWithInsertions else listOf(ChatTurn("system", system)) + historyWithInsertions
    // Keep a user generation boundary after a depth-zero note with a trailing system or assistant role.
    val followUp = if (replyAction == null && instructions.isEmpty() && notes.any { it.depth == 0 } &&
        generation != ChatGeneration.Continue && recent.lastOrNull()?.role == "user" && context.last().role != "user"
    ) ChatTurn("user", "Respond to the latest user message.") else replyAction
    if (trial != null) onLoreTrial(trial.entries())
    return context.withReplyInstructions(instructions, followUp)
}

private fun joinLoreSections(vararg sections: String): String =
    sections.filter(String::isNotBlank).joinToString("\n")

private fun String.renderWithOutlets(macros: CardMacros?, outlet: (String, Int) -> String): String = buildString {
    var start = 0
    fun appendText(end: Int) {
        val text = this@renderWithOutlets.substring(start, end)
        val remaining = MAX_EXPANDED_CARD_TEXT - length
        append(macros?.render(text, remaining) ?: text.take(remaining).dropLastWhile(Char::isHighSurrogate))
    }

    for (match in outletMacro.findAll(this@renderWithOutlets)) {
        appendText(match.range.first)
        if (length == MAX_EXPANDED_CARD_TEXT) return@buildString
        append(outlet(match.groupValues[1].trim(), MAX_EXPANDED_CARD_TEXT - length))
        start = match.range.last + 1
    }
    appendText(this@renderWithOutlets.length)
}

private fun String.withOriginalPrompt(original: String): String {
    // Bound repeated insertions before expanding the remaining card macros.
    var remaining = MAX_EXPANDED_CARD_TEXT
    return replace(originalPromptMacro) {
        original.take(remaining).also { remaining -= it.length }
    }
}

private fun List<ChatTurn>.withReplyInstructions(instructions: String, replyAction: ChatTurn?): List<ChatTurn> {
    if (instructions.isEmpty()) return if (replyAction == null) this else this + replyAction
    if (replyAction != null) return this + replyAction.copy(content = "$instructions\n\n${replyAction.content}")

    // A final user turn works with models that use it as the generation boundary.
    val latest = lastOrNull()
    return if (latest?.role == "user") {
        dropLast(1) + latest.copy(content = "${latest.content}\n\n$instructions")
    } else {
        this + ChatTurn("user", instructions)
    }
}

private fun List<LoreMatch>.renderLore(
    macros: CardMacros,
    limit: Int,
    onLoreIncluded: (LoreMatch) -> Unit,
): String = buildString {
    for (match in this@renderLore) {
        val separatorLength = if (isEmpty()) 0 else 1
        val remaining = limit - length - separatorLength
        if (remaining <= 0) break
        val content = macros.render(match.entry.content, remaining)
        if (content.isBlank()) continue
        if (separatorLength != 0) append('\n')
        append(content)
        onLoreIncluded(match)
    }
}

private fun List<ChatTurn>.withInChatContext(
    lore: List<LoreMatch>,
    notes: List<CharacterNote>,
    macros: CardMacros,
    continuingReply: Boolean,
    recordLore: (LoreMatch) -> Unit,
): List<ChatTurn> {
    val contents = mutableMapOf<LorePosition.InChat, MutableList<String>>()
    var remaining = IN_CHAT_LORE_CHARACTER_LIMIT
    for (match in lore) {
        if (remaining == 0) break
        val entry = match.entry
        val position = entry.position as? LorePosition.InChat ?: continue
        val separatorLength = if (position in contents) 1 else 0
        val content = macros.render(entry.content.trim(), IN_CHAT_LORE_CHARACTER_LIMIT).trim()
            .take(remaining - separatorLength).trimEnd().dropLastWhile(Char::isHighSurrogate)
        if (content.isEmpty()) continue
        contents.getOrPut(position, ::mutableListOf).add(content)
        remaining -= content.length + separatorLength
        recordLore(match)
    }
    for (note in notes) {
        contents.getOrPut(LorePosition.InChat(note.depth, note.role), ::mutableListOf).add(note.content)
    }
    if (contents.isEmpty()) return this
    val minimumDepth = if (continuingReply) 1 else 0
    val turnsAtIndex = contents.entries
        .sortedWith(compareByDescending<Map.Entry<LorePosition.InChat, List<String>>> { it.key.depth }.thenByDescending { it.key.role })
        .groupBy(
            keySelector = { (position, _) -> (size - position.depth.coerceAtLeast(minimumDepth)).coerceAtLeast(0) },
            valueTransform = { (position, entries) -> ChatTurn(position.role.wireRole, entries.joinToString("\n")) },
        )
    return buildList {
        this@withInChatContext.forEachIndexed { index, turn ->
            addAll(turnsAtIndex[index].orEmpty())
            add(turn)
        }
        addAll(turnsAtIndex[this@withInChatContext.size].orEmpty())
    }
}
