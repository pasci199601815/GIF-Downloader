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
import kotlinx.coroutines.flow.Flow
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

    val entries: Flow<List<HistoryEntry>> = store.data

    suspend fun put(entry: HistoryEntry) = update { entries -> entries.filterNot { it.id == entry.id } + entry }

    suspend fun update(change: (List<HistoryEntry>) -> List<HistoryEntry>) {
        store.updateData { change(it) }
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
