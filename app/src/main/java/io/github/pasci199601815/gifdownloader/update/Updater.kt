package io.github.pasci199601815.gifdownloader.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import androidx.annotation.StringRes
import androidx.core.content.IntentCompat
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import io.github.pasci199601815.gifdownloader.BuildConfig
import io.github.pasci199601815.gifdownloader.R
import java.io.File
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data object CheckFailed : UpdateState

    /** [step] is null while the user has to choose. */
    data class Available(
        val update: Update,
        val step: UpdateStep? = null,
        val notice: UpdateNotice? = null,
    ) : UpdateState
}

sealed interface UpdateStep {
    data class Downloading(val percent: Int) : UpdateStep
    data object Installing : UpdateStep
}

enum class UpdateNotice(@StringRes val text: Int) {
    SAVED(R.string.update_saved),
    DOWNLOAD_FAILED(R.string.update_failed),
    NOT_INSTALLED(R.string.update_not_installed),
    NO_STORAGE(R.string.update_no_storage),
}

/** [notify] tells the user something, unless the app is on the screen; [isVisible] says whether it is. */
class Updater(
    private val context: Context,
    private val api: UpdateApi,
    private val isVisible: () -> Boolean,
    private val notify: (String) -> Unit,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val current = checkNotNull(Version.parse(BuildConfig.VERSION_NAME))
    private val store = UpdateStore(File(context.cacheDir, "updates"))
    private val installer = ApkInstaller(context)
    private val running = Mutex()

    @Volatile
    private var session: Int? = null

    /** Android's question whether to install, when it came while the app was not on the screen. */
    private var question: Intent? = null

    private val mutableState = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state = mutableState.asStateFlow()

    private val mutableLastCheck = MutableStateFlow(store.lastCheck?.takeIf { it.update == null || it.update.version > current })
    val lastCheck = mutableLastCheck.asStateFlow()

    /** Looks for an update without showing it. Does nothing if the last successful check is less than a day old. */
    suspend fun checkDaily() {
        val last = lastCheck.value
        if (last != null && now() - last.time in 0 until DAY) return
        try {
            val update = api.findUpdate(current)
            keep(LastCheck(now(), update, isSeen = update != null && last?.isSeen == true && last.update?.version == update.version))
        } catch (_: IOException) {
            // The next start of the app tries again.
        }
    }

    fun markSeen() {
        lastCheck.value?.takeIf { it.update != null && !it.isSeen }?.let { keep(it.copy(isSeen = true)) }
    }

    private fun keep(check: LastCheck) {
        mutableLastCheck.value = check
        try {
            store.lastCheck = check
        } catch (_: IOException) {
            // Without free storage it only lasts until the app closes.
        }
    }

    suspend fun check() {
        if (state.value is UpdateState.Checking) return
        mutableState.value = UpdateState.Checking
        mutableState.value = try {
            val update = api.findUpdate(current)
            store.clear(keep = update)
            keep(LastCheck(now(), update, isSeen = true))
            update?.let { UpdateState.Available(it) } ?: UpdateState.UpToDate
        } catch (_: IOException) {
            UpdateState.CheckFailed
        } catch (e: CancellationException) {
            mutableState.value = UpdateState.Idle
            throw e
        }
    }

    /** Offers an update again that was downloaded but not installed before the app was closed. */
    suspend fun restore() {
        val update = store.wanted ?: return
        if (update.version > current && store.isSaved(update)) {
            mutableState.compareAndSet(UpdateState.Idle, UpdateState.Available(update, notice = UpdateNotice.SAVED))
        }
    }

    /** Lets [installRemembered] install [update] even after Android closed the app. Returns whether that worked. */
    fun remember(update: Update): Boolean = try {
        store.wanted = update
        true
    } catch (_: IOException) {
        mutableState.value = UpdateState.Available(update, notice = UpdateNotice.NO_STORAGE)
        false
    }

    fun installRemembered() {
        store.wanted?.takeIf { it.version > current }?.let(::install)
    }

    /** Downloads [update] if needed and installs it, even when the user leaves the app. */
    fun install(update: Update) {
        question = null
        if (!remember(update)) return
        mutableState.value = UpdateState.Available(update, firstStep(update))
        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK,
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<UpdateWorker>()
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build(),
        )
    }

    /** The work behind [install]. Android may also start it again after it stopped the app. */
    suspend fun run() = running.withLock {
        val update = store.wanted?.takeIf { it.version > current } ?: return
        mutableState.value = UpdateState.Available(update, firstStep(update))
        try {
            if (!store.isSaved(update)) {
                change { it.copy(step = UpdateStep.Downloading(0)) }
                store.save(update) { file ->
                    api.download(update, file) { progress ->
                        change { it.copy(step = UpdateStep.Downloading((progress * 100).toInt())) }
                    }
                }
            }
        } catch (_: IOException) {
            // Cancelling a stalled download ends in an IOException too.
            stopIfCancelled()
            report(UpdateNotice.DOWNLOAD_FAILED)
            return
        } catch (e: CancellationException) {
            change { it.copy(step = null) }
            throw e
        }
        change { it.copy(step = UpdateStep.Installing) }
        try {
            val id = installer.prepare(store.apk(update))
            session = id
            installer.commit(id)
        } catch (_: IOException) {
            stopIfCancelled()
            report(UpdateNotice.NO_STORAGE)
        } catch (e: CancellationException) {
            change { it.copy(step = null) }
            throw e
        }
    }

    fun onInstallResult(intent: Intent) {
        val id = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)
        // An earlier attempt that the current one replaced.
        if (session.let { it != null && it != id }) return
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_SUCCESS -> Unit
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                question = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                report(UpdateNotice.SAVED)
                if (isVisible()) askToInstall()
            }
            PackageInstaller.STATUS_FAILURE_STORAGE -> report(UpdateNotice.NO_STORAGE)
            else -> report(UpdateNotice.NOT_INSTALLED)
        }
    }

    /** Shows Android's question when it is still open. */
    fun askToInstall() {
        question?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        question = null
    }

    /** Called in the new version after an update. The update stays wanted until [takeFinished] tells about it. */
    fun finish() {
        val update = store.wanted?.takeIf { it.version <= current } ?: return
        store.apk(update).delete()
        notify(context.getString(R.string.update_done, current))
    }

    /** Returns the new version the first time that this is called after an update, even if [finish] did not run yet. */
    fun takeFinished(): Version? {
        if (store.wanted.let { it == null || it.version > current }) return null
        store.clear()
        return current
    }

    /** Drops the result of an earlier check, which may no longer be true. */
    fun forgetResult() = mutableState.update {
        if (it is UpdateState.UpToDate || it is UpdateState.CheckFailed) UpdateState.Idle else it
    }

    /** Keeps the APK, in case the user changes their mind. */
    fun dismiss() {
        WorkManager.getInstance(context).cancelUniqueWork(WORK)
        store.wanted = null
        question = null
        mutableState.value = UpdateState.Idle
    }

    private fun firstStep(update: Update) =
        if (store.apk(update).exists()) UpdateStep.Installing else UpdateStep.Downloading(0)

    private suspend fun stopIfCancelled() {
        if (!currentCoroutineContext().isActive) change { it.copy(step = null) }
        currentCoroutineContext().ensureActive()
    }

    private fun report(notice: UpdateNotice) {
        val update = store.wanted ?: return
        mutableState.value = UpdateState.Available(update, notice = notice)
        notify(context.getString(notice.text))
    }

    /** A dismissed sheet must not come back while the download is still stopping. */
    private fun change(block: (UpdateState.Available) -> UpdateState.Available) =
        mutableState.update { if (it is UpdateState.Available) block(it) else it }

    private companion object {
        const val WORK = "update"
        const val DAY = 24 * 60 * 60 * 1000L
    }
}
