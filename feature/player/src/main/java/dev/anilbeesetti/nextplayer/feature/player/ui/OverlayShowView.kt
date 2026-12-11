package dev.anilbeesetti.nextplayer.feature.player.ui

import android.content.ContentResolver
import android.content.res.Configuration
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.core.net.toUri
import androidx.media3.common.Player
import androidx.media3.extractor.metadata.Chapter
import dev.anilbeesetti.nextplayer.core.model.BottomControlAction
import dev.anilbeesetti.nextplayer.core.model.BottomControlsOrientation
import dev.anilbeesetti.nextplayer.core.model.PlayerControlsLayout
import dev.anilbeesetti.nextplayer.core.model.VideoContentScale
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.feature.player.extensions.noRippleClickable
import dev.anilbeesetti.nextplayer.feature.player.model.DecoderMode
import dev.anilbeesetti.nextplayer.feature.player.state.SubtitleOptionsEvent

@Composable
internal fun BoxScope.OverlayShowView(
    player: Player,
    overlayView: OverlayView?,
    videoDecoderMode: DecoderMode?,
    audioDecoderMode: DecoderMode?,
    videoContentScale: VideoContentScale,
    chapters: List<Chapter>,
    currentChapterIndex: Int,
    renamedVideoTitles: Map<Uri, String>,
    inlineActionCount: Int,
    controlsLayout: PlayerControlsLayout,
    unassignedBottomActions: List<BottomControlAction>?,
    bottomControlButton: @Composable (BottomControlAction) -> Unit,
    showCustomizeBottomControls: Boolean = true,
    shortcuts: PlayerShortcutsOption? = null,
    onChapterSelected: (Chapter) -> Unit,
    onDismiss: () -> Unit,
    onShowOverlay: (OverlayView) -> Unit,
    onShare: (() -> Unit)?,
    onRename: (() -> Unit)?,
    onVideoDecoderModeSelected: (DecoderMode) -> Unit,
    onAudioDecoderModeSelected: (DecoderMode) -> Unit,
    onSelectSubtitleClick: () -> Unit,
    onSelectAudioClick: () -> Unit,
    onSubtitleOptionEvent: (SubtitleOptionsEvent) -> Unit,
    onVideoContentScaleChanged: (VideoContentScale) -> Unit,
    hdrEnabled: Boolean = false,
    hdrSwitchInProgress: Boolean = false,
    onHdrEnabledChange: ((Boolean) -> Unit)? = null,
) {
    val dismissLabel = stringResource(R.string.close_player_overlay)
    Box(
        modifier = Modifier
            .matchParentSize()
            .then(
                other = if (overlayView != null) {
                    Modifier.noRippleClickable(onClick = onDismiss)
                        .semantics { contentDescription = dismissLabel }
                } else {
                    Modifier
                },
            ),
    )

    AudioTrackSelectorView(
        show = overlayView == OverlayView.AUDIO_SELECTOR,
        player = player,
        onSelectAudioClick = onSelectAudioClick,
        onDismiss = onDismiss,
    )

    DecoderSelectorView(
        show = overlayView == OverlayView.DECODER_SELECTOR,
        videoMode = videoDecoderMode,
        audioMode = audioDecoderMode,
        onVideoModeSelected = onVideoDecoderModeSelected,
        onAudioModeSelected = onAudioDecoderModeSelected,
    )

    SubtitleSelectorView(
        show = overlayView == OverlayView.SUBTITLE_SELECTOR,
        player = player,
        onSelectSubtitleClick = onSelectSubtitleClick,
        onEvent = onSubtitleOptionEvent,
        onDismiss = onDismiss,
    )

    PlaybackSpeedSelectorView(
        show = overlayView == OverlayView.PLAYBACK_SPEED,
        player = player,
    )

    VideoContentScaleSelectorView(
        show = overlayView == OverlayView.VIDEO_CONTENT_SCALE,
        videoContentScale = videoContentScale,
        onVideoContentScaleChanged = onVideoContentScaleChanged,
        onDismiss = onDismiss,
    )

    PlaylistView(
        show = overlayView == OverlayView.PLAYLIST,
        player = player,
        renamedVideoTitles = renamedVideoTitles,
    )

    MoreOptionsView(
        show = overlayView == OverlayView.MORE_OPTIONS || overlayView == OverlayView.PLAYBACK_STATS,
        inlineActionCount = inlineActionCount,
        controlsLayout = controlsLayout,
        unassignedBottomActions = unassignedBottomActions,
        bottomControlButton = bottomControlButton,
        showCustomizeBottomControls = showCustomizeBottomControls,
        shortcuts = shortcuts,
        player = player,
        showingInfo = overlayView == OverlayView.PLAYBACK_STATS,
        onOptionClick = onShowOverlay,
        onShare = onShare,
        onRename = onRename,
        onInfo = if (player.currentMediaItem != null) {
            { onShowOverlay(OverlayView.PLAYBACK_STATS) }
        } else {
            null
        },
        onDismissInfo = { onShowOverlay(OverlayView.MORE_OPTIONS) },
        hdrEnabled = hdrEnabled,
        hdrSwitchInProgress = hdrSwitchInProgress,
        onHdrEnabledChange = onHdrEnabledChange,
    )

    val mediaItem = player.currentMediaItem
    val chapterVideoUri = mediaItem?.localConfiguration?.uri ?: mediaItem?.mediaId?.toUri()
    ChaptersView(
        videoSource = chapterVideoUri?.takeIf {
            when (it.scheme) {
                ContentResolver.SCHEME_CONTENT, ContentResolver.SCHEME_FILE -> true
                null -> it.path?.startsWith('/') == true
                else -> false
            }
        }?.toString(),
        show = overlayView == OverlayView.CHAPTERS,
        chapters = chapters,
        currentChapterIndex = currentChapterIndex,
        onChapterSelected = onChapterSelected,
    )
}

val Configuration.isPortrait: Boolean
    get() = orientation == Configuration.ORIENTATION_PORTRAIT

enum class OverlayView {
    DECODER_SELECTOR,
    AUDIO_SELECTOR,
    SUBTITLE_SELECTOR,
    PLAYBACK_SPEED,
    VIDEO_CONTENT_SCALE,
    PLAYLIST,
    CHAPTERS,
    MORE_OPTIONS,
    CUSTOMIZE_BOTTOM_CONTROLS,
    EDIT_LANDSCAPE_CONTROLS,
    EDIT_PORTRAIT_CONTROLS,
    PLAYBACK_STATS,
    ;

    val controlsEditorOrientation: BottomControlsOrientation?
        get() = when (this) {
            EDIT_LANDSCAPE_CONTROLS -> BottomControlsOrientation.LANDSCAPE
            EDIT_PORTRAIT_CONTROLS -> BottomControlsOrientation.PORTRAIT
            else -> null
        }

    val isControlsEditor: Boolean
        get() = controlsEditorOrientation != null
}
