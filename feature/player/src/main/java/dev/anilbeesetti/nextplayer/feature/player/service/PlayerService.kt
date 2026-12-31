package dev.anilbeesetti.nextplayer.feature.player.service

import android.app.PendingIntent
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.media.AudioManager
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Process
import android.os.SystemClock
import android.view.Display
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.BundleListRetriever
import androidx.media3.common.C
import androidx.media3.common.DeviceInfo
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Player.DISCONTINUITY_REASON_AUTO_TRANSITION
import androidx.media3.common.Player.DISCONTINUITY_REASON_REMOVE
import androidx.media3.common.Player.DISCONTINUITY_REASON_SEEK
import androidx.media3.common.PlayerTransferState
import androidx.media3.common.Timeline
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSourceBitmapLoader
import androidx.media3.exoplayer.DecoderCounters
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.ExoPlaybackException
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.ForwardingRenderer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.mediacodec.MediaCodecAdapter
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.SampleStream
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer
import androidx.media3.exoplayer.video.VideoRendererEventListener
import androidx.media3.session.CommandButton
import androidx.media3.session.CommandButton.ICON_UNDEFINED
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import androidx.media3.session.SizeLimitedBitmapLoader
import coil3.ImageLoader
import coil3.request.ImageRequest
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import dev.anilbeesetti.nextplayer.core.common.Logger
import dev.anilbeesetti.nextplayer.core.common.di.DiQualifiers
import dev.anilbeesetti.nextplayer.core.common.extensions.getFilenameFromUri
import dev.anilbeesetti.nextplayer.core.common.extensions.getLocalSubtitles
import dev.anilbeesetti.nextplayer.core.common.extensions.getPath
import dev.anilbeesetti.nextplayer.core.data.repository.MediaRepository
import dev.anilbeesetti.nextplayer.core.data.repository.PreferencesRepository
import dev.anilbeesetti.nextplayer.core.media.network.datasource.NextDataSourceFactory
import dev.anilbeesetti.nextplayer.core.model.LoopMode
import dev.anilbeesetti.nextplayer.core.model.PlayerPreferences
import dev.anilbeesetti.nextplayer.core.model.Resume
import dev.anilbeesetti.nextplayer.core.model.VideoDecoderPreference
import dev.anilbeesetti.nextplayer.core.ui.R as coreUiR
import dev.anilbeesetti.nextplayer.feature.player.R
import dev.anilbeesetti.nextplayer.feature.player.cast.CastEndpoint
import dev.anilbeesetti.nextplayer.feature.player.cast.PlaybackOutput
import dev.anilbeesetti.nextplayer.feature.player.dolbyvision.canConvertDolbyVisionToHdr10Plus
import dev.anilbeesetti.nextplayer.feature.player.dolbyvision.hasNativeHdr10Plus
import dev.anilbeesetti.nextplayer.feature.player.extensions.VideoZoomRange
import dev.anilbeesetti.nextplayer.feature.player.extensions.addAdditionalSubtitleConfiguration
import dev.anilbeesetti.nextplayer.feature.player.extensions.audioDecoderMode
import dev.anilbeesetti.nextplayer.feature.player.extensions.audioTrackIndex
import dev.anilbeesetti.nextplayer.feature.player.extensions.copy
import dev.anilbeesetti.nextplayer.feature.player.extensions.externalAudio
import dev.anilbeesetti.nextplayer.feature.player.extensions.externalAudioIndex
import dev.anilbeesetti.nextplayer.feature.player.extensions.ffmpegExtraction
import dev.anilbeesetti.nextplayer.feature.player.extensions.getManuallySelectedTrackIndex
import dev.anilbeesetti.nextplayer.feature.player.extensions.positionMs
import dev.anilbeesetti.nextplayer.feature.player.extensions.reloadCurrentMediaItem
import dev.anilbeesetti.nextplayer.feature.player.extensions.seekToExactPosition
import dev.anilbeesetti.nextplayer.feature.player.extensions.setExtras
import dev.anilbeesetti.nextplayer.feature.player.extensions.setIsScrubbingModeEnabled
import dev.anilbeesetti.nextplayer.feature.player.extensions.subtitleDelayMilliseconds
import dev.anilbeesetti.nextplayer.feature.player.extensions.subtitleSpeed
import dev.anilbeesetti.nextplayer.feature.player.extensions.subtitleTrackIndex
import dev.anilbeesetti.nextplayer.feature.player.extensions.switchTrack
import dev.anilbeesetti.nextplayer.feature.player.extensions.uriToSubtitleConfiguration
import dev.anilbeesetti.nextplayer.feature.player.extensions.videoDecoderMode
import dev.anilbeesetti.nextplayer.feature.player.extensions.videoZoom
import dev.anilbeesetti.nextplayer.feature.player.extensions.withExternalAudio
import dev.anilbeesetti.nextplayer.feature.player.model.DecoderMode
import dev.anilbeesetti.nextplayer.feature.player.model.DecoderTrackType
import dev.anilbeesetti.nextplayer.feature.player.model.RESUME_PROMPT_DURATION_MS
import dev.anilbeesetti.nextplayer.feature.player.model.VideoDynamicRange
import dev.anilbeesetti.nextplayer.feature.player.model.playerMode
import dev.anilbeesetti.nextplayer.feature.player.model.videoDynamicRange
import dev.anilbeesetti.nextplayer.feature.player.utils.hasApiPosition
import dev.anilbeesetti.nextplayer.feature.player.utils.isExplicitPlaylistItem
import dev.anilbeesetti.nextplayer.feature.player.utils.withQueueEntryId
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.DecoderManager
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.FfmpegLibrary
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory
import io.github.anilbeesetti.nextlib.media3ext.renderer.subtitleDelayMilliseconds
import io.github.anilbeesetti.nextlib.media3ext.renderer.subtitleSpeed
import io.github.anilbeesetti.nextlib.mediainfo.MediaInfoBuilder
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.guava.future
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import org.koin.android.ext.android.inject
import org.koin.core.qualifier.named

@OptIn(UnstableApi::class)
class PlayerService : MediaSessionService() {
    companion object {
        private val overlayAvailable = MutableStateFlow(false)
        internal val playbackOverlayAvailable = overlayAvailable.asStateFlow()
        private val sleepTimerDeadline = MutableStateFlow(0L)
        internal val playbackSleepTimerDeadline = sleepTimerDeadline.asStateFlow()
    }

    private val serviceScope: CoroutineScope = CoroutineScope(
        context =
            Dispatchers.Main + SupervisorJob(),
    )
    private val applicationScope: CoroutineScope by inject(named(DiQualifiers.APPLICATION_SCOPE))
    private var mediaSession: MediaSession? = null
    private var castOutput: PlaybackOutput? = null
    private var dismissedPlayback: PlayerTransferState? = null
    private var dismissalExpiry: Job? = null
    private var sleepTimer: Job? = null
    private var dismissalDeadline = 0L
    private var artworkLoadJob: Job? = null

    private val preferencesRepository: PreferencesRepository by inject()

    private val dataSourceFactory: NextDataSourceFactory by inject()

    private val mediaRepository: MediaRepository by inject()

    private val imageLoader: ImageLoader by inject()

    private val playerPreferences: PlayerPreferences
        get() = preferencesRepository.playerPreferences.value

    private val customCommands = CustomCommands.asSessionCommands()

    private var isMediaItemReady = false
    private var pendingSourceReloadId: String? = null
    private var playbackRequestGeneration = 0L
    private var resumePromptRequest: Long? = null
    private var pendingResumePrompt: Long? = null
    private var resumePromptExpiry: Job? = null
    private var pendingMediaItemsRequest:
        ListenableFuture<MediaSession.MediaItemsWithStartPosition>? = null
    private var pendingAudioSelection: Pair<String, Uri>? = null

    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var currentVolumeGain: Int = 0
    private var defaultSessionSpeed = 1f
    private var sessionAdjustmentsNeedReset = false

    private lateinit var decoderManager: DecoderManager
    private lateinit var trackSelector: DefaultTrackSelector
    private val decoderRecoveryManager = DecoderRecoveryManager()
    private var videoDecoderName: String? = null
    private var audioDecoderName: String? = null
    private var activeAudioMode: DecoderMode? = null
    private val hdrToneMapping = HdrToneMapping(::publishDecoderState)
    private var pendingHdrSwitch: PendingHdrSwitch? = null

    @Volatile
    private var convertDolbyVision = false

    @Volatile
    private var playbackDisplayId = Display.DEFAULT_DISPLAY
    private var lastPlaybackHdrSupport: PlaybackHdrSupport? = null

    private data class PlaybackHdrSupport(val pq: Boolean, val hdr10PlusFallback: Boolean)

    private class PendingHdrSwitch(
        val sourceRange: VideoDynamicRange,
        val outputRange: VideoDynamicRange?,
        val canToggleHdr: Boolean,
        val canConvertDolbyVision: Boolean,
        val previousWindowUid: Any? = null,
        val startedAtMs: Long = SystemClock.elapsedRealtime(),
        var decoderInitializedAtMs: Long? = null,
        var renderedFrame: Boolean = false,
    )
    private var videoDecoderSelectionTimeMs: Long? = null
    private var ffmpegReaderFailed = false
    private val progressivePlaybackStart = ProgressivePlaybackStart()
    private var keepStreamingMatroskaReader = false

    private val decoderAnalyticsListener = object : AnalyticsListener {
        override fun onEvents(player: Player, events: AnalyticsListener.Events) {
            publishDecoderState()
        }

        override fun onVideoDecoderInitialized(
            eventTime: AnalyticsListener.EventTime,
            decoderName: String,
            initializedTimestampMs: Long,
            initializationDurationMs: Long,
        ) {
            videoDecoderName = decoderName
            Logger.logInfo(
                tag = DECODER_LOG_TAG,
                message = "Video decoder initialized with requested=${decoderManager.videoMode} " +
                    "as ${decoderManager.activeVideoMode}: $decoderName",
            )
            pendingHdrSwitch?.let { pending ->
                if (initializedTimestampMs >= pending.startedAtMs) {
                    pending.decoderInitializedAtMs = initializedTimestampMs
                }
            }
        }

        override fun onAudioDecoderInitialized(
            eventTime: AnalyticsListener.EventTime,
            decoderName: String,
            initializedTimestampMs: Long,
            initializationDurationMs: Long,
        ) {
            audioDecoderName = decoderName
            activeAudioMode = decoderName.audioDecoderMode()
            Logger.logInfo(
                tag = DECODER_LOG_TAG,
                message = "Audio decoder initialized with requested=${decoderManager.audioMode} " +
                    "as $activeAudioMode: $decoderName",
            )
            decoderRecoveryManager.onDecoderInitialized(DecoderTrackType.AUDIO)
        }

        override fun onAudioInputFormatChanged(
            eventTime: AnalyticsListener.EventTime,
            format: Format,
            decoderReuseEvaluation: DecoderReuseEvaluation?,
        ) {
            if (decoderReuseEvaluation != null &&
                decoderReuseEvaluation.result != DecoderReuseEvaluation.REUSE_RESULT_NO
            ) {
                activeAudioMode = decoderReuseEvaluation.decoderName.audioDecoderMode()
            }
        }

        override fun onVideoDecoderReleased(
            eventTime: AnalyticsListener.EventTime,
            decoderName: String,
        ) {
            videoDecoderName = null
        }

        override fun onAudioDecoderReleased(
            eventTime: AnalyticsListener.EventTime,
            decoderName: String,
        ) {
            audioDecoderName = null
        }

        override fun onAudioDisabled(
            eventTime: AnalyticsListener.EventTime,
            decoderCounters: DecoderCounters,
        ) {
            activeAudioMode = null
        }

        override fun onTracksChanged(eventTime: AnalyticsListener.EventTime, tracks: Tracks) {
            val videoTracks = tracks.groups
                .filter { it.type == C.TRACK_TYPE_VIDEO }
                .joinToString { group ->
                    val mimeType = group.mediaTrackGroup.getFormat(0).sampleMimeType
                    "$mimeType(supported=${group.isSupported(true)}, selected=${group.isSelected})"
                }
            Logger.logInfo(
                tag = DECODER_LOG_TAG,
                message = "Video tracks: ${videoTracks.ifEmpty { "none" }}, " +
                    "unmapped=${trackSelector.unmappedTrackCount(C.TRACK_TYPE_VIDEO)}",
            )
        }

        override fun onRenderedFirstFrame(
            eventTime: AnalyticsListener.EventTime,
            output: Any,
            renderTimeMs: Long,
        ) {
            Logger.logInfo(
                tag = DECODER_LOG_TAG,
                message = "Rendered first frame with video=${decoderManager.activeVideoMode}",
            )
            val player = mediaSession?.player ?: return
            pendingHdrSwitch?.let { pending ->
                val windowUid = pending.previousWindowUid
                val renderedNewOutput = if (windowUid == null) {
                    val initializedAtMs = pending.decoderInitializedAtMs
                    initializedAtMs != null && renderTimeMs >= initializedAtMs &&
                        eventTime.windowIndex == player.currentMediaItemIndex
                } else {
                    // The replacement source can reuse the decoder.
                    val renderedWindowUid = eventTime.timeline.windowUidAt(eventTime.windowIndex)
                    val currentWindowUid =
                        player.currentTimeline.windowUidAt(player.currentMediaItemIndex)
                    renderedWindowUid != null && renderedWindowUid != windowUid &&
                        renderedWindowUid == currentWindowUid &&
                        renderTimeMs >= pending.startedAtMs
                }
                if (renderedNewOutput) {
                    pending.renderedFrame = true
                }
            }
            val mode = player.currentMediaItem?.videoDecoderBackend ?: return
            val activeMode = decoderManager.activeVideoMode?.playerMode()
            if (eventTime.timeline == player.currentTimeline &&
                eventTime.windowIndex == player.currentMediaItemIndex &&
                renderTimeMs >= (videoDecoderSelectionTimeMs ?: 0L) &&
                (activeMode == DecoderMode.FFMPEG) == (mode == DecoderMode.FFMPEG)
            ) {
                decoderRecoveryManager.onVideoReady(mode)
            }
        }

        override fun onPlayerError(
            eventTime: AnalyticsListener.EventTime,
            error: PlaybackException,
        ) {
            Logger.logError(
                tag = DECODER_LOG_TAG,
                message = "Player error with requestedVideo=${decoderManager.videoMode}, " +
                    "activeVideo=${decoderManager.activeVideoMode}, " +
                    "requestedAudio=${decoderManager.audioMode}, " +
                    "activeAudio=$activeAudioMode: ${error.message}",
            )
        }
    }

    private val playbackStateListener = object : Player.Listener {
        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            overlayAvailable.value = !timeline.isEmpty ||
                mediaSession?.sessionExtras?.getBoolean(
                    CustomCommands.SESSION_RELEASE_BLOCKED_KEY,
                ) ==
                true
            val player = mediaSession?.player as? ExoPlayer ?: return
            // Autoplay controls the implicit folder queue; explicitly chosen playlists play in full.
            player.pauseAtEndOfMediaItems = !playerPreferences.autoplay &&
                player.currentMediaItem?.isExplicitPlaylistItem != true
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            super.onMediaItemTransition(
                mediaItem,
                reason,
            )
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT) return
            clearResumePrompt()
            val offerResumePrompt = resumePromptRequest == playbackRequestGeneration &&
                reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED
            resumePromptRequest = null
            val sourceReload =
                mediaItem?.mediaId == pendingSourceReloadId && pendingSourceReloadId != null
            pendingSourceReloadId = null
            if (!sourceReload) {
                pendingHdrSwitch = null
                decoderRecoveryManager.onMediaItemChanged(
                    audioMode = mediaItem?.mediaMetadata?.audioDecoderMode ?: DecoderMode.AUTO,
                )
                videoDecoderSelectionTimeMs = null
                ffmpegReaderFailed = false
                keepStreamingMatroskaReader = false
            }
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                mediaSession?.player?.let { player ->
                    progressivePlaybackStart.resolve(
                        player,
                        automaticTransition = true,
                    )
                }
            }
            restoreDecoderChoices(mediaItem)
            isMediaItemReady = false
            loadArtworkForCurrentMediaItem()
            mediaItem?.mediaMetadata?.let { metadata ->
                mediaSession?.player?.run {
                    playerSpecificSubtitleDelayMilliseconds =
                        metadata.subtitleDelayMilliseconds ?: 0L
                    playerSpecificSubtitleSpeed = metadata.subtitleSpeed ?: 1f
                }

                val resume = playerPreferences.resume
                val position = metadata.positionMs
                if (!sourceReload && position != null &&
                    (mediaItem.hasApiPosition || resume != Resume.NO)
                ) {
                    val player = mediaSession?.player ?: return
                    if (mediaItem.rangeProbeUri() != null &&
                        player.resolvedWindowIsSeekable() == false
                    ) {
                        return@let
                    }
                    if (offerResumePrompt && resume == Resume.ASK &&
                        !mediaItem.hasApiPosition && position > 0L
                    ) {
                        pendingResumePrompt = playbackRequestGeneration
                    }
                    player.seekToExactPosition(positionMs = position)
                }
            }
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            super.onPositionDiscontinuity(
                oldPosition,
                newPosition,
                reason,
            )
            val oldMediaItem = oldPosition.mediaItem ?: return

            when (reason) {
                DISCONTINUITY_REASON_SEEK,
                DISCONTINUITY_REASON_AUTO_TRANSITION,
                -> {
                    if (newPosition.mediaItem == null || oldMediaItem == newPosition.mediaItem) {
                        return
                    }

                    val updatedPosition =
                        oldPosition.positionMs.takeIf { reason == DISCONTINUITY_REASON_SEEK }
                            ?: C.TIME_UNSET
                    mediaSession?.player?.replaceMediaItem(
                        oldPosition.mediaItemIndex,
                        oldMediaItem.copy(positionMs = updatedPosition),
                    )
                    serviceScope.launch {
                        mediaRepository.updateMediumPosition(
                            uri = oldMediaItem.mediaId,
                            position = updatedPosition,
                        )
                    }
                }

                DISCONTINUITY_REASON_REMOVE -> {
                    serviceScope.launch {
                        val durationMs = oldMediaItem.mediaMetadata.durationMs
                        val isAtEnd =
                            durationMs != null && oldPosition.positionMs >= durationMs - 1000
                        mediaRepository.updateMediumPosition(
                            uri = oldMediaItem.mediaId,
                            position = if (isAtEnd) C.TIME_UNSET else oldPosition.positionMs,
                        )
                    }
                }

                else -> return
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            super.onTracksChanged(tracks)
            if (mediaSession?.player?.deviceInfo?.playbackType ==
                DeviceInfo.PLAYBACK_TYPE_REMOTE
            ) {
                return
            }
            serviceScope.launch {
                mediaSession?.player?.currentTracks?.let(block = ::handleUnsupportedTracks)
            }
            if (!isMediaItemReady && tracks.groups.isNotEmpty()) {
                isMediaItemReady = true

                val player = mediaSession?.player ?: return
                val pending = pendingAudioSelection
                pendingAudioSelection = null
                if (pending != null && pending.first == player.currentMediaItem?.mediaId) {
                    val audioIndex =
                        player.currentMediaItem?.mediaMetadata?.externalAudio.orEmpty().indexOf(
                            pending.second,
                        )
                    val trackIndex = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
                        .indexOfFirst { it.mediaTrackGroup.externalAudioIndex == audioIndex }
                    if (audioIndex >= 0 && trackIndex >= 0) {
                        player.switchTrack(
                            C.TRACK_TYPE_AUDIO,
                            trackIndex = trackIndex,
                        )
                    }
                }
                if (!playerPreferences.rememberSelections) return
                mediaSession?.player?.mediaMetadata?.audioTrackIndex?.takeIf {
                    pending == null
                }?.let {
                    mediaSession?.player?.switchTrack(
                        C.TRACK_TYPE_AUDIO,
                        trackIndex = it,
                    )
                }
                mediaSession?.player?.mediaMetadata?.subtitleTrackIndex?.let {
                    mediaSession?.player?.switchTrack(
                        C.TRACK_TYPE_TEXT,
                        trackIndex = it,
                    )
                }
            }
        }

        override fun onTrackSelectionParametersChanged(parameters: TrackSelectionParameters) {
            super.onTrackSelectionParametersChanged(parameters)
            val player = mediaSession?.player ?: return
            if (player.deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE) return
            val currentMediaItem = player.currentMediaItem ?: return

            val audioTrackIndex = player.getManuallySelectedTrackIndex(C.TRACK_TYPE_AUDIO)
            val subtitleTrackIndex = player.getManuallySelectedTrackIndex(C.TRACK_TYPE_TEXT)

            if (audioTrackIndex != null) {
                serviceScope.launch {
                    mediaRepository.updateMediumAudioTrack(
                        uri = currentMediaItem.mediaId,
                        audioTrackIndex = audioTrackIndex,
                    )
                }
            }

            if (subtitleTrackIndex != null) {
                serviceScope.launch {
                    mediaRepository.updateMediumSubtitleTrack(
                        uri = currentMediaItem.mediaId,
                        subtitleTrackIndex = subtitleTrackIndex,
                    )
                }
            }

            player.replaceMediaItem(
                player.currentMediaItemIndex,
                currentMediaItem.copy(
                    audioTrackIndex = audioTrackIndex,
                    subtitleTrackIndex = subtitleTrackIndex,
                ),
            )
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            super.onPlaybackStateChanged(playbackState)

            val player = mediaSession?.player
            player?.let {
                progressivePlaybackStart.onPlaybackStateChanged(
                    it,
                    playbackState,
                )
            }
            val shouldResetTrackSelectionParameters = playbackState == Player.STATE_ENDED ||
                (
                    playbackState == Player.STATE_IDLE &&
                        player?.mediaItemCount == 0
                    )
            if (playbackState == Player.STATE_READY) {
                decoderRecoveryManager.onDecoderInitialized(DecoderTrackType.VIDEO)
            }
            if (shouldResetTrackSelectionParameters) {
                pendingHdrSwitch = null
                mediaSession?.player?.trackSelectionParameters = TrackSelectionParameters.DEFAULT
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            clearResumePrompt()
            pendingHdrSwitch = null
            val player = mediaSession?.player
            val item = player?.currentMediaItem
            val primaryParserError = item != null &&
                item.copy(videoDecoderMode = DecoderMode.HW_PLUS).usesFfmpegExtractor &&
                item.hasPrimaryParserError(error)
            if (primaryParserError && item != null && !item.usesFfmpegExtractor &&
                !ffmpegReaderFailed && item.mediaMetadata.videoDecoderMode == DecoderMode.FFMPEG
            ) {
                keepStreamingMatroskaReader = false
                reloadSource(item.copy(ffmpegExtraction = true))
                player.prepare()
                return
            }
            val trackType = when {
                error.isDecoderFailure -> error.decoderTrackType()
                primaryParserError -> DecoderTrackType.VIDEO
                else -> null
            }
            val rejectedFfmpegReader = primaryParserError && item?.usesFfmpegExtractor == true
            if (rejectedFfmpegReader) ffmpegReaderFailed = true
            if (trackType == null) {
                decoderRecoveryManager.onNonDecoderError()
                publishDecoderState()
                return
            }
            handleDecoderFailure(
                trackType = trackType,
                failedFormat = (error as? ExoPlaybackException)
                    ?.rendererFormat?.takeIf { error.isDecoderFailure },
                retrySoftwareReader =
                    rejectedFfmpegReader && item?.videoDecoderBackend == DecoderMode.FFMPEG,
                initializing =
                    error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
                        !isMediaItemReady,
            )
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            super.onPlayWhenReadyChanged(
                playWhenReady,
                reason,
            )

            if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) {
                if (mediaSession?.player?.repeatMode != Player.REPEAT_MODE_OFF) {
                    mediaSession?.player?.seekTo(0)
                    mediaSession?.player?.play()
                    return
                }
                mediaSession?.run {
                    player.clearMediaItems()
                    player.stop()
                }
                stopSelf()
            }
        }

        override fun onEvents(player: Player, events: Player.Events) {
            if (events.containsAny(
                    Player.EVENT_TIMELINE_CHANGED,
                    Player.EVENT_MEDIA_ITEM_TRANSITION,
                )
            ) {
                progressivePlaybackStart.resolve(player)
            }
            // Consecutive items can reuse the renderer without another first-frame callback.
            if (player.playbackState != Player.STATE_READY ||
                !events.containsAny(
                    Player.EVENT_MEDIA_ITEM_TRANSITION,
                    Player.EVENT_PLAYBACK_STATE_CHANGED,
                )
            ) {
                return
            }
            val currentMediaItem = player.currentMediaItem ?: return
            showResumePromptIfSeekable(player)
            val duration = player.duration.validDurationOrNull()
            // Update the media metadata duration so that it will be used later in position discontinuity handling
            player.replaceMediaItem(
                player.currentMediaItemIndex,
                currentMediaItem.copy(durationMs = duration ?: 0),
            )

            serviceScope.launch {
                mediaRepository.updateMediumLastPlayedTime(
                    uri = currentMediaItem.mediaId,
                    lastPlayedTime = System.currentTimeMillis(),
                    duration = duration,
                )
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            super.onIsPlayingChanged(isPlaying)
            val player = mediaSession?.player ?: return
            val mediaId = player.currentMediaItem?.mediaId ?: return
            val position = if (player.playbackState == Player.STATE_ENDED) {
                C.TIME_UNSET
            } else {
                player.currentPosition
            }
            serviceScope.launch {
                mediaRepository.updateMediumPosition(
                    mediaId,
                    position,
                )
            }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            super.onRepeatModeChanged(repeatMode)
            serviceScope.launch {
                preferencesRepository.updatePlayerPreferences {
                    it.copy(
                        loopMode = when (repeatMode) {
                            Player.REPEAT_MODE_OFF -> LoopMode.OFF
                            Player.REPEAT_MODE_ONE -> LoopMode.ONE
                            Player.REPEAT_MODE_ALL -> LoopMode.ALL
                            else -> LoopMode.OFF
                        },
                    )
                }
            }
        }

        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            super.onAudioSessionIdChanged(audioSessionId)
            if (!playerPreferences.enableVolumeBoost) return
            if (audioSessionId == C.AUDIO_SESSION_ID_UNSET) return
            try {
                loudnessEnhancer?.release()
                loudnessEnhancer = LoudnessEnhancer(audioSessionId)
                if (currentVolumeGain > 0) {
                    setEnhancerTargetGain(gain = currentVolumeGain)
                }
            } catch (e: Exception) {
                e.printStackTrace()
                loudnessEnhancer = null
            }
        }
    }

    private fun setEnhancerTargetGain(gain: Int) {
        val enhancer = loudnessEnhancer ?: return

        try {
            enhancer.setTargetGain(gain)
            enhancer.enabled = gain > 0
            currentVolumeGain = enhancer.targetGain.toInt()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private val playbackAudioAttributes = AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
        .build()

    private fun applyQueuePreferences(player: ExoPlayer) {
        val preferences = playerPreferences
        player.setAudioAttributes(
            playbackAudioAttributes,
            preferences.requireAudioFocus,
        )
        player.setHandleAudioBecomingNoisy(preferences.pauseOnHeadsetDisconnect)
        trackSelector.setParameters(
            trackSelector.buildUponParameters()
                .setTunnelingEnabled(preferences.enableTunneledPlayback)
                .setPreferredAudioLanguage(preferences.preferredAudioLanguage)
                .setPreferredTextLanguage(preferences.preferredSubtitleLanguage),
        )
        if (player.mediaItemCount == 0 &&
            (sessionAdjustmentsNeedReset || player.playbackParameters.speed == defaultSessionSpeed)
        ) {
            resetSessionAdjustments(player)
        }
    }

    private fun resetSessionAdjustments(player: ExoPlayer) {
        sessionAdjustmentsNeedReset = false
        defaultSessionSpeed = playerPreferences.defaultPlaybackSpeed
        player.setPlaybackSpeed(defaultSessionSpeed)
        setEnhancerTargetGain(0)
        currentVolumeGain = 0
    }

    private val mediaSessionCallback = object : MediaSession.Callback {
        override fun onConnectAsync(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): ListenableFuture<MediaSession.ConnectionResult> = Futures.immediateFuture(
            MediaSession.ConnectionResult.accept(
                MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                    .buildUpon()
                    .addSessionCommands(customCommands)
                    .build(),
                MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS,
            ),
        )

        override fun onSetMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
            startIndex: Int,
            startPositionMs: Long,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            invalidateDismissal()
            castOutput?.stop()
            if (mediaItems.isNotEmpty()) {
                (mediaSession.player as? ExoPlayer)?.let(
                    ::applyQueuePreferences,
                )
            }
            cancelPendingMediaItems()
            val generation = ++playbackRequestGeneration
            clearResumePrompt()
            resumePromptRequest = null
            val request = serviceScope.future {
                val updatedMediaItems = withContext(Dispatchers.Default) {
                    updatedMediaItemsWithMetadata(mediaItems = mediaItems)
                }
                if (generation == playbackRequestGeneration && controller.uid == Process.myUid() &&
                    startPositionMs == C.TIME_UNSET
                ) {
                    resumePromptRequest = generation
                }
                MediaSession.MediaItemsWithStartPosition(
                    updatedMediaItems,
                    startIndex,
                    startPositionMs,
                )
            }
            pendingMediaItemsRequest = request
            request.addListener(
                {
                    if (pendingMediaItemsRequest === request) pendingMediaItemsRequest = null
                },
                MoreExecutors.directExecutor(),
            )
            return request
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> = serviceScope.future(Dispatchers.Default) {
            val updatedMediaItems = updatedMediaItemsWithMetadata(mediaItems = mediaItems)
            return@future updatedMediaItems.toMutableList()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> = serviceScope.future {
            val command = CustomCommands.fromSessionCommand(sessionCommand = customCommand)
                ?: return@future SessionResult(SessionError.ERROR_BAD_VALUE)

            when (command) {
                CustomCommands.GET_VIDEO_ZOOM, CustomCommands.SET_VIDEO_ZOOM -> {
                    if (controller.uid != Process.myUid()) {
                        return@future SessionResult(SessionError.ERROR_PERMISSION_DENIED)
                    }
                    val player = session.player
                    val mediaId = args.getString(CustomCommands.VIDEO_ZOOM_MEDIA_ID_KEY)
                        ?: args.getString(CustomCommands.SUBTITLE_TIMING_ITEM_ID_KEY)
                    val item = player.currentMediaItem?.takeIf { it.mediaId == mediaId }
                        ?: return@future SessionResult(SessionError.ERROR_INVALID_STATE)

                    if (command == CustomCommands.GET_VIDEO_ZOOM) {
                        return@future SessionResult(
                            SessionResult.RESULT_SUCCESS,
                            Bundle().apply {
                                putFloat(
                                    CustomCommands.VIDEO_ZOOM_KEY,
                                    item.mediaMetadata.videoZoom ?: 1f,
                                )
                            },
                        )
                    }

                    val zoom = args.getFloat(CustomCommands.VIDEO_ZOOM_KEY)
                    if (zoom !in VideoZoomRange) {
                        return@future SessionResult(SessionError.ERROR_BAD_VALUE)
                    }
                    player.replaceMediaItem(
                        player.currentMediaItemIndex,
                        item.copy(videoZoom = zoom),
                    )
                    mediaRepository.updateMediumZoom(
                        uri = item.mediaId,
                        zoom = zoom,
                    )
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.SET_QUEUE_SHUFFLE_ENABLED -> {
                    if (controller.uid != Process.myUid()) {
                        return@future SessionResult(SessionError.ERROR_PERMISSION_DENIED)
                    }
                    val player = session.player
                    if (!player.isCommandAvailable(Player.COMMAND_SET_SHUFFLE_MODE)) {
                        return@future SessionResult(SessionError.ERROR_INVALID_STATE)
                    }
                    val enabled = args.getBoolean(CustomCommands.QUEUE_SHUFFLE_ENABLED_KEY)
                    if (player is ExoPlayer) {
                        player.applyQueueShuffle(enabled)
                    } else {
                        player.shuffleModeEnabled = enabled
                    }
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.EDIT_SHUFFLED_QUEUE -> {
                    if (controller.uid != Process.myUid()) {
                        return@future SessionResult(SessionError.ERROR_PERMISSION_DENIED)
                    }
                    val player = session.player as? ExoPlayer
                        ?: return@future SessionResult(SessionError.ERROR_INVALID_STATE)
                    val restoredItem = args.shuffledQueueRestoredItem()?.let { item ->
                        withContext(Dispatchers.Default) {
                            updatedMediaItemsWithMetadata(listOf(item)).single()
                        }
                    }
                    if (mediaSession !== session || session.player !== player) {
                        return@future SessionResult(SessionError.ERROR_INVALID_STATE)
                    }
                    return@future SessionResult(
                        if (player.applyShuffledQueueEdit(
                                args,
                                restoredItem,
                            )
                        ) {
                            SessionResult.RESULT_SUCCESS
                        } else {
                            SessionError.ERROR_INVALID_STATE
                        },
                    )
                }

                CustomCommands.RESOLVE_RESUME_PROMPT -> {
                    if (controller.uid != Process.myUid()) {
                        return@future SessionResult(SessionError.ERROR_PERMISSION_DENIED)
                    }
                    val id = args.resumePromptId()
                    if (id == null || id != playbackRequestGeneration ||
                        id != session.sessionExtras.resumePromptId()
                    ) {
                        return@future SessionResult(SessionError.ERROR_INVALID_STATE)
                    }
                    val player = session.player
                    clearResumePrompt()
                    if (args.getBoolean(CustomCommands.RESUME_START_OVER_KEY) &&
                        player.isCurrentMediaItemSeekable
                    ) {
                        player.seekTo(0)
                    }
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.CONNECT_DIRECT_CAST, CustomCommands.CANCEL_CAST,
                CustomCommands.RETRY_CAST, CustomCommands.PLAY_ON_PHONE,
                -> {
                    if (controller.uid != Process.myUid()) {
                        return@future SessionResult(SessionError.ERROR_PERMISSION_DENIED)
                    }
                    val output =
                        castOutput ?: return@future SessionResult(SessionError.ERROR_INVALID_STATE)
                    when (command) {
                        CustomCommands.CONNECT_DIRECT_CAST -> {
                            val device = CastEndpoint.from(args)
                                ?: return@future SessionResult(SessionError.ERROR_BAD_VALUE)
                            if (!output.connect(device)) {
                                return@future SessionResult(SessionError.ERROR_INVALID_STATE)
                            }
                        }

                        CustomCommands.RETRY_CAST -> output.retry()

                        else -> if (args.getBoolean(CustomCommands.REPLACE_CAST_QUEUE_KEY)) {
                            output.stop()
                        } else {
                            output.playOnPhone()
                        }
                    }
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.DISMISS_PLAYBACK, CustomCommands.UNDO_DISMISSAL,
                CustomCommands.SET_AUDIO_OUTPUT,
                -> {
                    if (controller.uid != Process.myUid()) {
                        return@future SessionResult(SessionError.ERROR_PERMISSION_DENIED)
                    }
                    return@future when (command) {
                        CustomCommands.DISMISS_PLAYBACK -> dismissPlayback(session)

                        CustomCommands.UNDO_DISMISSAL -> undoDismissal(session)

                        else -> setAudioOutput(
                            session,
                            args,
                        )
                    }
                }

                CustomCommands.GET_PLAYBACK_STATS -> {
                    if (controller.uid != Process.myUid()) {
                        return@future SessionResult(SessionError.ERROR_PERMISSION_DENIED)
                    }
                    val player = session.player as? ExoPlayer
                        ?: return@future SessionResult(SessionError.ERROR_INVALID_STATE)
                    return@future SessionResult(
                        SessionResult.RESULT_SUCCESS,
                        player.playbackStats(
                            videoDecoderName,
                            audioDecoderName,
                        ),
                    )
                }

                CustomCommands.ADD_SUBTITLE_TRACK -> {
                    val subtitleUri = args.getString(CustomCommands.SUBTITLE_TRACK_URI_KEY)?.toUri()
                        ?: return@future SessionResult(SessionError.ERROR_BAD_VALUE)

                    val player = session.player as? ExoPlayer
                        ?: return@future SessionResult(SessionError.ERROR_INVALID_STATE)
                    val expectedId = args.getString(CustomCommands.SUBTITLE_MEDIA_ID_KEY)
                    val currentMediaItem = player.currentMediaItem
                        ?.takeIf { expectedId == null || it.mediaId == expectedId }
                        ?: return@future SessionResult(SessionError.ERROR_INVALID_STATE)
                    val generation = playbackRequestGeneration
                    val newSubConfiguration = uriToSubtitleConfiguration(
                        uri = subtitleUri,
                    )
                    val subtitleTrackIndex = player.currentTracks.groups.count {
                        it.type == C.TRACK_TYPE_TEXT && it.isSupported
                    }
                    val position = player.currentPosition
                    if (generation != playbackRequestGeneration || session.player !== player ||
                        player.currentMediaItem?.mediaId != currentMediaItem.mediaId
                    ) {
                        return@future SessionResult(SessionError.ERROR_INVALID_STATE)
                    }
                    player.addAdditionalSubtitleConfiguration(subtitle = newSubConfiguration)
                    mediaRepository.updateMediumPosition(
                        currentMediaItem.mediaId,
                        position,
                    )
                    mediaRepository.updateMediumSubtitleTrack(
                        currentMediaItem.mediaId,
                        subtitleTrackIndex,
                    )
                    mediaRepository.addExternalSubtitleToMedium(
                        currentMediaItem.mediaId,
                        subtitleUri,
                    )
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.ADD_AUDIO_TRACK -> {
                    val uri = args.getString(CustomCommands.AUDIO_TRACK_URI_KEY)?.toUri()
                        ?.takeIf {
                            it.scheme == ContentResolver.SCHEME_CONTENT ||
                                it.scheme == ContentResolver.SCHEME_FILE
                        }
                        ?: return@future SessionResult(SessionError.ERROR_BAD_VALUE)
                    val player = session.player
                    val mediaItem = player.currentMediaItem
                        ?: return@future SessionResult(SessionError.ERROR_INVALID_STATE)
                    val hasAudio = withContext(Dispatchers.IO) {
                        runCatching {
                            contentResolver.openFileDescriptor(
                                uri,
                                "r",
                            )?.use { descriptor ->
                                MediaInfoBuilder().from(
                                    descriptor = descriptor,
                                ).build()?.let { info ->
                                    try {
                                        info.audioStreams.isNotEmpty()
                                    } finally {
                                        info.release()
                                    }
                                }
                            } == true
                        }.getOrDefault(defaultValue = false)
                    }
                    if (!hasAudio) return@future SessionResult(SessionError.ERROR_BAD_VALUE)
                    if (player.currentMediaItem?.mediaId != mediaItem.mediaId) {
                        return@future SessionResult(SessionError.ERROR_INVALID_STATE)
                    }
                    mediaRepository.addExternalAudioToMedium(
                        mediaItem.mediaId,
                        audioUri = uri,
                    )
                    val currentItem =
                        player.currentMediaItem?.takeIf { it.mediaId == mediaItem.mediaId }
                            ?: return@future SessionResult(SessionError.ERROR_INVALID_STATE)
                    val audio = (currentItem.mediaMetadata.externalAudio + uri).distinct()
                    pendingAudioSelection = currentItem.mediaId to uri
                    val updatedItem = currentItem.withExternalAudio(
                        uris = audio,
                    ).copy(positionMs = player.currentPosition)
                    val index = player.currentMediaItemIndex
                    player.addMediaItem(
                        index + 1,
                        updatedItem,
                    )
                    player.seekToExactPosition(
                        mediaItemIndex = index + 1,
                        positionMs = player.currentPosition,
                    )
                    player.removeMediaItem(index)
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.SET_SKIP_SILENCE_ENABLED -> {
                    val enabled = args.getBoolean(CustomCommands.SKIP_SILENCE_ENABLED_KEY)
                    mediaSession?.player?.playerSpecificSkipSilenceEnabled = enabled
                    mediaSession?.sessionExtras =
                        Bundle(mediaSession?.sessionExtras ?: Bundle.EMPTY).apply {
                            putBoolean(
                                CustomCommands.SKIP_SILENCE_ENABLED_KEY,
                                enabled,
                            )
                        }
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.GET_SKIP_SILENCE_ENABLED -> {
                    val enabled = mediaSession?.player?.playerSpecificSkipSilenceEnabled ?: false
                    return@future SessionResult(
                        SessionResult.RESULT_SUCCESS,
                        Bundle().apply {
                            putBoolean(
                                CustomCommands.SKIP_SILENCE_ENABLED_KEY,
                                enabled,
                            )
                        },
                    )
                }

                CustomCommands.SET_IS_SCRUBBING_MODE_ENABLED -> {
                    val enabled = args.getBoolean(CustomCommands.IS_SCRUBBING_MODE_ENABLED_KEY)
                    mediaSession?.player?.setIsScrubbingModeEnabled(enabled = enabled)
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.IS_LOUDNESS_GAIN_SUPPORTED -> {
                    val isSupported = loudnessEnhancer != null
                    return@future SessionResult(
                        SessionResult.RESULT_SUCCESS,
                        Bundle().apply {
                            putBoolean(
                                CustomCommands.IS_LOUDNESS_GAIN_SUPPORTED_KEY,
                                isSupported,
                            )
                        },
                    )
                }

                CustomCommands.SET_LOUDNESS_GAIN -> {
                    val gain = args.getInt(
                        CustomCommands.LOUDNESS_GAIN_KEY,
                        0,
                    )
                    setEnhancerTargetGain(gain = gain)
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.GET_LOUDNESS_GAIN -> {
                    return@future SessionResult(
                        SessionResult.RESULT_SUCCESS,
                        Bundle().apply {
                            putInt(
                                CustomCommands.LOUDNESS_GAIN_KEY,
                                currentVolumeGain,
                            )
                        },
                    )
                }

                CustomCommands.SET_HDR_ENABLED -> {
                    val player = mediaSession?.player as? ExoPlayer
                        ?: return@future SessionResult(SessionResult.RESULT_ERROR_INVALID_STATE)
                    val sourceRange = player.videoFormat?.videoDynamicRange()
                    if (Build.VERSION.SDK_INT < 31 ||
                        decoderManager.activeVideoMode?.playerMode() == DecoderMode.FFMPEG ||
                        sourceRange == null ||
                        sourceRange == VideoDynamicRange.SDR ||
                        !args.containsKey(CustomCommands.HDR_ENABLED_KEY)
                    ) {
                        return@future SessionResult(SessionResult.RESULT_ERROR_BAD_VALUE)
                    }
                    if (pendingHdrSwitch != null ||
                        C.TRACK_TYPE_VIDEO in player.trackSelectionParameters.disabledTrackTypes
                    ) {
                        return@future SessionResult(SessionResult.RESULT_ERROR_INVALID_STATE)
                    }
                    val enabled = args.getBoolean(CustomCommands.HDR_ENABLED_KEY)
                    if (hdrToneMapping.hdrEnabled != enabled) {
                        pendingHdrSwitch = PendingHdrSwitch(
                            sourceRange = sourceRange,
                            outputRange = hdrToneMapping.outputRange,
                            canToggleHdr = true,
                            canConvertDolbyVision = supportsDolbyVisionConversion(
                                player.currentMediaItem,
                                player.videoFormat,
                            ),
                        )
                        hdrToneMapping.setHdrEnabled(enabled)
                        restartVideoForHdrSwitch(player)
                        publishDecoderState()
                    }
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.SET_PLAYBACK_DISPLAY -> {
                    if (controller.uid != Process.myUid()) {
                        return@future SessionResult(SessionError.ERROR_PERMISSION_DENIED)
                    }
                    val previousSupport = lastPlaybackHdrSupport ?: playbackHdrSupport()
                    playbackDisplayId = args.getInt(
                        CustomCommands.PLAYBACK_DISPLAY_ID_KEY,
                        Display.DEFAULT_DISPLAY,
                    )
                    val support = playbackHdrSupport()
                    lastPlaybackHdrSupport = support
                    val player = session.player as? ExoPlayer
                    val item = player?.currentMediaItem
                    val probeChanged = previousSupport.pq != support.pq
                    val conversionChanged = convertDolbyVision &&
                        previousSupport.hdr10PlusFallback != support.hdr10PlusFallback
                    if ((probeChanged || conversionChanged) &&
                        item?.supportsDolbyVisionConversion == true
                    ) {
                        reloadSource(item)
                    }
                    publishDecoderState()
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.SET_DOLBY_VISION_CONVERSION -> {
                    val player = mediaSession?.player as? ExoPlayer
                        ?: return@future SessionResult(SessionResult.RESULT_ERROR_INVALID_STATE)
                    val item = player.currentMediaItem
                        ?: return@future SessionResult(SessionResult.RESULT_ERROR_INVALID_STATE)
                    if (pendingHdrSwitch != null) {
                        return@future SessionResult(SessionResult.RESULT_ERROR_INVALID_STATE)
                    }
                    val format = player.videoFormat
                    if (format == null || !supportsDolbyVisionConversion(
                            item,
                            format,
                        ) ||
                        !args.containsKey(CustomCommands.DOLBY_VISION_CONVERSION_KEY)
                    ) {
                        return@future SessionResult(SessionResult.RESULT_ERROR_BAD_VALUE)
                    }
                    val enabled = args.getBoolean(CustomCommands.DOLBY_VISION_CONVERSION_KEY)
                    if (convertDolbyVision != enabled) {
                        val windowUid = player.currentTimeline.windowUidAt(
                            player.currentMediaItemIndex,
                        )
                            ?: return@future SessionResult(
                                SessionResult.RESULT_ERROR_INVALID_STATE,
                            )
                        val sourceRange = format.videoDynamicRange()
                        val outputRange = hdrToneMapping.outputRange
                        pendingHdrSwitch = PendingHdrSwitch(
                            sourceRange = sourceRange,
                            outputRange = outputRange,
                            canToggleHdr = canToggleHdr(
                                sourceRange,
                                outputRange,
                            ),
                            canConvertDolbyVision = true,
                            previousWindowUid = windowUid,
                        )
                        convertDolbyVision = enabled
                        publishDecoderState()
                        reloadSource(item)
                    }
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.SET_VIDEO_DECODER_MODE -> {
                    val mode = args.decoderMode(CustomCommands.VIDEO_DECODER_MODE_KEY)
                        ?: return@future SessionResult(SessionResult.RESULT_ERROR_BAD_VALUE)
                    val player = mediaSession?.player as? ExoPlayer
                        ?: return@future SessionResult(SessionResult.RESULT_ERROR_INVALID_STATE)
                    val item = player.currentMediaItem
                        ?: return@future SessionResult(SessionResult.RESULT_ERROR_INVALID_STATE)
                    val defaultMode = playerPreferences.defaultVideoDecoderFor(item)
                    val savedDecoder = when (mode.takeUnless { it == defaultMode }) {
                        DecoderMode.HARDWARE -> VideoDecoderPreference.HARDWARE
                        DecoderMode.HW_PLUS -> VideoDecoderPreference.HW_PLUS
                        DecoderMode.FFMPEG -> VideoDecoderPreference.SOFTWARE
                        DecoderMode.AUTO, null -> null
                    }
                    pendingHdrSwitch = null
                    decoderRecoveryManager.onUserSelection(
                        DecoderTrackType.VIDEO,
                        mode = mode,
                        effectiveMode = item.withServiceVideoDecoder(mode).videoDecoderBackend,
                    )
                    videoDecoderSelectionTimeMs = SystemClock.elapsedRealtime()
                    val shouldPrepare = player.playerError != null
                    selectDecoder(
                        DecoderTrackType.VIDEO,
                        mode = mode,
                    )
                    if (shouldPrepare) {
                        player.resetUnseekableProgressivePosition()
                        player.prepare()
                    }
                    serviceScope.launch {
                        handleUnsupportedTrack(
                            player.currentTracks,
                            DecoderTrackType.VIDEO,
                        )
                    }
                    mediaRepository.updateMediumVideoDecoder(
                        uri = item.mediaId,
                        decoder = savedDecoder,
                    )
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.SET_AUDIO_DECODER_MODE -> {
                    val mode = args.decoderMode(CustomCommands.AUDIO_DECODER_MODE_KEY)
                        ?: return@future SessionResult(SessionResult.RESULT_ERROR_BAD_VALUE)
                    val player = mediaSession?.player as? ExoPlayer
                        ?: return@future SessionResult(SessionResult.RESULT_ERROR_INVALID_STATE)
                    decoderRecoveryManager.onUserSelection(
                        DecoderTrackType.AUDIO,
                        mode = mode,
                    )
                    val shouldPrepare = player.playerError != null
                    selectDecoder(
                        DecoderTrackType.AUDIO,
                        mode = mode,
                    )
                    if (shouldPrepare) {
                        player.resetUnseekableProgressivePosition()
                        player.prepare()
                    }
                    serviceScope.launch {
                        handleUnsupportedTrack(
                            player.currentTracks,
                            DecoderTrackType.AUDIO,
                        )
                    }
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.TRY_DECODER_FALLBACK -> {
                    val retry = decoderRecoveryManager.confirmFallback()
                        ?: return@future SessionResult(SessionResult.RESULT_ERROR_INVALID_STATE)
                    if (!retryDecoderWith(retry)) {
                        return@future SessionResult(SessionResult.RESULT_ERROR_INVALID_STATE)
                    }
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.GET_SUBTITLE_DELAY -> {
                    val player = session.player
                    val index = player.findItemIndex(args)
                        ?: return@future SessionResult(SessionResult.RESULT_ERROR_INVALID_STATE)
                    val metadata = player.getMediaItemAt(index).mediaMetadata
                    val active = index == player.currentMediaItemIndex
                    val timing = Bundle().apply {
                        val delay = if (active) {
                            player.playerSpecificSubtitleDelayMilliseconds
                        } else {
                            metadata.subtitleDelayMilliseconds ?: 0L
                        }
                        val speed = if (active) {
                            player.playerSpecificSubtitleSpeed
                        } else {
                            metadata.subtitleSpeed ?: 1f
                        }
                        putLong(
                            CustomCommands.SUBTITLE_DELAY_KEY,
                            delay,
                        )
                        putFloat(
                            CustomCommands.SUBTITLE_SPEED_KEY,
                            speed,
                        )
                    }
                    return@future SessionResult(
                        SessionResult.RESULT_SUCCESS,
                        timing,
                    )
                }

                CustomCommands.GET_SUBTITLE_SPEED -> {
                    val timing = Bundle().apply {
                        putFloat(
                            CustomCommands.SUBTITLE_SPEED_KEY,
                            session.player.playerSpecificSubtitleSpeed,
                        )
                    }
                    return@future SessionResult(
                        SessionResult.RESULT_SUCCESS,
                        timing,
                    )
                }

                CustomCommands.SET_SUBTITLE_DELAY, CustomCommands.SET_SUBTITLE_SPEED -> {
                    val player = session.player
                    val itemId = args.getString(CustomCommands.SUBTITLE_TIMING_ITEM_ID_KEY)
                    val active = itemId == null || itemId == player.currentMediaItem?.mediaId
                    val isDelay = command == CustomCommands.SET_SUBTITLE_DELAY
                    val saveKey = if (isDelay) {
                        CustomCommands.SAVE_SUBTITLE_DELAY_KEY
                    } else {
                        CustomCommands.SAVE_SUBTITLE_SPEED_KEY
                    }
                    val save = args.getBoolean(
                        saveKey,
                        true,
                    )
                    if (!active &&
                        !save
                    ) {
                        return@future SessionResult(SessionResult.RESULT_ERROR_INVALID_STATE)
                    }
                    val delay = args.getLong(CustomCommands.SUBTITLE_DELAY_KEY)
                    val speed = args.getFloat(
                        CustomCommands.SUBTITLE_SPEED_KEY,
                        1f,
                    ).coerceIn(
                        0.1f,
                        10f,
                    )
                    if (active) {
                        if (isDelay) {
                            player.playerSpecificSubtitleDelayMilliseconds = delay
                        } else {
                            player.playerSpecificSubtitleSpeed = speed
                        }
                    }
                    if (save) {
                        player.updateItemMetadata(itemId) { item ->
                            if (isDelay) {
                                item.copy(
                                    subtitleDelayMilliseconds = delay,
                                )
                            } else {
                                item.copy(subtitleSpeed = speed)
                            }
                        }
                    }
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.START_BACKGROUND_PLAYBACK -> {
                    return@future startBackgroundPlayback(
                        session,
                        args,
                    )
                }

                CustomCommands.SET_SLEEP_TIMER -> {
                    if (controller.uid != Process.myUid()) {
                        return@future SessionResult(SessionError.ERROR_PERMISSION_DENIED)
                    }
                    val minutes = args.getInt(
                        CustomCommands.SLEEP_TIMER_MINUTES_KEY,
                        -1,
                    )
                    if (minutes !in
                        0..180
                    ) {
                        return@future SessionResult(SessionError.ERROR_BAD_VALUE)
                    }
                    setSleepTimer(minutes)
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.STOP_PLAYER_SESSION -> {
                    savePositionAndStopSession()
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }
            }
        }
    }

    private fun setSleepTimer(minutes: Int) {
        sleepTimer?.cancel()
        sleepTimer = null
        val duration = minutes * 60_000L
        sleepTimerDeadline.value = if (minutes > 0) SystemClock.elapsedRealtime() + duration else 0
        if (minutes > 0) {
            sleepTimer = serviceScope.launch {
                delay(duration)
                sleepTimerDeadline.value = 0L
                sleepTimer = null
                mediaSession?.player?.pause()
            }
        }
    }

    private suspend fun startBackgroundPlayback(
        session: MediaSession,
        args: Bundle,
    ): SessionResult {
        val requestGeneration = ++playbackRequestGeneration
        val items = try {
            val binder = args.getBinder(CustomCommands.BACKGROUND_MEDIA_ITEMS_KEY)
                ?: return SessionResult(SessionError.ERROR_BAD_VALUE)
            withContext(Dispatchers.Default) {
                BundleListRetriever.getList(binder).map { MediaItem.fromBundle(it) }
            }
        } catch (error: Exception) {
            if (error is kotlinx.coroutines.CancellationException) throw error
            return SessionResult(SessionError.ERROR_BAD_VALUE)
        }
        val index = args.getInt(
            CustomCommands.BACKGROUND_START_INDEX_KEY,
            0,
        )
        val position = args.getLong(
            CustomCommands.BACKGROUND_START_POSITION_KEY,
            C.TIME_UNSET,
        )

        @Suppress("DEPRECATION")
        val speed = (args.get(CustomCommands.PLAYBACK_SPEED_KEY) as? Number)?.toFloat()
        if (items.isEmpty() || index !in items.indices ||
            items.any { it.localConfiguration?.uri == null } ||
            (position < 0 && position != C.TIME_UNSET) ||
            (
                args.containsKey(CustomCommands.PLAYBACK_SPEED_KEY) &&
                    (speed == null || !speed.isFinite() || speed <= 0)
                )
        ) {
            return SessionResult(SessionError.ERROR_BAD_VALUE)
        }
        if (requestGeneration != playbackRequestGeneration || mediaSession !== session) {
            return SessionResult(SessionError.ERROR_INVALID_STATE)
        }
        cancelPendingMediaItems()
        val generation = ++playbackRequestGeneration
        val updatedItems = withContext(Dispatchers.Default) {
            updatedMediaItemsWithMetadata(items)
        }
        if (generation != playbackRequestGeneration || mediaSession !== session) {
            return SessionResult(SessionError.ERROR_INVALID_STATE)
        }
        invalidateDismissal()
        castOutput?.stop()
        (session.player as? ExoPlayer)?.let(::applyQueuePreferences)
        return session.player.run {
            setMediaItems(
                updatedItems,
                index,
                position,
            )
            speed?.let(::setPlaybackSpeed)
            prepare()
            play()
            SessionResult(
                SessionResult.RESULT_SUCCESS,
                Bundle().apply {
                    putString(
                        CustomCommands.BACKGROUND_MEDIA_URI_KEY,
                        currentMediaItem?.localConfiguration?.uri?.toString(),
                    )
                    putLong(
                        CustomCommands.BACKGROUND_POSITION_KEY,
                        currentPosition,
                    )
                    putLong(
                        CustomCommands.BACKGROUND_DURATION_KEY,
                        duration,
                    )
                },
            )
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_RETAIN_PLAYBACK_GRANTS) {
            // A stop may arrive between the handoff acknowledgement and grant delivery.
            if (mediaSession?.player?.currentMediaItem == null && dismissedPlayback == null) {
                stopSelf(startId)
            }
            // Keep the grant-bearing start record until stop so Android can revoke its grants.
            return START_REDELIVER_INTENT
        }
        return super.onStartCommand(
            intent,
            flags,
            startId,
        )
    }

    override fun onCreate() {
        super.onCreate()
        decoderManager = DecoderManager()
        val renderersFactory = object : NextRenderersFactory(applicationContext) {
            override fun getCodecAdapterFactory(): MediaCodecAdapter.Factory =
                hdrToneMapping.codecFactory(super.getCodecAdapterFactory())

            override fun buildVideoRenderers(
                context: Context,
                extensionRendererMode: Int,
                mediaCodecSelector: MediaCodecSelector,
                enableDecoderFallback: Boolean,
                eventHandler: Handler,
                eventListener: VideoRendererEventListener,
                allowedVideoJoiningTimeMs: Long,
                out: ArrayList<Renderer>,
            ) {
                super.buildVideoRenderers(
                    context,
                    extensionRendererMode,
                    mediaCodecSelector,
                    enableDecoderFallback,
                    eventHandler,
                    eventListener,
                    allowedVideoJoiningTimeMs,
                    out,
                )
                val index = out.indexOfFirst { it is MediaCodecVideoRenderer }
                if (index < 0) return
                out[index] = object : ForwardingRenderer(out[index]) {
                    override fun disable() {
                        super.disable()
                        hdrToneMapping.onVideoStreamChanged()
                    }

                    override fun replaceStream(
                        formats: Array<Format>,
                        stream: SampleStream,
                        startPositionUs: Long,
                        offsetUs: Long,
                        mediaPeriodId: MediaSource.MediaPeriodId,
                    ) {
                        hdrToneMapping.onVideoStreamChanged()
                        super.replaceStream(
                            formats,
                            stream,
                            startPositionUs,
                            offsetUs,
                            mediaPeriodId,
                        )
                    }
                }
            }
        }.setDecoderManager(decoderManager = decoderManager)

        trackSelector = DefaultTrackSelector(applicationContext).apply {
            setParameters(
                buildUponParameters()
                    .setTunnelingEnabled(playerPreferences.enableTunneledPlayback)
                    .setPreferredAudioLanguage(playerPreferences.preferredAudioLanguage)
                    .setPreferredTextLanguage(playerPreferences.preferredSubtitleLanguage),
            )
        }

        val player = ExoPlayer.Builder(applicationContext)
            .setRenderersFactory(renderersFactory)
            .setTrackSelector(trackSelector)
            .setSeekParameters(seekParameters(playerPreferences.enableFastSeeking))
            .setMediaSourceFactory(
                ExternalAudioMediaSourceFactory(
                    ApiMediaSourceFactory(
                        context = applicationContext,
                        dataSourceFactory = dataSourceFactory,
                        applyEmbeddedStyles = { playerPreferences.applyEmbeddedStyles },
                        subtitleTextEncoding = { playerPreferences.subtitleTextEncoding },
                        convertDolbyVision = { convertDolbyVision && supportsHdr10PlusFallback() },
                        probeDolbyVision = { playbackHdrSupport().pq },
                        onNativeHdr10PlusDetected = {
                            serviceScope.launch { publishDecoderState() }
                        },
                    ),
                ),
            )
            .setAudioAttributes(
                playbackAudioAttributes,
                playerPreferences.requireAudioFocus,
            )
            .setHandleAudioBecomingNoisy(playerPreferences.pauseOnHeadsetDisconnect)
            .build()
            .also {
                resetSessionAdjustments(it)
                it.addListener(playbackStateListener)
                it.pauseAtEndOfMediaItems = !playerPreferences.autoplay
                it.repeatMode = when (playerPreferences.loopMode) {
                    LoopMode.OFF -> Player.REPEAT_MODE_OFF
                    LoopMode.ONE -> Player.REPEAT_MODE_ONE
                    LoopMode.ALL -> Player.REPEAT_MODE_ALL
                }
            }

        castOutput = PlaybackOutput(
            context = this,
            dataSourceFactory = dataSourceFactory,
            localPlayer = player,
            subtitleTextEncoding = { playerPreferences.subtitleTextEncoding },
            onPlayerChanged = { output ->
                mediaSession?.let { session ->
                    session.player.removeListener(playbackStateListener)
                    session.player = output
                    output.addListener(playbackStateListener)
                }
            },
            onPresentationChanged = { presentation ->
                mediaSession?.let { session ->
                    session.sessionExtras = Bundle(session.sessionExtras).apply {
                        presentation.writeTo(this)
                        if (presentation.connection == PlaybackConnection.CAST) {
                            putParcelable(
                                CustomCommands.CAST_PLATFORM_TOKEN_KEY,
                                session.platformToken,
                            )
                        } else {
                            remove(CustomCommands.CAST_PLATFORM_TOKEN_KEY)
                        }
                    }
                }
            },
        )

        serviceScope.launch {
            preferencesRepository.playerPreferences
                .map { it.enableFastSeeking }
                .distinctUntilChanged()
                .collect { player.setSeekParameters(seekParameters(it)) }
        }
        decoderManager.attach(player = player)
        player.addAnalyticsListener(decoderAnalyticsListener)

        try {
            mediaSession = MediaSession.Builder(
                this,
                player,
            ).apply {
                // Some Android 15 ROMs recycle shared artwork when resizing it above 500px.
                setBitmapLoader(
                    SizeLimitedBitmapLoader(
                        DataSourceBitmapLoader.Builder(this@PlayerService)
                            .setMaximumOutputDimension(MAX_SESSION_ARTWORK_SIZE * 2 - 1)
                            .build(),
                        MAX_SESSION_ARTWORK_SIZE,
                        false,
                    ),
                )
                setSessionActivity(
                    PendingIntent.getActivity(
                        this@PlayerService,
                        0,
                        expandedPlaybackIntent(),
                        PendingIntent.FLAG_IMMUTABLE,
                    ),
                )
                setCallback(mediaSessionCallback)
                setCustomLayout(
                    listOf(
                        CommandButton.Builder(ICON_UNDEFINED)
                            .setCustomIconResId(coreUiR.drawable.ic_close)
                            .setDisplayName(
                                ContextCompat.getString(
                                    this@PlayerService,
                                    coreUiR.string.stop_player_session,
                                ),
                            )
                            .setSessionCommand(CustomCommands.STOP_PLAYER_SESSION.sessionCommand)
                            .setEnabled(true)
                            .build(),
                    ),
                )
            }.build()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (dismissedPlayback != null) return
        val player = mediaSession?.player ?: return
        if (!player.playWhenReady || player.mediaItemCount == 0 ||
            player.playbackState == Player.STATE_ENDED
        ) {
            serviceScope.launch { savePositionAndStopSession() }
        }
    }

    private fun setSessionReleaseBlocked(blocked: Boolean) {
        mediaSession?.let { session ->
            session.sessionExtras = Bundle(session.sessionExtras).apply {
                putBoolean(
                    CustomCommands.SESSION_RELEASE_BLOCKED_KEY,
                    blocked,
                )
            }
            overlayAvailable.value = blocked || session.player.mediaItemCount > 0
        }
    }

    private fun invalidateDismissal() {
        dismissalExpiry?.cancel()
        dismissalExpiry = null
        dismissedPlayback = null
        dismissalDeadline = 0L
        setSessionReleaseBlocked(false)
    }

    private fun dismissPlayback(session: MediaSession): SessionResult {
        if (session.player.currentMediaItem == null) {
            return SessionResult(SessionError.ERROR_INVALID_STATE)
        }
        invalidateDismissal()
        cancelPendingMediaItems()
        val generation = ++playbackRequestGeneration
        val presentation = PlaybackPresentation.from(session.sessionExtras)
        setSessionReleaseBlocked(true)
        val wasPlaying = session.player.playWhenReady
        // Switch to the retained phone queue at the receiver's current position.
        castOutput?.stop()
        val saved = playbackTransferState(session.player).buildUpon()
            .setPlayWhenReady(presentation.connection == PlaybackConnection.LOCAL && wasPlaying)
            .build()
        dismissedPlayback = saved
        sessionAdjustmentsNeedReset = true
        val deadline = SystemClock.elapsedRealtime() + 4_000
        dismissalDeadline = deadline
        session.player.pause()
        session.player.clearMediaItems()
        session.player.stop()
        dismissalExpiry = serviceScope.launch {
            try {
                delay((deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0))
                if (generation == playbackRequestGeneration && session.player.mediaItemCount == 0) {
                    stopSelf()
                }
            } finally {
                if (generation == playbackRequestGeneration) {
                    dismissedPlayback = null
                    dismissalDeadline = 0
                    dismissalExpiry = null
                    setSessionReleaseBlocked(false)
                }
            }
        }
        return SessionResult(
            SessionResult.RESULT_SUCCESS,
            Bundle().apply {
                putLong(
                    CustomCommands.DISMISSAL_DEADLINE_KEY,
                    deadline,
                )
            },
        )
    }

    private fun undoDismissal(session: MediaSession): SessionResult {
        val saved = dismissedPlayback ?: return SessionResult(SessionError.ERROR_INVALID_STATE)
        if (SystemClock.elapsedRealtime() >= dismissalDeadline) {
            return SessionResult(SessionError.ERROR_INVALID_STATE)
        }
        playbackRequestGeneration++
        try {
            saved.setToPlayer(session.player)
            sessionAdjustmentsNeedReset = false
            session.player.prepare()
        } finally {
            invalidateDismissal()
        }
        return SessionResult(SessionResult.RESULT_SUCCESS)
    }

    private fun setAudioOutput(session: MediaSession, args: Bundle): SessionResult {
        val id = args.getInt(
            CustomCommands.AUDIO_OUTPUT_KEY,
            CustomCommands.SYSTEM_AUDIO_OUTPUT,
        )
        val device = getSystemService(AudioManager::class.java)
            ?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)?.find { it.id == id }
        if (device == null && id != CustomCommands.SYSTEM_AUDIO_OUTPUT) {
            return SessionResult(SessionError.ERROR_BAD_VALUE)
        }
        castOutput?.playOnPhone()
        val player = session.player as? ExoPlayer
            ?: return SessionResult(SessionError.ERROR_INVALID_STATE)
        player.setPreferredAudioDevice(device)
        session.sessionExtras = Bundle(session.sessionExtras).apply {
            putInt(
                CustomCommands.AUDIO_OUTPUT_KEY,
                id,
            )
        }
        return SessionResult(SessionResult.RESULT_SUCCESS)
    }

    private suspend fun savePositionAndStopSession() {
        setSleepTimer(0)
        invalidateDismissal()
        cancelPendingMediaItems()
        val generation = ++playbackRequestGeneration
        setSessionReleaseBlocked(true)
        try {
            mediaSession?.run {
                val mediaItem = player.currentMediaItem
                val position = if (player.playbackState == Player.STATE_ENDED) {
                    C.TIME_UNSET
                } else {
                    player.currentPosition
                }
                castOutput?.stop()
                player.clearMediaItems()
                player.stop()
                sessionAdjustmentsNeedReset = true
                mediaItem?.let {
                    mediaRepository.updateMediumPosition(
                        uri = mediaItem.mediaId,
                        position = position,
                    )
                }
            }
        } finally {
            if (generation == playbackRequestGeneration) setSessionReleaseBlocked(false)
        }
        if (generation == playbackRequestGeneration) stopSelf()
    }

    private fun cancelPendingMediaItems() {
        // Cancelling drains Media3's queued commands, which may submit another queue.
        while (true) {
            val request = pendingMediaItemsRequest ?: return
            pendingMediaItemsRequest = null
            request.cancel(false)
        }
    }

    override fun onDestroy() {
        setSleepTimer(0)
        dismissalExpiry?.cancel()
        cancelPendingMediaItems()
        super.onDestroy()
        artworkLoadJob?.cancel()
        loudnessEnhancer?.release()
        loudnessEnhancer = null
        castOutput?.release()
        castOutput = null
        mediaSession?.run {
            player.clearMediaItems()
            player.stop()
            player.removeListener(playbackStateListener)
            decoderManager.detach()
            player.release()
            release()
            mediaSession = null
        }
        // Queue release before a new service can open another connection.
        applicationScope.launch(start = CoroutineStart.UNDISPATCHED) { dataSourceFactory.release() }
        serviceScope.cancel()
        overlayAvailable.value = false
    }

    private fun seekParameters(fastSeeking: Boolean): SeekParameters =
        if (fastSeeking) SeekParameters.CLOSEST_SYNC else SeekParameters.EXACT

    private fun Long.validDurationOrNull(): Long? = takeIf { it != C.TIME_UNSET && it >= 0 }

    private suspend fun updatedMediaItemsWithMetadata(
        mediaItems: List<MediaItem>,
    ): List<MediaItem> = supervisorScope {
        val preferences = playerPreferences
        mediaItems.map { item ->
            async {
                val mediaItem = item.withQueueEntryId()
                val uri = mediaItem.mediaId.toUri()
                val isNetwork = mediaItem.isNetworkMediaItem()

                val video = if (isNetwork) {
                    null
                } else {
                    mediaRepository.getVideoByUri(
                        uri = mediaItem.mediaId,
                    )
                }
                val videoState = mediaRepository.getVideoState(uri = mediaItem.mediaId)

                val externalSubs = videoState?.externalSubs ?: emptyList()
                val savedAudio = videoState?.externalAudio.orEmpty()
                val externalAudio = withContext(Dispatchers.IO) {
                    savedAudio.filter { uri ->
                        runCatching {
                            contentResolver.openAssetFileDescriptor(
                                uri,
                                "r",
                            )?.use { true } == true
                        }
                            .getOrDefault(defaultValue = false)
                    }
                }
                val localSubs = if (!isNetwork) {
                    (videoState?.path ?: getPath(uri = uri))?.let {
                        File(it).getLocalSubtitles(
                            context = this@PlayerService,
                            excludeSubsList = externalSubs,
                        )
                    } ?: emptyList()
                } else {
                    emptyList()
                }

                val existingSubConfigurations =
                    mediaItem.localConfiguration?.subtitleConfigurations ?: emptyList()
                val subConfigurations = (localSubs + externalSubs)
                    .filterNot { uri ->
                        existingSubConfigurations.any { it.uri == uri || it.id == uri.toString() }
                    }
                    .map { subtitleUri ->
                        uriToSubtitleConfiguration(
                            uri = subtitleUri,
                        )
                    }

                // Local items get a placeholder now and their real artwork in the background;
                // network items have no thumbnail to extract, so keep any supplied artwork.
                val artworkUri = if (isNetwork) {
                    mediaItem.mediaMetadata.artworkUri ?: getDefaultArtworkUri()
                } else {
                    getDefaultArtworkUri()
                }

                val title =
                    mediaItem.mediaMetadata.title ?: video?.nameWithExtension
                        ?: getFilenameFromUri(uri = uri)
                val positionMs = mediaItem.mediaMetadata.positionMs ?: videoState?.position
                val videoScale = mediaItem.mediaMetadata.videoZoom ?: videoState?.videoScale
                val audioTrackIndex =
                    mediaItem.mediaMetadata.audioTrackIndex ?: videoState?.audioTrackIndex
                val subtitleTrackIndex =
                    mediaItem.mediaMetadata.subtitleTrackIndex ?: videoState?.subtitleTrackIndex
                val subtitleDelay =
                    mediaItem.mediaMetadata.subtitleDelayMilliseconds
                        ?: videoState?.subtitleDelayMilliseconds
                val subtitleSpeed =
                    mediaItem.mediaMetadata.subtitleSpeed ?: videoState?.subtitleSpeed

                val preferProgramStreamReader = mediaItem.prefersProgramStreamReader()

                mediaItem.buildUpon().apply {
                    setSubtitleConfigurations(existingSubConfigurations + subConfigurations)
                    setMediaMetadata(
                        MediaMetadata.Builder().apply {
                            setTitle(title)
                            setDurationMs(
                                mediaItem.mediaMetadata.durationMs?.takeIf { it > 0 }
                                    ?: video?.duration?.takeIf { it > 0 },
                            )
                            setArtworkUri(artworkUri)
                            setExtras(
                                positionMs = positionMs,
                                videoScale = videoScale,
                                audioTrackIndex = audioTrackIndex.takeIf {
                                    externalAudio == savedAudio
                                },
                                subtitleTrackIndex = subtitleTrackIndex,
                                subtitleDelayMilliseconds = subtitleDelay,
                                subtitleSpeed = subtitleSpeed,
                                videoDecoderMode = mediaItem.mediaMetadata.videoDecoderMode,
                                audioDecoderMode = mediaItem.mediaMetadata.audioDecoderMode,
                                ffmpegExtraction = mediaItem.mediaMetadata.ffmpegExtraction ||
                                    preferProgramStreamReader,
                            )
                        }.build(),
                    )
                }.build()
                    .withPreferredVideoDecoder(
                        this@PlayerService,
                        preferences,
                        savedDecoder = videoState?.videoDecoder,
                    )
                    .withExternalAudio(uris = externalAudio)
            }
        }.awaitAll()
    }

    private fun restartVideoForHdrSwitch(player: ExoPlayer) {
        if (player.playbackState != Player.STATE_READY ||
            !player.isCurrentMediaItemSeekable ||
            !player.currentTracks.isTypeSelected(C.TRACK_TYPE_AUDIO)
        ) {
            player.resetUnseekableProgressivePosition()
            player.stop()
            player.prepare()
            return
        }

        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(
                C.TRACK_TYPE_VIDEO,
                true,
            )
            .build()
        // The playback-thread message runs after deselection has reset the video decoder.
        player.createMessage { _, _ ->
            if (mediaSession?.player === player) {
                player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(
                        C.TRACK_TYPE_VIDEO,
                        false,
                    )
                    .build()
            }
        }.setLooper(player.applicationLooper).send()
    }

    private fun showResumePromptIfSeekable(player: Player) {
        val id = pendingResumePrompt ?: return
        pendingResumePrompt = null
        val session = mediaSession ?: return
        if (!player.isCurrentMediaItemSeekable || id != playbackRequestGeneration) return

        val expiresAtMs = SystemClock.elapsedRealtime() + RESUME_PROMPT_DURATION_MS
        session.sessionExtras = Bundle(session.sessionExtras).apply {
            putLong(
                CustomCommands.RESUME_PROMPT_EXPIRY_KEY,
                expiresAtMs,
            )
            putLong(
                CustomCommands.RESUME_PROMPT_ID_KEY,
                id,
            )
        }
        resumePromptExpiry = serviceScope.launch {
            delay((expiresAtMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L))
            clearResumePrompt()
        }
    }

    private fun clearResumePrompt() {
        pendingResumePrompt = null
        resumePromptExpiry?.cancel()
        resumePromptExpiry = null
        val session = mediaSession ?: return
        if (session.sessionExtras.resumePromptId() != null) {
            session.sessionExtras = Bundle(session.sessionExtras).apply {
                remove(CustomCommands.RESUME_PROMPT_ID_KEY)
                remove(CustomCommands.RESUME_PROMPT_EXPIRY_KEY)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun playbackHdrSupport(): PlaybackHdrSupport {
        val hdrTypes = getSystemService(DisplayManager::class.java)
            ?.getDisplay(playbackDisplayId)
            ?.hdrCapabilities?.supportedHdrTypes ?: intArrayOf()
        val hdr10Plus = Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS in hdrTypes
        val dolbyVision = Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION in hdrTypes
        return PlaybackHdrSupport(
            pq = Display.HdrCapabilities.HDR_TYPE_HDR10 in hdrTypes || hdr10Plus || dolbyVision,
            hdr10PlusFallback = hdr10Plus && !dolbyVision,
        )
    }

    private fun supportsHdr10PlusFallback(): Boolean = playbackHdrSupport().hdr10PlusFallback

    private fun supportsDolbyVisionConversion(item: MediaItem?, format: Format?): Boolean =
        item?.supportsDolbyVisionConversion == true &&
            format?.canConvertDolbyVisionToHdr10Plus() == true &&
            !format.hasNativeHdr10Plus(hdrToneMapping.hasHdr10PlusInput) &&
            supportsHdr10PlusFallback()

    private fun Timeline.windowUidAt(index: Int): Any? = if (index in 0 until windowCount) {
        getWindow(
            index,
            Timeline.Window(),
        ).uid
    } else {
        null
    }

    private fun canToggleHdr(source: VideoDynamicRange?, output: VideoDynamicRange?): Boolean =
        Build.VERSION.SDK_INT >= 31 &&
            decoderManager.activeVideoMode?.playerMode() != DecoderMode.FFMPEG &&
            source != null && source != VideoDynamicRange.SDR &&
            (hdrToneMapping.hdrEnabled || output == VideoDynamicRange.SDR)

    private fun publishDecoderState() {
        val session = mediaSession ?: return
        val recoveryState = decoderRecoveryManager.state
        val player = session.player as? ExoPlayer
        val videoFormat = player?.videoFormat
            ?.takeIf {
                player.currentTracks.isTypeSelected(C.TRACK_TYPE_VIDEO) &&
                    player.playerError == null
            }
        val videoDynamicRange = videoFormat?.videoDynamicRange()
        val isSoftwareVideo = decoderManager.activeVideoMode?.playerMode() == DecoderMode.FFMPEG
        val outputRange = if (isSoftwareVideo) VideoDynamicRange.SDR else hdrToneMapping.outputRange
        if (pendingHdrSwitch?.renderedFrame == true && videoDynamicRange != null) {
            pendingHdrSwitch = null
        }
        val pending = pendingHdrSwitch
        val canConvert = pending?.canConvertDolbyVision
            ?: supportsDolbyVisionConversion(
                player?.currentMediaItem,
                videoFormat,
            )
        session.sessionExtras = Bundle(session.sessionExtras).apply {
            if (canConvert) {
                putBoolean(
                    CustomCommands.DOLBY_VISION_CONVERSION_KEY,
                    convertDolbyVision,
                )
            } else {
                remove(CustomCommands.DOLBY_VISION_CONVERSION_KEY)
            }
            putBoolean(
                CustomCommands.CAN_TOGGLE_HDR_KEY,
                pending?.canToggleHdr ?: canToggleHdr(
                    videoDynamicRange,
                    outputRange,
                ),
            )
            putBoolean(
                CustomCommands.HDR_ENABLED_KEY,
                hdrToneMapping.hdrEnabled,
            )
            putBoolean(
                CustomCommands.HDR_SWITCH_IN_PROGRESS_KEY,
                pending != null,
            )
            putString(
                CustomCommands.OUTPUT_DYNAMIC_RANGE_KEY,
                (if (pending != null) pending.outputRange else outputRange)?.name,
            )
            putString(
                CustomCommands.VIDEO_DYNAMIC_RANGE_KEY,
                (pending?.sourceRange ?: videoDynamicRange)?.name,
            )
            putString(
                CustomCommands.VIDEO_DECODER_MODE_KEY,
                decoderManager.activeVideoMode?.playerMode()?.let {
                    if (it == DecoderMode.HARDWARE &&
                        session.player.currentMediaItem?.usesFfmpegExtractor == true
                    ) {
                        DecoderMode.HW_PLUS
                    } else {
                        it
                    }
                }?.name,
            )
            putString(
                CustomCommands.AUDIO_DECODER_MODE_KEY,
                activeAudioMode?.name,
            )
            putString(
                CustomCommands.DECODER_RECOVERY_STATUS_KEY,
                recoveryState.status.name,
            )
            putString(
                CustomCommands.DECODER_RECOVERY_TRACK_TYPE_KEY,
                recoveryState.trackType?.name,
            )
            putString(
                CustomCommands.UNSUPPORTED_DECODER_MODE_KEY,
                recoveryState.unsupportedMode?.name,
            )
        }
    }

    private fun retryDecoderWith(retry: DecoderRetry): Boolean {
        val player = mediaSession?.player as? ExoPlayer ?: return false
        if (player.currentMediaItem == null ||
            !decoderRecoveryManager.takeRetry(retry)
        ) {
            return false
        }
        val shouldPrepare = player.playerError != null
        if (shouldPrepare) player.resetUnseekableProgressivePosition()
        // An in-place seek can interrupt the FFmpeg reader during decoder recovery.
        val restartFfmpegReader = retry.trackType == DecoderTrackType.VIDEO &&
            retry.mode == DecoderMode.FFMPEG &&
            player.currentMediaItem?.usesFfmpegExtractor == true &&
            !ffmpegReaderFailed
        if (retry.trackType == DecoderTrackType.VIDEO && !restartFfmpegReader &&
            player.currentPosition in 1L until DECODER_RESTART_WINDOW_MS
        ) {
            player.seekTo(0)
        }
        selectDecoder(
            retry.trackType,
            retry.mode,
            reloadReader = restartFfmpegReader,
        )
        if (shouldPrepare && player.mediaItemCount > 0) {
            player.prepare()
        }
        return true
    }

    private fun handleUnsupportedTracks(tracks: Tracks) {
        handleUnsupportedTrack(
            tracks = tracks,
            DecoderTrackType.VIDEO,
        )
        handleUnsupportedTrack(
            tracks = tracks,
            DecoderTrackType.AUDIO,
        )
    }

    private fun handleUnsupportedTrack(tracks: Tracks, trackType: DecoderTrackType) {
        val mediaTrackType = trackType.mediaTrackType
        val groups = tracks.groups.filter { it.type == mediaTrackType }
        val hasTrack =
            groups.isNotEmpty() || trackSelector.unmappedTrackCount(trackType = mediaTrackType) > 0
        if (!hasTrack || groups.any { it.isSupported(true) }) return

        handleDecoderFailure(
            trackType = trackType,
            failedFormat = groups.firstOrNull()?.getTrackFormat(0),
        )
    }

    private fun handleDecoderFailure(
        trackType: DecoderTrackType,
        failedFormat: Format? = null,
        initializing: Boolean = false,
        retrySoftwareReader: Boolean = false,
    ) {
        val player = mediaSession?.player ?: return
        val item = player.currentMediaItem ?: return
        if (trackType == DecoderTrackType.VIDEO) {
            pendingHdrSwitch = null
            val sampleMimeType = failedFormat?.sampleMimeType
            // Reopening a sequential Matroska stream with FFmpeg can read its tail before playback.
            if (item.keepsStreamingMatroskaReader(failedFormat?.containerMimeType) &&
                player.resolvedWindowIsSeekable() == false &&
                failedFormat?.cryptoType == C.CRYPTO_TYPE_NONE &&
                sampleMimeType != null && FfmpegLibrary.supportsFormat(sampleMimeType)
            ) {
                keepStreamingMatroskaReader = true
            }
        }
        val mode = when (trackType) {
            DecoderTrackType.VIDEO -> item.videoDecoderBackend
            DecoderTrackType.AUDIO -> item.mediaMetadata.audioDecoderMode ?: DecoderMode.AUTO
        }
        val recentVideoSelection = videoDecoderSelectionTimeMs?.let {
            SystemClock.elapsedRealtime() - it < DECODER_RESTART_WINDOW_MS
        } == true
        val retry = decoderRecoveryManager.onDecoderFailure(
            trackType = trackType,
            mode = mode,
            requestedMode = if (trackType ==
                DecoderTrackType.VIDEO
            ) {
                item.mediaMetadata.videoDecoderMode ?: mode
            } else {
                mode
            },
            // shortcut: use source eligibility until NextLib exposes native codec compatibility.
            retrySoftwareReader = retrySoftwareReader,
            preferSoftware = trackType == DecoderTrackType.VIDEO && mode == DecoderMode.HW_PLUS &&
                !ffmpegReaderFailed && item.prefersProgramStreamReader(),
            canTryHwPlus = trackType == DecoderTrackType.VIDEO &&
                !ffmpegReaderFailed && !keepStreamingMatroskaReader &&
                item.copy(videoDecoderMode = DecoderMode.HW_PLUS).usesFfmpegExtractor,
            showConfirmation =
                trackType == DecoderTrackType.AUDIO || initializing || recentVideoSelection,
        )
        publishDecoderState()
        if (retry == null) return
        serviceScope.launch { retryDecoderWith(retry) }
    }

    private fun selectDecoder(
        trackType: DecoderTrackType,
        mode: DecoderMode,
        reloadReader: Boolean = false,
    ) {
        val player = mediaSession?.player
        val mediaItem = player?.currentMediaItem
        val updatedItem = mediaItem?.let {
            when (trackType) {
                DecoderTrackType.VIDEO -> it.withServiceVideoDecoder(mode)
                DecoderTrackType.AUDIO -> it.copy(audioDecoderMode = mode)
            }
        }
        val shouldReloadSource = trackType == DecoderTrackType.VIDEO &&
            mediaItem != null && updatedItem != null &&
            (reloadReader || mediaItem.usesFfmpegExtractor != updatedItem.usesFfmpegExtractor)
        // Release the old source before the new renderer can select its tracks.
        val restartPlayer = shouldReloadSource && player != null &&
            player.playbackState != Player.STATE_IDLE
        if (restartPlayer) player.stop()

        when (trackType) {
            DecoderTrackType.VIDEO -> decoderManager.selectVideoDecoder(
                mode = (
                    if (mode ==
                        DecoderMode.AUTO
                    ) {
                        DecoderMode.HARDWARE
                    } else {
                        mode
                    }
                    ).systemDecoderMode,
            )

            DecoderTrackType.AUDIO -> decoderManager.selectAudioDecoder(
                mode = mode.systemDecoderMode,
            )
        }
        if (player != null && updatedItem != null) {
            if (shouldReloadSource) {
                reloadSource(updatedItem)
                if (restartPlayer) player.prepare()
            } else {
                player.replaceMediaItem(
                    player.currentMediaItemIndex,
                    updatedItem,
                )
            }
        }
        publishDecoderState()
    }

    private fun MediaItem.prefersProgramStreamReader(): Boolean =
        (mediaMetadata.videoDecoderMode ?: DecoderMode.AUTO) == DecoderMode.AUTO &&
            isMpegProgramStream(this@PlayerService)

    private fun MediaItem.withServiceVideoDecoder(mode: DecoderMode): MediaItem = withVideoDecoder(
        mode,
        useFfmpegForSoftware = !ffmpegReaderFailed && !keepStreamingMatroskaReader &&
            (usesFfmpegExtractor || !requiresStandardReaderForSoftware(this@PlayerService)),
        // The standard PS reader can misidentify DVD LPCM as AC-3.
        useFfmpegForAuto = !ffmpegReaderFailed &&
            (mediaMetadata.ffmpegExtraction || isMpegProgramStream(this@PlayerService)),
    )

    private fun reloadSource(item: MediaItem) {
        val player = mediaSession?.player ?: return
        pendingSourceReloadId = item.mediaId
        player.reloadCurrentMediaItem(item)
    }

    private fun restoreDecoderChoices(mediaItem: MediaItem?) {
        val videoMode = mediaItem?.mediaMetadata?.videoDecoderMode ?: DecoderMode.AUTO
        val audioMode = mediaItem?.mediaMetadata?.audioDecoderMode ?: DecoderMode.AUTO
        selectDecoder(
            DecoderTrackType.VIDEO,
            mode = videoMode,
        )
        selectDecoder(
            DecoderTrackType.AUDIO,
            mode = audioMode,
        )
    }

    private fun DefaultTrackSelector.unmappedTrackCount(trackType: Int): Int {
        val trackGroups = currentMappedTrackInfo?.unmappedTrackGroups ?: return 0
        return (0 until trackGroups.length).count { index -> trackGroups[index].type == trackType }
    }

    private fun PlaybackException.decoderTrackType(): DecoderTrackType? {
        val playbackError = this as? ExoPlaybackException ?: return null
        val formatTrackType = MimeTypes.getTrackType(playbackError.rendererFormat?.sampleMimeType)
        val mediaTrackType = formatTrackType.takeIf {
            it == C.TRACK_TYPE_VIDEO || it == C.TRACK_TYPE_AUDIO
        } ?: trackSelector.currentMappedTrackInfo
            ?.takeIf { playbackError.rendererIndex in 0 until it.rendererCount }
            ?.getRendererType(playbackError.rendererIndex)

        return when (mediaTrackType) {
            C.TRACK_TYPE_VIDEO -> DecoderTrackType.VIDEO
            C.TRACK_TYPE_AUDIO -> DecoderTrackType.AUDIO
            else -> null
        }
    }

    private fun getDefaultArtworkUri(): Uri = Uri.Builder().apply {
        val defaultArtwork = R.drawable.artwork_default
        scheme(ContentResolver.SCHEME_ANDROID_RESOURCE)
        authority(resources.getResourcePackageName(defaultArtwork))
        appendPath(resources.getResourceTypeName(defaultArtwork))
        appendPath(resources.getResourceEntryName(defaultArtwork))
    }.build()

    private fun loadArtworkForCurrentMediaItem() {
        artworkLoadJob?.cancel()
        artworkLoadJob = serviceScope.launch(Dispatchers.Main) {
            val player = mediaSession?.player ?: return@launch
            val currentMediaItem = player.currentMediaItem ?: return@launch
            if (currentMediaItem.mediaMetadata.artworkData != null) return@launch

            val artworkUri = loadArtworkForMediaItem(mediaItem = currentMediaItem)
                ?: getDefaultArtworkUri()

            val updatedPlayer = mediaSession?.player ?: return@launch
            val updatedMediaItem = updatedPlayer.currentMediaItem ?: return@launch
            if (updatedMediaItem.mediaId != currentMediaItem.mediaId) return@launch

            updatedPlayer.replaceMediaItem(
                updatedPlayer.currentMediaItemIndex,
                updatedMediaItem.withArtwork(uri = artworkUri),
            )
        }
    }
    private suspend fun loadArtworkForMediaItem(mediaItem: MediaItem): Uri? =
        withContext(Dispatchers.IO) {
            val defaultArtwork = getDefaultArtworkUri()
            val uri = mediaItem.mediaMetadata.artworkUri
                ?.takeUnless { it == defaultArtwork }
                ?: if (mediaItem.isNetworkMediaItem()) {
                    return@withContext null
                } else {
                    mediaItem.mediaId.toUri()
                }
            return@withContext try {
                val request = ImageRequest.Builder(context = this@PlayerService)
                    .data(data = uri)
                    .size(
                        width = 512,
                        height = 512,
                    )
                    .build()
                imageLoader.execute(request = request)
                val diskCache = imageLoader.diskCache ?: return@withContext null
                return@withContext diskCache.openSnapshot(uri.toString())?.use { snapshot ->
                    snapshot.data.toFile().toUri()
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                null
            }
        }

    private fun MediaItem.withArtwork(uri: Uri): MediaItem = buildUpon()
        .setMediaMetadata(
            mediaMetadata.buildUpon()
                .setArtworkUri(uri)
                .build(),
        )
        .build()
}

internal val PlaybackException.isDecoderFailure: Boolean
    get() = when (errorCode) {
        PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
        PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED,
        PlaybackException.ERROR_CODE_DECODING_FAILED,
        PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
        PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
        PlaybackException.ERROR_CODE_DECODING_RESOURCES_RECLAIMED,
        -> true

        else -> false
    }

private val DecoderTrackType.mediaTrackType: Int
    get() = when (this) {
        DecoderTrackType.VIDEO -> C.TRACK_TYPE_VIDEO
        DecoderTrackType.AUDIO -> C.TRACK_TYPE_AUDIO
    }

private fun Player.findItemIndex(args: Bundle): Int? = findItemIndex(
    mediaId = args.getString(CustomCommands.SUBTITLE_TIMING_ITEM_ID_KEY),
    preferredIndex = args.getInt(
        CustomCommands.MEDIA_ITEM_INDEX_KEY,
        currentMediaItemIndex,
    ),
)

private fun Player.findItemIndex(mediaId: String?, preferredIndex: Int): Int? {
    if (preferredIndex in 0 until mediaItemCount &&
        (mediaId == null || getMediaItemAt(preferredIndex).mediaId == mediaId)
    ) {
        return preferredIndex
    }
    return (0 until mediaItemCount).firstOrNull { getMediaItemAt(it).mediaId == mediaId }
}

internal fun Player.updateItemMetadata(mediaId: String?, update: (MediaItem) -> MediaItem) {
    val index = findItemIndex(
        mediaId,
        currentMediaItemIndex,
    ) ?: return
    replaceMediaItem(
        index,
        update(getMediaItemAt(index)),
    )
}

private const val DECODER_RESTART_WINDOW_MS = 5_000L
private const val DECODER_LOG_TAG = "Decoder"
private const val MAX_SESSION_ARTWORK_SIZE = 500

@get:UnstableApi
@set:UnstableApi
private var Player.playerSpecificSkipSilenceEnabled: Boolean
    @OptIn(UnstableApi::class)
    get() = when (this) {
        is ExoPlayer -> this.skipSilenceEnabled
        else -> false
    }
    set(value) {
        when (this) {
            is ExoPlayer -> this.skipSilenceEnabled = value
        }
    }

@get:UnstableApi
@set:UnstableApi
private var Player.playerSpecificSubtitleDelayMilliseconds: Long
    @OptIn(UnstableApi::class)
    get() = when (this) {
        is ExoPlayer -> this.subtitleDelayMilliseconds
        else -> 0L
    }
    set(value) {
        when (this) {
            is ExoPlayer -> this.subtitleDelayMilliseconds = value
        }
    }

@get:UnstableApi
@set:UnstableApi
private var Player.playerSpecificSubtitleSpeed: Float
    @OptIn(UnstableApi::class)
    get() = when (this) {
        is ExoPlayer -> this.subtitleSpeed
        else -> 0f
    }
    set(value) {
        when (this) {
            is ExoPlayer -> this.subtitleSpeed = value
        }
    }

// Vendor MediaCodec decoders can omit both acceleration flags.
internal fun String.audioDecoderMode(): DecoderMode =
    if (startsWith("ffmpeg")) DecoderMode.FFMPEG else DecoderMode.HARDWARE
