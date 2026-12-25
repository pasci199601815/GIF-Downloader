package io.github.pasci199601815.gifdownloader.ui

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.pasci199601815.gifdownloader.BuildConfig
import io.github.pasci199601815.gifdownloader.update.Version
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChangelogTest {
    private val changelog = ApplicationProvider.getApplicationContext<Context>().readChangelog()

    @Test
    fun `lists all versions from this one to the first`() {
        val versions = changelog.map { Version.parse(it.version)!! }
        assertEquals(BuildConfig.VERSION_NAME, changelog.first().version)
        assertEquals("1.0.0", changelog.last().version)
        assertEquals(versions.sortedDescending(), versions)
    }

    @Test
    fun `each version has only a plain list of changes`() {
        changelog.flatMap { it.changes.lines() }.forEach {
            assertTrue(it, it.startsWith("- ") && it.none { char -> char in "*`[" })
        }
    }
}
