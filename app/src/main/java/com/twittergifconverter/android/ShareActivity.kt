package com.twittergifconverter.android

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import com.twittergifconverter.android.work.Notifications

/**
 * Receives posts from the share menu and never shows a screen, so the user stays in X. The app itself opens only when
 * a notification could not tell the result, or when the link needs correcting.
 */
class ShareActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val text = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        if (Notifications(this).canShowResults() && (application as App).queue.add(text)) {
            Toast.makeText(this, R.string.share_started, Toast.LENGTH_SHORT).show()
        } else {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .setAction(Intent.ACTION_SEND)
                    .putExtra(Intent.EXTRA_TEXT, text),
            )
        }
        finish()
    }
}
