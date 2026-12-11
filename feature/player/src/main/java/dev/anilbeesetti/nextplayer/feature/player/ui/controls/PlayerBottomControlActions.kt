package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import dev.anilbeesetti.nextplayer.core.model.BottomControlAction
import dev.anilbeesetti.nextplayer.core.model.BottomControlsArea
import dev.anilbeesetti.nextplayer.core.model.BottomControlsLayout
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

internal class PlayerBottomControlActions(
    layout: BottomControlsLayout,
    isPipSupported: Boolean,
    hasChapters: Boolean,
    isTv: Boolean,
) {
    private val available = BottomControlAction.entries.filter {
        when (it) {
            BottomControlAction.PIP -> isPipSupported
            BottomControlAction.CHAPTERS -> hasChapters
            BottomControlAction.ROTATION -> !isTv
            else -> true
        }
    }

    // Only the stock placements share a fallback. Custom layouts choose Background play directly.
    private val pipFallsBackToBackgroundPlay = !isPipSupported &&
        layout.slotOf(BottomControlAction.PIP) == DefaultPipSlot &&
        layout.slotOf(BottomControlAction.BACKGROUND_PLAY) == DefaultBackgroundPlaySlot

    private val assigned = mutableSetOf<BottomControlAction>()
    private val byArea = BottomControlsArea.entries.associateWith { area ->
        layout.slots(area).map { action ->
            val availableAction = when {
                action == BottomControlAction.PIP && pipFallsBackToBackgroundPlay ->
                    BottomControlAction.BACKGROUND_PLAY

                action == BottomControlAction.BACKGROUND_PLAY && pipFallsBackToBackgroundPlay ->
                    null

                else -> action
            }
            availableAction?.takeIf { it in available && assigned.add(it) }
        }
    }

    val titleSlots = byArea.getValue(BottomControlsArea.TITLE)
    val beforePlaybackSlots = byArea.getValue(BottomControlsArea.BEFORE_PLAYBACK)
    val afterPlaybackSlots = byArea.getValue(BottomControlsArea.AFTER_PLAYBACK)
    val title = titleSlots.filterNotNull()
    val shortcuts = byArea.getValue(BottomControlsArea.SHORTCUTS).filterNotNull()
    val beforePlayback = beforePlaybackSlots.filterNotNull()
    val afterPlayback = afterPlaybackSlots.filterNotNull()
    val unassigned = available.filterNot { it in assigned }
}

private val DefaultPipSlot = BottomControlsLayout().slotOf(BottomControlAction.PIP)
private val DefaultBackgroundPlaySlot =
    BottomControlsLayout().slotOf(BottomControlAction.BACKGROUND_PLAY)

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
): @Composable (BottomControlAction) -> Unit = { action ->
    when (action) {
        BottomControlAction.DECODER -> DecoderButton(
            mode = videoDecoderMode,
            onClick = { onShowOverlay(OverlayView.DECODER_SELECTOR) },
        )

        BottomControlAction.AUDIO,
        BottomControlAction.SUBTITLE,
        BottomControlAction.CHAPTERS,
        BottomControlAction.QUEUE,
        -> PlayerActionButton(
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
            player = player,
            onClick = { onShowOverlay(OverlayView.PLAYBACK_SPEED) },
            useBottomRowStyle = true,
        )

        BottomControlAction.ROTATION -> RotateButton(useBottomRowStyle = true)

        BottomControlAction.REPEAT -> LoopButton(player = player)

        BottomControlAction.SHUFFLE -> ShuffleButton(player = player)

        BottomControlAction.LOCK -> PlayerActionButton(
            icon = bottomControlPainter(action),
            label = action.labelRes,
            onClick = {
                onDismissOverlay()
                controlsVisibilityState.showControls()
                controlsVisibilityState.lockControls()
            },
        )

        BottomControlAction.PIP -> PlayerActionButton(
            icon = bottomControlPainter(action),
            label = action.labelRes,
            onClick = {
                onDismissOverlay()
                onPictureInPictureClick()
            },
        )

        BottomControlAction.BACKGROUND_PLAY -> PlayerActionButton(
            icon = bottomControlPainter(action),
            label = action.labelRes,
            onClick = {
                onDismissOverlay()
                onPlayInBackgroundClick()
            },
        )

        BottomControlAction.ZOOM -> PlayerActionButton(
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
