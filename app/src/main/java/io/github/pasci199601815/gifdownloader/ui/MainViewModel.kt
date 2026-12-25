package io.github.pasci199601815.gifdownloader.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.pasci199601815.gifdownloader.App
import io.github.pasci199601815.gifdownloader.post.PostLink
import io.github.pasci199601815.gifdownloader.settings.FrameRate
import io.github.pasci199601815.gifdownloader.settings.Quality
import io.github.pasci199601815.gifdownloader.settings.Settings
import io.github.pasci199601815.gifdownloader.settings.ThemeMode
import io.github.pasci199601815.gifdownloader.update.UpdateState
import io.github.pasci199601815.gifdownloader.update.Version
import io.github.pasci199601815.gifdownloader.work.Conversion
import io.github.pasci199601815.gifdownloader.work.Notifications
import java.util.UUID
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The screens that open from the top bar. */
enum class Page { HELP, ABOUT, SETTINGS }

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as App

    val settings: StateFlow<Settings?> =
        app.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Null until they are loaded. */
    val conversions: StateFlow<List<Conversion>?> =
        app.queue.conversions.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    var link by mutableStateOf("")
        private set
    var isBadLink by mutableStateOf(false)
        private set

    /** Null on the main screen. */
    var page by mutableStateOf<Page?>(null)
        private set

    /** The version to tell about after an update. */
    var updatedTo by mutableStateOf<Version?>(null)
        private set

    init {
        save { app.updater.restore() }
    }

    fun editLink(text: String) {
        link = text
        isBadLink = false
    }

    fun showLink(text: String) {
        link = text
        checkLink()
        page = null
    }

    fun checkLink() {
        isBadLink = !PostLink.isSupported(link)
    }

    fun openPage(target: Page) {
        forgetUpdateCheck()
        page = target
    }

    fun closePage() {
        page = null
    }

    fun convert(text: String): Boolean {
        val added = app.queue.add(text, settings.value ?: return false)
        if (added) editLink("")
        return added
    }

    fun cancel(id: UUID) = app.queue.cancel(id)

    fun clearFinished() = app.queue.clearFinished()

    val update: StateFlow<UpdateState> = app.updater.state

    fun checkForUpdate() = save { app.updater.check() }

    fun forgetUpdateCheck() = app.updater.forgetResult()

    fun installUpdate() {
        (update.value as? UpdateState.Available)?.let { app.updater.install(it.update) }
    }

    fun rememberUpdate(): Boolean =
        (update.value as? UpdateState.Available)?.let { app.updater.remember(it.update) } ?: false

    fun installRememberedUpdate() = app.updater.installRemembered()

    fun continueInstall() = app.updater.askToInstall()

    fun showFinishedUpdate() {
        updatedTo = app.updater.takeFinished() ?: return
        Notifications(app).hideUpdate()
    }

    fun forgetFinishedUpdate() {
        updatedTo = null
    }

    fun dismissUpdate() = app.updater.dismiss()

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
