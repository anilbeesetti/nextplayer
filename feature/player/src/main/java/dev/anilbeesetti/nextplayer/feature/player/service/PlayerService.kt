package dev.anilbeesetti.nextplayer.feature.player.service

import android.app.PendingIntent
import android.content.ContentResolver
import android.content.Intent
import android.media.AudioManager
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.BundleListRetriever
import androidx.media3.common.C
import androidx.media3.common.DeviceInfo
import androidx.media3.common.MediaItem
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
import androidx.media3.exoplayer.ExoPlaybackException
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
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
import dev.anilbeesetti.nextplayer.core.media.network.NetworkUri
import dev.anilbeesetti.nextplayer.core.media.network.datasource.NextDataSourceFactory
import dev.anilbeesetti.nextplayer.core.model.LoopMode
import dev.anilbeesetti.nextplayer.core.model.PlayerPreferences
import dev.anilbeesetti.nextplayer.core.model.Resume
import dev.anilbeesetti.nextplayer.core.ui.R as coreUiR
import dev.anilbeesetti.nextplayer.feature.player.R
import dev.anilbeesetti.nextplayer.feature.player.cast.CastEndpoint
import dev.anilbeesetti.nextplayer.feature.player.cast.PlaybackOutput
import dev.anilbeesetti.nextplayer.feature.player.extensions.addAdditionalSubtitleConfiguration
import dev.anilbeesetti.nextplayer.feature.player.extensions.audioDecoderMode
import dev.anilbeesetti.nextplayer.feature.player.extensions.audioTrackIndex
import dev.anilbeesetti.nextplayer.feature.player.extensions.castSubtitleIndex
import dev.anilbeesetti.nextplayer.feature.player.extensions.copy
import dev.anilbeesetti.nextplayer.feature.player.extensions.externalAudio
import dev.anilbeesetti.nextplayer.feature.player.extensions.externalAudioIndex
import dev.anilbeesetti.nextplayer.feature.player.extensions.getManuallySelectedTrackIndex
import dev.anilbeesetti.nextplayer.feature.player.extensions.positionMs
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
import dev.anilbeesetti.nextplayer.feature.player.model.DecoderTrackType
import dev.anilbeesetti.nextplayer.feature.player.utils.hasApiPosition
import dev.anilbeesetti.nextplayer.feature.player.utils.isExplicitPlaylistItem
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.DecoderManager
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.DecoderMode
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
import kotlinx.coroutines.guava.future
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import org.koin.android.ext.android.inject
import org.koin.core.qualifier.named

@OptIn(UnstableApi::class)
class PlayerService : MediaSessionService() {

    private val serviceScope: CoroutineScope = CoroutineScope(
        context =
            Dispatchers.Main + SupervisorJob(),
    )
    private val applicationScope: CoroutineScope by inject(named(DiQualifiers.APPLICATION_SCOPE))
    private var mediaSession: MediaSession? = null
    private var playbackOutput: PlaybackOutput? = null
    private var dismissedPlayback: PlayerTransferState? = null
    private var dismissalExpiry: Job? = null
    private var dismissalDeadline = 0L
    private var localPlayer: ExoPlayer? = null
    private val localPlaybackPlayer: ExoPlayer?
        get() = localPlayer ?: (mediaSession?.player as? ExoPlayer)

    private var artworkLoadJob: Job? = null

    private val preferencesRepository: PreferencesRepository by inject()

    private val dataSourceFactory: NextDataSourceFactory by inject()

    private val mediaRepository: MediaRepository by inject()

    private val imageLoader: ImageLoader by inject()

    private val playerPreferences: PlayerPreferences
        get() = preferencesRepository.playerPreferences.value

    private val customCommands = CustomCommands.asSessionCommands()

    private var isMediaItemReady = false
    private var lastPlaybackMediaId: String? = null
    private var lastPlaybackType = DeviceInfo.PLAYBACK_TYPE_LOCAL
    private val isRemotePlayback: Boolean
        get() = mediaSession?.player?.deviceInfo?.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE
    private var playbackRequestGeneration = 0L
    private var pendingMediaItemsRequest:
        ListenableFuture<MediaSession.MediaItemsWithStartPosition>? = null
    private var pendingAudioSelection: Pair<String, Uri>? = null
    private var pendingCastSubtitleSelection: PendingCastSubtitleSelection? = null

    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var currentVolumeGain: Int = 0

    private lateinit var decoderManager: DecoderManager
    private lateinit var trackSelector: DefaultTrackSelector
    private val decoderRecoveryManager = DecoderRecoveryManager()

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
            Logger.logInfo(
                tag = DECODER_LOG_TAG,
                message = "Video decoder initialized with requested=${decoderManager.videoMode} " +
                    "as ${decoderManager.activeVideoMode}: $decoderName",
            )
            decoderRecoveryManager.onDecoderInitialized(DecoderTrackType.VIDEO)
        }

        override fun onAudioDecoderInitialized(
            eventTime: AnalyticsListener.EventTime,
            decoderName: String,
            initializedTimestampMs: Long,
            initializationDurationMs: Long,
        ) {
            Logger.logInfo(
                tag = DECODER_LOG_TAG,
                message = "Audio decoder initialized with requested=${decoderManager.audioMode} " +
                    "as ${decoderManager.activeAudioMode}: $decoderName",
            )
            decoderRecoveryManager.onDecoderInitialized(DecoderTrackType.AUDIO)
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
                    "activeAudio=${decoderManager.activeAudioMode}: ${error.message}",
            )
        }
    }

    private val playbackStateListener = object : Player.Listener {
        override fun onDeviceInfoChanged(deviceInfo: DeviceInfo) {
            if (deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_LOCAL) {
                isMediaItemReady = false
                restoreDecoderChoices(mediaSession?.player?.currentMediaItem)
            }
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            val player = localPlaybackPlayer ?: return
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
            if (isRemotePlayback && mediaItem?.localConfiguration == null) return
            val playbackType = mediaSession?.player?.deviceInfo?.playbackType
                ?: DeviceInfo.PLAYBACK_TYPE_LOCAL
            val transferringSameItem = mediaItem?.mediaId == lastPlaybackMediaId &&
                playbackType != lastPlaybackType
            lastPlaybackMediaId = mediaItem?.mediaId
            lastPlaybackType = playbackType
            if (!isRemotePlayback) restoreDecoderChoices(mediaItem = mediaItem)
            isMediaItemReady = false
            loadArtworkForCurrentMediaItem()
            mediaItem?.mediaMetadata?.let { metadata ->
                localPlaybackPlayer?.run {
                    subtitleDelayMilliseconds =
                        metadata.subtitleDelayMilliseconds ?: 0L
                    subtitleSpeed = metadata.subtitleSpeed ?: 1f
                }

                metadata.positionMs?.takeIf {
                    !transferringSameItem && (
                        mediaItem.hasApiPosition || playerPreferences.resume == Resume.YES
                        )
                }?.let { position ->
                    // The cast-aware session player refuses a seek until the item is prepared and
                    // seekable; the phone's own player keeps it pending, as it did before casting.
                    val local = localPlaybackPlayer
                    if (!isRemotePlayback && local != null) {
                        local.seekTo(position)
                    } else {
                        mediaSession?.player?.seekTo(position)
                    }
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
                    if (oldMediaItem.localConfiguration == null) return
                    if (!isRemotePlayback) {
                        mediaSession?.player?.replaceMediaItem(
                            oldPosition.mediaItemIndex,
                            oldMediaItem.copy(positionMs = updatedPosition),
                        )
                    }
                    serviceScope.launch {
                        mediaRepository.updateMediumPosition(
                            uri = oldMediaItem.mediaId,
                            position = updatedPosition,
                        )
                    }
                }

                DISCONTINUITY_REASON_REMOVE -> {
                    if (oldMediaItem.localConfiguration == null) return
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
            if (isRemotePlayback) {
                val pending = pendingCastSubtitleSelection ?: return
                val player = mediaSession?.player ?: return
                val item = player.currentMediaItem ?: return
                if (item.mediaId != pending.mediaId) {
                    pendingCastSubtitleSelection = null
                    return
                }
                val subtitleIndex = item.localConfiguration?.subtitleConfigurations
                    ?.indexOfFirst { it.id == pending.subtitleId } ?: return
                val trackIndex = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
                    .indexOfFirst { it.mediaTrackGroup.castSubtitleIndex == subtitleIndex }
                val audioCount = tracks.groups.count { it.type == C.TRACK_TYPE_AUDIO }
                if (trackIndex >= 0 && pending.audioTrackIndex < audioCount) {
                    pendingCastSubtitleSelection = null
                    if (pending.audioTrackIndex >= 0) {
                        player.switchTrack(
                            C.TRACK_TYPE_AUDIO,
                            pending.audioTrackIndex,
                        )
                    }
                    player.switchTrack(
                        C.TRACK_TYPE_TEXT,
                        trackIndex,
                    )
                }
                return
            }
            pendingCastSubtitleSelection = null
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
            if (isRemotePlayback) return
            val player = mediaSession?.player ?: return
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
            val shouldResetTrackSelectionParameters = playbackState == Player.STATE_ENDED ||
                (
                    playbackState == Player.STATE_IDLE &&
                        player?.mediaItemCount == 0
                    )
            if (shouldResetTrackSelectionParameters) {
                mediaSession?.player?.trackSelectionParameters = TrackSelectionParameters.DEFAULT
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            if (!error.isDecoderFailure) {
                decoderRecoveryManager.onNonDecoderError()
                return
            }

            val trackType = error.decoderTrackType() ?: run {
                decoderRecoveryManager.onNonDecoderError()
                return
            }
            handleDecoderFailure(trackType = trackType)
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
                playbackOutput?.onStop()
                stopSelf()
            }
        }

        override fun onEvents(player: Player, events: Player.Events) {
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
            if (currentMediaItem.localConfiguration == null) return
            val duration = player.duration.validDurationOrNull()
            // Update the media metadata duration so that it will be used later in position discontinuity handling
            if (player.deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_LOCAL) {
                player.replaceMediaItem(
                    player.currentMediaItemIndex,
                    currentMediaItem.copy(durationMs = duration ?: 0),
                )
            }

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
            val item = player.currentMediaItem?.takeIf { it.localConfiguration != null } ?: return
            val position = player.currentPosition
            serviceScope.launch {
                mediaRepository.updateMediumPosition(
                    uri = item.mediaId,
                    position = position,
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
            setSessionReleaseBlocked(false)
            cancelPendingMediaItems()
            playbackOutput?.onNewQueue()
            playbackRequestGeneration++
            val request = serviceScope.future {
                val updatedMediaItems = withContext(Dispatchers.Default) {
                    updatedMediaItemsWithMetadata(mediaItems = mediaItems)
                }
                val queue = if (isRemotePlayback) {
                    mediaItemsForCast(
                        updatedMediaItems,
                        startIndex,
                        playerPreferences.autoplay,
                    )
                } else {
                    updatedMediaItems
                }
                MediaSession.MediaItemsWithStartPosition(
                    queue,
                    if (queue.size == updatedMediaItems.size) startIndex else 0,
                    startPositionMs,
                ).also {
                    playbackOutput?.onQueueReady(
                        updatedMediaItems.getOrNull(startIndex.coerceAtLeast(0))?.mediaId,
                        if (isRemotePlayback) {
                            queueTransferState(
                                mediaSession.player,
                                updatedMediaItems,
                                startIndex,
                                startPositionMs,
                            )
                        } else {
                            null
                        },
                    )
                }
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
        ): ListenableFuture<MutableList<MediaItem>> {
            val generation = playbackRequestGeneration
            return serviceScope.future {
                val updated = withContext(Dispatchers.Default) {
                    updatedMediaItemsWithMetadata(mediaItems = mediaItems)
                }
                if (generation != playbackRequestGeneration ||
                    this@PlayerService.mediaSession !== mediaSession
                ) {
                    mutableListOf()
                } else {
                    updated.toMutableList()
                }
            }
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> = serviceScope.future {
            val command = CustomCommands.fromSessionCommand(sessionCommand = customCommand)
                ?: return@future SessionResult(SessionError.ERROR_BAD_VALUE)
            if (isRemotePlayback && command in LOCAL_PLAYER_COMMANDS) {
                return@future SessionResult(SessionError.ERROR_NOT_SUPPORTED)
            }

            when (command) {
                CustomCommands.ADD_SUBTITLE_TRACK -> {
                    val subtitleUri = args.getString(CustomCommands.SUBTITLE_TRACK_URI_KEY)?.toUri()
                        ?: return@future SessionResult(SessionError.ERROR_BAD_VALUE)

                    if (subtitleUri.scheme !in setOf(
                            "content",
                            "file",
                            "http",
                            "https",
                        )
                    ) {
                        return@future SessionResult(SessionError.ERROR_BAD_VALUE)
                    }
                    val target = session.player.currentMediaItem
                        ?: return@future SessionResult(SessionError.ERROR_INVALID_STATE)
                    val expectedMediaId = args.getString(CustomCommands.SUBTITLE_MEDIA_ID_KEY)
                    if ((expectedMediaId != null && expectedMediaId != target.mediaId) ||
                        !session.player.isCommandAvailable(Player.COMMAND_CHANGE_MEDIA_ITEMS)
                    ) {
                        return@future SessionResult(SessionError.ERROR_INVALID_STATE)
                    }
                    val newSubConfiguration = try {
                        if (subtitleUri.scheme in setOf(
                                "content",
                                "file",
                            )
                        ) {
                            val readable = withContext(Dispatchers.IO) {
                                contentResolver.openInputStream(subtitleUri)?.use { true } ?: false
                            }
                            if (!readable) return@future SessionResult(SessionError.ERROR_BAD_VALUE)
                        }
                        uriToSubtitleConfiguration(
                            uri = subtitleUri,
                            subtitleEncoding = playerPreferences.subtitleTextEncoding,
                        )
                    } catch (_: java.io.IOException) {
                        return@future SessionResult(SessionError.ERROR_IO)
                    } catch (_: SecurityException) {
                        return@future SessionResult(SessionError.ERROR_PERMISSION_DENIED)
                    }
                    if (session.player.currentMediaItem?.mediaId != target.mediaId ||
                        !session.player.isCommandAvailable(Player.COMMAND_CHANGE_MEDIA_ITEMS)
                    ) {
                        return@future SessionResult(SessionError.ERROR_INVALID_STATE)
                    }
                    mediaSession?.player?.let { player ->
                        val currentMediaItem = player.currentMediaItem ?: return@let
                        val textTracks = player.currentTracks.groups.filter {
                            it.type == C.TRACK_TYPE_TEXT && it.isSupported
                        }

                        mediaRepository.updateMediumPosition(
                            uri = currentMediaItem.mediaId,
                            position = player.currentPosition,
                        )
                        // Receiver track indices do not match the phone's embedded track indices.
                        if (!isRemotePlayback) {
                            mediaRepository.updateMediumSubtitleTrack(
                                uri = currentMediaItem.mediaId,
                                subtitleTrackIndex = textTracks.size,
                            )
                        }
                        mediaRepository.addExternalSubtitleToMedium(
                            uri = currentMediaItem.mediaId,
                            subtitleUri = subtitleUri,
                        )
                        if (player.currentMediaItem?.mediaId != target.mediaId ||
                            !player.isCommandAvailable(Player.COMMAND_CHANGE_MEDIA_ITEMS)
                        ) {
                            return@future SessionResult(SessionError.ERROR_INVALID_STATE)
                        }
                        if (isRemotePlayback &&
                            player.currentMediaItem?.localConfiguration
                                ?.subtitleConfigurations?.none {
                                    it.id == newSubConfiguration.id
                                } ==
                            true
                        ) {
                            pendingCastSubtitleSelection = PendingCastSubtitleSelection(
                                mediaId = target.mediaId,
                                subtitleId = newSubConfiguration.id,
                                audioTrackIndex = player.currentTracks.groups
                                    .filter {
                                        it.type == C.TRACK_TYPE_AUDIO
                                    }.indexOfFirst { it.isSelected },
                            )
                        }
                        player.addAdditionalSubtitleConfiguration(subtitle = newSubConfiguration)
                    }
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
                    player.seekTo(
                        index + 1,
                        player.currentPosition,
                    )
                    player.removeMediaItem(index)
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.SET_SKIP_SILENCE_ENABLED -> {
                    val enabled = args.getBoolean(CustomCommands.SKIP_SILENCE_ENABLED_KEY)
                    localPlaybackPlayer?.skipSilenceEnabled = enabled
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
                    val enabled = localPlaybackPlayer?.skipSilenceEnabled ?: false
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

                CustomCommands.SET_VIDEO_DECODER_MODE -> {
                    val mode = args.decoderMode(CustomCommands.VIDEO_DECODER_MODE_KEY)
                        ?: return@future SessionResult(SessionResult.RESULT_ERROR_BAD_VALUE)
                    val player = localPlaybackPlayer
                        ?: return@future SessionResult(SessionResult.RESULT_ERROR_INVALID_STATE)
                    decoderRecoveryManager.onUserSelection(
                        DecoderTrackType.VIDEO,
                        mode = mode,
                    )
                    selectDecoder(
                        DecoderTrackType.VIDEO,
                        mode = mode,
                    )
                    serviceScope.launch {
                        handleUnsupportedTrack(
                            player.currentTracks,
                            DecoderTrackType.VIDEO,
                        )
                    }
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.SET_AUDIO_DECODER_MODE -> {
                    val mode = args.decoderMode(CustomCommands.AUDIO_DECODER_MODE_KEY)
                        ?: return@future SessionResult(SessionResult.RESULT_ERROR_BAD_VALUE)
                    val player = localPlaybackPlayer
                        ?: return@future SessionResult(SessionResult.RESULT_ERROR_INVALID_STATE)
                    decoderRecoveryManager.onUserSelection(
                        DecoderTrackType.AUDIO,
                        mode = mode,
                    )
                    selectDecoder(
                        DecoderTrackType.AUDIO,
                        mode = mode,
                    )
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
                    if (!retryDecoderWith(retry = retry)) {
                        decoderRecoveryManager.onNonDecoderError()
                        return@future SessionResult(SessionResult.RESULT_ERROR_INVALID_STATE)
                    }
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.GET_SUBTITLE_DELAY -> {
                    val subtitleDelay =
                        localPlaybackPlayer?.subtitleDelayMilliseconds ?: 0
                    return@future SessionResult(
                        SessionResult.RESULT_SUCCESS,
                        Bundle().apply {
                            putLong(
                                CustomCommands.SUBTITLE_DELAY_KEY,
                                subtitleDelay,
                            )
                        },
                    )
                }

                CustomCommands.SET_SUBTITLE_DELAY -> {
                    val subtitleDelay = args.getLong(CustomCommands.SUBTITLE_DELAY_KEY)
                    localPlaybackPlayer?.subtitleDelayMilliseconds = subtitleDelay
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.GET_SUBTITLE_SPEED -> {
                    val subtitleSpeed = localPlaybackPlayer?.subtitleSpeed ?: 0f
                    return@future SessionResult(
                        SessionResult.RESULT_SUCCESS,
                        Bundle().apply {
                            putFloat(
                                CustomCommands.SUBTITLE_SPEED_KEY,
                                subtitleSpeed,
                            )
                        },
                    )
                }

                CustomCommands.SET_SUBTITLE_SPEED -> {
                    val subtitleSpeed = args.getFloat(CustomCommands.SUBTITLE_SPEED_KEY)
                    localPlaybackPlayer?.subtitleSpeed = subtitleSpeed
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.START_BACKGROUND_PLAYBACK -> {
                    return@future startBackgroundPlayback(
                        session,
                        args,
                    )
                }

                CustomCommands.DISMISS_PLAYBACK -> {
                    dismissPlayback(session)
                    return@future SessionResult(
                        SessionResult.RESULT_SUCCESS,
                        Bundle().apply {
                            putLong(
                                CustomCommands.DISMISSAL_DEADLINE_KEY,
                                dismissalDeadline,
                            )
                        },
                    )
                }

                CustomCommands.UNDO_DISMISSAL -> {
                    val saved = dismissedPlayback
                    if (saved == null ||
                        android.os.SystemClock.elapsedRealtime() >= dismissalDeadline
                    ) {
                        return@future SessionResult(SessionError.ERROR_INVALID_STATE)
                    }
                    invalidateDismissal()
                    playbackRequestGeneration++
                    try {
                        playbackOutput?.restoreOnPhone(saved) ?: run {
                            saved.setToPlayer(session.player)
                            session.player.prepare()
                        }
                    } finally {
                        setSessionReleaseBlocked(false)
                    }
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.CONNECT_DIRECT_CAST -> {
                    if (controller.packageName != packageName) {
                        return@future SessionResult(SessionError.ERROR_PERMISSION_DENIED)
                    }
                    val device = CastEndpoint.from(args)
                        ?: return@future SessionResult(SessionError.ERROR_BAD_VALUE)
                    if (playbackOutput?.connect(device) != true) {
                        return@future SessionResult(SessionError.ERROR_INVALID_STATE)
                    }
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.CANCEL_CAST -> {
                    playbackOutput?.cancelConnection()
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.RETRY_CAST -> {
                    playbackOutput?.retry()
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.PLAY_ON_PHONE -> {
                    playbackOutput?.playOnPhone()
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.SET_AUDIO_OUTPUT -> {
                    val id = args.getInt(
                        CustomCommands.AUDIO_OUTPUT_KEY,
                        CustomCommands.SYSTEM_AUDIO_OUTPUT,
                    )
                    val device = getSystemService(AudioManager::class.java)
                        .getDevices(AudioManager.GET_DEVICES_OUTPUTS).find { it.id == id }
                    localPlaybackPlayer?.setPreferredAudioDevice(device)
                    // Choosing a phone output while casting brings playback back to the phone.
                    if (isRemotePlayback) playbackOutput?.playOnPhone()
                    session.sessionExtras = Bundle(session.sessionExtras).apply {
                        putInt(
                            CustomCommands.AUDIO_OUTPUT_KEY,
                            device?.id ?: CustomCommands.SYSTEM_AUDIO_OUTPUT,
                        )
                    }
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.STOP_PLAYER_SESSION -> {
                    savePositionAndStopSession()
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }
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
        invalidateDismissal()
        setSessionReleaseBlocked(false)
        cancelPendingMediaItems()
        val generation = ++playbackRequestGeneration
        playbackOutput?.onNewQueue()
        val updatedItems = withContext(Dispatchers.Default) {
            updatedMediaItemsWithMetadata(items)
        }
        if (generation != playbackRequestGeneration || mediaSession !== session) {
            return SessionResult(SessionError.ERROR_INVALID_STATE)
        }
        val queue = if (isRemotePlayback) {
            mediaItemsForCast(
                updatedItems,
                index,
                playerPreferences.autoplay,
            )
        } else {
            updatedItems
        }
        return session.player.run {
            setMediaItems(
                queue,
                if (queue.size == updatedItems.size) index else 0,
                position,
            )
            playbackOutput?.onQueueReady(
                updatedItems.getOrNull(index)?.mediaId,
                if (isRemotePlayback) {
                    queueTransferState(
                        this,
                        updatedItems,
                        index,
                        position,
                    )
                } else {
                    null
                },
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
            if (mediaSession?.player?.currentMediaItem == null &&
                dismissedPlayback == null && playbackOutput?.hasPendingPlayback != true
            ) {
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
        val renderersFactory = NextRenderersFactory(
            context = applicationContext,
        ).setDecoderManager(decoderManager = decoderManager)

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
            .setMediaSourceFactory(
                ExternalAudioMediaSourceFactory(
                    ApiMediaSourceFactory(
                        applicationContext,
                        dataSourceFactory,
                    ),
                ),
            )
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                playerPreferences.requireAudioFocus,
            )
            .setHandleAudioBecomingNoisy(playerPreferences.pauseOnHeadsetDisconnect)
            .build()
            .also {
                it.setPlaybackSpeed(playerPreferences.defaultPlaybackSpeed)
                it.pauseAtEndOfMediaItems = !playerPreferences.autoplay
                it.repeatMode = when (playerPreferences.loopMode) {
                    LoopMode.OFF -> Player.REPEAT_MODE_OFF
                    LoopMode.ONE -> Player.REPEAT_MODE_ONE
                    LoopMode.ALL -> Player.REPEAT_MODE_ALL
                }
            }

        localPlayer = player
        playbackOutput = PlaybackOutput(
            this,
            player,
            autoplay = { playerPreferences.autoplay },
            onPresentationChanged = { presentation ->
                mediaSession?.let { session ->
                    session.sessionExtras = Bundle(session.sessionExtras).apply {
                        presentation.writeTo(this)
                    }
                }
            },
        )
        val sessionPlayer = checkNotNull(playbackOutput).player
        sessionPlayer.addListener(playbackStateListener)
        decoderManager.attach(player = player)
        player.addAnalyticsListener(decoderAnalyticsListener)

        try {
            mediaSession = MediaSession.Builder(
                this,
                sessionPlayer,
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
                            .setDisplayName(getString(coreUiR.string.stop_player_session))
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

    private fun queueTransferState(
        player: Player,
        items: List<MediaItem>,
        index: Int,
        position: Long,
    ): PlayerTransferState = PlayerTransferState.builderFromPlayer(player)
        .setMediaItems(items)
        .setCurrentMediaItemIndex(
            if (items.isEmpty()) {
                C.INDEX_UNSET
            } else {
                index.coerceIn(
                    0,
                    items.lastIndex,
                )
            },
        )
        .setCurrentPosition(
            if (position >=
                0
            ) {
                position
            } else {
                items.getOrNull(index)?.mediaMetadata?.positionMs ?: 0
            },
        )
        .build()

    // Undo and position persistence must finish before the last background client unbinds.
    private fun setSessionReleaseBlocked(blocked: Boolean) {
        mediaSession?.let { session ->
            session.sessionExtras = Bundle(session.sessionExtras).apply {
                putBoolean(
                    CustomCommands.SESSION_RELEASE_BLOCKED_KEY,
                    blocked,
                )
            }
        }
    }

    private fun invalidateDismissal() {
        dismissalExpiry?.cancel()
        dismissalExpiry = null
        dismissedPlayback = null
    }

    private fun dismissPlayback(session: MediaSession) {
        invalidateDismissal()
        cancelPendingMediaItems()
        playbackRequestGeneration++
        val saved = playbackOutput?.snapshotForPhone() ?: playbackTransferState(session.player)
        if (saved.mediaItems.isEmpty()) {
            setSessionReleaseBlocked(false)
            return
        }
        dismissedPlayback = saved.buildUpon()
            .setPlayWhenReady(saved.playWhenReady && !isRemotePlayback).build()
        dismissalDeadline = android.os.SystemClock.elapsedRealtime() + 4_000
        setSessionReleaseBlocked(true)
        session.player.pause()
        session.player.clearMediaItems()
        session.player.stop()
        playbackOutput?.onStop()
        val generation = playbackRequestGeneration
        dismissalExpiry = serviceScope.launch {
            try {
                delay(4_000)
                dismissedPlayback = null
                mediaRepository.updateMediumPosition(
                    uri = saved.mediaItems[saved.currentMediaItemIndex].mediaId,
                    position = saved.currentPosition,
                )
                if (generation == playbackRequestGeneration && session.player.mediaItemCount == 0) {
                    stopSelf()
                }
            } finally {
                if (generation == playbackRequestGeneration) {
                    setSessionReleaseBlocked(false)
                    dismissalExpiry = null
                }
            }
        }
    }

    private suspend fun savePositionAndStopSession() {
        invalidateDismissal()
        cancelPendingMediaItems()
        val generation = ++playbackRequestGeneration
        setSessionReleaseBlocked(true)
        try {
            mediaSession?.run {
                val mediaItem = player.currentMediaItem?.takeIf { it.localConfiguration != null }
                val position = player.currentPosition
                player.clearMediaItems()
                player.stop()
                playbackOutput?.onStop()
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
        invalidateDismissal()
        cancelPendingMediaItems()
        super.onDestroy()
        artworkLoadJob?.cancel()
        loudnessEnhancer?.release()
        loudnessEnhancer = null
        mediaSession?.run {
            player.clearMediaItems()
            player.stop()
            player.removeListener(playbackStateListener)
            decoderManager.detach()
            playbackOutput?.release() ?: player.release()
            playbackOutput = null
            localPlayer = null
            release()
            mediaSession = null
        }
        // Queue release before a new service can open another connection.
        applicationScope.launch(start = CoroutineStart.UNDISPATCHED) { dataSourceFactory.release() }
        serviceScope.cancel()
    }

    private fun Long.validDurationOrNull(): Long? = takeIf { it != C.TIME_UNSET && it >= 0 }

    private suspend fun updatedMediaItemsWithMetadata(
        mediaItems: List<MediaItem>,
    ): List<MediaItem> = supervisorScope {
        mediaItems.map { mediaItem ->
            async {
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
                val subConfigurations = (localSubs + externalSubs).map { subtitleUri ->
                    uriToSubtitleConfiguration(
                        uri = subtitleUri,
                        subtitleEncoding = playerPreferences.subtitleTextEncoding,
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

                mediaItem.buildUpon().apply {
                    setSubtitleConfigurations(existingSubConfigurations + subConfigurations)
                    setMediaMetadata(
                        mediaItem.mediaMetadata.buildUpon().apply {
                            setDurationMs(
                                mediaItem.mediaMetadata.durationMs?.takeIf { it > 0 }
                                    ?: video?.duration?.takeIf { it > 0 },
                            )
                            setTitle(title)
                            // The library folder; MediaStore URIs don't carry it in their path.
                            setSubtitle(
                                mediaItem.mediaMetadata.subtitle
                                    ?: video?.parentPath?.takeIf { it.isNotBlank() }
                                        ?.let { File(it).name },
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
                            )
                        }.build(),
                    )
                }.build().withExternalAudio(uris = externalAudio)
            }
        }.awaitAll()
    }

    private fun publishDecoderState() {
        val session = mediaSession ?: return
        val recoveryState = decoderRecoveryManager.state
        session.sessionExtras = Bundle(session.sessionExtras).apply {
            putString(
                CustomCommands.VIDEO_DECODER_MODE_KEY,
                decoderManager.activeVideoMode?.name,
            )
            putString(
                CustomCommands.AUDIO_DECODER_MODE_KEY,
                decoderManager.activeAudioMode?.name,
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
        val player = localPlaybackPlayer ?: return false
        val shouldPrepare = player.playerError != null
        selectDecoder(
            retry.trackType,
            retry.mode,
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

        handleDecoderFailure(trackType = trackType)
    }

    private fun handleDecoderFailure(trackType: DecoderTrackType) {
        val mode = when (trackType) {
            DecoderTrackType.VIDEO -> decoderManager.videoMode
            DecoderTrackType.AUDIO -> decoderManager.audioMode
        }
        val retry = decoderRecoveryManager.onDecoderFailure(
            trackType = trackType,
            mode = mode,
        )
        publishDecoderState()
        if (retry == null) return
        serviceScope.launch {
            if (!retryDecoderWith(retry = retry)) decoderRecoveryManager.onNonDecoderError()
        }
    }

    private fun selectDecoder(trackType: DecoderTrackType, mode: DecoderMode) {
        when (trackType) {
            DecoderTrackType.VIDEO -> decoderManager.selectVideoDecoder(mode = mode)
            DecoderTrackType.AUDIO -> decoderManager.selectAudioDecoder(mode = mode)
        }
        val player = mediaSession?.player
        val mediaItem = player?.currentMediaItem
        if (mediaItem != null) {
            val updatedItem = when (trackType) {
                DecoderTrackType.VIDEO -> mediaItem.copy(videoDecoderMode = mode)
                DecoderTrackType.AUDIO -> mediaItem.copy(audioDecoderMode = mode)
            }
            player.replaceMediaItem(
                player.currentMediaItemIndex,
                updatedItem,
            )
        }
        publishDecoderState()
    }

    private fun restoreDecoderChoices(mediaItem: MediaItem?) {
        val videoMode = mediaItem?.mediaMetadata?.videoDecoderMode ?: DecoderMode.AUTO
        val audioMode = mediaItem?.mediaMetadata?.audioDecoderMode ?: DecoderMode.AUTO
        decoderRecoveryManager.onUserSelection(
            DecoderTrackType.VIDEO,
            mode = videoMode,
        )
        decoderRecoveryManager.onUserSelection(
            DecoderTrackType.AUDIO,
            mode = audioMode,
        )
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
            if (currentMediaItem.localConfiguration == null) return@launch
            if (currentMediaItem.mediaMetadata.artworkData != null) return@launch

            val artworkUri = loadArtworkForMediaItem(mediaItem = currentMediaItem)
                ?: getDefaultArtworkUri()
            if (isRemotePlayback) {
                // Replacing a cast item would reload it on the receiver; only the phone shows it.
                playbackOutput?.showCastArtwork(
                    currentMediaItem.mediaId,
                    artworkUri,
                )
                return@launch
            }

            val updatedPlayer = mediaSession?.player ?: return@launch
            val updatedMediaItem = updatedPlayer.currentMediaItem ?: return@launch
            if (isRemotePlayback || updatedMediaItem.localConfiguration == null) return@launch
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
            val existing = mediaItem.mediaMetadata.artworkUri?.takeUnless { it == defaultArtwork }
            // A file is the thumbnail this method cached earlier; the cache is keyed by its source.
            if (existing?.scheme == ContentResolver.SCHEME_FILE) return@withContext existing
            val uri = existing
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

    private fun MediaItem.isNetworkMediaItem(): Boolean {
        val uri = localConfiguration?.uri ?: return false
        return uri.scheme?.lowercase() in REMOTE_SCHEMES || NetworkUri.isNetworkUri(uri = uri)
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

internal data class PendingCastSubtitleSelection(
    val mediaId: String,
    val subtitleId: String?,
    val audioTrackIndex: Int,
)

private const val DECODER_LOG_TAG = "Decoder"
private const val MAX_SESSION_ARTWORK_SIZE = 500

/** Schemes Media3 streams over the network itself, as opposed to reading from local storage. */
private val REMOTE_SCHEMES = setOf(
    "http",
    "https",
    "rtsp",
)

private val LOCAL_PLAYER_COMMANDS = setOf(
    CustomCommands.ADD_AUDIO_TRACK,
    CustomCommands.SET_SKIP_SILENCE_ENABLED,
    CustomCommands.SET_IS_SCRUBBING_MODE_ENABLED,
    CustomCommands.SET_LOUDNESS_GAIN,
    CustomCommands.SET_VIDEO_DECODER_MODE,
    CustomCommands.SET_AUDIO_DECODER_MODE,
    CustomCommands.TRY_DECODER_FALLBACK,
    CustomCommands.SET_SUBTITLE_DELAY,
    CustomCommands.SET_SUBTITLE_SPEED,
)
