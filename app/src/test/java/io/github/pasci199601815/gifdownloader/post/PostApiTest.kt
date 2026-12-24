package io.github.pasci199601815.gifdownloader.post

import io.github.pasci199601815.gifdownloader.ConversionError
import io.github.pasci199601815.gifdownloader.ConversionException
import java.io.File
import java.time.Instant
import kotlinx.coroutines.test.runTest
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import mockwebserver3.SocketEffect
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PostApiTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val server = MockWebServer()
    private val responses = mutableMapOf<String, MockResponse>()
    private lateinit var api: PostApi

    @Before
    fun start() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) =
                responses[request.url.encodedPath] ?: MockResponse(code = 500)
        }
        server.start()
        val base = server.url("/").toString().removeSuffix("/")
        api = PostApi(OkHttpClient(), "$base/fx", "$base/vx", "test-agent")
    }

    @After
    fun stop() = server.close()

    @Test
    fun `reads all gifs of a post and skips other media`() = runTest {
        fx(
            """{"code":200,"tweet":{"author":{"screen_name":"jack"},"created_timestamp":1798103374,"media":{"all":[
               {"type":"photo","url":"https://a/p.jpg"},
               {"type":"gif","url":"https://a/1.mp4","width":1},
               {"type":"video","url":"https://a/v.mp4"},
               {"type":"gif","url":"https://a/2.mp4"}]}}}""",
        )
        val gifs = listOf("https://a/1.mp4", "https://a/2.mp4")
        assertEquals(Post("20", "jack", Instant.ofEpochSecond(1798103374), gifs), api.getPost("20"))
        assertEquals("test-agent", server.takeRequest().headers["User-Agent"])
    }

    @Test
    fun `falls back to vxtwitter`() = runTest {
        vx("""{"user_screen_name":"jack","date_epoch":1798103374,"media_extended":[{"type":"gif","url":"https://a/1.mp4"}]}""")
        listOf(MockResponse(code = 503), MockResponse(body = "<html>"), MockResponse(code = 404)).forEach {
            responses["/fx/status/20"] = it
            val expected = Post("20", "jack", Instant.ofEpochSecond(1798103374), listOf("https://a/1.mp4"))
            assertEquals(expected, api.getPost("20"))
        }
    }

    @Test
    fun `reports a post without a gif`() = runTest {
        fx("""{"tweet":{"author":{"screen_name":"jack"}}}""")
        assertError(ConversionError.NO_GIF) { api.getPost("20") }
    }

    @Test
    fun `reports an unavailable post even if the fallback is broken`() = runTest {
        responses["/fx/status/20"] = MockResponse(code = 404)
        assertError(ConversionError.POST_UNAVAILABLE) { api.getPost("20") }
    }

    @Test
    fun `reports broken services and a missing connection`() = runTest {
        assertError(ConversionError.SERVICE) { api.getPost("20") }
        server.close()
        assertError(ConversionError.NETWORK) { api.getPost("20") }
    }

    @Test
    fun `downloads a file with progress`() = runTest {
        val content = "x".repeat(200_000)
        responses["/file"] = MockResponse(body = content)
        val target = File(folder.root, "out")
        val progress = mutableListOf<Int>()
        api.download(server.url("/file").toString(), target, progress::add)
        assertEquals(content, target.readText())
        assertEquals(100, progress.last())
        assertEquals(progress.sorted(), progress)
    }

    @Test
    fun `reports failed downloads`() = runTest {
        val target = File(folder.root, "out")
        responses["/gone"] = MockResponse(code = 404)
        assertError(ConversionError.DOWNLOAD) { api.download(server.url("/gone").toString(), target) {} }
        responses["/cut"] = MockResponse.Builder().body("x".repeat(100_000))
            .onResponseBody(SocketEffect.ShutdownConnection).build()
        assertError(ConversionError.NETWORK) { api.download(server.url("/cut").toString(), target) {} }
    }

    @Test
    fun `needs no request for a normal link`() = runTest {
        assertEquals("20", api.resolvePostId("https://goyimx.com/jack/status/20"))
        assertError(ConversionError.BAD_LINK) { api.resolvePostId("https://example.com") }
        assertEquals(0, server.requestCount)
    }

    private fun fx(body: String) {
        responses["/fx/status/20"] = MockResponse(body = body)
    }

    private fun vx(body: String) {
        responses["/vx/Twitter/status/20"] = MockResponse(body = body)
    }

    private suspend fun assertError(expected: ConversionError, block: suspend () -> Unit) {
        try {
            block()
        } catch (e: ConversionException) {
            assertEquals(expected, e.error)
            return
        }
        fail("Expected $expected")
    }
}
