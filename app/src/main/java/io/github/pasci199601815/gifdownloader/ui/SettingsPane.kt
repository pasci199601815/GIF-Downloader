package io.github.pasci199601815.gifdownloader.ui

import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import io.github.pasci199601815.gifdownloader.R
import io.github.pasci199601815.gifdownloader.settings.FrameRate
import io.github.pasci199601815.gifdownloader.settings.Quality
import io.github.pasci199601815.gifdownloader.settings.Settings
import io.github.pasci199601815.gifdownloader.settings.ThemeMode

@Composable
fun SettingsPane(scroll: ScrollState, viewModel: MainViewModel, settings: Settings) {
    Column(
        Modifier.verticalScroll(scroll).padding(16.dp).testTag("settingsPane"),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        GifOptions(viewModel, settings)
        Section(R.string.sharing) {
            SwitchRow(
                R.string.ask_before_saving,
                R.string.ask_before_saving_hint,
                settings.askBeforeSaving,
                Modifier.testTag("askBeforeSaving"),
            ) { viewModel.setAskBeforeSaving(it) }
        }
        Section(R.string.theme) {
            Choices(ThemeMode.entries, settings.theme, ThemeMode::label, viewModel::setTheme)
        }
        Section(R.string.updates) {
            SwitchRow(
                R.string.update_automatic,
                R.string.update_automatic_hint,
                settings.checkForUpdates,
                Modifier.testTag("checkForUpdates"),
            ) { viewModel.setCheckForUpdates(it) }
        }
    }
}

/** The settings that apply to each GIF, shared with [AskSheet]. */
@Composable
fun GifOptions(viewModel: MainViewModel, settings: Settings) {
    Section(R.string.quality) {
        Column(Modifier.selectableGroup()) {
            Quality.entries.forEach { quality ->
                QualityRow(quality, quality == settings.quality) { viewModel.setQuality(quality) }
            }
        }
    }
    Section(R.string.frame_rate) {
        Choices(FrameRate.entries, settings.frameRate, FrameRate::label, viewModel::setFrameRate)
        Hint(stringResource(R.string.frame_rate_hint))
    }
    Section(R.string.folder) { FolderChoice(settings.folder, viewModel::setFolder) }
}

@Composable
private fun SwitchRow(
    @StringRes title: Int,
    @StringRes hint: Int,
    checked: Boolean,
    modifier: Modifier = Modifier,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
            Hint(stringResource(hint))
        }
        Switch(checked, onCheckedChange = null)
    }
}

@Composable
fun Section(@StringRes title: Int, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(title),
            Modifier.semantics { heading() },
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.titleMedium,
        )
        content()
    }
}

@Composable
fun Hint(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun QualityRow(quality: Quality, selected: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .testTag(quality.name)
            .selectable(selected, role = Role.RadioButton, onClick = onSelect)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected, onClick = null)
        Column {
            Text(stringResource(quality.label), style = MaterialTheme.typography.bodyLarge)
            Hint(stringResource(quality.description))
        }
    }
}

@Composable
private fun <T : Enum<T>> Choices(values: List<T>, selected: T, label: (T) -> Int, onSelect: (T) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        values.forEachIndexed { index, value ->
            SegmentedButton(
                selected = value == selected,
                onClick = { onSelect(value) },
                shape = SegmentedButtonDefaults.itemShape(index, values.size),
                modifier = Modifier.testTag(value.name),
                icon = {},
            ) {
                Text(stringResource(label(value)), maxLines = 1)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FolderChoice(folder: String?, onChange: (Uri?) -> Unit) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) onChange(uri)
    }
    val name = folder?.let { DocumentsContract.getTreeDocumentId(it.toUri()).substringAfter(':').ifEmpty { "/" } }
    AnimatedContent(name ?: stringResource(R.string.folder_default), transitionSpec = textChange(), label = "folder") {
        Text(it, Modifier.testTag("folder"))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton({ picker.launch(folder?.toUri()) }, ButtonDefaults.shapes(), Modifier.testTag("chooseFolder")) {
            Text(stringResource(R.string.folder_change))
        }
        AnimatedVisibility(folder != null, enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
            TextButton(onClick = { onChange(null) }, Modifier.testTag("resetFolder")) {
                Text(stringResource(R.string.folder_reset))
            }
        }
    }
}
