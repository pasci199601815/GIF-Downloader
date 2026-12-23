package io.github.pasci199601815.twittergifconverter

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import io.github.pasci199601815.twittergifconverter.post.PostLink
import io.github.pasci199601815.twittergifconverter.work.Notifications
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * Receives posts from the share menu and hands them to [AskActivity], or saves them right away if the user turned that
 * off. Either way the user stays in X. The app itself opens only when a notification could not tell the result, or when
 * the link needs correcting or a tap to confirm it.
 */
class ShareActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as App
        val text = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        val settings = runBlocking { app.settings.settings.first() }
        when {
            !PostLink.isSupported(text) -> openApp(MainActivity.SHOW_LINK, text)
            settings.askBeforeSaving ->
                startActivity(Intent(this, AskActivity::class.java).putExtra(Intent.EXTRA_TEXT, text))
            !app.shareLimit.allow() -> openApp(MainActivity.SHOW_LINK, text)
            else -> {
                app.queue.add(text, settings)
                if (Notifications(this).canShowResults()) {
                    Toast.makeText(this, R.string.share_started, Toast.LENGTH_SHORT).show()
                } else {
                    openApp(MainActivity.ASK_NOTIFICATIONS)
                }
            }
        }
        finish()
    }

    private fun openApp(action: String, text: String? = null) =
        startActivity(Intent(this, MainActivity::class.java).setAction(action).putExtra(Intent.EXTRA_TEXT, text))
}
