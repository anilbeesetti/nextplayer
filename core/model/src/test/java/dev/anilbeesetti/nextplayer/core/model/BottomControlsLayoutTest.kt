package dev.anilbeesetti.nextplayer.core.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BottomControlsLayoutTest {
    @Test
    fun assigningAnExistingActionSwapsItWithTheOccupiedSlot() {
        val layout = BottomControlsLayout().assign(
            slot = BottomControlSlot(
                BottomControlsArea.BEFORE_PLAYBACK,
                0,
            ),
            action = BottomControlAction.SUBTITLE,
        )

        assertEquals(
            BottomControlAction.SUBTITLE,
            layout.beforePlayback[0],
        )
        assertEquals(
            BottomControlAction.LOCK,
            layout.title[2],
        )
    }

    @Test
    fun orientationEditsSerializeIndependentlyAndResetOnlyTheSelectedOrientation() {
        val slot = BottomControlSlot(
            BottomControlsArea.AFTER_PLAYBACK,
            0,
        )
        val portrait = BottomControlsEdit.Assign(
            orientation = BottomControlsOrientation.PORTRAIT,
            slot = slot,
            action = null,
        )
        val landscape = BottomControlsEdit.Assign(
            orientation = BottomControlsOrientation.LANDSCAPE,
            slot = slot,
            action = BottomControlAction.SPEED,
        )
        val original = Json.decodeFromString<PlayerPreferences>("{}")
        assertEquals(
            BottomControlsLayout(),
            original.portraitBottomControls,
        )
        assertEquals(
            BottomControlsLayout(),
            original.landscapeBottomControls,
        )

        val edited = landscape.applyTo(portrait.applyTo(original))
        val restored = Json.decodeFromString<PlayerPreferences>(Json.encodeToString(edited))

        assertNull(restored.portraitBottomControls.afterPlayback[0])
        assertEquals(
            BottomControlAction.SPEED,
            restored.landscapeBottomControls.afterPlayback[0],
        )
        assertEquals(
            BottomControlAction.ZOOM,
            restored.landscapeBottomControls.shortcuts[1],
        )

        val reset = BottomControlsEdit.Reset(BottomControlsOrientation.PORTRAIT).applyTo(restored)
        assertEquals(
            original.portraitBottomControls,
            reset.portraitBottomControls,
        )
        assertEquals(
            restored.landscapeBottomControls,
            reset.landscapeBottomControls,
        )
    }
}
