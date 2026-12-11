package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.model.BottomControlAction
import dev.anilbeesetti.nextplayer.core.model.BottomControlSlot
import dev.anilbeesetti.nextplayer.core.model.BottomControlsArea
import dev.anilbeesetti.nextplayer.core.model.BottomControlsEdit
import dev.anilbeesetti.nextplayer.core.model.BottomControlsLayout
import dev.anilbeesetti.nextplayer.core.model.BottomControlsOrientation
import dev.anilbeesetti.nextplayer.core.model.PlaybackControlsPosition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PlayerBottomControlActionsTest {
    @Test
    fun removingAnOverflowShortcutClearsItsSourceAndDoesNotBringItBack() {
        val layout = BottomControlsLayout.Default
        fun actions(current: BottomControlsLayout) = PlayerBottomControlActions(
            current,
            isPipSupported = true,
            hasChapters = false,
            isTv = false,
        )
        val before = actions(layout)
        val overflow = before.utilityPlacement(344.dp).overflow
        val slots = before.shortcutEditorSlots(overflow)
        assertEquals(
            before.shortcutActions(overflow),
            slots.mapNotNull { it.action },
        )
        val zoom = slots.single { it.action == BottomControlAction.ZOOM }
        val edit = BottomControlsEdit.Assign(
            orientation = BottomControlsOrientation.LANDSCAPE,
            slot = zoom.slot,
            action = null,
            automaticShortcut = zoom.action,
        )
        val removed = edit.applyTo(layout)
        assertEquals(
            null,
            removed.slotOf(BottomControlAction.ZOOM),
        )
        val after = actions(removed)
        assertFalse(
            BottomControlAction.ZOOM in
                after.shortcutActions(after.utilityPlacement(344.dp).overflow),
        )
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
        val wide = end.utilityPlacement(480.dp)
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

        val narrow = end.utilityPlacement(320.dp)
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
            start.utilityPlacement(480.dp).after,
        )

        val centerLayout = layout.copy(playbackControlsPosition = PlaybackControlsPosition.CENTER)
        val center = PlayerBottomControlActions(
            centerLayout,
            isPipSupported = true,
            hasChapters = true,
            isTv = false,
        )
        val centerAtEnd = PlayerBottomControlActions(
            centerLayout.copy(alignCenteredUtilitiesToEnd = true),
            isPipSupported = true,
            hasChapters = true,
            isTv = false,
        )
        for (width in listOf(
            480.dp,
            268.dp,
        )) {
            val centered = center.utilityPlacement(width)
            val endAligned = centerAtEnd.utilityPlacement(width)
            assertEquals(
                centered.before,
                endAligned.after,
            )
            assertEquals(
                centered.after,
                endAligned.before,
            )
            assertEquals(
                centered.overflow,
                endAligned.overflow,
            )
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
                BottomControlAction.AUDIO,
                BottomControlAction.SUBTITLE,
                BottomControlAction.DECODER,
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
    fun removalsFollowTheirLastAssignedRow() {
        val titleSlot = BottomControlSlot(
            BottomControlsArea.TITLE,
            0,
        )
        val playbackSlot = BottomControlSlot(
            BottomControlsArea.AFTER_PLAYBACK,
            0,
        )
        val orientation = BottomControlsOrientation.LANDSCAPE
        val swapped = BottomControlsEdit.Assign(
            orientation,
            titleSlot,
            BottomControlAction.ZOOM,
        ).applyTo(BottomControlsLayout.Default)
        val removals = listOf(
            titleSlot,
            playbackSlot,
        ).fold(swapped) { layout, slot ->
            BottomControlsEdit.Assign(
                orientation,
                slot,
                action = null,
            ).applyTo(layout)
        }
        val actions = PlayerBottomControlActions(
            layout = removals,
            isPipSupported = true,
            hasChapters = true,
            isTv = false,
        )

        assertEquals(
            listOf(BottomControlAction.ZOOM),
            actions.moreActions(BottomControlsArea.TITLE.slotCount),
        )
        assertEquals(
            actions.shortcuts + BottomControlAction.DECODER,
            actions.shortcutActions(overflow = emptyList()),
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
            removed.shortcutActions(overflow = emptyList()) - removed.shortcuts.toSet(),
        )
    }
}
