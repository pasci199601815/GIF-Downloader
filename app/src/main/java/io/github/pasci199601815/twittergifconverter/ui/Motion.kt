package io.github.pasci199601815.twittergifconverter.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.pasci199601815.twittergifconverter.R

/** Moves between two screens at the same level of detail: forward to the left, back to the right. */
@Composable
fun screenChange(forward: Boolean): ContentTransform {
    val slide = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val fade = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val direction = if (forward) 1 else -1
    return (slideInHorizontally(slide) { direction * it / 4 } + fadeIn(fade)) togetherWith
        (slideOutHorizontally(slide) { -direction * it / 4 } + fadeOut(fade))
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
    surfaceContainerLow = animate(surfaceContainerLow),
    surfaceContainerHigh = animate(surfaceContainerHigh),
    surfaceContainerHighest = animate(surfaceContainerHighest),
    outline = animate(outline),
    outlineVariant = animate(outlineVariant),
    error = animate(error),
)

@Composable
private fun animate(color: Color): Color = animateColorAsState(color, tween(400), label = "theme").value

/** The app's bird in front of a slowly turning shape. */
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
