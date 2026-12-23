package io.github.pasci199601815.twittergifconverter.ui

import android.graphics.ImageDecoder
import android.graphics.drawable.Animatable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.widget.ImageView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import io.github.pasci199601815.twittergifconverter.R
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Plays the saved GIF; shows nothing once the user has deleted the file. */
@Composable
fun GifPreview(uri: Uri) {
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
    AnimatedVisibility(
        drawable != null,
        enter = fadeIn() + scaleIn(MaterialTheme.motionScheme.defaultSpatialSpec(), initialScale = 0.8f),
    ) {
        drawable?.let { gif ->
            AndroidView(
                factory = { ImageView(it).apply { contentDescription = description } },
                update = {
                    it.setImageDrawable(gif)
                    (gif as? Animatable)?.start()
                },
                onRelease = { (gif as? Animatable)?.stop() },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 280.dp)
                    .aspectRatio(gif.intrinsicWidth.toFloat() / gif.intrinsicHeight, matchHeightConstraintsFirst = false)
                    .clip(RoundedCornerShape(8.dp)),
            )
        }
    }
}
