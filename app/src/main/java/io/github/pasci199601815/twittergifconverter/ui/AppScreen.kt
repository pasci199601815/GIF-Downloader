package io.github.pasci199601815.twittergifconverter.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.pasci199601815.twittergifconverter.R
import io.github.pasci199601815.twittergifconverter.settings.Settings
import io.github.pasci199601815.twittergifconverter.update.UpdateState
import io.github.pasci199601815.twittergifconverter.work.Conversion

/** One screen at a time on phones; GIFs and settings side by side on an unfolded screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppScreen(
    viewModel: MainViewModel,
    settings: Settings,
    conversions: List<Conversion>,
    onConvert: (String) -> Boolean,
) {
    val update by viewModel.update.collectAsStateWithLifecycle()
    // Kept here so that the list is still scrolled to the same place after a visit to the settings.
    val homeList = rememberLazyListState()
    var settingsOpen by rememberSaveable { mutableStateOf(false) }

    BoxWithConstraints(Modifier.fillMaxSize().semantics { testTagsAsResourceId = true }) {
        val wide = maxWidth >= 600.dp
        val showSettingsOnly = settingsOpen && !wide
        BackHandler(enabled = showSettingsOnly) { settingsOpen = false }

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = {
                        AnimatedContent(showSettingsOnly, transitionSpec = textChange(), label = "title") {
                            Text(stringResource(if (it) R.string.settings else R.string.app_name))
                        }
                    },
                    navigationIcon = {
                        AnimatedVisibility(showSettingsOnly, enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
                            IconButton(onClick = { settingsOpen = false }, Modifier.testTag("back")) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                            }
                        }
                    },
                    actions = {
                        AnimatedVisibility(
                            !wide && !settingsOpen,
                            enter = fadeIn() + scaleIn(),
                            exit = fadeOut() + scaleOut(),
                        ) {
                            IconButton(onClick = { settingsOpen = true }, Modifier.testTag("settings")) {
                                Icon(Icons.Filled.Settings, stringResource(R.string.settings))
                            }
                        }
                    },
                )
            },
        ) { padding ->
            val forward = screenChange(forward = true)
            val back = screenChange(forward = false)
            AnimatedContent(
                showSettingsOnly,
                Modifier.padding(padding),
                transitionSpec = { if (targetState) forward else back },
                label = "screen",
            ) { settingsOnly ->
                Row {
                    if (!settingsOnly) {
                        Box(Modifier.weight(1f).fillMaxHeight()) {
                            HomePane(viewModel, conversions, homeList, onConvert)
                        }
                    }
                    if (wide) VerticalDivider()
                    if (wide || settingsOnly) {
                        Box(Modifier.weight(1f).fillMaxHeight()) {
                            SettingsPane(viewModel, settings, update)
                        }
                    }
                }
            }
        }
        (update as? UpdateState.Available)?.let { available ->
            UpdateSheet(
                available,
                onInstall = { viewModel.installUpdate(available.update) },
                onDismiss = viewModel::dismissUpdate,
            )
        }
    }
}
