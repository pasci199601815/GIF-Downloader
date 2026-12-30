package io.github.pasci199601815.gifdownloader.update

import java.io.File
import java.io.IOException
import java.security.DigestInputStream
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** What GitHub offered at [time]. [isSeen] is true once the user knows about the [update]. */
@Serializable
data class LastCheck(val time: Long, val update: Update? = null, val isSeen: Boolean = false)

/** Keeps a downloaded APK until it is installed, so that a cancelled install does not cost another download. */
class UpdateStore(private val folder: File) {
    private val wantedFile = File(folder, "wanted.json")
    private val lastCheckFile = File(folder.path + "_check.json")

    var lastCheck: LastCheck?
        get() = read(lastCheckFile)
        set(check) = lastCheckFile.writeText(Json.encodeToString(check))

    /** The update that the user chose to install, until it is installed or put off. */
    var wanted: Update?
        get() = read(wantedFile)
        set(update) {
            if (update == null) {
                wantedFile.delete()
            } else {
                folder.mkdirs()
                wantedFile.writeText(Json.encodeToString(update))
            }
        }

    fun apk(update: Update) = File(folder, "${update.version}.apk")

    suspend fun isSaved(update: Update) = withContext(Dispatchers.IO) {
        val apk = apk(update)
        apk.exists() && apk.hasChecksum(update.sha256)
    }

    @Throws(IOException::class)
    suspend fun save(update: Update, download: suspend (File) -> Unit) = withContext(Dispatchers.IO) {
        folder.mkdirs()
        val part = File(folder, "download")
        try {
            download(part)
            if (!part.hasChecksum(update.sha256)) throw IOException("Wrong checksum")
            if (!part.renameTo(apk(update))) throw IOException("Could not keep the APK")
        } finally {
            part.delete()
        }
    }

    /** Deletes everything except the APK of [keep]. */
    fun clear(keep: Update? = null) {
        folder.listFiles().orEmpty().filter { keep == null || it != apk(keep) }.forEach { it.delete() }
    }

    private inline fun <reified T> read(file: File): T? = try {
        Json.decodeFromString<T>(file.readText())
    } catch (_: IOException) {
        null
    } catch (_: SerializationException) {
        null
    }

    private fun File.hasChecksum(expected: String): Boolean {
        val digest = MessageDigest.getInstance("SHA-256")
        DigestInputStream(inputStream(), digest).use { input ->
            val buffer = ByteArray(64 * 1024)
            while (input.read(buffer) >= 0) Unit
        }
        return digest.digest().joinToString("") { "%02x".format(it) }.equals(expected, ignoreCase = true)
    }
}
