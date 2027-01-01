package dev.anilbeesetti.nextplayer.feature.player

import android.os.Bundle
import android.view.Display.HdrCapabilities
import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import dev.anilbeesetti.nextplayer.core.common.extensions.supportsScreenRotation
import dev.anilbeesetti.nextplayer.core.model.BottomControlsOrientation
import dev.anilbeesetti.nextplayer.core.model.PlayerControlBackground
import dev.anilbeesetti.nextplayer.core.model.layoutOptions
import dev.anilbeesetti.nextplayer.core.model.resolvePlayerLayout
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.currentBottomControlsOrientation
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.player.model.playbackDynamicRangeLabel
import dev.anilbeesetti.nextplayer.feature.player.state.ControlsVisibilityState
import dev.anilbeesetti.nextplayer.feature.player.state.PlayerOrientationEffect
import dev.anilbeesetti.nextplayer.feature.player.state.rememberBrightnessState
import dev.anilbeesetti.nextplayer.feature.player.state.rememberControlsVisibilityState
import dev.anilbeesetti.nextplayer.feature.player.state.rememberCuesState
import dev.anilbeesetti.nextplayer.feature.player.state.rememberDisplayHdrTypes
import dev.anilbeesetti.nextplayer.feature.player.state.rememberErrorState
import dev.anilbeesetti.nextplayer.feature.player.state.rememberMetadataState
import dev.anilbeesetti.nextplayer.feature.player.state.rememberPictureInPictureState
import dev.anilbeesetti.nextplayer.feature.player.state.rememberSeekGestureState
import dev.anilbeesetti.nextplayer.feature.player.state.rememberSubtitlePositionState
import dev.anilbeesetti.nextplayer.feature.player.state.rememberTapGestureState
import dev.anilbeesetti.nextplayer.feature.player.state.rememberVideoZoomAndContentScaleState
import dev.anilbeesetti.nextplayer.feature.player.state.rememberVolumeAndBrightnessGestureState
import dev.anilbeesetti.nextplayer.feature.player.state.rememberVolumeState
import dev.anilbeesetti.nextplayer.feature.player.ui.OverlayView
import dev.anilbeesetti.nextplayer.feature.player.ui.PlayerErrorDialogs
import dev.anilbeesetti.nextplayer.feature.player.ui.PlayerGestures
import dev.anilbeesetti.nextplayer.feature.player.ui.PlayerVerticalGestureIndicators
import dev.anilbeesetti.nextplayer.feature.player.ui.SubtitleConfiguration
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.PlayerBufferingIndicator
import dev.anilbeesetti.nextplayer.feature.player.ui.preview.rememberPreviewPlayer
import dev.anilbeesetti.nextplayer.feature.player.utils.PlayerApi
import kotlin.time.Duration.Companion.seconds

val LocalControlsVisibilityState = compositionLocalOf<ControlsVisibilityState?> { null }
internal val LocalPlayerControlBackground =
    compositionLocalOf { PlayerControlBackground.TRANSLUCENT_BLACK }
internal val LocalAvoidOverlayDisplayCutout = compositionLocalOf { false }

@OptIn(UnstableApi::class)
@Composable
fun MediaPlayerScreen(
    viewModel: PlayerViewModel,
    player: Player?,
    api: PlayerApi? = null,
    isPlaybackRequestPending: Boolean = false,
    sessionExtras: Bundle = Bundle.EMPTY,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    MediaPlayerContent(
        player = player,
        state = state,
        onAction = viewModel::onAction,
        api = api,
        isPlaybackRequestPending = isPlaybackRequestPending,
        sessionExtras = sessionExtras,
    )
}

@OptIn(UnstableApi::class)
@Composable
internal fun MediaPlayerContent(
    player: Player?,
    state: PlayerUiState,
    onAction: (PlayerAction) -> Unit,
    api: PlayerApi? = null,
    isPlaybackRequestPending: Boolean = false,
    sessionExtras: Bundle = Bundle.EMPTY,
) {
    val playerPreferences = state.playerPreferences
    val context = LocalContext.current
    val orientation = currentBottomControlsOrientation()
    val supportsRotation = remember(context) { context.supportsScreenRotation }
    val layoutOrientation = orientation.takeIf { supportsRotation }
    val activeLayout = remember(
        playerPreferences,
        layoutOrientation,
    ) {
        playerPreferences.resolvePlayerLayout(layoutOrientation)
    }
    val layoutOptions = playerPreferences.layoutOptions(activeLayout.controls)
    val isPreview = LocalInspectionMode.current
    // Layout previews have neither a PlayerActivity nor a live video/audio session.
    val volumeState = if (!isPreview) {
        rememberVolumeState(
            player = player,
            showVolumePanelIfHeadsetIsOn = playerPreferences.showSystemVolumePanel,
        )
    } else {
        null
    }
    // Stopping the activity releases the controller and removes its controls from composition.
    var overlayView by rememberSaveable { mutableStateOf<OverlayView?>(null) }
    var chaptersMediaId by rememberSaveable { mutableStateOf<String?>(null) }
    var editorResumeMediaId by rememberSaveable { mutableStateOf<String?>(null) }
    var editorLayoutOrientation by rememberSaveable {
        mutableStateOf<BottomControlsOrientation?>(null)
    }
    val layoutStudioState = rememberSaveableStateHolder()
    val playerActivity = LocalActivity.current as? PlayerActivity
    SideEffect {
        playerActivity?.isLayoutStudioOpen = overlayView == OverlayView.LAYOUT_STUDIO
    }
    if (player == null) {
        Box(
            modifier = Modifier.fillMaxSize().background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            PlayerBufferingIndicator(visible = isPlaybackRequestPending)
        }
        return
    }
    val displayHdrTypes = rememberDisplayHdrTypes()
    val videoDynamicRange = state.decoderServiceState.videoDynamicRange
        .takeIf { api?.videoVisible != false }
    val supportsCurrentHdr = videoDynamicRange?.isSupportedHdr(displayHdrTypes) == true
    val canToggleHdr = supportsCurrentHdr && state.decoderServiceState.canToggleHdr
    val dynamicRangeLabelRes = videoDynamicRange?.playbackDynamicRangeLabel(
        outputRange = state.decoderServiceState.outputDynamicRange,
        displayHdrTypes = displayHdrTypes,
    )

    val metadataState = rememberMetadataState(player = player)
    LaunchedEffect(metadataState.mediaId) {
        if (overlayView == OverlayView.CHAPTERS &&
            chaptersMediaId != player.currentMediaItem?.mediaId
        ) {
            overlayView = null
        }
    }
    val controlsVisibilityState = rememberControlsVisibilityState(
        player = player,
        hideAfter = playerPreferences.controllerAutoHideTimeout.seconds,
        initiallyVisible = overlayView == null,
        showSystemBarsWithControls = layoutOptions.showSystemBarsWithControls,
        manageSystemBars = overlayView != OverlayView.LAYOUT_STUDIO,
    )
    val tapGestureState = rememberTapGestureState(
        player = player,
        doubleTapGesture = playerPreferences.doubleTapGesture,
        seekIncrementMillis = playerPreferences.seekIncrement.seconds.inWholeMilliseconds,
        useLongPressGesture = playerPreferences.useLongPressControls,
        longPressSpeed = playerPreferences.longPressControlsSpeed,
    )
    val seekGestureState = rememberSeekGestureState(
        player = player,
        sensitivity = playerPreferences.seekSensitivity,
        enableSeekGesture = playerPreferences.useSeekControls,
    )
    val pictureInPictureState = if (!isPreview) {
        rememberPictureInPictureState(
            player = player,
            autoEnter = playerPreferences.autoPip,
        )
    } else {
        null
    }
    val videoZoomAndContentScaleState = rememberVideoZoomAndContentScaleState(
        player = player,
        initialContentScale = api?.videoContentScale ?: playerPreferences.playerVideoZoom,
        enableZoomGesture = playerPreferences.useZoomControls,
        enablePanGesture = playerPreferences.enablePanGesture,
        onContentScaleChanged = { onAction(PlayerAction.UpdateVideoContentScale(it)) },
    )
    val brightnessState = if (!isPreview) rememberBrightnessState() else null
    val volumeAndBrightnessGestureState = if (volumeState != null && brightnessState != null) {
        rememberVolumeAndBrightnessGestureState(
            volumeState = volumeState,
            brightnessState = brightnessState,
            enableVolumeGesture = playerPreferences.enableVolumeSwipeGesture,
            enableBrightnessGesture = playerPreferences.enableBrightnessSwipeGesture,
            volumeGestureSensitivity = playerPreferences.volumeGestureSensitivity,
            brightnessGestureSensitivity = playerPreferences.brightnessGestureSensitivity,
        )
    } else {
        null
    }
    if (!isPreview && overlayView != OverlayView.LAYOUT_STUDIO) {
        PlayerOrientationEffect(
            player = player,
            screenOrientation = playerPreferences.playerScreenOrientation,
            orientationOverride = api?.orientation,
        )
    }
    val errorState = rememberErrorState(player = player)
    val cuesState = rememberCuesState(player = player)
    val subtitlePositionState = rememberSubtitlePositionState(
        savedOffsetY = playerPreferences.subtitleOffsetY,
        onPositionSaved = { onAction(PlayerAction.UpdateSubtitleOffset(it)) },
    )
    val hapticFeedback = LocalHapticFeedback.current
    var wasDraggingSubtitle by remember { mutableStateOf(false) }
    LaunchedEffect(subtitlePositionState.isDragging) {
        if (subtitlePositionState.isDragging) {
            wasDraggingSubtitle = true
            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
            controlsVisibilityState.hideControls()
        } else if (wasDraggingSubtitle) {
            wasDraggingSubtitle = false
            controlsVisibilityState.showControls()
        }
    }

    LaunchedEffect(pictureInPictureState?.isInPictureInPictureMode) {
        if (pictureInPictureState?.isInPictureInPictureMode == true) {
            layoutStudioState.removeState(OverlayView.LAYOUT_STUDIO.name)
            overlayView = null
            chaptersMediaId = null
            editorResumeMediaId = null
            editorLayoutOrientation = null
            controlsVisibilityState.hideControls()
        }
    }
    LaunchedEffect(tapGestureState.isLongPressGestureInAction) {
        if (tapGestureState.isLongPressGestureInAction) controlsVisibilityState.hideControls()
    }
    if (brightnessState != null) {
        LifecycleEventEffect(Lifecycle.Event.ON_START) {
            if (playerPreferences.rememberPlayerBrightness) {
                brightnessState.setBrightness(playerPreferences.playerBrightness)
            }
        }
        LaunchedEffect(brightnessState.currentBrightness) {
            if (playerPreferences.rememberPlayerBrightness) {
                onAction(PlayerAction.UpdatePlayerBrightness(brightnessState.currentBrightness))
            }
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (pictureInPictureState != null) {
            PlayerContentFrame(
                player = player,
                pictureInPictureState = pictureInPictureState,
                videoZoomAndContentScaleState = videoZoomAndContentScaleState,
                videoVisible =
                    api?.videoVisible != false && videoZoomAndContentScaleState.isZoomReady,
                displayAspectRatio = api?.displayAspectRatio,
                cuesState = cuesState,
                subtitlePositionState = subtitlePositionState,
                subtitleConfiguration = SubtitleConfiguration(
                    useSystemCaptionStyle = playerPreferences.useSystemCaptionStyle,
                    showBackground = playerPreferences.subtitleBackground,
                    font = playerPreferences.subtitleFont,
                    textSize = playerPreferences.subtitleTextSize,
                    textBold = playerPreferences.subtitleTextBold,
                    applyEmbeddedStyles = playerPreferences.applyEmbeddedStyles,
                    controlBackground = layoutOptions.controlBackground,
                    controlsVisible = controlsVisibilityState.controlsVisible &&
                        !controlsVisibilityState.controlsLocked,
                ),
            )
            if (volumeAndBrightnessGestureState != null &&
                overlayView != OverlayView.LAYOUT_STUDIO
            ) {
                PlayerGestures(
                    controlsVisibilityState = controlsVisibilityState,
                    tapGestureState = tapGestureState,
                    pictureInPictureState = pictureInPictureState,
                    seekGestureState = seekGestureState,
                    videoZoomAndContentScaleState = videoZoomAndContentScaleState,
                    volumeAndBrightnessGestureState = volumeAndBrightnessGestureState,
                    subtitlePositionState = subtitlePositionState,
                    hasSubtitles = cuesState.currentCues?.cues?.isNotEmpty() == true,
                    canRepositionSubtitles = cuesState.canReposition,
                )
            }
        }
        MediaPlayerControls(
            player = player,
            isPlaybackRequestPending = isPlaybackRequestPending,
            mediaTitle = metadataState.title.orEmpty(),
            overlayView = overlayView,
            layoutStudioState = layoutStudioState,
            onOverlayViewChange = { overlay ->
                val wasInLayoutStudio = overlayView == OverlayView.LAYOUT_STUDIO
                val isInLayoutStudio = overlay == OverlayView.LAYOUT_STUDIO
                val mediaId = player.currentMediaItem?.mediaId
                overlayView = overlay
                chaptersMediaId = mediaId.takeIf { overlay == OverlayView.CHAPTERS }
                when {
                    isInLayoutStudio && !wasInLayoutStudio -> {
                        editorLayoutOrientation = layoutOrientation
                        editorResumeMediaId = mediaId.takeIf { player.playWhenReady }
                        player.pause()
                    }

                    wasInLayoutStudio && !isInLayoutStudio -> {
                        layoutStudioState.removeState(OverlayView.LAYOUT_STUDIO.name)
                        val shouldResume =
                            editorResumeMediaId != null && editorResumeMediaId == mediaId
                        editorResumeMediaId = null
                        editorLayoutOrientation = null
                        if (shouldResume) player.play()
                    }
                }
            },
            state = state,
            onAction = onAction,
            orientation = orientation,
            editorLayoutOrientation = editorLayoutOrientation ?: layoutOrientation,
            activeLayout = activeLayout,
            controlsVisibilityState = controlsVisibilityState,
            tapGestureState = tapGestureState,
            seekGestureState = seekGestureState,
            videoZoomAndContentScaleState = videoZoomAndContentScaleState,
            dpadUpDown = api?.dpadUpDown,
            dynamicRangeLabelRes = dynamicRangeLabelRes,
            onHdrEnabledChange = if (canToggleHdr) {
                { enabled -> onAction(PlayerAction.SetHdrEnabled(enabled)) }
            } else {
                null
            },
            canConvertDolbyVision = HdrCapabilities.HDR_TYPE_HDR10_PLUS in displayHdrTypes &&
                HdrCapabilities.HDR_TYPE_DOLBY_VISION !in displayHdrTypes,
            isInPictureInPicture = pictureInPictureState?.isInPictureInPictureMode == true,
            isPipSupported = pictureInPictureState?.isPipSupported == true,
            sessionExtras = sessionExtras,
            onPictureInPictureClick = {
                pictureInPictureState?.let {
                    if (!it.hasPipPermission) {
                        Toast.makeText(
                            context,
                            R.string.enable_pip_from_settings,
                            Toast.LENGTH_SHORT,
                        ).show()
                        it.openPictureInPictureSettings()
                    } else {
                        it.enterPictureInPictureMode()
                    }
                }
            },
        )
        if (volumeAndBrightnessGestureState != null && volumeState != null &&
            brightnessState != null
        ) {
            PlayerVerticalGestureIndicators(
                activeGesture = volumeAndBrightnessGestureState.activeGesture,
                volumePercentage = volumeState.volumePercentage,
                maxVolumePercentage = volumeState.maxVolumePercentage,
                brightnessPercentage = brightnessState.brightnessPercentage,
                controlBackground = layoutOptions.controlBackground,
            )
        }
    }

    if (api?.suppressErrorMessage != true) {
        PlayerErrorDialogs(
            decoderRecoveryState = state.decoderServiceState.recoveryState,
            playbackError = errorState.playbackError,
            hasNextMediaItem = player.hasNextMediaItem(),
            onTryDecoderFallback = { onAction(PlayerAction.TryDecoderFallback) },
            onPlayNextVideo = {
                errorState.dismiss()
                player.seekToNext()
                player.play()
            },
            onExit = {
                errorState.dismiss()
                onAction(PlayerAction.NavigateUp)
            },
        )
    }
}

@OptIn(UnstableApi::class)
@Preview(
    name = "Landscape",
    widthDp = 960,
    heightDp = 540,
)
@Preview(
    name = "Portrait",
    widthDp = 540,
    heightDp = 960,
)
@Composable
private fun MediaPlayerContentPreview() {
    NextPlayerTheme(darkTheme = true) {
        MediaPlayerContent(
            player = rememberPreviewPlayer(),
            state = PlayerUiState(),
            onAction = {},
        )
    }
}
