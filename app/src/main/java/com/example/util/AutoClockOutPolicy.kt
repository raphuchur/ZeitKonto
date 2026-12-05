package com.example.util

/**
 * Policy for automatic clock-out after the maximum daily working time under German labor law:
 * 10 hours net work (600 min) + 45 minutes statutory minimum break = 10 hours 45 minutes gross (645 min).
 */
object AutoClockOutPolicy {

    const val MAX_NET_WORK_MINUTES = 600
    const val INCLUDED_BREAK_MINUTES = 45
    const val MAX_GROSS_SESSION_MINUTES = MAX_NET_WORK_MINUTES + INCLUDED_BREAK_MINUTES // 645 min (10h 45m)
    const val MAX_SESSION_DURATION_MILLIS = MAX_GROSS_SESSION_MINUTES * 60_000L

    fun computeAutoEndMillis(startedAtMillis: Long): Long {
        return startedAtMillis + MAX_SESSION_DURATION_MILLIS
    }

    fun isExpired(
        startedAtMillis: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        return nowMillis >= computeAutoEndMillis(startedAtMillis)
    }

    fun remainingMillis(
        startedAtMillis: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        return (computeAutoEndMillis(startedAtMillis) - nowMillis).coerceAtLeast(0L)
    }
}
