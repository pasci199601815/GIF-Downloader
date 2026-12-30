package io.github.pasci199601815.gifdownloader

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.pasci199601815.gifdownloader.ui.AppScreen
import io.github.pasci199601815.gifdownloader.ui.AppTheme
import io.github.pasci199601815.gifdownloader.ui.MainViewModel
import io.github.pasci199601815.gifdownloader.ui.isDark

class MainActivity : ComponentActivity() {
    private val viewModel by viewModels<MainViewModel>()
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}
    private val installPermission = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (packageManager.canRequestPackageInstalls()) viewModel.installRememberedUpdate()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleShare(intent)
        viewModel.showFinishedUpdate()
        setContent {
            // Drawing nothing until the settings are read avoids a flash of the wrong theme.
            val settings = viewModel.settings.collectAsStateWithLifecycle().value ?: return@setContent
            val dark = settings.theme.isDark()
            LaunchedEffect(dark) {
                val bars = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(bars, bars)
            }
            val conversions by viewModel.conversions.collectAsStateWithLifecycle()
            AppTheme(dark) {
                AppScreen(viewModel, settings, conversions, onConvert = ::convert, onInstallUpdate = ::installUpdate)
            }
        }
    }

    /** An old answer to "Check for updates" may be wrong by the time the user comes back. */
    override fun onRestart() {
        super.onRestart()
        viewModel.forgetUpdateCheck()
    }

    override fun onStart() {
        super.onStart()
        (application as App).isMainScreenVisible = true
        viewModel.continueInstall()
        viewModel.checkForUpdateDaily()
    }

    override fun onStop() {
        (application as App).isMainScreenVisible = false
        // Deletes the GIFs right away when the user leaves, for example to look for them in the gallery.
        if (!isChangingConfigurations) viewModel.finishRemovals()
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShare(intent)
    }

    /** Other apps can send these too, so they must never start a conversion. */
    private fun handleShare(intent: Intent) {
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        when (intent.action) {
            // Asked on the first start, so that the first share can stay in X. True after a refusal: do not ask on every start.
            Intent.ACTION_MAIN ->
                if (!shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) askForNotifications()
            ASK_NOTIFICATIONS -> askForNotifications()
            SHOW_LINK -> viewModel.showLink(intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty())
        }
    }

    private fun convert(text: String): Boolean {
        val added = viewModel.convert(text)
        if (added) askForNotifications()
        return added
    }

    /**
     * Asking before the download lets it end in the install, even when the user has left the app by then.
     * Android 11 closes the app once the user allows installs, so it has to remember the update.
     */
    private fun installUpdate() {
        if (packageManager.canRequestPackageInstalls()) return viewModel.installUpdate()
        if (!viewModel.rememberUpdate()) return
        installPermission.launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:$packageName".toUri()))
    }

    private fun askForNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    companion object {
        const val ASK_NOTIFICATIONS = "io.github.pasci199601815.gifdownloader.ASK_NOTIFICATIONS"
        const val SHOW_LINK = "io.github.pasci199601815.gifdownloader.SHOW_LINK"
    }
}
