package io.github.pasci199601815.gifdownloader.settings

import android.content.Context
import androidx.annotation.StringRes
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.pasci199601815.gifdownloader.R
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class Quality(@StringRes val label: Int, @StringRes val description: Int) {
    BEST(R.string.quality_best, R.string.quality_best_description),
    BALANCED(R.string.quality_balanced, R.string.quality_balanced_description),
    SMALL(R.string.quality_small, R.string.quality_small_description),
}

/** GIF delays are whole hundredths of a second, so the fixed rates are ones that divide 100. */
enum class FrameRate(@StringRes val label: Int, val fps: Int?) {
    ORIGINAL(R.string.frame_rate_original, null),
    FPS_25(R.string.frame_rate_25, 25),
    FPS_20(R.string.frame_rate_20, 20),
    FPS_10(R.string.frame_rate_10, 10),
}

enum class ThemeMode(@StringRes val label: Int) {
    SYSTEM(R.string.theme_system),
    LIGHT(R.string.theme_light),
    DARK(R.string.theme_dark),
}

data class Settings(
    val quality: Quality = Quality.BEST,
    val frameRate: FrameRate = FrameRate.ORIGINAL,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    /** Tree URI from the system folder picker, or null for Pictures/GIFs. */
    val folder: String? = null,
    /** Shows the options for each shared post instead of saving it right away. */
    val askBeforeSaving: Boolean = true,
    /** Looks for a new version when the app opens, at most once a day. */
    val checkForUpdates: Boolean = true,
)

private val Context.dataStore by preferencesDataStore("settings")

class SettingsRepository(private val store: DataStore<Preferences>) {
    constructor(context: Context) : this(context.dataStore)

    val settings: Flow<Settings> = store.data.map { prefs ->
        Settings(
            quality = enumOr(prefs[QUALITY], Quality.BEST),
            frameRate = enumOr(prefs[FRAME_RATE], FrameRate.ORIGINAL),
            theme = enumOr(prefs[THEME], ThemeMode.SYSTEM),
            folder = prefs[FOLDER],
            askBeforeSaving = prefs[ASK_BEFORE_SAVING] ?: true,
            checkForUpdates = prefs[CHECK_FOR_UPDATES] ?: true,
        )
    }

    suspend fun setQuality(value: Quality) = set(QUALITY, value.name)

    suspend fun setFrameRate(value: FrameRate) = set(FRAME_RATE, value.name)

    suspend fun setTheme(value: ThemeMode) = set(THEME, value.name)

    suspend fun setFolder(value: String?) = set(FOLDER, value)

    suspend fun setAskBeforeSaving(value: Boolean) {
        store.edit { it[ASK_BEFORE_SAVING] = value }
    }

    suspend fun setCheckForUpdates(value: Boolean) {
        store.edit { it[CHECK_FOR_UPDATES] = value }
    }

    private suspend fun set(key: Preferences.Key<String>, value: String?) {
        store.edit { if (value == null) it.remove(key) else it[key] = value }
    }

    private inline fun <reified T : Enum<T>> enumOr(name: String?, default: T): T =
        enumValues<T>().find { it.name == name } ?: default

    private companion object {
        val QUALITY = stringPreferencesKey("quality")
        val FRAME_RATE = stringPreferencesKey("frame_rate")
        val THEME = stringPreferencesKey("theme")
        val FOLDER = stringPreferencesKey("folder")
        val ASK_BEFORE_SAVING = booleanPreferencesKey("ask_before_saving")
        val CHECK_FOR_UPDATES = booleanPreferencesKey("check_for_updates")
    }
}
