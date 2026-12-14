package dev.anilbeesetti.nextplayer.feature.player.state

import dev.anilbeesetti.nextplayer.core.model.PlayerLayoutControls
import dev.anilbeesetti.nextplayer.core.model.PlayerLayoutOptions
import dev.anilbeesetti.nextplayer.core.model.PlayerPreferences
import dev.anilbeesetti.nextplayer.core.model.SavedPlayerLayout
import dev.anilbeesetti.nextplayer.core.model.SeekbarLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class PlayerLayoutSessionTest {
    @Test
    fun savingOptionsRetainsTheActiveLayoutSeekbarPlacement() {
        val layout = SavedPlayerLayout(
            id = "custom",
            name = "Custom",
            controls = PlayerLayoutControls(seekbarLayout = SeekbarLayout.TIME_ON_SIDES),
        )
        val preferences = PlayerPreferences(
            savedPlayerLayouts = listOf(layout),
            activePlayerLayoutId = layout.id,
            seekbarLayout = SeekbarLayout.TIME_ABOVE,
        )
        val session = PlayerLayoutSession(preferences)
        val effectiveLayout = session.effectiveLayout(
            layout,
            preferences,
        )
        val options = PlayerLayoutOptions(showSystemBarsWithControls = false)

        val saved = session.saveOptions(
            effectiveLayout,
            options,
        )

        assertNotNull(saved)
        assertEquals(
            SeekbarLayout.TIME_ABOVE,
            saved?.controls?.seekbarLayout,
        )
        assertEquals(
            options,
            saved?.controls?.options,
        )
        assertEquals(
            saved,
            session.pages.single { it.id == layout.id },
        )
    }

    @Test
    fun builtInOptionsUpdateThePreviewWithoutCreatingACopy() {
        val preferences = PlayerPreferences()
        val session = PlayerLayoutSession(preferences)
        val layout = preferences.activePlayerLayout

        val options = PlayerLayoutOptions(useMaterialYouControls = true)
        val saved = session.saveOptions(
            layout,
            options,
        )
        assertEquals(
            layout.copy(controls = layout.controls.copy(options = options)),
            saved,
        )
        assertEquals(
            saved,
            session.pages.single { it.id == layout.id },
        )
    }
}
