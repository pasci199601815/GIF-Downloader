package com.twittergifconverter.android

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.twittergifconverter.android.ui.AppTheme
import com.twittergifconverter.android.ui.AskSheet
import com.twittergifconverter.android.ui.MainViewModel
import com.twittergifconverter.android.ui.isDark
import com.twittergifconverter.android.work.Notifications

/** Shows a shared post with the options for its GIF on top of the app that shared it. */
class AskActivity : ComponentActivity() {
    private val viewModel by viewModels<MainViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val link = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        setContent {
            val settings = viewModel.settings.collectAsStateWithLifecycle().value ?: return@setContent
            AppTheme(settings.theme.isDark()) {
                AskSheet(viewModel, settings, link, onSave = { stopAsking -> save(link, stopAsking) }, onDismiss = ::finish)
            }
        }
    }

    private fun save(link: String, stopAsking: Boolean) {
        if (stopAsking) viewModel.setAskBeforeSaving(false)
        viewModel.convert(link)
        if (Notifications(this).canShowResults()) {
            Toast.makeText(this, R.string.share_started, Toast.LENGTH_SHORT).show()
        } else {
            startActivity(Intent(this, MainActivity::class.java).setAction(MainActivity.ASK_NOTIFICATIONS))
        }
    }
}
