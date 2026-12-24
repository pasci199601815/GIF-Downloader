package io.github.pasci199601815.gifdownloader.update

import java.io.File
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class UpdateApiTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val server = MockWebServer()
    private val api by lazy { UpdateApi(OkHttpClient(), server.url("/repo").toString(), "test") }

    @Before
    fun start() = server.start()

    @After
    fun stop() = server.close()

    @Test
    fun `finds a newer release`() = runTest {
        server.enqueue(MockResponse(body = release("1.1.0")))

        val update = api.findUpdate(Version(1, 0, 0))

        val apk = server.url("/repo/releases/download/v1.1.0/app.apk").toString()
        val page = server.url("/repo/releases/tag/v1.1.0").toString()
        val released = Instant.parse("2026-12-24T00:50:00Z")
        assertEquals(Update(Version(1, 1, 0), "0123456", released, "- New", apk, page, "c0ffee"), update)
        assertEquals("/repo/releases/latest/download/update.json", server.takeRequest().url.encodedPath)
    }

    @Test
    fun `finds a release without a usable release time`() = runTest {
        for (released in listOf("", """"released":"today",""")) {
            server.enqueue(MockResponse(body = release("1.1.0", released)))
            val update = api.findUpdate(Version(1, 0, 0))
            assertEquals(Version(1, 1, 0), update?.version)
            assertNull(update?.released)
        }
    }

    @Test
    fun `ignores the installed version and older ones`() = runTest {
        server.enqueue(MockResponse(body = release("1.1.0")))
        assertNull(api.findUpdate(Version(1, 1, 0)))
        server.enqueue(MockResponse(body = release("1.1.0")))
        assertNull(api.findUpdate(Version(1, 2, 0)))
    }

    @Test
    fun `treats a repo without releases as up to date`() = runTest {
        server.enqueue(MockResponse(code = 404))
        assertNull(api.findUpdate(Version(1, 0, 0)))
    }

    @Test
    fun `reports a failed check`() = runTest {
        server.enqueue(MockResponse(code = 403))
        try {
            api.findUpdate(Version(1, 0, 0))
            fail("Expected an error")
        } catch (_: IOException) {
        }
    }

    @Test
    fun `downloads the apk with progress`() = runTest {
        server.enqueue(MockResponse(body = "apk"))
        val target = File(folder.root, "update.apk")
        var progress = 0f

        val update = Update(Version(1, 1, 0), "", null, "", server.url("/app.apk").toString(), "", "")
        api.download(update, target) { progress = it }

        assertEquals("apk", target.readText())
        assertEquals(1f, progress)
    }

    private fun release(version: String, released: String = """"released":"2026-12-24T00:50:00Z",""") =
        """{"version":"$version","commit":"0123456789abcdef",$released"changelog":"- New\n","apk":"app.apk","sha256":"c0ffee"}"""
}
