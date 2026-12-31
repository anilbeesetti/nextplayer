package dev.anilbeesetti.nextplayer.core.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ApplicationPreferencesTest {
    @Test
    fun `video list backgrounds default to off and the enabled value survives serialization`() {
        assertFalse(
            Json.decodeFromString<ApplicationPreferences>("{}").showVideoListItemBackgrounds,
        )

        val enabled = ApplicationPreferences(showVideoListItemBackgrounds = true)
        assertEquals(
            enabled,
            Json.decodeFromString<ApplicationPreferences>(Json.encodeToString(enabled)),
        )
    }

    @Test
    fun `the Now playing seek bar defaults to wavy and saves each style`() {
        assertEquals(
            SeekbarStyle.WAVY,
            Json.decodeFromString<ApplicationPreferences>("{}").nowPlayingSeekbarStyle,
        )
        for (style in SeekbarStyle.entries) {
            val preferences = ApplicationPreferences(nowPlayingSeekbarStyle = style)
            assertEquals(
                preferences,
                Json.decodeFromString<ApplicationPreferences>(Json.encodeToString(preferences)),
            )
        }
    }

    @Test
    fun `existing preferences default to the mini player progress ring`() {
        val preferences = Json.decodeFromString<ApplicationPreferences>("{}")
        assertEquals(
            MiniPlayerProgressStyle.RING,
            preferences.miniPlayerProgressStyle,
        )
    }

    @Test
    fun `each mini player progress style survives serialization`() {
        for (style in MiniPlayerProgressStyle.entries) {
            val preferences = ApplicationPreferences(miniPlayerProgressStyle = style)
            assertEquals(
                preferences,
                Json.decodeFromString<ApplicationPreferences>(Json.encodeToString(preferences)),
            )
        }
    }

    @Test
    fun `existing preferences default to the floating bar without blur`() {
        val preferences = Json.decodeFromString<ApplicationPreferences>(
            """{"useDynamicColors":false}""",
        )

        assertEquals(
            BottomBarStyle.FLOATING,
            preferences.bottomBarStyle,
        )
        assertFalse(preferences.useBottomBarBlur)
    }

    @Test
    fun `bottom bar preferences survive serialization`() {
        val preferences = ApplicationPreferences(
            bottomBarStyle = BottomBarStyle.MATERIAL,
            useBottomBarBlur = true,
        )
        val restored = Json.decodeFromString<ApplicationPreferences>(
            Json.encodeToString(value = preferences),
        )

        assertEquals(
            preferences,
            restored,
        )
    }

    @Test
    fun `playlist sorts survive serialization`() {
        val preferences = ApplicationPreferences(
            playlistItemSorts = mapOf(
                1L to Sort(
                    by = Sort.By.TITLE,
                    order = Sort.Order.DESCENDING,
                ),
                2L to Sort.DEFAULT_PLAYLIST_ORDER,
            ),
        )

        assertEquals(
            preferences,
            Json.decodeFromString<ApplicationPreferences>(Json.encodeToString(preferences)),
        )
    }
}
