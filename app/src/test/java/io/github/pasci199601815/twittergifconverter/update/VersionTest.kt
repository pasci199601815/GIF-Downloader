package io.github.pasci199601815.twittergifconverter.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionTest {
    @Test
    fun `reads versions and tags`() {
        assertEquals(Version(1, 2, 3), Version.parse("1.2.3"))
        assertEquals(Version(1, 2, 3), Version.parse("v1.2.3"))
    }

    @Test
    fun `rejects other tags`() {
        listOf("", "1.2", "v1.2.3-beta", "nightly", "1.2.3.4").forEach { assertNull(it, Version.parse(it)) }
    }

    @Test
    fun `compares numerically`() {
        assertTrue(Version(1, 10, 0) > Version(1, 9, 9))
        assertTrue(Version(2, 0, 0) > Version(1, 99, 99))
        assertTrue(Version(1, 0, 1) > Version(1, 0, 0))
    }
}
