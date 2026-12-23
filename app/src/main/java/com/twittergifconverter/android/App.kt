package com.twittergifconverter.android

import android.app.Application
import android.os.SystemClock
import com.twittergifconverter.android.convert.FfmpegGifEncoder
import com.twittergifconverter.android.post.PostApi
import com.twittergifconverter.android.save.GifStore
import com.twittergifconverter.android.settings.SettingsRepository
import com.twittergifconverter.android.work.ConversionQueue
import com.twittergifconverter.android.update.UpdateApi
import com.twittergifconverter.android.update.Updater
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
