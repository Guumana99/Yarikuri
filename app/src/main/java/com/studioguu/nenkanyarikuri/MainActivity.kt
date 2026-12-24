package com.studioguu.nenkanyarikuri

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.studioguu.nenkanyarikuri.data.ads.AdConsent
import com.studioguu.nenkanyarikuri.data.transfer.ExportFiles
import com.studioguu.nenkanyarikuri.notice.PaydayNoticeService
import com.studioguu.nenkanyarikuri.ui.AppRoot
import com.studioguu.nenkanyarikuri.ui.AppViewModel
import com.studioguu.nenkanyarikuri.ui.theme.AccentSwitch
import com.studioguu.nenkanyarikuri.ui.theme.YarikuriTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val appViewModel: AppViewModel by viewModels()

    @Inject lateinit var paydayNotices: PaydayNoticeService

    override fun onStart() {
        super.onStart()
        // Started offline, Google could not be asked; back in the app, ask again.
        if (!AdConsent.canRequestAds.value) AdConsent.gather(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        splash.setKeepOnScreenCondition { !appViewModel.isReady }
        // The files shared last time go when the app is opened anew (not when the screen is rebuilt).
        if (savedInstanceState == null) ExportFiles(cacheDir).clear()
        // The consent form where one is due, then the ads. Debug builds can pretend to be in the
        // EEA (adb: --ez ump_eea true) and forget the answer (--ez ump_reset true).
        AdConsent.gather(
            this,
            debugEea = BuildConfig.DEBUG && intent.getBooleanExtra("ump_eea", false),
            reset = BuildConfig.DEBUG && intent.getBooleanExtra("ump_reset", false),
        )
        // Debug builds: the accent colour can be switched (--es accent indigo); release has no switch.
        AccentSwitch.readIntent(intent)
        // The notice's alarm: set again on every launch (it may be gone after a restore), and
        // whenever the switch or the month rule changes while the app is open.
        lifecycleScope.launch { paydayNotices.keepScheduled() }
        enableEdgeToEdge()
        setContent {
            YarikuriTheme {
                AppRoot(appViewModel)
            }
        }
    }
}
