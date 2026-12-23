package com.twittergifconverter.android

import android.app.Application
import com.twittergifconverter.android.convert.FfmpegGifEncoder
import com.twittergifconverter.android.post.PostApi
import com.twittergifconverter.android.save.GifStore
import com.twittergifconverter.android.settings.SettingsRepository
import com.twittergifconverter.android.work.ConversionQueue
import okhttp3.OkHttpClient

class App : Application() {
    val settings by lazy { SettingsRepository(this) }
    val queue by lazy { ConversionQueue(this) }
    val pipeline by lazy {
        GifPipeline(
            api = PostApi(
                http = OkHttpClient(),
                fxApi = BuildConfig.FX_API,
                vxApi = BuildConfig.VX_API,
                userAgent = "TwitterGifConverter/${BuildConfig.VERSION_NAME}",
            ),
            encoder = FfmpegGifEncoder(),
            store = GifStore(this),
            cacheDir = cacheDir,
        )
    }
}
