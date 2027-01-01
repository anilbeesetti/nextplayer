package dev.anilbeesetti.nextplayer.core.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BottomControlsLayoutTest {
    @Test
    fun adaptiveSlotsKeepTheirPlacementAfterSwapMoveAndSerialization() {
        val preset = checkNotNull(PlayerLayoutPresets.find(PlayerLayoutPresets.YouTube)).controls
        val original = preset.portraitBottomControls
        val speed = checkNotNull(original.slotOf(BottomControlAction.SPEED))
        val rotate = checkNotNull(original.slotOf(BottomControlAction.ROTATION))
        val audio = checkNotNull(original.slotOf(BottomControlAction.AUDIO))
        val edited = original.assign(
            speed,
            BottomControlAction.AUDIO,
        )
            .assign(
                BottomControlSlot(
                    BottomControlsArea.BOTTOM_CENTER,
                    3,
                ),
                BottomControlAction.ROTATION,
            )
        val saved = Json.decodeFromString<BottomControlsLayout>(Json.encodeToString(edited))

        assertEquals(
            BottomControlAction.SPEED,
            saved.slots(audio.area)[audio.index],
        )
        assertEquals(
            BottomControlAction.AUDIO,
            saved.slots(speed.area)[speed.index],
        )
        assertNull(saved.slots(rotate.area)[rotate.index])
        assertTrue(saved.isAdaptiveAboveSeekbarSlot(speed.index))
        assertTrue(saved.isAdaptiveAboveSeekbarSlot(rotate.index))
        assertFalse(saved.isAdaptiveAboveSeekbarSlot(2))
    }

    @Test
    fun aboveSeekbarSlotsDefaultToEmptyAndRoundTripWithAssignments() {
        val legacy = Json.decodeFromString<BottomControlsLayout>("{}")
        val area = BottomControlsArea.ABOVE_SEEKBAR
        assertEquals(
            List(4) { null },
            legacy.slots(area),
        )
        val slot = BottomControlSlot(
            area,
            3,
        )
        val updated = legacy.assign(
            slot,
            BottomControlAction.ROTATION,
        )
        val restored = Json.decodeFromString<BottomControlsLayout>(Json.encodeToString(updated))
        assertEquals(
            updated,
            restored,
        )
        assertEquals(
            slot,
            restored.slotOf(BottomControlAction.ROTATION),
        )
    }

    @Test
    fun oldRemovalMetadataDoesNotAffectSavedSlots() {
        val json = Json { ignoreUnknownKeys = true }
        val restored = json.decodeFromString<BottomControlsLayout>(
            """{"afterPlayback":[null,"PIP"],"removedFrom":{"ZOOM":"AFTER_PLAYBACK"}}""",
        )
        assertNull(restored.slotOf(BottomControlAction.ZOOM))
        assertEquals(
            BottomControlAction.PIP,
            restored.afterPlayback[1],
        )
    }

    @Test
    fun addedShortcutSlotsAndAssignmentsSurviveSerialization() {
        val preferences = PlayerLayoutControls()
        val orientation = BottomControlsOrientation.LANDSCAPE
        val area = BottomControlsArea.SHORTCUTS
        val newSlot = BottomControlSlot(
            area,
            7,
        )
        val edit = BottomControlsEdit.Batch(
            edits = listOf(
                BottomControlsEdit.Assign(
                    orientation,
                    newSlot,
                    BottomControlAction.QUEUE,
                ),
            ),
            resizeShortcuts = BottomControlsEdit.ResizeShortcuts(
                orientation,
                9,
            ),
        )
        val saved = Json.decodeFromString<PlayerLayoutControls>(
            Json.encodeToString(edit.applyTo(preferences)),
        )
        assertEquals(
            9,
            saved.landscapeBottomControls.shortcutSlotCount,
        )
        assertEquals(
            newSlot,
            saved.landscapeBottomControls.slotOf(BottomControlAction.QUEUE),
        )
        assertEquals(
            preferences.portraitBottomControls,
            saved.portraitBottomControls,
        )
        assertEquals(
            preferences,
            BottomControlsEdit.Reset(orientation).applyTo(saved),
        )
    }

    @Test
    fun centeredBottomCapacityAndAnExpandedSlotSurviveSerialization() {
        val original = PlayerLayoutControls()
        assertEquals(
            MinimumCenteredBottomSlots,
            original.portraitBottomControls.centeredBottomSlotCount,
        )
        val orientation = BottomControlsOrientation.PORTRAIT
        val slot = BottomControlSlot(
            BottomControlsArea.BOTTOM_CENTER,
            10,
        )
        val edit = BottomControlsEdit.Batch(
            edits = listOf(
                BottomControlsEdit.Assign(
                    orientation,
                    slot,
                    BottomControlAction.SPEED,
                ),
            ),
            resizeCenteredBottom = BottomControlsEdit.ResizeCenteredBottom(
                orientation,
                16,
            ),
        )
        val saved = Json.decodeFromString<PlayerLayoutControls>(
            Json.encodeToString(edit.applyTo(original)),
        )
        assertEquals(
            MaximumCenteredBottomSlots,
            saved.portraitBottomControls.centeredBottomSlotCount,
        )
        assertEquals(
            slot,
            saved.portraitBottomControls.slotOf(BottomControlAction.SPEED),
        )
        assertEquals(
            original.landscapeBottomControls,
            saved.landscapeBottomControls,
        )
    }

    @Test
    fun bottomCenterAssignmentsSurvivePositionChangesAndSerialization() {
        val orientation = BottomControlsOrientation.PORTRAIT
        val position = BottomControlsEdit.MovePlaybackControls(
            orientation,
            PlaybackControlsPosition.CENTER,
        )
        val slot = BottomControlSlot(
            BottomControlsArea.BOTTOM_CENTER,
            2,
        )
        val assign = BottomControlsEdit.Assign(
            orientation,
            slot,
            BottomControlAction.SPEED,
        )
        val saved = BottomControlsEdit.Batch(
            edits = listOf(assign),
            movePlaybackControls = position,
        ).applyTo(PlayerLayoutControls())
        val restored = Json.decodeFromString<PlayerLayoutControls>(Json.encodeToString(saved))
        val movedBack = position.copy(position = PlaybackControlsPosition.BOTTOM).applyTo(restored)

        assertEquals(
            slot,
            movedBack.bottomControls(orientation).slotOf(BottomControlAction.SPEED),
        )
        assertEquals(
            emptyList<BottomControlAction?>(),
            movedBack.landscapeBottomControls.bottomCenter,
        )
    }

    @Test
    fun playbackControlsPositionPersistsIndependentlyAndResetsToBottom() {
        val original = Json.decodeFromString<PlayerLayoutControls>("{}")
        val orientation = BottomControlsOrientation.LANDSCAPE
        assertEquals(
            PlaybackControlsPosition.BOTTOM,
            original.bottomControls(orientation).playbackControlsPosition,
        )

        val edit = BottomControlsEdit.Batch(
            edits = emptyList(),
            movePlaybackControls = BottomControlsEdit.MovePlaybackControls(
                orientation,
                PlaybackControlsPosition.END,
            ),
        )
        val saved = Json.decodeFromString<PlayerLayoutControls>(
            Json.encodeToString(edit.applyTo(original)),
        )
        assertEquals(
            PlaybackControlsPosition.END,
            saved.bottomControls(orientation).playbackControlsPosition,
        )
        assertEquals(
            original.portraitBottomControls,
            saved.portraitBottomControls,
        )
        assertEquals(
            original,
            BottomControlsEdit.Reset(orientation).applyTo(saved),
        )
    }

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
    fun duplicatePlaybackButtonsSurviveSaveAndOnlyTheDraggedCopyMoves() {
        val orientation = BottomControlsOrientation.PORTRAIT
        val target = BottomControlSlot(
            BottomControlsArea.TITLE,
            0,
        )
        val shortcuts = BottomControlsArea.SHORTCUTS
        val secondCopy = BottomControlSlot(
            shortcuts,
            1,
        )
        val action = BottomControlAction.PLAY_PAUSE
        val start = PlayerLayoutControls()
        val assignments = (0..1).map { index ->
            BottomControlsEdit.Assign(
                orientation = orientation,
                slot = BottomControlSlot(
                    shortcuts,
                    index,
                ),
                action = action,
                allowDuplicates = true,
            )
        }
        val assigned = BottomControlsEdit.Batch(edits = assignments).applyTo(start)
        val restored = Json.decodeFromString<PlayerLayoutControls>(Json.encodeToString(assigned))
        assertEquals(
            listOf(
                action,
                action,
            ),
            restored.portraitBottomControls.shortcuts.take(2),
        )

        val move = BottomControlsEdit.Assign(
            orientation = orientation,
            slot = target,
            action = action,
            allowDuplicates = true,
            sourceSlot = secondCopy,
        )
        val moved = move.applyTo(restored)
        assertEquals(
            action,
            moved.portraitBottomControls.title.first(),
        )
        assertEquals(
            listOf(
                action,
                BottomControlAction.DECODER,
            ),
            moved.portraitBottomControls.shortcuts.take(2),
        )

        val removed = move.copy(
            action = null,
            sourceSlot = null,
        ).applyTo(moved)
        assertNull(removed.portraitBottomControls.title.first())
        assertEquals(
            action,
            removed.portraitBottomControls.shortcuts.first(),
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
        val original = Json.decodeFromString<PlayerLayoutControls>("{}")
        assertEquals(
            BottomControlsLayout.Default,
            original.portraitBottomControls,
        )
        assertEquals(
            BottomControlsLayout.Default,
            original.landscapeBottomControls,
        )

        val edited = landscape.applyTo(portrait.applyTo(original))
        val restored = Json.decodeFromString<PlayerLayoutControls>(Json.encodeToString(edited))

        assertNull(restored.portraitBottomControls.afterPlayback[0])
        assertNull(restored.portraitBottomControls.slotOf(BottomControlAction.ZOOM))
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

    @Test
    fun allLandscapeSlotsCanBeClearedAndRefilled() {
        val orientation = BottomControlsOrientation.LANDSCAPE
        val original = PlayerLayoutControls()
        val editableSlots = BottomControlsArea.entries.flatMap { area ->
            List(area.slotCount) {
                BottomControlSlot(
                    area,
                    it,
                )
            }
        }.filter(orientation::canEdit)
        assertEquals(
            32,
            editableSlots.size,
        )

        for (slot in editableSlots) {
            val cleared = BottomControlsEdit.Assign(
                orientation,
                slot,
                null,
            ).applyTo(original)
            assertNull(cleared.bottomControls(orientation).slots(slot.area)[slot.index])
            assertEquals(
                original.portraitBottomControls,
                cleared.portraitBottomControls,
            )

            val refilled = BottomControlsEdit.Assign(
                orientation,
                slot,
                BottomControlAction.QUEUE,
            ).applyTo(cleared)
            assertEquals(
                slot,
                refilled.bottomControls(orientation).slotOf(BottomControlAction.QUEUE),
            )
        }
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
        val original = PlayerLayoutControls()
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
        val restored = Json.decodeFromString<PlayerLayoutControls>(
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
        val original = PlayerLayoutControls()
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
    fun pictureInPictureFallbackPreservesExtraCopiesOfRelocatedControls() {
        val extraControls = listOf(
            BottomControlAction.BACKGROUND_PLAY,
            BottomControlAction.SPEED,
        )
        val original = BottomControlsLayout.Default.copy(title = extraControls)
        val fallback = original.withPictureInPictureFallback(isPipSupported = false)
        assertEquals(
            extraControls,
            fallback.title.filterNotNull(),
        )
        assertEquals(
            BottomControlAction.SPEED,
            fallback.beforePlayback[1],
        )
        assertEquals(
            BottomControlAction.BACKGROUND_PLAY,
            fallback.afterPlayback[1],
        )
    }

    @Test
    fun movedLockReturnsToItsFixedPositionInEitherOrientation() {
        val original = BottomControlsLayout().assign(
            slot = BottomControlSlot(
                BottomControlsArea.TITLE,
                1,
            ),
            action = BottomControlAction.LOCK,
        )
        val prefs = PlayerLayoutControls(
            portraitBottomControls = original,
            landscapeBottomControls = original,
        )

        val fixedSlot = BottomControlSlot(
            BottomControlsArea.BEFORE_PLAYBACK,
            0,
        )
        for (orientation in BottomControlsOrientation.entries) {
            val normalized = prefs.bottomControls(orientation)
            assertEquals(
                fixedSlot,
                normalized.slotOf(BottomControlAction.LOCK),
            )
            assertEquals(
                BottomControlAction.AUDIO,
                normalized.title[1],
            )
            assertFalse(orientation.canEdit(fixedSlot))
            assertEquals(
                prefs,
                BottomControlsEdit.Assign(
                    orientation,
                    fixedSlot,
                    null,
                ).applyTo(prefs),
            )
        }
    }
}
