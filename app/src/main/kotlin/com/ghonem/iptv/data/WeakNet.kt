package com.ghonem.iptv.data

/**
 * Decides whether the connection is genuinely weak.
 *
 * It never judges on an instant: samples accumulate over a window, and the connection only
 * counts as weak when rebuffering AND buffer starvation are both bad across that whole
 * window. A slow second, a channel that takes a moment to start, or a brief handover never
 * qualifies, because the window is not full yet and the thresholds are not met.
 *
 * Recovery needs a second, healthier window, so the verdict does not flap.
 */
class WeakNet {

    private data class Sample(val atMs: Long, val playingMs: Long, val bufferingMs: Long, val aheadMs: Long)

    private val samples = ArrayList<Sample>()
    private var lastAt = 0L

    var weak: Boolean = false
        private set

    private var weakSince = 0L
    private var healthySince = 0L

    /** One measurement, about once a second while a stream is open. */
    fun sample(nowMs: Long, playing: Boolean, buffering: Boolean, bufferedAheadMs: Long) {
        if (lastAt == 0L) {
            lastAt = nowMs
            return
        }
        val elapsed = (nowMs - lastAt).coerceAtLeast(0L)
        lastAt = nowMs
        samples.add(
            Sample(
                atMs = nowMs,
                playingMs = if (playing) elapsed else 0L,
                bufferingMs = if (buffering) elapsed else 0L,
                aheadMs = bufferedAheadMs.coerceAtLeast(0L)
            )
        )
        trim(nowMs)
        evaluate(nowMs)
    }

    /** A stream that was closed or restarted starts from a clean window. */
    fun reset() {
        samples.clear()
        lastAt = 0L
        weak = false
        weakSince = 0L
        healthySince = 0L
    }

    private fun trim(nowMs: Long) {
        while (samples.isNotEmpty() && nowMs - samples.first().atMs > WINDOW_MS) samples.removeAt(0)
    }

    private fun evaluate(nowMs: Long) {
        var played = 0L
        var buffered = 0L
        var ahead = 0L
        for (s in samples) {
            played += s.playingMs
            buffered += s.bufferingMs
            ahead += s.aheadMs
        }
        val span = played + buffered
        if (span < MIN_WINDOW_MS) return
        val ratio = buffered.toDouble() / span.toDouble()
        val averageAhead = ahead.toDouble() / samples.size.toDouble()
        val bad = ratio >= BAD_RATIO && averageAhead <= BAD_AHEAD_MS
        val good = ratio <= GOOD_RATIO && averageAhead >= GOOD_AHEAD_MS
        if (bad) {
            healthySince = 0L
            if (weakSince == 0L) weakSince = nowMs
            if (!weak && nowMs - weakSince >= CONFIRM_MS) weak = true
        } else if (good) {
            weakSince = 0L
            if (healthySince == 0L) healthySince = nowMs
            if (weak && nowMs - healthySince >= RECOVER_MS) weak = false
        }
    }

    companion object {
        private const val WINDOW_MS = 45_000L
        private const val MIN_WINDOW_MS = 20_000L
        private const val CONFIRM_MS = 8_000L
        private const val RECOVER_MS = 15_000L
        /** Buffering for a fifth of the window is bad; under a tenth is healthy. */
        private const val BAD_RATIO = 0.20
        private const val GOOD_RATIO = 0.08
        /** Buffer health stands in for throughput: a starved buffer is a slow line. */
        private const val BAD_AHEAD_MS = 3_000.0
        private const val GOOD_AHEAD_MS = 10_000.0
    }
}
