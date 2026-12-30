package io.github.pasci199601815.gifdownloader

import android.app.Application
import android.os.SystemClock
import io.github.pasci199601815.gifdownloader.convert.FfmpegGifEncoder
import io.github.pasci199601815.gifdownloader.post.PostApi
import io.github.pasci199601815.gifdownloader.save.GifStore
import io.github.pasci199601815.gifdownloader.settings.SettingsRepository
import io.github.pasci199601815.gifdownloader.update.UpdateApi
import io.github.pasci199601815.gifdownloader.update.Updater
import io.github.pasci199601815.gifdownloader.work.ConversionQueue
import io.github.pasci199601815.gifdownloader.work.History
import io.github.pasci199601815.gifdownloader.work.Notifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient

class App : Application() {
    /** For work that has to finish even when the screen that started it closes. */
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val settings by lazy { SettingsRepository(this) }
    val history by lazy { History(this) }
    val queue by lazy { ConversionQueue(this, history) }
    val shareLimit = ShareLimit(SystemClock::elapsedRealtime)

    /** The main screen shows results itself; the share sheet does not, so it needs a notification. */
    @Volatile
    var isMainScreenVisible = false
    private val http by lazy { OkHttpClient() }
    val updater by lazy {
        Updater(
            context = this,
            api = UpdateApi(http, BuildConfig.REPO_URL, USER_AGENT),
            isVisible = { isMainScreenVisible },
            notify = Notifications(this)::showUpdate,
        )
    }
    val pipeline by lazy {
        GifPipeline(
            api = PostApi(
                http = http,
                fxApi = BuildConfig.FX_API,
                vxApi = BuildConfig.VX_API,
                userAgent = USER_AGENT,
            ),
            encoder = FfmpegGifEncoder(),
            store = GifStore(this),
            cacheDir = cacheDir,
        )
    }

    private companion object {
        const val USER_AGENT = "GifDownloader/${BuildConfig.VERSION_NAME}"
    }
}
