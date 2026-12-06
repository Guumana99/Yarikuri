package com.studioguu.nenkanyarikuri.data.ads

import android.app.Activity
import com.google.android.gms.ads.MobileAds
import com.google.android.ump.ConsentDebugSettings
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The consent form of Google's User Messaging Platform, and what ads wait for. The form shows only
 * to people in the regions that need it (the EEA, the UK ...) and only when it has something to
 * ask. Until ads may be requested nothing is loaded; once they may, the ads SDK is started (once).
 */
object AdConsent {
    private val mutableCanRequestAds = MutableStateFlow(false)

    /** Whether the banner may load. */
    val canRequestAds: StateFlow<Boolean> = mutableCanRequestAds.asStateFlow()

    private val mutablePrivacyOptionsRequired = MutableStateFlow(false)

    /** Whether settings offer to change the answer (only where the form applies). */
    val privacyOptionsRequired: StateFlow<Boolean> = mutablePrivacyOptionsRequired.asStateFlow()

    private val started = AtomicBoolean(false)
    private val gathering = AtomicBoolean(false)

    /**
     * Asks Google whether a form is due, shows it if so, and then lets ads start. [debugEea] (debug
     * builds only) behaves as a device in the EEA, to see the form anywhere.
     */
    fun gather(activity: Activity, debugEea: Boolean = false, reset: Boolean = false) {
        val info = UserMessagingPlatform.getConsentInformation(activity)
        if (reset) info.reset()
        update(activity, info)
        if (!gathering.compareAndSet(false, true)) return
        val parameters = ConsentRequestParameters.Builder().apply {
            if (debugEea) {
                setConsentDebugSettings(
                    ConsentDebugSettings.Builder(activity)
                        .setDebugGeography(ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_EEA)
                        .build(),
                )
            }
        }.build()
        info.requestConsentInfoUpdate(
            activity,
            parameters,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) {
                    gathering.set(false)
                    update(activity, info)
                }
            },
            {
                // No answer from Google (offline ...): what was answered before still holds.
                gathering.set(false)
                update(activity, info)
            },
        )
    }

    /** Opens the form again, so that the answer can be changed. */
    fun showPrivacyOptions(activity: Activity) {
        val info = UserMessagingPlatform.getConsentInformation(activity)
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { update(activity, info) }
    }

    private fun update(activity: Activity, info: ConsentInformation) {
        mutablePrivacyOptionsRequired.value =
            info.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        if (info.canRequestAds()) {
            if (started.compareAndSet(false, true)) {
                // The ads SDK starts on a background thread of its own once ads are allowed.
                val context = activity.applicationContext
                Thread { MobileAds.initialize(context) }.start()
            }
            mutableCanRequestAds.value = true
        }
    }
}
