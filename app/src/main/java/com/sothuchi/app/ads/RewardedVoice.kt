package com.sothuchi.app.ads

import android.app.Activity
import android.content.Context
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback

/** The rewarded ad that unlocks one more voice entry. */
object RewardedVoice {
    // Google's test unit: shows test ads only. Debug builds use it, so testing never clicks a real ad.
    private const val TEST_UNIT = "ca-app-pub-3940256099942544/5224354917"
    // Mewney's AdMob rewarded unit "Voice thêm lượt". Release builds use it.
    private const val REAL_UNIT = "ca-app-pub-6440341024544634/1329214219"

    private val AD_UNIT get() = if (com.sothuchi.app.BuildConfig.DEBUG) TEST_UNIT else REAL_UNIT

    private var ad: RewardedAd? = null

    /** Fetches an ad; [onResult] says whether one is ready to show. */
    fun load(context: Context, onResult: (Boolean) -> Unit) {
        RewardedAd.load(context, AD_UNIT, AdRequest.Builder().build(), object : RewardedAdLoadCallback() {
            override fun onAdLoaded(loaded: RewardedAd) {
                ad = loaded
                onResult(true)
            }

            override fun onAdFailedToLoad(error: LoadAdError) {
                ad = null
                onResult(false)
            }
        })
    }

    /**
     * Shows the loaded ad. [onEarned] runs only when the ad was watched to the end, once it is closed.
     * [onFailed] runs when no ad is loaded or it cannot be shown.
     */
    fun show(activity: Activity, onEarned: () -> Unit, onFailed: () -> Unit) {
        val current = ad
        ad = null
        if (current == null) return onFailed()
        var earned = false
        current.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                if (earned) onEarned()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) = onFailed()
        }
        current.show(activity) { earned = true }
    }
}
