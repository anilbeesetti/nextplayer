package dev.anilbeesetti.nextplayer.feature.player

import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.model.BottomControlAction
import dev.anilbeesetti.nextplayer.core.model.BottomControlsOrientation
import dev.anilbeesetti.nextplayer.core.model.ControlButtonsPosition
import dev.anilbeesetti.nextplayer.core.model.PlayerLayoutPresets
import dev.anilbeesetti.nextplayer.core.model.bottomControls
import dev.anilbeesetti.nextplayer.core.model.layoutOptions
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.currentBottomControlsOrientation
import dev.anilbeesetti.nextplayer.core.ui.components.requestFocusUntilLanded
import dev.anilbeesetti.nextplayer.core.ui.components.thenIf
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.feature.player.extensions.videoDecoderMode
import dev.anilbeesetti.nextplayer.feature.player.service.CustomCommands
import dev.anilbeesetti.nextplayer.feature.player.service.PlaybackConnection
import dev.anilbeesetti.nextplayer.feature.player.service.PlaybackPresentation
import dev.anilbeesetti.nextplayer.feature.player.service.defaultVideoDecoderFor
import dev.anilbeesetti.nextplayer.feature.player.service.setAudioOutput
import dev.anilbeesetti.nextplayer.feature.player.state.ControlsVisibilityState
import dev.anilbeesetti.nextplayer.feature.player.state.SeekGestureState
import dev.anilbeesetti.nextplayer.feature.player.state.TapGestureState
import dev.anilbeesetti.nextplayer.feature.player.state.VideoZoomAndContentScaleState
import dev.anilbeesetti.nextplayer.feature.player.state.rememberChaptersState
import dev.anilbeesetti.nextplayer.feature.player.state.rememberMediaPresentationState
import dev.anilbeesetti.nextplayer.feature.player.state.rememberPlayerKeyInputState
import dev.anilbeesetti.nextplayer.feature.player.state.rememberVisiblePlaybackProgress
import dev.anilbeesetti.nextplayer.feature.player.ui.DpadSeekIndicator
import dev.anilbeesetti.nextplayer.feature.player.ui.OverlayShowView
import dev.anilbeesetti.nextplayer.feature.player.ui.OverlayView
import dev.anilbeesetti.nextplayer.feature.player.ui.PlayerGestureIndicators
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.LocalAvoidControlsDisplayCutout
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.LocalIncludeSystemBarInsets
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.PlayerBottomControlActions
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.PlayerBufferingIndicator
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.PlayerLayoutStudio
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.PlayerTopAction
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.ResumePlaybackPrompt
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.inlineTopActionCount
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.playerControlButtons
import dev.anilbeesetti.nextplayer.feature.player.ui.menuAction
import dev.anilbeesetti.nextplayer.feature.player.ui.playerMenuAction
import dev.anilbeesetti.nextplayer.feature.player.utils.isMediaStoreVideo
import dev.anilbeesetti.nextplayer.feature.player.utils.isShareableVideo
import dev.anilbeesetti.nextplayer.feature.player.utils.sharePlayerVideo
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.launch

/** Controls and overlays shared by live playback and the previewable content. */
@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun MediaPlayerControls(
    player: Player,
    isPlaybackRequestPending: Boolean,
    mediaTitle: String,
    overlayView: OverlayView?,
    layoutStudioState: SaveableStateHolder,
    onOverlayViewChange: (OverlayView?) -> Unit,
    state: PlayerUiState,
    onAction: (PlayerAction) -> Unit,
    controlsVisibilityState: ControlsVisibilityState,
    tapGestureState: TapGestureState,
    seekGestureState: SeekGestureState,
    videoZoomAndContentScaleState: VideoZoomAndContentScaleState,
    isPipSupported: Boolean,
    onPictureInPictureClick: () -> Unit,
    modifier: Modifier = Modifier,
    dpadUpDown: Int? = null,
    isInPictureInPicture: Boolean = false,
    dynamicRangeLabelRes: Int? = null,
    onHdrEnabledChange: ((Boolean) -> Unit)? = null,
    canConvertDolbyVision: Boolean = false,
    sessionExtras: Bundle = Bundle.EMPTY,
) {
    val playerPreferences = state.playerPreferences
    val layoutOptions = playerPreferences.layoutOptions(
        playerPreferences.activePlayerLayout.controls,
    )
    val mediaPresentationState = rememberMediaPresentationState(player = player)
    val controller = player as? MediaController
    val progressState = rememberVisiblePlaybackProgress(
        player = player,
        visible =
            (controlsVisibilityState.controlsVisible && !controlsVisibilityState.controlsLocked) ||
                overlayView == OverlayView.CHAPTERS ||
                overlayView == OverlayView.LAYOUT_STUDIO,
    )
    val chaptersState = rememberChaptersState(
        player = player,
        progressState = progressState,
    )
    val keyInputState = rememberPlayerKeyInputState(
        player = player,
        controls = controlsVisibilityState,
        seekIncrementMs = playerPreferences.seekIncrement.seconds.inWholeMilliseconds,
        dpadUpDown = dpadUpDown,
    )
    val presentation = PlaybackPresentation.from(sessionExtras)
    val audioOutput = sessionExtras.getInt(
        CustomCommands.AUDIO_OUTPUT_KEY,
        CustomCommands.SYSTEM_AUDIO_OUTPUT,
    )
    fun showOverlay(overlay: OverlayView) {
        controlsVisibilityState.hideControls()
        onOverlayViewChange(overlay)
    }

    fun dismissOverlay() {
        onOverlayViewChange(null)
    }

    fun dismissControlsEditor() {
        dismissOverlay()
        controlsVisibilityState.showControls()
    }

    val context = LocalContext.current
    val mediaItem = player.currentMediaItem
    val videoUri = mediaItem?.localConfiguration?.uri
    val videoDecoderMode = state.decoderServiceState.videoMode
        ?: mediaItem?.mediaMetadata?.videoDecoderMode
        ?: playerPreferences.defaultVideoDecoderFor(mediaItem)
    val scope = rememberCoroutineScope()
    fun currentShareUri() = player.currentMediaItem?.localConfiguration?.uri?.takeIf {
        it.isShareableVideo()
    }

    fun shareCurrentVideo() {
        val uri = currentShareUri() ?: return
        scope.launch {
            if (context.sharePlayerVideo(uri)) {
                dismissOverlay()
            } else {
                Toast.makeText(
                    context,
                    R.string.error_sharing_video,
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }
    val isTv = remember { context.isTelevision }
    val orientation = currentBottomControlsOrientation()
    val isLandscape = orientation == BottomControlsOrientation.LANDSCAPE
    val moreVisibility = remember(isInPictureInPicture) { MutableTransitionState(false) }
    var sharedLayoutId by remember { mutableStateOf(playerPreferences.activePlayerLayout.id) }
    val editControls = {
        sharedLayoutId = playerPreferences.activePlayerLayout.id
        onOverlayViewChange(OverlayView.LAYOUT_STUDIO)
        controlsVisibilityState.showControls(duration = Duration.INFINITE)
    }
    val bottomLayout = remember(
        playerPreferences,
        orientation,
    ) {
        playerPreferences.activePlayerLayout.controls.bottomControls(orientation)
    }
    val layoutStudioOpen = overlayView == OverlayView.LAYOUT_STUDIO
    val waitingForMoreToClose = layoutStudioOpen &&
        (!moreVisibility.isIdle || moreVisibility.currentState)
    val layoutStudioVisible = layoutStudioOpen && !isInPictureInPicture && !waitingForMoreToClose
    val hasChapters = chaptersState.chapters.isNotEmpty()
    val bottomControlActions = remember(
        bottomLayout,
        isPipSupported,
        hasChapters,
        isTv,
        playerPreferences.effectiveSeekbarLayout,
    ) {
        PlayerBottomControlActions(
            layout = bottomLayout,
            isPipSupported = isPipSupported,
            hasChapters = hasChapters,
            isTv = isTv,
            seekbarLayout = playerPreferences.effectiveSeekbarLayout,
        )
    }
    val controlButton = playerControlButtons(
        player = player,
        videoDecoderMode = videoDecoderMode,
        controlsVisibilityState = controlsVisibilityState,
        videoZoomAndContentScaleState = videoZoomAndContentScaleState,
        onPictureInPictureClick = onPictureInPictureClick,
        onPlayInBackgroundClick = { onAction(PlayerAction.PlayInBackground) },
        onShowOverlay = ::showOverlay,
        onDismissOverlay = ::dismissOverlay,
    )
    val handleDpadKeys = isTv || dpadUpDown != null
    val rootFocusRequester = remember { FocusRequester() }
    val middleControlsFocusRequester = remember { FocusRequester() }
    val unlockFocusRequester = remember { FocusRequester() }
    var isMiddleControlsFocused by remember { mutableStateOf(value = false) }
    var isUnlockFocused by remember { mutableStateOf(value = false) }
    if (handleDpadKeys) {
        LaunchedEffect(
            controlsVisibilityState.controlsVisible,
            controlsVisibilityState.controlsLocked,
            key3 = overlayView,
        ) {
            if (overlayView != null) return@LaunchedEffect
            if (!isTv || !controlsVisibilityState.controlsVisible) {
                runCatching { rootFocusRequester.requestFocus() }
                return@LaunchedEffect
            }
            val locked = controlsVisibilityState.controlsLocked
            val target = if (locked) unlockFocusRequester else middleControlsFocusRequester
            target.requestFocusUntilLanded(attempts = 20) {
                if (locked) isUnlockFocused else isMiddleControlsFocused
            }
        }
    }

    CompositionLocalProvider(
        LocalControlsVisibilityState provides controlsVisibilityState,
        LocalUseMaterialYouControls provides layoutOptions.useMaterialYouControls,
        LocalQueueArtworkAspectRatio provides
            artworkAspectRatio(playerPreferences.queueArtworkStyle),
        LocalIncludeSystemBarInsets provides layoutOptions.showSystemBarsWithControls,
        LocalAvoidControlsDisplayCutout provides layoutOptions.avoidControlsDisplayCutout,
        LocalAvoidOverlayDisplayCutout provides playerPreferences.avoidOverlayDisplayCutout,
    ) {
        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .thenIf(condition = handleDpadKeys) {
                    focusRequester(focusRequester = rootFocusRequester)
                        .focusable()
                        .onPreviewKeyEvent { keyEvent ->
                            if (overlayView != null ||
                                (
                                    !isTv && keyEvent.key != Key.DirectionUp &&
                                        keyEvent.key != Key.DirectionDown
                                    )
                            ) {
                                false
                            } else {
                                keyInputState.onKeyEvent(keyEvent = keyEvent)
                            }
                        }
                },
        ) {
            val showOutput = controller != null && !isTv
            val inlineActionCount = (inlineTopActionCount(maxWidth) - if (showOutput) 1 else 0)
                .coerceAtLeast(0)
            val overflowActions = bottomControlActions.moreActions(inlineActionCount + 1)
            val menuActions =
                overflowActions.map {
                    it.menuAction { action ->
                        controlButton(
                            action,
                            Modifier,
                        )
                    }
                } +
                    listOf(
                        playerMenuAction(
                            id = "share",
                            label = R.string.share,
                            icon = NextIcons.Share,
                            onClick = (::shareCurrentVideo).takeIf {
                                currentShareUri() != null
                            },
                        ),
                        playerMenuAction(
                            id = "rename",
                            label = R.string.rename,
                            icon = NextIcons.Edit,
                            onClick = if (videoUri?.isMediaStoreVideo() == true) {
                                {
                                    dismissOverlay()
                                    onAction(PlayerAction.RequestRename)
                                }
                            } else {
                                null
                            },
                        ),
                        playerMenuAction(
                            id = "info",
                            label = R.string.info,
                            icon = NextIcons.Info,
                            onClick = if (player.currentMediaItem != null) {
                                { showOverlay(OverlayView.PLAYBACK_STATS) }
                            } else {
                                null
                            },
                        ),
                    ) + playerMenuAction(
                        id = "edit_controls",
                        label = R.string.customize_layout,
                        icon = NextIcons.CustomizeLayout,
                        onClick = editControls,
                    )
            val showBufferingIndicator =
                isPlaybackRequestPending || mediaPresentationState.showBufferingIndicator
            PlayerBufferingIndicator(
                visible = showBufferingIndicator,
                modifier = Modifier.align(Alignment.Center),
            )
            PlayerGestureIndicators(tapGestureState = tapGestureState)
            DpadSeekIndicator(
                visible = keyInputState.isSeeking && keyInputState.seekOffsetMs != 0L,
                offsetMs = keyInputState.seekOffsetMs,
                positionMs = keyInputState.seekPositionMs,
            )

            // Remove overlays immediately instead of showing their exit animation in PiP.
            if (isInPictureInPicture) return@BoxWithConstraints

            val previewAspectRatio = if (maxHeight > 0.dp) maxWidth / maxHeight else 1f
            SharedTransitionLayout(Modifier.fillMaxSize()) {
                AnimatedContent(
                    targetState = layoutStudioVisible,
                    modifier = Modifier.fillMaxSize(),
                    transitionSpec = {
                        fadeIn(
                            tween(
                                240,
                                easing = PlayerLayoutEasing,
                            ),
                        ) togetherWith
                            fadeOut(
                                tween(
                                    220,
                                    easing = PlayerLayoutEasing,
                                ),
                            )
                    },
                    label = "Player layout navigation",
                ) { showLayoutStudio ->
                    if (!showLayoutStudio) {
                        if (controlsVisibilityState.controlsVisible &&
                            controlsVisibilityState.controlsLocked
                        ) {
                            PlayerLockedControls(
                                onUnlockControls = controlsVisibilityState::unlockControls,
                                unlockButtonModifier = Modifier.thenIf(condition = isTv) {
                                    focusRequester(focusRequester = unlockFocusRequester)
                                        .onFocusChanged { isUnlockFocused = it.hasFocus }
                                },
                            )
                        } else {
                            val prompt = state.resumePrompt.takeUnless {
                                controlsVisibilityState.controlsLocked || overlayView != null
                            }
                            PlayerControls(
                                modifier = Modifier.fillMaxSize()
                                    .then(
                                        playerLayoutSharedBounds(
                                            sharedLayoutId,
                                            this,
                                        ),
                                    )
                                    .thenIf(layoutStudioOpen) {
                                        clearAndSetSemantics { hideFromAccessibility() }
                                    },
                                player = player,
                                title = state.renamedVideoTitles[videoUri] ?: mediaTitle,
                                dynamicRangeLabelRes = dynamicRangeLabelRes,
                                playerPreferences = playerPreferences,
                                videoDecoderMode = videoDecoderMode,
                                inlineActionCount = inlineActionCount,
                                controlsVisibilityState = controlsVisibilityState,
                                seekGestureState = seekGestureState,
                                videoZoomAndContentScaleState = videoZoomAndContentScaleState,
                                progressState = progressState,
                                chaptersState = chaptersState,
                                showPlayPause = !showBufferingIndicator,
                                onShowOverlay = ::showOverlay,
                                onBackClick = { onAction(PlayerAction.NavigateUp) },
                                outputIcon = if (showOutput) {
                                    if (presentation.connection == PlaybackConnection.CAST) {
                                        Icons.Rounded.CastConnected
                                    } else {
                                        Icons.Rounded.Cast
                                    }
                                } else {
                                    null
                                },
                                onToggleTimeDisplay = { atEnd ->
                                    onAction(PlayerAction.ToggleTimeDisplay(atEnd = atEnd))
                                },
                                bottomControlActions = bottomControlActions,
                                controlButton = controlButton,
                                resumePrompt = prompt?.let { activePrompt ->
                                    {
                                        ResumePlaybackPrompt(
                                            expiresAtMs = activePrompt.expiresAtMs,
                                            onStartOver = {
                                                onAction(
                                                    PlayerAction.ResolveResumePrompt(
                                                        activePrompt.id,
                                                        startOver = true,
                                                    ),
                                                )
                                            },
                                            onDismiss = {
                                                onAction(
                                                    PlayerAction.ResolveResumePrompt(
                                                        activePrompt.id,
                                                        startOver = false,
                                                    ),
                                                )
                                            },
                                        )
                                    }
                                },
                                middleControlsModifier = Modifier.thenIf(condition = isTv) {
                                    focusRequester(focusRequester = middleControlsFocusRequester)
                                        .onFocusChanged { isMiddleControlsFocused = it.hasFocus }
                                },
                            )
                        }
                    } else {
                        layoutStudioState.SaveableStateProvider(OverlayView.LAYOUT_STUDIO.name) {
                            PlayerLayoutStudio(
                                orientation = orientation,
                                previewAspectRatio = previewAspectRatio,
                                previewWindowWidth = maxWidth,
                                previewTitle = state.renamedVideoTitles[videoUri] ?: mediaTitle,
                                previewDecoderMode = videoDecoderMode,
                                previewSharedBounds = { shape ->
                                    playerLayoutSharedBounds(
                                        sharedLayoutId,
                                        this,
                                        shape,
                                    )
                                },
                                sharedTransitionRunning = isTransitionActive,
                                activeScreen = layoutStudioVisible,
                                preferences = playerPreferences,
                                progressState = progressState,
                                chaptersState = chaptersState,
                                isPipSupported = isPipSupported,
                                isTv = isTv,
                                onSave = { onAction(PlayerAction.SavePlayerLayout(it)) },
                                onDelete = { id ->
                                    if (id ==
                                        sharedLayoutId
                                    ) {
                                        sharedLayoutId = PlayerLayoutPresets.YouTube
                                    }
                                    onAction(PlayerAction.DeletePlayerLayout(id))
                                },
                                onApply = { layout ->
                                    onAction(PlayerAction.ApplyPlayerLayout(layout))
                                    dismissControlsEditor()
                                },
                                onDismiss = ::dismissControlsEditor,
                                overridePlaybackOrientation = true,
                            )
                        }
                    }
                }
            }

            OverlayShowView(
                player = player,
                overlayView = overlayView,
                moreVisibility = moreVisibility,
                chapters = chaptersState.chapters,
                currentChapterIndex = chaptersState.currentChapterIndex,
                onChapterSelected = { chapter ->
                    if (player.isCurrentMediaItemSeekable) {
                        player.seekTo(chapter.startTimeMs)
                        dismissOverlay()
                        controlsVisibilityState.showControls()
                    }
                },
                videoDecoderMode = videoDecoderMode,
                audioDecoderMode = state.decoderServiceState.audioMode,
                hdrEnabled = state.decoderServiceState.hdrEnabled,
                hdrSwitchInProgress = state.decoderServiceState.hdrSwitchInProgress,
                onHdrEnabledChange = onHdrEnabledChange,
                dolbyVisionConversion = state.decoderServiceState.dolbyVisionConversion
                    .takeIf { canConvertDolbyVision },
                onDolbyVisionConversionChange = {
                    onAction(PlayerAction.SetDolbyVisionConversion(it))
                },
                videoContentScale = videoZoomAndContentScaleState.videoContentScale,
                renamedVideoTitles = state.renamedVideoTitles,
                menuActions = menuActions,
                onDismiss = ::dismissOverlay,
                onShowOverlay = ::showOverlay,
                onVideoDecoderModeSelected = {
                    onAction(PlayerAction.SetVideoDecoderMode(mode = it))
                },
                onAudioDecoderModeSelected = {
                    onAction(PlayerAction.SetAudioDecoderMode(mode = it))
                },
                onSelectSubtitleClick = { onAction(PlayerAction.SelectSubtitle) },
                onSelectAudioClick = { onAction(PlayerAction.SelectAudio) },
                onSubtitleOptionEvent = {
                    onAction(PlayerAction.OnSubtitleOptionEvent(event = it))
                },
                onVideoContentScaleChanged =
                    videoZoomAndContentScaleState::onVideoContentScaleChanged,
                outputContent = {
                    PlaybackOutputContent(
                        presentation = presentation,
                        audioOutput = audioOutput,
                        onAudioOutput = { controller?.setAudioOutput(it) },
                        controller = controller,
                        modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp),
                    )
                },
            )
            if (waitingForMoreToClose) {
                Box(
                    Modifier.matchParentSize().pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) awaitPointerEvent().changes.forEach { it.consume() }
                        }
                    },
                )
            }
        }
    }

    BackHandler(enabled = !layoutStudioVisible) {
        when {
            overlayView == OverlayView.PLAYBACK_STATS -> showOverlay(OverlayView.MORE_OPTIONS)

            layoutStudioOpen -> dismissControlsEditor()

            overlayView != null -> dismissOverlay()

            isTv && controlsVisibilityState.controlsVisible ->
                controlsVisibilityState.hideControls()

            else -> onAction(PlayerAction.NavigateUp)
        }
    }
}

private val PlayerLayoutEasing = CubicBezierEasing(
    0.22f,
    1f,
    0.36f,
    1f,
)

@kotlin.OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun SharedTransitionScope.playerLayoutSharedBounds(
    layoutId: String,
    visibilityScope: AnimatedVisibilityScope,
    clipShape: Shape? = null,
): Modifier {
    val contentState = rememberSharedContentState(layoutId)
    val boundsAnimation = BoundsTransform { _, _ ->
        tween(
            380,
            easing = PlayerLayoutEasing,
        )
    }
    return if (clipShape == null) {
        Modifier.sharedBounds(
            contentState,
            visibilityScope,
            boundsTransform = boundsAnimation,
        )
    } else {
        Modifier.sharedBounds(
            contentState,
            visibilityScope,
            boundsTransform = boundsAnimation,
            clipInOverlayDuringTransition = OverlayClip(clipShape),
        )
    }
}
