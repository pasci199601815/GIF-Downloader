package io.github.pasci199601815.gifdownloader.ui

import android.graphics.ImageDecoder
import android.graphics.drawable.Animatable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.widget.ImageView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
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
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Plays the saved GIF; shows nothing once the user has deleted the file. */
@Composable
fun GifPreview(uri: Uri, tag: String, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val resolver = LocalContext.current.contentResolver
    val description = stringResource(R.string.gif_preview)
    val drawable by produceState<Drawable?>(null, uri) {
        value = withContext(Dispatchers.IO) {
            try {
                ImageDecoder.decodeDrawable(ImageDecoder.createSource(resolver, uri))
            } catch (_: IOException) {
                null
            } catch (_: SecurityException) {
                null
            }
        }
    }
    // The box passes no minimum width on, so a tall GIF gets narrower instead of growing past the height limit.
    Box(modifier, contentAlignment = Alignment.Center) {
        AnimatedVisibility(
            drawable != null,
            enter = fadeIn() + scaleIn(MaterialTheme.motionScheme.defaultSpatialSpec(), initialScale = 0.8f),
        ) {
            drawable?.let { gif ->
                Box(
                    Modifier
                        .heightIn(max = 280.dp)
                        .aspectRatio(gif.intrinsicWidth.toFloat() / gif.intrinsicHeight)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClickLabel = stringResource(R.string.open), onClick = onOpen)
                        .testTag(tag),
                ) {
                    AndroidView(
                        factory = { ImageView(it).apply { contentDescription = description } },
                        update = {
                            it.setImageDrawable(gif)
                            (gif as? Animatable)?.start()
                        },
                        onRelease = { (gif as? Animatable)?.stop() },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}
