package com.sothuchi.app.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.sothuchi.app.ads.AdConsent
import com.sothuchi.app.ads.AdUnits
import kotlinx.coroutines.delay

/** One adaptive banner. Takes no room until an ad has actually loaded, and none if the person has not agreed to ads. */
@Composable
fun BannerAdCard(modifier: Modifier = Modifier, unitId: String = AdUnits.BANNER_REPORTS) {
    val context = LocalContext.current
    var ready by remember { mutableStateOf(false) }
    var allowed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        var tries = 0
        while (!AdConsent.canRequestAds(context) && tries < 10) { delay(1500); tries++ }
        allowed = AdConsent.canRequestAds(context)
    }
    if (!allowed) return
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val width = maxWidth.value.toInt()
        val size = remember(width) { AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, width) }
        val view = remember(unitId, width) {
            AdView(context).apply {
                setAdSize(size)
                adUnitId = unitId
                adListener = object : AdListener() {
                    override fun onAdLoaded() { ready = true }
                    override fun onAdFailedToLoad(e: LoadAdError) { ready = false }
                }
                loadAd(AdRequest.Builder().build())
            }
        }
        DisposableEffect(view) { onDispose { view.destroy() } }
        AndroidView(factory = { view }, modifier = if (ready) Modifier.fillMaxWidth().height(size.height.let { androidx.compose.ui.unit.Dp(it.toFloat()) }) else Modifier.height(androidx.compose.ui.unit.Dp(0f)))
    }
}
