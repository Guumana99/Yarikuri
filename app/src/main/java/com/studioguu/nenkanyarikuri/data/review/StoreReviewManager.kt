package com.studioguu.nenkanyarikuri.data.review

import android.app.Activity
import com.google.android.play.core.review.ReviewManagerFactory

/**
 * Google Play's own review sheet. Play decides for itself whether it shows anything, and says
 * nothing about it either way. Only for asking on the app's own initiative (StoreReviewRule);
 * nothing calls it until the actual-amounts screen is built.
 */
object StoreReviewManager {
    /** @param onUnavailable called when Play hands over no review flow at all. */
    fun ask(activity: Activity, onUnavailable: () -> Unit) {
        val manager = ReviewManagerFactory.create(activity)
        manager.requestReviewFlow()
            .addOnSuccessListener { info -> manager.launchReviewFlow(activity, info) }
            .addOnFailureListener { onUnavailable() }
    }
}
