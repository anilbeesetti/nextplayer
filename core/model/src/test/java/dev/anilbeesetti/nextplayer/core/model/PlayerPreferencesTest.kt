package dev.anilbeesetti.nextplayer.core.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerPreferencesTest {
    @Test
    fun `player controls layout defaults to centered and survives serialization`() {
        assertEquals(
            PlayerControlsLayout.CENTERED,
            Json.decodeFromString<PlayerPreferences>("{}").controlsLayout,
        )
        val preferences = PlayerPreferences(controlsLayout = PlayerControlsLayout.BOTTOM)
        assertEquals(
            preferences,
            Json.decodeFromString<PlayerPreferences>(Json.encodeToString(preferences)),
        )
    }

    @Test
    fun `cutout avoidance is opt-in and survives serialization`() {
        val existingPreferences = Json.decodeFromString<PlayerPreferences>("{}")
        assertFalse(existingPreferences.avoidControlsDisplayCutout)
        assertFalse(existingPreferences.avoidOverlayDisplayCutout)
        val preferences = PlayerPreferences(
            avoidControlsDisplayCutout = true,
            avoidOverlayDisplayCutout = true,
        )
        assertEquals(
            preferences,
            Json.decodeFromString<PlayerPreferences>(Json.encodeToString(preferences)),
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
}
