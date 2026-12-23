package com.twittergifconverter.android.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.twittergifconverter.android.R
import com.twittergifconverter.android.save.GifStore
import com.twittergifconverter.android.work.Conversion
import com.twittergifconverter.android.work.Conversion.State
import com.twittergifconverter.android.work.label
import kotlinx.coroutines.launch

@Composable
fun HomePane(viewModel: MainViewModel, conversions: List<Conversion>, onConvert: (String) -> Boolean) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { LinkForm(viewModel, onConvert) }
        if (conversions.isEmpty()) {
            item { EmptyHint() }
        } else {
            item { RecentHeader(canClear = conversions.any { it.isFinished }, viewModel::clearFinished) }
            items(conversions, key = { it.id }) { conversion ->
                ConversionCard(
                    conversion,
                    onRetry = { onConvert(conversion.link) },
                    onCancel = { viewModel.cancel(conversion.id) },
                )
            }
        }
    }
}

@Composable
private fun LinkForm(viewModel: MainViewModel, onConvert: (String) -> Boolean) {
    val clipboard = LocalClipboard.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val convert = {
        if (onConvert(viewModel.link)) focus.clearFocus() else viewModel.showBadLink(viewModel.link)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = viewModel.link,
            onValueChange = viewModel::editLink,
            modifier = Modifier.fillMaxWidth().testTag("link"),
            label = { Text(stringResource(R.string.link_label)) },
            trailingIcon = {
                TextButton(
                    onClick = {
                        scope.launch {
                            val clip = clipboard.getClipEntry()?.clipData
                            clip?.getItemAt(0)?.text?.let { viewModel.editLink(it.toString()) }
                        }
                    },
                    Modifier.padding(end = 4.dp).testTag("paste"),
                ) {
                    Text(stringResource(R.string.paste))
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
        )
        Button(onClick = convert, Modifier.fillMaxWidth().testTag("convert"), enabled = viewModel.link.isNotBlank()) {
            Text(stringResource(R.string.convert))
        }
    }
}

@Composable
private fun EmptyHint() {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 48.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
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
private fun RecentHeader(canClear: Boolean, onClear: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.recent),
            Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
        )
        if (canClear) {
            TextButton(onClear, Modifier.testTag("clear")) { Text(stringResource(R.string.clear)) }
        }
    }
}

@Composable
private fun ConversionCard(conversion: Conversion, onRetry: () -> Unit, onCancel: () -> Unit) {
    val context = LocalContext.current
    Card(Modifier.fillMaxWidth().testTag("conversion")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val state = conversion.state
            if (state is State.Saved) state.gifs.forEach { GifPreview(it) }
            Text(
                statusText(state),
                Modifier.testTag("status"),
                color = if (state is State.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                conversion.link.removePrefix("https://"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (state is State.Running) Progress(state.percent)
            Row(Modifier.align(Alignment.End)) {
                when (state) {
                    is State.Waiting, is State.Running ->
                        TextButton(onCancel, Modifier.testTag("cancel")) { Text(stringResource(R.string.cancel)) }
                    is State.Failed, is State.Cancelled ->
                        TextButton(onRetry, Modifier.testTag("retry")) { Text(stringResource(R.string.retry)) }
                    is State.Saved -> {
                        TextButton({ context.openGif(state.gifs.first()) }, Modifier.testTag("open")) {
                            Text(stringResource(R.string.open))
                        }
                        TextButton({ context.shareGifs(state.gifs) }, Modifier.testTag("share")) {
                            Text(stringResource(R.string.share))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Progress(percent: Int?) {
    if (percent == null) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
    } else {
        LinearProgressIndicator({ percent / 100f }, Modifier.fillMaxWidth())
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

private val Conversion.isFinished get() = state !is State.Waiting && state !is State.Running

private fun Context.openGif(uri: Uri) {
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, GifStore.MIME_TYPE)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    startOrExplain(intent)
}

private fun Context.shareGifs(uris: List<Uri>) {
    val intent = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris.first())
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
    }
    intent.type = GifStore.MIME_TYPE
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    intent.clipData = ClipData.newRawUri(null, uris.first()).apply {
        uris.drop(1).forEach { addItem(ClipData.Item(it)) }
    }
    startOrExplain(Intent.createChooser(intent, null))
}

private fun Context.startOrExplain(intent: Intent) {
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
