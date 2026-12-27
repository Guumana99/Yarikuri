package com.studioguu.nenkanyarikuri.ui.ads

import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.HorizontalDivider
import com.studioguu.nenkanyarikuri.ui.theme.AppTheme
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.studioguu.nenkanyarikuri.BuildConfig
import kotlinx.coroutines.delay

/** A banner that failed to load is asked for again after this long. */
private const val RETRY_AFTER_MILLIS = 30_000L

/** The room over the banner, and between it and the heading (with its settings button) under it. */
private val AD_GAP = 4.dp
private val AD_GAP_BELOW = 16.dp

/**
 * One adaptive banner across the full width. Its room is kept from the start, so that the screen does
 * not move under a finger when the ad comes, and given back when none can be had (offline, no ad to
 * show), so that no blank band is left. [visible] false hides it without discarding it (the settings screens), so that it is not loaded anew on return.
 */
@Composable
fun AdBanner(visible: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val width = maxWidth.value.toInt()
        val size = remember(width) { AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, width) }
        val adView = remember(width) {
            AdView(context).apply {
                adUnitId = BuildConfig.ADMOB_BANNER_AD_UNIT_ID
                setAdSize(size)
            }
        }
        // False once a load has failed, until one succeeds.
        var hasRoom by remember(adView) { mutableStateOf(true) }
        // Counts the failed loads: each one is tried again after a while (back online ...).
        var failures by remember(adView) { mutableIntStateOf(0) }
        // Read here, in the composition, so that an ad coming in recomposes this.
        val shown = hasRoom && visible
        SideEffect { adView.visibility = if (shown) View.VISIBLE else View.GONE }
        DisposableEffect(adView) {
            adView.adListener = object : AdListener() {
                override fun onAdLoaded() {
                    hasRoom = true
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    hasRoom = false
                    failures++
                }
            }
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> adView.resume()
                    Lifecycle.Event.ON_PAUSE -> adView.pause()
                    else -> Unit
                }
            }
            lifecycle.addObserver(observer)
            adView.loadAd(AdRequest.Builder().build())
            onDispose {
                lifecycle.removeObserver(observer)
                adView.adListener = object : AdListener() {}
                adView.destroy()
            }
        }
        LaunchedEffect(adView, failures) {
            if (failures > 0) {
                delay(RETRY_AFTER_MILLIS)
                adView.loadAd(AdRequest.Builder().build())
            }
        }
        AdFrame(shown) {
            AndroidView(
                factory = { adView },
                modifier = Modifier.fillMaxWidth().height(if (shown) size.height.dp else 0.dp),
            )
        }
    }
}

/**
 * Gaps over and under the banner and a line below, only while it shows, so that it stands apart from
 * the heading and is not hit by mistake for the button there.
 */
@Composable
internal fun AdFrame(shown: Boolean, banner: @Composable () -> Unit) {
    Column {
        Box(
            Modifier.padding(
                top = if (shown) AD_GAP else 0.dp,
                bottom = if (shown) AD_GAP_BELOW else 0.dp,
            ),
        ) { banner() }
        if (shown) HorizontalDivider(color = AppTheme.colors.line)
    }
}
