package com.studioguu.nenkanyarikuri.domain

/**
 * When the store's own review sheet may be asked for without the user asking (as in PocketGarden):
 * after a happy moment, by someone who has used the app on several days, and not again for a good
 * while. The happy moment will be confirming actual amounts; that screen is not built yet, so
 * nothing asks on its own so far.
 */
object StoreReviewRule {
    const val MIN_USE_DAYS = 5
    const val PAUSE_MILLIS = 30L * 24 * 60 * 60 * 1000

    fun canAsk(onboardingDone: Boolean, useDays: Int, askedAt: Long, now: Long): Boolean =
        onboardingDone && useDays >= MIN_USE_DAYS && (askedAt == 0L || now - askedAt >= PAUSE_MILLIS)
}
