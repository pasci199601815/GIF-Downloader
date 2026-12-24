package io.github.pasci199601815.gifdownloader.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Android reports what became of a session to [UpdateReceiver]. It rejects an APK signed with another key. */
class ApkInstaller(private val context: Context) {
    private val installer = context.packageManager.packageInstaller

    /** Hands [apk] to Android and returns the id of the session, which still has to be committed. */
    @Throws(IOException::class)
    suspend fun prepare(apk: File): Int = withContext(Dispatchers.IO) {
        installer.mySessions.forEach { abandon(it.sessionId) }
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(context.packageName)
        params.setSize(apk.length())
        params.setInstallReason(PackageManager.INSTALL_REASON_USER)
        // Android 12 lets an app update itself without another question, because the user already chose Install.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("update", 0, apk.length()).use { output ->
                apk.inputStream().use { it.copyTo(output) }
                session.fsync(output)
            }
        }
        id
    }

    fun commit(id: Int) {
        // Android adds the result to this intent.
        val mutable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        val result = PendingIntent.getBroadcast(
            context,
            id,
            Intent(context, UpdateReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or mutable,
        )
        installer.openSession(id).use { it.commit(result.intentSender) }
    }

    private fun abandon(id: Int) = try {
        installer.abandonSession(id)
    } catch (_: SecurityException) {
        // It has just ended by itself.
    }
}
