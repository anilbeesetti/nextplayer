package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import dev.anilbeesetti.nextplayer.core.model.BottomControlAction
import dev.anilbeesetti.nextplayer.core.model.BottomControlSlot
import dev.anilbeesetti.nextplayer.core.model.BottomControlsArea
import dev.anilbeesetti.nextplayer.core.model.BottomControlsLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PlayerBottomControlActionsTest {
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
            ),
            actions.overflowTitleActions(1),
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
                actions.unassigned,
            )
        }
    }

    @Test
    fun removedActionsAreAvailableInMoreAndUnsupportedActionsAreOmitted() {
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
            actions.unassigned,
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
            actions.unassigned,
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
            removed.unassigned,
        )
    }
}
