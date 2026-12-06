package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.CharacterCard
import app.nicecard.tavern.CharacterCards
import app.nicecard.tavern.CharacterDetails
import app.nicecard.tavern.UserRole

data class CharacterLabels(
    val title: String,
    val name: String,
    val description: String,
    val greeting: String,
    val extraSettings: (Boolean) -> String,
    val personality: String,
    val scenario: String,
    val examples: String,
    val systemPrompt: String,
    val systemPromptHint: String,
    val postHistory: String,
    val alternateOpenings: (Int, Boolean) -> String,
    val alternateOpening: (Int) -> String,
    val addOpening: String,
    val removeOpening: (Int) -> String,
    val chooseOpening: String,
    val openingOption: (Int) -> String,
    val startChat: String,
    val back: String,
    val lengthWarning: (Int) -> String,
    val confirm: String,
    val cancel: String,
    val hint: String? = null,
)

@Composable
fun CharacterDialog(
    labels: CharacterLabels,
    saving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    initial: CharacterDetails? = null,
    initialAlternateGreetings: List<String> = emptyList(),
    choosingFrom: CharacterCard? = null,
    openingRole: UserRole = UserRole(),
    openingOptions: (@Composable () -> Unit)? = null,
    onBackToEdit: () -> Unit = {},
    onStartChat: (Int) -> Unit = {},
    onSave: (CharacterDetails, List<String>?) -> Unit,
) {
    var name by rememberSaveable(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var description by rememberSaveable(initial) { mutableStateOf(initial?.description.orEmpty()) }
    var greeting by rememberSaveable(initial) { mutableStateOf(initial?.opening.orEmpty()) }
    var alternates by rememberSaveable(initial, initialAlternateGreetings) {
        mutableStateOf(ArrayList(initialAlternateGreetings))
    }
    var expanded by rememberSaveable(initial) { mutableStateOf(false) }
    var extraSettingsOpen by rememberSaveable(initial) { mutableStateOf(false) }
    var personality by rememberSaveable(initial) { mutableStateOf(initial?.personality.orEmpty()) }
    var scenario by rememberSaveable(initial) { mutableStateOf(initial?.scenario.orEmpty()) }
    var examples by rememberSaveable(initial) { mutableStateOf(initial?.examples.orEmpty()) }
    var systemPrompt by rememberSaveable(initial) { mutableStateOf(initial?.systemPrompt.orEmpty()) }
    var postHistory by rememberSaveable(initial) { mutableStateOf(initial?.postHistory.orEmpty()) }
    var focusOpening by remember { mutableIntStateOf(-1) }
    val focusRequester = remember { FocusRequester() }
    val details = CharacterDetails(
        name, description, greeting, personality, scenario, examples,
        systemPrompt.takeIf { it.isNotEmpty() || initial?.systemPrompt != null },
        postHistory.takeIf { it.isNotEmpty() || initial?.postHistory != null },
    )
    val editedAlternates = alternates.filter { it.isNotBlank() }.takeUnless { it == initialAlternateGreetings }
    val valid = name.isNotBlank() && if (initial == null) description.isNotBlank()
        else details != initial || editedAlternates != null
    val textLimit = CharacterCards.MAX_TEXT_LENGTH
    val nameLimit = CharacterCards.MAX_NAME_LENGTH
    var selected by rememberSaveable(choosingFrom) { mutableIntStateOf(0) }
    val dismiss = if (choosingFrom == null) onDismiss else onBackToEdit
    val title = when {
        choosingFrom == null -> labels.title
        choosingFrom.greetings.size > 1 -> labels.chooseOpening
        else -> labels.startChat
    }
    val editScroll = rememberScrollState()
    val chooseScroll = rememberScrollState()
    AlertDialog(
        onDismissRequest = { if (!saving) dismiss() },
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(0.9f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(title) },
        text = {
            val focusManager = LocalFocusManager.current
            Column(
                Modifier.verticalScroll(if (choosingFrom == null) editScroll else chooseScroll),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (choosingFrom != null) {
                    openingOptions?.invoke()
                    CharacterOpenings(
                        card = choosingFrom,
                        selected = selected,
                        enabled = !saving,
                        openingLabel = { labels.openingOption(it) },
                        select = { selected = it },
                        userRole = openingRole,
                    )
                } else {
                    labels.hint?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    MessageInput(
                        name, { name = it }, labels.name, labels.lengthWarning(nameLimit),
                        modifier = Modifier.fillMaxWidth(), maxLines = 1, enabled = !saving, maxLength = nameLimit, singleLine = true,
                    )
                    MessageInput(
                        description, { description = it }, labels.description, labels.lengthWarning(textLimit),
                        modifier = Modifier.fillMaxWidth(), maxLines = 4, enabled = !saving, maxLength = textLimit,
                    )
                    MessageInput(
                        greeting, { greeting = it }, labels.greeting, labels.lengthWarning(textLimit),
                        modifier = Modifier.fillMaxWidth(), maxLines = 3, enabled = !saving, maxLength = textLimit,
                    )
                    TextButton(
                        onClick = { expanded = !expanded }, enabled = !saving,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(labels.alternateOpenings(alternates.count { it.isNotBlank() }, expanded)) }
                    if (expanded) {
                        alternates.forEachIndexed { index, opening ->
                            Column {
                                val fieldModifier = if (index == focusOpening) Modifier.focusRequester(focusRequester) else Modifier
                                MessageInput(
                                    opening, { alternates = ArrayList(alternates).apply { set(index, it) } },
                                    labels.alternateOpening(index + 1), labels.lengthWarning(textLimit),
                                    modifier = fieldModifier.fillMaxWidth(), maxLines = 3, enabled = !saving,
                                    maxLength = textLimit,
                                )
                                if (index == focusOpening) LaunchedEffect(index) {
                                    focusRequester.requestFocus()
                                    focusOpening = -1
                                }
                                TextButton(
                                    onClick = {
                                        focusManager.clearFocus()
                                        alternates = ArrayList(alternates).apply { removeAt(index) }
                                    },
                                    enabled = !saving,
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) { Text(labels.removeOpening(index + 1)) }
                            }
                        }
                        if (alternates.size < CharacterCards.MAX_ALTERNATE_GREETINGS) TextButton(
                            onClick = {
                                focusOpening = alternates.size
                                alternates = ArrayList(alternates).apply { add("") }
                            },
                            enabled = !saving,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(labels.addOpening) }
                    }
                    TextButton(
                        onClick = {
                            if (extraSettingsOpen) focusManager.clearFocus()
                            extraSettingsOpen = !extraSettingsOpen
                        },
                        enabled = !saving,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(labels.extraSettings(extraSettingsOpen)) }
                    if (extraSettingsOpen) {
                        MessageInput(
                            personality, { personality = it }, labels.personality, labels.lengthWarning(textLimit),
                            modifier = Modifier.fillMaxWidth(), maxLines = 3, enabled = !saving, maxLength = textLimit,
                        )
                        MessageInput(
                            scenario, { scenario = it }, labels.scenario, labels.lengthWarning(textLimit),
                            modifier = Modifier.fillMaxWidth(), maxLines = 3, enabled = !saving, maxLength = textLimit,
                        )
                        MessageInput(
                            examples, { examples = it }, labels.examples, labels.lengthWarning(textLimit),
                            modifier = Modifier.fillMaxWidth(), maxLines = 4, enabled = !saving, maxLength = textLimit,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            MessageInput(
                                systemPrompt, { systemPrompt = it }, labels.systemPrompt, labels.lengthWarning(textLimit),
                                modifier = Modifier.fillMaxWidth(), maxLines = 4, enabled = !saving, maxLength = textLimit,
                            )
                            Text(
                                labels.systemPromptHint, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        MessageInput(
                            postHistory, { postHistory = it }, labels.postHistory, labels.lengthWarning(textLimit),
                            modifier = Modifier.fillMaxWidth(), maxLines = 4, enabled = !saving, maxLength = textLimit,
                        )
                    }
                }
                if (saving) LinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (choosingFrom == null) onSave(details, editedAlternates) else onStartChat(selected) },
                enabled = !saving && (choosingFrom != null || valid),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(if (choosingFrom == null) labels.confirm else labels.startChat) }
        },
        dismissButton = {
            TextButton(onClick = dismiss, enabled = !saving, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (choosingFrom == null) labels.cancel else labels.back)
            }
        },
    )
}
