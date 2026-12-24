package io.github.pasci199601815.gifdownloader.ui

import android.text.format.DateUtils
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import io.github.pasci199601815.gifdownloader.BuildConfig
import io.github.pasci199601815.gifdownloader.R
import io.github.pasci199601815.gifdownloader.update.Update
import io.github.pasci199601815.gifdownloader.update.UpdateNotice
import io.github.pasci199601815.gifdownloader.update.UpdateState
import io.github.pasci199601815.gifdownloader.update.UpdateStep
import java.time.Instant
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateSheet(state: UpdateState.Available, onInstall: () -> Unit, onDismiss: () -> Unit) {
    val sheet = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    val scope = rememberCoroutineScope()

    ModalBottomSheet(onDismiss, Modifier.semantics { testTagsAsResourceId = true }, sheetState = sheet) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Entrance(0) { AppBadge(88.dp) }
            Entrance(1) {
                Text(
                    stringResource(R.string.update_title),
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall,
                )
            }
            Entrance(2) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Versions(state.update)
                    state.update.released?.let { ReleaseTime(it) }
                }
            }
            if (state.update.changelog.isNotEmpty()) {
                Entrance(3, Modifier.weight(1f, fill = false)) { Changelog(state.update.changelog) }
            }
            Entrance(4) {
                Actions(
                    state,
                    onInstall,
                    onLater = { scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() } },
                )
            }
        }
    }
}

/** Lets the parts of the sheet rise into place one after the other. */
@Composable
private fun Entrance(position: Int, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val visible = remember { MutableTransitionState(false).apply { targetState = true } }
    val delay = 80 + position * 60
    AnimatedVisibility(
        visible,
        modifier,
        enter = fadeIn(tween(300, delay)) + slideInVertically(tween(400, delay)) { it / 2 },
    ) {
        content()
    }
}

@Composable
private fun Versions(update: Update) {
    val context = LocalContext.current
    val openRelease = stringResource(R.string.update_open_release)
    val nudge by rememberInfiniteTransition(label = "versions").animateFloat(
        initialValue = -3f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "nudge",
    )
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            BuildConfig.VERSION_NAME,
            Modifier.testTag("oldVersion"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.titleLarge,
        )
        Icon(
            Icons.AutoMirrored.Filled.ArrowForward,
            stringResource(R.string.update_to),
            Modifier.graphicsLayer { translationX = nudge.dp.toPx() },
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(
            update.version.toString(),
            Modifier.testTag("newVersion"),
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.titleLarge,
        )
        Surface(
            onClick = { context.openLink(update.pageUrl) },
            modifier = Modifier.semantics { onClick(openRelease, null) },
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.secondaryContainer,
        ) {
            Text(
                update.commit,
                Modifier.padding(horizontal = 8.dp, vertical = 4.dp).testTag("commit"),
                fontFamily = FontFamily.Monospace,
                textDecoration = TextDecoration.Underline,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun ReleaseTime(time: Instant) {
    val text = DateUtils.formatDateTime(
        LocalContext.current,
        time.toEpochMilli(),
        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH,
    )
    Text(
        stringResource(R.string.update_released, text),
        Modifier.testTag("released"),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun Changelog(text: String) {
    Card(Modifier.fillMaxWidth()) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(16.dp).testTag("changelog"),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.changelog), style = MaterialTheme.typography.titleSmall)
            text.lines().filter { it.isNotBlank() }.forEach { line ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (line.startsWith("- ")) Text("•", style = MaterialTheme.typography.bodyMedium)
                    Text(line.removePrefix("- "), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Actions(state: UpdateState.Available, onInstall: () -> Unit, onLater: () -> Unit) {
    val context = LocalContext.current
    val allowed = remember(state) { context.packageManager.canRequestPackageInstalls() }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        state.notice?.let {
            Text(
                stringResource(it.text),
                Modifier.testTag("updateNotice"),
                color = if (it == UpdateNotice.SAVED) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
        }
        AnimatedContent(state.step, transitionSpec = contentChange(), contentKey = { it != null }, label = "install") { step ->
            if (step != null) {
                Progress(step)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!allowed) Hint(stringResource(R.string.update_allow))
                    Button(onInstall, ButtonDefaults.shapes(), Modifier.fillMaxWidth().testTag("install")) {
                        Text(stringResource(state.notice.button))
                    }
                }
            }
        }
        // Android offers no way to stop an install that has begun.
        if (state.step != UpdateStep.Installing) {
            TextButton(onLater, ButtonDefaults.shapes(), Modifier.testTag("later")) {
                Text(stringResource(if (state.step == null) R.string.later else R.string.cancel))
            }
        }
    }
}

@get:StringRes
private val UpdateNotice?.button
    get() = when (this) {
        null, UpdateNotice.SAVED -> R.string.install
        UpdateNotice.DOWNLOAD_FAILED -> R.string.retry
        UpdateNotice.NOT_INSTALLED, UpdateNotice.NO_STORAGE -> R.string.install_again
    }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Progress(step: UpdateStep) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when (step) {
            is UpdateStep.Downloading -> {
                val progress by animateFloatAsState(step.percent / 100f, label = "download")
                LinearWavyProgressIndicator({ progress }, Modifier.fillMaxWidth())
                Hint(stringResource(R.string.update_downloading, (progress * 100).toInt()))
            }
            UpdateStep.Installing -> {
                LinearWavyProgressIndicator(Modifier.fillMaxWidth())
                Hint(stringResource(R.string.update_installing))
            }
        }
    }
}
