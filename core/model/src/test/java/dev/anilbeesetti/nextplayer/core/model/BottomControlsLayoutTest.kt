package dev.anilbeesetti.nextplayer.core.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
            BottomControlsLayout.Default,
            original.portraitBottomControls,
        )
        assertEquals(
            BottomControlsLayout.Default,
            original.landscapeBottomControls,
        )

        val edited = landscape.applyTo(portrait.applyTo(original))
        val restored = Json.decodeFromString<PlayerPreferences>(Json.encodeToString(edited))

        assertNull(restored.portraitBottomControls.afterPlayback[0])
        assertEquals(
            BottomControlAction.SPEED,
            restored.landscapeBottomControls.afterPlayback[0],
        )
        assertNull(restored.landscapeBottomControls.shortcuts[1])
        assertNull(restored.landscapeBottomControls.slotOf(BottomControlAction.ZOOM))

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

    @Test
    fun landscapeAllowsSevenSlotsAndKeepsLockFixed() {
        val orientation = BottomControlsOrientation.LANDSCAPE
        val editable = BottomControlsArea.entries.flatMap { area ->
            List(area.slotCount) {
                BottomControlSlot(
                    area,
                    it,
                )
            }
        }.filter(orientation::canEdit)
        assertEquals(
            7,
            editable.size,
        )

        val titleSlot = BottomControlSlot(
            BottomControlsArea.TITLE,
            3,
        )
        val lockSlot = BottomControlSlot(
            BottomControlsArea.BEFORE_PLAYBACK,
            0,
        )
        assertTrue(orientation.canEdit(titleSlot))
        assertTrue(BottomControlsOrientation.PORTRAIT.canEdit(titleSlot))
        assertFalse(orientation.canEdit(lockSlot))

        val prefs = PlayerPreferences()
        val rejected = BottomControlsEdit.Assign(
            orientation,
            titleSlot,
            BottomControlAction.LOCK,
        )
        assertEquals(
            prefs,
            rejected.applyTo(prefs),
        )
        val edited = BottomControlsEdit.Assign(
            orientation = orientation,
            slot = titleSlot,
            action = BottomControlAction.REPEAT,
        ).applyTo(prefs)
        assertEquals(
            prefs.portraitBottomControls,
            edited.portraitBottomControls,
        )
        assertEquals(
            BottomControlAction.REPEAT,
            edited.landscapeBottomControls.title[3],
        )
        assertEquals(
            BottomControlAction.LOCK,
            edited.landscapeBottomControls.beforePlayback[0],
        )
    }

    @Test
    fun applyingLandscapeDraftKeepsItsPreviewAndOtherPreferences() {
        val orientation = BottomControlsOrientation.LANDSCAPE
        val titleSlot = BottomControlSlot(
            BottomControlsArea.TITLE,
            0,
        )
        val lastTitleSlot = BottomControlSlot(
            BottomControlsArea.TITLE,
            3,
        )
        val lockSlot = BottomControlSlot(
            BottomControlsArea.BEFORE_PLAYBACK,
            0,
        )
        val original = PlayerPreferences()
        val edits = listOf(
            BottomControlsEdit.Assign(
                orientation,
                titleSlot,
                BottomControlAction.PIP,
            ),
            BottomControlsEdit.Assign(
                orientation,
                lastTitleSlot,
                BottomControlAction.REPEAT,
            ),
            BottomControlsEdit.Assign(
                orientation,
                titleSlot,
                null,
            ),
            BottomControlsEdit.Assign(
                orientation,
                lockSlot,
                BottomControlAction.SPEED,
            ),
        )
        val preview = edits.fold(original.bottomControls(orientation)) { layout, edit ->
            edit.applyTo(layout)
        }

        val saved = BottomControlsEdit.Batch(edits).applyTo(original)

        assertEquals(
            preview,
            saved.landscapeBottomControls,
        )
        assertEquals(
            original.copy(landscapeBottomControls = preview),
            saved,
        )
        assertNull(preview.title[0])
        assertEquals(
            BottomControlAction.REPEAT,
            preview.title[3],
        )
        assertEquals(
            BottomControlAction.DECODER,
            preview.afterPlayback[1],
        )
        assertEquals(
            BottomControlAction.LOCK,
            preview.beforePlayback[0],
        )
    }

    @Test
    fun legacyStockLayoutsUpgradeAndPartialCustomLayoutsKeepTheirLegacySlots() {
        val restored = Json.decodeFromString<PlayerPreferences>(
            """{"portraitBottomControls":{},"landscapeBottomControls":{"title":["DECODER","SUBTITLE"]}}""",
        )

        assertEquals(
            BottomControlsLayout.Default,
            restored.bottomControls(BottomControlsOrientation.PORTRAIT),
        )
        val custom = restored.bottomControls(BottomControlsOrientation.LANDSCAPE)
        assertEquals(
            listOf(
                BottomControlAction.DECODER,
                BottomControlAction.SUBTITLE,
            ),
            custom.title,
        )
        assertEquals(
            BottomControlAction.QUEUE,
            custom.afterPlayback[1],
        )
        assertEquals(
            BottomControlAction.PIP,
            custom.beforePlayback[1],
        )
    }

    @Test
    fun resetAndEditUsesTheSamePictureInPictureFallbackAsTheDraft() {
        val orientation = BottomControlsOrientation.LANDSCAPE
        val edit = BottomControlsEdit.Assign(
            orientation = orientation,
            slot = BottomControlSlot(
                BottomControlsArea.TITLE,
                0,
            ),
            action = BottomControlAction.SPEED,
        )
        val original = PlayerPreferences()
        val expected = edit.applyTo(
            BottomControlsLayout.Default.withPictureInPictureFallback(false),
        )
        val saved = BottomControlsEdit.Batch(
            edits = listOf(edit),
            reset = BottomControlsEdit.Reset(orientation),
            pictureInPictureFallbackOrientation = orientation,
        ).applyTo(original)

        assertEquals(
            expected,
            saved.landscapeBottomControls,
        )
        assertEquals(
            BottomControlAction.DECODER,
            saved.landscapeBottomControls.beforePlayback[1],
        )
        assertEquals(
            original.portraitBottomControls,
            saved.portraitBottomControls,
        )
    }

    @Test
    fun legacyLandscapeMovesLockBackAndPreservesTheDisplacedControl() {
        val original = BottomControlsLayout().assign(
            slot = BottomControlSlot(
                BottomControlsArea.TITLE,
                1,
            ),
            action = BottomControlAction.LOCK,
        )
        val prefs = PlayerPreferences(
            portraitBottomControls = original,
            landscapeBottomControls = original,
        )

        val landscape = prefs.bottomControls(BottomControlsOrientation.LANDSCAPE)
        assertEquals(
            BottomControlAction.LOCK,
            landscape.beforePlayback[0],
        )
        assertEquals(
            BottomControlAction.AUDIO,
            landscape.title[1],
        )
        assertEquals(
            original,
            prefs.bottomControls(BottomControlsOrientation.PORTRAIT),
        )
    }
}
