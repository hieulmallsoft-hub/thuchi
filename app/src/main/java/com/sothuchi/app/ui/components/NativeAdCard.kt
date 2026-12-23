package com.sothuchi.app.ui.components

import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.nativead.MediaView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView
import com.sothuchi.app.R
import com.sothuchi.app.ads.AdConsent
import com.sothuchi.app.ads.AdUnits
import com.sothuchi.app.ui.tr
import kotlinx.coroutines.delay

/**
 * Loads one native ad while [enabled], and gives it back once it is ready (null until then, and when none could be
 * loaded or the person has not agreed to ads). Kept at screen level so scrolling does not ask for a new ad each time,
 * and released when the screen goes away.
 */
@Composable
fun rememberNativeAd(enabled: Boolean, unitId: String = AdUnits.NATIVE_HISTORY): NativeAd? {
    val context = LocalContext.current
    var ad by remember { mutableStateOf<NativeAd?>(null) }
    var alive by remember { mutableStateOf(true) }
    LaunchedEffect(enabled) {
        if (!enabled || ad != null) return@LaunchedEffect
        // Consent is gathered in the background when the app opens; wait a little for it rather than skipping the ad.
        var tries = 0
        while (!AdConsent.canRequestAds(context) && tries < 10) { delay(1500); tries++ }
        if (!AdConsent.canRequestAds(context)) return@LaunchedEffect
        AdLoader.Builder(context, unitId)
            .forNativeAd { loaded ->
                if (alive) { ad?.destroy(); ad = loaded } else loaded.destroy()
            }
            .withAdListener(object : AdListener() { override fun onAdFailedToLoad(error: LoadAdError) {} })
            .build()
            .loadAd(AdRequest.Builder().build())
    }
    DisposableEffect(Unit) {
        onDispose { alive = false; ad?.destroy(); ad = null }
    }
    return ad
}

/** The native ad as a card, labelled "Ad", styled with the app's colours. */
@Composable
fun NativeAdCard(ad: NativeAd, modifier: Modifier = Modifier) {
    val label = tr("Ad", "Quảng cáo")
    val strong = MaterialTheme.colorScheme.onSurface.toArgb()
    val soft = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
    val accent = MaterialTheme.colorScheme.primary.toArgb()
    val onAccent = MaterialTheme.colorScheme.onPrimary.toArgb()
    AndroidView(
        modifier = modifier.fillMaxWidth().softCard(MaterialTheme.shapes.medium),
        factory = { ctx -> LayoutInflater.from(ctx).inflate(R.layout.native_ad, FrameLayout(ctx), false) as NativeAdView },
        update = { root ->
            fun tv(id: Int) = root.findViewById<TextView>(id)
            val density = root.resources.displayMetrics.density
            val headline = tv(R.id.native_ad_headline)
            val body = tv(R.id.native_ad_body)
            val advertiser = tv(R.id.native_ad_advertiser)
            val cta = tv(R.id.native_ad_cta)
            val badge = tv(R.id.native_ad_badge)
            val icon = root.findViewById<ImageView>(R.id.native_ad_icon)
            val media = root.findViewById<MediaView>(R.id.native_ad_media)

            headline.setTextColor(strong); headline.text = ad.headline
            body.setTextColor(strong)
            advertiser.setTextColor(soft)
            cta.setTextColor(onAccent)
            badge.text = label
            badge.setTextColor(soft)
            badge.background = GradientDrawable().apply { cornerRadius = 12f * density; setStroke((1.5f * density).toInt(), soft) }

            show(body, !ad.body.isNullOrBlank()) { body.text = ad.body }
            show(advertiser, !ad.advertiser.isNullOrBlank()) { advertiser.text = ad.advertiser }
            val iconImage = ad.icon?.drawable
            show(icon, iconImage != null) { icon.setImageDrawable(iconImage) }
            val mediaContent = ad.mediaContent
            show(media, mediaContent != null) { media.setMediaContent(mediaContent) }
            show(cta, !ad.callToAction.isNullOrBlank()) {
                cta.text = ad.callToAction
                cta.background = GradientDrawable().apply { cornerRadius = 24f * density; setColor(accent) }
            }

            root.headlineView = headline
            root.bodyView = body
            root.advertiserView = advertiser
            root.iconView = icon
            root.mediaView = media
            root.callToActionView = cta
            root.setNativeAd(ad)
        },
    )
}

/** Shows [view] and fills it with [fill] when [visible], else hides it (an ad does not always have every part). */
private inline fun show(view: View, visible: Boolean, fill: () -> Unit) {
    if (visible) { fill(); view.visibility = View.VISIBLE } else view.visibility = View.GONE
}
