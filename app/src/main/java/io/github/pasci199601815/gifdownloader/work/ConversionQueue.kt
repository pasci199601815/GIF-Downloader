package io.github.pasci199601815.gifdownloader.work

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import androidx.work.Data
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
import io.github.pasci199601815.gifdownloader.work.HistoryEntry.Removal
import io.github.pasci199601815.gifdownloader.work.HistoryEntry.Result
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class Conversion(val id: UUID, val link: String, val addedAt: Long, val state: State) {
    sealed interface State {
        data object Waiting : State
        data class Running(val stage: Stage, val percent: Int?) : State

        /** [author] is null for GIFs saved before 2.2.1, which did not keep it. */
        data class Saved(val gifs: List<Gif>, val author: String?, val postedAt: Instant?) : State {
            /** The GIFs that were not moved or deleted. */
            val availableGifs = gifs.filter { it.aspectRatio != null }
        }
        data class Failed(val error: ConversionError) : State
        data object Cancelled : State
    }
}

/** [aspectRatio] lets the list keep the space for a GIF that is still loading. It is null when the GIF was moved or deleted. */
data class Gif(val uri: Uri, val aspectRatio: Float?)

/**
 * Conversions run in WorkManager, so they finish even when the user goes straight back to X. Once finished, they move to the
 * [history].
 */
class ConversionQueue(context: Context, private val history: History) {
    private val workManager = WorkManager.getInstance(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val store = GifStore(context)
    private val notifications = Notifications(context)
    private val aspectRatios = ConcurrentHashMap<Uri, Float>()

    /** Held for every change, so that a finished conversion cannot come back after it was removed or replaced. */
    private val changing = Mutex()

    val conversions: Flow<List<Conversion>> = combine(
        workManager.getWorkInfosByTagFlow(ConvertWorker.TAG).onEach { works ->
            if (works.any { it.state.isFinished }) changing.withLock { keepFinished() }
        },
        history.entries,
    ) { works, entries ->
        val finished = entries.map { it.id }.toSet()
        val active = works.filter { !it.state.isFinished && it.id.toString() !in finished }.map(::toConversion)
        val listed = coroutineScope { entries.filter { it.removal == null }.map { async { toConversion(it) } }.awaitAll() }
        (active + listed).sortedByDescending { it.addedAt }
    }.onStart {
        // The user may have deleted some in the meantime.
        aspectRatios.clear()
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
        scope.launch { changing.withLock { enqueue(link, request) } }
        return true
    }

    /** Ignores a second share of a post while the first one is still running. Replaces failed attempts. */
    private suspend fun enqueue(link: String, request: OneTimeWorkRequest) {
        if (workManager.getWorkInfosByTagFlow(LINK_TAG + link).first().any { !it.state.isFinished }) return
        keepFinished()
        history.update { entries -> entries.filterNot { it.link == link && it.result !is Result.Saved } }
        workManager.enqueueUniqueWork(link, ExistingWorkPolicy.KEEP, request).await()
    }

    fun cancel(id: UUID) {
        workManager.cancelWorkById(id)
    }

    /** Hides the conversions. They and their GIFs are only gone after [finishRemovals], so that [undoRemoval] always works. */
    suspend fun remove(ids: Set<UUID>, deleteGifs: Boolean) = changing.withLock {
        keepFinished()
        setRemoval(ids, if (deleteGifs) Removal.WITH_GIFS else Removal.ENTRY_ONLY)
    }

    suspend fun undoRemoval(ids: Set<UUID>) = changing.withLock { setRemoval(ids, null) }

    private suspend fun setRemoval(ids: Set<UUID>, removal: Removal?) {
        val removed = ids.map { it.toString() }.toSet()
        history.update { entries -> entries.map { if (it.id in removed) it.copy(removal = removal) else it } }
    }

    /**
     * Finishes the removal of [ids], or of everything that was removed. Conversions whose GIFs cannot be deleted come back;
     * returns whether there are any.
     */
    suspend fun finishRemovals(ids: Set<UUID>? = null): Boolean = changing.withLock {
        val removed = history.entries.first().filter { it.removal != null && (ids == null || UUID.fromString(it.id) in ids) }
        if (removed.isEmpty()) return false
        val (gone, stuck) = removed.partition { it.removal == Removal.ENTRY_ONLY || deleteGifs(it) }
        val goneIds = gone.map { it.id }.toSet()
        val stuckIds = stuck.map { it.id }.toSet()
        history.update { entries ->
            entries.filterNot { it.id in goneIds }.map { if (it.id in stuckIds) it.copy(removal = null) else it }
        }
        goneIds.forEach { notifications.hideResult(UUID.fromString(it)) }
        stuck.isNotEmpty()
    }

    private suspend fun deleteGifs(entry: HistoryEntry): Boolean {
        val gifs = (entry.result as? Result.Saved)?.gifs.orEmpty().map { it.toUri() }
        aspectRatios -= gifs.toSet()
        return gifs.map { store.delete(it) }.all { it }
    }

    /** Moves finished work to the history. The worker does this itself, but not when it is cancelled or was run by 2.2.6. */
    private suspend fun keepFinished() {
        val finished = workManager.getWorkInfosByTagFlow(ConvertWorker.TAG).first().filter { it.state.isFinished }
        if (finished.isEmpty()) return
        val new = finished.map { HistoryEntry(it.id, it.tags, it.state, it.outputData) }
        history.update { entries -> entries + new.filter { work -> entries.none { it.id == work.id } } }
        workManager.pruneWork().await()
    }

    private fun toConversion(work: WorkInfo) = Conversion(
        id = work.id,
        link = work.tags.link,
        addedAt = work.tags.addedAt,
        state = if (work.state == WorkInfo.State.RUNNING) {
            Conversion.State.Running(
                stage = work.progress.getString(ConvertWorker.STAGE)?.let(Stage::valueOf) ?: Stage.LOOKUP,
                percent = work.progress.getInt(ConvertWorker.PERCENT, -1).takeIf { it >= 0 },
            )
        } else {
            Conversion.State.Waiting
        },
    )

    private suspend fun toConversion(entry: HistoryEntry) = Conversion(
        id = UUID.fromString(entry.id),
        link = entry.link,
        addedAt = entry.addedAt,
        state = when (val result = entry.result) {
            is Result.Saved -> Conversion.State.Saved(
                gifs = result.gifs.map { toGif(it.toUri()) },
                author = result.author,
                postedAt = result.postedAt?.let(Instant::ofEpochMilli),
            )
            is Result.Failed -> Conversion.State.Failed(result.error)
            is Result.Cancelled -> Conversion.State.Cancelled
        },
    )

    private suspend fun toGif(uri: Uri): Gif {
        val aspectRatio = aspectRatios[uri] ?: store.aspectRatio(uri)?.also { aspectRatios[uri] = it }
        return Gif(uri, aspectRatio)
    }
}

private const val LINK_TAG = "link:"
private const val TIME_TAG = "time:"

/** WorkManager only gives out the tags of queued work, not its input. */
private val Set<String>.link get() = tagValue(LINK_TAG).orEmpty()

private val Set<String>.addedAt get() = tagValue(TIME_TAG)?.toLong() ?: 0

private fun Set<String>.tagValue(prefix: String) = find { it.startsWith(prefix) }?.removePrefix(prefix)

/** Reads the [output] of a finished [ConvertWorker]. */
fun HistoryEntry(id: UUID, tags: Set<String>, state: WorkInfo.State, output: Data) = HistoryEntry(
    id = id.toString(),
    // The worker knows which post a short link leads to.
    link = output.getString(ConvertWorker.LINK) ?: tags.link,
    addedAt = tags.addedAt,
    result = when (state) {
        WorkInfo.State.SUCCEEDED -> Result.Saved(
            gifs = output.getStringArray(ConvertWorker.GIFS).orEmpty().toList(),
            author = output.getString(ConvertWorker.AUTHOR),
            postedAt = output.getLong(ConvertWorker.POSTED_AT, 0).takeIf { it > 0 },
        )
        WorkInfo.State.CANCELLED -> Result.Cancelled
        else -> Result.Failed(output.getString(ConvertWorker.ERROR)?.let(ConversionError::valueOf) ?: ConversionError.CONVERT)
    },
)
