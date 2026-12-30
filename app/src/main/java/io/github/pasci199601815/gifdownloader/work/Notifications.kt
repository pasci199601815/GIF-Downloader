package io.github.pasci199601815.gifdownloader.work

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.annotation.StringRes
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.WorkManager
import io.github.pasci199601815.gifdownloader.App
import io.github.pasci199601815.gifdownloader.ConversionError
import io.github.pasci199601815.gifdownloader.MainActivity
import io.github.pasci199601815.gifdownloader.R
import io.github.pasci199601815.gifdownloader.Stage
import io.github.pasci199601815.gifdownloader.openGif
import io.github.pasci199601815.gifdownloader.shareGifs
import java.io.IOException
import java.util.UUID

@get:StringRes
val Stage.label: Int
    get() = when (this) {
        Stage.LOOKUP -> R.string.status_lookup
        Stage.DOWNLOAD -> R.string.status_download
        Stage.CONVERT -> R.string.status_convert
    }

class Notifications(private val context: Context) {
    private val manager = NotificationManagerCompat.from(context)

    init {
        manager.createNotificationChannelsCompat(
            listOf(
                NotificationChannelCompat.Builder(PROGRESS, NotificationManagerCompat.IMPORTANCE_LOW)
                    .setName(context.getString(R.string.channel_progress)).build(),
                NotificationChannelCompat.Builder(RESULTS, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                    .setName(context.getString(R.string.channel_results)).build(),
                NotificationChannelCompat.Builder(UPDATES, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                    .setName(context.getString(R.string.channel_updates)).build(),
            ),
        )
    }

    fun progress(workId: UUID, stage: Stage, percent: Int?) =
        progress(workId, PROGRESS, context.getString(stage.label), percent)

    fun updateProgress(workId: UUID, percent: Int) =
        progress(workId, UPDATES, context.getString(R.string.update_downloading_title), percent)

    private fun progress(workId: UUID, channel: String, title: String, percent: Int?): Notification =
        builder(channel, title)
            .setSilent(true)
            .setOngoing(true)
            .setProgress(100, percent ?: 0, percent == null)
            .addAction(
                0,
                context.getString(R.string.cancel),
                WorkManager.getInstance(context).createCancelPendingIntent(workId),
            )
            .build()

    /** Shows the first of the [gifs]. A notification has room for only one picture. */
    fun showSaved(workId: UUID, gifs: List<Uri>) {
        val text = context.resources.getQuantityString(R.plurals.status_saved, gifs.size, gifs.size)
        show(workId.toString(), RESULTS, text) {
            showPicture(gifs.first())
            addAction(0, context.getString(R.string.share), activity(workId.hashCode(), shareGifs(gifs)))
            // With several GIFs, a tap on the notification leads to all of them.
            if (gifs.size == 1) addAction(0, context.getString(R.string.open), activity(workId.hashCode(), openGif(gifs.first())))
        }
    }

    /** Only differs from earlier ones by [requestCode] and the action of the [intent]. */
    private fun activity(requestCode: Int, intent: Intent) =
        PendingIntent.getActivity(context, requestCode, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    fun hideResult(workId: UUID) = manager.cancel(workId.toString(), 0)

    fun showFailed(workId: UUID, error: ConversionError) = show(workId.toString(), RESULTS, context.getString(error.message))

    fun showUpdate(text: String) = show(UPDATE, UPDATES, text)

    fun hideUpdate() = manager.cancel(UPDATE, 0)

    fun canShowResults() = manager.areNotificationsEnabled() &&
        manager.getNotificationChannelCompat(RESULTS)?.importance != NotificationManagerCompat.IMPORTANCE_NONE

    private fun NotificationCompat.Builder.showPicture(gif: Uri) {
        val style = NotificationCompat.BigPictureStyle()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Plays from Android 14 on, and is a still picture before.
            style.bigPicture(Icon.createWithContentUri(gif))
                .showBigPictureWhenCollapsed(true)
                .setContentDescription(context.getString(R.string.gif_preview))
        } else {
            val picture = firstFrame(gif) ?: return
            setLargeIcon(picture)
            style.bigPicture(picture).bigLargeIcon(null as Bitmap?)
        }
        setStyle(style)
    }

    private fun firstFrame(gif: Uri): Bitmap? = try {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, gif)) { decoder, info, _ ->
            decoder.setTargetSampleSize((info.size.width / PICTURE_WIDTH).coerceAtLeast(1))
        }
    } catch (e: IOException) {
        Log.w(TAG, "No picture for the notification", e)
        null
    }

    private fun show(tag: String, channel: String, text: String, edit: NotificationCompat.Builder.() -> Unit = {}) {
        val allowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!allowed || (context.applicationContext as App).isMainScreenVisible) return
        manager.notify(tag, 0, builder(channel, text).setAutoCancel(true).apply(edit).build())
    }

    private fun builder(channel: String, title: String) = NotificationCompat.Builder(context, channel)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle(title)
        .setOnlyAlertOnce(true)
        .setContentIntent(
            PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE,
            ),
        )

    private companion object {
        const val TAG = "Notifications"
        const val PICTURE_WIDTH = 500
        const val PROGRESS = "progress"
        const val RESULTS = "results"
        const val UPDATES = "updates"
        const val UPDATE = "update"
    }
}
