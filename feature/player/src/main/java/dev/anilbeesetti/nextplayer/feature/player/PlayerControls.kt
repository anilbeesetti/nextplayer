package dev.anilbeesetti.nextplayer.feature.player

import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.state.ProgressStateWithTickInterval
import dev.anilbeesetti.nextplayer.core.model.ControlButtonsPosition
import dev.anilbeesetti.nextplayer.core.model.PlayerControlsLayout
import dev.anilbeesetti.nextplayer.core.model.PlayerPreferences
import dev.anilbeesetti.nextplayer.feature.player.extensions.nameRes
import dev.anilbeesetti.nextplayer.feature.player.model.DecoderMode
import dev.anilbeesetti.nextplayer.feature.player.state.ChaptersState
import dev.anilbeesetti.nextplayer.feature.player.state.ControlsVisibilityState
import dev.anilbeesetti.nextplayer.feature.player.state.SeekGestureState
import dev.anilbeesetti.nextplayer.feature.player.state.VideoZoomAndContentScaleState
import dev.anilbeesetti.nextplayer.feature.player.state.seekAmountFormatted
import dev.anilbeesetti.nextplayer.feature.player.state.seekToPositionFormated
import dev.anilbeesetti.nextplayer.feature.player.ui.InfoView
import dev.anilbeesetti.nextplayer.feature.player.ui.OverlayView
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.ControlsBottomView
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.ControlsMiddleView
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.ControlsTopView
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.PlayerShortcutRow

@OptIn(UnstableApi::class)
@Composable
fun PlayerControls(
    player: Player?,
    title: String,
    playerPreferences: PlayerPreferences,
    videoDecoderMode: DecoderMode?,
    inlineActionCount: Int,
    controlsVisibilityState: ControlsVisibilityState,
    seekGestureState: SeekGestureState,
    videoZoomAndContentScaleState: VideoZoomAndContentScaleState,
    progressState: ProgressStateWithTickInterval,
    chaptersState: ChaptersState,
    isPipSupported: Boolean,
    showPlayPause: Boolean,
    onShowOverlay: (OverlayView) -> Unit,
    onBackClick: () -> Unit,
    onPlayInBackgroundClick: () -> Unit,
    onToggleTimeDisplay: () -> Unit,
    onPictureInPictureClick: () -> Unit,
    modifier: Modifier = Modifier,
    middleControlsModifier: Modifier = Modifier,
    dynamicRangeLabelRes: Int? = null,
    resumePrompt: @Composable (() -> Unit)? = null,
) {
    val useBottomControls = playerPreferences.controlsLayout == PlayerControlsLayout.BOTTOM
    val controlButtonsAlignment = when (playerPreferences.controlButtonsPosition) {
        ControlButtonsPosition.LEFT -> Alignment.Start
        ControlButtonsPosition.RIGHT -> Alignment.End
    }
    val transportVisible = seekGestureState.seekAmount == null &&
        !videoZoomAndContentScaleState.isZooming &&
        !videoZoomAndContentScaleState.showContentScaleIndicator
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column {
            AnimatedVisibility(
                visible = controlsVisibilityState.controlsVisible,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Column {
                    ControlsTopView(
                        title = title,
                        dynamicRangeLabelRes = dynamicRangeLabelRes,
                        videoDecoderMode = videoDecoderMode,
                        inlineActionCount = inlineActionCount,
                        controlsLayout = playerPreferences.controlsLayout,
                        onDecoderClick = { onShowOverlay(OverlayView.DECODER_SELECTOR) },
                        onAudioClick = { onShowOverlay(OverlayView.AUDIO_SELECTOR) },
                        onSubtitleClick = { onShowOverlay(OverlayView.SUBTITLE_SELECTOR) },
                        onPlaylistClick = { onShowOverlay(OverlayView.PLAYLIST) },
                        onMoreClick = { onShowOverlay(OverlayView.MORE_OPTIONS) },
                        onBackClick = onBackClick,
                    )
                    if (useBottomControls) {
                        PlayerShortcutRow(
                            player = player,
                            controlsAlignment = controlButtonsAlignment,
                            onPlaybackSpeedClick = { onShowOverlay(OverlayView.PLAYBACK_SPEED) },
                            onPlayInBackgroundClick = onPlayInBackgroundClick.takeIf {
                                isPipSupported
                            },
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.weight(weight = 1f))
            ControlsBottomView(
                player = player,
                progressState = progressState,
                resumePrompt = resumePrompt,
                controlsVisible = controlsVisibilityState.controlsVisible &&
                    !controlsVisibilityState.controlsLocked,
                chaptersState = chaptersState,
                onChaptersClick = { onShowOverlay(OverlayView.CHAPTERS) },
                controlsAlignment = controlButtonsAlignment,
                bottomTransport = if (useBottomControls) {
                    { transportModifier ->
                        if (transportVisible) {
                            ControlsMiddleView(
                                player = player,
                                modifier = transportModifier.then(middleControlsModifier),
                                buttonSpacing = 16.dp,
                            )
                        } else {
                            Spacer(transportModifier.height(64.dp))
                        }
                    }
                } else {
                    null
                },
                videoContentScale = videoZoomAndContentScaleState.videoContentScale,
                isPipSupported = isPipSupported,
                showRemainingTime = playerPreferences.showRemainingTime,
                onToggleTimeDisplay = onToggleTimeDisplay,
                onSeek = seekGestureState::onSeek,
                onSeekEnd = seekGestureState::onSeekEnd,
                onPlaybackSpeedClick = { onShowOverlay(OverlayView.PLAYBACK_SPEED) },
                onPlayInBackgroundClick = onPlayInBackgroundClick,
                onLockControlsClick = {
                    controlsVisibilityState.showControls()
                    controlsVisibilityState.lockControls()
                },
                onVideoContentScaleClick = {
                    controlsVisibilityState.showControls()
                    videoZoomAndContentScaleState.switchToNextVideoContentScale()
                },
                onVideoContentScaleLongClick = {
                    onShowOverlay(OverlayView.VIDEO_CONTENT_SCALE)
                },
                onPictureInPictureClick = onPictureInPictureClick,
                onQueueClick = { onShowOverlay(OverlayView.PLAYLIST) },
            )
        }
        when {
            seekGestureState.seekAmount != null -> InfoView(
                info =
                    "${seekGestureState.seekAmountFormatted}\n" +
                        "[${seekGestureState.seekToPositionFormated}]",
            )

            videoZoomAndContentScaleState.isZooming -> InfoView(
                info = "${(videoZoomAndContentScaleState.zoom * 100).toInt()}%",
            )

            videoZoomAndContentScaleState.showContentScaleIndicator -> InfoView(
                info = stringResource(videoZoomAndContentScaleState.videoContentScale.nameRes()),
            )

            controlsVisibilityState.controlsVisible && !useBottomControls -> ControlsMiddleView(
                player = player,
                modifier = middleControlsModifier,
                showPlayPause = showPlayPause,
            )
        }
    }
}
