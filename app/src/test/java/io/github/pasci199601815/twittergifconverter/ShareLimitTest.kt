package io.github.pasci199601815.twittergifconverter

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareLimitTest {
    private var time = 0L
    private val limit = ShareLimit { time }

    @Test
    fun `stops a burst and recovers once it is over`() {
        repeat(ShareLimit.MAX) { assertTrue(limit.allow()) }
        assertFalse(limit.allow())

        time = ShareLimit.PERIOD_MS - 1
        assertFalse(limit.allow())

        time = ShareLimit.PERIOD_MS
        assertTrue(limit.allow())
    }
}
