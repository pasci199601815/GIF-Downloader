package io.github.pasci199601815.gifdownloader.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.pasci199601815.gifdownloader.R

/** Slides a page over the main screen from the right, and back out again. It never fades, so that a back gesture can drag it. */
fun screenChange(forward: Boolean): ContentTransform {
    val slide = tween<IntOffset>(durationMillis = 350, easing = FastOutSlowInEasing)
    return if (forward) {
        ContentTransform(slideInHorizontally(slide) { it }, slideOutHorizontally(slide) { -it / 4 }, targetContentZIndex = 1f)
    } else {
        ContentTransform(slideInHorizontally(slide) { -it / 4 }, slideOutHorizontally(slide) { it }, targetContentZIndex = 0f)
    }
}

/** Lets the parts of a page rise into place one after the other when it opens. */
@Composable
fun Modifier.appear(index: Int): Modifier {
    var shown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val progress by animateFloatAsState(
        if (shown) 1f else 0f,
        tween(durationMillis = 350, delayMillis = index * 50, easing = LinearOutSlowInEasing),
        label = "appear",
    )
    return graphicsLayer {
        alpha = progress
        translationY = (1 - progress) * 24.dp.toPx()
    }
}

/** Rolls a new text in from below while the old one leaves at the top. */
@Composable
fun <S> textChange(): AnimatedContentTransitionScope<S>.() -> ContentTransform {
    val slide = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val fade = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    return {
        (slideInVertically(slide) { it / 2 } + fadeIn(fade)) togetherWith
            (slideOutVertically(slide) { -it / 2 } + fadeOut(fade)) using SizeTransform(clip = false)
    }
}

/** Fades between two top bars of the same size. */
@Composable
fun <S> barChange(): AnimatedContentTransitionScope<S>.() -> ContentTransform {
    val fade = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    return { fadeIn(fade) togetherWith fadeOut(fade) }
}

@Composable
fun <S> contentChange(): AnimatedContentTransitionScope<S>.() -> ContentTransform {
    val scale = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val fade = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    return {
        (fadeIn(fade) + scaleIn(scale, initialScale = 0.9f)) togetherWith fadeOut(fade) using SizeTransform(clip = false)
    }
}

/** Fades the whole app from one theme to another. */
@Composable
fun ColorScheme.animated(): ColorScheme = copy(
    primary = animate(primary),
    onPrimary = animate(onPrimary),
    primaryContainer = animate(primaryContainer),
    onPrimaryContainer = animate(onPrimaryContainer),
    secondaryContainer = animate(secondaryContainer),
    onSecondaryContainer = animate(onSecondaryContainer),
    background = animate(background),
    onBackground = animate(onBackground),
    surface = animate(surface),
    onSurface = animate(onSurface),
    onSurfaceVariant = animate(onSurfaceVariant),
    surfaceContainer = animate(surfaceContainer),
    surfaceContainerLow = animate(surfaceContainerLow),
    surfaceContainerHigh = animate(surfaceContainerHigh),
    surfaceContainerHighest = animate(surfaceContainerHighest),
    outline = animate(outline),
    outlineVariant = animate(outlineVariant),
    error = animate(error),
)

@Composable
private fun animate(color: Color): Color = animateColorAsState(color, tween(400), label = "theme").value

/** The app's icon in front of a slowly turning shape. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppBadge(size: Dp, modifier: Modifier = Modifier) {
    val turn by rememberInfiniteTransition(label = "badge").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 24_000, easing = LinearEasing)),
        label = "turn",
    )
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { rotationZ = turn }
                .background(MaterialTheme.colorScheme.primaryContainer, MaterialShapes.Cookie9Sided.toShape()),
        )
        Icon(
            painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = null,
            Modifier.size(size + 16.dp),
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}
