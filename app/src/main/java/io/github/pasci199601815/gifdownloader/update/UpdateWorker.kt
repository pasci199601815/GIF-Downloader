package io.github.pasci199601815.gifdownloader.update

import android.content.Context
import android.content.pm.ServiceInfo
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import io.github.pasci199601815.gifdownloader.App
import io.github.pasci199601815.gifdownloader.work.Notifications
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch

/** Lets the download finish when the user leaves the app. */
class UpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    private val updater = (context.applicationContext as App).updater
    private val notifications = Notifications(context)

    override suspend fun doWork(): Result = coroutineScope {
        val reporter = launch {
            updater.state
                .mapNotNull { ((it as? UpdateState.Available)?.step as? UpdateStep.Downloading)?.percent }
                .distinctUntilChanged()
                .collect { percent ->
                    try {
                        setForeground(foregroundInfo(percent))
                    } catch (e: IllegalStateException) {
                        // Not allowed when Android restarts the work in the background; it still runs.
                        Log.i("update", "Running without a foreground service", e)
                    }
                }
        }
        try {
            updater.run()
        } finally {
            reporter.cancel()
        }
        Result.success()
    }

    override suspend fun getForegroundInfo() = foregroundInfo(0)

    private fun foregroundInfo(percent: Int) = ForegroundInfo(
        id.hashCode(),
        notifications.updateProgress(id, percent),
        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
    )
}
