package io.github.pasci199601815.gifdownloader.update

import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.format.DateTimeParseException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request

@Serializable
data class Update(
    val version: Version,
    val commit: String,
    /** Null when the release does not tell. */
    @Serializable(InstantSerializer::class) val released: Instant?,
    val changelog: String,
    val apkUrl: String,
    val pageUrl: String,
    /** The SHA-256 checksum of the APK. */
    val sha256: String,
)

private object InstantSerializer : KSerializer<Instant> {
    override val descriptor = PrimitiveSerialDescriptor("Instant", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: Instant) = encoder.encodeString(value.toString())
    override fun deserialize(decoder: Decoder): Instant = Instant.parse(decoder.decodeString())
}

/**
 * Reads the `update.json` that CI attaches to the release of every version tag. GitHub's API would need no such file,
 * but it limits requests per IP address, and phones on mobile data share theirs.
 */
class UpdateApi(private val http: OkHttpClient, private val repoUrl: String, private val userAgent: String) {
    private val json = Json { ignoreUnknownKeys = true }

    /** Returns null when [current] is the newest version. */
    @Throws(IOException::class)
    suspend fun findUpdate(current: Version): Update? = withContext(Dispatchers.IO) {
        http.newCall(request("$repoUrl/releases/latest/download/update.json")).execute().use { response ->
            // There is no release yet.
            if (response.code == 404) return@withContext null
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val latest = try {
                json.decodeFromString<Manifest>(response.body.string())
            } catch (e: SerializationException) {
                throw IOException(e)
            }
            val version = Version.parse(latest.version) ?: throw IOException("Bad version ${latest.version}")
            if (version <= current) return@withContext null
            Update(
                version = version,
                commit = latest.commit.take(7),
                released = latest.released?.let(::parseTime),
                changelog = latest.changelog.trim(),
                apkUrl = "$repoUrl/releases/download/v$version/${latest.apk}",
                pageUrl = "$repoUrl/releases/tag/v$version",
                sha256 = latest.sha256,
            )
        }
    }

    @Throws(IOException::class)
    suspend fun download(update: Update, target: File, onProgress: (Float) -> Unit) = withContext(Dispatchers.IO) {
        http.newCall(request(update.apkUrl)).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val total = response.body.contentLength()
            response.body.byteStream().use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        done += read
                        if (total > 0) onProgress(done.toFloat() / total)
                    }
                }
            }
        }
    }

    private fun parseTime(text: String) = try {
        Instant.parse(text)
    } catch (_: DateTimeParseException) {
        null
    }

    private fun request(url: String) = Request.Builder().url(url).header("User-Agent", userAgent).build()

    @Serializable
    private data class Manifest(
        val version: String,
        val commit: String,
        val released: String? = null,
        val changelog: String,
        val apk: String,
        val sha256: String,
    )
}
