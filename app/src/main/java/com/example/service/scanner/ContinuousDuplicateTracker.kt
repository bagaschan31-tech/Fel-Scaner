package com.example.service.scanner

import com.example.model.DetectedBarcodeFormat
import com.example.util.Constants

/**
 * Intelligent duplicate prevention for Continuous Scan.
 *
 * Rules:
 * 1. First detection of (format + exact rawValue) is always accepted.
 * 2. While the same code remains continuously visible across camera frames
 *    (gap <= [absentRearmMs]), repeated frames are suppressed regardless of duration.
 * 3. If [cooldownMs] == Long.MAX_VALUE (Session Unique), identical values are blocked
 *    for the remainder of the session.
 * 4. Otherwise, an identical code is accepted again only when it has been absent from
 *    view for more than [absentRearmMs] AND at least [cooldownMs] has elapsed since its
 *    previous accepted capture.
 */
class ContinuousDuplicateTracker(
    private val absentRearmMs: Long = Constants.CONTINUOUS_ABSENT_REARM_MS,
) {
    private val lastAcceptedAtMs = mutableMapOf<String, Long>()
    private val lastSeenInFrameAtMs = mutableMapOf<String, Long>()

    @Synchronized
    fun shouldAccept(
        format: DetectedBarcodeFormat,
        rawValue: String,
        nowMs: Long,
        cooldownMs: Long,
    ): Boolean {
        val key = buildKey(format, rawValue)
        val previousAcceptedAt = lastAcceptedAtMs[key]
        val previousSeenAt = lastSeenInFrameAtMs[key]

        if (previousAcceptedAt == null) {
            lastAcceptedAtMs[key] = nowMs
            lastSeenInFrameAtMs[key] = nowMs
            return true
        }

        if (cooldownMs == Long.MAX_VALUE) {
            lastSeenInFrameAtMs[key] = nowMs
            return false
        }

        val wasContinuouslyVisible = previousSeenAt != null && (nowMs - previousSeenAt) <= absentRearmMs
        lastSeenInFrameAtMs[key] = nowMs

        if (wasContinuouslyVisible) {
            return false
        }

        val cooldownElapsed = (nowMs - previousAcceptedAt) >= cooldownMs
        if (cooldownElapsed) {
            lastAcceptedAtMs[key] = nowMs
            return true
        }

        return false
    }

    @Synchronized
    fun resetFramePresence() {
        lastSeenInFrameAtMs.clear()
    }

    @Synchronized
    fun resetSession() {
        lastAcceptedAtMs.clear()
        lastSeenInFrameAtMs.clear()
    }

    @Synchronized
    fun trackedUniqueCount(): Int = lastAcceptedAtMs.size

    companion object {
        fun buildKey(format: DetectedBarcodeFormat, rawValue: String): String =
            "${format.name}:$rawValue"
    }
}
