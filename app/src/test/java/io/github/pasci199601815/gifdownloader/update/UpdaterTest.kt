package io.github.pasci199601815.gifdownloader.update

import android.app.Application
import android.content.Intent
import android.content.pm.PackageInstaller
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.testing.WorkManagerTestInitHelper
import io.github.pasci199601815.gifdownloader.BuildConfig
import java.io.File
import java.time.Instant
import java.util.concurrent.CountDownLatch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class UpdaterTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val folder = File(context.cacheDir, "updates")
    private val server = MockWebServer()
    private val requested = CountDownLatch(1)
    private val answer = CountDownLatch(1)
    private var apk: String? = "apk"
    private var visible = true
    private var manifest: String? = null
    private var time = 0L
    private var checks = 0
    private val messages = mutableListOf<String>()
    private val updater by lazy { newUpdater() }
    private val update by lazy {
        Update(
            version = Version(99, 0, 0),
            commit = "abcdef1",
            released = Instant.parse("2026-12-24T00:50:00Z"),
            changelog = "- New",
            apkUrl = server.url("/app.apk").toString(),
            pageUrl = "",
            sha256 = "dd37c2d7274f7ea982cb83390c36918fee9ce8889073c44b68cdc00bdb8c3e04",
        )
    }

    @Before
    fun start() {
        // The tests run the work themselves; without a worker that can be created, WorkManager does nothing.
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                requested.countDown()
                answer.await()
                if (request.url.encodedPath.endsWith("/update.json")) {
                    checks++
                    return manifest?.let { MockResponse(body = it) } ?: MockResponse(code = 404)
                }
                return apk?.takeIf { request.url.encodedPath == "/app.apk" }?.let { MockResponse(body = it) }
                    ?: MockResponse(code = 404)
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
        updater.install(update)
        cancelWhileWaiting { updater.run() }
        assertEquals(UpdateState.Available(update), updater.state.value)

        updater.run()
        assertEquals(UpdateState.Available(update, UpdateStep.Installing), updater.state.value)
    }

    @Test
    fun `a dismissed update stays closed when its download stops`() = runBlocking {
        updater.install(update)
        cancelWhileWaiting(updater::dismiss) { updater.run() }
        assertEquals(UpdateState.Idle, updater.state.value)
    }

    @Test
    fun `reports a failed download`() = runBlocking {
        answer.countDown()
        apk = null
        updater.install(update)
        updater.run()
        assertEquals(UpdateState.Available(update, notice = UpdateNotice.DOWNLOAD_FAILED), updater.state.value)
    }

    @Test
    fun `reports storage that is too full to start`() {
        folder.deleteRecursively()
        folder.writeText("not a folder, so writing into it fails")
        updater.install(update)
        assertEquals(UpdateState.Available(update, notice = UpdateNotice.NO_STORAGE), updater.state.value)
        folder.delete()
    }

    @Test
    fun `an install cancelled while Android gets the APK can be started again`() = runBlocking {
        answer.countDown()
        updater.install(update)
        val job = launch(Dispatchers.Default, start = CoroutineStart.LAZY) { updater.run() }
        val canceller = launch(Dispatchers.Unconfined) {
            updater.state.first { it == UpdateState.Available(update, UpdateStep.Installing) }
            job.cancel()
        }
        job.join()
        canceller.join()
        assertEquals(UpdateState.Available(update), updater.state.value)
    }

    @Test
    fun `rejects a download with the wrong checksum`() = runBlocking {
        answer.countDown()
        apk = "another apk"
        updater.install(update)
        updater.run()
        assertEquals(UpdateState.Available(update, notice = UpdateNotice.DOWNLOAD_FAILED), updater.state.value)
        assertEquals(listOf("wanted.json"), folder.list().orEmpty().toList())
    }

    @Test
    fun `a cancelled install starts again without another download`() = runBlocking {
        download()
        updater.onInstallResult(result(PackageInstaller.STATUS_FAILURE_ABORTED))
        assertEquals(UpdateState.Available(update, notice = UpdateNotice.NOT_INSTALLED), updater.state.value)

        updater.install(update)
        assertEquals(UpdateState.Available(update, UpdateStep.Installing), updater.state.value)
        updater.run()
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `ignores the result of an attempt that was replaced`() = runBlocking {
        download()
        updater.onInstallResult(result(PackageInstaller.STATUS_FAILURE_ABORTED, session = -5))
        assertEquals(UpdateState.Available(update, UpdateStep.Installing), updater.state.value)
    }

    @Test
    fun `asks to install once the user is back in the app`() = runBlocking {
        download()
        visible = false
        val question = Intent("question")
        updater.onInstallResult(
            result(PackageInstaller.STATUS_PENDING_USER_ACTION).putExtra(Intent.EXTRA_INTENT, question),
        )
        assertNull(shadowOf(context).nextStartedActivity)
        assertEquals(listOf("The update is ready to install"), messages)

        updater.askToInstall()
        assertEquals("question", shadowOf(context).nextStartedActivity.action)
        updater.askToInstall()
        assertNull(shadowOf(context).nextStartedActivity)
    }

    @Test
    fun `offers a saved update again after the app was closed`() = runBlocking {
        download()
        val reopened = newUpdater()
        reopened.restore()
        assertEquals(UpdateState.Available(update, notice = UpdateNotice.SAVED), reopened.state.value)
    }

    @Test
    fun `installs a remembered update after the app was closed`() = runBlocking {
        assertEquals(true, updater.remember(update))
        val reopened = newUpdater()
        reopened.restore()
        assertEquals(UpdateState.Idle, reopened.state.value)

        reopened.installRemembered()
        assertEquals(UpdateState.Available(update, UpdateStep.Downloading(0)), reopened.state.value)
    }

    @Test
    fun `does not install a remembered update that is already installed`() {
        updater.remember(update.copy(version = Version(1, 0, 0)))
        updater.installRemembered()
        assertEquals(UpdateState.Idle, updater.state.value)
    }

    @Test
    fun `does not offer a damaged or postponed update again`() = runBlocking {
        download()
        updater.dismiss()
        assertEquals(listOf("99.0.0.apk"), folder.list().orEmpty().toList())
        assertEquals(UpdateState.Idle, newUpdater().apply { restore() }.state.value)

        updater.install(update)
        File(folder, "99.0.0.apk").writeText("damaged")
        assertEquals(UpdateState.Idle, newUpdater().apply { restore() }.state.value)
    }

    @Test
    fun `a check deletes the file of an older update`() = runBlocking {
        download()
        updater.dismiss()
        updater.check()
        assertEquals(emptyList<String>(), folder.list().orEmpty().toList())
    }

    @Test
    fun `the new version cleans up and says so`() = runBlocking {
        download()
        updater.finish()
        assertEquals(emptyList<String>(), messages)

        updater.install(update.copy(version = Version(1, 0, 0)))
        updater.finish()
        assertEquals(1, messages.size)
        assertEquals(false, File(folder, "1.0.0.apk").exists())
    }

    @Test
    fun `tells about a finished update once`() {
        updater.remember(update)
        assertNull(updater.takeFinished())
        assertEquals(update, UpdateStore(folder).wanted)

        updater.remember(update.copy(version = Version(1, 0, 0)))
        updater.finish()
        assertEquals(Version.parse(BuildConfig.VERSION_NAME), newUpdater().takeFinished())
        assertEquals(emptyList<String>(), folder.list().orEmpty().toList())
        assertNull(newUpdater().takeFinished())
    }

    @Test
    fun `does not notify about an update that the main screen already told about`() {
        updater.remember(update.copy(version = Version(1, 0, 0)))
        updater.takeFinished()
        updater.finish()
        assertEquals(emptyList<String>(), messages)
    }

    @Test
    fun `forgets that there was no update`() = runBlocking {
        answer.countDown()
        updater.check()
        assertEquals(UpdateState.UpToDate, updater.state.value)

        updater.forgetResult()
        assertEquals(UpdateState.Idle, updater.state.value)
    }

    @Test
    fun `checks by itself at most once a day, even after a restart`() = runBlocking {
        answer.countDown()
        updater.checkDaily()
        assertNull(updater.lastCheck.value!!.update)

        manifest = manifest("99.0.0")
        time += DAY - 1
        newUpdater().checkDaily()
        assertEquals(1, checks)

        time++
        newUpdater().checkDaily()
        assertEquals(2, checks)
        val restarted = newUpdater()
        assertEquals(Version(99, 0, 0), restarted.lastCheck.value!!.update!!.version)
        assertEquals(UpdateState.Idle, restarted.state.value)
    }

    @Test
    fun `an update that was seen is only new again when a newer one comes out`() = runBlocking {
        answer.countDown()
        manifest = manifest("99.0.0")
        updater.checkDaily()
        assertEquals(false, updater.lastCheck.value!!.isSeen)
        updater.markSeen()

        time += DAY
        updater.checkDaily()
        assertEquals(true, updater.lastCheck.value!!.isSeen)

        time += DAY
        manifest = manifest("99.0.1")
        updater.checkDaily()
        assertEquals(false, updater.lastCheck.value!!.isSeen)
    }

    @Test
    fun `a failed check of its own stays silent and is repeated`() = runBlocking {
        answer.countDown()
        manifest = "broken"
        updater.checkDaily()
        assertNull(updater.lastCheck.value)
        assertEquals(UpdateState.Idle, updater.state.value)

        manifest = manifest("99.0.0")
        updater.checkDaily()
        assertEquals(2, checks)
    }

    private fun manifest(version: String) =
        """{"version":"$version","commit":"abcdef1","apk":"app.apk","sha256":"${update.sha256}","changelog":"- New"}"""

    private fun newUpdater() = Updater(
        context = context,
        api = UpdateApi(OkHttpClient(), server.url("/repo").toString(), "test"),
        isVisible = { visible },
        notify = { messages += it },
        now = { time },
    )

    private suspend fun download() {
        answer.countDown()
        updater.install(update)
        updater.run()
        assertEquals(UpdateState.Available(update, UpdateStep.Installing), updater.state.value)
    }

    private fun result(status: Int, session: Int = context.packageManager.packageInstaller.mySessions.last().sessionId) =
        Intent()
            .putExtra(PackageInstaller.EXTRA_STATUS, status)
            .putExtra(PackageInstaller.EXTRA_SESSION_ID, session)

    private suspend fun cancelWhileWaiting(alsoDo: () -> Unit = {}, block: suspend () -> Unit) {
        val job = CoroutineScope(Dispatchers.Default).launch { block() }
        requested.await()
        job.cancel()
        alsoDo()
        answer.countDown()
        job.cancelAndJoin()
    }

    private companion object {
        const val DAY = 24 * 60 * 60 * 1000L
    }
}
