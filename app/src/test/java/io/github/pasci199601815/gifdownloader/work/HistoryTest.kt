package io.github.pasci199601815.gifdownloader.work

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import io.github.pasci199601815.gifdownloader.ConversionError
import io.github.pasci199601815.gifdownloader.work.HistoryEntry.Removal
import io.github.pasci199601815.gifdownloader.work.HistoryEntry.Result
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class HistoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `reads back what it wrote`() = runTest {
        val entries = listOf(
            HistoryEntry("a", "https://x.com/i/status/1", 1, Result.Saved(listOf("content://1"), "jack", 5)),
            HistoryEntry("b", "https://x.com/i/status/2", 2, Result.Failed(ConversionError.NETWORK), Removal.WITH_GIFS),
            HistoryEntry("c", "https://x.com/i/status/3", 3, Result.Cancelled),
        )
        val file = ByteArrayOutputStream().also { HistorySerializer.writeTo(entries, it) }
        assertEquals(entries, HistorySerializer.readFrom(file.toByteArray().inputStream()))
    }

    /** Installed apps have files like this one. */
    @Test
    fun `reads the format of 2_3_0`() = runTest {
        val file = """[{"id":"a","link":"https://x.com/i/status/1","addedAt":1,
            |"result":{"type":"saved","gifs":["content://1"],"author":"jack","postedAt":5},"later":true}]""".trimMargin()
        assertEquals(
            listOf(HistoryEntry("a", "https://x.com/i/status/1", 1, Result.Saved(listOf("content://1"), "jack", 5))),
            HistorySerializer.readFrom(file.byteInputStream()),
        )
    }

    @Test
    fun `shows a change to readers that start while it is written`() = runTest {
        val isWriting = CompletableDeferred<Unit>()
        val mayFinish = CompletableDeferred<Unit>()
        val serializer = object : Serializer<List<HistoryEntry>> by HistorySerializer {
            override suspend fun writeTo(t: List<HistoryEntry>, output: OutputStream) {
                isWriting.complete(Unit)
                mayFinish.await()
                HistorySerializer.writeTo(t, output)
            }
        }
        val history = History(DataStoreFactory.create(serializer, scope = backgroundScope) { File(folder.root, "history.json") })
        assertEquals(emptyList<HistoryEntry>(), history.entries.first())

        val entry = HistoryEntry("a", "https://x.com/i/status/1", 1, Result.Cancelled)
        launch { history.put(entry) }
        isWriting.await()
        val seen = async { history.entries.first { it.isNotEmpty() } }
        runCurrent()
        mayFinish.complete(Unit)

        assertEquals(listOf(entry), seen.await())
    }

    @Test
    fun `reports a broken file`() {
        assertThrows(CorruptionException::class.java) { runTest { HistorySerializer.readFrom("[{".byteInputStream()) } }
    }
}
