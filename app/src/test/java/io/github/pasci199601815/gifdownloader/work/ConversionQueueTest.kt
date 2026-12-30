package io.github.pasci199601815.gifdownloader.work

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.CoroutineWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.WorkManagerTestInitHelper
import androidx.work.workDataOf
import io.github.pasci199601815.gifdownloader.settings.Settings
import io.github.pasci199601815.gifdownloader.work.Conversion.State
import java.util.UUID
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
    private val history = History(context)
    private val queue by lazy { ConversionQueue(context, history) }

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
    fun `moves finished work out of WorkManager, which would forget it`() = runTest {
        output = workDataOf(ConvertWorker.GIFS to arrayOf(GIF), ConvertWorker.AUTHOR to "jack", ConvertWorker.POSTED_AT to 5L)
        queue.add(LINK, Settings())
        await { it.singleOrNull()?.state is State.Saved }

        val works = WorkManager.getInstance(context).getWorkInfosByTagFlow(ConvertWorker.TAG)
        assertEquals(emptyList<WorkInfo>(), works.first { it.isEmpty() })
        assertEquals(HistoryEntry.Result.Saved(listOf(GIF), "jack", 5), history.entries.first().single().result)
    }

    @Test
    fun `keeps a cancelled entry`() = runTest {
        succeeds = CompletableDeferred()
        queue.add(LINK, Settings())
        queue.cancel(await { it.size == 1 }.single().id)

        await { it.singleOrNull()?.state is State.Cancelled }
    }

    @Test
    fun `brings a removed entry back until the removal is finished`() = runTest {
        queue.add(LINK, Settings())
        val saved = await { it.singleOrNull()?.state is State.Saved }.single()

        queue.remove(setOf(saved.id), deleteGifs = true)
        await { it.isEmpty() }
        queue.undoRemoval(setOf(saved.id))
        assertEquals(saved, await { it.isNotEmpty() }.single())

        queue.remove(setOf(saved.id), deleteGifs = false)
        assertFalse(queue.finishRemovals(setOf(saved.id)))
        queue.undoRemoval(setOf(saved.id))
        assertEquals(emptyList<HistoryEntry>(), history.entries.first())
    }

    @Test
    fun `finishes a removal that was interrupted`() = runTest {
        history.put(entry("https://x.com/i/status/1").copy(removal = HistoryEntry.Removal.WITH_GIFS))
        history.put(entry("https://x.com/i/status/2"))
        queue.finishRemovals()

        assertEquals(listOf("https://x.com/i/status/2"), await { it.isNotEmpty() }.map { it.link })
        assertEquals(1, history.entries.first().size)
    }

    private fun entry(link: String) =
        HistoryEntry(UUID.randomUUID().toString(), link, addedAt = 0, HistoryEntry.Result.Saved(listOf(GIF), null, null))

    @Test
    fun `rejects text without a post`() = assertFalse(queue.add("https://example.com", Settings()))

    private suspend fun await(condition: (List<Conversion>) -> Boolean) = queue.conversions.first(condition)

    private companion object {
        const val GIF = "content://media/external/images/media/1"
        const val LINK = "https://x.com/jack/status/20"
    }
}
