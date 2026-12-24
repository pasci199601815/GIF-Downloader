package io.github.pasci199601815.gifdownloader.work

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.CoroutineWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.WorkManagerTestInitHelper
import androidx.work.workDataOf
import io.github.pasci199601815.gifdownloader.settings.Settings
import io.github.pasci199601815.gifdownloader.work.Conversion.State
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ConversionQueueTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var succeeds = CompletableDeferred(true)
    private var output = workDataOf()
    private val queue by lazy { ConversionQueue(context) }

    @Before
    fun start() {
        val factory = object : WorkerFactory() {
            override fun createWorker(appContext: Context, workerClassName: String, workerParameters: WorkerParameters) =
                object : CoroutineWorker(appContext, workerParameters) {
                    override suspend fun doWork() = if (succeeds.await()) Result.success(output) else Result.failure()
                }
        }
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration.Builder().setWorkerFactory(factory).build(),
        )
    }

    @Test
    fun `keeps the saved entry when the same post is converted again`() = runTest {
        assertTrue(queue.add(LINK, Settings()))
        await { it.size == 1 && it[0].state is State.Saved }

        succeeds = CompletableDeferred(false)
        assertTrue(queue.add(LINK, Settings()))

        val states = await { list -> list.size == 2 && list.any { it.state is State.Failed } }.map { it.state::class }
        assertEquals(setOf(State.Saved::class, State.Failed::class), states.toSet())
    }

    @Test
    fun `replaces a failed entry`() = runTest {
        succeeds = CompletableDeferred(false)
        queue.add(LINK, Settings())
        val failed = await { it.size == 1 && it[0].state is State.Failed }.single()

        succeeds = CompletableDeferred(true)
        queue.add(LINK, Settings())

        val saved = await { list -> list.any { it.state is State.Saved } }.single()
        assertFalse(failed.id == saved.id)
    }

    @Test
    fun `ignores a post that is still being converted`() = runTest {
        succeeds = CompletableDeferred()
        queue.add(LINK, Settings())
        await { it.size == 1 }
        queue.add(LINK, Settings())
        // Entries are added in order, so the ignored one was handled once this one shows up.
        queue.add("https://x.com/jack/status/21", Settings())

        assertEquals(2, await { list -> list.any { it.link.endsWith("/21") } }.size)
    }

    @Test
    fun `links a short link to its post once that is known`() = runTest {
        output = workDataOf(ConvertWorker.LINK to "https://x.com/i/status/20")
        queue.add("https://t.co/grudNa6zIH", Settings())

        val saved = await { list -> list.any { it.state is State.Saved } }.single()
        assertEquals("https://x.com/i/status/20", saved.link)
    }

    @Test
    fun `rejects text without a post`() = assertFalse(queue.add("https://example.com", Settings()))

    private suspend fun await(condition: (List<Conversion>) -> Boolean) = queue.conversions.first(condition)

    private companion object {
        const val LINK = "https://x.com/jack/status/20"
    }
}
