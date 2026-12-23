package app.nicecard.tavern.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import app.nicecard.tavern.LoreTrialEditTarget
import app.nicecard.tavern.WorldBookTrial
import app.nicecard.tavern.WorldInfo
import app.nicecard.tavern.WorldInfoEntry

/** Platform presentation only. The dialogs still own selection, validation and all storage callbacks. */
internal val LocalWorldBookPages = staticCompositionLocalOf<WorldBookPages?> { null }

internal interface WorldBookPages {
    @Composable fun Browse(page: WorldBrowser)
    @Composable fun Trial(page: WorldTrialPage)
    @Composable fun Form(page: WorldForm, content: @Composable () -> Unit)
}

internal enum class WorldEntryFilter {
    All, Enabled, Always, Disabled;

    fun matches(entry: WorldInfoEntry) = when (this) {
        All -> true
        Enabled -> entry.details.enabled
        Always -> entry.details.enabled && entry.details.alwaysOn
        Disabled -> !entry.details.enabled
    }
}

internal data class WorldBrowser(
    val labels: WorldInfoLabels,
    val primary: WorldInfo?,
    val attached: List<WorldInfo>,
    val selected: String?,
    val entries: List<WorldInfoEntry>,
    val listState: LazyListState,
    val search: String,
    val filter: WorldEntryFilter,
    val saving: Boolean,
    val error: String?,
    val choose: (String?) -> Unit,
    val changeSearch: (String) -> Unit,
    val changeFilter: (WorldEntryFilter) -> Unit,
    val edit: (String?) -> Unit,
    val manage: () -> Unit,
    val trial: () -> Unit,
    val sources: () -> Unit,
    val library: () -> Unit,
    val embedded: (() -> Unit)?,
    val hasCardEntries: Boolean,
    val settings: () -> Unit,
    val importFile: (merge: Boolean) -> Unit,
    val export: () -> Unit,
    val remove: () -> Unit,
    val close: () -> Unit,
) {
    val book get() = attached.firstOrNull { it.name == selected } ?: primary
}

internal data class WorldTrialPage(
    val controls: WorldBookTrialControls,
    val editing: Boolean,
    val state: WorldBookTrialState,
    val changeState: (WorldBookTrialState) -> Unit,
    val report: WorldBookTrial?,
    val running: Boolean,
    val failed: Boolean,
    val changeLine: (String) -> Unit,
    val run: (String?) -> Unit,
    val open: (LoreTrialEditTarget) -> (() -> Unit)?,
    val close: () -> Unit,
)

internal data class WorldForm(
    val title: String,
    val saveLabel: String,
    val cancelLabel: String,
    val saving: Boolean,
    val dirty: Boolean,
    val valid: Boolean,
    val close: () -> Unit,
    val save: () -> Unit,
)
