package dev.anilbeesetti.nextplayer.feature.player.model

const val RESUME_PROMPT_DURATION_MS = 4_000L

data class ResumePrompt(val id: Long, val expiresAtMs: Long)
