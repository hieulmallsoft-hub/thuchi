package com.sothuchi.app.ads

import android.app.Activity
import android.content.Context
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform

/**
 * Asks the person's consent before ads are loaded, where the law needs it (EU, UK and similar). Google's form
 * handles the wording and the choices; this only decides when to show it and whether ads may be requested.
 */
object AdConsent {
    /** Shows the consent form when one is needed, then calls [onDone] either way. */
    fun gather(activity: Activity, onDone: () -> Unit) {
        val info = UserMessagingPlatform.getConsentInformation(activity)
        val params = ConsentRequestParameters.Builder().build()
        info.requestConsentInfoUpdate(
            activity, params,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { _ -> onDone() }
            },
            { _ -> onDone() },
        )
    }

    /** True once consent allows requesting ads (or when no consent is needed). */
    fun canRequestAds(context: Context): Boolean =
        UserMessagingPlatform.getConsentInformation(context).canRequestAds()

    /** True when Google requires a way for the person to change their ad choices (Settings should show it). */
    fun privacyOptionsRequired(context: Context): Boolean =
        UserMessagingPlatform.getConsentInformation(context).privacyOptionsRequirementStatus ==
            com.google.android.ump.ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    /** Opens the form where the person can change their ad choices. */
    fun showPrivacyOptions(activity: Activity, onDone: () -> Unit = {}) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { _ -> onDone() }
    }
}
