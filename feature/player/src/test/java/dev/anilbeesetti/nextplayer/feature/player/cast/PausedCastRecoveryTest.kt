package dev.anilbeesetti.nextplayer.feature.player.cast

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PausedCastRecoveryTest {
    @Test
    fun queuedPausedStatusAfterUnlockKeepsRecoveryEligible() {
        val recovery = PausedCastRecovery()
        recovery.onBackground(paused = true)
        assertTrue(recovery.isEligible(nowMs = 599_000))
        recovery.onForeground(nowMs = 600_000)
        recovery.onStatus(
            paused = true,
            foreground = true,
        )
        assertTrue(recovery.isEligible(nowMs = 600_001))
        assertFalse(recovery.isEligible(nowMs = 615_000))
    }

    @Test
    fun foregroundPauseAloneDoesNotQualifyForIdleRecovery() {
        val recovery = PausedCastRecovery()
        recovery.onForeground(nowMs = 1_000)
        recovery.onStatus(
            paused = true,
            foreground = true,
        )
        assertFalse(recovery.isEligible(nowMs = 1_500))
    }

    @Test
    fun resumedPlaybackClearsThePriorPausedRecoveryWindow() {
        val recovery = PausedCastRecovery()
        recovery.onBackground(paused = true)
        recovery.onForeground(nowMs = 600_000)
        recovery.onStatus(
            paused = false,
            foreground = true,
        )
        assertFalse(recovery.isEligible(nowMs = 600_001))
    }
}
