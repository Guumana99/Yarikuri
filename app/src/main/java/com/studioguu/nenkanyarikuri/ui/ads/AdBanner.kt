package com.studioguu.nenkanyarikuri.ui.ads

import android.view.View
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.HorizontalDivider
import com.studioguu.nenkanyarikuri.ui.theme.AppTheme
import androidx.compose.foundation.layout.fillMaxWidth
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

/** The room between the screen above and the banner. */
private val AD_GAP = 12.dp

/**
 * One adaptive banner across the full width. It takes no room until an ad has loaded, and gives it
 * back when one cannot (offline, no ad to show), so that no blank band is left. [visible] false
 * hides it without discarding it (the settings screens), so that it is not loaded anew on return.
 */
@Composable
fun AdBanner(visible: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val width = maxWidth.value.toInt()
        val adView = remember(width) {
            AdView(context).apply {
                adUnitId = BuildConfig.ADMOB_BANNER_AD_UNIT_ID
                setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, width))
                // Gone until an ad has come: nothing is left where it would be.
                visibility = View.GONE
            }
        }
        var loaded by remember(adView) { mutableStateOf(false) }
        // Counts the failed loads: each one is tried again after a while (back online ...).
        var failures by remember(adView) { mutableIntStateOf(0) }
        // Read here, in the composition, so that an ad coming in recomposes this.
        val shown = loaded && visible
        SideEffect { adView.visibility = if (shown) View.VISIBLE else View.GONE }
        DisposableEffect(adView) {
            adView.adListener = object : AdListener() {
                override fun onAdLoaded() {
                    loaded = true
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    loaded = false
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
        // A gap above the banner, only while it shows, so that the button over it is not hit by mistake.
        // The line over the band, in the line colour, while it shows.
        Column {
            if (shown) HorizontalDivider(color = AppTheme.colors.line)
            AndroidView(
                factory = { adView },
                modifier = Modifier.fillMaxWidth().padding(top = if (shown) AD_GAP else 0.dp),
            )
        }
    }
}
