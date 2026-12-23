package io.github.pasci199601815.twittergifconverter.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import io.github.pasci199601815.twittergifconverter.BuildConfig
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data object CheckFailed : UpdateState

    /** [progress] is null unless the APK is being downloaded. */
    data class Available(val update: Update, val progress: Float? = null, val failed: Boolean = false) : UpdateState
}

class Updater(private val context: Context, private val api: UpdateApi) {
    private val current = checkNotNull(Version.parse(BuildConfig.VERSION_NAME))
    private val mutableState = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state = mutableState.asStateFlow()

    suspend fun check() {
        if (state.value is UpdateState.Checking) return
        mutableState.value = UpdateState.Checking
        mutableState.value = try {
            api.findUpdate(current)?.let { UpdateState.Available(it) } ?: UpdateState.UpToDate
        } catch (_: IOException) {
            UpdateState.CheckFailed
        } catch (e: CancellationException) {
            mutableState.value = UpdateState.Idle
            throw e
        }
    }

    /** Android's own installer asks for confirmation and rejects an APK signed with another key. */
    suspend fun install(update: Update) {
        val apk = File(context.cacheDir, "updates/update.apk")
        mutableState.value = UpdateState.Available(update, progress = 0f)
        mutableState.value = try {
            api.download(update, apk) { progress ->
                // A dismissed sheet must not come back while the download is still stopping.
                mutableState.update { if (it is UpdateState.Available) it.copy(progress = progress) else it }
            }
            context.startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(
                        FileProvider.getUriForFile(context, "${context.packageName}.files", apk),
                        "application/vnd.android.package-archive",
                    )
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            UpdateState.Available(update)
        } catch (_: IOException) {
            // Cancelling a stalled download ends in an IOException too.
            if (!currentCoroutineContext().isActive) return stopDownload()
            UpdateState.Available(update, failed = true)
        } catch (_: ActivityNotFoundException) {
            UpdateState.Available(update, failed = true)
        } catch (e: CancellationException) {
            stopDownload()
            throw e
        }
    }

    private fun stopDownload() = mutableState.update { if (it is UpdateState.Available) it.copy(progress = null) else it }

    /** Drops the result of an earlier check, which may no longer be true. */
    fun forgetResult() = mutableState.update {
        if (it is UpdateState.UpToDate || it is UpdateState.CheckFailed) UpdateState.Idle else it
    }

    fun dismiss() {
        mutableState.value = UpdateState.Idle
    }
}
