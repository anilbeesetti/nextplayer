package dev.anilbeesetti.nextplayer.feature.player.cast

internal class PausedCastRecovery {
    private var pausedInBackground = false
    private var foregroundSinceMs: Long? = null

    fun onBackground(paused: Boolean) {
        foregroundSinceMs = null
        pausedInBackground = paused
    }

    fun onForeground(nowMs: Long) {
        foregroundSinceMs = nowMs
    }

    fun onStatus(paused: Boolean, foreground: Boolean) {
        if (!paused || !foreground) pausedInBackground = paused
    }

    // The first frames after wake can include both a queued PAUSED status and
    // the subsequent idle receiver status. Preserve recovery through that burst.
    fun isEligible(nowMs: Long): Boolean = pausedInBackground &&
        (foregroundSinceMs?.let { nowMs - it < RESUME_GRACE_MS } ?: true)

    private companion object {
        const val RESUME_GRACE_MS = 15_000L
    }
}
