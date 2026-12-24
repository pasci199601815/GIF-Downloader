package io.github.pasci199601815.gifdownloader.ui

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import io.github.pasci199601815.gifdownloader.BuildConfig
import io.github.pasci199601815.gifdownloader.R
import io.github.pasci199601815.gifdownloader.update.UpdateState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AboutSection(update: UpdateState, onCheck: () -> Unit) {
    val links = LocalUriHandler.current
    var shown by remember { mutableStateOf<Library?>(null) }
    val appName = stringResource(R.string.app_name)

    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        AppBadge(56.dp)
        Column {
            Text(appName, style = MaterialTheme.typography.titleMedium)
            Hint(stringResource(R.string.version, BuildConfig.VERSION_NAME))
        }
    }
    UpdateCheck(update, onCheck)
    Hint(stringResource(R.string.privacy))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton({ links.openUri(BuildConfig.REPO_URL) }, Modifier.testTag("sourceCode")) {
            Text(stringResource(R.string.source_code))
        }
        TextButton(
            { shown = Library(appName, "Pascal Madlmayr", License.MIT, BuildConfig.REPO_URL) },
            Modifier.testTag("appLicense"),
        ) {
            Text(stringResource(R.string.license_mit))
        }
    }
    LibraryList(onShow = { shown = it })
    shown?.let { LicenseSheet(it, onDismiss = { shown = null }) }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun UpdateCheck(state: UpdateState, onCheck: () -> Unit) {
    val checking = state is UpdateState.Checking
    FilledTonalButton(
        onClick = onCheck,
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier.testTag("checkUpdate"),
        enabled = !checking,
    ) {
        AnimatedContent(state, transitionSpec = contentChange(), contentKey = { it::class }, label = "updateIcon") {
            when (it) {
                is UpdateState.Checking -> LoadingIndicator(Modifier.size(24.dp))
                is UpdateState.UpToDate -> Icon(Icons.Filled.CheckCircle, null, Modifier.size(20.dp))
                is UpdateState.CheckFailed -> Icon(Icons.Filled.Warning, null, Modifier.size(20.dp))
                else -> Icon(Icons.Filled.Refresh, null, Modifier.size(20.dp))
            }
        }
        AnimatedContent(
            when (state) {
                is UpdateState.Checking -> R.string.update_checking
                is UpdateState.UpToDate -> R.string.update_none
                is UpdateState.CheckFailed -> R.string.update_check_failed
                else -> R.string.update_check
            },
            Modifier.padding(start = 8.dp),
            transitionSpec = textChange(),
            label = "updateText",
        ) {
            Text(stringResource(it), Modifier.testTag("updateStatus"))
        }
    }
}

@Composable
private fun LibraryList(onShow: (Library) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val turn by animateFloatAsState(if (open) 180f else 0f, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "arrow")
    val list = remember { BringIntoViewRequester() }
    var height by remember { mutableIntStateOf(0) }
    val peek = with(LocalDensity.current) { 240.dp.toPx() }
    // Follows the list while it grows, so that opening it at the bottom of the screen shows something.
    LaunchedEffect(open, height) {
        if (open) list.bringIntoView(Rect(0f, 0f, 1f, minOf(height.toFloat(), peek)))
    }
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(role = Role.Button) { open = !open }
                .padding(vertical = 12.dp)
                .testTag("libraries"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.libraries), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, Modifier.rotate(turn))
        }
        AnimatedVisibility(
            open,
            Modifier.bringIntoViewRequester(list).onSizeChanged { height = it.height },
            enter = expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) + fadeIn(),
            exit = shrinkVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) + fadeOut(),
        ) {
            Column {
                libraries.forEach { library ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(role = Role.Button) { onShow(library) }
                            .padding(vertical = 8.dp)
                            .testTag("library"),
                    ) {
                        Text(library.name, style = MaterialTheme.typography.bodyMedium)
                        Hint("${library.owner} · ${stringResource(library.license.label)}")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LicenseSheet(library: Library, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val links = LocalUriHandler.current
    val text by produceState<List<String>?>(null, library) {
        value = withContext(Dispatchers.IO) { library.license.files.flatMap { context.readLicense(it) } }
    }
    // Opening the sheet before it has its full height would send it to the top first and then back to the middle.
    val paragraphs = text ?: return
    ModalBottomSheet(onDismiss, Modifier.semantics { testTagsAsResourceId = true }) {
        LazyColumn(
            Modifier.testTag("license"),
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(library.name, style = MaterialTheme.typography.titleLarge)
                Hint("${library.owner} · ${stringResource(library.license.label)}")
                TextButton({ links.openUri(library.url) }, contentPadding = PaddingValues(0.dp)) {
                    Text(stringResource(R.string.project_page))
                }
            }
            items(paragraphs) { Hint(it) }
        }
    }
}

/** Joins the hard-wrapped lines, so that paragraphs fit any screen width. */
private fun Context.readLicense(name: String): List<String> =
    assets.open("licenses/$name.txt").bufferedReader().use { it.readText() }
        .split(Regex("\\n\\s*\\n"))
        .map { paragraph -> paragraph.lines().joinToString(" ") { it.trim() }.trim() }
        .filter { it.isNotEmpty() }
