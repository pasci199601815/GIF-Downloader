package io.github.pasci199601815.twittergifconverter.save

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import io.github.pasci199601815.twittergifconverter.ConversionError
import io.github.pasci199601815.twittergifconverter.ConversionException
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Saves GIFs to the folder picked by the user, or to Pictures/Twitter GIFs. */
class GifStore(private val context: Context) {
    private val resolver = context.contentResolver

    /** Fails early, before anything is downloaded, when the picked folder is gone. */
    suspend fun checkFolder(folder: String?) = withContext(Dispatchers.IO) {
        if (folder != null) openFolder(folder)
    }

    suspend fun save(gif: File, name: String, folder: String?): Uri = withContext(Dispatchers.IO) {
        try {
            if (folder == null) saveToPictures(gif, name) else saveToFolder(gif, name, folder)
        } catch (e: IOException) {
            throw ConversionException(ConversionError.STORAGE, e)
        } catch (e: SecurityException) {
            throw ConversionException(ConversionError.FOLDER, e)
        }
    }

    private fun saveToPictures(gif: File, name: String): Uri {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, MIME_TYPE)
            put(MediaStore.Images.Media.RELATIVE_PATH, DEFAULT_FOLDER)
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = resolver.insert(collection, values) ?: throw IOException("MediaStore insert failed")
        copyOrDelete(gif, uri) { resolver.delete(uri, null, null) }
        resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
        return uri
    }

    private fun saveToFolder(gif: File, name: String, folder: String): Uri {
        val file = openFolder(folder).createFile(MIME_TYPE, name) ?: throw IOException("Could not create $name")
        copyOrDelete(gif, file.uri) { file.delete() }
        return file.uri
    }

    private fun openFolder(folder: String): DocumentFile =
        DocumentFile.fromTreeUri(context, folder.toUri())?.takeIf { it.isDirectory && it.canWrite() }
            ?: throw ConversionException(ConversionError.FOLDER)

    private fun copyOrDelete(gif: File, target: Uri, delete: () -> Unit) {
        try {
            val output = resolver.openOutputStream(target) ?: throw IOException("Could not open $target")
            output.use { out -> gif.inputStream().use { it.copyTo(out) } }
        } catch (e: IOException) {
            delete()
            throw e
        }
    }

    companion object {
        const val MIME_TYPE = "image/gif"
        val DEFAULT_FOLDER = "${Environment.DIRECTORY_PICTURES}/Twitter GIFs"
    }
}
