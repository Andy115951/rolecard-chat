package app.nicecard.tavern

import android.content.Context
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.mapSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.platform.LocalContext

internal class MobileHomeState(
    val characterTab: MutableState<Boolean>,
    val libraryState: SaveableStateHolder,
    val portraits: HomePortraits,
    val display: HomeDisplay,
    val snackbar: SnackbarHostState,
)

// Keep the selected tab, scroll positions and decoded thumbnails when a chat or model page is open.
@Composable
internal fun rememberMobileHomeState(): MobileHomeState {
    val tab = rememberSaveable { mutableStateOf(false) }
    val library = rememberSaveableStateHolder()
    val context = LocalContext.current.applicationContext
    return remember(tab, library, context) {
        MobileHomeState(
            tab, library, HomePortraits(),
            HomeDisplay(context.getSharedPreferences("nicecard-home", Context.MODE_PRIVATE)),
            SnackbarHostState(),
        )
    }
}

internal data class HomeFilters(
    val scope: ConversationSearchScope = ConversationSearchScope.All,
    val group: String? = null,
    val archived: Boolean = false,
    val drafts: Boolean = false,
    val reading: Boolean = false,
) {
    val count: Int get() = listOf(scope != ConversationSearchScope.All, group != null, archived, drafts, reading).count { it }

    companion object {
        val Saver = mapSaver(
            save = { filters: HomeFilters ->
                mapOf(
                    "scope" to filters.scope.name, "group" to filters.group, "archived" to filters.archived,
                    "drafts" to filters.drafts, "reading" to filters.reading,
                )
            },
            restore = {
                HomeFilters(
                    scope = ConversationSearchScope.valueOf(it["scope"] as String),
                    group = it["group"] as String?,
                    archived = it["archived"] as Boolean,
                    drafts = it["drafts"] as Boolean,
                    reading = it["reading"] as Boolean,
                )
            },
        )
    }
}
