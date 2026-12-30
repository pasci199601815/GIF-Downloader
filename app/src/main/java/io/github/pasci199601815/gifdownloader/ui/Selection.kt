package io.github.pasci199601815.gifdownloader.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.pasci199601815.gifdownloader.R
import io.github.pasci199601815.gifdownloader.shareGifs
import io.github.pasci199601815.gifdownloader.work.Conversion
import io.github.pasci199601815.gifdownloader.work.Gif

/** The GIFs that were not moved or deleted. */
fun List<Conversion>.availableGifs(): List<Gif> =
    flatMap { (it.state as? Conversion.State.Saved)?.gifs.orEmpty() }.filter { it.aspectRatio != null }

/** Replaces the top bar while the user selects conversions. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectionBar(
    selected: List<Conversion>,
    allSelected: Boolean,
    onSelectAll: () -> Unit,
    onRemove: (deleteGifs: Boolean) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val gifs = selected.availableGifs()
    var isAsking by rememberSaveable { mutableStateOf(false) }

    TopAppBar(
        modifier = modifier.testTag("selectionBar"),
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
        navigationIcon = {
            BarButton(rememberVectorPainter(Icons.Filled.Close), R.string.selection_end, "endSelection", onClick = onClose)
        },
        title = {
            Text(
                if (selected.isEmpty()) {
                    stringResource(R.string.selection_none)
                } else {
                    pluralStringResource(R.plurals.selection_count, selected.size, selected.size)
                },
                Modifier.testTag("selectionCount").semantics { liveRegion = LiveRegionMode.Polite },
                autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = MaterialTheme.typography.titleLarge.fontSize),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        actions = {
            BarButton(
                painterResource(R.drawable.ic_select_all),
                if (allSelected) R.string.selection_clear else R.string.selection_all,
                "selectAll",
                onClick = onSelectAll,
            )
            BarButton(rememberVectorPainter(Icons.Filled.Share), R.string.share, "shareSelected", enabled = gifs.isNotEmpty()) {
                context.startOrExplain(shareGifs(gifs.map { it.uri }))
                onClose()
            }
            TextButton({ isAsking = true }, Modifier.testTag("remove"), enabled = selected.isNotEmpty()) {
                Text(stringResource(R.string.remove))
            }
        },
    )
    if (isAsking && selected.isNotEmpty()) {
        RemoveDialog(
            entries = selected.size,
            gifs = gifs.size,
            onRemove = {
                isAsking = false
                onRemove(it)
            },
            onDismiss = { isAsking = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BarButton(icon: Painter, title: Int, tag: String, enabled: Boolean = true, onClick: () -> Unit) {
    TooltipBox(
        TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
        tooltip = { PlainTooltip { Text(stringResource(title)) } },
        state = rememberTooltipState(),
    ) {
        IconButton(onClick, IconButtonDefaults.shapes(), Modifier.testTag(tag), enabled) { Icon(icon, stringResource(title)) }
    }
}

@Composable
private fun RemoveDialog(entries: Int, gifs: Int, onRemove: (deleteGifs: Boolean) -> Unit, onDismiss: () -> Unit) {
    var deleteGifs by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismiss,
        modifier = Modifier.semantics { testTagsAsResourceId = true },
        title = { Text(pluralStringResource(R.plurals.remove_title, entries, entries)) },
        text = if (gifs == 0) {
            null
        } else {
            {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .toggleable(deleteGifs, role = Role.Checkbox) { deleteGifs = it }
                        .heightIn(min = 56.dp)
                        .testTag("deleteGifs"),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(deleteGifs, onCheckedChange = null)
                    Text(
                        pluralStringResource(R.plurals.remove_gifs, gifs, gifs),
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                { onRemove(deleteGifs) },
                Modifier.testTag("confirmRemove"),
                colors = if (deleteGifs) {
                    ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                } else {
                    ButtonDefaults.textButtonColors()
                },
            ) {
                Text(stringResource(R.string.remove))
            }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Runs [onHold] anywhere on the content, and keeps the buttons in it from reacting when the finger lifts. */
@Composable
fun Modifier.holdable(onHold: (() -> Unit)?): Modifier {
    val haptics = LocalHapticFeedback.current
    val label = stringResource(R.string.select)
    val hold by rememberUpdatedState(onHold)
    return pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (hold == null) return@awaitEachGesture
            // Compose's own detectors give up here, because the buttons claim the touch first.
            val endedEarly = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                do {
                    val finger = awaitPointerEvent().changes.find { it.id == down.id }
                } while (finger != null && finger.pressed && (finger.position - down.position).getDistance() < viewConfiguration.touchSlop)
            }
            if (endedEarly != null) return@awaitEachGesture
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            hold?.invoke()
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                event.changes.forEach { it.consume() }
            } while (event.changes.any { it.pressed })
        }
    }.semantics {
        if (onHold != null) {
            onLongClick(label) {
                onHold()
                true
            }
        }
    }
}

/** Shows in the corner of a card whether it is selected. [selected] is null while nothing can be selected. */
@Composable
fun SelectionMark(selected: Boolean?, modifier: Modifier = Modifier) {
    AnimatedVisibility(selected != null, modifier, enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
        val colors = MaterialTheme.colorScheme
        val background by animateColorAsState(
            if (selected == true) colors.surface else colors.surface.copy(alpha = 0.7f),
            label = "mark",
        )
        Box(Modifier.size(28.dp).background(background, CircleShape)) {
            if (selected == true) {
                Icon(Icons.Filled.CheckCircle, null, Modifier.fillMaxSize(), colors.primary)
            } else {
                Box(Modifier.fillMaxSize().border(2.dp, colors.outline, CircleShape))
            }
        }
    }
}
