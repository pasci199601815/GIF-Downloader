package io.github.pasci199601815.gifdownloader.work

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Data
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import androidx.work.workDataOf
import io.github.pasci199601815.gifdownloader.ConversionError
import io.github.pasci199601815.gifdownloader.GifPipeline
import io.github.pasci199601815.gifdownloader.convert.GifEncoder
import io.github.pasci199601815.gifdownloader.post.PostApi
import io.github.pasci199601815.gifdownloader.save.GifStore
import io.github.pasci199601815.gifdownloader.settings.FrameRate
import io.github.pasci199601815.gifdownloader.settings.Quality
import io.github.pasci199601815.gifdownloader.settings.Settings
import io.github.pasci199601815.gifdownloader.settings.SettingsRepository
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

/** Runs the real worker, lookup, download and storage code; only ffmpeg is faked. */
@RunWith(AndroidJUnit4::class)
class ConvertWorkerTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val server = MockWebServer()
    private var media = "[]"
    private val encoded = mutableListOf<Pair<String, Settings>>()
    private val encoder = GifEncoder { input, output, settings, onProgress ->
        encoded += input.readText() to settings
        onProgress(50)
        output.writeText("GIF89a")
    }

    @Before
    fun start() {
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = when (val path = request.url.encodedPath) {
                "/fx/status/20" ->
                    MockResponse(body = """{"tweet":{"author":{"screen_name":"jack"},"created_timestamp":1798103374,"media":{"all":$media}}}""")
                "/1.mp4", "/2.mp4" -> MockResponse(body = "video$path")
                else -> MockResponse(code = 500)
            }
        }
        server.start()
    }

    @After
    fun stop() = server.close()

    @Test
    fun `converts and saves every gif of the post`() = runTest {
        media = listOf("1", "2").joinToString(",", "[", "]") { """{"type":"gif","url":"${server.url("/$it.mp4")}"}""" }

        val result = worker(workDataOf(ConvertWorker.LINK to "https://vxtwitter.com/jack/status/20")).doWork()

        assertTrue(result.toString(), result is ListenableWorker.Result.Success)
        assertEquals(2, result.outputData.getStringArray(ConvertWorker.GIFS)?.size)
        assertEquals("https://x.com/i/status/20", result.outputData.getString(ConvertWorker.LINK))
        assertEquals("jack", result.outputData.getString(ConvertWorker.AUTHOR))
        assertEquals(1798103374_000, result.outputData.getLong(ConvertWorker.POSTED_AT, 0))
        val saved = history.entries.first().single().result as HistoryEntry.Result.Saved
        assertEquals(2, saved.gifs.size)
        assertEquals("jack", saved.author)
        assertEquals(listOf("video/1.mp4", "video/2.mp4"), encoded.map { it.first })
        assertEquals(Settings(), encoded.first().second)
        assertEquals("Temporary files are left", emptyList<String>(), cache.list().orEmpty().toList())
    }

    @Test
    fun `uses the settings it was queued with`() = runTest {
        media = """[{"type":"gif","url":"${server.url("/1.mp4")}"}]"""
        val queued = Settings(quality = Quality.SMALL, frameRate = FrameRate.FPS_10)

        worker(ConvertWorker.input("https://x.com/jack/status/20", queued)).doWork()

        assertEquals(listOf(queued), encoded.map { it.second })
    }

    @Test
    fun `reports why it failed`() = runTest {
        val result = worker(workDataOf(ConvertWorker.LINK to "https://x.com/jack/status/20")).doWork()

        assertTrue(result.toString(), result is ListenableWorker.Result.Failure)
        assertEquals(ConversionError.NO_GIF.name, result.outputData.getString(ConvertWorker.ERROR))
        assertEquals(HistoryEntry.Result.Failed(ConversionError.NO_GIF), history.entries.first().single().result)
    }

    private val history by lazy { History(context) }
    private val cache by lazy { folder.newFolder("cache") }

    private fun TestScope.worker(input: Data): ConvertWorker {
        val base = server.url("/").toString()
        val api = PostApi(OkHttpClient(), "${base}fx", "${base}vx", "test")
        val pipeline = GifPipeline(api, encoder, GifStore(context), cache)
        val settings = SettingsRepository(
            PreferenceDataStoreFactory.create(scope = backgroundScope) { File(folder.root, "test.preferences_pb") },
        )
        return TestListenableWorkerBuilder<ConvertWorker>(context, input)
            .setWorkerFactory(object : WorkerFactory() {
                override fun createWorker(
                    appContext: Context,
                    workerClassName: String,
                    workerParameters: WorkerParameters,
                ) = ConvertWorker(appContext, workerParameters, pipeline, settings, history)
            })
            .build()
    }
}
