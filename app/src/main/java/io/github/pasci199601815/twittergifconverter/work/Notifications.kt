package io.github.pasci199601815.twittergifconverter.work

import android.Manifest
import android.app.ActivityManager
import android.app.ActivityManager.RunningAppProcessInfo
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.StringRes
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.WorkManager
import io.github.pasci199601815.twittergifconverter.ConversionError
import io.github.pasci199601815.twittergifconverter.MainActivity
import io.github.pasci199601815.twittergifconverter.R
import io.github.pasci199601815.twittergifconverter.Stage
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
            ),
        )
    }

    fun progress(workId: UUID, stage: Stage, percent: Int?): Notification =
        builder(PROGRESS, context.getString(stage.label))
            .setOngoing(true)
            .setProgress(100, percent ?: 0, percent == null)
            .addAction(
                0,
                context.getString(R.string.cancel),
                WorkManager.getInstance(context).createCancelPendingIntent(workId),
            )
            .build()

    fun showSaved(workId: UUID, count: Int) =
        showResult(workId, context.resources.getQuantityString(R.plurals.status_saved, count, count))

    fun showFailed(workId: UUID, error: ConversionError) = showResult(workId, context.getString(error.message))

    fun canShowResults() = manager.areNotificationsEnabled() &&
        manager.getNotificationChannelCompat(RESULTS)?.importance != NotificationManagerCompat.IMPORTANCE_NONE

    private fun showResult(workId: UUID, text: String) {
        val allowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!allowed || isAppVisible()) return
        manager.notify(workId.toString(), 0, builder(RESULTS, text).setAutoCancel(true).build())
    }

    private fun isAppVisible(): Boolean {
        val process = RunningAppProcessInfo().also(ActivityManager::getMyMemoryState)
        return process.importance == RunningAppProcessInfo.IMPORTANCE_FOREGROUND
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
        const val PROGRESS = "progress"
        const val RESULTS = "results"
    }
}
