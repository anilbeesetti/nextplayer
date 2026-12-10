package dev.anilbeesetti.nextplayer.feature.player

import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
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
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.BottomActionPlacement
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.BottomControlsHorizontalPadding
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.BottomPlayPauseSize
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.BottomTransportRow
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.BottomTransportSpacing
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.ControlsBottomView
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.ControlsMiddleView
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.ControlsTopView
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.PlayerShortcutRow
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.PlayerUtilityAction
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.PlayerUtilityButton
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.bottomControlsInsets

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
    onToggleTimeDisplay: (atEnd: Boolean) -> Unit,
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
    val showBottomTransport = !videoZoomAndContentScaleState.isZooming &&
        !videoZoomAndContentScaleState.showContentScaleIndicator
    if (useBottomControls && seekGestureState.isSeeking) {
        DisposableEffect(controlsVisibilityState) {
            controlsVisibilityState.setAutoHidePaused(paused = true)
            onDispose { controlsVisibilityState.setAutoHidePaused(paused = false) }
        }
    }
    val utilityButton: @Composable (PlayerUtilityAction) -> Unit = { action ->
        PlayerUtilityButton(
            action = action,
            videoContentScale = videoZoomAndContentScaleState.videoContentScale,
            onClick = {
                when (action) {
                    PlayerUtilityAction.LOCK -> {
                        controlsVisibilityState.showControls()
                        controlsVisibilityState.lockControls()
                    }

                    PlayerUtilityAction.PIP -> onPictureInPictureClick()

                    PlayerUtilityAction.BACKGROUND_PLAY -> onPlayInBackgroundClick()

                    PlayerUtilityAction.ZOOM -> {
                        controlsVisibilityState.showControls()
                        videoZoomAndContentScaleState.switchToNextVideoContentScale()
                    }

                    PlayerUtilityAction.QUEUE -> onShowOverlay(OverlayView.PLAYLIST)
                }
            },
            onZoomLongClick = { onShowOverlay(OverlayView.VIDEO_CONTENT_SCALE) },
        )
    }
    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        val bottomPadding = bottomControlsInsets.asPaddingValues()
        val layoutDirection = LocalLayoutDirection.current
        val bottomWidth = maxWidth - bottomPadding.calculateLeftPadding(layoutDirection) -
            bottomPadding.calculateRightPadding(layoutDirection) -
            BottomControlsHorizontalPadding * 2
        val placement = BottomActionPlacement.forWidth(bottomWidth)
        val secondaryStartAction = if (isPipSupported) {
            PlayerUtilityAction.PIP
        } else {
            PlayerUtilityAction.BACKGROUND_PLAY
        }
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
                            onChaptersClick = if (chaptersState.chapters.isNotEmpty()) {
                                { onShowOverlay(OverlayView.CHAPTERS) }
                            } else {
                                null
                            },
                            leadingActions = {
                                if (!placement.keepOuterActions) {
                                    utilityButton(PlayerUtilityAction.LOCK)
                                    utilityButton(PlayerUtilityAction.QUEUE)
                                }
                                if (!placement.keepInnerActions) {
                                    utilityButton(secondaryStartAction)
                                    utilityButton(PlayerUtilityAction.ZOOM)
                                }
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
                    {
                        BottomTransportRow(
                            placement = placement,
                            secondaryStartAction = secondaryStartAction,
                            utilityButton = utilityButton,
                        ) { transportModifier ->
                            if (showBottomTransport) {
                                ControlsMiddleView(
                                    player = player,
                                    modifier = transportModifier.then(middleControlsModifier),
                                    buttonSpacing = BottomTransportSpacing,
                                    playPauseSize = BottomPlayPauseSize,
                                )
                            } else {
                                Spacer(transportModifier.height(BottomPlayPauseSize))
                            }
                        }
                    }
                } else {
                    null
                },
                utilityButton = utilityButton,
                isPipSupported = isPipSupported,
                showRemainingTime = playerPreferences.showRemainingTime,
                onToggleTimeDisplay = { onToggleTimeDisplay(false) },
                showRemainingTimeAtEnd = playerPreferences.showRemainingTimeAtEnd,
                onToggleDurationDisplay = { onToggleTimeDisplay(true) },
                onSeek = seekGestureState::onSeek,
                onSeekEnd = seekGestureState::onSeekEnd,
                onPlaybackSpeedClick = { onShowOverlay(OverlayView.PLAYBACK_SPEED) },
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
