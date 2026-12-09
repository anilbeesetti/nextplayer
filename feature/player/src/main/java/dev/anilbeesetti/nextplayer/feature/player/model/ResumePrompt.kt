package dev.anilbeesetti.nextplayer.feature.player.model

const val RESUME_PROMPT_DURATION_MS = 5_000L

data class ResumePrompt(val id: Long, val expiresAtMs: Long)
