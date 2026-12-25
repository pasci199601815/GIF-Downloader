package io.github.pasci199601815.gifdownloader.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.pasci199601815.gifdownloader.R
import io.github.pasci199601815.gifdownloader.settings.Settings
import io.github.pasci199601815.gifdownloader.update.UpdateState
import io.github.pasci199601815.gifdownloader.work.Conversion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** One screen at a time on phones; an unfolded screen shows the GIFs with the settings or another page beside them. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppScreen(
    viewModel: MainViewModel,
    settings: Settings,
    conversions: List<Conversion>?,
    onConvert: (String) -> Boolean,
    onInstallUpdate: () -> Unit,
) {
    val update by viewModel.update.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    // Kept here so that the list is still scrolled to the same place after a visit to another page.
    val homeList = rememberLazyListState()
    var pageScroll by remember { mutableStateOf<ScrollState?>(null) }
    val snackbar = remember { SnackbarHostState() }
    viewModel.updatedTo?.let { version ->
        val text = stringResource(R.string.update_done, version)
        LaunchedEffect(version) {
            snackbar.showSnackbar(text, withDismissAction = true, duration = SnackbarDuration.Long)
            viewModel.forgetFinishedUpdate()
        }
    }
    val cleared = stringResource(
        if (conversions.orEmpty().any { it.state is Conversion.State.Saved }) R.string.list_cleared_gifs_kept else R.string.list_cleared,
    )
    val clear = {
        viewModel.clearFinished()
        snackbar.currentSnackbarData?.dismiss()
        scope.launch { snackbar.showSnackbar(cleared) }
        Unit
    }
    val home = @Composable { HomePane(viewModel, conversions, homeList, onConvert, clear) }
    val content = @Composable { page: Page ->
        val scroll = rememberScrollState()
        DisposableEffect(scroll) {
            pageScroll = scroll
            onDispose { if (pageScroll === scroll) pageScroll = null }
        }
        when (page) {
            Page.HELP -> HelpPane(scroll)
            Page.ABOUT -> AboutPane(scroll, update, viewModel::checkForUpdate)
            Page.SETTINGS -> SettingsPane(scroll, viewModel, settings)
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().semantics { testTagsAsResourceId = true }) {
        val wide = maxWidth >= 600.dp
        val fullPage = viewModel.page.takeUnless { wide }
        val visibleScrolls = listOfNotNull(homeList.takeIf { fullPage == null }, pageScroll.takeIf { wide || fullPage != null })
        val isScrolled by remember(visibleScrolls) { derivedStateOf { visibleScrolls.any { it.canScrollBackward } } }

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    modifier = if (isScrolled) {
                        Modifier.clickable(
                            interactionSource = null,
                            indication = null,
                            onClickLabel = stringResource(R.string.scroll_to_top),
                        ) {
                            scope.launch { homeList.takeIf { it in visibleScrolls }?.animateScrollToItem(0) }
                            scope.launch { pageScroll?.takeIf { it in visibleScrolls }?.animateScrollTo(0) }
                        }
                    } else {
                        Modifier
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.run { if (isScrolled) surfaceContainer else surface },
                    ),
                    title = {
                        AnimatedContent(fullPage, transitionSpec = textChange(), label = "title") {
                            Text(
                                stringResource(it?.title ?: R.string.app_name),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    navigationIcon = {
                        AnimatedVisibility(fullPage != null, enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
                            IconButton(onClick = viewModel::closePage, Modifier.testTag("back")) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                            }
                        }
                    },
                    actions = {
                        AnimatedVisibility(fullPage == null, enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
                            Row {
                                Page.entries.forEach { page ->
                                    PageButton(
                                        page,
                                        selected = if (wide) page == (viewModel.page ?: Page.SETTINGS) else null,
                                        onClick = { viewModel.openPage(page) },
                                    )
                                }
                            }
                        }
                    },
                )
            },
            snackbarHost = { SnackbarHost(snackbar) },
        ) { padding ->
            Box(Modifier.padding(padding)) {
                if (wide) {
                    BackHandler(viewModel.page.let { it != null && it != Page.SETTINGS }, viewModel::closePage)
                    SideBySide(viewModel.page ?: Page.SETTINGS, home, content)
                } else {
                    OneAtATime(viewModel.page, viewModel::closePage, home, content)
                }
            }
        }
        (update as? UpdateState.Available)?.let { available ->
            UpdateSheet(available, onInstallUpdate, onDismiss = viewModel::dismissUpdate)
        }
    }
}

@Composable
private fun SideBySide(page: Page, home: @Composable () -> Unit, content: @Composable (Page) -> Unit) {
    Row {
        Box(Modifier.weight(1f).fillMaxHeight()) { home() }
        VerticalDivider()
        AnimatedContent(
            page,
            Modifier.weight(1f).fillMaxHeight(),
            transitionSpec = contentChange(),
            label = "pane",
        ) {
            Box(Modifier.fillMaxSize()) { content(it) }
        }
    }
}

/** Follows the finger during the back gesture, so the main screen shows before the user lets go. */
@Composable
private fun OneAtATime(
    page: Page?,
    onClose: () -> Unit,
    home: @Composable () -> Unit,
    content: @Composable (Page) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val state = remember { SeekableTransitionState(page) }
    LaunchedEffect(page) { state.animateTo(page) }
    PredictiveBackHandler(enabled = page != null) { gesture ->
        try {
            gesture.collect { state.seekTo(it.progress, targetState = null) }
            onClose()
        } catch (e: CancellationException) {
            scope.launch { state.animateTo(page) }
            throw e
        }
    }

    rememberTransition(state, label = "screen").AnimatedContent(
        transitionSpec = { screenChange(forward = targetState != null) },
    ) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            if (it == null) home() else content(it)
        }
    }
}

/** [selected] is null where the button opens a new screen instead of switching the one beside it. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PageButton(page: Page, selected: Boolean?, onClick: () -> Unit) {
    val title = stringResource(page.title)
    val colors = MaterialTheme.colorScheme
    val container by animateColorAsState(
        if (selected == true) colors.secondaryContainer else colors.secondaryContainer.copy(alpha = 0f),
        label = "selected",
    )
    TooltipBox(
        TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
        tooltip = { PlainTooltip { Text(title) } },
        state = rememberTooltipState(),
    ) {
        IconButton(
            onClick,
            IconButtonDefaults.shapes(),
            Modifier.testTag(page.name.lowercase()).semantics { if (selected != null) this.selected = selected },
            colors = IconButtonDefaults.iconButtonColors(containerColor = container),
        ) {
            Icon(
                when (page) {
                    Page.HELP -> painterResource(R.drawable.ic_help)
                    Page.ABOUT -> rememberVectorPainter(Icons.Outlined.Info)
                    Page.SETTINGS -> rememberVectorPainter(Icons.Outlined.Settings)
                },
                title,
            )
        }
    }
}

@get:StringRes
private val Page.title
    get() = when (this) {
        Page.HELP -> R.string.help
        Page.ABOUT -> R.string.about
        Page.SETTINGS -> R.string.settings
    }
