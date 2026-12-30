package io.github.pasci199601815.gifdownloader.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.pasci199601815.gifdownloader.R

private val shareSteps =
    listOf(R.string.help_share_1, R.string.help_share_2, R.string.help_share_3, R.string.help_share_4)
private val pasteSteps = listOf(R.string.help_paste_1, R.string.help_paste_2, R.string.help_paste_3)

@Composable
fun HelpPane(scroll: ScrollState) {
    Column(
        Modifier.verticalScroll(scroll).padding(16.dp).testTag("helpPane"),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Section(R.string.help_share, Modifier.appear(0)) { Steps(shareSteps, firstIndex = 1) }
        Section(R.string.help_paste, Modifier.appear(3)) { Steps(pasteSteps, firstIndex = 4) }
        Section(R.string.help_tips, Modifier.appear(6)) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Tip(Icons.Outlined.Place, R.string.help_folder, R.string.help_folder_text)
                Tip(Icons.Outlined.CheckCircle, R.string.help_ask, R.string.help_ask_text)
                Tip(Icons.AutoMirrored.Outlined.List, R.string.help_remove, R.string.help_remove_text)
                Tip(Icons.Outlined.Close, R.string.help_limits, R.string.help_limits_text)
            }
        }
    }
}

@Composable
private fun Steps(steps: List<Int>, firstIndex: Int) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            steps.forEachIndexed { index, step -> Step(index + 1, step, Modifier.appear(firstIndex + index)) }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Step(number: Int, @StringRes text: Int, modifier: Modifier) {
    Row(
        modifier.semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, MaterialShapes.Cookie9Sided.toShape()),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                number.toString(),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                style = MaterialTheme.typography.titleMedium,
            )
        }
        Text(stringResource(text), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun Tip(icon: ImageVector, @StringRes title: Int, @StringRes text: Int) {
    Row(
        Modifier.semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column {
            Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(text),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
