package io.github.pasci199601815.gifdownloader.save

import android.content.ContentValues
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.util.Log
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import io.github.pasci199601815.gifdownloader.ConversionError
import io.github.pasci199601815.gifdownloader.ConversionException
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Saves GIFs to the folder picked by the user, or to Pictures/GIFs. */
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

    /** Width divided by height, or null when the GIF was moved or deleted. Only reads the start of the file. */
    suspend fun aspectRatio(gif: Uri): Float? = withContext(Dispatchers.IO) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        try {
            resolver.openInputStream(gif)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        } catch (_: IOException) {
            return@withContext null
        } catch (_: SecurityException) {
            return@withContext null
        } catch (_: IllegalArgumentException) {
            // Thrown for a missing file in a chosen folder.
            return@withContext null
        }
        if (bounds.outWidth > 0 && bounds.outHeight > 0) bounds.outWidth.toFloat() / bounds.outHeight else null
    }

    /** Returns false when the GIF still exists afterwards, or may do so, for example on an SD card that was taken out. */
    suspend fun delete(gif: Uri): Boolean = withContext(Dispatchers.IO) {
        val isDeleted = try {
            if (DocumentsContract.isDocumentUri(context, gif)) {
                DocumentsContract.deleteDocument(resolver, gif)
            } else {
                resolver.delete(gif, null, null) > 0
            }
        } catch (e: IOException) {
            Log.w(TAG, "Could not delete $gif", e)
            false
        } catch (e: IllegalArgumentException) {
            // Thrown for a missing file in a chosen folder, or when its SD card was taken out.
            Log.w(TAG, "Could not delete $gif", e)
            false
        } catch (e: SecurityException) {
            Log.w(TAG, "Could not delete $gif", e)
            false
        } catch (e: UnsupportedOperationException) {
            Log.w(TAG, "The app behind the chosen folder does not allow deleting", e)
            false
        }
        isDeleted || (aspectRatio(gif) == null && isFolderReachable(gif))
    }

    private fun isFolderReachable(gif: Uri): Boolean {
        if (!DocumentsContract.isTreeUri(gif)) return true
        val folder = DocumentsContract.buildTreeDocumentUri(gif.authority, DocumentsContract.getTreeDocumentId(gif))
        return DocumentFile.fromTreeUri(context, folder)?.exists() == true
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
        private const val TAG = "GifStore"
        const val MIME_TYPE = "image/gif"
        val DEFAULT_FOLDER = "${Environment.DIRECTORY_PICTURES}/GIFs"
    }
}
