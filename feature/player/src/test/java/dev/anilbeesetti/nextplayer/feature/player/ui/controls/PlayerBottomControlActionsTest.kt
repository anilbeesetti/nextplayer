package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.model.BottomControlAction
import dev.anilbeesetti.nextplayer.core.model.BottomControlSlot
import dev.anilbeesetti.nextplayer.core.model.BottomControlsArea
import dev.anilbeesetti.nextplayer.core.model.BottomControlsEdit
import dev.anilbeesetti.nextplayer.core.model.BottomControlsLayout
import dev.anilbeesetti.nextplayer.core.model.BottomControlsOrientation
import dev.anilbeesetti.nextplayer.core.model.PlaybackControlsPosition
import dev.anilbeesetti.nextplayer.core.model.PlayerLayoutPresets
import dev.anilbeesetti.nextplayer.core.model.SeekbarLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerBottomControlActionsTest {
    @Test
    fun replacingAndClearingAnAdaptiveSlotKeepsItsPositionInNarrowPortrait() {
        val preset = checkNotNull(PlayerLayoutPresets.find(PlayerLayoutPresets.YouTube)).controls
        val original = preset.portraitBottomControls
        val speedSlot = checkNotNull(original.slotOf(BottomControlAction.SPEED))
        fun resolve(layout: BottomControlsLayout) = PlayerBottomControlActions(
            layout = layout,
            isPipSupported = true,
            hasChapters = false,
            isTv = false,
            seekbarLayout = preset.seekbarLayout,
        )
        val before = resolve(original)
        val originalSlots = before.centeredBottomEditorSlots(
            before.timelineActions(
                350.dp,
                isPortrait = true,
            ).movedFromAbove,
        )

        val replaced = resolve(
            original.assign(
                speedSlot,
                BottomControlAction.SUBTITLE,
            ),
        )
        val narrow = replaced.timelineActions(
            350.dp,
            isPortrait = true,
        )
        assertTrue(BottomControlAction.SUBTITLE in narrow.below.before)
        assertFalse(BottomControlAction.SUBTITLE in narrow.above)
        assertEquals(
            originalSlots,
            replaced.centeredBottomEditorSlots(narrow.movedFromAbove),
        )
        assertTrue(
            BottomControlAction.SUBTITLE in
                replaced.timelineActions(
                    480.dp,
                    isPortrait = true,
                ).above,
        )

        val cleared = resolve(
            original.assign(
                speedSlot,
                null,
            ),
        )
        val clearedTimeline = cleared.timelineActions(
            350.dp,
            isPortrait = true,
        )
        assertEquals(
            originalSlots,
            cleared.centeredBottomEditorSlots(clearedTimeline.movedFromAbove),
        )
        assertFalse(BottomControlAction.SPEED in clearedTimeline.below.before)
    }

    @Test
    fun centeredEditorKeepsAnEmptySlotBeforeAnAssignedSlot() {
        val emptySlot = BottomControlSlot(
            BottomControlsArea.BOTTOM_CENTER,
            1,
        )
        val assignedSlot = emptySlot.copy(index = 2)
        val layout = BottomControlsLayout.Default.copy(
            playbackControlsPosition = PlaybackControlsPosition.CENTER,
            centeredBottomSlotCount = 7,
        ).assign(
            assignedSlot,
            BottomControlAction.ROTATION,
        )
        val actions = PlayerBottomControlActions(
            layout = layout,
            isPipSupported = true,
            hasChapters = false,
            isTv = false,
        )
        assertEquals(
            listOf(
                emptySlot,
                assignedSlot,
            ),
            actions.centeredBottomEditorSlots(emptyList()).takeLast(2),
        )
    }

    @Test
    fun centeredEditorOmitsUnsupportedSlotsAndAddsAnEmptySlot() {
        val preset = checkNotNull(PlayerLayoutPresets.find(PlayerLayoutPresets.YouTube)).controls
        val layout = preset.portraitBottomControls
        fun shownSlots(count: Int): List<BottomControlSlot> {
            val actions = PlayerBottomControlActions(
                layout = layout.copy(centeredBottomSlotCount = count),
                isPipSupported = false,
                hasChapters = false,
                isTv = false,
                seekbarLayout = preset.seekbarLayout,
            )
            return actions.centeredBottomEditorSlots(emptyList())
        }
        val original = shownSlots(6)
        val grown = shownSlots(7)
        assertEquals(
            6,
            original.size,
        )
        assertEquals(
            original,
            grown.dropLast(1),
        )
        assertFalse(layout.slotOf(BottomControlAction.PIP) in grown)
        assertEquals(
            null,
            layout.slots(grown.last().area)[grown.last().index],
        )
    }

    @Test
    fun narrowPortraitMovesYouTubeSpeedAndRotationEvenWithoutChapters() {
        val preset = checkNotNull(PlayerLayoutPresets.find(PlayerLayoutPresets.YouTube)).controls
        fun actions(hasChapters: Boolean) = PlayerBottomControlActions(
            layout = preset.portraitBottomControls,
            isPipSupported = true,
            hasChapters = hasChapters,
            isTv = false,
            seekbarLayout = preset.seekbarLayout,
        )
        val speedAndRotation = listOf(
            BottomControlAction.SPEED,
            BottomControlAction.ROTATION,
        )
        for (placement in listOf(
            actions(hasChapters = true).timelineActions(
                288.dp,
                isPortrait = true,
            ),
            actions(hasChapters = false).timelineActions(
                288.dp,
                isPortrait = true,
            ),
            actions(hasChapters = true).timelineActions(
                380.dp,
                isPortrait = true,
                fontScale = 1.2f,
            ),
        )) {
            assertEquals(
                emptyList<BottomControlAction>(),
                placement.above,
            )
            assertEquals(
                speedAndRotation,
                placement.below.before.filter { it in speedAndRotation },
            )
            assertTrue(BottomControlAction.REPEAT in placement.below.before)
            assertTrue(BottomControlAction.SHUFFLE in placement.below.before)
            assertEquals(
                emptyList<BottomControlAction>(),
                placement.below.overflow,
            )
        }
        for (placement in listOf(
            actions(hasChapters = true).timelineActions(
                480.dp,
                isPortrait = true,
            ),
            actions(hasChapters = true).timelineActions(
                288.dp,
                isPortrait = false,
            ),
        )) {
            assertEquals(
                speedAndRotation,
                placement.above,
            )
            assertFalse(placement.below.before.any { it in speedAndRotation })
        }
    }

    @Test
    fun aboveSeekbarAssignmentsStaySavedAndGoToMoreWhileHidden() {
        val layout = BottomControlsLayout.Default.assign(
            BottomControlSlot(
                BottomControlsArea.ABOVE_SEEKBAR,
                3,
            ),
            BottomControlAction.ROTATION,
        )
        fun actions(seekbarLayout: SeekbarLayout) = PlayerBottomControlActions(
            layout,
            isPipSupported = true,
            hasChapters = true,
            isTv = false,
            seekbarLayout = seekbarLayout,
        )
        val above = actions(SeekbarLayout.TIME_ABOVE)
        assertEquals(
            listOf(BottomControlAction.ROTATION),
            above.aboveSeekbar,
        )
        assertFalse(BottomControlAction.CHAPTERS in above.shortcuts)
        assertFalse(BottomControlAction.CHAPTERS in above.moreActions(4))
        assertFalse(BottomControlAction.ROTATION in above.moreActions(4))

        val sides = actions(SeekbarLayout.TIME_ON_SIDES)
        assertEquals(
            emptyList<BottomControlAction>(),
            sides.aboveSeekbar,
        )
        assertEquals(
            listOf(BottomControlAction.ROTATION),
            sides.moreActions(4),
        )
        assertFalse(BottomControlAction.ROTATION in sides.shortcuts)
        assertEquals(
            above.aboveSeekbar,
            actions(SeekbarLayout.TIME_ABOVE).aboveSeekbar,
        )
    }

    @Test
    fun fillingTheSecondShortcutReusesTheSavedEmptySlot() {
        val decoder = BottomControlAction.DECODER
        val layout = BottomControlsLayout.Default.copy(
            shortcuts = listOf(decoder) + List(5) { null },
        )
        fun shortcuts(current: BottomControlsLayout) = PlayerBottomControlActions(
            layout = current,
            isPipSupported = true,
            hasChapters = false,
            isTv = false,
        ).shortcutEditorSlots(emptyList())

        val secondSlot = shortcuts(layout)[1].slot
        val edited = BottomControlsEdit.Assign(
            orientation = BottomControlsOrientation.PORTRAIT,
            slot = secondSlot,
            action = decoder,
            allowDuplicates = true,
        ).applyTo(layout)

        assertEquals(
            listOf(
                decoder,
                decoder,
                null,
                null,
                null,
            ),
            shortcuts(edited).map { it.action },
        )
    }

    @Test
    fun removingAnOverflowShortcutClearsOnlyItsOwnCopy() {
        val stock = BottomControlsLayout.Default
        val layout = stock.copy(
            title = listOf(BottomControlAction.ZOOM) + stock.title.drop(1),
        )
        fun actions(current: BottomControlsLayout) = PlayerBottomControlActions(
            current,
            isPipSupported = true,
            hasChapters = false,
            isTv = false,
        )
        val before = actions(layout)
        val timeline = before.timelineActions(
            width = 344.dp,
            isPortrait = true,
        )
        val slots = before.shortcutEditorSlots(timeline.overflowSlots)
        assertEquals(
            before.shortcutActions(timeline.below.overflow),
            slots.mapNotNull { it.action },
        )
        val zoom = slots.single { it.action == BottomControlAction.ZOOM }
        val edit = BottomControlsEdit.Assign(
            orientation = BottomControlsOrientation.LANDSCAPE,
            slot = zoom.slot,
            action = null,
            automaticShortcut = zoom.action,
            automaticShortcutSource = zoom.automaticSource,
            allowDuplicates = true,
        )
        val removed = edit.applyTo(layout)
        assertEquals(
            BottomControlAction.ZOOM,
            removed.title.first(),
        )
        assertEquals(
            null,
            removed.afterPlayback.first(),
        )
        val after = actions(removed)
        assertFalse(
            BottomControlAction.ZOOM in after.shortcutActions(
                after.timelineActions(
                    width = 344.dp,
                    isPortrait = true,
                ).below.overflow,
            ),
        )
        assertFalse(BottomControlAction.ZOOM in after.moreActions(4))
    }

    @Test
    fun bottomEdgePositionsPackUtilitiesOppositeTheTransportAndOverflowNarrowly() {
        val stock = BottomControlsLayout.Default
        val allUtilities = (stock.beforePlayback + stock.afterPlayback).filterNotNull()
        val layout = stock.copy(
            playbackControlsPosition = PlaybackControlsPosition.END,
            bottomCenter = listOf(BottomControlAction.AUDIO),
            title = stock.title.map {
                it.takeUnless { action -> action == BottomControlAction.AUDIO }
            },
        )
        val end = PlayerBottomControlActions(
            layout,
            isPipSupported = true,
            hasChapters = true,
            isTv = false,
        )
        val wide = end.timelineActions(
            width = 480.dp,
            isPortrait = false,
        ).below
        assertEquals(
            allUtilities,
            wide.before,
        )
        assertEquals(
            emptyList<BottomControlAction>(),
            wide.after,
        )
        assertEquals(
            listOf(BottomControlAction.AUDIO),
            wide.overflow,
        )

        val narrow = end.timelineActions(
            width = 320.dp,
            isPortrait = false,
        ).below
        assertEquals(
            allUtilities.take(2),
            narrow.before,
        )
        assertEquals(
            allUtilities.drop(2) + BottomControlAction.AUDIO,
            narrow.overflow,
        )

        val startLayout = layout.copy(playbackControlsPosition = PlaybackControlsPosition.START)
        val start = PlayerBottomControlActions(
            startLayout,
            isPipSupported = true,
            hasChapters = true,
            isTv = false,
        )
        assertEquals(
            allUtilities,
            start.timelineActions(
                width = 480.dp,
                isPortrait = false,
            ).below.after,
        )

        val centerLayout = layout.copy(playbackControlsPosition = PlaybackControlsPosition.CENTER)
        val center = PlayerBottomControlActions(
            centerLayout,
            isPipSupported = true,
            hasChapters = true,
            isTv = false,
        )
        for (width in listOf(
            480.dp,
            268.dp,
        )) {
            val centered = center.timelineActions(
                width = width,
                isPortrait = false,
            ).below
            assertEquals(
                allUtilities + BottomControlAction.AUDIO,
                centered.before,
            )
            assertEquals(
                emptyList<BottomControlAction>(),
                centered.after,
            )
            assertEquals(
                emptyList<BottomControlAction>(),
                centered.overflow,
            )
        }
    }

    @Test
    fun emptyEditorSlotDoesNotDisplaceAssignedUtilityWhenPacked() {
        val placement = placeBottomUtilities(
            width = 320.dp,
            playbackPosition = PlaybackControlsPosition.END,
            before = listOf(
                BottomControlAction.LOCK,
                null,
            ),
            after = listOf(
                BottomControlAction.ZOOM,
                BottomControlAction.PIP,
            ),
            bottomCenter = emptyList(),
            isAssigned = { it != null },
        )

        assertEquals(
            listOf(
                BottomControlAction.LOCK,
                BottomControlAction.ZOOM,
            ),
            placement.before,
        )
        assertEquals(
            listOf(
                BottomControlAction.PIP,
                null,
            ),
            placement.overflow,
        )
    }

    @Test
    fun emptyFirstTitleSlotDoesNotPromoteOverflowActions() {
        val actions = PlayerBottomControlActions(
            layout = BottomControlsLayout.Default.copy(
                title = listOf(
                    null,
                    BottomControlAction.AUDIO,
                    BottomControlAction.SUBTITLE,
                ),
            ),
            isPipSupported = true,
            hasChapters = true,
            isTv = false,
        )

        assertEquals(
            emptyList<BottomControlAction>(),
            actions.inlineTitleActions(1),
        )
        assertEquals(
            listOf(
                BottomControlAction.DECODER,
                BottomControlAction.AUDIO,
                BottomControlAction.SUBTITLE,
                BottomControlAction.QUEUE,
            ),
            actions.moreActions(1),
        )
        assertEquals(
            listOf(BottomControlAction.AUDIO),
            actions.inlineTitleActions(2),
        )
    }

    @Test
    fun stockLayoutPlacesQueueInTheTitleAndAdaptsBottomActionsToPictureInPictureSupport() {
        for (supportsPip in listOf(
            true,
            false,
        )) {
            val actions = PlayerBottomControlActions(
                layout = BottomControlsLayout.Default,
                isPipSupported = supportsPip,
                hasChapters = true,
                isTv = false,
            )

            assertEquals(
                BottomControlAction.QUEUE,
                actions.titleSlots[3],
            )
            assertEquals(
                if (supportsPip) BottomControlAction.BACKGROUND_PLAY else BottomControlAction.SPEED,
                actions.beforePlaybackSlots[1],
            )
            assertEquals(
                if (supportsPip) BottomControlAction.PIP else BottomControlAction.BACKGROUND_PLAY,
                actions.afterPlaybackSlots[1],
            )
            assertEquals(
                supportsPip,
                BottomControlAction.SPEED in actions.shortcuts,
            )
            assertEquals(
                emptyList<BottomControlAction>(),
                actions.moreActions(BottomControlsArea.TITLE.slotCount),
            )
        }
    }

    @Test
    fun legacyTitleRemovalsAreAvailableInMoreAndUnsupportedActionsAreOmitted() {
        val layout = BottomControlsLayout()
            .assign(
                BottomControlSlot(
                    BottomControlsArea.TITLE,
                    0,
                ),
                null,
            )
            .assign(
                BottomControlSlot(
                    BottomControlsArea.SHORTCUTS,
                    2,
                ),
                null,
            )
        val actions = PlayerBottomControlActions(
            layout = layout,
            isPipSupported = false,
            hasChapters = false,
            isTv = true,
        )

        assertEquals(
            listOf(BottomControlAction.DECODER),
            actions.moreActions(BottomControlsArea.TITLE.slotCount),
        )
        assertEquals(
            listOf(
                BottomControlAction.LOCK,
                BottomControlAction.BACKGROUND_PLAY,
            ),
            actions.beforePlayback,
        )
        assertFalse(BottomControlAction.BACKGROUND_PLAY in actions.shortcuts)
        assertFalse(BottomControlAction.CHAPTERS in actions.shortcuts)
    }

    @Test
    fun removedControlsFromEveryRowUseTheSameMoreOrder() {
        val orientation = BottomControlsOrientation.LANDSCAPE
        val removedInReverseOrder = listOf(
            BottomControlAction.SHUFFLE,
            BottomControlAction.REPEAT,
            BottomControlAction.BACKGROUND_PLAY,
            BottomControlAction.PIP,
            BottomControlAction.ZOOM,
            BottomControlAction.ROTATION,
            BottomControlAction.SPEED,
            BottomControlAction.CHAPTERS,
            BottomControlAction.QUEUE,
            BottomControlAction.SUBTITLE,
            BottomControlAction.AUDIO,
            BottomControlAction.DECODER,
        )
        val layout = removedInReverseOrder.fold(BottomControlsLayout.Default) { current, action ->
            BottomControlsEdit.Assign(
                orientation = orientation,
                slot = checkNotNull(current.slotOf(action)),
                action = null,
            ).applyTo(current)
        }
        val actions = PlayerBottomControlActions(
            layout = layout,
            isPipSupported = true,
            hasChapters = true,
            isTv = false,
        )

        assertEquals(
            removedInReverseOrder.asReversed(),
            actions.moreActions(4),
        )
        assertEquals(
            emptyList<BottomControlAction>(),
            actions.shortcutActions(emptyList()),
        )
        assertEquals(
            5,
            actions.shortcutEditorSlots(emptyList()).size,
        )
        assertEquals(
            emptyList<BottomControlAction>(),
            actions.shortcutEditorSlots(emptyList()).mapNotNull {
                it.action
            },
        )
    }

    @Test
    fun resolvedActionsFollowTheSavedPlacement() {
        val layout = BottomControlsLayout()
            .assign(
                BottomControlSlot(
                    BottomControlsArea.TITLE,
                    1,
                ),
                BottomControlAction.QUEUE,
            )
            .assign(
                BottomControlSlot(
                    BottomControlsArea.BEFORE_PLAYBACK,
                    0,
                ),
                BottomControlAction.SPEED,
            )
        val actions = PlayerBottomControlActions(
            layout = layout,
            isPipSupported = true,
            hasChapters = true,
            isTv = false,
        )

        assertEquals(
            BottomControlAction.QUEUE,
            actions.title[1],
        )
        assertEquals(
            BottomControlAction.SPEED,
            actions.beforePlayback[0],
        )
        assertEquals(
            BottomControlAction.AUDIO,
            actions.afterPlayback[1],
        )
        assertEquals(
            BottomControlAction.LOCK,
            actions.shortcuts[1],
        )
        assertEquals(
            emptyList<BottomControlAction>(),
            actions.moreActions(BottomControlsArea.TITLE.slotCount),
        )
    }

    @Test
    fun explicitBackgroundEditsWinOverTheStockPipFallback() {
        val slot = BottomControlSlot(
            BottomControlsArea.AFTER_PLAYBACK,
            0,
        )
        val movedLayout = BottomControlsLayout().assign(
            slot,
            BottomControlAction.BACKGROUND_PLAY,
        )
        val moved = PlayerBottomControlActions(
            layout = movedLayout,
            isPipSupported = false,
            hasChapters = false,
            isTv = false,
        )
        assertEquals(
            BottomControlAction.BACKGROUND_PLAY,
            moved.afterPlayback[0],
        )
        assertFalse(BottomControlAction.BACKGROUND_PLAY in moved.beforePlayback)

        val removed = PlayerBottomControlActions(
            layout = movedLayout.assign(
                slot,
                null,
            ),
            isPipSupported = false,
            hasChapters = false,
            isTv = false,
        )
        assertEquals(
            listOf(BottomControlAction.BACKGROUND_PLAY),
            removed.moreActions(BottomControlsArea.TITLE.slotCount),
        )
    }
}
