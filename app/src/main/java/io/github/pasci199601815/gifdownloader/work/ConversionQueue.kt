package io.github.pasci199601815.gifdownloader.work

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.await
import io.github.pasci199601815.gifdownloader.ConversionError
import io.github.pasci199601815.gifdownloader.Stage
import io.github.pasci199601815.gifdownloader.post.PostLink
import io.github.pasci199601815.gifdownloader.save.GifStore
import io.github.pasci199601815.gifdownloader.settings.Settings
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class Conversion(val id: UUID, val link: String, val addedAt: Long, val state: State) {
    sealed interface State {
        data object Waiting : State
        data class Running(val stage: Stage, val percent: Int?) : State

        /** [author] is null for GIFs saved before 2.2.1, which did not keep it. */
        data class Saved(val gifs: List<Gif>, val author: String?, val postedAt: Instant?) : State
        data class Failed(val error: ConversionError) : State
        data object Cancelled : State
    }
}

/** [aspectRatio] lets the list keep the space for a GIF that is still loading. It is null when the GIF was moved or deleted. */
data class Gif(val uri: Uri, val aspectRatio: Float?)

/** Conversions run in WorkManager, so they finish even when the user goes straight back to X. */
class ConversionQueue(context: Context) {
    private val workManager = WorkManager.getInstance(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val adding = Mutex()
    private val store = GifStore(context)
    private val aspectRatios = ConcurrentHashMap<Uri, Float>()

    val conversions: Flow<List<Conversion>> = workManager.getWorkInfosByTagFlow(ConvertWorker.TAG).map { works ->
        coroutineScope { works.map { async { toConversion(it) } }.awaitAll() }.sortedByDescending { it.addedAt }
    }

    /** Keeps [settings] with the conversion. Returns false when [text] holds no link to a post. */
    fun add(text: String, settings: Settings): Boolean {
        val postId = PostLink.findPostId(text)
        val link = postId?.let(PostLink::toPost) ?: PostLink.findShortLink(text) ?: return false
        val request = OneTimeWorkRequestBuilder<ConvertWorker>()
            .setInputData(ConvertWorker.input(link, settings))
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .addTag(ConvertWorker.TAG)
            .addTag(LINK_TAG + link)
            .addTag(TIME_TAG + System.currentTimeMillis())
            .build()
        scope.launch { adding.withLock { enqueue(link, request) } }
        return true
    }

    /**
     * Ignores a second share of a post while the first one is still running. WorkManager deletes finished work when its
     * unique name is used again, so the name changes after each saved GIF: only failed attempts are replaced.
     */
    private suspend fun enqueue(link: String, request: OneTimeWorkRequest) {
        val earlier = workManager.getWorkInfosByTagFlow(LINK_TAG + link).first()
        if (earlier.any { !it.state.isFinished }) return
        val lastSaved = earlier.filter { it.state == WorkInfo.State.SUCCEEDED }.maxByOrNull { it.addedAt }
        workManager.enqueueUniqueWork("$link#${lastSaved?.id}", ExistingWorkPolicy.KEEP, request).await()
    }

    fun cancel(id: UUID) {
        workManager.cancelWorkById(id)
    }

    fun clearFinished() {
        workManager.pruneWork()
    }

    private suspend fun toConversion(work: WorkInfo) = Conversion(
        id = work.id,
        // The worker knows which post a short link leads to.
        link = work.outputData.getString(ConvertWorker.LINK) ?: work.tagValue(LINK_TAG).orEmpty(),
        addedAt = work.addedAt,
        state = when (work.state) {
            WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> Conversion.State.Waiting
            WorkInfo.State.RUNNING -> Conversion.State.Running(
                stage = work.progress.getString(ConvertWorker.STAGE)?.let(Stage::valueOf) ?: Stage.LOOKUP,
                percent = work.progress.getInt(ConvertWorker.PERCENT, -1).takeIf { it >= 0 },
            )
            WorkInfo.State.SUCCEEDED -> Conversion.State.Saved(
                gifs = work.outputData.getStringArray(ConvertWorker.GIFS).orEmpty().map { toGif(it.toUri()) },
                author = work.outputData.getString(ConvertWorker.AUTHOR),
                postedAt = work.outputData.getLong(ConvertWorker.POSTED_AT, 0).takeIf { it > 0 }?.let(Instant::ofEpochMilli),
            )
            WorkInfo.State.FAILED -> Conversion.State.Failed(
                work.outputData.getString(ConvertWorker.ERROR)?.let(ConversionError::valueOf) ?: ConversionError.CONVERT,
            )
            WorkInfo.State.CANCELLED -> Conversion.State.Cancelled
        },
    )

    private suspend fun toGif(uri: Uri): Gif {
        val aspectRatio = aspectRatios[uri] ?: store.aspectRatio(uri)?.also { aspectRatios[uri] = it }
        return Gif(uri, aspectRatio)
    }

    private val WorkInfo.addedAt get() = tagValue(TIME_TAG)?.toLong() ?: 0

    private fun WorkInfo.tagValue(prefix: String) = tags.find { it.startsWith(prefix) }?.removePrefix(prefix)

    private companion object {
        const val LINK_TAG = "link:"
        const val TIME_TAG = "time:"
    }
}
