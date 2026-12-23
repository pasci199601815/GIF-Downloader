package io.github.pasci199601815.twittergifconverter

import android.app.Application
import android.os.SystemClock
import io.github.pasci199601815.twittergifconverter.convert.FfmpegGifEncoder
import io.github.pasci199601815.twittergifconverter.post.PostApi
import io.github.pasci199601815.twittergifconverter.save.GifStore
import io.github.pasci199601815.twittergifconverter.settings.SettingsRepository
import io.github.pasci199601815.twittergifconverter.update.UpdateApi
import io.github.pasci199601815.twittergifconverter.update.Updater
import io.github.pasci199601815.twittergifconverter.work.ConversionQueue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient

class App : Application() {
    /** For work that has to finish even when the screen that started it closes. */
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val settings by lazy { SettingsRepository(this) }
    val queue by lazy { ConversionQueue(this) }
    val shareLimit = ShareLimit(SystemClock::elapsedRealtime)

    /** The main screen shows results itself; the share sheet does not, so it needs a notification. */
    @Volatile
    var isMainScreenVisible = false
    private val http by lazy { OkHttpClient() }
    val updater by lazy { Updater(this, UpdateApi(http, BuildConfig.REPO_URL, USER_AGENT)) }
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
        const val USER_AGENT = "TwitterGifConverter/${BuildConfig.VERSION_NAME}"
    }
}
