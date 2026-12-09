package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.ChatImage
import app.nicecard.tavern.MAX_CHAT_DRAFT_LENGTH
import app.nicecard.tavern.MAX_MESSAGE_IMAGES
import app.nicecard.tavern.SpeakerMentionEdit
import app.nicecard.tavern.SpeakerMentions
import app.nicecard.tavern.completeSpeakerMention
import app.nicecard.tavern.startSpeakerMention

data class DraftImageControls(
    val selected: List<ChatImage>,
    val chooseLabel: String,
    val pasteLabel: String,
    val removeLabel: @Composable (Int) -> String,
    val limitLabel: String,
    val choose: () -> Unit,
    val paste: () -> Unit,
    val remove: (Int) -> Unit,
    val preview: @Composable (Int, ChatImage) -> Unit,
    val pasteFromKeyboard: () -> Boolean = { false },
    val addEnabled: Boolean = true,
    val progressLabel: String? = null,
)

data class SpeakerMentionControls(
    val speakers: SpeakerMentions,
    val mentionLabel: String,
    val suggestionLabel: String,
    val ambiguousLabel: String,
    val manualSelectionLabel: String,
    val nextSpeakerLabel: (String) -> String,
    val chooseSpeaker: () -> Unit,
    val focusInput: () -> Unit,
)

data class SavedReplyRoundAction(
    val label: String,
    val speakers: String,
    val start: () -> Unit,
)

@Composable
fun ChatComposer(
    draft: String,
    changeDraft: (String) -> Unit,
    generating: Boolean,
    working: Boolean,
    fieldLabel: String,
    lengthWarning: String,
    actionLabel: String,
    onAction: () -> Unit,
    optionsLabel: String,
    addWithoutReplyLabel: String,
    addWithoutReply: () -> Unit,
    draftEditorLabels: DraftEditorLabels,
    draftReplyLabel: String,
    draftReply: (() -> Unit)?,
    modifier: Modifier = Modifier,
    committingMessage: Boolean = false,
    inputModifier: Modifier = Modifier,
    maxVisibleLines: Int = 4,
    replyRoundLabel: String = "",
    replyRound: (() -> Unit)? = null,
    image: DraftImageControls? = null,
    quickPhrasesLabel: String = "",
    quickPhrases: (() -> Unit)? = null,
    mentions: SpeakerMentionControls? = null,
    savedReplyRound: SavedReplyRoundAction? = null,
    actionsEnabled: Boolean = true,
    draftEditorViewport: Modifier = Modifier,
    draftEditorProperties: DialogProperties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
    previewRequestLabel: String = "",
    previewRequest: (() -> Unit)? = null,
    generateNextReplyLabel: String = "",
    generateNextReply: (() -> Unit)? = null,
) {
    val enabled = !working && !committingMessage
    val sendActionsEnabled = enabled && !generating && actionsEnabled
    var editingDraft by rememberSaveable { mutableStateOf(false) }
    val hasDraftToSend = enabled && actionsEnabled && (draft.isNotBlank() || image?.selected?.isNotEmpty() == true)
    val ambiguousMention = mentions?.speakers?.isAmbiguous(draft) == true
    val canSubmit = hasDraftToSend && !ambiguousMention
    val handledShortcuts = remember { mutableSetOf<Key>() }
    var inputFocused by remember { mutableStateOf(false) }
    var mentionEdit by remember { mutableStateOf<SpeakerMentionEdit?>(null) }
    fun applyMention(edit: SpeakerMentionEdit) {
        mentionEdit = edit
        changeDraft(edit.text)
    }
    LaunchedEffect(draft, mentionEdit) {
        if (mentionEdit?.text == draft) {
            mentions?.focusInput?.invoke()
            mentionEdit = null
        }
    }
    val startMention = if (mentions?.speakers?.isAvailable == true) startSpeakerMention(draft) else null
    Column(
        modifier.chatComposerShortcuts(
            handledShortcuts,
            submit = { if (inputFocused && canSubmit && !generating) onAction() },
            pasteImage = { inputFocused && enabled && image?.pasteFromKeyboard?.invoke() == true },
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        image?.progressLabel?.let { FileProgressLabel(it) }
        if (image != null && image.selected.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(image.selected) { index, selected ->
                    val remove = image.removeLabel(index)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        image.preview(index, selected)
                        IconButton(
                            onClick = { image.remove(index) },
                            enabled = enabled && !generating && actionsEnabled,
                            modifier = Modifier.size(48.dp).semantics { contentDescription = remove },
                        ) {
                            Text("×", Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }
            }
        }
        if (enabled && !generating && mentions != null) {
            val target = mentions.speakers.target(draft)
            val suggestions = mentions.speakers.suggestions(draft).mapNotNull { name ->
                completeSpeakerMention(draft, name)?.let { name to it }
            }
            if (target != null) {
                Text(
                    mentions.nextSpeakerLabel(mentions.speakers.displayName(target)),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else if (suggestions.isNotEmpty() || ambiguousMention) {
                Column {
                    Text(
                        if (ambiguousMention) mentions.ambiguousLabel else mentions.suggestionLabel,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.labelMedium,
                    )
                    if (suggestions.isEmpty()) {
                        TextButton(
                            onClick = mentions.chooseSpeaker,
                            enabled = actionsEnabled,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(mentions.manualSelectionLabel) }
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(suggestions, key = { it.first }) { (name, edit) ->
                                OutlinedButton(
                                    onClick = { applyMention(edit) },
                                    modifier = Modifier.heightIn(min = 48.dp).widthIn(max = 220.dp),
                                ) { Text(name, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                            }
                        }
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MessageInput(
                value = draft,
                onValueChange = changeDraft,
                label = fieldLabel,
                lengthWarning = lengthWarning,
                modifier = Modifier.weight(1f).then(inputModifier).onFocusChanged {
                    inputFocused = it.hasFocus
                    if (!inputFocused) handledShortcuts.clear()
                },
                maxLines = maxVisibleLines,
                enabled = enabled,
                cursor = mentionEdit?.takeIf { it.text == draft }?.cursor,
            )
            SendOptions(
                label = optionsLabel,
                addWithoutReplyLabel = addWithoutReplyLabel,
                enabled = enabled,
                sendActionsEnabled = sendActionsEnabled,
                expandDraftLabel = draftEditorLabels.expand,
                expandDraft = { editingDraft = true },
                previewRequestLabel = previewRequestLabel,
                previewRequest = previewRequest,
                generateNextReplyLabel = generateNextReplyLabel,
                generateNextReply = generateNextReply,
                addWithoutReply = addWithoutReply.takeIf { hasDraftToSend },
                draftReplyLabel = draftReplyLabel,
                draftReply = draftReply,
                replyRoundLabel = replyRoundLabel,
                replyRound = replyRound,
                savedReplyRound = savedReplyRound,
                image = image,
                quickPhrasesLabel = quickPhrasesLabel,
                quickPhrases = quickPhrases,
                mentionLabel = mentions?.mentionLabel.orEmpty(),
                mention = startMention?.let { { applyMention(it) } },
            )
            Button(
                onClick = onAction,
                enabled = generating || canSubmit,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(actionLabel)
            }
        }
    }
    if (editingDraft) DraftEditorDialog(
        draft = draft,
        labels = draftEditorLabels,
        viewport = draftEditorViewport,
        properties = draftEditorProperties,
        enabled = enabled,
        hasAttachments = image?.selected?.isNotEmpty() == true,
        dismiss = { editingDraft = false },
        save = {
            changeDraft(it)
            editingDraft = false
        },
        send = if (sendActionsEnabled) ({ text ->
            if (editingDraft) {
                editingDraft = false
                if (text != draft) changeDraft(text)
                onAction()
            }
        }) else null,
    )
}

internal fun Modifier.chatComposerShortcuts(
    handledShortcuts: MutableSet<Key>,
    submit: () -> Unit,
    pasteImage: (() -> Boolean)? = null,
): Modifier = onPreviewKeyEvent { event ->
    val key = event.key
    val enter = key == Key.Enter || key == Key.NumPadEnter
    val commandModifier = event.isCtrlPressed.xor(event.isMetaPressed)
    val isCommand = commandModifier && !event.isAltPressed && !event.isShiftPressed
    if (event.type == KeyEventType.KeyUp) {
        return@onPreviewKeyEvent handledShortcuts.remove(key) || (enter && isCommand)
    }
    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
    if (key in handledShortcuts) return@onPreviewKeyEvent true
    if (!isCommand) return@onPreviewKeyEvent false
    when {
        enter -> {
            handledShortcuts.add(key)
            submit()
            true
        }
        key == Key.V && pasteImage?.invoke() == true -> {
            handledShortcuts.add(key)
            true
        }
        else -> false
    }
}

@Composable
private fun SendOptions(
    label: String,
    addWithoutReplyLabel: String,
    enabled: Boolean,
    sendActionsEnabled: Boolean,
    expandDraftLabel: String,
    expandDraft: () -> Unit,
    previewRequestLabel: String,
    previewRequest: (() -> Unit)?,
    generateNextReplyLabel: String,
    generateNextReply: (() -> Unit)?,
    addWithoutReply: (() -> Unit)?,
    draftReplyLabel: String,
    draftReply: (() -> Unit)?,
    replyRoundLabel: String,
    replyRound: (() -> Unit)?,
    savedReplyRound: SavedReplyRoundAction?,
    image: DraftImageControls?,
    quickPhrasesLabel: String,
    quickPhrases: (() -> Unit)?,
    mentionLabel: String,
    mention: (() -> Unit)?,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(
            onClick = { expanded = true },
            enabled = enabled,
            modifier = Modifier.size(48.dp).semantics { contentDescription = label },
        ) {
            Text("⋯", Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.headlineSmall)
        }
        DropdownMenu(expanded = expanded && enabled, onDismissRequest = { expanded = false }) {
            @Composable
            fun Option(text: String, action: () -> Unit, subtitle: String? = null, available: Boolean = true) {
                DropdownMenuItem(
                    enabled = available,
                    text = {
                        Column {
                            Text(text)
                            subtitle?.let {
                                Text(
                                    it,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                    onClick = {
                        expanded = false
                        action()
                    },
                )
            }
            Option(expandDraftLabel, expandDraft)
            if (sendActionsEnabled) {
                if (generateNextReply != null) Option(generateNextReplyLabel, generateNextReply)
                if (previewRequest != null) Option(previewRequestLabel, previewRequest)
                if (image != null) {
                    val room = image.selected.size < MAX_MESSAGE_IMAGES
                    val canAdd = room && image.addEnabled
                    Option(image.chooseLabel, image.choose, subtitle = image.limitLabel.takeUnless { room }, available = canAdd)
                    Option(image.pasteLabel, image.paste, available = canAdd)
                }
                if (quickPhrases != null) Option(quickPhrasesLabel, quickPhrases)
                if (mention != null) Option(mentionLabel, mention)
                savedReplyRound?.let { Option(it.label, it.start, subtitle = it.speakers) }
                if (replyRound != null) Option(replyRoundLabel, replyRound)
                if (draftReply != null) Option(draftReplyLabel, draftReply)
                if (addWithoutReply != null) Option(addWithoutReplyLabel, addWithoutReply)
            }
        }
    }
}

@Composable
fun MessageInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    lengthWarning: String,
    modifier: Modifier = Modifier,
    maxLines: Int,
    enabled: Boolean = true,
    maxLength: Int = MAX_CHAT_DRAFT_LENGTH,
    singleLine: Boolean = false,
    trailingIcon: (@Composable () -> Unit)? = null,
    cursor: Int? = null,
    initialSelection: TextRange = TextRange.Zero,
) {
    var rejected by remember(value) { mutableStateOf(false) }
    val tooLong = rejected || value.length > maxLength
    var editingValue by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(value, selection = initialSelection))
    }
    val displayed = if (cursor == null) editingValue.copy(text = value)
    else TextFieldValue(text = value, selection = TextRange(cursor.coerceIn(0, value.length)))
    SideEffect {
        if (editingValue != displayed) editingValue = displayed
    }
    OutlinedTextField(
        value = displayed,
        onValueChange = { updated ->
            rejected = updated.text.length > maxLength && updated.text.length >= value.length
            if (!rejected) {
                editingValue = updated
                if (updated.text != value) onValueChange(updated.text)
            }
        },
        modifier = modifier,
        label = { Text(label) },
        singleLine = singleLine,
        maxLines = maxLines,
        trailingIcon = trailingIcon,
        enabled = enabled,
        isError = tooLong,
        supportingText = if (tooLong) ({ Text(lengthWarning) }) else null,
    )
}
