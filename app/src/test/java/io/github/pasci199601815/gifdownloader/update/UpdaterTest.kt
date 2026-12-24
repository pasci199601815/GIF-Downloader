package io.github.pasci199601815.gifdownloader.update

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.concurrent.CountDownLatch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UpdaterTest {
    private val server = MockWebServer()
    private val requested = CountDownLatch(1)
    private val answer = CountDownLatch(1)
    private val updater by lazy {
        val api = UpdateApi(OkHttpClient(), server.url("/repo").toString(), "test")
        Updater(ApplicationProvider.getApplicationContext<Context>(), api)
    }
    private val update by lazy {
        Update(Version(99, 0, 0), "abcdef1", null, "- New", server.url("/app.apk").toString(), "")
    }

    @Before
    fun start() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                requested.countDown()
                answer.await()
                return MockResponse(code = 404)
            }
        }
        server.start()
    }

    @After
    fun stop() = server.close()

    @Test
    fun `a cancelled check can be started again`() = runBlocking {
        cancelWhileWaiting { updater.check() }
        assertEquals(UpdateState.Idle, updater.state.value)

        updater.check()
        assertEquals(UpdateState.UpToDate, updater.state.value)
    }

    @Test
    fun `a cancelled download can be started again`() = runBlocking {
        cancelWhileWaiting { updater.install(update) }
        assertEquals(UpdateState.Available(update), updater.state.value)

        updater.install(update)
        assertEquals(UpdateState.Available(update, failed = true), updater.state.value)
    }

    @Test
    fun `a dismissed update stays closed when its download stops`() = runBlocking {
        cancelWhileWaiting(updater::dismiss) { updater.install(update) }
        assertEquals(UpdateState.Idle, updater.state.value)
    }

    @Test
    fun `forgets that there was no update`() = runBlocking {
        answer.countDown()
        updater.check()
        assertEquals(UpdateState.UpToDate, updater.state.value)

        updater.forgetResult()
        assertEquals(UpdateState.Idle, updater.state.value)
    }

    private suspend fun cancelWhileWaiting(alsoDo: () -> Unit = {}, block: suspend () -> Unit) {
        val job = CoroutineScope(Dispatchers.Default).launch { block() }
        requested.await()
        job.cancel()
        alsoDo()
        answer.countDown()
        job.cancelAndJoin()
    }
}
