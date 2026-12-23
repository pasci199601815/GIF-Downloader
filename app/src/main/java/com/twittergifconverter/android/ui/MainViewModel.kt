package com.twittergifconverter.android.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.twittergifconverter.android.App
import com.twittergifconverter.android.post.PostLink
import com.twittergifconverter.android.settings.FrameRate
import com.twittergifconverter.android.settings.Quality
import com.twittergifconverter.android.settings.Settings
import com.twittergifconverter.android.settings.ThemeMode
import com.twittergifconverter.android.update.Update
import com.twittergifconverter.android.update.UpdateState
import com.twittergifconverter.android.work.Conversion
import java.util.UUID
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as App

    val settings: StateFlow<Settings?> =
        app.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val conversions: StateFlow<List<Conversion>> =
        app.queue.conversions.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    var link by mutableStateOf("")
        private set
    var isBadLink by mutableStateOf(false)
        private set

    var settingsOpen by mutableStateOf(false)

    private var download: Job? = null

    fun editLink(text: String) {
        link = text
        isBadLink = false
    }

    fun showLink(text: String) {
        link = text
        isBadLink = !PostLink.isSupported(text)
        settingsOpen = false
    }

    fun convert(text: String): Boolean {
        val added = app.queue.add(text)
        if (added) editLink("")
        return added
    }

    fun cancel(id: UUID) = app.queue.cancel(id)

    fun clearFinished() = app.queue.clearFinished()

    val update: StateFlow<UpdateState> = app.updater.state

    fun checkForUpdate() = save { app.updater.check() }

    fun installUpdate(update: Update) {
        download = viewModelScope.launch { app.updater.install(update) }
    }

    fun dismissUpdate() {
        download?.cancel()
        app.updater.dismiss()
    }

    fun setQuality(value: Quality) = save { app.settings.setQuality(value) }

    fun setFrameRate(value: FrameRate) = save { app.settings.setFrameRate(value) }

    fun setTheme(value: ThemeMode) = save { app.settings.setTheme(value) }

    fun setAskBeforeSaving(value: Boolean) = app.applicationScope.launch { app.settings.setAskBeforeSaving(value) }

    fun setFolder(uri: Uri?) {
        if (uri != null) {
            app.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }
        save { app.settings.setFolder(uri?.toString()) }
    }

    private fun save(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
