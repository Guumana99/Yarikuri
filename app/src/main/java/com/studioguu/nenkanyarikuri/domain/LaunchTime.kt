package com.studioguu.nenkanyarikuri.domain

/** How much longer the splash screen is to stay, [duration] counted from the start of the launch. */
fun splashRemaining(launchStartedAt: Long, now: Long, duration: Long = SPLASH_MILLIS): Long =
    (duration - (now - launchStartedAt)).coerceIn(0, duration)

const val SPLASH_MILLIS = 2_000L
