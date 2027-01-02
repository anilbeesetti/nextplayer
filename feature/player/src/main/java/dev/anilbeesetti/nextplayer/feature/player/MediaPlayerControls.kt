package dev.anilbeesetti.nextplayer.feature.player

import android.content.ContentResolver
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import dev.anilbeesetti.nextplayer.core.common.extensions.getMediaContentUri
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.requestFocusUntilLanded
import dev.anilbeesetti.nextplayer.core.ui.components.thenIf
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
import dev.anilbeesetti.nextplayer.feature.player.state.rememberMetadataState
import dev.anilbeesetti.nextplayer.feature.player.state.rememberPlayerKeyInputState
import dev.anilbeesetti.nextplayer.feature.player.state.rememberVisiblePlaybackProgress
import dev.anilbeesetti.nextplayer.feature.player.ui.DpadSeekIndicator
import dev.anilbeesetti.nextplayer.feature.player.ui.OverlayShowView
import dev.anilbeesetti.nextplayer.feature.player.ui.OverlayView
import dev.anilbeesetti.nextplayer.feature.player.ui.PlayerGestureIndicators
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.inlineTopActionCount
import dev.anilbeesetti.nextplayer.feature.player.utils.createVideoShareIntent
import dev.anilbeesetti.nextplayer.feature.player.utils.isMediaStoreVideo
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Controls and overlays shared by live playback and the previewable content. */
@OptIn(UnstableApi::class)
@Composable
internal fun MediaPlayerControls(
    player: Player,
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
    val metadataState = rememberMetadataState(player = player)
    val mediaPresentationState = rememberMediaPresentationState(player = player)
    val controller = player as? MediaController
    var overlayView by remember { mutableStateOf<OverlayView?>(value = null) }
    val progressState = rememberVisiblePlaybackProgress(
        player = player,
        visible =
            (controlsVisibilityState.controlsVisible && !controlsVisibilityState.controlsLocked) ||
                overlayView == OverlayView.CHAPTERS,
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
    LaunchedEffect(metadataState.mediaId) {
        if (overlayView == OverlayView.CHAPTERS) overlayView = null
    }

    LaunchedEffect(isInPictureInPicture) {
        if (isInPictureInPicture) overlayView = null
    }

    fun showOverlay(overlay: OverlayView) {
        controlsVisibilityState.hideControls()
        overlayView = overlay
    }

    fun dismissOverlay() {
        overlayView = null
    }

    val context = LocalContext.current
    val mediaItem = player.currentMediaItem
    val videoUri = mediaItem?.localConfiguration?.uri
    val videoDecoderMode = state.decoderServiceState.videoMode
        ?: mediaItem?.mediaMetadata?.videoDecoderMode
        ?: playerPreferences.defaultVideoDecoderFor(mediaItem)
    val scope = rememberCoroutineScope()
    fun currentShareUri() = player.currentMediaItem?.localConfiguration?.uri?.takeIf {
        it.scheme == ContentResolver.SCHEME_CONTENT || it.scheme == ContentResolver.SCHEME_FILE
    }

    fun shareCurrentVideo() {
        val uri = currentShareUri() ?: return
        scope.launch {
            val contentUri = if (uri.scheme == ContentResolver.SCHEME_FILE) {
                // shortcut: file URIs need a MediaStore entry until unindexed videos have an export path.
                withContext(Dispatchers.IO) { context.getMediaContentUri(uri) }
            } else {
                uri
            }
            val shared = contentUri?.let {
                runCatching { context.startActivity(createVideoShareIntent(it)) }.isSuccess
            } ?: false
            if (shared) {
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
        LocalUseMaterialYouControls provides playerPreferences.useMaterialYouControls,
        LocalQueueArtworkAspectRatio provides
            artworkAspectRatio(playerPreferences.queueArtworkStyle),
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
            val castSlots = if (controller != null) 1 else 0
            val inlineActionCount = (inlineTopActionCount(maxWidth) - castSlots).coerceAtLeast(0)
            if (mediaPresentationState.showBufferingIndicator) {
                CircularProgressIndicator(
                    Modifier
                        .align(Alignment.Center)
                        .size(72.dp),
                )
            }
            PlayerGestureIndicators(
                tapGestureState = tapGestureState,
                hasShownSpeedHint = playerPreferences.hasShownLongPressSpeedHint,
                onSpeedHintShown = { onAction(PlayerAction.MarkLongPressSpeedHintShown) },
            )
            DpadSeekIndicator(
                visible = keyInputState.isSeeking && keyInputState.seekOffsetMs != 0L,
                offsetMs = keyInputState.seekOffsetMs,
                positionMs = keyInputState.seekPositionMs,
            )

            if (controlsVisibilityState.controlsVisible && controlsVisibilityState.controlsLocked) {
                PlayerLockedControls(
                    onUnlockControls = controlsVisibilityState::unlockControls,
                    unlockButtonModifier = Modifier.thenIf(condition = isTv) {
                        focusRequester(focusRequester = unlockFocusRequester)
                            .onFocusChanged { isUnlockFocused = it.hasFocus }
                    },
                )
            } else {
                PlayerControls(
                    player = player,
                    title = state.renamedVideoTitles[videoUri] ?: metadataState.title.orEmpty(),
                    dynamicRangeLabelRes = dynamicRangeLabelRes,
                    playerPreferences = playerPreferences,
                    videoDecoderMode = videoDecoderMode,
                    inlineActionCount = inlineActionCount,
                    controlsVisibilityState = controlsVisibilityState,
                    seekGestureState = seekGestureState,
                    videoZoomAndContentScaleState = videoZoomAndContentScaleState,
                    progressState = progressState,
                    chaptersState = chaptersState,
                    isPipSupported = isPipSupported,
                    onShowOverlay = ::showOverlay,
                    showOutputAction = controller != null && !isTv,
                    onBackClick = { onAction(PlayerAction.NavigateUp) },
                    onPlayInBackgroundClick = { onAction(PlayerAction.PlayInBackground) },
                    onToggleTimeDisplay = { onAction(PlayerAction.ToggleTimeDisplay) },
                    onPictureInPictureClick = onPictureInPictureClick,
                    outputIcon = if (presentation.connection == PlaybackConnection.CAST) {
                        Icons.Rounded.CastConnected
                    } else {
                        Icons.Rounded.Cast
                    },
                    middleControlsModifier = Modifier.thenIf(condition = isTv) {
                        focusRequester(focusRequester = middleControlsFocusRequester)
                            .onFocusChanged { isMiddleControlsFocused = it.hasFocus }
                    },
                )
            }

            OverlayShowView(
                player = player,
                overlayView = overlayView,
                chapters = chaptersState.chapters,
                currentChapterIndex = chaptersState.currentChapterIndex,
                onChapterSelected = { chapter ->
                    if (player.isCurrentMediaItemSeekable) {
                        player.seekTo(chapter.startTimeMs)
                        overlayView = null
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
                inlineActionCount = inlineActionCount,
                onDismiss = ::dismissOverlay,
                onShowOverlay = ::showOverlay,
                onShare = (::shareCurrentVideo).takeIf { currentShareUri() != null },
                onRename = if (videoUri?.isMediaStoreVideo() == true) {
                    {
                        dismissOverlay()
                        onAction(PlayerAction.RequestRename)
                    }
                } else {
                    null
                },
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
        }
    }

    BackHandler {
        when {
            overlayView == OverlayView.PLAYBACK_STATS -> showOverlay(OverlayView.MORE_OPTIONS)

            overlayView != null -> dismissOverlay()

            isTv && controlsVisibilityState.controlsVisible ->
                controlsVisibilityState.hideControls()

            else -> onAction(PlayerAction.NavigateUp)
        }
    }
}
