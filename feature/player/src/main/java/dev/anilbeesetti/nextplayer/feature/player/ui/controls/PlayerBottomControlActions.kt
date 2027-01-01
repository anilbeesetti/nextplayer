package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import dev.anilbeesetti.nextplayer.core.model.BottomControlAction
import dev.anilbeesetti.nextplayer.core.model.BottomControlSlot
import dev.anilbeesetti.nextplayer.core.model.BottomControlsArea
import dev.anilbeesetti.nextplayer.core.model.BottomControlsLayout
import dev.anilbeesetti.nextplayer.core.model.MaximumCenteredBottomSlots
import dev.anilbeesetti.nextplayer.core.model.MaximumShortcutSlots
import dev.anilbeesetti.nextplayer.core.model.MinimumCenteredBottomSlots
import dev.anilbeesetti.nextplayer.core.model.MinimumShortcutSlots
import dev.anilbeesetti.nextplayer.core.model.PlaybackControlsPosition
import dev.anilbeesetti.nextplayer.core.model.SeekbarLayout
import dev.anilbeesetti.nextplayer.core.model.withPictureInPictureFallback
import dev.anilbeesetti.nextplayer.core.ui.components.AboveSeekbarControlSize
import dev.anilbeesetti.nextplayer.core.ui.components.bottomControlPainter
import dev.anilbeesetti.nextplayer.core.ui.components.labelRes
import dev.anilbeesetti.nextplayer.feature.player.buttons.DecoderButton
import dev.anilbeesetti.nextplayer.feature.player.buttons.LoopButton
import dev.anilbeesetti.nextplayer.feature.player.buttons.PlayPauseButton
import dev.anilbeesetti.nextplayer.feature.player.buttons.PlaybackSpeedButton
import dev.anilbeesetti.nextplayer.feature.player.buttons.RotateButton
import dev.anilbeesetti.nextplayer.feature.player.buttons.ShuffleButton
import dev.anilbeesetti.nextplayer.feature.player.extensions.drawableRes
import dev.anilbeesetti.nextplayer.feature.player.model.DecoderMode
import dev.anilbeesetti.nextplayer.feature.player.state.ControlsVisibilityState
import dev.anilbeesetti.nextplayer.feature.player.state.VideoZoomAndContentScaleState
import dev.anilbeesetti.nextplayer.feature.player.ui.OverlayView

private val PlayerMoreActionOrder = listOf(
    BottomControlAction.DECODER,
    BottomControlAction.AUDIO,
    BottomControlAction.SUBTITLE,
    BottomControlAction.QUEUE,
    BottomControlAction.CHAPTERS,
    BottomControlAction.SPEED,
    BottomControlAction.ROTATION,
    BottomControlAction.ZOOM,
    BottomControlAction.PIP,
    BottomControlAction.BACKGROUND_PLAY,
    BottomControlAction.REPEAT,
    BottomControlAction.SHUFFLE,
    BottomControlAction.LOCK,
    BottomControlAction.PLAY_PAUSE,
)

internal fun <T> orderPlayerMoreActions(
    actions: List<T>,
    control: (T) -> BottomControlAction,
): List<T> = actions.sortedBy { PlayerMoreActionOrder.indexOf(control(it)) }

internal data class ShortcutEditorSlot(
    val slot: BottomControlSlot,
    val action: BottomControlAction?,
    val automaticSource: BottomControlSlot? = null,
)

internal data class PlayerTimelineActions(
    val above: List<BottomControlAction>,
    val below: BottomUtilityPlacement<BottomControlAction>,
    val movedFromAbove: List<BottomControlSlot>,
    val overflowSlots: List<BottomControlSlot>,
)

internal class PlayerBottomControlActions(
    layout: BottomControlsLayout,
    isPipSupported: Boolean,
    hasChapters: Boolean,
    isTv: Boolean,
    val seekbarLayout: SeekbarLayout = SeekbarLayout.TIME_ON_SIDES,
) {
    val timeAboveSeekbar = seekbarLayout == SeekbarLayout.TIME_ABOVE
    private val available = PlayerMoreActionOrder.filter {
        when (it) {
            BottomControlAction.PIP -> isPipSupported
            BottomControlAction.CHAPTERS -> hasChapters && !timeAboveSeekbar
            BottomControlAction.ROTATION -> !isTv
            else -> true
        }
    }

    private val resolvedLayout = layout.withPictureInPictureFallback(isPipSupported)
    private val lockSlot = resolvedLayout.slotOf(BottomControlAction.LOCK)
    private val storedByArea = BottomControlsArea.entries.associateWith(resolvedLayout::slots)
    val playbackControlsPosition = resolvedLayout.playbackControlsPosition
    private val byArea = storedByArea.mapValues { (area, slots) ->
        slots.mapIndexed { index, action ->
            val isLockSlot = lockSlot?.area == area && lockSlot.index == index
            action?.takeIf {
                (area != BottomControlsArea.ABOVE_SEEKBAR || timeAboveSeekbar) &&
                    it in available &&
                    (it != BottomControlAction.LOCK || isLockSlot)
            }
        }
    }
    private val assigned = byArea.values.flatten().filterNotNull().toSet()

    val titleSlots = byArea.getValue(BottomControlsArea.TITLE)
    val beforePlaybackSlots = byArea.getValue(BottomControlsArea.BEFORE_PLAYBACK)
    val afterPlaybackSlots = byArea.getValue(BottomControlsArea.AFTER_PLAYBACK)
    val title = titleSlots.filterNotNull()
    val shortcuts = byArea.getValue(BottomControlsArea.SHORTCUTS).filterNotNull()
    val beforePlayback = beforePlaybackSlots.filterNotNull()
    val afterPlayback = afterPlaybackSlots.filterNotNull()
    val aboveSeekbar = byArea.getValue(BottomControlsArea.ABOVE_SEEKBAR).filterNotNull()

    fun timelineActions(
        width: Dp,
        isPortrait: Boolean,
        fontScale: Float = 1f,
    ): PlayerTimelineActions {
        // Leave space for the combined time pill and a readable chapter title.
        val minimumPillsWidth = 280.dp * fontScale.coerceAtLeast(1f)
        val aboveSlots = slotsIn(BottomControlsArea.ABOVE_SEEKBAR)
        val adaptiveSlots = aboveSlots.filter {
            resolvedLayout.isAdaptiveAboveSeekbarSlot(it.index)
        }
        val aboveCount = aboveSlots.count { actionIn(it) != null || it in adaptiveSlots }
        val aboveActionsWidth = (AboveSeekbarControlSize + 4.dp) * aboveCount + 4.dp
        val moved = if (isPortrait && timeAboveSeekbar &&
            playbackControlsPosition == PlaybackControlsPosition.CENTER &&
            width < minimumPillsWidth + aboveActionsWidth
        ) {
            adaptiveSlots
        } else {
            emptyList()
        }
        val utilitySlots = placeBottomUtilities(
            width = width,
            playbackPosition = playbackControlsPosition,
            before = occupiedSlots(BottomControlsArea.BEFORE_PLAYBACK) + moved.filter(::isOccupied),
            after = occupiedSlots(BottomControlsArea.AFTER_PLAYBACK),
            bottomCenter = occupiedSlots(BottomControlsArea.BOTTOM_CENTER),
        )
        return PlayerTimelineActions(
            above = aboveSlots.filterNot { it in moved }.mapNotNull(::actionIn),
            below = BottomUtilityPlacement(
                before = utilitySlots.before.mapNotNull(::actionIn),
                after = utilitySlots.after.mapNotNull(::actionIn),
                overflow = utilitySlots.overflow.mapNotNull(::actionIn),
            ),
            movedFromAbove = moved,
            overflowSlots = utilitySlots.overflow,
        )
    }

    fun centeredBottomEditorSlots(
        movedFromAbove: List<BottomControlSlot>,
    ): List<BottomControlSlot> {
        val bottomSlots = slotsIn(BottomControlsArea.BEFORE_PLAYBACK) + movedFromAbove +
            slotsIn(BottomControlsArea.AFTER_PLAYBACK) + slotsIn(BottomControlsArea.BOTTOM_CENTER)
        fun isAssigned(slot: BottomControlSlot) = byArea.getValue(slot.area)[slot.index] != null
        val availableSlots = bottomSlots.filter {
            isAssigned(it) || storedByArea.getValue(it.area)[it.index] == null
        }
        val slotCount = maxOf(
            availableSlots.indexOfLast(::isAssigned) + 1,
            resolvedLayout.centeredBottomSlotCount,
        ).coerceIn(
            MinimumCenteredBottomSlots,
            MaximumCenteredBottomSlots,
        )
        // Keep gaps in their slot order and reserve room for every assigned button.
        var emptySlots = slotCount - availableSlots.count(::isAssigned)
        return availableSlots.filter { isAssigned(it) || emptySlots-- > 0 }
    }

    private fun slotsIn(area: BottomControlsArea): List<BottomControlSlot> =
        byArea.getValue(area).indices.map {
            BottomControlSlot(
                area,
                it,
            )
        }

    private fun actionIn(slot: BottomControlSlot) = byArea.getValue(slot.area)[slot.index]

    private fun isOccupied(slot: BottomControlSlot) = actionIn(slot) != null

    private fun occupiedSlots(area: BottomControlsArea) = slotsIn(area).filter(::isOccupied)

    fun shortcutActions(overflow: List<BottomControlAction>): List<BottomControlAction> =
        overflow + shortcuts

    fun shortcutEditorSlots(overflow: List<BottomControlSlot>): List<ShortcutEditorSlot> {
        val area = BottomControlsArea.SHORTCUTS
        val stored = resolvedLayout.shortcuts
        val resolved = byArea.getValue(area)
        val filledCount = overflow.size + shortcuts.size
        val slotCount = maxOf(
            filledCount,
            resolvedLayout.shortcutSlotCount.coerceIn(
                MinimumShortcutSlots,
                MaximumShortcutSlots,
            ),
        )
        var blanks = slotCount - filledCount
        var nextAutomaticIndex = stored.size + blanks
        fun automatic(source: BottomControlSlot) = ShortcutEditorSlot(
            slot = BottomControlSlot(
                area,
                nextAutomaticIndex++,
            ),
            action = actionIn(source),
            automaticSource = source,
        )

        return buildList {
            overflow.mapTo(
                this,
                ::automatic,
            )
            for ((index, action) in stored.dropLastWhile { it == null }.withIndex()) {
                val resolvedAction = resolved[index]
                if (resolvedAction != null) {
                    add(
                        ShortcutEditorSlot(
                            BottomControlSlot(
                                area,
                                index,
                            ),
                            resolvedAction,
                        ),
                    )
                } else if (action == null && blanks > 0) {
                    add(
                        ShortcutEditorSlot(
                            BottomControlSlot(
                                area,
                                index,
                            ),
                            null,
                        ),
                    )
                    blanks--
                }
            }
            repeat(blanks) { index ->
                add(
                    ShortcutEditorSlot(
                        BottomControlSlot(
                            area,
                            stored.size + index,
                        ),
                        null,
                    ),
                )
            }
        }
    }

    fun inlineTitleActions(slotCount: Int): List<BottomControlAction> =
        titleSlots.take(slotCount).filterNotNull()

    fun moreActions(slotCount: Int): List<BottomControlAction> {
        val titleOverflow = titleSlots.drop(slotCount)
        return available.filter {
            it in titleOverflow || (it != BottomControlAction.PLAY_PAUSE && it !in assigned)
        }
    }
}

@OptIn(UnstableApi::class)
internal fun playerControlButtons(
    player: Player?,
    videoDecoderMode: DecoderMode?,
    controlsVisibilityState: ControlsVisibilityState,
    videoZoomAndContentScaleState: VideoZoomAndContentScaleState,
    onPictureInPictureClick: () -> Unit,
    onPlayInBackgroundClick: () -> Unit,
    onShowOverlay: (OverlayView) -> Unit,
    onDismissOverlay: () -> Unit = {},
): @Composable (BottomControlAction, Modifier) -> Unit = { action, modifier ->
    when (action) {
        BottomControlAction.PLAY_PAUSE -> PlayPauseButton(
            modifier = modifier,
            player = player,
            size = BottomUtilityButtonWidth,
        )

        BottomControlAction.DECODER -> DecoderButton(
            modifier = modifier,
            mode = videoDecoderMode,
            onClick = { onShowOverlay(OverlayView.DECODER_SELECTOR) },
        )

        BottomControlAction.AUDIO,
        BottomControlAction.SUBTITLE,
        BottomControlAction.CHAPTERS,
        BottomControlAction.QUEUE,
        -> PlayerActionButton(
            modifier = modifier,
            icon = bottomControlPainter(action),
            label = action.labelRes,
            onClick = {
                onShowOverlay(
                    when (action) {
                        BottomControlAction.AUDIO -> OverlayView.AUDIO_SELECTOR
                        BottomControlAction.SUBTITLE -> OverlayView.SUBTITLE_SELECTOR
                        BottomControlAction.CHAPTERS -> OverlayView.CHAPTERS
                        else -> OverlayView.PLAYLIST
                    },
                )
            },
        )

        BottomControlAction.SPEED -> PlaybackSpeedButton(
            modifier = modifier,
            player = player,
            onClick = { onShowOverlay(OverlayView.PLAYBACK_SPEED) },
            useBottomRowStyle = true,
        )

        BottomControlAction.ROTATION -> RotateButton(
            modifier = modifier,
            useBottomRowStyle = true,
        )

        BottomControlAction.REPEAT -> LoopButton(
            modifier = modifier,
            player = player,
        )

        BottomControlAction.SHUFFLE -> ShuffleButton(
            modifier = modifier,
            player = player,
        )

        BottomControlAction.LOCK -> PlayerActionButton(
            modifier = modifier,
            icon = bottomControlPainter(action),
            label = action.labelRes,
            onClick = {
                onDismissOverlay()
                controlsVisibilityState.showControls()
                controlsVisibilityState.lockControls()
            },
        )

        BottomControlAction.PIP -> PlayerActionButton(
            modifier = modifier,
            icon = bottomControlPainter(action),
            label = action.labelRes,
            onClick = {
                onDismissOverlay()
                onPictureInPictureClick()
            },
        )

        BottomControlAction.BACKGROUND_PLAY -> PlayerActionButton(
            modifier = modifier,
            icon = bottomControlPainter(action),
            label = action.labelRes,
            onClick = {
                onDismissOverlay()
                onPlayInBackgroundClick()
            },
        )

        BottomControlAction.ZOOM -> PlayerActionButton(
            modifier = modifier,
            icon = painterResource(videoZoomAndContentScaleState.videoContentScale.drawableRes()),
            label = action.labelRes,
            onClick = {
                onDismissOverlay()
                controlsVisibilityState.showControls()
                videoZoomAndContentScaleState.switchToNextVideoContentScale()
            },
            onLongClick = { onShowOverlay(OverlayView.VIDEO_CONTENT_SCALE) },
        )
    }
}
