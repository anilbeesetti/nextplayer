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
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.state.ProgressStateWithTickInterval
import dev.anilbeesetti.nextplayer.core.model.BottomControlAction
import dev.anilbeesetti.nextplayer.core.model.BottomControlsOrientation
import dev.anilbeesetti.nextplayer.core.model.ControlButtonsPosition
import dev.anilbeesetti.nextplayer.core.model.PlayerControlsLayout
import dev.anilbeesetti.nextplayer.core.model.PlayerPreferences
import dev.anilbeesetti.nextplayer.core.ui.R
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
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.BottomUtilityButtonWidth
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.ControlsBottomView
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.ControlsMiddleView
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.ControlsTopView
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.PlayerBottomControlActions
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.PlayerShortcutRow
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.playerControlsInsets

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
    isPipSupported: Boolean,
    showPlayPause: Boolean,
    onShowOverlay: (OverlayView) -> Unit,
    onBackClick: () -> Unit,
    onToggleTimeDisplay: (atEnd: Boolean) -> Unit,
    bottomControlActions: PlayerBottomControlActions,
    utilityButton: @Composable (BottomControlAction) -> Unit,
    modifier: Modifier = Modifier,
    middleControlsModifier: Modifier = Modifier,
    dynamicRangeLabelRes: Int? = null,
    resumePrompt: @Composable (() -> Unit)? = null,
    onEditControls: (() -> Unit)? = null,
    orientation: BottomControlsOrientation = BottomControlsOrientation.LANDSCAPE,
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
    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        val bottomPadding = playerControlsInsets.asPaddingValues()
        val layoutDirection = LocalLayoutDirection.current
        val bottomWidth = maxWidth - bottomPadding.calculateLeftPadding(layoutDirection) -
            bottomPadding.calculateRightPadding(layoutDirection) -
            BottomControlsHorizontalPadding * 2
        val slotsPerSide = BottomActionPlacement.forWidth(bottomWidth).slotsPerSide
        val useLandscapeSlots = orientation == BottomControlsOrientation.LANDSCAPE &&
            onEditControls != null
        val useFixedSlots = useLandscapeSlots && slotsPerSide == 2
        val beforePlayback = if (useFixedSlots) {
            bottomControlActions.beforePlaybackSlots
        } else {
            bottomControlActions.beforePlayback.take(slotsPerSide)
        }
        val afterPlayback = if (useFixedSlots) {
            bottomControlActions.afterPlaybackSlots
        } else {
            bottomControlActions.afterPlayback.takeLast(slotsPerSide)
        }
        val overflow = bottomControlActions.beforePlayback.drop(slotsPerSide) +
            bottomControlActions.afterPlayback.dropLast(slotsPerSide)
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
                        bottomTitleActions = when {
                            !useBottomControls -> null

                            useLandscapeSlots &&
                                inlineActionCount + 1 >= bottomControlActions.titleSlots.size ->
                                bottomControlActions.titleSlots

                            else -> bottomControlActions.title.take(inlineActionCount + 1)
                        },
                        bottomActionButton = utilityButton,
                        onDecoderClick = { onShowOverlay(OverlayView.DECODER_SELECTOR) },
                        onAudioClick = { onShowOverlay(OverlayView.AUDIO_SELECTOR) },
                        onSubtitleClick = { onShowOverlay(OverlayView.SUBTITLE_SELECTOR) },
                        onPlaylistClick = { onShowOverlay(OverlayView.PLAYLIST) },
                        onMoreClick = { onShowOverlay(OverlayView.MORE_OPTIONS) },
                        onBackClick = onBackClick,
                    )
                    if (useBottomControls) {
                        PlayerShortcutRow(
                            controlsAlignment = controlButtonsAlignment,
                            actions = overflow + bottomControlActions.shortcuts,
                            actionButton = utilityButton,
                            onEditControls = onEditControls,
                            editControlsLabel = if (orientation ==
                                BottomControlsOrientation.PORTRAIT
                            ) {
                                R.string.edit_portrait_controls
                            } else {
                                R.string.edit_landscape_controls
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
                            beforePlayback = beforePlayback,
                            afterPlayback = afterPlayback,
                            slotContent = { _, _, action ->
                                if (action == null) {
                                    Spacer(Modifier.size(BottomUtilityButtonWidth))
                                } else {
                                    utilityButton(action)
                                }
                            },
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
