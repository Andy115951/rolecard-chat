package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.ModelError
import app.nicecard.tavern.SavedMessageTranslation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import java.util.Locale

internal data class MessageTranslationLabels(
    val title: String,
    val hint: String,
    val target: String,
    val translate: String,
    val translateAgain: String,
    val stop: String,
    val pending: String,
    val showOriginal: String,
    val showTranslation: String,
    val readInChat: String,
    val copy: String,
    val connect: String,
    val connectionNeeded: String,
    val close: String,
    val error: (String?) -> String,
)

private val commonTranslationLocales = listOf(
    Locale.SIMPLIFIED_CHINESE, Locale.TRADITIONAL_CHINESE, Locale.ENGLISH, Locale.JAPANESE, Locale.KOREAN,
    Locale.FRENCH, Locale.forLanguageTag("es"), Locale.GERMAN, Locale.forLanguageTag("pt"),
)

internal fun translationLocales(deviceLocale: Locale): List<Locale> {
    val preferred = when (deviceLocale.language) {
        "" -> Locale.ENGLISH
        "zh" -> if (deviceLocale.script == "Hant" ||
            deviceLocale.script.isEmpty() && deviceLocale.country in setOf("TW", "HK", "MO")
        ) Locale.TRADITIONAL_CHINESE else Locale.SIMPLIFIED_CHINESE
        else -> deviceLocale.stripExtensions()
    }
    return listOf(preferred) + commonTranslationLocales.filterNot {
        if (preferred.language == "zh") it == preferred else it.language == preferred.language
    }
}

internal fun Locale.translationLabel(): String = when (this) {
    Locale.SIMPLIFIED_CHINESE -> "简体中文"
    Locale.TRADITIONAL_CHINESE -> "繁體中文"
    else -> getDisplayName(this)
}

internal data class MessageTranslationTarget<Key>(val key: Key, val original: String)

internal data class InlineMessageTranslation<Key>(
    val target: MessageTranslationTarget<Key>,
    val result: SavedMessageTranslation,
) {
    fun forMessage(key: Key, original: String): SavedMessageTranslation? =
        result.takeIf { target.key == key && target.original == original }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MessageTranslationDialog(
    original: String,
    preferredLocale: Locale,
    labels: MessageTranslationLabels,
    connected: Boolean,
    inlineTranslation: SavedMessageTranslation?,
    loadSaved: suspend () -> List<SavedMessageTranslation>,
    request: suspend (String, Locale) -> String,
    configure: () -> Unit,
    copy: (String) -> Unit,
    readInChat: (SavedMessageTranslation) -> Unit,
    dismiss: () -> Unit,
) {
    val defaults = remember(preferredLocale) { translationLocales(preferredLocale) }
    var target by remember(preferredLocale, original) { mutableStateOf(defaults.first()) }
    var choosingTarget by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var job by remember { mutableStateOf<Job?>(null) }
    var translations by remember(original) { mutableStateOf<Map<Locale, String>>(emptyMap()) }
    var loaded by remember(original) { mutableStateOf(false) }
    var error by remember(original) { mutableStateOf<String?>(null) }
    var showingOriginal by remember(original) { mutableStateOf(false) }
    LaunchedEffect(original) {
        val saved = loadSaved()
        translations = saved.associate { it.locale to it.text }
        inlineTranslation?.let { translations = translations + (it.locale to it.text) }
        (inlineTranslation ?: saved.firstOrNull())?.let { target = it.locale }
        loaded = true
    }
    val locales = (defaults + translations.keys).distinct()
    val translating = job != null
    val translation = translations[target]
    val status = when {
        !loaded -> null
        translating -> labels.pending
        error != null -> error
        translation == null && !connected -> labels.connectionNeeded
        translation == null -> labels.hint
        else -> null
    }
    fun translate() {
        if (job != null) return
        error = null
        val language = target
        val started = scope.launch(start = CoroutineStart.LAZY) {
            try {
                val translated = request(original, language)
                ensureActive()
                translations = translations + (language to translated)
                showingOriginal = false
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                ensureActive()
                error = labels.error((failure as? ModelError)?.reason)
            } finally {
                if (job == coroutineContext[Job]) job = null
            }
        }
        job = started
        started.start()
    }
    AlertDialog(
        onDismissRequest = dismiss,
        modifier = Modifier.widthIn(max = 500.dp).fillMaxWidth(0.92f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(labels.title) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(labels.target, style = MaterialTheme.typography.labelLarge)
                Box {
                    TextButton(
                        onClick = { choosingTarget = true },
                        enabled = loaded && !translating,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(target.translationLabel(), Modifier.weight(1f, fill = false))
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = choosingTarget)
                    }
                    DropdownMenu(expanded = choosingTarget, onDismissRequest = { choosingTarget = false }) {
                        locales.forEach { locale ->
                            DropdownMenuItem(
                                text = { Text(locale.translationLabel()) },
                                onClick = {
                                    choosingTarget = false
                                    if (target != locale) {
                                        target = locale
                                        error = null
                                        showingOriginal = false
                                    }
                                },
                            )
                        }
                    }
                }
                if (status != null) {
                    Text(
                        status,
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        color = if (error == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                    )
                }
                if (translation != null) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(
                            onClick = { showingOriginal = !showingOriginal },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(if (showingOriginal) labels.showTranslation else labels.showOriginal) }
                        TextButton(
                            onClick = { readInChat(SavedMessageTranslation(target, translation)) },
                            enabled = !translating,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(labels.readInChat) }
                    }
                    SelectionContainer {
                        Text(
                            if (showingOriginal) original else translation,
                            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                    if (connected && !translating) TextButton(
                        onClick = ::translate,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(labels.translateAgain) }
                }
            }
        },
        confirmButton = {
            if (loaded) {
                val label = when {
                    translating -> labels.stop
                    translation != null -> labels.copy
                    !connected -> labels.connect
                    else -> labels.translate
                }
                TextButton(
                    onClick = {
                        val pending = job
                        when {
                            pending != null -> {
                                pending.cancel()
                                job = null
                            }
                            translation != null -> copy(translation)
                            !connected -> configure()
                            else -> translate()
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(label) }
            }
        },
        dismissButton = {
            TextButton(onClick = dismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.close) }
        },
    )
}
