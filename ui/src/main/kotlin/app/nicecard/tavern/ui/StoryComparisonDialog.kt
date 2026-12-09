package app.nicecard.tavern.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.nicecard.tavern.ChatImage
import app.nicecard.tavern.StoryComparison
import app.nicecard.tavern.StoryComparisonMessage
import kotlinx.coroutines.CancellationException

internal data class StoryComparisonLabels(
    val title: String,
    val shared: (Int) -> String,
    val same: String,
    val end: String,
    val missingText: String,
    val openCurrent: String,
    val openOther: String,
    val back: String,
    val loading: String,
    val failed: String,
)

@Composable
internal fun <Key : Any> StoryComparisonDialog(
    currentTitle: String,
    otherTitle: String,
    labels: StoryComparisonLabels,
    enabled: Boolean,
    load: suspend () -> StoryComparison<Key>,
    close: () -> Unit,
    openCurrent: (Key?) -> Unit,
    openOther: (Key?) -> Unit,
    imagePreviews: @Composable (List<ChatImage>) -> Unit,
) {
    val result by produceState<Result<StoryComparison<Key>>?>(null) {
        value = try {
            Result.success(load())
        } catch (failure: Exception) {
            if (failure is CancellationException) throw failure
            Result.failure(failure)
        }
    }
    AlertDialog(
        onDismissRequest = close,
        modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth(0.92f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(labels.title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when {
                    result == null -> {
                        Text(labels.loading, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    result?.isFailure == true -> Text(
                        labels.failed,
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        color = MaterialTheme.colorScheme.error,
                    )
                    else -> result?.getOrNull()?.let { comparison ->
                        val same = comparison.current.firstDifference == null && comparison.other.firstDifference == null
                        Text(if (same) labels.same else labels.shared(comparison.sharedMessages))
                        BoxWithConstraints(Modifier.fillMaxWidth()) {
                            if (maxWidth >= 520.dp) {
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    ComparisonSide(currentTitle, comparison.current.firstDifference, labels,
                                        showEnd = !same, imagePreviews = imagePreviews, modifier = Modifier.weight(1f))
                                    ComparisonSide(otherTitle, comparison.other.firstDifference, labels,
                                        showEnd = !same, imagePreviews = imagePreviews, modifier = Modifier.weight(1f))
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    ComparisonSide(currentTitle, comparison.current.firstDifference, labels,
                                        showEnd = !same, imagePreviews = imagePreviews)
                                    ComparisonSide(otherTitle, comparison.other.firstDifference, labels,
                                        showEnd = !same, imagePreviews = imagePreviews)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                result?.getOrNull()?.let { comparison ->
                    TextButton(
                        onClick = { openCurrent(comparison.current.openAt) },
                        enabled = enabled,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(labels.openCurrent) }
                    TextButton(
                        onClick = { openOther(comparison.other.openAt) },
                        enabled = enabled,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(labels.openOther) }
                }
                TextButton(onClick = close, modifier = Modifier.heightIn(min = 48.dp)) { Text(labels.back) }
            }
        },
    )
}

@Composable
private fun ComparisonSide(
    title: String,
    message: StoryComparisonMessage?,
    labels: StoryComparisonLabels,
    showEnd: Boolean,
    imagePreviews: @Composable (List<ChatImage>) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier.fillMaxWidth(), MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, Modifier.semantics { heading() }, maxLines = 2, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleSmall)
            if (message == null) {
                if (showEnd) Text(labels.end, style = MaterialTheme.typography.bodyMedium)
            } else {
                Text(message.speaker, style = MaterialTheme.typography.labelMedium)
                val difference = message.textDifference
                if (difference != null) {
                    val colors = MaterialTheme.colorScheme
                    Text(
                        buildAnnotatedString {
                            append(difference.before)
                            withStyle(SpanStyle(
                                color = colors.onTertiaryContainer,
                                background = colors.tertiaryContainer,
                                fontWeight = FontWeight.SemiBold,
                            )) {
                                append(difference.changed.ifEmpty { labels.missingText })
                            }
                            append(difference.after)
                        },
                        maxLines = 5,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else if (message.content.isNotBlank()) {
                    Text(
                        message.content.take(1600).dropLastWhile(Char::isHighSurrogate),
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (message.images.isNotEmpty()) imagePreviews(message.images)
            }
        }
    }
}
