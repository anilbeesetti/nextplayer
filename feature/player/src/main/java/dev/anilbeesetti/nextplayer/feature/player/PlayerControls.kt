package dev.anilbeesetti.nextplayer.feature.player

import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.state.ProgressStateWithTickInterval
import androidx.media3.ui.compose.state.observeState
import dev.anilbeesetti.nextplayer.core.model.BottomControlAction
import dev.anilbeesetti.nextplayer.core.model.BottomControlsOrientation
import dev.anilbeesetti.nextplayer.core.model.ControlButtonsPosition
import dev.anilbeesetti.nextplayer.core.model.PlaybackControlsPosition
import dev.anilbeesetti.nextplayer.core.model.PlayerPreferences
import dev.anilbeesetti.nextplayer.core.model.SeekbarStyle
import dev.anilbeesetti.nextplayer.core.ui.components.AboveSeekbarControlSize
import dev.anilbeesetti.nextplayer.core.ui.components.currentBottomControlsOrientation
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
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.BottomPlayPauseSize
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.BottomTransportRow
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.BottomTransportSpacing
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.BottomTransportWidth
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.ControlsBottomView
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.ControlsMiddleView
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.ControlsTopView
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.PlayerBottomControlActions
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.PlayerShortcutRow
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.bottomControlsAvailableWidth

@OptIn(UnstableApi::class)
@Composable
internal fun PlayerControls(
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
    showPlayPause: Boolean,
    onShowOverlay: (OverlayView) -> Unit,
    onBackClick: () -> Unit,
    onToggleTimeDisplay: (atEnd: Boolean) -> Unit,
    bottomControlActions: PlayerBottomControlActions,
    controlButton: @Composable (BottomControlAction, Modifier) -> Unit,
    modifier: Modifier = Modifier,
    middleControlsModifier: Modifier = Modifier,
    dynamicRangeLabelRes: Int? = null,
    resumePrompt: @Composable (() -> Unit)? = null,
    outputIcon: ImageVector? = null,
    orientation: BottomControlsOrientation = currentBottomControlsOrientation(),
    seekbarStyle: SeekbarStyle? = null,
) {
    val wavingSeekbar = if (seekbarStyle == SeekbarStyle.WAVY && player != null) {
        produceState(
            player.isPlaying,
            player,
        ) {
            value = player.isPlaying
            player.observeState(Player.EVENT_IS_PLAYING_CHANGED) { value = player.isPlaying }
                .observe()
        }.value
    } else {
        false
    }
    val utilityButton: @Composable (BottomControlAction) -> Unit = {
        controlButton(
            it,
            Modifier,
        )
    }
    val playbackControlsPosition = bottomControlActions.playbackControlsPosition
    val transportAtBottom = playbackControlsPosition != PlaybackControlsPosition.CENTER
    val controlButtonsAlignment = when (playerPreferences.controlButtonsPosition) {
        ControlButtonsPosition.LEFT -> Alignment.Start
        ControlButtonsPosition.RIGHT -> Alignment.End
    }
    val showBottomTransport = !videoZoomAndContentScaleState.isZooming &&
        !videoZoomAndContentScaleState.showContentScaleIndicator
    if (transportAtBottom && seekGestureState.isSeeking) {
        DisposableEffect(controlsVisibilityState) {
            controlsVisibilityState.setAutoHidePaused(paused = true)
            onDispose { controlsVisibilityState.setAutoHidePaused(paused = false) }
        }
    }
    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        val timeline = bottomControlActions.timelineActions(
            width = bottomControlsAvailableWidth(maxWidth),
            isPortrait = orientation == BottomControlsOrientation.PORTRAIT,
            fontScale = LocalDensity.current.fontScale,
        )
        val utilities = timeline.below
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
                        bottomTitleActions = bottomControlActions.inlineTitleActions(
                            inlineActionCount + 1,
                        ),
                        bottomActionButton = utilityButton,
                        onDecoderClick = { onShowOverlay(OverlayView.DECODER_SELECTOR) },
                        onAudioClick = { onShowOverlay(OverlayView.AUDIO_SELECTOR) },
                        onSubtitleClick = { onShowOverlay(OverlayView.SUBTITLE_SELECTOR) },
                        onPlaylistClick = { onShowOverlay(OverlayView.PLAYLIST) },
                        onMoreClick = { onShowOverlay(OverlayView.MORE_OPTIONS) },
                        onBackClick = onBackClick,
                        outputIcon = outputIcon ?: Icons.Rounded.Cast,
                        onOutputClick = outputIcon?.let { { onShowOverlay(OverlayView.OUTPUT) } },
                    )
                    PlayerShortcutRow(
                        controlsAlignment = controlButtonsAlignment,
                        actions = bottomControlActions.shortcutActions(utilities.overflow),
                        actionButton = utilityButton,
                    )
                }
            }
            Spacer(modifier = Modifier.weight(weight = 1f))
            ControlsBottomView(
                progressState = progressState,
                resumePrompt = resumePrompt,
                controlsVisible = controlsVisibilityState.controlsVisible &&
                    !controlsVisibilityState.controlsLocked,
                chaptersState = chaptersState,
                onChaptersClick = { onShowOverlay(OverlayView.CHAPTERS) },
                bottomTransport = {
                    BottomTransportRow(
                        utilities = utilities,
                        playbackPosition = playbackControlsPosition,
                        slotContent = utilityButton,
                        transport = if (transportAtBottom && showBottomTransport) {
                            { transportModifier ->
                                ControlsMiddleView(
                                    player = player,
                                    modifier = transportModifier.then(middleControlsModifier),
                                    buttonSpacing = BottomTransportSpacing,
                                    playPauseSize = BottomPlayPauseSize,
                                )
                            }
                        } else {
                            null
                        },
                    )
                },
                showRemainingTime = playerPreferences.showRemainingTime,
                seekbarLayout = bottomControlActions.seekbarLayout,
                seekbarStyle = seekbarStyle,
                wavingSeekbar = wavingSeekbar,
                aboveSeekbarActions = if (timeline.above.isNotEmpty()) {
                    {
                        timeline.above.forEach {
                            controlButton(
                                it,
                                Modifier.size(AboveSeekbarControlSize),
                            )
                        }
                    }
                } else {
                    null
                },
                onToggleTimeDisplay = { onToggleTimeDisplay(false) },
                showRemainingTimeAtEnd = playerPreferences.showRemainingTimeAtEnd,
                onToggleDurationDisplay = { onToggleTimeDisplay(true) },
                onSeek = seekGestureState::onSeek,
                onSeekEnd = seekGestureState::onSeekEnd,
            )
        }
        if (!transportAtBottom && showBottomTransport &&
            controlsVisibilityState.controlsVisible && !controlsVisibilityState.controlsLocked
        ) {
            ControlsMiddleView(
                player = player,
                modifier = Modifier.width(BottomTransportWidth).then(middleControlsModifier),
                buttonSpacing = BottomTransportSpacing,
                playPauseSize = BottomPlayPauseSize,
                showPlayPause = showPlayPause,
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
        }
    }
}
