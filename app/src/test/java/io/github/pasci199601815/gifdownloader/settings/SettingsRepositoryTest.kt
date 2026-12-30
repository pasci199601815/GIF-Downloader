package io.github.pasci199601815.gifdownloader.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun TestScope.store() =
        PreferenceDataStoreFactory.create(scope = backgroundScope) { File(folder.root, "test.preferences_pb") }

    @Test
    fun `starts with the highest quality, the system theme, asking before saving and checking for updates`() = runTest {
        assertEquals(
            Settings(Quality.BEST, FrameRate.ORIGINAL, ThemeMode.SYSTEM, folder = null, askBeforeSaving = true, checkForUpdates = true),
            SettingsRepository(store()).settings.first(),
        )
    }

    @Test
    fun `keeps every setting`() = runTest {
        val repository = SettingsRepository(store())
        repository.setQuality(Quality.SMALL)
        repository.setFrameRate(FrameRate.FPS_10)
        repository.setTheme(ThemeMode.DARK)
        repository.setFolder("content://tree")
        repository.setAskBeforeSaving(false)
        repository.setCheckForUpdates(false)
        assertEquals(
            Settings(Quality.SMALL, FrameRate.FPS_10, ThemeMode.DARK, "content://tree", askBeforeSaving = false, checkForUpdates = false),
            repository.settings.first(),
        )
        repository.setFolder(null)
        assertNull(repository.settings.first().folder)
    }

    @Test
    fun `ignores values it does not know`() = runTest {
        val store = store()
        store.edit { it[stringPreferencesKey("quality")] = "ULTRA" }
        assertEquals(Quality.BEST, SettingsRepository(store).settings.first().quality)
    }
}
