package io.github.pasci199601815.gifdownloader.ui

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import io.github.pasci199601815.gifdownloader.BuildConfig
import io.github.pasci199601815.gifdownloader.R
import io.github.pasci199601815.gifdownloader.update.UpdateState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AboutPane(update: UpdateState, onCheck: () -> Unit) {
    val context = LocalContext.current
    var shown by remember { mutableStateOf<Library?>(null) }
    val appName = stringResource(R.string.app_name)

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(16.dp).testTag("aboutPane"),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(top = 8.dp).appear(0),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AppBadge(96.dp)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(appName, style = MaterialTheme.typography.headlineSmall)
                Hint(stringResource(R.string.version, BuildConfig.VERSION_NAME))
            }
            UpdateCheck(update, onCheck)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                TextButton({ context.openLink(BuildConfig.REPO_URL) }, Modifier.testTag("sourceCode")) {
                    Text(stringResource(R.string.source_code))
                }
                TextButton(
                    { shown = Library(appName, "Pascal Madlmayr", License.MIT, BuildConfig.REPO_URL) },
                    Modifier.testTag("appLicense"),
                ) {
                    Text(stringResource(R.string.license_mit))
                }
            }
        }
        Section(R.string.privacy_title, Modifier.appear(1)) {
            Text(stringResource(R.string.privacy), style = MaterialTheme.typography.bodyMedium)
        }
        Section(R.string.libraries, Modifier.appear(2)) { LibraryList(onShow = { shown = it }) }
    }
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
    Column {
        libraries.forEach { library ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button) { onShow(library) }
                    .padding(vertical = 8.dp)
                    .testTag("library"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(library.name, style = MaterialTheme.typography.bodyLarge)
                    Hint("${library.owner} · ${stringResource(library.license.label)}")
                }
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LicenseSheet(library: Library, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val text by produceState<List<String>?>(null, library) {
        value = withContext(Dispatchers.IO) { library.license.files.flatMap { context.readLicense(it) } }
    }
    // Opening the sheet before it has its full height would send it to the top first and then back to the middle.
    val paragraphs = text ?: return
    val sheet = rememberModalBottomSheetState()
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    val divider by animateColorAsState(
        if (list.canScrollBackward) MaterialTheme.colorScheme.outlineVariant else Color.Transparent,
        label = "divider",
    )
    ModalBottomSheet(onDismiss, Modifier.semantics { testTagsAsResourceId = true }, sheetState = sheet) {
        Row(Modifier.padding(start = 24.dp, end = 12.dp, bottom = 8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(
                    library.name,
                    Modifier.testTag("licenseTitle").semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                )
                Hint("${library.owner} · ${stringResource(library.license.label)}")
            }
            IconButton(
                onClick = { scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() } },
                IconButtonDefaults.shapes(),
                Modifier.testTag("closeLicense"),
            ) {
                Icon(Icons.Filled.Close, stringResource(R.string.close))
            }
        }
        HorizontalDivider(color = divider)
        LazyColumn(
            Modifier.testTag("license"),
            list,
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                TextButton({ context.openLink(library.url) }, contentPadding = PaddingValues(0.dp)) {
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
