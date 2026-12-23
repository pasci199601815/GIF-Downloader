package com.twittergifconverter.android.work

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.twittergifconverter.android.ConversionError
import com.twittergifconverter.android.Stage
import com.twittergifconverter.android.post.PostLink
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class Conversion(val id: UUID, val link: String, val addedAt: Long, val state: State) {
    sealed interface State {
        data object Waiting : State
        data class Running(val stage: Stage, val percent: Int?) : State
        data class Saved(val gifs: List<Uri>) : State
        data class Failed(val error: ConversionError) : State
        data object Cancelled : State
    }
}

/** Conversions run in WorkManager, so they finish even when the user goes straight back to X. */
class ConversionQueue(context: Context) {
    private val workManager = WorkManager.getInstance(context)

    val conversions: Flow<List<Conversion>> = workManager.getWorkInfosByTagFlow(ConvertWorker.TAG).map { works ->
        works.map(::toConversion).sortedByDescending { it.addedAt }
    }

    /** Returns false when [text] holds no link to a post. */
    fun add(text: String): Boolean {
        val postId = PostLink.findPostId(text)
        val link = postId?.let { "https://x.com/i/status/$it" } ?: PostLink.findShortLink(text) ?: return false
        val request = OneTimeWorkRequestBuilder<ConvertWorker>()
            .setInputData(workDataOf(ConvertWorker.LINK to link))
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .addTag(ConvertWorker.TAG)
            .addTag(LINK_TAG + link)
            .addTag(TIME_TAG + System.currentTimeMillis())
            .build()
        // KEEP ignores a second share of the same post while the first one is still running.
        workManager.enqueueUniqueWork(link, ExistingWorkPolicy.KEEP, request)
        return true
    }

    fun cancel(id: UUID) {
        workManager.cancelWorkById(id)
    }

    fun clearFinished() {
        workManager.pruneWork()
    }

    private fun toConversion(work: WorkInfo) = Conversion(
        id = work.id,
        link = work.tagValue(LINK_TAG).orEmpty(),
        addedAt = work.tagValue(TIME_TAG)?.toLong() ?: 0,
        state = when (work.state) {
            WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> Conversion.State.Waiting
            WorkInfo.State.RUNNING -> Conversion.State.Running(
                stage = work.progress.getString(ConvertWorker.STAGE)?.let(Stage::valueOf) ?: Stage.LOOKUP,
                percent = work.progress.getInt(ConvertWorker.PERCENT, -1).takeIf { it >= 0 },
            )
            WorkInfo.State.SUCCEEDED -> Conversion.State.Saved(
                work.outputData.getStringArray(ConvertWorker.GIFS).orEmpty().map { it.toUri() },
            )
            WorkInfo.State.FAILED -> Conversion.State.Failed(
                work.outputData.getString(ConvertWorker.ERROR)?.let(ConversionError::valueOf) ?: ConversionError.CONVERT,
            )
            WorkInfo.State.CANCELLED -> Conversion.State.Cancelled
        },
    )

    private fun WorkInfo.tagValue(prefix: String) = tags.find { it.startsWith(prefix) }?.removePrefix(prefix)

    private companion object {
        const val LINK_TAG = "link:"
        const val TIME_TAG = "time:"
    }
}
