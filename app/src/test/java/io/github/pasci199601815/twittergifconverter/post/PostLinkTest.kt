package io.github.pasci199601815.twittergifconverter.post

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PostLinkTest {
    @Test
    fun `finds the post id on x, twitter and mirrors`() {
        val links = listOf(
            "https://x.com/jack/status/20",
            "https://twitter.com/jack/status/20?s=20&t=abc",
            "https://mobile.twitter.com/jack/statuses/20",
            "https://x.com/i/status/20",
            "https://x.com/i/web/status/20",
            "https://x.com/jack/status/20/photo/1",
            "https://fxtwitter.com/jack/status/20",
            "https://fixupx.com/jack/status/20/en",
            "https://vxtwitter.com/jack/status/20",
            "https://goyimx.com/jack/status/20",
            "https://d.fxtwitter.com/jack/status/20.mp4",
            "http://some-new-mirror.example/jack/status/20#m",
            "x.com/jack/status/20",
            "HTTPS://X.COM/jack/STATUS/20",
        )
        links.forEach { assertEquals(it, "20", PostLink.findPostId(it)) }
    }

    @Test
    fun `finds the link inside shared text`() {
        assertEquals(
            "2017012886430769609",
            PostLink.findPostId("Look at this! https://x.com/pdxdylan/status/2017012886430769609?s=46\nSent from X"),
        )
    }

    @Test
    fun `uses the first post when there are several`() {
        assertEquals("1", PostLink.findPostId("https://x.com/a/status/1 https://x.com/a/status/2"))
    }

    @Test
    fun `rejects text without a post`() {
        val texts = listOf(
            "",
            "hello",
            "https://x.com/jack",
            "https://x.com/jack/status/",
            "https://x.com/jack/status/abc",
            "/jack/status/20",
            "https://x.com/jack/status/12345678901234567890123",
            "https://example.com/?next=/jack/status/20",
        )
        texts.forEach {
            assertNull(it, PostLink.findPostId(it))
            assertFalse(it, PostLink.isSupported(it))
        }
    }

    @Test
    fun `recognises t co short links`() {
        assertEquals("https://t.co/grudNa6zIH", PostLink.findShortLink("GIF: http://t.co/grudNa6zIH."))
        assertTrue(PostLink.isSupported("t.co/grudNa6zIH"))
        assertNull(PostLink.findShortLink("https://at.co/grudNa6zIH"))
    }
}
