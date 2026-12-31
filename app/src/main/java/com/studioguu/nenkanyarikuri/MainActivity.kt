package com.studioguu.nenkanyarikuri

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.toArgb
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.studioguu.nenkanyarikuri.data.ads.AdConsent
import com.studioguu.nenkanyarikuri.data.transfer.ExportFiles
import com.studioguu.nenkanyarikuri.notice.PaydayNoticeService
import com.studioguu.nenkanyarikuri.notice.PaydayNotifier
import com.studioguu.nenkanyarikuri.ui.AppRoot
import com.studioguu.nenkanyarikuri.ui.AppViewModel
import com.studioguu.nenkanyarikuri.ui.theme.AccentSwitch
import com.studioguu.nenkanyarikuri.ui.theme.ThemeSwitch
import com.studioguu.nenkanyarikuri.ui.theme.YarikuriTheme
import com.studioguu.nenkanyarikuri.ui.theme.appColors
import com.studioguu.nenkanyarikuri.ui.theme.isDark
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private companion object {
        /** What enableEdgeToEdge puts behind the three-button navigation by default. */
        val LIGHT_SCRIM = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
        val DARK_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
    }

    private val appViewModel: AppViewModel by viewModels()

    @Inject lateinit var paydayNotices: PaydayNoticeService

    override fun onStart() {
        super.onStart()
        // Started offline, Google could not be asked; back in the app, ask again.
        if (!AdConsent.canRequestAds.value) AdConsent.gather(this)
    }

    // The notice tapped while the app is open (the flags bring this same activity forward).
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        takeOpenHome(intent)
    }

    private fun takeOpenHome(intent: Intent) {
        val fromRecents = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (intent.action == PaydayNotifier.ACTION_OPEN_HOME && !fromRecents) appViewModel.requestHome()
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
        ThemeSwitch.load(this)
        // Opened from the notice: the home tab, this month. Not again when the screen is rebuilt.
        if (savedInstanceState == null) takeOpenHome(intent)
        enableEdgeToEdge()
        setContent {
            val dark = ThemeSwitch.current.isDark()
            val ground = appColors(dark).ground.toArgb()
            // The bars and the window follow the app's own theme, not the phone's.
            LaunchedEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                    navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { dark },
                )
                window.setBackgroundDrawable(ColorDrawable(ground))
            }
            YarikuriTheme(dark = dark) {
                AppRoot(appViewModel)
            }
        }
    }
}
