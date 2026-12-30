package io.github.pasci199601815.gifdownloader.work

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import io.github.pasci199601815.gifdownloader.ConversionError
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** A finished conversion. [removal] is set while the user can still undo the removal. */
@Serializable
data class HistoryEntry(
    val id: String,
    val link: String,
    val addedAt: Long,
    val result: Result,
    val removal: Removal? = null,
) {
    @Serializable
    sealed interface Result {
        @Serializable
        @SerialName("saved")
        data class Saved(val gifs: List<String>, val author: String?, val postedAt: Long?) : Result

        @Serializable
        @SerialName("failed")
        data class Failed(val error: ConversionError) : Result

        @Serializable
        @SerialName("cancelled")
        data object Cancelled : Result
    }

    enum class Removal { ENTRY_ONLY, WITH_GIFS }
}

/** Keeps finished conversions until the user removes them. WorkManager forgets them after a day. */
class History(private val store: DataStore<List<HistoryEntry>>) {
    constructor(context: Context) : this(
        DataStoreFactory.create(HistorySerializer, ReplaceFileCorruptionHandler { emptyList() }) {
            File(context.filesDir, "history.json")
        },
    )

    /** A copy of the [store], whose own flow can miss a change for good when it is first read while that change is written. */
    private val current = MutableStateFlow<List<HistoryEntry>?>(null)
    private val changing = Mutex()

    val entries: Flow<List<HistoryEntry>> = current.onStart { if (current.value == null) update { it } }.filterNotNull()

    suspend fun put(entry: HistoryEntry) = update { entries -> entries.filterNot { it.id == entry.id } + entry }

    /** Cannot be cancelled halfway, because the copy would then miss what was written. */
    suspend fun update(change: (List<HistoryEntry>) -> List<HistoryEntry>) = withContext(NonCancellable) {
        changing.withLock { current.value = store.updateData { change(it) } }
    }
}

object HistorySerializer : Serializer<List<HistoryEntry>> {
    private val json = Json { ignoreUnknownKeys = true }

    override val defaultValue = emptyList<HistoryEntry>()

    override suspend fun readFrom(input: InputStream): List<HistoryEntry> = try {
        json.decodeFromString(input.readBytes().decodeToString())
    } catch (e: SerializationException) {
        throw CorruptionException("Unreadable history", e)
    }

    override suspend fun writeTo(t: List<HistoryEntry>, output: OutputStream) =
        output.write(json.encodeToString(t).encodeToByteArray())
}
