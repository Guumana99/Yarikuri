package com.studioguu.nenkanyarikuri

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.studioguu.nenkanyarikuri.ui.AppRoot
import com.studioguu.nenkanyarikuri.ui.AppViewModel
import com.studioguu.nenkanyarikuri.ui.theme.YarikuriTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val appViewModel: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        splash.setKeepOnScreenCondition { !appViewModel.isReady }
        enableEdgeToEdge()
        setContent {
            YarikuriTheme {
                AppRoot(appViewModel)
            }
        }
    }
}
