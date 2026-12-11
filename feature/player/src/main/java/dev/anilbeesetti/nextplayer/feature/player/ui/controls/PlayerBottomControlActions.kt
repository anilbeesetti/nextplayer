package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import dev.anilbeesetti.nextplayer.core.model.BottomControlAction
import dev.anilbeesetti.nextplayer.core.model.BottomControlSlot
import dev.anilbeesetti.nextplayer.core.model.BottomControlsArea
import dev.anilbeesetti.nextplayer.core.model.BottomControlsLayout
import dev.anilbeesetti.nextplayer.core.model.MaximumShortcutSlots
import dev.anilbeesetti.nextplayer.core.model.MinimumShortcutSlots
import dev.anilbeesetti.nextplayer.core.model.SeekbarLayout
import dev.anilbeesetti.nextplayer.core.model.withPictureInPictureFallback
import dev.anilbeesetti.nextplayer.core.ui.components.bottomControlPainter
import dev.anilbeesetti.nextplayer.core.ui.components.labelRes
import dev.anilbeesetti.nextplayer.feature.player.buttons.DecoderButton
import dev.anilbeesetti.nextplayer.feature.player.buttons.LoopButton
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
)

internal fun <T> orderPlayerMoreActions(
    actions: List<T>,
    control: (T) -> BottomControlAction,
): List<T> = actions.sortedBy { PlayerMoreActionOrder.indexOf(control(it)) }

internal data class ShortcutEditorSlot(
    val slot: BottomControlSlot,
    val action: BottomControlAction?,
    val isAutomatic: Boolean = false,
)

internal class PlayerBottomControlActions(
    layout: BottomControlsLayout,
    isPipSupported: Boolean,
    hasChapters: Boolean,
    isTv: Boolean,
    seekbarLayout: SeekbarLayout = SeekbarLayout.TIME_ON_SIDES,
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

    private val assigned = mutableSetOf<BottomControlAction>()
    private val resolvedLayout = layout.withPictureInPictureFallback(isPipSupported)
    val playbackControlsPosition = resolvedLayout.playbackControlsPosition
    private val byArea = BottomControlsArea.entries.associateWith { area ->
        resolvedLayout.slots(area).map { action ->
            action?.takeIf {
                (area != BottomControlsArea.ABOVE_SEEKBAR || timeAboveSeekbar) &&
                    it in available && assigned.add(it)
            }
        }
    }

    val titleSlots = byArea.getValue(BottomControlsArea.TITLE)
    val beforePlaybackSlots = byArea.getValue(BottomControlsArea.BEFORE_PLAYBACK)
    val afterPlaybackSlots = byArea.getValue(BottomControlsArea.AFTER_PLAYBACK)
    val title = titleSlots.filterNotNull()
    val shortcuts = byArea.getValue(BottomControlsArea.SHORTCUTS).filterNotNull()
    val beforePlayback = beforePlaybackSlots.filterNotNull()
    val afterPlayback = afterPlaybackSlots.filterNotNull()
    val aboveSeekbar = byArea.getValue(BottomControlsArea.ABOVE_SEEKBAR).filterNotNull()

    fun utilityPlacement(width: Dp): BottomUtilityPlacement<BottomControlAction> =
        placeBottomUtilities(
            width = width,
            playbackPosition = playbackControlsPosition,
            before = beforePlayback,
            after = afterPlayback,
            bottomCenter = byArea.getValue(BottomControlsArea.BOTTOM_CENTER).filterNotNull(),
        )

    fun shortcutActions(overflow: List<BottomControlAction>): List<BottomControlAction> =
        overflow + shortcuts

    fun shortcutEditorSlots(overflow: List<BottomControlAction>): List<ShortcutEditorSlot> {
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
        fun automatic(action: BottomControlAction) = ShortcutEditorSlot(
            slot = BottomControlSlot(
                area,
                nextAutomaticIndex++,
            ),
            action = action,
            isAutomatic = true,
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
        return available.filter { it in titleOverflow || it !in assigned }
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
