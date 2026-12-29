package dev.anilbeesetti.nextplayer.core.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerPreferencesTest {
    @Test
    fun `fast seeking defaults on for existing preferences and can be disabled`() {
        val existing = Json.decodeFromString<PlayerPreferences>("{}")
        assertTrue(existing.enableFastSeeking)
        val disabled = existing.copy(enableFastSeeking = false)

        assertFalse(
            Json.decodeFromString<PlayerPreferences>(
                Json.encodeToString(disabled),
            ).enableFastSeeking,
        )
    }

    @Test
    fun `existing preferences keep tunneled playback disabled`() {
        val preferences = Json.decodeFromString<PlayerPreferences>(
            string = """{"autoplay":false,"preferredAudioLanguage":"en"}""",
        )

        assertFalse(preferences.enableTunneledPlayback)
        assertFalse(preferences.autoplay)
        assertEquals(
            "en",
            preferences.preferredAudioLanguage,
        )
    }

    @Test
    fun `tunneled playback survives serialization`() {
        val preferences = PlayerPreferences(enableTunneledPlayback = true)
        val restored = Json.decodeFromString<PlayerPreferences>(
            Json.encodeToString(value = preferences),
        )

        assertTrue(restored.enableTunneledPlayback)
        assertEquals(
            preferences,
            restored,
        )
    }

    @Test
    fun `existing preferences without decoder choices default to hardware`() {
        val preferences = Json.decodeFromString<PlayerPreferences>("{}")

        assertEquals(
            VideoDecoderPreference.HARDWARE,
            preferences.localVideoDecoder,
        )
        assertEquals(
            VideoDecoderPreference.HARDWARE,
            preferences.networkVideoDecoder,
        )
    }

    @Test
    fun `local and network decoder choices survive serialization`() {
        val preferences = PlayerPreferences(
            localVideoDecoder = VideoDecoderPreference.HW_PLUS,
            networkVideoDecoder = VideoDecoderPreference.SOFTWARE,
        )

        assertEquals(
            preferences,
            Json.decodeFromString<PlayerPreferences>(Json.encodeToString(preferences)),
        )
    }
}
