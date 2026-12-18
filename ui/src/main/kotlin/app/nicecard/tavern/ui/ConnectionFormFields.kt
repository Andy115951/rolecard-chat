package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.nicecard.tavern.ConnectionField
import app.nicecard.tavern.ConnectionInputError
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal class ConnectionFormValidation(private val scope: CoroutineScope) {
    private val anchors = ConnectionField.entries.associateWith { BringIntoViewRequester() }
    private var scroll: Job? = null

    var error by mutableStateOf<ConnectionInputError?>(null)
        private set

    fun anchor(field: ConnectionField) = Modifier.bringIntoViewRequester(anchors.getValue(field))

    suspend fun reveal(field: ConnectionField) = anchors.getValue(field).bringIntoView()

    fun show(next: ConnectionInputError?): Boolean {
        scroll?.cancel()
        error = next
        scroll = next?.let { scope.launch { anchors.getValue(it.field).bringIntoView() } }
        return next == null
    }
}

@Composable
internal fun rememberConnectionFormValidation(): ConnectionFormValidation {
    val scope = rememberCoroutineScope()
    return remember(scope) { ConnectionFormValidation(scope) }
}

internal data class ConnectionKeyPage(val url: String, val label: String, val openError: String)

@Composable
internal fun ConnectionFormFields(
    address: String,
    model: String,
    apiKey: String,
    customAddress: Boolean,
    showModel: Boolean,
    enabled: Boolean,
    validation: ConnectionFormValidation,
    addressLabel: String,
    addressPlaceholder: String,
    modelLabel: String,
    keyLabel: String,
    keyHint: String?,
    errorText: @Composable (ConnectionInputError) -> String,
    changeAddress: (String) -> Unit,
    changeModel: (String) -> Unit,
    changeKey: (String) -> Unit,
    sendAfterSaving: Boolean,
    onDone: () -> Unit,
    reportedModelError: String? = null,
    keyPage: ConnectionKeyPage? = null,
    initialFocus: FocusRequester? = null,
) {
    val focus = LocalFocusManager.current
    val firstField = if (customAddress) ConnectionField.Address else ConnectionField.ApiKey
    fun fieldModifier(field: ConnectionField): Modifier {
        val anchor = validation.anchor(field).fillMaxWidth()
        return if (field == firstField && initialFocus != null) anchor.focusRequester(initialFocus) else anchor
    }
    if (initialFocus != null) LaunchedEffect(initialFocus) {
        initialFocus.requestFocus()
    }
    val nextField = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Next) })
    val submitAction = if (sendAfterSaving) ImeAction.Send else ImeAction.Done
    val submit = KeyboardActions(onDone = { onDone() }, onSend = { onDone() })
    LaunchedEffect(showModel, reportedModelError) {
        if (showModel && reportedModelError != null) validation.reveal(ConnectionField.Model)
    }
    @Composable
    fun support(field: ConnectionField, hint: String? = null): (@Composable () -> Unit)? {
        val error = validation.error?.takeIf { it.field == field }
        return when {
            error != null -> {
                val message = errorText(error)
                ({ Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite }) })
            }
            hint != null -> ({ Text(hint) })
            else -> null
        }
    }

    if (customAddress) OutlinedTextField(
        value = address,
        onValueChange = changeAddress,
        modifier = fieldModifier(ConnectionField.Address),
        enabled = enabled,
        singleLine = true,
        label = { Text(addressLabel) },
        placeholder = { Text(addressPlaceholder) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
        keyboardActions = nextField,
        isError = validation.error?.field == ConnectionField.Address,
        supportingText = support(ConnectionField.Address),
    )
    Column {
        if (keyPage != null) {
            val uriHandler = LocalUriHandler.current
            var failed by remember(keyPage.url) { mutableStateOf(false) }
            TextButton(
                onClick = { failed = runCatching { uriHandler.openUri(keyPage.url) }.isFailure },
                enabled = enabled,
                modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp),
            ) { Text(keyPage.label) }
            if (failed) Text(
                keyPage.openError,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        OutlinedTextField(
            value = apiKey,
            onValueChange = changeKey,
            modifier = fieldModifier(ConnectionField.ApiKey),
            enabled = enabled,
            singleLine = true,
            label = { Text(keyLabel) },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = if (showModel) ImeAction.Next else submitAction,
            ),
            keyboardActions = if (showModel) nextField else submit,
            isError = validation.error?.field == ConnectionField.ApiKey,
            supportingText = support(ConnectionField.ApiKey, keyHint),
        )
    }
    if (showModel) OutlinedTextField(
        value = model,
        onValueChange = changeModel,
        modifier = fieldModifier(ConnectionField.Model),
        enabled = enabled,
        singleLine = true,
        label = { Text(modelLabel) },
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = submitAction),
        keyboardActions = submit,
        isError = validation.error?.field == ConnectionField.Model || reportedModelError != null,
        supportingText = support(ConnectionField.Model, reportedModelError),
    )
}

@Composable
internal fun ConnectionModelOptions(
    label: String,
    model: String,
    enabled: Boolean,
    onOpen: () -> Unit,
) {
    TextButton(onClick = onOpen, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
        Column {
            Text(label)
            Text(model, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun ConnectionStreamingToggle(
    checked: Boolean,
    enabled: Boolean,
    label: String,
    hint: String,
    change: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = change),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(label)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}
