package com.sothuchi.app.ads

import com.sothuchi.app.BuildConfig

/**
 * Ad unit ids. Debug builds use Google's test units, so testing never shows or clicks a real ad;
 * release builds use Mewney's own units from the AdMob console.
 */
object AdUnits {
    // One native ad, shown as a card between days in the History list.
    val NATIVE_HISTORY get() = if (BuildConfig.DEBUG) "ca-app-pub-3940256099942544/2247696110" else "ca-app-pub-6440341024544634/1806962023"
    // One adaptive banner at the bottom of the Reports screen.
    val BANNER_REPORTS get() = if (BuildConfig.DEBUG) "ca-app-pub-3940256099942544/9214589741" else "ca-app-pub-6440341024544634/7443441241"
}
