package io.github.pasci199601815.gifdownloader.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.pasci199601815.gifdownloader.App

/** Hears how an install went, and starts once in the new version after every update. */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val updater = (context.applicationContext as App).updater
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) updater.finish() else updater.onInstallResult(intent)
    }
}
