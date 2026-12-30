package io.github.pasci199601815.gifdownloader.ui

import android.graphics.ImageDecoder
import android.graphics.drawable.Animatable
import android.graphics.drawable.Drawable
import android.widget.ImageView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import io.github.pasci199601815.gifdownloader.R
import io.github.pasci199601815.gifdownloader.work.Gif
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface Preview {
    data object Loading : Preview
    data class Ready(val gif: Drawable) : Preview

    /** The user has moved or deleted the file. */
    data object Gone : Preview
}

@Composable
fun loadPreview(gif: Gif): Preview {
    val resolver = LocalContext.current.contentResolver
    val preview by produceState(if (gif.aspectRatio == null) Preview.Gone else Preview.Loading, gif.uri) {
        value = withContext(Dispatchers.IO) {
            try {
                Preview.Ready(ImageDecoder.decodeDrawable(ImageDecoder.createSource(resolver, gif.uri)))
            } catch (_: IOException) {
                Preview.Gone
            } catch (_: SecurityException) {
                Preview.Gone
            } catch (_: IllegalArgumentException) {
                // Thrown for a missing file in a chosen folder.
                Preview.Gone
            }
        }
    }
    return preview
}

/** Plays the saved GIF. Has its final size from the start, so that the list does not move while the GIF loads. */
@Composable
fun GifPreview(gif: Gif, preview: Preview, tag: String, onOpen: (() -> Unit)?, modifier: Modifier = Modifier) {
    val drawable = (preview as? Preview.Ready)?.gif
    val aspectRatio = drawable?.run { intrinsicWidth.toFloat() / intrinsicHeight } ?: gif.aspectRatio
    // The box passes no minimum width on, so a tall GIF gets narrower instead of growing past the height limit.
    Box(modifier, contentAlignment = Alignment.Center) {
        if (preview != Preview.Gone && aspectRatio != null) {
            Box(
                Modifier
                    .heightIn(max = 280.dp)
                    .aspectRatio(aspectRatio)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .then(
                        if (onOpen == null) Modifier else Modifier.clickable(onClickLabel = stringResource(R.string.open), onClick = onOpen),
                    )
                    .testTag(tag),
            ) {
                AnimatedVisibility(drawable != null, enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec())) {
                    drawable?.let { Player(it) }
                }
            }
        }
    }
}

@Composable
private fun Player(gif: Drawable) {
    val description = stringResource(R.string.gif_preview)
    AndroidView(
        factory = { ImageView(it).apply { contentDescription = description } },
        Modifier.fillMaxSize(),
        onRelease = { (gif as? Animatable)?.stop() },
        update = {
            it.setImageDrawable(gif)
            (gif as? Animatable)?.start()
        },
    )
}
