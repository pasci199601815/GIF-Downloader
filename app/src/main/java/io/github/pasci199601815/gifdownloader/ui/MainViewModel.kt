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
import io.github.pasci199601815.gifdownloader.update.LastCheck
import io.github.pasci199601815.gifdownloader.update.UpdateState
import io.github.pasci199601815.gifdownloader.update.Version
import io.github.pasci199601815.gifdownloader.work.Conversion
import io.github.pasci199601815.gifdownloader.work.Notifications
import java.util.UUID
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The screens that open from the top bar. */
enum class Page { HELP, ABOUT, SETTINGS }

data class Removal(val ids: Set<UUID>, val gifs: Int, val deletesGifs: Boolean)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as App

    val settings: StateFlow<Settings?> =
        app.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Null until they are loaded. */
    val conversions: StateFlow<List<Conversion>?> =
        app.queue.conversions.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)

    var link by mutableStateOf("")
        private set
    var isBadLink by mutableStateOf(false)
        private set

    /** The conversions chosen in the history, or null while the user is not selecting. */
    var selection by mutableStateOf<Set<UUID>?>(null)
        private set

    /** The last removal, while the user can undo it. */
    var removal by mutableStateOf<Removal?>(null)
        private set

    /** Null on the main screen. */
    var page by mutableStateOf<Page?>(null)
        private set

    /** The version to tell about after an update. */
    var updatedTo by mutableStateOf<Version?>(null)
        private set

    init {
        save { app.updater.restore() }
        // Android may have ended the app before it could finish them.
        finishRemovals()
    }

    fun editLink(text: String) {
        link = text
        isBadLink = false
    }

    fun showLink(text: String) {
        link = text
        checkLink()
        page = null
        endSelection()
    }

    fun checkLink() {
        isBadLink = !PostLink.isSupported(link)
    }

    fun openPage(target: Page) {
        forgetUpdateCheck()
        if (target == Page.ABOUT) app.updater.markSeen()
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

    fun startSelection(id: UUID? = null) {
        selection = setOfNotNull(id)
    }

    fun toggleSelected(id: UUID) {
        selection = selection?.let { if (id in it) it - id else it + id }
    }

    fun select(ids: Set<UUID>) {
        selection = ids
    }

    fun endSelection() {
        selection = null
    }

    fun remove(conversions: List<Conversion>, deleteGifs: Boolean) {
        val ids = conversions.map { it.id }.toSet()
        // Only the last removal can be undone.
        finishRemovals()
        inOrder { app.queue.remove(ids, deleteGifs) }
        removal = Removal(ids, conversions.availableGifs().size, deleteGifs)
        endSelection()
    }

    fun undoRemoval(undone: Removal) {
        inOrder { app.queue.undoRemoval(undone.ids) }
        if (removal == undone) removal = null
    }

    /** Returns whether some GIFs could not be deleted. */
    suspend fun finishRemoval(finished: Removal): Boolean {
        val isStuck = inOrder { app.queue.finishRemovals(finished.ids) }
        if (removal == finished) removal = null
        return isStuck.await()
    }

    fun finishRemovals() {
        inOrder { app.queue.finishRemovals() }
        removal = null
    }

    /** Finishes even when the screen closes. Starts right away, so that leaving the app cannot overtake a tap on "Undo". */
    private fun <T> inOrder(change: suspend () -> T) =
        app.applicationScope.async(start = CoroutineStart.UNDISPATCHED) { change() }

    val update: StateFlow<UpdateState> = app.updater.state

    val lastUpdateCheck: StateFlow<LastCheck?> = app.updater.lastCheck

    fun checkForUpdate() = save { app.updater.check() }

    fun checkForUpdateDaily() = save { if (app.settings.settings.first().checkForUpdates) app.updater.checkDaily() }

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

    fun setCheckForUpdates(value: Boolean) = save { app.settings.setCheckForUpdates(value) }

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
