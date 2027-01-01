package dev.anilbeesetti.nextplayer.feature.player.state

import dev.anilbeesetti.nextplayer.core.model.BottomControlsEdit
import dev.anilbeesetti.nextplayer.core.model.BottomControlsOrientation
import dev.anilbeesetti.nextplayer.core.model.PlayerControlBackground
import dev.anilbeesetti.nextplayer.core.model.PlayerLayoutControls
import dev.anilbeesetti.nextplayer.core.model.PlayerLayoutOptions
import dev.anilbeesetti.nextplayer.core.model.PlayerLayoutPresets
import dev.anilbeesetti.nextplayer.core.model.PlayerPreferences
import dev.anilbeesetti.nextplayer.core.model.SavedPlayerLayout
import dev.anilbeesetti.nextplayer.core.model.SeekbarLayout
import dev.anilbeesetti.nextplayer.core.model.savePlayerLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerLayoutSessionTest {
    @Test
    fun applyingAnEditedPresetAddsAndActivatesTheNamedCopy() {
        val orientation = BottomControlsOrientation.PORTRAIT
        val session = PlayerLayoutSession(
            PlayerPreferences(),
            orientation,
        )
        val preset = session.pages.first { it.id == PlayerLayoutPresets.Mx }
        session.edit(preset)
        val change = BottomControlsEdit.Batch(
            edits = emptyList(),
            options = PlayerLayoutOptions(showSystemBarsWithControls = false),
        )

        assertNull(session.save(change))
        val copy = checkNotNull(
            session.save(
                edit = change,
                copyName = "Copy 1 of MX style",
                activate = true,
            ),
        )

        assertEquals(
            copy.id,
            session.activeId,
        )
        assertEquals(
            preset.id,
            copy.basePresetId,
        )
        assertEquals(
            change.options,
            copy.controls.options,
        )
        assertEquals(
            preset,
            session.pages.first { it.id == preset.id },
        )
        assertEquals(
            copy,
            session.pages[checkNotNull(session.takeRequestedPage())],
        )
        assertNull(session.editing)
    }

    @Test
    fun copyNameUsesTheFirstAvailableNumber() {
        val session = PlayerLayoutSession(
            PlayerPreferences(
                savedPlayerLayouts = listOf(
                    SavedPlayerLayout(
                        "one",
                        "copy 1 of YouTube style",
                        PlayerLayoutControls(),
                    ),
                    SavedPlayerLayout(
                        "three",
                        "Copy 3 of YouTube style",
                        PlayerLayoutControls(),
                    ),
                ),
            ),
        )

        assertEquals(
            "Copy 2 of YouTube style",
            session.nextCopyName {
                "Copy $it of YouTube style"
            },
        )
    }

    @Test
    fun deletingAnActiveSavedLayoutClosesItsEditorAndSelectsTheDefaultPage() {
        val layout = SavedPlayerLayout(
            "custom",
            "Custom",
            PlayerLayoutControls(),
        )
        val session = PlayerLayoutSession(
            PlayerPreferences(
                activePlayerLayoutId = layout.id,
                savedPlayerLayouts = listOf(layout),
            ),
        )
        session.edit(layout)

        assertTrue(session.delete(layout.id))
        assertFalse(session.delete(PlayerLayoutPresets.YouTube))
        assertNull(session.editing)
        assertEquals(
            PlayerLayoutPresets.YouTube,
            session.activeId,
        )
        assertEquals(
            PlayerLayoutPresets.YouTube,
            session.pages[checkNotNull(session.takeRequestedPage())].id,
        )
    }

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
    fun inactiveLayoutReadsOptionsPersistedAfterTheSessionWasCreated() {
        val preferences = PlayerPreferences()
        val session = PlayerLayoutSession(preferences)
        val mx = session.pages.single { it.id == PlayerLayoutPresets.Mx }
        val options = PlayerLayoutOptions(controlBackground = PlayerControlBackground.MATERIAL_YOU)
        val updated = mx.copy(controls = mx.controls.copy(options = options))

        assertEquals(
            updated,
            session.effectiveLayout(
                mx,
                preferences.savePlayerLayout(updated),
            ),
        )
        assertEquals(
            PlayerLayoutPresets.YouTube,
            session.activeId,
        )
    }

    @Test
    fun builtInOptionsUpdateThePreviewWithoutCreatingACopy() {
        val preferences = PlayerPreferences()
        val session = PlayerLayoutSession(preferences)
        val layout = preferences.activePlayerLayout

        val options = PlayerLayoutOptions(controlBackground = PlayerControlBackground.MATERIAL_YOU)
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
