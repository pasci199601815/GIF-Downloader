package com.twittergifconverter.android

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.annotation.StringRes
import com.twittergifconverter.android.post.PostLink
import com.twittergifconverter.android.work.Notifications

/**
 * Receives posts from the share menu and never shows a screen, so the user stays in X. The app itself opens only when
 * a notification could not tell the result, or when the link needs correcting.
 */
class ShareActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as App
        val text = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        when {
            !PostLink.isSupported(text) -> openApp(MainActivity.SHOW_BAD_LINK, text)
            !app.shareLimit.allow() -> toast(R.string.share_limit)
            else -> {
                app.queue.add(text)
                if (Notifications(this).canShowResults()) toast(R.string.share_started) else openApp(MainActivity.ASK_NOTIFICATIONS)
            }
        }
        finish()
    }

    private fun toast(@StringRes text: Int) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()

    private fun openApp(action: String, text: String? = null) =
        startActivity(Intent(this, MainActivity::class.java).setAction(action).putExtra(Intent.EXTRA_TEXT, text))
}
