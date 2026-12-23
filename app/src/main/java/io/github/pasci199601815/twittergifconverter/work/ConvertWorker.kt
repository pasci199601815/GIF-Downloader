package io.github.pasci199601815.twittergifconverter.work

import android.content.Context
import android.content.pm.ServiceInfo
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import io.github.pasci199601815.twittergifconverter.App
import io.github.pasci199601815.twittergifconverter.ConversionError
import io.github.pasci199601815.twittergifconverter.ConversionException
import io.github.pasci199601815.twittergifconverter.GifPipeline
import io.github.pasci199601815.twittergifconverter.Stage
import io.github.pasci199601815.twittergifconverter.settings.FrameRate
import io.github.pasci199601815.twittergifconverter.settings.Quality
import io.github.pasci199601815.twittergifconverter.settings.Settings
import io.github.pasci199601815.twittergifconverter.settings.SettingsRepository
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ConvertWorker(
    context: Context,
    params: WorkerParameters,
    private val pipeline: GifPipeline,
    private val settings: SettingsRepository,
) : CoroutineWorker(context, params) {
    @Suppress("unused") // Created by WorkManager.
    constructor(context: Context, params: WorkerParameters) : this(
        context,
        params,
        (context.applicationContext as App).pipeline,
        (context.applicationContext as App).settings,
    )

    private val notifications = Notifications(context)

    override suspend fun doWork(): Result = try {
        val gifs = convert(inputData.getString(LINK).orEmpty())
        notifications.showSaved(id, gifs.size)
        Result.success(workDataOf(GIFS to gifs.map { it.toString() }.toTypedArray()))
    } catch (e: ConversionException) {
        Log.w(TAG, "Conversion failed", e)
        notifications.showFailed(id, e.error)
        Result.failure(workDataOf(ERROR to e.error.name))
    }

    override suspend fun getForegroundInfo() = foregroundInfo(Stage.LOOKUP, null)

    private suspend fun convert(link: String) = coroutineScope {
        val progress = MutableStateFlow<Pair<Stage, Int?>>(Stage.LOOKUP to null)
        val reporter = launch {
            progress.collect { (stage, percent) ->
                setProgress(workDataOf(STAGE to stage.name, PERCENT to (percent ?: -1)))
                try {
                    setForeground(foregroundInfo(stage, percent))
                } catch (e: IllegalStateException) {
                    // Not allowed when Android restarts the work in the background; it still runs.
                    Log.i(TAG, "Running without a foreground service", e)
                }
            }
        }
        try {
            pipeline.run(link, inputSettings() ?: settings.settings.first()) { stage, percent -> progress.value = stage to percent }
        } finally {
            reporter.cancel()
        }
    }

    /** Null for conversions queued by 1.0.1, which did not keep their settings. */
    private fun inputSettings(): Settings? {
        return Settings(
            quality = Quality.valueOf(inputData.getString(QUALITY) ?: return null),
            frameRate = FrameRate.valueOf(inputData.getString(FRAME_RATE) ?: return null),
            folder = inputData.getString(FOLDER),
        )
    }

    private fun foregroundInfo(stage: Stage, percent: Int?) = ForegroundInfo(
        id.hashCode(),
        notifications.progress(id, stage, percent),
        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
    )

    companion object {
        const val TAG = "convert"
        const val LINK = "link"
        const val STAGE = "stage"
        const val PERCENT = "percent"
        const val GIFS = "gifs"
        const val ERROR = "error"
        private const val QUALITY = "quality"
        private const val FRAME_RATE = "frame_rate"
        private const val FOLDER = "folder"

        fun input(link: String, settings: Settings) = workDataOf(
            LINK to link,
            QUALITY to settings.quality.name,
            FRAME_RATE to settings.frameRate.name,
            FOLDER to settings.folder,
        )
    }
}
