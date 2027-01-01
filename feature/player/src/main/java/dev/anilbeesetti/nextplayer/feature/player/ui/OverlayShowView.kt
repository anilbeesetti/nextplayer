package dev.anilbeesetti.nextplayer.feature.player.ui

import android.content.res.Configuration
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.media3.common.Player
import androidx.media3.extractor.metadata.Chapter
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
    dolbyVisionConversion: Boolean? = null,
    onDolbyVisionConversionChange: (Boolean) -> Unit = {},
    showOutputAction: Boolean = false,
    outputIcon: ImageVector = Icons.Rounded.Cast,
    outputContent: @Composable () -> Unit = {},
) {
    Box(
        modifier = Modifier
            .matchParentSize()
            .then(
                other = if (overlayView != null) {
                    Modifier.noRippleClickable(onClick = onDismiss)
                } else {
                    Modifier
                },
            ),
    )

    MediaSettingsView(
        show = overlayView == OverlayView.MEDIA_SETTINGS,
        player = player,
        onSelectAudioClick = onSelectAudioClick,
        onSelectSubtitleClick = onSelectSubtitleClick,
        onSubtitleOptionEvent = onSubtitleOptionEvent,
        onDismiss = onDismiss,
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

    OverlayView(
        show = overlayView == OverlayView.OUTPUT,
        title = stringResource(R.string.play_on),
    ) {
        outputContent()
    }

    PlaylistView(
        show = overlayView == OverlayView.PLAYLIST,
        player = player,
        renamedVideoTitles = renamedVideoTitles,
    )

    MoreOptionsView(
        show = overlayView == OverlayView.MORE_OPTIONS || overlayView == OverlayView.PLAYBACK_STATS,
        inlineActionCount = inlineActionCount,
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
        showOutputAction = showOutputAction,
        outputIcon = outputIcon,
        onDismissInfo = { onShowOverlay(OverlayView.MORE_OPTIONS) },
        hdrEnabled = hdrEnabled,
        hdrSwitchInProgress = hdrSwitchInProgress,
        onHdrEnabledChange = onHdrEnabledChange,
        dolbyVisionConversion = dolbyVisionConversion,
        onDolbyVisionConversionChange = onDolbyVisionConversionChange,
    )

    ChaptersView(
        show = overlayView == OverlayView.CHAPTERS,
        chapters = chapters,
        currentChapterIndex = currentChapterIndex,
        onChapterSelected = onChapterSelected,
    )
}

val Configuration.isPortrait: Boolean
    get() = orientation == Configuration.ORIENTATION_PORTRAIT

enum class OverlayView {
    OUTPUT,
    DECODER_SELECTOR,
    MEDIA_SETTINGS,
    AUDIO_SELECTOR,
    SUBTITLE_SELECTOR,
    PLAYBACK_SPEED,
    VIDEO_CONTENT_SCALE,
    PLAYLIST,
    CHAPTERS,
    MORE_OPTIONS,
    PLAYBACK_STATS,
}
