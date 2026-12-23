package com.twittergifconverter.android.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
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
import com.twittergifconverter.android.R
import com.twittergifconverter.android.settings.Settings
import com.twittergifconverter.android.work.Conversion

/** One screen at a time on phones; GIFs and settings side by side on an unfolded screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppScreen(
    viewModel: MainViewModel,
    settings: Settings,
    conversions: List<Conversion>,
    onConvert: (String) -> Boolean,
) {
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
                        Text(stringResource(if (showSettingsOnly) R.string.settings else R.string.app_name))
                    },
                    navigationIcon = {
                        if (showSettingsOnly) {
                            IconButton(onClick = { settingsOpen = false }, Modifier.testTag("back")) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                            }
                        }
                    },
                    actions = {
                        if (!wide && !settingsOpen) {
                            IconButton(onClick = { settingsOpen = true }, Modifier.testTag("settings")) {
                                Icon(Icons.Filled.Settings, stringResource(R.string.settings))
                            }
                        }
                    },
                )
            },
        ) { padding ->
            Row(Modifier.padding(padding)) {
                if (!showSettingsOnly) {
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        HomePane(viewModel, conversions, onConvert)
                    }
                }
                if (wide) VerticalDivider()
                if (wide || showSettingsOnly) {
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        SettingsPane(viewModel, settings)
                    }
                }
            }
        }
    }
}
