package io.github.pasci199601815.gifdownloader.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.pasci199601815.gifdownloader.BuildConfig
import io.github.pasci199601815.gifdownloader.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class VersionChanges(val version: String, val changes: String)

/** Lists the changes of this version and of all versions before it. */
@Composable
internal fun ChangelogSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val versions by produceState<List<VersionChanges>?>(null) {
        value = withContext(Dispatchers.IO) { context.readChangelog() }
    }
    TextSheet(stringResource(R.string.changelog), subtitle = null, versions, onDismiss) {
        item { SheetLink(R.string.all_releases, "${BuildConfig.REPO_URL}/releases") }
        items(it) { (version, changes) ->
            Column(Modifier.padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.version, version),
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                )
                ChangeList(changes)
            }
        }
    }
}

@Composable
internal fun ChangeList(changes: String) {
    changes.lines().filter { it.isNotBlank() }.forEach { line ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (line.startsWith("- ")) Text("•", style = MaterialTheme.typography.bodyMedium)
            Text(line.removePrefix("- "), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Reads the CHANGELOG.md of the repository, which the build adds to the assets. */
internal fun Context.readChangelog(): List<VersionChanges> =
    assets.open("CHANGELOG.md").bufferedReader().use { it.readText() }
        .split(Regex("^## ", RegexOption.MULTILINE))
        .drop(1)
        .map { VersionChanges(it.substringBefore('\n').trim(), it.substringAfter('\n').trim()) }
