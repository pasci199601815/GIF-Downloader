package io.github.pasci199601815.gifdownloader.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.text.format.DateUtils
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import io.github.pasci199601815.gifdownloader.R
import io.github.pasci199601815.gifdownloader.openGif
import io.github.pasci199601815.gifdownloader.shareGifs
import io.github.pasci199601815.gifdownloader.work.Conversion
import io.github.pasci199601815.gifdownloader.work.Conversion.State
import io.github.pasci199601815.gifdownloader.work.Gif
import io.github.pasci199601815.gifdownloader.work.label
import kotlinx.coroutines.launch

@Composable
fun HomePane(
    viewModel: MainViewModel,
    conversions: List<Conversion>?,
    list: LazyListState,
    onConvert: (String) -> Boolean,
) {
    LazyColumn(
        Modifier.fillMaxSize(),
        list,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        // Loads GIFs shortly before they come into view.
        cacheWindow = LazyLayoutCacheWindow(aheadFraction = 1f, behindFraction = 1f),
    ) {
        item(key = "form") { LinkForm(viewModel, onConvert, enabled = viewModel.selection == null) }
        if (conversions == null) return@LazyColumn
        if (conversions.isEmpty()) {
            item(key = "empty") { EmptyHint(Modifier.animateItem()) }
        } else {
            item(key = "history") {
                HistoryHeader(
                    canSelect = viewModel.selection == null && conversions.any { it.isFinished },
                    onSelect = viewModel::startSelection,
                    Modifier.animateItem(),
                )
            }
            items(conversions, key = { it.id }) { conversion ->
                ConversionCard(
                    conversion,
                    selected = viewModel.selection?.takeIf { conversion.isFinished }?.contains(conversion.id),
                    enabled = viewModel.selection == null,
                    onSelect = {
                        if (viewModel.selection == null) {
                            viewModel.startSelection(conversion.id)
                        } else {
                            viewModel.toggleSelected(conversion.id)
                        }
                    },
                    onRetry = { onConvert(conversion.link) },
                    onCancel = { viewModel.cancel(conversion.id) },
                    Modifier.animateItem(),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LinkForm(viewModel: MainViewModel, onConvert: (String) -> Boolean, enabled: Boolean) {
    val clipboard = LocalClipboard.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val convert = {
        if (onConvert(viewModel.link)) focus.clearFocus() else viewModel.checkLink()
    }

    Column(
        Modifier.animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = viewModel.link,
            onValueChange = viewModel::editLink,
            modifier = Modifier.fillMaxWidth().testTag("link"),
            enabled = enabled,
            label = { Text(stringResource(R.string.link_label)) },
            trailingIcon = {
                AnimatedContent(
                    viewModel.link.isEmpty(),
                    Modifier.padding(end = 4.dp),
                    transitionSpec = contentChange(),
                    contentAlignment = Alignment.CenterEnd,
                    label = "linkAction",
                ) { isEmpty ->
                    if (isEmpty) {
                        TextButton(
                            onClick = {
                                scope.launch {
                                    val clip = clipboard.getClipEntry()?.clipData
                                    clip?.getItemAt(0)?.text?.let { viewModel.editLink(it.toString()) }
                                }
                            },
                            Modifier.testTag("paste"),
                            enabled = enabled,
                        ) {
                            Text(stringResource(R.string.paste))
                        }
                    } else {
                        IconButton(
                            onClick = { viewModel.editLink("") },
                            IconButtonDefaults.shapes(),
                            Modifier.testTag("clearLink"),
                            enabled = enabled,
                        ) {
                            Icon(Icons.Filled.Close, stringResource(R.string.clear_link))
                        }
                    }
                }
            },
            supportingText = if (viewModel.isBadLink) {
                { Text(stringResource(R.string.error_bad_link), Modifier.testTag("linkError")) }
            } else {
                null
            },
            isError = viewModel.isBadLink,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { convert() }),
            singleLine = true,
            shape = MaterialTheme.shapes.large,
        )
        Button(
            convert,
            ButtonDefaults.shapes(),
            Modifier.fillMaxWidth().testTag("convert"),
            enabled = enabled && viewModel.link.isNotBlank(),
        ) {
            Text(stringResource(R.string.convert))
        }
    }
}

@Composable
private fun EmptyHint(modifier: Modifier) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 48.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AppBadge(120.dp, Modifier.padding(bottom = 16.dp))
        Text(stringResource(R.string.empty_title), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(R.string.empty_text),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun HistoryHeader(canSelect: Boolean, onSelect: () -> Unit, modifier: Modifier) {
    // Keeps its height when the button goes away, so that the list does not move.
    Row(modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.history),
            Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
        )
        AnimatedVisibility(canSelect, enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
            TextButton(onSelect, Modifier.testTag("select")) { Text(stringResource(R.string.select)) }
        }
    }
}

/** [selected] is null unless the card can be selected right now. [enabled] is false while the user selects cards. */
@Composable
private fun ConversionCard(
    conversion: Conversion,
    selected: Boolean?,
    enabled: Boolean,
    onSelect: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier,
) {
    val color by animateColorAsState(
        MaterialTheme.colorScheme.run { if (selected == true) secondaryContainer else surfaceContainerHighest },
        label = "card",
    )
    val shape = MaterialTheme.shapes.medium
    Card(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .holdable(onSelect.takeIf { enabled && conversion.isFinished })
            .then(if (selected == null) Modifier else Modifier.toggleable(selected, role = Role.Checkbox) { onSelect() })
            .testTag("conversion"),
        shape,
        CardDefaults.cardColors(color),
    ) {
        Box {
            CardContent(conversion, enabled, onRetry, onCancel)
            SelectionMark(selected, Modifier.align(Alignment.TopEnd).padding(8.dp))
        }
    }
}

@Composable
private fun CardContent(conversion: Conversion, enabled: Boolean, onRetry: () -> Unit, onCancel: () -> Unit) {
    val state = conversion.state
    Column(
        Modifier.animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (state is State.Saved) {
            val previews = state.gifs.map { key(it) { loadPreview(it) } }
            Previews(state.gifs, previews, enabled)
            Status(state)
            PreviewHint(previews, enabled)
        } else {
            Status(state)
        }
        AnimatedVisibility(state is State.Running) { Progress((state as? State.Running)?.percent) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { Source(conversion, enabled) }
            AnimatedContent(
                state.takeIf { enabled },
                transitionSpec = contentChange(),
                contentKey = { it?.let { state -> state.isFinished to (state is State.Saved) } },
                label = "actions",
            ) {
                if (it != null) Actions(it, onRetry, onCancel)
            }
        }
    }
}

/** Shows a single GIF large and several GIFs in two columns. */
@Composable
private fun Previews(gifs: List<Gif>, previews: List<Preview>, enabled: Boolean) {
    val context = LocalContext.current
    val columns = if (gifs.size == 1) 1 else 2
    gifs.withIndex().chunked(columns).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            row.forEach { (index, gif) ->
                GifPreview(
                    gif,
                    previews[index],
                    "preview$index",
                    onOpen = { context.startOrExplain(openGif(gif.uri)) }.takeIf { enabled },
                    Modifier.weight(1f),
                )
            }
            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun PreviewHint(previews: List<Preview>, enabled: Boolean) {
    val text = when {
        previews.all { it is Preview.Gone } -> pluralStringResource(R.plurals.gifs_gone, previews.size)
        !enabled -> stringResource(R.string.select_hint)
        else -> pluralStringResource(R.plurals.open_hint, previews.size)
    }
    Text(
        text,
        Modifier.testTag("previewHint"),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
    )
}

/** Leads back to the post on X. */
@Composable
private fun Source(conversion: Conversion, enabled: Boolean) {
    val context = LocalContext.current
    Row(
        Modifier
            .clip(MaterialTheme.shapes.small)
            .clickable(enabled, stringResource(R.string.open_post), role = Role.Button) {
                context.openLink(conversion.link)
            }
            .heightIn(min = 48.dp)
            .testTag("source"),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            sourceText(conversion),
            Modifier.weight(1f, fill = false),
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(painterResource(R.drawable.ic_open_in_new), null, Modifier.size(16.dp), MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun sourceText(conversion: Conversion): String {
    val saved = conversion.state as? State.Saved
    val author = saved?.author ?: return conversion.link.removePrefix("https://")
    val postedAt = saved.postedAt ?: return stringResource(R.string.source_author, author)
    val date = DateUtils.formatDateTime(
        LocalContext.current,
        postedAt.toEpochMilli(),
        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR or DateUtils.FORMAT_ABBREV_MONTH,
    )
    return stringResource(R.string.source_author_date, author, date)
}

@Composable
private fun Status(state: State) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        AnimatedVisibility(
            state is State.Saved,
            enter = scaleIn(MaterialTheme.motionScheme.slowSpatialSpec()) + fadeIn(),
        ) {
            Icon(Icons.Filled.CheckCircle, null, Modifier.size(20.dp), MaterialTheme.colorScheme.primary)
        }
        AnimatedContent(
            state,
            transitionSpec = textChange(),
            contentKey = { if (it is State.Running) it.stage else it },
            label = "status",
        ) {
            Text(
                statusText(it),
                Modifier.testTag("status"),
                color = if (it is State.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleSmall,
            )
        }
    }
}

@Composable
private fun Actions(state: State, onRetry: () -> Unit, onCancel: () -> Unit) {
    val context = LocalContext.current
    Row {
        when (state) {
            is State.Waiting, is State.Running ->
                TextButton(onCancel, Modifier.testTag("cancel")) { Text(stringResource(R.string.cancel)) }
            is State.Failed, is State.Cancelled ->
                TextButton(onRetry, Modifier.testTag("retry")) { Text(stringResource(R.string.retry)) }
            is State.Saved -> if (state.availableGifs.isNotEmpty()) {
                TextButton(
                    { context.startOrExplain(shareGifs(state.availableGifs.map { it.uri })) },
                    Modifier.testTag("share"),
                ) {
                    Text(stringResource(R.string.share))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Progress(percent: Int?) {
    if (percent == null) {
        LinearWavyProgressIndicator(Modifier.fillMaxWidth())
    } else {
        val progress by animateFloatAsState(percent / 100f, label = "progress")
        LinearWavyProgressIndicator({ progress }, Modifier.fillMaxWidth())
    }
}

@Composable
private fun statusText(state: State): String = when (state) {
    is State.Waiting -> stringResource(R.string.status_waiting)
    is State.Running -> stringResource(state.stage.label)
    is State.Saved -> pluralStringResource(R.plurals.status_saved, state.gifs.size, state.gifs.size)
    is State.Failed -> stringResource(state.error.message)
    is State.Cancelled -> stringResource(R.string.status_cancelled)
}

internal val Conversion.isFinished get() = state.isFinished

private val State.isFinished get() = this !is State.Waiting && this !is State.Running

internal fun Context.openLink(url: String) = startOrExplain(Intent(Intent.ACTION_VIEW, url.toUri()))

internal fun Context.startOrExplain(intent: Intent) {
    val problem = try {
        startActivity(intent)
        return
    } catch (_: ActivityNotFoundException) {
        R.string.no_app
    } catch (_: SecurityException) {
        // Deleting a chosen folder also removes the app's access to the GIFs in it.
        R.string.gif_gone
    }
    Toast.makeText(this, problem, Toast.LENGTH_LONG).show()
}
